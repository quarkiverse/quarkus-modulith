package io.quarkiverse.modulith.deployment.docs;

/**
 * {@link DocsConfig} values for tests that call build steps directly.
 */
public record DocsSettings(boolean enabled, boolean devMode, String outputDirectory, boolean clean, Diagram diagram,
        Canvas canvas) implements DocsConfig {

    /**
     * @return the default settings, writing to the given directory
     */
    public static DocsConfig of(String outputDirectory, boolean clean) {
        return new DocsSettings(true, false, outputDirectory, clean, DiagramSettings.defaults(),
                CanvasSettings.of(CanvasGroupings.QUARKUS));
    }
}
