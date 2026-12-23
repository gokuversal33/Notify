package com.example.notify.navigation

import java.io.File
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Catches a screen that exists in [Screens] but is not connected to the navigation graph.
 * Opening such a screen crashes the app, and the build still passes (Home was lost this way in 206fe22).
 *
 * The screen list comes from the compiled [Screens] class, so new screens are covered automatically.
 * Registrations are read from the navigation source files, because building the real graph needs Android.
 * This does not open any screen: it cannot tell whether a screen works once it is shown.
 */
class NavigationRegistrationTest {

    private val screenRoutes: Map<String, String> = Screens::class.java.declaredClasses
        .filter { Screens::class.java.isAssignableFrom(it) }
        .associate { it.simpleName to (it.getField("INSTANCE").get(null) as Screens).route }

    private val patternRoutes: Map<String, String> = Screens::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .associate { it.name to it.get(null) as String }

    // Unit tests run from the app module folder.
    private val sources: Map<String, String> = File("src/main/java/com/example/notify/navigation")
        .listFiles { file -> file.extension == "kt" }
        .orEmpty()
        .associate { it.name to it.readText().replace("\r\n", "\n").withoutComments() }

    /** One `fun NavGraphBuilder.xxxGraph(...)` and the text up to the next top-level function. */
    private val graphFunctions: Map<String, String> = sources.values
        .flatMap { it.split(Regex("(?m)^(?=(?:@Composable\\s+)?fun )")) }
        .mapNotNull { chunk ->
            Regex("^fun NavGraphBuilder\\.(\\w+)\\(").find(chunk)?.let { it.groupValues[1] to chunk }
        }
        .toMap()

    private val navHostSource: String = sources["NavGraph.kt"].orEmpty()

    @Test
    fun sourcesAndScreensAreFound() {
        assertTrue("No screens found in Screens.kt", screenRoutes.isNotEmpty())
        assertTrue("No nested graphs found in the navigation folder", graphFunctions.isNotEmpty())
        assertTrue("NavHost not found in NavGraph.kt", "NavHost(" in navHostSource)
    }

    @Test
    fun everyScreenIsRegisteredInTheNavigationGraph() {
        val registered = sources.values.flatMap { destinationsIn(it) + graphRoutesIn(it) }
        val missing = screenRoutes.filterValues { route ->
            registered.none { it == route || it.startsWith("$route/") }
        }
        assertEquals("Screens with no composable(...) or navigation(...)", emptySet<String>(), missing.keys)
    }

    @Test
    fun everyNestedGraphContainsItsStartScreen() {
        graphFunctions.forEach { (name, body) ->
            val start = startDestinationIn(body)
            assertTrue("$name starts at $start, but does not register it", start in destinationsIn(body))
        }
        val hostStart = startDestinationIn(navHostSource)
        val hostRoutes = destinationsIn(navHostSource) + graphFunctions.values.flatMap { graphRoutesIn(it) }
        assertTrue("NavHost starts at $hostStart, but nothing registers it", hostStart in hostRoutes)
    }

    @Test
    fun everyNestedGraphIsAddedToTheNavHost() {
        val notAdded = graphFunctions.keys.filterNot { Regex("\\b$it\\(").containsMatchIn(navHostSource) }
        assertEquals("Graphs never called in NavGraph.kt", emptyList<String>(), notAdded)
    }

    private fun destinationsIn(source: String): List<String> =
        Regex("\\bcomposable\\(\\s*(?:route\\s*=\\s*)?Screens\\.(\\w+)").findAll(source)
            .map { resolve(it.groupValues[1]) }.toList()

    private fun graphRoutesIn(source: String): List<String> =
        Regex("\\bnavigation\\(([^)]*)\\)").findAll(source)
            .mapNotNull { Regex("\\broute\\s*=\\s*Screens\\.(\\w+)").find(it.groupValues[1]) }
            .map { resolve(it.groupValues[1]) }.toList()

    private fun startDestinationIn(source: String): String {
        val match = Regex("\\bstartDestination\\s*=\\s*Screens\\.(\\w+)").find(source)
        return resolve(checkNotNull(match) { "No startDestination found" }.groupValues[1])
    }

    private fun resolve(name: String): String =
        checkNotNull(screenRoutes[name] ?: patternRoutes[name]) { "Unknown route: Screens.$name" }

    private fun String.withoutComments(): String =
        replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("//.*"), "")
}
