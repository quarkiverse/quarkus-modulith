package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses routing expressions. Two notations are accepted and mean the same: Quarkus' <code>{event.lastname}</code>
 * and <code>{inject:keys.of(event)}</code>, and the subset of the Spring Expression Language Spring Modulith users
 * write, {@code #{#this.getLastname()}}, {@code #{lastname}} and {@code #{@keys.of(#this)}}. Both know the safe
 * navigation operator {@code ?.}, quoted text and {@code +} to join values into one text. Expressions may be mixed
 * with literal text. Anything else fails the build.
 */
final class RoutingExpressionParser {

    static final String SUPPORTED_FORMS = "supported forms are {event}, {event.property}, {event.method()},"
            + " {inject:bean.method(event)} and Spring's #{#this}, #{#this.property}, #{#this.method()}, #{property},"
            + " #{method()}, #{@bean.method(#this)}, in both notations with ?. for values that may be null, 'quoted"
            + " text' as a value or method argument, and + to join values into one text";

    private RoutingExpressionParser() {
    }

    /**
     * @param source an expression part of a routing target, such as <code>{event.id}</code> or
     *        {@code orders-#{#this.region}}
     * @throws RoutingExpressionException if the expression uses an unsupported form
     */
    static ExpressionTemplate parse(String source) {
        List<TemplateSegment> segments = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        int position = 0;
        while (position < source.length()) {
            boolean spring = source.startsWith("#{", position);
            if (spring || source.charAt(position) == '{') {
                int start = position + (spring ? 2 : 1);
                int end = endOf(source, start);
                if (end < 0) {
                    throw unsupported(source, "an expression has no closing }");
                }
                addLiteral(segments, literal);
                ExpressionReader reader = new ExpressionReader(source, source.substring(start, end), spring);
                segments.add(new ExpressionSegment(reader.readExpression()));
                position = end + 1;
            } else {
                literal.append(source.charAt(position));
                position++;
            }
        }
        addLiteral(segments, literal);
        return new ExpressionTemplate(source, segments);
    }

    /**
     * @return the position of the <code>}</code> that closes the expression starting at the given position, skipping
     *         quoted text, or -1
     */
    private static int endOf(String source, int start) {
        char quote = 0;
        for (int position = start; position < source.length(); position++) {
            char character = source.charAt(position);
            if (quote != 0) {
                quote = character == quote ? 0 : quote;
            } else if (character == '\'' || character == '"') {
                quote = character;
            } else if (character == '}') {
                return position;
            }
        }
        return -1;
    }

    private static void addLiteral(List<TemplateSegment> segments, StringBuilder literal) {
        if (!literal.isEmpty()) {
            segments.add(new LiteralSegment(literal.toString()));
            literal.setLength(0);
        }
    }

    static RoutingExpressionException unsupported(String source, String reason) {
        return new RoutingExpressionException(
                "Unsupported routing expression '" + source + "': " + reason + "; " + SUPPORTED_FORMS);
    }
}
