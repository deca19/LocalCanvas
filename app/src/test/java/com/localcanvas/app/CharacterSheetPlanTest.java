package com.localcanvas.app;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CharacterSheetPlanTest {
    @Test
    public void createsFourStableIndependentViewPrompts() {
        CharacterStudio.CharacterProfile profile = new CharacterStudio.CharacterProfile(
                "Mina", "long", "silver", "blue", "coat", "smile",
                "standing", "simple background");
        List<String> prompts = CharacterSheetPlan.prompts(profile, "anime style");
        assertEquals(4, prompts.size());
        assertTrue(prompts.get(0).contains("front view"));
        assertTrue(prompts.get(1).contains("side view"));
        assertTrue(prompts.get(2).contains("back view"));
        assertTrue(prompts.get(3).contains("expression sheet"));
        for (String prompt : prompts) {
            assertTrue(prompt.contains("Mina"));
            assertTrue(prompt.contains("anime style"));
        }
    }

    @Test
    public void nullProfileDoesNotCreateAFakeJob() {
        assertTrue(CharacterSheetPlan.prompts(null, "base").isEmpty());
    }
}
