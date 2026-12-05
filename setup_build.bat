@echo off
:: ==========================================================================
::   SUPERWARS V3  --  Build Script for Windows
::   Minecraft 26.3  |  Fabric Loader 0.20.1  |  Java 25
:: ==========================================================================
setlocal enabledelayedexpansion
title Superwars v3 -- Build
cls

echo.
echo  +=======================================================+
echo  ^|                                                       ^|
echo  ^|    SUPERWARS V3  --  Fabric Mod Builder               ^|
echo  ^|                                                       ^|
echo  ^|    Minecraft 26.3  ^|  Fabric Loader 0.20.1  ^|  Java 25    ^|
echo  ^|                                                       ^|
echo  +=======================================================+
echo.

:: ── Step 1: Locate Java 25 ───────────────────────────────────────────────
echo  [1/4]  Locating Java 25...
echo.

:: Check if JAVA_HOME is already set to Java 25
set JAVA25_HOME=
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" (
        "%JAVA_HOME%\bin\java.exe" -version > "%TEMP%\swjver.txt" 2>&1
        for /f "usebackq tokens=3 delims= " %%V in ("%TEMP%\swjver.txt") do (
            if "!JAVA25_HOME!"=="" (
                set VER=%%V
                set VER=!VER:"=!
                for /f "tokens=1 delims=." %%M in ("!VER!") do set MAJ=%%M
                if "!MAJ!"=="25" set JAVA25_HOME=%JAVA_HOME%
                if "!MAJ!"=="26" set JAVA25_HOME=%JAVA_HOME%
                if "!MAJ!"=="27" set JAVA25_HOME=%JAVA_HOME%
            )
        )
        del /f /q "%TEMP%\swjver.txt" 2>nul
    )
)

:: If JAVA_HOME doesn't point to Java 25, search common install locations
if "!JAVA25_HOME!"=="" (
    echo  JAVA_HOME is not pointing to Java 25. Searching...
    echo.

    for %%D in (
        "C:\Program Files\Eclipse Adoptium\jdk-25.0.1+9"
        "C:\Program Files\Eclipse Adoptium\jdk-25.0.0+35"
        "C:\Program Files\Eclipse Adoptium\jdk-25"
        "C:\Program Files\Microsoft\jdk-25.0.0+9"
        "C:\Program Files\Microsoft\jdk-25"
        "C:\Program Files\Java\jdk-25"
        "C:\Program Files\Java\jdk25"
        "C:\Program Files\OpenJDK\jdk-25"
        "C:\Program Files\BellSoft\LibericaJDK-25-Full"
        "C:\Program Files\Azul Systems\Zulu-25"
    ) do (
        if "!JAVA25_HOME!"=="" (
            if exist "%%~D\bin\java.exe" (
                set JAVA25_HOME=%%~D
            )
        )
    )
)

:: Last resort: scan all subdirectories of common Java install roots for version 25
if "!JAVA25_HOME!"=="" (
    for %%R in (
        "C:\Program Files\Eclipse Adoptium"
        "C:\Program Files\Microsoft"
        "C:\Program Files\Java"
        "C:\Program Files\OpenJDK"
    ) do (
        if exist "%%~R" (
            for /d %%S in ("%%~R\jdk-25*") do (
                if "!JAVA25_HOME!"=="" (
                    if exist "%%S\bin\java.exe" set JAVA25_HOME=%%S
                )
            )
            for /d %%S in ("%%~R\jdk25*") do (
                if "!JAVA25_HOME!"=="" (
                    if exist "%%S\bin\java.exe" set JAVA25_HOME=%%S
                )
            )
        )
    )
)

if "!JAVA25_HOME!"=="" (
    echo  ERROR: Java 25 not found!
    echo.
    echo  Java 25 is required for Minecraft 26.3.
    echo.
    echo  Download from: https://adoptium.net
    echo  Choose:  OpenJDK 25 ^(Temurin^)
    echo.
    echo  After installing, run this script again.
    echo  OR set JAVA_HOME manually to your Java 25 folder.
    echo.
    pause
    exit /b 1
)

