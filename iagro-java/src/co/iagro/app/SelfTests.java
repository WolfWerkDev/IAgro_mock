package co.iagro.app;

import co.iagro.assistant.AssistantResponse;
import co.iagro.iot.Channel;
import co.iagro.iot.SensorNode;
import co.iagro.iot.Validator;
import co.iagro.model.Calibration;
import co.iagro.model.Crop;
import co.iagro.model.Farm;
import co.iagro.model.Packet;
import co.iagro.model.ReadingRecord;
import co.iagro.model.VarReading;
import co.iagro.model.Variable;
import co.iagro.security.Role;
import co.iagro.security.Session;
import co.iagro.util.Fmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Autopruebas de los criterios de aceptación (CA1 a CA6) y de los riesgos R1 y R3 de la
 * Actividad 2, más dos pruebas propias (IA-1 y CAL). Cada prueba usa nodos temporales
 * para no alterar el estado del sistema. CA7 (diseño responsive) no aplica a esta capa
 * y se verificó en el prototipo web.
 */
public class SelfTests {
    private final IAgroSystem sys;
    private final List<TestResult> results = new ArrayList<>();

    public SelfTests(IAgroSystem sys) {
        this.sys = sys;
    }

    private void add(String id, String name, boolean pass, String detail) {
        results.add(new TestResult(id, name, pass, detail));
    }

    private SensorNode tmpNode(String id, Map<Variable, Double> bias) {
        return sys.newNode(id, "f1", "prueba", 65, 23, 6.4, 1.8, bias);
    }

    private Channel tmpChannel(double loss) {
        return new Channel(loss, sys.random());
    }

    public List<TestResult> runAll(long now) {
        results.clear();
        ca1(now);
        ca2();
        ca3(now);
        ca4();
        ca5and6(now);
        r3(now);
        r1(now);
        ia1(now);
        cal(now);
        return List.copyOf(results);
    }

    private void ca1(long now) {
        Optional<Session> a = sys.auth().login("admin@iagro.co", "admin123", now);
        Optional<Session> g = sys.auth().login("agricultor@iagro.co", "agro123", now);
        Optional<Session> bad = sys.auth().login("admin@iagro.co", "x", now);
        boolean ok = a.isPresent() && g.isPresent() && bad.isEmpty()
                && a.get().payloadJson().contains("\"role\":\"Administrador\"")
                && a.get().user().role().can(Role.Feature.ADMIN)
                && !g.get().user().role().can(Role.Feature.ADMIN)
                && g.get().user().farmIds().size() == 1;
        add("CA1", "Autenticación y roles (token con estructura JWT)", ok,
                "Credenciales inválidas rechazadas: " + bad.isEmpty() + ". Carga del token del administrador: "
                        + a.map(Session::payloadJson).orElse("-") + ". Agricultor con acceso a administración: "
                        + g.map(s -> s.user().role().can(Role.Feature.ADMIN)).orElse(false)
                        + ". Fincas del agricultor: " + g.map(s -> s.user().farmIds().size()).orElse(0) + ".");
    }

    private void ca2() {
        List<ReadingRecord> h = sys.nodes().get(0).history();
        List<ReadingRecord> last = h.subList(h.size() - 4, h.size());
        List<Long> gaps = new ArrayList<>();
        for (int i = 1; i < last.size(); i++) {
            gaps.add(last.get(i).ts() - last.get(i - 1).ts());
        }
        long expected = sys.mode().intervalMs();
        boolean ok = IAgroSystem.REAL_INTERVAL_S <= 30
                && gaps.stream().allMatch(x -> Math.abs(x - expected) < expected * 0.4);
        add("CA2", "Intervalo de medición de 30 s o menos", ok,
                "Intervalo real configurado: " + IAgroSystem.REAL_INTERVAL_S + " s. Separación entre las últimas lecturas del nodo (modo actual "
                        + expected / 1000.0 + " s): " + gaps.stream().map(x -> Fmt.num(x / 1000.0, 1) + " s").toList() + ".");
    }

