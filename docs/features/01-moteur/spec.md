# 01-moteur - Physique du personnage et rotation du monde

Propriétaire : **A**  ·  Branche : `a/01-moteur`  ·  Décisions : 0002  ·  Skill : `game-engine`
Prérequis : `00-contrat` fusionnée dans `main`.

## Objectif
Le moteur `GameEngine` fait marcher, sauter, tomber le personnage dans un niveau de tuiles, et la gravité suit
l'angle du monde (`Inputs.worldAngleDeg`) imposé par le téléphone B. Pur Kotlin, déterministe.

## Repères
Unités = tuiles, x vers la droite, y vers le bas. Pas fixe `GameConfig.STEP_SECONDS = 1/60`.
`Level(width, height, solid(x, y), start, exit)` est interne au moteur (pas dans le contrat).

## Critères d'acceptation
- CA1 : `moveX = 1` pendant 60 pas -> x augmente d'environ `GameConfig.RUN_SPEED` ; contre un mur, x ne dépasse pas le mur.
- CA2 : `jump = true` au sol -> y diminue puis le joueur retombe au sol ; `jump` en l'air est ignoré.
- CA3 : sans sol sous les pieds, le joueur tombe ; sorti du bas du niveau -> `status = LOST`.
- CA4 : `worldAngleDeg = 90` -> la gravité est tournée de 90° (le joueur « tombe » sur le côté).
- CA5 : toucher la tuile de sortie -> `status = WON` ; en `WON`/`LOST`, `step` ne change plus rien sauf `tick`.
- CA6 : même suite d'Inputs rejouée deux fois -> états strictement identiques.

## Règles du monde tourné (décidées après l'audit du 2026-12-04)
À l'écran, la gravité tire toujours vers le bas et c'est le niveau qui tourne. Le moteur calcule donc dans le
repère de la gravité, `down = (sin a, cos a)` et `right = (cos a, -sin a)`, en coordonnées du niveau :
- la course (`moveX`) suit `right` (la droite de l'écran) ; la gravité s'ajoute, elle n'est jamais annulée par la course ;
- le saut est une impulsion opposée à la gravité ;
- `onGround` = bloqué par une tuile dans le sens où la gravité pousse (sol, mur ou plafond) ;
- `WON` = posé (`onGround`) avec le corps dans la case de sortie ; traverser la sortie en l'air ne compte pas ;
- l'état recopie l'angle reçu (`state.worldAngleDeg = inputs.worldAngleDeg`), c'est lui que l'écran dessine ;
- le joueur est un point (ses pieds) qui n'entre jamais dans une tuile solide ;
- sortir du niveau par n'importe quel bord = `LOST` : un niveau est donc fermé, sauf là où l'on doit pouvoir tomber.

## Hors périmètre
Lecture des niveaux depuis des fichiers (05), dessin (04), capteurs et réseau (B).
