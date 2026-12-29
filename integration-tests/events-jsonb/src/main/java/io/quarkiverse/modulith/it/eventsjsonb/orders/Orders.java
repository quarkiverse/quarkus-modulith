package io.quarkiverse.modulith.it.eventsjsonb.orders;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

/**
 * Publishes the events of an order inside a transaction, so the registry stores a publication per listener.
 */
@ApplicationScoped
public class Orders {

    @Inject
    Event<Object> events;

    @Transactional
    public void place(String orderId) {
        events.fire(new OrderPlaced(orderId, new Customer("Ada", new Address("Main St 1", "Recife")),
                List.of(new OrderLine("book", 2), new OrderLine("pen", 1)), OrderStatus.PLACED,
                Instant.parse("2026-11-16T13:00:05Z"), LocalDate.of(2026, 11, 20), Duration.ofHours(4),
                new BigDecimal("42.50"), Optional.of("leave at the door")));
    }

    @Transactional
    public void pay(String orderId) {
        events.fire(new PaymentReceived(orderId, new BigDecimal("42.50")));
    }

    @Transactional
    public void dispatch(String orderId) {
        ShipmentDispatched dispatched = new ShipmentDispatched();
        dispatched.setOrderId(orderId);
        dispatched.setCarrier("post");
        events.fire(dispatched);
    }

    @Transactional
    public void deliver(String orderId) {
        ShipmentDelivered delivered = new ShipmentDelivered();
        delivered.setOrderId(orderId);
        delivered.setDeliveredAt(LocalDateTime.of(2026, 11, 20, 9, 30));
        events.fire(delivered);
    }
}