    private void ca3(long now) {
        Channel net = tmpChannel(0.02);
        SensorNode n = tmpNode("T3", Map.of());
        long t = now - 3000L * 1000;
        for (int i = 0; i < 1000; i++) {
            n.send(n.produce(t), net, t, null);
            t += 3000;
        }
        net.setLoss(0);
        n.flush(net, t, null);
        double loss = (net.dropped() + n.queued()) * 100.0 / net.generated();
        add("CA3", "Pérdida de paquetes < 2 % con canal del 2 % de fallo", loss < 2,
                "1000 mediciones simuladas. Intentos adicionales por fallo del canal: " + (net.attempts() - net.generated())
                        + ". Pérdida definitiva tras reintentos y cola: " + Fmt.num(loss, 2) + " %. (Simulación; la medida real se hará con hardware.)");
    }

    private void ca4() {
        boolean ok = sys.nodes().stream().allMatch(SensorNode::hasAllValid);
        add("CA4", "El sistema dispone de la última lectura válida por nodo y variable", ok,
                sys.nodes().size() + " nodos x " + Variable.values().length + " variables con lectura válida: " + ok + ".");
    }

    private void ca5and6(long now) {
        Farm f = sys.farms().get(0);
        Crop crop = sys.cropOf(f);
        AssistantResponse r = sys.assistant().respond("¿Debo regar hoy?", sys.nodesOf(f.id()), crop, now, sys.freshMs());
        add("CA5", "El asistente responde usando lecturas recientes", !r.used().isEmpty() && !r.blocked(),
                "Datos usados en la respuesta: " + String.join(" | ", r.used().subList(0, Math.min(3, r.used().size())))
                        + (r.used().size() > 3 ? "…" : ""));
        String[] qs = {"¿Debo regar hoy?", "¿Cómo está el pH?", "Resumen del estado", "¿Cómo está la salinidad?"};
        long[] ts = new long[30];
        for (int i = 0; i < 30; i++) {
            ts[i] = sys.assistant().respond(qs[i % 4], sys.nodes(), crop, now, sys.freshMs()).millis();
        }
        java.util.Arrays.sort(ts);
        add("CA6", "Tiempo de respuesta del asistente < 3 s", ts[29] < 3000,
                "30 consultas con el motor local: mediana " + ts[15] + " ms, máximo " + ts[29]
                        + " ms. Con Gemini el tiempo depende de la red y de la API (tiempo límite configurado: 8 s).");
    }

    private void r3(long now) {
        Channel net = tmpChannel(0);
        SensorNode n = tmpNode("T4", Map.of());
        long t = now;
        for (int i = 0; i < 5; i++) {
            t += 1000;
            n.send(n.produce(t), net, t, null);
        }
        double before = n.lastValid(Variable.PH).orElseThrow().value();
        t += 1000;
        Packet p = n.produce(t);
        p.setRaw(Variable.PH, 14.7);
        n.send(p, net, t, null);
        VarReading r1 = last(n).get(Variable.PH);
        t += 1000;
        Packet p2 = n.produce(t);
        p2.setRaw(Variable.PH, before + 2.5);
        n.send(p2, net, t, null);
        VarReading r2 = last(n).get(Variable.PH);

        SensorNode n2 = tmpNode("T5", Map.of());
        n2.setStuck(Variable.HUM, true);
        int frozen = 0;
        for (int i = 0; i < Validator.STUCK_N + 2; i++) {
            t += 1000;
            n2.send(n2.produce(t), net, t, null);
            if (!last(n2).get(Variable.HUM).ok()) {
                frozen++;
            }
        }
        boolean ok = !r1.ok() && r1.reason().contains("rango") && !r2.ok() && r2.reason().contains("salto")
                && frozen >= 1 && n.lastValid(Variable.PH).orElseThrow().value() == before;
        add("R3", "Lecturas incorrectas: rango, salto brusco y sensor congelado", ok,
                "pH 14.7 descartado por «" + r1.reason() + "». Salto de +2.5 descartado por «" + r2.reason() + "». Sensor congelado detectado en "
                        + frozen + " lecturas tras " + Validator.STUCK_N + " repeticiones. El último valor válido no cambió: "
                        + (n.lastValid(Variable.PH).orElseThrow().value() == before) + ".");
    }

