package com.localcanvas.app;

import android.content.Context;
import android.net.Uri;
import android.os.StatFs;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Manages models, VAEs, ControlNets, and Upscalers in app-private storage.
 * Enforces ModelLeaseManager locks, URL+ETag bound resumable downloads, bounded retries,
 * full GGUF/SafeTensors validation, and same-directory atomic replacement.
 */
public final class ModelManager {
    private static final int MAX_RESUME_RESTARTS = 3;
    private static final long SAFETY_MARGIN_BYTES = 32L * 1024L * 1024L;

    public enum ModelStatus {
        UNINSTALLED, DOWNLOADING, CORRUPT, HASH_MISMATCH, DEPENDENCY_MISSING, READY
    }

    public interface Progress {
        void onProgress(long done, long total, long elapsedMs);
    }

    public enum AssetType {
        CHECKPOINT("models", ".model"),
        VAE("vaes", ".vae"),
        CONTROLNET("controlnets", ".cn"),
        PREPROCESSOR("preprocessors", ".onnx"),
        UPSCALER("upscalers", ".upscaler"),
        IP_ADAPTER("ip-adapters", ".ipa"),
        IMAGE_ENCODER("image-encoders", ".encoder");

        public final String dirName;
        public final String ext;
        AssetType(String d, String e) { dirName = d; ext = e; }
    }

    public static final class Model {
        public final String id, name, architecture, license, downloadUrl, sha256;
        public final long expectedBytes;
        public final File file;
        public final AssetType type;

        Model(String i, String n, String a, String l, long e, String u, String h, File f, AssetType t) {
            id = i; name = n; architecture = a; license = l;
            expectedBytes = e; downloadUrl = u; sha256 = h; file = f; type = t;
        }

        public boolean isInstalled() {
            return file.isFile() && file.length() > 0;
        }
    }

    private static final class Spec {
        final String id, name, arch, license, url, sha;
        final long estimate;
        final AssetType type;
        Spec(String i, String n, String a, String l, long e, String u, String h, AssetType t) {
            id = i; name = n; arch = a; license = l; estimate = e; url = u; sha = h; type = t;
        }
    }

