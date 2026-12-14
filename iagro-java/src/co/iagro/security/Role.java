package co.iagro.security;

/** Roles del sistema y permisos asociados. */
public enum Role {
    ADMINISTRADOR("Administrador"),
    AGRICULTOR("Agricultor");

    /** Funciones protegidas por rol. */
    public enum Feature { ADMIN, MONITOR, ASSISTANT }

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Solo el administrador accede a Administración y al Simulador. */
    public boolean can(Feature f) {
        return f != Feature.ADMIN || this == ADMINISTRADOR;
    }
}
