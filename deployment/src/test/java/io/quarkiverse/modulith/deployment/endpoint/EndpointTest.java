package io.quarkiverse.modulith.deployment.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URL;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.test.QuarkusExtensionTest;
import io.quarkus.test.common.http.TestHTTPResource;

public class EndpointTest {

    static final String VALID = "io.quarkiverse.modulith.deployment.fixtures.valid.";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage()).addClass(Http.class));

    @TestHTTPResource("/q/modulith")
    URL endpoint;

    @Test
    void servesTheModuleModel() {
        // arrange
        URL url = endpoint;

        // act
        HttpResponse<String> response = Http.get(url);

        // assert
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).contains("application/json");
        assertThat(response.body()).isEqualTo("{ "
                + "\"order\" : { \"displayName\" : \"Order\", \"basePackage\" : \"" + VALID + "order\", "
                + "\"nested\" : [], \"type\" : \"closed\", \"shared\" : false, \"dependencies\" : [] }, "
                + "\"shared\" : { \"displayName\" : \"Shared\", \"basePackage\" : \"" + VALID + "shared\", "
                + "\"nested\" : [], \"type\" : \"open\", \"shared\" : true, \"dependencies\" : [] }, "
                + "\"catalog\" : { \"displayName\" : \"Catalog\", \"basePackage\" : \"" + VALID + "catalog\", "
                + "\"nested\" : [], \"type\" : \"closed\", \"shared\" : false, \"dependencies\" : [ { \"target\" : "
                + "\"shared\", \"types\" : [ \"DEFAULT\" ] } ] }, "
                + "\"inventory\" : { \"displayName\" : \"Inventory\", \"basePackage\" : \"" + VALID + "inventory\", "
                + "\"nested\" : [], \"type\" : \"closed\", \"shared\" : false, \"allowedDependencies\" : [ \"order\" ], "
                + "\"dependencies\" : [ { \"target\" : \"order\", \"types\" : [ \"EVENT_LISTENER\" ] } ] }, "
                + "\"shipping\" : { \"displayName\" : \"Shipping\", \"basePackage\" : \"" + VALID + "shipping\", "
                + "\"nested\" : [], \"type\" : \"closed\", \"shared\" : false, \"allowedDependencies\" : "
                + "[ \"catalog :: spi\", \"order\" ], \"dependencies\" : [ { \"target\" : \"catalog\", \"types\" : "
                + "[ \"USES_COMPONENT\" ] }, { \"target\" : \"order\", \"types\" : [ \"DEFAULT\" ] } ] } }");
    }

    @Test
    void answersHeadWithTheHeadersOfGetAndNoBody() {
        // arrange
        HttpResponse<String> get = Http.get(endpoint);

        // act
        HttpResponse<String> response = Http.send("HEAD", endpoint);

        // assert
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).contains("application/json");
        assertThat(response.headers().firstValue("Content-Length"))
                .contains(String.valueOf(get.body().getBytes(StandardCharsets.UTF_8).length));
        assertThat(response.body()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE" })
    void rejectsEveryOtherMethod(String method) {
        // act
        HttpResponse<String> response = Http.send(method, endpoint);

        // assert
        assertThat(response.statusCode()).isEqualTo(405);
        assertThat(response.headers().firstValue("Allow")).contains("GET, HEAD");
        assertThat(response.body()).isEmpty();
    }
}
