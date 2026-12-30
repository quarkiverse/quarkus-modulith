package io.quarkiverse.modulith.it.eventsjsonb.orders;

import java.time.LocalDateTime;

public class ShipmentDelivered extends ShipmentEvent {

    private LocalDateTime deliveredAt;

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    @Override
    public String toString() {
        return "ShipmentDelivered[orderId=" + getOrderId() + ", deliveredAt=" + deliveredAt + "]";
    }
}
