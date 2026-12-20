#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
OPTIMISEUR TELE ANDROID  -  redonne vie aux televiseurs "obsoletes"
===================================================================
Compatible avec toutes les teles sous Android TV / Google TV :
TCL, Thomson, Sony, Philips, Xiaomi, Hisense (modeles Android), Sharp,
Toshiba, Nokia, Chiq, Skyworth, Grundig, boitiers Android TV...
La marque et le modele sont detectes automatiquement.

NON compatible (pas Android) : Samsung (Tizen), LG (webOS),
Hisense VIDAA, Panasonic (My Home Screen), Roku TV.

Fonctionnement : se lance sur l'ordinateur, se connecte a la tele par le
Wi-Fi grace a ADB (Android platform-tools). Aucun root, aucune modification
du systeme verrouille : uniquement des reglages officiels d'Android.

TOUT EST REVERSIBLE : chaque changement est note dans un journal propre a
chaque tele (dossier "journaux"), et l'option A annule tout.
"""

import os
import re
import shutil
import subprocess
import sys
import time

DOSSIER = os.path.dirname(os.path.abspath(__file__))
DOSSIER_JOURNAUX = os.path.join(DOSSIER, "journaux")
FICHIER_IP = os.path.join(DOSSIER, "derniere_adresse.txt")

ADB = None
SERIE = None          # appareil cible (ex : 192.168.1.25:5555)
INFO = {}             # marque, modele, sdk, ram...


# =====================================================================
#  LISTES
# =====================================================================

# Services Google / Android TV inutiles, presents sur toutes les marques
GOOGLE_INUTILE = {
    "com.google.android.tvrecommendations": "Recommandations TV (tourne en fond)",
    "com.google.android.leanbacklauncher.recommendations": "Recommandations accueil (ancien Android TV)",
    "com.google.android.backdrop": "Ecran de veille 'Mode Ambiant' (gourmand)",
    "com.google.android.apps.tv.dreamx": "Ecran de veille Google TV",
    "com.google.android.play.games": "Google Play Jeux",
    "com.google.android.youtube.tvmusic": "YouTube Music",
    "com.google.android.youtube.tvkids": "YouTube Kids",
    "com.google.android.videos": "Google TV Films / Play Films",
    "com.google.android.feedback": "Google Feedback",
    "com.google.android.tv.bugreportsender": "Envoi de rapports de bugs",
    "com.google.android.speech.pumpkin": "Commandes vocales hors-ligne",
    "com.google.android.marvin.talkback": "TalkBack (lecteur d'ecran)",
}

# Applis partenaires souvent preinstallees (on demande a chaque fois)
PARTENAIRES = {
    "com.netflix.ninja": "Netflix",
    "com.amazon.amazonvideo.livingroom": "Prime Video",
    "com.disney.disneyplus": "Disney+",
    "com.spotify.tv.android": "Spotify",
    "tv.pluto.android": "Pluto TV",
    "com.rakutentv.androidtv": "Rakuten TV",
    "com.canal.android.canal": "myCANAL",
    "com.plexapp.android": "Plex",
    "com.zattoo.player": "Zattoo",
    "com.molotov.android.tv": "Molotov",
    "com.tubitv": "Tubi",
    "com.facebook.katana": "Facebook",
    "com.google.android.apps.mediashell": "Chromecast integre (garde-le si tu castes !)",
}

# Prefixes des applis du fabricant, selon la marque detectee
PREFIXES_MARQUE = {
    "tcl":      ("com.tcl.", "com.tct.", "com.android.tcl"),
    "thomson":  ("com.tcl.", "com.tct."),
    "sony":     ("com.sony.dtv.", "com.sony.", "com.sonymobile."),
    "philips":  ("org.droidtv.", "com.tpvision.", "com.philips."),
    "tpvision": ("org.droidtv.", "com.tpvision.", "com.philips."),
    "xiaomi":   ("com.mitv.", "com.xiaomi.", "com.miui."),
    "hisense":  ("com.hisense.", "com.jamdeo.", "com.vidaa."),
    "sharp":    ("com.sharp.", "com.foxxum."),
    "toshiba":  ("com.toshiba.", "com.vestel."),
    "vestel":   ("com.vestel.", "com.foxxum."),
    "skyworth": ("com.skyworth.", "com.coocaa."),
    "changhong": ("com.changhong.",),
    "nokia":    ("com.streamview.", "com.nokia."),
    "mediatek": ("com.mediatek.",),
}
PREFIXES_GENERIQUES = ("com.mediatek.wwtv.", "com.realtek.", "com.amlogic.")

# Mots-cles a NE JAMAIS toucher (image, son, sources, chaines, systeme...)
INTERDIT = [
    "launcher", "systemui", "settings", "ota", "update", "upgrade", "provider",
    "inputmethod", "keyboard", "ime", "telephony", "setupwizard", "framework",
    "bluetooth", "wifi", "network", "gms", "gsf", "vending", "packageinstaller",
    "permissioncontroller", "webview", "security", "media", "audio", "sound",
    "picture", "video", "display", "hdmi", "cec", "tvinput", "input", "tuner",
    "dtv", "atv", "livetv", "channel", "source", "scan", "epg", "pvr", "ci",
    "remote", "rc", "voice", "katniss", "factory", "service", "system",
    "common", "core", "middleware", "tvos", "panel", "boot", "power",
    "standby", "storage", "usb", "dlna", "cast", "mediashell", "account",
    "location", "time", "clock", "resolver", "overlay", "theme", "res",
    "keystone", "hal", "native", "lib", "sdk", "manager", "server",
    "tvsettings", "leanback", "unifiedui", "setup", "wizard", "agent",
]

# Lanceurs legers qui remplacent l'accueil Google TV
LANCEURS_LEGERS = {
    "com.zeus.launcher": "Zeus TV",
    "com.spocky.projengmenu": "Projectivy Launcher",
    "me.efesser.flauncher": "FLauncher",
    "ca.dstudio.atvlauncher.free": "ATV Launcher",
    "ca.dstudio.atvlauncher.pro": "ATV Launcher Pro",
}

# Coupe en mode ultra-leger (en plus de GOOGLE_INUTILE)
ULTRA_LEGER = {
    "com.google.android.apps.tv.launcherx": "Accueil Google TV (tres lourd : pubs, affiches)",
    "com.google.android.tvlauncher": "Accueil Android TV",
    "com.google.android.leanbacklauncher": "Accueil Android TV (ancien)",
    "com.google.android.tungsten.setupwraith": "Service qui force le retour de l'accueil Google",
}

# Applis a ne pas restreindre en arriere-plan
NE_PAS_RESTREINDRE = ["launcher", "projengmenu", "keyboard", "ime", "remote",
                      "cast", "vpn", "smarttube", "mediashell"]


# =====================================================================
#  ADB
# =====================================================================

def trouver_adb():
    adb = shutil.which("adb")
    if adb:
        return adb
    for nom in ("adb.exe", "adb"):
        for chemin in (os.path.join(DOSSIER, "platform-tools", nom),
                       os.path.join(DOSSIER, nom)):
            if os.path.isfile(chemin):
                return chemin
    return None


def adb(*args, timeout=120, cible=True):
    cmd = [ADB]
    if cible and SERIE:
        cmd += ["-s", SERIE]
    cmd += list(args)
    try:
        r = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout,
                           encoding="utf-8", errors="replace")
        return (r.stdout + r.stderr).strip()
    except subprocess.TimeoutExpired:
        return "ERREUR: delai depasse"


def shell(cmd, timeout=120):
    return adb("shell", cmd, timeout=timeout)


def oui(question, defaut=False):
    rep = input(question + (" [O/n] " if defaut else " [o/N] ")).strip().lower()
    if not rep:
        return defaut
    return rep in ("o", "oui", "y", "yes")


def pause():
    input("\nAppuie sur Entree pour revenir au menu...")


def titre(t):
    print("\n" + "=" * 50 + f"\n  {t}\n" + "=" * 50)


# =====================================================================
#  CONNEXION
# =====================================================================

def appareils_prets():
    sortie = adb("devices", cible=False)
    return [l.split()[0] for l in sortie.splitlines()[1:]
            if l.strip().endswith("device")]


def connecter():
    global SERIE
    deja = appareils_prets()
    if deja:
        if len(deja) == 1:
            SERIE = deja[0]
            return True
        print("\nPlusieurs appareils connectes :")
        for i, d in enumerate(deja, 1):
            print(f"  {i}. {d}")
        n = input("Lequel ? ").strip()
        if n.isdigit() and 1 <= int(n) <= len(deja):
            SERIE = deja[int(n) - 1]
            return True

    ancienne = ""
    if os.path.isfile(FICHIER_IP):
        with open(FICHIER_IP, encoding="utf-8") as f:
            ancienne = f.read().strip()
    print("\nAdresse IP de la tele : Parametres > Reseau (ou Reseau et Internet)")
    print("> ton Wi-Fi / Ethernet > 'Adresse IP'. Exemple : 192.168.1.25")
    ip = input(f"Adresse IP [{ancienne}] : " if ancienne else "Adresse IP : ").strip() or ancienne
    if not ip:
        return False
    if ":" not in ip:
        ip += ":5555"
    print(f"Connexion a {ip}...")
    print(">>> Regarde la TELE : si 'Autoriser le debogage' apparait, coche")
    print(">>> 'Toujours autoriser' et valide avec la telecommande.")
    print(adb("connect", ip, timeout=30, cible=False))
    for _ in range(25):
        if ip in appareils_prets():
            SERIE = ip
            with open(FICHIER_IP, "w", encoding="utf-8") as f:
                f.write(ip)
            print("[OK] Connecte.")
            return True
        time.sleep(2)
    print("\n[X] Impossible de joindre la tele. Verifie que :")
    print("    - la tele et l'ordinateur sont sur la MEME box / Wi-Fi")
    print("    - le 'Debogage USB' (ou 'Debogage reseau/ADB') est active sur la tele")
    print("    - l'adresse IP est la bonne")
    return False


def toujours_connecte():
    if SERIE in appareils_prets():
        return True
    if SERIE and ":" in SERIE:
        adb("connect", SERIE, timeout=20, cible=False)
        time.sleep(2)
        if SERIE in appareils_prets():
            return True
    print("[X] Tele deconnectee. Relance le programme.")
    return False


# =====================================================================
#  DETECTION
# =====================================================================

def detecter():
    INFO["marque"] = shell("getprop ro.product.manufacturer") or "?"
    INFO["brand"] = shell("getprop ro.product.brand") or ""
    INFO["modele"] = shell("getprop ro.product.model") or "?"
    INFO["android"] = shell("getprop ro.build.version.release") or "?"
    try:
        INFO["sdk"] = int(shell("getprop ro.build.version.sdk"))
    except ValueError:
        INFO["sdk"] = 0
    INFO["serie"] = (shell("getprop ro.serialno") or SERIE or "tele").strip()
    feats = shell("pm list features")
    INFO["tv"] = "android.software.leanback" in feats
    INFO["googletv"] = "com.google.android.apps.tv.launcherx" in shell(
        "pm list packages com.google.android.apps.tv.launcherx")
    ram = 0
    for l in shell("cat /proc/meminfo").splitlines():
        if l.startswith("MemTotal:"):
            ram = int(l.split()[1]) // 1024
    INFO["ram"] = ram

    texte = (INFO["marque"] + " " + INFO["brand"]).lower()
    prefixes = set(PREFIXES_GENERIQUES)
    for cle, pref in PREFIXES_MARQUE.items():
        if cle in texte:
            prefixes.update(pref)
    INFO["prefixes"] = tuple(prefixes)


def afficher_infos():
    titre("TELE DETECTEE")
    print(f"Marque / modele : {INFO['marque']} {INFO['modele']}")
    print(f"Systeme         : Android {INFO['android']}"
          f" ({'Google TV' if INFO['googletv'] else 'Android TV' if INFO['tv'] else 'Android'})")
    if INFO["ram"]:
        libre = 0
        for l in shell("cat /proc/meminfo").splitlines():
            if l.startswith("MemAvailable:"):
                libre = int(l.split()[1]) // 1024
        print(f"RAM             : {libre} Mo libres sur {INFO['ram']} Mo")
        if INFO["ram"] <= 2100:
            print("  -> Peu de RAM : le mode ULTRA-LEGER (U) est fortement conseille.")
    df = shell("df -h /data").splitlines()
    if len(df) >= 2:
        p = df[-1].split()
        if len(p) >= 5:
            print(f"Stockage        : {p[3]} libres sur {p[1]} (utilise : {p[4]})")
            try:
                if int(p[4].rstrip("%")) > 85:
                    print("  [!] Stockage presque plein = grosse cause de lenteur.")
                    print("      Desinstalle les applis/jeux inutiles (vise < 80 %).")
            except ValueError:
                pass
    nb = len([l for l in shell("pm list packages -3").splitlines() if l.strip()])
    print(f"Applis ajoutees : {nb}")
    if not INFO["tv"]:
        print("\n[!] Cet appareil ne semble pas etre une tele Android TV.")
        print("    Le programme marche quand meme, mais reste prudent.")


# =====================================================================
#  JOURNAL (par tele) POUR TOUT ANNULER
# =====================================================================

def chemin_journal():
    os.makedirs(DOSSIER_JOURNAUX, exist_ok=True)
    nom = re.sub(r"[^A-Za-z0-9_-]", "_", f"{INFO.get('modele', 'tele')}_{INFO.get('serie', '')}")
    return os.path.join(DOSSIER_JOURNAUX, nom + ".txt")


def noter(type_, valeur):
    with open(chemin_journal(), "a", encoding="utf-8") as f:
        f.write(f"{type_} {valeur}\n")


def lire_journal():
    if not os.path.isfile(chemin_journal()):
        return []
    with open(chemin_journal(), encoding="utf-8") as f:
        return [l.strip().split(" ", 1) for l in f if " " in l.strip()]


def ecrire_journal(entrees):
    with open(chemin_journal(), "w", encoding="utf-8") as f:
        for t, v in entrees:
            f.write(f"{t} {v}\n")


# =====================================================================
#  ACTIONS
# =====================================================================

def lister(option=""):
    return {l.replace("package:", "").strip()
            for l in shell(f"pm list packages {option}").splitlines()
            if l.startswith("package:")}


def desactiver(paquet):
    r = shell(f"pm disable-user --user 0 {paquet}")
    if "disabled" in r.lower():
        noter("appli", paquet)
        print("   [OK] desactivee")
        return True
    r = shell(f"pm uninstall -k --user 0 {paquet}")
    if "Success" in r:
        noter("appli", paquet)
        print("   [OK] retiree (restaurable)")
        return True
    print(f"   [X] refuse par la tele : {r[:120]}")
    return False


def animations(valeur, noter_=True):
    for cle in ("window_animation_scale", "transition_animation_scale",
                "animator_duration_scale"):
        shell(f"settings put global {cle} {valeur}")
    if noter_ and valeur != "1":
        noter("animations", valeur)
    print(f"[OK] Animations reglees sur {valeur}x.")


def vider_caches():
    print("\nNettoyage des caches de toutes les applis...")
    shell("pm trim-caches 999G", timeout=300)
    print("[OK] Caches vides (comptes et reglages intacts).")


def recompiler():
    print("\nRecompilation des applis (lancement plus rapide, moins de RAM).")
    print("Ca peut prendre 10 a 30 minutes. Laisse la tele allumee.")
    if not oui("Lancer maintenant ?", True):
        return
    debut = time.time()
    s = shell("cmd package bg-dexopt-job", timeout=3600)
    if "Unknown" in s or "rror" in s:
        shell("cmd package compile -m speed-profile -a", timeout=3600)
    print(f"[OK] Termine en {int(time.time() - debut) // 60} min.")


def nettoyer_preinstalle(auto=False):
    actives = lister("-e")

    titre("SERVICES GOOGLE INUTILES")
    g = [p for p in GOOGLE_INUTILE if p in actives]
    if not g:
        print("Rien a couper.")
    elif auto or oui(f"Couper ces {len(g)} services ?\n  - " +
                     "\n  - ".join(GOOGLE_INUTILE[p] for p in g) + "\n", True):
        for p in g:
            print(f"- {GOOGLE_INUTILE[p]}")
            desactiver(p)

    titre("APPLIS PARTENAIRES PREINSTALLEES")
    part = [p for p in PARTENAIRES if p in actives]
    if not part:
        print("Aucune trouvee.")
    else:
        print("Reponds o pour desactiver celles que tu n'utilises JAMAIS.")
        for p in part:
            if oui(f"- {PARTENAIRES[p]} ?"):
                desactiver(p)

    titre(f"APPLIS DU FABRICANT ({INFO['marque']})")
    marque = sorted(p for p in actives
                    if p.startswith(INFO["prefixes"])
                    and not any(m in p.lower() for m in INTERDIT))
    if not marque:
        print("Aucune appli du fabricant sans risque trouvee.")
    elif oui(f"{len(marque)} applis du fabricant trouvees. Les passer en revue ?"):
        print("Ne desactive que ce que tu reconnais (boutique, pubs, meteo, jeux,")
        print("guide, 'smart' trucs...). En cas de souci : option A.")
        for p in marque:
            if oui(f"- {p} ?"):
                desactiver(p)


def choisir_applis():
    applis = sorted(lister("-3") & lister("-e"))
    if not applis:
        print("\nAucune appli trouvee.")
        return
    print("\nApplis installees :")
    for i, p in enumerate(applis, 1):
        print(f"  {i:3}. {p}")
    rep = input("\nNumeros a desactiver (ex : 3 7 12), Entree = annuler : ")
    for n in rep.split():
        if n.isdigit() and 1 <= int(n) <= len(applis):
            print(f"- {applis[int(n) - 1]}")
            desactiver(applis[int(n) - 1])


def alleger_applis():
    """Empeche les applis de tourner en arriere-plan quand on ne s'en sert pas."""
    titre("ALLEGER LES APPLIS (arriere-plan)")
    if INFO["sdk"] < 28:
        print("Android trop ancien pour ce reglage (il faut Android 9+). Ignore.")
        return
    applis = sorted(p for p in lister("-3")
                    if not any(m in p.lower() for m in NE_PAS_RESTREINDRE))
    if not applis:
        print("Aucune appli a alleger.")
        return
    print("Ces applis ne pourront plus tourner en fond quand tu ne les utilises pas.")
    print("Elles marchent normalement quand tu les ouvres (YouTube, Netflix...).\n")
    for i, p in enumerate(applis, 1):
        print(f"  {i:3}. {p}")
    print("\nSi une appli doit continuer en fond (musique, VPN, enregistrement...),")
    rep = input("tape son numero pour l'exclure (ex : 2 5), sinon Entree : ")
    exclues = {applis[int(n) - 1] for n in rep.split()
               if n.isdigit() and 1 <= int(n) <= len(applis)}
    deja = {v for t, v in lire_journal() if t == "arriereplan"}
    for p in applis:
        if p in exclues:
            continue
        shell(f"cmd appops set {p} RUN_ANY_IN_BACKGROUND ignore")
        shell(f"am set-standby-bucket {p} rare")
        if p not in deja:
            noter("arriereplan", p)
    print(f"[OK] {len(applis) - len(exclues)} applis allegees.")


