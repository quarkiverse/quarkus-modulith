package io.quarkiverse.modulith.it.eventsjsonb.orders;

import java.math.BigDecimal;
import java.util.Objects;

import jakarta.json.bind.annotation.JsonbCreator;
import jakarta.json.bind.annotation.JsonbProperty;

/**
 * A class whose fields are only set by its constructor. JSON-B needs {@code @JsonbCreator} to read it back, unlike
 * Jackson, which finds the constructor itself.
 */
public class PaymentReceived {

    private final String orderId;
    private final BigDecimal amount;

    @JsonbCreator
    public PaymentReceived(@JsonbProperty("orderId") String orderId, @JsonbProperty("amount") BigDecimal amount) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.amount = Objects.requireNonNull(amount, "amount");
    }

    public String getOrderId() {
        return orderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    @Override
    public String toString() {
        return "PaymentReceived[orderId=" + orderId + ", amount=" + amount + "]";
    }
}
