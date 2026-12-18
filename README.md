# PlanetCraft

A NeoForge 1.21.1 mod that adds seed-defined planets of limited size. Scan for them from a Launch Pad, suit up, warp over and strip-mine them.

**Status:** beta (0.1.2).

## Features

- **Seed-defined planets.** Each world seed has its own galaxy. Planets differ in terrain, temperature, atmosphere, gravity and ore mix, and ores from installed mods are included.
- **Scanning.** A Launch Pad charges a Scanner Satellite with FE and launches it to discover planets. An optional Probe Sonde also scans underground materials.
- **Warping.** Bind a Planet Data Card to use a Warp Pad, or build the endgame Universal Warp Pad to reach any scanned planet.
- **Survival hazards.** Missing oxygen, extreme heat or cold, heavy gravity and radiation all need protection.

## Planet tiers

| Tier | Width (blocks) | Gravity | What it does without protection |
|------|----------------|---------|---------------------------------|
| T1 | 1,000 to 15,000 | Low | No penalty, and no fall damage |
| T2 | 64,000 | Normal | No penalty |
| T3 | 128,000 | Heavy | Slowness and Hunger |
| T4 | 256,000 | Crushing | Slowness and steady damage |

Oxygen, temperature and radiation hazards depend on the planet type. Creative and Spectator modes ignore all hazards.

## Getting started

1. Craft a **Launch Pad** and power it with FE.
2. Insert a **Scanner Satellite** (and optionally a **Probe Sonde**), then launch it from the star map. Both are used up by a successful launch.
3. Insert a **Planet Data Card** and bind it to a discovered planet.
4. Craft a **Space Suit** and the upgrades the destination needs.
5. Right-click a powered **Warp Pad** with the card, then right-click again to warp. Set up a way home before you go: a second Warp Pad bound to the Overworld.

Satellites come in four tiers, with a maximum range of 600, 1,200, 2,400 and 4,800 light-years. Probes scan 10, 20, 40 or 80 blocks deep.

## Space Suit

Wear all four pieces, then right-click an upgrade while wearing the chestplate to install it.

| Upgrade | Protects against |
|---------|------------------|
| Oxygen Module | Unbreathable atmosphere |
| Thermal Regulator | Extreme heat and cold |
| Gravitational Stabilizer T1 | T3 gravity |
| Gravitational Stabilizer T2 | T3 and T4 gravity |
| Radiation Shielding | Irradiated planets |

A full Mekanism **MekaSuit** covers oxygen, temperature and gravity. For radiation, install a Radiation Shielding Unit in all four pieces.

## Commands

| Command | Effect |
|---------|--------|
| `/planet info` | Describe the planet you are on |
| `/planet scan <gx> <gz>` | Describe the planet at a galaxy sector |
| `/planet list` | List visited planets |
| `/planet home` | Return to the Overworld |
| `/planet tp <gx> <gz>` | Teleport to a sector (operators only) |

## Requirements

- Minecraft 1.21.1 with NeoForge 21.1.266 or newer
- Java 21
- [Mekanism](https://www.curseforge.com/minecraft/mc-mods/mekanism)
- Allthemodium
- AllTheOres
- Extended Crafting
- Applied Energistics 2
- Advanced AE
- Powah

## Building

```bash
./gradlew build
```

The JAR is written to `build/libs/`.

## License

MIT, see [LICENSE](LICENSE). The project started from the NeoForge MDK, whose notice is in [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt).
