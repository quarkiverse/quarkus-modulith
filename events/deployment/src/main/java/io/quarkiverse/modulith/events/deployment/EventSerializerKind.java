package io.quarkiverse.modulith.events.deployment;

import io.quarkus.deployment.Capability;

/**
 * The JSON library behind the default {@code EventSerializer} bean.
 */
public enum EventSerializerKind {

    /**
     * Jackson when {@code quarkus-jackson} is part of the application, otherwise JSON-B when {@code quarkus-jsonb} is.
     */
    AUTO("", "", ""),

    /**
     * The application's Jackson {@code JsonMapper}.
     */
    JACKSON("io.quarkiverse.modulith.events.jackson.JacksonEventSerializer", Capability.JACKSON, "quarkus-jackson"),

    /**
     * The application's JSON-B {@code Jsonb}.
     */
    JSONB("io.quarkiverse.modulith.events.jsonb.JsonbEventSerializer", Capability.JSONB, "quarkus-jsonb");

    private final String beanClass;
    private final String capability;
    private final String extension;

    EventSerializerKind(String beanClass, String capability, String extension) {
        this.beanClass = beanClass;
        this.capability = capability;
        this.extension = extension;
    }

    /**
     * @return the serializer bean class, by name: the class links against a library that may be missing
     */
    String beanClass() {
        return beanClass;
    }

    String capability() {
        return capability;
    }

    /**
     * @return the artifactId of the Quarkus extension that brings the library
     */
    String extension() {
        return extension;
    }
}
