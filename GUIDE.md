# ⚡ Zeus TV — guide

## Pour tout le monde : installer Zeus avec la télécommande

1. **Play Store** de la télé → installe **Downloader** (par AFTVnews).
2. Ouvre Downloader → tape le **code Zeus** → **Installer**.
   (La première fois : autorise Downloader à installer des applis.)
3. Ouvre **Zeus TV** → le guide s'ouvre → **Zeus sur le bouton Home** → **Ouvrir** →
   choisis **« Zeus TV : bouton Home »** → **Activer** → **OK** → Retour.
4. Appuie sur **Home** : c'est Zeus ⚡

Bonus : Réglages Zeus → **Alléger la télé** → « Libérer la mémoire » et couper les applis inutiles.

Pour revenir à l'accueil d'origine : Paramètres → Accessibilité → désactive « Zeus TV : bouton Home ».

## Pour le créateur : publier une nouvelle version

1. Onglet **Releases** → **Draft a new release** → **Choose a tag** → `v1.5` (puis `v1.6`…) → **Publish release**.
2. GitHub fabrique **Zeus-TV.apk** avec ce numéro et le joint à la release (2 min).
3. Toutes les télés avec Zeus affichent **⚡ Mise à jour** dans la journée.
4. Lien direct, toujours vers la dernière version :
   `https://github.com/hackgaming82/zeus-tv/releases/latest/download/Zeus-TV.apk`
   Colle-le sur **go.aftvnews.com** pour obtenir le code Downloader (valable pour toutes les versions).

⚠️ La clé de signature (secrets `ZEUS_KEYSTORE` et `ZEUS_KEY_PASSWORD`) ne doit jamais changer :
sans elle, les mises à jour sont refusées par les télés. Garde une copie du fichier de la clé.

## Zeus Boost (PC Windows, une fois par télé) : le vrai gain

1. Télé : Paramètres → Système → À propos → 7 fois sur **Build** → Options pour les développeurs → **Débogage USB**.
2. PC (même box) : double-clic sur **`optimiseur/ZEUS_BOOST.bat`**. Rien à installer.
3. Il trouve la télé tout seul → sur la télé : **Toujours autoriser** → OK → choisis **1**.
4. La télé redémarre directement sur Zeus.

**Choix 2** = tout remettre comme avant.

(Mode expert : `optimiseur_tele_android.py`, plus de réglages, demande Python.)
