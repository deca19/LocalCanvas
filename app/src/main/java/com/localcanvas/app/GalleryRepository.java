package com.localcanvas.app;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.LruCache;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.Set;
import java.util.Map;

/**
 * Asynchronous gallery repository with LruCache thumbnails, pagination,
 * PNG metadata inspection, favorites/tags, and MediaStore export.
 */
public final class GalleryRepository {
    private static final long DISK_THUMBNAIL_LIMIT_BYTES = 32L * 1024L * 1024L;
    public enum SortOrder { RECENT, OLDEST, NAME, FAVORITES }
    public interface ThumbnailCallback {
        void onLoaded(File file, Bitmap thumb);
    }

    public static final class GalleryItem {
        public final File file;
        public final boolean favorite;
        public final String tags;
        public final String folder;
        public final Map<String, String> pngMeta;

        GalleryItem(File f, boolean fav, String tags, String folder, Map<String, String> meta) {
            this.file = f;
            this.favorite = fav;
            this.tags = tags;
            this.folder = folder;
            this.pngMeta = meta;
        }
    }

    private static final LruCache<String, Bitmap> THUMB_CACHE = new LruCache<String, Bitmap>(24 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };

    private final Context context;
    private final File galleryDir;
    private final File thumbnailDir;
    private final SharedPreferences prefs;

    public GalleryRepository(Context c) {
        this.context = c.getApplicationContext();
        this.galleryDir = new File(context.getFilesDir(), "gallery");
        this.galleryDir.mkdirs();
        this.thumbnailDir = new File(context.getCacheDir(), "gallery-thumbnails");
        this.thumbnailDir.mkdirs();
        this.prefs = context.getSharedPreferences("gallery_meta", Context.MODE_PRIVATE);
    }

    public File directory() { return galleryDir; }

    public List<GalleryItem> listPaged(String search, boolean favoritesOnly, int offset, int limit) {
        return listPaged(search, favoritesOnly, offset, limit, SortOrder.RECENT, "");
    }

    public List<GalleryItem> listPaged(String search, boolean favoritesOnly, int offset, int limit,
                                       SortOrder sortOrder) {
        return listPaged(search, favoritesOnly, offset, limit, sortOrder, "");
    }

    /** Lists gallery items while optionally restricting them to one user folder. */
    public List<GalleryItem> listPaged(String search, boolean favoritesOnly, int offset, int limit,
                                       SortOrder sortOrder, String folderFilter) {
        File[] files = galleryDir.listFiles((d, n) -> n.toLowerCase(Locale.US).endsWith(".png"));
        List<GalleryItem> result = new ArrayList<>();
        if (files == null || files.length == 0) return result;
        SortOrder order = sortOrder == null ? SortOrder.RECENT : sortOrder;
        Comparator<File> byDate = (a, b) -> Long.compare(b.lastModified(), a.lastModified());
        if (order == SortOrder.OLDEST) byDate = (a, b) -> Long.compare(a.lastModified(), b.lastModified());
        else if (order == SortOrder.NAME) byDate = (a, b) -> a.getName().compareToIgnoreCase(b.getName());
        Arrays.sort(files, byDate);
        String q = search == null ? "" : search.trim().toLowerCase(Locale.US);

        List<GalleryItem> filtered = new ArrayList<>();
        for (File f : files) {
            String key = f.getName();
            boolean fav = prefs.getBoolean("fav." + key, false);
            String tags = prefs.getString("tag." + key, "");
            String folder = normalizeFolder(prefs.getString("folder." + key, ""));
            if (favoritesOnly && !fav) continue;
            String wantedFolder = normalizeFolder(folderFilter);
            if (!wantedFolder.isEmpty() && !wantedFolder.equals(folder)) continue;
            Map<String, String> meta = ImageEditProcessor.readPngMetadata(f);
            if (!q.isEmpty()) {
                String haystack = (key + " " + tags + " " + meta.toString()).toLowerCase(Locale.US);
                if (!haystack.contains(q)) continue;
            }
            filtered.add(new GalleryItem(f, fav, tags, folder, meta));
        }
        if (order == SortOrder.FAVORITES) {
            filtered.sort((a, b) -> {
                if (a.favorite != b.favorite) return a.favorite ? -1 : 1;
                return Long.compare(b.file.lastModified(), a.file.lastModified());
            });
        }

        int start = Math.max(0, Math.min(offset, filtered.size()));
        int end = Math.min(filtered.size(), start + Math.max(1, limit));
        return filtered.subList(start, end);
    }