def limiter_memoire():
    """Reduit le nombre d'applis gardees en memoire (moins de saturation RAM)."""
    titre("LIMITER LES APPLIS EN MEMOIRE")
    if INFO["sdk"] < 29:
        print("Android trop ancien pour ce reglage (il faut Android 10+). Ignore.")
        return
    ram = INFO["ram"]
    if ram and ram <= 2100:
        val = 12
    elif ram and ram <= 3200:
        val = 20
    else:
        print("Assez de RAM, pas besoin de limiter.")
        return
    print(f"RAM {ram} Mo -> on garde au maximum {val} applis en memoire (au lieu de 32).")
    shell(f"device_config put activity_manager max_cached_processes {val}")
    if INFO["sdk"] >= 30:
        shell("device_config set_sync_disabled_for_tests persistent")
    noter("memoire", str(val))
    print("[OK] Actif apres redemarrage.")


def ultra_leger():
    titre("MODE ULTRA-LEGER")
    print("Remplace l'accueil Google/Android TV par un lanceur minimaliste et")
    print("coupe tous les services d'accueil. Gain : souvent 300 a 600 Mo de RAM.")
    print("Applis, HDMI, chaines et Chromecast restent. Reversible (option A).\n")

    installes = lister()
    apk_zeus = next((os.path.join(DOSSIER, n) for n in ("Zeus-TV.apk", "Zeus.apk")
                     if os.path.isfile(os.path.join(DOSSIER, n))), "")
    if apk_zeus and oui(
            "Zeus TV trouve. L'installer / le mettre a jour sur la tele ?", True):
        print("Installation de Zeus...")
        r = adb("install", "-r", apk_zeus, timeout=300)
        print("[OK] Zeus installe." if "Success" in r else f"[X] {r[-200:]}")
        installes = lister()

    lanceurs = [p for p in LANCEURS_LEGERS if p in installes]
    if not lanceurs:
        print("[!] Il faut d'abord un lanceur leger sur la tele.")
        print("    Soit Zeus TV : mets Zeus-TV.apk a cote de ce programme (voir GUIDE).")
        print("    Conseille : 'Projectivy Launcher' (gratuit, Play Store de la tele).")
        if oui("Ouvrir sa page Play Store sur la tele maintenant ?", True):
            shell("am start -a android.intent.action.VIEW "
                  "-d market://details?id=com.spocky.projengmenu")
            print("    -> Installe-le avec la telecommande, puis relance l'option U.")
        return

    lanceur = lanceurs[0]
    print(f"[OK] Lanceur leger trouve : {LANCEURS_LEGERS[lanceur]}")
    actives = lister("-e")
    cible = {**ULTRA_LEGER, **GOOGLE_INUTILE}
    a_couper = [p for p in cible if p in actives]
    if not a_couper:
        print("Le mode ultra-leger est deja actif.")
        return
    print("\nVa etre coupe :")
    for p in a_couper:
        print(f"  - {cible[p]}")
    if not oui("\nOn y va ?"):
        return

    if lanceur == "com.zeus.launcher":
        composant = "com.zeus.launcher/.MainActivity"
        shell(f"am start -n {composant}")
    else:
        composant = ""
        shell(f"monkey -p {lanceur} -c android.intent.category.LEANBACK_LAUNCHER 1")
    time.sleep(3)
    for p in a_couper:
        print(f"- {cible[p]}")
        desactiver(p)
    if composant:
        shell(f"cmd package set-home-activity {composant}")
    shell("am kill-all")
    time.sleep(2)
    shell("input keyevent KEYCODE_HOME")
    print("\n[OK] Mode ultra-leger actif.")
    print(f"Si la tele demande quel accueil utiliser : {LANCEURS_LEGERS[lanceur]} > 'Toujours'.")


