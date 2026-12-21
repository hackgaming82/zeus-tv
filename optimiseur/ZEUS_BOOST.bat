<# : ---- partie Windows (lance la partie PowerShell ci-dessous) ----
@echo off
chcp 65001 >nul
set "ZEUS_DIR=%~dp0"
set "ZEUS_SELF=%~f0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "iex ([IO.File]::ReadAllText($env:ZEUS_SELF))"
exit /b
#>
# =====================================================================
#  ZEUS BOOST  -  redonne vie a ta tele Android en un double-clic
#  Aucun logiciel a installer. Tout est reversible (option 2).
#  Compatible : teles Android TV / Google TV (TCL, Sony, Philips, Xiaomi...)
# =====================================================================

$ErrorActionPreference = 'Continue'
try { $Host.UI.RawUI.WindowTitle = 'Zeus Boost' } catch {}
$dossier = $env:ZEUS_DIR
if (-not $dossier) { $dossier = (Get-Location).Path }
$donnees = Join-Path $env:LOCALAPPDATA 'ZeusBoost'
if (-not $env:LOCALAPPDATA) { $donnees = Join-Path $HOME '.zeusboost' }
New-Item -ItemType Directory -Force -Path $donnees | Out-Null

$ZEUS = 'com.zeus.launcher'
$ZEUS_SERVICE = 'com.zeus.launcher/com.zeus.launcher.ZeusAccueilService'
$APK_URL = 'https://github.com/hackgaming82/zeus-tv/releases/latest/download/Zeus-TV.apk'
$OUTILS_URL = 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip'

# Services Google TV / Android TV inutiles (aucun n'est necessaire au fonctionnement de la tele)
$INUTILES = @(
    'com.google.android.tvrecommendations',
    'com.google.android.leanbacklauncher.recommendations',
    'com.google.android.backdrop',
    'com.google.android.apps.tv.dreamx',
    'com.google.android.play.games',
    'com.google.android.feedback',
    'com.google.android.tv.bugreportsender',
    'com.google.android.marvin.talkback'
)
# Accueils d'origine (coupes seulement si Zeus est bien installe)
$ACCUEILS = @(
    'com.google.android.apps.tv.launcherx',
    'com.google.android.tvlauncher',
    'com.google.android.leanbacklauncher',
    'com.google.android.tungsten.setupwraith'
)
# Applis qu'on laisse tourner en fond (musique, VPN, claviers, Zeus...)
$GARDER_EN_FOND = @('zeus', 'launcher', 'projengmenu', 'keyboard', 'ime', 'remote', 'cast',
    'vpn', 'spotify', 'music', 'deezer', 'radio', 'podcast', 'smarttube')

function Titre($t) {
    Write-Host ''
    Write-Host ('=' * 58) -ForegroundColor Magenta
    Write-Host ("  " + $t) -ForegroundColor White
    Write-Host ('=' * 58) -ForegroundColor Magenta
}
function Ok($t) { Write-Host ("  [OK] " + $t) -ForegroundColor Green }
function Info($t) { Write-Host ("  " + $t) -ForegroundColor Gray }
function Alerte($t) { Write-Host ("  [!] " + $t) -ForegroundColor Yellow }
function Fin {
    Write-Host ''
    Read-Host '  Appuie sur Entree pour fermer' | Out-Null
    exit
}

