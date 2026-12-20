@echo off
chcp 65001 >nul
cd /d "%~dp0"
python optimiseur_tele_android.py
if errorlevel 9009 (
  echo Python n'est pas installe. Installe-le depuis https://www.python.org/downloads/
  echo Coche bien "Add Python to PATH" pendant l'installation.
  pause
)
