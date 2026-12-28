package io.quarkiverse.modulith.deployment.fixtures.model.springtype.billing;

/**
 * Declares the module without {@code @PackageInfo}: Spring Modulith's {@code @ApplicationModule} is meta-annotated
 * with it.
 */
@org.springframework.modulith.ApplicationModule(id = "invoicing", displayName = "Invoicing")
class BillingModule {
}
