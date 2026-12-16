package com.slimycircuits.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Graph sampling and joining, and the goggles' nearest-label pick. */
class DisplayTest {
    @Test
    void bufferKeepsNewestInOrder() {
        GraphBuffer b = new GraphBuffer(3);
        for (int v = 1; v <= 5; v++) b.push(v);
        assertEquals(3, b.size());
        assertEquals(3, b.get(0));
        assertEquals(5, b.get(2));
        assertThrows(IndexOutOfBoundsException.class, () -> b.get(3));
    }

    @Test
    void bufferFillsMissedSamplesOnce() {
        GraphBuffer b = new GraphBuffer(4);
        b.advance(10, 7);
        assertEquals(1, b.size());
        b.advance(10, 9);
        assertEquals(1, b.size(), "the same sample index adds nothing");
        b.advance(12, 2);
        assertEquals(3, b.size());
        assertEquals(2, b.get(2));
        b.advance(1000, 5);
        assertEquals(4, b.size());
        for (int i = 0; i < 4; i++) assertEquals(5, b.get(i));
    }

    @Test
    void cellsJoinIntoOneGraph() {
        // middle-bottom panel of a 3 wide, 2 tall wall
        assertArrayEquals(new int[] {1, 0, 3, 2}, Graph.cell(1, 1, 0, 1, 8));
        // a lone panel
        assertArrayEquals(new int[] {0, 0, 1, 1}, Graph.cell(0, 0, 0, 0, 8));
    }

    @Test
    void longRunsSplitAtTheCap() {
        // nine panels in a row with a cap of eight: the first eight join, the ninth stands alone
        assertArrayEquals(new int[] {0, 0, 8, 1}, Graph.cell(0, 8, 0, 0, 8));
        assertArrayEquals(new int[] {7, 0, 8, 1}, Graph.cell(7, 1, 0, 0, 8));
        assertArrayEquals(new int[] {0, 0, 1, 1}, Graph.cell(8, 0, 0, 0, 8));
    }

    @Test
    void rowsStayInsideTheFrame() {
        assertEquals(13, Graph.row(0, 16));
        assertEquals(3, Graph.row(15, 16));
        assertEquals(3, Graph.row(99, 16));
        assertTrue(Graph.row(7, 32) > Graph.row(8, 32));
    }

    @Test
    void labelsPickTheNearest() {
        List<Integer> d = new ArrayList<>();
        for (int i = 300; i > 0; i--) d.add(i);
        List<Integer> near = Nearest.pick(d, v -> v, 128);
        assertEquals(128, near.size());
        assertEquals(1, near.get(0));
        assertEquals(128, near.get(127));
        assertEquals(3, Nearest.pick(List.of(5, 1, 3), v -> v, 128).size());
    }
}
