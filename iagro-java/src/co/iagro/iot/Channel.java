package co.iagro.iot;

import co.iagro.model.Packet;
import java.util.Random;

/**
 * Canal de comunicación nodo-servidor (en el sistema real, WebSocket sobre Wi-Fi).
 * Pierde un porcentaje configurable de intentos de envío y lleva las estadísticas
 * usadas para verificar el criterio CA3.
 */
public class Channel {
    private double loss;
    private final Random rnd;
    private int generated;
    private int delivered;
    private int direct;
    private int retransmitted;
    private int dropped;
    private int attempts;

    public Channel(double loss, Random rnd) {
        this.loss = loss;
        this.rnd = rnd;
    }

    /**
     * Intenta entregar el paquete. Un paquete nuevo tiene dos intentos; uno ya
     * retransmitido, uno por ciclo. Devuelve true si llegó al servidor.
     */
    boolean transmit(Packet p) {
        int tries = p.isLate() ? 1 : 2;
        for (int i = 0; i < tries; i++) {
            attempts++;
            if (rnd.nextDouble() >= loss) {
                return true;
            }
        }
        return false;
    }

    void registerGenerated() {
        generated++;
    }

    void registerDropped() {
        dropped++;
    }

    void registerDelivery(boolean wasLate) {
        delivered++;
        if (wasLate) {
            retransmitted++;
        } else {
            direct++;
        }
    }

    public void setLoss(double loss) {
        this.loss = loss;
    }

    public double loss() {
        return loss;
    }

    public int generated() {
        return generated;
    }

    public int delivered() {
        return delivered;
    }

    public int direct() {
        return direct;
    }

    public int retransmitted() {
        return retransmitted;
    }

    public int dropped() {
        return dropped;
    }

    public int attempts() {
        return attempts;
    }

    /** Porcentaje de mediciones perdidas definitivamente (descartadas por cola llena). */
    public double droppedPercent() {
        return generated == 0 ? 0 : dropped * 100.0 / generated;
    }
}
