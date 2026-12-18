# PlanetCraft ATM10 — Mid-Game Roadmap & Ideas (`todo.md`)

> Design notes for bridging **early space exploration** (T1–T2 Satellites, basic Space Suit, early Mekanism/AE2) and **endgame** (`planetcraft:black_hole` with 10k singularities, Ultimate Singularity, and Allthemodium/Vibranium/Unobtainium ores).

---

## 1. Planet Terrain & Sky

All tiers, gravity rules, suit protection, the planet archetypes with their resources, the special landforms and the Singularity Frontier sky are in the game. Follow-ups:
- [ ] **Tune after longer play** (all checked in game): island spacing, rift width, plateau thickness, spire density and ore richness.
- [ ] **Tune planet radiation** after longer play: 5 Sv/h (T3) and 20 Sv/h (T4) are first guesses, and the dose stays with an unshielded player for hours after leaving.

---

## Harvesters
- [ ] **Tune the T3 harvester** after longer play: flight time (4 s per LY), cooldown (5 min).
- [ ] **Tune the T4 harvester** after testing: 10 minutes of payout, the black hole animation, antimatter cost.
- [ ] **T4 quest** in the planetary exploration chapter.
- [ ] **Infinite storage** (the next step after the T4).

## Multiplayer
- [ ] **Test on a dedicated server** before friends join: the `planetcraft` mod has only run in singleplayer. Remove client-only mods (Sodium, Iris and the like) from the server copy.
- [ ] **Watch server load**: every visited planet is loaded again at server start and stays loaded (`PlanetEvents.onServerStarted`); load them on demand if that gets slow.

---

## 2. Mass-Mining & Singularity Prep (Mid-to-Late Bridge)

### Off-World Quarry & Cross-Dimensional Logistics
Since planets are finite (`1,000×1,000` to `256,000×256,000`) and built for strip-mining, the mid-game should naturally guide players into automating off-world extraction before they ever touch 10k singularities:
- [ ] **AE2 Quantum Bridge Integration**:
  - Highlight **Quantum Network Bridges** (`ae2:quantum_ring`, `ae2:quantum_link`, `ae2:quantum_entangled_singularity`) in FTB Quests as the mid-game solution for piping quarry output from planet dimensions straight back to the Overworld ME system.
  - *Bonus*: This naturally teaches players how to craft `ae2:singularity` and `ae2:quantum_entangled_singularity` in mid-game, which later become direct ingredients in `planetcraft:black_hole`.
- [ ] **Quarry Progression Questline (`FTB Quests`)** (the RFTools Builder quest exists):
  - **Early-Mid**: **Mekanism Digital Miner** (targeted Silk Touch ore mining on newly scanned planets).
  - **Mid-Late**: **Quantum Compressor** (`extendedcrafting:compressor`) setup + automated **Mekanism 3×/4×/5× Ore Processing** or **Create Crushing** lines to turn quarry output into 10,000-item singularities.

---

## 3. Mid-Game Orbital / Space Tech Items

### Traversal & Suit Mobility
- [ ] **Thruster / Jetpack Upgrade (`thruster_upgrade`)**
  - **Function**: Installed onto `space_chestplate` (or toggleable keybind), granting controlled vertical thrust / hover for navigating cratered, fractured, or low-gravity planet terrain (including the void gaps between Shattered Asteroid islands and across Singularity Frontier rifts).
  - **Recipe idea**: `mekanism:jetpack` (or Create `copper_backtank` + `blaze_burner`) + `mekanism:alloy_infused` + `powah:capacitor_blazing`.

### Portable Return & Waypoint Tech
- [ ] **Orbital Recall Tether (`orbital_recall_tether`)**
  - **Function**: A rechargeable FE item (or mid-game consumable) that teleports the player back to their bound **Launch Pad** / home dimension without needing to place and power a full `Warp Pad` on-site.
  - **Recipe idea**: `waystones:warp_stone` + `planetcraft:planet_data_card` + `mekanism:advanced_energy_cube` + `ender_pearl`.

### Planetary Outpost Infrastructure
- [ ] **Atmospheric Dome Generator (`atmospheric_dome`)**
  - **Function**: A placed machine that consumes continuous FE to project a configurable radius (e.g., 16–32 block bubble) of breathable air and safe temperature—allowing players to build quarry bases, AE2 terminals, and power setups on hostile planets without wearing a full suit the entire time.
  - **Recipe idea**: `planetcraft:oxygen_upgrade` + `planetcraft:thermal_upgrade` + `mekanism:ultimate_control_circuit` + `ae2:spatial_pylon` / glass framing.
- [ ] **Orbital Chunk Anchor / Relay (Optional)**
  - **Function**: A themed mid-game chunk-loader (or FTB Chunks quest milestone) designed specifically for keeping off-world RFTools Builders / Digital Miners / AE2 Quantum Bridges active while the player is back at their main base.
31:- **Planetary Harvester T3** (7×7 Extended Crafting, Black Hole in the middle): T1–T3 planets, a square of 16×16 chunks per flight (the rest of it if some was taken), burns 1000 mB + 20 mB per LY of D-T fuel (`mekanismgenerators:fusion_fuel`); a flight takes 4 s per light-year, then 5 minutes of cooldown. After landing the square is collected over several ticks (status "Unloading the square"), each chunk going straight into ME storage; if storage cannot take one, its remainder waits in the launcher and collecting pauses. Ungenerated chunks are calculated on background threads, generated ones dug on the server thread. Chunks are never deleted (builds and hand-mined blocks would be lost or paid twice).
33:- The Launch Interface takes fuel type and planet limit from the docked harvester (`HarvesterType`). Fuel-slot contents the docked harvester cannot burn, or all of them while none is docked, are moved into ME storage.
38:- **Planetary Storage Rack** takes only AE2 spatial cells, which hold nothing and only add capacity (2³ = 35e9, 16³ = 650e9, 128³ = 10e12 items). Each rack keeps its own `BigInteger` store (by UUID); AE2 adds up the racks of one network, so they form that network's pool (the rack screen shows its total; cells show only the capacity they add). Items left on cells from before move into the rack they are put in. A cell cannot be taken out while the pool would not fit without it; if it can, the items its rack no longer holds move to the other racks. A broken rack keeps its cells and items, like a shulker box (also by hand, in creative and in explosions), so its share moves with it to another network. Each cell draws 50 AE/t; without power or a channel the rack mounts and takes nothing.
53:- **Also tested in game** (user confirmed 2026-12-13): asteroid islands, crystal spires, Mekanism radiation on irradiated planets, the thicker Singularity Frontier mantle. T4 harvester tested in game 2026-12-13 (yield arrives, planet deleted and off the star map). **Untested:** the redone black hole animation, the rack screen's pool total, breaking and replacing a filled rack, the cell removal lock, the rack's fill bar, offline state and cell power draw, moving old cell contents into a rack.
---

## Pack & Publishing
- [ ] **Rewrite the quests** (all deleted 2026-12-18) with original chapters and texts, then publish the pack. The old ones were AllTheMods content (All Rights Reserved).
- [ ] **New pack export through CurseForge** (manifest, mods not bundled): build it from the CurseForge instance `planetcrafters-tech`.
- [ ] **GitHub**: publish this repo (the mod only). It has a fresh history, so no old quests are in it. Pick a license first (`LICENSE` is the NeoForge template).
