package com.localcanvas.app;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ControlNetBindingSetTest {
    @Test public void roundTripsBindingsAndRejectsAmbiguousNativeSelection() throws Exception {
        ControlNetBindingSet set = new ControlNetBindingSet();
        set.add(new ControlNetBindingSet.Binding("canny", "/models/canny.gguf", "canny", "/tmp/a.png", 0.8f));
        set.add(new ControlNetBindingSet.Binding("depth", "/models/depth.gguf", "depth", "/tmp/b.png", 0.5f));
        ControlNetBindingSet restored = ControlNetBindingSet.fromJson(new JSONObject(set.toJson().toString()));
        assertEquals(2, restored.list().size());
        assertThrows(IllegalStateException.class, restored::activeForCurrentEngine);
    }

    @Test public void oneBindingCanBeSelectedForCurrentAbi() {
        ControlNetBindingSet set = new ControlNetBindingSet();
        set.add(new ControlNetBindingSet.Binding("openpose", "/models/pose.gguf", "openpose", "", 1f));
        assertEquals("openpose", set.activeForCurrentEngine().type);
    }
}
