package com.localcanvas.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Interactive touch canvas for drawing Inpainting masks with brush/eraser, undo/redo, and clear.
 */
public final class MaskCanvasView extends View {
    private static final int MAX_HISTORY = 128;
    private static final long MAX_HISTORY_BYTES = 8L * 1024L * 1024L;
    private static final class Stroke {
        final Path path;
        final float width;
        final boolean erase;
        final int estimatedBytes;
        Stroke(Path p, float w, boolean e, int points) {
            path = p; width = w; erase = e;
            estimatedBytes = Math.max(64, points * 16);
        }
    }

    private Bitmap backgroundBitmap;
    private Bitmap bakedMask;
    private final List<Stroke> strokes = new ArrayList<>();
    private final List<Stroke> redoStack = new ArrayList<>();
    private Path currentPath;
    private int currentPoints;
    private long historyBytes;
    private float brushRadiusPx = 32f;
    private float brushOpacity = 1f;
    private boolean eraseMode = false;
    private boolean inverted = false;

    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint previewPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MaskCanvasView(Context context) {
        super(context);
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeCap(Paint.Cap.ROUND);
        drawPaint.setStrokeJoin(Paint.Join.ROUND);

        previewPaint.setStyle(Paint.Style.STROKE);
        previewPaint.setStrokeCap(Paint.Cap.ROUND);
        previewPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setBackgroundBitmap(Bitmap bmp) {
        this.backgroundBitmap = bmp;
        strokes.clear();
        redoStack.clear();
        historyBytes = 0;
        if (bakedMask != null) { bakedMask.recycle(); bakedMask = null; }
        invalidate();
    }

    public void setBrushSize(float px) { this.brushRadiusPx = Math.max(6f, Math.min(140f, px)); }
    public void setBrushOpacity(float value) { this.brushOpacity = Math.max(0.05f, Math.min(1f, value)); invalidate(); }
    public void setEraseMode(boolean erase) { this.eraseMode = erase; }
    public void invertMask() { inverted = !inverted; invalidate(); }
    public boolean canUndo() { return !strokes.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }

    public void undo() {
        if (!strokes.isEmpty()) {
            redoStack.add(strokes.remove(strokes.size() - 1));
            invalidate();
        }
    }

    public void redo() {
        if (!redoStack.isEmpty()) {
            strokes.add(redoStack.remove(redoStack.size() - 1));
            invalidate();
        }
    }

    public void clearMask() {
        strokes.clear();
        redoStack.clear();
        historyBytes = 0;
        ensureBakedMask();
        new Canvas(bakedMask).drawColor(Color.BLACK);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF101018);
        if (backgroundBitmap != null && !backgroundBitmap.isRecycled()) {
            RectF dst = new RectF(0, 0, getWidth(), getHeight());
            canvas.drawBitmap(backgroundBitmap, null, dst, null);
        }
        if (bakedMask != null && !bakedMask.isRecycled()) {
            Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            maskPaint.setAlpha(150);
            canvas.drawBitmap(bakedMask, null, new RectF(0, 0, getWidth(), getHeight()), maskPaint);
        }
        for (Stroke s : strokes) {
            int alpha = Math.round(170f * brushOpacity);
            previewPaint.setColor((alpha << 24) | (s.erase ? 0x000000 : 0xFFFFFF));
            previewPaint.setStrokeWidth(s.width);
            canvas.drawPath(s.path, previewPaint);
        }
        if (currentPath != null) {
            int alpha = Math.round(170f * brushOpacity);
            previewPaint.setColor((alpha << 24) | (eraseMode ? 0x000000 : 0xFFFFFF));
            previewPaint.setStrokeWidth(brushRadiusPx);
            canvas.drawPath(currentPath, previewPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                currentPath = new Path();
                currentPath.moveTo(x, y);
                currentPoints = 1;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (currentPath != null) {
                    currentPath.lineTo(x, y);
                    currentPoints++;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (currentPath != null) {
                    Stroke stroke = new Stroke(currentPath, brushRadiusPx, eraseMode, currentPoints);
                    for (Stroke old : redoStack) historyBytes -= old.estimatedBytes;
                    redoStack.clear();
                    strokes.add(stroke);
                    historyBytes += stroke.estimatedBytes;
                    while ((strokes.size() > MAX_HISTORY || historyBytes > MAX_HISTORY_BYTES) && strokes.size() > 1) {
                        Stroke old = strokes.remove(0);
                        bake(old);
                        historyBytes -= old.estimatedBytes;
                    }
                    currentPoints = 0;
                    currentPath = null;
                    invalidate();
                }
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void ensureBakedMask() {
        if (bakedMask == null && getWidth() > 0 && getHeight() > 0) {
            bakedMask = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            new Canvas(bakedMask).drawColor(Color.BLACK);
        }
    }

    private void bake(Stroke stroke) {
        ensureBakedMask();
        if (bakedMask == null) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(stroke.width);
        p.setColor(stroke.erase ? Color.BLACK : Color.WHITE);
        p.setAlpha(Math.round(255f * brushOpacity));
        new Canvas(bakedMask).drawPath(stroke.path, p);
    }

    /** Exports a binary RGB mask Bitmap (black=preserve, white=inpaint) scaled to target size. */
    public Bitmap exportMaskBitmap(int targetW, int targetH) {
        int vw = Math.max(1, getWidth());
        int vh = Math.max(1, getHeight());
        Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.BLACK);
        c.scale((float) targetW / vw, (float) targetH / vh);
        if (bakedMask != null && !bakedMask.isRecycled()) c.drawBitmap(bakedMask, null,
                new RectF(0, 0, vw, vh), null);
        for (Stroke s : strokes) {
            boolean white = !s.erase;
            drawPaint.setColor(white ? Color.WHITE : Color.BLACK);
            drawPaint.setAlpha(Math.round(255f * brushOpacity));
            drawPaint.setStrokeWidth(s.width);
            c.drawPath(s.path, drawPaint);
        }
        if (inverted) {
            int[] px = new int[targetW * targetH];
            out.getPixels(px, 0, targetW, 0, 0, targetW, targetH);
            for (int i = 0; i < px.length; i++) {
                int v = 255 - Color.red(px[i]);
                px[i] = Color.rgb(v, v, v);
            }
            out.setPixels(px, 0, targetW, 0, 0, targetW, targetH);
        }
        return out;
    }
}

