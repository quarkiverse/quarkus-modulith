package io.quarkiverse.modulith.flyway.deployment;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.flywaydb.core.api.resource.LoadableResource;

/**
 * A migration file as quarkus-flyway hands it to Flyway: the relative path, which Flyway records as the script of the
 * migration, is the whole class path of the file.
 */
public final class StoredResource extends LoadableResource {

    private final String path;
    private final String content;

    /**
     * @param path the class path of the migration in the application
     * @param source the test resource with its content
     */
    public StoredResource(String path, String source) {
        this.path = path;
        try (InputStream stream = Objects.requireNonNull(
                StoredResource.class.getClassLoader().getResourceAsStream(source), source)) {
            this.content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Reader read() {
        return new StringReader(content);
    }

    @Override
    public String getAbsolutePath() {
        return path;
    }

    @Override
    public String getAbsolutePathOnDisk() {
        return path;
    }

    @Override
    public String getFilename() {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    @Override
    public String getRelativePath() {
        return path;
    }
}
