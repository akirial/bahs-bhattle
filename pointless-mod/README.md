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

## Starting a run

All three mods are on from the start. The first time someone joins the world in survival, everything switches on
by itself (`autoStart`), so nobody needs commands: it works in singleplayer without cheats too. Players in creative
or spectator are left alone, so you can film. The commands below need an operator.

## Voice lines

Nobody is told what the mod does. Instead, the first time each thing happens to a player, a goofy voice tells them
(only they hear it, at full volume wherever they are, on the Voice/Speech slider), with a big title card:

| When | Line |
| --- | --- |
| Your lungs first run low | "Ope! Hey! Don't forget to breathe! It's E. You press E. Every few seconds. Forever." |
| You first die from not breathing | "Wow. You forgot to breathe. ...Incredible." |
| Your laces first come undone | "Uh oh! Your shoe's untied! Crouch, look down, and hold G! ...Before you trip." |
| Your first trip | "Oof! That must have hurt." |
| You first shrink onto a crafting table | (sped-up chipmunk voice) "Whoa! Why are you so tiny? Build it out of real blocks, then jump in the middle to grab it!" |

While the breathing line plays your air stops draining, and the first trip waits until the laces line is done, so
nobody dies mid-sentence. Each line only plays once per player (saved with the world).

- `/pointless voice <players> <line>`: play a line right now, for a retake (`breathe`, `forgot`, `laces`, `trip`, `tiny`).
- `/pointless resetvoice [players]`: they hear every line again the next time it happens.
- In `config/perftweaks.json`: `voiceLines` (off = title cards when each mod switches on instead), `voiceVolume`,
  `introGraceSeconds` (how long breathing and the first trip wait; raise it if you record longer lines).

**Use your own voice.** The lines are placeholder text-to-speech. To replace them, record your own, save each as an
OGG file (Audacity: File > Export > Export as OGG, mono is best) and put them in the jar under
`assets/perftweaks/sounds/voice/` with the same names: `breathe.ogg`, `forgot.ogg`, `laces.ogg`, `trip.ogg`,
`tiny.ogg`. A jar is a zip file: open it with 7-Zip (or rename it to `.zip`), drag the new files in, and give
everyone the new jar. A resource pack with the same paths works too.
To change the words and keep a robot voice, edit and run `tools/make_voice_lines.py` (instructions at the top of
the file; it can use a goofy guy's voice or a cheerful lady's).

## Filming: the host's controls

### Bringing the mods in one at a time (optional)

By default everything is on from the start. To bring them in one at a time instead, set `lacesAfterMinutes` and
`tinyCraftingAfterMinutes` in `config/perftweaks.json` (for example 10 and 20). Then:

- The run starts with breathing, and the others switch on by themselves after that many minutes of play. A boss
  bar counts down to "Something new in 4:12" without saying what (it turns red for the last 30 seconds and ticks
  for the last 5). `countdownBar` hides it, `countdownNamesNextMod` makes it say which mod is next.
- The clock only counts while someone is playing in survival and nothing is paused, so it stops when everyone logs
  off between filming days. It is saved with the world.
- `/pointless start`: start the run yourself (needed if `autoStart` is off).
- `/pointless skip`: switch the next mod on right now (for a perfect moment). The countdown carries on from there.
- `/pointless stopclock`: stop the timer. Stages then only change with `/pointless stage`.
- `/pointless` on its own shows the stage, how long has been played, and when the next mod arrives.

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
