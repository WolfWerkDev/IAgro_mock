package co.iagro.model;

/**
 * Resultado de procesar una variable de un paquete: valor crudo, valor calibrado y,
 * si fue descartada por la validación, la razón.
 */
public record VarReading(double raw, double value, boolean ok, String reason) {
}
