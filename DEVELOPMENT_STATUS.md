package com.localcanvas.app;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class PosePreprocessorLayoutTest {
    @Test
    public void acceptsNhwcOpenPoseHeatmaps() {
        PosePreprocessor.Layout layout = PosePreprocessor.Layout.from(new int[]{1, 32, 32, 19});
        assertEquals(32, layout.height);
        assertEquals(32, layout.width);
        assertEquals(19, layout.channels);
        assertEquals(32 * 32 * 19 - 1, layout.index(18, 31, 31));
    }

    @Test
    public void acceptsNchwOpenPoseHeatmaps() {
        PosePreprocessor.Layout layout = PosePreprocessor.Layout.from(new int[]{1, 19, 32, 32});
        assertEquals(32, layout.height);
        assertEquals(32, layout.width);
        assertEquals(19, layout.channels);
        assertEquals(18 * 32 * 32 + 31 * 32 + 31, layout.index(18, 31, 31));
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsMissingKeypointChannels() {
        PosePreprocessor.Layout.from(new int[]{1, 17, 32, 32});
    }
}
