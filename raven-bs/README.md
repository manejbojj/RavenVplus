<p align="center">
  <img src="src/main/resources/assets/keystrokesmod/textures/gui/ravenv_logo.png" width="150" alt="RavenV+ logo">
</p>
<h1 align="center">RavenV+</h1>
<p align="center">A privacy-first Minecraft 1.8.9 Forge utility client with a Rise-inspired click GUI.</p>
<p align="center"><strong>A vibecoded passion project</strong> — built for fun and learning, not as a commercial product.</p>

---

## What is this?

RavenV+ is a Forge 1.8.9 client focused on Hypixel-style PvP utilities. The
whole interface is a single dark, red-accented click GUI:

- A red raven logo and wordmark at the top, followed by a horizontal strip of
  dark category columns with maroon headers. Background blur is available in the
  Click GUI settings, and **Remove watermark** hides the Click GUI logo and
  wordmark as well as the HUD watermark.
- The on-screen HUD module list shows a small raven watermark and wordmark above
  it; the raven and "V+" use the HUD color. **Watermark** turns it on or off, and
  **Watermark side** places it at the top left (default) or top right of the
  list. The HUD uses the Sf-Bold font by default.
- Search plus ten module categories: Combat, Movement, Player, Render, World,
  Minigames, Other, Client, Profiles and Scripts.
- **Reach** includes a **Chance above lowest** toggle and chance slider. When
  enabled, reach stays at the minimum and rolls a value above it at the chosen
  chance. The separate **Chance of above lowest reach** Combat module remains
  available and takes precedence if both are enabled.
- **Auto Clicker** and **Right Clicker** can add occasional double clicks
  without changing their configured average CPS. Double clicks can arrive in
  bursts and fade after about three seconds of continuous clicking; the chance,
  gap, burst length, falloff delay, long-click chance and fade time are all
  adjustable.
- Auto Clicker, Right Clicker and Fast Place camera shake can use either a
  single **Jitter** bump or a short **Vibration** buzz.
- **Bridge Assist** Speed mode has a **Sneak before place** guard so no block
  placement can land at the bridge edge before the shift is already active.
- **Delay Tester** in Other samples the randomized delays used by Auto Clicker,
  Anti Fireball, Kill Aura, Fast Place, AntiAFK and Bridge Assist, then prints
  each timing stream's minimum, maximum and average in chat.
- Every column lists its modules alphabetically; enabled modules are red and
  disabled ones are off-white.
- **Left click** a module to toggle it.
- **Right click** a module to expand its settings inline in the column.
- Using the configured command prefix, `.toggle <module>` toggles a built-in or
  script module by name without case sensitivity, even while **Chat Commands**
  is disabled. `.toggle Reach 3.0 3.2` also sets the reach minimum and maximum;
  the same values work with **Chance of above lowest reach**. The command always
  toggles; supplied range values are applied before the toggle.
- Sliders are the Rise style: label on the left, live value on the right, thin
  track with a round knob, and the whole row is draggable.
- Toggles, keybind chips, collapsible groups, colour pickers with HSV and alpha,
  text fields, block/item/potion pickers, player lists and profile controls are
  all redrawn for the layout.
- Scroll with the wheel or drag the thin scrollbar along the bottom; columns that
  do not fit on screen can be reached this way.
- `Ctrl+F` opens the search field at the top; `Esc` closes the GUI (or cancels a
  keybind/text edit first).
- The default GUI key is **Right Shift** (the Click GUI module's bind).

## Requirements

| Tool | Version |
| --- | --- |
| Minecraft | 1.8.9 |
| Forge | 1.8.9 (11.15.1.2318 or newer 1.8.9 build) |
| JDK to run Gradle | 17 or newer |
| Gradle | bundled wrapper (Gradle 8.8) - no separate install needed |

The compiler targets Java 8 bytecode so the jar runs on the 1.8.9 launcher. If
the build complains that no Java 8 toolchain is available, install one (for
example Eclipse Temurin 8) next to your JDK 17. In IntelliJ: set the Gradle JVM
to Java 17 and the project SDK to Java 1.8.

## Build the jar

From the project folder (`raven-bs`, the folder containing `gradlew`):

```bash
# macOS / Linux / Git Bash on Windows
./gradlew clean build

# Windows cmd.exe or PowerShell
gradlew.bat clean build
```

The finished, remapped mod jar is written to:

```
build/libs/RavenV+-16.1.jar
```

Use **that** jar. The files under `build/intermediates/` are unremapped build
stages and will not load correctly in Minecraft.

What the build does: `compileJava` -> `processResources` (expands `mcmod.info`)
-> `shadowJar` (bundles Mixin and Java-WebSocket) -> `remapJar` (remaps the mod to
the 1.8.9 Forge runtime names). `build` depends on `remapJar`.

### Installing

1. Install Minecraft Forge for 1.8.9.
2. Copy `build/libs/RavenV+-16.1.jar` into
   `%APPDATA%\.minecraft\mods` (Windows) or `~/.minecraft/mods`.
3. Start the Forge 1.8.9 profile. The mod appears as **RavenV+** in the
   mod list.
4. Press **Right Shift** in game to open the click GUI.

### Running from the IDE / dev client

```bash
./gradlew runClient
```

This launches a development Minecraft client through Architectury Loom with the
mod loaded. Use it for quick GUI checks; the normal `build` jar is what you
distribute.

### If the build fails

- `Could not find Java 8 toolchain` - install a JDK 8 and let the Foojay resolver
  find it, or point `org.gradle.java.installations.paths` at your JDK 8 in
  `gradle.properties`.
- `Permission denied: ./gradlew` on macOS/Linux - run `chmod +x gradlew`.
- A stale Gradle daemon can hold old classes - `./gradlew --stop` then build again.
- The Gradle wrapper JAR is checked in (`gradle/wrapper/gradle-wrapper.jar`), so
  the build works without a system Gradle installation.

## Notes

- The client itself has no analytics, no launch tracking and does not collect personal data. Scripts you add can make their own network requests, so only run scripts you trust.
- Scripts are Java source files compiled and loaded in-game by the Scripts page.
- This project is not affiliated with Mojang, Microsoft, Hypixel or Rise.
