package co.iagro.assistant;

/** Contrato de un modelo de lenguaje externo. Permite sustituir Gemini por otro o por un doble de prueba. */
public interface LlmClient {
    /** Envía el prompt y devuelve el texto generado. Lanza excepción si falla o expira. */
    String ask(String prompt) throws Exception;
}
