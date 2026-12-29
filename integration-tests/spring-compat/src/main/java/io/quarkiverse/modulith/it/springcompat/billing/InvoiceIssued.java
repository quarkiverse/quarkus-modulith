package io.quarkiverse.modulith.it.springcompat.billing;

import org.springframework.modulith.events.Externalized;

/**
 * An event that keeps Spring Modulith's annotation, with a routing key in Spring's expression form.
 */
@Externalized("invoices::#{#this.number()}")
public record InvoiceIssued(String number) {
}
