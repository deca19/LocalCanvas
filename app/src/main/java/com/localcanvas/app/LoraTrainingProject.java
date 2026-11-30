package com.localcanvas.app;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.security.MessageDigest;

/** Local LoRA dataset and training configuration. The native trainer is separate. */
public final class LoraTrainingProject {
    public final String id;
    public String name;
    public String architecture;
    public String triggerWords;
    public int rank = 16;
    public int steps = 1200;
    public float learningRate = 0.0001f;
    public final List<String> imagePaths = new ArrayList<>();
    public final List<String> captions = new ArrayList<>();

    public LoraTrainingProject(String id, String name) {
        this.id = id == null || id.isEmpty() ? UUID.randomUUID().toString() : id;
        this.name = name == null ? "새 LoRA" : name;
        this.architecture = "SD 1.5";
        this.triggerWords = "";
    }

    public void addImage(File image, String caption) throws IOException {
        if (image == null || !image.isFile() || image.length() == 0) throw new IOException("유효한 학습 이미지를 선택하세요");
        String path = image.getCanonicalPath();
        if (imagePaths.contains(path)) return;
        imagePaths.add(path);
        captions.add(caption == null ? "" : caption.trim());
    }

    public void removeImage(int index) {
        if (index < 0 || index >= imagePaths.size()) return;
        imagePaths.remove(index);
        captions.remove(index);
    }

    public void setCaption(int index, String caption) {
        if (index >= 0 && index < captions.size()) captions.set(index, caption == null ? "" : caption.trim());
    }

