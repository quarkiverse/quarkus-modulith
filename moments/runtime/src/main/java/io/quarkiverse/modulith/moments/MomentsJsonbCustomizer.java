package io.quarkiverse.modulith.moments;

import jakarta.inject.Singleton;
import jakarta.json.bind.JsonbConfig;

import io.quarkiverse.modulith.moments.runtime.jsonb.MomentsJsonbAdapters;
import io.quarkus.jsonb.JsonbConfigCustomizer;

/**
 * Registers the adapters of the moment types on the application's {@code Jsonb}. Registered by the deployment module
 * when {@code quarkus-jsonb} is present. It lives in this package, and is not part of the API, because the locale of a
 * {@link WeekHasPassed} is only visible here, as in Spring Modulith.
 */
@Singleton
class MomentsJsonbCustomizer implements JsonbConfigCustomizer {

    @Override
    public void customize(JsonbConfig config) {
        config.withAdapters(MomentsJsonbAdapters.create(WeekHasPassed::getLocale));
    }
}
