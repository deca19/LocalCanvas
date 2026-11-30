package com.localcanvas.app;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AnimatedGifEncoderTest {
    @Test
    public void writesGif89aWithMultipleFrames() throws Exception {
        File file = File.createTempFile("localcanvas-", ".gif");
        try {
            byte[] a = new byte[16];
            byte[] b = new byte[16];
            Arrays.fill(a, (byte) 0);
            Arrays.fill(b, (byte) 255);
            AnimatedGifEncoder.encodeIndexedFrames(4, 4, Arrays.asList(a, b), file, 100);
            byte[] bytes = Files.readAllBytes(file.toPath());
            assertEquals('G', bytes[0]); assertEquals('I', bytes[1]); assertEquals('F', bytes[2]);
            assertEquals('8', bytes[3]); assertEquals('9', bytes[4]); assertEquals('a', bytes[5]);
            int gceCount = 0;
            for (int i = 0; i + 2 < bytes.length; i++) if ((bytes[i] & 255) == 0x21 && (bytes[i + 1] & 255) == 0xF9) gceCount++;
            assertEquals(2, gceCount);
            assertEquals(0x3B, bytes[bytes.length - 1] & 255);
            assertTrue(bytes.length > 800);
        } finally { file.delete(); }
    }

    @Test
    public void quantizesRgbToStable332Palette() {
        assertEquals(0, AnimatedGifEncoder.quantizePixel(0xFF000000) & 255);
        assertEquals(255, AnimatedGifEncoder.quantizePixel(0xFFFFFFFF) & 255);
        assertEquals(224, AnimatedGifEncoder.quantizePixel(0xFFFF0000) & 255);
        assertEquals(28, AnimatedGifEncoder.quantizePixel(0xFF00FF00) & 255);
        assertEquals(3, AnimatedGifEncoder.quantizePixel(0xFF0000FF) & 255);
    }
}
