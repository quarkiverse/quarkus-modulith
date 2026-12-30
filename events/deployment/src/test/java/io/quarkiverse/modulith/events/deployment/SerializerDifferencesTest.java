package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Year;
import java.util.Currency;
import java.util.Locale;

import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.deployment.shapes.ConstructorOnly;
import io.quarkiverse.modulith.events.deployment.shapes.CurrencyHolder;
import io.quarkiverse.modulith.events.deployment.shapes.LocaleHolder;
import io.quarkiverse.modulith.events.deployment.shapes.ReadOnlyBean;
import io.quarkiverse.modulith.events.deployment.shapes.Sparse;
import io.quarkiverse.modulith.events.deployment.shapes.YearHolder;
import io.quarkus.test.QuarkusExtensionTest;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pins the differences between the two JSON libraries the documentation lists: what the application's Jackson mapper
 * binds and its JSON-B does not, and how their JSON differs.
 */
public class SerializerDifferencesTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(ConstructorOnly.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    JsonMapper jackson;

    @Inject
    Jsonb jsonb;

    @Test
    void onlyJacksonReadsAClassWithConstructorOnlyFieldsWithoutAnnotations() {
        // arrange
        String json = "{\"count\":2,\"id\":\"c-1\"}";

        // act
        ConstructorOnly read = jackson.readValue(json, ConstructorOnly.class);
        String written = jsonb.toJson(new ConstructorOnly("c-1", 2));

        // assert
        assertThat(read.getId()).isEqualTo("c-1");
        assertThat(read.getCount()).isEqualTo(2);
        assertThat(written).isEqualTo(json);
        assertThatThrownBy(() -> jsonb.fromJson(json, ConstructorOnly.class)).isInstanceOf(JsonbException.class)
                .hasMessageContaining("No default constructor found");
    }

    @Test
    void jsonbLeavesAPropertyWithoutSetterAtItsDefault() {
        // arrange
        String json = "{\"id\":\"r-1\"}";

        // act
        ReadOnlyBean jacksonRead = jackson.readValue(json, ReadOnlyBean.class);
        ReadOnlyBean jsonbRead = jsonb.fromJson(json, ReadOnlyBean.class);
        String written = jsonb.toJson(ReadOnlyBean.of("r-1"));

        // assert
        assertThat(written).isEqualTo(json);
        assertThat(jacksonRead.getId()).isEqualTo("r-1");
        assertThat(jsonbRead.getId()).isEqualTo("default");
    }

    @Test
    void onlyJacksonBindsAYear() {
        // arrange
        YearHolder event = new YearHolder(Year.of(2026));

        // act
        YearHolder jacksonRead = jackson.readValue(jackson.writeValueAsString(event), YearHolder.class);
        String written = jsonb.toJson(event);

        // assert
        assertThat(jacksonRead).isEqualTo(event);
        assertThat(written).isEqualTo("{\"year\":{\"leap\":false,\"value\":2026}}");
        assertThatThrownBy(() -> jsonb.fromJson(written, YearHolder.class)).isInstanceOf(JsonbException.class);
    }

    @Test
    void onlyJacksonBindsALocale() {
        // arrange
        LocaleHolder event = new LocaleHolder(Locale.US);

        // act
        LocaleHolder jacksonRead = jackson.readValue(jackson.writeValueAsString(event), LocaleHolder.class);
        String written = jsonb.toJson(event);

        // assert
        assertThat(jacksonRead).isEqualTo(event);
        assertThatThrownBy(() -> jsonb.fromJson(written, LocaleHolder.class)).isInstanceOf(JsonbException.class);
    }

    @Test
    void onlyJacksonBindsACurrency() {
        // arrange
        CurrencyHolder event = new CurrencyHolder(Currency.getInstance("BRL"));

        // act
        CurrencyHolder jacksonRead = jackson.readValue(jackson.writeValueAsString(event), CurrencyHolder.class);
        String written = jsonb.toJson(event);

        // assert
        assertThat(jacksonRead).isEqualTo(event);
        assertThatThrownBy(() -> jsonb.fromJson(written, CurrencyHolder.class)).isInstanceOf(JsonbException.class);
    }

    @Test
    void theStoredJsonOfTheSameEventDiffers() {
        // arrange
        Sparse event = new Sparse("b", "a", null);

        // act
        String jacksonJson = jackson.writeValueAsString(event);
        String jsonbJson = jsonb.toJson(event);

        // assert
        assertThat(jacksonJson).isEqualTo("{\"second\":\"b\",\"first\":\"a\",\"missing\":null}");
        assertThat(jsonbJson).isEqualTo("{\"first\":\"a\",\"second\":\"b\"}");
    }
}
