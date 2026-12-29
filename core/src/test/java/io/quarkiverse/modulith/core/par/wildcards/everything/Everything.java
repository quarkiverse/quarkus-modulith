package io.quarkiverse.modulith.core.par.wildcards.everything;

import io.quarkiverse.modulith.core.par.wildcards.kernel.Kernel;
import io.quarkiverse.modulith.core.par.wildcards.plain.Plain;
import io.quarkiverse.modulith.core.par.wildcards.store.Store;
import io.quarkiverse.modulith.core.par.wildcards.store.api.StoreApi;
import io.quarkiverse.modulith.core.par.wildcards.store.internal.Secret;
import io.quarkiverse.modulith.core.par.wildcards.store.spi.StoreSpi;

public class Everything {

    StoreApi api;
    StoreSpi spi;
    Store store;
    Secret secret;
    Plain plain;
    Kernel kernel;
}
