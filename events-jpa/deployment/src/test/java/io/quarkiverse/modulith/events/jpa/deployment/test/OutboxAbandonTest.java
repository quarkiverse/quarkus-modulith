package io.quarkiverse.modulith.events.jpa.deployment.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.AbandonedEventPublications;
import io.quarkiverse.modulith.events.CompletedEventPublications;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.jpa.deployment.rejected.ParcelService;
import io.quarkiverse.modulith.events.jpa.deployment.rejected.RejectingTransport;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The outbox drain records in the table that it gave up on a publication, and no later run sends it again.
 */
public class OutboxAbandonTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(ParcelService.class.getPackage()))
            .withConfigurationResource("application-h2.properties")
            .overrideConfigKey("quarkus.modulith.base-package", ParcelService.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.events.externalization.mode", "outbox")
            .overrideConfigKey("quarkus.modulith.events.resubmission.abandon-after-attempts", "1")
            .overrideConfigKey("quarkus.http.test-port", "0");

    @Inject
    ParcelService parcels;

    @Inject
    RejectingTransport transport;

    @Inject
    AbandonedEventPublications abandoned;

    @Inject
    CompletedEventPublications completed;

    @Inject
    EventPublicationRepository repository;

    @Test
    void marksTheRejectedPublicationAbandonedAndSendsItOnce() {
        // act
        parcels.send("oversized");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(
                () -> assertThat(transport.targets).containsExactly("parcels::oversized"));
        parcels.send("p-2");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(completed.findAll()).hasSize(1));
        parcels.send("p-3");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(completed.findAll()).hasSize(2));

        // assert
        assertThat(transport.targets).containsExactly("parcels::oversized", "parcels::p-2", "parcels::p-3");
        assertThat(abandoned.findAll()).singleElement().satisfies(publication -> {
            assertThat(publication.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(publication.getCompletionAttempts()).isEqualTo(1);
            assertThat(publication.getCompletionDate()).isPresent();
        });
        assertThat(QuarkusTransaction.requiringNew().call(() -> repository.countByStatus(Status.ABANDONED)))
                .isEqualTo(1);
        assertThat(QuarkusTransaction.requiringNew().call(() -> repository.countByStatus(Status.FAILED))).isZero();
    }
}
