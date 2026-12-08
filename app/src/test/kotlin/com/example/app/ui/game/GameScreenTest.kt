package com.example.app.ui.game

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.app.R
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Role
import com.example.app.game.engine.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GameScreenTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `GameScreen displays the game canvas when session connected`() {
        rule.setContent {
            GameScreen(GamePreviewData.default, onEvent = {})
        }
        rule.onNodeWithTag(GameTags.CANVAS).assertIsDisplayed()
    }

    @Test
    fun `GameScreen displays the game canvas when session not connected`() {
        rule.setContent {
            GameScreen(GameUiState(), onEvent = {})
        }
        rule.onNodeWithTag(GameTags.CANVAS).assertIsDisplayed()
    }

    @Test
    fun `GameScreen with rotated state draws the level at 90 degrees`() {
        val state = GamePreviewData.rotated
        rule.setContent {
            GameScreen(state, onEvent = {})
        }
        rule.onNodeWithTag(GameTags.CANVAS).assertIsDisplayed()
        // Le rendu 90 deg est verifie par le snapshot Roborazzi GameScreen_rotated (CA4).
        assertNull(state.liveWorldAngleDeg)
        assertEquals(90.0, state.game?.worldAngleDeg ?: -1.0, 0.001)
    }

    @Test
    fun `GameScreen shows no panel when game is running and link connected`() {
        rule.setContent {
            GameScreen(GamePreviewData.default, onEvent = {})
        }
        rule.onNodeWithTag(GameTags.REPLAY).assertDoesNotExist()
        rule.onNodeWithTag(GameTags.RESULT).assertDoesNotExist()
        rule.onNodeWithTag(GameTags.DISCONNECTED).assertDoesNotExist()
        rule.onNodeWithTag(GameTags.EXIT).assertDoesNotExist()
    }

    @Test
    fun `GameScreen shows replay panel when game is won`() {
        var event: GameEvent? = null
        rule.setContent {
            GameScreen(GamePreviewData.won, onEvent = { event = it })
        }
        rule.onNodeWithTag(GameTags.RESULT)
            .assertTextEquals(RuntimeEnvironment.getApplication().getString(R.string.game_won))
        rule.onNodeWithTag(GameTags.REPLAY).assertIsDisplayed()
        rule.onNodeWithTag(GameTags.DISCONNECTED).assertDoesNotExist()

        rule.onNodeWithTag(GameTags.REPLAY).performClick()
        assertEquals(GameEvent.Replay, event)
    }

    @Test
    fun `GameScreen shows replay panel when game is lost`() {
        var event: GameEvent? = null
        rule.setContent {
            GameScreen(GamePreviewData.lost, onEvent = { event = it })
        }
        rule.onNodeWithTag(GameTags.RESULT)
            .assertTextEquals(RuntimeEnvironment.getApplication().getString(R.string.game_lost))
        rule.onNodeWithTag(GameTags.REPLAY).assertIsDisplayed()

        rule.onNodeWithTag(GameTags.REPLAY).performClick()
        assertEquals(GameEvent.Replay, event)
    }

    @Test
    fun `GameScreen shows disconnected panel with back button when link disconnected`() {
        var exited = false
        rule.setContent {
            GameScreen(GamePreviewData.disconnected, onEvent = {}, onExit = { exited = true })
        }
        rule.onNodeWithTag(GameTags.DISCONNECTED)
            .assertTextEquals(RuntimeEnvironment.getApplication().getString(R.string.game_disconnected))
        rule.onNodeWithTag(GameTags.EXIT).assertIsDisplayed()
        rule.onNodeWithTag(GameTags.REPLAY).assertDoesNotExist()

        rule.onNodeWithTag(GameTags.EXIT).performClick()
        assertTrue(exited)
    }

    @Test
    fun `GameScreen offers the next level after a win (05 CA4)`() {
        var event: GameEvent? = null
        rule.setContent {
            GameScreen(GamePreviewData.won, onEvent = { event = it })
        }

        rule.onNodeWithTag(GameTags.NEXT).performClick()
        assertEquals(GameEvent.Next, event)
    }

    @Test
    fun `GameScreen shows the end screen after the last level (05 CA4)`() {
        var event: GameEvent? = null
        rule.setContent {
            GameScreen(GamePreviewData.allLevelsDone, onEvent = { event = it })
        }
        rule.onNodeWithTag(GameTags.RESULT)
            .assertTextEquals(RuntimeEnvironment.getApplication().getString(R.string.game_all_levels_done))
        rule.onNodeWithTag(GameTags.REPLAY).assertDoesNotExist()

        rule.onNodeWithTag(GameTags.NEXT).performClick()
        assertEquals(GameEvent.Next, event)
    }

    @Test
    fun `GameScreen on the environment phone does not offer to replay a won level`() {
        rule.setContent {
            GameScreen(GamePreviewData.won.copy(canReplayWonLevel = false), onEvent = {})
        }
        rule.onNodeWithTag(GameTags.NEXT).assertIsDisplayed()
        rule.onNodeWithTag(GameTags.REPLAY).assertDoesNotExist()
    }

    @Test
    fun `the canvas describes the level, the player and the world angle in text`() {
        rule.setContent {
            GameScreen(GamePreviewData.rotated, onEvent = {})
        }
        rule.onNodeWithTag(GameTags.CANVAS).assert(
            SemanticsMatcher("decrit le niveau et l'angle") { node ->
                val key = SemanticsProperties.StateDescription
                val text = if (key in node.config) node.config[key] else ""
                text.contains(GameConfig.START_LEVEL_ID) && text.contains("90") && text.contains(GameStatus.RUNNING.name)
            }
        )
    }

    @Test
    fun `the character phone shows held touch controls that send press and release`() {
        val events = mutableListOf<GameEvent>()
        rule.setContent {
            GameScreen(GamePreviewData.default, onEvent = { events += it })
        }

        rule.onNodeWithTag(GameTags.LEFT).performTouchInput { down(center) }
        rule.onNodeWithTag(GameTags.LEFT).performTouchInput { up() }
        rule.onNodeWithTag(GameTags.JUMP).assertIsDisplayed()
        rule.onNodeWithTag(GameTags.DARK).assertIsDisplayed()
        rule.onNodeWithTag(GameTags.ROTATE_LEFT).assertDoesNotExist()

        assertEquals(listOf<GameEvent>(GameEvent.TouchMove(-1), GameEvent.TouchMove(0)), events.filterIsInstance<GameEvent.TouchMove>())
    }

    @Test
    fun `the environment phone shows rotate buttons, the hud names the level`() {
        val events = mutableListOf<GameEvent>()
        rule.setContent {
            GameScreen(GamePreviewData.default.copy(role = Role.ENVIRONMENT), onEvent = { events += it })
        }

        rule.onNodeWithTag(GameTags.ROTATE_RIGHT).performTouchInput { down(center) }
        rule.onNodeWithTag(GameTags.ROTATE_RIGHT).performTouchInput { up() }
        rule.onNodeWithTag(GameTags.LEFT).assertDoesNotExist()
        rule.onNodeWithTag(GameTags.HUD).assertIsDisplayed()

        assertEquals(listOf<GameEvent>(GameEvent.TouchRotate(1)), events)
    }

    @Test
    fun `no controls once the game is over`() {
        rule.setContent {
            GameScreen(GamePreviewData.lost, onEvent = {})
        }
        rule.onNodeWithTag(GameTags.LEFT).assertDoesNotExist()
        rule.onNodeWithTag(GameTags.JUMP).assertDoesNotExist()
    }
}
