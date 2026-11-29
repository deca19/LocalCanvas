package com.localcanvas.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Persistent, copy-on-import reference images for IP-Adapter generation. */
public final class ReferenceImageStore {
    public enum Role { CHARACTER, STYLE, OUTFIT, COMPOSITION, COLOR }
    public static final class Reference {
        public final String id;
        public final Role role;
        public final File file;
        public final float strength;
        Reference(String i, Role r, File f, float s) { id = i; role = r; file = f; strength = s; }
    }

    private final Context context;
    private final File root;
    private final SharedPreferences prefs;
    public ReferenceImageStore(Context c) {
        context = c.getApplicationContext();
        root = new File(context.getFilesDir(), "references");
        root.mkdirs();
        prefs = context.getSharedPreferences("ip_adapter_references", Context.MODE_PRIVATE);
    }

    public Reference importUri(Uri uri, Role role, float strength) throws Exception {
        if (uri == null || role == null) throw new IllegalArgumentException("참조 이미지가 없습니다");
        String id = UUID.randomUUID().toString();
        File out = new File(root, id + ".png");
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream fos = new FileOutputStream(out)) {
            if (in == null) throw new IllegalStateException("참조 이미지 스트림을 열 수 없습니다");
            byte[] buf = new byte[64 * 1024]; int n;
            while ((n = in.read(buf)) != -1) fos.write(buf, 0, n);
        }
        prefs.edit().putString(id + ".role", role.name())
                .putFloat(id + ".strength", clampForStorage(strength)).apply();
        return new Reference(id, role, out, clampForStorage(strength));
    }

    public List<Reference> list(Role role) {
        List<Reference> out = new ArrayList<>();
        File[] files = root.listFiles((d, n) -> n.endsWith(".png"));
        if (files == null) return out;
        for (File f : files) {
            String id = f.getName().substring(0, f.getName().length() - 4);
            Role r; try { r = Role.valueOf(prefs.getString(id + ".role", Role.CHARACTER.name())); }
            catch (Exception e) { continue; }
            if (role == null || role == r) out.add(new Reference(id, r, f,
                    clampForStorage(prefs.getFloat(id + ".strength", 0.8f))));
        }
        Collections.sort(out, (a, b) -> a.id.compareTo(b.id));
        return out;
    }

    public void setStrength(String id, float strength) { if (id != null) prefs.edit().putFloat(id + ".strength", clampForStorage(strength)).apply(); }
    public void setRole(String id, Role role) {
        if (id == null || role == null || id.trim().isEmpty()) return;
        prefs.edit().putString(id.trim() + ".role", role.name()).apply();
    }
    public boolean remove(String id) {
        if (id == null) return false;
        File f = new File(root, id + ".png");
        prefs.edit().remove(id + ".role").remove(id + ".strength").apply();
        return !f.exists() || f.delete();
    }
    /** IP-Adapter accepts the same 0..2 range used by the DGL graph. */
    static float clampForStorage(float v) {
        if (!Float.isFinite(v)) return 0.8f;
        return Math.max(0f, Math.min(2f, v));
    }
}


