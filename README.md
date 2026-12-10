# GeyserDisplayEntity (version MineQuack)

Extension [Geyser](https://geysermc.org) qui rend visibles aux joueurs **Bedrock** les `block_display` et `item_display` de Java.
Geyser les ignore : Bedrock n'a pas ces entités. Cette version est celle du réseau MineQuack.

## Ce qu'elle dessine

| Java | Sur Bedrock |
|---|---|
| Bloc simple (1 bloc, sans rotation) | Le bloc exact, par un `falling_block` figé. |
| Bloc étiré, réduit ou tourné | Le « cube » du pack : la plus grosse boîte du modèle, avec les vraies textures, à n'importe quelle échelle et rotation. |
| Tête de joueur (`player_head` avec profil) | La tête avec son skin, dessinée comme Geyser dessine une tête posée. Elle reste toujours droite, avec une taille moyenne. |
| Objet d'un bloc vanilla (laine, dalle…) | Comme un bloc. |
| Objet plat vanilla (épée, flèche, poisson…) | Une plaque d'un pixel d'épaisseur avec la texture de l'objet, placée comme Java (`item/generated`, `item/handheld`). Une seule face, vue des deux côtés : de dos, l'objet est retourné, comme en Java. |
| Coffre (dessiné en Java par un rendu à part, sans modèle de bloc) | Une boîte de 14 × 14 × 14 pixels, avec la texture la plus proche (planches, obsidienne, cuivre). |
| `text_display` | Dessiné par Geyser (depuis Geyser 2.12.2, un texte « primitive » à la taille, à l'angle et au fond de Java). Cette version tourne son décalage (`translation`) avec le display, comme Java, et le client Bedrock ne le dessine plus au-delà de `text-displays.max-distance` blocs (10 par défaut, 0 = la portée de Java). Un script peut lui donner un autre aspect sur Bedrock par son nom personnalisé, que Java ne montre pas tant que `custom_name_visible` est faux : `bedrock:hide` le cache, `bedrock:<texte>` (couleurs en `§`) le remplace. Les textes au-dessus de la tête d'un joueur montent juste assez pour passer au-dessus de son pseudo Bedrock, plus haut que celui de Java. |
| Pot de fleurs (`flower_pot`, `potted_*`) | La boîte extérieure du pot (terre cuite autour, terre dessus), au lieu du seul cube de terre. |

### Glissement (manèges, canards, ballons)

Java ne déplace pas un display d'un coup : le client glisse vers la nouvelle position pendant `teleport_duration` ticks, et vers la nouvelle transformation pendant `interpolation_duration` ticks. Un manège qui n'envoie sa position que tous les 10 ou 20 ticks reste donc fluide sur Java. Bedrock ne connaît pas ces durées : sans rien faire, la pièce saute d'un coup, et une pièce tournée en avance pour compenser le glissement reste en biais.

Cette version reproduit le glissement :
- **Position** : pour un display qui n'est passager de rien, le proxy envoie la position intermédiaire à chaque tick, pendant `teleport_duration`. Ses passagers suivent sur le client.
- **Rotation et transformation du cube** : la propriété `geyser:i_dur` donne au pack la durée du glissement. Le pack passe d'une valeur à l'autre de façon linéaire, avec `math.lerprotate` pour les angles. Cela ne coûte aucun paquet en plus.
- **Têtes de joueur** : elles glissent aussi (position, lacet, taille), à chaque tick.

### Passagers

Java assoit un joueur 0,6 bloc sous le display qu'il monte (un display n'a pas de taille). Geyser, qui ne connaît pas ce véhicule, l'assoit aux 3/4 de la hauteur de l'entité Bedrock : environ un bloc trop haut. Cette version replace le joueur à la bonne hauteur (`setPassengers`). Mesure faite sur un client Bedrock : les yeux à 1,01 bloc au-dessus du display, contre 1,02 en Java. `general.rider-seat-offset` (en blocs, 0 par défaut) corrige encore si une version de Bedrock assoit autrement.

Un display qui monte un display qui bouge (cabines d'une grande roue) est dessiné en cube et non en `falling_block` : Bedrock fait dériver un `falling_block` passager d'un véhicule en mouvement.

Bedrock tourne un passager avec son véhicule, et le corps d'une entité y suit sa tête avec du retard, puis la rattrape d'un coup. Un `item_display` vide qui porte des blocs (la racine d'une figure de carrousel) garde donc sur Bedrock une rotation nulle : ses blocs ont déjà leur propre lacet dans le cube, ils ne tournent plus deux fois et ne pivotent plus d'un coup.

### Distance d'affichage (Bedrock)

Un client Bedrock, un téléphone surtout, ralentit avec beaucoup de displays en vue, et il ignore `view_range`. Cette version ne lui envoie pas un `block_display` ou un `item_display` plus loin que Java ne le dessinerait (`view_range` × 64 blocs, `displays.use-view-range`), ni plus loin que `displays.max-distance` (48 par défaut, 0 = sans limite). Un groupe (un display et les displays qui le montent : une figure de carrousel) se décide d'un bloc, d'après celui qui porte les autres, avec la plus grande portée du groupe. Décidées pièce par pièce, à des moments différents, les pièces d'un manège qui tourne se séparaient près de la limite. Un groupe qui bouge a une marge de 8 blocs (2 sinon).

### Préfixes de grade en dégradé (Bedrock)

Sur MineQuack, les préfixes de grade sont écrits en dégradé, une couleur par lettre (`&x&r&r&g&g&b&b`) : « [Admin] » passe de l'orange au rouge. Java les dessine tels quels. Bedrock n'a que 28 couleurs, et Geyser donne à chaque lettre la plus proche, une lettre à la fois. Sa mesure compte surtout la teinte : les lettres d'un même préfixe tombent sur des couleurs différentes, et le gris bleuté de « [Joueur] » devient bleu et aqua.

Cette version dessine ces préfixes d'une seule couleur pour les joueurs Bedrock : celle de leur dernière lettre, le « ] », qui est la couleur du grade. C'est vrai partout où Geyser traduit du texte : chat, messages des scripts, noms au-dessus des têtes, tableaux, titres, textes posés, noms et descriptions des objets. Java ne change pas : la modification n'existe que dans Geyser, sur le proxy.

- Un préfixe, c'est un morceau qui commence par « [ », jusqu'au morceau qui a un « ] » dans ses trois premiers caractères. Entre les deux, chaque morceau est court (une couleur toutes les une ou deux lettres) et coloré. Il faut au moins trois morceaux, trois couleurs différentes, et deux couleurs que Bedrock n'a pas.
- Un « [ … ] » d'une seule couleur, ou dans des couleurs que Bedrock a (un arc-en-ciel de codes `&a&b&c`), ne change pas. Un dégradé sans crochets non plus.
- Seule la couleur change : le texte, le gras, le clic et le survol restent.
- Réglage : `gradient-prefixes.one-colour` (absent = allumé, `false` = les couleurs de Geyser). Lu au démarrage du proxy.
- Comment : `GradientRenderer` remplace le moteur de rendu de texte de Geyser (`MessageTranslator.RENDERER`). Comme c'est un champ `static final`, il passe par `sun.misc.Unsafe`. Java 25 avertit une seule fois par démarrage quand quelqu'un s'en sert (« A terminally deprecated method in sun.misc.Unsafe has been called »), et Velocity le fait déjà avant (Guice) : rien de nouveau ne s'affiche. S'il n'y arrive pas (Geyser ou Java changés), il le dit dans la console et Geyser garde ses couleurs.

### Limites

- Escaliers, portes, barrières reliées : seule la plus grosse boîte est dessinée.
- Panneaux, têtes de mob (creeper, zombie…) : visibles seulement s'ils sont simples.
- Texte : au-delà de `text-displays.max-distance`, il n'est pas dessiné. Un texte centré (`billboard: center`) qui a un décalage sur le côté ne tourne pas avec la caméra.
- Les rotations internes d'un modèle (fleurs en croix) ne sont pas appliquées. Les blocs teintés prennent la couleur des plaines.
- Les cadres d'objets « meubles » du fork d'origine sont coupés. Ils passaient par un registre que Geyser 2.12 b1278 a retiré.

## Origine et modifications (AGPL-3.0, article 5)

Ce code est une œuvre dérivée, sous la même licence ([LICENSE](LICENSE), GNU AGPL v3).

- **GeyserDisplayEntity**, [GeyserExtensionists](https://github.com/GeyserExtensionists/GeyserDisplayEntity) (zimzaza4, xSquishyLiam et contributeurs), d'après la branche *display-entities* de Kas-tle. Version reprise : commit `3d22bff` du 01/11/2026, qui apporte les têtes de joueur (#45) et la compatibilité avec Geyser 2.12 (#41, #43, #44).
- **Fork imaginefun** ([imaginefun/GeyserDisplayEntity](https://github.com/imaginefun/GeyserDisplayEntity), d'après Sunny-SMP et le Conditoris Development Team) : dessin des blocs (falling block et cube du pack), données `block_render.tsv` et sources du pack (`pack/`). Version reprise : commit `3dfb9d2` du 30/10/2026.

**Modifié par MineQuack le 09/11/2026 :**
- fusion des deux branches ;
- têtes de joueur greffées dans le système de « genres » du fork : `placeHead` lit la transformation Java brute ;
- Geyser 2.12 b1278 et plus récent : `build(false)` pour un genre non dessiné, et cadres d'objets coupés ;
- construction sans Gradle, avec `tools/build-minequack.sh`.

**Modifié par MineQuack le 09/11/2026, version minequack.2 :** glissement des positions, des rotations et des transformations (voir plus haut) :
- `ItemDisplayEntity` et `SlotDisplayEntity` : lecture de `teleport_duration` et de `interpolation_duration` ;
- pack (`pack/animations/geyser_block.animation.json`, `pack/entity/*.json`) : glissement du cube, appliqué au pack construit par `tools/patch_pack.py`, qui change aussi sa version.

**Modifié par MineQuack le 09/11/2026, version minequack.3 :**
- `ItemDisplayEntity` : les angles d'Euler envoyés au pack restent au plus près des précédents (`closestAngles`), ce qui supprime les tours complets d'une pièce qui tourne ; un display passager d'un display qui bouge est dessiné en cube ; liens véhicule et passagers renvoyés quand une pièce change de genre ;
- `BlockShapes`, `BlockDisplayEntity` : boîte de remplacement pour les coffres ;
- `TurnedTextDisplayEntity` : le décalage d'un `text_display` tourne avec son lacet ;
- pack : texte « Accroupis-toi pour descendre » (`pack/texts/`, ajouté au pack construit par `tools/patch_pack.py`).

**Modifié par MineQuack le 09/11/2026, version minequack.5 :**
- `ItemDisplayEntity` : hauteur des joueurs assis (voir « Passagers ») ;
- objets plats : formes et transformations dans `BlockShapes` et `ItemDisplayEntity`, 760 objets dans `block_render.tsv`, ajoutés au pack par `tools/flat_items_pack.py`.

**Modifié par MineQuack le 09/11/2026, version minequack.6 :**
- `ItemDisplayEntity` : rotation nulle sur Bedrock pour un `item_display` vide (voir « Passagers ») ;
- `TurnedTextDisplayEntity`, `ConfigManager`, `config.yml` : textes cachés au-delà de `text-displays.max-distance` blocs.

**Modifié par MineQuack le 09/11/2026, version minequack.7 :**
- `SlotDisplayEntity`, `GeyserDisplayEntity` : lecture de `view_range` ; `ItemDisplayEntity`, `ConfigManager`, `config.yml` : distance d'affichage (voir plus haut) ;
- `TurnedTextDisplayEntity` : noms `bedrock:hide` / `bedrock:<texte>` ;
- `block_render.tsv` : boîte extérieure des pots de fleurs (`tools/pot_shape.py`).

**Modifié par MineQuack le 09/11/2026, version minequack.8 :** distance d'affichage décidée par groupe, marge plus large pour ce qui bouge (`ItemDisplayEntity`).

**Modifié par MineQuack du 09/11 au 12/11/2026, versions minequack.9 à minequack.16 :**
- `ItemDisplayEntity` : un `respawn` garde les passagers (le despawn de Geyser les faisait descendre) ; une pièce que Geyser ne connaît plus (retirée à un joueur par `hideEntity`) n'est plus redessinée (`tracked`, `carrier`) ; mobs assis sur un display à leur place et à leur angle Java ; display porté par un mob ou un joueur déplacé par le proxy (un ballon tenu) ; translation de la racine du rig en pixels, tournée avec son lacet (`rigTranslation`) ; objet vanilla caché qui reste caché ; `shelf_mushroom` toujours en cube ; une tête posée sur un display suit la position dessinée de son porteur (`drawnPosition`) ; audit des displays au banc (`-Dgde.debugMoves=true`) ;
- `SizedSulfurCubeEntity` (nouveau) : cubes de soufre à leur taille Java, avec le bloc avalé dessiné par l'extension ;
- `SlotDisplayEntity`, `ConfigManager`, `config.yml` : nom `bedrock:loin` et `displays.max-distance-loin` ;
- `GeyserDisplayEntity`, `config.yml` : têtes de joueur portées par une entité déclarées à Geyser (`custom-skulls.skin-hashes`) ;
- `block_render.tsv` et pack : faces des pots et des panneaux avec leurs UV Java cuites, matériau `player_animated` (pack 1.949.0).

Les fichiers Java de ces versions avaient été perdus avant d'être publiés : ils sont reconstitués à partir du jar installé. Recompilés, ils donnent le même code, classe par classe. Les outils qui ont produit le pack 1.949.0 (UV cuites) ne sont pas tous ici. Les fichiers JSON du pack installé, sans les textures du jeu, sont dans `pack-installe/`.

**Modifié par MineQuack le 03/12/2026, version minequack.17 :** `HeadTextStack` (nouveau) : sur Bedrock, les textes au-dessus de la tête d'un joueur passent au-dessus de son pseudo, plus haut que celui de Java, et ne se chevauchent plus. Java ne change pas.

**Modifié par MineQuack le 10/12/2026, version minequack.18 :** Geyser 2.12.2-b1332 (Bedrock 26.70).
- `GeyserDisplayEntity` : `build()` à la place de `build(boolean)`, qui n'existe plus. Un genre non dessiné n'est pas construit du tout.
- `TurnedTextDisplayEntity` : réécrite sur les textes « primitive » que Geyser dessine lui-même depuis son build 1311. La translation tournée, les noms `bedrock:`, `text-displays.max-distance` (distance de rendu du client) et la montée de `HeadTextStack` passent par la forme envoyée au client (`updatePrimitiveText`).
- `HeadTextStack` : la hauteur d'un texte suit son échelle Java, que Geyser respecte maintenant.
- Test de la pile des textes : `src/test/java/…/StackTest.java`.

**Modifié par MineQuack le 10/12/2026, version minequack.19 :** préfixes de grade en dégradé, d'une seule couleur sur Bedrock (voir plus haut).
- `text/BedrockGradients` (nouveau) : trouve les préfixes et leur donne la couleur de leur dernière lettre.
- `text/GradientRenderer` (nouveau) : le moteur de rendu de Geyser, suivi de `BedrockGradients`, posé dans `MessageTranslator.RENDERER` au chargement de l'extension.
- `GeyserDisplayEntity`, `ConfigManager`, `config.yml` : réglage `gradient-prefixes.one-colour`.
- Test : `src/test/java/…/text/GradientTest.java`. Il passe les vrais préfixes du réseau dans le vrai traducteur de Geyser, avant puis après, et vérifie qu'un message sans préfixe en dégradé reste identique.

## Construire

Il faut le JDK 21 ou plus, le jar de Geyser que l'on fait tourner (ici `Geyser-Velocity`) et `velocity.jar`, pour la bibliothèque adventure.

```bash
tools/build-minequack.sh <Geyser-Velocity.jar> <velocity.jar> <GeyserDisplayEntityPack.mcpack>
```

Le script compile avec `javac --release 21` contre Geyser. Les imports `org.spongepowered.configurate` sont redirigés vers la copie que Geyser-Velocity embarque. Le script range ensuite le pack dans le jar.

Le test des préfixes en dégradé, après la construction (séparateur `;` sous Windows, `:` ailleurs) :

```bash
javac --release 21 -encoding UTF-8 -cp "build-minequack/classes;<Geyser-Velocity.jar>;<velocity.jar>" -d build-minequack/test src/test/java/me/geyserextensionists/geyserdisplayentity/text/GradientTest.java
java -cp "build-minequack/classes;build-minequack/test;<Geyser-Velocity.jar>;<velocity.jar>" me.geyserextensionists.geyserdisplayentity.text.GradientTest
```

Il finit par « TOUT BON ». `-Dgrades=<fichier>` ajoute d'autres préfixes (une ligne par grade : groupe, couleur, préfixe, séparés par des tabulations).

Le pack (`GeyserDisplayEntityPack.mcpack`) contient des textures du jeu. Il n'est donc pas publié ici. On le construit avec `tools/block_renderer/generate.py <client.jar>`, puis `tools/build_pack.py`, à partir de son propre jar client Minecraft. La version utilisée par MineQuack part de celle du commit `3dfb9d2` du fork imaginefun, passe par `tools/patch_pack.py` (glissement et textes), puis par `tools/flat_items_pack.py <client.jar> …` (objets plats, textures tirées du jar client). Ce dernier écrit aussi le `block_render.tsv` qui va avec.

Testé avec Geyser-Velocity 2.12.2-b1332, Velocity 3.x et Paper 26.3.

## Avant de mettre à jour Geyser

L'extension se sert de l'intérieur de Geyser, qui change sans prévenir. Un nouveau Geyser peut l'empêcher de charger, ou faire échouer la traduction des entités. Avant de poser un nouveau jar de Geyser :

```bash
python -I tools/liens.py --avant <Geyser actuel.jar> <GeyserDisplayEntity.jar> <nouveau Geyser.jar> <velocity.jar>
```

Le script lit les classes de l'extension. Chaque classe, méthode ou champ de Geyser qu'elle appelle doit exister dans le nouveau jar. Il suit aussi les appels faits par l'extension à ses propres classes jusqu'à leur parent dans Geyser. Avec `--avant`, il signale aussi une méthode de l'extension qui remplaçait une méthode de l'ancien Geyser et ne remplace plus rien, donc ne serait plus jamais appelée. « 0 manque(s) » : l'extension se charge. Le script ne voit pas les accès par réflexion (`EntityTypeDefinition.factory`, `LivingEntity.attributeScale`) ni les changements de comportement. Il faut donc ensuite l'essayer au banc.