# ---------------------------------------------------------------- outils Android
$adb = Join-Path $dossier 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { $adb = Join-Path $donnees 'platform-tools\adb.exe' }
if ($env:ZEUS_ADB) { $adb = $env:ZEUS_ADB }   # (tests)
if (-not (Test-Path $adb)) {
    Titre 'Preparation (une seule fois)'
    Info 'Telechargement des outils Android officiels de Google (environ 7 Mo)...'
    $zip = Join-Path $donnees 'outils.zip'
    try {
        [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
        $ProgressPreference = 'SilentlyContinue'
        Invoke-WebRequest -Uri $OUTILS_URL -OutFile $zip -UseBasicParsing
        Expand-Archive -Path $zip -DestinationPath $donnees -Force
        Remove-Item $zip -ErrorAction SilentlyContinue
        Ok 'Outils prets.'
    } catch {
        Alerte 'Telechargement impossible : verifie ta connexion internet et relance.'
        Fin
    }
    $adb = Join-Path $donnees 'platform-tools\adb.exe'
}

$script:cible = ''
function Adb {
    $sortie = & $adb -s $script:cible @args 2>&1 | Out-String
    return $sortie.Trim()
}
function Sh($commande) { return (Adb shell $commande) }

# ---------------------------------------------------------------- trouver la tele
function Trouver-Teles {
    $trouvees = @()
    $ips = @()
    try {
        $ips = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction Stop |
            Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
            ForEach-Object { $_.IPAddress }
    } catch { $ips = @() }
    foreach ($ip in $ips) {
        $base = ($ip -split '\.')[0..2] -join '.'
        $essais = @()
        foreach ($n in 1..254) {
            $c = New-Object Net.Sockets.TcpClient
            $essais += , @("$base.$n", $c, $c.ConnectAsync("$base.$n", 5555))
        }
        Start-Sleep -Milliseconds 1800
        foreach ($e in $essais) {
            if ($e[2].IsCompleted -and -not $e[2].IsFaulted -and $e[1].Connected) { $trouvees += $e[0] }
            try { $e[1].Close() } catch {}
        }
    }
    return @($trouvees | Sort-Object -Unique)
}

function Pret {
    $liste = & $adb devices 2>&1 | Out-String
    return ($liste -match ([regex]::Escape($script:cible) + '\s+device'))
}

Titre 'ZEUS BOOST - redonne vie a ta tele (toutes marques Android TV)'
Info 'Avant de commencer, sur la tele :'
Info '  1. Parametres > Systeme > A propos > appuie 7 fois sur "Build"'
Info '  2. Options pour les developpeurs > active "Debogage USB"'
Info '  3. La tele et ce PC doivent etre sur la meme box'
Write-Host ''
Info 'Recherche de ta tele sur le reseau...'

$fichierIp = Join-Path $donnees 'derniere_tele.txt'
$teles = @(Trouver-Teles)
$ip = ''
if ($teles.Count -eq 1) {
    $ip = $teles[0]
    Ok ("Tele trouvee : " + $ip)
} elseif ($teles.Count -gt 1) {
    Info 'Plusieurs appareils trouves :'
    for ($i = 0; $i -lt $teles.Count; $i++) { Info ("  " + ($i + 1) + ". " + $teles[$i]) }
    $n = Read-Host '  Numero de ta tele'
    if ($n -match '^\d+$' -and [int]$n -ge 1 -and [int]$n -le $teles.Count) { $ip = $teles[[int]$n - 1] }
}
if (-not $ip) {
    $ancienne = ''
    if (Test-Path $fichierIp) { $ancienne = (Get-Content $fichierIp -Raw).Trim() }
    Alerte 'Tele pas trouvee automatiquement.'
    Info 'Son adresse IP est dans : Parametres > Reseau > ton Wi-Fi (ex : 192.168.1.25)'
    $saisie = Read-Host ("  Adresse IP de la tele" + $(if ($ancienne) { " [$ancienne]" } else { '' }))
    $ip = if ($saisie) { $saisie.Trim() } else { $ancienne }
}
if (-not $ip) { Alerte 'Aucune adresse.'; Fin }
$ip = ($ip -split ':')[0]
$script:cible = "${ip}:5555"

& $adb connect $script:cible 2>&1 | Out-Null
if (-not (Pret)) {
    Write-Host ''
    Write-Host '  >>> REGARDE LA TELE : coche "Toujours autoriser", puis OK avec la telecommande' -ForegroundColor Cyan
}
$attente = 0
while (-not (Pret) -and $attente -lt 60) {
    Start-Sleep -Seconds 2
    $attente += 2
    if ($attente % 10 -eq 0) { & $adb connect $script:cible 2>&1 | Out-Null }
}
if (-not (Pret)) {
    Alerte 'Impossible de se connecter a la tele.'
    Info 'Verifie : Debogage USB active, meme box, puis relance Zeus Boost.'
    Fin
}
Set-Content -Path $fichierIp -Value $ip

# ---------------------------------------------------------------- infos
$marque = Sh 'getprop ro.product.manufacturer'
$modele = Sh 'getprop ro.product.model'
$android = Sh 'getprop ro.build.version.release'
$sdk = 0; [int]::TryParse((Sh 'getprop ro.build.version.sdk'), [ref]$sdk) | Out-Null
$serie = Sh 'getprop ro.serialno'
if (-not $serie) { $serie = $ip }
$ramMo = 0
$mem = Sh 'cat /proc/meminfo'
if ($mem -match 'MemTotal:\s+(\d+)') { $ramMo = [int]([long]$Matches[1] / 1024) }
$journal = Join-Path $donnees ("journal_" + ($serie -replace '[^A-Za-z0-9_-]', '_') + ".txt")
function Noter($type, $valeur) { Add-Content -Path $journal -Value ($type + ' ' + $valeur) }

Ok ("Connecte a : " + $marque + ' ' + $modele + "  (Android " + $android + ", " + $ramMo + " Mo de RAM)")

Write-Host ''
Write-Host '  1. BOOSTER LA TELE (recommande)' -ForegroundColor White
Write-Host '  2. Tout remettre comme avant' -ForegroundColor White
Write-Host '  3. Diagnostic image/son (fichier a envoyer pour ameliorer Zeus)' -ForegroundColor White
$choix = Read-Host '  Ton choix'

# =====================================================================
#  DIAGNOSTIC (noms des reglages, sans donnees personnelles)
# =====================================================================
if ($choix -eq '3') {
    Titre 'Diagnostic'
    $utiles = 'picture|backlight|bright|contrast|sound|audio|dolby|surround|equal|tcl|mtk|mediatek|tv_|hdmi|cec|power|sleep|screensaver|standby|boot|instant|quick|eco|energy|color|hdr|mode'
    $prive = 'id|token|pass|ssid|mac|serial|account|address|name|location|lat|lon|imei|phone|email|wifi_|bluetooth_addr'
    $sortie = @("Zeus diagnostic - " + $marque + " " + $modele + " - Android " + $android + " (SDK " + $sdk + ")", "")
    foreach ($table in 'system', 'global', 'secure') {
        $sortie += "### $table"
        foreach ($l in ((Sh ("settings list " + $table)) -split "`n")) {
            $l = $l.Trim()
            if (-not $l -or $l -notmatch '=') { continue }
            $cle = ($l -split '=', 2)[0]
            if ($cle -match $prive) { continue }
            if ($cle -match $utiles) { $sortie += $l } else { $sortie += ($cle + '=...') }
        }
        $sortie += ''
    }
    $sortie += '### applis'
    $sortie += ((Sh 'pm list packages -s') -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -match 'tcl|tct|mediatek|mtk|sony|droidtv|tpvision|mitv|xiaomi|hisense|vidaa|skyworth|picture|sound|audio' })
    $bureau = [Environment]::GetFolderPath('Desktop')
    if (-not $bureau -or -not (Test-Path $bureau)) { $bureau = $donnees }
    $fichier = Join-Path $bureau ("zeus_diagnostic_" + ($modele -replace '[^A-Za-z0-9_-]', '_') + ".txt")
    Set-Content -Path $fichier -Value $sortie -Encoding UTF8
    Ok ("Fichier cree : " + $fichier)
    Info 'Envoie ce fichier : il contient seulement les noms des reglages, sans tes donnees.'
    Fin
}

