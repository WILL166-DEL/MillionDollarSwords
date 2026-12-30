# MillionDollarSwords

A Fabric mod for Minecraft Java. Earn cash in survival, press **B** to open the Sword Shop, buy swords from $10 to $1,000,000, then fight a last-player-standing deathmatch inside a shrinking border.

## What you need

| | Version | Required? |
|---|---|---|
| Minecraft: Java Edition | 26.4.1 | Yes. 26.4 should also load. Older versions will not work |
| Fabric Loader | 0.20.1 or newer | Yes. This is what loads mods. Forge and NeoForge will not work |
| **Fabric API** | 0.170.1+26.4.1 | **Yes. This is the only other mod you need** |
| Java | 25 or newer | Yes. Most launchers install it for you |

No texture pack, library or gun/animation mod is needed. Swords, models and the arena are all inside this one jar.

**Playing with friends:** the host or server and **every player** need both the MillionDollarSwords jar and the Fabric API jar, in the same versions.

## Install

1. Get the mod: open this repository's **Actions** tab, click the newest run with a green tick, and download **MillionDollarSwords-jar** under **Artifacts** (you must be signed in to GitHub). Unzip it to get `milliondollarswords-1.1.0.jar`.
2. Get Fabric API for 26.4.1 from [Modrinth](https://modrinth.com/mod/fabric-api).
3. In your launcher, install **Fabric** for Minecraft 26.4.1.
4. Put both jars in the `mods` folder of your Minecraft folder. On Windows that is normally `%appdata%\.minecraft\mods`; some launchers use their own folder. Delete any older MillionDollarSwords jar.
5. Start the Fabric version of 26.4.1.

## Quick test (2 minutes)

Create a new **Survival** world with **Allow Commands** set to **On**. Press **T** to type commands.

1. Look at the top left. You should see a money counter, and at the top of the screen a bar counting down to the deathmatch.
2. Type `/money set 1000000`. The counter changes to `$1,000,000`.
3. Press **B**. The Sword Shop opens with eight swords.
4. Click **Buy** on the last one. The counter drops to `$0`, and you get an announcement, fireworks and the sword.
5. Type `/summon minecraft:husk ~ ~ ~8`, aim at it and **right-click**. A beam destroys it and you earn money.

If all five work, the mod is installed correctly.

## Full test checklist

### Money

| Do this | You should see |
|---|---|
| Break a log | about `+$2` |
| Kill a cow | `+$5` |
| Kill a husk or zombie | `+$15` |
| `/give @s minecraft:diamond 2`, hold them, `/sell` | `+$1,000` |
| Take smelted iron out of a furnace | `+$10` for each ingot |
| Complete an advancement | `+$250` or more, so other amounts can look bigger while you unlock these |
| `/gamemode creative`, break a block | nothing: creative earns no money |
| Leave the world and come back | the same balance |

### Shop

| Do this | You should see |
|---|---|
| `/money set 0`, press **B** | red prices, and Buy buttons that cannot be clicked |
| `/money set 100`, press **B** | only the $10 and $100 swords can be bought |
| Click **Sell all loot** | sells every sellable item you carry |
| Craft a Sword Shop block, place it and right-click it | the same shop |

Recipe: planks across the top and bottom rows; gold ingot, iron sword, gold ingot across the middle.

### Swords

Type the command, then right-click. Summon something to hit with `/summon minecraft:husk ~ ~ ~5`.

| Command | Right-click should |
|---|---|
| `/swordshop give twig_sword` | hop you into the air. Hitting a mob sends it flying |
| `/swordshop give speedy_blade` | give you a speed boost. Kills pay double |
| `/swordshop give tnt_sword` | explode where you aim, without breaking blocks |
| `/swordshop give storm_blade` | strike up to 6 nearby mobs with lightning (needs a mob nearby) |
| `/swordshop give void_katana` | teleport you forward, cutting mobs on the way |
| `/swordshop give black_hole_sword` | pull mobs in, then drop a meteor |
| `/swordshop give godslayer` | slam the ground and throw everything nearby |
| `/swordshop give million_dollar_sword` | fire a beam. **Sneak + right-click** starts a lightning storm |

After each use, the sword's icon shows a cooldown. Press **F5** to see the 3D model in your hand.

### Deathmatch

**Alone:**

1. Type `/deathmatch now`. You are moved to the arena for a 10 second countdown.
2. When it says FIGHT, the bar shows the arena getting narrower. Walk to the edge to see the border moving in.
3. Press **B**. The shop should stay closed.
4. Type `/deathmatch stop`. You go back to where you were, in your old game mode.

**With at least one friend:**

1. Type `/deathmatch start 1` for a one minute clock instead of 30.
2. When it runs out, everybody should be moved to the arena.
3. Fight. A player who is knocked out becomes a spectator and keeps their swords.
4. The last one standing gets `$100,000`. Ten seconds later everyone goes home.

## Commands

"Cheats" means Allow Commands is on in your own world, or you are an operator on a server.

| Command | Needs cheats? | What it does |
|---|---|---|
| `/shop` | No | opens the shop, same as pressing B |
| `/sell` | No | sells the items in your hand |
| `/sell all` | No | sells every sellable item you carry |
| `/money` | No | shows your balance |
| `/money set <amount> [player]` | Yes | sets a balance |
| `/money add <amount> [player]` | Yes | adds money; a negative amount takes it away |
| `/swordshop open` | Yes | opens the shop |
| `/swordshop give <sword>` | Yes | gives you a sword for free |
| `/swordshop reload` | Yes | reloads the config file |
| `/deathmatch` | No | shows the time left, or how many are still fighting |
| `/deathmatch start [minutes]` | Yes | starts or restarts the clock. 30 minutes if you give no number |
| `/deathmatch now` | Yes | goes straight to the arena, even alone |
| `/deathmatch stop` | Yes | ends it and sends everyone home |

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

## How the deathmatch works

1. **Shopping:** the clock starts by itself in each world and shows at the top of the screen. It runs only while somebody is playing, and it is saved with the world. After 30 minutes it waits until at least 2 players are online.
2. **Arena:** everyone alive is moved to a separate arena dimension, healed, and given a 10 second countdown. Nobody can be hurt yet, and the shop is closed.
3. **Fight:** the border shrinks from 100 blocks wide to 6 over 5 minutes. Standing outside it hurts. Sword abilities hit other players here. If the fight drags on for another minute, sudden death slowly damages everyone.
4. **Out:** a player who would die becomes a spectator and keeps all their items. Leaving the game counts as giving up.
5. **Winner:** the last player standing gets $100,000. Ten seconds later everyone returns to where they were, in their old game mode.

It then stays off until an operator runs `/deathmatch start`. Every number is under `deathmatch` in the config. Set `autoStart` to false to start it only by command.

## Config

`config/milliondollarswords.json` appears after the first launch. It sets every price, damage value, cooldown and payout, plus the HUD position. Run `/swordshop reload` after editing. Damage, attack speed and reach need a restart, on both the server and the clients.

- `abilitiesAffectPlayers` is off, so abilities ignore other players outside the deathmatch until you turn it on.
- Silk Touch ores pay only the default amount, and instantly breakable blocks pay nothing. Otherwise players could place and re-mine them for endless money.
- Creative mode earns nothing unless `earnInCreative` is true.

## If something goes wrong

| Problem | Try this |
|---|---|
| Minecraft says a mod is missing or will not start | Fabric API is missing or for another version. Use the 26.4.1 one |
| Nothing from the mod appears | Check that you started the **Fabric** version of 26.4.1 and that both jars are in the right `mods` folder |
| "Unknown or incomplete command" | That command needs cheats. Turn on Allow Commands, or ask an operator |
| **B** does nothing | Look for **Open Sword Shop** in Options > Controls > Key Binds and check for a clash. `/shop` always works |
| Friends cannot join | Their jars must match the host's exactly |
| The game crashes | Look in the `crash-reports` folder and open an issue here with the newest file |
| The deathmatch clock is in the way | `/deathmatch stop`, or set `autoStart` to false in the config |

## Tested so far

Every change is built on GitHub and played through automatically in Minecraft 26.4.1. That covers the shop, a purchase, a refused purchase, every right-click ability, and a full deathmatch with one real and one simulated player. Sound, on-screen looks and matches with several real people still need testing by hand.

To build the mod yourself or change the code, see [BUILDING.md](BUILDING.md).
