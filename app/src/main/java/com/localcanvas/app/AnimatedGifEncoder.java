package com.localcanvas.app;

import android.graphics.Bitmap;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Small, dependency-free GIF89a encoder for gallery animation export.
 * This is a frame compositor/exporter, not an AI video generator.
 */
public final class AnimatedGifEncoder {
    private static final int MIN_CODE_SIZE = 8;
    private static final int CLEAR = 1 << MIN_CODE_SIZE;
    private static final int END = CLEAR + 1;

    private AnimatedGifEncoder() {}

    public static void encode(List<Bitmap> frames, File target, int delayMs) throws IOException {
        if (frames == null || frames.size() < 2) throw new IOException("GIF에는 두 장 이상의 이미지가 필요합니다");
        Bitmap first = frames.get(0);
        if (first == null || first.getWidth() <= 0 || first.getHeight() <= 0) throw new IOException("첫 GIF 프레임이 올바르지 않습니다");
        int width = first.getWidth();
        int height = first.getHeight();
        if (width > 65535 || height > 65535) throw new IOException("GIF 해상도가 너무 큽니다");
        File parent = target == null ? null : target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("GIF 폴더를 만들 수 없습니다");
        File part = new File(target.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write("GIF89a".getBytes(StandardCharsets.US_ASCII));
            writeShort(out, width); writeShort(out, height);
            out.write(0xF7); // global table, 8-bit table, no sort, 256 colors
            out.write(0); out.write(0);
            writePalette(out);
            int clampedDelay = Math.max(1, Math.min(65535, Math.round(Math.max(10, delayMs) / 10f)));
            for (Bitmap frame : frames) {
                if (frame == null || frame.getWidth() != width || frame.getHeight() != height) {
                    throw new IOException("GIF 프레임 해상도가 서로 다릅니다");
                }
                int[] pixels = new int[width * height];
                frame.getPixels(pixels, 0, width, 0, 0, width, height);
                byte[] indexed = quantize(pixels);
                writeGraphicControlExtension(out, clampedDelay);
                out.write(0x2C); writeShort(out, 0); writeShort(out, 0); writeShort(out, width); writeShort(out, height); out.write(0);
                out.write(MIN_CODE_SIZE);
                writeSubBlocks(out, lzw(indexed));
            }
            out.write(0x3B);
        } catch (Exception e) {
            if (part.isFile()) part.delete();
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("GIF 내보내기 실패", e);
        }
        if (target.exists() && !target.delete()) { part.delete(); throw new IOException("기존 GIF를 교체할 수 없습니다"); }
        if (!part.renameTo(target)) { part.delete(); throw new IOException("GIF 파일을 저장할 수 없습니다"); }
    }

    /** Encodes indexed frames; exposed for deterministic JVM tests without Bitmap. */
    static void encodeIndexedFrames(int width, int height, List<byte[]> frames, File target, int delayMs) throws IOException {
        if (frames == null || frames.size() < 2 || width < 1 || height < 1) throw new IOException("GIF 입력이 올바르지 않습니다");
        for (byte[] frame : frames) if (frame == null || frame.length != width * height) throw new IOException("GIF 프레임 데이터가 올바르지 않습니다");
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("GIF 폴더를 만들 수 없습니다");
        try (FileOutputStream out = new FileOutputStream(target)) {
            out.write("GIF89a".getBytes(StandardCharsets.US_ASCII)); writeShort(out, width); writeShort(out, height);
            out.write(0xF7); out.write(0); out.write(0); writePalette(out);
            int clampedDelay = Math.max(1, Math.min(65535, Math.round(Math.max(10, delayMs) / 10f)));
            for (byte[] frame : frames) {
                writeGraphicControlExtension(out, clampedDelay);
                out.write(0x2C); writeShort(out, 0); writeShort(out, 0); writeShort(out, width); writeShort(out, height); out.write(0);
                out.write(MIN_CODE_SIZE); writeSubBlocks(out, lzw(frame));
            }
            out.write(0x3B);
        }
    }

    static byte quantizePixel(int argb) {
        int r = (argb >>> 16) & 255, g = (argb >>> 8) & 255, b = argb & 255;
        return (byte) (((r >>> 5) << 5) | ((g >>> 5) << 2) | (b >>> 6));
    }

    private static byte[] quantize(int[] pixels) {
        byte[] indexed = new byte[pixels.length];
        for (int i = 0; i < pixels.length; i++) indexed[i] = quantizePixel(pixels[i]);
        return indexed;
    }

    private static void writePalette(FileOutputStream out) throws IOException {
        for (int i = 0; i < 256; i++) {
            int r = ((i >>> 5) & 7) * 255 / 7;
            int g = ((i >>> 2) & 7) * 255 / 7;
            int b = (i & 3) * 255 / 3;
            out.write(r); out.write(g); out.write(b);
        }
    }

    private static void writeGraphicControlExtension(FileOutputStream out, int delay) throws IOException {
        out.write(0x21); out.write(0xF9); out.write(4); out.write(0); writeShort(out, delay); out.write(0); out.write(0);
    }

    private static void writeSubBlocks(FileOutputStream out, byte[] data) throws IOException {
        int offset = 0;
        while (offset < data.length) {
            int n = Math.min(255, data.length - offset);
            out.write(n); out.write(data, offset, n); offset += n;
        }
        out.write(0);
    }

    private static byte[] lzw(byte[] pixels) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BitWriter bits = new BitWriter(out);
        java.util.HashMap<String, Integer> dictionary = new java.util.HashMap<>();
        int next = END + 1;
        int codeSize = MIN_CODE_SIZE + 1;
        bits.write(CLEAR, codeSize);
        int prefix = pixels[0] & 255;
        for (int i = 1; i < pixels.length; i++) {
            int value = pixels[i] & 255;
            String key = prefix + ":" + value;
            Integer found = dictionary.get(key);
            if (found != null) { prefix = found; continue; }
            bits.write(prefix, codeSize);
            if (next < 4096) {
                dictionary.put(key, next++);
                if (next == (1 << codeSize) && codeSize < 12) codeSize++;
            } else {
                bits.write(CLEAR, codeSize);
                dictionary.clear(); next = END + 1; codeSize = MIN_CODE_SIZE + 1;
            }
            prefix = value;
        }
        bits.write(prefix, codeSize); bits.write(END, codeSize); bits.finish();
        return out.toByteArray();
    }

    private static void writeShort(FileOutputStream out, int value) throws IOException { out.write(value & 255); out.write((value >>> 8) & 255); }

    private static final class BitWriter {
        private final ByteArrayOutputStream out; private int bits; private int count;
        BitWriter(ByteArrayOutputStream out) { this.out = out; }
        void write(int value, int width) { bits |= (value & ((1 << width) - 1)) << count; count += width; while (count >= 8) { out.write(bits & 255); bits >>>= 8; count -= 8; } }
        void finish() { if (count > 0) out.write(bits & 255); }
    }
}
