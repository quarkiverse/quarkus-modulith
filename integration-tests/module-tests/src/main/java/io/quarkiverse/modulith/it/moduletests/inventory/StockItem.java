package io.quarkiverse.modulith.it.moduletests.inventory;

import jakarta.persistence.Entity;

import io.quarkiverse.modulith.it.moduletests.shared.BaseEntity;

@Entity
public class StockItem extends BaseEntity {

    private String sku;

    protected StockItem() {
    }

    public StockItem(String sku) {
        this.sku = sku;
    }

    public String getSku() {
        return sku;
    }
}