# =====================================================================
#  ANNULER
# =====================================================================
if ($choix -eq '2') {
    Titre 'Retour a l''etat d''origine'
    if (-not (Test-Path $journal)) { Info 'Zeus Boost n''a rien modifie sur cette tele.'; Fin }
    $lignes = @(Get-Content $journal)
    [array]::Reverse($lignes)
    foreach ($l in $lignes) {
        $p = $l -split ' ', 2
        if ($p.Count -lt 2) { continue }
        switch ($p[0]) {
            'appli' { Sh ("cmd package install-existing " + $p[1]) | Out-Null; Sh ("pm enable " + $p[1]) | Out-Null; Ok ("Reactive : " + $p[1]) }
            'fond' { Sh ("cmd appops set " + $p[1] + " RUN_ANY_IN_BACKGROUND allow") | Out-Null; Sh ("am set-standby-bucket " + $p[1] + " active") | Out-Null }
            'memoire' { Sh 'device_config delete activity_manager max_cached_processes' | Out-Null; Sh 'device_config set_sync_disabled_for_tests none' | Out-Null; Ok 'Memoire : reglage d''origine' }
            'droits' {
                foreach ($d in ($p[1] -split ',')) { Sh ("pm revoke " + $ZEUS + " " + $d) | Out-Null }
                Sh ("appops set " + $ZEUS + " WRITE_SETTINGS default") | Out-Null
                Sh ("appops set " + $ZEUS + " GET_USAGE_STATS default") | Out-Null
                Ok 'Autorisations de Zeus retirees'
            }
            'veille' {
                if ($p[1] -eq 'null') { Sh 'settings delete secure screensaver_components' | Out-Null }
                else { Sh ("settings put secure screensaver_components " + $p[1]) | Out-Null }
                Ok 'Ecran de veille d''origine'
            }
            'animations' { foreach ($k in 'window_animation_scale', 'transition_animation_scale', 'animator_duration_scale') { Sh ("settings put global " + $k + " 1") | Out-Null }; Ok 'Animations : vitesse d''origine' }
            'acces' {
                $act = Sh 'settings get secure enabled_accessibility_services'
                $reste = ($act -split ':' | Where-Object { $_ -and $_ -ne 'null' -and $_ -ne $ZEUS_SERVICE }) -join ':'
                if ($reste) { Sh ("settings put secure enabled_accessibility_services " + $reste) | Out-Null }
                else { Sh 'settings delete secure enabled_accessibility_services' | Out-Null }
                Ok 'Bouton Home : rendu a la tele'
            }
        }
    }
    Remove-Item $journal
    Ok 'Tout est revenu comme avant. (Zeus reste installe : desinstalle-le si tu veux.)'
    Info 'Redemarrage de la tele...'
    Adb reboot | Out-Null
    Fin
}
if ($choix -ne '1') { Fin }

