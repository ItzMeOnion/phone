# Phone Browser (Minecraft 1.21.11 Fabric mod)

Press **P** in-game to pull up a phone in the middle of your screen. It runs a real
Chromium browser (the engine behind Microsoft Edge) through JCEF, so you can search,
open sites, play browser games and watch videos. Press **P** again to put it away.

## Important limits

- **It is Chromium, not Microsoft Edge.** Edge is a native Windows app and can't be
  embedded in Minecraft. Chromium gives you the same web engine, but not Edge's branding,
  tabs or extensions.
- **Microsoft sign-in and YouTube may not work well.** Sites can block embedded browsers,
  and YouTube's login, ads and DRM video can fail inside JCEF. Test this early.
- **Sign-in is the real site.** The mod never shows a fake sign-in form and never stores
  passwords. Your login is handled by the website itself, in the browser's own storage.
- **Chromium runs a separate process.** The first launch downloads several hundred MB of
  native files. The browser uses extra RAM and some CPU while the phone is open.
- **Not compiled in the build environment this was written in.** The sandbox couldn't reach
  the Fabric and Gradle servers, so this code has not been built or run. Expect to fix a few
  compile errors on the first build (see "If the build fails" below).

## Requirements

- Minecraft Java Edition 1.21.11
- Fabric Loader 0.18.4 or newer, with Fabric API
- **Java 21 or newer**
- Windows, macOS or Linux (JCEF ships native builds for all three)

## Build it

```bash
gradle wrapper          # run once, if you don't have a wrapper yet
./gradlew build         # Windows: gradlew.bat build
```

The jar is written to `build/libs/`. Copy it into your `mods` folder with Fabric API.

On GitHub, the included workflow (`.github/workflows/build.yml`) builds the jar on every
push and uploads it as an artifact.

## Controls

| Key / action | What it does |
|---|---|
| P | Open or close the phone |
| `<` `>` `R` | Back, forward, reload |
| Address bar | Type a URL or a search, press Enter |
| Click / scroll in the screen | Interact with the page |
| Typing | Goes to the page when the address bar isn't focused |

## If the build fails

The most likely fixes, in order:

1. **Versions.** Check `gradle.properties` against https://fabricmc.net/develop/ (Yarn build,
   Loader, Fabric API) and the jcefmaven release page for a version that works with the current
   Java and Gradle.
2. **Renamed Minecraft methods.** Minecraft's GUI API changes often. If `DrawContext`,
   `drawTexture`, `TextFieldWidget`, `Click`, `KeyInput` or `CharInput` don't match, check the
   Yarn javadoc for 1.21.11 and update `PhoneScreen.java`.
3. **CefRenderHandler methods.** If the jcefmaven version has different signatures, update the
   `RenderHandler` in `PhoneBrowser.java` to match its interface.

## Project layout

```
src/main/java/com/phonebrowser/
  PhoneBrowserMod.java   keybind, startup
  PhoneBrowser.java      JCEF wrapper: loads pages, sends input, converts frames
  PhoneScreen.java       the phone UI: frame, status bar, toolbar, page texture
src/main/resources/fabric.mod.json
```
