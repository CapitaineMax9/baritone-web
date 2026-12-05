# Baritone Web

Pilote **[Baritone](https://github.com/cabaletta/baritone)** (le bot de déplacement automatique de Minecraft)
depuis une **page web** sur ton PC, depuis ton **téléphone** sur le Wi-Fi, ou depuis un **menu dans le jeu** (touche **B**).

Mod **Fabric**, côté client uniquement, par **Capitaine_Max**.

> *English: the mod (in-game menu, chat messages and web page) is also available in English. It follows the
> language of Minecraft: French if the game is in French, English otherwise.*

| Menu en jeu (touche B) | Page web sur téléphone | Accès téléphone (QR code) |
|---|---|---|
| ![Menu en jeu](docs/images/menu-en-jeu.png) | ![Page sur téléphone](docs/images/page-telephone.png) | ![Accès téléphone](docs/images/acces-telephone.png) |

## Ce que tu peux faire

- **Aller à** des coordonnées (X Y Z, X Z, une hauteur Y) ou au bloc le plus proche (ex. `crafting_table`).
  Le bouton « Ma position » remplit les cases avec ta position. Aussi : **remonter à la surface** (sortir d'une
  grotte) et **voler en élytres** jusqu'à un point (voir plus bas).
- **Favoris** : enregistre tes lieux (« Mine », « Base Nether »…), ta **maison**, et retourne-y en un clic ;
  **retour à ta dernière mort** pour récupérer tes affaires. Ce sont les waypoints de Baritone (`#wp`).
- **Commande** : tape n'importe quelle commande Baritone, et relance les dernières en un clic (historique).
- **Tunnel** (onglet Explorer) : creuse tout droit devant toi, en 1×2 ou à la taille choisie.
- **Miner** des minerais au choix (diamant, fer, or, charbon, cuivre, redstone, lapis, émeraude,
  quartz du Nether, débris antiques), avec une quantité ou sans limite.
- **Bûcheron** : couper le bois choisi (chêne, bouleau, sapin, jungle, acacia, chêne noir, palétuvier, cerisier,
  chêne pâle, peuplier, tiges du Nether), pratique avant d'aller miner.
- **Farmer** : récolter et replanter les cultures autour de toi.
- **Suivre** un ou plusieurs joueurs, tous les joueurs, un type d'entité ou toutes les entités.
- **Explorer** le monde, depuis ta position ou un point choisi.
- **Construire** un schéma du dossier `.minecraft/schematics`.
- **Survie automatique** : il **se défend** contre les monstres et les créatures qui l'attaquent, et **mange**
  tout seul quand il a faim (voir plus bas).
- **Réglages** Oui/Non (24, rangés par groupes) : **déplacements** (casser/poser des blocs, sprinter, parkour,
  contourner les monstres, seau d'eau pendant une chute, diagonales, sprinter dans l'eau), **minage et outils**
  (minage légitime, creuser sous ses pieds, ramasser les objets, prendre le bon outil, ranger l'inventaire),
  **farm** (replanter les cultures, les verrues du Nether), **affichage et divers** (afficher le chemin et
  l'objectif, caméra libre, se déconnecter à l'arrivée, cacher les coordonnées dans le chat), **survie** (se défendre,
  manger tout seul) et **accès** (garder le même code).
- **Icône sur l'écran d'accueil** du téléphone, comme une application (voir plus bas).
- **En français ou en anglais**, selon la langue de Minecraft.
- Un gros bouton **STOP** rouge, toujours visible, pour tout arrêter.
- En haut, **en direct** : ta position, ta vie, ta faim, ce que fait Baritone, une **barre de progression**
  avec le **temps restant**, et les places libres de ton **inventaire**.
- Un **journal** des derniers événements (messages de Baritone, combats, repas…) et une **notification**
  (bandeau + son + vibration) quand Baritone a fini, quand tu meurs ou quand ton inventaire est plein.

Chaque onglet affiche la commande Baritone qui sera envoyée (ex. `#mine 64 diamond_ore deepslate_diamond_ore`).

## Ce qu'il te faut

| Élément | Version |
|---|---|
| Minecraft Java Edition | **26.3** |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.20.1 ou plus récent |
| [Fabric API](https://modrinth.com/mod/fabric-api) | pour Minecraft 26.3 |
| [Baritone](https://github.com/cabaletta/baritone/releases/tag/v1.20.0) | **1.20.0**, fichier `baritone-api-fabric-1.20.0.jar` |
| Baritone Web | `baritone-web-1.3.0.jar` (ce mod), à télécharger dans les [Releases](https://github.com/CapitaineMax9/baritone-web/releases/latest) |

Le lanceur officiel de Minecraft fournit déjà Java 25 : rien à installer pour jouer.

> **Attention au bon fichier Baritone** : prends `baritone-api-fabric-…`, pas `baritone-standalone-fabric-…`.
> La version *standalone* cache son API, et Baritone Web ne pourrait pas lui parler.

## Installation

1. Installe **Fabric Loader** pour Minecraft 26.3 avec l'[installateur Fabric](https://fabricmc.net/use/installer/).
2. Ouvre le dossier des mods :
   - Windows : touche `Windows + R`, tape `%appdata%\.minecraft\mods` puis Entrée (crée le dossier `mods` s'il n'existe pas) ;
   - macOS : `~/Library/Application Support/minecraft/mods` ;
   - Linux : `~/.minecraft/mods`.
3. Mets-y ces **trois fichiers** :
   - `fabric-api-….jar`
   - `baritone-api-fabric-1.20.0.jar`
   - `baritone-web-….jar`
4. Dans le lanceur Minecraft, choisis le profil **Fabric Loader 26.3** et lance le jeu.

## Utilisation

### Sur le PC (page web)

1. Entre dans un monde (solo ou serveur).
2. Dans le chat, clique sur **[Ouvrir la page]** : la page de contrôle s'ouvre dans ton navigateur.
   **[Copier le lien]** copie l'adresse si tu préfères la coller toi-même.
3. Choisis un onglet, remplis les cases, clique sur le bouton vert. **STOP** arrête tout.

![Page web sur PC](docs/images/page-pc.png)

### Sur le téléphone (iPhone, Android…)

1. Dans le jeu, appuie sur **B**, puis sur **Téléphone**.
2. Mets **Accès téléphone : Oui**. Un QR code apparaît.
3. Mets le téléphone sur **le même Wi-Fi** que le PC et scanne le QR code avec l'appareil photo.
4. La page s'ouvre sur le téléphone, avec le bouton STOP fixé en bas de l'écran.

Si la page ne s'ouvre pas sur le téléphone :
- vérifie que le PC et le téléphone sont sur le même Wi-Fi (pas en 4G/5G) ;
- **Windows** peut bloquer la connexion : quand il le demande, autorise **Java** sur les réseaux privés
  (ou dans *Pare-feu Windows* → *Autoriser une application* → Java) ;
- si le PC a plusieurs adresses (Ethernet + Wi-Fi, VPN…), utilise le bouton **Autre adresse**.
- **Android + Chrome** affiche « Se connecter aux appareils à proximité ? » ou l'erreur
  `ERR_LOCAL_NETWORK_PERMISSION_MISSING` : appuie sur **Continuer** puis **Autoriser**, et recharge la page.
  Si tu as refusé : *Paramètres Android → Applications → Chrome → Autorisations → Appareils à proximité → Autoriser*.

L'accès téléphone se remet sur **Non** à chaque lancement du jeu : il faut le réactiver quand tu en as besoin.

#### Icône sur l'écran d'accueil

Pour ouvrir la page comme une application, avec une icône (une pioche en diamant) :
1. Dans le jeu : **B** → **Téléphone** → mets **Garder le code : Oui** (ou le réglage « Garder le même code d'accès »
   dans l'onglet Réglages). Sans ça, le code change à chaque lancement et l'icône ne marcherait qu'une fois.
2. Scanne le QR code, puis ajoute la page :
   - **iPhone (Safari)** : bouton **Partager** → **Sur l'écran d'accueil** ;
   - **Android (Chrome)** : menu **⋮** → **Ajouter à l'écran d'accueil**.
3. Les fois suivantes : lance le jeu, active **Accès téléphone**, et touche l'icône.

Si tu appuies sur **Nouveau code**, l'ancienne icône ne marche plus : supprime-la et refais l'étape 2.

### Dans le jeu (touche B)

Appuie sur **B** pendant une partie : le menu reprend les mêmes onglets que la page web, avec les boutons de Minecraft.
Le jeu **ne se met pas en pause**. La touche se change dans *Options → Commandes → Raccourcis clavier*,
catégorie **Baritone Web**.

| Onglet Bûcheron | Réglages | Favoris |
|---|---|---|
| ![Bûcheron dans le menu en jeu](docs/images/menu-bucheron.png) | ![Réglages dans le menu en jeu](docs/images/menu-reglages.png) | ![Favoris dans le menu en jeu](docs/images/menu-favoris.png) |

Dans le menu, les réglages tiennent sur 3 pages (boutons ◀ ▶) ; survole un réglage pour voir son nom complet.
Sur la page web, ils sont tous affichés, rangés par groupes :

![Réglages sur la page web](docs/images/page-reglages.png)

## Favoris, commande libre, élytres

- **Favoris** (page et menu) : « Enregistrer ma position » avec un nom, « Maison ici », puis « Y aller » ou
  « Rentrer à la maison ». « Retour à ma mort » te ramène à l'endroit de ta dernière mort (Baritone note
  chaque mort tout seul). Les favoris sont ceux de Baritone : `#wp list` les montre aussi dans le chat.
- **Commande** : n'importe quelle commande Baritone, avec ou sans `#` (ex. `tunnel`, `wp list`,
  `set allowBreak false`). L'historique garde les 20 dernières commandes envoyées avec Baritone Web
  (page, téléphone ou menu) jusqu'à la fermeture du jeu.
- **Élytres** (onglet Aller à) : vol automatique longue distance vers X Z, prévu surtout pour le **Nether**
  (marche aussi ailleurs), avec des élytres équipées et des fusées dans l'inventaire.
  **La première fois**, Baritone affiche un avertissement dans le chat (fonction expérimentale) : lis-le, puis
  accepte-le toi-même dans l'onglet Commande avec `set elytraTermsAccepted true`. Dans le Nether, il vole mieux
  s'il connaît la graine du monde (`set elytraNetherSeed …`).

![Favoris sur la page](docs/images/page-favoris.png)

## Survie automatique

Baritone, seul, ne sait ni manger ni se battre. Baritone Web s'en charge, et **met Baritone en pause** pendant ce
temps : il reprend tout seul ce qu'il faisait juste après (trajet, minage…).

- **Se défendre** : il frappe, avec la meilleure arme de sa **barre d'objets** (épée, sinon hache),
  les monstres à portée (zombies, squelettes, araignées, slimes, creepers…) et toute créature qui vient de
  l'attaquer (loup, abeille, golem, enderman…). Il ne provoque pas les créatures neutres (endermen, piglins…)
  et **n'attaque jamais les joueurs**.
- **Manger tout seul** : quand la faim tombe à **7 cuisses ou moins**, il mange la meilleure nourriture de sa
  **barre d'objets**. Il ne mange jamais de chair putréfiée, d'œil d'araignée, de patate empoisonnée, de
  poisson-globe, de poulet cru, de ragoût suspect, de fruit de chorus ni de pomme dorée (trop précieuse).
  Pense à garder de la nourriture **dans la barre d'objets** : sinon le journal t'avertit.
- **Contourner les monstres** (réglage de Baritone) : il choisit un trajet qui évite les monstres. Un peu plus
  lent à calculer, donc désactivé au départ.

> **Sur un serveur multijoueur**, la défense automatique peut être vue comme de la **triche** (risque de
> bannissement). Elle est donc **désactivée à chaque fois que tu rejoins un serveur** ; si tu l'actives
> quand même, un avertissement s'affiche. En solo, elle est activée par défaut.

## Notifications

Quand Baritone a fini (« Arrivé à destination »), quand tu meurs ou quand ton inventaire est plein :
- un **message** s'affiche dans le jeu, au-dessus de la barre d'objets ;
- la page affiche un **bandeau**, joue un petit **son** et fait **vibrer** le téléphone.

Limites, imposées par les navigateurs (la page n'est pas en HTTPS) :
- la page doit rester **ouverte** : rien n'arrive si elle est fermée ou si le téléphone est verrouillé ;
- le son ne marche qu'après avoir **touché la page une fois** ;
- **l'iPhone ne vibre pas** (Safari ne le permet pas), seul Android vibre.

## Sécurité

Le mod ouvre un petit serveur web sur le **port 8765**. Il est protégé ainsi :

- **Code d'accès** de 32 caractères, tiré au hasard et **nouveau à chaque lancement du jeu**.
  Il est contenu dans le lien du chat et dans le QR code ; sans lui, aucune action n'est possible.
- Option **Garder le code** (désactivée au départ) : le code est alors enregistré dans
  `.minecraft/config/baritoneweb.json` et reste le même d'un lancement à l'autre (pour l'icône du téléphone).
  C'est un peu moins sûr : quelqu'un qui a vu ton code une fois peut s'en servir **tant que tu n'as pas appuyé
  sur Nouveau code**. Ne partage pas ce fichier. Remettre l'option sur Non efface le code du fichier.
- Bouton **Nouveau code** (écran Téléphone) : crée un autre code, et les pages déjà ouvertes ne marchent plus.
- Par défaut, le serveur n'est joignable **que depuis ton PC**. Il n'écoute sur le Wi-Fi que si tu actives l'accès téléphone.
- **10 codes faux** depuis un même appareil : il est bloqué **1 minute**.
- Un site web malveillant ne peut pas piloter ton jeu à travers ton navigateur (adresse vérifiée, aucun partage
  avec d'autres sites).
- Le code n'est **jamais** écrit dans le journal du jeu (`latest.log`) : tu peux le partager sans risque pour signaler un bug.

> Ne montre pas le QR code ni le lien en direct (stream, capture d'écran publique) : quelqu'un sur ton Wi-Fi
> pourrait s'en servir jusqu'au prochain « Nouveau code » ou au prochain lancement du jeu (si « Garder le code »
> est activé : jusqu'au prochain « Nouveau code » seulement).

## Problèmes fréquents

| Message | Solution |
|---|---|
| « Minecraft non connecté » | Le jeu est fermé, ou le mod n'a pas pu démarrer son serveur. Relance le jeu. |
| « Pas en partie » | Entre dans un monde : Baritone ne marche que dans une partie. |
| « Code d'accès invalide » | Le jeu a été relancé ou le code a changé : reclique sur **[Ouvrir la page]** dans le chat, ou rescanne le QR code. |
| L'icône de l'écran d'accueil ne marche plus | Le code a changé (Nouveau code, ou « Garder le code » désactivé) : supprime l'icône, rescanne le QR code et rajoute-la. Vérifie aussi que l'**accès téléphone** est activé, et que l'adresse du PC n'a pas changé (elle est dans l'icône : si la box en donne une autre au PC, refais l'icône). |
| La page est en anglais (ou en français) | Elle suit la langue de Minecraft (*Options → Langue*). Avant la première connexion au jeu, elle prend celle du navigateur. |
| « Bloqué 1 minute » | Trop de codes faux : attends une minute, puis rouvre le lien. |
| « Serveur web indisponible (port 8765 déjà utilisé ?) » | Un autre programme utilise le port 8765. Ferme-le, puis relance le jeu. Le menu **B** marche quand même. |
| `ERR_LOCAL_NETWORK_PERMISSION_MISSING` (Chrome Android) | Chrome n'a pas le droit d'accéder au réseau local : autorise « Appareils à proximité » pour Chrome (voir *Sur le téléphone*), puis recharge. |
| « Faim ! Pas de nourriture dans la barre d'objets » (journal) | Mets de la nourriture dans ta barre d'objets (les 9 cases du bas) : il ne va pas la chercher dans le reste de l'inventaire. |
| Il ne se défend pas sur un serveur | C'est voulu : active **Se défendre** dans Réglages (à tes risques, voir *Survie automatique*). |
| « Commande inconnue ou invalide » | Baritone a refusé la commande : vérifie les noms de blocs ou d'entités (en anglais, ex. `diamond_ore`, `cow`). |

## Compiler le mod soi-même

Il faut un **JDK 25** (par exemple [Eclipse Temurin 25](https://adoptium.net/)).

```bash
./gradlew build
```

Le mod est créé dans `build/libs/baritone-web-<version>.jar`. Gradle télécharge tout seul Minecraft, Fabric
et le jar de Baritone pour compiler. Les tests automatiques sont lancés en même temps.

Pour essayer le mod dans un Minecraft de développement, avec Baritone déjà inclus :

```bash
./gradlew runClient
```

Les détails techniques du projet (architecture, API HTTP, choix de sécurité) sont dans [`CLAUDE.md`](CLAUDE.md).

## Licences et crédits

- **Baritone Web** : © 2026 Capitaine_Max, licence [MIT](LICENSE).
- **[Baritone](https://github.com/cabaletta/baritone)** : © leijurv, Brady et contributeurs, licence LGPL-3.0.
  Il n'est **pas** inclus dans ce mod : tu l'installes à part.
- Police **[Monocraft](https://github.com/IdreesInc/Monocraft)** : © 2022 Idrees Hassan, licence SIL Open Font License 1.1
  ([texte](src/main/resources/licenses/Monocraft-OFL.txt)). Une version réduite aux caractères utiles est incluse dans la page web.
- **[QR Code generator](https://www.nayuki.io/page/qr-code-generator-library)** : © Project Nayuki, licence MIT
  ([texte](src/main/resources/licenses/qrcodegen-MIT.txt)), incluse dans le mod.

Ce mod n'est ni affilié à Mojang, ni à Microsoft, ni à l'équipe de Baritone.
