package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class RoutingExpressionParserTest {

    private static final ExpressionChain EVENT = new ExpressionChain("", List.of());

    static Stream<Arguments> parsesSupportedForms() {
        ExpressionChain id = new ExpressionChain("", List.of(ExpressionMember.property("id")));
        ExpressionChain keysOfEvent = new ExpressionChain("keys",
                List.of(ExpressionMember.call("of", List.of(EVENT))));
        return Stream.of(
                Arguments.of("{event}", List.of(new ExpressionSegment(EVENT))),
                Arguments.of("#{#this}", List.of(new ExpressionSegment(EVENT))),
                Arguments.of("#{#root}", List.of(new ExpressionSegment(EVENT))),
                Arguments.of("{event.id}", List.of(new ExpressionSegment(id))),
                Arguments.of("#{#this.id}", List.of(new ExpressionSegment(id))),
                Arguments.of("#{#this.getLastname()}", List.of(new ExpressionSegment(new ExpressionChain("",
                        List.of(ExpressionMember.call("getLastname", List.of())))))),
                Arguments.of("{ event . customer . name }", List.of(new ExpressionSegment(new ExpressionChain("",
                        List.of(ExpressionMember.property("customer"), ExpressionMember.property("name")))))),
                Arguments.of("{inject:keys.of(event)}", List.of(new ExpressionSegment(keysOfEvent))),
                Arguments.of("#{@keys.of(#this)}", List.of(new ExpressionSegment(keysOfEvent))),
                Arguments.of("#{@keys.of( #this , #this.id )}", List.of(new ExpressionSegment(new ExpressionChain("keys",
                        List.of(ExpressionMember.call("of", List.of(EVENT, id))))))),
                Arguments.of("{inject:keys.next()}", List.of(new ExpressionSegment(new ExpressionChain("keys",
                        List.of(ExpressionMember.call("next", List.of())))))),
                Arguments.of("#{@keys.of(#this).trim()}", List.of(new ExpressionSegment(new ExpressionChain("keys",
                        List.of(ExpressionMember.call("of", List.of(EVENT)), ExpressionMember.call("trim", List.of())))))),
                Arguments.of("#{id}", List.of(new ExpressionSegment(id))),
                Arguments.of("#{ customer.name }", List.of(new ExpressionSegment(new ExpressionChain("",
                        List.of(ExpressionMember.property("customer"), ExpressionMember.property("name")))))),
                Arguments.of("#{getId().trim()}", List.of(new ExpressionSegment(new ExpressionChain("",
                        List.of(ExpressionMember.call("getId", List.of()),
                                ExpressionMember.call("trim", List.of())))))),
                Arguments.of("#{@keys.of(id)}", List.of(new ExpressionSegment(new ExpressionChain("keys",
                        List.of(ExpressionMember.call("of", List.of(id))))))),
                Arguments.of("#{customer?.name}", List.of(new ExpressionSegment(new ExpressionChain("",
                        List.of(ExpressionMember.property("customer"),
                                ExpressionMember.property("name").safely()))))),
                Arguments.of("{event ?. customer?.name()}", List.of(new ExpressionSegment(new ExpressionChain("",
                        List.of(ExpressionMember.property("customer").safely(),
                                ExpressionMember.call("name", List.of()).safely()))))),
                Arguments.of("#{@keys?.of(#this)?.trim()}", List.of(new ExpressionSegment(new ExpressionChain("keys",
                        List.of(ExpressionMember.call("of", List.of(EVENT)).safely(),
                                ExpressionMember.call("trim", List.of()).safely()))))),
                Arguments.of("#{'orders'}", List.of(new ExpressionSegment(new TextLiteral("orders")))),
                Arguments.of("{\"it''s\"}", List.of(new ExpressionSegment(new TextLiteral("it''s")))),
                Arguments.of("#{'it''s {a} }'}", List.of(new ExpressionSegment(new TextLiteral("it's {a} }")))),
                Arguments.of("{\"say \"\"hi\"\"\"}", List.of(new ExpressionSegment(new TextLiteral("say \"hi\"")))),
                Arguments.of("#{@keys.of(#this, 'orders', \"x\")}", List.of(new ExpressionSegment(
                        new ExpressionChain("keys", List.of(ExpressionMember.call("of",
                                List.of(EVENT, new TextLiteral("orders"), new TextLiteral("x")))))))),
                Arguments.of("#{id + '-' + #this.id}", List.of(new ExpressionSegment(
                        new Concatenation(List.of(id, new TextLiteral("-"), id))))),
                Arguments.of("{inject:keys.of('a' + event.id)}", List.of(new ExpressionSegment(
                        new ExpressionChain("keys", List.of(ExpressionMember.call("of",
                                List.of(new Concatenation(List.of(new TextLiteral("a"), id))))))))),
                Arguments.of("x-#{'}'}-y", List.of(new LiteralSegment("x-"),
                        new ExpressionSegment(new TextLiteral("}")), new LiteralSegment("-y"))),
                Arguments.of("{event.id}-x-#{#this.id}", List.of(new ExpressionSegment(id), new LiteralSegment("-x-"),
                        new ExpressionSegment(id))),
                Arguments.of("a-{event}", List.of(new LiteralSegment("a-"), new ExpressionSegment(EVENT))),
                Arguments.of("plain", List.of(new LiteralSegment("plain"))));
    }

    @ParameterizedTest
    @MethodSource
    void parsesSupportedForms(String source, List<TemplateSegment> segments) {
        // act
        ExpressionTemplate template = RoutingExpressionParser.parse(source);

        // assert
        assertThat(template).isEqualTo(new ExpressionTemplate(source, segments));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "#{@keys.of('open)}|quoted text has no closing '",
            "{inject:keys.of(\"open)}|quoted text has no closing \""
    })
    void rejectsQuotedTextThatIsNotClosed(String source, String reason) {
        // act & assert
        assertThatThrownBy(() -> new ExpressionReader(source, source.substring(source.indexOf('{') + 1,
                source.length() - 1), source.startsWith("#")).readExpression())
                .isInstanceOf(RoutingExpressionException.class)
                .hasMessage("Unsupported routing expression '" + source + "': " + reason + "; "
                        + RoutingExpressionParser.SUPPORTED_FORMS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{event.id|an expression has no closing }",
            "#{'open}|an expression has no closing }",
            "{}|a name is expected at ''",
            "#{}|a name is expected at ''",
            "#{T(java.util.UUID).randomUUID()}|only methods of beans take arguments, T is called on the event",
            "#{#other.id}|the only variables are #this and #root",
            "#{null}|null is not supported, the only literals are quoted texts",
            "#{true}|true is not supported, the only literals are quoted texts",
            "#{false}|false is not supported, the only literals are quoted texts",
            "#{new java.util.Date()}|new is not supported, the only literals are quoted texts",
            "#{42}|a name is expected at '42'",
            "#{id + }|a name is expected at ''",
            "#{id - 1}|unexpected '- 1'",
            "#{id ?: 'none'}|unexpected '?: 'none''",
            "#{id == 'a' ? 'x' : 'y'}|unexpected '== 'a' ? 'x' : 'y''",
            "#{tags[0]}|unexpected '[0]'",
            "{customer.id}|an expression starts with event or inject:bean",
            "{inject:keys}|the bean keys must be followed by a method call",
            "#{@keys}|the bean keys must be followed by a method call",
            "{inject:keys.prefix}|the bean must be followed by a method call, not by the property prefix",
            "{inject:keys.of(inject:other.next())}|method arguments must be the event, one of its properties or quoted text",
            "#{@keys.of(@other.next())}|method arguments must be the event, one of its properties or quoted text",
            "{event.format(event)}|only methods of beans take arguments, format is called on the event",
            "#{format('a')}|only methods of beans take arguments, format is called on the event",
            "{inject:keys.of(event}|a method call has no closing )",
            "{event.id extra}|unexpected 'extra'",
            "{event.}|a name is expected at ''",
            "{event?.}|a name is expected at ''",
            "#{#this.1abc}|a name is expected at '1abc'"
    })
    void rejectsUnsupportedForms(String source, String reason) {
        // act & assert
        assertThatThrownBy(() -> RoutingExpressionParser.parse(source))
                .isInstanceOf(RoutingExpressionException.class)
                .hasMessage("Unsupported routing expression '" + source + "': " + reason + "; "
                        + RoutingExpressionParser.SUPPORTED_FORMS);
    }
}
