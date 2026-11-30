package com.localcanvas.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Persistent single-consumer inference queue with ModelLeaseManager integration,
 * pause/reorder/retry support, per-job temp cleanup, and lifecycle-safe observers.
 */
public final class GenerationQueue {
    private static final GenerationQueue SHARED = new GenerationQueue(true);

    public interface Listener {
        void started(int index, int total);
        void completed(Bitmap image, int index);
        void failed(String message, int index);
    }

    public interface QueueObserver {
        void onQueueChanged();
        void onJobCompleted(Job job, Bitmap[] images, String genInfo);
        void onJobFailed(Job job, String message);
    }

    public enum State { QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }

    public static final class Job {
        public final String id;
        public final File model;
        /** Catalog architecture captured when the job is created; null for legacy jobs. */
        public String modelArchitecture;
        public final File vae;
        public final File controlNet;
        public final File ipAdapter;
        public final File imageEncoder;
        public final String[] loraPaths;
        public final float[] loraWeights;
        /** Optional catalog architectures retained for restart-safe compatibility checks. */
        public String[] loraArchitectures;
        public final String prompt, negative, sampler, scheduler;
        public final int width, height, steps, threads, batchCount, clipSkip;
        public final float cfg;
        public final long seed;
        public final boolean useVulkan, cpuFallback, flashAttn, enableMmap, vaeTiling, directConv;
        public final boolean hiresEnabled;
        public final float hiresScale, hiresDenoise;
        public final int hiresSteps;
        public final String hiresUpscaler;
        public final File initImageFile, maskImageFile, controlImageFile, ipAdapterImageFile;
        /** Optional multi-reference set. The legacy single file remains for compatibility. */
        public File[] ipAdapterImageFiles;
        /** Per-reference IP-Adapter strengths; legacy jobs use the scalar strength for every file. */
        public float[] ipAdapterReferenceStrengths;
        /** Per-reference semantic role metadata. The current DGL graph preserves this metadata but does not apply role-specific conditioning. */
        public String[] ipAdapterReferenceRoles;
        /** Optional multi-ControlNet set for the DGL path. Legacy single fields remain authoritative for one binding. */
        public File[] controlNetFiles;
        public File[] controlImageFiles;
        public String[] controlTypes;
        public float[] controlStrengths;
        /** Original user-selected inputs retained for gallery settings restore. */
        public File[] sourceIpAdapterImageFiles = new File[0];
        public File[] sourceControlImageFiles = new File[0];
        public final float strength, controlStrength, ipAdapterStrength;
        public final String controlType;
        public final long createdAt;
        /** Epoch milliseconds at which the job may start; zero means immediately. */
        public long scheduledAt;
        /** Queue priority: -1 low, 0 normal, 1 high. */
        public int priority;
        /** Optional durable webtoon destination. A scene ID is used instead of a mutable index. */
        public String webtoonProjectPath;
        public String webtoonSceneId;

        public Job(File m, String p, String n, int w, int h, int s, float c, long sd, int th, String sm, String sc) {
            this(UUID.randomUUID().toString(), m, null, null, null, null, null, null, p, n, w, h, s, c, sd,
                    1, 1, th, sm, sc, true, true, true, true, false, false,
                    false, 1.5f, 10, 0.5f, "latent",
                    null, null, 0.75f, null, "none", 0.8f, null, 0.8f,
                    System.currentTimeMillis());
        }

        public Job(String id, File model, File vae, File controlNet, File ipAdapter, File imageEncoder,
                   String[] loraPaths, float[] loraWeights,
                   String prompt, String negative, int width, int height, int steps, float cfg, long seed,
                   int batchCount, int clipSkip, int threads, String sampler, String scheduler,
                   boolean useVulkan, boolean cpuFallback, boolean flashAttn, boolean enableMmap, boolean vaeTiling, boolean directConv,
                   boolean hiresEnabled, float hiresScale, int hiresSteps, float hiresDenoise, String hiresUpscaler,
                   File initImageFile, File maskImageFile, float strength,
                   File controlImageFile, String controlType, float controlStrength,
                   File ipAdapterImageFile, float ipAdapterStrength, long createdAt) {
            this.id = id != null ? id : UUID.randomUUID().toString();
            this.model = model;
            this.vae = vae;
            this.controlNet = controlNet;
            this.ipAdapter = ipAdapter;
            this.imageEncoder = imageEncoder;
            this.loraPaths = loraPaths;
            this.loraWeights = loraWeights;
            this.prompt = prompt;
            this.negative = negative;
            this.width = width;
            this.height = height;
            this.steps = steps;
            this.cfg = cfg;
            this.seed = seed;
            this.batchCount = Math.max(1, batchCount);
            this.clipSkip = Math.max(1, clipSkip);
            this.threads = Math.max(1, threads);
            this.sampler = sampler;
            this.scheduler = scheduler;
            this.useVulkan = useVulkan;
            this.cpuFallback = cpuFallback;
            this.flashAttn = flashAttn;
            this.enableMmap = enableMmap;
            this.vaeTiling = vaeTiling;
            this.directConv = directConv;
            this.hiresEnabled = hiresEnabled;
            this.hiresScale = hiresScale;
            this.hiresSteps = hiresSteps;
            this.hiresDenoise = hiresDenoise;
            this.hiresUpscaler = hiresUpscaler;
            this.initImageFile = initImageFile;
            this.maskImageFile = maskImageFile;
            this.strength = strength;
            this.controlImageFile = controlImageFile;
            this.controlType = controlType;
            this.controlStrength = controlStrength;
            this.ipAdapterImageFile = ipAdapterImageFile;
            this.ipAdapterImageFiles = ipAdapterImageFile == null ? new File[0] : new File[]{ipAdapterImageFile};
            this.ipAdapterReferenceStrengths = ipAdapterImageFile == null ? new float[0] : new float[]{ipAdapterStrength};
            this.ipAdapterReferenceRoles = ipAdapterImageFile == null ? new String[0] : new String[]{"CHARACTER"};
            this.controlNetFiles = controlNet == null ? new File[0] : new File[]{controlNet};
            this.controlImageFiles = controlImageFile == null ? new File[0] : new File[]{controlImageFile};
            this.controlTypes = controlNet == null ? new String[0] : new String[]{controlType};
            this.controlStrengths = controlNet == null ? new float[0] : new float[]{controlStrength};
            this.ipAdapterStrength = ipAdapterStrength;
            this.createdAt = createdAt;
            this.scheduledAt = 0L;
            this.priority = 0;
        }

