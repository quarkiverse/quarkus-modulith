package io.quarkiverse.modulith.moments.runtime.jsonb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;

import jakarta.json.Json;
import jakarta.json.JsonObject;

import org.junit.jupiter.api.Test;

class JsonFieldsTest {

    static final JsonObject JSON = Json.createObjectBuilder()
            .add("text", "abc")
            .add("number", 7)
            .add("fraction", 7.5)
            .add("object", Json.createObjectBuilder().add("inner", 1))
            .build();

    @Test
    void readsTypedProperties() {
        // act
        String text = JsonFields.text(JSON, "text");
        int number = JsonFields.number(JSON, "number");
        JsonObject object = JsonFields.object(JSON, "object");

        // assert
        assertThat(text).isEqualTo("abc");
        assertThat(number).isEqualTo(7);
        assertThat(object.getInt("inner")).isEqualTo(1);
    }

    @Test
    void namesAMissingProperty() {
        // act & assert
        assertThatThrownBy(() -> JsonFields.text(JSON, "missing"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Property missing must be a JsonString, got nothing");
    }

    @Test
    void namesAPropertyOfAnotherTypeWithoutItsValue() {
        // act & assert
        assertThatThrownBy(() -> JsonFields.number(JSON, "text"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Property text must be a JsonNumber, got STRING");
        assertThatThrownBy(() -> JsonFields.object(JSON, "number"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Property number must be a JsonObject, got NUMBER");
    }

    @Test
    void rejectsANumberThatIsNoInteger() {
        // act & assert
        assertThatThrownBy(() -> JsonFields.number(JSON, "fraction")).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void listsOneAdapterClassPerMomentType() {
        // act
        int adapters = MomentsJsonbAdapters.create(week -> Locale.ROOT).length;

        // assert
        assertThat(MomentsJsonbAdapters.CLASS_NAMES).hasSize(adapters).doesNotHaveDuplicates();
    }
}
