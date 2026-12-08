package com.example.app.game.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Interdits d'AGENTS.md (règle 6) dans les dossiers de A : detekt ne les attrape pas tous
 * (pas de résolution de types). Échec = liste `fichier:ligne motif` à corriger.
 */
class ForbiddenPatternsTest {

    private val mainDirs = listOf("game/engine", "ui/game").map { File("src/main/kotlin/com/example/app/$it") }
    private val testDirs = listOf("game/engine", "ui/game").map { File("src/test/kotlin/com/example/app/$it") }

    private val forbiddenEverywhere = listOf("!!", "GlobalScope", "@Suppress", "Thread.sleep")
    private val forbiddenInMain = forbiddenEverywhere + "runBlocking"

    private fun violations(dirs: List<File>, patterns: List<String>): List<String> =
        dirs.flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
            .filter { it.name != "ForbiddenPatternsTest.kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    patterns.firstOrNull { line.contains(it) }?.let { "${file.path}:${index + 1} $it" }
                }
            }

    @Test
    fun `A's production code uses none of the forbidden constructs`() {
        assertEquals(emptyList<String>(), violations(mainDirs, forbiddenInMain))
    }

    @Test
    fun `A's tests use none of the forbidden constructs (runBlocking allowed)`() {
        assertEquals(emptyList<String>(), violations(testDirs, forbiddenEverywhere))
    }

    @Test
    fun `the scanned folders exist, so the check really runs`() {
        (mainDirs + testDirs).forEach { assertEquals(it.path, true, it.isDirectory) }
    }
}
