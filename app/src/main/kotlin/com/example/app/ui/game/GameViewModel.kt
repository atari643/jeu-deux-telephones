package com.example.app.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.game.contract.Engine
import com.example.app.game.contract.GameLink
import com.example.app.game.contract.GameSession
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.InputSource
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.LinkState
import com.example.app.game.contract.NetMessage
import com.example.app.game.contract.Role
import com.example.app.game.engine.GameConfig
import com.example.app.game.engine.GameEngine
import com.example.app.game.engine.LevelCatalog
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

/**
 * ViewModel de l'ecran de jeu.
 * Lit la [GameSession] (remplie par le lobby de B) et fait avancer le
 * [Engine] a pas fixe [GameConfig.STEP_SECONDS], un pas par tranche de
 * temps reel accumulee via [GameEvent.Frame].
 *
 * Role CHARACTER (hote, 04-rendu CA2) : seul role qui simule, en commencant par le
 * premier niveau de [levels] (le moteur lit le meme catalogue). Les [Inputs] de chaque pas = ceux de
 * l'[InputSource] fusionnes avec le dernier [NetMessage.EnvInput] recu ; un
 * [NetMessage.Snapshot] est envoye a l'autre telephone tous les
 * [GameConfig.SNAPSHOT_EVERY_N_STEPS] pas.
 *
 * Role ENVIRONMENT (04-rendu CA3) : ne simule pas ; l'etat affiche est le
 * dernier [NetMessage.Snapshot] recu, la propre rotation est exposee a jour
 * via [GameUiState.liveWorldAngleDeg], et des [NetMessage.EnvInput] sont
 * envoyes tous les [GameConfig.ENV_INPUT_EVERY_N_STEPS] pas (~30/s).
 *
 * Envois : un seul envoyeur par session, donc les messages partent dans l'ordre ;
 * si la liaison casse pendant un envoi, l'ecran affiche « liaison perdue » au lieu
 * de planter. « Rejouer » cote ENVIRONMENT envoie [NetMessage.Ready] : l'hote
 * relance alors la partie terminee et renvoie un Snapshot.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(
    private val engine: Engine,
    session: GameSession,
    private val inputSource: InputSource,
    private val levels: LevelCatalog
) : ViewModel() {

    private val role: StateFlow<Role?> =
        session.role.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val link: StateFlow<GameLink?> =
        session.link.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val linkState: StateFlow<LinkState?> =
        link.flatMapLatest { currentLink -> currentLink?.state ?: flowOf(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val game = MutableStateFlow<GameState?>(null)
    private val charInput = MutableStateFlow(Inputs())
    private val envInput = MutableStateFlow(Inputs())
    private val lastEnvInput = MutableStateFlow<NetMessage.EnvInput?>(null)
    private val liveWorldAngle = MutableStateFlow<Double?>(null)

    /** Commandes tactiles de secours (decision 0003 : « repli : boutons tactiles »). */
    private val touch = MutableStateFlow(TouchControls())

    /** Monde sombre a dessiner : celui que CE telephone connait (lumiere/bouton de A, special de B). */
    private val darkShown: StateFlow<Boolean> =
        combine(role, charInput, envInput, touch, lastEnvInput) { currentRole, character, env, controls, lastEnv ->
            when (currentRole) {
                Role.CHARACTER -> character.darkWorld || controls.dark || lastEnv?.special == true
                Role.ENVIRONMENT -> env.special
                null -> false
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val view = combine(game, liveWorldAngle, darkShown) { currentGame, angle, dark -> Triple(currentGame, angle, dark) }

    /** Vrai quand un envoi a echoue : la liaison est morte, meme si son etat ne le dit pas encore. */
    private val linkBroken = MutableStateFlow(false)
    private val stepNanos: Long = (GameConfig.STEP_SECONDS * 1_000_000_000L).toLong()

    private var inputJob: Job? = null
    private var incomingJob: Job? = null
    private var senderJob: Job? = null
    private var outgoing: Channel<NetMessage> = Channel(Channel.UNLIMITED)
    private var lastFrameNanos: Long? = null
    private var accumulatorNanos = 0L
    private var envStepCount = 0L
    private var envSeq = 0L

    val uiState: StateFlow<GameUiState> =
        combine(role, linkState, view, linkBroken) { currentRole, currentLinkState, (currentGame, currentAngle, dark), broken ->
            GameUiState(
                role = currentRole,
                linkState = if (broken) LinkState.DISCONNECTED else currentLinkState,
                game = currentGame,
                level = levels.level(currentGame?.levelId ?: levels.firstId),
                hasNextLevel = currentGame?.let { levels.nextId(it.levelId) != null } ?: false,
                canReplayWonLevel = currentRole != Role.ENVIRONMENT,
                liveWorldAngleDeg = if (currentRole == Role.ENVIRONMENT) currentAngle else null,
                levelNumber = currentGame?.let { levels.ids.indexOf(it.levelId) + 1 } ?: 0,
                levelCount = levels.ids.size,
                darkWorld = dark,
                error = if (currentRole == null) GameError.NoSession else null
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GameUiState(error = GameError.NoSession))

    init {
        viewModelScope.launch {
            role.collect { currentRole ->
                inputJob?.cancel()
                incomingJob?.cancel()
                stopSender()
                game.value = null
                charInput.value = Inputs()
                lastEnvInput.value = null
                lastFrameNanos = null
                accumulatorNanos = 0L
                if (currentRole != null) startSession(currentRole)
            }
        }
    }

    fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.Frame -> stepFrame(event.timeNanos)

            GameEvent.Pause -> {
                lastFrameNanos = null
                accumulatorNanos = 0L
            }

            // CA5 : bouton « Rejouer » du panneau de fin de partie (WON/LOST).
            GameEvent.Replay -> replay()

            // 05-niveaux CA4 : bouton « Niveau suivant » / « Recommencer » apres une victoire.
            GameEvent.Next -> next()

            is GameEvent.TouchMove -> touch.update { it.copy(moveX = event.direction.coerceIn(-1, 1)) }

            is GameEvent.TouchJump -> touch.update { it.copy(jump = event.pressed) }

            is GameEvent.TouchDark -> touch.update { it.copy(dark = event.pressed) }

            is GameEvent.TouchRotate -> {
                touch.update { it.copy(angleOffsetDeg = it.angleOffsetDeg + event.direction * GameConfig.TOUCH_ROTATION_STEP_DEG) }
                if (role.value == Role.ENVIRONMENT) liveWorldAngle.value = envAngle()
            }
        }
    }

    private fun startSession(currentRole: Role) {
        // CA3 : seul l'hote (CHARACTER) possede un etat initial ;
        // l'environnement n'affiche que les Snapshots recus.
        if (currentRole == Role.CHARACTER) game.value = initialGame()
        liveWorldAngle.value = null
        envInput.value = Inputs()
        touch.value = TouchControls()
        envStepCount = 0L
        envSeq = 0L
        startSender()
        inputJob = viewModelScope.launch {
            inputSource.inputs(currentRole).collect { input ->
                when (currentRole) {
                    Role.CHARACTER -> charInput.value = input

                    Role.ENVIRONMENT -> {
                        envInput.value = input
                        // CA3 : la propre rotation est exposee a jour, sans attendre le snapshot.
                        liveWorldAngle.value = envAngle()
                    }
                }
            }
        }
        incomingJob = viewModelScope.launch {
            link.flatMapLatest { currentLink -> currentLink?.incoming ?: flowOf() }
                .collect { message -> onMessage(currentRole, message) }
        }
    }

    private fun onMessage(currentRole: Role, message: NetMessage) {
        when (message) {
            // CA2 : on garde le dernier angle recu (le plus recent l'emporte).
            is NetMessage.EnvInput -> lastEnvInput.value = message

            // CA3 : l'environnement affiche le dernier Snapshot recu.
            is NetMessage.Snapshot ->
                if (currentRole == Role.ENVIRONMENT) game.value = message.state

            // CA5 / 05 CA4 : l'environnement a appuye sur « Rejouer » ou « Suivant » ; l'hote
            // passe au niveau suivant apres une victoire, rejoue le meme niveau apres une defaite.
            NetMessage.Ready ->
                if (currentRole == Role.CHARACTER) {
                    when (game.value?.status) {
                        GameStatus.WON -> advanceHost()
                        GameStatus.LOST -> restartHost(currentLevelId())
                        else -> Unit
                    }
                }

            // Hello, Ping, Pong : pas encore utilises (feature 07-integration).
            else -> Unit
        }
    }

    /**
     * CA5 : « Rejouer ». Le role CHARACTER (hote) relance le meme niveau et envoie tout de
     * suite le nouvel etat ; le role ENVIRONMENT demande a l'hote de relancer
     * ([NetMessage.Ready]) et garde l'etat affiche jusqu'au prochain Snapshot.
     */
    private fun replay() {
        when (role.value) {
            Role.CHARACTER -> restartHost(currentLevelId())
            Role.ENVIRONMENT -> send(NetMessage.Ready)
            null -> Unit
        }
    }

    /**
     * 05-niveaux CA4 : « Suivant » apres une victoire. L'hote charge le niveau suivant (apres le
     * dernier : retour au premier) ; l'environnement le demande a l'hote ([NetMessage.Ready]).
     */
    private fun next() {
        when (role.value) {
            Role.CHARACTER -> if (game.value?.status == GameStatus.WON) advanceHost()
            Role.ENVIRONMENT -> send(NetMessage.Ready)
            null -> Unit
        }
    }

    private fun advanceHost() {
        restartHost(levels.nextId(currentLevelId()) ?: levels.firstId)
    }

    private fun currentLevelId(): String = game.value?.levelId ?: levels.firstId

    private fun restartHost(levelId: String) {
        lastEnvInput.value = null
        lastFrameNanos = null
        accumulatorNanos = 0L
        val restarted = initialGame(levelId)
        game.value = restarted
        send(NetMessage.Snapshot(restarted))
    }

    /**
     * Accumule le temps reel et consomme des tranches de [stepNanos] : le role CHARACTER
     * appelle [Engine.step] une fois par tranche (CA1/CA2), le role ENVIRONMENT envoie
     * un [NetMessage.EnvInput] tous les [GameConfig.ENV_INPUT_EVERY_N_STEPS] pas (CA3).
     */
    private fun stepFrame(timeNanos: Long) {
        val currentRole = role.value ?: return
        // CA5 : partie terminee (WON/LOST) => le moteur CHARACTER n'avance plus.
        val gameStillRunning = currentRole == Role.ENVIRONMENT || game.value?.status == GameStatus.RUNNING
        // CA5 : liaison decollee (ou cassee pendant un envoi) ou partie terminee => plus aucun pas.
        if (linkState.value == LinkState.DISCONNECTED || linkBroken.value || !gameStillRunning) return
        val previous = lastFrameNanos ?: timeNanos
        lastFrameNanos = timeNanos
        accumulatorNanos += (timeNanos - previous).coerceAtLeast(0L)
        while (accumulatorNanos >= stepNanos) {
            accumulatorNanos -= stepNanos
            when (currentRole) {
                Role.CHARACTER -> {
                    game.update { current -> if (current != null) engine.step(current, buildStepInputs()) else current }
                    sendSnapshotIfDue(game.value)
                    // CA5 : le pas qui termine la partie (WON/LOST) est le dernier.
                    if (game.value?.status != GameStatus.RUNNING) break
                }

                Role.ENVIRONMENT -> {
                    envStepCount += 1
                    if (envStepCount % GameConfig.ENV_INPUT_EVERY_N_STEPS == 0L) sendEnvInput()
                }
            }
        }
    }

    /**
     * CA2 : fusion des [Inputs] du personnage (de l'[InputSource]) avec le
     * dernier [NetMessage.EnvInput] recu (rotation du monde, monde sombre).
     */
    private fun buildStepInputs(): Inputs {
        val character = charInput.value
        val controls = touch.value
        val env = lastEnvInput.value
        return Inputs(
            // Les capteurs priment ; les boutons tactiles servent de repli.
            moveX = if (character.moveX != 0.0) character.moveX else controls.moveX.toDouble(),
            jump = character.jump || controls.jump,
            worldAngleDeg = env?.angleDeg ?: 0.0,
            // Monde sombre : lumiere de A (decision 0003), son bouton, ou « special » de B (contrat).
            darkWorld = character.darkWorld || controls.dark || env?.special == true,
            special = env?.special ?: false
        )
    }

    /**
     * CA2 : l'hote envoie un [NetMessage.Snapshot] tous les
     * [GameConfig.SNAPSHOT_EVERY_N_STEPS] pas ; CA5 : le pas qui met la partie
     * en WON/LOST envoie aussi un snapshot de fin, pour que l'autre telephone
     * affiche le panneau sans attendre.
     */
    private fun sendSnapshotIfDue(newState: GameState?) {
        if (newState == null) return
        val periodic = newState.tick % GameConfig.SNAPSHOT_EVERY_N_STEPS == 0L
        val gameFinished = newState.status != GameStatus.RUNNING
        if (periodic || gameFinished) send(NetMessage.Snapshot(newState))
    }

    /**
     * CA3 : l'environnement envoie ses [NetMessage.EnvInput] (~30/s, tous les
     * [GameConfig.ENV_INPUT_EVERY_N_STEPS] pas) a partir de la derniere lecture
     * de l'[InputSource] (role ENVIRONMENT).
     */
    private fun sendEnvInput() {
        val input = envInput.value
        envSeq += 1
        send(NetMessage.EnvInput(seq = envSeq, angleDeg = envAngle(), special = input.special))
    }

    /** Met [message] dans la file de l'envoyeur unique (ordre garanti). */
    private fun send(message: NetMessage) {
        outgoing.trySend(message)
    }

    /**
     * Demarre l'envoyeur unique de la session : il vide la file dans l'ordre. Une
     * exception d'envoi (liaison morte : IOException, IllegalStateException) est
     * captee par le gestionnaire et marque la liaison comme cassee.
     */
    private fun startSender() {
        val queue = Channel<NetMessage>(Channel.UNLIMITED)
        outgoing = queue
        linkBroken.value = false
        val onSendFailure = CoroutineExceptionHandler { _, _ -> linkBroken.value = true }
        senderJob = viewModelScope.launch(onSendFailure) {
            for (message in queue) link.value?.send(message)
        }
    }

    private fun stopSender() {
        senderJob?.cancel()
        senderJob = null
        outgoing.close()
    }

    /** Rotation envoyee par l'environnement : capteur + boutons ⟲ ⟳. */
    private fun envAngle(): Double = envInput.value.worldAngleDeg + touch.value.angleOffsetDeg

    private fun initialGame(levelId: String = levels.firstId): GameState = GameEngine.startState(levels.level(levelId), levelId)
}

/** Etat des boutons tactiles de secours : course (-1, 0, 1), saut et ombre tenus, rotation cumulee. */
private data class TouchControls(val moveX: Int = 0, val jump: Boolean = false, val dark: Boolean = false, val angleOffsetDeg: Double = 0.0)
