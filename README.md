# FFARoles — plugin Paper (v0.10)

Serveur FFA avec des rôles à pouvoirs en 3D (entités d'affichage + particules en volume).
Cette version contient le cœur du plugin et les 4 rôles **Jujutsu Kaisen** : Gojo, Sukuna, Megumi, Nobara.
v0.2 : effets 3D beaucoup plus gros (orbes, anneaux, piliers, ondes de choc, modèles détaillés).

v0.4 : chaque ultime affiche un titre à l'écran et une annonce dans le chat. Le Sanctuaire de Sukuna devient une vraie « extension du territoire » (temple rouge, lames géantes dans le ciel, taches rouges).

## Kit, effets 3D des rôles et arène en hauteur (v0.10)

**Stuff donné à l'entrée dans l'arène** (par le portail), tout est **incassable** : casque, plastron et bottes en diamant Protection II, pantalon en fer Protection III, épée en diamant Tranchant III, arc Puissance III, 64 flèches, 32 pommes d'or, 3 seaux d'eau, 3 seaux de lave et 5 stacks de blocs (cobblestone, modifiable avec `kit.block` dans config.yml). Rien ne tombe à la mort (`kit.drop-on-death: false`). `/arena kit` (admin) donne le stuff pour tester.

**Effets 3D des 4 rôles**, en plus des pouvoirs :
- **aura permanente** : anneaux de blocs qui tournent autour du joueur (orbes bleue, rouge et violette pour Gojo ; lames blanches pour Sukuna ; ombres aux yeux rouges pour Megumi ; clous pour Nobara). Pas d'aura au spawn. Réglages : `game.auras` et `game.aura-max-players` (anti-lag).
- **effet sur chaque coup** porté à un ennemi, et **grosse explosion 3D à chaque kill**.

**Arène en hauteur** : `/arena generate 200` construit l'arène avec le sol à la hauteur Y = 200 (sans avoir besoin d'y être). Si rien ne la soutient, c'est une **île flottante** avec un dessous en roche (deepslate, tuff, obsidienne qui pleure). Il faut au moins 45 blocs entre le sol de l'arène et le hub (monte le hub avec `/setspawn air 150` si besoin). La syntaxe est `/arena generate [hauteur] [graine]`. Une fois finie, tu es téléporté sur une aire d'apparition.

## Arène carrée de 200 blocs (v0.9)

**/arena generate** (admin) construit une arène **carrée** qui remplit exactement la bordure (200 x 200 blocs) :
- une **muraille** noire et dorée sur tout le tour (piliers dorés avec lanternes), et 4 **tours d'angle** avec toit rouge,
- un **colisée** au centre (sol en motifs, disque doré, 4 grandes portes, 12 piliers),
- 4 **avenues** dorées qui partent des portes, avec des lampadaires et une **porte torii** rouge sur chacune,
- 8 **aires d'apparition** circulaires (or et pierre noire, lanternes) : le portail du spawn y envoie les joueurs,
- 4 **quartiers** : volcan avec cratère de lave et pointes d'obsidienne (nord-est), cristaux d'améthyste et de prismarine avec lacs (nord-ouest), ruines sur plateau avec arches (sud-est), jardin de cerisiers avec étang et lanternes de pierre (sud-ouest).

