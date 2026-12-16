---
title: Circuit parts
chapter: circuits
icon: slimycircuits:timer
items: slimycircuits:timer, slimycircuits:pulse_former, slimycircuits:toggle_latch, slimycircuits:counter, slimycircuits:multiplexer, slimycircuits:synchronizer, slimycircuits:randomizer
order: 6
---
# Circuit parts

Right click a part with an empty hand to change its setting. Sneak right click steps most settings back.

The Timer gives a 2 tick pulse at the end of each period. Right click sets the period to 1, 2, 5, 10, 20, 30 or 60 seconds. A powered back pauses it and resets the count.

The Pulse Former gives a 2 tick pulse when the back turns on. Right click cycles through rising edge, falling edge and stretch. In stretch mode each rising edge starts the pulse timer again. Sneak right click sets the pulse length. The Toggle Latch flips its output each time the back turns on, and a powered side forces it off.

The Counter counts up on each signal at the left and down on each signal at the right, from 0 to 15. It is on while the count is at least its target, which right click sets from 1 to 15. The studs on top show the count, and the tall one marks the target.

The Multiplexer copies the left input while the back is off and the right input while the back is on. The Synchronizer gives one 2 tick pulse after the left, right and back have all been on together. It rearms once all three are off.

The Randomizer picks on or off with equal chance each time the back turns on, and holds that until the next time.

{{item slimycircuits:timer slimycircuits:pulse_former slimycircuits:toggle_latch slimycircuits:counter slimycircuits:multiplexer slimycircuits:synchronizer slimycircuits:randomizer}}
