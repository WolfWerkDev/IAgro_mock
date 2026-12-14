package co.iagro.app;

import co.iagro.assistant.AssistantService;
import co.iagro.iot.Channel;
import co.iagro.iot.SensorNode;
import co.iagro.model.Crop;
import co.iagro.model.EventLog;
import co.iagro.model.Farm;
import co.iagro.model.Variable;
import co.iagro.security.AuthService;
import co.iagro.security.Role;
import co.iagro.security.User;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Fachada del sistema: reúne cultivos, fincas, nodos, canal, eventos, autenticación y asistente.
 * Equivale al estado global (S) del prototipo web.
 */
public final class IAgroSystem {

    /** Modo de simulación: acelerado para la demostración o intervalo real de 30 s (CA2). */
    public enum Mode {
        DEMO(3000), REAL(30000);

        private final long intervalMs;

        Mode(long intervalMs) {
            this.intervalMs = intervalMs;
        }

        public long intervalMs() {
            return intervalMs;
        }
    }

    public static final int REAL_INTERVAL_S = 30;
    private static final int SEED_POINTS = 60;

    private final Random rnd;
    private final Map<String, Crop> crops = new LinkedHashMap<>();
    private final List<Farm> farms = new ArrayList<>();
    private final List<SensorNode> nodes = new ArrayList<>();
    private final EventLog events = new EventLog();
    private final Channel channel;
    private final AuthService auth;
    private final AssistantService assistant;
    private Mode mode = Mode.DEMO;

    public IAgroSystem(long seed) {
        this.rnd = new Random(seed);
        this.channel = new Channel(0.01, rnd);
        this.assistant = new AssistantService(null);

        crops.put("tomate", new Crop("tomate", "Tomate")
                .with(Variable.HUM, 60, 80).with(Variable.TEMP, 18, 27)
                .with(Variable.PH, 6.0, 6.8).with(Variable.SAL, 0, 2.5));
        crops.put("lechuga", new Crop("lechuga", "Lechuga")
                .with(Variable.HUM, 60, 80).with(Variable.TEMP, 12, 22)
                .with(Variable.PH, 6.0, 7.0).with(Variable.SAL, 0, 1.3));

        farms.add(new Farm("f1", "Finca La Esperanza", "tomate", "Cundinamarca (ejemplo)"));
        farms.add(new Farm("f2", "Finca El Roble", "lechuga", "Cundinamarca (ejemplo)"));

        auth = new AuthService(List.of(
                new User("admin@iagro.co", "admin123", Role.ADMINISTRADOR, "Administrador IAgro", List.of("f1", "f2")),
                new User("agricultor@iagro.co", "agro123", Role.AGRICULTOR, "Usuario agricultor (ejemplo)", List.of("f1"))));
        initNodes(System.currentTimeMillis());
    }

    // ------------------------------------------------------------------ nodos

    public SensorNode newNode(String id, String farmId, String lote, double hum, double temp, double ph,
                              double sal, Map<Variable, Double> bias) {
        Map<Variable, Double> base = Map.of(Variable.HUM, hum, Variable.TEMP, temp, Variable.PH, ph, Variable.SAL, sal);
        return new SensorNode(id, farmId, lote, base, bias, rnd);
    }

    /** Crea los tres nodos de ejemplo y precarga 60 mediciones de historial. */
    public final void initNodes(long now) {
        nodes.clear();
        nodes.add(newNode("AGL-01", "f1", "Lote A", 68, 23, 6.4, 1.9, Map.of(Variable.PH, 0.5)));
        nodes.add(newNode("AGL-02", "f1", "Lote B", 49, 25.5, 5.7, 2.1, Map.of()));
        nodes.add(newNode("AGL-03", "f2", "Invernadero 1", 71, 17, 6.6, 1.6, Map.of()));
        Channel seedChannel = new Channel(0, rnd);
        long step = mode.intervalMs();
        for (int i = SEED_POINTS; i >= 0; i--) {
            long t = now - i * step;
            for (SensorNode n : nodes) {
                n.send(n.produce(t), seedChannel, t, null);
            }
        }
        events.clear();
        events.add(EventLog.Kind.INFO, "Sistema iniciado. " + nodes.size() + " nodos Agrolink simulados en línea.", now);
    }

    /** Un ciclo de medición: cada nodo genera y envía una lectura. */
    public void tick(long now) {
        for (SensorNode n : nodes) {
            n.send(n.produce(now), channel, now, events);
        }
    }

    public void setMode(Mode m, long now) {
        this.mode = m;
        initNodes(now);
    }

    // ------------------------------------------------------------------ consulta

    public long freshMs() {
        return 3 * mode.intervalMs();
    }

    public Mode mode() {
        return mode;
    }

    public Random random() {
        return rnd;
    }

    public SensorNode node(String id) {
        return nodes.stream().filter(n -> n.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nodo inexistente: " + id));
    }

    public List<SensorNode> nodes() {
        return nodes;
    }

    public List<SensorNode> nodesOf(String farmId) {
        return nodes.stream().filter(n -> n.farmId().equals(farmId)).toList();
    }

    public Farm farm(String id) {
        return farms.stream().filter(f -> f.id().equals(id)).findFirst().orElseThrow();
    }

    public List<Farm> farms() {
        return farms;
    }

    public Crop crop(String id) {
        return crops.get(id);
    }

    public Crop cropOf(Farm f) {
        return crops.get(f.cropId());
    }

    public Map<String, Crop> crops() {
        return crops;
    }

    public EventLog events() {
        return events;
    }

    public Channel channel() {
        return channel;
    }

    public AuthService auth() {
        return auth;
    }

    public AssistantService assistant() {
        return assistant;
    }
}
