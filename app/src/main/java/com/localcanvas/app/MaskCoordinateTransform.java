package com.localcanvas.app;

/**
 * Pure coordinate math for an image fitted inside an editor viewport.
 * Coordinates are expressed in original-image pixels and remain stable while
 * the viewport zooms or pans.
 */
public final class MaskCoordinateTransform {
    public static final class Point {
        public final float x;
        public final float y;
        public Point(float x, float y) { this.x = x; this.y = y; }
    }

    private final float imageWidth;
    private final float imageHeight;
    private final float viewportWidth;
    private final float viewportHeight;
    private float zoom = 1f;
    private float panX;
    private float panY;

    public MaskCoordinateTransform(float imageWidth, float imageHeight,
                                   float viewportWidth, float viewportHeight) {
        if (imageWidth <= 0 || imageHeight <= 0 || viewportWidth <= 0 || viewportHeight <= 0) {
            throw new IllegalArgumentException("좌표 변환 크기는 0보다 커야 합니다");
        }
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
    }

    public void setZoom(float value) { zoom = Math.max(1f, Math.min(8f, value)); }
    public float zoom() { return zoom; }
    public void setPan(float x, float y) { panX = x; panY = y; }
    public Point imageToView(float x, float y) {
        float fit = Math.min(viewportWidth / imageWidth, viewportHeight / imageHeight);
        float scaledW = imageWidth * fit * zoom;
        float scaledH = imageHeight * fit * zoom;
        float left = (viewportWidth - scaledW) * 0.5f + panX;
        float top = (viewportHeight - scaledH) * 0.5f + panY;
        return new Point(left + x * fit * zoom, top + y * fit * zoom);
    }
    public Point viewToImage(float x, float y) {
        float fit = Math.min(viewportWidth / imageWidth, viewportHeight / imageHeight);
        float scaledW = imageWidth * fit * zoom;
        float scaledH = imageHeight * fit * zoom;
        float left = (viewportWidth - scaledW) * 0.5f + panX;
        float top = (viewportHeight - scaledH) * 0.5f + panY;
        return new Point((x - left) / (fit * zoom), (y - top) / (fit * zoom));
    }
}
