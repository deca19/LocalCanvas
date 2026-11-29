package com.localcanvas.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class ControlNetPreprocessorRegistryTest {
    @Test public void depthAndPoseRequireRealVisionModels() {
        assertEquals("midas-depth-small", ControlNetPreprocessorRegistry.forMode("depth").modelId);
        assertEquals("openpose-body-pth", ControlNetPreprocessorRegistry.forMode("openpose").modelId);
        assertTrue(ControlNetPreprocessorRegistry.missingModelMessage("depth").contains("proxy는 사용하지 않습니다"));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void depthPreviewNeverFallsBackToLuminanceProxy() {
        ImageEditProcessor.controlPreview(null, "depth");
    }
}