    private static ReadingRecord last(SensorNode n) {
        List<ReadingRecord> h = n.history();
        return h.get(h.size() - 1);
    }

    private void r1(long now) {
        Channel net = tmpChannel(0);
        SensorNode n = tmpNode("T6", Map.of());
        long t = now - 60000;
        for (int i = 0; i < 3; i++) {
            t += 1000;
            n.send(n.produce(t), net, t, null);
        }
        long ts0 = n.lastValid(Variable.HUM).orElseThrow().ts();
        n.setOnline(false, net, t, null);
        for (int i = 0; i < 10; i++) {
            t += 1000;
            n.send(n.produce(t), net, t, null);
        }
        int queued = n.queued();
        n.setOnline(true, net, t, null);
        List<ReadingRecord> h = n.history();
        boolean ordered = true;
        for (int i = 1; i < h.size(); i++) {
            ordered &= h.get(i).ts() >= h.get(i - 1).ts();
        }
        boolean ok = queued == 10 && n.queued() == 0 && net.retransmitted() == 10 && ordered
                && n.lastValid(Variable.HUM).orElseThrow().ts() > ts0;
        add("R1", "Pérdida de conexión: cola local y reenvío al reconectar", ok,
                "Con el nodo desconectado quedaron " + queued + " mediciones en cola. Al reconectar se reenviaron "
                        + net.retransmitted() + ", en orden cronológico: " + ordered + ". Cola final: " + n.queued() + ".");
    }

    private void ia1(long now) {
        Channel net = tmpChannel(0);
        SensorNode n = tmpNode("T7", Map.of());
        n.send(n.produce(now - 10 * 60000), net, now, null);
        AtomicInteger calls = new AtomicInteger();
        sys.assistant().setLlm(prompt -> {
            calls.incrementAndGet();
            return "no debería llamarse";
        });
        int before = sys.assistant().modelCalls();
        AssistantResponse r = sys.assistant().respond("¿Debo regar hoy?", List.of(n), sys.crop("tomate"), now, sys.freshMs());
        sys.assistant().setLlm(null);
        boolean ok = r.blocked() && calls.get() == 0 && sys.assistant().modelCalls() == before && r.used().isEmpty();
        add("IA-1", "El asistente no recomienda con datos desactualizados ni consulta al modelo", ok,
                "Última lectura de 10 min con vigencia de " + sys.freshMs() / 1000 + " s. Respuesta bloqueada: " + r.blocked()
                        + ". Llamadas al modelo durante la prueba: " + calls.get() + ".");
    }

    private void cal(long now) {
        Channel net = tmpChannel(0);
        SensorNode n = tmpNode("T8", Map.of(Variable.PH, 0.5));
        n.setTruth(Variable.PH, 6.86);
        Calibration.Result res = n.calibrate(Variable.PH, 4.01, 4.51, 6.86, 7.36, now);
        long t = now;
        for (int i = 0; i < 5; i++) {
            t += 1000;
            n.send(n.produce(t), net, t, null);
        }
        double err = Math.abs(n.lastValid(Variable.PH).orElseThrow().value() - 6.86);
        add("CAL", "La calibración de dos puntos corrige el desvío del sensor de pH", res.ok() && err < 0.15,
                "Sensor con desvío de +0.50. Ganancia " + Fmt.num(res.calibration().gain(), 3) + ", desplazamiento "
                        + Fmt.num(res.calibration().offset(), 3) + ". Error frente al valor real tras calibrar: " + Fmt.num(err, 3) + ".");
    }
}
