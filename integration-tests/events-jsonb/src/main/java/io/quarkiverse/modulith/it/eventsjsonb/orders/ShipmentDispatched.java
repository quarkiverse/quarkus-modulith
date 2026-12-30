package io.quarkiverse.modulith.it.eventsjsonb.orders;

public class ShipmentDispatched extends ShipmentEvent {

    private String carrier;

    public String getCarrier() {
        return carrier;
    }

    public void setCarrier(String carrier) {
        this.carrier = carrier;
    }

    @Override
    public String toString() {
        return "ShipmentDispatched[orderId=" + getOrderId() + ", carrier=" + carrier + "]";
    }
}
