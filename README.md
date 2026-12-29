# Build Client

A client-side Fabric mod for **Minecraft Java 1.21.11**, made for building and filming in survival. Press **Tab** and one window gives you your building tools, the switches of your other building mods, and the player list.

![The Build Client window](preview/window.png)

## Install the full pack (recommended)

One file with everything: Build Client, all the mods it can control, an animated intro and a shader. You do not need to install Fabric or any mod yourself. It gets its own separate game folder, so it does not mix with mods you already have.

1. Install the free [Modrinth App](https://modrinth.com/app) and sign in with the Microsoft account you use for Minecraft Java. [Prism Launcher](https://prismlauncher.org/) works too.
2. Download [**BuildClient-0.1.0.mrpack**](https://github.com/Bennet807/BuildClient/raw/main/download/BuildClient-0.1.0.mrpack).
3. In the Modrinth App, click the **+** on the left, choose **From File**, then **Import from file**, and pick the downloaded file. In Prism Launcher, choose **Add Instance**, then **Import**.
4. Wait for the downloads (about 130 MB, plus Minecraft itself) and press **Play**.
5. Join a world and press **Tab**.

**Tips**

- Give the game at least 4 GB of memory in the settings of the instance, if your computer has 8 GB or more. Shaders and recordings need it.
- If the game is slow, open the window with Tab and turn off **Shaders** under *View & camera*.
- The normal Minecraft launcher cannot open `.mrpack` files. Use the manual installation below if you want to keep using it.

The pack also contains [Lithium](https://modrinth.com/mod/lithium), [FerriteCore](https://modrinth.com/mod/ferrite-core), [Reimagined Intro](https://modrinth.com/mod/reimagined-intro) and [Solas Shader](https://modrinth.com/shader/solas-shader). The pack file only holds Build Client itself and links: your launcher downloads everything else from the official Modrinth pages.

## Manual installation

For the normal Minecraft launcher, or if you only want some of the mods.

**Required**

| | Version it was made with |
|---|---|
| Minecraft Java Edition | 1.21.11 (no other version works) |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.19.3 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=1.21.11&l=fabric) | 0.141.5+1.21.11 |

**Optional mods**

Build Client controls other mods, but does not contain them. Install the ones you want. If one is missing, its buttons do not appear.

| Mod | What it adds to the window | Tested version |
|---|---|---|
| [Litematica](https://modrinth.com/mod/litematica) | Blueprints, shape maker, picture to blocks, shopping list | [0.26.12](https://modrinth.com/mod/litematica/version/b3dJnV8d) |
| [MiniHUD](https://modrinth.com/mod/minihud) | Build overlays: guide shapes, light levels, grids, ranges | [0.38.13](https://modrinth.com/mod/minihud/version/JJwjAw45) |
| [Tweakeroo](https://modrinth.com/mod/tweakeroo) | Building tweaks, full brightness, clear water | [0.27.11](https://modrinth.com/mod/tweakeroo/version/sAqSV6NT) |
| [MaLiLib](https://modrinth.com/mod/malilib) | **Needed by Litematica, MiniHUD and Tweakeroo** | [0.27.16](https://modrinth.com/mod/malilib/version/oaU4Ys3J) |
| [Replay Mod](https://modrinth.com/mod/replaymod) | Recording, camera paths, time-lapse, video export | [2.6.25](https://modrinth.com/mod/replaymod/version/lrnVIO9F) |
| [Freecam](https://modrinth.com/mod/freecam) | Free camera | [1.4.0](https://modrinth.com/mod/freecam/version/zjfNOY3S) |
| [Iris](https://modrinth.com/mod/iris) | Shader switch and shader menu | [1.10.7](https://modrinth.com/mod/iris/version/fDpuVzVr) |
| [Sodium](https://modrinth.com/mod/sodium) | Video settings button. **Needed by Iris** | [0.8.7](https://modrinth.com/mod/sodium/version/UddlN6L4) |
| [Fabrishot](https://modrinth.com/mod/fabrishot) | High resolution screenshots | [1.16.4](https://modrinth.com/mod/fabrishot/version/GLPR7u6l) |

Use the tested versions if you can. Another version may change something Build Client relies on.

These work without any optional mod: waypoints, chest search, measuring, symmetry line, matching blocks, gradient maker, zoom, projects, photo spots, HUD, and OBS control.

**Steps**

1. **Install Fabric.** Download the [Fabric installer](https://fabricmc.net/use/installer/), run it, choose Minecraft **1.21.11** and click *Install*.
2. **Open your mods folder.** On Windows, press `Win + R`, enter `%appdata%\.minecraft` and open the `mods` folder. Create it if it does not exist.
3. **Add Build Client.** Download [**buildclient-0.1.0.jar**](https://github.com/Bennet807/BuildClient/raw/main/download/buildclient-0.1.0.jar) and put it in `mods`.
4. **Add Fabric API.** Download the version for 1.21.11 and put it in `mods` too.
5. **Add the optional mods you want** from the table above. Always choose the *Fabric* file for *1.21.11*.
6. **Start the game.** Choose the `fabric-loader-1.21.11` profile in the Minecraft launcher and press *Play*.
7. **Join a world and press Tab.** The window opens.

## How to use it

| Action | What it does |
|---|---|
| **Tab** or **Right Shift** | Opens the window |
| Left click | Uses a button or turns a switch on or off |
| Right click | Opens the settings of entries marked `...` |
| Middle click | Sets a hotkey. Press Esc to remove it |
| Search field | Finds an entry by name |
| **Move HUD** | Lets you drag the HUD parts |
| **Tidy up** | Puts all panels back in place |
| **Tab key: on/off** | Turn it off to get the normal player list back on Tab |

### Blueprints

Put `.litematic` files in the `schematics` folder inside `.minecraft`, then choose **Load blueprint**. More buttons, such as *Rotate* and *Material list*, appear once a blueprint is loaded.

### OBS (Windows only)

1. In OBS, open **Tools > WebSocket Server Settings** and tick **Enable WebSocket server**.
2. Keep OBS running. Build Client connects by itself.
3. For **Save clip**, also turn on **Settings > Output > Enable Replay Buffer** in OBS.

Build Client reads the port and password from the settings of OBS on your computer. It only uses them to connect to OBS on that same computer.

### Making videos

Exporting a replay and turning progress photos into a video both need the free program [FFmpeg](https://ffmpeg.org/download.html). On Windows, open the *Terminal* app, run the command below, and then restart your launcher and the game.

```
winget install --id Gyan.FFmpeg --source winget
```

## If something does not work

- **The game does not start and names a missing mod:** usually MaLiLib, Sodium or Fabric API is missing. See the tables above.
- **The game reports a wrong version:** every mod must be for Minecraft 1.21.11 and Fabric.
- **A panel or button is missing:** the mod it belongs to is not installed, or the button only shows when it is useful. For example, *Record* needs a connection to OBS.
- **A button says it failed and was switched off:** the version of the other mod probably does not match. Use the tested version. Details are in `.minecraft/logs/latest.log`.
- **The M key does two things:** Replay Mod and Litematica both use it. Click **Fix M key clash**.

## Servers

Some servers forbid features such as Freecam, Litematica's *Easy place* or some Tweakeroo tweaks. Check the rules before you use them.

## Build it yourself

1. Install a JDK and [Gradle](https://gradle.org/install/). It was built with JDK 25 and Gradle 9.5.1.
2. Create a folder named `libs` and put the jar files of **all** optional mods from the table in it, in the tested versions. They are needed for compiling and are not included here.
3. On macOS or Linux, remove `-Djavax.net.ssl.trustStoreType=Windows-ROOT` from `gradle.properties`.
4. Run `gradle build`. The mod is then in `build/libs`.
5. Run `gradle modpack` for the `.mrpack` file. It is then in `build/distributions`.

## License

[GPL-3.0-or-later](LICENSE). The optional mods belong to their own authors and have their own licenses. This project is not affiliated with them, Mojang or Microsoft.
