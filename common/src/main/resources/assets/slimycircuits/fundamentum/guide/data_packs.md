---
title: Data pack files
chapter: reference
icon: minecraft:writable_book
order: 3
---
# Data pack files

Data packs can change how every part behaves without touching the mod.

- `data/slimycircuits/circuit_timings.json` sets every timing and tuning list. That covers clock periods, delays, Ooze loop times, fade times, spark and axon limits, gate lists, mix weights, Snap Gel step sets, Galton peg rows and more. Right click steps through each list in file order.
- `data/slimycircuits/tags/block/excluded_slab_covers.json` lists slabs that cannot cover a circuit. It ships empty. On Forge 1.20.1 the folder is `tags/blocks/`.
- The recipe and advancement folders hold every recipe and its unlock.
- `assets/slimycircuits/paste_tint.json` in a resource pack sets the trail color for each strength and can turn on the strength dots.

Changes apply after `/reload`. A part saved on a step that no longer exists wraps into the new list.