:: Set JAVA_HOME to the found Java 25
set JAVA_HOME=!JAVA25_HOME!
set PATH=%JAVA_HOME%\bin;%PATH%

echo  Java 25 found:
echo    %JAVA_HOME%
echo.
echo  Confirming version:
"%JAVA_HOME%\bin\java.exe" -version
echo.

:: ── Step 2: Check gradlew.bat ─────────────────────────────────────────────
echo  [2/4]  Checking Gradle Wrapper...
echo.

set SCRIPT_DIR=%~dp0

if not exist "%SCRIPT_DIR%gradlew.bat" (
    echo  ERROR: gradlew.bat not found.
    echo  Run this from inside the superwars\ folder.
    pause & exit /b 1
)
if not exist "%SCRIPT_DIR%gradle\wrapper\gradle-wrapper.jar" (
    echo  ERROR: gradle\wrapper\gradle-wrapper.jar not found.
    echo  Re-extract the ZIP and try again.
    pause & exit /b 1
)

echo  Gradle Wrapper found  [OK]
echo.

:: ── Step 3: Info ──────────────────────────────────────────────────────────
echo  [3/4]  Resolving dependencies...
echo.
echo  First run downloads ~600 MB ^(Gradle, Minecraft, Fabric, libraries^).
echo  This only happens once -- future builds use the local cache.
echo.

:: ── Step 4: Build ─────────────────────────────────────────────────────────
echo  [4/4]  Building Superwars v3...
echo.
echo  -------------------------------------------------------

cd /d "%SCRIPT_DIR%"

:: Pass JAVA_HOME explicitly so Gradle always uses Java 25
set GRADLE_OPTS=-Dorg.gradle.java.home="%JAVA_HOME%"

call "%SCRIPT_DIR%gradlew.bat" clean build --console=plain
set BUILD_RESULT=%errorlevel%

echo.
echo  -------------------------------------------------------
echo.

:: ── Result ────────────────────────────────────────────────────────────────
if %BUILD_RESULT% EQU 0 (
    echo  +=======================================================+
    echo  ^|                                                       ^|
    echo  ^|    BUILD SUCCESSFUL!                                  ^|
    echo  ^|                                                       ^|
    echo  +=======================================================+
    echo.
    echo  Output JAR:
    for /r "%SCRIPT_DIR%build\libs" %%F in (superwars-*.jar) do (
        echo %%F | findstr /i "sources" >nul
        if errorlevel 1 echo      %%~nxF
    )
    echo.
    echo  Location: %SCRIPT_DIR%build\libs\
    echo.
    echo  Next steps:
    echo    1. Copy the JAR into  .minecraft\mods\
    echo    2. Also copy  fabric-api-*.jar  if not already there
    echo    3. Launch Minecraft with the Fabric Loader 0.20.1 profile
    echo.
    echo  Press any key to open the output folder...
    pause >nul
    explorer "%SCRIPT_DIR%build\libs"
) else (
    echo  +=======================================================+
    echo  ^|                                                       ^|
    echo  ^|    BUILD FAILED                                       ^|
    echo  ^|                                                       ^|
    echo  +=======================================================+
    echo.
    echo  The build used Java from:
    echo    %JAVA_HOME%
    echo.
    echo  Common fixes:
    echo    1. Make sure Java 25 is installed
    echo       https://adoptium.net  ^(choose OpenJDK 25^)
    echo.
    echo    2. If Java 25 is installed but not found, set JAVA_HOME manually:
    echo       Right-click My Computer -^> Properties -^> Advanced -^>
    echo       Environment Variables -^> JAVA_HOME = C:\path\to\jdk-25
    echo.
    echo    3. Internet required for first build ^(~600 MB^)
    echo.
    echo    4. Full error: gradlew.bat build --stacktrace
    echo.
    pause
    exit /b 1
)

endlocal