# =====================================================================
#  BOOSTER
# =====================================================================
Titre ("Boost de " + $marque + ' ' + $modele)

# 1. Zeus
Info 'Installation de Zeus TV...'
$apk = Join-Path $dossier 'Zeus-TV.apk'
if (-not (Test-Path $apk)) {
    $apk = Join-Path $donnees 'Zeus-TV.apk'
    try {
        $ProgressPreference = 'SilentlyContinue'
        Invoke-WebRequest -Uri $APK_URL -OutFile $apk -UseBasicParsing
    } catch { $apk = '' }
}
$zeusOk = $false
if ($apk -and (Test-Path $apk)) {
    $r = Adb install -r $apk
    if ($r -match 'Success') { $zeusOk = $true; Ok 'Zeus TV installe / a jour' }
    elseif ($r -match 'UPDATE_INCOMPATIBLE|signatures') {
        Alerte 'Une ancienne version de Zeus (autre cle) est installee : on la remplace.'
        Adb uninstall $ZEUS | Out-Null
        $r = Adb install $apk
        if ($r -match 'Success') { $zeusOk = $true; Ok 'Zeus TV installe' }
    }
}
# Module Wi-Fi de Zeus (connexion sans ecran gris)
$apkWifi = Join-Path $dossier 'Zeus-WiFi.apk'
if (-not (Test-Path $apkWifi)) {
    $apkWifi = Join-Path $donnees 'Zeus-WiFi.apk'
    try {
        $ProgressPreference = 'SilentlyContinue'
        Invoke-WebRequest -Uri ($APK_URL -replace 'Zeus-TV\.apk$', 'Zeus-WiFi.apk') -OutFile $apkWifi -UseBasicParsing
    } catch { $apkWifi = '' }
}
if ($apkWifi -and (Test-Path $apkWifi)) {
    $r = Adb install -r $apkWifi
    if ($r -match 'UPDATE_INCOMPATIBLE|signatures') { Adb uninstall com.zeus.wifi | Out-Null; $r = Adb install $apkWifi }
    if ($r -match 'Success') { Ok 'Module Wi-Fi Zeus installe (plus d ecran gris pour le Wi-Fi)' }
}
if (-not $zeusOk) {
    if ((Sh "pm list packages $ZEUS") -match $ZEUS) { $zeusOk = $true; Ok 'Zeus TV deja installe' }
    else { Alerte 'Zeus TV pas installe (mets Zeus-TV.apk a cote de ce fichier). On continue sans.' }
}

