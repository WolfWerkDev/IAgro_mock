package co.iagro.model;

/**
 * Calibración lineal de un sensor: valor = crudo * ganancia + desplazamiento.
 * Es inmutable; recalibrar produce una instancia nueva.
 */
public final class Calibration {
    private static final Calibration FACTORY = new Calibration(1, 0, null);

    private final double gain;
    private final double offset;
    private final Long appliedAt;

    private Calibration(double gain, double offset, Long appliedAt) {
        this.gain = gain;
        this.offset = offset;
        this.appliedAt = appliedAt;
    }

    public static Calibration factory() {
        return FACTORY;
    }

    public double apply(double raw) {
        return raw * gain + offset;
    }

    public boolean isCalibrated() {
        return appliedAt != null;
    }

    public double gain() {
        return gain;
    }

    public double offset() {
        return offset;
    }

    public Long appliedAt() {
        return appliedAt;
    }

    /** Resultado de intentar calibrar: éxito con la nueva calibración, o mensaje de error. */
    public record Result(boolean ok, Calibration calibration, String message) {
    }

    /**
     * Calibración por dos puntos. Con las lecturas del sensor (read1, read2) frente a dos
     * patrones conocidos (ref1, ref2) calcula la recta que corrige el desvío.
     */
    public static Result twoPoint(double ref1, double read1, double ref2, double read2, long now) {
        if (read1 == read2) {
            return new Result(false, null, "Las dos lecturas del sensor deben ser distintas.");
        }
        double g = (ref2 - ref1) / (read2 - read1);
        double o = ref1 - g * read1;
        if (!Double.isFinite(g) || g <= 0.2 || g > 5) {
            return new Result(false, null,
                    "Ganancia fuera de lo razonable (" + String.format(java.util.Locale.US, "%.2f", g)
                            + "). Revise los valores.");
        }
        return new Result(true, new Calibration(g, o, now), "Calibración aplicada.");
    }
}
