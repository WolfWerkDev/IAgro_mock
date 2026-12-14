package co.iagro.model;

/** Finca monitoreada: tiene un cultivo y una ubicación descriptiva. */
public record Farm(String id, String name, String cropId, String place) {
}
