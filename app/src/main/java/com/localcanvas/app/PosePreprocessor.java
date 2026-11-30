package com.localcanvas.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;

/** Lightweight OpenPose 18-keypoint TFLite heatmap decoder for Android CPU. */
public final class PosePreprocessor {
    private static final int INPUT = 256;
    private static final int GRID = 32;
    private static final int KEYPOINTS = 18;
    private static final int[][] BONES = {
            {0, 1}, {1, 2}, {2, 3}, {3, 4}, {1, 5}, {5, 6}, {6, 7},
            {1, 8}, {8, 9}, {9, 10}, {1, 11}, {11, 12}, {12, 13},
            {0, 14}, {14, 16}, {0, 15}, {15, 17}, {8, 11}
    };

    private PosePreprocessor() {}

    public static Bitmap infer(Bitmap source, java.io.File model) {
        if (source == null || model == null || !model.isFile()) {
            throw new IllegalArgumentException("OpenPose 입력 또는 TFLite 모델이 없습니다");
        }
        Bitmap scaled = Bitmap.createScaledBitmap(source, INPUT, INPUT, true);
        ByteBuffer input = ByteBuffer.allocateDirect(INPUT * INPUT * 3 * 4).order(ByteOrder.nativeOrder());
        int[] pixels = new int[INPUT * INPUT];
        scaled.getPixels(pixels, 0, INPUT, 0, 0, INPUT, INPUT);
        for (int p : pixels) {
            input.putFloat((Color.red(p) - 128f) / 256f);
            input.putFloat((Color.green(p) - 128f) / 256f);
            input.putFloat((Color.blue(p) - 128f) / 256f);
        }
        input.rewind();
        try (Interpreter interpreter = new Interpreter(model, new Interpreter.Options())) {
            if (interpreter.getOutputTensorCount() < 1) {
                throw new IllegalStateException("OpenPose 출력 텐서가 없습니다");
            }
            if (interpreter.getOutputTensor(0).dataType() != DataType.FLOAT32) {
                throw new IllegalStateException("OpenPose 출력은 FLOAT32 텐서여야 합니다");
            }
            int[] shape = interpreter.getOutputTensor(0).shape();
            Layout layout = Layout.from(shape);
            ByteBuffer output = ByteBuffer.allocateDirect(layout.elements * 4)
                    .order(ByteOrder.nativeOrder());
            interpreter.run(input, output);
            output.rewind();
            FloatBuffer values = output.asFloatBuffer();
            float[][] points = new float[KEYPOINTS][3];
            for (int k = 0; k < KEYPOINTS; k++) {
                float best = -Float.MAX_VALUE;
                int bestX = 0, bestY = 0;
                for (int y = 0; y < layout.height; y++) for (int x = 0; x < layout.width; x++) {
                    float score = values.get(layout.index(k, y, x));
                    if (score > best) { best = score; bestX = x; bestY = y; }
                }
                points[k][0] = (bestX + 0.5f) / layout.width;
                points[k][1] = (bestY + 0.5f) / layout.height;
                points[k][2] = best;
            }
            return drawPose(points, source.getWidth(), source.getHeight());
        }
        finally {
            if (scaled != source) scaled.recycle();
        }
    }

    /** Supports the two common OpenPose heatmap layouts: NHWC and NCHW. */
    static final class Layout {
        final int height, width, channels, elements;
        final boolean channelsFirst;

        private Layout(int h, int w, int c, boolean first) {
            height = h; width = w; channels = c; channelsFirst = first;
            elements = h * w * c;
        }

        static Layout from(int[] shape) {
            if (shape == null || shape.length != 4 || shape[0] != 1) {
                throw new IllegalStateException("지원하지 않는 OpenPose 출력 형식입니다");
            }
            // A dimension in the keypoint-channel position below 18 is not a
            // valid OpenPose tensor; reject it before interpreting the other
            // spatial dimension as channels by accident.
            if ((shape[1] > 1 && shape[1] < KEYPOINTS)
                    || (shape[3] > 1 && shape[3] < KEYPOINTS)) {
                throw new IllegalStateException("OpenPose 출력 채널 수가 18보다 작습니다");
            }
            // The common 32x32 layouts are distinguishable by the repeated
            // spatial axes: [1,H,W,C] repeats shape[1]/shape[2], while
            // [1,C,H,W] repeats shape[2]/shape[3].
            if (shape[3] >= KEYPOINTS && shape[1] == shape[2]) {
                return new Layout(shape[1], shape[2], shape[3], false);
            }
            if (shape[1] >= KEYPOINTS && shape[2] == shape[3]) {
                return new Layout(shape[2], shape[3], shape[1], true);
            }
            if (shape[3] >= KEYPOINTS && shape[1] > 1 && shape[2] > 1) {
                return new Layout(shape[1], shape[2], shape[3], false);
            }
            throw new IllegalStateException("OpenPose 출력 채널 수가 18보다 작습니다");
        }

        int index(int keypoint, int y, int x) {
            return channelsFirst
                    ? (keypoint * height + y) * width + x
                    : (y * width + x) * channels + keypoint;
        }
    }

    private static Bitmap drawPose(float[][] points, int width, int height) {
        Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(Color.WHITE); line.setStrokeWidth(Math.max(2f, Math.min(width, height) / 120f));
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(Color.WHITE);
        for (int[] bone : BONES) {
            if (points[bone[0]][2] <= 0f || points[bone[1]][2] <= 0f) continue;
            canvas.drawLine(points[bone[0]][0] * width, points[bone[0]][1] * height,
                    points[bone[1]][0] * width, points[bone[1]][1] * height, line);
        }
        float radius = Math.max(3f, Math.min(width, height) / 80f);
        for (float[] p : points) if (p[2] > 0f) canvas.drawCircle(p[0] * width, p[1] * height, radius, dot);
        return out;
    }
}
