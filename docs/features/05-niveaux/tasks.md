# Tâches 05-niveaux
Une tâche = 1 à 3 fichiers de prod + leurs tests, faisable dans une session neuve.
Cocher `[x]` seulement quand `pwsh tools/check.ps1` est vert. Chemins relatifs à `app/src/main/kotlin/com/example/app/`.

- [x] 1. [A] Parseur — `game/engine/LevelParser.kt` — test : `LevelParserTest` (CA1)
- [x] 2. [A] Trois niveaux — `app/src/main/assets/levels/level1.txt`, `level2.txt`, `level3.txt` — test : `LevelAssetsTest` (CA2)
- [x] 3. [A] Niveaux faisables — test seul : `LevelSolvableTest` (CA3)
- [x] 4. [A] Progression — `game/engine/LevelCatalog.kt` (existe déjà : y ajouter les 3 niveaux par identifiant), `GameEngine.kt` (lire le niveau de `state.levelId`), `ui/game/GameViewModel.kt` — test : `GameViewModelLevelsTest` (CA4)

Règle pour les niveaux : chaque niveau est fermé par des murs, sauf là où l'on doit pouvoir tomber (sortir du niveau par n'importe quel bord = `LOST`). Les règles du monde tourné sont dans `docs/features/01-moteur/spec.md`.
