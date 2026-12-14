package co.iagro.util;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Utilidades de formato de texto y tiempo (equivalentes a fmt, ago, norm y T del prototipo web). */
public final class Fmt {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private Fmt() {
    }

    /** Número con d decimales y punto decimal. */
    public static String num(double x, int d) {
        return String.format(Locale.US, "%." + d + "f", x);
    }

    /** Número sin ceros sobrantes (60.0 se muestra como 60). */
    public static String plain(double x) {
        return x == Math.rint(x) ? Long.toString((long) x) : Double.toString(x);
    }

    /** Antigüedad legible: "ahora", "hace 12 s", "hace 3 min". */
    public static String ago(long ms) {
        if (ms < 1500) {
            return "ahora";
        }
        long s = Math.round(ms / 1000.0);
        if (s < 90) {
            return "hace " + s + " s";
        }
        long m = Math.round(s / 60.0);
        if (m < 90) {
            return "hace " + m + " min";
        }
        return "hace " + Math.round(m / 60.0) + " h";
    }

    /** Minúsculas y sin tildes, para comparar el texto de las consultas. */
    public static String norm(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Hora local HH:mm:ss de una marca de tiempo en milisegundos. */
    public static String time(long ts) {
        return LocalTime.ofInstant(Instant.ofEpochMilli(ts), ZoneId.systemDefault()).format(HORA);
    }
}
