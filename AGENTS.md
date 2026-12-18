# PlanetCraft Extension Mod — Project Guide (`AGENTS.md`)

Rebuilt 2026-12-18 from the old guide after the original folder was cleared; the status lines may be a little behind.

## Focus & Purpose
This repository is **one custom NeoForge `1.21.1` mod — `planetcraft`** (`com.mark.planetcraft`), built to extend the **PlanetCraft ATM10** modpack. The pack is the CurseForge instance `~/Documents/curseforge/minecraft/Instances/planetcrafters-tech` (the mods are the JARs in its `mods/`).

The mod integrates with the pack's core mods instead of reinventing tech, storage or endgame materials:
- **Mekanism**: Scanner Satellites (T1–T4) use Energy Cubes (`basic` → `ultimate`) and mirror their FE tiers. Launch Pad and Warp Pads use NeoForge FE (`Capabilities.EnergyStorage.BLOCK`). Space Suit parts use `mekanism:basic_chemical_tank` and `mekanism:basic_control_circuit`.
  - **MekaSuit**: a full MekaSuit satisfies Oxygen, Thermal and Gravity (T3 & T4) checks. Radiation needs Mekanism's Radiation Shielding Unit on all 4 pieces.
  - **Radiation**: irradiated planets emit real Mekanism radiation (`PlanetRadiation`: a source follows each survival player, 5 Sv/h on T3, 20 Sv/h on T4). The full Space Suit with radiation module registers as 100% shielding (on the chestplate). Potion effects are only the fallback when Mekanism radiation is disabled.
- **Allthemodium**: the Universal Warp Pad needs `allthemodium:vibranium_ingot` and `allthemodium:unobtainium_ingot`.
- **Extended Crafting**: 19 ore singularities at 10,000 items each. `planetcraft:black_hole` is crafted in the 9×9 table (`data/planetcraft/recipe/black_hole.json`) from 16 ore singularities, AE2 singularities, all ATM ore blocks and `extendedcrafting:ultimate_singularity`.
- **Quarries & automation** (RFTools Builder, Mekanism Digital Miner, AE2, Create): planets are finite (`< 16k` T1, `64k` T2, `128k` T3, `256k` T4 blocks wide), seed-defined, with destructible terrain and enriched ore pools meant to be strip-mined and automated.
- **FTB Quests**: all quests were deleted 2026-12-18 and are to be rewritten. They live in the instance's `config/ftbquests/quests/`, not in this repo.

## Roadmap (`todo.md`)
It holds the open ideas and tasks. **Read it** before making changes or choosing what to build next, and **update it** in the same work: remove what a change finished, adjust what it affected, add follow-ups.

## Harvesting & Planetary Storage
- **Planetary Harvester T1** docks in a **Harvester Launcher**; an adjacent **Launch Interface** (control screen + AE2 node) picks the planet from a Planet Data Card and burns 1 uranium ingot (`c:ingots/uranium`) per flight. T1 planets only; 1 s per light-year. Mines 16 columns (one row of a chunk) into the ME network.
- **T2** (5×5 Extended Crafting): T1 and T2 planets, a whole chunk per flight, burns 1000 mB + 100 mB per LY of `mekanism:fissile_fuel` from the ME network (Applied Mekanistics chemical cell). 2 s per LY, 2 min cooldown (stored on the item).
- **T3** (7×7, Black Hole in the middle): T1–T3 planets, a square of 16×16 chunks per flight, burns 1000 mB + 20 mB per LY of `mekanismgenerators:fusion_fuel`; 4 s per LY, 5 min cooldown. The square is collected over several ticks, each chunk straight into ME storage; if storage is full the remainder waits in the launcher and collecting pauses. Ungenerated chunks are calculated on background threads, generated ones dug on the server thread. Chunks are never deleted.
- A broken launcher keeps waiting cargo inside the dropped item.
- The Launch Interface takes fuel type and planet limit from the docked harvester (`HarvesterType`). Fuel the docked harvester cannot burn (or all fuel while none is docked) is moved into ME storage.
- Planet chunks are a pure function of the seed (`PlanetChunkGenerator.computeChunk`); ungenerated chunks are harvested by calculation, generated ones dug for real. Columns follow `HarvestPattern`; mined state is two counters per planet: columns (T1/T2 spiral) and chunk places of the 16×16 squares (T3 spiral). Each skips what the other took.
- **T4** (9×9: 5 Black Holes, 4 T3 harvesters, 16 antimatter pellets): any tier, takes the whole planet and **destroys** it. 9,000 mB `mekanism:antimatter` from the ME network, no flight time, 30 min cooldown. Two clicks on the Launch Interface, never repeats. Refuses while a player or the launcher is on the planet, or without a rack with cells on the network. A black hole above the launcher (`HarvesterLauncherRenderer`) eats the harvester, then the yield streams out over 10 minutes.
  - The yield is an estimate: 4,096 sampled chunks scaled to the planet (`PlanetSurvey`), minus what was already harvested. It goes straight into the racks (AE2 would charge power per item).
  - `PlanetDestroyer`: listed in `PlanetSavedData`'s destroyed planets (off the star map, never scanned or generated again), dimension closed and folder deleted.
