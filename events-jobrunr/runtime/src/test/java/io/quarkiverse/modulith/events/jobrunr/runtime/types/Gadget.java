package io.quarkiverse.modulith.events.jobrunr.runtime.types;

/**
 * A class that is no event of the application and does something as soon as it is initialized.
 */
public class Gadget {

    static {
        Initialization.record(Gadget.class.getName());
    }
}
