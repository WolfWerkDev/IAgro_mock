package co.iagro.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Registro de eventos del sistema (los más recientes primero, máximo 60). */
public class EventLog {
    public enum Kind { INFO, BAD }

    public record Event(Kind kind, String message, long ts) {
    }

    private static final int MAX = 60;
    private final List<Event> events = new ArrayList<>();

    public void add(Kind kind, String message, long ts) {
        events.add(0, new Event(kind, message, ts));
        if (events.size() > MAX) {
            events.remove(events.size() - 1);
        }
    }

    public void clear() {
        events.clear();
    }

    public List<Event> recent(int n) {
        return Collections.unmodifiableList(events.subList(0, Math.min(n, events.size())));
    }
}
