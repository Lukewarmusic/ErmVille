@echo off
setlocal
cd /d "%~dp0"
set "JAVACMD=java"
if exist "%JAVA_HOME%\bin\java.exe" set "JAVACMD=%JAVA_HOME%\bin\java.exe"
if exist "lib\jdk\bin\java.exe" set "JAVACMD=%CD%\lib\jdk\bin\java.exe"
"%JAVACMD%" -Djava.awt.headless=true Setup.java --pc-check
if errorlevel 1 (
  echo Check your graphics driver, internet connection and 64-bit JDK 21 or newer.
  pause
  exit /b 1
)
echo Report saved to build\pc-check.txt
pause
