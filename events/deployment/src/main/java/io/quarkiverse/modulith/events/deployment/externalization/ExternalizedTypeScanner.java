package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.AnnotationTarget;
import org.jboss.jandex.AnnotationValue;
import org.jboss.jandex.ClassInfo;
import org.jboss.jandex.DotName;
import org.jboss.jandex.IndexView;

import io.quarkiverse.modulith.events.Externalized;

/**
 * Finds the event types that carry a supported {@code Externalized} annotation, Quarkus Modulith's, Spring Modulith's or
 * jMolecules', with the same search the runtime uses: on the type, its superclasses and interfaces, and as
 * meta-annotations. The foreign annotations are matched by name. Finds the types that carry one of the application's
 * routing annotations the same way.
 */
final class ExternalizedTypeScanner {

    static final DotName EXTERNALIZED = DotName.createSimple(Externalized.class);
    static final DotName JMOLECULES_EXTERNALIZED = DotName.createSimple("org.jmolecules.event.annotation.Externalized");
    static final DotName SPRING_EXTERNALIZED = DotName
            .createSimple("org.springframework.modulith.events.Externalized");
    private static final Set<DotName> SUPPORTED = Set.of(EXTERNALIZED, JMOLECULES_EXTERNALIZED, SPRING_EXTERNALIZED);
    private static final String JAVA_LANG_ANNOTATION = "java.lang.annotation.";

    private final IndexView index;
    private final IndexView computing;
    private final Set<DotName> routingAnnotations;
    private final Set<DotName> annotationTypes = new TreeSet<>();

    /**
     * @param index the application index, searched for annotated types
     * @param computing an index that also knows the JDK and library classes, used to walk type hierarchies
     */
    ExternalizedTypeScanner(IndexView index, IndexView computing) {
        this(index, computing, Set.of());
    }

    /**
     * @param routingAnnotations annotations of the application that declare routing targets, see
     *        {@link ExternalizationBuildTimeConfig#routingAnnotations()}
     */
    ExternalizedTypeScanner(IndexView index, IndexView computing, Set<DotName> routingAnnotations) {
        this.index = index;
        this.computing = computing;
        this.routingAnnotations = Set.copyOf(routingAnnotations);
    }

    /**
     * @return the concrete externalized types with every supported annotation found on them, nearest first, sorted by
     *         type name
     */
    Map<DotName, List<AnnotationInstance>> scan() {
        return scan(SUPPORTED);
    }

    /**
     * @return the concrete types that carry a routing annotation of the application, with every one found on them,
     *         nearest first, sorted by type name
     */
    Map<DotName, List<AnnotationInstance>> scanRoutingAnnotations() {
        return scan(routingAnnotations);
    }

    private Map<DotName, List<AnnotationInstance>> scan(Set<DotName> searched) {
        Set<ClassInfo> annotated = new LinkedHashSet<>();
        Set<DotName> visitedAnnotations = new HashSet<>();
        Deque<DotName> annotations = new ArrayDeque<>(new TreeSet<>(searched));
        while (!annotations.isEmpty()) {
            DotName annotation = annotations.poll();
            if (!visitedAnnotations.add(annotation)) {
                continue;
            }
            if (onClassPath(annotation) && Objects.nonNull(computing.getClassByName(annotation))) {
                annotationTypes.add(annotation);
            }
            for (AnnotationInstance instance : index.getAnnotations(annotation)) {
                if (instance.target().kind() != AnnotationTarget.Kind.CLASS) {
                    // an annotation of the application may also be allowed on members, which route nothing
                    continue;
                }
                ClassInfo type = instance.target().asClass();
                if (type.isAnnotation()) {
                    annotations.add(type.name());
                } else {
                    annotated.add(type);
                }
            }
        }
        Map<DotName, List<AnnotationInstance>> result = new TreeMap<>();
        for (ClassInfo type : annotated) {
            Stream.concat(Stream.of(type), Stream.concat(index.getAllKnownSubclasses(type.name()).stream(),
                    index.getAllKnownImplementations(type.name()).stream()))
                    .filter(ExternalizedTypeScanner::isConcrete)
                    .forEach(concrete -> result.computeIfAbsent(concrete.name(),
                            name -> annotationsOf(concrete, searched)));
        }
        return result;
    }

