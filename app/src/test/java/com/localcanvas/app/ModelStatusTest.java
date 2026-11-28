package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.assertEquals;

public class ModelStatusTest {
    @Test public void distinguishesUninstalledAndStructurallyValidModel() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-status-" + System.nanoTime());
        ModelManager manager = new ModelManager(root, false);
        ModelManager.Model model = manager.find("sd15");
        assertEquals(ModelManager.ModelStatus.UNINSTALLED, manager.inspect(model));
        File f = model.file;
        String json = "{\"x\":{\"dtype\":\"F32\",\"shape\":[1],\"data_offsets\":[0,4]}}";
        byte[] h = json.getBytes(StandardCharsets.UTF_8);
        try (FileOutputStream out = new FileOutputStream(f)) {
            long length = h.length;
            for (int i = 0; i < 8; i++) out.write((int) ((length >>> (8 * i)) & 255));
            out.write(h); out.write(new byte[]{0, 0, 0, 0});
        }
        assertEquals(ModelManager.ModelStatus.READY, manager.inspect(model));
        f.delete(); root.delete();
    }
}

