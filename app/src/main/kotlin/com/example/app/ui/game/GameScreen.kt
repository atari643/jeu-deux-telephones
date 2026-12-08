package com.example.app.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.R
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.LinkState
import com.example.app.game.contract.PlayerState
import com.example.app.game.contract.Role
import com.example.app.game.engine.GameConfig
import com.example.app.ui.theme.AppTheme
import kotlinx.coroutines.isActive
import org.koin.androidx.compose.koinViewModel

/** testTags de l'ecran : utilises par les tests ET par les dumps UI (tools/see.ps1). */
object GameTags {
    const val CANVAS = "game_canvas"
    const val RESULT = "game_result"
    const val REPLAY = "game_replay"
    const val NEXT = "game_next"
    const val DISCONNECTED = "game_disconnected"
    const val EXIT = "game_exit"
    const val HUD = "game_hud"
    const val LEFT = "game_left"
    const val RIGHT = "game_right"
    const val JUMP = "game_jump"
    const val DARK = "game_dark"
    const val ROTATE_LEFT = "game_rotate_left"
    const val ROTATE_RIGHT = "game_rotate_right"
}

/**
 * Point d'entree avec etat : recupere le ViewModel (Koin) et delegue a l'ecran sans etat.
 * C'est ICI UNIQUEMENT que vit la boucle d'images : chaque frame envoie un
 * [GameEvent.Frame] au ViewModel, qui fait avancer le moteur a pas fixe.
 * [onExit] retourne au lobby (CA5 : liaison decollee).
 */
@Composable
fun GameRoute(
    onExit: () -> Unit = {},
    viewModel: GameViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // En arriere-plan, plus d'images : au retour, on repart de zero sans rattraper le temps perdu.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.onEvent(GameEvent.Pause) }
    LaunchedEffect(Unit) {
        while (isActive) {
            withFrameNanos { timeNanos -> viewModel.onEvent(GameEvent.Frame(timeNanos)) }
        }
    }
    GameScreen(state = state, onEvent = viewModel::onEvent, onExit = onExit)
}

/** Ecran SANS etat : tout vient de [state], tout sort par [onEvent]/[onExit]. */
@Composable
fun GameScreen(
    state: GameUiState,
    onEvent: (GameEvent) -> Unit,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {}
) {
    val game = state.game
    val angle = state.liveWorldAngleDeg ?: game?.worldAngleDeg ?: 0.0
    // Contenu du Canvas decrit en texte : accessibilite et dumps UI (tools/see.ps1).
    val canvasDescription =
        if (game == null) {
            stringResource(R.string.game_canvas_waiting)
        } else {
            stringResource(R.string.game_canvas_state, game.levelId, game.player.x, game.player.y, angle, game.status.name)
        }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag(GameTags.CANVAS)
                .semantics { stateDescription = canvasDescription }
        ) {
            if (game == null) return@Canvas
            drawGame(state.level, game, angle, state.darkWorld)
        }
        if (game != null) Hud(state, game.levelId, Modifier.align(Alignment.TopCenter))
        if (game?.status == GameStatus.RUNNING && state.linkState != LinkState.DISCONNECTED) {
            TouchControlsBar(state.role, onEvent, Modifier.align(Alignment.BottomCenter))
        }
        when {
            // CA5 : la decollee prime : message + retour au lobby.
            state.linkState == LinkState.DISCONNECTED -> DisconnectedPanel(onExit)

            // 05-niveaux CA4 : victoire -> « Niveau suivant » ; apres le dernier, ecran de fin.
            game?.status == GameStatus.WON && state.hasNextLevel -> ResultPanel(
                resultText = stringResource(R.string.game_won),
                onReplay = { onEvent(GameEvent.Replay) }.takeIf { state.canReplayWonLevel },
                next = stringResource(R.string.game_next_level) to { onEvent(GameEvent.Next) }
            )

            game?.status == GameStatus.WON -> ResultPanel(
                resultText = stringResource(R.string.game_all_levels_done),
                onReplay = null,
                next = stringResource(R.string.game_restart_levels) to { onEvent(GameEvent.Next) }
            )

            // CA5 : panneau de fin de partie avec bouton « Rejouer ».
            game?.status == GameStatus.LOST -> ResultPanel(
                resultText = stringResource(R.string.game_lost),
                onReplay = { onEvent(GameEvent.Replay) }
            )

            else -> Unit
        }
    }
}

