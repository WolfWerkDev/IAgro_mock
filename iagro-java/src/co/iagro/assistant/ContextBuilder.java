package co.iagro.assistant;

import co.iagro.assistant.AssistantContext.NodeContext;
import co.iagro.assistant.AssistantContext.State;
import co.iagro.assistant.AssistantContext.VarContext;
import co.iagro.iot.SensorNode;
import co.iagro.iot.Validator;
import co.iagro.model.Crop;
import co.iagro.model.Variable;
import co.iagro.util.Fmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Construye el contexto del asistente y su representación en texto para el modelo. */
public final class ContextBuilder {
    private ContextBuilder() {
    }

    public static AssistantContext build(List<SensorNode> nodes, Crop crop, long now, long freshMs) {
        List<NodeContext> list = new ArrayList<>();
        for (SensorNode n : nodes) {
            List<VarContext> vars = new ArrayList<>();
            for (Variable v : Variable.values()) {
                Optional<Validator.LastValid> lv = n.lastValid(v);
                if (lv.isEmpty()) {
                    vars.add(new VarContext(v, State.NONE, 0, 0, null));
                    continue;
                }
                long age = now - lv.get().ts();
                State st = age <= freshMs ? State.FRESH : State.STALE;
                vars.add(new VarContext(v, st, lv.get().value(), age, crop.range(v).classify(lv.get().value())));
            }
            list.add(new NodeContext(n, vars));
        }
        return new AssistantContext(crop, freshMs, now, list);
    }

    /** Texto que se envía al modelo de lenguaje y que también se muestra al usuario. */
    public static String toText(AssistantContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("Cultivo: ").append(ctx.crop().name()).append(". Rangos de referencia: ");
        List<String> r = new ArrayList<>();
        for (Variable v : Variable.values()) {
            r.add(v.displayName() + " " + ctx.crop().range(v).text(v));
        }
        sb.append(String.join("; ", r)).append(".\n");
        sb.append("Ventana de vigencia de datos: ").append(Math.round(ctx.freshMs() / 1000.0)).append(" s.\n");
        for (NodeContext x : ctx.nodes()) {
            sb.append("\n").append(x.node().id()).append(" (").append(x.node().lote()).append(") · ")
                    .append(x.node().isOnline() ? "en línea" : "SIN CONEXIÓN").append("\n");
            for (VarContext z : x.vars()) {
                if (z.state() == State.NONE) {
                    sb.append("  - ").append(z.variable().displayName()).append(": sin lecturas válidas\n");
                } else {
                    sb.append("  - ").append(z.variable().displayName()).append(": ")
                            .append(z.variable().format(z.value())).append(" ").append(z.variable().unit())
                            .append(" (").append(Fmt.ago(z.age())).append(")")
                            .append(z.state() == State.STALE ? "  [DESACTUALIZADA, no se usa]" : "").append("\n");
                }
            }
        }
        return sb.toString();
    }
}
