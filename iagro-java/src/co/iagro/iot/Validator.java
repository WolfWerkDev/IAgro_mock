package co.iagro.iot;

import co.iagro.model.Calibration;
import co.iagro.model.EventLog;
import co.iagro.model.Packet;
import co.iagro.model.ReadingRecord;
import co.iagro.model.VarReading;
import co.iagro.model.Variable;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Servicio de validación de lecturas (riesgo R3). Aplica la calibración y descarta
 * lecturas fuera del rango físico del sensor, con salto brusco respecto de la última
 * lectura válida, o con el valor congelado durante STUCK_N lecturas idénticas.
 * Se instancia una vez por nodo porque conserva el estado de cada variable.
 */
public class Validator {
    /** Lecturas idénticas consecutivas que se consideran sensor congelado. */
    public static final int STUCK_N = 6;

    public record LastValid(double value, long ts) {
    }

    private static final class Run {
        Double last;
        int count;
        int spike;
    }

    private final Map<Variable, Run> runs = new EnumMap<>(Variable.class);
    private final Map<Variable, LastValid> lastValid = new EnumMap<>(Variable.class);

    public Validator() {
        for (Variable v : Variable.values()) {
            runs.put(v, new Run());
        }
    }

    public ReadingRecord validate(String nodeId, Packet pkt, Map<Variable, Calibration> cal,
                                  long now, EventLog log) {
        ReadingRecord rec = new ReadingRecord(pkt.ts(), now, pkt.isLate());
        for (Variable v : Variable.values()) {
            double raw = pkt.raw(v);
            double val = cal.get(v).apply(raw);
            Run run = runs.get(v);
            String reason = null;

            if (!Double.isFinite(val) || val < v.physMin() || val > v.physMax()) {
                reason = "fuera del rango del sensor";
            } else {
                LastValid lv = lastValid.get(v);
                if (lv != null && Math.abs(val - lv.value()) > v.spikeLimit()) {
                    run.spike++;
                    if (run.spike < 3) {
                        reason = "salto brusco";
                    } else {
                        run.spike = 0; // tres saltos seguidos: se acepta como cambio real de nivel
                    }
                } else {
                    run.spike = 0;
                }
            }

            if (run.last != null && run.last == raw) {
                run.count++;
            } else {
                run.last = raw;
                run.count = 1;
            }
            if (reason == null && run.count >= STUCK_N) {
                reason = "valor congelado";
            }

            rec.put(v, new VarReading(raw, val, reason == null, reason));
            if (reason == null) {
                lastValid.put(v, new LastValid(val, pkt.ts()));
            } else if (log != null) {
                log.add(EventLog.Kind.BAD, nodeId + " · " + v.displayName() + ": lectura "
                        + v.format(val) + " descartada (" + reason + ").", now);
            }
        }
        return rec;
    }

    public Optional<LastValid> lastValid(Variable v) {
        return Optional.ofNullable(lastValid.get(v));
    }

    /** Tras recalibrar se olvida la referencia anterior para no comparar contra otra escala. */
    public void resetBaseline(Variable v) {
        runs.get(v).spike = 0;
        lastValid.remove(v);
    }

    public boolean hasAllValid() {
        return lastValid.size() == Variable.values().length;
    }
}
