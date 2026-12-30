package io.quarkiverse.modulith.events.deployment.guard;

import io.quarkiverse.modulith.ApplicationModuleListener;

public class GuardListeners {

    @ApplicationModuleListener
    void on(Invoiced event) {
    }

    @ApplicationModuleListener
    void on(Notice event) {
    }
}
