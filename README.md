# Display Entity Manipulation

Mod Fabric **client-only** pour Minecraft **26.3** : un éditeur de display entities (text, block, item) inspiré d'Axiom, sans le reste d'Axiom.

## Utilisation
- `G` : activer/désactiver l'éditeur (touches modifiables dans les contrôles, catégorie « Display Entity Manipulation »).
- Clic gauche : sélectionner une display entity, ou tirer une poignée du gizmo.
- `R` : changer d'outil (déplacer / tourner / échelle). Maintenir `Alt` pendant le tirage : magnétisme (1/16 de bloc, 15°).
- Clic droit sur une display, ou `I` : panneau de propriétés (position, rotation, billboard, luminosité, glow, ombre, transformation complète, texte, bloc, item…).
- `N` : créer une text/block/item display où tu vises.
- `Ctrl+D` dupliquer, `Suppr` supprimer, `Ctrl+Z` annuler, `Ctrl+Y` / `Ctrl+Maj+Z` rétablir.

## Fonctionnement
Tout est client-side : le mod n'a besoin d'aucun mod serveur. Les modifications sont envoyées avec les commandes vanilla `/data merge entity`, `/summon` et `/kill`, donc il faut avoir la permission de les utiliser (op ou solo avec triche).

## Build
Java 25 requis : `./gradlew build` → `build/libs/display-entity-manipulation-1.0.0.jar`.
