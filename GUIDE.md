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

## Mode avancé (optionnel, avec un PC)

Le dossier `optimiseur` va plus loin que l'appli (applis du fabricant, limite de mémoire,
recompilation des applis, test de vitesse). Il faut Python et les Platform-Tools :
voir les instructions au début de `optimiseur_tele_android.py`.
