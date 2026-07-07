# Superwars v3 — Multiplayer Installation Guide

---

## Short Answer

| Scenario | Server needs mod? | Client needs mod? |
|---|---|---|
| **Dedicated multiplayer server** | ✅ YES — required | ✅ YES — required |
| **Singleplayer** | (integrated server has it) | ✅ YES — required |
| **LAN world host** | ✅ YES — host has it | ✅ YES — guests need it |
| **Server-only install, vanilla clients** | ✅ YES | ❌ NOT possible — clients will crash |

**Both sides must have the mod installed.** This is unavoidable by design.

---

## Why Both Sides Need It

Superwars v3 is a **required-on-both-sides** (`environment: "*"`) Fabric mod.
Here is exactly why each side is mandatory:

### Why the SERVER needs it
- The entire game logic runs server-side: Quirks, Mana, quests, duels, parties
- The SQLite database (`superwars.db`) lives on the server
- All commands (`/quirk`, `/stats`, `/duel`, etc.) are registered on the server
- All entity types (Shadow Clone, Training Dummy) are registered on the server
- Without the server mod, none of the gameplay exists

### Why the CLIENT needs it
The client needs the mod for **four distinct reasons**:

**1. Custom Network Packets**
The server sends packets the vanilla client has no handler for:
```
superwars:sync_mana          → updates the Mana bar
superwars:sync_quirk         → updates the Quirk HUD
superwars:open_quest_menu    → opens the Quest Menu GUI
superwars:stats_response     → opens the Stats screen
superwars:domain_effect      → triggers Domain Expansion overlay
superwars:screen_effect      → triggers screen flashes
```
A vanilla client receiving these packets will **disconnect immediately** with
"Unknown custom payload" because Fabric's networking layer rejects unrecognised packets.

**2. Custom HUD Elements**
- Mana bar (below the hunger bar)
- Quirk name + cooldown slots (bottom-right)
- Ability charge arc (near crosshair)
- Domain Expansion full-screen overlay
Without the client mod, none of these render.

**3. Custom Keybindings**
- F (Primary Ability), G/H/J/K (Sub-Abilities)
- V/B/N/,/. (Universal Abilities)
- M (Quest Menu)
These keybinds are registered client-side. Without the mod, pressing them does nothing.

**4. Custom Items**
The mod adds 6 items (Quirk Crystal, MP Scroll, etc.) with custom textures.
Without the client mod, these appear as purple "missing texture" blocks and
the item registry will be mismatched, causing a **connection refusal**.

---

## Exact Installation Steps

### For the Server Admin

**Step 1:** Install Fabric Loader on your server
```bash
# Download Fabric Server Launcher from https://fabricmc.net/use/server/
java -jar fabric-installer.jar server -mcversion 1.21.4 -loader 0.16.9 -downloadMinecraft
```

**Step 2:** Place required mods in `server/mods/`:
```
server/mods/
  superwars-3.0.0.jar          ← The Superwars mod
  fabric-api-0.110.0+1.21.4.jar ← Fabric API (required)
  cardinal-components-api-6.1.1.jar  ← INCLUDED inside superwars JAR (JiJ)
  sqlite-jdbc-3.45.3.0.jar          ← INCLUDED inside superwars JAR (JiJ)
```

> **Note:** Cardinal Components and SQLite are bundled inside `superwars-3.0.0.jar`
> via Jar-in-Jar (JiJ). You do NOT need to install them separately — Fabric
> automatically extracts them from the mod JAR.

**Step 3:** Start the server:
```bash
java -Xmx4G -Xms1G -jar fabric-server-launch.jar nogui
```

**Step 4:** The first launch creates:
```
server/config/superwars/
  features.json
  database.json
  mana.json
  balance.json
  quirks.json
  quests.json
  duels.json
  party.json
  abilities.json
  performance.json
  messages.json
```
Edit these to configure the mod. Use `/superwars reload` to apply changes without restarting.

---

### For Each Player (Client)

**Step 1:** Install Fabric Loader for Minecraft 1.21.4
- Download from https://fabricmc.net/use/installer/
- Run the installer, select version **1.21.4**, loader **0.16.9**

**Step 2:** Place mods in `.minecraft/mods/`:
```
.minecraft/mods/
  superwars-3.0.0.jar              ← Same JAR as the server uses
  fabric-api-0.110.0+1.21.4.jar   ← Download from Modrinth
```

> **Important:** Use the **exact same JAR file** as the server.
> Mismatched mod versions will cause a "connection refused" error.

