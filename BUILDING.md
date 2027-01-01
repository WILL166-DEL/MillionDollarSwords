# Building and changing MillionDollarSwords

For people who want to edit the code. To play or test the mod, see [README.md](README.md).

## Build and run it on GitHub

Nothing to install: GitHub's computers do the work.

1. On github.com, click **+ > New repository**. Name it `MillionDollarSwords`, leave the README, .gitignore and licence options off, and create it.
2. On the next page, click **uploading an existing file**.
3. Open this unzipped folder, select **everything inside it** (not the folder itself), and drag it onto the page. Check that `.github` is in the list, then click **Commit changes**.
4. Open the **Actions** tab. "Build and test mod" starts by itself. The first run can take a while.
5. Click the run. Under **Artifacts** at the bottom you will find:
   - `MillionDollarSwords-jar`: a zip with the mod jar inside
   - `Minecraft-screenshots-and-logs`: pictures of the shop and every sword in the real game

There are two separate jobs. **Build the mod jar** compiles the mod. **Run Minecraft and test the shop** starts the game, buys swords and uses every ability. A failed test does not stop you getting the jar.

To run it again: **Actions > Build and test mod > Run workflow**. If you use git, pushing a tag such as `v1.0.0` also makes a release with the jar attached.

## Build it on your own PC (Windows)

1. Install **JDK 25** (Temurin from adoptium.net works). In a new terminal, `java -version` should say 25.
2. Unzip this folder somewhere simple, such as `C:\mods\MillionDollarSwords`.
3. Open a terminal in that folder and run `gradlew.bat build` (Mac/Linux: `./gradlew build`). The first run downloads Minecraft and takes several minutes.
4. The mod is `build\libs\milliondollarswords-2.0.0.jar`.

To test without installing anything: `gradlew.bat runClient`.

## Changing how things look

| To change | Edit, then run from this folder |
|---|---|
| Swords: models, textures and icons | `python tools/make_models.py` |
| The Sword Hall, the colosseum and the starting teleporter | `python tools/make_builds.py` |
| The sell counter, golden tooltip and mod icon | `python tools/make_textures.py` |

These need `pip install pillow numpy`. Sword models (`models/item/*_in_hand.json`) also open in Blockbench.

The builds are saved in `src/main/resources/blueprints`. Each world builds its own copy once. After changing one, raise `VERSION` in `Blueprint.java` so existing worlds get the new one. Blocks you removed from a design are not cleared in those worlds.

## Where things are

| Folder in `src/main/java/net/milliondollarswords` | What is in it |
|---|---|
| `item` | the swords, their abilities and effects |
| `world` | the Sword Hall, blueprints and travelling |
| `block` | teleporter pad, sword stands, sell counter |
| `deathmatch` | the clock, the fight and the border |
| `economy`, `shop` | earning, balances, buying and selling |
| `command`, `config`, `mixin` | commands, settings, furnace and advancement payouts |

`src/client` holds the money counter and `src/gametest` the automatic play-through.
