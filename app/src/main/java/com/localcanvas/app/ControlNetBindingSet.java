package com.localcanvas.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persistable multi-ControlNet configuration. The current JNI ABI consumes one
 * control model/image per generation, so callers must explicitly select one
 * binding before enqueueing rather than silently pretending to apply all.
 */
public final class ControlNetBindingSet {
    public static final class Binding {
        public final String type;
        public final String modelPath;
        public final String preprocessor;
        public final String inputPath;
        public final float strength;
        public final boolean enabled;
        public final float guidanceStart;
        public final float guidanceEnd;
        public final int resolution;

        public Binding(String type, String modelPath, String preprocessor, String inputPath, float strength) {
            this(type, modelPath, preprocessor, inputPath, strength, true, 0f, 1f, 512);
        }

        public Binding(String type, String modelPath, String preprocessor, String inputPath, float strength,
                       boolean enabled, float guidanceStart, float guidanceEnd, int resolution) {
            if (type == null || type.trim().isEmpty()) throw new IllegalArgumentException("ControlNet 유형이 비어 있습니다.");
            if (modelPath == null || modelPath.trim().isEmpty()) throw new IllegalArgumentException("ControlNet 모델 경로가 비어 있습니다.");
            if (!Float.isFinite(strength) || strength < 0f || strength > 2f) throw new IllegalArgumentException("ControlNet 강도는 0~2 범위여야 합니다.");
            if (!Float.isFinite(guidanceStart) || !Float.isFinite(guidanceEnd) || guidanceStart < 0f || guidanceEnd > 1f || guidanceStart > guidanceEnd) throw new IllegalArgumentException("Guidance 구간이 올바르지 않습니다.");
            if (resolution < 64 || resolution > 2048 || resolution % 8 != 0) throw new IllegalArgumentException("ControlNet 해상도는 64~2048 사이 8의 배수여야 합니다.");
            this.type = type.trim();
            this.modelPath = modelPath.trim();
            this.preprocessor = preprocessor == null ? "none" : preprocessor.trim();
            this.inputPath = inputPath == null ? "" : inputPath.trim();
            this.strength = strength;
            this.enabled = enabled;
            this.guidanceStart = guidanceStart;
            this.guidanceEnd = guidanceEnd;
            this.resolution = resolution;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("type", type).put("modelPath", modelPath).put("preprocessor", preprocessor)
                    .put("inputPath", inputPath).put("strength", strength);
            o.put("enabled", enabled).put("guidanceStart", guidanceStart)
                    .put("guidanceEnd", guidanceEnd).put("resolution", resolution);
            return o;
        }

        static Binding fromJson(JSONObject o) {
            return new Binding(o.optString("type"), o.optString("modelPath"),
                    o.optString("preprocessor", "none"), o.optString("inputPath", ""),
                    (float) o.optDouble("strength", 0.8), o.optBoolean("enabled", true),
                    (float) o.optDouble("guidanceStart", 0), (float) o.optDouble("guidanceEnd", 1),
                    o.optInt("resolution", 512));
        }
    }

    private final List<Binding> bindings = new ArrayList<>();

    public void add(Binding binding) {
        if (binding == null) throw new IllegalArgumentException("ControlNet 항목이 null입니다.");
        if (bindings.size() >= 8) throw new IllegalArgumentException("한 세트에는 최대 8개까지 등록할 수 있습니다.");
        bindings.add(binding);
    }

    public void remove(int index) { bindings.remove(index); }
    public List<Binding> list() { return Collections.unmodifiableList(bindings); }
    public boolean isEmpty() { return bindings.isEmpty(); }

    /** The present JNI contract can apply exactly one binding to one job. */
    public Binding activeForCurrentEngine() {
        if (bindings.size() != 1) {
            throw new IllegalStateException(bindings.isEmpty()
                    ? "ControlNet 항목이 없습니다."
                    : "현재 네이티브 ABI는 한 생성에 ControlNet 하나만 지원합니다.");
        }
        return bindings.get(0);
    }

    public JSONObject toJson() throws JSONException {
        JSONArray a = new JSONArray();
        for (Binding b : bindings) a.put(b.toJson());
        return new JSONObject().put("schemaVersion", 1).put("bindings", a);
    }

    public static ControlNetBindingSet fromJson(JSONObject root) {
        ControlNetBindingSet set = new ControlNetBindingSet();
        JSONArray a = root == null ? null : root.optJSONArray("bindings");
        if (a == null) return set;
        for (int i = 0; i < a.length(); i++) {
            try { set.add(Binding.fromJson(a.getJSONObject(i))); }
            catch (Exception ignored) { /* skip corrupt entries, preserve valid configuration */ }
        }
        return set;
    }
}
