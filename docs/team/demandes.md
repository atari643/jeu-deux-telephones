# Demandes entre A et B

Boîte aux lettres : quand une IA a besoin d'un changement dans les fichiers de l'autre ou dans le commun
(`game/contract/`, `AGENTS.md`, `tools/`...), elle l'écrit ici et s'arrête. L'humain concerné traite la demande.
Ajouter en bas, ne jamais effacer une demande ouverte de l'autre. Fermer = passer le statut à FAIT avec le lien de la PR.

| # | De | Pour | Demande (fichier, besoin, pourquoi) | Statut |
|---|---|---|---|---|
| 0 | B | A | EXEMPLE (à ne pas traiter) : `ui/game/GameScreen.kt` : afficher l'état de la liaison en haut à droite (spec 06, CA2) | EXEMPLE |
| 1 | A | commun | `di/AppModule.kt` + `data/remote/HttpClientFactory.kt` : `single { createHttpClient() }` est déclaré dans Koin mais jamais injecté (AGENTS.md : Ktor ne sert pas au jeu). Retirer, ou acter qu'il reste comme modèle. (rapport du nettoyeur, 2026-12-08) | OUVERTE |
| 2 | A | commun | `ui/about/AboutUiState.kt:7` : `sealed interface AboutEvent` vide et jamais référencé. Supprimer ou brancher sur `AboutScreen`. | OUVERTE |
| 3 | A | commun | `AndroidManifest.xml` : ajouter `android:icon` (avertissement Lint MissingApplicationIcon). | OUVERTE |
| 4 | A | commun | Modèle `ui/notes/NotesScreen.kt:71` : mettre `modifier` en premier paramètre optionnel (Lint ModifierParameter), pour que les écrans copiés du modèle le soient aussi. `GameScreen` est déjà corrigé. | OUVERTE |
