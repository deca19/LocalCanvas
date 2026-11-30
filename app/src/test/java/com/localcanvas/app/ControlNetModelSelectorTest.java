package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.util.Arrays;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertEquals;

public class ControlNetModelSelectorTest {
    @Test public void doesNotSubstituteDifferentControlType() {
        ModelManager.Model canny = new ModelManager.Model("controlnet-sd15-canny", "Canny", "SD 1.x", "", 1, "", null, temp(), ModelManager.AssetType.CONTROLNET);
        assertNull(ControlNetModelSelector.find(Arrays.asList(canny), "depth"));
    }

    @Test public void doesNotSubstituteCannyForLineart() {
        ModelManager.Model canny = new ModelManager.Model("controlnet-sd15-canny", "Canny", "SD 1.x", "", 1, "", null, temp(), ModelManager.AssetType.CONTROLNET);
        assertNull(ControlNetModelSelector.find(Arrays.asList(canny), "lineart"));
    }

    @Test public void prefersExactCatalogFamily() {
        ModelManager.Model canny = new ModelManager.Model("controlnet-sd15-canny", "Canny", "SD 1.x", "", 1, "", null, temp(), ModelManager.AssetType.CONTROLNET);
        ModelManager.Model lineart = new ModelManager.Model("controlnet-sd15-lineart", "Lineart", "SD 1.x", "", 1, "", null, temp(), ModelManager.AssetType.CONTROLNET);
        assertEquals(lineart, ControlNetModelSelector.find(Arrays.asList(canny, lineart), "lineart"));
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

