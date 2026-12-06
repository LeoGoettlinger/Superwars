#!/usr/bin/env bash
# ==========================================================================
#   SUPERWARS V3  --  Build Script  (macOS / Linux / WSL)
#   Minecraft 26.3  |  Fabric Loader 0.20.1  |  Java 25
# ==========================================================================

R=$'\033[0m'; BOLD=$'\033[1m'; DIM=$'\033[2m'
RED=$'\033[0;31m'; GREEN=$'\033[0;32m'; YELLOW=$'\033[1;33m'
CYAN=$'\033[0;36m'; WHITE=$'\033[1;37m'; BLUE=$'\033[0;34m'

clear
printf '\n'
printf '%s  +------------------------------------------------------+\n%s' "$YELLOW$BOLD" "$R"
printf '%s  |                                                      |%s\n' "$YELLOW$BOLD" "$R"
printf '%s  |    ** SUPERWARS V3  --  Fabric Mod Builder **        |%s\n' "$YELLOW$BOLD" "$R"
printf '%s  |                                                      |%s\n' "$YELLOW$BOLD" "$R"
printf '%s  |    Minecraft 26.3  |  Fabric Loader 0.20.1  |  Java 25   |%s\n' "$YELLOW$BOLD" "$R"
printf '%s  |                                                      |%s\n' "$YELLOW$BOLD" "$R"
printf '%s  +------------------------------------------------------+\n%s' "$YELLOW$BOLD" "$R"
printf '\n'

# ── STEP 1: Locate Java 25 ────────────────────────────────────────────────
printf '%s  [1/4]  Locating Java 25 ...%s\n' "$CYAN$BOLD" "$R"

JAVA25_HOME=""

# Helper: check if a given java binary is version 25+
check_java() {
    local java_bin="$1"
    [ -x "$java_bin" ] || return 1
    local ver
    ver=$("$java_bin" -version 2>&1 | head -1 | sed 's/.*version "\([^"]*\)".*/\1/' | cut -d'.' -f1)
    [ "${ver:-0}" -ge 25 ] 2>/dev/null
}

# 1. Check current JAVA_HOME
if [ -n "$JAVA_HOME" ] && check_java "$JAVA_HOME/bin/java"; then
    JAVA25_HOME="$JAVA_HOME"
fi

# 2. Search common install locations (macOS + Linux)
if [ -z "$JAVA25_HOME" ]; then
    for candidate in \
        "/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home" \
        "/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home" \
        "/usr/lib/jvm/java-25-openjdk-amd64" \
        "/usr/lib/jvm/java-25-openjdk" \
        "/usr/lib/jvm/java-25" \
        "/opt/homebrew/opt/openjdk@25" \
        "/usr/local/opt/openjdk@25" \
        "$HOME/.sdkman/candidates/java/25-tem" \
        "$HOME/.sdkman/candidates/java/25.0.0-tem"; do
        if check_java "$candidate/bin/java"; then
            JAVA25_HOME="$candidate"
            break
        fi
    done
fi

# 3. Search /usr/lib/jvm/ for any java-25* directory
if [ -z "$JAVA25_HOME" ] && [ -d /usr/lib/jvm ]; then
    for d in /usr/lib/jvm/java-25* /usr/lib/jvm/jdk-25*; do
        if check_java "$d/bin/java"; then
            JAVA25_HOME="$d"
            break
        fi
    done
fi

# 4. Try macOS /Library/Java/JavaVirtualMachines/ wildcard
if [ -z "$JAVA25_HOME" ] && [ -d /Library/Java/JavaVirtualMachines ]; then
    for d in /Library/Java/JavaVirtualMachines/jdk-25*/Contents/Home \
              /Library/Java/JavaVirtualMachines/temurin-25*/Contents/Home; do
        if check_java "$d/bin/java"; then
            JAVA25_HOME="$d"
            break
        fi
    done
fi

if [ -z "$JAVA25_HOME" ]; then
    printf '\n%s  ERROR: Java 25 not found!%s\n' "$RED$BOLD" "$R"
    printf '%s         Java 25 is required for Minecraft 26.3%s\n' "$WHITE" "$R"
    printf '\n'
    printf '%s         Download from: https://adoptium.net%s\n' "$CYAN" "$R"
    printf '%s         Choose:  OpenJDK 25 (Temurin)%s\n' "$CYAN" "$R"
    printf '\n'
    printf '%s         Or install via SDKMAN:  sdk install java 25-tem%s\n' "$CYAN" "$R"
    printf '%s         Or via Homebrew:        brew install openjdk@25%s\n' "$CYAN" "$R"
    printf '\n'
    exit 1
fi

export JAVA_HOME="$JAVA25_HOME"
export PATH="$JAVA_HOME/bin:$PATH"

printf '%s         Java 25 found: %s%s\n' "$GREEN" "$JAVA25_HOME" "$R"
printf '%s         Version: %s%s\n' "$DIM" "$("$JAVA_HOME/bin/java" -version 2>&1 | head -1)" "$R"
printf '\n'

# ── STEP 2: Gradle Wrapper ────────────────────────────────────────────────
printf '%s  [2/4]  Checking Gradle Wrapper ...%s\n' "$CYAN$BOLD" "$R"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

