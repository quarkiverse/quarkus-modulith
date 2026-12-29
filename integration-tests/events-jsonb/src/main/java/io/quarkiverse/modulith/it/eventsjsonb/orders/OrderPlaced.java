package io.quarkiverse.modulith.it.eventsjsonb.orders;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * A record with nested value objects, a collection, an enum and {@code java.time} values. JSON-B binds it without
 * annotations.
 */
public record OrderPlaced(String orderId, Customer customer, List<OrderLine> lines, OrderStatus status, Instant placedAt,
        LocalDate deliveryDate, Duration deliveryWindow, BigDecimal total, Optional<String> note) {
}
