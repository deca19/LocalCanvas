package com.localcanvas.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.StatFs;
import org.json.JSONObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Reports app-private storage usage across categories, cleans caches/orphans,
 * detects duplicates, backs up/restores settings & studios, and migrates preferences.
 */
public final class StorageCenter {
    private static final int SCHEMA_VERSION = 15;
    private final Context c;

    public StorageCenter(Context x) {
        c = x.getApplicationContext();
        migrateIfNeeded();
    }

    private void migrateIfNeeded() {
        SharedPreferences meta = c.getSharedPreferences("localcanvas_meta", Context.MODE_PRIVATE);
        int current = meta.getInt("schema_version", 14);
        if (current < SCHEMA_VERSION) {
            meta.edit().putInt("schema_version", SCHEMA_VERSION).apply();
        }
    }

    public long freeBytes() {
        return new StatFs(c.getFilesDir().getAbsolutePath()).getAvailableBytes();
    }

    public long directoryBytes(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        File[] a = f.listFiles();
        if (a != null) for (File x : a) n += directoryBytes(x);
        return n;
    }

    public long modelsBytes() { return directoryBytes(new File(c.getFilesDir(), "models")); }
    public long lorasBytes() { return directoryBytes(new File(c.getFilesDir(), "loras")); }
    public long vaesBytes() { return directoryBytes(new File(c.getFilesDir(), "vaes")); }
    public long galleryBytes() { return directoryBytes(new File(c.getFilesDir(), "gallery")); }
    public long projectsBytes() { return directoryBytes(new File(c.getFilesDir(), "projects")); }
    public long cacheBytes() { return directoryBytes(c.getCacheDir()); }

    public int cleanCacheAndOrphans() {
        int removed = 0;
        removed += deleteChildren(c.getCacheDir());
        removed += AtomicModelFile.cleanupStaleArtifacts(new File(c.getFilesDir(), "models"));
        removed += AtomicModelFile.cleanupStaleArtifacts(new File(c.getFilesDir(), "loras"));
        return removed;
    }

    private static int deleteChildren(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        int count = 0;
        for (File f : files) {
            if (f.isDirectory()) count += deleteChildren(f);
            if (f.delete()) count++;
        }
        return count;
    }

