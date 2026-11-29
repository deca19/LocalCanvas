package com.localcanvas.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedOutputStream;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Manages Webtoon / Storyboard projects: per-scene prompts, characters, models,
 * speech bubbles / SFX / text overlays, vertical scroll strip export with OOM guard, and JSON backup.
 */
public final class ProjectManager {
    private static final int MAX_STRIP_HEIGHT_PX = 16384;

    public static final class Scene {
        public final String id;
        public String title;
        public String prompt;
        public String negative;
        public String characterName;
        public String modelId;
        public String imagePath;
        /** Normalized panel image offset and scale; zero offset/1.0 is the legacy layout. */
        public float imageX = 0f;
        public float imageY = 0f;
        public float imageScale = 1f;
        public String dialogue;
        public String sfx;
        public float bubbleX = 0.5f;
        public float bubbleY = 0.18f;
        public float textSizeSp = 18f;
        public int spacingPx = 28;

        public Scene(String id, String title, String prompt) {
            this.id = id != null ? id : UUID.randomUUID().toString();
            this.title = title != null ? title : "장면";
            this.prompt = prompt != null ? prompt : "";
            this.negative = "";
            this.characterName = "";
            this.modelId = "sd15";
            this.imagePath = "";
            this.dialogue = "";
            this.sfx = "";
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("title", title);
                o.put("prompt", prompt);
                o.put("negative", negative);
                o.put("characterName", characterName);
                o.put("modelId", modelId);
                o.put("imagePath", imagePath);
                o.put("imageX", imageX);
                o.put("imageY", imageY);
                o.put("imageScale", imageScale);
                o.put("dialogue", dialogue);
                o.put("sfx", sfx);
                o.put("bubbleX", bubbleX);
                o.put("bubbleY", bubbleY);
                o.put("textSizeSp", textSizeSp);
                o.put("spacingPx", spacingPx);
            } catch (Exception e) {
                DiagnosticsCenter.log("PROJECT_ERR", "장면 직렬화 오류: " + e.getMessage());
            }
            return o;
        }

