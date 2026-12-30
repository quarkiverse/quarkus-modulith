package io.quarkiverse.modulith.test;

/**
 * Profiles declared at several depths below an annotated test class, as in a test with {@code @Nested} classes.
 */
@ApplicationModuleTest(value = BootstrapMode.ALL_DEPENDENCIES, module = "order", extraIncludes = "audit")
class NestedProfiles {

    class Inner {

        public static class Profile extends ApplicationModuleTestProfile {
        }

        class Innermost {

            public static class Profile extends ApplicationModuleTestProfile {
            }
        }

        @ApplicationModuleTest(value = BootstrapMode.DIRECT_DEPENDENCIES, module = "billing")
        class Annotated {

            public static class Profile extends ApplicationModuleTestProfile {
            }
        }
    }
}
