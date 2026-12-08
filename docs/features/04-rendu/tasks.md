# Tâches 04-rendu
Une tâche = 1 à 3 fichiers de prod + leurs tests, faisable dans une session neuve.
Cocher `[x]` seulement quand `pwsh tools/check.ps1` est vert. Chemins relatifs à `app/src/main/kotlin/com/example/app/`.

- [x] 1. [A] État et événements — `ui/game/GameUiState.kt` (compléter) — test : compile + `GameUiStateTest` si logique
- [x] 2. [A] Boucle à pas fixe — `ui/game/GameViewModel.kt` — test : `GameViewModelLoopTest` (CA1)
- [x] 3. [A] Rôle hôte — `GameViewModel.kt` — test : `GameViewModelHostTest` avec `InMemoryLinkPair` (CA2)
- [x] 4. [A] Rôle environnement — `GameViewModel.kt` — test : `GameViewModelEnvTest` (CA3)
- [x] 5. [A] Dessin Canvas — `ui/game/GameScreen.kt`, `ui/game/GameDrawing.kt` ; `ScreenCatalog.kt` (2 entrées) — test : `GameScreenTest` + snapshots (CA4)
- [x] 6. [A] Fin de partie et déconnexion — `GameScreen.kt`, `GameViewModel.kt`, `strings.xml` — test : `GameScreenTest`, `GameViewModelTest` (CA5)
- [x] 7. [A] Simulateur PC — `ui/game/GamePlayground.kt` (classe pur Kotlin + `GamePlaygroundPreview`), `strings.xml` — test : `GamePlaygroundTest` (clics -> Inputs -> état du moteur) (CA6)

## Correctifs (audit du 2026-12-04)
- [x] 8. [A] Angle du monde recopié dans l'état, donc le niveau tourne aussi sur le téléphone A — `GameEngine.kt` — test : `GameEngineRotationTest`
- [x] 9. [A] Murs de droite qui collaient au joueur et le téléportaient — `Collisions.kt` — test : `GameEngineMoveTest`
- [x] 10. [A] Physique du monde tourné (course, saut, sol) — `GameEngine.kt`, `Gravity.kt` — test : `GameEngineRotationTest`, `GameEngineStatusTest`
- [x] 11. [A] Niveau de départ unique et fermé (un saut ne fait plus perdre), départ sur `S` — `LevelCatalog.kt`, `GameViewModel.kt`, `AppModule.kt` — test : `LevelCatalogTest`, `GameViewModelTest`
- [x] 12. [A] Sortie dessinée, joueur posé du côté opposé à la gravité, niveau lu depuis `levelId` — `GameDrawing.kt`, `GameScreen.kt`, `GameUiState.kt` — test : snapshots
- [x] 13. [A] Envois réseau dans l'ordre et sans plantage si la liaison meurt ; « Rejouer » synchronisé via `Ready` ; pas de rattrapage après une pause — `GameViewModel.kt`, `GameScreen.kt` — test : `GameViewModelTest`, `GameViewModelLoopTest`
- [x] 14. [A] Simulateur : un clic sur Saut = un saut — `GamePlayground.kt` — test : `GamePlaygroundTest`

## Finitions (playtest du 2026-12-08)
- [x] 15. [A] Test de jeu dessiné (planches PNG dans `app/build/playtest/`), fuzz du moteur et 4 bugs de physique corrigés (sol pris pour un mur, escalade, glissade au bruit capteur, téléportation sous une tuile) — `Collisions.kt`, `GameEngine.kt`, `Gravity.kt` — test : `GamePlaytestTest`, `GameEngineFuzzTest`, `GameEngineRegressionTest`
- [x] 16. [A] Nouveau rendu : ciel, pierres en relief, pics, blocs d'ombre, porte lumineuse, personnage avec yeux, nuit autour du joueur, niveau toujours entier à l'écran quel que soit l'angle — `GameDrawing.kt` — test : snapshots
- [x] 17. [A] HUD (niveau n / total, nom, rôle) et boutons tactiles de secours (décision 0003) : ◀ ▶ Saut Ombre pour A, ⟲ ⟳ pour B — `GameScreen.kt`, `GameViewModel.kt`, `GameUiState.kt`, `LevelNames.kt`, `strings.xml` — test : `GameScreenTest`, `GameViewModelTouchTest`
- [x] 18. [A] Monde sombre venant de A (lumière / bouton Ombre) en plus du `special` de B ; pics `^` et blocs d'ombre `o` ; niveaux 4 et 5 — `Level.kt`, `LevelParser.kt`, `GameEngine.kt`, `assets/levels/` — test : `LevelParserTest`, `LevelSolvableTest`
