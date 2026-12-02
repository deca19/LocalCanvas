package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Verifies the explicit model dependency graph used by the store UI. */
public class ModelDependencyTest {
    @Test
    public void referenceAndPreprocessorDependenciesAreExplicit() {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-deps-" + System.nanoTime());
        ModelManager manager = new ModelManager(root, false);
        assertEquals(java.util.Collections.singletonList("clip-vision-h"),
                manager.requiredDependencyIds("ip-adapter-sd15"));
        assertEquals(java.util.Collections.singletonList("midas-depth-small"),
                manager.requiredDependencyIds("controlnet-sd15-depth"));
        assertEquals(java.util.Collections.singletonList("openpose-lite"),
                manager.requiredDependencyIds("controlnet-sd15-openpose"));
        List<String> unknown = manager.requiredDependencyIds("unknown-model");
        assertTrue(unknown.isEmpty());
        root.delete();
    }

    @Test
    public void installationPlanPlacesMissingDependenciesBeforeParent() {
        File root = new File(System.getProperty("java.io.tmpdir"), "lc-install-plan-" + System.nanoTime());
        ModelManager manager = new ModelManager(root, false);
        ModelManager.Model parent = manager.find("ip-adapter-sd15");
        List<ModelManager.Model> plan = manager.installationPlan(parent.id, parent.type,
                parent.downloadUrl, parent.sha256);
        assertEquals(2, plan.size());
        assertEquals("clip-vision-h", plan.get(0).id);
        assertEquals(parent.id, plan.get(1).id);
        root.delete();
    }
}


