package io.quarkiverse.modulith.events.externalization.impl;

import java.util.Arrays;

import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkiverse.modulith.events.externalization.runtime.FanOutTransport;
import io.quarkus.arc.Arc;
import io.quarkus.arc.ArcContainer;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

/**
 * Creates the {@link FanOutTransport} of an application with several transports. The build resolves the transport
 * beans and hands over their identifiers.
 */
public class FanOutTransportCreator implements BeanCreator<EventExternalizationTransport> {

    /**
     * The parameter that carries the identifiers of the transport beans, in the order events are handed to them.
     */
    public static final String TRANSPORTS = "transports";

    @Override
    public EventExternalizationTransport create(SyntheticCreationalContext<EventExternalizationTransport> context) {
        ArcContainer container = Arc.container();
        return new FanOutTransport(Arrays.stream((String[]) context.getParams().get(TRANSPORTS))
                .map(identifier -> container.<EventExternalizationTransport> bean(identifier))
                .map(bean -> container.instance(bean).get())
                .toList());
    }
}
