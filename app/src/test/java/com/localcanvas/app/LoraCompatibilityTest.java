package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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

    @Test public void comparesLoraFilesByHashOnlyWhenSizesMatch() throws Exception {
        File dir = Files.createTempDirectory("lc-lora-duplicate").toFile();
        File same = new File(dir, "same.safetensors");
        File copy = new File(dir, "copy.safetensors");
        File other = new File(dir, "other.safetensors");
        Files.write(same.toPath(), "lora-data".getBytes(StandardCharsets.UTF_8));
        Files.write(copy.toPath(), "lora-data".getBytes(StandardCharsets.UTF_8));
        Files.write(other.toPath(), "different".getBytes(StandardCharsets.UTF_8));
        assertTrue(LoraManager.sameContent(same, copy));
        assertFalse(LoraManager.sameContent(same, other));
        same.delete(); copy.delete(); other.delete(); dir.delete();
    }
}

