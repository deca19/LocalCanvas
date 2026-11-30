package com.localcanvas.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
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
        float[][][][] heatmaps = new float[1][GRID][GRID][KEYPOINTS + 1];
        try (Interpreter interpreter = new Interpreter(model, new Interpreter.Options())) {
            interpreter.run(input, heatmaps);
        }
        if (scaled != source) scaled.recycle();
        float[][] points = new float[KEYPOINTS][3];
        for (int k = 0; k < KEYPOINTS; k++) {
            float best = -Float.MAX_VALUE;
            int bestX = 0, bestY = 0;
            for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) {
                float score = heatmaps[0][y][x][k];
                if (score > best) { best = score; bestX = x; bestY = y; }
            }
            points[k][0] = (bestX + 0.5f) / GRID;
            points[k][1] = (bestY + 0.5f) / GRID;
            points[k][2] = best;
        }
        return drawPose(points, source.getWidth(), source.getHeight());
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
