package io.quarkiverse.modulith.it.springcompat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.it.springcompat.billing.BillingService;
import io.quarkiverse.modulith.it.springcompat.billing.InvoiceIssued;
import io.quarkiverse.modulith.it.springcompat.queue.SentMessages;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class SpringExternalizedTest {

    @Inject
    BillingService billing;

    @Inject
    SentMessages messages;

    @Test
    void externalizesAnEventThatKeepsSpringModulithsAnnotation() {
        // act
        billing.issue("i-1");

        // assert
        await().atMost(Duration.ofSeconds(10)).until(() -> !messages.sent().isEmpty());
        assertThat(messages.sent()).containsExactly("invoices::i-1=" + new InvoiceIssued("i-1"));
    }
}