    private static final List<Spec> CATALOG = Arrays.asList(
            new Spec("sd15", "Stable Diffusion 1.5", "SD 1.x", "CreativeML Open RAIL-M", 4265146304L,
                    "https://huggingface.co/stable-diffusion-v1-5/stable-diffusion-v1-5/resolve/main/v1-5-pruned-emaonly.safetensors",
                    "6ce0161689b3853acaa03779ec93eafe75a02f4ced659bee03f50797806fa2fa", AssetType.CHECKPOINT),
            new Spec("sd2", "Stable Diffusion 2.x", "SD 2.x", "라이선스 원문 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("sdxl", "Stable Diffusion XL", "SDXL", "Stability AI license", 6938078334L,
                    "https://huggingface.co/stabilityai/stable-diffusion-xl-base-1.0/resolve/main/sd_xl_base_1.0.safetensors",
                    "31e35c80fc4829d14f90153f4c74cd59c90b779f6afe05a74cd6120b893f7e5b", AssetType.CHECKPOINT),
            new Spec("illustrious-xl", "Illustrious XL", "SDXL derivative", "저작자 라이선스 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("noobai-xl", "NoobAI XL", "SDXL derivative", "저작자 라이선스 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("pony-xl", "Pony Diffusion XL", "SDXL derivative", "저작자 라이선스 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("animagine-xl", "Animagine XL", "SDXL derivative", "저작자 라이선스 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("flux", "FLUX", "DiT/FLUX", "접근 조건 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("sd35", "Stable Diffusion 3.5", "MMDiT", "접근 조건 확인 필요", 0, null, null, AssetType.CHECKPOINT),
            new Spec("vae-ft-mse", "SD1.5 VAE ft-MSE", "SD 1.x VAE", "CreativeML Open RAIL-M", 334641190L,
                    "https://huggingface.co/stabilityai/sd-vae-ft-mse-original/resolve/main/vae-ft-mse-840000-ema-pruned.safetensors",
                    "735e4c3a447a3255760d7f86845f09f937809baa529c17370d83e4c3758f3c75", AssetType.VAE),
            new Spec("sdxl-vae-fp16", "SDXL VAE fp16-fix", "SDXL VAE", "MIT", 334641162L,
                    "https://huggingface.co/madebyollin/sdxl-vae-fp16-fix/resolve/main/sdxl.vae.safetensors",
                    "235745af8d86bf4a4c1b5b4f529868b37019a10f7c0b2e79ad0abca3a22bc6e1", AssetType.VAE)
            ,new Spec("ip-adapter-sd15", "IP-Adapter SD1.5", "IP-Adapter/SD1.x · DGL only", "Apache-2.0", 44642768L,
                    "https://huggingface.co/h94/IP-Adapter/resolve/main/models/ip-adapter_sd15.safetensors",
                    "289b45f16d043d0bf542e45831f971dcdaabe18b656f11e86d9dfba7e9ee3369", AssetType.IP_ADAPTER)
            ,new Spec("clip-vision-h", "CLIP Vision H/14 image encoder", "SD1.x/IP-Adapter · DGL only", "Apache-2.0", 2528373448L,
                    "https://huggingface.co/h94/IP-Adapter/resolve/main/models/image_encoder/model.safetensors",
                    "6ca9667da1ca9e0b0f75e46bb030f7e011f44f86cbfb8d5a36590fcd7507b030", AssetType.IMAGE_ENCODER)
            ,new Spec("controlnet-sd15-canny", "ControlNet v1.1 Canny", "SD 1.x", "OpenRAIL", 722598642L,
                    "https://huggingface.co/lllyasviel/control_v11p_sd15_canny/resolve/main/diffusion_pytorch_model.fp16.safetensors",
                    "9ed3a7f834aca0d2b26f9c7f186b3ee29465de1d13e152459e8c9cbb25a0c0bc", AssetType.CONTROLNET)
            ,new Spec("controlnet-sd15-lineart", "ControlNet v1.1 Lineart", "SD 1.x", "OpenRAIL", 722598642L,
                    "https://huggingface.co/lllyasviel/control_v11p_sd15_lineart/resolve/main/diffusion_pytorch_model.fp16.safetensors",
                    "de4f699573813c5ad07091fe1ad4097ddc957c22e313187caa885c82e3b6a85b", AssetType.CONTROLNET)
            ,new Spec("controlnet-sd15-openpose", "ControlNet v1.1 OpenPose", "SD 1.x · preprocessor required", "OpenRAIL", 722598642L,
                    "https://huggingface.co/lllyasviel/control_v11p_sd15_openpose/resolve/main/diffusion_pytorch_model.fp16.safetensors",
                    "b25b1125e870275550b2a7de289056cb3c236c01c293bd5ba883657b1c006e3e", AssetType.CONTROLNET)
            ,new Spec("controlnet-sd15-softedge", "ControlNet v1.1 SoftEdge", "SD 1.x", "OpenRAIL", 722598642L,
                    "https://huggingface.co/lllyasviel/control_v11p_sd15_softedge/resolve/main/diffusion_pytorch_model.fp16.safetensors",
                    "8d85c42195534f6cb2c8c194630446d5fee754b0cfd1aef46c900bd6c38974b3", AssetType.CONTROLNET)
            ,new Spec("controlnet-sd15-scribble", "ControlNet v1.1 Scribble", "SD 1.x", "OpenRAIL", 722598642L,
                    "https://huggingface.co/lllyasviel/control_v11p_sd15_scribble/resolve/main/diffusion_pytorch_model.fp16.safetensors",
                    "46be9cc44d61ed0a0bed0b34746541c1b274e7194f2262dca7671048562bdfa1", AssetType.CONTROLNET)
            ,new Spec("controlnet-sd15-depth", "ControlNet v1.1 Depth", "SD 1.x · preprocessor required", "OpenRAIL", 722598642L,
                    "https://huggingface.co/lllyasviel/control_v11f1p_sd15_depth/resolve/main/diffusion_pytorch_model.fp16.safetensors",
                    "dc7050b6b43d09158d076a3fefd0c8334aa94dabec009260850ad0bda31bdd69", AssetType.CONTROLNET)
            ,new Spec("midas-depth-small", "MiDaS v2.1 Small Depth Preprocessor", "ONNX · 256px", "MIT", 66389153L,
                    "https://huggingface.co/Heliosoph/midas-small-onnx/resolve/main/midas_v21_small_256.onnx",
                    "a97c4f93e8066900cb3874048071c8bc2442ff28c844e4aee2b48bc8ecf2861d", AssetType.PREPROCESSOR)
            ,new Spec("openpose-lite", "Lightweight OpenPose Body Preprocessor", "TFLite · 18-keypoint", "Apache-2.0", 8339040L,
                    "https://huggingface.co/litert-community/lightweight-openpose/resolve/main/pose_256_fp16.tflite",
                    "669e786bbc8add5f9153747d0d122a0468d86391b38813401e0bb2203210bb7d", AssetType.PREPROCESSOR)
    );

    private final Context context;
    private final File baseDir;
    private final File root;
    private final boolean allowLocalhostForTest;
    private final ConcurrentMap<String, CachedStatus> statusCache = new ConcurrentHashMap<>();

    private static final class CachedStatus {
        final long length, modified;
        final String dependencySignature;
        final ModelStatus status;
        CachedStatus(long l, long m, String d, ModelStatus s) {
            length = l; modified = m; dependencySignature = d; status = s;
        }
    }

    public ModelManager(Context c) {
        this.context = c.getApplicationContext();
        this.baseDir = context.getFilesDir();
        this.root = new File(baseDir, "models");
        this.allowLocalhostForTest = false;
        this.root.mkdirs();
        AtomicModelFile.cleanupStaleArtifacts(this.root);
    }

    /** Package/test constructor for pure-JVM HTTP integration tests without Android Context. */
    ModelManager(File rootDir, boolean allowLocalhostForTest) {
        this.context = null;
        this.baseDir = rootDir.getParentFile() != null ? rootDir.getParentFile() : rootDir;
        this.root = rootDir;
        this.allowLocalhostForTest = allowLocalhostForTest;
        this.root.mkdirs();
    }

    public File directory() { return root; }

    public File directoryFor(AssetType type) {
        if (type == AssetType.CHECKPOINT) return root;
        File d = new File(baseDir, type.dirName);
        d.mkdirs();
        return d;
    }

    private File fileFor(String id, AssetType type) {
        return new File(directoryFor(type), id + extensionFor(id, type));
    }

    private File fileFor(String id, AssetType type, String sourceName) {
        return new File(directoryFor(type), id + extensionFor(id, type, sourceName));
    }

    /** Keep the concrete catalog suffix for mixed-format preprocessors (ONNX/TFLite). */
    private String extensionFor(String id, AssetType type) {
        return extensionFor(id, type, null);
    }

    private String extensionFor(String id, AssetType type, String sourceName) {
        if (type == AssetType.PREPROCESSOR) {
            if (sourceName != null) {
                String sourceSuffix = urlExtension(sourceName);
                if (".onnx".equals(sourceSuffix) || ".tflite".equals(sourceSuffix)) return sourceSuffix;
            }
            for (Spec s : CATALOG) {
                if (s.type == type && s.id.equals(id)) {
                    String suffix = urlExtension(s.url);
                    if (suffix != null) return suffix;
                }
            }
        }
        return type.ext;
    }

    private static String urlExtension(String url) {
        if (url == null) return null;
        int end = url.length();
        int query = url.indexOf('?');
        if (query >= 0) end = query;
        int hash = url.indexOf('#');
        if (hash >= 0) end = Math.min(end, hash);
        int slash = url.lastIndexOf('/', end - 1);
        int dot = url.lastIndexOf('.', end - 1);
        if (dot <= slash || dot == end - 1) return null;
        String suffix = url.substring(dot, end).toLowerCase(Locale.US);
        return suffix.matches("\\.[a-z0-9]{1,8}") ? suffix : null;
    }

    private String[] extensionsFor(AssetType type) {
        List<String> out = new ArrayList<>();
        out.add(type.ext);
        if (type == AssetType.PREPROCESSOR) {
            for (Spec s : CATALOG) {
                if (s.type == type) {
                    String suffix = urlExtension(s.url);
                    if (suffix != null && !out.contains(suffix)) out.add(suffix);
                }
            }
        }
        return out.toArray(new String[0]);
    }

    private static boolean hasExtension(String name, String[] extensions) {
        if (name == null) return false;
        for (String extension : extensions) if (name.endsWith(extension)) return true;
        return false;
    }

    private static String stripKnownExtension(String name, String[] extensions) {
        for (String extension : extensions) {
            if (name.endsWith(extension)) return name.substring(0, name.length() - extension.length());
        }
        return name;
    }

    private File fileFor(String id) {
        return fileFor(id, AssetType.CHECKPOINT);
    }

    public static void validId(String id) {
        if (id == null || !id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            throw new IllegalArgumentException("모델 ID 형식이 올바르지 않습니다");
        }
    }

    public long freeBytes() {
        if (context != null) {
            return new StatFs(root.getAbsolutePath()).getAvailableBytes();
        }
        return root.getUsableSpace();
    }

    public List<Model> list() {
        List<Model> out = new ArrayList<>();
        for (Spec s : CATALOG) {
            out.add(new Model(s.id, s.name, s.arch, s.license, s.estimate, s.url, s.sha,
                    fileFor(s.id, s.type), s.type));
        }
        for (AssetType t : AssetType.values()) {
            File dir = directoryFor(t);
            String[] extensions = extensionsFor(t);
            File[] fs = dir.listFiles((d, n) -> hasExtension(n, extensions));
            if (fs != null) {
                for (File f : fs) {
                    String id = stripKnownExtension(f.getName(), extensions);
                    boolean known = false;
                    for (Spec s : CATALOG) {
                        if (s.id.equals(id) && s.type == t) { known = true; break; }
                    }
                    if (!known) {
                        out.add(new Model(id, "사용자 " + t.name() + ": " + id, "사용자 지정",
                                "사용자 확인", f.length(), null, null, f, t));
                    }
                }
            }
        }
        return out;
    }

    public List<Model> listByType(AssetType type) {
        List<Model> out = new ArrayList<>();
        for (Model m : list()) {
            if (m.type == type) out.add(m);
        }
        return out;
    }

    /** Returns explicit auxiliary assets required before a catalog item can be used. */
    public List<String> requiredDependencyIds(String modelId) {
        List<String> ids = new ArrayList<>();
        if (modelId == null) return ids;
        if (modelId.equals("ip-adapter-sd15")) ids.add("clip-vision-h");
        else if (modelId.equals("controlnet-sd15-depth")) ids.add("midas-depth-small");
        else if (modelId.equals("controlnet-sd15-openpose")) ids.add("openpose-lite");
        return ids;
    }

    /** Returns missing dependencies followed by the requested asset for one-tap installation. */
    public List<Model> installationPlan(String id, AssetType type, String url, String sha256) {
        List<Model> plan = new ArrayList<>();
        for (String dependencyId : requiredDependencyIds(id)) {
            Model dependency = findCompatible(dependencyId);
            boolean usable = dependency != null && dependency.isInstalled()
                    && inspect(dependency) == ModelStatus.READY;
            if (!usable) {
                if (dependency == null || dependency.downloadUrl == null || dependency.downloadUrl.isEmpty()) {
                    throw new IllegalArgumentException("필수 의존성의 검증된 다운로드 URL이 없습니다: " + dependencyId);
                }
                plan.add(dependency);
            }
        }
        Model requested = find(id);
        if (requested == null || requested.type != type || !url.equals(requested.downloadUrl)
                || (sha256 != null && requested.sha256 != null && !sha256.equalsIgnoreCase(requested.sha256))) {
            requested = new Model(id, id, "사용자 선택", "라이선스 확인 필요", 0L, url, sha256,
                    fileFor(id, type), type);
        }
        if (!requested.isInstalled()) plan.add(requested);
        return plan;
    }

    /** Maps IDs used by older installs to the current catalog ID without deleting files. */
    public String canonicalId(String id) {
        if ("clip-vit-h14".equals(id)) return "clip-vision-h";
        return id;
    }

    /** Finds a dependency under either its current ID or its legacy V16 ID. */
    public Model findCompatible(String id) {
        Model current = find(canonicalId(id));
        if (current != null && current.file != null && current.file.exists()) return current;
        if ("clip-vision-h".equals(canonicalId(id))) {
            File legacy = fileFor("clip-vit-h14", AssetType.IMAGE_ENCODER);
            if (legacy.exists()) {
                return new Model(current.id, current.name, current.architecture, current.license,
                        legacy.length(), current.downloadUrl, current.sha256, legacy, current.type);
            }
        }
        return current;
    }

    public Model find(String id) {
        if (id == null) return null;
        for (Model m : list()) {
            if (id.equals(m.id)) return m;
        }
        return null;
    }

    /** Performs bounded on-disk validation without loading model tensors into RAM. */
    public ModelStatus inspect(Model model) {
        if (model == null || model.file == null) return ModelStatus.UNINSTALLED;
        File part = new File(model.file.getPath() + ".part");
        if (!model.file.isFile()) return part.isFile() ? ModelStatus.DOWNLOADING : ModelStatus.UNINSTALLED;
        String cacheKey = model.file.getAbsolutePath();
        String dependencySignature = dependencySignature(model.id);
        CachedStatus cached = statusCache.get(cacheKey);
        if (cached != null && cached.length == model.file.length() && cached.modified == model.file.lastModified()
                && cached.dependencySignature.equals(dependencySignature)) {
            return cached.status;
        }
        try {
            if (!DownloadValidator.isSupportedModel(model.file)) return rememberStatus(cacheKey, model.file, dependencySignature, ModelStatus.CORRUPT);
            if (model.sha256 != null && !model.sha256.isEmpty()
                    && !model.sha256.equalsIgnoreCase(hash(model.file))) return rememberStatus(cacheKey, model.file, dependencySignature, ModelStatus.HASH_MISMATCH);
            for (String dependency : requiredDependencyIds(model.id)) {
                Model dep = findCompatible(dependency);
                if (dep == null || !dep.isInstalled()) return rememberStatus(cacheKey, model.file, dependencySignature, ModelStatus.DEPENDENCY_MISSING);
            }
            return rememberStatus(cacheKey, model.file, dependencySignature, ModelStatus.READY);
        } catch (Exception e) {
            DiagnosticsCenter.log("MODEL_INSPECT", model.id + ": " + e.getMessage());
            return rememberStatus(cacheKey, model.file, dependencySignature, ModelStatus.CORRUPT);
        }
    }

    private String dependencySignature(String modelId) {
        StringBuilder out = new StringBuilder();
        for (String id : requiredDependencyIds(modelId)) {
            Model dependency = findCompatible(id);
            File file = dependency == null ? null : dependency.file;
            out.append(id).append('=');
            if (file == null || !file.isFile()) {
                out.append("missing;");
            } else {
                out.append(file.length()).append(':').append(file.lastModified()).append(';');
            }
        }
        return out.toString();
    }

    private ModelStatus rememberStatus(String key, File file, String dependencySignature, ModelStatus status) {
        statusCache.put(key, new CachedStatus(file.length(), file.lastModified(), dependencySignature, status));
        return status;
    }

    public static String statusLabel(ModelStatus status) {
        if (status == null) return "상태 확인 필요";
        switch (status) {
            case UNINSTALLED: return "미설치";
            case DOWNLOADING: return "다운로드 중";
            case CORRUPT: return "파일 손상 또는 형식 오류";
            case HASH_MISMATCH: return "SHA-256 불일치";
            case DEPENDENCY_MISSING: return "의존성 누락";
            case READY: return "설치·구조 검증 완료 / 추론 검증 대기";
            default: return "상태 확인 필요";
        }
    }

    public File importFile(Uri uri, String id) throws IOException {
        return importFile(uri, id, AssetType.CHECKPOINT);
    }

    /** Copies an installed model to a user-selected document without touching the active file. */
    public long exportFile(Model model, Uri destination) throws IOException {
        if (context == null) throw new IOException("Android Context가 필요합니다");
        if (model == null || !model.isInstalled()) throw new IOException("설치된 모델 파일이 없습니다");
        if (destination == null) throw new IOException("내보낼 위치가 없습니다");
        String path = model.file.getAbsolutePath();
        if (!ModelLeaseManager.shared().tryAcquireRead(path)) {
            throw new IOException("모델이 변경 중이어서 내보낼 수 없습니다");
        }
        long expected = model.file.length();
        long copied = 0;
        try (InputStream in = new BufferedInputStream(new FileInputStream(model.file));
             OutputStream out = new BufferedOutputStream(context.getContentResolver().openOutputStream(destination, "w"))) {
            if (out == null) throw new IOException("내보낼 파일을 열 수 없습니다");
            byte[] buffer = new byte[1024 * 1024];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                copied += n;
            }
            out.flush();
        } finally {
            ModelLeaseManager.shared().releaseRead(path);
        }
        if (copied != expected) throw new IOException("모델 복사 크기가 일치하지 않습니다");
        return copied;
    }

    public File importFile(Uri uri, String id, AssetType type) throws IOException {
        return importFile(uri, id, type, null);
    }

    /** Imports mixed-format preprocessors while preserving the selected file suffix. */
    public File importFile(Uri uri, String id, AssetType type, String sourceName) throws IOException {
        if (context == null) throw new IOException("Android Context가 필요합니다");
        validId(id);
        File dest = fileFor(id, type, sourceName);
        File part = new File(dest.getPath() + ".import.part");
        String path = dest.getAbsolutePath();
        if (!ModelLeaseManager.shared().tryAcquireWrite(path)) {
            throw new IOException("사용 중이거나 다운로드 중인 모델입니다");
        }
        try {
            if (GenerationQueue.shared().isModelInUse(path)) {
                throw new IOException("대기열에서 사용 중인 모델입니다");
            }
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("파일을 열 수 없습니다");
                copy(in, part, null, new AtomicBoolean(false));
            }
            if (type == AssetType.CHECKPOINT || type == AssetType.VAE
                    || type == AssetType.CONTROLNET || type == AssetType.PREPROCESSOR) {
                validateFormat(part);
            }
            File duplicate = findDuplicateFile(type, part, dest);
            if (duplicate != null) {
                throw new IOException("동일한 모델 파일이 이미 설치되어 있습니다: " + duplicate.getName());
            }
            atomicReplace(part, dest);
            statusCache.remove(dest.getAbsolutePath());
            return dest;
        } finally {
            part.delete();
            ModelLeaseManager.shared().releaseWrite(path);
        }
    }

    /** Finds an installed file with identical size and SHA-256 without loading it into memory. */
    File findDuplicateFile(AssetType type, File candidate) throws IOException {
        return findDuplicateFile(type, candidate, null);
    }

    private File findDuplicateFile(AssetType type, File candidate, File excluded) throws IOException {
        if (type == null || candidate == null || !candidate.isFile()) return null;
        File dir = directoryFor(type);
        String[] extensions = extensionsFor(type);
        File[] files = dir.listFiles((d, name) -> hasExtension(name, extensions));
        if (files == null) return null;
        long length = candidate.length();
        String candidateHash = null;
        for (File existing : files) {
            if (!existing.isFile() || existing.equals(candidate)
                    || (excluded != null && existing.equals(excluded))
                    || existing.length() != length) continue;
            try {
                if (candidateHash == null) candidateHash = hash(candidate);
                if (candidateHash.equalsIgnoreCase(hash(existing))) return existing;
            } catch (Exception e) {
                throw new IOException("중복 모델 해시 계산 실패", e);
            }
        }
        return null;
    }

    public File download(String id, String url, String expectedSha256, Progress progress, AtomicBoolean cancel) throws Exception {
        return download(id, AssetType.CHECKPOINT, url, expectedSha256, progress, cancel);
    }

    /** Downloads with bounded retries, URL+ETag bound resume metadata, and atomic replacement. */
    public File download(String id, AssetType type, String url, String expectedSha256,
                         Progress progress, AtomicBoolean cancel) throws Exception {
        validId(id);
        validateUrl(url);
        File dest = fileFor(id, type);
        File part = new File(dest.getPath() + ".part");
        File meta = new File(dest.getPath() + ".part.meta");
        String lockPath = dest.getAbsolutePath();

        if (!ModelLeaseManager.shared().tryAcquireWrite(lockPath)) {
            throw new IOException("이미 다운로드 중이거나 사용 중인 모델입니다");
        }
        try {
            if (GenerationQueue.shared().isModelInUse(lockPath)) {
                throw new IOException("사용 중인 모델입니다");
            }

            long started = System.currentTimeMillis();
            for (int attempt = 0; attempt <= MAX_RESUME_RESTARTS; attempt++) {
                if (cancel != null && cancel.get()) {
                    throw new CancellationException("다운로드가 취소되었습니다");
                }
                MetaInfo savedMeta = readMeta(meta);
                if (savedMeta != null && !url.equals(savedMeta.url)) {
                    // URL changed for the same model ID: discard stale partial file
                    part.delete();
                    meta.delete();
                    savedMeta = null;
                }

                long offset = part.isFile() ? part.length() : 0;
                if (offset > 0 && freeBytes() < SAFETY_MARGIN_BYTES) {
                    throw new IOException("다운로드 재개에 필요한 저장 공간이 부족합니다");
                }

                HttpURLConnection h = null;
                try {
                    h = (HttpURLConnection) new URL(url).openConnection();
                    h.setConnectTimeout(20000);
                    h.setReadTimeout(60000);
                    h.setInstanceFollowRedirects(true);
                    h.setRequestProperty("Accept-Encoding", "identity");
                    if (offset > 0) {
                        if (savedMeta == null || !savedMeta.hasValidator()) {
                            // No stable ETag or Last-Modified bound to this partial file -> restart cleanly
                            part.delete();
                            meta.delete();
                            offset = 0;
                        } else {
                            h.setRequestProperty("Range", "bytes=" + offset + "-");
                            h.setRequestProperty("If-Range", savedMeta.etag != null && !savedMeta.etag.isEmpty()
                                    ? savedMeta.etag : savedMeta.lastModified);
                        }
                    }

                    h.connect();
                    int code = h.getResponseCode();
                    if (code == 416 && offset > 0) {
                        part.delete();
                        meta.delete();
                        if (attempt == MAX_RESUME_RESTARTS) {
                            throw new IOException("HTTP 416 재시도 한도 초과");
                        }
                        continue;
                    }
                    if (code != 200 && code != 206) {
                        throw new IOException("HTTP " + code);
                    }

                    String range = h.getHeaderField("Content-Range");
                    long contentLength = h.getContentLengthLong();
                    String responseTag = h.getHeaderField("ETag");
                    String responseLastModified = h.getHeaderField("Last-Modified");
                    long total;

                    if (offset > 0) {
                        boolean validatorMatches = savedMeta != null
                                && ((savedMeta.etag != null && !savedMeta.etag.isEmpty()
                                        && savedMeta.etag.equals(responseTag))
                                    || ((savedMeta.etag == null || savedMeta.etag.isEmpty())
                                        && savedMeta.lastModified != null
                                        && savedMeta.lastModified.equals(responseLastModified)));
                        if (code != 206 || !validatorMatches) {
                            part.delete();
                            meta.delete();
                            if (attempt == MAX_RESUME_RESTARTS) {
                                throw new IOException("재개 응답 버전/상태 불일치로 재시도 한도 초과");
                            }
                            continue;
                        }
                        DownloadValidator.Range parsed = DownloadValidator.parseContentRange(range);
                        if (parsed.start != offset || parsed.end != parsed.total - 1
                                || (contentLength >= 0 && contentLength != parsed.end - parsed.start + 1)) {
                            throw new IOException("Content-Range가 로컬 파일과 일치하지 않습니다");
                        }
                        total = parsed.total;
                    } else if (code == 206) {
                        DownloadValidator.Range parsed = DownloadValidator.parseContentRange(range);
                        if (parsed.start != 0 || parsed.end != parsed.total - 1
                                || (contentLength >= 0 && contentLength != parsed.total)) {
                            throw new IOException("잘못된 전체 응답 범위");
                        }
                        total = parsed.total;
                    } else {
                        total = contentLength;
                    }

                    if (total > 0 && freeBytes() - SAFETY_MARGIN_BYTES < Math.max(0, total - offset)) {
                        throw new IOException("다운로드에 필요한 저장 공간이 부족합니다");
                    }

                    // Save URL + a stable server validator only after validating response
                    if (responseTag != null && !responseTag.isEmpty() && !responseTag.startsWith("W/")) {
                        writeMeta(meta, url, responseTag, responseLastModified);
                    } else if (responseLastModified != null && !responseLastModified.isEmpty()) {
                        writeMeta(meta, url, "", responseLastModified);
                    } else if (offset == 0) {
                        meta.delete();
                    }

                    try (InputStream in = new BufferedInputStream(h.getInputStream());
                         OutputStream out = new BufferedOutputStream(new FileOutputStream(part, offset > 0))) {
                        copy(in, out, progress, cancel, offset, total, started, directoryFor(type));
                    }

                    if (cancel != null && cancel.get()) {
                        throw new CancellationException("다운로드가 취소되었습니다");
                    }
                    if (!part.isFile() || part.length() == 0) {
                        throw new IOException("빈 파일입니다");
                    }
                    if (total > 0 && part.length() != total) {
                        throw new IOException("다운로드가 완전히 끝나지 않았습니다: " + part.length() + "/" + total);
                    }
                    if (expectedSha256 != null && !expectedSha256.trim().isEmpty()
                            && !expectedSha256.trim().equalsIgnoreCase(hash(part))) {
                        part.delete();
                        meta.delete();
                        throw new IOException("SHA-256 무결성 검사 실패");
                    }
                    if (type == AssetType.CHECKPOINT || type == AssetType.VAE
                            || type == AssetType.CONTROLNET || type == AssetType.PREPROCESSOR) {
                        validateFormat(part);
                    }
                    atomicReplace(part, dest);
                    statusCache.remove(dest.getAbsolutePath());
                    meta.delete();
                    return dest;
                } finally {
                    if (h != null) h.disconnect();
                }
            }
            throw new IOException("다운로드 재시도 한도를 초과했습니다");
        } finally {
            ModelLeaseManager.shared().releaseWrite(lockPath);
        }
    }

    private void validateUrl(String url) {
        if (url == null) throw new IllegalArgumentException("URL이 비어 있습니다");
        String lower = url.toLowerCase(Locale.US);
        if (lower.startsWith("https://")) return;
        if (allowLocalhostForTest && (lower.startsWith("http://127.0.0.1:") || lower.startsWith("http://localhost:"))) {
            return;
        }
        throw new IllegalArgumentException("HTTPS 주소만 허용합니다");
    }

    private static final class MetaInfo {
        final String url, etag, lastModified;
        MetaInfo(String u, String e, String lm) { url = u; etag = e; lastModified = lm; }
        boolean hasValidator() {
            return (etag != null && !etag.isEmpty() && !etag.startsWith("W/"))
                    || (lastModified != null && !lastModified.isEmpty());
        }
    }

    private static void writeMeta(File meta, String url, String etag, String lastModified) {
        try {
            String data = url + "\n" + (etag == null ? "" : etag)
                    + "\n" + (lastModified == null ? "" : lastModified);
            Files.write(meta.toPath(), data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    private static MetaInfo readMeta(File meta) {
        if (!meta.isFile()) return null;
        try {
            List<String> lines = Files.readAllLines(meta.toPath(), StandardCharsets.UTF_8);
            if (lines.size() >= 2) {
                String u = lines.get(0).trim();
                String e = lines.get(1).trim();
                String lm = lines.size() >= 3 ? lines.get(2).trim() : "";
                if (!u.isEmpty() && (!e.isEmpty() || !lm.isEmpty())) return new MetaInfo(u, e, lm);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static void copy(InputStream in, File file, Progress p, AtomicBoolean cancel) throws IOException {
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
            copy(in, out, p, cancel, 0, -1, System.currentTimeMillis(), file.getParentFile());
        }
    }

    private static void copy(InputStream in, OutputStream out, Progress p, AtomicBoolean cancel,
                             long offset, long total, long started, File spaceRoot) throws IOException {
        byte[] buf = new byte[1024 * 1024];
        long done = offset;
        long lastNotify = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            if (cancel != null && cancel.get()) {
                throw new CancellationException("다운로드가 취소되었습니다");
            }
            out.write(buf, 0, n);
            done += n;
            if (spaceRoot != null && total > 0 && spaceRoot.getUsableSpace() - SAFETY_MARGIN_BYTES < Math.max(0, total - done)) {
                throw new IOException("다운로드 중 저장 공간이 부족합니다");
            }
            long now = System.currentTimeMillis();
            if (p != null && (now - lastNotify >= 150 || (total > 0 && done >= total))) {
                lastNotify = now;
                p.onProgress(done, total, Math.max(1L, now - started));
            }
        }
    }

    static void atomicReplace(File part, File dest) throws IOException {
        AtomicModelFile.replace(part, dest);
    }

    private static void validateFormat(File f) throws IOException {
        if (!DownloadValidator.isSupportedModel(f)) {
            throw new IOException("지원되지 않거나 손상된 모델 파일 형식입니다");
        }
    }

    public boolean remove(String id) {
        Model m = find(id);
        return remove(id, m != null ? m.type : AssetType.CHECKPOINT);
    }

    public boolean remove(String id, AssetType type) {
        validId(id);
        File f = fileFor(id, type);
        String path = f.getAbsolutePath();
        if (!ModelLeaseManager.shared().tryAcquireWrite(path)) return false;
        try {
            if (GenerationQueue.shared().isModelInUse(path) || NativeEngine.isGeneratingSafe()) return false;
            if (NativeEngine.isNativeLibraryLoaded() && !NativeEngine.nativeUnload()) return false;
            File p = new File(f.getPath() + ".part");
            File meta = new File(f.getPath() + ".part.meta");
            boolean removed = (!f.exists() || f.delete()) && (!p.exists() || p.delete()) && (!meta.exists() || meta.delete());
            if (removed) statusCache.remove(f.getAbsolutePath());
            return removed;
        } finally {
            ModelLeaseManager.shared().releaseWrite(path);
        }
    }

    public static String hash(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            byte[] b = new byte[1024 * 1024];
            int n;
            while ((n = in.read(b)) != -1) md.update(b, 0, n);
        }
        StringBuilder s = new StringBuilder();
        for (byte b : md.digest()) s.append(String.format(Locale.US, "%02x", b));
        return s.toString();
    }
}
