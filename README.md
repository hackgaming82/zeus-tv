<p align="center"><img src="docs/banniere.png" width="480" alt="Zeus TV"></p>

> **Guide complet, risques et garantie : https://hackgaming82.github.io/zeus-tv**
> Nouveau en 2.0 : le boost se fait depuis la télé, sans PC (Paramètres → Zeus Boost → Booster ma télé).

<h1 align="center">⚡ Zeus TV</h1>
<p align="center"><b>L'écran d'accueil ultra léger qui redonne vie aux télés Android.</b><br>
Aucune pub · aucune recommandation · rien en arrière-plan · gratuit</p>

<p align="center"><img src="docs/apercu.png" width="820" alt="Aperçu de Zeus TV"></p>

## Pourquoi

Sur beaucoup de télés Android TV / Google TV, l'écran d'accueil d'origine charge en permanence des pubs, des affiches et des recommandations. Sur une télé qui a 1,5 ou 2 Go de RAM, ça suffit à tout ralentir : ouvrir Netflix peut prendre une éternité.

**Zeus TV** remplace cet écran par un accueil qui ne fait rien d'autre qu'afficher tes applis. La télé retrouve sa mémoire pour ce qui compte.

## Fonctions

- **Intro foudroyante** à l'allumage : le logo arrive, l'éclair frappe, onde de choc
- **Orbe Zeus animée** : halo qui respire, anneaux qui tournent, points en orbite, et un éclair qui frappe le logo toutes les 7 secondes
- **Lumières qui dérivent** doucement dans le fond
- **Contour de lumière qui tourne** autour de l'appli sélectionnée
- **Reflet** qui passe sur le bouton principal
- **▶ Reprendre** : rouvre en un clic la dernière appli utilisée
- **Télé & HDMI** : accès direct à la TV et à chaque prise HDMI, avec le nom de l'appareil (PS5, box…) et un point vert quand il est branché
- **⚡ Bouton Boost** sur l'accueil : l'éclair frappe l'orbe et Zeus libère la mémoire (« Boost : 180 Mo libérés »)
- **Écran de veille Zeus** : l'orbe, l'heure et ton prénom en grand, qui bougent doucement pour ne pas marquer l'écran
- **Paramètres Zeus** : état « Télé boostée », compte Google, Wi-Fi, image, son, veille, stockage… avec icônes et explications
- **Alléger pour toutes les marques** : Zeus repère les applis inutiles du fabricant (TCL, Sony, Philips, Xiaomi…) sans jamais proposer ce qui est vital
- **Fenêtres et clavier Zeus** : plus aucune fenêtre grise dans Zeus
- **4 thèmes** : Violet Zeus, Cyan électrique, Rouge foudre, Or olympien
- **Réglages Zeus** redessinés : prénom (« Bonsoir Henzo 👋 »), thème, animations, jauge de mémoire de la télé
- **Bouton Home** : Zeus remplace l'accueil d'origine, sans ordinateur
- **Mises à jour par le Wi-Fi** : quand une nouvelle version sort, une pastille ⚡ apparaît sur l'accueil ; un clic et c'est installé
- **Alléger la télé** directement dans Zeus : bouton « Libérer la mémoire » et liste des applis qui tournent pour rien
- **Appui long sur OK** sur une appli : épingler, déplacer, infos

<p align="center"><img src="docs/reglages.png" width="720" alt="Réglages Zeus"></p>

## Beau, mais jamais au prix de la fluidité

| Mémoire de la télé | Ce que Zeus active |
|---|---|
| 3 Go et plus | Tout : intro, lumières mobiles, éclairs, contour tournant, reflet, ombres lumineuses |
| 2 Go | Intro, éclairs, contour tournant (orbe à 20 i/s, sans ombres ni lumières mobiles) |
| 1,5 Go et moins | Même style, sans aucune animation |

Dès que tu ouvres Netflix, YouTube ou un HDMI, **toutes les animations s'arrêtent**. Si la télé manque de mémoire, Zeus libère toutes ses images et se recharge quand tu reviens.

## Léger pour de vrai

| | Zeus TV |
|---|---|
| Bibliothèques externes | aucune |
| Connexion internet | une seule petite vérification par jour, pour les mises à jour |
| Service en arrière-plan | aucun (seulement un petit relais pour le bouton Home, si tu l'actives) |
| Images des applis | réduites à la taille des tuiles (~4× moins de RAM) |
| Android minimum | 5.0 |

## Compatible

Toutes les télés sous **Android TV / Google TV** : TCL, Thomson, Sony, Philips, Xiaomi, Hisense (modèles Android), Sharp, Toshiba, Nokia, Skyworth, boîtiers Android TV…

Pas compatible : Samsung (Tizen), LG (webOS), Hisense VIDAA, Panasonic, Roku (ce ne sont pas des systèmes Android).

## Installer (sans ordinateur, juste la télécommande)

1. Sur la télé, ouvre le **Play Store** et installe **Downloader** (par AFTVnews).
2. Ouvre Downloader et tape le **code Zeus** : **`CODE`** → **Installer**.
   La première fois, la télé demande d'autoriser Downloader à installer des applis : accepte.
3. Ouvre **Zeus TV**. Un guide s'affiche : active **« Zeus sur le bouton Home »**, et c'est fini.
4. Bonus : dans Réglages Zeus → **Alléger la télé**, coupe les applis qui tournent pour rien.

Pour revenir à l'accueil d'origine : Paramètres → Accessibilité → désactive « Zeus TV : bouton Home ».

### Zeus Boost : le vrai gain, en un double-clic sur PC (optionnel, une fois par télé)

L'appli seule ne peut pas toucher au système (règle d'Android). **Zeus Boost** le fait, sans rien installer :

1. Sur la télé : Paramètres → Système → À propos → appuie 7 fois sur **Build**, puis Options pour les développeurs → **Débogage USB**.
2. Sur un PC Windows (même box) : télécharge [`optimiseur/ZEUS_BOOST.bat`](optimiseur/ZEUS_BOOST.bat) et double-clique dessus.
3. Il trouve la télé tout seul. Sur la télé, coche **Toujours autoriser** → OK. Choisis **1**.

Il installe Zeus, coupe l'accueil d'origine et les services inutiles, accélère les menus, empêche les applis de tourner en fond, règle la mémoire, puis redémarre la télé. **Choix 2 = tout remettre comme avant.**

## Publier une nouvelle version

Onglet **Releases** → **Draft a new release** → tag `v1.5` (puis `v1.6`…) → **Publish release**.
GitHub fabrique l'APK avec ce numéro et le joint à la release ; toutes les télés avec Zeus voient la pastille ⚡ Mise à jour dans la journée.

## Licence

MIT — créé par **Henzo**.
