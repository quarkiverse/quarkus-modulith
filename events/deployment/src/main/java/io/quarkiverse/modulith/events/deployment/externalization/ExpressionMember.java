package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.List;

/**
 * A property read or a method call in an expression chain.
 *
 * @param name the property or method name
 * @param call whether it is a method call, written with parentheses
 * @param nullSafe whether it is reached with the safe navigation operator {@code ?.}, so that it evaluates to
 *        {@code null} when the value it is accessed on is {@code null}
 * @param arguments the arguments of a method call
 */
record ExpressionMember(String name, boolean call, boolean nullSafe, List<ExpressionNode> arguments) {

    ExpressionMember {
        arguments = List.copyOf(arguments);
    }

    static ExpressionMember property(String name) {
        return new ExpressionMember(name, false, false, List.of());
    }

    static ExpressionMember call(String name, List<? extends ExpressionNode> arguments) {
        return new ExpressionMember(name, true, false, List.copyOf(arguments));
    }

    /**
     * @return the same member, reached with the safe navigation operator
     */
    ExpressionMember safely() {
        return new ExpressionMember(name, call, true, arguments);
    }
}
