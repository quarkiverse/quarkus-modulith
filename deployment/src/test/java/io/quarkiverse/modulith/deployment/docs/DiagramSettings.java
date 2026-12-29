package io.quarkiverse.modulith.deployment.docs;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.quarkiverse.modulith.core.DependencyDepth;
import io.quarkiverse.modulith.core.DependencyType;
import io.quarkiverse.modulith.docs.DiagramStyle;
import io.quarkiverse.modulith.docs.ElementsWithoutRelationships;

/**
 * {@link DocsConfig.Diagram} values for tests.
 */
record DiagramSettings(DiagramStyle style, DependencyDepth dependencyDepth,
        Optional<List<DependencyType>> dependencyTypes,
        ElementsWithoutRelationships elementsWithoutRelationships, Map<String, String> skinParams,
        Optional<String> targetFileName, Optional<List<String>> exclusions,
        Optional<List<String>> targetOnly) implements DocsConfig.Diagram {

    /**
     * @return the default settings
     */
    static DiagramSettings defaults() {
        return new DiagramSettings(DiagramStyle.C4, DependencyDepth.IMMEDIATE, Optional.empty(),
                ElementsWithoutRelationships.HIDDEN, Map.of(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    DiagramSettings withSkinParams(Map<String, String> skinParams) {
        return new DiagramSettings(style, dependencyDepth, dependencyTypes, elementsWithoutRelationships, skinParams,
                targetFileName, exclusions, targetOnly);
    }

    DiagramSettings withTargetFileName(String targetFileName) {
        return new DiagramSettings(style, dependencyDepth, dependencyTypes, elementsWithoutRelationships, skinParams,
                Optional.of(targetFileName), exclusions, targetOnly);
    }

    DiagramSettings withExclusions(String... exclusions) {
        return new DiagramSettings(style, dependencyDepth, dependencyTypes, elementsWithoutRelationships, skinParams,
                targetFileName, Optional.of(List.of(exclusions)), targetOnly);
    }

    DiagramSettings withTargetOnly(String... targetOnly) {
        return new DiagramSettings(style, dependencyDepth, dependencyTypes, elementsWithoutRelationships, skinParams,
                targetFileName, exclusions, Optional.of(List.of(targetOnly)));
    }
}
