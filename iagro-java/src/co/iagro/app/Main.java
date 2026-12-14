package co.iagro.app;

import co.iagro.assistant.AssistantResponse;
import co.iagro.assistant.GeminiClient;
import co.iagro.iot.SensorNode;
import co.iagro.model.Calibration;
import co.iagro.model.Crop;
import co.iagro.model.EventLog;
import co.iagro.model.Farm;
import co.iagro.model.Variable;
import co.iagro.security.Role;
import co.iagro.security.Session;
import co.iagro.util.Fmt;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Optional;

/**
 * Punto de entrada. Modos:
 *   pruebas  ejecuta las autopruebas de los criterios de aceptación
 *   demo     recorre el guion de prueba del prototipo con un reloj virtual
 *   consola  sesión interactiva (inicio de sesión, estado, asistente y fallas)
 */
public class Main {
    private static long clock = System.currentTimeMillis();

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "demo";
        IAgroSystem sys = new IAgroSystem(42);
        switch (mode) {
            case "pruebas" -> System.exit(tests(sys) ? 0 : 1);
            case "demo" -> demo(sys);
            case "consola" -> console(sys);
            default -> System.out.println("Uso: java co.iagro.app.Main [pruebas|demo|consola]");
        }
    }

    // ---------------------------------------------------------------- utilidades de salida

    static void h(String s) {
        System.out.println("\n== " + s + " ==");
    }

    static void advance(IAgroSystem sys, int ticks) {
        for (int i = 0; i < ticks; i++) {
            clock += sys.mode().intervalMs();
            sys.tick(clock);
        }
    }

    static void status(IAgroSystem sys, SensorNode n, Crop crop) {
        System.out.println(n.id() + " (" + n.lote() + ") " + (n.isOnline() ? "en línea" : "SIN CONEXIÓN")
                + ", en cola: " + n.queued());
        for (Variable v : Variable.values()) {
            var lv = n.lastValid(v);
            if (lv.isEmpty()) {
                System.out.printf("  %-20s sin lecturas válidas%n", v.displayName());
                continue;
            }
            long age = clock - lv.get().ts();
            boolean fresh = age <= sys.freshMs();
            System.out.printf("  %-20s %8s %-5s %-9s objetivo %-12s %s%n", v.displayName(), v.format(lv.get().value()),
                    v.unit(), fresh ? crop.range(v).classify(lv.get().value()).label() : "Desactual.",
                    crop.range(v).text(v), Fmt.ago(age) + (n.calibration(v).isCalibrated() ? " · calibrado" : ""));
        }
    }

    static void ask(IAgroSystem sys, String q, List<SensorNode> nodes, Crop crop) {
        System.out.println("> " + q);
        AssistantResponse r = sys.assistant().respond(q, nodes, crop, clock, sys.freshMs());
        r.paragraphs().forEach(p -> System.out.println("  " + p.replace("**", "")));
        if (!r.used().isEmpty()) {
            System.out.println("  Datos utilizados: " + String.join(" | ", r.used()));
        }
        if (!r.note().isEmpty()) {
            System.out.println("  " + r.note());
        }
        System.out.println("  [" + r.source() + " · " + r.millis() + " ms" + (r.blocked() ? " · bloqueada" : "") + "]");
    }

    static boolean tests(IAgroSystem sys) {
        h("Autopruebas");
        List<TestResult> rs = new SelfTests(sys).runAll(clock);
        long ok = rs.stream().filter(TestResult::pass).count();
        for (TestResult r : rs) {
            System.out.printf("%-4s %-9s %s%n     %s%n", r.id(), r.pass() ? "CUMPLE" : "NO CUMPLE", r.name(), r.detail());
        }
        System.out.println("\n" + ok + " de " + rs.size() + " pruebas cumplen.");
        return ok == rs.size();
    }

    // ---------------------------------------------------------------- demostración

    static void demo(IAgroSystem sys) {
        Farm f1 = sys.farm("f1");
        Crop tomate = sys.cropOf(f1);
        SensorNode a1 = sys.node("AGL-01");
        SensorNode a2 = sys.node("AGL-02");
        clock = System.currentTimeMillis();

        h("1. Inicio de sesión (CA1)");
        Optional<Session> s = sys.auth().login("admin@iagro.co", "admin123", clock);
        System.out.println("Rol: " + s.orElseThrow().user().role().label() + " · carga del token: " + s.get().payloadJson());
        System.out.println("Credenciales incorrectas aceptadas: " + sys.auth().login("admin@iagro.co", "mal", clock).isPresent());

        h("2. Monitoreo: el pH de AGL-01 aparece alto por el desvío del sensor");
        advance(sys, 3);
        status(sys, a1, tomate);

        h("3. Calibración de dos puntos con buffers 4,01 y 6,86");
        Calibration.Result r = a1.calibrate(Variable.PH, 4.01, 4.51, 6.86, 7.36, clock);
        System.out.println("Ganancia " + Fmt.num(r.calibration().gain(), 4) + ", desplazamiento " + Fmt.num(r.calibration().offset(), 4));
        advance(sys, 3);
        status(sys, a1, tomate);

        h("4. Lectura fuera de rango inyectada en AGL-01 (R3)");
        a1.injectReading(Variable.HUM, "range", clock, sys.channel(), sys.events());
        sys.events().recent(1).forEach(e -> System.out.println("Evento: " + e.message()));

        h("5. AGL-02 pierde la conexión (R1)");
        a2.setOnline(false, sys.channel(), clock, sys.events());
        advance(sys, 5);
        status(sys, a2, tomate);

        h("6. El asistente no responde sin datos vigentes (IA-1)");
        ask(sys, "¿Debo regar hoy?", List.of(a2), tomate);

        h("7. AGL-02 se reconecta y reenvía la cola");
        a2.setOnline(true, sys.channel(), clock, sys.events());
        sys.events().recent(2).forEach(e -> System.out.println("Evento: " + e.message()));
        advance(sys, 1);
        ask(sys, "¿Debo regar hoy?", List.of(a2), tomate);

        h("8. Resumen de la finca");
        ask(sys, "Dame un resumen del estado", sys.nodesOf("f1"), tomate);

        tests(sys);

        h("9. Rol agricultor");
        Session g = sys.auth().login("agricultor@iagro.co", "agro123", clock).orElseThrow();
        System.out.println("Fincas visibles: " + g.user().farmIds() + " · acceso a Administración: "
                + g.user().role().can(Role.Feature.ADMIN));
    }

    // ---------------------------------------------------------------- consola interactiva

    static void console(IAgroSystem sys) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        Session session = null;
        while (session == null) {
            System.out.print("Correo: ");
            String e = in.readLine();
            System.out.print("Contraseña: ");
            String p = in.readLine();
            if (e == null || p == null) {
                return;
            }
            session = sys.auth().login(e, p, System.currentTimeMillis()).orElse(null);
            if (session == null) {
                System.out.println("Credenciales incorrectas.");
            }
        }
        boolean admin = session.user().role().can(Role.Feature.ADMIN);
        Farm farm = sys.farm(session.user().farmIds().get(0));
        Crop crop = sys.cropOf(farm);
        System.out.println("Sesión de " + session.user().role().label() + " en " + farm.name()
                + ". Escriba 'ayuda' para ver los comandos.");
        while (true) {
            System.out.print("iagro> ");
            String line = in.readLine();
            if (line == null || line.equalsIgnoreCase("salir")) {
                return;
            }
            String[] w = line.trim().split("\\s+", 2);
            try {
                switch (w[0].toLowerCase()) {
                    case "ayuda" -> System.out.println("estado | tick [n] | preguntar <texto> | eventos | gemini <clave>"
                            + (admin ? " | desconectar <nodo> | reconectar <nodo> | fuera <nodo> | pruebas" : "") + " | salir");
                    case "estado" -> sys.nodesOf(farm.id()).forEach(n -> status(sys, n, crop));
                    case "tick" -> advance(sys, w.length > 1 ? Integer.parseInt(w[1].trim()) : 1);
                    case "preguntar" -> ask(sys, w.length > 1 ? w[1] : "resumen", sys.nodesOf(farm.id()), crop);
                    case "eventos" -> sys.events().recent(10).forEach(e ->
                            System.out.println(Fmt.time(e.ts()) + " " + (e.kind() == EventLog.Kind.BAD ? "[!] " : "") + e.message()));
                    case "gemini" -> sys.assistant().setLlm(new GeminiClient(w[1].trim(), null));
                    case "desconectar" -> need(admin, () -> sys.node(w[1].trim()).setOnline(false, sys.channel(), clock, sys.events()));
                    case "reconectar" -> need(admin, () -> sys.node(w[1].trim()).setOnline(true, sys.channel(), clock, sys.events()));
                    case "fuera" -> need(admin, () -> sys.node(w[1].trim())
                            .injectReading(Variable.PH, "range", clock, sys.channel(), sys.events()));
                    case "pruebas" -> need(admin, () -> tests(sys));
                    default -> System.out.println("Comando no reconocido. Use 'ayuda'.");
                }
            } catch (RuntimeException ex) {
                System.out.println("Error: " + ex.getMessage());
            }
        }
    }

    static void need(boolean allowed, Runnable r) {
        if (allowed) {
            r.run();
        } else {
            System.out.println("Acceso denegado: requiere el rol Administrador.");
        }
    }
}