APPLIS_TEST = {
    "com.netflix.ninja": "Netflix",
    "com.google.android.youtube.tv": "YouTube",
    "com.amazon.amazonvideo.livingroom": "Prime Video",
    "com.disney.disneyplus": "Disney+",
    "com.canal.android.canal": "myCANAL",
}


def test_vitesse():
    """Mesure le temps d'ouverture a froid des applis (avant / apres)."""
    titre("TEST DE VITESSE (ouverture a froid)")
    installes = lister("-e")
    a_tester = [p for p in APPLIS_TEST if p in installes]
    if not a_tester:
        print("Aucune appli de test trouvee (Netflix, YouTube...).")
        return
    print("Chaque appli est fermee puis rouverte. Ne touche pas la telecommande.\n")
    resultats = []
    for p in a_tester:
        r = shell(f"cmd package resolve-activity --brief "
                  f"-c android.intent.category.LEANBACK_LAUNCHER {p}")
        composant = r.splitlines()[-1].strip() if r else ""
        if "/" not in composant:
            continue
        shell(f"am force-stop {p}")
        time.sleep(1)
        sortie = shell(f"am start -W -n {composant}", timeout=300)
        m = re.search(r"TotalTime:\s*(\d+)", sortie) or re.search(r"WaitTime:\s*(\d+)", sortie)
        if m:
            sec = int(m.group(1)) / 1000
            resultats.append(f"{APPLIS_TEST[p]}: {sec:.1f} s")
            print(f"  {APPLIS_TEST[p]:12} : {sec:5.1f} secondes")
        else:
            print(f"  {APPLIS_TEST[p]:12} : mesure impossible")
        time.sleep(4)
        shell("input keyevent KEYCODE_HOME")
        time.sleep(2)
    if resultats:
        noter("vitesse", time.strftime("%Y-%m-%d_%H:%M") + " | " + " | ".join(resultats))
        print("\nRepere : moins de 5 s = bien, 5-15 s = lent, plus de 30 s = probleme")
        print("materiel probable (memoire interne usee, surchauffe) ou stockage plein.")
    anciens = [v for t, v in lire_journal() if t == "vitesse"]
    if len(anciens) > 1:
        print("\nHistorique de cette tele :")
        for v in anciens[-5:]:
            print("  " + v)


