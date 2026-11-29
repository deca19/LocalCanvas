package com.localcanvas.app;

import java.util.Locale;

/** Matches optional dataset sidecar captions to images by normalized basename. */
public final class DatasetCaptionMatcher {
    private DatasetCaptionMatcher() {}

    public static String key(String filename) {
        if (filename == null) return "";
        String name = filename.trim().toLowerCase(Locale.ROOT);
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) name = name.substring(slash + 1);
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    public static String normalize(String text) {
        if (text == null) return "";
        return text.replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").trim();
    }
}

