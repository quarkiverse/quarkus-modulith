package io.quarkiverse.modulith.core.par.wildcards.named;

import io.quarkiverse.modulith.core.par.wildcards.store.Store;
import io.quarkiverse.modulith.core.par.wildcards.store.api.StoreApi;
import io.quarkiverse.modulith.core.par.wildcards.store.internal.Secret;
import io.quarkiverse.modulith.core.par.wildcards.store.spi.StoreSpi;

public class Named {

    StoreApi api;
    StoreSpi spi;
    Store store;
    Secret secret;
}
