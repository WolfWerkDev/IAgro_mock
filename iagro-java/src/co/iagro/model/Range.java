package co.iagro.model;

import co.iagro.util.Fmt;

/** Rango de referencia [min, max] de una variable para un cultivo. */
public record Range(double min, double max) {

    public Level classify(double x) {
        if (x < min) {
            return Level.LOW;
        }
        return x > max ? Level.HIGH : Level.OK;
    }

    /** Texto "60–80 %" con la unidad de la variable. */
    public String text(Variable v) {
        return (Fmt.plain(min) + "–" + Fmt.plain(max) + " " + v.unit()).trim();
    }
}
