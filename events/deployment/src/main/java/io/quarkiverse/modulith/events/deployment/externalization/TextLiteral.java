package io.quarkiverse.modulith.events.deployment.externalization;

/**
 * Quoted text in a routing expression, such as {@code 'orders'}.
 *
 * @param text the text, without the quotes
 */
record TextLiteral(String text) implements ExpressionNode {
}
