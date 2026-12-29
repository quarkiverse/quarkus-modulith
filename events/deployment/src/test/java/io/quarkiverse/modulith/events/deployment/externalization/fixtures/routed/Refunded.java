package io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed;

@Topic("refunds::{event.missing}")
public record Refunded(String id) {
}
