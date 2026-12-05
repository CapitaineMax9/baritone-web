# Baritone Web — consignes du projet

Mod Minecraft **Fabric, côté client**, qui pilote **Baritone** via son API, de trois façons :
1. une **page web** servie par le mod (navigateur du PC) ;
2. la **même page sur iPhone** via le Wi-Fi (QR code) ;
3. un **menu dans le jeu** (touche B), sans passer par le serveur web.

Auteur : **Capitaine_Max** (pseudo à utiliser partout : `authors` de `fabric.mod.json`, README, licence, crédits).
Licence : **MIT** (fichier `LICENSE`, champ `license` de `fabric.mod.json`).
Paquet Java : `fr.capitaine_max.baritoneweb` (en minuscules, convention Java).

Langue : code et noms de classes en anglais, commentaires en **français**, textes visibles par l'utilisateur
en **français et en anglais** selon la langue de Minecraft (`Texts.tr(fr, en)`, `tr(fr, en)` dans la page ; voir 1.3).

## Architecture

```
Navigateur PC ─┐
iPhone (Wi-Fi) ┴─> WebServer (jeton vérifié) ─> BaritoneBridge ─> API Baritone ─> Minecraft
Menu en jeu (B) ─────────────── direct ──────────> BaritoneBridge
```

`BaritoneBridge` est la **seule** classe qui appelle Baritone. Toute action venant d'un autre fil
(serveur web) est renvoyée sur le fil du jeu avec `Minecraft.getInstance().execute(() -> ...)`.

## Fichiers

```
src/main/java/fr/capitaine_max/baritoneweb/
  BaritoneWebMod.java   démarre/arrête le serveur, enregistre la touche B
  BaritoneBridge.java   commandes, stop, réglages, état Baritone (sur le fil du jeu)
  ToggleSettings.java   les 24 réglages Oui/Non (nom, libellés fr/en longs et courts, Baritone ou mod, groupe), sans le jeu
  AccessToken.java      code d'accès (32 caractères, SecureRandom, comparaison en temps constant)
  AttemptLimiter.java   blocage d'une IP 1 minute après 10 codes faux
  HostValidator.java    vérifie l'en-tête Host (127.0.0.1, localhost, IPv4 locales du PC)
  BaritoneState.java    état Baritone (actif, processus, objectif), sans dépendance au jeu
  ActionResult.java     résultat d'une action : ok / erreur / Minecraft non connecté
  CommandValidator.java nettoie et vérifie une commande (sans « # », 256 car. max, une seule ligne)
  StatusReader.java     position, vie, faim + état Baritone -> JSON
  WebServer.java        com.sun.net.httpserver.HttpServer, routes /api/..., jeton, sécurité
  ControlScreen.java    menu en jeu : état, onglets d'actions, réglages, Stop
  CommandBuilder.java   construit les commandes du menu (mêmes règles/messages que les constructeurs JS de la page)
  PhoneScreen.java      option Accès téléphone, QR code, bouton Nouveau code (ouvert par le bouton « Téléphone » du menu)
  SurvivalRules.java    règles de survie sans le jeu : nourriture (meilleure, jamais nocive/précieuse), arme
                        (épée > hache), mémoire des attaquants (10 s), réglages défense/repas
  SurvivalHelper.java   survie en jeu à chaque tick : défense puis repas, Baritone mis en pause pendant ce temps
  Journal.java          derniers événements (Baritone, défense, repas, fin…) pour la page, sans le jeu
  ProgressTracker.java  progression 0-1 à partir de estimatedTicksToGoal (1re estimation = départ) + format de durée
  StatusEvents.java     détecte fin de tâche (« Arrivé à destination » si dans l'objectif), mort, inventaire plein
  Waypoints.java        favoris sans le jeu : noms (32 car.), id « tag:x:y:z:date », tri, JSON, actions
  CommandHistory.java   20 dernières commandes réussies (toutes sources), sans doublon, sans le jeu
  PhoneAccess.java      choix de l'IP Wi-Fi du PC (192.168 > 10 > 172.16-31, sans 169.254) et URL du QR code
  ModConfig.java        config/baritoneweb.json : {"garderCode","code"} (code gardé seulement si l'option est active)
  Texts.java            langue du jeu (fr si le code commence par « fr », sinon en) et Texts.tr(fr, en)
src/main/resources/
  fabric.mod.json       dépend de fabricloader, fabric-api et baritone
  assets/baritoneweb/lang/fr_fr.json, en_us.json  noms de la touche et de sa catégorie
  web/index.html        page unique (HTML/CSS/JS inline), adaptée PC et téléphone
  web/monocraft.woff2   police pixel Monocraft réduite aux caractères utiles (servie sur /monocraft.woff2)
  web/icon-180.png, icon-512.png, manifest.webmanifest  icône (pioche en diamant) pour l'écran d'accueil
  licenses/Monocraft-OFL.txt  licence SIL OFL 1.1 de la police (à garder avec la police)
  licenses/qrcodegen-MIT.txt  notice MIT de qrcodegen (absente de son jar, obligatoire car incluse dans le nôtre)
README.md               guide utilisateur en français (installation, utilisation, sécurité, problèmes fréquents)
docs/images/            captures du vrai jeu et de la page pour le README
tools/icone.py          dessine les deux icônes PNG (pixel art original, Pillow)
```

