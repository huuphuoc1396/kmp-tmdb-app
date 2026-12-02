package com.banhmilabs.tmdb.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ModuleTypeTest {
    @Test
    fun coreModulesMapToTheirKinds() {
        assertEquals(ModuleType(ModuleKind.COMMON), moduleTypeOf(":core:common"))
        assertEquals(ModuleType(ModuleKind.MODEL), moduleTypeOf(":core:model"))
        assertEquals(ModuleType(ModuleKind.SECURITY), moduleTypeOf(":core:security"))
        assertEquals(ModuleType(ModuleKind.INFRA), moduleTypeOf(":core:network"))
        assertEquals(ModuleType(ModuleKind.INFRA), moduleTypeOf(":core:database"))
        assertEquals(ModuleType(ModuleKind.INFRA), moduleTypeOf(":core:datastore"))
        assertEquals(ModuleType(ModuleKind.TESTING), moduleTypeOf(":core:testing"))
        assertEquals(ModuleType(ModuleKind.DI), moduleTypeOf(":core:di"))
        assertEquals(ModuleType(ModuleKind.IOS_SDK), moduleTypeOf(":core:ios"))
    }

    @Test
    fun serviceModulesCarryTheirContext() {
        assertEquals(ModuleType(ModuleKind.DOMAIN, "title"), moduleTypeOf(":service:title:domain"))
        assertEquals(ModuleType(ModuleKind.DATA, "favorites"), moduleTypeOf(":service:favorites:data"))
        assertEquals(ModuleType(ModuleKind.FAKE, "settings"), moduleTypeOf(":service:settings:fake"))
    }

    @Test
    fun featureModulesCarryTheirFeatureAndApp() {
        assertEquals(ModuleType(ModuleKind.FEATURE_API, "cart", "cmp"), moduleTypeOf(":cmp:feature:cart:api"))
        assertEquals(ModuleType(ModuleKind.FEATURE_IMPL, "home", "cmp"), moduleTypeOf(":cmp:feature:home:impl"))
    }

    @Test
    fun oldFeatureModuleNamesAreUnknown() {
        assertNull(moduleTypeOf(":cmp:feature:home:ui"))
        assertNull(moduleTypeOf(":cmp:feature:details:nav"))
    }

    @Test
    fun designsystemBelongsToAnApp() {
        assertEquals(ModuleType(ModuleKind.DESIGNSYSTEM, app = "cmp"), moduleTypeOf(":cmp:designsystem"))
    }

    @Test
    fun composeAppPathIsApp() {
        assertEquals(ModuleType(ModuleKind.APP, app = "cmp"), moduleTypeOf(":cmp:composeApp"))
    }

    @Test
    fun androidAppPathIsAndroidApp() {
        assertEquals(ModuleType(ModuleKind.ANDROID_APP, app = "cmp"), moduleTypeOf(":cmp:androidApp"))
    }

    @Test
    fun unknownPathsReturnNull() {
        listOf(
            ":core:foo",
            ":core:foo:bar",
            ":core:domain",
            ":core:data",
            ":service:title",
            ":service:title:impl",
            ":core:designsystem",
            ":feature:home:impl",
            ":feature:details:api",
            ":cmp",
            ":cmp:feature:home",
            ":cmp:android:feature:home:impl",
            ":cmp:desktopApp",
            ":apps:cmp:composeApp",
            ":tools:x",
            ":architecture-test",
        ).forEach { assertNull(moduleTypeOf(it), it) }
    }
}
