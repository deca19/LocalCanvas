package com.localcanvas.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builds a deterministic four-view character-sheet plan.
 * Each view is an independent queued generation request; this class does not
 * claim that the diffusion engine can render independent regions in one pass.
 */
public final class CharacterSheetPlan {
    public enum View {
        FRONT("front view, full body, neutral standing pose"),
        SIDE("side view, full body, neutral standing pose"),
        BACK("back view, full body, neutral standing pose"),
        EXPRESSIONS("character expression sheet, multiple facial expressions, head and shoulders")
        ;

        final String prompt;
        View(String prompt) { this.prompt = prompt; }
    }

    private CharacterSheetPlan() {}

    /** Returns the four prompts in stable view order for queue submission. */
    public static List<String> prompts(CharacterStudio.CharacterProfile profile, String basePrompt) {
        if (profile == null) return Collections.emptyList();
        String common = join(basePrompt, profile.prompt());
        List<String> result = new ArrayList<>(View.values().length);
        for (View view : View.values()) result.add(join(common, view.prompt));
        return result;
    }

    private static String join(String first, String second) {
        String a = first == null ? "" : first.trim();
        String b = second == null ? "" : second.trim();
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + ", " + b;
    }
}