Dépendance Baritone : le jar **`baritone-api-fabric-<version>.jar`** (type *api*, pas *standalone*).
Gradle le télécharge tout seul depuis https://github.com/cabaletta/baritone/releases (dépôt `ivy` dans `build.gradle`)
et l'ajoute en `compileOnly` : pas de jar dans le dépôt Git.
QR code : bibliothèque `io.nayuki:qrcodegen` (Maven Central), incluse dans le jar (`include`).

## Versions

| Élément | Version |
|---|---|
| Minecraft | **26.3** (fixée par la dernière release de Baritone) |
| Baritone | **1.20.0** (`baritone_version` dans `gradle.properties`) |
| Java | **25** (obligatoire depuis Minecraft 26.1) |
| Fabric Loader / Loom / Fabric API | 0.20.1 / 1.19-SNAPSHOT / 0.168.0+26.3 |
| Gradle | 9.8.2 (wrapper) |

Depuis 26.1, Minecraft n'est plus obfusqué : on utilise les **noms officiels Mojang**
(`Minecraft`, `LocalPlayer`, `Screen`, `KeyMapping`…), pas Yarn (`MinecraftClient`, `ClientPlayerEntity`…).
Compiler : `./gradlew build` avec Java 25 (dans le conteneur cloud : `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64`).
Tests JUnit (`src/test`) pour tout ce qui ne dépend pas du jeu (serveur web, JSON, sécurité).
Plugin Gradle : `net.fabricmc.fabric-loom` ; dépendances en `implementation` / `compileOnly` (plus de `mod*`).

## API HTTP (port 8765)

