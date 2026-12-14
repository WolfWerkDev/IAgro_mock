package co.iagro.model;

/** Posición de una lectura frente al rango de referencia del cultivo. */
public enum Level {
    LOW("Bajo"),
    OK("En rango"),
    HIGH("Alto");

    private final String label;

    Level(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
