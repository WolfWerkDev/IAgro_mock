package co.iagro.model;

import java.util.EnumMap;
import java.util.Map;

/** Registro histórico de una medición completa ya procesada por el servicio de ingesta. */
public class ReadingRecord {
    private final long ts;
    private final long received;
    private final boolean late;
    private final Map<Variable, VarReading> values = new EnumMap<>(Variable.class);

    public ReadingRecord(long ts, long received, boolean late) {
        this.ts = ts;
        this.received = received;
        this.late = late;
    }

    public void put(Variable v, VarReading r) {
        values.put(v, r);
    }

    public VarReading get(Variable v) {
        return values.get(v);
    }

    public long ts() {
        return ts;
    }

    public long received() {
        return received;
    }

    public boolean isLate() {
        return late;
    }
}
