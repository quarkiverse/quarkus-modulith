package io.quarkiverse.modulith.deployment.moduletest;

import static java.util.Objects.nonNull;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.microprofile.config.spi.ConfigSource;

/**
 * What the build knows about the entity packages of the default persistence unit of Hibernate ORM when
 * {@code ApplicationModuleTestProfile} restricted them.
 *
 * @param configured the packages in effect, which the profile set
 * @param hidden the settings of the application the profile could not see before the build and now hides, described
 *        for the failure message
 */
record EntityPackages(List<String> configured, List<String> hidden) {

    private static final String NAMED_PERSISTENCE_UNIT = "quarkus.hibernate-orm.\"";

    /**
     * Finds the settings the packages of the profile must not replace: other values of the packages and named
     * persistence units, in any configuration source, for the active configuration profiles.
     *
     * @param sources all the configuration sources of the build
     * @param profiles the active configuration profiles
     * @param configured the packages in effect
     */
    static EntityPackages of(Iterable<ConfigSource> sources, List<String> profiles, List<String> configured) {
        List<String> prefixes = Stream.concat(Stream.of(""), profiles.stream().map(it -> "%" + it + ".")).toList();
        List<String> hidden = stream(sources).flatMap(source -> Stream.concat(
                prefixes.stream().map(it -> it + ModuleTests.ENTITY_PACKAGES)
                        .filter(it -> differs(source.getValue(it), configured)),
                source.getPropertyNames().stream()
                        .filter(name -> prefixes.stream().anyMatch(it -> name.startsWith(it + NAMED_PERSISTENCE_UNIT)))
                        .sorted())
                .map(it -> it + " (" + source.getName() + ")"))
                .distinct().toList();
        return new EntityPackages(configured, hidden);
    }

    private static boolean differs(String value, List<String> configured) {
        return nonNull(value) && !value.isBlank()
                && !Arrays.stream(value.split(",")).map(String::trim).toList().equals(configured);
    }

    private static Stream<ConfigSource> stream(Iterable<ConfigSource> sources) {
        Stream.Builder<ConfigSource> builder = Stream.builder();
        sources.forEach(builder);
        return builder.build();
    }
}
