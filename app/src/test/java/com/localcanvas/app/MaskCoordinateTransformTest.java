package com.localcanvas.app;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class MaskCoordinateTransformTest {
    @Test
    public void roundTripsLandscapeImageWithFitAndPan() {
        MaskCoordinateTransform t = new MaskCoordinateTransform(1600, 900, 1000, 1000);
        t.setZoom(2f);
        t.setPan(31f, -17f);
        MaskCoordinateTransform.Point view = t.imageToView(1200f, 300f);
        MaskCoordinateTransform.Point image = t.viewToImage(view.x, view.y);
        assertEquals(1200f, image.x, 0.01f);
        assertEquals(300f, image.y, 0.01f);
    }

    @Test
    public void roundTripsPortraitImageWithoutZoom() {
        MaskCoordinateTransform t = new MaskCoordinateTransform(900, 1600, 1080, 1920);
        MaskCoordinateTransform.Point view = t.imageToView(450f, 800f);
        MaskCoordinateTransform.Point image = t.viewToImage(view.x, view.y);
        assertEquals(450f, image.x, 0.01f);
        assertEquals(800f, image.y, 0.01f);
    }
}