| Route | Méthode | Rôle |
|---|---|---|
| `/` | GET | renvoie `web/index.html` |
| `/monocraft.woff2`, `/icon-180.png`, `/icon-512.png`, `/manifest.webmanifest` | GET | fichiers statiques, sans code |
| `/api/status` | GET | `{"x","y","z","vie","faim","actif","processus","objectif","connecte","langue","tempsRestant","progression","placesLibres","placesTotal"}` (hors partie : `{"connecte":false,"langue":"fr"}` ; `langue` = `fr`/`en` (langue du jeu) ; `processus`/`objectif`/`tempsRestant` (s)/`progression` (0-1) à `null` si inconnus) |
| `/api/journal` | GET | `?depuis=<id>` -> `{"dernier":<id>,"entrees":[{"id","heure"(ms),"type","texte","notifier"}]}` ; types `baritone`, `info`, `defense`, `repas`, `fin`, `mort`, `inventaire` (les trois derniers : `notifier:true`) ; 100 entrées max |
| `/api/waypoints` | GET/POST | GET `{"favoris":[{"id","nom","type","libelleType","x","y","z","distance","date"}]}` (maison, favoris par nom, lits, 3 dernières morts). POST `{"action":"enregistrer","nom"}` / `maison` / `aller`+`id` / `supprimer`+`id` / `rentrer` / `mort` |
| `/api/historique` | GET | `{"commandes":[...]}` : 20 dernières commandes réussies envoyées par le mod (pas celles du chat) |
| `/api/command` | POST | `{"cmd":"mine 64 diamond_ore"}` -> `getCommandManager().execute(cmd)` |
| `/api/stop` | POST | `getPathingBehavior().cancelEverything()` |
| `/api/settings` | GET/POST | les 24 clés de `ToggleSettings` (réglages Baritone + `defend`, `autoEat`, `keepToken` du mod). GET : `{"allowBreak":true,...}` ; POST : `{"allowBreak":false}` (un ou plusieurs, refus si nom inconnu ou valeur non booléenne). Sauvegardé avec `SettingsUtil.save` (comme `#set`), même sans monde chargé |

Réponse des actions (`/api/command`, `/api/stop`) : `{"ok":true}` ou `{"ok":false,"erreur":"..."}`,
code 200 (réussi), 400 (refusé), 503 (aucun monde chargé), 405 (mauvaise méthode). Corps JSON limité à 4 Ko.
`WebServer` ne dépend pas de Minecraft : il passe par l'interface `WebServer.Backend` (un faux jeu dans les tests).

Appels Baritone : `BaritoneAPI.getProvider().getPrimaryBaritone()` puis
`getCommandManager().execute(...)`, `getPathingBehavior().isPathing()`,
`getPathingControlManager().mostRecentInControl()`, `getPathingBehavior().getGoal()`
(sinon `getCustomGoalProcess().getGoal()` si le « goto » est le processus en cours),
`BaritoneAPI.getSettings().<réglage>.value`.

## Sécurité (obligatoire)

- Par défaut le serveur écoute **uniquement sur 127.0.0.1**. L'option « Accès téléphone » (désactivée par défaut) le fait écouter sur `0.0.0.0`.
- **Jeton** aléatoire de 32 caractères (`SecureRandom`), recréé à chaque lancement (sauf option « Garder le même code », voir 1.3), exigé sur toutes les routes `/api/...` (en-tête `X-Token` ; la page le lit dans `?t=` puis le garde en mémoire).
- Lien `http://127.0.0.1:8765/?t=<jeton>` affiché cliquable dans le chat au démarrage ; QR code avec l'IP locale du PC dans `PhoneScreen`.
- Bouton « Nouveau code » : régénère le jeton.
- 10 jetons faux depuis une IP -> blocage 1 minute.
- Vérifier l'en-tête `Host` (127.0.0.1, localhost, IP locale), aucun en-tête CORS.

Mise en œuvre (étape 6) :
- `/` et `/monocraft.woff2` sans code ; tout `/api/...` exige `X-Token` (401 sinon, 429 si bloqué, 403 si Host refusé).
- Code **manquant** : 401 sans compter d'essai. Code **faux** : compté ; au 10e, IP bloquée 1 min (même avec le bon code). Code juste : compteur remis à zéro.
- Le code n'est **jamais** écrit dans `latest.log`. Attention : Minecraft recopie le texte du chat dans le journal,
  donc le message du chat (à chaque entrée dans un monde et après « Nouveau code ») montre seulement
  `[Ouvrir la page]` (ClickEvent.OpenUrl) et `[Copier le lien]` (ClickEvent.CopyToClipboard) : l'URL n'est que dans le clic.
