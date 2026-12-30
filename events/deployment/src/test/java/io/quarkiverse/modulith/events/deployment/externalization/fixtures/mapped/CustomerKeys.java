package io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;

@Named("customerKeys")
@ApplicationScoped
public class CustomerKeys {

    public String of(CustomerRegistered event) {
        return "key-" + event.customer().id();
    }
}
