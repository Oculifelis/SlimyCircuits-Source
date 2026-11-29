---
title: Routing signals
chapter: circuits
icon: minecraft:redstone
order: 2
---
# Routing signals

Paste carries a signal from 0 to 15 and loses one strength for each space travelled. Two trails join where their arms meet at the shared edge, in the same plane, around an inside corner and around an outside corner.

An outside corner does not join when the corner block is a full solid block. Surfaces in the same space keep separate strength unless their arms connect.

Trails take power from levers, torches, buttons, repeaters, comparators and powered blocks touching an arm. They power the block at the end of an arm and the block they sit on.

A floor trail joins vanilla dust only where an arm points at the dust. Wall and ceiling trails never join dust. The whole network is solved from zero once per tick, so loops cannot hold themselves on.
