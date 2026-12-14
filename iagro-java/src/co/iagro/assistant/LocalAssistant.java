package co.iagro.assistant;

import co.iagro.assistant.AssistantContext.NodeContext;
import co.iagro.assistant.AssistantContext.State;
import co.iagro.assistant.AssistantContext.VarContext;
import co.iagro.model.Crop;
import co.iagro.model.Level;
import co.iagro.model.VarReading;
import co.iagro.model.Variable;
import co.iagro.util.Fmt;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Motor local de reglas. Interpreta la intención de la consulta (riego, pH, salinidad,
 * temperatura, fertilización o resumen) y responde solo con lecturas vigentes y válidas.
 * No emite dosis ni diagnósticos definitivos.
 */
public class LocalAssistant {

    private enum Intent { RESUMEN, HUM, PH, SAL, TEMP, FERT }

    private static final Map<Variable, Map<Level, String>> ADVICE = new EnumMap<>(Variable.class);

    static {
        ADVICE.put(Variable.HUM, Map.of(
                Level.LOW, "está por debajo del rango objetivo. Es un indicio de suelo seco: verifique en campo (tacto a la profundidad de raíces) y valore programar un riego.",
                Level.OK, "está dentro del rango objetivo. Este sensor no indica necesidad inmediata de riego.",
                Level.HIGH, "está por encima del rango objetivo. Evite regar por ahora y revise el drenaje para prevenir exceso de agua."));
        ADVICE.put(Variable.PH, Map.of(
                Level.LOW, "es ácido para este cultivo. Confirme con un análisis de suelo antes de aplicar enmiendas; la dosis la define un técnico.",
                Level.OK, "está dentro del rango objetivo.",
                Level.HIGH, "es alto para este cultivo. Confirme con análisis de suelo antes de corregir; el pH alto puede reducir la disponibilidad de algunos nutrientes."));
        ADVICE.put(Variable.SAL, Map.of(
                Level.LOW, "es bajo.",
                Level.OK, "está dentro del rango tolerado.",
                Level.HIGH, "supera lo tolerado por este cultivo. Revise la calidad del agua de riego y la fertilización, y confirme con una medición de laboratorio."));
        ADVICE.put(Variable.TEMP, Map.of(
                Level.LOW, "está por debajo del rango. Vigile riesgo de frío en el cultivo.",
                Level.OK, "está dentro del rango.",
                Level.HIGH, "está por encima del rango. El calor aumenta la demanda de agua; vigile la humedad del suelo."));
    }

