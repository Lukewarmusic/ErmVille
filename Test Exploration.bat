@echo off
title ErmVille 3D: Lukewarm Mine and Build Simulator
setlocal
cd /d "%~dp0"
call "Play ErmVille.bat" --pc-check --travel
if errorlevel 1 exit /b 1
echo Report saved to build\exploration.txt
start "" notepad.exe "build\exploration.txt"
