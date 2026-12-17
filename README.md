Vampirism (vampires only fork)
==============================

A stripped-down fork of [Vampirism](https://github.com/TeamLapen/Vampirism) by TeamLapen for Minecraft 1.21.1 (NeoForge).

- Only vampires. No hunters, factions, levels, skills, mobs, structures, biome or villages.
- You only become a vampire through `/vampirism make [players]` (`/vampirism cure [players]` to undo).
- Blood replaces hunger. Food refills blood, and so do bites and Blood Bottles.
- Vampires get +2 hearts, +1 attack damage and heal from blood. No sun damage.
- Hold the bite key (V) on a player (from any side) to slowly drain their XP into you, gaining blood as it flows.
  Bite mobs to drink their blood (and a little XP). Mobs drained dry die.
- When your blood is full, extra blood fills glass bottles in your inventory into Blood Bottles.
- Mob blood amounts are a data map: `data/vampirism/data_maps/entity_type/entity_blood.json`.

Build: JDK 21, then `./gradlew build`. The jar lands in `build/libs`.

Code is LGPL-3.0 (see CODE_LICENSE). Textures and sounds are from Vampirism under its asset licence.
