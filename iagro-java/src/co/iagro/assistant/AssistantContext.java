package co.iagro.assistant;

import co.iagro.iot.SensorNode;
import co.iagro.model.Crop;
import co.iagro.model.Level;
import co.iagro.model.Variable;
import java.util.List;

/**
 * Datos que recibe el asistente: por cada nodo y variable, la última lectura válida,
 * su antigüedad y si sigue vigente. Es la protección contra datos obsoletos.
 */
public class AssistantContext {

    public enum State { NONE, FRESH, STALE }

    public record VarContext(Variable variable, State state, double value, long age, Level level) {
    }

    public record NodeContext(SensorNode node, List<VarContext> vars) {
        public VarContext get(Variable v) {
            return vars.stream().filter(x -> x.variable() == v).findFirst().orElseThrow();
        }

        public VarContext fresh(Variable v) {
            VarContext c = get(v);
            return c.state() == State.FRESH ? c : null;
        }
    }

    private final Crop crop;
    private final long freshMs;
    private final long now;
    private final List<NodeContext> nodes;

    AssistantContext(Crop crop, long freshMs, long now, List<NodeContext> nodes) {
        this.crop = crop;
        this.freshMs = freshMs;
        this.now = now;
        this.nodes = nodes;
    }

    /** Cantidad de lecturas vigentes disponibles; con cero el asistente no responde. */
    public int usable() {
        return (int) nodes.stream().flatMap(n -> n.vars().stream()).filter(v -> v.state() == State.FRESH).count();
    }

    public Crop crop() {
        return crop;
    }

    public long freshMs() {
        return freshMs;
    }

    public long now() {
        return now;
    }

    public List<NodeContext> nodes() {
        return nodes;
    }
}
