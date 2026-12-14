---
title: Nerves and memory
chapter: living
icon: slimycircuits:spark_blob
items: slimycircuits:spark_blob, slimycircuits:axon_strip, slimycircuits:fade_gel, slimycircuits:memory_vein, slimycircuits:bit_strip
order: 2
---
# Nerves and memory

The Spark Blob holds a charge that slowly leaks away. Signals at the sides charge it and a signal at the back drains it. Once the charge is full it fires a short pulse out the front and rests before it can charge again.

The Axon Strip passes a strong back signal on as a short pulse out the front, a moment later. A row of strips makes a slow pulse line. Weak signals do not carry.

The Fade Gel follows the back signal. The front rises at once and sinks slowly. Right click sets the fade time, 1, 4 or 12 seconds by default.

The Memory Vein passes the back signal at a strength that grows the more it is used. A signal sent into its front wears the strength back down. It starts at 30 percent.

The Bit Strip is an 8 bit shift register. Each pulse at the back shifts in the bit at the left. A signal at the right loops the top bit back in instead. Right click switches between shift and mutate. In mutate, while the right input is off, the incoming bit is mixed with several bits of the register. The front shows the top four bits as a level.

{{item slimycircuits:spark_blob slimycircuits:axon_strip slimycircuits:fade_gel slimycircuits:memory_vein slimycircuits:bit_strip}}
