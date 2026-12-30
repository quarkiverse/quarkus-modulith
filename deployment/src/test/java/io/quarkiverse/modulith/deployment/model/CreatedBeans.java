package io.quarkiverse.modulith.deployment.model;

import java.util.Objects;

import jakarta.enterprise.inject.spi.Bean;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.inject.Singleton;

import io.quarkus.arc.Arc;

/**
 * Tells whether the instance of a {@code @Singleton} bean exists, without creating it.
 */
final class CreatedBeans {

    private CreatedBeans() {
    }

    static boolean isCreated(Class<?> type) {
        BeanManager beanManager = Arc.container().beanManager();
        Bean<?> bean = beanManager.resolve(beanManager.getBeans(type));
        return Objects.nonNull(Arc.container().getActiveContext(Singleton.class).get(bean));
    }
}
