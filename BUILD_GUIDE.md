# Superwars v3 — Complete Build Guide

---

## Quick Answer: Is Gradle the Best Build Tool?

**For Minecraft Fabric mods: Yes — Gradle with Fabric Loom is the only real option.**

Here's the full picture:

| Build Tool | Minecraft Fabric Support | Verdict |
|---|---|---|
| **Gradle + Fabric Loom** | ✅ Official, full support | **Use this** |
| Maven | ⚠️ Possible but unsupported | Very painful, no Loom |
| Ant | ❌ Would require manual Minecraft setup | Don't even try |
| IntelliJ Build System | ⚠️ Wraps Gradle internally | Fine for dev, not for CI/CD |
| Bazel / Buck | ❌ No Minecraft support | N/A |

Gradle is the **standard** for all Fabric mods, all Forge mods, and all NeoForge mods. It's not just "good enough" — it's what Mojang uses internally for Minecraft itself. Fabric Loom (the Gradle plugin) handles:
- Downloading Minecraft and mapping it to human-readable code (Yarn mappings)
- Remapping your code to obfuscated names for production
- Running a development Minecraft instance
- Generating run configurations for IDEs
- Hot-reload of resources during development

There is no better alternative in the Minecraft modding ecosystem.

---

## Prerequisites

### 1. Install Java 25
Minecraft 26.3 requires Java 25. Install a Java 25 JDK before building.

- **Windows/Mac/Linux**: Download Eclipse Temurin 25 from https://adoptium.net
- Verify: `java -version` → should show `25.x.x`

### 2. Install Git (optional but recommended)
- https://git-scm.com/downloads
- Used for version control and collaborating

### 3. IDE (pick one)
| IDE | Recommendation |
|---|---|
| **IntelliJ IDEA Community** | ✅ Best for Minecraft modding — free, full Gradle support |
| Eclipse | Works, but Gradle integration is clunkier |
| VS Code | Works via Extension Pack for Java, less polished |

**Recommended: IntelliJ IDEA Community Edition** (free)  
Download: https://www.jetbrains.com/idea/download/

---

## Step-by-Step Build Instructions

### Step 1 — Extract the ZIP

```
superwars_v3_source.zip
└── superwars/          ← this is your project root
    ├── build.gradle
    ├── gradle.properties
    ├── settings.gradle
    └── src/
```

Extract it somewhere on your computer, e.g.:
- Windows: `C:\Projects\superwars\`
- Mac/Linux: `~/Projects/superwars/`

---

### Step 2 — Check the Fabric API dependency

The mod uses Fabric API's persistent attachment API for player data. The Fabric API dependency is already configured in `build.gradle`; do not add Cardinal Components API (CCA) or its old repository setup.

### Step 3 — Open in IntelliJ IDEA

1. Open IntelliJ IDEA
2. Click **"Open"** (not "New Project")
3. Navigate to the `superwars/` folder (the one containing `build.gradle`)
4. Click **OK**
5. IntelliJ will detect it as a Gradle project and ask to import — click **"Trust Project"**
6. Wait 2–5 minutes while Gradle downloads Minecraft, mappings, and Fabric API (~500 MB on first run)

---

### Step 4 — Generate run configurations

In IntelliJ's Gradle panel (right side), run:

```
superwars → Tasks → fabric → genSources
```

This decompiles Minecraft so you can browse vanilla code for reference. Then run:

```
superwars → Tasks → ide → genIntellijRuns  (or genEclipseRuns)
```

This creates **Run Configurations** in your IDE:
- **Minecraft Client** — launches a Minecraft client with your mod loaded
- **Minecraft Server** — launches a dedicated server with your mod loaded

---

### Step 5 — Build the mod

#### Option A: From IntelliJ IDEA
In the Gradle panel: `Tasks → build → build`

#### Option B: From the command line

**Windows (Command Prompt or PowerShell):**
```cmd
cd C:\Projects\superwars
gradlew.bat build
```

**Mac/Linux (Terminal):**
```bash
cd ~/Projects/superwars
chmod +x gradlew        # only needed once
./gradlew build
```

#### Build output:
```
superwars/build/libs/
├── superwars-3.0.0.jar          ← This is your mod! Install this.
└── superwars-3.0.0-sources.jar  ← Source jar (for developers)
```

---

### Step 6 — Install the mod

#### On a Fabric client:
1. Install Fabric Loader 0.20.1 for Minecraft 26.3: https://fabricmc.net/use/installer/
2. Copy `superwars-3.0.0.jar` to `.minecraft/mods/`
3. Also copy `fabric-api-*.jar` to `.minecraft/mods/` (download from Modrinth)
4. Launch Minecraft with the Fabric profile

#### On a Fabric server:
1. Download Fabric Server Launcher: https://fabricmc.net/use/server/
2. Copy `superwars-3.0.0.jar` to `server/mods/`
3. Copy `fabric-api-*.jar` to `server/mods/`
4. Start the server: `java -Xmx4G -jar fabric-server-launch.jar nogui`

---

### Step 7 — Test in development

Press the green ▶ **"Minecraft Client"** run button in IntelliJ.
This launches a real Minecraft client with your mod, Fabric, and all dependencies pre-loaded.

The development environment also supports **hot-reloading of resources** (JSON files, lang files) without restarting — just run `./gradlew processResources` while the game is open.

---

## Common Build Errors & Fixes

| Error | Cause | Fix |
|---|---|---|
| Java version / class-file compatibility error | Wrong Java version | Install and select Java 25 |
| `Cannot find symbol: class FabricEntityTypeBuilder` | Fabric API version mismatch | Check `fabric_version` in `gradle.properties` |
| `Access widener violation` | Method/field not mapped | Update `superwars.accesswidener` |
| `Mixin injection failed` | Vanilla method changed in MC update | Update mixin `@At` targets |
| Gradle download stuck | Firewall / slow internet | Try `./gradlew build --no-daemon` or use a VPN |
| `OutOfMemoryError during build` | Gradle needs more RAM | Add `-Xmx4g` to `gradle.properties`: `org.gradle.jvmargs=-Xmx4G` |

---

## Gradle Wrapper (Why There's No Gradle to Install)

You'll notice there's no `gradle` executable in the zip. That's intentional.
The project uses the **Gradle Wrapper** (`gradlew` / `gradlew.bat`), which:

1. Automatically downloads the correct Gradle version for this project
2. Stores it in `~/.gradle/wrapper/dists/`
3. Ensures every developer and CI server uses the exact same Gradle version

You **never** need to install Gradle globally. Just run `./gradlew` and it handles itself.

The project includes a Gradle 9.5.1 wrapper. Use `./gradlew` (or `gradlew.bat` on Windows); no separate Gradle installation is required.

---

## CI/CD — Building Automatically (GitHub Actions)

Create `.github/workflows/build.yml` in your project:

```yaml
name: Build Superwars v3

