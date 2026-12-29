package io.quarkiverse.modulith.it.eventsjsonb.fulfillment;

import jakarta.inject.Inject;

import io.quarkiverse.modulith.ApplicationModuleListener;
import io.quarkiverse.modulith.it.eventsjsonb.orders.OrderPlaced;
import io.quarkiverse.modulith.it.eventsjsonb.orders.PaymentReceived;
import io.quarkiverse.modulith.it.eventsjsonb.orders.ShipmentEvent;

public class FulfillmentListeners {

    public static final String ON_ORDER_PLACED = "fulfillment.on-order-placed";

    @Inject
    Deliveries deliveries;

    @ApplicationModuleListener(id = ON_ORDER_PLACED)
    void on(OrderPlaced event) {
        deliveries.accept(event);
    }

    @ApplicationModuleListener(id = "fulfillment.on-payment-received")
    void on(PaymentReceived event) {
        deliveries.accept(event);
    }

    /**
     * Takes the supertype, the registry stores and reads back the concrete class.
     */
    @ApplicationModuleListener(id = "fulfillment.on-shipment")
    void on(ShipmentEvent event) {
        deliveries.accept(event);
    }
}