/**
 * Panneau de fin de partie (WON/LOST) : texte du resultat, bouton « Rejouer » (CA5) si
 * [onReplay] n'est pas nul, et bouton [next] (libelle, action) apres une victoire (05 CA4).
 */
@Composable
private fun ResultPanel(resultText: String, onReplay: (() -> Unit)?, next: Pair<String, () -> Unit>? = null) {
    Column(
        modifier = Modifier.panelBackground(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = resultText,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(GameTags.RESULT)
        )
        if (next != null) {
            Button(onClick = next.second, modifier = Modifier.testTag(GameTags.NEXT)) {
                Text(next.first)
            }
        }
        if (onReplay != null) {
            Button(onClick = onReplay, modifier = Modifier.testTag(GameTags.REPLAY)) {
                Text(stringResource(R.string.game_replay))
            }
        }
    }
}

/** Bandeau du haut : numero et nom du niveau, role de ce telephone. */
@Composable
private fun Hud(state: GameUiState, levelId: String, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().statusBarsPadding().padding(16.dp).testTag(GameTags.HUD),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.game_hud_level, state.levelNumber, state.levelCount, stringResource(levelNameRes(levelId))),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        val hint = when (state.role) {
            Role.CHARACTER -> stringResource(R.string.game_hint_character)
            Role.ENVIRONMENT -> stringResource(R.string.game_hint_environment)
            null -> ""
        }
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = HINT_ALPHA),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Boutons tactiles de secours (decision 0003) : personnage = course, Ombre et Saut tenus ;
 * environnement = rotation par crans. Ils completent les capteurs, ils ne les remplacent pas.
 */
@Composable
private fun TouchControlsBar(role: Role?, onEvent: (GameEvent) -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (role) {
            Role.CHARACTER -> {
                HoldButton(stringResource(R.string.game_control_left), GameTags.LEFT) { onEvent(GameEvent.TouchMove(if (it) -1 else 0)) }
                HoldButton(stringResource(R.string.game_control_right), GameTags.RIGHT) { onEvent(GameEvent.TouchMove(if (it) 1 else 0)) }
                Spacer(Modifier.weight(1f))
                HoldButton(stringResource(R.string.game_control_dark), GameTags.DARK) { onEvent(GameEvent.TouchDark(it)) }
                HoldButton(stringResource(R.string.game_control_jump), GameTags.JUMP) { onEvent(GameEvent.TouchJump(it)) }
            }

            Role.ENVIRONMENT -> {
                Spacer(Modifier.weight(1f))
                HoldButton(stringResource(R.string.game_control_rotate_left), GameTags.ROTATE_LEFT) {
                    if (it) onEvent(GameEvent.TouchRotate(-1))
                }
                HoldButton(stringResource(R.string.game_control_rotate_right), GameTags.ROTATE_RIGHT) {
                    if (it) onEvent(GameEvent.TouchRotate(1))
                }
                Spacer(Modifier.weight(1f))
            }

            null -> Unit
        }
    }
}

/** Bouton rond qui signale l'appui (true) puis le relachement (false). */
@Composable
private fun HoldButton(label: String, tag: String, onHold: (Boolean) -> Unit) {
    val currentOnHold by rememberUpdatedState(onHold)
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = CONTROL_ALPHA),
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .size(64.dp)
            .testTag(tag)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    currentOnHold(true)
                    tryAwaitRelease()
                    currentOnHold(false)
                })
            }
    ) {
        Box(contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.titleSmall) }
    }
}

private const val HINT_ALPHA = 0.8f
private const val CONTROL_ALPHA = 0.85f

/** Fond des panneaux : le texte reste lisible par-dessus les murs du niveau. */
@Composable
private fun Modifier.panelBackground(): Modifier =
    padding(horizontal = 24.dp)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), MaterialTheme.shapes.large)
        .padding(24.dp)

/** Panneau de decollee : message + bouton retour au lobby (CA5). */
@Composable
private fun DisconnectedPanel(onExit: () -> Unit) {
    Column(
        modifier = Modifier.panelBackground(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.game_disconnected),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(GameTags.DISCONNECTED)
        )
        Button(onClick = onExit, modifier = Modifier.testTag(GameTags.EXIT)) {
            Text(stringResource(R.string.game_back_to_lobby))
        }
    }
}

