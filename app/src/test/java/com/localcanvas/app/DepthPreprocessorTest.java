package com.localcanvas.app;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DepthPreprocessorTest {
    @Test
    public void acceptsCommonDepthGridSizes() {
        assertEquals(256, DepthPreprocessor.gridSideFor(256 * 256));
        assertEquals(384, DepthPreprocessor.gridSideFor(384 * 384));
    }

    @Test
    public void resolvesStaticAndDynamicNchwInputShapes() {
        assertEquals(256, DepthPreprocessor.inputSideFor(new long[]{1, 3, 256, 256}));
        assertEquals(384, DepthPreprocessor.inputSideFor(new long[]{1, 3, 384, 384}));
        assertEquals(256, DepthPreprocessor.inputSideFor(new long[]{1, 3, -1, -1}));
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsNonSquareDepthOutput() {
        DepthPreprocessor.gridSideFor(256 * 256 + 1);
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsNonRgbDepthInput() {
        DepthPreprocessor.inputSideFor(new long[]{1, 4, 256, 256});
    }
}
