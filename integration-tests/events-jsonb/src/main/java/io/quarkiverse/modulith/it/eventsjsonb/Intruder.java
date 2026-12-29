package io.quarkiverse.modulith.it.eventsjsonb;

import java.util.concurrent.atomic.AtomicInteger;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * A class of the application no listener takes, standing for a class somebody with write access to the publication
 * table names in a row. Registered for reflection so that a native executable could bind it, were it not rejected.
 */
@RegisterForReflection
public class Intruder {

    /**
     * How often JSON was bound to this class.
     */
    public static final AtomicInteger BOUND = new AtomicInteger();

    private String payload;

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        BOUND.incrementAndGet();
        this.payload = payload;
    }
}
