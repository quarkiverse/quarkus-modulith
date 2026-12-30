package io.quarkiverse.modulith.it.springcompat.billing;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import io.quarkiverse.modulith.it.springcompat.common.time.Clock;

/**
 * The API of the billing module.
 */
@ApplicationScoped
public class BillingService {

    @Inject
    Clock clock;

    @Inject
    Event<InvoiceIssued> issued;

    public void issue(String number) {
        issued.fire(new InvoiceIssued(number));
    }

    public String name() {
        return "billing";
    }
}
