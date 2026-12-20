@echo off
chcp 65001 >nul
cd /d "%~dp0"
title Optimiseur Tele Android - Zeus TV

where py >nul 2>nul
if %errorlevel%==0 (
  py optimiseur_tele_android.py
  goto fin
)
where python >nul 2>nul
if %errorlevel%==0 (
  python optimiseur_tele_android.py
  goto fin
)
echo Python est introuvable. Installe-le depuis https://www.python.org/downloads/
echo et coche bien "Add Python to PATH" pendant l'installation.

:fin
pause