def tout_annuler():
    titre("ANNULER LES CHANGEMENTS")
    entrees = lire_journal()
    if not entrees:
        print("Rien a annuler pour cette tele.")
        return
    applis = sorted({v for t, v in entrees if t == "appli"})
    historique = [(t, v) for t, v in entrees if t == "vitesse"]
    print("1. Reactiver des applis precises")
    print("2. TOUT remettre comme avant")
    c = input("Choix : ").strip()
    restants = list(entrees)

    if c == "1":
        for i, p in enumerate(applis, 1):
            print(f"  {i:3}. {p}")
        rep = input("Numeros : ")
        choix = {applis[int(n) - 1] for n in rep.split()
                 if n.isdigit() and 1 <= int(n) <= len(applis)}
        for p in choix:
            shell(f"cmd package install-existing {p}")
            shell(f"pm enable {p}")
            print(f"[OK] {p}")
        restants = [(t, v) for t, v in entrees if not (t == "appli" and v in choix)]

    elif c == "2":
        for p in applis:
            shell(f"cmd package install-existing {p}")
            shell(f"pm enable {p}")
            print(f"[OK] appli {p}")
        for t, v in entrees:
            if t == "arriereplan":
                shell(f"cmd appops set {v} RUN_ANY_IN_BACKGROUND allow")
                shell(f"am set-standby-bucket {v} active")
        if any(t == "memoire" for t, _ in entrees):
            shell("device_config delete activity_manager max_cached_processes")
            if INFO["sdk"] >= 30:
                shell("device_config set_sync_disabled_for_tests none")
        animations("1", noter_=False)
        restants = historique
        print("[OK] Tout est revenu comme avant. Redemarre la tele (option R).")
    ecrire_journal(restants)


