package co.iagro.app;

/** Resultado de una autoprueba: identificador, nombre, si cumple y la evidencia obtenida. */
public record TestResult(String id, String name, boolean pass, String detail) {
}
