package io.quarkiverse.modulith.events.deployment.externalization.fixtures.routing.audit;

import io.quarkiverse.modulith.events.Externalized;

@Externalized("parcels::#{@keys.prefixed('p', id) + '/' + getWeight()}")
public record Parcel(String id, int weight) {

    public int getWeight() {
        return weight;
    }
}
