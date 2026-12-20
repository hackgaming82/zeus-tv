# ⚡ Zeus TV — guide

Ce dossier contient deux choses :

- **zeus-launcher/** : le code de l'écran d'accueil Zeus TV (à mettre sur GitHub).
- **optimiseur_tele_android.py** + **LANCER_WINDOWS.bat** : le programme pour ordinateur qui allège la télé et installe Zeus TV.

## 1. Mettre Zeus TV sur GitHub (une seule fois)

1. Crée un compte gratuit sur **github.com**.
2. **+** (en haut à droite) → **New repository** → nom `zeus-tv` → **Public** → **Create repository**.
3. Clique sur **uploading an existing file** et glisse **tout le contenu** du dossier `zeus-launcher`, y compris le dossier caché `.github`. Sous Windows, affiche les fichiers cachés si besoin (Explorateur → Affichage → Éléments masqués). Puis **Commit changes**.
4. Onglet **Actions** : la fabrication démarre toute seule (3 à 5 min). Une coche verte = c'est bon.

## 2. Publier une version téléchargeable par tout le monde

1. Sur la page du projet, à droite : **Releases** → **Create a new release**.
2. **Choose a tag** → tape `v1.3` → **Create new tag**. Titre : `Zeus TV 1.3`.
3. **Publish release**. Quelques minutes plus tard, **Zeus-TV.apk** apparaît dans la release : c'est le lien à partager.

S'il y a une croix rouge dans Actions, clique dessus et copie-moi le message d'erreur : je corrige.

## 3. Installer sur une télé

1. Sur la télé : Paramètres → Système → À propos → appuie 7 fois sur **Build** → puis Options pour les développeurs → active **Débogage USB**.
2. Note l'**adresse IP** de la télé (Paramètres → Réseau).
3. Sur l'ordinateur (même box) : installe **Python** (python.org, coche « Add Python to PATH ») et **Platform-Tools** (developer.android.com/tools/releases/platform-tools), dossier `platform-tools` à côté du programme.
4. Mets **Zeus-TV.apk** à côté du programme, double-clique sur **LANCER_WINDOWS.bat**, tape l'IP, valide sur la télé.
5. Option **2** (optimisation complète), puis **U** (installe Zeus TV), puis **R** (redémarrer).

Pour tout annuler sur une télé : option **A**.

## Personnaliser

- Ton nom dans « À propos » et en bas de l'accueil : `AUTEUR` en haut de `MainActivity.java`.
- Logo plus net : remplace `app/src/main/res/drawable-nodpi/zeus_logo.png` par ton logo original (PNG carré, fond transparent, 512×512).