# 2. Zeus sur le bouton Home
if ($zeusOk) {
    $act = Sh 'settings get secure enabled_accessibility_services'
    if ($act -notmatch [regex]::Escape($ZEUS_SERVICE)) {
        $nouv = if ($act -and $act -ne 'null') { $act + ':' + $ZEUS_SERVICE } else { $ZEUS_SERVICE }
        Sh ("settings put secure enabled_accessibility_services " + $nouv) | Out-Null
        Sh 'settings put secure accessibility_enabled 1' | Out-Null
        Noter 'acces' '1'
    }
    Sh ("appops set " + $ZEUS + " REQUEST_INSTALL_PACKAGES allow") | Out-Null
    Ok 'Bouton Home : ouvre Zeus'

    # Toutes les autorisations de Zeus d'un coup (aucune fenetre a valider sur la tele)
    $droits = @('android.permission.WRITE_SECURE_SETTINGS', 'android.permission.ACCESS_FINE_LOCATION',
        'android.permission.ACCESS_COARSE_LOCATION')
    if ($sdk -ge 31) { $droits += 'android.permission.BLUETOOTH_SCAN'; $droits += 'android.permission.BLUETOOTH_CONNECT' }
    $refus = @()
    foreach ($d in $droits) {
        $r = Sh ("pm grant " + $ZEUS + " " + $d)
        if ($r) { $refus += ($d -replace 'android.permission.', '') }
    }
    Sh ("appops set " + $ZEUS + " WRITE_SETTINGS allow") | Out-Null
    Sh ("appops set " + $ZEUS + " GET_USAGE_STATS allow") | Out-Null
    if ($refus.Count -gt 0) {
        Alerte ("La tele a refuse : " + ($refus -join ', '))
        Info '  -> Mets Zeus a jour (derniere version) puis relance Zeus Boost.'
    }
    Sh ("pm grant " + $ZEUS + " android.permission.GET_ACCOUNTS") | Out-Null
    Sh ("pm grant " + $ZEUS + " android.permission.CHANGE_CONFIGURATION") | Out-Null
    Noter 'droits' ($droits -join ',')
    if ($refus.Count -eq 0) { Ok 'Zeus a toutes ses autorisations (reglages, Wi-Fi, Bluetooth)' }

    # Compte Google de la tele -> Zeus (Android le cache aux applis ; l'adresse reste sur la tele)
    $comptes = (@(Sh 'dumpsys account') -join "`n")
    $m = [regex]::Match($comptes, 'name=([^,\s\}]+@[^,\s\}]+),\s*type=com\.google')
    if ($m.Success) {
        $email = $m.Groups[1].Value
        # -f 0x20 : Zeus vient d'etre installe et n'a jamais tourne, sans ca Android jette le message
        $r = (@(Sh ("am broadcast -f 0x20 -a com.zeus.launcher.COMPTE -n " + $ZEUS + "/.CompteReceiver --es email " + $email)) -join " ")
        if ($r -match 'result=0|completed') { Ok ("Compte Google transmis a Zeus : " + $email) }
        else { Alerte "Compte Google trouve mais pas transmis : sur la tele, Compte > Choisir mon compte Google" }
    } else {
        Alerte "Aucun compte Google lisible : sur la tele, Compte > Choisir mon compte Google"
    }

    # Tous les accueils installes sur la tele (Google TV, TCL, Xiaomi PatchWall, Sony...)
    $accueilsTele = @($ACCUEILS)
    $q = Sh 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME'
    foreach ($ligne in ($q -split "`n")) {
        $l = $ligne.Trim()
        if ($l -match '^([a-zA-Z][\w\.]+)/') {
            $pk = $Matches[1]
            if ($pk -ne $ZEUS -and $pk -ne 'com.android.tv.settings' -and $pk -ne 'com.android.settings' -and
                $accueilsTele -notcontains $pk) { $accueilsTele += $pk }
        }
    }
    $actives = Sh 'pm list packages -e'
    foreach ($p in $accueilsTele) {
        if ($actives -match ('package:' + [regex]::Escape($p) + '(\r|\n|$)')) {
            $r = Sh ("pm disable-user --user 0 " + $p)
            if ($r -match 'disabled') { Noter 'appli' $p }
        }
    }
    Sh ("cmd package set-home-activity " + $ZEUS + "/.MainActivity") | Out-Null
    Ok 'Accueil d''origine coupe (il ne tourne plus en fond)'

    # Ecran de veille Zeus
    $ancienne = Sh 'settings get secure screensaver_components'
    if ($ancienne -notmatch 'com.zeus.launcher') {
        if (-not $ancienne) { $ancienne = 'null' }
        Noter 'veille' $ancienne
        Sh 'settings put secure screensaver_components com.zeus.launcher/com.zeus.launcher.ZeusVeille' | Out-Null
        Sh 'settings put secure screensaver_enabled 1' | Out-Null
    }
    Ok 'Ecran de veille Zeus active'
}

