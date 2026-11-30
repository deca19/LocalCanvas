package com.localcanvas.app;

import java.util.List;
import java.util.Locale;

/** Selects only an installed ControlNet compatible with the requested mode. */
public final class ControlNetModelSelector {
    private ControlNetModelSelector() {}

    public static ModelManager.Model find(List<ModelManager.Model> models, String mode) {
        if (models == null || mode == null) return null;
        String wanted = canonical(mode);
        for (ModelManager.Model model : models) {
            if (model == null || !model.isInstalled()) continue;
            String id = canonical(model.id);
            String name = canonical(model.name);
            // Prefer and require the requested preprocessor/model family. A
            // Canny checkpoint must never silently stand in for Lineart or
            // SoftEdge now that the catalog contains those exact files.
            if (id.contains(wanted) || name.contains(wanted)) return model;
        }
        return null;
    }

    static String canonical(String value) {
        String s = value == null ? "" : value.toLowerCase(Locale.US);
        return s.replace('-', '_').replace(' ', '_');
    }
}

