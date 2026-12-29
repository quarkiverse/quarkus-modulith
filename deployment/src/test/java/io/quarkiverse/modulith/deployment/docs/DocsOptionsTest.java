package io.quarkiverse.modulith.deployment.docs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.IllegalFormatException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.deployment.model.ModuleDescriptor;
import io.quarkus.runtime.configuration.ConfigurationException;

/**
 * The diagram and canvas options of {@code quarkus.modulith.docs.*} that are plain values in Spring Modulith's
 * {@code Documenter} options.
 */
class DocsOptionsTest {

    static final DocsFixture FIXTURE = new DocsFixture();
    static final List<String> MODULES = FIXTURE.model.modules().stream().map(ModuleDescriptor::name).toList();
    static final CanvasSettings CANVAS = CanvasSettings.of(CanvasGroupings.QUARKUS);

    @Test
    void addsTheSkinParametersToEveryDiagram() {
        // arrange
        DiagramSettings diagram = DiagramSettings.defaults().withSkinParams(Map.of("linetype", "ortho"));

        // act
        Map<String, String> files = render(diagram, CANVAS);

        // assert
        assertThat(files.get("components.puml")).contains("skinparam {\n  linetype ortho\n}\n");
        assertThat(files.get("module-order.puml")).contains("skinparam {\n  linetype ortho\n}\n");
    }

    @Test
    void namesTheDiagramsAndCanvasesAfterThePatterns() {
        // arrange
        DiagramSettings diagram = DiagramSettings.defaults().withTargetFileName("diagram-%s.puml");
        CanvasSettings canvas = CANVAS.withTargetFileName("canvas-%s.adoc");

        // act
        Map<String, String> files = render(diagram, canvas);

        // assert
        assertThat(files).containsKeys("diagram-order.puml", "diagram-%s.puml", "canvas-order.adoc")
                .doesNotContainKeys("module-order.puml", "components.puml", "module-order.adoc");
        assertThat(files.get("all-docs.adoc")).contains("diagram-order.puml", "canvas-order.adoc");
    }

    @Test
    void leavesTheExcludedModulesOutOfTheDiagrams() {
        // arrange
        DiagramSettings diagram = DiagramSettings.defaults().withExclusions("catalog");

        // act
        Map<String, String> files = render(diagram, CANVAS);

        // assert
        assertThat(files.get("components.puml")).doesNotContain("Docs.Docs.Catalog")
                .contains("Rel(Docs.Docs.Inventory, Docs.Docs.Orders, \"uses\"");
    }

    @Test
    void drawsNoRelationshipsFromTheTargetOnlyModules() {
        // arrange
        DiagramSettings diagram = DiagramSettings.defaults().withTargetOnly("inventory");

        // act
        Map<String, String> files = render(diagram, CANVAS);

        // assert
        assertThat(files.get("components.puml")).doesNotContain("Rel(Docs.Docs.Inventory, ")
                .contains("Rel(Docs.Docs.Orders, Docs.Docs.Catalog, \"uses\"");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "diagram.puml|quarkus.modulith.docs.diagram.target-file-name must contain the placeholder %s for the module "
                    + "identifier, but is 'diagram.puml'",
            "../%s.puml|quarkus.modulith.docs.diagram.target-file-name must be a file name without directories, but is "
                    + "'../%s.puml'. Change the directory with quarkus.modulith.docs.output-directory",
            "..\\%s.puml|quarkus.modulith.docs.diagram.target-file-name must be a file name without directories, but "
                    + "is '..\\%s.puml'. Change the directory with quarkus.modulith.docs.output-directory" })
    void rejectsADiagramFileNameThatIsNoPatternOrLeavesTheDirectory(String pattern, String message) {
        // arrange
        DiagramSettings diagram = DiagramSettings.defaults().withTargetFileName(pattern);

        // act
        Throwable thrown = catchThrowable(() -> DocsOptions.diagram(diagram, MODULES));

        // assert
        assertThat(thrown).isInstanceOf(ConfigurationException.class).hasMessage(message);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "canvas.adoc|quarkus.modulith.docs.canvas.target-file-name must contain the placeholder %s for the module "
                    + "identifier, but is 'canvas.adoc'",
            "docs/%s.adoc|quarkus.modulith.docs.canvas.target-file-name must be a file name without directories, but is "
                    + "'docs/%s.adoc'. Change the directory with quarkus.modulith.docs.output-directory" })
    void rejectsACanvasFileNameThatIsNoPatternOrLeavesTheDirectory(String pattern, String message) {
        // arrange
        CanvasSettings canvas = CANVAS.withTargetFileName(pattern);

        // act
        Throwable thrown = catchThrowable(() -> DocsOptions.canvas(canvas));

        // assert
        assertThat(thrown).isInstanceOf(ConfigurationException.class).hasMessage(message);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = { "module-%s-%d.puml", "%s-%s.puml", "100%-%s.puml" })
    void rejectsAFileNameThatIsNoFormatStringForOneModuleIdentifier(String pattern) {
        // arrange
        DiagramSettings diagram = DiagramSettings.defaults().withTargetFileName(pattern);
        CanvasSettings canvas = CANVAS.withTargetFileName(pattern);

        // act
        Throwable ofDiagram = catchThrowable(() -> DocsOptions.diagram(diagram, MODULES));
        Throwable ofCanvas = catchThrowable(() -> DocsOptions.canvas(canvas));

        // assert
        assertThat(ofDiagram).isInstanceOf(ConfigurationException.class)
                .hasMessageStartingWith("quarkus.modulith.docs.diagram.target-file-name must be a format string with "
                        + "the one placeholder %s, but is '" + pattern + "': ")
                .hasCauseInstanceOf(IllegalFormatException.class);
        assertThat(ofCanvas).isInstanceOf(ConfigurationException.class)
                .hasMessageStartingWith("quarkus.modulith.docs.canvas.target-file-name must be a format string with "
                        + "the one placeholder %s, but is '" + pattern + "': ")
                .hasCauseInstanceOf(IllegalFormatException.class);
    }

    @ParameterizedTest
    @CsvSource({ "exclusions", "target-only" })
    void rejectsModulesTheApplicationDoesNotHave(String property) {
        // arrange
        DiagramSettings diagram = property.equals("exclusions")
                ? DiagramSettings.defaults().withExclusions("catalog", "catalogue", "orders")
                : DiagramSettings.defaults().withTargetOnly("catalog", "catalogue", "orders");

        // act
        Throwable thrown = catchThrowable(() -> DocsOptions.diagram(diagram, MODULES));

        // assert
        assertThat(thrown).isInstanceOf(ConfigurationException.class)
                .hasMessage("quarkus.modulith.docs.diagram." + property + " names [catalogue, orders], which are no "
                        + "application modules. The modules are " + MODULES.stream().sorted().toList());
    }

    static Map<String, String> render(DiagramSettings diagram, CanvasSettings canvas) {
        return DocumentationWriter.render(FIXTURE.model, FIXTURE.build(), DocsOptions.diagram(diagram, MODULES),
                DocsOptions.canvas(canvas));
    }
}
