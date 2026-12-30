package io.quarkiverse.modulith.it.eventsjsonb.orders;

/**
 * The supertype a listener takes. The registry stores the concrete class of each event, so it is read back as that
 * class. A mutable bean, which JSON-B reads through its setters.
 */
public abstract class ShipmentEvent {

    private String orderId;

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }
}
