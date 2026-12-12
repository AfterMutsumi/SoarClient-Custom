# SoarClient-Custom

A Minecraft 1.8.9 client — a personally maintained fork of
[Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient).
Unofficial build, not affiliated with or endorsed by the upstream team.
Upstream copyright belongs to EldoDebug and all Soar Client contributors.

- License: GNU LGPL v3 (inherited from upstream, see [LICENSE](LICENSE))
- 中文说明: [README.md](README.md)
- Please open issues in this repository, not upstream

## Install

Download `SoarClient-7.1.2-Lite.zip` from [Releases](https://github.com/AfterMutsumi/SoarClient-Custom/releases/latest), extract it anywhere, run `install.bat`.

The script finds your `.minecraft` automatically. If it can't, drag the folder onto `install.bat`, or run

```
set "MINECRAFT_DIR=D:\your\path\.minecraft"
```

first. Afterwards fully close your launcher, reopen it, select `1.8.9-SoarClient` and log in with your own account.

> The batch files are stored in **GBK (CP936)**. They display correctly when double-clicked on a
> Chinese Windows system. If you edit them in Notepad or another editor, save as ANSI/GBK, not UTF-8 —
> a UTF-8 save turns the Chinese text into mojibake and the path handling breaks with it.

Requires **Java 8** (PCL2 ships one as `jre-legacy`). The game jar and 1.8 assets are not bundled —
your launcher downloads them from the version manifest.

**OptiFine is not bundled** (its license forbids public redistribution). For shaders or higher frame
rates, download [OptiFine 1.8.9](https://optifine.net/downloads) into the same launcher; the client
enables the matching compat injections automatically.

The installer checks your `.minecraft` for OptiFine first: if it finds it, it prints the path and
installs normally. If not, it shows the official site above — install OptiFine, come back and type `1`
to re-check, or just press Enter to install SoarClient without it. Neither this project's server nor
its GitHub Release hosts OptiFine files.

After OptiFine is installed, run `install.bat` once more: if a patched OptiFine jar is present, the
script links it into `1.8.9-SoarClient` for you (writes `optifine-1.8.9.jar` and adds the version-manifest
entry) — no manual editing. If all it finds is the raw installer jar (never pressed Install), it says so
and tells you to patch it first.

## Features

### Music player

The music category in the mod menu and the music island on the main menu drive **DangoMusic** directly,
covering both local playback and NetEase Cloud Music: home, search, playlists, queue, favorites and
lyrics, a draggable progress bar, and one volume slider for both sources.

- Music starts only once you enter a world. On the main menu just the currently playing source pauses;
  a source you paused yourself stays paused.
- Press `M` to toggle the music screen.
- DangoMusic is optional. Without it the related UI degrades silently and everything else keeps working.

### UI and rendering

- **Menu blur**: real-time background blur for the pause menu, containers and chat, radius 0-40.
- **Custom sky**: scale, speed, opacity and a two-color gradient.
- **Redrawn mod menu**: category islands, title glow, icon set, unified theme colors.
- **Home screen**: the changelog card is replaced by a music panel; the version pill opens the changelog.

### HUD and mods

Nametags (health / distance / ping / background / self), target indicator (floating ring, fades when
occluded by blocks), player trail, script HUD (add HUD text by writing JSON), jump-reset indicator,
no jump delay, pitch and yaw display, SnapTap.

134 mods total.

## Build from source

Requires **JDK 8**. Gradle 4.7 cannot start on JDK 9 or newer
(`Could not create service of type ScriptPluginFactory`).

```
gradlew.bat setupDecompWorkspace
gradlew.bat build --offline
```

Output is `build/libs/SoarClient-Release.jar`. `libs/` ships seven jars that ForgeGradle puts on the
classpath by default — **do not delete that directory**.

For releases use `一键构建.bat`: build, stitch, deploy to the launcher, sync the version manifest.
First run creates `build-config.ini` (gitignored) for the JDK 8 path, `.minecraft` directory and more;
environment variables win. Set `SOAR_BUILD_ACTION=<number>` to run unattended.

## License

This project's code stays under upstream **LGPL-3.0**. When distributing a build you must also provide
the corresponding source — that source is this repository at the matching commit, one-to-one with each
release asset.

Third-party libraries, fonts and sounds are listed in [NOTICE.md](NOTICE.md), full texts in [licenses/](licenses/).

The main menu footer shows `SoarClient-Custom v<version> · MiSans font © Xiaomi` to satisfy the
attribution requirement of Xiaomi's MiSans font license.
