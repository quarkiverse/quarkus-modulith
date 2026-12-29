package io.quarkiverse.modulith.it.moduletests.audit;

import jakarta.persistence.Entity;

import io.quarkiverse.modulith.it.moduletests.shared.BaseEntity;

@Entity
public class AuditEntry extends BaseEntity {

    private String entry;

    protected AuditEntry() {
    }

    public AuditEntry(String entry) {
        this.entry = entry;
    }

    public String getEntry() {
        return entry;
    }
}
