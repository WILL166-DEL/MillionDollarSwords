# MillionDollarSwords

Fabric mod for Minecraft Java 26.4.x. Earn cash in survival, press **B**, buy absurd swords.

| Needs | Version |
|---|---|
| Minecraft | 26.4.1 (26.4 should also load) |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.170.1+26.4.1 |
| Java, to build | JDK 25 |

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

## Install it

1. Run the Fabric installer from fabricmc.net for Minecraft 26.4.1.
2. Put the mod jar **and** the Fabric API jar in `%appdata%\.minecraft\mods`.
3. Start the Fabric profile. For multiplayer, the server and every player need both jars.

## Buy The $1,000,000 Sword right away

1. Create a world with **Allow Commands** on.
2. Run `/money set 1000000`. The counter at the top left should show $1,000,000.
3. Press **B** and click **Buy** on the last card.
4. Right-click for the money beam. Sneak and right-click for the lightning storm.

## Commands

| Command | Who | Does |
|---|---|---|
| `/shop` | everyone | opens the shop (or press B, or right-click a Sword Shop block) |
| `/sell`, `/sell all` | everyone | sells the held stack, or all sellable items |
| `/money` | everyone | shows your balance |
| `/money add <amount> [players]` | operators | adds money (negative removes it) |
| `/money set <amount> [players]` | operators | sets the balance |
| `/deathmatch` | everyone | shows the time left or how many are fighting |
| `/deathmatch start [minutes]` | operators | starts (or restarts) the shopping clock |
| `/deathmatch now` | operators | goes straight to the arena, even alone |
| `/deathmatch stop` | operators | ends it and sends everyone home |
| `/swordshop open` | operators | opens the shop |
| `/swordshop give <sword>` | operators | gives a sword for free |
| `/swordshop reload` | operators | reloads the config |

## Deathmatch

1. **Shopping:** the clock starts by itself in each world and shows at the top of the screen. It runs only while somebody is playing, and it is saved with the world. After 30 minutes it waits until at least 2 players are online.
2. **Arena:** everyone alive is moved to a separate arena dimension, healed, and given a 10 second countdown. Nobody can be hurt yet, and the shop is closed.
3. **Fight:** the border shrinks from 100 blocks wide to 6 over 5 minutes. Standing outside it hurts. Sword abilities hit other players here. If the fight drags on for another minute, sudden death slowly damages everyone.
4. **Out:** a player who would die becomes a spectator and keeps all their items. Leaving the game counts as giving up.
5. **Winner:** the last player standing gets $100,000. Ten seconds later everyone returns to where they were, in their old game mode.

It then stays off until an operator runs `/deathmatch start`. Every number is under `deathmatch` in the config. Set `autoStart` to false to start it only by command.

## Swords

| Price | Sword | On hit | Right-click |
|---|---|---|---|
| $10 | Cardboard Twig Sword | silly knockback | tiny hop |
| $100 | Speedy Copper Blade | kills pay double | speed boost |
| $1,000 | TNT Sword | launches the target | explosion that never breaks blocks |
| $10,000 | Storm Blade | lightning on critical hits | strikes up to 6 nearby mobs |
| $50,000 | Void Katana | extra reach | teleport slash |
| $100,000 | Black Hole Sword | flames | pulls mobs in, then a meteor lands |
| $500,000 | Godslayer Greatsword | wide sweep; no Wither or Slowness while held | ground slam |
| $1,000,000 | The $1,000,000 Sword | wide sweep and lightning; same immunity | money beam; sneak for a lightning storm |

## Config

`config/milliondollarswords.json` appears after the first launch. It sets every price, damage value, cooldown and payout, plus the HUD position. Run `/swordshop reload` after editing. Damage, attack speed and reach need a restart, on both the server and the clients.

- `abilitiesAffectPlayers` is off, so abilities ignore other players outside the deathmatch until you turn it on.
- Silk Touch ores pay only the default amount, and instantly breakable blocks pay nothing. Otherwise players could place and re-mine them for endless money.
- Creative mode earns nothing unless `earnInCreative` is true.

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
├── LICENSE
├── build.gradle
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle
```
