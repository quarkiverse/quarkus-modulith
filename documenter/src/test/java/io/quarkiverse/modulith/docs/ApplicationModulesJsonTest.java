package io.quarkiverse.modulith.docs;

import static io.quarkiverse.modulith.docs.TestModels.modules;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.jayway.jsonpath.JsonPath;

import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ModelData;
import io.quarkiverse.modulith.core.ModelData.ModuleData;
import io.quarkiverse.modulith.core.ModelData.NamedInterfaceData;
import io.quarkiverse.modulith.docs.metadata.DocumentationSource;

class ApplicationModulesJsonTest {

    private static final String UNNAMED = "<<UNNAMED>>";

    private static ModuleData exposing(String name, boolean restricted, List<String> allowed, String... interfaces) {
        List<NamedInterfaceData> namedInterfaces = Stream.concat(Stream.of(UNNAMED), Stream.of(interfaces))
                .map(it -> new NamedInterfaceData(it, List.of(), List.of()))
                .toList();
        return new ModuleData(name, name.toUpperCase(), "com.acme." + name, false, restricted, allowed, namedInterfaces,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of());
    }

    private static ApplicationModules shop(List<String> shared, List<String> allowed) {
        return new ApplicationModules(new ModelData("Shop", "com.acme",
                List.of(exposing("order", true, allowed, "api"), exposing("closed", true, List.of()),
                        exposing("core", false, List.of()), exposing("billing", false, List.of(), "in", "out"),
                        exposing("catalog", false, List.of(), "api")),
                List.of(), "", "com.acme", List.of("com.acme"), shared, false, List.of(), true));
    }

    @Test
    void writesAllowedDependenciesWithTheWildcardsExpandedAndWithoutSharedModules() {
        // arrange
        List<String> allowed = List.of("catalog::api", "core", "billing :: *", "catalog :: **", "catalog::api");
        ModuleDetails order = new ModuleDetails("order", Optional.empty(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), Map.of("api", List.of("com.acme.order.B", "com.acme.order.A")),
                List.of("com.acme.order.Init"));
        DocumentationModel withShared = new DocumentationModel(shop(List.of("core"), allowed), List.of(order),
                List.of("core"), DocumentationSource.none());
        DocumentationModel withoutShared = new DocumentationModel(shop(List.of(), allowed), List.of(order), List.of(),
                DocumentationSource.none());

        // act
        String full = ApplicationModulesJson.full(withShared);
        String simple = ApplicationModulesJson.simple(withoutShared);

        // assert
        assertThat(JsonPath.<List<String>> read(full, "$.order.allowedDependencies"))
                .containsExactly("catalog :: api", "billing :: in", "billing :: out", "catalog");
        assertThat(JsonPath.<List<String>> read(full, "$.closed.allowedDependencies")).isEmpty();
        assertThat(JsonPath.<Map<String, Object>> read(full, "$.core")).doesNotContainKey("allowedDependencies")
                .containsEntry("shared", true);
        assertThat(full).contains("\"order\" : { \"displayName\" : \"ORDER\", \"basePackage\" : \"com.acme.order\", "
                + "\"nested\" : [], \"type\" : \"closed\", \"shared\" : false, \"namedInterfaces\" : { \"api\" : "
                + "[ \"com.acme.order.A\", \"com.acme.order.B\" ] }, \"initializers\" : [ \"com.acme.order.Init\" ], "
                + "\"allowedDependencies\" : [ \"catalog :: api\", \"billing :: in\", \"billing :: out\", "
                + "\"catalog\" ], \"dependencies\" : [] }");
        assertThat(JsonPath.<List<String>> read(simple, "$.order.allowedDependencies"))
                .containsExactly("catalog :: api", "core", "billing :: in", "billing :: out", "catalog");
        assertThat(JsonPath.<Map<String, Object>> read(simple, "$.closed")).doesNotContainKey("allowedDependencies");
        assertThat(simple).doesNotContain("namedInterfaces", "initializers");
    }

    @ParameterizedTest
    @ValueSource(strings = { "::", "ghost", "catalog::nope", "catalog::api::x" })
    void writesTheDeclarationsAsWrittenWhenOneOfThemIsInvalid(String declaration) {
        // arrange
        DocumentationModel model = new DocumentationModel(shop(List.of("core"), List.of("catalog::*", declaration)),
                List.of(), List.of("core"), DocumentationSource.none());

        // act
        String json = ApplicationModulesJson.simple(model);

        // assert
        assertThat(JsonPath.<List<String>> read(json, "$.order.allowedDependencies"))
                .containsExactly("catalog::*", declaration);
    }

    @Test
    void escapesQuotesBackslashesAndControlCharacters() {
        // arrange
        ModuleData module = new ModuleData("order", "Say \"hi\" \\ now\n\u0001", "com.acme.order", false, false,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of());
        DocumentationModel model = new DocumentationModel(modules("Shop", module), List.of(), List.of(),
                DocumentationSource.none());

        // act
        String json = ApplicationModulesJson.simple(model);
        String key = ApplicationModulesJson.write(Map.of("a\"b\\c\t", List.of()));

        // assert
        assertThat(json).isEqualTo("{ \"order\" : { \"displayName\" : \"Say \\\"hi\\\" \\\\ now\\u000A\\u0001\", "
                + "\"basePackage\" : \"com.acme.order\", \"nested\" : [], \"type\" : \"closed\", \"shared\" : false, "
                + "\"dependencies\" : [] } }");
        assertThat(JsonPath.<String> read(json, "$.order.displayName")).isEqualTo("Say \"hi\" \\ now\n\u0001");
        assertThat(key).isEqualTo("{ \"a\\\"b\\\\c\\u0009\" : [] }");
        assertThat(JsonPath.<Map<String, Object>> read(key, "$")).containsOnlyKeys("a\"b\\c\t");
    }

    @Test
    void writesAnEmptyModelAsAnEmptyObject() {
        // arrange
        DocumentationModel model = new DocumentationModel(modules("Shop"), List.of(), List.of(),
                DocumentationSource.none());

        // act
        String json = ApplicationModulesJson.simple(model);

        // assert
        assertThat(json).isEqualTo("{}");
    }
}
