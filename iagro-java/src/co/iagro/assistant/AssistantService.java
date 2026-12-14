package co.iagro.assistant;

import co.iagro.iot.SensorNode;
import co.iagro.model.Crop;
import java.util.Arrays;
import java.util.List;

/**
 * Orquesta el asistente: arma el contexto, responde con el motor local y, si hay un modelo
 * configurado y datos vigentes, consulta al modelo. Si el modelo falla, se conserva la
 * respuesta local. Con datos obsoletos el modelo nunca se consulta (riesgo R2 e IA-1).
 */
public class AssistantService {
    private final LocalAssistant local = new LocalAssistant();
    private LlmClient llm;
    private int modelCalls;

    public AssistantService(LlmClient llm) {
        this.llm = llm;
    }

    public void setLlm(LlmClient llm) {
        this.llm = llm;
    }

    public int modelCalls() {
        return modelCalls;
    }

    public AssistantResponse respond(String question, List<SensorNode> nodes, Crop crop, long now, long freshMs) {
        long t0 = System.nanoTime();
        AssistantContext ctx = ContextBuilder.build(nodes, crop, now, freshMs);
        Answer a = local.answer(question, ctx);
        List<String> paras = a.paragraphs();
        String source = "motor local";
        String note = "";
        if (!a.blocked() && llm != null) {
            try {
                modelCalls++;
                String text = llm.ask(prompt(question, ctx));
                paras = Arrays.asList(text.split("\\n{2,}"));
                source = "Gemini Flash";
            } catch (Exception e) {
                note = "No se pudo consultar el modelo (" + e.getMessage() + "); se muestra la respuesta del motor local.";
            }
        }
        long ms = Math.round((System.nanoTime() - t0) / 1_000_000.0);
        return new AssistantResponse(paras, a.used(), a.blocked(), source, note, ms, ctx);
    }

    private static String prompt(String question, AssistantContext ctx) {
        return "Eres el asistente agronómico de IAgro. Responde en español, en máximo 120 palabras. "
                + "Usa SOLO las lecturas indicadas; si faltan o están desactualizadas, dilo. "
                + "No des dosis ni diagnósticos definitivos y recuerda que es apoyo informativo.\n\n"
                + ContextBuilder.toText(ctx) + "\n\nPregunta del usuario: " + question;
    }
}
