@echo off
title ErmVille 3D: Lukewarm Mine and Build Simulator
setlocal
cd /d "%~dp0"
set "JAVACMD=java"
if exist "%JAVA_HOME%\bin\java.exe" set "JAVACMD=%JAVA_HOME%\bin\java.exe"
if exist "lib\jdk\bin\java.exe" set "JAVACMD=%CD%\lib\jdk\bin\java.exe"
if exist "runtime\bin\java.exe" set "JAVACMD=%CD%\runtime\bin\java.exe"
"%JAVACMD%" -version >nul 2>&1
if errorlevel 1 goto problem
if exist ErmVille.jar (
  "%JAVACMD%" -Djava.awt.headless=true -jar ErmVille.jar %*
) else (
  "%JAVACMD%" -Djava.awt.headless=true Setup.java %*
)
if not errorlevel 1 exit /b 0
:problem
echo ErmVille 3D: Lukewarm Mine and Build Simulator needs 64-bit Java 21 or newer and OpenGL 3.3. For source builds install a JDK from https://adoptium.net/
pause
exit /b 1
