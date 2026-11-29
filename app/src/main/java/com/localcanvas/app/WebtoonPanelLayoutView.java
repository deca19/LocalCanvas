package com.localcanvas.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Small, local-only webtoon panel layout editor. Its normalized coordinates
 * match ProjectManager's export renderer: x/y are panel-relative offsets and
 * scale is applied to the panel-sized image. It does not generate pixels.
 */
public final class WebtoonPanelLayoutView extends View {
    public interface Listener { void onChanged(float x, float y, float scale); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap bitmap;
    private float offsetX;
    private float offsetY;
    private float imageScale = 1f;
    private float lastX;
    private float lastY;
    private float pinchStartDistance;
    private float pinchStartScale;
    private Listener listener;

    public WebtoonPanelLayoutView(android.content.Context context, Bitmap bitmap) {
        super(context);
        this.bitmap = bitmap;
        setBackgroundColor(Color.rgb(18, 19, 30));
        setFocusable(true);
        setContentDescription("웹툰 컷 이미지 배치 미리보기. 한 손가락으로 이동하고 두 손가락으로 확대합니다.");
    }

    public void setListener(Listener listener) { this.listener = listener; }

    public void setLayout(float x, float y, float scale) {
        offsetX = clamp(x, -1f, 1f);
        offsetY = clamp(y, -1f, 1f);
        imageScale = clamp(scale, 0.25f, 4f);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null || bitmap.isRecycled() || getWidth() <= 0 || getHeight() <= 0) return;
        float drawW = getWidth() * imageScale;
        float drawH = getHeight() * imageScale;
        float left = getWidth() / 2f + offsetX * getWidth() - drawW / 2f;
        float top = getHeight() / 2f + offsetY * getHeight() - drawH / 2f;
        canvas.drawBitmap(bitmap, null, new RectF(left, top, left + drawW, top + drawH), paint);
        paint.setColor(0xAAFFFFFF);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        canvas.drawRect(1f, 1f, getWidth() - 1f, getHeight() - 1f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(Math.max(12f, getResources().getDisplayMetrics().scaledDensity * 12f));
        canvas.drawText("드래그: 이동 · 두 손가락: 확대/축소", 12f, getHeight() - 12f, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getX();
                lastY = event.getY();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (event.getPointerCount() >= 2) {
                    pinchStartDistance = distance(event);
                    pinchStartScale = imageScale;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (event.getPointerCount() >= 2 && pinchStartDistance > 1f) {
                    imageScale = clamp(pinchStartScale * distance(event) / pinchStartDistance, 0.25f, 4f);
                } else if (event.getPointerCount() == 1) {
                    float dx = event.getX() - lastX;
                    float dy = event.getY() - lastY;
                    offsetX = clamp(offsetX + dx / Math.max(1f, getWidth()), -1f, 1f);
                    offsetY = clamp(offsetY + dy / Math.max(1f, getHeight()), -1f, 1f);
                    lastX = event.getX();
                    lastY = event.getY();
                }
                notifyChanged();
                invalidate();
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                pinchStartDistance = 0f;
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pinchStartDistance = 0f;
                notifyChanged();
                return true;
            default:
                return true;
        }
    }

    private void notifyChanged() {
        if (listener != null) listener.onChanged(offsetX, offsetY, imageScale);
    }

    private static float distance(MotionEvent event) {
        if (event.getPointerCount() < 2) return 0f;
        float dx = event.getX(0) - event.getX(1);
        float dy = event.getY(0) - event.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, Float.isFinite(value) ? value : min));
    }
}

