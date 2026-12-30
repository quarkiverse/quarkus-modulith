package io.quarkiverse.modulith.it.eventsjsonb;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class JsonbRegistryTest {

    static final Duration TIMEOUT = Duration.ofSeconds(30);
    static final String ORDER_PLACED = "OrderPlaced[orderId=o-1, customer=Customer[name=Ada, address=Address[street=Main St 1,"
            + " city=Recife]], lines=[OrderLine[sku=book, quantity=2], OrderLine[sku=pen, quantity=1]], status=PLACED,"
            + " placedAt=2026-11-16T13:00:05Z, deliveryDate=2026-11-20, deliveryWindow=PT4H, total=42.50,"
            + " note=Optional[leave at the door]]";
    static final String ORDER_PLACED_JSON = "{\"customer\":{\"address\":{\"city\":\"Recife\",\"street\":\"Main St 1\"},"
            + "\"name\":\"Ada\"},\"deliveryDate\":\"2026-11-20\",\"deliveryWindow\":\"PT4H\",\"lines\":[{\"quantity\":2,"
            + "\"sku\":\"book\"},{\"quantity\":1,\"sku\":\"pen\"}],\"note\":\"leave at the door\",\"orderId\":\"o-1\","
            + "\"placedAt\":\"2026-11-16T13:00:05Z\",\"status\":\"PLACED\",\"total\":42.50}";

    @BeforeEach
    void clear() {
        given().delete("/publications").then().statusCode(204);
    }

    @Test
    void serializesWithJsonbInAnApplicationWithoutJackson() {
        // act
        var response = given().get("/serializer");

        // assert
        response.then().statusCode(200)
                .body("serializer", equalTo("io.quarkiverse.modulith.events.jsonb.JsonbEventSerializer"))
                .body("jacksonPresent", is(false));
    }

    @Test
    void deliversARecordWithNestedValuesACollectionAnEnumAndTimes() {
        // act
        given().post("/orders/o-1").then().statusCode(204);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> {
            given().get("/received").then().statusCode(200).body("", contains(ORDER_PLACED));
            given().get("/publications").then().statusCode(200)
                    .body("status", contains("COMPLETED"))
                    .body("eventType", contains("io.quarkiverse.modulith.it.eventsjsonb.orders.OrderPlaced"))
                    .body("serializedEvent", contains(ORDER_PLACED_JSON));
        });
    }

    @Test
    void readsAFailedDeliveryBackFromTheStoreAndDeliversItAgain() {
        // arrange
        given().post("/failures/1").then().statusCode(204);
        given().post("/orders/o-1").then().statusCode(204);
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications").then().statusCode(200)
                .body("status", contains("FAILED")));
        given().get("/received").then().statusCode(200).body("", empty());

        // act
        String resubmitted = given().post("/publications/resubmission").then().statusCode(200).extract().asString();

        // assert
        assertThat(resubmitted).isEqualTo("1");
        await().atMost(TIMEOUT).untilAsserted(() -> {
            given().get("/received").then().statusCode(200).body("", contains(ORDER_PLACED));
            given().get("/publications").then().statusCode(200).body("status", contains("COMPLETED"));
        });
    }

    @Test
    void readsBackAClassWithConstructorOnlyFieldsAndTheSubtypesOfAListenedSupertype() {
        // arrange
        given().post("/failures/3").then().statusCode(204);
        given().post("/orders/o-2/payment").then().statusCode(204);
        given().post("/orders/o-2/dispatch").then().statusCode(204);
        given().post("/orders/o-2/delivery").then().statusCode(204);
        await().atMost(TIMEOUT).untilAsserted(() -> given().get("/publications").then().statusCode(200)
                .body("status", contains("FAILED", "FAILED", "FAILED")));

        // act
        given().post("/publications/resubmission").then().statusCode(200);

        // assert
        await().atMost(TIMEOUT).untilAsserted(() -> {
            given().get("/received").then().statusCode(200).body("", containsInAnyOrder(
                    "PaymentReceived[orderId=o-2, amount=42.50]",
                    "ShipmentDispatched[orderId=o-2, carrier=post]",
                    "ShipmentDelivered[orderId=o-2, deliveredAt=2026-11-20T09:30]"));
            given().get("/publications").then().statusCode(200)
                    .body("status", everyItem(equalTo("COMPLETED")))
                    .body("eventType", containsInAnyOrder(
                            "io.quarkiverse.modulith.it.eventsjsonb.orders.PaymentReceived",
                            "io.quarkiverse.modulith.it.eventsjsonb.orders.ShipmentDispatched",
                            "io.quarkiverse.modulith.it.eventsjsonb.orders.ShipmentDelivered"));
        });
    }

    /**
     * A row whose type no listener takes is not bound to its class: the resubmission fails it like a row whose class
     * is gone, and the listener it names is not called.
     */
    @Test
    void neverBindsAStoredTypeNoListenerTakes() {
        // arrange
        given().post("/publications/intruder").then().statusCode(204);

        // act
        String resubmitted = given().post("/publications/resubmission").then().statusCode(200).extract().asString();

        // assert
        assertThat(resubmitted).isEqualTo("0");
        given().get("/publications/intruder/bound").then().statusCode(200).body(equalTo("0"));
        given().get("/publications").then().statusCode(200)
                .body("eventType", contains("io.quarkiverse.modulith.it.eventsjsonb.Intruder"))
                .body("status", contains("FAILED"))
                .body("attempts", contains(1));
        given().get("/received").then().statusCode(200).body("", empty());
    }

    @Test
    void roundTripsTheMomentsThroughTheEventSerializer() {
        // act
        var response = given().get("/moments");

        // assert
        response.then().statusCode(200)
                .body("readBack", everyItem(is(true)))
                .body("type", contains("SecondHasPassed", "MinuteHasPassed", "HourHasPassed", "DayHasPassed",
                        "WeekHasPassed", "MonthHasPassed", "QuarterHasPassed", "YearHasPassed", "ShiftedQuarter"))
                .body("json", contains("{\"time\":\"2026-11-16T13:00:05\"}", "{\"time\":\"2026-11-16T13:05:00\"}",
                        "{\"time\":\"2026-11-16T13:00:00\"}", "{\"date\":\"2026-11-16\"}",
                        "{\"year\":2026,\"week\":46,\"locale\":\"en-US\",\"startDate\":\"2026-11-08\","
                                + "\"endDate\":\"2026-11-14\"}",
                        "{\"month\":\"2026-02\"}", "{\"year\":2026,\"quarter\":{\"quarter\":\"Q3\",\"startMonth\":2}}",
                        "{\"year\":2026}", "{\"quarter\":\"Q4\",\"startMonth\":4}"));
    }
}
