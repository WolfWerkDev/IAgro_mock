package co.iagro.iot;

import co.iagro.model.Calibration;
import co.iagro.model.EventLog;
import co.iagro.model.Packet;
import co.iagro.model.ReadingRecord;
import co.iagro.model.VarReading;
import co.iagro.model.Variable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * Nodo Agrolink simulado (en el sistema real, un ESP32 con sensores). Genera lecturas
 * con ruido y desvío, las guarda en una cola de memoria de capacidad limitada, las envía
 * por el canal y las reenvía en orden cuando recupera la conexión (riesgo R1).
 * También incluye la parte de servidor que procesa lo recibido: calibración y validación.
 */
public class SensorNode {
    public static final int BUF_MAX = 500;
    public static final int HIST_MAX = 400;

    private final String id;
    private final String farmId;
    private final String lote;
    private final Map<Variable, Double> base = new EnumMap<>(Variable.class);
    private final Map<Variable, Double> bias = new EnumMap<>(Variable.class);
    private final Map<Variable, Double> truth = new EnumMap<>(Variable.class);
    private final Map<Variable, Calibration> cal = new EnumMap<>(Variable.class);
    private final Validator validator = new Validator();
    private final Random rnd;

    private final Deque<Packet> buffer = new ArrayDeque<>();
    private final List<ReadingRecord> hist = new ArrayList<>();
    private final Set<Variable> stuck = EnumSet.noneOf(Variable.class);
    private final Map<Variable, Double> stuckValue = new EnumMap<>(Variable.class);

    private boolean online = true;
    private boolean reconnecting;
    private int resent;
    private int dropped;
    private long lastRecv;

    public SensorNode(String id, String farmId, String lote, Map<Variable, Double> base,
                      Map<Variable, Double> bias, Random rnd) {
        this.id = id;
        this.farmId = farmId;
        this.lote = lote;
        this.rnd = rnd;
        for (Variable v : Variable.values()) {
            this.base.put(v, base.get(v));
            this.truth.put(v, base.get(v));
            this.bias.put(v, bias.getOrDefault(v, 0.0));
            this.cal.put(v, Calibration.factory());
        }
    }

    // ------------------------------------------------------------------ generación

    private static double round3(double x) {
        return Math.round(x * 1000) / 1000.0;
    }

    /** Genera una medición: el valor real deriva hacia su base y el sensor añade ruido y desvío. */
    public Packet produce(long now) {
        Packet p = new Packet(id, now);
        for (Variable v : Variable.values()) {
            double t = truth.get(v);
            t += (base.get(v) - t) * 0.08 + rnd.nextGaussian() * v.noise();
            truth.put(v, t);
            double val = t + bias.get(v) + rnd.nextGaussian() * v.noise() * 0.3;
            if (stuck.contains(v)) {
                stuckValue.putIfAbsent(v, round3(val));
                val = stuckValue.get(v);
            } else {
                stuckValue.remove(v);
            }
            p.setRaw(v, round3(val));
        }
        return p;
    }

    // ------------------------------------------------------------------ envío y cola

    /** Registra la medición, la encola y trata de entregarla. */
    public void send(Packet pkt, Channel ch, long now, EventLog log) {
        ch.registerGenerated();
        if (!online) {
            pkt.markLate();
        }
        buffer.addLast(pkt);
        while (buffer.size() > BUF_MAX) {
            buffer.removeFirst();
            dropped++;
            ch.registerDropped();
        }
        flush(ch, now, log);
    }

    /** Vacía la cola en orden mientras el nodo tenga conexión y el canal entregue. */
    public void flush(Channel ch, long now, EventLog log) {
        while (!buffer.isEmpty() && online) {
            Packet pkt = buffer.peekFirst();
            if (!ch.transmit(pkt)) {
                pkt.markLate();
                break;
            }
            buffer.removeFirst();
            boolean wasLate = pkt.isLate();
            ch.registerDelivery(wasLate);
            if (wasLate) {
                resent++;
            }
            ingest(pkt, now, log);
        }
        if (reconnecting && buffer.isEmpty() && online) {
            if (log != null && resent > 0) {
                log.add(EventLog.Kind.INFO, id + " recuperó la conexión y reenvió " + resent
                        + " mediciones pendientes.", now);
            }
            reconnecting = false;
            resent = 0;
        }
    }

