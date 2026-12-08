package com.example.app.ui.game

import com.example.app.game.contract.GameState
import com.example.app.game.contract.LinkState
import com.example.app.game.contract.Role
import com.example.app.game.engine.Level
import com.example.app.game.engine.LevelCatalog

/** Etat COMPLET de l'ecran, immuable. L'ecran n'affiche que ce qui est ici. */
data class GameUiState(
    val role: Role? = null,
    val linkState: LinkState? = null,
    /** Dernier etat a afficher : simulation locale (CHARACTER) ou dernier Snapshot (ENVIRONMENT). */
    val game: GameState? = null,
    /** Niveau a dessiner : celui de [GameState.levelId] (le meme que celui du moteur). */
    val level: Level = LevelCatalog.start,
    /** Vrai s'il reste un niveau apres celui de [game] (05-niveaux CA4) ; faux = dernier niveau. */
    val hasNextLevel: Boolean = false,
    /**
     * Vrai si « Rejouer » est propose apres une victoire. Faux sur le role ENVIRONMENT : son seul
     * message vers l'hote ([com.example.app.game.contract.NetMessage.Ready]) veut dire « Suivant ».
     */
    val canReplayWonLevel: Boolean = true,
    /**
     * Rotation du monde du role ENVIRONMENT, affichee tout de suite sans attendre le
     * Snapshot (decision 0002) ; null pour le role CHARACTER (on dessine alors
     * [GameState.worldAngleDeg] de [game]).
     */
    val liveWorldAngleDeg: Double? = null,
    val error: GameError? = null
)

/** Erreurs metier sans Context : l'ecran les traduit en String via stringResource. */
enum class GameError { NoSession }

/** Tout ce que l'utilisateur peut faire sur l'ecran. */
sealed interface GameEvent {

    /**
     * Image produite par la boucle de rendu (Route, via withFrameNanos) :
     * le ViewModel accumule le temps et fait avancer le moteur a pas fixe.
     */
    data class Frame(val timeNanos: Long) : GameEvent

    /**
     * L'ecran passe en arriere-plan : la prochaine image repart de zero, sans
     * rattraper le temps passe hors de l'ecran.
     */
    data object Pause : GameEvent

    /** Bouton « Rejouer » du panneau de fin de partie (WON/LOST) : meme niveau. */
    data object Replay : GameEvent

    /**
     * Bouton « Niveau suivant » apres une victoire (05-niveaux CA4) ; apres le dernier
     * niveau, « Recommencer » repart du premier.
     */
    data object Next : GameEvent
}