    public void loadThumbnailAsync(File file, int maxW, int maxH, ThumbnailCallback callback) {
        String key = thumbnailKey(file, maxW, maxH);
        Bitmap cached = THUMB_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) {
            callback.onLoaded(file, cached);
            return;
        }
        TaskRuntime.decodeExecutor().submit(() -> {
            Bitmap bmp = decodeDiskThumbnail(key);
            if (bmp == null) bmp = decodeDownsampled(file, maxW, maxH);
            if (bmp != null) {
                THUMB_CACHE.put(key, bmp);
                writeDiskThumbnail(key, bmp);
            }
            callback.onLoaded(file, bmp);
        });
    }

    /** Returns a content-derived key so stale thumbnails cannot outlive a source change. */
    static String thumbnailKey(File file, int maxW, int maxH) {
        String source = file == null ? "null" : file.getAbsolutePath() + "|"
                + file.length() + "|" + file.lastModified() + "|"
                + Math.max(1, maxW) + "x" + Math.max(1, maxH);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(source.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) hex.append(String.format(Locale.US, "%02x", b & 0xff));
            return hex.toString();
        } catch (Exception ignored) {
            return Integer.toHexString(source.hashCode());
        }
    }

    private Bitmap decodeDiskThumbnail(String key) {
        File cached = new File(thumbnailDir, key + ".png");
        if (!cached.isFile() || cached.length() == 0) return null;
        Bitmap bitmap = BitmapFactory.decodeFile(cached.getAbsolutePath());
        if (bitmap == null) cached.delete();
        return bitmap;
    }

    private void writeDiskThumbnail(String key, Bitmap bitmap) {
        File target = new File(thumbnailDir, key + ".png");
        File temp = new File(thumbnailDir, key + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)) throw new java.io.IOException("thumbnail encode failed");
            out.getFD().sync();
            if (!temp.renameTo(target)) {
                try (FileInputStream in = new FileInputStream(temp);
                     FileOutputStream copy = new FileOutputStream(target)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) copy.write(buffer, 0, read);
                    copy.getFD().sync();
                }
                temp.delete();
            }
            pruneDiskThumbnailCache(DISK_THUMBNAIL_LIMIT_BYTES);
        } catch (Exception ignored) {
            temp.delete();
        }
    }

    /** Removes oldest derived thumbnails until the cache is within its storage budget. */
    private void pruneDiskThumbnailCache(long maxBytes) {
        File[] files = thumbnailDir.listFiles((dir, name) -> name.endsWith(".png"));
        if (files == null) return;
        long total = 0L;
        for (File file : files) total += Math.max(0L, file.length());
        if (total <= maxBytes) return;
        java.util.Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File file : files) {
            if (total <= maxBytes) break;
            long length = Math.max(0L, file.length());
            if (file.delete()) total -= length;
        }
    }

    /** Clears only derived thumbnails; gallery images and metadata remain untouched. */
    public void clearThumbnailCache() {
        File[] files = thumbnailDir.listFiles();
        if (files == null) return;
        for (File file : files) if (file.isFile()) file.delete();
        THUMB_CACHE.evictAll();
    }

    public static Bitmap decodeDownsampled(File file, int maxW, int maxH) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / sample > maxW * 2 || o.outHeight / sample > maxH * 2) sample *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = Math.max(1, sample);
        return BitmapFactory.decodeFile(file.getAbsolutePath(), o);
    }

    public void setFavorite(File file, boolean fav) {
        prefs.edit().putBoolean("fav." + file.getName(), fav).apply();
    }

    public void setTags(File file, String tags) {
        prefs.edit().putString("tag." + file.getName(), tags != null ? tags.trim() : "").apply();
    }

    /** Assigns an image to a named local folder. Empty means the inbox/root folder. */
    public void setFolder(File file, String folder) {
        String normalized = normalizeFolder(folder);
        prefs.edit().putString("folder." + file.getName(), normalized).apply();
    }

    public String folderOf(File file) {
        return normalizeFolder(prefs.getString("folder." + file.getName(), ""));
    }

    /** Returns persisted folders plus the implicit inbox folder when images exist. */
    public List<String> listFolders() {
        Set<String> folders = new LinkedHashSet<>();
        folders.add("");
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (!e.getKey().startsWith("folder.")) continue;
            String folder = normalizeFolder(String.valueOf(e.getValue()));
            if (!folder.isEmpty()) folders.add(folder);
        }
        List<String> result = new ArrayList<>(folders);
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    /** Safe folder names prevent path-like metadata and keep filtering deterministic. */
    public static String normalizeFolder(String folder) {
        if (folder == null) return "";
        String value = folder.trim().replaceAll("[\\r\\n\\\\/]", "_");
        if (value.length() > 48) value = value.substring(0, 48).trim();
        return value;
    }

    public boolean delete(File file) {
        prefs.edit().remove("fav." + file.getName()).remove("tag." + file.getName())
                .remove("folder." + file.getName()).apply();
        return file.delete();
    }

    public Uri exportToMediaStore(File pngFile) throws Exception {
        if (pngFile == null || !pngFile.isFile() || pngFile.length() == 0) {
            throw new java.io.FileNotFoundException("내보낼 이미지 파일이 없습니다");
        }
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, pngFile.getName());
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LocalCanvas");
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
        }
        Uri uri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) throw new IllegalStateException("MediaStore 항목을 생성할 수 없습니다");
        try (FileInputStream in = new FileInputStream(pngFile);
             OutputStream out = context.getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IllegalStateException("MediaStore 출력 스트림 열기 실패");
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            out.flush();
        } catch (Exception e) {
            context.getContentResolver().delete(uri, null, null);
            throw e;
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Images.Media.IS_PENDING, 0);
            if (context.getContentResolver().update(uri, ready, null, null) != 1) {
                context.getContentResolver().delete(uri, null, null);
                throw new IllegalStateException("MediaStore 항목을 공개 상태로 전환할 수 없습니다");
            }
        }
        return uri;
    }
}
