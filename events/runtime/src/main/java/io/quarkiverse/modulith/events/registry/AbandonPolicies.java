package io.quarkiverse.modulith.events.registry;

import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.jboss.logging.Logger;

import io.quarkiverse.modulith.events.AbandonPolicy;
import io.quarkiverse.modulith.events.AbandonPolicy.Decision;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.config.EventsConfig;
import io.quarkus.arc.All;

/**
 * Decides whether the registry gives up on a publication, like Spring Modulith's {@code AbandonPolicies}: the
 * application's {@link AbandonPolicy} beans in priority order, the first decision other than
 * {@link Decision#DEFAULT} counting, and after them
 * {@code quarkus.modulith.events.resubmission.abandon-after-attempts}.
 * <p>
 * A policy that throws does not decide for the others: the publication is retained, and the failure is logged at WARN
 * the first time a policy class fails and at DEBUG afterwards.
 */
@Singleton
public class AbandonPolicies {

    static final String LIMIT_KEY = "quarkus.modulith.events.resubmission.abandon-after-attempts";
    static final int DISABLED = -1;
    private static final Logger LOG = Logger.getLogger(AbandonPolicies.class);

    @Inject
    @All
    List<AbandonPolicy> policyBeans;

    @Inject
    EventsConfig config;

    List<AbandonPolicy> policies = List.of();
    OptionalInt limit = OptionalInt.empty();
    final Set<String> failing = ConcurrentHashMap.newKeySet();

    /**
     * For CDI.
     */
    public AbandonPolicies() {
    }

    /**
     * Policies outside CDI, for a registry built with its constructor.
     *
     * @param policies the policies, asked in this order
     * @param abandonAfterAttempts the attempt limit as configured: empty or {@code -1} for none
     * @throws IllegalArgumentException for a limit that is neither positive nor {@code -1}
     */
    public AbandonPolicies(List<AbandonPolicy> policies, OptionalInt abandonAfterAttempts) {
        this.policies = List.copyOf(policies);
        this.limit = limit(abandonAfterAttempts);
    }

    /**
     * ArC hands the beans over ordered by priority, highest first.
     */
    @PostConstruct
    void init() {
        policies = List.copyOf(policyBeans);
        limit = limit(config.resubmission().abandonAfterAttempts());
    }

    /**
     * @return whether anything can abandon a publication: a policy or an attempt limit. When not, the registry
     *         records failures without reading the publication
     */
    public boolean isActive() {
        return !policies.isEmpty() || limit.isPresent();
    }

    /**
     * @return these policies with the given one in place of the policy beans, and the same attempt limit
     */
    public AbandonPolicies withPolicy(AbandonPolicy policy) {
        return new AbandonPolicies(List.of(policy), limit);
    }

    /**
     * @return whether the registry gives up on the publication. Never on one that was not delivered yet: a policy
     *         decides about failures, it does not keep a new publication from its first delivery
     */
    public boolean shouldAbandon(EventPublication publication) {
        if (publication.getStatus() == Status.PUBLISHED && publication.getCompletionAttempts() == 0) {
            return false;
        }
        for (AbandonPolicy policy : policies) {
            Decision decision = decide(policy, publication);
            if (decision == Decision.ABANDON) {
                return true;
            }
            if (decision == Decision.RETAIN) {
                return false;
            }
        }
        return limit.isPresent() && publication.getCompletionAttempts() >= limit.getAsInt();
    }

    private Decision decide(AbandonPolicy policy, EventPublication publication) {
        try {
            return policy.shouldAbandon(publication);
        } catch (RuntimeException e) {
            String name = policy.getClass().getName();
            if (failing.add(name)) {
                LOG.warnf(e, "Abandon policy %s failed for event publication %s, which is retained. Logging its further"
                        + " failures at DEBUG", name, publication.getIdentifier());
            } else {
                LOG.debugf(e, "Abandon policy %s failed again for event publication %s", name,
                        publication.getIdentifier());
            }
            return Decision.RETAIN;
        }
    }

    /**
     * @return the attempt limit in effect, empty when the property is not set or {@code -1}, Spring Modulith's
     *         default for "never"
     * @throws IllegalArgumentException for zero and for negative values other than {@code -1}, with which every
     *         publication would be abandoned before its first delivery
     */
    public static OptionalInt limit(OptionalInt configured) {
        if (configured.isEmpty() || configured.getAsInt() == DISABLED) {
            return OptionalInt.empty();
        }
        if (configured.getAsInt() < 1) {
            throw new IllegalArgumentException(LIMIT_KEY + " must be at least 1, or -1 to never abandon, got "
                    + configured.getAsInt());
        }
        return configured;
    }
}