on:
  push:
    branches: [ main ]
  pull_request:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest

    steps:
      - uses: actions/checkout@v5

      - name: Set up Java 25
        uses: actions/setup-java@v5
        with:
          java-version: '25'
          distribution: 'temurin'

      - name: Setup Gradle
        uses: gradle/gradle-build-action@v3

      - name: Grant execute permission for gradlew
        run: chmod +x gradlew

      - name: Build with Gradle
        run: ./gradlew build

      - name: Upload build artifact
        uses: actions/upload-artifact@v4
        with:
          name: superwars-v3
          path: build/libs/superwars-*.jar
```

This automatically builds your mod on every push and makes the `.jar` downloadable as a GitHub Actions artifact.

---

## Build Performance Tips

### Speed up Gradle builds:
Add to `gradle.properties`:
```properties
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configureondemand=true
org.gradle.jvmargs=-Xmx4G -XX:MaxMetaspaceSize=512m -XX:+HeapDumpOnOutOfMemoryError
```

### Use Gradle Build Cache:
First build: ~3–5 minutes (downloading everything)  
Subsequent builds: ~15–30 seconds (cached)

### Development workflow:
```bash
./gradlew classes          # Compile only (fastest, for quick syntax checks)
./gradlew processResources # Reload JSON/lang without recompiling
./gradlew build            # Full build + jar (needed before installing)
./gradlew runClient        # Launch development client
./gradlew runServer        # Launch development server
```

---

## Project Dependency Summary

| Dependency | Version | Purpose |
|---|---|---|
| Minecraft | 26.3 | Base game |
| Fabric Loader | 0.20.1 | Mod loader |
| Fabric API | 0.169.0+26.3 | Events, networking, rendering |
| Mappings | Mojang mappings (provided by Loom) | Minecraft code names |
| Fabric API attachments | included in Fabric API | Persistent player data (Mana, Quirk) |
| Java | 25 | Language runtime |
| Gradle | 9.5.1 (wrapper) | Build system |
| Fabric Loom | 1.19-SNAPSHOT | Gradle plugin for Minecraft |

All dependencies are downloaded automatically by Gradle on first build.
Total download size on first run: ~500–700 MB (Minecraft + mappings + libraries).

---

## What Gets Compiled

```
superwars/
├── src/main/java/        → 118 Java source files → compiled to .class
├── src/main/resources/   → 21 JSON/resource files → copied into jar
└── build/libs/
    └── superwars-3.0.0.jar   ← final mod jar (~400 KB)
```

The `.jar` file contains all compiled classes + resources.
Minecraft decompresses it at runtime to load your mod.

---

## Updating for Future Minecraft Versions

When a new Minecraft version releases:

1. Update `gradle.properties`:
```properties
minecraft_version=26.3
loader_version=0.20.1
fabric_version=0.169.0+26.3
```

2. Run `./gradlew build` — Gradle will report any breaking API changes as compile errors.

3. Fix any broken imports or method signatures (usually 5–20 changes per MC update).

4. Keep the Fabric Loader and Fabric API versions compatible with the selected Minecraft release.

Fabric updates are usually fast — most mods update within 1–3 days of a new Minecraft release.
