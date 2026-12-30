package org.springframework.modulith.events.jdbc;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.AbandonPolicy;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.core.AbandonPolicies;
import org.springframework.modulith.events.core.DefaultEventPublicationRegistry;
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.modulith.events.jackson.SpringSerializers;
import org.springframework.modulith.events.support.CompletionMode;

/**
 * Stores and reads publications with Spring Modulith 2.2.0's own registry, JDBC repository (current table structure)
 * and Jackson serializer, exactly as a Spring Modulith application sharing the table would. Lives in Spring's package
 * because the repository and its settings are package-private.
 */
public final class SpringModulithWriter {

    private SpringModulithWriter() {
    }

    public static List<UUID> store(DataSource dataSource, Object event, List<String> listenerIds) {
        return store(registry(repository(dataSource), AbandonPolicies.none()), event, listenerIds);
    }

    /**
     * Stores a publication whose listener then fails, with an {@code AbandonPolicy} that gives up at once, so Spring
     * Modulith marks it {@code ABANDONED}.
     */
    public static UUID storeAbandoned(DataSource dataSource, Object event, String listenerId) {
        DefaultEventPublicationRegistry registry = registry(repository(dataSource),
                new AbandonPolicies(List.of(publication -> AbandonPolicy.Decision.ABANDON), publication -> false));
        UUID id = store(registry, event, List.of(listenerId)).get(0);
        registry.markFailed(event, PublicationTargetIdentifier.of(listenerId));
        return id;
    }

    /**
     * Stores a publication whose listener then fails, which Spring Modulith marks {@code FAILED}.
     */
    public static UUID storeFailed(DataSource dataSource, Object event, String listenerId) {
        DefaultEventPublicationRegistry registry = registry(repository(dataSource), AbandonPolicies.none());
        UUID id = store(registry, event, List.of(listenerId)).get(0);
        registry.markFailed(event, PublicationTargetIdentifier.of(listenerId));
        return id;
    }

    /**
     * @return the identifiers of the publications Spring Modulith's repository finds with the status
     */
    public static List<UUID> findByStatus(DataSource dataSource, String status) {
        return repository(dataSource).findByStatus(EventPublication.Status.valueOf(status)).stream()
                .map(TargetEventPublication::getIdentifier).toList();
    }

    /**
     * @return the identifiers of the publications Spring Modulith's repository takes as completed
     */
    public static List<UUID> findCompleted(DataSource dataSource) {
        return repository(dataSource).findCompletedPublications().stream().map(TargetEventPublication::getIdentifier)
                .toList();
    }

    /**
     * @return the identifiers of the publications Spring Modulith's repository takes as incomplete
     */
    public static List<UUID> findIncomplete(DataSource dataSource) {
        return repository(dataSource).findIncompletePublications().stream().map(TargetEventPublication::getIdentifier)
                .toList();
    }

    /**
     * @return {@code listenerId=status} for every stored publication, ordered by listener id
     */
    public static Stream<String> describe(DataSource dataSource) {
        return new JdbcTemplate(dataSource)
                .queryForList("select listener_id, status from event_publication order by listener_id")
                .stream().map(row -> row.get("listener_id") + "=" + row.get("status"));
    }

    private static List<UUID> store(DefaultEventPublicationRegistry registry, Object event, List<String> listenerIds) {
        return registry.store(event, listenerIds.stream().map(PublicationTargetIdentifier::of)).stream()
                .map(TargetEventPublication::getIdentifier).toList();
    }

    private static DefaultEventPublicationRegistry registry(JdbcEventPublicationRepositoryV2 repository,
            AbandonPolicies policies) {
        return new DefaultEventPublicationRegistry(repository, Clock.systemUTC(), policies);
    }

    private static JdbcEventPublicationRepositoryV2 repository(DataSource dataSource) {
        JdbcRepositorySettings settings = new JdbcRepositorySettings(DatabaseType.POSTGRES, CompletionMode.UPDATE,
                new JdbcConfigurationProperties(new JdbcConfigurationProperties.SchemaInitialization(false), null, false));
        JdbcEventPublicationRepositoryV2 repository = new JdbcEventPublicationRepositoryV2(new JdbcTemplate(dataSource),
                SpringSerializers.jackson(), settings);
        repository.setBeanClassLoader(SpringModulithWriter.class.getClassLoader());
        return repository;
    }
}