if [ ! -f "$SCRIPT_DIR/gradlew" ]; then
    printf '%s  ERROR: gradlew not found!%s\n' "$RED$BOLD" "$R"
    printf '%s         Run this from inside the superwars/ folder.%s\n' "$WHITE" "$R"
    exit 1
fi
chmod +x "$SCRIPT_DIR/gradlew"
printf '%s         Gradle Wrapper ready  [OK]%s\n' "$GREEN" "$R"
printf '\n'

# ── STEP 3: Info ──────────────────────────────────────────────────────────
printf '%s  [3/4]  Resolving dependencies ...%s\n' "$CYAN$BOLD" "$R"
printf '%s         First run downloads ~600 MB. Subsequent runs: ~15 seconds.%s\n' "$DIM" "$R"
printf '\n'

# ── STEP 4: Build ─────────────────────────────────────────────────────────
printf '%s  [4/4]  Building Superwars v3 ...%s\n' "$CYAN$BOLD" "$R"
printf '\n'
printf '%s  --------------------------------------------------------%s\n' "$DIM" "$R"
printf '\n'

START=$(date +%s 2>/dev/null || echo 0)
cd "$SCRIPT_DIR" || exit 1

./gradlew clean build --console=plain 2>&1 | while IFS= read -r LINE; do
    case "$LINE" in
        *"BUILD SUCCESSFUL"*) printf '%s  %s%s\n' "$GREEN$BOLD" "$LINE" "$R" ;;
        *"BUILD FAILED"*)     printf '%s  %s%s\n' "$RED$BOLD"   "$LINE" "$R" ;;
        *"> Task"*)           printf '%s  %s%s\n' "$BLUE"        "$LINE" "$R" ;;
        *"error:"*)           printf '%s  %s%s\n' "$RED"         "$LINE" "$R" ;;
        *"warning:"*)         printf '%s  %s%s\n' "$YELLOW"      "$LINE" "$R" ;;
        *"Download"*|*"Resolv"*|*"Configur"*) printf '%s  %s%s\n' "$DIM" "$LINE" "$R" ;;
        "")                   printf '\n' ;;
        *)                    printf '%s  %s%s\n' "$DIM"         "$LINE" "$R" ;;
    esac
done
BUILD_EXIT=${PIPESTATUS[0]}

END=$(date +%s 2>/dev/null || echo 0)
ELAPSED=$(( END - START ))

printf '\n'
printf '%s  --------------------------------------------------------%s\n' "$DIM" "$R"
printf '\n'

if [ "$BUILD_EXIT" -eq 0 ]; then
    JAR=$(ls "$SCRIPT_DIR/build/libs/superwars-"*.jar 2>/dev/null | grep -v sources | head -1)
    JAR_NAME=$(basename "$JAR" 2>/dev/null || echo "superwars-3.0.0.jar")
    JAR_SIZE=$(du -sh "$JAR" 2>/dev/null | cut -f1 || echo "?")

    printf '%s  +------------------------------------------------------+\n%s' "$GREEN$BOLD" "$R"
    printf '%s  |    BUILD SUCCESSFUL  (%ds)%s\n' "$GREEN$BOLD" "$ELAPSED" "$R"
    printf '%s  +------------------------------------------------------+\n%s' "$GREEN$BOLD" "$R"
    printf '\n'
    printf '%s  Output: %s  %s(%s)%s\n' "$CYAN" "$JAR_NAME" "$DIM" "$JAR_SIZE" "$R"
    printf '%s  Path:   %s/build/libs/%s\n' "$DIM" "$SCRIPT_DIR" "$R"
    printf '\n'
    printf '%s  Next steps:%s\n' "$WHITE$BOLD" "$R"
    printf '%s    1. Copy  %s  into .minecraft/mods/%s\n' "$CYAN" "$JAR_NAME" "$R"
    printf '%s    2. Also copy fabric-api-*.jar if not already there%s\n' "$CYAN" "$R"
    printf '%s    3. Launch Minecraft with the Fabric Loader 0.20.1 profile%s\n' "$CYAN" "$R"
    printf '\n'
    printf '%s  ** Ready to play! **%s\n' "$YELLOW" "$R"
    printf '\n'
else
    printf '%s  +------------------------------------------------------+\n%s' "$RED$BOLD" "$R"
    printf '%s  |    BUILD FAILED  (%ds)%s\n' "$RED$BOLD" "$ELAPSED" "$R"
    printf '%s  +------------------------------------------------------+\n%s' "$RED$BOLD" "$R"
    printf '\n'
    printf '%s  Java used: %s%s\n' "$WHITE" "$JAVA25_HOME" "$R"
    printf '%s  Common fixes:%s\n' "$WHITE" "$R"
    printf '%s    - Make sure Java 25 is fully installed%s\n' "$YELLOW" "$R"
    printf '%s    - Check internet connection (first run: ~600 MB)%s\n' "$YELLOW" "$R"
    printf '%s    - Full error: ./gradlew build --stacktrace%s\n' "$YELLOW" "$R"
    printf '\n'
    exit 1
fi
