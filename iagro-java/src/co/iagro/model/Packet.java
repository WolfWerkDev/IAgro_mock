package co.iagro.model;

import java.util.EnumMap;
import java.util.Map;

/**
 * Medición cruda que viaja del nodo al servidor. El indicador "late" marca los paquetes
 * que no pudieron entregarse al primer intento y se retransmiten después.
 */
public class Packet {
    private final String nodeId;
    private final long ts;
    private final Map<Variable, Double> raw = new EnumMap<>(Variable.class);
    private boolean late;

    public Packet(String nodeId, long ts) {
        this.nodeId = nodeId;
        this.ts = ts;
    }

    public String nodeId() {
        return nodeId;
    }

    public long ts() {
        return ts;
    }

    public double raw(Variable v) {
        return raw.get(v);
    }

    public void setRaw(Variable v, double value) {
        raw.put(v, value);
    }

    public boolean isLate() {
        return late;
    }

    public void markLate() {
        this.late = true;
    }
}
