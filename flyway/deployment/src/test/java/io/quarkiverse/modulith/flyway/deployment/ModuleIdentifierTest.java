package io.quarkiverse.modulith.flyway.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.flyway.runtime.MigrationLocations;
import io.quarkus.runtime.util.ClassPathUtils;

class ModuleIdentifierTest {

    @ParameterizedTest
    @ValueSource(strings = { "order..internal", ".order", "order.", "order/internal", "..", "1st", "with space",
            "x; DROP TABLE t", "a2345678901234567890123456789012345678901",
            "a23456789012345678.a23456789012345678.a23" })
    void rejectsIdentifiersThatCannotSuffixATableName(String module) {
        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.checkIdentifiers(List.of("billing", module),
                it -> true));

        // assert
        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageStartingWith("Modules [" + module + "] ");
    }

    @ParameterizedTest
    @ValueSource(strings = { "billing", "Order_2", "a234567890123456789012345678901234567890", "order.internal",
            "shipping.tracking.events_2", "a.1", "a23456789012345678.a23456789012345678.a2" })
    void acceptsPlainIdentifiers(String module) {
        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.checkIdentifiers(List.of(module), it -> true));

        // assert
        assertThat(thrown).isNull();
    }

    @Test
    void rejectsModulesThatWouldShareAHistoryTable() {
        // arrange
        List<String> modules = List.of("shipping.tracking", "billing", "shipping_tracking", "a.b.c", "a_b.c", "a.b_c");

        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.checkIdentifiers(modules, it -> true));

        // assert
        assertThat(thrown).isInstanceOf(IllegalStateException.class)
                .hasMessage("Modules [[a.b.c, a_b.c, a.b_c], [shipping.tracking, shipping_tracking]] would share a Flyway "
                        + "history table, since the dots of a module identifier become underscores in the table name. "
                        + "Change one of the identifiers with @ApplicationModule(id = ...).");
    }

    @Test
    void acceptsModulesThatWouldShareAHistoryTableWhenOnlyOneHasMigrations() {
        // arrange
        List<String> modules = List.of("shipping.tracking", "shipping_tracking");

        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.checkIdentifiers(modules, "shipping.tracking"::equals));

        // assert
        assertThat(thrown).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "shipping..tracking", "monthly-reports" })
    void acceptsAnyIdentifierOfAModuleWithoutMigrations(String module) {
        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.checkIdentifiers(List.of(module), "billing"::equals));

        // assert
        assertThat(thrown).isNull();
    }

    @ParameterizedTest
    @CsvSource({ "db/migration, db/migration/", "classpath:db/migration, db/migration/",
            "classpath:/db/migration/, db/migration/", "classpath:, ''", "/, ''" })
    void findsTheClassPathFolderOfALocation(String location, String folder) {
        // act
        Optional<String> found = FlywayProcessor.classPathFolder(location);

        // assert
        assertThat(found).hasValue(folder);
    }

    @Test
    void leavesFileSystemLocationsOut() {
        // act
        Optional<String> found = FlywayProcessor.classPathFolder("filesystem:/opt/migrations");

        // assert
        assertThat(found).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({ "shipping, true", "reports, true", "audit, false" })
    void looksForMigrationsOnTheClassPath(String module, boolean expected) {
        // arrange
        ClassLoader loader = ModuleIdentifierTest.class.getClassLoader();
        List<String> locations = List.of("filesystem:/opt/migrations", "classpath:db/migration");

        // act
        boolean found = FlywayProcessor.hasMigrations(locations, module, List.of(),
                (folder, consumer) -> ClassPathUtils.consumeAsPaths(loader, folder, consumer));

        // assert
        assertThat(found).isEqualTo(expected);
    }

    @Test
    void looksForTheMigrationsOfANestedModuleInTheFolderOfItsSegments(@TempDir Path classPath) throws IOException {
        // arrange
        Files.createDirectories(classPath.resolve("db/migration/shipping/tracking/events"));
        Files.createFile(classPath.resolve("db/migration/shipping/tracking/events/V1__events.sql"));
        Files.createDirectories(classPath.resolve("db/migration/billing/archive"));
        Files.createFile(classPath.resolve("db/migration/billing/archive/V1__archive.sql"));
        List<String> locations = List.of("db/migration");
        List<String> all = List.of("shipping", "shipping.tracking", "shipping.tracking.events", "billing");
        FlywayProcessor.ClassPath folders = (folder, consumer) -> {
            if (Files.isDirectory(classPath.resolve(folder))) {
                consumer.accept(classPath.resolve(folder));
            }
        };

        // act
        List<String> withMigrations = all.stream().filter(module -> FlywayProcessor.hasMigrations(locations, module,
                MigrationLocations.nested(module, all), folders)).toList();

        // assert
        assertThat(withMigrations).containsExactly("shipping.tracking.events", "billing");
    }

    @Test
    void failsWhenTheClassPathCannotBeRead() {
        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.hasFiles("db/migration/shipping", List.of(),
                (folder, consumer) -> {
                    throw new IOException("unreadable");
                }));

        // assert
        assertThat(thrown).isInstanceOf(UncheckedIOException.class)
                .hasMessage("Cannot read the Flyway migrations in db/migration/shipping");
    }

    @Test
    void failsWhenAFolderCannotBeRead() {
        // arrange
        Path missing = Path.of("does-not-exist");

        // act
        Throwable thrown = catchThrowable(() -> FlywayProcessor.containsFile(missing, List.of()));

        // assert
        assertThat(thrown).isInstanceOf(UncheckedIOException.class)
                .hasMessage("Cannot read the Flyway migrations in does-not-exist");
    }
}