Utilisation :
1. Va **au sol, sous le hub du ciel**, à la hauteur où tu veux le sol de l'arène (ta position définit le niveau de base ; il faut environ 45 blocs libres au-dessus).
2. Tape `/arena generate` (environ 1 minute 30, avancement en barre d'action). `/arena generate 150` la place à la hauteur 150, `/arena generate 150 12345` refait la même arène.
3. Quand c'est fini, le portail envoie les joueurs sur les 8 aires. L'arène générée devient la référence de la réinitialisation toutes les 5 minutes.

## Resource pack obligatoire avec modèles 3D (v0.9)

Le pack `ffaroles-pack.zip` contient de vrais **modèles 3D** pour les objets de pouvoirs : trois orbes pour Gojo, une machette maudite pour Sukuna, un chien d'ombre pour Megumi, un clou géant et un marteau pour Nobara. Ces modèles flottent aussi au-dessus des piédestaux du hub.
Le pack est **obligatoire** (`mandatory: true`) : un joueur qui le refuse est expulsé (les admins ne le sont jamais, pour qu'ils puissent réparer).

Installation :
1. Envoie `ffaroles-pack.zip` dans ton dépôt GitHub **tel quel** (dépôt **public**).
2. Lien direct : `https://raw.githubusercontent.com/<ton pseudo>/<nom du dépôt>/main/ffaroles-pack.zip`
3. Dans `plugins/FFARoles/config.yml`, mets ce lien dans `resource-pack.url`, puis redémarre. `sha1` peut rester vide (le plugin connaît l'empreinte : `d104006640858feea55196ecc7352071ff7e91aa`).
4. Si tu modifies le zip, remplis `sha1` avec sa nouvelle empreinte.

## Réinitialisation de l'arène et resource pack (v0.7)

**Réinitialisation toutes les 5 minutes** : chaque bloc cassé, posé, brûlé, explosé ou noyé par l'eau est mémorisé, puis remis à l'identique (blocs et eau). Une barre en haut de l'écran affiche le compte à rebours, avec des annonces à 30 s, 10 s puis 5 s. Les objets au sol sont supprimés et les joueurs coincés dans un bloc sont remontés. À l'arrêt du serveur, tout est remis en place pour repartir sur une arène propre.
- `/arena` : temps restant et nombre de blocs modifiés. `/arena reset` (admin) : réinitialise tout de suite.
- Réglages dans `plugins/FFARoles/config.yml` : `arena.reset-minutes` (5 ; 0 = désactivé) et `arena.reset-blocks-per-tick` (2000).

**Resource pack à la connexion** (voir aussi la section v0.9 ci-dessus) :
1. Envoie `ffaroles-pack.zip` dans ton dépôt GitHub, **tel quel** (le dépôt doit être **public**, sinon le lien ne marche pas).
2. Le lien direct est : `https://raw.githubusercontent.com/<ton pseudo>/<nom du dépôt>/main/ffaroles-pack.zip`
3. Ouvre `plugins/FFARoles/config.yml` et mets ce lien dans `resource-pack.url`. Le `sha1` est déjà rempli (`97e698c24a24c7d76fdc6176836cfae770bf0e1d`) : ne le change que si tu modifies le zip.
4. Redémarre : le pack est proposé à chaque connexion. Avec `required: true`, il devient obligatoire.

## Arène, portail et rôles aléatoires (v0.6)

- **Portail 3D** au spawn (côté sud du hub, avec un panneau « ENTRER DANS L'ARÈNE ») : clic droit dedans = rôle **aléatoire** + téléportation à un point aléatoire au sol dans l'arène.
- **Bordure du monde de 200 blocs**, centrée sur l'arène. Par défaut le centre est à l'aplomb du spawn. **/setarena** (admin) définit le centre là où tu es, **/setarena 300** change aussi la taille.
- **Lire les rôles** : les piédestaux affichent le nom, l'univers et les 3 pouvoirs ; un clic droit sur un piédestal écrit dans le chat ce que fait chaque pouvoir. **/role info <nom>** fait pareil partout.
- Les joueurs ne peuvent plus choisir leur rôle : seuls les admins peuvent utiliser `/role <nom>`. Pour revenir à un choix libre sur les piédestaux : `game.random-roles: false` dans `plugins/FFARoles/config.yml`.
- Autres réglages du config.yml : `arena.size` (200), `arena.spawn-radius` (70, zone où les joueurs apparaissent), `arena.border` (true/false).

## Spawn dans les airs (v0.5)

Tape **/setspawn air** (hauteur de 50 blocs au-dessus de toi) ou **/setspawn air 80** (80 blocs) : le hub 3D est construit en plein ciel et tu y es téléporté.
- Le sol est fait de blocs barrière invisibles (on marche sur les plateformes 3D).
- Dessous d'île flottante en roche, cristaux suspendus, nuages autour et un rayon de lumière qui pointe vers le sol.
- Quand un joueur saute du bord, il reçoit « chute lente » (pas de dégâts) pour descendre vers l'arène. S'il tombe dans le vide, il revient au spawn.
- **/setspawn** tout seul construit le hub au sol, comme avant. Refaire /setspawn déplace le hub et retire l'ancien sol invisible.

## Le spawn 3D

1. Va sur un sol plat et dégagé (environ 25 x 25 blocs) et tape **/setspawn** (réservé aux opérateurs).
2. Le hub se construit autour de toi : plateformes en étoile, 4 grands piliers avec orbes, grosse orbe dorée avec anneaux et rayon de lumière, couronnes de cristaux, titre flottant et **un piédestal 3D par rôle**.
3. Les joueurs cliquent (clic droit) sur un piédestal pour prendre le rôle.
4. Au spawn : aucun dégât et pouvoirs désactivés (rayon de 16 blocs, modifiable avec `spawn.safe-radius` dans `plugins/FFARoles/config.yml`).
5. Les joueurs réapparaissent au spawn après une mort et y sont téléportés à la connexion (`spawn.teleport-on-join`). **/spawn** y ramène n'importe quel joueur.

Pour déplacer le hub, refais **/setspawn** ailleurs. Il se reconstruit tout seul à chaque démarrage du serveur.

## Jouer

- `/role list` : liste des rôles
- `/role gojo` (ou `sukuna`, `megumi`, `nobara`) : choisir un rôle
- `/role off` : retirer son rôle

Tu reçois un objet de pouvoirs en **case 9** :
- **Clic droit** (objet en main) : compétence 1
- **Accroupi + clic droit** : compétence 2
- **Touche F** : ultime (jauge pleine ; elle se charge en infligeant des dégâts et en tuant)

## Compiler le plugin (sans rien installer) avec GitHub

1. Crée un compte gratuit sur github.com, puis un nouveau dépôt (New repository).
2. Envoie tous les fichiers de ce dossier dans le dépôt (Add file > Upload files). Vérifie que le dossier `.github` est bien envoyé ; sinon, crée le fichier `.github/workflows/build.yml` avec Add file > Create new file et colles-y son contenu.
3. Onglet **Actions** > **Build** > le dernier run. À la fin (≈ 2 min), télécharge l'artefact **FFARoles** : c'est un zip qui contient le fichier `.jar`.

## Installer sur Minestrator

1. Dans le panel, choisis **Paper** comme type de serveur.
2. Mets le `.jar` dans le dossier `plugins` (gestionnaire de fichiers ou FTP), puis redémarre le serveur.
3. Java : Paper 1.21.x tourne avec Java 21, Paper 26.1+ demande Java 25. Vérifie que le panel utilise la bonne version de Java pour la version de Minecraft choisie.

## Ajouter un rôle

Crée une classe qui hérite de `Role` (voir `roles/GojoRole.java`), puis enregistre-la dans `FFARolesPlugin.onEnable()`.
