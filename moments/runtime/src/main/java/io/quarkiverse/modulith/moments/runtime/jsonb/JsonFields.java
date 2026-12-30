package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.util.Optional;

import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

/**
 * Reads the properties of a stored moment, with a message that names the property when it is missing or of another
 * JSON type. The messages never contain values.
 */
final class JsonFields {

    private JsonFields() {
    }

    static String text(JsonObject json, String name) {
        return value(json, name, JsonString.class).getString();
    }

    /**
     * @throws ArithmeticException if the number is not an integer
     */
    static int number(JsonObject json, String name) {
        return value(json, name, JsonNumber.class).intValueExact();
    }

    static JsonObject object(JsonObject json, String name) {
        return value(json, name, JsonObject.class);
    }

    private static <T extends JsonValue> T value(JsonObject json, String name, Class<T> type) {
        JsonValue value = json.get(name);
        if (!type.isInstance(value)) {
            throw new IllegalArgumentException("Property " + name + " must be a " + type.getSimpleName() + ", got "
                    + Optional.ofNullable(value).map(found -> found.getValueType().name()).orElse("nothing"));
        }
        return type.cast(value);
    }
}