    /**
     * @return the supported annotations on the class path and the annotations meta-annotated with them, known after
     *         {@link #scan()}
     */
    Set<DotName> annotationTypes() {
        return annotationTypes;
    }

    /**
     * @return the searched annotations on the type, its supertypes and as meta-annotations, nearest first
     */
    private List<AnnotationInstance> annotationsOf(ClassInfo type, Set<DotName> searched) {
        List<AnnotationInstance> found = new ArrayList<>();
        Set<DotName> visited = new HashSet<>();
        Deque<DotName> pending = new ArrayDeque<>(List.of(type.name()));
        while (!pending.isEmpty()) {
            ClassInfo current = computing.getClassByName(pending.poll());
            if (Objects.isNull(current) || !visited.add(current.name())) {
                continue;
            }
            for (AnnotationInstance annotation : current.declaredAnnotations()) {
                if (searched.contains(annotation.name())) {
                    found.add(annotation);
                } else if (!annotation.name().toString().startsWith(JAVA_LANG_ANNOTATION)) {
                    pending.add(annotation.name());
                }
            }
            Optional.ofNullable(current.superName()).ifPresent(pending::add);
            pending.addAll(current.interfaceNames());
        }
        return found;
    }

    /**
     * @return the target the runtime takes from the annotations: the first non-blank {@code target} or {@code value},
     *         jMolecules' annotation first, empty when none is set
     */
    static String declaration(List<AnnotationInstance> annotations) {
        Predicate<AnnotationInstance> jMolecules = annotation -> annotation.name().equals(JMOLECULES_EXTERNALIZED);
        return Stream.concat(annotations.stream().filter(jMolecules), annotations.stream().filter(jMolecules.negate()))
                .flatMap(annotation -> Stream.of(attribute(annotation, "target"), attribute(annotation, "value")))
                .filter(value -> !value.isBlank())
                .findFirst()
                .orElse("");
    }

    /**
     * @return every non-blank {@code target} and {@code value} of the annotations
     */
    static Set<String> declarations(List<AnnotationInstance> annotations) {
        Set<String> result = new LinkedHashSet<>();
        for (AnnotationInstance annotation : annotations) {
            Stream.of(attribute(annotation, "target"), attribute(annotation, "value"))
                    .filter(value -> !value.isBlank())
                    .forEach(result::add);
        }
        return result;
    }

    /**
     * @return every non-blank text attribute of the routing annotations, declared or default, since the application's
     *         routing function may read any of them
     */
    Set<String> routingDeclarations(List<AnnotationInstance> annotations) {
        Set<String> result = new LinkedHashSet<>();
        for (AnnotationInstance annotation : annotations) {
            annotation.valuesWithDefaults(computing).stream()
                    .filter(value -> value.kind() == AnnotationValue.Kind.STRING)
                    .map(AnnotationValue::asString)
                    .filter(value -> !value.isBlank())
                    .forEach(result::add);
        }
        return result;
    }

    private static String attribute(AnnotationInstance annotation, String name) {
        return Optional.ofNullable(annotation.value(name)).map(AnnotationValue::asString).orElse("");
    }

    /**
     * Checks for the class file before the computing index is asked for the class, because the computing index logs a
     * warning for every class it cannot find, and jMolecules is optional.
     */
    private static boolean onClassPath(DotName type) {
        return Objects.nonNull(Thread.currentThread().getContextClassLoader()
                .getResource(type.toString().replace('.', '/') + ".class"));
    }

    private static boolean isConcrete(ClassInfo type) {
        return !type.isInterface() && !type.isAbstract();
    }
}
