package com.localcanvas.app;

import org.junit.Test;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertTrue;

public class PromptStudioCatalogTest {
    @Test
    public void catalogHasBroadSafeCategoriesAndNoDuplicateTags() {
        int total = 0;
        Set<String> tags = new HashSet<>();
        for (Map.Entry<String, String[]> entry : PromptStudio.CATEGORIES.entrySet()) {
            assertTrue(entry.getKey(), entry.getValue().length >= 6);
            for (String tag : entry.getValue()) {
                assertTrue("empty tag in " + entry.getKey(), tag != null && !tag.trim().isEmpty());
                assertTrue("duplicate tag: " + tag, tags.add(tag));
                total++;
            }
        }
        assertTrue("catalog unexpectedly small", total >= 400);
    }
}
