package co.iagro.assistant;

import java.util.List;

/** Respuesta final entregada al usuario, con su origen y el tiempo que tardó (CA6). */
public record AssistantResponse(List<String> paragraphs, List<String> used, boolean blocked,
                                String source, String note, long millis, AssistantContext context) {
}
