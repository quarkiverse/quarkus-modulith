package io.quarkiverse.modulith.core.par.boot.catalog.api;

import org.springframework.modulith.NamedInterface;
import org.springframework.modulith.PackageInfo;

/**
 * Stands in for a {@code package-info}, so its {@code @NamedInterface} exposes the whole package.
 */
@PackageInfo
@NamedInterface("api")
public class ApiPackage {
}