    /** Parte servidor: valida el paquete y lo guarda en el historial. */
    private void ingest(Packet pkt, long now, EventLog log) {
        ReadingRecord rec = validator.validate(id, pkt, cal, now, log);
        hist.add(rec);
        if (hist.size() > HIST_MAX) {
            hist.remove(0);
        }
        lastRecv = now;
    }

    // ------------------------------------------------------------------ fallas inyectables

    public void setOnline(boolean on, Channel ch, long now, EventLog log) {
        if (online == on) {
            return;
        }
        online = on;
        if (!on) {
            if (log != null) {
                log.add(EventLog.Kind.BAD, id + " perdió la conexión. Las mediciones se guardan en la memoria del dispositivo.", now);
            }
        } else {
            reconnecting = true;
            resent = 0;
            if (log != null) {
                log.add(EventLog.Kind.INFO, id + " recuperó la señal; reenviando cola (" + buffer.size() + " pendientes).", now);
            }
            flush(ch, now, log);
        }
    }

    /** Envía una lectura anómala: "range" fuera del rango físico, "spike" con salto brusco. */
    public void injectReading(Variable v, String kind, long now, Channel ch, EventLog log) {
        Packet p = produce(now);
        double value;
        if ("range".equals(kind)) {
            value = v == Variable.PH ? 14.7 : v.physMax() * 1.6 + 1;
        } else {
            value = round3(truth.get(v) + bias.get(v) + v.spikeLimit() * 2.5);
        }
        p.setRaw(v, value);
        send(p, ch, now, log);
    }

    public void setStuck(Variable v, boolean frozen) {
        if (frozen) {
            stuck.add(v);
        } else {
            stuck.remove(v);
        }
    }

    public boolean isStuck(Variable v) {
        return stuck.contains(v);
    }

    // ------------------------------------------------------------------ calibración

    public Calibration.Result calibrate(Variable v, double ref1, double read1, double ref2, double read2, long now) {
        Calibration.Result r = Calibration.twoPoint(ref1, read1, ref2, read2, now);
        if (r.ok()) {
            cal.put(v, r.calibration());
            validator.resetBaseline(v);
        }
        return r;
    }

    public void resetCalibration(Variable v) {
        cal.put(v, Calibration.factory());
        validator.resetBaseline(v);
    }

    // ------------------------------------------------------------------ consulta

    public String id() {
        return id;
    }

    public String farmId() {
        return farmId;
    }

    public String lote() {
        return lote;
    }

    public boolean isOnline() {
        return online;
    }

    public int queued() {
        return buffer.size();
    }

    public int dropped() {
        return dropped;
    }

    public long lastReceived() {
        return lastRecv;
    }

    public Calibration calibration(Variable v) {
        return cal.get(v);
    }

    public Optional<Validator.LastValid> lastValid(Variable v) {
        return validator.lastValid(v);
    }

    public boolean hasAllValid() {
        return validator.hasAllValid();
    }

    public List<ReadingRecord> history() {
        return Collections.unmodifiableList(hist);
    }

    /** Variables descartadas entre los últimos 8 registros (para explicar al usuario). */
    public List<VarReading> recentDiscards(Variable v) {
        List<VarReading> out = new ArrayList<>();
        int from = Math.max(0, hist.size() - 8);
        for (ReadingRecord r : hist.subList(from, hist.size())) {
            VarReading x = r.get(v);
            if (x != null && !x.ok()) {
                out.add(x);
            }
        }
        return out;
    }

    public int discardedCount() {
        int n = 0;
        for (ReadingRecord r : hist) {
            for (Variable v : Variable.values()) {
                if (!r.get(v).ok()) {
                    n++;
                }
            }
        }
        return n;
    }

    /** Fija el valor real del terreno (usado por las pruebas de calibración). */
    public void setTruth(Variable v, double value) {
        base.put(v, value);
        truth.put(v, value);
    }

    public void setBias(Variable v, double value) {
        bias.put(v, value);
    }
}
