package io.quarkiverse.modulith;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a type as a stand-in for {@code package-info.java}: the other annotations of the type, such as
 * {@link ApplicationModule} or {@link NamedInterface}, apply to its package. Useful in languages without package
 * annotations, like Kotlin.
 * <p>
 * Spring Modulith's {@code @PackageInfo} is on the class path through this artifact. Prefer it. Spring Modulith's
 * {@code @ApplicationModule} is meta-annotated with it, so a type annotated with that alone stands in for
 * {@code package-info.java} too.
 *
 * @deprecated Use {@link org.springframework.modulith.PackageInfo}, which Quarkus Modulith reads the same way. Planned
 *             for removal in 3.0.0.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface PackageInfo {
}