- **Planetary Storage Rack** takes only AE2 spatial cells, which hold nothing and only add capacity (2³ = 35e9, 16³ = 650e9, 128³ = 10e12 items). Each rack keeps its own `BigInteger` store (by UUID); AE2 adds up the racks of one network into its pool. Items left on cells from before move into the rack they are put in. A cell cannot be taken out while the pool would not fit without it; if it can, the items its rack no longer holds move to the other racks. A broken rack keeps its cells and items like a shulker box. Each cell draws 50 AE/t; without power or a channel the rack takes nothing.
- Planned later: infinite storage.
- The Industrial Foregoing Ore Laser Base cannot be crafted (recipe override in `data/industrialforegoing/recipe/`); planets are the ore source.
- The RFTools Builder quarry is slowed: `quarryBaseSpeed = 1`, `quarryInfusionSpeedFactor = 2` in the instance's `config/rftoolsbuilder-server.toml`.
- Landforms (`PlanetArchetype.terrain()`, `PlanetTerrain`): Shattered Asteroid = floating islands over the void, Crystal World = rolling ground with amethyst spires, Singularity Frontier = terraced plateaus over the void with rifts and its own sky (`SingularitySky`, dimension type `planet_void`). Others are solid ground. (0, 0) is always solid. Over the void there is no bedrock and no fluid. Frontier plateaus are ~135–235 blocks thick, so its dimension reaches down to y=-256 (`Style.minY/depth` must match `planet_void.json`).
- Allthemodium-family ores exist **only** on T3 (rare) and T4 planets; their biome modifiers are overridden with `neoforge:none`.

## Distances & Travel
- Scans, scan FE, the star map, warp costs and harvester flight time are measured from the planet the block stands on (`PlanetConfig.Origin`; Overworld and other dimensions = 0,0), at least 100 LY.
- Warping costs 250 FE per LY, including the trip back to the Overworld.
- A planet's tier, name and terrain derive from its distance to the Overworld, never from the observer.
- Harvesters are removed from a launcher only by sneak + right-click with an empty hand.

## Status (2026-12-18)
- Tested in game (user confirmed 2026-12-13): T1, T2, T3 and T4 harvesters, launcher, interface, rack pool total, asteroid islands, crystal spires, Mekanism radiation, the thicker Frontier mantle, the Frontier sky with Complementary shaders, the disabled Ore Laser Base, the slowed RFTools quarry, the black hole animation.
- **Untested:** breaking and replacing a filled rack, the cell removal lock, the rack's fill bar, offline state and cell power draw, moving old cell contents into a rack.
- The user tests in batches: list what is untested here.
- Productive Bees, ModularBees, Mystical Agriculture, Agradditions (2026-12-13), Advanced Peripherals and CC: Tweaked (2026-12-14) were removed from the pack.
- The old Prism instance, the Modrinth pack and the old git history (with AllTheMods quests) were deleted 2026-12-18. This repo started fresh from the mod source; the CurseForge instance is the only pack.
- Do not publish AllTheMods quest texts (All Rights Reserved); new quests must be original.

## Build & Auto-Deploy
```bash
./gradlew build
```
- Compiles `build/libs/planetcraft-0.2.0.jar` and runs `:deployToPack`, copying it into the CurseForge instance's `mods/`.
- AE2 and Mekanism compile jars are read from that same `mods/` folder (see `build.gradle`).
- Do not run `./gradlew build` while the game is running: it replaces the loaded JAR.

### Auto-deploy (required)
At the end of every task that changed the mod, run this from the repo root, without asking:
```bash
scripts/deploy-when-closed.sh
```
It returns at once, waits in the background until the game is closed, then builds (at once if the game is not running). The result goes to `.deploy.log` and a desktop notification. Do not say the mod is deployed until the log confirms it.
