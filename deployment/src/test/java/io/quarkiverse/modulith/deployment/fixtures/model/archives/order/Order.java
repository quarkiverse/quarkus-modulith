package io.quarkiverse.modulith.deployment.fixtures.model.archives.order;

import io.quarkiverse.modulith.deployment.fixtures.model.archives.library.Library;
import io.quarkiverse.modulith.deployment.fixtures.model.archives.library.internal.Shelf;

/**
 * Lives in the root archive and refers to a module of another application archive.
 */
public class Order {

    Library library;
    Shelf shelf;
}
