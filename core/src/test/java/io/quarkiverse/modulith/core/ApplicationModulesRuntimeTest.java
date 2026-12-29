package io.quarkiverse.modulith.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.core.fixtures.shop.ShopApplication;

class ApplicationModulesRuntimeTest {

    static final ApplicationModules SHOP = ApplicationModules.of(ShopApplication.class, ClassLocations.TESTS);

    @Test
    void obtainsTheModulesFromTheSupplierOnceWhenFirstNeeded() {
        // arrange
        AtomicInteger calls = new AtomicInteger();
        Supplier<ApplicationModules> supplier = () -> {
            calls.incrementAndGet();
            return SHOP;
        };

        // act
        ApplicationModulesRuntime runtime = new ApplicationModulesRuntime(supplier, new FixedRuntime());
        int callsBeforeUse = calls.get();
        Class<?> userClass = runtime.getUserClass("bean", "name");
        int callsWithoutModel = calls.get();
        ApplicationModules first = runtime.get();
        boolean application = runtime.isApplicationClass(ApplicationModulesRuntimeTest.class);
        ApplicationModules second = runtime.get();

        // assert
        assertThat(callsBeforeUse).isZero();
        assertThat(userClass).isEqualTo(String.class);
        assertThat(callsWithoutModel).isZero();
        assertThat(first).isSameAs(SHOP);
        assertThat(second).isSameAs(SHOP);
        assertThat(application).isFalse();
        assertThat(calls).hasValue(1);
    }

    @Test
    void obtainsTheModulesOnceWhenThreadsAskAtTheSameTime() throws InterruptedException {
        // arrange
        AtomicInteger calls = new AtomicInteger();
        ApplicationModulesRuntime runtime = new ApplicationModulesRuntime(() -> {
            calls.incrementAndGet();
            return SHOP;
        }, new FixedRuntime());
        Thread[] threads = Stream.generate(() -> Thread.ofVirtual().unstarted(runtime::get)).limit(8)
                .toArray(Thread[]::new);

        // act
        for (Thread thread : threads) {
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }

        // assert
        assertThat(calls).hasValue(1);
        assertThat(runtime.get()).isSameAs(SHOP);
    }

    @Test
    void asksAgainAfterTheSupplierFailed() {
        // arrange
        AtomicInteger calls = new AtomicInteger();
        ApplicationModulesRuntime runtime = new ApplicationModulesRuntime(
                () -> calls.incrementAndGet() == 1 ? null : SHOP, new FixedRuntime());

        // act
        Throwable thrown = catchThrowable(runtime::get);
        ApplicationModules modules = runtime.get();

        // assert
        assertThat(thrown).isInstanceOf(IllegalStateException.class)
                .hasMessage("The supplier of the ApplicationModules returned null");
        assertThat(modules).isSameAs(SHOP);
    }

    static Stream<Arguments> nullArguments() {
        FixedRuntime runtime = new FixedRuntime();
        Supplier<ApplicationModules> supplier = () -> SHOP;
        return Stream.of(
                arguments((ThrowingCallable) () -> new ApplicationModulesRuntime((ApplicationModules) null, runtime),
                        "ApplicationModules must not be null!"),
                arguments((ThrowingCallable) () -> new ApplicationModulesRuntime((Supplier<ApplicationModules>) null,
                        runtime), "ApplicationModules must not be null!"),
                arguments((ThrowingCallable) () -> new ApplicationModulesRuntime(SHOP, null),
                        "ApplicationRuntime must not be null!"),
                arguments((ThrowingCallable) () -> new ApplicationModulesRuntime(supplier, null),
                        "ApplicationRuntime must not be null!"));
    }

    @ParameterizedTest
    @MethodSource("nullArguments")
    void rejectsNullArguments(ThrowingCallable call, String message) {
        // act
        Throwable thrown = catchThrowable(call);

        // assert
        assertThat(thrown).isExactlyInstanceOf(NullPointerException.class).hasMessage(message);
    }
}
