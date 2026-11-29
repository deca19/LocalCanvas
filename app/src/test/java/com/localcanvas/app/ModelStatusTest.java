package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.assertEquals;

public class ModelStatusTest {
    @Test public void catalogUsesVerifiedRemoteSizesAndHashes() {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-catalog-" + System.nanoTime());
        ModelManager manager = new ModelManager(root, false);
        ModelManager.Model sd15 = manager.find("sd15");
        ModelManager.Model ipa = manager.find("ip-adapter-sd15");
        ModelManager.Model vision = manager.find("clip-vision-h");
        assertEquals(4265146304L, sd15.expectedBytes);
        assertEquals("6ce0161689b3853acaa03779ec93eafe75a02f4ced659bee03f50797806fa2fa", sd15.sha256);
        assertEquals(44642768L, ipa.expectedBytes);
        assertEquals("289b45f16d043d0bf542e45831f971dcdaabe18b656f11e86d9dfba7e9ee3369", ipa.sha256);
        assertEquals(2528373448L, vision.expectedBytes);
        assertEquals("6ca9667da1ca9e0b0f75e46bb030f7e011f44f86cbfb8d5a36590fcd7507b030", vision.sha256);
        root.delete();
    }

    @Test public void distinguishesUninstalledAndStructurallyValidModel() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-status-" + System.nanoTime());
        ModelManager manager = new ModelManager(root, false);
        ModelManager.Model model = new ModelManager.Model("fixture", "Fixture", "SD 1.x", "test",
                0, null, null, new File(root, "fixture.model"), ModelManager.AssetType.CHECKPOINT);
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

