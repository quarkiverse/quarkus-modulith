package io.quarkiverse.modulith.events.deployment.externalization;

/**
 * A value in a routing expression: a chain of member accesses, quoted text, or a concatenation of values.
 */
sealed interface ExpressionNode permits ExpressionChain, TextLiteral, Concatenation {
}
