package io.quarkiverse.modulith.it.moduletests;

import java.util.List;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.ManagedType;

/**
 * Reads what Hibernate ORM mapped from the JPA metamodel.
 */
public final class MappedEntities {

    private MappedEntities() {
    }

    /**
     * @return the simple names of the mapped entity classes, sorted
     */
    public static List<String> entities(EntityManagerFactory factory) {
        return factory.getMetamodel().getEntities().stream().map(EntityType::getName).sorted().toList();
    }

    /**
     * @return the simple names of the mapped entity classes and mapped superclasses, sorted
     */
    public static List<String> managedTypes(EntityManagerFactory factory) {
        return factory.getMetamodel().getManagedTypes().stream().map(ManagedType::getJavaType)
                .map(Class::getSimpleName).sorted().toList();
    }
}
