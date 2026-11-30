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
        ModelManager.Model depth = manager.find("midas-depth-small");
        ModelManager.Model pose = manager.find("openpose-lite");
        assertEquals(4265146304L, sd15.expectedBytes);
        assertEquals("6ce0161689b3853acaa03779ec93eafe75a02f4ced659bee03f50797806fa2fa", sd15.sha256);
        assertEquals(44642768L, ipa.expectedBytes);
        assertEquals("289b45f16d043d0bf542e45831f971dcdaabe18b656f11e86d9dfba7e9ee3369", ipa.sha256);
        assertEquals(2528373448L, vision.expectedBytes);
        assertEquals("6ca9667da1ca9e0b0f75e46bb030f7e011f44f86cbfb8d5a36590fcd7507b030", vision.sha256);
        assertEquals(66389153L, depth.expectedBytes);
        assertEquals("a97c4f93e8066900cb3874048071c8bc2442ff28c844e4aee2b48bc8ecf2861d", depth.sha256);
        assertEquals(ModelManager.AssetType.PREPROCESSOR, depth.type);
        assertEquals(8339040L, pose.expectedBytes);
        assertEquals("669e786bbc8add5f9153747d0d122a0468d86391b38813401e0bb2203210bb7d", pose.sha256);
        assertEquals(ModelManager.AssetType.PREPROCESSOR, pose.type);
        assertEquals("openpose-lite.tflite", pose.file.getName());
        assertEquals("midas-depth-small.onnx", depth.file.getName());
        root.delete();
    }

    @Test public void catalogIncludesVerifiedSd15ControlNetFiles() {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-controlnet-catalog-" + System.nanoTime());
        ModelManager manager = new ModelManager(root, false);
        String[][] expected = {
                {"controlnet-sd15-canny", "9ed3a7f834aca0d2b26f9c7f186b3ee29465de1d13e152459e8c9cbb25a0c0bc"},
                {"controlnet-sd15-lineart", "de4f699573813c5ad07091fe1ad4097ddc957c22e313187caa885c82e3b6a85b"},
                {"controlnet-sd15-openpose", "b25b1125e870275550b2a7de289056cb3c236c01c293bd5ba883657b1c006e3e"},
                {"controlnet-sd15-softedge", "8d85c42195534f6cb2c8c194630446d5fee754b0cfd1aef46c900bd6c38974b3"},
                {"controlnet-sd15-scribble", "46be9cc44d61ed0a0bed0b34746541c1b274e7194f2262dca7671048562bdfa1"},
                {"controlnet-sd15-depth", "dc7050b6b43d09158d076a3fefd0c8334aa94dabec009260850ad0bda31bdd69"}
        };
        for (String[] item : expected) {
            ModelManager.Model model = manager.find(item[0]);
            org.junit.Assert.assertNotNull(item[0], model);
            assertEquals(722598642L, model.expectedBytes);
            assertEquals(item[1], model.sha256);
            org.junit.Assert.assertTrue(model.downloadUrl.startsWith("https://huggingface.co/"));
            org.junit.Assert.assertEquals(ModelManager.AssetType.CONTROLNET, model.type);
        }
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
