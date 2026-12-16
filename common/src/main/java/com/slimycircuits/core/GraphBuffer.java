package com.slimycircuits.core;

/** The last few sampled levels of one graph, oldest first. Kept only on the client and never saved. */
public final class GraphBuffer {
    private final int[] data;
    private int head, count;
    /** Index of the last sample taken (game time divided by the sample step), or -1 before the first. */
    public long lastSample = -1;
    /** Game time this graph was last drawn; old graphs are forgotten. */
    public long seen;
    int step;

    public GraphBuffer(int capacity) {
        data = new int[Math.max(1, capacity)];
    }

    public int capacity() {
        return data.length;
    }

    public int size() {
        return count;
    }

    public void push(int v) {
        data[head] = v;
        head = (head + 1) % data.length;
        if (count < data.length) count++;
    }

    /** The i-th sample, 0 being the oldest kept. */
    public int get(int i) {
        if (i < 0 || i >= count) throw new IndexOutOfBoundsException(i);
        return data[Math.floorMod(head - count + i, data.length)];
    }

    /**
     * Brings the buffer up to sample index {@code now}, filling every missed sample with {@code value}. A gap longer
     * than the buffer only refills it once.
     */
    public void advance(long now, int value) {
        if (lastSample >= 0 && now <= lastSample) return;
        long missed = lastSample < 0 ? 1 : Math.min(now - lastSample, data.length);
        for (long i = 0; i < missed; i++) push(value);
        lastSample = now;
    }
}
