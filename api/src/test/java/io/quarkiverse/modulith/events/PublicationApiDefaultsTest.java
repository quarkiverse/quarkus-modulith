package io.quarkiverse.modulith.events;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

/**
 * The methods added in 2.2.0 are default methods, so that an implementation written against 2.1.0 still compiles. Such
 * an implementation says that only the registry implements them.
 */
class PublicationApiDefaultsTest {

    private final FailedEventPublications failed = options -> 0;
    private final AbandonedEventPublications abandoned = new AbandonedEventPublications() {

        @Override
        public List<EventPublication> findAll() {
            return List.of();
        }

        @Override
        public int deletePublications(Predicate<EventPublication> filter) {
            return 0;
        }
    };

    @Test
    void anImplementationOfFailedPublicationsFromBeforeAbandonPoliciesDoesNotApplyThem() {
        // act & assert
        assertThatThrownBy(failed::applyAbandonPolicy).isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("Abandon policies are applied by the event publication registry");
        assertThatThrownBy(() -> failed.applyAbandonPolicy(publication -> AbandonPolicy.Decision.ABANDON))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("Abandon policies are applied by the event publication registry");
    }

    @Test
    void anImplementationOfAbandonedPublicationsFromBeforeDeletionByAgeDoesNotDeleteByAge() {
        // act & assert
        assertThatThrownBy(() -> abandoned.deletePublicationsOlderThan(Duration.ofDays(1)))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("Deleting abandoned publications by age is implemented by the event publication registry");
    }
}
