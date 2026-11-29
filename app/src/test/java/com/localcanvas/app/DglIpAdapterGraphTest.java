package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import static org.junit.Assert.assertTrue;

public class DglIpAdapterGraphTest {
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
        String custom = DglIpAdapterGraph.build(model, encoder, adapter, "p", "n", 512, 512, 20, 7, 42, .8f, "euler", "discrete");
        assertTrue(custom.contains("method = \"euler\""));
        assertTrue(custom.contains("scheduler = \"discrete\""));
        model.delete(); encoder.delete(); adapter.delete(); root.delete();
    }
}
