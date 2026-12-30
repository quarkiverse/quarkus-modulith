package io.quarkiverse.modulith.events.deployment.externalization.fixtures.routing.audit;

import io.quarkiverse.modulith.events.Externalized;

@Externalized("#{@keys.of(#this)?.length()}-weights::#{parcel?.weight}")
public record Weighed(Parcel parcel) {
}
