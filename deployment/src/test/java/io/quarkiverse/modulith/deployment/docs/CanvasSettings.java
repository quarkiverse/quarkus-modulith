package io.quarkiverse.modulith.deployment.docs;

import java.util.Optional;

/**
 * {@link DocsConfig.Canvas} values for tests.
 */
record CanvasSettings(CanvasGroupings groupings, boolean revealInternals, boolean revealEmptyLines,
        Optional<String> apiBase, Optional<String> targetFileName) implements DocsConfig.Canvas {

    /**
     * @return the default settings with the given groupings
     */
    static CanvasSettings of(CanvasGroupings groupings) {
        return new CanvasSettings(groupings, false, false, Optional.empty(), Optional.empty());
    }

    CanvasSettings withTargetFileName(String targetFileName) {
        return new CanvasSettings(groupings, revealInternals, revealEmptyLines, apiBase, Optional.of(targetFileName));
    }
}