    public List<String> findDuplicateModels() {
        List<String> dupes = new ArrayList<>();
        File dir = new File(c.getFilesDir(), "models");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".model"));
        if (files == null) return dupes;
        Map<String, String> byHash = new HashMap<>();
        for (File f : files) {
            try {
                String h = ModelManager.hash(f);
                String prev = byHash.putIfAbsent(h, f.getName());
                if (prev != null) dupes.add(f.getName() + " == " + prev);
            } catch (Exception e) {
                DiagnosticsCenter.log("STORAGE_ERR", "해시 계산 실패(" + f.getName() + "): " + e.getMessage());
            }
        }
        return dupes;
    }

    public File exportBackup(CharacterStudio characters) throws Exception {
        JSONObject root = new JSONObject();
        root.put("schema", SCHEMA_VERSION);
        root.put("timestamp", System.currentTimeMillis());
        root.put("settings", new JSONObject(c.getSharedPreferences("v14_settings", Context.MODE_PRIVATE).getAll()));
        root.put("prompts", new JSONObject(c.getSharedPreferences("prompt_studio", Context.MODE_PRIVATE).getAll()));
        root.put("gallery_meta", new JSONObject(c.getSharedPreferences("gallery_meta", Context.MODE_PRIVATE).getAll()));
        root.put("characters", new JSONObject(characters.exportAllJson()));

        // Queue state is kept as JSON because it contains nested job configuration.
        // It is restored atomically and picked up on the next app start.
        File queue = new File(c.getFilesDir(), "queue_pending.json");
        if (queue.isFile()) {
            root.put("queue_pending", new String(Files.readAllBytes(queue.toPath()), StandardCharsets.UTF_8));
        }

        File backupDir = new File(c.getFilesDir(), "backups");
        backupDir.mkdirs();
        File out = new File(backupDir, "localcanvas_backup_" + System.currentTimeMillis() + ".json");
        byte[] payload = root.toString(2).getBytes(StandardCharsets.UTF_8);
        writeAtomically(out, payload);
        writeAtomically(new File(out.getPath() + ".sha256"),
                (sha256(payload) + "  " + out.getName() + "\n").getBytes(StandardCharsets.UTF_8));
        return out;
    }

    public boolean restoreLatestBackup(CharacterStudio characters) {
        File backupDir = new File(c.getFilesDir(), "backups");
        File[] files = backupDir.listFiles((d, n) -> n.endsWith(".json"));
        if (files == null || files.length == 0) return false;
        java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File backup : files) {
            try {
                byte[] payload = Files.readAllBytes(backup.toPath());
                File checksum = new File(backup.getPath() + ".sha256");
                if (checksum.isFile()) {
                    String expected = new String(Files.readAllBytes(checksum.toPath()), StandardCharsets.UTF_8).trim();
                    String actual = sha256(payload);
                    if (!expected.startsWith(actual + " ") && !expected.equals(actual)) {
                        throw new java.io.IOException("백업 SHA-256이 일치하지 않습니다");
                    }
                }
                String raw = new String(payload, StandardCharsets.UTF_8);
                JSONObject root = new JSONObject(raw);
                if (root.has("settings")) {
                    restorePrefs(c.getSharedPreferences("v14_settings", Context.MODE_PRIVATE), root.getJSONObject("settings"));
                }
                if (root.has("prompts")) {
                    restorePrefs(c.getSharedPreferences("prompt_studio", Context.MODE_PRIVATE), root.getJSONObject("prompts"));
                }
                if (root.has("gallery_meta")) {
                    restorePrefs(c.getSharedPreferences("gallery_meta", Context.MODE_PRIVATE), root.getJSONObject("gallery_meta"));
                }
                if (root.has("characters")) {
                    characters.importAllJson(root.getJSONObject("characters").toString());
                }
                if (root.has("queue_pending")) {
                    String queueJson = root.optString("queue_pending", "");
                    if (!queueJson.isEmpty()) {
                        writeAtomically(new File(c.getFilesDir(), "queue_pending.json"),
                                queueJson.getBytes(StandardCharsets.UTF_8));
                    }
                }
                return true;
            } catch (Exception e) {
                DiagnosticsCenter.log("BACKUP_ERR", "백업 복원 건너뜀(" + backup.getName() + "): " + e.getMessage());
            }
        }
        return false;
    }

    static void writeAtomically(File target, byte[] data) throws Exception {
        if (target == null || data == null) throw new IllegalArgumentException("백업 저장 대상이 없습니다");
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new java.io.IOException("백업 폴더를 만들 수 없습니다");
        File temp = new File(target.getPath() + ".part");
        try {
            Files.write(temp.toPath(), data);
            try {
                Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            if (temp.isFile()) temp.delete();
        }
    }

    static String sha256(byte[] data) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder out = new StringBuilder(64);
        for (byte b : digest) out.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        return out.toString();
    }

    private static void restorePrefs(SharedPreferences prefs, JSONObject obj) {
        SharedPreferences.Editor ed = prefs.edit();
        Iterator<String> keys = obj.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = obj.opt(k);
            if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) ed.putInt(k, (Integer) v);
            else if (v instanceof Long) ed.putLong(k, (Long) v);
            else if (v instanceof Double) ed.putFloat(k, ((Double) v).floatValue());
            else if (v instanceof String) ed.putString(k, (String) v);
        }
        ed.apply();
    }

    public String report() {
        long freeMb = freeBytes() / 1024 / 1024;
        String warn = freeMb < 2048 ? "\n⚠ 저장 공간 2GB 미만 경고!" : "";
        return "모델: " + modelsBytes() / 1024 / 1024 + " MB"
                + " · LoRA: " + lorasBytes() / 1024 / 1024 + " MB"
                + " · VAE: " + vaesBytes() / 1024 / 1024 + " MB\n"
                + "갤러리: " + galleryBytes() / 1024 / 1024 + " MB"
                + " · 프로젝트: " + projectsBytes() / 1024 / 1024 + " MB"
                + " · 캐시: " + cacheBytes() / 1024 / 1024 + " MB\n"
                + "사용 가능: " + freeMb + " MB" + warn;
    }
}
