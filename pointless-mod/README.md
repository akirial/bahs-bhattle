# Pointless Mod (disguised as "Performance Tweaks")

A Fabric mod for Minecraft **26.4** with three pointless mechanics that stack up:

1. **Press E to breathe.** Your lungs drain; press E (which still opens your inventory) or you pass out.
   Every breath blows you up like a balloon: chest out, cheeks puffed, arms floating, then the air comes out
   like a let-go balloon. The emptier your lungs were, the bigger the gasp, and now and then a mega breath spins
   you round on the spot. Everyone can see it. Breathing waits while the pause menu,
   chat or settings are open (not your inventory, or you could hide in it).
2. **Shoelaces.** Your laces come untied and drag on the ground. You trip, drop things and face-plant until you
   crouch, look down at your shoes and hold **G**. Walk into someone with untied laces and you step on them.
3. **Tiny crafting.** Using a crafting table shrinks you onto it, and you build the recipe for real. Right-click one
   of the nine squares drawn on the table to put one item there: a block becomes a solid mini block that fits exactly
   in that square (one plank = one mini plank block), and anything else (sticks, ingots) lies flat in it. Click the
   side of a mini block to build next to it, the way normal building works; build in your own square and you get
   lifted on top. Left-click a square to break it and get the item back. Whatever your build makes right now floats
   in the sky over the table as a big spinning hologram with its name above it, and changes as you build (stone
   shovel, then hoe, then pickaxe...). Stand in the middle square (it sparkles) and jump to grab it and grow back. The 2x2 grid in your inventory still works normally
   (set `tinyCraftingInInventory` to shrink you onto the block you stand on there too).

Plus **shoes**: everyone starts in basic shoes and picks a pair from a menu. Every pair has real 3D laces:
criss-cross up the front, a bow when tied, and two floppy strings that hang down and drag along the floor when
they come undone. Zombies, skeletons, piglins and illagers walk around in random shoes too (some with their laces
undone), and killing one drops the pair it had on. The hyped pairs are joke look-alikes of famous sneakers, with
names one letter off and no real logos.

| Pair | Where from | Quirk |
| --- | --- | --- |
| Clean Kicks, Chunk Taylors, Vams Old Skools, Boardroom Oxfords | Start menu (basic) | Each has its own untie and tie speed |
| Air Farce 1s, Abidas Superstars, New Valance 990s | Mobs (uncommon) | Air Farce 1s get creased when you faceplant. New Valance: you only ever stumble |
| Timberlards, Hair Max 97s | Mobs (rare) | Timberlards barely come loose. Hair Max: 8% faster |
| Yeety Boost 350s, Honkers (clown shoes) | Mobs (epic) | Yeetys: breath lasts 25% longer. Honkers: laces 3x worse, every trip honks |
| Air Geordan 1s | Mobs (legendary, about 1 mob in 100), always from bosses | Jump 20% higher |

## Install

Everyone (server and all players) needs Minecraft 26.4, Fabric Loader 0.20.1+, Fabric API and Java 25.
Put `performance-tweaks-1.0.0.jar` from `build/libs/` in the `mods` folder on the server and on every player's game.
It shows up in the mod list as "Performance Tweaks: Small client and server optimisations."

## Filming: the host's controls

Nothing happens until you start it (unless `autoStart` is on). The commands need an operator. Players in creative or spectator are left alone,
so you can film.

### The run clock ("beat Minecraft, but...")

- `/pointless start`: starts the run. Breathing switches on now, shoelaces after 10 minutes of play, tiny crafting
  after 20. A boss bar counts down to "Something new in 4:12" without saying what (it turns red for the last 30
  seconds and ticks for the last 5).
- The clock only counts while someone is playing in survival and nothing is paused, so it stops when everyone logs
  off between filming days. It is saved with the world.
- `/pointless skip`: switch the next mod on right now (for a perfect moment). The countdown carries on from there.
- `/pointless stopclock`: stop the timer. Stages then only change with `/pointless stage`.
- `/pointless` on its own shows the stage, how long has been played, and when the next mod arrives.

In `config/perftweaks.json`: `lacesAfterMinutes`, `tinyCraftingAfterMinutes`, `countdownBar` (show the bar),
`countdownNamesNextMod` (the bar says which mod is next), and `autoStart`. With `autoStart` on, the run starts by
itself the first time someone joins the world in survival, so no commands are needed (singleplayer without cheats,
or a friend hosting).

### By hand

- `/pointless stage 1`: breathing starts, and the shoe menu opens for everyone.
- `/pointless stage 2`: shoelaces.
- `/pointless stage 3`: tiny crafting.
- `/pointless stage 0`: everything off.
- `/pointless pause`: pause/unpause everything.
- `/pointless untie [players]`: untie someone's laces right now.
- `/pointless shoes [players]`: reopen the shoe menu.
- `/pointless giveshoe <players> <pair>`: hand out a pair (e.g. `geordans`).
- `/pointless dressmob <mobs> <pair> [untied]`: put a pair on mobs, e.g. `/pointless dressmob @e[type=zombie,distance=..5] geordans` to film a zombie in the grails.
- `/pointless awards`: the end-of-video awards ceremony (Professional Breather, Clumsiest Player, Tiny Chef...).
- `/pointless resetstats`, `/pointless reload`.

To skip the night, everyone in bed must press E together on "BREATHE!", three times in a row.

Settings (timings, drop chances, when the shoe menu opens) are in `config/perftweaks.json`.
The stage, everyone's shoes and stats are saved in the world folder as `perftweaks.json`.

## Building

```
JAVA_HOME=/path/to/jdk-25 ./gradlew build
```

`tools/gen_textures.py` regenerates the shoe icons and textures (needs Python with Pillow).
