package com.banhmilabs.tmdb.buildlogic

import org.gradle.api.GradleException
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows

class DependencyRulesTest {
    @Test
    fun dataToAnotherContextDataIsRejected() {
        assertRejected(":service:title:data", ":service:favorites:data")
    }

    @Test
    fun dataToOwnDomainIsAllowed() {
        assertAllowed(":service:title:data", ":service:title:domain")
        assertAllowed(":service:title:data", ":core:network")
        assertAllowed(":service:title:data", ":core:database")
        assertAllowed(":service:title:data", ":core:common")
    }

    @Test
    fun dataMayUseSecurityAndInfra() {
        assertAllowed(":service:title:data", ":core:security")
        assertAllowed(":service:title:data", ":core:datastore")
    }

    @Test
    fun dataToOtherContextDomainIsRejected() {
        assertRejected(":service:title:data", ":service:favorites:domain")
    }

    @Test
    fun iosSdkMayDependOnSharedCore() {
        assertAllowed(":core:ios", ":core:di")
        assertAllowed(":core:ios", ":service:settings:domain")
        assertAllowed(":core:ios", ":core:common")
    }

    @Test
    fun nothingDependsOnIosSdk() {
        assertRejected(":core:di", ":core:ios")
        assertRejected(":cmp:composeApp", ":core:ios")
    }

    @Test
    fun iosSdkNeverDependsOnAnApp() {
        assertRejected(":core:ios", ":cmp:designsystem")
    }

    @Test
    fun implToImplIsRejected() {
        assertRejected(":cmp:feature:home:impl", ":cmp:feature:details:impl")
    }

    @Test
    fun implToDataIsRejected() {
        assertRejected(":cmp:feature:home:impl", ":service:title:data")
        assertRejected(":cmp:feature:home:impl", ":core:network")
    }

    @Test
    fun fakeToDataIsRejected() {
        assertRejected(":service:title:fake", ":service:title:data")
        assertRejected(":service:title:fake", ":service:title:data", testScope = true)
    }

    @Test
    fun domainToAllowlistedDomainIsAllowed() {
        assertAllowed(":service:title:domain", ":service:favorites:domain")
    }

    @Test
    fun domainToOtherDomainIsRejected() {
        assertRejected(":service:favorites:domain", ":service:title:domain")
        assertRejected(":service:settings:domain", ":service:title:domain")
        assertRejected(":service:title:domain", ":service:title:data")
        assertRejected(":service:title:domain", ":core:network")
    }

    @Test
    fun allowlistChainIsReported() {
        assertNotNull(DependencyRules.allowlistViolation(setOf("a" to "b", "b" to "c")))
    }

    @Test
    fun shippedAllowlistIsValid() {
        assertNull(DependencyRules.allowlistViolation())
    }

    @Test
    fun chainedAllowlistFailsTheBuild() {
        assertThrows<GradleException> {
            DependencyRules.requireValidAllowlist(setOf("a" to "b", "b" to "c"))
        }
    }

    @Test
    fun shippedAllowlistPasses() {
        assertDoesNotThrow { DependencyRules.requireValidAllowlist() }
    }

    @Test
    fun fakeAndTestingAllowedOnlyInTestScope() {
        assertRejected(":cmp:feature:home:impl", ":service:title:fake")
        assertAllowed(":cmp:feature:home:impl", ":service:title:fake", testScope = true)
        assertRejected(":service:title:data", ":core:testing")
        assertAllowed(":service:title:data", ":core:testing", testScope = true)
    }

    @Test
    fun kernelAndInfrastructureFollowTable() {
        assertRejected(":core:common", ":core:model")
        assertRejected(":core:model", ":core:common")
        assertAllowed(":core:network", ":core:security")
        assertAllowed(":core:network", ":core:common")
        assertRejected(":core:network", ":core:database")
        assertRejected(":core:security", ":core:network")
        assertAllowed(":core:di", ":service:title:data")
    }

    @Test
    fun featureTypesFollowTable() {
        assertAllowed(":cmp:feature:home:impl", ":cmp:feature:details:api")
        assertAllowed(":cmp:feature:home:impl", ":cmp:feature:favorites:api")
        assertAllowed(":cmp:feature:home:impl", ":service:title:domain")
        assertAllowed(":cmp:feature:home:impl", ":cmp:designsystem")
        assertAllowed(":cmp:feature:details:api", ":core:model")
        assertRejected(":cmp:feature:details:api", ":core:common")
        assertRejected(":cmp:feature:details:api", ":service:title:domain")
        assertAllowed(":cmp:designsystem", ":core:model")
        assertRejected(":cmp:designsystem", ":service:title:domain")
    }

    @Test
    fun sharedCoreNeverDependsOnAnApp() {
        assertRejected(":core:di", ":cmp:feature:home:impl")
        assertRejected(":core:model", ":cmp:designsystem")
        assertRejected(":service:title:domain", ":cmp:feature:details:api")
        assertRejected(":core:di", ":cmp:designsystem", testScope = true)
    }

    @Test
    fun androidAppMayDependOnComposeApp() {
        assertAllowed(":cmp:androidApp", ":cmp:composeApp")
    }

    @Test
    fun appShellMayDependOnSharedCoreAndOwnApp() {
        assertAllowed(":cmp:composeApp", ":cmp:designsystem")
        assertAllowed(":cmp:composeApp", ":cmp:feature:home:impl")
        assertAllowed(":cmp:composeApp", ":core:di")
        assertAllowed(":cmp:androidApp", ":core:di")
        assertAllowed(":cmp:composeApp", ":service:settings:domain")
    }

    @Test
    fun appShellUsesFakeOnlyInTests() {
        assertRejected(":cmp:composeApp", ":service:settings:fake")
        assertAllowed(":cmp:composeApp", ":service:settings:fake", testScope = true)
    }

    @Test
    fun diUsesFakeAndTestingOnlyInTests() {
        assertRejected(":core:di", ":service:title:fake")
        assertAllowed(":core:di", ":service:title:fake", testScope = true)
        assertRejected(":core:di", ":core:testing")
        assertAllowed(":core:di", ":core:testing", testScope = true)
    }

    private fun violation(from: String, to: String, testScope: Boolean): String? =
        DependencyRules.violation(type(from), type(to), testScope)

    private fun assertAllowed(from: String, to: String, testScope: Boolean = false) {
        assertNull(violation(from, to, testScope), "$from -> $to should be allowed")
    }

    private fun assertRejected(from: String, to: String, testScope: Boolean = false) {
        assertNotNull(violation(from, to, testScope), "$from -> $to should be rejected")
    }

    private fun type(path: String) = requireNotNull(moduleTypeOf(path)) { path }
}
