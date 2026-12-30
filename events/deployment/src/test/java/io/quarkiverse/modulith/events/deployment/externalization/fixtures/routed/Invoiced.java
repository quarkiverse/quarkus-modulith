package io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed;

@Topic("#{tenant}-invoices::#{id}")
public record Invoiced(String id, String tenant) {
}
