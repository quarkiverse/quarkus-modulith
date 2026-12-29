package io.quarkiverse.modulith.events.deployment.shapes;

/**
 * A default constructor and a getter, but no setter.
 */
public class ReadOnlyBean {

    private String id = "default";

    public static ReadOnlyBean of(String id) {
        ReadOnlyBean bean = new ReadOnlyBean();
        bean.id = id;
        return bean;
    }

    public String getId() {
        return id;
    }
}