/**
 * Etats d'exemple partages par les @Preview et par ScreenCatalog (tests).
 * Le joueur est pose sur le sol du niveau de depart (pieds en y = 5.0, CA4).
 */
object GamePreviewData {
    val default = GameUiState(
        role = Role.CHARACTER,
        linkState = LinkState.CONNECTED,
        levelNumber = 1,
        levelCount = 1,
        game = GameState(
            tick = 60L,
            player = PlayerState(x = 4.5, y = 5.0, vx = 0.0, vy = 0.0, onGround = true),
            worldAngleDeg = 0.0,
            levelId = GameConfig.START_LEVEL_ID,
            status = GameStatus.RUNNING
        ),
        error = null
    )

    /**
     * Monde tourne de 90 deg : snapshot Roborazzi GameScreen_rotated (CA4). La gravite
     * pousse vers la droite du niveau : le joueur est pose contre le mur de droite.
     */
    val rotated = GameUiState(
        role = Role.CHARACTER,
        linkState = LinkState.CONNECTED,
        levelNumber = 1,
        levelCount = 1,
        game = GameState(
            tick = 60L,
            player = PlayerState(x = 9.0, y = 2.5, vx = 0.0, vy = 0.0, onGround = true),
            worldAngleDeg = 90.0,
            levelId = GameConfig.START_LEVEL_ID,
            status = GameStatus.RUNNING
        ),
        error = null
    )

    /** Partie gagnee : panneau de fin avec « Niveau suivant » et « Rejouer » (CA5, 05 CA4). */
    val won = GameUiState(
        role = Role.CHARACTER,
        linkState = LinkState.CONNECTED,
        levelNumber = 1,
        levelCount = 1,
        hasNextLevel = true,
        game = GameState(
            tick = 120L,
            player = PlayerState(x = 8.5, y = 5.0, vx = 0.0, vy = 0.0, onGround = true),
            worldAngleDeg = 0.0,
            levelId = GameConfig.START_LEVEL_ID,
            status = GameStatus.WON
        ),
        error = null
    )

    /** Dernier niveau gagne : ecran de fin avec « Recommencer » (05-niveaux CA4). */
    val allLevelsDone = won.copy(hasNextLevel = false)

    /** Partie perdue : panneau de fin avec « Rejouer » (CA5). */
    val lost = GameUiState(
        role = Role.CHARACTER,
        linkState = LinkState.CONNECTED,
        levelNumber = 1,
        levelCount = 1,
        game = GameState(
            tick = 90L,
            player = PlayerState(x = 4.5, y = 4.5, vx = 0.0, vy = 1.0, onGround = false),
            worldAngleDeg = 0.0,
            levelId = GameConfig.START_LEVEL_ID,
            status = GameStatus.LOST
        ),
        error = null
    )

    /** Liaison decollee : message + retour au lobby (CA5). */
    val disconnected = GameUiState(
        role = Role.CHARACTER,
        linkState = LinkState.DISCONNECTED,
        levelNumber = 1,
        levelCount = 1,
        game = GameState(
            tick = 60L,
            player = PlayerState(x = 4.5, y = 5.0, vx = 0.0, vy = 0.0, onGround = true),
            worldAngleDeg = 0.0,
            levelId = GameConfig.START_LEVEL_ID,
            status = GameStatus.RUNNING
        ),
        error = null
    )
}

@Preview(showBackground = true)
@Composable
private fun GameScreenPreview() {
    AppTheme { GameScreen(state = GamePreviewData.default, onEvent = {}) }
}

@Preview(showBackground = true)
@Composable
private fun GameScreenRotatedPreview() {
    AppTheme { GameScreen(state = GamePreviewData.rotated, onEvent = {}) }
}

@Preview(showBackground = true)
@Composable
private fun GameScreenWonPreview() {
    AppTheme { GameScreen(state = GamePreviewData.won, onEvent = {}) }
}

@Preview(showBackground = true)
@Composable
private fun GameScreenDisconnectedPreview() {
    AppTheme { GameScreen(state = GamePreviewData.disconnected, onEvent = {}, onExit = {}) }
}
