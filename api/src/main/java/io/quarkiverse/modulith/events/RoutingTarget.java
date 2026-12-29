package io.quarkiverse.modulith.events;

import java.util.Objects;
import java.util.Optional;

/**
 * Where an externalized event goes: a target, such as a topic, and an optional key, such as a Kafka record key. Like
 * Spring Modulith's {@code RoutingTarget}, written {@code target} or {@code target::key}.
 * <p>
 * Either part may be an expression evaluated against the event, which Quarkus Modulith compiles at build time when it
 * is declared in {@link Externalized}. An expression part starts with {@code #{} (Spring's form, for example
 * {@code #{#this.getLastname()}}) or with <code>{</code> (Quarkus' form, for example <code>{event.lastname}</code>).
 * <p>
 * A key computed from event data is not a declaration: set it with {@link #withLiteralKey(String)}, so that it is sent
 * as it is whatever it starts with.
 */
public final class RoutingTarget {

    static final String SEPARATOR = "::";
    private static final String SPRING_EXPRESSION_PREFIX = "#{";
    private static final String EXPRESSION_PREFIX = "{";

    private final String target;
    private final String key;
    /**
     * Whether the key is sent as it is although it reads like an expression. Never set for other keys, so that two
     * targets with the same text and the same meaning are equal.
     */
    private final boolean literalKey;

    private RoutingTarget(String target, String key, boolean literalKey) {
        if (Objects.isNull(target) || target.isBlank()) {
            throw new IllegalArgumentException("Routing target must not be blank");
        }
        this.target = target.trim();
        this.key = Objects.isNull(key) ? null : key.trim();
        this.literalKey = literalKey && isExpression(this.key);
    }

    /**
     * @return a routing target without key
     */
    public static RoutingTarget forTarget(String target) {
        return new RoutingTarget(target, null, false);
    }

    /**
     * Reads {@code target} or {@code target::key}. The target must not be blank, see {@link ParsedRoutingTarget} for
     * declarations that leave it to a fallback.
     */
    public static RoutingTarget parse(String value) {
        return ParsedRoutingTarget.parse(Objects.requireNonNull(value, "value")).toRoutingTarget();
    }

    /**
     * @return a copy with the given key, which is an expression when it starts with {@code #{} or <code>{</code>
     */
    public RoutingTarget andKey(String key) {
        return new RoutingTarget(target, Objects.requireNonNull(key, "key"), false);
    }

    /**
     * @return a copy without key
     */
    public RoutingTarget withoutKey() {
        return new RoutingTarget(target, null, false);
    }

    /**
     * @return a copy with the given key, which is an expression when it starts with {@code #{} or <code>{</code>, or
     *         without key when it is {@code null}
     */
    public RoutingTarget withKey(String key) {
        return new RoutingTarget(target, key, false);
    }

    /**
     * For keys computed from event data, such as an identifier or a JSON document: the key is never evaluated as an
     * expression, also when it starts with {@code #{} or <code>{</code>. Like every key, it is trimmed.
     *
     * @return a copy with the given key taken literally, or without key when it is {@code null}
     *
     * @since 2.2.0
     */
    public RoutingTarget withLiteralKey(String key) {
        return new RoutingTarget(target, key, true);
    }

    /**
     * @return a copy with the key of the other target, literal when it is literal there
     */
    RoutingTarget withKeyOf(RoutingTarget other) {
        return new RoutingTarget(target, other.key, other.literalKey);
    }

    public String getTarget() {
        return target;
    }

    public Optional<String> getKey() {
        return Optional.ofNullable(key);
    }

    /**
     * @return whether the key is an expression evaluated against the event, {@code false} for a key set with
     *         {@link #withLiteralKey(String)}
     */
    public boolean hasKeyExpression() {
        return !literalKey && isExpression(key);
    }

    /**
     * @return whether the target or the key is an expression evaluated against the event
     */
    public boolean hasExpression() {
        return hasKeyExpression() || isExpression(target);
    }

    /**
     * @return whether the value is an expression, that is, it starts with {@code #{} or <code>{</code>; {@code false}
     *         for {@code null}
     */
    public static boolean isExpression(String value) {
        return Objects.nonNull(value)
                && (value.startsWith(SPRING_EXPRESSION_PREFIX) || value.startsWith(EXPRESSION_PREFIX));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RoutingTarget that && target.equals(that.target) && Objects.equals(key, that.key)
                && literalKey == that.literalKey;
    }

    @Override
    public int hashCode() {
        return Objects.hash(target, key, literalKey);
    }

    @Override
    public String toString() {
        return Objects.isNull(key) ? target : target + SEPARATOR + key;
    }
}
