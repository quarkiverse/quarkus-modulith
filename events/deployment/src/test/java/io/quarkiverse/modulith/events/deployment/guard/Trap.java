package io.quarkiverse.modulith.events.deployment.guard;

/**
 * A class no listener takes, whose static initializer stands for the side effects of a class an attacker names in a
 * stored publication.
 */
public class Trap {

    static {
        TrapProbe.INITIALIZED.set(true);
    }
}
