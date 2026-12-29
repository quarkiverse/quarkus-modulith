package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Reads the inside of one expression, between <code>{</code> or {@code #{} and <code>}</code>: one value, or several
 * joined with {@code +}. A value is quoted text or a chain of member accesses that starts at the event or at a named
 * bean. In Spring's notation a chain may leave the event out, as in {@code #{customer.id}}.
 */
final class ExpressionReader {

    private static final String SPRING_THIS = "#this";
    private static final String SPRING_ROOT = "#root";
    private static final String QUARKUS_EVENT = "event";
    private static final String QUARKUS_INJECT = "inject:";
    private static final String SAFE_NAVIGATION = "?.";
    /**
     * Words of the Spring Expression Language that are not properties of the event.
     */
    private static final Set<String> RESERVED = Set.of("null", "true", "false", "new");

    private final String source;
    private final String text;
    private final boolean spring;
    private int position;

    ExpressionReader(String source, String text, boolean spring) {
        this.source = source;
        this.text = text;
        this.spring = spring;
    }

    /**
     * @return the value the expression consists of
     */
    ExpressionNode readExpression() {
        ExpressionNode expression = readOperands(true);
        skipWhitespace();
        if (position < text.length()) {
            throw unsupported("unexpected '" + text.substring(position) + "'");
        }
        return expression;
    }

    private ExpressionNode readOperands(boolean beansAllowed) {
        List<ExpressionNode> operands = new ArrayList<>();
        do {
            operands.add(readOperand(beansAllowed));
        } while (consume('+'));
        return operands.size() == 1 ? operands.get(0) : new Concatenation(operands);
    }

    private ExpressionNode readOperand(boolean beansAllowed) {
        return peek('\'') || peek('"') ? readText() : readChain(beansAllowed);
    }

    /**
     * Reads quoted text. As in the Spring Expression Language, a doubled quote stands for the quote itself.
     */
    private TextLiteral readText() {
        char quote = text.charAt(position++);
        StringBuilder value = new StringBuilder();
        while (position < text.length()) {
            char character = text.charAt(position++);
            if (character != quote) {
                value.append(character);
            } else if (position < text.length() && text.charAt(position) == quote) {
                value.append(quote);
                position++;
            } else {
                return new TextLiteral(value.toString());
            }
        }
        throw unsupported("quoted text has no closing " + quote);
    }

    private ExpressionChain readChain(boolean beansAllowed) {
        skipWhitespace();
        String beanName = "";
        List<ExpressionMember> members = new ArrayList<>();
        String bean = spring ? "@" : QUARKUS_INJECT;
        if (text.startsWith(bean, position)) {
            if (!beansAllowed) {
                throw unsupported("method arguments must be the event, one of its properties or quoted text");
            }
            position += bean.length();
            beanName = readName();
        } else if (!spring) {
            if (!readName().equals(QUARKUS_EVENT)) {
                throw unsupported("an expression starts with event or inject:bean");
            }
        } else if (text.startsWith(SPRING_THIS, position) || text.startsWith(SPRING_ROOT, position)) {
            position += SPRING_THIS.length();
        } else if (peek('#')) {
            throw unsupported("the only variables are #this and #root");
        } else {
            members.add(readEventMember());
        }
        while (true) {
            boolean nullSafe = consumeSafeNavigation();
            if (!nullSafe && !consume('.')) {
                break;
            }
            ExpressionMember member = readMember(!beanName.isEmpty() && members.isEmpty());
            members.add(nullSafe ? member.safely() : member);
        }
        if (!beanName.isEmpty() && members.isEmpty()) {
            throw unsupported("the bean " + beanName + " must be followed by a method call");
        }
        return new ExpressionChain(beanName, members);
    }

    /**
     * Reads the first member of a chain that leaves the event out, as in {@code #{id}} or {@code #{getId()}}.
     */
    private ExpressionMember readEventMember() {
        ExpressionMember member = readMember(false);
        if (RESERVED.contains(member.name())) {
            throw unsupported(member.name() + " is not supported, the only literals are quoted texts");
        }
        return member;
    }

    private ExpressionMember readMember(boolean beanMethod) {
        String name = readName();
        if (!peek('(')) {
            if (beanMethod) {
                throw unsupported("the bean must be followed by a method call, not by the property " + name);
            }
            return ExpressionMember.property(name);
        }
        position++;
        List<ExpressionNode> arguments = new ArrayList<>();
        if (peek(')')) {
            position++;
        } else {
            do {
                arguments.add(readOperands(false));
            } while (consume(','));
            if (!consume(')')) {
                throw unsupported("a method call has no closing )");
            }
        }
        if (!beanMethod && !arguments.isEmpty()) {
            throw unsupported("only methods of beans take arguments, " + name + " is called on the event");
        }
        return ExpressionMember.call(name, arguments);
    }

    private String readName() {
        skipWhitespace();
        int start = position;
        while (position < text.length() && isNamePart(text.charAt(position), position == start)) {
            position++;
        }
        if (start == position) {
            throw unsupported("a name is expected at '" + text.substring(start) + "'");
        }
        return text.substring(start, position);
    }

    private static boolean isNamePart(char character, boolean first) {
        return first ? Character.isJavaIdentifierStart(character) : Character.isJavaIdentifierPart(character);
    }

    private boolean consumeSafeNavigation() {
        skipWhitespace();
        boolean found = text.startsWith(SAFE_NAVIGATION, position);
        if (found) {
            position += SAFE_NAVIGATION.length();
        }
        return found;
    }

    private boolean peek(char expected) {
        skipWhitespace();
        return position < text.length() && text.charAt(position) == expected;
    }

    private boolean consume(char expected) {
        boolean found = peek(expected);
        if (found) {
            position++;
        }
        return found;
    }

    private void skipWhitespace() {
        while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
            position++;
        }
    }

    private RoutingExpressionException unsupported(String reason) {
        return RoutingExpressionParser.unsupported(source, reason);
    }
}
