@echo off
setlocal
cd /d "%~dp0"
call "Play ErmVille.bat" --pc-check
if errorlevel 1 exit /b 1
echo Report saved to build\pc-check.txt
start "" notepad.exe "build\pc-check.txt"
