package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.jboss.jandex.DotName;
import org.jboss.jandex.IndexView;

/**
 * Compiles the routing expressions declared on event types and collects the outcome: the compiled expressions, the
 * beans they call and the expressions that are not valid. An expression declared twice on a type is compiled once.
 */
final class ExpressionCompilation {

    private final RoutingExpressionCompiler compiler;
    private final IndexView index;
    private final List<CompiledExpression> compiled = new ArrayList<>();
    private final Set<String> beanNames = new TreeSet<>();
    private final List<String> problems = new ArrayList<>();
    private final Set<List<String>> done = new HashSet<>();

    /**
     * @param index an index that knows the event types
     */
    ExpressionCompilation(RoutingExpressionCompiler compiler, IndexView index) {
        this.compiler = compiler;
        this.index = index;
    }

    /**
     * Compiles the expressions among the target and key parts of the declarations.
     *
     * @param origin what declares them, for messages, such as {@code @Externalized}
     */
    void compile(DotName type, String origin, Set<String> declarations) {
        for (String expression : ExternalizationProcessor.expressions(declarations)) {
            if (!done.add(List.of(type.toString(), expression))) {
                continue;
            }
            try {
                ExpressionTemplate template = RoutingExpressionParser.parse(expression);
                Set<String> called = ExternalizationProcessor.beanNames(template);
                String generated = compiler.compile(index.getClassByName(type), template);
                beanNames.addAll(called);
                compiled.add(new CompiledExpression(type.toString(), expression, generated));
            } catch (RoutingExpressionException e) {
                problems.add(origin + " on " + type + ": " + e.getMessage());
            }
        }
    }

    List<CompiledExpression> compiled() {
        return List.copyOf(compiled);
    }

    Set<String> beanNames() {
        return Set.copyOf(beanNames);
    }

    List<String> problems() {
        return List.copyOf(problems);
    }
}
