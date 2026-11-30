package com.localcanvas.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.zip.CRC32;

/**
 * Image preprocessing and PNG tEXt metadata utilities for Img2Img, Inpainting,
 * Outpainting, Crop/Rotate/Resize, and metadata-preserving PNG storage.
 */
public final class ImageEditProcessor {
    private static final byte[] PNG_SIG = {(byte)137, 80, 78, 71, 13, 10, 26, 10};

    private ImageEditProcessor() {}

    public static final class OutpaintPair {
        public final Bitmap initBitmap;
        public final Bitmap maskBitmap;
        OutpaintPair(Bitmap i, Bitmap m) { initBitmap = i; maskBitmap = m; }
    }

    /** Pads source image and generates a matching inpaint mask (black=keep, white=outpaint). */
    public static OutpaintPair createOutpaintPair(Bitmap src, int left, int top, int right, int bottom) {
        int newW = align8(src.getWidth() + Math.max(0, left) + Math.max(0, right));
        int newH = align8(src.getHeight() + Math.max(0, top) + Math.max(0, bottom));
        Bitmap init = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888);
        Canvas ic = new Canvas(init);
        ic.drawColor(Color.DKGRAY);
        ic.drawBitmap(src, Math.max(0, left), Math.max(0, top), null);

        Bitmap mask = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mask);
        mc.drawColor(Color.WHITE);
        Paint keep = new Paint();
        keep.setColor(Color.BLACK);
        mc.drawRect(Math.max(0, left), Math.max(0, top),
                Math.max(0, left) + src.getWidth(), Math.max(0, top) + src.getHeight(), keep);
        return new OutpaintPair(init, mask);
    }

    public static Bitmap rotate(Bitmap src, float degrees) {
        Matrix m = new Matrix();
        m.postRotate(degrees);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
    }

    public static Bitmap centerCropSquare(Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        int x = (src.getWidth() - size) / 2;
        int y = (src.getHeight() - size) / 2;
        return Bitmap.createBitmap(src, x, y, size, size);
    }

    public static Bitmap resizeBicubic(Bitmap src, int targetW, int targetH) {
        return Bitmap.createScaledBitmap(src, Math.max(64, targetW), Math.max(64, targetH), true);
    }

    /**
     * CPU Canny-style edge map for ControlNet previews. The result is a real
     * binary RGB control image and can be passed to the native ControlNet path.
     * Thresholds are normalized to [0,1]; weak/strong control the output levels.
     */
    public static Bitmap canny(Bitmap src, float highThreshold, float lowThreshold,
                               float weak, float strong) {
        if (src == null || src.getWidth() < 3 || src.getHeight() < 3) {
            throw new IllegalArgumentException("Canny 입력 이미지가 너무 작습니다");
        }
        int w = src.getWidth(), h = src.getHeight();
        int[] pixels = new int[w * h];
        src.getPixels(pixels, 0, w, 0, 0, w, h);
        float[] gray = new float[w * h];
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            gray[i] = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f;
        }
        float hi = Math.max(0.01f, Math.min(1f, highThreshold)) * 255f;
        float lo = Math.max(0f, Math.min(highThreshold, lowThreshold)) * 255f;
        int weakValue = Math.max(1, Math.min(255, Math.round(Math.max(0f, Math.min(1f, weak)) * 255f)));
        int strongValue = Math.max(1, Math.min(255, Math.round(Math.max(0f, Math.min(1f, strong)) * 255f)));
        int[] out = new int[w * h];
        boolean[] strongEdge = new boolean[w * h];
        boolean[] weakEdge = new boolean[w * h];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                float gx = -gray[i - w - 1] - 2f * gray[i - 1] - gray[i + w - 1]
                        + gray[i - w + 1] + 2f * gray[i + 1] + gray[i + w + 1];
                float gy = -gray[i - w - 1] - 2f * gray[i - w] - gray[i - w + 1]
                        + gray[i + w - 1] + 2f * gray[i + w] + gray[i + w + 1];
                float magnitude = (float) (Math.sqrt(gx * gx + gy * gy) * 255f);
                if (magnitude >= hi) strongEdge[i] = true;
                else if (magnitude >= lo) weakEdge[i] = true;
            }
        }
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                boolean keep = strongEdge[i];
                if (!keep && weakEdge[i]) {
                    for (int dy = -1; dy <= 1 && !keep; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if (strongEdge[(y + dy) * w + x + dx]) { keep = true; break; }
                        }
                    }
                }
                int value = keep ? (strongEdge[i] ? strongValue : weakValue) : 0;
                out[i] = Color.rgb(value, value, value);
            }
        }
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setPixels(out, 0, w, 0, 0, w, h);
        return result;
    }

    /**
     * Builds the control image that this app can prepare without a secondary
     * vision model. OpenPose intentionally remains unsupported here: a pose
     * detector is required and the source bitmap must not be mislabeled as a
     * pose map.
     */
    public static Bitmap controlPreview(Bitmap src, String type) {
        return controlPreview(src, type, null);
    }

    /** Uses the installed MiDaS ONNX model for real depth preprocessing. */
    public static Bitmap controlPreview(Bitmap src, String type, File preprocessorModel) {
        String mode = type == null ? "none" : type.toLowerCase(java.util.Locale.US);
        if ("none".equals(mode) || "tile".equals(mode)) return src;
        if ("canny".equals(mode) || "lineart".equals(mode)) {
            return canny(src, 0.8f, 0.1f, 0.5f, 1.0f);
        }
        if ("softedge".equals(mode) || "scribble".equals(mode)) {
            return sobelEdge(src);
        }
        if ("depth".equals(mode)) {
            if (preprocessorModel == null || !preprocessorModel.isFile()) {
                throw new UnsupportedOperationException("Depth 전처리 모델이 설치되지 않았습니다");
            }
            return DepthPreprocessor.infer(src, preprocessorModel);
        }
        if ("openpose".equals(mode)) {
            if (preprocessorModel == null || !preprocessorModel.isFile()) {
                throw new UnsupportedOperationException("OpenPose 전처리 모델이 설치되지 않았습니다");
            }
            return PosePreprocessor.infer(src, preprocessorModel);
        }
        throw new IllegalArgumentException("지원하지 않는 ControlNet 전처리: " + type);
    }

    /** Soft-edge style Sobel magnitude map for compatible scribble/softedge models. */
    public static Bitmap sobelEdge(Bitmap src) {
        if (src == null || src.getWidth() < 3 || src.getHeight() < 3) {
            throw new IllegalArgumentException("전처리 입력 이미지가 너무 작습니다");
        }
        int w = src.getWidth(), h = src.getHeight();
        int[] pixels = new int[w * h];
        src.getPixels(pixels, 0, w, 0, 0, w, h);
        float[] gray = new float[w * h];
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            gray[i] = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f;
        }
        int[] out = new int[w * h];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                float gx = -gray[i - w - 1] - 2f * gray[i - 1] - gray[i + w - 1]
                        + gray[i - w + 1] + 2f * gray[i + 1] + gray[i + w + 1];
                float gy = -gray[i - w - 1] - 2f * gray[i - w] - gray[i - w + 1]
                        + gray[i + w - 1] + 2f * gray[i + w] + gray[i + w + 1];
                int value = Math.max(0, Math.min(255, Math.round((float) Math.sqrt(gx * gx + gy * gy) * 255f)));
                out[i] = Color.rgb(value, value, value);
            }
        }
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setPixels(out, 0, w, 0, 0, w, h);
        return result;
    }

    /** CPU Director preview: stylized sketch, not an AI generation result. */
    public static Bitmap sketch(Bitmap src) {
        Bitmap edge = sobelEdge(src);
        int w = edge.getWidth(), h = edge.getHeight();
        int[] pixels = new int[w * h];
        edge.getPixels(pixels, 0, w, 0, 0, w, h);
        for (int i = 0; i < pixels.length; i++) {
            int v = 255 - Color.red(pixels[i]);
            pixels[i] = Color.rgb(v, v, v);
        }
        edge.setPixels(pixels, 0, w, 0, 0, w, h);
        return edge;
    }

    /** CPU color-grade preview using a tint palette; it does not claim style transfer. */
    public static Bitmap colorGrade(Bitmap src, int tintColor, float amount) {
        if (src == null) throw new IllegalArgumentException("색감 입력 이미지가 없습니다");
        float mix = Math.max(0f, Math.min(1f, amount));
        int w = src.getWidth(), h = src.getHeight();
        int[] pixels = new int[w * h];
        src.getPixels(pixels, 0, w, 0, 0, w, h);
        int tr = Color.red(tintColor), tg = Color.green(tintColor), tb = Color.blue(tintColor);
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int r = Math.round(Color.red(p) * (1f - mix) + tr * mix);
            int g = Math.round(Color.green(p) * (1f - mix) + tg * mix);
            int b = Math.round(Color.blue(p) * (1f - mix) + tb * mix);
            pixels[i] = Color.rgb(r, g, b);
        }
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, w, 0, 0, w, h);
        return result;
    }

    /**
     * Removes a contiguous border background by color distance. This is a
     * deterministic CPU editor utility, not an AI segmentation model. Only
     * pixels connected to the image border are made transparent, so similarly
     * colored interior details are preserved when they are enclosed by the
     * foreground.
     */
    public static Bitmap removeBackgroundByColor(Bitmap src, int threshold) {
        if (src == null || src.getWidth() < 2 || src.getHeight() < 2) {
            throw new IllegalArgumentException("배경 제거 입력 이미지가 너무 작습니다");
        }
        int w = src.getWidth(), h = src.getHeight(), n = w * h;
        int[] pixels = new int[n];
        src.getPixels(pixels, 0, w, 0, 0, w, h);
        int limit = Math.max(0, Math.min(255, threshold));
        int seed = pixels[0];
        int sr = Color.red(seed), sg = Color.green(seed), sb = Color.blue(seed);
        boolean[] visited = new boolean[n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int x = 0; x < w; x++) {
            if (!visited[x]) { visited[x] = true; queue.add(x); }
            int bottom = (h - 1) * w + x;
            if (!visited[bottom]) { visited[bottom] = true; queue.add(bottom); }
        }
        for (int y = 1; y < h - 1; y++) {
            int left = y * w, right = y * w + w - 1;
            if (!visited[left]) { visited[left] = true; queue.add(left); }
            if (!visited[right]) { visited[right] = true; queue.add(right); }
        }
        while (!queue.isEmpty()) {
            int index = queue.removeFirst();
            int p = pixels[index];
            int distance = Math.max(Math.abs(Color.red(p) - sr),
                    Math.max(Math.abs(Color.green(p) - sg), Math.abs(Color.blue(p) - sb)));
            if (distance > limit) continue;
            pixels[index] = Color.argb(0, Color.red(p), Color.green(p), Color.blue(p));
            int x = index % w, y = index / w;
            if (x > 0 && !visited[index - 1]) { visited[index - 1] = true; queue.add(index - 1); }
            if (x + 1 < w && !visited[index + 1]) { visited[index + 1] = true; queue.add(index + 1); }
            if (y > 0 && !visited[index - w]) { visited[index - w] = true; queue.add(index - w); }
            if (y + 1 < h && !visited[index + w]) { visited[index + w] = true; queue.add(index + w); }
        }
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, w, 0, 0, w, h);
        return result;
    }

    /** CPU-only Director filters. Alpha is preserved and no AI model is implied. */
    public static Bitmap grayscale(Bitmap src) { return mapRgb(src, (r,g,b) -> { int v=Math.round(.299f*r+.587f*g+.114f*b); return new int[]{v,v,v}; }); }
    public static Bitmap invert(Bitmap src) { return mapRgb(src, (r,g,b) -> new int[]{255-r,255-g,255-b}); }
    public static Bitmap sharpen(Bitmap src, float amount) {
        if(src==null) throw new IllegalArgumentException("선명화 입력 이미지가 없습니다"); float a=Math.max(0f,Math.min(2f,amount)); int w=src.getWidth(),h=src.getHeight(); int[] in=new int[w*h],out=new int[w*h]; src.getPixels(in,0,w,0,0,w,h);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int i=y*w+x,p=in[i],l=in[y*w+Math.max(0,x-1)],r=in[y*w+Math.min(w-1,x+1)],u=in[Math.max(0,y-1)*w+x],d=in[Math.min(h-1,y+1)*w+x]; int nr=clamp(Color.red(p)+(int)(a*(Color.red(p)*4-Color.red(l)-Color.red(r)-Color.red(u)-Color.red(d)))); int ng=clamp(Color.green(p)+(int)(a*(Color.green(p)*4-Color.green(l)-Color.green(r)-Color.green(u)-Color.green(d)))); int nb=clamp(Color.blue(p)+(int)(a*(Color.blue(p)*4-Color.blue(l)-Color.blue(r)-Color.blue(u)-Color.blue(d)))); out[i]=Color.argb(Color.alpha(p),nr,ng,nb);}
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.setPixels(out,0,w,0,0,w,h);return b;
    }
    public static Bitmap denoise(Bitmap src) {
        if(src==null) throw new IllegalArgumentException("노이즈 제거 입력 이미지가 없습니다"); int w=src.getWidth(),h=src.getHeight(); int[] in=new int[w*h],out=new int[w*h]; src.getPixels(in,0,w,0,0,w,h);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){long r=0,g=0,b=0,a=0,n=0;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int p=in[Math.max(0,Math.min(h-1,y+dy))*w+Math.max(0,Math.min(w-1,x+dx))];r+=Color.red(p);g+=Color.green(p);b+=Color.blue(p);a+=Color.alpha(p);n++;}out[y*w+x]=Color.argb((int)(a/n),(int)(r/n),(int)(g/n),(int)(b/n));}
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.setPixels(out,0,w,0,0,w,h);return b;
    }
    public static int[] dominantPalette(Bitmap src,int count){
        if(src==null||count<1||count>16)throw new IllegalArgumentException("팔레트 입력을 확인하세요"); int w=src.getWidth(),h=src.getHeight();int[] p=new int[w*h];src.getPixels(p,0,w,0,0,w,h);int[] s=new int[6*count],out=new int[count];int step=Math.max(1,p.length/2048);
        for(int i=0;i<p.length;i+=step){int c=p[i],bucket=Math.min(count-1,(Color.red(c)+Color.green(c)+Color.blue(c))*count/766);s[bucket*6]++;s[bucket*6+1]+=Color.red(c);s[bucket*6+2]+=Color.green(c);s[bucket*6+3]+=Color.blue(c);s[bucket*6+4]+=Color.alpha(c);}for(int i=0;i<count;i++){int n=Math.max(1,s[i*6]);out[i]=Color.argb(s[i*6+4]/n,s[i*6+1]/n,s[i*6+2]/n,s[i*6+3]/n);}return out;
    }
    private interface RgbMapper{int[] map(int r,int g,int b);}
    private static Bitmap mapRgb(Bitmap src,RgbMapper mapper){if(src==null)throw new IllegalArgumentException("이미지가 없습니다");int w=src.getWidth(),h=src.getHeight(),n=w*h;int[] in=new int[n],out=new int[n];src.getPixels(in,0,w,0,0,w,h);for(int i=0;i<n;i++){int[] c=mapper.map(Color.red(in[i]),Color.green(in[i]),Color.blue(in[i]));out[i]=Color.argb(Color.alpha(in[i]),clamp(c[0]),clamp(c[1]),clamp(c[2]));}Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.setPixels(out,0,w,0,0,w,h);return b;}
    private static int clamp(int v){return Math.max(0,Math.min(255,v));}

    /**
     * Legacy helper retained for migration of callers that explicitly requested
     * a preview. It is not used by controlPreview and must never be passed as a
     * real Depth ControlNet map.
     */
    public static Bitmap depthLumaProxy(Bitmap src) {
        if (src == null) throw new IllegalArgumentException("전처리 입력 이미지가 없습니다");
        int w = src.getWidth(), h = src.getHeight();
        int[] pixels = new int[w * h];
        src.getPixels(pixels, 0, w, 0, 0, w, h);
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int value = 255 - Math.round(0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p));
            pixels[i] = Color.rgb(value, value, value);
        }
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, w, 0, 0, w, h);
        return result;
    }

    private static int align8(int v) {
        return Math.max(64, ((v + 7) / 8) * 8);
    }

    /** Saves a Bitmap as PNG and injects a standard PNG tEXt chunk before IEND. */
    public static boolean savePngWithMetadata(Bitmap bmp, File target, String key, String value) {
        if (bmp == null || target == null) return false;
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, raw)) return false;
        byte[] pngBytes = raw.toByteArray();
        if (key == null || key.isEmpty() || value == null || pngBytes.length < 20) {
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(pngBytes);
                return target.isFile() && target.length() > 0;
            } catch (IOException e) {
                return false;
            }
        }

        // Insert tEXt chunk right before the final 12-byte IEND chunk
        int iendOffset = pngBytes.length - 12;
        byte[] keyBytes = key.getBytes(StandardCharsets.ISO_8859_1);
        byte[] valBytes = value.getBytes(StandardCharsets.UTF_8);
        byte[] payload = new byte[keyBytes.length + 1 + valBytes.length];
        System.arraycopy(keyBytes, 0, payload, 0, keyBytes.length);
        payload[keyBytes.length] = 0;
        System.arraycopy(valBytes, 0, payload, keyBytes.length + 1, valBytes.length);

        byte[] type = "tEXt".getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(type);
        crc.update(payload);

        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(target)))) {
            out.write(pngBytes, 0, iendOffset);
            out.writeInt(payload.length);
            out.write(type);
            out.write(payload);
            out.writeInt((int) crc.getValue());
            out.write(pngBytes, iendOffset, 12);
            out.flush();
            return target.isFile() && target.length() > 0;
        } catch (IOException e) {
            target.delete();
            return false;
        }
    }

    /** Reads PNG tEXt chunks without decoding pixel data. */
    public static Map<String, String> readPngMetadata(File pngFile) {
        Map<String, String> map = new LinkedHashMap<>();
        if (pngFile == null || !pngFile.isFile() || pngFile.length() < 24) return map;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(pngFile)))) {
            byte[] sig = new byte[8];
            in.readFully(sig);
            for (int i = 0; i < 8; i++) if (sig[i] != PNG_SIG[i]) return map;
            while (true) {
                int len = in.readInt();
                byte[] typeBytes = new byte[4];
                in.readFully(typeBytes);
                String type = new String(typeBytes, StandardCharsets.US_ASCII);
                if (len < 0 || len > 4 * 1024 * 1024) break;
                if ("tEXt".equals(type)) {
                    byte[] data = new byte[len];
                    in.readFully(data);
                    int nul = -1;
                    for (int i = 0; i < data.length; i++) {
                        if (data[i] == 0) { nul = i; break; }
                    }
                    if (nul > 0) {
                        String k = new String(data, 0, nul, StandardCharsets.ISO_8859_1);
                        String v = new String(data, nul + 1, data.length - nul - 1, StandardCharsets.UTF_8);
                        map.put(k, v);
                    }
                } else {
                    long skipped = 0;
                    while (skipped < len) {
                        long s = in.skip(len - skipped);
                        if (s <= 0) break;
                        skipped += s;
                    }
                }
                in.readInt(); // CRC
                if ("IEND".equals(type)) break;
            }
        } catch (Exception ignored) {}
        return map;
    }
}