- En-têtes ajoutés partout : `Content-Security-Policy` (rien d'extérieur, `manifest-src 'self'`, `frame-ancestors 'none'`), `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `nosniff`.
- La page retire `?t=` de la barre d'adresse (sauf si `keepToken` est vrai : l'icône a besoin de l'URL complète), garde le code dans `sessionStorage`, et **arrête d'interroger** le mod après un 401 (sinon elle se ferait bloquer) ; bouton « Réessayer ».

## Page web

Onglets : Aller à (x y z / x z / y / bloc, bouton « ma position »), Miner (minerais à cocher + quantité),
Bûcheron (bois à cocher + quantité -> `#mine <q> oak_log ...` ; liste `BOIS` = `CommandBuilder.Wood`, chêne coché),
Farm (rayon), Suivre (joueur / joueurs / entité / entités), Explorer (x z optionnels), Construire (fichier + x y z),
Réglages (interrupteurs Oui/Non). En haut : état en direct (`/api/status` toutes les 500 ms).
Bouton Stop rouge toujours visible (fixé en bas sur téléphone). Si le mod ne répond pas : « Minecraft non connecté ».
Police : **Monocraft** (SIL OFL 1.1, © Idrees Hassan), sous-ensemble WOFF2 (~8 Ko) fait avec `pyftsubset` (U+0020-007E, U+00A0-00FF, U+0152-0153, U+2010-2027, U+2190-2193, ♥ ◆ ● ✔ ☠), ligatures désactivées.
Style : **thème sombre façon Minecraft** (boutons gris biseautés, ombre de texte, couleurs des textes du jeu),
aucune ressource externe (la page doit marcher sans Internet). Données affichées avec `textContent` uniquement (jamais `innerHTML`).
Minerais par défaut : diamant (coché), fer, or, charbon, cuivre, redstone, lapis, émeraude (normal + deepslate), quartz du Nether, débris antiques.
Sous chaque onglet : aperçu de la commande Baritone envoyée. Coordonnées : entiers ou `~`.
La liste des réglages de la page (`REGLAGES` dans `index.html`) doit rester identique à `ToggleSettings`.

## Menu en jeu

`ControlScreen` reprend les mêmes éléments avec les widgets Minecraft. `isPauseScreen()` renvoie `false`
(c'est le `shouldPause()` de Yarn).
- Touche **B** (`key.baritoneweb.open`, catégorie `baritoneweb:main`) via `KeyMappingHelper` de Fabric API ;
  ouvre le menu seulement en partie et si aucun autre écran n'est ouvert (`client.gui.screen() == null`).
- En 26.3 : écran ouvert avec `client.gui.setScreen(...)`, dessin dans `extractRenderState` / `extractBackground`
  avec `GuiGraphicsExtractor` (plus de `render(GuiGraphics)`), couleurs en ARGB (`0xFFRRGGBB`).
- Saisies gardées entre deux ouvertures (état statique). Onglet ouvert et mode choisi = bouton grisé.
- Les listes de minerais (`CommandBuilder.Ore`) et de réglages (`ToggleSettings`) sont vérifiées par des tests
  contre celles de `index.html`.
Pas de navigateur intégré (MCEF écarté).

## Survie (1.1)

Baritone ne mange pas et ne se défend pas : c'est le mod qui le fait (`SurvivalHelper`, à chaque fin de tick).
- **Pause de Baritone** : `BaritoneBridge.registerSurvivalPause()` enregistre un `IBaritoneProcess` de priorité 10
  (> 5.1, le plus haut de Baritone) qui renvoie `REQUEST_PAUSE` tant que le mod se bat ou mange ; Baritone reprend
  ensuite tout seul sa tâche. Pendant la pause, le « processus » affiché est « Défense (Zombie) » ou « Repas ».
- **Défense** (réglage `defend`) : cibles à portée (`entityInteractionRange`, mesurée des yeux au **point le plus
  proche** de la créature, pas à son centre : sinon les gros slimes frappent hors de portée), visibles. Cible =
  `Enemy` sauf `NeutralMob` et `AbstractPiglin`, ou toute `Mob` qui nous a frappés il y a moins de 10 s
  (`getLastDamageSource()` côté client). **Jamais un joueur.** Coup seulement si `getAttackStrengthScale(0.5) >= 0.95`,
  via `gameMode.attack` + `swing(MAIN_HAND, ATTACK_ANIMATION)` : marche même avec le menu B ouvert.
  Activée par défaut **en solo**, désactivée à chaque entrée sur **un serveur** ; l'activer sur un serveur renvoie
  un avertissement (`{"ok":true,"avertissement":...}`) : risque d'être vu comme de la triche.
- **Repas** (réglage `autoEat`, activé par défaut) : faim ≤ 14 (7 cuisses) -> meilleure nourriture de la **barre
  d'objets** (nutrition + saturation), jamais chair putréfiée, œil d'araignée, patate empoisonnée, poisson-globe,
  poulet cru, ragoût suspect, chorus, pommes dorées. `gameMode.useItem` + `keyUse.setDown(true)` jusqu'à la fin.
  Sans nourriture dans la barre : un message dans le journal (au plus une fois par minute).
- Après le combat/repas, l'objet tenu avant est remis en main (1 s plus tard).
- Réglage Baritone `avoidance` (« Contourner les monstres sur le trajet ») exposé dans Réglages (désactivé par défaut).
- Testé en vrai (03-05/12/2026) : zombie tué, gros slime découpé, pain mangé à 7 cuisses (chair putréfiée ignorée),
  goto interrompu par un zombie puis repris jusqu'au bout.
- Monde de test : `allowCommands` activé dans `run/saves/Test/level.dat` (nbtlib) pour `/give`, `/summon`, `/effect`.

## Suivi (1.1)

- `BaritoneBridge.readState()` donne aussi `etaTicks` (`estimatedTicksToGoal`), `atGoal` (dernier objectif connu
  contenant la position du joueur) et `survivalPause`. Le logger de Baritone (`Settings.logger`) est enveloppé une
  fois pour recopier ses messages dans le journal (préfixe « [Baritone] » retiré), puis il les transmet au chat.
- `StatusReader` calcule à chaque tick : places libres (36 cases de l'inventaire principal), progression, et les
  événements (`StatusEvents`) -> journal + `player.sendOverlayMessage` (au-dessus de la barre d'objets).
  Une fin de tâche n'est signalée que si une vraie tâche a eu lieu (pas seulement une pause de survie).
- Défense : une ligne de journal par type de créature toutes les 10 s au plus (sinon les petits slimes noient le journal).
- Page : ligne « Progression » (barre + « ≈ 1 min 15 s ») et « Inventaire » dans l'en-tête ; panneau Journal
  toujours visible (50 dernières lignes) ; `/api/journal` toutes les secondes ; les événements `notifier`
  arrivés **après** le chargement -> bandeau + bip (WebAudio, débloqué au 1er clic/toucher) + vibration (Android).
  Si `dernier` diminue (jeu relancé), le journal repart de zéro. Arrêt sur 401/403/429 comme `/api/status`.
- Menu B : 3e ligne d'état (barre, temps, inventaire) ; onglets et contenu descendus de 11 px.
- Testé en vrai : goto de 60 blocs depuis la page (barre, temps, « Arrivé à destination » en 8 s), `/kill` -> « Tu es mort ! ».

## Accès téléphone (étape 8)

- Option **désactivée à chaque lancement** (non sauvegardée) : `BaritoneWebMod.setPhoneAccess` redémarre le serveur
  sur `0.0.0.0` (oui) ou `127.0.0.1` (non).
- QR code `io.nayuki:qrcodegen` 1.8.0 (`implementation` + `include`), niveau de correction **LOW** (écran : 33 modules,
  gros carrés), dessiné avec `graphics.fill` sur fond blanc avec une marge de 2 modules.
- « Nouveau code » : nouveau jeton + nouveau lien dans le chat ; les pages déjà ouvertes reçoivent 401.
- Si le PC a plusieurs IP : bouton « Autre adresse ».

## Tester dans le vrai jeu (conteneur cloud)

Testé en vrai le 03/12/2026 (menu, page PC et téléphone, QR code décodé, Nouveau code, Host refusé) :
1. Monde de test : serveur officiel 26.3 (`eula=true` accepté **avec l'accord explicite de l'utilisateur**),
   `level-type=minecraft:flat`, copié dans `run/saves/Test` (`run/` est ignoré par Git).
2. `Xvfb :99 -screen 0 1280x720x24 +extension GLX +render`, puis
   `DISPLAY=:99 SDL_VIDEO_FORCE_EGL=1 LIBGL_ALWAYS_SOFTWARE=1 ./gradlew runClient --args="--quickPlaySingleplayer Test --width 1280 --height 720"`
   (Minecraft 26.3 ouvre sa fenêtre avec SDL : sans EGL forcé, « Couldn't find matching GLX visual »).
3. Au premier lancement, cliquer « Continue » sur l'écran d'accessibilité.
4. `xdotool` (clavier/souris), `import -window root` (captures), `zbarimg` (lire le QR code).
Baritone est ajouté au lancement de test par `localRuntime` (jamais dans le jar du mod).
Hôte réseau en plus pour les ressources du jeu : `resources.download.minecraft.net`.

## Publier une version

1. Mettre `version=X.Y.Z` dans `gradle.properties` et écrire `docs/releases/vX.Y.Z.md` (notes en français).
2. Committer sur `main`, puis créer le tag `vX.Y.Z` (ou `X.Y.Z`) : en le poussant, ou en publiant la release sur GitHub.
3. Le workflow `.github/workflows/release.yml` compile (Java 25), lance les tests, vérifie que le tag
   correspond à la version, puis crée la release avec le .jar et son SHA-256 ; si la release existe déjà,
   il y ajoute seulement le .jar. Lancement manuel possible : Actions > Release > Run workflow (champ « tag »).
   Attention : un workflow ajouté **après** la création d'un tag ne se déclenche pas pour ce tag.
(Une session Claude Code cloud ne peut pas créer de release directement via l'API : passer par ce workflow.)

## Feuille de route (choisie le 04/12/2026)

Avant la 1.1 : corriger d'abord les retours de test de la 1.0 par l'utilisateur.
Une version publiée à la fois, chacune testée (si possible dans le vrai jeu), dans cet ordre :

1. **1.1 Suivi** — **fait** (05/12/2026), avec en plus l'onglet **Bûcheron** et la **survie** (défense, repas),
   demandés par l'utilisateur après son test de la 1.0 (Baritone se laissait tuer) : temps restant + barre de progression (`estimatedTicksToGoal`), notification de fin de tâche,
   journal des messages de Baritone sur la page, inventaire résumé (places libres, alerte « plein »).
   - Notification : **bandeau dans la page + son + vibration (Android) + message dans le jeu**.
     Pas de vraies notifications (exigent HTTPS) ; Safari iOS ne vibre pas ; rien si la page est fermée.
2. **1.2 Actions** — **fait** (05/12/2026) : favoris / waypoints Baritone (`#sethome`, `#home`, `#waypoints`), commande libre + historique,
   tunnel / surface / élytres.
3. **1.3 Confort** — **fait** (05/12/2026) : icône sur l'écran d'accueil, plus de réglages Baritone, version anglaise.
4. **2.0 Multi-versions** : autres versions de Minecraft avec Stonecutter (limité aux versions où Baritone existe).

## Actions (1.2)

- Favoris = `IWaypointCollection` de `getWorldProvider().getCurrentWorld()` ; « aller » =
  `getCustomGoalProcess().setGoalAndPath(new GoalBlock(...))`. Baritone nomme ses morts « death » :
  `Info.displayName()` traduit un nom égal au tag anglais. Les morts sont enregistrées par Baritone lui-même.
- Commandes multiples : `CommandBuilder.Result.commands()` (ex. élytres : `goal X Z` puis `elytra`), envoyées
  l'une après l'autre (menu : `executeAll`, page : boucle), arrêt à la première refusée ; aperçu « … puis #… ».
- `#elytra` exige que l'utilisateur accepte lui-même `elytraTermsAccepted` (ne jamais l'activer à sa place).
- Le journal ignore les lignes de Baritone sans texte (`--`, `<< | >> 1/1`).
- Menu : 10 onglets sur 2 lignes (`CONTENT_Y` calculé), favoris paginés par 2, Bûcheron 4 colonnes,
  Réglages 3 colonnes (libellés courts dans `ToggleSettings.shortLabel`). Page : onglets à la ligne si besoin.
- Testé en vrai : maison + favori enregistrés depuis le menu, « Rentrer à la maison » (Z 31 -> 11), favoris lus
  par `#wp list`, tunnel 3×3×5 (« Done building »), surface, avertissement élytres, page Favoris et Commande.

## Confort (1.3)

- **Garder le même code** (`keepToken`, désactivé par défaut) : `ModConfig` enregistre le code dans
  `config/baritoneweb.json` (écriture atomique .tmp + ATOMIC_MOVE) ; désactiver efface le code du fichier ;
  « Nouveau code » enregistre le nouveau. L'activer renvoie un avertissement (`okWithWarning`). Jamais dans le manifeste.
  Bouton aussi dans `PhoneScreen`. Le manifeste n'a pas de `start_url` : l'icône garde l'URL de la page (avec `?t=`).
- **Réglages** : 24 entrées dans `ToggleSettings`, groupes Déplacements, Minage et outils, Farm, Affichage et divers,
  Survie, Accès. Page : grille 2 colonnes avec un titre par groupe ; menu : 9 par page, boutons ◀ ▶, groupes affichés,
  infobulle = libellé long. `REGLAGES` de la page = `[clé, libellé fr, groupe fr, libellé en, groupe en]`, vérifié par `PageReglagesTest`.
- **Anglais** : la langue suit celle de Minecraft (`client.getLanguageManager().getSelected()`, lue à chaque tick
  par `Texts.setGameLanguage`) : français si elle commence par « fr », anglais sinon. Java : `Texts.tr("…", "…")`
  partout (enums avec champs `fr`/`en` + `label()`). Page : `tr(fr, en)` en JS, attributs `data-en`,
  `data-en-placeholder`, `data-en-title`, paragraphes `.t-fr`/`.t-en` masqués selon `html[lang]`, `appliquerLangue()`
  avec `aRetraduire` pour les listes faites en JS. Langue reçue dans `/api/status`, retenue dans `localStorage`
  (`baritoneweb-langue`) ; avant la toute première connexion : langue du navigateur.
  En anglais, pas d'espace avant « : » (`Texts.tr(" : ", ": ")`).
- Bandeau de notification fermé tout seul après 15 s (mort : 30 s), sinon il cachait les onglets sur téléphone.
- Testé en vrai : menu, chat, écran Téléphone et page en anglais (`lang:en_us` dans `run/options.txt`) puis en
  français ; code identique après redémarrage avec l'option, nouveau code enregistré, option désactivée -> code effacé ;
  réglage `renderPath` changé depuis la page ; icônes et manifeste servis ; code absent de `latest.log`.

## Multi-versions

Prévu plus tard avec **Stonecutter** (un .jar par version de Minecraft). Pour l'instant : **une seule version**,
mais garder le code dépendant de Minecraft (écrans, touche, lecture du joueur) isolé dans `ControlScreen`,
`PhoneScreen`, `StatusReader` et `BaritoneWebMod`, pour faciliter l'ajout des autres versions.

## Ordre de travail

1. Projet Fabric de base qui compile (`./gradlew build`).
2. `/api/status` avec la position, testé.
3. `BaritoneBridge` + `/api/command` + `/api/stop`.
4. Vie, faim, état Baritone dans `/api/status`.
5. `web/index.html`.
6. Sécurité (jeton, blocage, Host).
7. Menu en jeu (touche B).
8. Accès téléphone + QR code.
9. README en français : installation (jar du mod + jar `baritone-api-fabric` dans `.minecraft/mods`) et utilisation.

Faire un commit par étape. Ne jamais marquer une étape comme finie si `./gradlew build` échoue.
