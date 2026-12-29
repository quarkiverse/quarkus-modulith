package io.quarkiverse.modulith.core.par.jmolecules.sales;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

@AggregateRoot
public class Order {
    @Identity
    Long id;

    public OrderCreated create() {
        return OrderCreated.of(this);
    }

    public OrderPaid pay() {
        return new OrderPaid();
    }

    public OrderCancelled cancel() {
        return new OrderCancelled();
    }

    public OrderArchived archive() {
        return new OrderArchived();
    }

    public OrderRefunded refund() {
        return new OrderRefunded();
    }
}
