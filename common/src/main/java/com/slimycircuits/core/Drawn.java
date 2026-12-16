package com.slimycircuits.core;

import java.util.List;

/** A block entity whose look is a list of {@link Mesh} quads, drawn by the shared circuit renderer. */
public interface Drawn {
    List<Mesh.Quad> quads();
}
