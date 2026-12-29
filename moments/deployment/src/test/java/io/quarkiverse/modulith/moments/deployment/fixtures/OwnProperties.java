package io.quarkiverse.modulith.moments.deployment.fixtures;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.moments.support.Granularity;
import io.quarkiverse.modulith.moments.support.MomentsProperties;

/**
 * An application that already produced its own properties before the extension had a bean of that type.
 */
public class OwnProperties {

    @Produces
    @Singleton
    MomentsProperties properties() {
        return MomentsProperties.defaults().withGranularity(Granularity.DAYS);
    }
}
