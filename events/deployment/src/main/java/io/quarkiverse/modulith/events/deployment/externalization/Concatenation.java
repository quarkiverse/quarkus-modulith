package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.List;

/**
 * Values joined with {@code +} into one text, such as {@code #this.region + '-' + #this.id}.
 *
 * @param operands the values, at least two, in order
 */
record Concatenation(List<ExpressionNode> operands) implements ExpressionNode {

    Concatenation {
        operands = List.copyOf(operands);
    }
}
