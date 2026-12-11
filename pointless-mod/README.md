# Pointless Mod (disguised as "Performance Tweaks")

A Fabric mod for Minecraft **26.4** with three pointless mechanics that stack up:

1. **Press E to breathe.** Your lungs drain; press E (which still opens your inventory) or you pass out.
   Every breath makes your chest puff up like a balloon and wobble back down. Everyone can see it.
2. **Shoelaces.** Your laces come untied and drag on the ground. You trip, drop things and face-plant until you
   crouch, look down at your shoes and hold **G**. Walk into someone with untied laces and you step on them.
3. **Tiny crafting.** Using a crafting table shrinks you onto it. Walk the 3x3 grid, right-click squares to place
   ingredients, then jump into the result in the middle to grow back. The 2x2 inventory grid shrinks you onto
   the block you are standing on.

Plus **shoes**: a pick-your-shoes menu, 12 pairs drawn in 3D on every player, and mobs that drop rare pairs.

| Pair | Where from | Quirk |
| --- | --- | --- |
| Clean Kicks, Zoomies, Boardroom Oxfords, Steel Stompers, Socks & Sandals, Tassel Loafers | Start menu | Each has its own untie and tie speed |
| Foam Clogs, Googly Slippers | Mob drop (uncommon) | Clogs: breath lasts longer. Slippers: you only stumble |
| Flame Skaters, Yeehaws | Mob drop (rare) | Yeehaws barely come loose |
| Honkers (clown shoes) | Mob drop (epic) | Laces 3x worse, every trip honks |
| Sky Dunkers (high-tops) | Mob drop (legendary), always from bosses | Jump 20% higher |

## Install

Everyone (server and all players) needs Minecraft 26.4, Fabric Loader 0.20.1+, Fabric API and Java 25.
Put `performance-tweaks-1.0.0.jar` from `build/libs/` in the `mods` folder on the server and on every player's game.
It shows up in the mod list as "Performance Tweaks: Small client and server optimisations."

## Filming: the host's controls

Nothing happens until you start it. You need to be an operator. Players in creative or spectator are left alone,
so you can film.

- `/pointless stage 1`: breathing starts, and the shoe menu opens for everyone.
- `/pointless stage 2`: shoelaces.
- `/pointless stage 3`: tiny crafting.
- `/pointless stage 0`: everything off.
- `/pointless pause`: pause/unpause everything.
- `/pointless untie [players]`: untie someone's laces right now.
- `/pointless shoes [players]`: reopen the shoe menu.
- `/pointless giveshoe <players> <pair>`: hand out a pair (e.g. `sky_dunkers`).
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
