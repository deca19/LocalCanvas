package com.localcanvas.app;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LoraCompatibilityTest {
    @Test public void acceptsMatchingArchitectures() {
        assertTrue(LoraManager.isCompatible("SD 1.5", "SD 1.x"));
        assertTrue(LoraManager.isCompatible("SDXL", "SDXL derivative"));
        assertTrue(LoraManager.isCompatible("FLUX", "DiT/FLUX"));
    }

    @Test public void rejectsMismatchedOrUnknownArchitectures() {
        assertFalse(LoraManager.isCompatible("SDXL", "SD 1.x"));
        assertFalse(LoraManager.isCompatible("FLUX", "SDXL"));
        assertFalse(LoraManager.isCompatible("custom", "SDXL"));
        assertFalse(LoraManager.isCompatible("SD 1.5", ""));
    }
}