def tout_auto():
    titre("OPTIMISATION COMPLETE")
    afficher_infos()
    if oui("\nMesurer la vitesse AVANT optimisation (pour comparer) ?", True):
        test_vitesse()
    animations("0.5")
    vider_caches()
    nettoyer_preinstalle()
    alleger_applis()
    limiter_memoire()
    recompiler()
    if INFO["ram"] and INFO["ram"] <= 2100 and oui(
            "\nTa tele a peu de RAM. Activer aussi le MODE ULTRA-LEGER ?", True):
        ultra_leger()
    if oui("\nRedemarrer la tele maintenant (conseille) ?", True):
        adb("reboot")
        print("[OK] La tele redemarre. Pour la suite, relance le programme.")


# =====================================================================
#  MENU
# =====================================================================

MENU = """
==================================================
      OPTIMISEUR TELE ANDROID - {tele}
==================================================
  1. Infos de la tele
  2. OPTIMISATION COMPLETE (recommande)
  --------------------------------------------------
  3. Accelerer les animations
  4. Vider les caches
  5. Couper les applis/services preinstalles inutiles
  6. Desactiver d'autres applis (choisir)
  7. Alleger les applis (plus de fonctionnement en fond)
  8. Limiter les applis gardees en memoire (RAM)
  9. Recompiler les applis (lancement plus rapide)
  U. MODE ULTRA-LEGER (installe l'accueil Zeus)
  V. TEST DE VITESSE (Netflix, YouTube... avant/apres)
  --------------------------------------------------
  A. ANNULER / tout remettre comme avant
  R. Redemarrer la tele
  T. Changer de tele
  Q. Quitter
"""


