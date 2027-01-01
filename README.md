# MillionDollarSwords

A Fabric mod for Minecraft Java. Earn cash in survival, step on your teleporter pad to visit the floating Sword Hall, buy one of 15 swords from $10 to $1,000,000, then fight a last-player-standing deathmatch in a colosseum with a shrinking border.

## What you need

| | Version | Required? |
|---|---|---|
| Minecraft: Java Edition | 26.4.1 | Yes. 26.4 should also load. Older versions will not work |
| Fabric Loader | 0.20.1 or newer | Yes. This is what loads mods. Forge and NeoForge will not work |
| **Fabric API** | 0.170.1+26.4.1 | **Yes. This is the only other mod you need** |
| Java | 25 or newer | Yes. Most launchers install it for you |

No texture pack, library or gun/animation mod is needed. Swords, models, the Sword Hall and the colosseum are all inside this one jar.

**Playing with friends:** the host or server and **every player** need both the MillionDollarSwords jar and the Fabric API jar, in the same versions.

## Install

1. Get the mod: open this repository's **Actions** tab, click the newest run with a green tick, and download **MillionDollarSwords-jar** under **Artifacts** (you must be signed in to GitHub). Unzip it to get `milliondollarswords-2.0.0.jar`.
2. Get Fabric API for 26.4.1 from [Modrinth](https://modrinth.com/mod/fabric-api).
3. In your launcher, install **Fabric** for Minecraft 26.4.1.
4. Put both jars in the `mods` folder of your Minecraft folder. On Windows that is normally `%appdata%\.minecraft\mods`; some launchers use their own folder. Delete any older MillionDollarSwords jar.
5. Start the Fabric version of 26.4.1.

## Quick test (2 minutes)

Create a new **Survival** world with **Allow Commands** set to **On**. Press **T** to type commands.

1. Look at the top left. You should see a money counter, and at the top of the screen a bar counting down to the deathmatch.
2. Type `/money set 1000000`. The counter changes to `$1,000,000`.
3. Stand on the **teleporter pad** in the purple arches near where you started. After a second and a half you are in the **Sword Hall**. (No pad nearby? Place the one in your inventory, or type `/shop`.)
4. Walk to the big sword in the middle and **right-click it twice**: once for the price, once to buy. The counter drops to `$0`, and you get an announcement, fireworks and the sword. Stand on the pad in the hall to go home.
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

### Sword Hall

| Do this | You should see |
|---|---|
| Join a world for the first time | a Teleporter Pad in your inventory. In a brand new world there is also a pad with purple arches near spawn |
| Place a pad and stand on it | particles, then the Sword Hall |
| Look around | 15 swords spinning on stands, each with its name and price |
| Right-click a sword once | its name, ability and price. Nothing is bought |
| Right-click it again | the sword is bought, or you are told how much more you need |
| Hold right-click on a sword | nothing is bought by accident |
| Right-click a **Sell Counter** (by the entrance) | sells every sellable item you carry |
| Try to break something | nothing breaks, and nobody can be hurt in the hall |
| Stand on the pad in the hall | you are back exactly where you were |

Teleporter Pad recipe: copper, redstone, copper / redstone, iron, redstone / copper, iron, copper.

### Swords

Type the command, then right-click. Summon something to hit with `/summon minecraft:husk ~ ~ ~5`.

| Command | Right-click should |
|---|---|
| `/swordshop give twig_sword` | hop you into the air. Hitting a mob sends it flying |
| `/swordshop give slime_slapper` | launch you into a giant leap with no fall damage |
| `/swordshop give speedy_blade` | give you a speed boost. Kills pay double |
| `/swordshop give venom_fang` | spit a cloud that poisons mobs |
| `/swordshop give tnt_sword` | explode where you aim, without breaking blocks |
| `/swordshop give frost_reaver` | freeze and slow everything around you |
| `/swordshop give storm_blade` | strike up to 6 nearby mobs with lightning (needs a mob nearby) |
| `/swordshop give inferno_cleaver` | breathe a cone of fire (it never burns blocks) |
| `/swordshop give void_katana` | teleport you forward, cutting mobs on the way |
| `/swordshop give soul_reaper` | drain up to 8 mobs and heal you (needs a mob nearby) |
| `/swordshop give black_hole_sword` | pull mobs in, then drop a meteor |
| `/swordshop give tidal_breaker` | send a wave rolling forward |
| `/swordshop give dragon_fang` | fire a twisting beam of dragon fire |
| `/swordshop give godslayer` | slam the ground and throw everything nearby |
| `/swordshop give million_dollar_sword` | fire a beam. **Sneak + right-click** starts a lightning storm |

After each use, the sword's icon shows a cooldown. Press **F5** to see the 3D model in your hand.

### Deathmatch

**Alone:**

1. Type `/deathmatch now`. You are moved to the colosseum for a 10 second countdown.
2. When it says FIGHT, the bar shows the arena getting narrower. Walk to the edge to see the border moving in.
3. Type `/shop`. It should say the shop is closed.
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
| `/shop` | No | takes you to the Sword Hall without a pad |
| `/sell` | No | sells the items in your hand |
| `/sell all` | No | sells every sellable item you carry |
| `/money` | No | shows your balance |
| `/money set <amount> [player]` | Yes | sets a balance |
| `/money add <amount> [player]` | Yes | adds money; a negative amount takes it away |
| `/swordshop give <sword>` | Yes | gives you a sword for free |
| `/swordshop reload` | Yes | reloads the config file |
| `/deathmatch` | No | shows the time left, or how many are still fighting |
| `/deathmatch start [minutes]` | Yes | starts or restarts the clock. 30 minutes if you give no number |
| `/deathmatch now` | Yes | goes straight to the colosseum, even alone |
| `/deathmatch stop` | Yes | ends it and sends everyone home |

## Swords

| Price | Sword | On hit | Right-click |
|---|---|---|---|
| $10 | Cardboard Twig Sword | silly knockback | tiny hop |
| $50 | Slime Slapper | bounces mobs away | giant leap, no fall damage |
| $100 | Speedy Copper Blade | kills pay double | speed boost |
| $500 | Venom Fang | poisons | toxic cloud |
| $1,000 | TNT Sword | launches the target | explosion that never breaks blocks |
| $5,000 | Frost Reaver | slows | freezes everything nearby |
| $10,000 | Storm Blade | lightning on critical hits | strikes up to 6 nearby mobs |
| $25,000 | Inferno Cleaver | burns | cone of fire |
| $50,000 | Void Katana | extra reach | teleport slash |
| $75,000 | Soul Reaper | heals you | drains up to 8 mobs |
| $100,000 | Black Hole Sword | flames | pulls mobs in, then a meteor lands |
| $200,000 | Tidal Breaker | knocks back | rolling tidal wave |
| $300,000 | Dragon Fang | sweeps | beam of dragon fire |
| $500,000 | Godslayer Greatsword | wide sweep; no Wither or Slowness while held | ground slam |
| $1,000,000 | The $1,000,000 Sword | wide sweep and lightning; same immunity | money beam; sneak for a lightning storm |

## How the deathmatch works

1. **Shopping:** the clock starts by itself in each world and shows at the top of the screen. It runs only while somebody is playing, and it is saved with the world. After 30 minutes it waits until at least 2 players are online.
2. **Arena:** everyone alive is moved to a floating colosseum in its own dimension, healed, and given a 10 second countdown. Nobody can be hurt yet, and the shop is closed.
3. **Fight:** the border shrinks from 100 blocks wide to 6 over 5 minutes. Standing outside it hurts. Sword abilities hit other players here. If the fight drags on for another minute, sudden death slowly damages everyone.
4. **Out:** a player who would die becomes a spectator and keeps all their items. Leaving the game counts as giving up.
5. **Winner:** the last player standing gets $100,000. Ten seconds later everyone returns to where they were, in their old game mode.

It then stays off until an operator runs `/deathmatch start`. Every number is under `deathmatch` in the config. Set `autoStart` to false to start it only by command.

## Config

`config/milliondollarswords.json` appears after the first launch. It sets every price, damage value, cooldown and payout, plus the HUD position. Run `/swordshop reload` after editing; the labels in the Sword Hall update too. Damage, attack speed and reach need a restart, on both the server and the clients.

- `abilitiesAffectPlayers` is off, so abilities ignore other players outside the deathmatch until you turn it on.
- Silk Touch ores pay only the default amount, and instantly breakable blocks pay nothing. Otherwise players could place and re-mine them for endless money.
- Creative mode earns nothing unless `earnInCreative` is true.

## If something goes wrong

| Problem | Try this |
|---|---|
| Minecraft says a mod is missing or will not start | Fabric API is missing or for another version. Use the 26.4.1 one |
| Nothing from the mod appears | Check that you started the **Fabric** version of 26.4.1 and that both jars are in the right `mods` folder |
| "Unknown or incomplete command" | That command needs cheats. Turn on Allow Commands, or ask an operator |
| I lost my Teleporter Pad | Craft another one, or type `/shop` |
| A stand in the Sword Hall is empty | Wait a second or two. If it stays empty, leave and come back |
| Friends cannot join | Their jars must match the host's exactly |
| The game crashes | Look in the `crash-reports` folder and open an issue here with the newest file |
| The deathmatch clock is in the way | `/deathmatch stop`, or set `autoStart` to false in the config |

## Tested so far

Every change is built on GitHub and played through automatically in Minecraft 26.4.1. That covers the teleporter pad, all 15 stands, a purchase, a refused purchase, every right-click ability, and a full deathmatch with one real and one simulated player. Sound, on-screen looks and matches with several real people still need testing by hand.

To build the mod yourself or change the code, see [BUILDING.md](BUILDING.md).