    private static boolean has(String t, String... words) {
        for (String w : words) {
            if (t.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static Intent detect(String t) {
        if (has(t, "riego", "regar", "agua", "humed", "seco", "mojad")) return Intent.HUM;
        if (has(t, "ph", "acid", "cal ", "encalar", "alcalin")) return Intent.PH;
        if (has(t, "sal", "conductiv", "ce ")) return Intent.SAL;
        if (has(t, "temperat", "calor", "frio", "helada", "clima")) return Intent.TEMP;
        if (has(t, "fertiliz", "abono", "nutri", "urea", "npk")) return Intent.FERT;
        return Intent.RESUMEN;
    }

    /** Mensaje de rechazo cuando no hay ninguna lectura vigente (protección IA-1). */
    private static List<String> refusal(AssistantContext ctx) {
        List<String> items = new ArrayList<>();
        for (NodeContext x : ctx.nodes()) {
            long last = Long.MAX_VALUE;
            for (VarContext z : x.vars()) {
                if (z.state() != State.NONE) {
                    last = Math.min(last, z.age());
                }
            }
            items.add(x.node().id() + " (" + (x.node().isOnline() ? "en línea" : "sin conexión") + "): "
                    + (last != Long.MAX_VALUE ? "última lectura válida " + Fmt.ago(last) : "sin lecturas válidas"));
        }
        long secs = Math.round(ctx.freshMs() / 1000.0);
        return List.of(
                "**No emito recomendaciones porque no hay lecturas vigentes y válidas.** Los datos tienen más de "
                        + secs + " s de antigüedad o fueron descartados, y una recomendación basada en ellos podría no reflejar el estado actual del cultivo.",
                String.join(" · ", items),
                "Revise la conexión del nodo. Si perdió la señal, guarda las mediciones y las reenvía al reconectarse; cuando lleguen datos nuevos podré responder.");
    }

    public Answer answer(String question, AssistantContext ctx) {
        List<String> paras = new ArrayList<>();
        List<String> used = new ArrayList<>();
        if (ctx.usable() == 0) {
            return new Answer(refusal(ctx), used, true);
        }
        String t = Fmt.norm(question);
        Intent intent = detect(t);
        Crop crop = ctx.crop();

        List<Variable> focus = new ArrayList<>();
        if (intent == Intent.FERT) {
            focus.add(Variable.PH);
            focus.add(Variable.SAL);
        } else if (intent == Intent.RESUMEN) {
            focus.addAll(List.of(Variable.values()));
        } else {
            focus.add(Variable.valueOf(intent.name()));
        }
        boolean listing = intent == Intent.RESUMEN || intent == Intent.FERT;

        for (NodeContext x : ctx.nodes()) {
            List<String> parts = new ArrayList<>();
            for (Variable k : focus) {
                VarContext z = x.fresh(k);
                if (z == null) {
                    continue;
                }
                used.add(usedText(x, z));
                String obj = "objetivo " + crop.range(k).text(k);
                String val = (k.displayName() + " " + k.format(z.value()) + " " + k.unit()).trim();
                if (listing) {
                    parts.add(val + " (" + z.level().label().toLowerCase() + "; " + obj + ")");
                } else {
                    parts.add(val + " " + ADVICE.get(k).get(z.level()) + " (" + obj + ")");
                }
            }
            if (intent == Intent.HUM) {
                VarContext tz = x.fresh(Variable.TEMP);
                if (tz != null && tz.level() == Level.HIGH) {
                    used.add(usedText(x, tz));
                    parts.add("La temperatura (" + Variable.TEMP.format(tz.value())
                            + " °C) es alta, lo que aumenta la demanda de agua.");
                }
            }
            String head = "**" + x.node().id() + " (" + x.node().lote() + "):** ";
            if (!parts.isEmpty()) {
                paras.add(head + (listing ? String.join("; ", parts) + "." : String.join(" ", parts)));
            } else {
                List<String> names = new ArrayList<>();
                focus.forEach(k -> names.add(k.displayName().toLowerCase()));
                paras.add(head + "no tengo datos vigentes de " + String.join(" ni de ", names)
                        + ", por eso no opino sobre este punto.");
            }
        }
        if (intent == Intent.FERT) {
            paras.add("No emito dosis de fertilizante: requieren análisis de suelo y la variedad del cultivo. "
                    + "El pH y la salinidad actuales sirven como contexto para ese análisis.");
        }

        // Aclaraciones sobre la calidad de los datos
        List<String> gaps = new ArrayList<>();
        List<String> disc = new ArrayList<>();
        for (NodeContext x : ctx.nodes()) {
            for (Variable k : focus) {
                VarContext z = x.get(k);
                if (z.state() == State.STALE) {
                    gaps.add(x.node().id() + " " + k.displayName() + " (última válida " + Fmt.ago(z.age()) + ")");
                } else if (z.state() == State.NONE) {
                    gaps.add(x.node().id() + " " + k.displayName() + " (sin lecturas)");
                }
                List<VarReading> d = x.node().recentDiscards(k);
                if (!d.isEmpty()) {
                    disc.add(x.node().id() + " " + k.displayName() + ": " + d.size()
                            + " lectura(s) descartada(s) por «" + d.get(d.size() - 1).reason() + "»");
                }
            }
        }
        if (!gaps.isEmpty()) {
            paras.add("Sin datos vigentes, excluidos de esta respuesta: " + String.join("; ", gaps) + ".");
        }
        if (!disc.isEmpty()) {
            paras.add("Lecturas recientes descartadas por validación y no utilizadas: " + String.join("; ", disc) + ".");
        }
        if (intent == Intent.RESUMEN && !has(t, "resumen", "estado", "como")) {
            paras.add(0, "Puedo orientarle sobre riego, pH, salinidad, temperatura o fertilización. Este es el estado actual:");
        }
        paras.add("Es un apoyo informativo basado en las lecturas del sensor. Contraste con la observación en campo y, si es necesario, con asesoría técnica.");
        return new Answer(paras, used, false);
    }

    private static String usedText(NodeContext x, VarContext z) {
        Variable v = z.variable();
        return x.node().id() + " · " + v.displayName() + ": " + (v.format(z.value()) + " " + v.unit()).trim()
                + " (" + Fmt.ago(z.age()) + ")";
    }
}