        /** Serializes the complete restart-safe job configuration. Temporary image files are
         * included only when they still exist; restore will reject a missing input later. */
        JSONObject toPersistenceJson() throws org.json.JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id).put("model", path(model)).put("vae", path(vae))
                    .put("controlNet", path(controlNet)).put("ipAdapter", path(ipAdapter))
                    .put("imageEncoder", path(imageEncoder)).put("prompt", prompt)
                    .put("negative", negative).put("width", width).put("height", height)
                    .put("steps", steps).put("cfg", cfg).put("seed", seed)
                    .put("batchCount", batchCount).put("clipSkip", clipSkip).put("threads", threads)
                    .put("sampler", sampler).put("scheduler", scheduler)
                    .put("useVulkan", useVulkan).put("cpuFallback", cpuFallback)
                    .put("flashAttn", flashAttn).put("enableMmap", enableMmap)
                    .put("vaeTiling", vaeTiling).put("directConv", directConv).put("hiresEnabled", hiresEnabled)
                    .put("hiresScale", hiresScale).put("hiresSteps", hiresSteps)
                    .put("hiresDenoise", hiresDenoise).put("hiresUpscaler", hiresUpscaler)
                    .put("initImage", path(initImageFile)).put("maskImage", path(maskImageFile))
                    .put("strength", strength).put("controlImage", path(controlImageFile))
                    .put("controlType", controlType).put("controlStrength", controlStrength)
                    .put("ipAdapterImage", path(ipAdapterImageFile))
                    .put("ipAdapterStrength", ipAdapterStrength).put("createdAt", createdAt)
                    .put("scheduledAt", scheduledAt)
                    .put("priority", Math.max(-1, Math.min(1, priority)))
                    .put("modelArchitecture", modelArchitecture == null ? "" : modelArchitecture);
            o.put("webtoonProjectPath", webtoonProjectPath == null ? "" : webtoonProjectPath);
            o.put("webtoonSceneId", webtoonSceneId == null ? "" : webtoonSceneId);
            o.put("loraPaths", strings(loraPaths));
            o.put("loraWeights", floats(loraWeights));
            o.put("loraArchitectures", strings(loraArchitectures));
            o.put("ipAdapterImages", files(ipAdapterImageFiles));
            o.put("ipAdapterReferenceStrengths", floats(ipAdapterReferenceStrengths));
            o.put("ipAdapterReferenceRoles", strings(ipAdapterReferenceRoles));
            o.put("controlNetFiles", files(controlNetFiles));
            o.put("controlImageFiles", files(controlImageFiles));
            o.put("controlTypes", strings(controlTypes));
            o.put("controlStrengths", floats(controlStrengths));
            o.put("sourceIpAdapterImages", files(sourceIpAdapterImageFiles));
            o.put("sourceControlImages", files(sourceControlImageFiles));
            return o;
        }

        static Job fromPersistenceJson(JSONObject o) {
            String modelPath = o.optString("model", "");
            if (modelPath.isEmpty()) return null;
            String[] lp = readStrings(o.optJSONArray("loraPaths"));
            float[] lw = readFloats(o.optJSONArray("loraWeights"));
            Job job = new Job(o.optString("id", null), file(modelPath), file(o.optString("vae", "")),
                    file(o.optString("controlNet", "")), file(o.optString("ipAdapter", "")),
                    file(o.optString("imageEncoder", "")), lp, lw,
                    o.optString("prompt", ""), o.optString("negative", ""),
                    o.optInt("width", 512), o.optInt("height", 512), o.optInt("steps", 20),
                    (float) o.optDouble("cfg", 7.0), o.optLong("seed", -1),
                    o.optInt("batchCount", 1), o.optInt("clipSkip", 1), o.optInt("threads", 4),
                    o.optString("sampler", "euler"), o.optString("scheduler", "auto"),
                    o.optBoolean("useVulkan", true), o.optBoolean("cpuFallback", true),
                    o.optBoolean("flashAttn", true), o.optBoolean("enableMmap", true),
                    o.optBoolean("vaeTiling", false), o.optBoolean("directConv", false), o.optBoolean("hiresEnabled", false),
                    (float) o.optDouble("hiresScale", 1.5), o.optInt("hiresSteps", 10),
                    (float) o.optDouble("hiresDenoise", 0.5), o.optString("hiresUpscaler", "latent"),
                    file(o.optString("initImage", "")), file(o.optString("maskImage", "")),
                    (float) o.optDouble("strength", 0.75), file(o.optString("controlImage", "")),
                    o.optString("controlType", "none"), (float) o.optDouble("controlStrength", 0.8),
                    file(o.optString("ipAdapterImage", "")),
                    (float) o.optDouble("ipAdapterStrength", 0.8), o.optLong("createdAt", System.currentTimeMillis()));
            job.ipAdapterImageFiles = readFiles(o.optJSONArray("ipAdapterImages"), job.ipAdapterImageFiles);
            job.ipAdapterReferenceStrengths = readFloats(o.optJSONArray("ipAdapterReferenceStrengths"));
            if (job.ipAdapterReferenceStrengths.length != job.ipAdapterImageFiles.length) {
                job.ipAdapterReferenceStrengths = new float[job.ipAdapterImageFiles.length];
                java.util.Arrays.fill(job.ipAdapterReferenceStrengths, job.ipAdapterStrength);
            }
            job.ipAdapterReferenceRoles = readStrings(o.optJSONArray("ipAdapterReferenceRoles"));
            if (job.ipAdapterReferenceRoles.length != job.ipAdapterImageFiles.length) {
                job.ipAdapterReferenceRoles = new String[job.ipAdapterImageFiles.length];
                java.util.Arrays.fill(job.ipAdapterReferenceRoles, "CHARACTER");
            }
            job.controlNetFiles = readFiles(o.optJSONArray("controlNetFiles"), job.controlNetFiles);
            job.controlImageFiles = readFiles(o.optJSONArray("controlImageFiles"), job.controlImageFiles);
            if (o.has("controlTypes")) job.controlTypes = readStrings(o.optJSONArray("controlTypes"));
            if (o.has("controlStrengths")) job.controlStrengths = readFloats(o.optJSONArray("controlStrengths"));
            job.sourceIpAdapterImageFiles = readFiles(o.optJSONArray("sourceIpAdapterImages"), job.sourceIpAdapterImageFiles);
            job.sourceControlImageFiles = readFiles(o.optJSONArray("sourceControlImages"), job.sourceControlImageFiles);
            job.loraArchitectures = readStrings(o.optJSONArray("loraArchitectures"));
            if (job.loraArchitectures.length != job.loraPaths.length) {
                job.loraArchitectures = null;
            }
            job.webtoonProjectPath = o.optString("webtoonProjectPath", "");
            job.webtoonSceneId = o.optString("webtoonSceneId", "");
            String architecture = o.optString("modelArchitecture", "");
            job.modelArchitecture = architecture.isEmpty() ? null : architecture;
            job.scheduledAt = Math.max(0L, o.optLong("scheduledAt", 0L));
            job.priority = Math.max(-1, Math.min(1, o.optInt("priority", 0)));
            return job;
        }

        private static String path(File f) { return f == null ? "" : f.getAbsolutePath(); }
        private static File file(String p) { return p == null || p.isEmpty() ? null : new File(p); }
        private static JSONArray strings(String[] values) { JSONArray a = new JSONArray(); if (values != null) for (String v : values) a.put(v == null ? "" : v); return a; }
        private static JSONArray floats(float[] values) throws org.json.JSONException { JSONArray a = new JSONArray(); if (values != null) for (float v : values) a.put(v); return a; }
        private static JSONArray files(File[] values) { JSONArray a = new JSONArray(); if (values != null) for (File v : values) a.put(path(v)); return a; }
        private static String[] readStrings(JSONArray a) { if (a == null) return new String[0]; String[] out = new String[a.length()]; for (int i = 0; i < out.length; i++) out[i] = a.optString(i, ""); return out; }
        private static float[] readFloats(JSONArray a) { if (a == null) return new float[0]; float[] out = new float[a.length()]; for (int i = 0; i < out.length; i++) out[i] = (float) a.optDouble(i, 0.0); return out; }
        private static File[] readFiles(JSONArray a, File[] fallback) { if (a == null) return fallback == null ? new File[0] : fallback; File[] out = new File[a.length()]; for (int i = 0; i < out.length; i++) out[i] = file(a.optString(i, "")); return out; }
    }

    public static final class HistoryEntry {
        public final Job job;
        public final State state;
        public final String error;
        HistoryEntry(Job j, State s, String e) { job = j; state = s; error = e; }
    }

    private static final class Work {
        final Job job;
        final Listener listener;
        final AtomicBoolean cancelled = new AtomicBoolean();
        Work(Job j, Listener l) { job = j; listener = l; }
    }

    private final List<Work> pending = new ArrayList<>();
    private final List<HistoryEntry> history = new ArrayList<>();
    private final Object queueLock = new Object();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ConcurrentMap<String, State> states = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Integer> modelRefs = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<QueueObserver> observers = new CopyOnWriteArrayList<>();
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final AtomicBoolean paused = new AtomicBoolean();
    private final AtomicBoolean restoredOnce = new AtomicBoolean();
    private volatile Work currentWork;
    private File persistenceFile;

    public GenerationQueue() { this(false); }

    private GenerationQueue(boolean shared) {
        worker.submit(this::consume);
    }

    public static GenerationQueue shared() { return SHARED; }

    public void attachPersistence(File file) {
        synchronized (queueLock) { this.persistenceFile = file; }
    }

    public void addObserver(QueueObserver o) {
        if (o != null && !observers.contains(o)) observers.add(o);
    }

    public void removeObserver(QueueObserver o) { observers.remove(o); }

    public void setPaused(boolean p) {
        paused.set(p);
        synchronized (queueLock) { queueLock.notifyAll(); }
        notifyQueueChanged();
    }

    public boolean isPaused() { return paused.get(); }

    public void submit(Job job, Listener listener) {
        if (job == null || listener == null) {
            throw new IllegalArgumentException("작업과 리스너가 필요합니다");
        }
        if (stopped.get()) throw new RejectedExecutionException("생성 큐가 종료되었습니다");
        if (job.model != null) {
            String path = job.model.getAbsolutePath();
            if (!ModelLeaseManager.shared().tryAcquireRead(path)) {
                throw new IllegalStateException("모델이 현재 삭제 또는 다운로드 중입니다");
            }
            modelRefs.merge(path, 1, Integer::sum);
        }
        states.put(job.id, State.QUEUED);
        synchronized (queueLock) {
            pending.add(new Work(job, listener));
            persistLocked();
            queueLock.notifyAll();
        }
        notifyQueueChanged();
    }

    /** Adds a job that remains persisted in the queue until the requested time. */
    public void submitAt(Job job, Listener listener, long epochMillis) {
        if (job == null) throw new IllegalArgumentException("작업이 필요합니다");
        job.scheduledAt = Math.max(0L, epochMillis);
        submit(job, listener);
    }

    /** Adds a job with an explicit priority while retaining the normal queue API. */
    public void submitWithPriority(Job job, Listener listener, int queuePriority) {
        if (job == null) throw new IllegalArgumentException("작업이 필요합니다");
        job.priority = Math.max(-1, Math.min(1, queuePriority));
        submit(job, listener);
    }

    private void consume() {
        while (!stopped.get()) {
            Work w;
            int total;
            synchronized (queueLock) {
                int selectedIndex = -1;
                while (!stopped.get() && selectedIndex < 0) {
                    try {
                        if (paused.get() || pending.isEmpty()) {
                            queueLock.wait(500L);
                            continue;
                        }
                        long now = System.currentTimeMillis();
                        long nextAt = Long.MAX_VALUE;
                        for (int i = 0; i < pending.size(); i++) {
                            long scheduledAt = pending.get(i).job.scheduledAt;
                            if (scheduledAt <= now) {
                                if (selectedIndex < 0
                                        || pending.get(i).job.priority > pending.get(selectedIndex).job.priority) {
                                    selectedIndex = i;
                                }
                                continue;
                            }
                            nextAt = Math.min(nextAt, scheduledAt);
                        }
                        if (selectedIndex < 0) queueLock.wait(Math.min(500L, Math.max(1L, nextAt - now)));
                    } catch (InterruptedException e) {
                        if (stopped.get()) return;
                        Thread.currentThread().interrupt();
                    }
                }
                if (stopped.get()) return;
                w = pending.remove(selectedIndex);
                total = pending.size() + 1;
                currentWork = w;
                persistLocked();
            }

            if (w.cancelled.get()) {
                states.put(w.job.id, State.CANCELLED);
                releaseModel(w.job.model);
                cleanupTempFile(w.job.initImageFile);
                cleanupTempFile(w.job.maskImageFile);
                cleanupTempFile(w.job.controlImageFile);
                cleanupTempFiles(w.job.controlImageFiles);
                cleanupTempFile(w.job.ipAdapterImageFile);
                cleanupTempFiles(w.job.ipAdapterImageFiles);
                currentWork = null;
                recordHistory(w.job, State.CANCELLED, "취소됨");
                notifyQueueChanged();
                continue;
            }

            states.put(w.job.id, State.RUNNING);
            notifyQueueChanged();
            safeStarted(w.listener, 0, total);

            Bitmap initBmp = decodeOptionalBitmap(w.job.initImageFile);
            Bitmap maskBmp = decodeOptionalBitmap(w.job.maskImageFile);
            Bitmap ctrlBmp = decodeOptionalBitmap(w.job.controlImageFile);
            Bitmap ipaBmp = decodeOptionalBitmap(w.job.ipAdapterImageFile);

            try {
                validateInputFiles(w.job);
                if (w.job.model == null || !w.job.model.isFile()) {
                    throw new IOException("모델 파일이 없습니다");
                }
                Bitmap[] images;
                File[] referenceFiles = validReferenceFiles(w.job.ipAdapterImageFiles);
                File[] controlModels = validReferenceFiles(w.job.controlNetFiles);
                File[] controlFiles = validReferenceFiles(w.job.controlImageFiles);
                boolean dglRequested = controlModels.length > 1
                        || (w.job.ipAdapter != null && w.job.imageEncoder != null
                        && (ipaBmp != null || referenceFiles.length > 0));
                if (dglRequested && w.job.modelArchitecture != null
                        && !DglIpAdapterGraph.supportsSd1Family(w.job.modelArchitecture)) {
                    throw new IOException("현재 DGL IP-Adapter·다중 ControlNet 경로는 SD 1.x 모델만 지원합니다");
                }
                if (controlModels.length > 1) {
                    if (w.job.ipAdapter != null && w.job.imageEncoder != null && referenceFiles.length > 0) {
                        if ((w.job.loraPaths != null && w.job.loraPaths.length > 0)
                                || w.job.hiresEnabled || initBmp != null || controlFiles.length != controlModels.length
                                || w.job.controlTypes == null || w.job.controlTypes.length != controlModels.length
                                || w.job.controlStrengths == null || w.job.controlStrengths.length != controlModels.length) {
                            throw new IOException("IP-Adapter + 다중 ControlNet DGL 경로는 LoRA·Hires.fix·Img2Img 조합을 지원하지 않습니다");
                        }
                        Bitmap[] refs = decodeBitmaps(referenceFiles);
                        Bitmap[] controls = decodeBitmaps(controlFiles);
                        try {
                            String graph = DglIpAdapterGraph.buildWithReferencesAndControls(w.job.model,
                                    w.job.imageEncoder, w.job.ipAdapter, refs.length, controlModels,
                                    w.job.controlTypes, w.job.width, w.job.height, w.job.steps, w.job.cfg,
                                    w.job.seed, w.job.prompt, w.job.negative,
                                    normalizedReferenceStrengths(w.job, refs.length), w.job.controlStrengths,
                                    w.job.sampler, w.job.scheduler);
                            Bitmap dglImage = NativeEngine.nativeDglRunWithReferencesAndControls(graph, refs,
                                    controls, commonRoot(w.job));
                            if (dglImage == null) throw new IOException("IP-Adapter + 다중 ControlNet DGL 생성 실패: " + NativeEngine.nativeLastError());
                            images = new Bitmap[]{dglImage};
                        } finally {
                            recycleBitmaps(refs);
                            recycleBitmaps(controls);
                        }
                    } else if ((w.job.ipAdapter != null && (referenceFiles.length > 0 || ipaBmp != null))
                            || (w.job.loraPaths != null && w.job.loraPaths.length > 0)
                            || w.job.hiresEnabled || initBmp != null || controlFiles.length != controlModels.length
                            || w.job.controlTypes == null || w.job.controlTypes.length != controlModels.length
                            || w.job.controlStrengths == null || w.job.controlStrengths.length != controlModels.length) {
                        throw new IOException("다중 ControlNet DGL 경로는 IP-Adapter·LoRA·Hires.fix·Img2Img 조합을 지원하지 않습니다");
                    } else {
                        Bitmap[] controls = decodeBitmaps(controlFiles);
                        try {
                            String graph = DglIpAdapterGraph.buildWithControls(w.job.model, controlModels,
                                    w.job.controlTypes, w.job.width, w.job.height, w.job.steps, w.job.cfg,
                                    w.job.seed, w.job.prompt, w.job.negative, w.job.controlStrengths,
                                    w.job.sampler, w.job.scheduler);
                            Bitmap dglImage = NativeEngine.nativeDglRunWithControls(graph, controls, commonRoot(w.job));
                            if (dglImage == null) throw new IOException("다중 ControlNet DGL 생성 실패: " + NativeEngine.nativeLastError());
                            images = new Bitmap[]{dglImage};
                        } finally {
                            recycleBitmaps(controls);
                        }
                    }
                } else if (w.job.ipAdapter != null && w.job.imageEncoder != null && referenceFiles.length > 1) {
                    if ((w.job.loraPaths != null && w.job.loraPaths.length > 0)
                            || w.job.hiresEnabled || initBmp != null || w.job.controlNet != null) {
                        throw new IOException("현재 다중 IP-Adapter DGL 그래프는 LoRA·Hires.fix·Img2Img·ControlNet 조합을 지원하지 않습니다");
                    }
                    Bitmap[] refs = decodeBitmaps(referenceFiles);
                    try {
                        String graph = DglIpAdapterGraph.buildWithReferences(w.job.model, w.job.imageEncoder,
                                w.job.ipAdapter, refs.length, w.job.prompt, w.job.negative, w.job.width,
                                w.job.height, w.job.steps, w.job.cfg, w.job.seed,
                                normalizedReferenceStrengths(w.job, refs.length), w.job.sampler, w.job.scheduler);
                        Bitmap dglImage = NativeEngine.nativeDglRunWithReferences(graph, refs, commonRoot(w.job));
                        if (dglImage == null) throw new IOException("다중 IP-Adapter DGL 생성 실패: " + NativeEngine.nativeLastError());
                        images = new Bitmap[]{dglImage};
                    } finally {
                        recycleBitmaps(refs);
                    }
                } else if (shouldUseDglSingleIpAdapter(w.job.imageEncoder != null, ipaBmp != null,
                        w.job.loraPaths != null && w.job.loraPaths.length > 0,
                        w.job.hiresEnabled, initBmp != null)) {
                    if ((w.job.loraPaths != null && w.job.loraPaths.length > 0)
                            || w.job.hiresEnabled || initBmp != null) {
                        throw new IOException("현재 IP-Adapter DGL 그래프는 LoRA·Hires.fix·Img2Img 조합을 지원하지 않습니다");
                    }
                    String graph;
                    Bitmap dglImage;
                    if (w.job.controlNet != null && ctrlBmp == null) {
                        throw new IOException("IP-Adapter와 ControlNet을 함께 사용할 때 전처리 이미지가 필요합니다");
                    } else if (w.job.controlNet != null) {
                        graph = DglIpAdapterGraph.buildWithControl(w.job.model, w.job.imageEncoder, w.job.ipAdapter,
                                w.job.controlNet, w.job.controlType,
                                w.job.prompt, w.job.negative, w.job.width, w.job.height, w.job.steps,
                                w.job.cfg, w.job.seed, w.job.ipAdapterStrength, w.job.controlStrength,
                                w.job.sampler, w.job.scheduler);
                        dglImage = NativeEngine.nativeDglRunWithControl(graph, ipaBmp, ctrlBmp, commonRoot(w.job));
                    } else {
                        graph = DglIpAdapterGraph.build(w.job.model, w.job.imageEncoder, w.job.ipAdapter,
                                w.job.prompt, w.job.negative, w.job.width, w.job.height, w.job.steps,
                                w.job.cfg, w.job.seed, w.job.ipAdapterStrength, w.job.sampler, w.job.scheduler);
                        dglImage = NativeEngine.nativeDglRun(graph, ipaBmp, commonRoot(w.job));
                    }
                    if (dglImage == null) throw new IOException("IP-Adapter DGL 생성 실패: " + NativeEngine.nativeLastError());
                    images = new Bitmap[]{dglImage};
                } else images = NativeEngine.nativeGenerateEx(
                        w.job.model.getAbsolutePath(),
                        w.job.vae != null ? w.job.vae.getAbsolutePath() : null,
                        w.job.controlNet != null ? w.job.controlNet.getAbsolutePath() : null,
                        w.job.ipAdapter != null ? w.job.ipAdapter.getAbsolutePath() : null,
                        w.job.loraPaths, w.job.loraWeights,
                        w.job.prompt, w.job.negative,
                        w.job.width, w.job.height, w.job.steps, w.job.cfg, w.job.seed,
                        w.job.batchCount, w.job.clipSkip, w.job.threads,
                        w.job.sampler, w.job.scheduler,
                        w.job.useVulkan, w.job.cpuFallback, w.job.flashAttn,
                        w.job.enableMmap, w.job.vaeTiling, w.job.directConv,
                        w.job.hiresEnabled, w.job.hiresScale, w.job.hiresSteps, w.job.hiresDenoise, w.job.hiresUpscaler,
                        initBmp, maskBmp, w.job.strength,
                        ctrlBmp, w.job.controlType, w.job.controlStrength,
                        ipaBmp, w.job.ipAdapterStrength);

                if (images == null || images.length == 0 || images[0] == null) {
                    states.put(w.job.id, State.FAILED);
                    String err = "엔진이 이미지를 반환하지 않았습니다";
                    recordHistory(w.job, State.FAILED, err);
                    safeFailed(w.listener, err, 0);
                    notifyFailed(w.job, err);
                } else {
                    states.put(w.job.id, State.SUCCEEDED);
                    String genInfo = NativeEngine.isNativeLibraryLoaded() ? NativeEngine.nativeLastGenInfo() : "";
                    recordHistory(w.job, State.SUCCEEDED, null);
                    safeCompleted(w.listener, images[0], 0);
                    notifyCompleted(w.job, images, genInfo);
                }
            } catch (Throwable e) {
                states.put(w.job.id, State.FAILED);
                String msg = e.getMessage() != null && !e.getMessage().isEmpty() ? e.getMessage() : "네이티브 생성 오류";
                try {
                    if (NativeEngine.isNativeLibraryLoaded()) {
                        String z = NativeEngine.nativeLastError();
                        if (z != null && !z.isEmpty()) msg = z;
                    }
                } catch (Throwable ignored) {}
                recordHistory(w.job, State.FAILED, msg);
                safeFailed(w.listener, msg, 0);
                notifyFailed(w.job, msg);
            } finally {
                recycleIfUnused(initBmp);
                recycleIfUnused(maskBmp);
                recycleIfUnused(ctrlBmp);
                recycleIfUnused(ipaBmp);
                cleanupTempFile(w.job.initImageFile);
                cleanupTempFile(w.job.maskImageFile);
                cleanupTempFile(w.job.controlImageFile);
                cleanupTempFiles(w.job.controlImageFiles);
                cleanupTempFile(w.job.ipAdapterImageFile);
                cleanupTempFiles(w.job.ipAdapterImageFiles);
                releaseModel(w.job.model);
                currentWork = null;
                notifyQueueChanged();
            }
        }
    }

    private static String commonRoot(Job job) {
        File root = job.model != null ? job.model.getParentFile() : null;
        File[] files = {job.imageEncoder, job.ipAdapter, job.vae};
        if (root == null) throw new IllegalArgumentException("DGL 모델 경로가 없습니다");
        String base = root.getAbsolutePath();
        for (File file : files) {
            if (file == null) continue;
            String path = file.getAbsolutePath();
            while (!(path.equals(base) || path.startsWith(base + File.separator))) {
                File parent = new File(base).getParentFile();
                if (parent == null) throw new IllegalArgumentException("DGL 모델 경로가 공통 저장소 밖에 있습니다");
                base = parent.getAbsolutePath();
            }
        }
        if (job.controlNetFiles != null) {
            for (File file : job.controlNetFiles) {
                if (file == null) continue;
                String path = file.getAbsolutePath();
                while (!(path.equals(base) || path.startsWith(base + File.separator))) {
                    File parent = new File(base).getParentFile();
                    if (parent == null) throw new IllegalArgumentException("ControlNet 모델 경로가 공통 저장소 밖에 있습니다");
                    base = parent.getAbsolutePath();
                }
            }
        }
        return base;
    }

    /**
     * DGL is used for the reference-aware path only when its graph contract
     * covers the whole job. The native C API accepts LoRA and IP-Adapter
     * options on the same generation object, so a single-reference job with
     * LoRA falls through to nativeGenerateEx instead of being rejected by the
     * DGL-only restriction.
     */
    static boolean shouldUseDglSingleIpAdapter(boolean hasImageEncoder,
                                               boolean hasReferenceBitmap,
                                               boolean hasLora,
                                               boolean hiresEnabled,
                                               boolean hasInitImage) {
        return hasImageEncoder && hasReferenceBitmap && !hasLora && !hiresEnabled && !hasInitImage;
    }

    /**
     * Verifies every file-backed input before decoding or entering JNI.  A queue
     * entry can outlive a model download/import or its temporary edit files, so
     * checking only the base checkpoint is not sufficient: passing a stale path
     * into native code turns a recoverable queue error into an opaque engine
     * failure (and, for a missing edit image, could silently become txt2img).
     */
    static void validateInputFiles(Job job) throws IOException {
        if (job == null) throw new IOException("생성 작업이 없습니다");
        if (job.width < 64 || job.height < 64 || job.width % 8 != 0 || job.height % 8 != 0
                || job.steps < 1 || job.steps > 200 || !Float.isFinite(job.cfg)
                || job.cfg < 1f || job.cfg > 30f) {
            throw new IOException("생성 해상도·Steps·CFG 설정이 유효하지 않습니다");
        }
        if (!Float.isFinite(job.strength) || job.strength < 0f || job.strength > 1f
                || !Float.isFinite(job.controlStrength) || job.controlStrength < 0f || job.controlStrength > 2f
                || !Float.isFinite(job.ipAdapterStrength) || job.ipAdapterStrength < 0f || job.ipAdapterStrength > 2f) {
            throw new IOException("생성 강도 설정이 유효하지 않습니다");
        }
        if ((job.loraPaths == null) != (job.loraWeights == null)) {
            throw new IOException("LoRA 경로와 강도는 함께 제공되어야 합니다");
        }
        if (job.loraPaths != null && job.loraWeights != null
                && job.loraPaths.length != job.loraWeights.length) {
            throw new IOException("LoRA 경로와 강도 수가 다릅니다");
        }
        if (job.loraWeights != null) {
            for (float weight : job.loraWeights) {
                if (!Float.isFinite(weight) || weight < -2f || weight > 2f) {
                    throw new IOException("LoRA 강도 설정이 유효하지 않습니다");
                }
            }
        }
        if (job.loraArchitectures != null) {
            if (job.loraPaths == null || job.loraArchitectures.length != job.loraPaths.length) {
                throw new IOException("LoRA 아키텍처 정보와 경로 수가 다릅니다");
            }
            if (job.modelArchitecture != null) {
                for (int i = 0; i < job.loraArchitectures.length; i++) {
                    if (!LoraManager.isCompatible(job.loraArchitectures[i], job.modelArchitecture)) {
                        throw new IOException("LoRA " + i + "가 선택한 기본 모델 아키텍처와 호환되지 않습니다");
                    }
                }
            }
        }
        requireReadableFile(job.model, "기본 모델");
        requireReadableFile(job.vae, "VAE");
        requireReadableFile(job.controlNet, "ControlNet 모델");
        requireReadableFile(job.ipAdapter, "IP-Adapter 모델");
        requireReadableFile(job.imageEncoder, "이미지 인코더");
        if (job.loraPaths != null) {
            for (int i = 0; i < job.loraPaths.length; i++) {
                if (job.loraPaths[i] == null || job.loraPaths[i].trim().isEmpty()) {
                    throw new IOException("LoRA 경로가 비어 있습니다: " + i);
                }
                requireReadableFile(new File(job.loraPaths[i]), "LoRA " + i);
            }
        }
        validateMatchingFiles(job.controlNetFiles, "ControlNet 모델");
        validateMatchingFiles(job.controlImageFiles, "ControlNet 입력");
        if (job.controlNetFiles == null && job.controlImageFiles == null
                && (job.controlTypes != null || job.controlStrengths != null)) {
            throw new IOException("ControlNet 모델·입력 없이 유형 또는 강도 배열만 제공되었습니다");
        }
        if (job.controlNetFiles != null || job.controlImageFiles != null) {
            int models = job.controlNetFiles == null ? 0 : job.controlNetFiles.length;
            int images = job.controlImageFiles == null ? 0 : job.controlImageFiles.length;
            if (models != images) throw new IOException("ControlNet 모델과 입력 이미지 수가 다릅니다");
            if (job.controlTypes != null && job.controlTypes.length != models) {
                throw new IOException("ControlNet 종류 수가 모델 수와 다릅니다");
            }
            if (job.controlStrengths != null && job.controlStrengths.length != models) {
                throw new IOException("ControlNet 강도 수가 모델 수와 다릅니다");
            }
            if (job.controlStrengths != null) {
                for (float value : job.controlStrengths) {
                    if (!Float.isFinite(value) || value < 0f || value > 2f) {
                        throw new IOException("ControlNet 강도 설정이 유효하지 않습니다");
                    }
                }
            }
        }
        validateMatchingFiles(job.ipAdapterImageFiles, "IP-Adapter 참조 이미지");
        if ((job.ipAdapterImageFiles == null) != (job.ipAdapterReferenceStrengths == null)) {
            throw new IOException("IP-Adapter 참조 이미지와 강도는 함께 제공되어야 합니다");
        }
        if (job.ipAdapterImageFiles != null && job.ipAdapterReferenceStrengths != null
                && job.ipAdapterReferenceStrengths.length != job.ipAdapterImageFiles.length) {
            throw new IOException("IP-Adapter 참조 강도 수가 이미지 수와 다릅니다");
        }
        if (job.ipAdapterReferenceStrengths != null) {
            for (float value : job.ipAdapterReferenceStrengths) {
                if (!Float.isFinite(value) || value < 0f || value > 2f) {
                    throw new IOException("IP-Adapter 참조 강도 설정이 유효하지 않습니다");
                }
            }
        }
        requireReadableFile(job.initImageFile, "Img2Img 원본");
        requireReadableFile(job.maskImageFile, "Inpaint 마스크");
        requireReadableFile(job.controlImageFile, "ControlNet 입력 이미지");
        requireReadableFile(job.ipAdapterImageFile, "IP-Adapter 참조 이미지");
    }

    private static void validateMatchingFiles(File[] files, String label) throws IOException {
        if (files == null) return;
        for (int i = 0; i < files.length; i++) requireReadableFile(files[i], label + " " + i);
    }

    private static void requireReadableFile(File file, String label) throws IOException {
        if (file != null && (!file.isFile() || file.length() <= 0L || !file.canRead())) {
            throw new IOException(label + " 파일을 읽을 수 없습니다");
        }
    }

    private static void cleanupTempFile(File f) {
        if (f != null && f.getName().startsWith("tmp_") && f.isFile()) {
            f.delete();
        }
    }

    private static void cleanupTempFiles(File[] files) {
        if (files == null) return;
        for (File f : files) cleanupTempFile(f);
    }

    private static File[] validReferenceFiles(File[] files) {
        if (files == null) return new File[0];
        List<File> out = new ArrayList<>();
        for (File f : files) if (f != null && f.isFile()) out.add(f);
        return out.toArray(new File[0]);
    }

    private static float[] normalizedReferenceStrengths(Job job, int count) {
        float[] saved = job.ipAdapterReferenceStrengths;
        if (saved != null && saved.length == count) return saved.clone();
        float[] fallback = new float[count];
        java.util.Arrays.fill(fallback, job.ipAdapterStrength);
        return fallback;
    }

    private static Bitmap[] decodeBitmaps(File[] files) throws IOException {
        Bitmap[] out = new Bitmap[files.length];
        for (int i = 0; i < files.length; i++) {
            out[i] = decodeOptionalBitmap(files[i]);
            if (out[i] == null) {
                recycleBitmaps(out);
                throw new IOException("IP-Adapter 참조 이미지를 읽을 수 없습니다: " + files[i].getName());
            }
        }
        return out;
    }

    private static void recycleBitmaps(Bitmap[] bitmaps) {
        if (bitmaps == null) return;
        for (Bitmap b : bitmaps) recycleIfUnused(b);
    }

    private static Bitmap decodeOptionalBitmap(File f) {
        if (f == null || !f.isFile()) return null;
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }

    private static void recycleIfUnused(Bitmap b) {
        if (b != null && !b.isRecycled()) b.recycle();
    }

    private void recordHistory(Job j, State s, String err) {
        synchronized (queueLock) {
            history.add(0, new HistoryEntry(j, s, err));
            if (history.size() > 50) history.remove(history.size() - 1);
        }
    }

    public List<HistoryEntry> historySnapshot() {
        synchronized (queueLock) { return new ArrayList<>(history); }
    }

    /** Re-submits the most recent failed/cancelled configuration with a fresh listener. */
    public boolean retryJob(String jobId, Listener listener) {
        if (jobId == null || listener == null) return false;
        Job retry = null;
        synchronized (queueLock) {
            for (HistoryEntry entry : history) {
                if (jobId.equals(entry.job.id)
                        && (entry.state == State.FAILED || entry.state == State.CANCELLED)) {
                    retry = entry.job;
                    break;
                }
            }
        }
        if (retry == null) return false;
        try {
            submit(retry, listener);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public List<Job> pendingSnapshot() {
        synchronized (queueLock) {
            List<Job> out = new ArrayList<>();
            for (Work w : pending) out.add(w.job);
            return out;
        }
    }

    public Job currentJob() {
        Work w = currentWork;
        return w != null ? w.job : null;
    }

    public boolean moveUp(String jobId) {
        synchronized (queueLock) {
            for (int i = 1; i < pending.size(); i++) {
                if (pending.get(i).job.id.equals(jobId)) {
                    Collections.swap(pending, i, i - 1);
                    persistLocked();
                    notifyQueueChanged();
                    return true;
                }
            }
            return false;
        }
    }

    public boolean cancelJob(String jobId) {
        Work cur = currentWork;
        if (cur != null && cur.job.id.equals(jobId)) {
            cur.cancelled.set(true);
            if (NativeEngine.isNativeLibraryLoaded()) {
                if (cur.job.ipAdapter != null && cur.job.imageEncoder != null) NativeEngine.nativeDglCancel();
                else NativeEngine.nativeCancel();
            }
            return true;
        }
        synchronized (queueLock) {
            for (int i = 0; i < pending.size(); i++) {
                Work w = pending.get(i);
                if (w.job.id.equals(jobId)) {
                    pending.remove(i);
                    w.cancelled.set(true);
                    states.put(jobId, State.CANCELLED);
                    releaseModel(w.job.model);
                    recordHistory(w.job, State.CANCELLED, "사용자 취소");
                    persistLocked();
                    notifyQueueChanged();
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isModelInUse(String path) {
        if (path == null) return false;
        String abs = new File(path).getAbsolutePath();
        // Callers acquire the write lease before asking this question. Including
        // ModelLeaseManager.isBusy(abs) here would report the caller's own lease as
        // a conflicting reader and make every download/import/delete fail closed.
        // The lease manager independently blocks competing operations.
        return modelRefs.containsKey(abs);
    }

    public State state(String id) { return states.get(id); }

    public int pendingCount() {
        synchronized (queueLock) { return pending.size(); }
    }

    public List<String> queuedIds() {
        synchronized (queueLock) {
            List<String> out = new ArrayList<>();
            for (Work w : pending) out.add(w.job.id);
            return out;
        }
    }

    public void cancelPending() {
        synchronized (queueLock) {
            for (Work w : pending) {
                w.cancelled.set(true);
                states.put(w.job.id, State.CANCELLED);
                releaseModel(w.job.model);
            }
            pending.clear();
            persistLocked();
        }
        notifyQueueChanged();
    }

    private void releaseModel(File model) {
        if (model == null) return;
        String p = model.getAbsolutePath();
        modelRefs.computeIfPresent(p, (k, v) -> v <= 1 ? null : v - 1);
        ModelLeaseManager.shared().releaseRead(p);
    }

    private void persistLocked() {
        if (persistenceFile == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Work w : pending) arr.put(w.job.toPersistenceJson());
            writeAtomically(persistenceFile, arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    /** Writes queue state so a process interruption cannot leave a half-written JSON file. */
    static void writeAtomically(File target, byte[] data) throws IOException {
        if (target == null || data == null) throw new IOException("대기열 저장 대상이 없습니다");
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("대기열 저장 폴더를 만들 수 없습니다");
        }
        File temp = new File(target.getPath() + ".tmp");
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

    public void restoreFromDisk(Listener defaultListener) {
        if (!restoredOnce.compareAndSet(false, true)) return;
        File f;
        synchronized (queueLock) { f = persistenceFile; }
        if (f == null || !f.isFile()) return;
        try {
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Job job = Job.fromPersistenceJson(o);
                if (job == null) continue;
                submit(job, defaultListener);
            }
        } catch (Exception ignored) {}
    }

    /** Reloads a newly restored persistence file without overwriting active work. */
    public boolean reloadFromDiskIfIdle(Listener defaultListener) {
        if (defaultListener == null) throw new IllegalArgumentException("기본 리스너가 필요합니다");
        File f;
        synchronized (queueLock) {
            if (currentWork != null || !pending.isEmpty()) return false;
            f = persistenceFile;
        }
        if (f == null || !f.isFile()) return false;
        try {
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(raw);
            int restored = 0;
            for (int i = 0; i < arr.length(); i++) {
                Job job = Job.fromPersistenceJson(arr.getJSONObject(i));
                if (job != null) {
                    submit(job, defaultListener);
                    restored++;
                }
            }
            return restored > 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    public void shutdown() {
        stopped.set(true);
        cancelPending();
        worker.shutdownNow();
    }

    private void notifyQueueChanged() {
        for (QueueObserver o : observers) {
            try { o.onQueueChanged(); } catch (Throwable ignored) {}
        }
    }

    private void notifyCompleted(Job j, Bitmap[] imgs, String info) {
        for (QueueObserver o : observers) {
            try { o.onJobCompleted(j, imgs, info); } catch (Throwable ignored) {}
        }
    }

    private void notifyFailed(Job j, String msg) {
        for (QueueObserver o : observers) {
            try { o.onJobFailed(j, msg); } catch (Throwable ignored) {}
        }
    }

    private static void safeStarted(Listener l, int i, int t) { try { l.started(i, t); } catch (Throwable ignored) {} }
    private static void safeCompleted(Listener l, Bitmap b, int i) { try { l.completed(b, i); } catch (Throwable ignored) {} }
    private static void safeFailed(Listener l, String m, int i) { try { l.failed(m, i); } catch (Throwable ignored) {} }
}
