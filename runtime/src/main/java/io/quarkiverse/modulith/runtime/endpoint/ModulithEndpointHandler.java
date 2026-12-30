package io.quarkiverse.modulith.runtime.endpoint;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.ext.web.RoutingContext;

/**
 * Serves {@code /q/modulith}: the module model as JSON, computed at build time in the format of Spring Modulith's
 * {@code /actuator/modulith} endpoint. Like that read-only actuator endpoint it answers {@code GET} and {@code HEAD}
 * only, and every other method with {@code 405 Method Not Allowed}.
 */
public final class ModulithEndpointHandler implements ModulithEndpoint {

    /**
     * The longest part, in chars: at most three bytes each in a class file constant, which holds 65535 bytes.
     */
    static final int PART_LENGTH = 16_384;

    static final String CONTENT_TYPE = "application/json";
    static final String ALLOWED_METHODS = "GET, HEAD";
    static final int METHOD_NOT_ALLOWED = 405;

    private final String json;
    private final String length;

    private ModulithEndpointHandler(String json) {
        this.json = json;
        this.length = String.valueOf(json.getBytes(StandardCharsets.UTF_8).length);
    }

    /**
     * @param parts the module model, see {@code ApplicationModulesJson#simple}, split by {@link #parts(String)}
     */
    public static ModulithEndpointHandler of(List<String> parts) {
        return new ModulithEndpointHandler(String.join("", parts));
    }

    /**
     * Splits the JSON so that the build can record it whatever the size of the model: each part fits a class file
     * string constant.
     */
    public static List<String> parts(String json) {
        List<String> parts = new ArrayList<>();
        for (int start = 0; start < json.length(); start += PART_LENGTH) {
            parts.add(json.substring(start, Math.min(json.length(), start + PART_LENGTH)));
        }
        return parts;
    }

    @Override
    public void handle(RoutingContext context) {
        HttpMethod method = context.request().method();
        if (HttpMethod.GET.equals(method)) {
            context.response().putHeader(HttpHeaders.CONTENT_TYPE, CONTENT_TYPE).end(json);
        } else if (HttpMethod.HEAD.equals(method)) {
            context.response().putHeader(HttpHeaders.CONTENT_TYPE, CONTENT_TYPE)
                    .putHeader(HttpHeaders.CONTENT_LENGTH, length).end();
        } else {
            context.response().setStatusCode(METHOD_NOT_ALLOWED).putHeader(HttpHeaders.ALLOW, ALLOWED_METHODS).end();
        }
    }
}
