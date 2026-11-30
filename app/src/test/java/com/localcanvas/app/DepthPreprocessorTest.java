package com.localcanvas.app;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DepthPreprocessorTest {
    @Test
    public void acceptsCommonDepthGridSizes() {
        assertEquals(256, DepthPreprocessor.gridSideFor(256 * 256));
        assertEquals(384, DepthPreprocessor.gridSideFor(384 * 384));
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsNonSquareDepthOutput() {
        DepthPreprocessor.gridSideFor(256 * 256 + 1);
    }
}
