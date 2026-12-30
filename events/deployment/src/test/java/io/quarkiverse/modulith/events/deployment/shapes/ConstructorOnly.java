package io.quarkiverse.modulith.events.deployment.shapes;

/**
 * Fields only set by the constructor, no annotation.
 */
public class ConstructorOnly {

    private final String id;
    private final int count;

    public ConstructorOnly(String id, int count) {
        this.id = id;
        this.count = count;
    }

    public String getId() {
        return id;
    }

    public int getCount() {
        return count;
    }
}
