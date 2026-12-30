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
4. The mod is `build\libs\milliondollarswords-1.1.0.jar`.

To test without installing anything: `gradlew.bat runClient`.

## 3D models

Swords are 3D in your hand, on the ground and in item frames. Inventory slots and the shop use the flat icons, as vanilla spears do.
The models are `models/item/*_in_hand.json`. Open them in Blockbench to edit by hand, or change `tools/make_models.py` and run `python tools/make_models.py`.
Glowing parts use `light_emission`, so they stay bright at night.

## Textures

Edit `tools/make_textures.py` and run `python tools/make_textures.py` to redraw everything, or replace the PNGs in `textures/item` with your own.

## Folder structure

```
MillionDollarSwords/
├── .github/workflows/
│   └── build.yml
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties
├── src/
│   ├── client/java/net/milliondollarswords/client/
│   │   ├── MillionDollarSwordsClient.java
│   │   ├── MoneyHud.java
│   │   └── SwordShopScreen.java
│   ├── gametest/
│   │   ├── java/net/milliondollarswords/test/
│   │   │   └── SwordShopGameTest.java
│   │   └── resources/
│   │       └── fabric.mod.json
│   └── main/
│       ├── java/net/milliondollarswords/
│       │   ├── block/
│       │   │   ├── ModBlocks.java
│       │   │   └── SwordShopBlock.java
│       │   ├── command/
│       │   │   └── ModCommands.java
│       │   ├── config/
│       │   │   └── ModConfig.java
│       │   ├── deathmatch/
│       │   │   ├── ArenaBuilder.java
│       │   │   ├── Deathmatch.java
│       │   │   └── ReturnPoint.java
│       │   ├── economy/
│       │   │   ├── EarningEvents.java
│       │   │   ├── Economy.java
│       │   │   └── Money.java
│       │   ├── item/
│       │   │   ├── AbilityScheduler.java
│       │   │   ├── Fx.java
│       │   │   ├── ModItems.java
│       │   │   ├── MoneySwordItem.java
│       │   │   ├── SwordAbilities.java
│       │   │   └── SwordTier.java
│       │   ├── mixin/
│       │   │   ├── FurnaceResultSlotMixin.java
│       │   │   └── PlayerAdvancementsMixin.java
│       │   ├── network/
│       │   │   ├── BuySwordPayload.java
│       │   │   ├── ModNetworking.java
│       │   │   ├── OpenShopPayload.java
│       │   │   └── ShopActionPayload.java
│       │   ├── shop/
│       │   │   └── ShopService.java
│       │   └── MillionDollarSwords.java
│       └── resources/
│           ├── assets/milliondollarswords/
│           │   ├── blockstates/
│           │   │   └── sword_shop.json
│           │   ├── items/
│           │   │   ├── black_hole_sword.json
│           │   │   ├── godslayer.json
│           │   │   ├── million_dollar_sword.json
│           │   │   ├── speedy_blade.json
│           │   │   ├── storm_blade.json
│           │   │   ├── sword_shop.json
│           │   │   ├── tnt_sword.json
│           │   │   ├── twig_sword.json
│           │   │   └── void_katana.json
│           │   ├── lang/
│           │   │   └── en_us.json
│           │   ├── models/
│           │   │   ├── block/
│           │   │   │   └── sword_shop.json
│           │   │   └── item/
│           │   │       ├── black_hole_sword.json
│           │   │       ├── black_hole_sword_in_hand.json
│           │   │       ├── godslayer.json
│           │   │       ├── godslayer_in_hand.json
│           │   │       ├── million_dollar_sword.json
│           │   │       ├── million_dollar_sword_in_hand.json
│           │   │       ├── speedy_blade.json
│           │   │       ├── speedy_blade_in_hand.json
│           │   │       ├── storm_blade.json
│           │   │       ├── storm_blade_in_hand.json
│           │   │       ├── tnt_sword.json
│           │   │       ├── tnt_sword_in_hand.json
│           │   │       ├── twig_sword.json
│           │   │       ├── twig_sword_in_hand.json
│           │   │       ├── void_katana.json
│           │   │       └── void_katana_in_hand.json
│           │   ├── textures/
│           │   │   ├── block/
│           │   │   │   ├── sword_shop_bottom.png
│           │   │   │   ├── sword_shop_side.png
│           │   │   │   └── sword_shop_top.png
│           │   │   ├── gui/sprites/tooltip/
│           │   │   │   ├── million_background.png
│           │   │   │   ├── million_background.png.mcmeta
│           │   │   │   ├── million_frame.png
│           │   │   │   └── million_frame.png.mcmeta
│           │   │   └── item/
│           │   │       ├── black_hole_sword.png
│           │   │       ├── black_hole_sword_3d.png
│           │   │       ├── godslayer.png
│           │   │       ├── godslayer_3d.png
│           │   │       ├── million_dollar_sword.png
│           │   │       ├── million_dollar_sword_3d.png
│           │   │       ├── speedy_blade.png
│           │   │       ├── speedy_blade_3d.png
│           │   │       ├── storm_blade.png
│           │   │       ├── storm_blade_3d.png
│           │   │       ├── tnt_sword.png
│           │   │       ├── tnt_sword_3d.png
│           │   │       ├── twig_sword.png
│           │   │       ├── twig_sword_3d.png
│           │   │       ├── void_katana.png
│           │   │       └── void_katana_3d.png
│           │   └── icon.png
│           ├── data/
│           │   ├── milliondollarswords/
│           │   │   ├── dimension/
│           │   │   │   └── arena.json
│           │   │   ├── loot_table/blocks/
│           │   │   │   └── sword_shop.json
│           │   │   └── recipe/
│           │   │       └── sword_shop.json
│           │   └── minecraft/tags/
│           │       ├── block/mineable/
│           │       │   └── axe.json
│           │       └── item/
│           │           └── swords.json
│           ├── fabric.mod.json
│           └── milliondollarswords.mixins.json
├── tools/
│   ├── make_models.py
│   └── make_textures.py
├── .gitattributes
├── .gitignore
├── BUILDING.md
├── LICENSE
├── README.md
├── build.gradle
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle
```
