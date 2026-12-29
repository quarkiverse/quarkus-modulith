package io.quarkiverse.modulith.events.deployment.externalization.fixtures.literal;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.EventExternalizationConfiguration;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderCancelled;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;

public class LiteralKeyConfiguration {

    public static final String SHOP = "io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop";

    /**
     * Keys computed from the events: a JSON document, and an identifier that reads like Spring's expression form.
     */
    @Produces
    @Singleton
    EventExternalizationConfiguration configuration() {
        return EventExternalizationConfiguration.defaults(SHOP)
                .routeKey(OrderPlaced.class, order -> "{\"order\":\"" + order.id() + "\"}")
                .routeKey(OrderCancelled.class, order -> "#{" + order.id() + "}")
                .build();
    }
}
