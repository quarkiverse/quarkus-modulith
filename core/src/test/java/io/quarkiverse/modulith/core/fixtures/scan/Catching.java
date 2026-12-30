package io.quarkiverse.modulith.core.fixtures.scan;

import java.util.concurrent.Callable;

/**
 * Catches exceptions in every place the scanner reads a {@code try} block from.
 */
public class Catching {

    Object guarded(Callable<Object> callable) {
        try {
            return callable.call();
        } catch (Target.Failure | Target.Refusal e) {
            return "failure";
        } catch (Exception e) {
            return "other";
        } finally {
            callable.hashCode();
        }
    }

    Runnable deferred(Callable<Object> callable) {
        return () -> {
            try {
                callable.call();
            } catch (Target.Failure e) {
                callable.hashCode();
            } catch (Exception e) {
                callable.notify();
            }
        };
    }
}
