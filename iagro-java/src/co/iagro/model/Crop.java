package co.iagro.model;

import java.util.EnumMap;
import java.util.Map;

/** Cultivo con sus rangos de referencia por variable (editables por el administrador). */
public class Crop {
    private final String id;
    private final String name;
    private final Map<Variable, Range> ranges = new EnumMap<>(Variable.class);

    public Crop(String id, String name) {
        this.id = id;
        this.name = name;
    }

    /** Permite encadenar: new Crop(...).with(HUM, 60, 80).with(...). */
    public Crop with(Variable v, double min, double max) {
        ranges.put(v, new Range(min, max));
        return this;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Range range(Variable v) {
        return ranges.get(v);
    }

    public void setRange(Variable v, Range r) {
        ranges.put(v, r);
    }
}