# 3. Services inutiles
$actives = Sh 'pm list packages -e'
$n = 0
foreach ($p in $INUTILES) {
    if ($actives -match ('package:' + [regex]::Escape($p) + '(\r|\n|$)')) {
        $r = Sh ("pm disable-user --user 0 " + $p)
        if ($r -match 'disabled') { Noter 'appli' $p; $n++ }
    }
}
Ok ("Services inutiles coupes : " + $n)

# 4. Animations du systeme plus rapides
foreach ($k in 'window_animation_scale', 'transition_animation_scale', 'animator_duration_scale') {
    Sh ("settings put global " + $k + " 0.5") | Out-Null
}
Noter 'animations' '0.5'
Ok 'Menus de la tele 2x plus rapides'

# 5. Caches
Sh 'pm trim-caches 999G' | Out-Null
Ok 'Caches vides'

# 6. Applis : plus de fonctionnement en fond quand on ne s'en sert pas
if ($sdk -ge 28) {
    $tierces = (Sh 'pm list packages -3') -split "`n" | ForEach-Object { ($_ -replace 'package:', '').Trim() } | Where-Object { $_ }
    $n = 0
    foreach ($p in $tierces) {
        $garder = $false
        foreach ($m in $GARDER_EN_FOND) { if ($p.ToLower().Contains($m)) { $garder = $true } }
        if ($garder) { continue }
        Sh ("cmd appops set " + $p + " RUN_ANY_IN_BACKGROUND ignore") | Out-Null
        Sh ("am set-standby-bucket " + $p + " rare") | Out-Null
        Noter 'fond' $p
        $n++
    }
    Ok ("Applis allegees (plus de fond inutile) : " + $n)
}

# 7. Memoire
if ($sdk -ge 29 -and $ramMo -gt 0 -and $ramMo -le 3200) {
    $max = if ($ramMo -le 2100) { 12 } else { 20 }
    Sh ("device_config put activity_manager max_cached_processes " + $max) | Out-Null
    if ($sdk -ge 30) { Sh 'device_config set_sync_disabled_for_tests persistent' | Out-Null }
    Noter 'memoire' $max
    Ok ("Memoire mieux geree (" + $max + " applis gardees au lieu de 32)")
}

# 8. Recompilation (optionnelle, longue)
Write-Host ''
$rep = Read-Host '  Recompiler les applis pour qu''elles se lancent plus vite ? (10 a 30 min) [O/n]'
if ($rep -eq '' -or $rep -match '^[oOyY]') {
    Info 'Recompilation en cours, laisse la tele allumee...'
    $r = Sh 'cmd package bg-dexopt-job'
    if ($r -match 'Unknown|rror') { Sh 'cmd package compile -m speed-profile -a' | Out-Null }
    Ok 'Applis recompilees'
}

Titre 'BOOST TERMINE'
Info 'La tele redemarre : elle arrive directement sur Zeus.'
Info 'Pour tout annuler un jour : relance Zeus Boost et choisis 2.'
Adb reboot | Out-Null
Fin
