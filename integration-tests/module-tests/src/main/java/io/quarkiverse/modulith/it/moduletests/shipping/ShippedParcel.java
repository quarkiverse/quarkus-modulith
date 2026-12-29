package io.quarkiverse.modulith.it.moduletests.shipping;

import jakarta.persistence.Entity;

import io.quarkiverse.modulith.it.moduletests.shared.BaseEntity;

@Entity
public class ShippedParcel extends BaseEntity {

    private String label;

    protected ShippedParcel() {
    }

    public ShippedParcel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