**Step 3:** Launch Minecraft with the Fabric profile.

**Step 4:** Connect to the server. You should see:
- The Superwars HUD (Mana bar + Quirk indicator)
- A welcome message with your assigned Quirk
- Keybinds available in Options → Controls → Superwars

---

## Mod Version Matching

**Both server and client must use the exact same `superwars-3.0.0.jar`.**

If versions differ, you will see one of these errors on connection:
- "Mod version mismatch" (if you add Fabric's mod version checking)
- "Unknown custom payload" (packet ID mismatch)
- "Missing required mod: superwars" (if server enforces client mods)

To enforce version matching, add to `server.properties`:
```properties
# This alone doesn't enforce mods — use FabricProxy or similar
```

Or use a **modpack** approach (see below) which guarantees all players
have the correct version.

---

## Recommended: Use a Modpack

The easiest way to ensure all players have the correct mods installed
is to distribute a **modpack**:

### CurseForge / Modrinth Modpack
Create a `manifest.json` or `modrinth.index.json` listing:
- `superwars-3.0.0.jar`
- `fabric-api-0.110.0+1.21.4.jar`

Players install the modpack using CurseForge App, Modrinth App, or
MultiMC/Prism Launcher. The launcher downloads all mods automatically.

### Manual ZIP distribution
Distribute a ZIP containing:
```
mods/
  superwars-3.0.0.jar
  fabric-api-0.110.0+1.21.4.jar
README.txt  ← explain how to install
```
Players drop the mods folder into `.minecraft/`.

---

## What Happens If a Client Joins WITHOUT the Mod

The server will refuse the connection. Here is what each player sees:

**Fabric API's built-in mod sync** (if server has `fabric-api`):
```
Disconnected: 
  Server requires mods that are not installed:
    superwars (version 3.0.0)
```

**Without Fabric's mod sync** (raw custom packet):
```
Disconnected:
  This server requires you to have mods installed.
  See: samplecraft.net/mods
```

You can customise the disconnect message in `server.properties`:
```properties
# Add to kick-message-for-missing-mods (not vanilla — requires a Fabric mod)
```

Or use **FabricProxy-Lite** / **ModGuard** to show a custom "please install these mods" message.

---

## Can I Make It Server-Side Only? (Optional Clients)

**No — not in its current form.** Here is why this is technically impossible
without significant redesign:

| Feature | Why it cannot be server-only |
|---|---|
| Mana HUD | Rendered client-side — server can't draw on screen |
| Quest Menu GUI | A Minecraft `Screen` object is client-only |
| Stats Screen | Same — client-only screen |
| Keybinds (F, G, H...) | Keybindings are 100% client-side concepts |
| Custom item textures | Item models/textures only exist client-side |
| Domain Expansion overlay | Screen-space effects are client-only |
| Particle animations | Particle rendering is client-side |

**What COULD be server-side only** (if you redesigned those parts):
- The database, Quirk logic, quest tracking, duel system → already server-side ✅
- Replacing the GUI with book-based UIs (Minecraft books work server-only)
- Replacing keybinds with chat commands or item right-clicks
- Replacing HUD with action bar messages (server can send these)

But this would remove most of the polish and UX that makes the mod good.
The standard approach for gameplay mods of this scope is **required on both sides**.

---

## Singleplayer

In singleplayer, Minecraft runs an **integrated server** on the same machine.
Both "sides" of the mod run in the same JVM process — you just need the mod
installed once in `.minecraft/mods/` and everything works automatically.

The database (`superwars.db`) is created at:
```
.minecraft/saves/<world_name>/data/superwars.db
```

Each world has its own database. Switching worlds correctly clears all
in-memory state (Quirk assignments, duel states, etc.) before loading the new world.

---

## LAN Play

When you open a world to LAN in Minecraft:
- Your game acts as the **integrated server**
- Other players on your network connect as clients
- **All LAN players must also have Superwars installed**

LAN discovery uses Minecraft's standard broadcast.
The mod version check is the same as for dedicated servers.

---

## Quick Reference

```
✅ Server install:   server/mods/superwars-3.0.0.jar
✅ Client install:   .minecraft/mods/superwars-3.0.0.jar
✅ Same version:     Both must use the exact same JAR
✅ Fabric API:       Required on both (download from Modrinth)
✅ JiJ bundled:      Cardinal Components + SQLite JDBC are inside the JAR
✅ No setup:         Database and configs are auto-created on first run
✅ Config location:  .minecraft/config/superwars/ (client) or
                     server/config/superwars/ (dedicated server)
```
