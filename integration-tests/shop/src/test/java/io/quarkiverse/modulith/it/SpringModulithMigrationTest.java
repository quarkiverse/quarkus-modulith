package io.quarkiverse.modulith.it;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.events.jdbc.SpringModulithWriter;

import io.quarkiverse.modulith.events.AbandonPolicy;
import io.quarkiverse.modulith.events.AbandonedEventPublications;
import io.quarkiverse.modulith.events.CompletedEventPublications;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.FailedEventPublications;
import io.quarkiverse.modulith.events.IncompleteEventPublications;
import io.quarkiverse.modulith.events.ResubmissionOptions;
import io.quarkiverse.modulith.it.order.events.OrderPlaced;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
public class SpringModulithMigrationTest {

    @Inject
    DataSource dataSource;

    @Inject
    IncompleteEventPublications incomplete;

    @Inject
    FailedEventPublications failed;

    @Inject
    CompletedEventPublications completed;

    @Inject
    AbandonedEventPublications abandoned;

    @Test
    void readsAndResubmitsAPublicationWrittenBySpringModulith() {
        // arrange
        OrderPlaced event = new OrderPlaced("spring-1", "sku-1", 1);
        List<UUID> written = SpringModulithWriter.store(dataSource, event, List.of("notification.order-confirmation"));

        // act
        List<EventPublication> read = incomplete.findIncompletePublications().stream()
                .filter(p -> p.getIdentifier().equals(written.get(0))).toList();
        int submitted = incomplete.resubmitIncompletePublications(p -> p.getIdentifier().equals(written.get(0)));

        // assert
        assertThat(read).singleElement().satisfies(p -> {
            assertThat(p.getListenerId()).isEqualTo("notification.order-confirmation");
            assertThat(p.getEventType()).isEqualTo(OrderPlaced.class.getName());
            assertThat(p.getEvent()).isEqualTo(event);
            assertThat(p.getStatus()).isEqualTo(Status.PUBLISHED);
            assertThat(p.getCompletionAttempts()).as("Spring Modulith 2.2.0 stores new publications with one attempt")
                    .isEqualTo(1);
        });
        assertThat(submitted).isEqualTo(1);
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            given().get("/notifications/spring-1").then().body(equalTo("true"));
            assertThat(SpringModulithWriter.describe(dataSource))
                    .contains("notification.order-confirmation=COMPLETED");
        });
    }

    @Test
    void takesAPublicationSpringModulithAbandonedAsAbandoned() {
        // arrange
        OrderPlaced event = new OrderPlaced("spring-abandoned-1", "sku-1", 1);
        UUID id = SpringModulithWriter.storeAbandoned(dataSource, event, "notification.order-confirmation");

        // act
        List<EventPublication> found = abandoned.findAll().stream().filter(p -> p.getIdentifier().equals(id)).toList();
        boolean amongCompleted = completed.findAll().stream().anyMatch(p -> p.getIdentifier().equals(id));
        boolean amongIncomplete = incomplete.findIncompletePublications().stream()
                .anyMatch(p -> p.getIdentifier().equals(id));
        int submitted = incomplete.resubmitIncompletePublications(p -> p.getIdentifier().equals(id));
        int submittedAsFailed = failed.resubmit(ResubmissionOptions.defaults()
                .withFilter(p -> p.getIdentifier().equals(id)));
        int deletedAsCompleted = completed.deletePublications(p -> p.getIdentifier().equals(id));

        // assert
        assertThat(found).singleElement().satisfies(p -> {
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getEvent()).isEqualTo(event);
            assertThat(p.getListenerId()).isEqualTo("notification.order-confirmation");
            assertThat(p.getCompletionDate()).as("the instant Spring Modulith abandoned it").isPresent();
        });
        assertThat(amongCompleted).isFalse();
        assertThat(amongIncomplete).isFalse();
        assertThat(submitted).isZero();
        assertThat(submittedAsFailed).isZero();
        assertThat(deletedAsCompleted).isZero();
        given().get("/notifications/spring-abandoned-1").then().body(equalTo("false"));
        assertThat(SpringModulithWriter.findByStatus(dataSource, "ABANDONED")).contains(id);
    }

    @Test
    void springModulithTakesAPublicationAbandonedHereAsAbandoned() {
        // arrange
        OrderPlaced event = new OrderPlaced("quarkus-abandoned-1", "sku-1", 1);
        UUID id = SpringModulithWriter.storeFailed(dataSource, event, "notification.order-confirmation");

        // act
        int abandonedHere = failed.applyAbandonPolicy(
                p -> p.getIdentifier().equals(id) ? AbandonPolicy.Decision.ABANDON : AbandonPolicy.Decision.RETAIN);

        // assert
        assertThat(abandonedHere).isEqualTo(1);
        assertThat(SpringModulithWriter.findByStatus(dataSource, "ABANDONED")).contains(id);
        assertThat(SpringModulithWriter.findCompleted(dataSource)).doesNotContain(id);
        assertThat(SpringModulithWriter.findIncomplete(dataSource)).doesNotContain(id);
        assertThat(abandoned.findAll()).extracting(EventPublication::getIdentifier).contains(id);
        assertThat(abandoned.deletePublications(p -> p.getIdentifier().equals(id))).isEqualTo(1);
        assertThat(SpringModulithWriter.findByStatus(dataSource, "ABANDONED")).doesNotContain(id);
    }
}
