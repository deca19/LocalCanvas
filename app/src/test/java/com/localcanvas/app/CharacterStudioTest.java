package com.localcanvas.app;

import org.junit.Test;
import org.json.JSONObject;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CharacterStudioTest {
    @Test
    public void profilePersistsReferenceAndLoraBindingsInJson() throws Exception {
        CharacterStudio.CharacterProfile profile = new CharacterStudio.CharacterProfile(
                "Mina", "hero", "long hair", "blue", "green", "coat", "smile", "standing", "street",
                "/files/reference.png", "mina_lora", 0.65f, 1234L,
                "greets", "Jin", 0.1f, 0.2f, 0.7f, 0.8f);

        JSONObject json = profile.toJson();
        assertEquals("/files/reference.png", json.getString("refImagePath"));
        assertEquals("mina_lora", json.getString("linkedLoraId"));
        assertEquals(0.65, json.getDouble("loraWeight"), 0.0001);
        assertEquals(1234L, json.getLong("fixedSeed"));
        assertEquals(0.1, json.getDouble("regionX"), 0.0001);
    }

    @Test
    public void promptIncludesActionTarget() {
        CharacterStudio.CharacterProfile profile = new CharacterStudio.CharacterProfile(
                "Mina", "", "", "", "", "", "", "", "", "", "", 0.8f, -1L,
                "greets", "Jin", 0.5f, 0.5f, 0.4f, 0.8f);
        assertTrue(profile.prompt().contains("greets toward Jin"));
    }

    @Test
    public void regionValuesAreClampedToSafeBounds() {
        CharacterStudio.CharacterProfile profile = new CharacterStudio.CharacterProfile(
                "Mina", "", "", "", "", "", "", "", "", "", "", 0.8f, -1L,
                "", "", -1f, 2f, 0f, 3f);
        assertEquals(0f, profile.regionX, 0.0001);
        assertEquals(1f, profile.regionY, 0.0001);
        assertEquals(0.05f, profile.regionW, 0.0001);
        assertEquals(1f, profile.regionH, 0.0001);
    }
}

