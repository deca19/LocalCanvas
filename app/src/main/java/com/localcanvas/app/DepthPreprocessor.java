package com.localcanvas.app;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import android.graphics.Bitmap;
import android.graphics.Color;
import java.lang.reflect.Array;
import java.nio.FloatBuffer;
import java.util.Collections;

/** MiDaS v2.1 small ONNX depth preprocessor. The current contract uses ORT CPU. */
public final class DepthPreprocessor {
    private static final int INPUT = 256;
    private static final float[] MEAN = {0.485f, 0.456f, 0.406f};
    private static final float[] STD = {0.229f, 0.224f, 0.225f};

    private DepthPreprocessor() {}

    public static Bitmap infer(Bitmap source, java.io.File model) {
        if (source == null || model == null || !model.isFile()) {
            throw new IllegalArgumentException("Depth 입력 또는 ONNX 모델이 없습니다");
        }
        try {
            OrtEnvironment env = OrtEnvironment.getEnvironment();
            try (OrtSession.SessionOptions options = new OrtSession.SessionOptions();
                 OrtSession session = env.createSession(model.getAbsolutePath(), options)) {
                String inputName = session.getInputNames().iterator().next();
                int inputSide = inputSideFor(((ai.onnxruntime.TensorInfo)
                        session.getInputInfo().get(inputName).getInfo()).getShape());
                float[] input = encodeInput(source, inputSide);
                OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(input),
                        new long[]{1, 3, inputSide, inputSide});
                try (OnnxTensor inputTensor = tensor;
                     OrtSession.Result result = session.run(Collections.singletonMap(inputName, inputTensor))) {
                    if (result.size() == 0 || result.get(0) == null) throw new IllegalStateException("MiDaS 출력이 없습니다");
                    float[] depth = flatten(result.get(0).getValue());
                    return toBitmap(depth, source.getWidth(), source.getHeight());
                }
            }
        } catch (OrtException e) {
            throw new IllegalStateException("MiDaS ONNX 추론 실패: " + e.getMessage(), e);
        }
    }

    private static float[] encodeInput(Bitmap source, int side) {
        Bitmap scaled = Bitmap.createScaledBitmap(source, side, side, true);
        float[] input = new float[3 * side * side];
        int[] pixels = new int[side * side];
        scaled.getPixels(pixels, 0, side, 0, 0, side, side);
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int p = pixels[y * side + x];
                int i = y * side + x;
                input[i] = ((Color.red(p) / 255f) - MEAN[0]) / STD[0];
                input[side * side + i] = ((Color.green(p) / 255f) - MEAN[1]) / STD[1];
                input[2 * side * side + i] = ((Color.blue(p) / 255f) - MEAN[2]) / STD[2];
            }
        }
        if (scaled != source) scaled.recycle();
        return input;
    }

    static int inputSideFor(long[] shape) {
        if (shape == null || shape.length != 4 || shape[0] != 1 || shape[1] != 3) {
            throw new IllegalStateException("MiDaS 입력은 NCHW RGB 텐서여야 합니다");
        }
        if (shape[2] <= 0 || shape[3] <= 0) return INPUT;
        if (shape[2] != shape[3] || shape[2] > 1024) {
            throw new IllegalStateException("지원하지 않는 MiDaS 입력 크기입니다");
        }
        return (int) shape[2];
    }

    private static float[] flatten(Object value) {
        java.util.ArrayList<Float> out = new java.util.ArrayList<>();
        flattenInto(value, out);
        if (out.isEmpty()) throw new IllegalStateException("MiDaS 출력 텐서가 비어 있습니다");
        float[] result = new float[out.size()];
        for (int i = 0; i < result.length; i++) result[i] = out.get(i);
        return result;
    }

    private static void flattenInto(Object value, java.util.List<Float> out) {
        if (value == null) return;
        if (value instanceof Number) { out.add(((Number) value).floatValue()); return; }
        if (value.getClass().isArray()) {
            int n = Array.getLength(value);
            for (int i = 0; i < n; i++) flattenInto(Array.get(value, i), out);
        }
    }

    private static Bitmap toBitmap(float[] values, int width, int height) {
        float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        for (float v : values) if (Float.isFinite(v)) { min = Math.min(min, v); max = Math.max(max, v); }
        if (!Float.isFinite(min) || !Float.isFinite(max) || max <= min) throw new IllegalStateException("MiDaS 출력 범위가 유효하지 않습니다");
        int side = gridSideFor(values.length);
        Bitmap low = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        int[] px = new int[side * side];
        for (int i = 0; i < px.length; i++) {
            float v = i < values.length ? (values[i] - min) / (max - min) : 0f;
            int g = Math.max(0, Math.min(255, Math.round(v * 255f)));
            px[i] = Color.rgb(g, g, g);
        }
        low.setPixels(px, 0, side, 0, 0, side, side);
        Bitmap out = Bitmap.createScaledBitmap(low, width, height, true);
        low.recycle();
        return out;
    }

    /** Validates the single-channel square grid returned by common MiDaS exports. */
    static int gridSideFor(int valueCount) {
        if (valueCount < 4) throw new IllegalStateException("MiDaS 출력 텐서가 너무 작습니다");
        int side = (int) Math.round(Math.sqrt(valueCount));
        if (side * side != valueCount) {
            throw new IllegalStateException("MiDaS 출력 텐서가 정사각 격자가 아닙니다");
        }
        return side;
    }
}
