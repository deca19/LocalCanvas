package com.localcanvas.app;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Describes real secondary vision models required by depth and pose ControlNet. */
public final class ControlNetPreprocessorRegistry {
    public static final class Spec {
        public final String mode, modelId, runtime, memoryClass;
        Spec(String m, String id, String r, String mem) { mode = m; modelId = id; runtime = r; memoryClass = mem; }
    }
    private static final List<Spec> SPECS = Collections.unmodifiableList(Arrays.asList(
            new Spec("depth", "midas-depth-small", "ONNX Runtime CPU / NNAPI", "~180 MB peak at 512px"),
            new Spec("openpose", "openpose-body-pth", "PyTorch/PTH weights; Android runtime not bundled", "~260 MB peak at 512px")
    ));
    private ControlNetPreprocessorRegistry() {}
    public static List<Spec> all() { return SPECS; }
    public static Spec forMode(String mode) {
        if (mode == null) return null;
        for (Spec s : SPECS) if (s.mode.equalsIgnoreCase(mode)) return s;
        return null;
    }
    public static String missingModelMessage(String mode) {
        Spec s = forMode(mode);
        return s == null ? "전처리 모델이 필요합니다" : mode + " 전처리에는 " + s.modelId + " 모델이 필요합니다 (" + s.runtime + "). luminance proxy는 사용하지 않습니다.";
    }
}



