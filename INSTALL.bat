@echo off
setlocal enabledelayedexpansion
title Superwars v3 -- Install & Build
cls

echo.
echo  +=======================================================+
echo  ^|   SUPERWARS V3  --  Install ^& Build                  ^|
echo  +=======================================================+
echo.

set SCRIPT_DIR=%~dp0
cd /d "%SCRIPT_DIR%"

:: ── Java 25 finden ────────────────────────────────────────────────────────
echo  [1/4] Suche Java 25...
set JAVA25=
for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-25*") do if "!JAVA25!"=="" set JAVA25=%%D
for /d %%D in ("C:\Program Files\Java\jdk-25*") do if "!JAVA25!"=="" set JAVA25=%%D
for /d %%D in ("C:\Program Files\Microsoft\jdk-25*") do if "!JAVA25!"=="" set JAVA25=%%D

if "!JAVA25!"=="" (
    echo  FEHLER: Java 25 nicht gefunden!
    echo  Installiere von: https://adoptium.net
    pause & exit /b 1
)
set JAVA_HOME=!JAVA25!
set PATH=!JAVA25!\bin;%PATH%
echo  Java 25: !JAVA25!

:: ── Client-Dateien aus main-Sourceset loeschen (WICHTIG fuer splitEnvironmentSourceSets) ──
if exist "%SCRIPT_DIR%src\main\java\net\samplecraft\superwars\client\" (
    rmdir /s /q "%SCRIPT_DIR%src\main\java\net\samplecraft\superwars\client\"
    echo  OK - Alte Client-Dateien aus main entfernt.
)

:: ── Loom-Cache loeschen (loest ResourceLocation-Fehler) ──────────────────
echo.
echo  [2/4] Loesche Gradle-Caches (wichtig fuer sauberen Build)...
if exist "%USERPROFILE%\.gradle\caches\fabric-loom" (
    rmdir /s /q "%USERPROFILE%\.gradle\caches\fabric-loom"
    echo  OK - Loom-Cache geloescht.
)
if exist "%SCRIPT_DIR%build\" (
    rmdir /s /q "%SCRIPT_DIR%build\"
    echo  OK - Build-Verzeichnis geloescht.
)
if exist "%SCRIPT_DIR%.gradle\" (
    rmdir /s /q "%SCRIPT_DIR%.gradle\"
    echo  OK - Lokaler Gradle-Cache geloescht.
)

:: ── Gradle-Daemon stoppen ─────────────────────────────────────────────────
echo.
echo  [3/4] Stoppe Gradle-Daemons...
set JAVA_HOME=!JAVA25!
set PATH=!JAVA25!\bin;%PATH%
call "%SCRIPT_DIR%gradlew.bat" --stop 2>nul
echo  OK.

:: ── Build ─────────────────────────────────────────────────────────────────
echo.
echo  [4/4] Build starten (erster Run laedt ~600MB - bitte warten)...
echo.
echo  -------------------------------------------------------

set JAVA_HOME=!JAVA25!
set PATH=!JAVA25!\bin;%PATH%
call "%SCRIPT_DIR%gradlew.bat" clean build --console=plain
set BUILD_RESULT=%errorlevel%

echo.
echo  -------------------------------------------------------

if %BUILD_RESULT% EQU 0 (
    echo.
    echo  +=======================================================+
    echo  ^|    BUILD ERFOLGREICH! ^:^)                             ^|
    echo  +=======================================================+
    echo.
    for /r "%SCRIPT_DIR%build\libs" %%F in (superwars-*.jar) do (
        echo %%F | findstr /i "sources" >nul
        if errorlevel 1 echo   JAR: %%~nxF
    )
    echo.
    echo  Kopiere die JAR in deinen .minecraft\mods\ Ordner!
    pause
    explorer "%SCRIPT_DIR%build\libs"
) else (
    echo.
    echo  +=======================================================+
    echo  ^|    BUILD FEHLGESCHLAGEN                               ^|
    echo  +=======================================================+
    echo.
    echo  Schick mir die vollstaendige Fehlermeldung!
    pause
    exit /b 1
)
endlocal