    /**
     * Imports adjacent UTF-8 sidecar captions (image.png -> image.txt).
     * This is deterministic dataset tooling, not an AI image-captioning model.
     * Existing non-empty captions are preserved unless overwrite is requested.
     */
    public int importSidecarCaptions(boolean overwrite) throws IOException {
        int imported = 0;
        for (int i = 0; i < imagePaths.size(); i++) {
            File image = new File(imagePaths.get(i));
            String name = image.getName();
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            File sidecar = new File(image.getParentFile(), base + ".txt");
            if (!sidecar.isFile() || sidecar.length() == 0) continue;
            String caption = new String(Files.readAllBytes(sidecar.toPath()), StandardCharsets.UTF_8)
                    .replace('\r', ' ').replace('\n', ' ').trim();
            if (caption.isEmpty()) continue;
            String previous = i < captions.size() ? captions.get(i) : "";
            if (!overwrite && previous != null && !previous.trim().isEmpty()) continue;
            while (captions.size() <= i) captions.add("");
            captions.set(i, caption);
            imported++;
        }
        return imported;
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (name.trim().isEmpty()) errors.add("LoRA 이름이 비어 있습니다");
        if (architecture == null || architecture.trim().isEmpty()) errors.add("기본 모델 아키텍처를 선택하세요");
        if (imagePaths.size() < 3) errors.add("학습 이미지는 최소 3개가 필요합니다");
        if (captions.size() > imagePaths.size()) errors.add("캡션 수가 학습 이미지 수보다 많습니다");
        if (triggerWords.trim().isEmpty()) errors.add("트리거 단어를 입력하세요");
        if (rank < 1 || rank > 128) errors.add("Rank는 1~128 범위여야 합니다");
        if (steps < 100 || steps > 100000) errors.add("Steps는 100~100000 범위여야 합니다");
        if (learningRate <= 0f || learningRate > 1f) errors.add("Learning rate가 올바르지 않습니다");
        for (String path : imagePaths) if (!new File(path).isFile()) errors.add("누락된 이미지: " + path);
        return errors;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("schemaVersion", 1);
            o.put("id", id); o.put("name", name); o.put("architecture", architecture);
            o.put("triggerWords", triggerWords); o.put("rank", rank); o.put("steps", steps);
            o.put("learningRate", learningRate);
            JSONArray data = new JSONArray();
            for (int i = 0; i < imagePaths.size(); i++) {
                JSONObject item = new JSONObject();
                item.put("path", imagePaths.get(i));
                item.put("caption", i < captions.size() ? captions.get(i) : "");
                data.put(item);
            }
            o.put("images", data);
        } catch (Exception e) { throw new IllegalStateException("LoRA 프로젝트 직렬화 실패", e); }
        return o;
    }

    public void save(File directory) throws IOException {
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("LoRA 프로젝트 폴더를 만들 수 없습니다");
        File temp = new File(directory, "project.json.tmp");
        File target = new File(directory, "project.json");
        try {
            Files.write(temp.toPath(), toJson().toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (org.json.JSONException e) {
            throw new IOException("LoRA 프로젝트 JSON 저장 실패", e);
        }
        try { Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
        finally { if (temp.isFile()) temp.delete(); }
    }

    /**
     * Exports a deterministic JSONL dataset manifest for an external trainer.
     * This prepares data only; it never claims to perform LoRA optimization.
     */
    public File exportDatasetManifest(File directory) throws IOException {
        if (directory == null) throw new IOException("데이터셋 폴더가 없습니다");
        List<String> errors = validate();
        if (!errors.isEmpty()) throw new IOException("학습 데이터 검증 실패: " + String.join(", ", errors));
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("데이터셋 폴더를 만들 수 없습니다");
        File temp = new File(directory, "metadata.jsonl.tmp");
        File target = new File(directory, "metadata.jsonl");
        StringBuilder out = new StringBuilder();
        try {
            for (int i = 0; i < imagePaths.size(); i++) {
                JSONObject item = new JSONObject();
                item.put("file_name", new File(imagePaths.get(i)).getName());
                item.put("absolute_path", imagePaths.get(i));
                item.put("text", i < captions.size() ? captions.get(i) : "");
                item.put("sha256", sha256(new File(imagePaths.get(i))));
                out.append(item.toString()).append('\n');
            }
            Files.write(temp.toPath(), out.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (org.json.JSONException e) {
            throw new IOException("데이터셋 매니페스트 생성 실패", e);
        } finally {
            if (temp.isFile()) temp.delete();
        }
    }

    /**
     * Returns a neutral configuration understood by external LoRA trainers.
     * The Android app only prepares and validates the dataset; it does not
     * execute training or create a LoRA checkpoint.
     */
    public JSONObject trainerConfigJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("schemaVersion", 1);
            o.put("format", "localcanvas-external-lora-preflight");
            o.put("projectId", id);
            o.put("projectName", name);
            o.put("baseArchitecture", architecture);
            o.put("triggerWords", triggerWords);
            o.put("networkModule", "lora");
            o.put("rank", rank);
            o.put("steps", steps);
            o.put("learningRate", learningRate);
            o.put("datasetManifest", "metadata.jsonl");
            o.put("imagesDirectory", "images");
            o.put("outputPrefix", id + "_lora");
            o.put("requiresExternalTrainer", true);
            o.put("trainingPerformedByApp", false);
            o.put("note", "이 파일은 외부 LoRA 트레이너용 설정입니다. LocalCanvas Android 앱은 LoRA 학습을 수행하지 않습니다.");
        } catch (org.json.JSONException e) {
            throw new IllegalStateException("외부 학습 설정 생성 실패", e);
        }
        return o;
    }

    /** Exports trainerConfig.json after validating the dataset. */
    public File exportTrainerConfig(File directory) throws IOException {
        List<String> errors = validate();
        if (!errors.isEmpty()) throw new IOException("학습 데이터 검증 실패: " + String.join(", ", errors));
        if (directory == null) throw new IOException("설정 저장 폴더가 없습니다");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("설정 저장 폴더를 만들 수 없습니다");
        File temp = new File(directory, "trainer_config.json.tmp");
        File target = new File(directory, "trainer_config.json");
        try {
            Files.write(temp.toPath(), trainerConfigJson().toString(2).getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (org.json.JSONException e) {
            throw new IOException("외부 학습 설정 저장 실패", e);
        } finally {
            if (temp.isFile()) temp.delete();
        }
    }

    /**
     * Exports a self-contained dataset package for an external LoRA trainer.
     * This copies source images and metadata only; it never claims to train or
     * synthesize a LoRA checkpoint inside the Android app.
     */
    public File exportTrainingPackage(File directory) throws IOException {
        List<String> errors = validate();
        if (!errors.isEmpty()) throw new IOException("학습 데이터 검증 실패: " + String.join(", ", errors));
        if (directory == null) throw new IOException("내보낼 폴더가 없습니다");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("내보낼 폴더를 만들 수 없습니다");
        File out = new File(directory, id + "_lora_dataset.zip");
        File temp = new File(out.getPath() + ".part");
        Set<String> names = new HashSet<>();
        try (ZipOutputStream zip = new ZipOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(temp)))) {
            putText(zip, "project.json", toJson().toString(2));
            putText(zip, "trainer_config.json", trainerConfigJson().toString(2));
            StringBuilder manifest = new StringBuilder();
            byte[] buffer = new byte[64 * 1024];
            for (int i = 0; i < imagePaths.size(); i++) {
                File source = new File(imagePaths.get(i));
                String base = source.getName().replaceAll("[^A-Za-z0-9._-]", "_");
                String name = "images/" + base;
                int suffix = 1;
                while (!names.add(name)) name = "images/" + suffix++ + "_" + base;
                zip.putNextEntry(new ZipEntry(name));
                try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(source))) {
                    int n;
                    while ((n = in.read(buffer)) != -1) zip.write(buffer, 0, n);
                }
                zip.closeEntry();
                JSONObject item = new JSONObject();
                try {
                    item.put("file_name", name.substring("images/".length()));
                    item.put("text", i < captions.size() ? captions.get(i) : "");
                    item.put("sha256", sha256(source));
                } catch (org.json.JSONException e) {
                    throw new IOException("학습 매니페스트 생성 실패", e);
                }
                manifest.append(item).append('\n');
            }
            putText(zip, "metadata.jsonl", manifest.toString());
            zip.finish();
        } catch (Exception e) {
            temp.delete();
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("LoRA 학습 패키지 생성 실패", e);
        }
        try {
            Files.move(temp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (temp.isFile()) temp.delete();
        }
        return out;
    }

    private static void putText(ZipOutputStream zip, String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        zip.write(bytes);
        zip.closeEntry();
    }

    private static String sha256(File file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[64 * 1024];
            try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(file))) {
                int n;
                while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
            }
            StringBuilder out = new StringBuilder(64);
            for (byte b : digest.digest()) out.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
            return out.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA-256을 사용할 수 없습니다", e);
        }
    }

    public static LoraTrainingProject load(File directory) throws IOException {
        File f = new File(directory, "project.json");
        if (!f.isFile()) throw new IOException("LoRA 프로젝트 설정을 찾을 수 없습니다");
        try {
            JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            LoraTrainingProject p = new LoraTrainingProject(o.optString("id"), o.optString("name", "새 LoRA"));
            p.architecture = o.optString("architecture", "SD 1.5");
            p.triggerWords = o.optString("triggerWords", "");
            p.rank = o.optInt("rank", 16); p.steps = o.optInt("steps", 1200);
            p.learningRate = (float) o.optDouble("learningRate", 0.0001);
            JSONArray data = o.optJSONArray("images");
            if (data != null) for (int i = 0; i < data.length(); i++) {
                JSONObject item = data.optJSONObject(i);
                if (item != null) { p.imagePaths.add(item.optString("path")); p.captions.add(item.optString("caption", "")); }
            }
            return p;
        } catch (Exception e) { throw new IOException("LoRA 프로젝트 로드 실패", e); }
    }

    public static List<File> list(File root) {
        if (root == null || !root.isDirectory()) return Collections.emptyList();
        File[] files = root.listFiles(File::isDirectory);
        List<File> result = new ArrayList<>();
        if (files != null) for (File f : files) if (new File(f, "project.json").isFile()) result.add(f);
        return result;
    }
}
