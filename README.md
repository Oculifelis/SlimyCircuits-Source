# Slimy Circuits

Redstone that sticks to floors, walls and ceilings. Paste, sticky repeaters, sticky comparators and small logic parts lie flat on any face of a block, and several can share one block space.

The mod id is `slimycircuits`. It runs on Forge 1.20.1 and on NeoForge 1.21.1, 26.1.2, 26.2 and 26.3.

## Requirements

[Fundamentum](https://www.curseforge.com/projects/1765941) 2.0.0 or newer is required.

## Pack files

Data packs can change:

- Every recipe and advancement.
- Part timings and sensor ranges, in `data/slimycircuits/circuit_timings.json`.
- Slabs that may not cover paste, in the block tag `slimycircuits:excluded_slab_covers`.
- Mobs the Proximity Sensor and Gel Pressure Pad ignore, in the entity tags `slimycircuits:proximity_ignores` and `slimycircuits:pressure_pad_ignores`.
- Sounds Sculk Paste hears, in the game event tag `slimycircuits:sculk_paste_hears`.
- Items that seal and unseal a part, in the item tags `slimycircuits:seals` and `slimycircuits:unseals`.

Resource packs can change the paste color for each signal strength in `assets/slimycircuits/paste_tint.json`, and every texture and guide page.

## Items

Wiring:

- Redstone Paste
- Sticky Repeater
- Sticky Comparator

Logic gates and switches:

- AND Gate, OR Gate, XOR Gate, NAND Gate, NOR Gate, XNOR Gate, NOT Gate
- R-S Flip-Flop
- Rotary Switch
- Fast Repeater, Slow Repeater

Timing, sensing and wireless:

- Redstone Clock, Advanced Redstone Clock
- Rain Detector, Thunder Detector
- Wireless Transmitter, Wireless Receiver
- Timer, Pulse Former, Toggle Latch, Counter, Multiplexer, Synchronizer, Randomizer

More logic and timing:

- Decoder, Sequencer, State Cell, Jelly Jar
- Combination Pad
- Crossover
- Pager

Sensors:

- Fill Sensor, Calendar, Block Detector, Proximity Sensor, Gel Pressure Pad, Drop Sensor, Glance Sensor, Sculk Paste

Seeing signals:

- Number Display, Tiny Lamp, Signal Graph Panel
- Glow Paste, Ghost Paste
- Signal Meter
- Paste Probe, Signal Goggles

Helpers:

- Paste Crawler, a small tame slime that carries items along paste trails

Analog and living parts:

- Slow Ooze, Triple Ooze, Gap Gel, Spark Blob, Axon Strip, Fade Gel, Bit Strip, Lichen Tile, Memory Vein
- Beat Mixer, Beat Follower, Boing Gel, Switchable Gate
- Encoder, Analog Math Part, Echo Blob, Split Gel, Light Sensor Part
- Ripple Skin, Bounce Blob, Firefly Gel, Gloop Hunt, Benjo Blob, Rate Gel, Drip Oscillator, Snap Gel, Segment Drip

Full blocks:

- Hold Switch
- Mix Block
- Galton Gel

Right click a placed part to change its setting, and sneak right click to step back. Every item has a tooltip. A slab placed on paste or a part covers it and is solid, on a floor, wall or ceiling. Honeycomb seals a part so only its owner can change it, and an axe unseals it.

## Guide

The Fundamentum guide (G key) has a page for every part and full block, with face pinouts, settings, data pack files and credits.

## Settings

The settings screen opens from the Config button in the mod list. Client options are glow, high contrast, the placement preview and its opacity, and the Signal Goggles range. Server options are the setting readout and caps on Ripple Skin and Lichen Tile patch sizes. Glow is on by default.

The settings can turn off these groups, each by its key. They are logic_parts, living_parts, analog_parts, wave_parts, sensor_parts, timing_parts, display_parts, full_blocks, paste_variants, paste_probe, signal_goggles, paste_crawler, jade_compat and wthit_compat. Everything is on by default. Turning off a family needs a restart, and its parts are removed from saved worlds.

## For other mods

`com.slimycircuits.core.Circuits.addStrongSource(...)` adds a check that can stop paste from taking strong power from a block, for blocks whose sides can be switched off.

## Credits

- Made by Oculifelis.
- The gate, clock, detector, repeater, switch and wireless parts follow the [Gates](https://github.com/se7kn8/gates) mod by se7kn8 (MIT license).
- Many of the analog and living parts are inspired by the modules of Nonlinearcircuits.

## License

See `LICENSE` and `CREDITS.md`.