def main():
    global ADB, SERIE
    ADB = trouver_adb()
    if not ADB:
        print("ADB introuvable. Telecharge 'SDK Platform-Tools' :")
        print("  https://developer.android.com/tools/releases/platform-tools")
        print("Dezippe-le et mets le dossier 'platform-tools' a cote de ce programme.")
        input("\nEntree pour quitter...")
        sys.exit(1)
    if not connecter():
        input("\nEntree pour quitter...")
        sys.exit(1)
    detecter()
    afficher_infos()

    actions = {
        "1": afficher_infos, "2": tout_auto, "3": lambda: animations("0.5"),
        "4": vider_caches, "5": nettoyer_preinstalle, "6": choisir_applis,
        "7": alleger_applis, "8": limiter_memoire, "9": recompiler,
        "u": ultra_leger, "a": tout_annuler, "v": test_vitesse,
        "r": lambda: (adb("reboot"), print("[OK] Redemarrage...")),
    }
    while True:
        print(MENU.format(tele=f"{INFO['marque']} {INFO['modele']}"))
        c = input("Ton choix : ").strip().lower()
        if c == "q":
            break
        if c == "t":
            if SERIE and ":" in SERIE:
                adb("disconnect", SERIE, cible=False)
            SERIE = None
            if connecter():
                detecter()
                afficher_infos()
            continue
        if c in actions:
            if not toujours_connecte():
                pause()
                continue
            actions[c]()
            pause()


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("\nAu revoir.")
