package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.util.Arrays;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ControlNetModelSelectorTest {
    @Test public void doesNotSubstituteDifferentControlType() {
        ModelManager.Model canny = new ModelManager.Model("controlnet-sd15-canny", "Canny", "SD 1.x", "", 1, "", null, temp(), ModelManager.AssetType.CONTROLNET);
        assertNull(ControlNetModelSelector.find(Arrays.asList(canny), "depth"));
    }

    @Test public void mapsEngineAliasesToCompatibleModel() {
        ModelManager.Model canny = new ModelManager.Model("controlnet-sd15-canny", "Canny", "SD 1.x", "", 1, "", null, temp(), ModelManager.AssetType.CONTROLNET);
        assertEquals(canny, ControlNetModelSelector.find(Arrays.asList(canny), "lineart"));
    }

    private static File temp() {
        try {
            File f = File.createTempFile("controlnet", ".cn");
            java.nio.file.Files.write(f.toPath(), new byte[]{1});
            f.deleteOnExit();
            return f;
        } catch (Exception e) { throw new AssertionError(e); }
    }
}

