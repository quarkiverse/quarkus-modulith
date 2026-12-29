package io.quarkiverse.modulith.it.externalizationpulsar;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.it.broker.BrokerContainer;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
public class PulsarExternalizationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String ORDERS = "persistent://public/default/orders";

    @BeforeEach
    void reset() {
        given().delete("/audit").then().statusCode(204);
        given().delete("/publications").then().statusCode(204);
    }

    @Test
    void sendsThePlacedOrderAsJsonWithTopicKeyAndProperties() {
        // act
        given().queryParam("tenant", "acme").post("/orders/placed-1/placed").then().statusCode(204);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/audit/received").then()
                .body("findAll { it.key == 'placed-1' }.topic", contains(ORDERS))
                .body("find { it.key == 'placed-1' }.value", equalTo("{\"id\":\"placed-1\",\"tenant\":\"acme\"}"))
                .body("find { it.key == 'placed-1' }.properties", equalTo(Map.of("tenant", "acme", "version", "2"))));
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications/completed").then()
                .body("findAll { it.event.contains('placed-1') }.status", contains("COMPLETED"))
                .body("findAll { it.event.contains('placed-1') }.completionAttempts", contains(1)));
    }

    @Test
    void firesEventExternalizedWithTheMessageIdOnceTheBrokerAccepted() {
        // act
        given().queryParam("tenant", "acme").post("/orders/metadata-1/placed").then().statusCode(204);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/audit/externalized").then()
                .body("findAll { it.target == 'orders::metadata-1' }.brokerResultType", contains("MessageId")));
    }

    @Test
    void routesTheSpringKeyExpressionToTheShipmentsTopic() {
        // act
        given().post("/orders/shipped-1/shipped").then().statusCode(204);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/audit/received").then()
                .body("findAll { it.key == 'shipped-1' }.topic", contains("persistent://public/default/shipments"))
                .body("find { it.key == 'shipped-1' }.value", equalTo("{\"id\":\"shipped-1\"}"))
                .body("find { it.key == 'shipped-1' }.properties", equalTo(Map.of())));
    }

    @Test
    void sendsAnExpressionTargetThroughTheDefaultChannelWhenItNamesItsTopic() {
        // act
        given().queryParam("region", "eu").post("/orders/rerouted-1/rerouted").then().statusCode(204);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/audit/received").then()
                .body("findAll { it.key == 'rerouted-1' }.topic", contains("persistent://public/default/eu-orders")));
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications/completed").then()
                .body("findAll { it.event.contains('rerouted-1') }.status", contains("COMPLETED")));
    }

    @Test
    void failsAnExpressionTargetThatTheProducerOfTheDefaultChannelCannotReach() {
        // act
        given().queryParam("region", "us").post("/orders/rerouted-2/rerouted").then().statusCode(204);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications/incomplete").then()
                .body("findAll { it.event.contains('rerouted-2') }.status", contains("FAILED")));
        given().get("/audit/received").then().body("findAll { it.key == 'rerouted-2' }", empty());
        given().get("/audit/externalized").then().body("findAll { it.target.contains('rerouted-2') }", empty());
    }

    @Test
    void keepsThePublicationFailedWhilePulsarIsDownAndDeliversItWhenRedelivered() {
        // arrange
        BrokerContainer pulsar = BrokerContainer.publishing(given().get("/audit/broker").then().extract().asString());

        // act
        pulsar.pause();
        try {
            given().queryParam("tenant", "acme").post("/orders/outage-1/placed").then().statusCode(204);
            await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications/incomplete").then()
                    .body("findAll { it.event.contains('outage-1') }.status", contains("FAILED")));
        } finally {
            pulsar.unpause();
        }
        String id = given().get("/publications/incomplete").then().extract()
                .path("find { it.event.contains('outage-1') }.id");
        given().post("/publications/" + id + "/redeliver").then().statusCode(200).body(equalTo("true"));

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications/completed").then()
                .body("findAll { it.event.contains('outage-1') }.status", contains("COMPLETED")));
        given().get("/publications/incomplete").then().body("findAll { it.event.contains('outage-1') }", empty());
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/audit/received").then()
                .body("findAll { it.key == 'outage-1' }", hasSize(greaterThanOrEqualTo(1)))
                .body("findAll { it.key == 'outage-1' }.topic", everyItem(equalTo(ORDERS))));
    }
}
