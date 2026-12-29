package io.quarkiverse.modulith.core.par.boot.payment;

import io.quarkiverse.modulith.core.par.boot.catalog.api.Product;
import io.quarkiverse.modulith.core.par.boot.catalog.internal.Stock;
import io.quarkiverse.modulith.core.par.boot.kernel.Money;
import io.quarkiverse.modulith.core.parextra.extra.Extra;

public class Payment {
    Product product;
    Stock stock;
    Money amount;
    Extra extra;
}
