package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import static org.junit.Assert.assertTrue;

public class DglIpAdapterGraphTest {
    @Test public void sd1FamilyGuardRejectsUnsupportedModelFamilies() {
        assertTrue(DglIpAdapterGraph.supportsSd1Family("SD 1.x"));
        assertTrue(DglIpAdapterGraph.supportsSd1Family("SD 1.5"));
        assertTrue(!DglIpAdapterGraph.supportsSd1Family("SDXL"));
        assertTrue(!DglIpAdapterGraph.supportsSd1Family("DiT/FLUX"));
        assertTrue(!DglIpAdapterGraph.supportsSd1Family(null));
    }

    @Test public void graphUsesNamedImageInputAndEscapesPromptData() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-dgl-" + System.nanoTime());
        assertTrue(root.mkdirs());
        File model = new File(root, "model.safetensors");
        File encoder = new File(root, "encoder.safetensors");
        File adapter = new File(root, "adapter.safetensors");
        assertTrue(model.createNewFile()); assertTrue(encoder.createNewFile()); assertTrue(adapter.createNewFile());
        String graph = DglIpAdapterGraph.build(model, encoder, adapter, "a\\b\"c\nnext", "bad", 512, 512, 20, 7, 42, .8f);
        assertTrue(graph.contains("fn main(image)"));
        assertTrue(graph.contains("encode_vision(vision, image"));
        assertTrue(graph.contains("a\\\\b\\\"c\\nnext"));
        assertTrue(graph.contains("make_rng(\"cpu\", seed = seed)"));
        assertTrue(!graph.contains("make_rng(\"cuda\", seed = seed)"));
        String custom = DglIpAdapterGraph.build(model, encoder, adapter, "p", "n", 512, 512, 20, 7, 42, .8f, "euler", "discrete");
        assertTrue(custom.contains("method = \"euler\""));
        assertTrue(custom.contains("scheduler = \"discrete\""));
        File control = new File(root, "control.safetensors");
        assertTrue(control.createNewFile());
        String combined = DglIpAdapterGraph.buildWithControl(model, encoder, adapter, control, "canny",
                "p", "n", 512, 512, 20, 7, 42, .8f, .7f, "euler", "discrete");
        assertTrue(combined.contains("fn main(image, control_image)"));
        assertTrue(combined.contains("controlnet::load(control_path, family = \"sd1\")"));
        assertTrue(combined.contains("controlnet::apply(positive"));
        assertTrue(combined.contains("ip_adapter::apply"));
        assertTrue(combined.contains("scheduler = \"discrete\""));
        assertTrue(combined.contains("method = \"euler\""));
        assertTrue(!combined.contains("scheduler = scheduler"));
        assertTrue(!combined.contains("method = method"));
        control.delete();
        model.delete(); encoder.delete(); adapter.delete(); root.delete();
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonFiniteSingleReferenceStrength() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-dgl-nan-" + System.nanoTime());
        assertTrue(root.mkdirs());
        File model = new File(root, "model.safetensors");
        File encoder = new File(root, "encoder.safetensors");
        File adapter = new File(root, "adapter.safetensors");
        assertTrue(model.createNewFile()); assertTrue(encoder.createNewFile()); assertTrue(adapter.createNewFile());
        try {
            DglIpAdapterGraph.build(model, encoder, adapter, "p", "n", 512, 512, 20, 7f, 42L,
                    Float.NaN, "euler", "discrete");
        } finally {
            model.delete(); encoder.delete(); adapter.delete(); root.delete();
        }
    }

    @Test public void multiReferenceGraphUsesIndependentNamedInputs() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-dgl-multi-" + System.nanoTime());
        assertTrue(root.mkdirs());
        File model = new File(root, "model.safetensors");
        File encoder = new File(root, "encoder.safetensors");
        File adapter = new File(root, "adapter.safetensors");
        assertTrue(model.createNewFile()); assertTrue(encoder.createNewFile()); assertTrue(adapter.createNewFile());
        String graph = DglIpAdapterGraph.buildWithReferences(model, encoder, adapter, 3,
                "scene", "bad", 512, 512, 20, 7, 42, .7f, "euler", "discrete");
        assertTrue(graph.contains("fn main(image0, image1, image2)"));
        assertTrue(graph.contains("encode_vision(vision, image0"));
        assertTrue(graph.contains("encode_vision(vision, image1"));
        assertTrue(graph.contains("encode_vision(vision, image2"));
        assertTrue(graph.contains("positive = ip_adapter::apply(positive"));
        assertTrue(graph.contains("negative = ip_adapter::apply(negative"));
        String weighted = DglIpAdapterGraph.buildWithReferences(model, encoder, adapter, 3,
                "scene", "bad", 512, 512, 20, 7, 42, new float[]{.2f, 0.8f, 1.4f},
                "euler", "discrete");
        assertTrue(weighted.contains("strength = 0.2"));
        assertTrue(weighted.contains("strength = 0.8"));
        assertTrue(weighted.contains("strength = 1.4"));
        assertTrue(weighted.contains("make_rng(\"cpu\", seed = seed)"));
        try {
            DglIpAdapterGraph.buildWithReferences(model, encoder, adapter, 3,
                    "scene", "bad", 512, 512, 20, 7, 42, new float[]{.2f},
                    "euler", "discrete");
            throw new AssertionError("mismatched per-reference strengths must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        model.delete(); encoder.delete(); adapter.delete(); root.delete();
    }

    @Test public void multiControlGraphUsesIndependentHintsAndModels() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-dgl-control-multi-" + System.nanoTime());
        assertTrue(root.mkdirs());
        File model = new File(root, "model.safetensors");
        File c0 = new File(root, "canny.safetensors");
        File c1 = new File(root, "depth.safetensors");
        assertTrue(model.createNewFile()); assertTrue(c0.createNewFile()); assertTrue(c1.createNewFile());
        String graph = DglIpAdapterGraph.buildWithControls(model, new File[]{c0, c1},
                new String[]{"canny", "depth"}, 512, 512, 20, 7, 42, "scene", "bad",
                new float[]{.8f, .5f}, "euler", "discrete");
        assertTrue(graph.contains("fn main(control_image0, control_image1)"));
        assertTrue(graph.contains("controlnet::load(\""));
        assertTrue(graph.contains("control_image0"));
        assertTrue(graph.contains("control_image1"));
        assertTrue(graph.contains("type = \"canny\""));
        assertTrue(graph.contains("type = \"depth\""));
        assertTrue(graph.contains("make_rng(\"cpu\", seed = seed)"));
        model.delete(); c0.delete(); c1.delete(); root.delete();
    }

    @Test public void referenceAndMultiControlGraphKeepsAllInputsIndependent() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-dgl-combined-" + System.nanoTime());
        assertTrue(root.mkdirs());
        File model = new File(root, "model.safetensors");
        File encoder = new File(root, "encoder.safetensors");
        File adapter = new File(root, "adapter.safetensors");
        File c0 = new File(root, "canny.safetensors");
        File c1 = new File(root, "depth.safetensors");
        assertTrue(model.createNewFile()); assertTrue(encoder.createNewFile());
        assertTrue(adapter.createNewFile()); assertTrue(c0.createNewFile()); assertTrue(c1.createNewFile());
        String graph = DglIpAdapterGraph.buildWithReferencesAndControls(model, encoder, adapter, 2,
                new File[]{c0, c1}, new String[]{"canny", "depth"}, 512, 512, 20, 7, 42,
                "scene", "bad", new float[]{.4f, .8f}, new float[]{.7f, .5f}, "euler", "discrete");
        assertTrue(graph.contains("fn main(image0, image1, control_image0, control_image1)"));
        assertTrue(graph.contains("encode_vision(vision, image0"));
        assertTrue(graph.contains("encode_vision(vision, image1"));
        assertTrue(graph.contains("controlnet::load(\""));
        assertTrue(graph.contains("type = \"canny\""));
        assertTrue(graph.contains("type = \"depth\""));
        assertTrue(graph.contains("strength = 0.4"));
        assertTrue(graph.contains("strength = 0.8"));
        model.delete(); encoder.delete(); adapter.delete(); c0.delete(); c1.delete(); root.delete();
    }
}
