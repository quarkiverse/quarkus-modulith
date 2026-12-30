package io.quarkiverse.modulith.observability.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jboss.jandex.ClassInfo;
import org.jboss.jandex.ClassType;
import org.jboss.jandex.DotName;
import org.jboss.jandex.Index;
import org.jboss.jandex.MethodInfo;
import org.jboss.jandex.ParameterizedType;
import org.jboss.jandex.Type;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.observability.deployment.ParameterTypes.Declaring;
import io.quarkiverse.modulith.observability.deployment.types.a.Action;
import io.quarkiverse.modulith.observability.deployment.types.a.Bound;
import io.quarkiverse.modulith.observability.deployment.types.a.GenericBase;
import io.quarkiverse.modulith.observability.deployment.types.a.Nesting;
import io.quarkiverse.modulith.observability.deployment.types.a.OpenBound;
import io.quarkiverse.modulith.observability.deployment.types.a.RawBound;
import io.quarkiverse.modulith.observability.deployment.types.a.Wrapper;
import io.quarkiverse.modulith.observability.deployment.types.a.sub.Detail;
import io.quarkiverse.modulith.observability.deployment.types.a.sub.Holder;

/**
 * Pins the rendering of parameter types to what Spring Modulith 2.2.0 writes for the same signatures. The expected
 * values of the methods with bounded type variables come from running its {@code FormattableType} on each method in a
 * JVM of its own, see {@link SpringParameterTypesParityTest} for why.
 */
class ParameterTypesTest {

