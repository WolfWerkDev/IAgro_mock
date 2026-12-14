package co.iagro.model;

import co.iagro.util.Fmt;

/**
 * Variables ambientales que mide cada nodo. Cada una conoce su unidad, su rango físico
 * (fuera de él la lectura es imposible), el salto máximo plausible entre lecturas
 * consecutivas y el ruido típico del sensor simulado.
 */
public enum Variable {
    HUM("Humedad del suelo", "%", 0, 0, 100, 15, 0.8),
    TEMP("Temperatura", "°C", 1, 0, 50, 5, 0.25),
    PH("pH del suelo", "", 2, 3, 9.5, 1, 0.02),
    SAL("Salinidad (CE)", "dS/m", 2, 0, 8, 1, 0.03);

    private final String displayName;
    private final String unit;
    private final int decimals;
    private final double physMin;
    private final double physMax;
    private final double spikeLimit;
    private final double noise;

    Variable(String displayName, String unit, int decimals, double physMin, double physMax,
             double spikeLimit, double noise) {
        this.displayName = displayName;
        this.unit = unit;
        this.decimals = decimals;
        this.physMin = physMin;
        this.physMax = physMax;
        this.spikeLimit = spikeLimit;
        this.noise = noise;
    }

    public String displayName() {
        return displayName;
    }

    public String unit() {
        return unit;
    }

    public int decimals() {
        return decimals;
    }

    public double physMin() {
        return physMin;
    }

    public double physMax() {
        return physMax;
    }

    public double spikeLimit() {
        return spikeLimit;
    }

    public double noise() {
        return noise;
    }

    /** Valor con los decimales propios de la variable. */
    public String format(double value) {
        return Fmt.num(value, decimals);
    }
}
