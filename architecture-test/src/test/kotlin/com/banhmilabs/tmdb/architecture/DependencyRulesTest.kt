package com.banhmilabs.tmdb.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Test

private const val COMPOSE_RUNTIME = "androidx.compose.runtime."
private const val COMPOSE_MODIFIER = "androidx.compose.ui.Modifier"

class DependencyRulesTest {
    private val production = Konsist.scopeFromProduction()
    private val forbiddenInImpl =
        Regex(Regex.escape(ROOT_PACKAGE) + """\.(cmp\.feature\.[^.]+\.impl|service\.[^.]+\.data)(\..*)?""")
    private val frameworks = listOf(
        "io.ktor",
        "app.cash.sqldelight",
        "androidx.",
        "org.jetbrains.compose",
        "org.koin",
        "android.",
        "platform.",
    )

    @Test
    fun `model and domain use no frameworks`() {
        production.filesMatching(Regex("core/model|service/[^/]+/domain"))
            .assertFalse(additionalMessage = "Rule: model and domain use no frameworks") {
                it.importsAnyOf(frameworks)
            }
    }

    @Test
    fun `feature api uses no frameworks but the Compose runtime and Modifier`() {
        production.filesMatching(Regex("cmp/feature/[^/]+/api"))
            .assertFalse(
                additionalMessage = "Rule: feature api uses no frameworks but the Compose runtime and Modifier",
            ) { file ->
                file.imports.any { import ->
                    frameworks.any(import.name::startsWith) &&
                        !import.name.startsWith(COMPOSE_RUNTIME) &&
                        import.name != COMPOSE_MODIFIER
                }
            }
    }

    @Test
    fun `domain imports no data, fake or infrastructure`() {
        val forbidden = Regex(
            Regex.escape(ROOT_PACKAGE) +
                """\.(service\.[^.]+\.(data|fake)|core\.(network|database|datastore|security|di))(\..*)?""",
        )
        production.filesMatching(Regex("service/[^/]+/domain"))
            .assertFalse(additionalMessage = "Rule: domain imports no data, fake or infrastructure") {
                it.importsMatching(forbidden)
            }
    }

    @Test
    fun `model depends on nothing in the app`() {
        production.filesMatching(Regex("core/model"))
            .assertFalse(additionalMessage = "Rule: model depends on nothing in the app") { file ->
                val model = packageOf("core/model")
                file.imports.any { it.name.startsWith("$ROOT_PACKAGE.") && !it.name.startsWith(model) }
            }
    }

    @Test
    fun `infrastructure does not depend on services or di`() {
        val upperLayers = listOf("$ROOT_PACKAGE.service.", packageOf("core/di") + ".")
        production.filesMatching(Regex("core/(network|database|datastore)"))
            .assertFalse(additionalMessage = "Rule: infrastructure does not depend on services or di") {
                it.importsAnyOf(upperLayers)
            }
    }

    @Test
    fun `feature impl imports no other feature impl and no service data`() {
        production.filesMatching(Regex("cmp/feature/[^/]+/impl"))
            .assertFalse(
                additionalMessage = "Rule: feature impl imports no other feature impl and no service data",
            ) { file ->
                val own = file.modulePath()?.let(::packageOf).orEmpty()
                file.imports.any { forbiddenInImpl.matches(it.name) && !it.name.startsWith(own) }
            }
    }

    @Test
    fun `shared core imports no app`() {
        production.filesMatching(Regex("(core|service)/.+"))
            .assertFalse(additionalMessage = "Rule: shared core imports no app") {
                it.importsAnyOf(listOf("$ROOT_PACKAGE.cmp."))
            }
    }
}