    static final String A = "io.quarkiverse.modulith.observability.deployment.types.a";

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Bound|upperBound|(j.u.List<j.l.Number>)",
            "Bound|lowerBound|(j.u.List<j.l.Integer>)",
            "Bound|unbounded|(j.u.List<?>)",
            "Bound|variable|(j.l.Number)",
            "Bound|variableArgument|(j.u.List<j.l.Number>)",
            "Bound|unboundedVariable|(?, ?)",
            "Bound|variableArray|(j.l.Number[])",
            "Bound|genericArray|(j.u.List[], j.u.List[])",
            "Bound|arrays|(j.l.String[][], int[], int)",
            "Bound|nested|(j.u.Map<j.l.String, j.u.List<j.u.Map<j.l.Integer, j.l.CharSequence>>>)",
            "Bound|selfBounded|(i.q.m.o.d.t.a.Action<i.q.m.o.d.t.a.Action>, "
                    + "j.u.List<i.q.m.o.d.t.a.Action<i.q.m.o.d.t.a.Action>>)",
            "Bound|enumBounded|(j.l.Enum<j.l.Enum>, j.l.Enum[])",
            "Bound|selfBoundedArgument|(j.u.Map<j.l.String, j.u.Map>)",
            "Bound|raw|(j.u.List<?>, j.l.Enum<j.l.Enum<j.l.Enum>>)",
            "Bound|nestedType|(j.u.Map.Entry<j.l.String, j.l.Integer>)",
            "Bound|boundedByGeneric|(j.u.List<j.l.String>)",
            "Bound|wildcardOfGeneric|(j.u.List<j.u.List<j.l.String>>)",
            "Bound|classOf|(j.l.Class<j.l.Number>)",
            "Bound|intersection|(j.l.Runnable)",
            "Bound|base|(j.l.String, j.u.List<j.l.String>, j.l.Integer, j.l.String[], j.u.Map<j.l.String, j.l.String>)",
            "Bound|shadow|(j.l.String, j.u.List<j.l.String>)",
            "Bound|dependent|(j.l.String, j.u.List<j.l.String>, j.u.List<j.l.Integer>)",
            "RawBound|base|(?, j.u.List<?>, j.l.Number, ?, j.u.Map<j.l.String, ?>)",
            "RawBound|dependent|(?, j.u.List<?>, j.u.List<j.l.Number>)",
            "RawBound|shadow|(?, j.u.List<?>)",
            "OpenBound|shadow|(j.l.CharSequence, j.u.List<j.l.CharSequence>)",
            "Nesting$Impl|base|(j.l.String)",
            "Nesting$Impl|shadow|(?, j.u.List<?>)",
            "OpenBound|base|(j.l.CharSequence, j.u.List<j.l.CharSequence>, j.l.Long, j.l.CharSequence[], "
                    + "j.u.Map<j.l.String, j.l.CharSequence>)",
            "OpenBound|dependent|(j.l.CharSequence, j.u.List<j.l.CharSequence>, j.u.List<j.l.Long>)" })
    void rendersParameterTypesLikeSpringModulith(String bean, String method, String expected) throws IOException {
        // arrange
        Index index = index();
        ParameterTypes types = new ParameterTypes(index, "");

        // act
        String parameters = parameters(types, index, A + "." + bean, method);

        // assert
        assertThat(parameters).isEqualTo(expected);
    }

    @Test
    void abbreviatesTypeArgumentsRelativeToTheModuleBelowTypesOfItsSubPackagesOnly() throws IOException {
        // arrange
        Index index = index();
        ParameterTypes types = new ParameterTypes(index, A);

        // act
        String parameters = parameters(types, index, Bound.class.getName(), "moduleTypes");

        // assert
        assertThat(parameters).isEqualTo("(i.q.m.o.d.t.a.sub.Holder<i.q.m.o.d.t.a.sub.Detail>, "
                + "i.q.m.o.d.t.a.Wrapper<i.q.m.o.d.t.a.s.Detail>, j.u.List<i.q.m.o.d.t.a.s.Detail>, "
                + "i.q.m.o.d.t.a.sub.Detail[], i.q.m.o.d.t.a.Wrapper<i.q.m.o.d.t.a.s.Holder<i.q.m.o.d.t.a.s.Detail>>)");
    }

    @Test
    void leavesTheTypeArgumentsOfATypeWithoutPackageOut() throws IOException {
        // arrange
        Index index = index();
        MethodInfo method = index.getClassByName(Bound.class).firstMethod("upperBound");
        Type box = ParameterizedType.create(DotName.createSimple("Box"), ClassType.create(String.class));

        // act
        String rendered = new ParameterTypes(index, "").render(box, method,
                ParameterTypes.bean(index.getClassByName(Bound.class)));

        // assert
        assertThat(rendered).isEqualTo("Box");
    }

    @Test
    void rendersATypeVariableWithoutDeclarationAsAWildcard() throws IOException {
        // arrange
        Index index = Index.of(Outer.Inner.class);
        ClassInfo inner = index.getClassByName(Outer.Inner.class);
        MethodInfo method = inner.firstMethod("enclosing");

        // act
        String rendered = new ParameterTypes(index, "").render(method.parameterType(0), method,
                ParameterTypes.bean(inner));

        // assert
        assertThat(method.parameterType(0).kind()).isEqualTo(Type.Kind.UNRESOLVED_TYPE_VARIABLE);
        assertThat(rendered).isEqualTo("?");
    }

    static Index index() throws IOException {
        return Index.of(Object.class, List.class, Map.class, Map.Entry.class, Enum.class, Class.class, Comparable.class,
                Runnable.class, Number.class, String.class, Integer.class, Long.class, CharSequence.class, Action.class,
                GenericBase.class, Bound.class, RawBound.class, OpenBound.class, Wrapper.class, Holder.class,
                Detail.class, Nesting.Base.class, Nesting.Impl.class);
    }

    /**
     * @return the rendered parameters of the method of the given name the bean class declares or inherits
     */
    static String parameters(ParameterTypes types, Index index, String bean, String name) {
        Declaring declaring = ParameterTypes.bean(index.getClassByName(bean));
        while (Objects.isNull(declaring.type().firstMethod(name))) {
            declaring = types.superclass(declaring, index.getClassByName(declaring.type().superName()));
        }
        Declaring owner = declaring;
        MethodInfo method = owner.type().firstMethod(name);
        return method.parameterTypes().stream().map(it -> types.render(it, method, owner))
                .collect(Collectors.joining(", ", "(", ")"));
    }

    /**
     * Its inner class is indexed without it, so the index cannot resolve {@code T}.
     */
    static class Outer<T> {

        class Inner {

            void enclosing(T value) {
            }
        }
    }
}
