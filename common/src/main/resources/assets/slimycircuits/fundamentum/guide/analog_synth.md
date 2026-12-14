---
title: Timing and shaping
chapter: analog
icon: slimycircuits:snap_gel
items: slimycircuits:echo_blob, slimycircuits:light_sensor, slimycircuits:rate_gel, slimycircuits:drip_oscillator, slimycircuits:snap_gel, slimycircuits:segment_drip
order: 2
---
# Timing and shaping

The Echo Blob repeats the back signal out the front half a second later. A signal at the right stretches the delay. Right click picks a plain echo, feedback that repeats and fades, or distort that rings on in a rough pattern.

The Light Sensor puts out the light level where it sits. Right click switches it to vactrol, which also looks two blocks ahead of its front, rises fast and sinks slowly.

The Rate Gel puts out how fast the back signal is changing. Right click sets the time window, 1, 2 or 5 seconds by default.

The Drip Oscillator runs faster the stronger the back signal is. It pulses out the front once a cycle and ramps up out the right.

The Snap Gel snaps the back level to the nearest step of a set. Right click picks one of four step sets or a crush to 8, 4 or 2 levels. A pulse at either side samples the level and holds it.

Segment Drips placed in a line, each facing into the next, make one chain. A signal turning on at the back of the first one starts it, and a signal still on at the end starts it again. Each segment ramps, holds or steps to its level in turn, and every front in the chain carries that level. A pulse goes out the sides when a segment ends. Right click picks the shape and sneak right click sets the time.

{{item slimycircuits:echo_blob slimycircuits:light_sensor slimycircuits:rate_gel slimycircuits:drip_oscillator slimycircuits:snap_gel slimycircuits:segment_drip}}
