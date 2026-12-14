package co.iagro.assistant;

import java.util.List;

/**
 * Respuesta del motor local: párrafos, datos utilizados y si fue bloqueada por falta de datos vigentes.
 */
public record Answer(List<String> paragraphs, List<String> used, boolean blocked) {
}