        public static Scene fromJson(JSONObject o) {
            Scene s = new Scene(o.optString("id"), o.optString("title", "장면"), o.optString("prompt", ""));
            s.negative = o.optString("negative", "");
            s.characterName = o.optString("characterName", "");
            s.modelId = o.optString("modelId", "sd15");
            s.imagePath = o.optString("imagePath", "");
        s.imageX = (float) o.optDouble("imageX", 0.0);
        s.imageY = (float) o.optDouble("imageY", 0.0);
        s.imageScale = (float) o.optDouble("imageScale", 1.0);
            s.dialogue = o.optString("dialogue", "");
            s.sfx = o.optString("sfx", "");
            s.bubbleX = (float) o.optDouble("bubbleX", 0.5);
            s.bubbleY = (float) o.optDouble("bubbleY", 0.18);
            s.textSizeSp = (float) o.optDouble("textSizeSp", 18.0);
            s.spacingPx = o.optInt("spacingPx", 28);
            return s;
        }
    }

    private final File root;

    public interface ExportObserver {
        void onProgress(int completedScenes, int totalScenes, String stage);
        boolean isCancelled();
    }

    public ProjectManager(Context c) {
        root = new File(c.getFilesDir(), "projects");
        root.mkdirs();
    }

    public File create(String id) throws IOException {
        if (id == null || !id.matches("[A-Za-z0-9._-]{1,64}")) {
            throw new IOException("프로젝트 이름이 올바르지 않습니다");
        }
        File f = new File(root, id);
        if (!f.exists() && !f.mkdirs()) throw new IOException("프로젝트 폴더를 만들 수 없습니다");
        new File(f, "scenes").mkdirs();
        return f;
    }

    public List<File> list() {
        File[] a = root.listFiles(File::isDirectory);
        return a == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(a));
    }

    public File scene(File project, String name) throws IOException {
        File f = new File(new File(project, "scenes"), name + ".txt");
        if (!f.getParentFile().exists() && !f.getParentFile().mkdirs()) {
            throw new IOException("장면 폴더를 만들 수 없습니다");
        }
        return f;
    }

    public File root() { return root; }

    /** Exports a complete project directory, including scene images, as a ZIP. */
    public File exportProjectArchive(File project, File outputDirectory) throws IOException {
        if (project == null || !project.isDirectory()) throw new IOException("프로젝트 폴더가 없습니다");
        String rootPath = root.getCanonicalPath() + File.separator;
        String projectPath = project.getCanonicalPath();
        if (!projectPath.startsWith(rootPath)) throw new IOException("허용되지 않은 프로젝트 경로입니다");
        if (outputDirectory == null) throw new IOException("백업 폴더가 없습니다");
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) throw new IOException("백업 폴더를 만들 수 없습니다");
        String safeName = project.getName().replaceAll("[^A-Za-z0-9._-]", "_");
        File out = new File(outputDirectory, safeName + "_" + System.currentTimeMillis() + ".zip");
        File temp = new File(out.getPath() + ".part");
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))) {
            zipDirectory(project, project, zip);
        } catch (IOException e) {
            if (temp.isFile()) temp.delete();
            throw e;
        }
        try {
            Files.move(temp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (temp.isFile()) temp.delete();
        }
        return out;
    }

    /** Imports a project ZIP into a new project directory after traversal/size validation. */
    public File importProjectArchive(File archive) throws IOException {
        if (archive == null || !archive.isFile()) throw new IOException("프로젝트 ZIP 파일이 없습니다");
        File rootDir = root.getCanonicalFile();
        if (!rootDir.exists() && !rootDir.mkdirs()) throw new IOException("프로젝트 폴더를 만들 수 없습니다");
        String base = archive.getName().replaceFirst("(?i)\\.zip$", "").replaceAll("[^A-Za-z0-9._-]", "_");
        if (base.isEmpty()) base = "imported_project";
        if (base.length() > 48) base = base.substring(0, 48);
        File destination = new File(rootDir, base);
        int suffix = 1;
        while (destination.exists()) destination = new File(rootDir, base + "_" + suffix++);
        File temp = new File(rootDir, ".import_" + UUID.randomUUID());
        if (!temp.mkdirs()) throw new IOException("임시 프로젝트 폴더를 만들 수 없습니다");
        long totalBytes = 0;
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
            ZipEntry entry;
            byte[] buffer = new byte[64 * 1024];
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > 10000) throw new IOException("ZIP 항목 수가 너무 많습니다");
                String name = entry.getName();
                if (!isSafeArchiveEntryName(name)) {
                    throw new IOException("허용되지 않은 ZIP 경로입니다");
                }
                File target = new File(temp, name);
                String tempPath = temp.getCanonicalPath() + File.separator;
                if (!target.getCanonicalPath().startsWith(tempPath)) throw new IOException("ZIP 경로가 프로젝트 밖을 가리킵니다");
                if (entry.isDirectory()) {
                    if (!target.exists() && !target.mkdirs()) throw new IOException("ZIP 폴더를 만들 수 없습니다");
                } else {
                    File parent = target.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("ZIP 폴더를 만들 수 없습니다");
                    try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(target))) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            totalBytes += read;
                            if (totalBytes > 1024L * 1024L * 1024L) throw new IOException("압축 해제 크기가 1GB를 초과합니다");
                            out.write(buffer, 0, read);
                        }
                    }
                }
                zip.closeEntry();
            }
        } catch (IOException e) {
            deleteRecursively(temp);
            throw e;
        }
        if (!new File(temp, "storyboard.json").isFile()) {
            deleteRecursively(temp);
            throw new IOException("storyboard.json이 없는 프로젝트 ZIP입니다");
        }
        try {
            Files.move(temp.toPath(), destination.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temp.toPath(), destination.toPath());
        } catch (IOException e) {
            deleteRecursively(temp);
            throw e;
        }
        return destination;
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        file.delete();
    }

    /** Returns whether a ZIP entry is a relative, slash-normalized project path. */
    static boolean isSafeArchiveEntryName(String name) {
        return name != null && !name.isEmpty() && !name.startsWith("/") && !name.startsWith("\\")
                && !name.contains("\\") && !name.contains("../") && !name.equals("..") && !name.startsWith("../");
    }

    private static void zipDirectory(File current, File base, ZipOutputStream zip) throws IOException {
        File[] children = current.listFiles();
        if (children == null) throw new IOException("프로젝트 파일을 읽을 수 없습니다: " + current.getName());
        for (File child : children) {
            String entryName = base.toPath().relativize(child.toPath()).toString().replace(File.separatorChar, '/');
            if (child.isDirectory()) {
                zipDirectory(child, base, zip);
            } else if (child.isFile()) {
                zip.putNextEntry(new ZipEntry(entryName));
                try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(child))) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) zip.write(buffer, 0, read);
                } finally {
                    zip.closeEntry();
                }
            }
        }
    }

    public List<Scene> loadScenes(File project) {
        List<Scene> out = new ArrayList<>();
        File manifest = new File(project, "storyboard.json");
        if (!manifest.isFile()) return out;
        try {
            String raw = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
            JSONObject root = raw.trim().startsWith("{") ? new JSONObject(raw) : null;
            JSONArray arr = root != null ? root.optJSONArray("scenes") : new JSONArray(raw);
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                out.add(Scene.fromJson(arr.getJSONObject(i)));
            }
        } catch (Exception e) {
            DiagnosticsCenter.log("PROJECT_ERR", "스토리보드 로드 실패: " + e.getMessage());
        }
        return out;
    }

    public void saveScenes(File project, List<Scene> scenes) throws IOException {
        JSONArray arr = new JSONArray();
        for (Scene s : scenes) arr.put(s.toJson());
        File manifest = new File(project, "storyboard.json");
        File temp = new File(project, "storyboard.json.tmp");
        File backup = new File(project, "storyboard.json.bak");
        try {
            JSONObject root = new JSONObject();
            root.put("schemaVersion", 1);
            root.put("scenes", arr);
            Files.write(temp.toPath(), root.toString(2).getBytes(StandardCharsets.UTF_8));
            if (manifest.isFile()) Files.copy(manifest.toPath(), backup.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(temp.toPath(), manifest.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp.toPath(), manifest.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (!manifest.isFile() && backup.isFile()) {
                try { Files.copy(backup.toPath(), manifest.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                catch (IOException ignored) {}
            }
            throw e;
        } catch (org.json.JSONException e) {
            throw new IOException("스토리보드 JSON 직렬화 실패", e);
        } finally {
            if (temp.isFile()) temp.delete();
        }
    }

    /** Exports memory-bounded PNG segments without allocating one full-height bitmap. */
    public List<File> exportWebtoonSegments(File project, int targetWidth, int maxSegmentHeight) throws IOException {
        return exportWebtoonSegments(project, targetWidth, maxSegmentHeight, Bitmap.CompressFormat.PNG, "png", null);
    }

    /** Exports memory-bounded JPEG segments for sharing and print workflows. */
    public List<File> exportWebtoonSegmentsJpeg(File project, int targetWidth, int maxSegmentHeight) throws IOException {
        return exportWebtoonSegments(project, targetWidth, maxSegmentHeight, Bitmap.CompressFormat.JPEG, "jpg", null);
    }

    public List<File> exportWebtoonSegments(File project, int targetWidth, int maxSegmentHeight,
                                             Bitmap.CompressFormat format, String extension,
                                             ExportObserver observer) throws IOException {
        return exportWebtoonSegmentsInternal(project, targetWidth, maxSegmentHeight, format, extension, observer);
    }

    private List<File> exportWebtoonSegmentsInternal(File project, int targetWidth, int maxSegmentHeight,
                                                      Bitmap.CompressFormat format, String extension,
                                                      ExportObserver observer) throws IOException {
        List<Scene> scenes = loadScenes(project);
        if (scenes.isEmpty()) throw new IOException("내보낼 장면이 없습니다");
        int totalScenes = scenes.size();
        int width = Math.max(400, Math.min(2160, targetWidth));
        int limit = Math.max(1024, Math.min(16384, maxSegmentHeight));
        long budgetHeight = (32L * 1024L * 1024L) / Math.max(1L, width * 4L);
        limit = Math.min(limit, (int) Math.max(1024L, budgetHeight));
        List<File> outputs = new ArrayList<>();
        List<Bitmap> panels = new ArrayList<>();
        List<Integer> gaps = new ArrayList<>();
        long segmentHeight = 0;
        int part = 1;
        try {
            for (Scene scene : scenes) {
                checkExportCancelled(observer);
                Bitmap panel = renderPanel(scene, width);
                int spacing = Math.max(0, scene.spacingPx);
                if (panel.getHeight() > limit) {
                    panel.recycle();
                    throw new IOException("한 컷이 분할 높이 제한보다 큽니다: " + scene.title);
                }
                if (!panels.isEmpty() && segmentHeight + spacing + panel.getHeight() > limit) {
                    outputs.add(writeSegment(project, panels, gaps, width, (int) segmentHeight, part++, format, extension));
                    for (Bitmap old : panels) old.recycle();
                    panels.clear();
                    gaps.clear();
                    segmentHeight = 0;
                }
                panels.add(panel);
                gaps.add(spacing);
                segmentHeight += panel.getHeight() + spacing;
                if (observer != null) observer.onProgress(outputs.size(), totalScenes, "장면 " + outputs.size() + "/" + totalScenes);
            }
            checkExportCancelled(observer);
            if (!panels.isEmpty()) outputs.add(writeSegment(project, panels, gaps, width, (int) segmentHeight, part, format, extension));
            return outputs;
        } finally {
            for (Bitmap panel : panels) if (panel != null && !panel.isRecycled()) panel.recycle();
        }
    }

    private static void checkExportCancelled(ExportObserver observer) throws CancellationException {
        if (observer != null && observer.isCancelled()) throw new CancellationException("웹툰 내보내기가 취소되었습니다");
    }

    private static Bitmap renderPanel(Scene s, int width) throws IOException {
        Bitmap src = (s.imagePath != null && new File(s.imagePath).isFile())
                ? GalleryRepository.decodeDownsampled(new File(s.imagePath), width, width * 2) : null;
        int panelH = src != null ? Math.max(200, (src.getHeight() * width) / Math.max(1, src.getWidth())) : (width * 3) / 4;
        Bitmap panel = Bitmap.createBitmap(width, panelH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(panel);
        c.drawColor(Color.WHITE);
        if (src != null) {
            drawSceneImage(c, src, s, width, panelH);
            src.recycle();
        } else {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF222233); c.drawRect(0, 0, width, panelH, p);
            p.setColor(0xFFAAAABD); p.setTextSize(28f); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(s.title, width / 2f, panelH / 2f, p);
        }
        drawBubbleAndSfx(c, s, width, panelH);
        return panel;
    }

    private static File writeSegment(File project, List<Bitmap> panels, List<Integer> gaps, int width, int height,
                                     int part, Bitmap.CompressFormat format, String extension) throws IOException {
        if (project.getUsableSpace() < 16L * 1024L * 1024L) throw new IOException("분할 내보내기에 필요한 저장 공간이 부족합니다");
        Bitmap segment = Bitmap.createBitmap(width, Math.max(1, height), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(segment); c.drawColor(Color.WHITE);
        int y = 0;
        for (int i = 0; i < panels.size(); i++) {
            Bitmap panel = panels.get(i);
            c.drawBitmap(panel, 0, y, null);
            y += panel.getHeight() + (i < gaps.size() ? Math.max(0, gaps.get(i)) : 0);
        }
        File out = new File(project, String.format(java.util.Locale.US, "webtoon_part_%02d.%s", part, extension));
        File temp = new File(out.getPath() + ".part");
        try (BufferedOutputStream stream = new BufferedOutputStream(new FileOutputStream(temp))) {
            if (!segment.compress(format, 95, stream)) throw new IOException("웹툰 분할 이미지 인코딩 실패");
        } finally { segment.recycle(); }
        try {
            Files.move(temp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally { if (temp.isFile()) temp.delete(); }
        return out;
    }

    public void moveScene(File project, int fromIndex, int toIndex) throws IOException {
        List<Scene> scenes = loadScenes(project);
        if (fromIndex < 0 || toIndex < 0 || fromIndex >= scenes.size() || toIndex >= scenes.size()) return;
        Collections.swap(scenes, fromIndex, toIndex);
        saveScenes(project, scenes);
    }

    public void duplicateScene(File project, int index) throws IOException {
        List<Scene> scenes = loadScenes(project);
        if (index < 0 || index >= scenes.size()) return;
        Scene src = scenes.get(index);
        Scene copy = Scene.fromJson(src.toJson());
        Scene cloned = new Scene(UUID.randomUUID().toString(), src.title + " (복사)", copy.prompt);
        cloned.negative = copy.negative;
        cloned.characterName = copy.characterName;
        cloned.modelId = copy.modelId;
        cloned.imagePath = copy.imagePath;
        cloned.imageX = copy.imageX;
        cloned.imageY = copy.imageY;
        cloned.imageScale = copy.imageScale;
        cloned.dialogue = copy.dialogue;
        cloned.sfx = copy.sfx;
        cloned.bubbleX = copy.bubbleX;
        cloned.bubbleY = copy.bubbleY;
        cloned.textSizeSp = copy.textSizeSp;
        cloned.spacingPx = copy.spacingPx;
        scenes.add(index + 1, cloned);
        saveScenes(project, scenes);
    }

    /** Renders a real vertical Webtoon strip PNG with OOM-safe height limit. */
    public File exportWebtoonStrip(File project, int targetWidth) throws IOException {
        List<Scene> scenes = loadScenes(project);
        if (scenes.isEmpty()) throw new IOException("내보낼 장면이 없습니다");
        int width = Math.max(400, Math.min(1440, targetWidth));
        List<Bitmap> panels = new ArrayList<>();
        long totalHeight = 0;
        try {
            for (Scene s : scenes) {
                Bitmap src = (s.imagePath != null && new File(s.imagePath).isFile())
                        ? GalleryRepository.decodeDownsampled(new File(s.imagePath), width, width * 2) : null;
                int panelH = src != null ? Math.max(200, (src.getHeight() * width) / Math.max(1, src.getWidth())) : (width * 3) / 4;
                if (totalHeight + panelH + Math.max(0, s.spacingPx) > MAX_STRIP_HEIGHT_PX) {
                    if (src != null) src.recycle();
                    throw new IOException("웹툰 세로 길이가 최대 한도(" + MAX_STRIP_HEIGHT_PX + "px)를 초과합니다. 장면 수를 나누어 내보내세요.");
                }
                Bitmap panel = Bitmap.createBitmap(width, panelH, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(panel);
                c.drawColor(Color.WHITE);
                if (src != null) {
                    drawSceneImage(c, src, s, width, panelH);
                    src.recycle();
                } else {
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(0xFF222233);
                    c.drawRect(0, 0, width, panelH, p);
                    p.setColor(0xFFAAAABD);
                    p.setTextSize(28f);
                    p.setTextAlign(Paint.Align.CENTER);
                    c.drawText(s.title, width / 2f, panelH / 2f, p);
                }
                drawBubbleAndSfx(c, s, width, panelH);
                panels.add(panel);
                totalHeight += panelH + Math.max(0, s.spacingPx);
            }

            Bitmap strip = Bitmap.createBitmap(width, (int) Math.max(1L, totalHeight), Bitmap.Config.ARGB_8888);
            Canvas outCanvas = new Canvas(strip);
            outCanvas.drawColor(Color.WHITE);
            int y = 0;
            for (int i = 0; i < panels.size(); i++) {
                Bitmap p = panels.get(i);
                outCanvas.drawBitmap(p, 0, y, null);
                y += p.getHeight() + Math.max(0, scenes.get(i).spacingPx);
            }

            File outFile = new File(project, "webtoon_export_" + System.currentTimeMillis() + ".png");
            try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile))) {
                if (!strip.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IOException("PNG 인코딩 실패");
                }
            } finally {
                strip.recycle();
            }
            return outFile;
        } finally {
            for (Bitmap p : panels) {
                if (p != null && !p.isRecycled()) p.recycle();
            }
        }
    }

    private static void drawSceneImage(Canvas c, Bitmap src, Scene s, int width, int height) {
        float scale = Math.max(0.25f, Math.min(4f, s.imageScale));
        int drawW = Math.max(1, Math.round(width * scale));
        int drawH = Math.max(1, Math.round(height * scale));
        Bitmap scaled = Bitmap.createScaledBitmap(src, drawW, drawH, true);
        float x = width / 2f + Math.max(-1f, Math.min(1f, s.imageX)) * width - drawW / 2f;
        float y = height / 2f + Math.max(-1f, Math.min(1f, s.imageY)) * height - drawH / 2f;
        c.drawBitmap(scaled, x, y, null);
        if (scaled != src) scaled.recycle();
    }

    private static void drawBubbleAndSfx(Canvas c, Scene s, int w, int h) {
        if (s.dialogue != null && !s.dialogue.trim().isEmpty()) {
            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(Color.BLACK);
            textPaint.setTextSize(Math.max(20f, s.textSizeSp * 2f));
            textPaint.setTextAlign(Paint.Align.CENTER);
            float cx = Math.max(0.15f, Math.min(0.85f, s.bubbleX)) * w;
            float cy = Math.max(0.12f, Math.min(0.88f, s.bubbleY)) * h;
            float tw = textPaint.measureText(s.dialogue.trim());
            float padX = 34f, padY = 24f;
            RectF oval = new RectF(cx - tw / 2f - padX, cy - textPaint.getTextSize() - padY,
                    cx + tw / 2f + padX, cy + padY);
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(Color.WHITE);
            c.drawRoundRect(oval, 36f, 36f, fill);
            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(4f);
            stroke.setColor(Color.BLACK);
            c.drawRoundRect(oval, 36f, 36f, stroke);
            c.drawText(s.dialogue.trim(), cx, cy, textPaint);
        }
        if (s.sfx != null && !s.sfx.trim().isEmpty()) {
            Paint sfxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sfxPaint.setColor(0xFFFF4D6D);
            sfxPaint.setTextSize(42f);
            sfxPaint.setFakeBoldText(true);
            c.drawText(s.sfx.trim(), w * 0.08f, h * 0.88f, sfxPaint);
        }
    }
}
