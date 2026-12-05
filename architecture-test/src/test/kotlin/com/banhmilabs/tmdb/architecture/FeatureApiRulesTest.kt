package com.banhmilabs.tmdb.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.jupiter.api.Test

class FeatureApiRulesTest {
    private val apiFiles = Konsist.scopeFromProduction().filesMatching(Regex("cmp/feature/[^/]+/api"))

    @Test
    fun `feature api classes are routes, args or results`() {
        apiFiles.flatMap { it.classes(includeNested = true) }
            .assertTrue(additionalMessage = "Rule: a feature api class is a data class or an enum") {
                it.hasDataModifier || it.hasEnumModifier
            }
    }

    @Test
    fun `feature api objects are data objects`() {
        apiFiles.flatMap { it.objects(includeNested = true) }
            .assertTrue(additionalMessage = "Rule: a feature api object is a data object") { it.hasDataModifier }
    }

    @Test
    fun `feature api declares composables without implementing them`() {
        apiFiles.flatMap { it.functions(includeNested = true, includeLocal = true) }
            .filter { it.hasAnnotationWithName("Composable") }
            .assertTrue(additionalMessage = "Rule: a feature api composable is an abstract interface member") {
                !it.hasBlockBody && !it.hasExpressionBody
            }
    }
}
