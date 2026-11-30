package com.localcanvas.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * LocalCanvas V16.0 Main Activity. The class name is retained for data and
 * manifest compatibility with existing installations.
 * Lifecycle-safe: observes process-scoped GenerationQueue and DownloadCoordinator in onStart/onStop.
 */
public final class V14Activity extends Activity {
    private static final int REQ_IMPORT_MODEL = 81;
    private static final int REQ_IMPORT_LORA = 82;
    private static final int REQ_IMPORT_VAE = 83;
    private static final int REQ_PICK_EDIT_IMAGE = 84;
    private static final int REQ_IMPORT_UPSCALER = 85;
    private static final int REQ_IMPORT_PREPROCESSOR = 93;
    private static final int REQ_PICK_IP_ADAPTER_REFERENCE = 86;
    private static final int REQ_PICK_WEBTOON_IMAGE = 87;
    private static final int REQ_PICK_LORA_DATASET = 88;
    private static final int REQ_PICK_CONTROLNET_REFERENCE = 89;
    private static final int REQ_EXPORT_MODEL = 90;
    private static final int REQ_PICK_MULTI_CONTROLNET_REFERENCE = 91;
    private static final int REQ_IMPORT_PROJECT_ARCHIVE = 92;

    private static final String[] SAMPLERS = {
            "euler", "euler_a", "heun", "dpm2", "dpm++2s_a", "dpm++2m", "dpm++2mv2", "ddim_trailing", "lcm"
    };
    private static final String[] SCHEDULERS = {
            "auto", "discrete", "karras", "exponential", "sgm_uniform", "simple"
    };

    private UiKit ui;
    private LinearLayout content;
    private ModelManager models;
    private LoraManager loras;
    private PromptStudio prompts;
    private CharacterStudio characters;
    private ProjectManager projects;
    private StorageCenter storage;
    private GalleryRepository galleryRepo;
    private ModelStoreRepository storeRepo;
    private GenerationQueue generationQueue;
    private SharedPreferences prefs;

    private String selectedModel;
    private String selectedVae = "";
    private String selectedSampler = "euler";
    private String selectedScheduler = "auto";
    private String currentTab = "home";
    private int galleryPage = 0;
    private boolean galleryFavoritesOnly = false;
    private GalleryRepository.SortOrder gallerySortOrder = GalleryRepository.SortOrder.RECENT;
    private String galleryFolder = "";
    private final Set<String> galleryCompareSelection = new HashSet<>();
    private final Set<String> galleryBatchSelection = new HashSet<>();

    // Rewarded-ad demo state. Credits are granted only after a user-started,
    // simulated viewing session reaches the completion callback.
    private int rewardCredits;
    private int rewardViews;
    private final Handler rewardHandler = new Handler(Looper.getMainLooper());

    // Generate screen live refs
    private EditText promptInput, negativeInput, widthInput, heightInput, stepsInput, cfgInput, seedInput, batchInput, clipSkipInput;
    private TextView genStatusView;
    private ProgressBar genProgressBar;
    private ImageView genPreviewView;
    private Button generateBtn, cancelBtn;

    // Edit screen state
    private Bitmap editSourceBitmap;
    private Bitmap editCompareBitmap;
    private Bitmap editControlPreviewBitmap;
    private final BitmapHistory editHistory = new BitmapHistory(8);
    private boolean showCompareAfter = true;
    private String editControlType = "none";
    private float editDenoise = 0.65f;
    private boolean ipAdapterEnabled;
    private File ipAdapterReferenceFile;
    private final java.util.List<File> ipAdapterReferenceFiles = new java.util.ArrayList<>();
    private float[] ipAdapterReferenceStrengths = new float[0];
    private ReferenceImageStore referenceStore;
    private ReferenceImageStore.Role selectedReferenceRole = ReferenceImageStore.Role.CHARACTER;
    private float ipAdapterStrength = 0.8f;
    private boolean generationControlNetEnabled;
    private String generationControlNetType = "none";
    private File generationControlNetReferenceFile;
    private float generationControlNetStrength = 0.8f;
    private final java.util.List<File> generationMultiControlReferences = new java.util.ArrayList<>();
    private final java.util.List<String> generationMultiControlTypes = new java.util.ArrayList<>();
    private final java.util.List<Float> generationMultiControlStrengths = new java.util.ArrayList<>();
    private String activeCharacterLoraId = "";

    // Webtoon scene generation target
    private File activeWebtoonProject;
    private int activeWebtoonSceneIndex = -1;
    private String pendingLoraProjectId = "";
    private ModelManager.Model pendingExportModel;

    private static final class MultiControlRequest {
        final File[] sources;
        File[] models;
        final String[] types;
        final float[] strengths;
        MultiControlRequest(File[] s, File[] m, String[] t, float[] w) {
            sources = s; models = m; types = t; strengths = w;
        }
    }

    // Store search results cache
    private List<ModelStoreRepository.StoreItem> lastStoreResults = new ArrayList<>();
    private String storeFilter = "local";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable progressPoller = new Runnable() {
        @Override public void run() {
            if (NativeEngine.isGeneratingSafe() && genProgressBar != null) {
                int p = NativeEngine.nativeProgress();
                genProgressBar.setVisibility(View.VISIBLE);
                genProgressBar.setProgress(p);
                if (genStatusView != null) genStatusView.setText("ìƒì„± ì¤‘... " + p + "%");
                mainHandler.postDelayed(this, 350);
            }
        }
    };

    private final GenerationQueue.QueueObserver queueObserver = new GenerationQueue.QueueObserver() {
        @Override public void onQueueChanged() {
            runOnUiThread(() -> {
                if ("queue".equals(currentTab)) showQueueScreen();
                if (genStatusView != null && generationQueue.currentJob() != null) {
                    genStatusView.setText("ìƒì„± ì¤‘ Â· ëŒ€ê¸° " + generationQueue.pendingCount() + "ê±´");
                }
            });
        }

        @Override public void onJobCompleted(GenerationQueue.Job job, Bitmap[] images, String genInfo) {
            TaskRuntime.fileExecutor().submit(() -> {
                File firstSaved = null;
                int savedCount = 0;
                for (int i = 0; i < images.length; i++) {
                    File saved = saveGeneratedPng(job, images[i], genInfo, i);
                    if (saved != null) {
                        if (firstSaved == null) firstSaved = saved;
                        savedCount++;
                    }
                }
                if (firstSaved != null && job.webtoonProjectPath != null && !job.webtoonProjectPath.isEmpty()
                        && job.webtoonSceneId != null && !job.webtoonSceneId.isEmpty()) {
                    try {
                        File targetProject = new File(job.webtoonProjectPath);
                        List<ProjectManager.Scene> scenes = projects.loadScenes(targetProject);
                        for (ProjectManager.Scene scene : scenes) {
                            if (job.webtoonSceneId.equals(scene.id)) {
                                scene.imagePath = firstSaved.getAbsolutePath();
                                projects.saveScenes(targetProject, scenes);
                                break;
                            }
                        }
                    } catch (Exception ignored) {}
                }
                final int saved = savedCount;
                DiagnosticsCenter.log("GEN", "ì™„ë£Œ: " + saved + "ì¥ (" + job.width + "x" + job.height + ")");
                runOnUiThread(() -> {
                    if (images.length > 0) editCompareBitmap = images[0];
                    if (genPreviewView != null && images.length > 0) genPreviewView.setImageBitmap(images[0]);
                    if (genStatusView != null) genStatusView.setText("ì™„ë£Œ Â· " + saved + "ì¥ ê°¤ëŸ¬ë¦¬ ì €ì¥ë¨");
                    if (genProgressBar != null) genProgressBar.setVisibility(View.GONE);
                    if (generateBtn != null) generateBtn.setEnabled(true);
                    if (cancelBtn != null) cancelBtn.setVisibility(View.GONE);
                    if (generationQueue.pendingCount() == 0) GenerationForegroundService.stop(V14Activity.this);
                });
            });
        }

        @Override public void onJobFailed(GenerationQueue.Job job, String message) {
            DiagnosticsCenter.log("GEN_ERR", message);
            runOnUiThread(() -> {
                if (genStatusView != null) genStatusView.setText("ì‹¤íŒ¨: " + message);
                if (genProgressBar != null) genProgressBar.setVisibility(View.GONE);
                if (generateBtn != null) generateBtn.setEnabled(true);
                if (cancelBtn != null) cancelBtn.setVisibility(View.GONE);
                if (generationQueue.pendingCount() == 0) GenerationForegroundService.stop(V14Activity.this);
                Toast.makeText(V14Activity.this, message, Toast.LENGTH_LONG).show();
            });
        }
    };

    private final DownloadCoordinator.Observer downloadObserver = new DownloadCoordinator.Observer() {
        @Override public void onDownloadUpdated(DownloadCoordinator.DownloadStatus st) {
            if (st.error != null) DiagnosticsCenter.log("DL_ERR", st.modelId + ": " + st.error);
        }

        @Override public void onDownloadCompleted(String modelId, File file) {
            DiagnosticsCenter.log("DL", "ì„¤ì¹˜ ì™„ë£Œ: " + modelId);
            runOnUiThread(() -> {
                selectedModel = modelId;
                prefs.edit().putString("model", selectedModel).apply();
                Toast.makeText(V14Activity.this, "ì„¤ì¹˜ ì™„ë£Œ: " + file.getName(), Toast.LENGTH_SHORT).show();
                if ("store".equals(currentTab)) showModelStore();
            });
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("v14_settings", MODE_PRIVATE);
        rewardCredits = prefs.getInt("reward_credits", 0);
        rewardViews = prefs.getInt("reward_views", 0);
        ui = new UiKit(this, prefs.getBoolean("dark_theme", true));
        models = new ModelManager(this);
        loras = new LoraManager(this);
        referenceStore = new ReferenceImageStore(this);
        prompts = new PromptStudio(this);
        characters = new CharacterStudio(this);
        projects = new ProjectManager(this);
        storage = new StorageCenter(this);
        galleryRepo = new GalleryRepository(this);
        storeRepo = new ModelStoreRepository();
        generationQueue = GenerationQueue.shared();
        generationQueue.attachPersistence(new File(getFilesDir(), "queue_pending.json"));
        generationQueue.restoreFromDisk(new GenerationQueue.Listener() {
            public void started(int index, int total) { mainHandler.post(progressPoller); }
            public void completed(Bitmap image, int index) {}
            public void failed(String message, int index) {}
        });

        selectedModel = prefs.getString("model", "sd15");
        selectedVae = prefs.getString("vae", "");
        selectedSampler = prefs.getString("sampler", "euler");
        selectedScheduler = prefs.getString("scheduler", "auto");
        ipAdapterEnabled = prefs.getBoolean("ip_adapter_enabled", false);
        ipAdapterStrength = Math.max(0f, Math.min(1f, prefs.getFloat("ip_adapter_strength", 0.8f)));
        try {
            selectedReferenceRole = ReferenceImageStore.Role.valueOf(
                    prefs.getString("ip_adapter_reference_role", ReferenceImageStore.Role.CHARACTER.name()));
        } catch (Exception ignored) {
            selectedReferenceRole = ReferenceImageStore.Role.CHARACTER;
        }
        String savedReference = prefs.getString("ip_adapter_reference", "");
        ipAdapterReferenceFile = savedReference.isEmpty() ? null : new File(savedReference);
        String savedReferences = prefs.getString("ip_adapter_references", "");
        if (!savedReferences.isEmpty()) for (String path : savedReferences.split("\\|")) {
            File f = new File(path); if (f.isFile()) ipAdapterReferenceFiles.add(f);
        }
        if (ipAdapterReferenceFiles.isEmpty() && ipAdapterReferenceFile != null && ipAdapterReferenceFile.isFile()) {
            ipAdapterReferenceFiles.add(ipAdapterReferenceFile);
        }
        String savedReferenceStrengths = prefs.getString("ip_adapter_reference_strengths", "");
        if (!savedReferenceStrengths.isEmpty()) {
            String[] values = savedReferenceStrengths.split("\\|");
            ipAdapterReferenceStrengths = new float[values.length];
            for (int i = 0; i < values.length; i++) {
                try { ipAdapterReferenceStrengths[i] = clampReferenceStrength(Float.parseFloat(values[i])); }
                catch (Exception ignored) { ipAdapterReferenceStrengths[i] = ipAdapterStrength; }
            }
        }
        ensureIpAdapterReferenceStrengths();
        generationControlNetEnabled = prefs.getBoolean("generation_controlnet_enabled", false);
        generationControlNetType = prefs.getString("generation_controlnet_type", "none");
        String controlReference = prefs.getString("generation_controlnet_reference", "");
        generationControlNetReferenceFile = controlReference.isEmpty() ? null : new File(controlReference);
        generationControlNetStrength = Math.max(0f, Math.min(2f, prefs.getFloat("generation_controlnet_strength", 0.8f)));
        String multiPaths = prefs.getString("generation_controlnet_multi_references", "");
        String multiTypes = prefs.getString("generation_controlnet_multi_types", "");
        if (!multiPaths.isEmpty()) {
            for (String path : multiPaths.split("\\|")) {
                File f = new File(path);
                if (f.isFile()) generationMultiControlReferences.add(f);
            }
        }
        if (!multiTypes.isEmpty()) {
            for (String type : multiTypes.split(",")) {
                if (!type.trim().isEmpty()) generationMultiControlTypes.add(type.trim().toLowerCase(Locale.US));
            }
        }
        String multiStrengths = prefs.getString("generation_controlnet_multi_strengths", "");
        if (!multiStrengths.isEmpty()) {
            for (String value : multiStrengths.split(",")) {
                try { generationMultiControlStrengths.add(Math.max(0f, Math.min(2f, Float.parseFloat(value)))); }
                catch (NumberFormatException ignored) { generationMultiControlStrengths.add(0.8f); }
            }
        }

        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        showHome();
    }

    @Override
    protected void onStart() {
        super.onStart();
        generationQueue.addObserver(queueObserver);
        DownloadCoordinator.shared().addObserver(downloadObserver);
    }

    @Override
    protected void onStop() {
        super.onStop();
        mainHandler.removeCallbacks(progressPoller);
        generationQueue.removeObserver(queueObserver);
        DownloadCoordinator.shared().removeObserver(downloadObserver);
    }

    private void screen(String tabId, String title) {
        currentTab = tabId;
        genStatusView = null; genProgressBar = null; genPreviewView = null; generateBtn = null; cancelBtn = null;
        LinearLayout root = ui.col();
        root.setBackgroundColor(ui.bg);
        ui.applyEdgeToEdge(this, root);

        LinearLayout header = ui.row();
        header.addView(ui.text(title, 20, ui.text), ui.lp(0, ui.dp(54), 1));
        Button qBtn = ui.button("ëŒ€ê¸°ì—´(" + generationQueue.pendingCount() + ")");
        qBtn.setOnClickListener(v -> showQueueScreen());
        header.addView(qBtn, ui.lp(-2, ui.dp(44)));
        Button setBtn = ui.button("âš™");
        setBtn.setOnClickListener(v -> showSettings());
        header.addView(setBtn, ui.lp(ui.dp(46), ui.dp(44)));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = ui.col();
        content.setPadding(0, 0, 0, ui.dp(12));
        scroll.addView(content);
        root.addView(scroll, ui.lp(-1, 0, 1));

        LinearLayout nav = ui.row();
        String[][] tabs = {{"home", "í™ˆ"}, {"gen", "ìƒì„±"}, {"edit", "í¸ì§‘"}, {"reward", "ë³´ìƒ"}, {"store", "ëª¨ë¸"}, {"studio", "ìŠ¤íŠœë””ì˜¤"}, {"gallery", "ê°¤ëŸ¬ë¦¬"}};
        for (String[] t : tabs) {
            Button b = t[0].equals(tabId) ? ui.accentButton(t[1]) : ui.button(t[1]);
            b.setTextSize(11);
            nav.addView(b, ui.lp(0, ui.dp(48), 1));
            b.setOnClickListener(v -> {
                if ("home".equals(t[0])) showHome();
                else if ("gen".equals(t[0])) showGenerate();
                else if ("edit".equals(t[0])) showEditScreen();
                else if ("reward".equals(t[0])) showRewards();
                else if ("store".equals(t[0])) showModelStore();
                else if ("studio".equals(t[0])) showStudio();
                else { galleryPage = 0; showGallery(); }
            });
        }
        root.addView(nav);
        setContentView(root);
        root.requestApplyInsets();
    }

    private boolean engineReady() {
        return NativeEngine.isNativeLibraryLoaded() && NativeEngine.nativeIsAvailable();
    }

    private static String referenceRoleLabel(ReferenceImageStore.Role role) {
        if (role == ReferenceImageStore.Role.STYLE) return "ìŠ¤íƒ€ì¼";
        if (role == ReferenceImageStore.Role.OUTFIT) return "ì˜ìƒ";
        if (role == ReferenceImageStore.Role.COMPOSITION) return "êµ¬ë„";
        if (role == ReferenceImageStore.Role.COLOR) return "ìƒ‰ê°";
        return "ìºë¦­í„°";
    }

    private void showHome() {
        screen("home", "LocalCanvas V16.0");
        PerformanceMonitor.Snapshot perf = PerformanceMonitor.capture(this);
        ui.card(content, ui.text("ì—”ì§„ ìƒíƒœ\n" + (engineReady() ? "â— " + NativeEngine.nativeRuntimeStatus()
                : "â—‹ ë„¤ì´í‹°ë¸Œ ì—”ì§„ ë¯¸ì—°ê²° (APKì— stable-diffusion.cpp í•„ìš”)"), 13, engineReady() ? ui.good : ui.warn));
        ui.card(content, ui.text("ì„ íƒ ëª¨ë¸: " + selectedModel
                + "\ní™œì„± LoRA: " + loras.activeLoras().size() + "ê°œ"
                + "\nRAM: " + perf.availRamMb + "/" + perf.totalRamMb + " MB Â· ë°œì—´: " + perf.thermalLabel
                + (perf.batteryTempC > 0 ? " (" + perf.batteryTempC + "Â°C)" : ""), 13, ui.text));
        ui.card(content, ui.text(storage.report(), 13, ui.muted));

        Button go = ui.accentButton("ï¼‹ ì´ë¯¸ì§€ ìƒì„± ì‹œì‘");
        go.setOnClickListener(v -> showGenerate());
        ui.card(content, go);
    }

    /**
     * A policy-safe rewarded-ad prototype. It intentionally does not open,
     * click, scrape, or auto-play third-party ads. A production integration
     * should call grantReward() only from the ad network's verified reward
     * callback after the user starts the ad.
     */
    private void showRewards() {
        screen("reward", "ë³´ìƒ ì„¼í„°");

        LinearLayout wallet = ui.col();
        wallet.addView(ui.text("ë‚´ í¬ë ˆë”§", 13, ui.muted));
        TextView balance = ui.text(String.format(Locale.US, "%,d", rewardCredits), 34, ui.accent);
        wallet.addView(balance);
        wallet.addView(ui.text("ì´ë¯¸ì§€ ìƒì„±ì— ì‚¬ìš©í•  ìˆ˜ ìˆëŠ” í…ŒìŠ¤íŠ¸ í¬ë ˆë”§", 12, ui.muted));
        ui.card(content, wallet);

        LinearLayout mission = ui.col();
        mission.addView(ui.text("ì˜¤ëŠ˜ì˜ ë¦¬ì›Œë“œ", 18, ui.text));
        mission.addView(ui.text("ì§§ì€ ê´‘ê³ ë¥¼ ì§ì ‘ ì‹œì‘í•˜ê³  ëê¹Œì§€ ì‹œì²­í•˜ë©´\ní¬ë ˆë”§ 5,000ì„ ë°›ì„ ìˆ˜ ìˆì–´ìš”.", 14, ui.text));
        TextView progress = ui.text(String.format(Locale.US, "ì˜¤ëŠ˜ ì‹œì²­ %d / 10íšŒ", rewardViews), 13, ui.muted);
        mission.addView(progress);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(10);
        bar.setProgress(Math.min(10, rewardViews));
        mission.addView(bar, ui.lp(-1, ui.dp(8)));

        Button watch = ui.accentButton("ì‹œì²­ ì‹œì‘");
        TextView status = ui.text("ê´‘ê³ ë¥¼ ìë™ìœ¼ë¡œ ì‹¤í–‰í•˜ê±°ë‚˜ í´ë¦­í•˜ì§€ ì•ŠìŠµë‹ˆë‹¤.", 12, ui.warn);
        mission.addView(watch, ui.lp(-1, ui.dp(52)));
        mission.addView(status);
        ui.card(content, mission);

        LinearLayout info = ui.col();
        info.addView(ui.text("ì—°ë™ ì•ˆë‚´", 16, ui.text));
        info.addView(ui.text("ì´ í™”ë©´ì€ ì•ˆì „í•œ UI ë°ëª¨ì…ë‹ˆë‹¤. ì‹¤ì œ ì„œë¹„ìŠ¤ì—ì„œëŠ”\nAdMobÂ·Unity Ads ë“± ìŠ¹ì¸ëœ ë¦¬ì›Œë“œ ê´‘ê³  SDKë¥¼ ì‚¬ìš©í•˜ê³ ,\nê²€ì¦ëœ ë³´ìƒ ì½œë°±ì—ì„œë§Œ í¬ë ˆë”§ì„ ì§€ê¸‰í•˜ì„¸ìš”.", 13, ui.muted));
        Button usage = ui.button("í¬ë ˆë”§ ì‚¬ìš©ëŸ‰ ë³´ê¸°");
        usage.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("í¬ë ˆë”§ ì‚¬ìš©ëŸ‰")
                .setMessage("í˜„ì¬ ì”ì•¡: " + String.format(Locale.US, "%,d", rewardCredits) + "\nìµœê·¼ ìƒì„± ê¸°ëŠ¥ì—ì„œ ì‚¬ìš©í•  ìˆ˜ ìˆì–´ìš”.")
                .setPositiveButton("í™•ì¸", null).show());
        info.addView(usage);
        ui.card(content, info);

        watch.setOnClickListener(v -> startRewardDemo(balance, progress, bar, status, watch));
    }

    private void startRewardDemo(TextView balance, TextView progress, ProgressBar bar,
                                 TextView status, Button watch) {
        if (rewardViews >= 10) {
            status.setText("ì˜¤ëŠ˜ì˜ ì‹œì²­ íšŸìˆ˜ë¥¼ ëª¨ë‘ ì‚¬ìš©í–ˆì–´ìš”.");
            return;
        }
        watch.setEnabled(false);
        final int[] remaining = {5};
        status.setText("ì‹œì²­ ì¤‘ Â· " + remaining[0] + "ì´ˆ ë‚¨ìŒ");
        Runnable tick = new Runnable() {
            @Override public void run() {
                remaining[0]--;
                if (remaining[0] > 0) {
                    status.setText("ì‹œì²­ ì¤‘ Â· " + remaining[0] + "ì´ˆ ë‚¨ìŒ");
                    rewardHandler.postDelayed(this, 1000L);
                } else {
                    grantReward(balance, progress, bar, status, watch);
                }
            }
        };
        rewardHandler.postDelayed(tick, 1000L);
    }

    private void grantReward(TextView balance, TextView progress, ProgressBar bar,
                             TextView status, Button watch) {
        rewardCredits += 5000;
        rewardViews++;
        prefs.edit().putInt("reward_credits", rewardCredits)
                .putInt("reward_views", rewardViews).apply();
        balance.setText(String.format(Locale.US, "%,d", rewardCredits));
        progress.setText(String.format(Locale.US, "ì˜¤ëŠ˜ ì‹œì²­ %d / 10íšŒ", rewardViews));
        bar.setProgress(Math.min(10, rewardViews));
        status.setText("ì™„ë£Œ Â· í¬ë ˆë”§ 5,000ì„ ë°›ì•˜ì–´ìš”.");
        watch.setEnabled(rewardViews < 10);
    }

    private void showGenerate() {
        screen("gen", "ì´ë¯¸ì§€ ìƒì„±");
        LinearLayout form = ui.col();
        form.addView(ui.text("ëª¨ë¸: " + selectedModel + (selectedVae.isEmpty() ? "" : " Â· VAE: " + selectedVae), 14, ui.text));

        genPreviewView = new ImageView(this);
        genPreviewView.setAdjustViewBounds(true);
        genPreviewView.setContentDescription("ìƒì„±ëœ ì´ë¯¸ì§€ ë¯¸ë¦¬ë³´ê¸°");
        form.addView(genPreviewView, ui.lp(-1, -2));
        genPreviewView.setMinimumHeight(ui.dp(180));
        promptInput = ui.input("í”„ë¡¬í”„íŠ¸ (í•œê¸€ ë˜ëŠ” ì˜ì–´ íƒœê·¸)", prefs.getString("prompt", ""));
        negativeInput = ui.input("ë„¤ê±°í‹°ë¸Œ í”„ë¡¬í”„íŠ¸", prefs.getString("negative", "lowres, bad anatomy, blurry"));
        ui.field(form, "í”„ë¡¬í”„íŠ¸", promptInput);
        ui.field(form, "ë„¤ê±°í‹°ë¸Œ í”„ë¡¬í”„íŠ¸", negativeInput);
        watch(promptInput, "prompt");
        watch(negativeInput, "negative");
        final LinearLayout suggestionsRow = ui.col();
        form.addView(suggestionsRow);
        promptInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
            public void onTextChanged(CharSequence t, int start, int before, int count) {
                suggestionsRow.removeAllViews();
                String raw = t.toString();
                int comma = raw.lastIndexOf(',');
                String prefix = raw.substring(comma + 1).trim();
                if (prefix.length() < 2) return;
                List<String> matches = prompts.suggestions(prefix);
                for (int i = 0; i < Math.min(5, matches.size()); i++) {
                    final String tag = matches.get(i);
                    if (tag.equalsIgnoreCase(prefix)) continue;
                    Button choice = ui.button(tag);
                    choice.setOnClickListener(v -> {
                        promptInput.setText(raw.substring(0, comma + 1) + (comma >= 0 ? " " : "") + tag + ", ");
                        promptInput.setSelection(promptInput.length());
                    });
                    suggestionsRow.addView(choice);
                }
            }
            public void afterTextChanged(Editable e) {}
        });

        LinearLayout pTools = ui.row();
        Button koBtn = ui.button("í•œê¸€â†’íƒœê·¸");
        koBtn.setOnClickListener(v -> promptInput.setText(prompts.translateKoreanInput(promptInput.getText().toString())));
        Button conflictBtn = ui.button("ì¤‘ë³µ/ì¶©ëŒ");
        conflictBtn.setOnClickListener(v -> {
            String dedup = prompts.deduplicate(promptInput.getText().toString());
            promptInput.setText(dedup);
            List<String> c = prompts.detectConflicts(dedup);
            Toast.makeText(this, c.isEmpty() ? "ì¶©ëŒ ì—†ìŒ (ì¤‘ë³µ ì •ë¦¬ë¨)" : "ì¶©ëŒ ê°ì§€: " + String.join(", ", c), Toast.LENGTH_LONG).show();
        });
        Button presetBtn = ui.button("í”„ë¦¬ì…‹");
        presetBtn.setOnClickListener(v -> presetDialog());
        Button randomBtn = ui.button("ëœë¤ íƒœê·¸");
        randomBtn.setOnClickListener(v -> promptInput.append((promptInput.length() == 0 ? "" : ", ") + prompts.randomTags(4)));
        Button mixBtn = ui.button("í”„ë¡¬í”„íŠ¸ í˜¼í•©");
        mixBtn.setOnClickListener(v -> {
            EditText second = ui.input("í˜¼í•©í•  ë‘ ë²ˆì§¸ í”„ë¡¬í”„íŠ¸", "");
            new AlertDialog.Builder(this).setTitle("í”„ë¡¬í”„íŠ¸ í˜¼í•©").setView(second)
                    .setPositiveButton("í˜¼í•©", (d, w) -> promptInput.setText(prompts.mix(promptInput.getText().toString(), second.getText().toString(), 0.5f)))
                    .setNegativeButton("ì·¨ì†Œ", null).show();
        });
        pTools.addView(koBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(conflictBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(presetBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(randomBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(mixBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(pTools);
        LinearLayout tagTools = ui.row();
        Button favoriteTagBtn = ui.button("í˜„ì¬ íƒœê·¸ ì¦ê²¨ì°¾ê¸°");
        favoriteTagBtn.setOnClickListener(v -> {
            String raw = promptInput.getText().toString();
            int comma = raw.lastIndexOf(',');
            String tag = raw.substring(comma + 1).trim();
            if (tag.isEmpty()) {
                Toast.makeText(this, "í”„ë¡¬í”„íŠ¸ ëì— ì €ì¥í•  íƒœê·¸ë¥¼ ì…ë ¥í•˜ì„¸ìš”.", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean active = prompts.toggleFavorite(tag);
            favoriteTagBtn.setText(active ? "ì¦ê²¨ì°¾ê¸° í•´ì œ" : "í˜„ì¬ íƒœê·¸ ì¦ê²¨ì°¾ê¸°");
            Toast.makeText(this, active ? "íƒœê·¸ë¥¼ ì¦ê²¨ì°¾ê¸°ì— ì¶”ê°€í–ˆìŠµë‹ˆë‹¤." : "íƒœê·¸ ì¦ê²¨ì°¾ê¸°ë¥¼ í•´ì œí–ˆìŠµë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
        });
        Button customTagBtn = ui.button("ì‚¬ìš©ì íƒœê·¸ ì €ì¥");
        customTagBtn.setOnClickListener(v -> {
            String raw = promptInput.getText().toString();
            int comma = raw.lastIndexOf(',');
            String tag = raw.substring(comma + 1).trim();
            if (tag.isEmpty()) {
                Toast.makeText(this, "í”„ë¡¬í”„íŠ¸ ëì— ì €ì¥í•  ì‚¬ìš©ì íƒœê·¸ë¥¼ ì…ë ¥í•˜ì„¸ìš”.", Toast.LENGTH_SHORT).show();
                return;
            }
            prompts.addCustomTag(tag);
            Toast.makeText(this, "ì‚¬ìš©ì íƒœê·¸ë¡œ ì €ì¥í–ˆìŠµë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
        });
        Button weightTagBtn = ui.button("íƒœê·¸ ê°€ì¤‘ì¹˜");
        weightTagBtn.setOnClickListener(v -> showPromptWeightDialog());
        tagTools.addView(favoriteTagBtn, ui.lp(0, ui.dp(44), 1));
        tagTools.addView(customTagBtn, ui.lp(0, ui.dp(44), 1));
        tagTools.addView(weightTagBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(tagTools);
        TextView tokenCountView = ui.text("ì¶”ì • íƒœê·¸ í† í°: " + prompts.estimatedTokenCount(promptInput.getText().toString()), 12, ui.muted);
        form.addView(tokenCountView);
        promptInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tokenCountView.setText("ì¶”ì • íƒœê·¸ í† í°: " + prompts.estimatedTokenCount(s.toString()));
            }
            public void afterTextChanged(Editable e) {}
        });

        LinearLayout cTools = ui.row();
        Button charBtn = ui.button("ìºë¦­í„° ì‚½ì…");
        charBtn.setOnClickListener(v -> characterDialog());
        Button loraBtn = ui.button("í™œì„± LoRA(" + loras.activeLoras().size() + ")");
        loraBtn.setOnClickListener(v -> { storeFilter = "lora"; showModelStore(); });
        Button lastSeedBtn = ui.button("ë§ˆì§€ë§‰ Seed");
        lastSeedBtn.setOnClickListener(v -> {
            long last = prefs.getLong("last_seed", -1L);
            if (seedInput != null) seedInput.setText(String.valueOf(last));
        });
        cTools.addView(charBtn, ui.lp(0, ui.dp(44), 1));
        cTools.addView(loraBtn, ui.lp(0, ui.dp(44), 1));
        cTools.addView(lastSeedBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(cTools);

        LinearLayout qualRow = ui.row();
        Button qFast = ui.button("ë¹ ë¦„(12)");
        qFast.setOnClickListener(v -> { stepsInput.setText("12"); cfgInput.setText("6.0"); });
        Button qBal = ui.button("ê· í˜•(20)");
        qBal.setOnClickListener(v -> { stepsInput.setText("20"); cfgInput.setText("7.0"); });
        Button qHigh = ui.button("ê³ í’ˆì§ˆ(30)");
        qHigh.setOnClickListener(v -> { stepsInput.setText("30"); cfgInput.setText("7.5"); });
        qualRow.addView(qFast, ui.lp(0, ui.dp(40), 1));
        qualRow.addView(qBal, ui.lp(0, ui.dp(40), 1));
        qualRow.addView(qHigh, ui.lp(0, ui.dp(40), 1));
        ui.field(form, "í’ˆì§ˆ í”„ë¦¬ì…‹", qualRow);

        LinearLayout ratioRow = ui.row();
        String[][] ratios = {{"1:1", "512", "512"}, {"3:4", "576", "768"}, {"16:9", "768", "432"}, {"SDXL", "1024", "1024"}};
        for (String[] r : ratios) {
            Button rb = ui.button(r[0]);
            rb.setOnClickListener(v -> { widthInput.setText(r[1]); heightInput.setText(r[2]); });
            ratioRow.addView(rb, ui.lp(0, ui.dp(40), 1));
        }
        ui.field(form, "ë¹„ìœ¨ í”„ë¦¬ì…‹", ratioRow);

        widthInput = numericInput("ê°€ë¡œ (64~2048)", prefs.getString("width", "512"));
        heightInput = numericInput("ì„¸ë¡œ (64~2048)", prefs.getString("height", "512"));
        LinearLayout dimRow = ui.row();
        dimRow.addView(widthInput, ui.lp(0, ui.dp(48), 1));
        dimRow.addView(heightInput, ui.lp(0, ui.dp(48), 1));
        ui.field(form, "í•´ìƒë„ (8ì˜ ë°°ìˆ˜)", dimRow);

        stepsInput = numericInput("Steps (1~200)", prefs.getString("steps", "20"));
        cfgInput = numericInput("CFG (1~30)", prefs.getString("cfg", "7.0"));
        seedInput = numericInput("Seed (-1=ëœë¤)", prefs.getString("seed", "-1"));
        LinearLayout optRow = ui.row();
        optRow.addView(stepsInput, ui.lp(0, ui.dp(48), 1));
        optRow.addView(cfgInput, ui.lp(0, ui.dp(48), 1));
        optRow.addView(seedInput, ui.lp(0, ui.dp(48), 1));
        ui.field(form, "Steps Â· CFG Â· Seed", optRow);

        batchInput = numericInput("Batch (1~8)", prefs.getString("batch", "1"));
        clipSkipInput = numericInput("CLIP Skip (1~12)", prefs.getString("clip_skip", "1"));
        LinearLayout advNumRow = ui.row();
        advNumRow.addView(batchInput, ui.lp(0, ui.dp(48), 1));
        advNumRow.addView(clipSkipInput, ui.lp(0, ui.dp(48), 1));
        ui.field(form, "ë°°ì¹˜ ìˆ˜ Â· CLIP Skip", advNumRow);

        watch(widthInput, "width"); watch(heightInput, "height");
        watch(stepsInput, "steps"); watch(cfgInput, "cfg"); watch(seedInput, "seed");
        watch(batchInput, "batch"); watch(clipSkipInput, "clip_skip");

        LinearLayout sampRow = ui.row();
        Button sampBtn = ui.button("ìƒ˜í”ŒëŸ¬: " + selectedSampler);
        sampBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("ìƒ˜í”ŒëŸ¬ ì„ íƒ")
                .setItems(SAMPLERS, (d, w) -> { selectedSampler = SAMPLERS[w]; prefs.edit().putString("sampler", selectedSampler).apply(); sampBtn.setText("ìƒ˜í”ŒëŸ¬: " + selectedSampler); }).show());
        Button schedBtn = ui.button("ìŠ¤ì¼€ì¤„ëŸ¬: " + selectedScheduler);
        schedBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("ìŠ¤ì¼€ì¤„ëŸ¬ ì„ íƒ")
                .setItems(SCHEDULERS, (d, w) -> { selectedScheduler = SCHEDULERS[w]; prefs.edit().putString("scheduler", selectedScheduler).apply(); schedBtn.setText("ìŠ¤ì¼€ì¤„ëŸ¬: " + selectedScheduler); }).show());
        sampRow.addView(sampBtn, ui.lp(0, ui.dp(44), 1));
        sampRow.addView(schedBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(sampRow);

        CheckBox hiresCb = new CheckBox(this);
        hiresCb.setText("Hires.fix 2ë‹¨ê³„ ê³ í•´ìƒë„ (1.5x)");
        hiresCb.setTextColor(ui.text);
        hiresCb.setChecked(prefs.getBoolean("hires", false));
        hiresCb.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("hires", c).apply());
        form.addView(hiresCb);

        LinearLayout ipRow = ui.row();
        CheckBox ipCb = new CheckBox(this);
        ipCb.setText("IP-Adapter ì°¸ì¡° ì‚¬ìš©");
        ipCb.setTextColor(ui.text);
        ipCb.setChecked(ipAdapterEnabled);
        ipCb.setOnCheckedChangeListener((b, c) -> {
            ipAdapterEnabled = c;
            prefs.edit().putBoolean("ip_adapter_enabled", c).apply();
        });
        Button ipRefBtn = ui.button(ipAdapterReferenceFiles.size() > 1 ? "ì°¸ì¡° ì´ë¯¸ì§€ " + ipAdapterReferenceFiles.size() + "ì¥"
                : (ipAdapterReferenceFile != null && ipAdapterReferenceFile.isFile() ? "ì°¸ì¡° ì´ë¯¸ì§€ ë³€ê²½" : "ì°¸ì¡° ì´ë¯¸ì§€ ì„ íƒ"));
        ipRefBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, REQ_PICK_IP_ADAPTER_REFERENCE);
        });
        ipRow.addView(ipCb, ui.lp(0, ui.dp(48), 1));
        ipRow.addView(ipRefBtn, ui.lp(0, ui.dp(48), 1));
        form.addView(ipRow);
        LinearLayout ipRoleRow = ui.row();
        Button ipRoleBtn = ui.button("ì°¸ì¡° ì—­í• : " + referenceRoleLabel(selectedReferenceRole));
        ipRoleBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("ì°¸ì¡° ì´ë¯¸ì§€ ì—­í• ")
                .setItems(new String[]{"ìºë¦­í„°", "ìŠ¤íƒ€ì¼", "ì˜ìƒ", "êµ¬ë„", "ìƒ‰ê°"}, (d, which) -> {
                    ReferenceImageStore.Role[] roles = ReferenceImageStore.Role.values();
                    selectedReferenceRole = roles[which];
                    prefs.edit().putString("ip_adapter_reference_role", selectedReferenceRole.name()).apply();
                    ipRoleBtn.setText("ì°¸ì¡° ì—­í• : " + referenceRoleLabel(selectedReferenceRole));
                }).show());
        ipRoleRow.addView(ipRoleBtn, ui.lp(-1, ui.dp(44)));
        form.addView(ipRoleRow);
        TextView ipStrengthLabel = ui.text("IP-Adapter ì°¸ì¡° ê°•ë„: " + String.format(Locale.US, "%.2f", ipAdapterStrength), 12, ui.muted);
        SeekBar ipStrengthBar = new SeekBar(this);
        ipStrengthBar.setMax(100);
        ipStrengthBar.setProgress(Math.round(ipAdapterStrength * 100f));
        ipStrengthBar.setContentDescription("IP-Adapter ì°¸ì¡° ê°•ë„");
        ipStrengthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                ipAdapterStrength = progress / 100f;
                ipStrengthLabel.setText("IP-Adapter ì°¸ì¡° ê°•ë„: " + String.format(Locale.US, "%.2f", ipAdapterStrength));
                if (fromUser) prefs.edit().putFloat("ip_adapter_strength", ipAdapterStrength).apply();
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        form.addView(ipStrengthLabel);
        form.addView(ipStrengthBar);
        Button perReferenceStrengthBtn = ui.button("ì°¸ì¡° ì´ë¯¸ì§€ë³„ ê°•ë„ ì„¤ì •");
        perReferenceStrengthBtn.setOnClickListener(v -> showIpAdapterReferenceStrengthDialog());
        form.addView(perReferenceStrengthBtn);
        form.addView(ui.text("ì—­í• ì€ ì°¸ì¡° íŒŒì¼ê³¼ í•¨ê»˜ ì €ì¥ë©ë‹ˆë‹¤. í˜„ì¬ DGL ì—”ì§„ì€ ì—­í• ë³„ ë…ë¦½ ê°•ë„ ì ìš©ì„ ì•„ì§ ì§€ì›í•˜ì§€ ì•ŠìŠµë‹ˆë‹¤.", 11, ui.muted));

        LinearLayout controlRow = ui.row();
        CheckBox controlCb = new CheckBox(this);
        controlCb.setText("ControlNet ì‚¬ìš©");
        controlCb.setTextColor(ui.text);
        controlCb.setChecked(generationControlNetEnabled);
        Button controlTypeBtn = ui.button("ìœ í˜•: " + generationControlNetType);
        Button controlRefBtn = ui.button(generationControlNetReferenceFile != null && generationControlNetReferenceFile.isFile()
                ? "ì œì–´ ì´ë¯¸ì§€ ë³€ê²½" : "ì œì–´ ì´ë¯¸ì§€ ì„ íƒ");
        controlCb.setOnCheckedChangeListener((b, checked) -> {
            generationControlNetEnabled = checked;
            prefs.edit().putBoolean("generation_controlnet_enabled", checked).apply();
        });
        String[] generationControlTypes = {"none", "canny", "lineart", "softedge", "scribble", "tile", "depth", "openpose"};
        controlTypeBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("ìƒì„± ControlNet ìœ í˜•")
                .setItems(generationControlTypes, (d, which) -> {
                    generationControlNetType = generationControlTypes[which];
                    prefs.edit().putString("generation_controlnet_type", generationControlNetType).apply();
                    controlTypeBtn.setText("ìœ í˜•: " + generationControlNetType);
                }).show());
        controlRefBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_PICK_CONTROLNET_REFERENCE);
        });
        controlRow.addView(controlCb, ui.lp(0, ui.dp(48), 1));
        controlRow.addView(controlTypeBtn, ui.lp(0, ui.dp(48), 1));
        controlRow.addView(controlRefBtn, ui.lp(0, ui.dp(48), 1));
        form.addView(controlRow);
        TextView controlStrengthLabel = ui.text("ControlNet ê°•ë„: " + String.format(Locale.US, "%.2f", generationControlNetStrength), 12, ui.muted);
        SeekBar controlStrengthBar = new SeekBar(this);
        controlStrengthBar.setMax(200);
        controlStrengthBar.setProgress(Math.round(generationControlNetStrength * 100f));
        controlStrengthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                generationControlNetStrength = progress / 100f;
                controlStrengthLabel.setText("ControlNet ê°•ë„: " + String.format(Locale.US, "%.2f", generationControlNetStrength));
                if (fromUser) prefs.edit().putFloat("generation_controlnet_strength", generationControlNetStrength).apply();
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        form.addView(controlStrengthLabel);
        form.addView(controlStrengthBar);
        form.addView(ui.text("Depth/OpenPoseëŠ” ì‹¤ì œ ì „ì²˜ë¦¬ ëª¨ë¸ì´ ì„¤ì¹˜ëœ ê²½ìš°ì—ë§Œ ì‚¬ìš©í•  ìˆ˜ ìˆìŠµë‹ˆë‹¤.", 11, ui.muted));

        Button multiControlBtn = ui.button(generationMultiControlReferences.size() > 1
                ? "ë‹¤ì¤‘ ControlNet " + generationMultiControlReferences.size() + "ê°œ ì„¤ì •"
                : "ë‹¤ì¤‘ ControlNet ì…ë ¥ ì„ íƒ (DGL)");
        multiControlBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, REQ_PICK_MULTI_CONTROLNET_REFERENCE);
        });
        form.addView(multiControlBtn, ui.lp(-1, ui.dp(44)));
        Button multiControlStrengthBtn = ui.button("ë‹¤ì¤‘ ControlNet ê°•ë„ ì„¤ì •");
        multiControlStrengthBtn.setEnabled(generationMultiControlReferences.size() > 1);
        multiControlStrengthBtn.setOnClickListener(v -> configureMultiControlStrengths());
        form.addView(multiControlStrengthBtn, ui.lp(-1, ui.dp(44)));
        form.addView(ui.text("ë‹¤ì¤‘ DGL ê²½ë¡œëŠ” 2ê°œ ì´ìƒ ì…ë ¥ì„ ì‹¤ì œ ControlNet ëª¨ë¸ë¡œ ë™ì‹œì— ì ìš©í•©ë‹ˆë‹¤. LoRAÂ·Hires.fixÂ·Img2ImgÂ·IP-Adapterì™€ í•¨ê»˜ ì‚¬ìš©í•  ìˆ˜ ì—†ìŠµë‹ˆë‹¤.", 11, ui.muted));



        genProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        genProgressBar.setMax(100);
        genProgressBar.setVisibility(View.GONE);
        form.addView(genProgressBar);

        genStatusView = ui.text("ëŒ€ê¸° ì¤‘", 13, ui.muted);
        form.addView(genStatusView);

        generateBtn = ui.accentButton("ì‹¤ì œ ì´ë¯¸ì§€ ìƒì„± / ëŒ€ê¸°ì—´ ì¶”ê°€");
        generateBtn.setOnClickListener(v -> enqueueCurrentGeneration());
        form.addView(generateBtn, ui.lp(-1, ui.dp(50)));

        Button compareParamsBtn = ui.button("íŒŒë¼ë¯¸í„° ë¹„êµ ìƒì„± (ëŒ€ê¸°ì—´)");
        compareParamsBtn.setOnClickListener(v -> showParameterComparisonDialog());
        form.addView(compareParamsBtn, ui.lp(-1, ui.dp(46)));

        cancelBtn = ui.button("í˜„ì¬ ìƒì„± ì¤‘ë‹¨ ë° ëŒ€ê¸°ì—´ ë¹„ìš°ê¸°");
        cancelBtn.setVisibility(generationQueue.currentJob() != null ? View.VISIBLE : View.GONE);
        cancelBtn.setOnClickListener(v -> {
            generationQueue.cancelPending();
            if (NativeEngine.isNativeLibraryLoaded()) NativeEngine.nativeCancel();
            genStatusView.setText("ì·¨ì†Œ ìš”ì²­ë¨");
        });
        form.addView(cancelBtn, ui.lp(-1, ui.dp(46)));
        ui.card(content, form);
    }

    private void showParameterComparisonDialog() {
        LinearLayout box = ui.col();
        EditText steps = ui.input("Steps ëª©ë¡ (ì˜ˆ: 12,20,30)", stepsInput == null ? "20" : stepsInput.getText().toString());
        EditText cfg = ui.input("CFG ëª©ë¡ (ì˜ˆ: 6,7,8)", cfgInput == null ? "7" : cfgInput.getText().toString());
        EditText seed = ui.input("Seed ëª©ë¡ (-1=ê° ì‘ì—… ëœë¤)", seedInput == null ? "-1" : seedInput.getText().toString());
        EditText samplers = ui.input("Sampler ëª©ë¡", selectedSampler);
        EditText schedulers = ui.input("Scheduler ëª©ë¡", selectedScheduler);
        box.addView(steps);
        box.addView(cfg);
        box.addView(seed);
        box.addView(samplers);
        box.addView(schedulers);
        box.addView(ui.text("ëª¨ë¸Â·í”„ë¡¬í”„íŠ¸Â·LoRAÂ·í¸ì§‘ ì„¤ì •ì„ ìœ ì§€í•˜ê³  ì…ë ¥í•œ ì¶•ì„ ë¹„êµí•©ë‹ˆë‹¤. ì‹¤ì œ ìƒì„± ì‘ì—…ì´ë¯€ë¡œ ëª¨ë¸ê³¼ ì—”ì§„ì´ í•„ìš”í•©ë‹ˆë‹¤.", 12, ui.muted));
        new AlertDialog.Builder(this).setTitle("ìƒì„± íŒŒë¼ë¯¸í„° ë¹„êµ")
                .setView(box)
                .setPositiveButton("ëŒ€ê¸°ì—´ì— ì¶”ê°€", (d, w) -> {
                    try {
                        List<GenerationComparisonPlan.Variant> plan = GenerationComparisonPlan.parseCartesian(
                                steps.getText().toString(), cfg.getText().toString(), seed.getText().toString(),
                                samplers.getText().toString(), schedulers.getText().toString(), 32);
                        String oldSteps = stepsInput.getText().toString();
                        String oldCfg = cfgInput.getText().toString();
                        String oldSeed = seedInput.getText().toString();
                        String oldSampler = selectedSampler;
                        String oldScheduler = selectedScheduler;
                        for (GenerationComparisonPlan.Variant variant : plan) {
                            stepsInput.setText(String.valueOf(variant.steps));
                            cfgInput.setText(String.valueOf(variant.cfg));
                            seedInput.setText(String.valueOf(variant.seed));
                            selectedSampler = variant.sampler;
                            selectedScheduler = variant.scheduler;
                            enqueueGeneration(null, null, null, "none", 0.75f, 0.8f);
                        }
                        stepsInput.setText(oldSteps);
                        cfgInput.setText(oldCfg);
                        seedInput.setText(oldSeed);
                        selectedSampler = oldSampler;
                        selectedScheduler = oldScheduler;
                        Toast.makeText(this, plan.size() + "ê°œ ë¹„êµ ì‘ì—…ì„ ëŒ€ê¸°ì—´ì— ì¶”ê°€í–ˆìŠµë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
                    } catch (RuntimeException e) {
                        Toast.makeText(this, "ë¹„êµ ì„¤ì • ì˜¤ë¥˜: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("ì·¨ì†Œ", null).show();
    }

    /** Loads and preprocesses the generation-screen ControlNet input off the UI thread. */
    private void enqueueCurrentGeneration() {
        if (generationMultiControlReferences.size() > 1) {
            if (ipAdapterEnabled || !loras.activeLoras().isEmpty() || prefs.getBoolean("hires", false)) {
                Toast.makeText(this, "ë‹¤ì¤‘ ControlNet DGLì€ IP-AdapterÂ·LoRAÂ·Hires.fixì™€ í•¨ê»˜ ì‚¬ìš©í•  ìˆ˜ ì—†ìŠµë‹ˆë‹¤.", Toast.LENGTH_LONG).show();
                return;
            }
            if (generationMultiControlTypes.size() != generationMultiControlReferences.size()) {
                configureMultiControlTypes();
                return;
            }
            File[] sources = generationMultiControlReferences.toArray(new File[0]);
            String[] types = generationMultiControlTypes.toArray(new String[0]);
            float[] strengths = new float[types.length];
            for (int i = 0; i < strengths.length; i++) {
                strengths[i] = generationMultiControlStrengths.size() == strengths.length
                        ? Math.max(0f, Math.min(2f, generationMultiControlStrengths.get(i))) : 0.8f;
            }
            enqueueGeneration(null, null, null, "none", 0.75f, 0.8f,
                    new MultiControlRequest(sources, null, types, strengths));
            return;
        }
        if (!generationControlNetEnabled || "none".equalsIgnoreCase(generationControlNetType)) {
            enqueueGeneration(null, null, null, "none", 0.75f, 0.8f);
            return;
        }
        if (generationControlNetReferenceFile == null || !generationControlNetReferenceFile.isFile()) {
            Toast.makeText(this, "ControlNet ì œì–´ ì´ë¯¸ì§€ë¥¼ ë¨¼ì € ì„ íƒí•˜ì„¸ìš”.", Toast.LENGTH_LONG).show();
            return;
        }
        final String type = generationControlNetType;
        final File sourceFile = generationControlNetReferenceFile;
        final float strength = generationControlNetStrength;
        TaskRuntime.decodeExecutor().submit(() -> {
            Bitmap source = BitmapFactory.decodeFile(sourceFile.getAbsolutePath());
            if (source == null) {
                runOnUiThread(() -> Toast.makeText(this, "ControlNet ì œì–´ ì´ë¯¸ì§€ë¥¼ ì½ì„ ìˆ˜ ì—†ìŠµë‹ˆë‹¤.", Toast.LENGTH_LONG).show());
                return;
            }
            try {
                Bitmap control = ImageEditProcessor.controlPreview(source, type);
                if (control != source) source.recycle();
                runOnUiThread(() -> enqueueGeneration(null, null, control, type, 0.75f, strength));
            } catch (Exception e) {
                if (!source.isRecycled()) source.recycle();
                runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void configureMultiControlStrengths() {
        int count = generationMultiControlReferences.size();
        if (count < 2) return;
        StringBuilder initial = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) initial.append(',');
            float value = generationMultiControlStrengths.size() == count
                    ? generationMultiControlStrengths.get(i) : 0.8f;
            initial.append(String.format(Locale.US, "%.2f", value));
        }
        EditText strengths = ui.input("ì´ë¯¸ì§€ ìˆœì„œëŒ€ë¡œ ê°•ë„ (0.0~2.0)", initial.toString());
        new AlertDialog.Builder(this).setTitle("ë‹¤ì¤‘ ControlNet ê°•ë„")
                .setView(strengths)
                .setMessage("ê° ì…ë ¥ ì´ë¯¸ì§€ì˜ ì˜í–¥ë„ë¥¼ ê°œë³„ ì„¤ì •í•©ë‹ˆë‹¤.")
                .setNegativeButton("ì·¨ì†Œ", null)
                .setPositiveButton("ì €ì¥", (d, w) -> {
                    String[] raw = strengths.getText().toString().split(",");
                    if (raw.length != count) {
                        Toast.makeText(this, "ì„ íƒí•œ ì´ë¯¸ì§€ ìˆ˜ì™€ ê°•ë„ ìˆ˜ê°€ ê°™ì•„ì•¼ í•©ë‹ˆë‹¤.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    generationMultiControlStrengths.clear();
                    try {
                        for (String value : raw) {
                            float parsed = Float.parseFloat(value.trim());
                            if (!Float.isFinite(parsed) || parsed < 0f || parsed > 2f) throw new NumberFormatException();
                            generationMultiControlStrengths.add(parsed);
                        }
                        persistMultiControlReferences();
                        showGenerate();
                    } catch (NumberFormatException e) {
                        generationMultiControlStrengths.clear();
                        Toast.makeText(this, "ê°•ë„ëŠ” 0.0~2.0 ì‚¬ì´ ìˆ«ìë¡œ ì…ë ¥í•˜ì„¸ìš”.", Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void configureMultiControlTypes() {
        int count = generationMultiControlReferences.size();
        EditText types = ui.input("ì´ë¯¸ì§€ ìˆœì„œëŒ€ë¡œ ìœ í˜• (ì˜ˆ: canny,lineart)",
                generationMultiControlTypes.isEmpty() ? "canny,".repeat(Math.max(0, count)).replaceAll(",$", "")
                        : String.join(",", generationMultiControlTypes));
        new AlertDialog.Builder(this).setTitle("ë‹¤ì¤‘ ControlNet ìœ í˜• ì„¤ì •")
                .setView(types)
                .setMessage("ì§€ì› ìœ í˜•: canny, lineart, softedge, scribble, tile, depth, openpose")
                .setNegativeButton("ì·¨ì†Œ", null)
                .setPositiveButton("ì €ì¥", (d, w) -> {
                    String[] raw = types.getText().toString().split(",");
                    if (raw.length != count) {
                        Toast.makeText(this, "ì„ íƒí•œ ì´ë¯¸ì§€ ìˆ˜ì™€ ìœ í˜• ìˆ˜ê°€ ê°™ì•„ì•¼ í•©ë‹ˆë‹¤.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    generationMultiControlTypes.clear();
            generationMultiControlStrengths.clear();
                    for (String value : raw) {
                        String type = value.trim().toLowerCase(Locale.US);
                        if ("none".equals(type) || !isGenerationControlType(type)) {
                            Toast.makeText(this, "ì§€ì›í•˜ì§€ ì•ŠëŠ” ControlNet ìœ í˜•: " + type, Toast.LENGTH_LONG).show();
                            generationMultiControlTypes.clear();
                            return;
                        }
                        generationMultiControlTypes.add(type);
                        generationMultiControlStrengths.add(0.8f);
                    }
                    persistMultiControlReferences();
                    showGenerate();
                }).show();
    }

    private boolean isGenerationControlType(String type) {
        return "canny".equals(type) || "lineart".equals(type) || "softedge".equals(type)
                || "scribble".equals(type) || "tile".equals(type)
                || "depth".equals(type) || "openpose".equals(type);
    }

    private void persistMultiControlReferences() {
        StringBuilder paths = new StringBuilder();
        for (File f : generationMultiControlReferences) {
            if (paths.length() > 0) paths.append('|');
            paths.append(f.getAbsolutePath());
        }
        StringBuilder strengths = new StringBuilder();
        for (int i = 0; i < generationMultiControlReferences.size(); i++) {
            if (strengths.length() > 0) strengths.append(',');
            float value = generationMultiControlStrengths.size() == generationMultiControlReferences.size()
                    ? generationMultiControlStrengths.get(i) : 0.8f;
            strengths.append(String.format(Locale.US, "%.3f", Math.max(0f, Math.min(2f, value))));
        }
        prefs.edit().putString("generation_controlnet_multi_references", paths.toString())
                .putString("generation_controlnet_multi_types", String.join(",", generationMultiControlTypes))
                .putString("generation_controlnet_multi_strengths", strengths.toString()).apply();
    }

    private static String joinFloatValues(java.util.List<Float> values) {
        StringBuilder out = new StringBuilder();
        if (values != null) for (Float value : values) {
            if (out.length() > 0) out.append(',');
            out.append(String.format(Locale.US, "%.3f", value == null ? 0.8f : value));
        }
        return out.toString();
    }

    private void showEditScreen() {
        screen("edit", "í¸ì§‘ Â· Inpaint Â· Outpaint Â· ControlNet");
        LinearLayout box = ui.col();
        if (editSourceBitmap != null && editHistory.current() == null) editHistory.reset(editSourceBitmap);

        LinearLayout topRow = ui.row();
        Button pickBtn = ui.button("ì´ë¯¸ì§€ ë¶ˆëŸ¬ì˜¤ê¸°");
        pickBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_PICK_EDIT_IMAGE);
        });
        Button compareBtn = ui.button("ì „/í›„ ë¹„êµ");
        topRow.addView(pickBtn, ui.lp(0, ui.dp(44), 1));
        topRow.addView(compareBtn, ui.lp(0, ui.dp(44), 1));
        box.addView(topRow);

        MaskCanvasView maskView = new MaskCanvasView(this);
        if (editSourceBitmap != null) {
            maskView.setBackgroundBitmap(showCompareAfter && editCompareBitmap != null ? editCompareBitmap : editSourceBitmap);
        }
        compareBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null || editCompareBitmap == null) {
                Toast.makeText(this, "ë¹„êµí•  ì›ë³¸ê³¼ ìƒì„± ê²°ê³¼ ì´ë¯¸ì§€ê°€ í•„ìš”í•©ë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
                return;
            }
            showCompareAfter = !showCompareAfter;
            maskView.setBackgroundBitmap(showCompareAfter ? editCompareBitmap : editSourceBitmap);
            Toast.makeText(this, showCompareAfter ? "í¸ì§‘ í›„" : "ì›ë³¸", Toast.LENGTH_SHORT).show();
        });
        box.addView(maskView, ui.lp(-1, ui.dp(270)));

        LinearLayout brushRow = ui.row();
        Button brushBtn = ui.button("ë¸ŒëŸ¬ì‹œ");
        brushBtn.setOnClickListener(v -> maskView.setEraseMode(false));
        Button eraseBtn = ui.button("ì§€ìš°ê°œ");
        eraseBtn.setOnClickListener(v -> maskView.setEraseMode(true));
        Button undoBtn = ui.button("ì‹¤í–‰ì·¨ì†Œ");
        undoBtn.setOnClickListener(v -> maskView.undo());
        Button redoBtn = ui.button("ë‹¤ì‹œì‹¤í–‰");
        redoBtn.setOnClickListener(v -> maskView.redo());
        Button clearBtn = ui.button("ì´ˆê¸°í™”");
        clearBtn.setOnClickListener(v -> maskView.clearMask());
        Button invertBtn = ui.button("ë§ˆìŠ¤í¬ ë°˜ì „");
        invertBtn.setOnClickListener(v -> maskView.invertMask());
        for (Button b : new Button[]{brushBtn, eraseBtn, undoBtn, redoBtn, clearBtn, invertBtn}) {
            brushRow.addView(b, ui.lp(0, ui.dp(42), 1));
        }
        box.addView(brushRow);

        TextView brushSizeLabel = ui.text("ë¸ŒëŸ¬ì‹œ í¬ê¸°: 32px", 12, ui.muted);
        SeekBar brushSizeBar = nß~ıêÚ$z{-®éÜj×vW"äÖöFVÂf–æÅfTÖöFVÅ&V6÷&BÒfTÖöFVÃ°Ğ¢f–æÂf–ÆRf–æÄ—&VfW&Væ6RÒ—FFW$Væ&ÆVBò—FFW%&VfW&Væ6Tf–ÆR¢çVÆÃ°Ğ¢f–æÂ¦fçWF–Âä'&”Æ—7CÄf–ÆSâf–æÄ—&VfW&Væ6W2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ€Ğ¢—FFW$Væ&ÆVBò—FFW%&VfW&Væ6Tf–ÆW2¢¦fçWF–Âä6öÆÆV7F–öç2æV×G”Æ—7B‚’“°Ğ¢f–æÂ7G&–æuµÒf–æÄ—&VfW&Væ6U&öÆW2Ò&VfW&Væ6U&öÆW4f÷$f–ÆW2€Ğ¢f–æÄ—&VfW&Væ6W2çFô'&’†æWrf–ÆU³Ò’“°Ğ¢f–ÆR6öçG&öÄæWDf–ÆRÒçVÆÃ°Ğ¢ÖöFVÄÖævW"äÖöFVÂ6VÆV7FVD6öçG&öÄÖöFVÂÒçVÆÃ°Ğ¢–b†7G&Ä&×ÒçVÆÂbb7G&ÅG—RÒçVÆÂbb&æöæR"æWVÇ4–væ÷&T66R†7G&ÅG—R’’°Ğ¢ÖöFVÄÖævW"äÖöFVÂ6VÆV7FVD6öçG&öÂÒ6öçG&öÄæWDÖöFVÅ6VÆV7F÷"æf–æB€Ğ¢ÖöFVÇ2æÆ—7D'•G—R„ÖöFVÄÖævW"ä76WEG—Rä4ôåE$ôÄäUB’Â7G&ÅG—R“°Ğ¢–b‡6VÆV7FVD6öçG&öÂÒçVÆÂ’°Ğ¢6VÆV7FVD6öçG&öÄÖöFVÂÒ6VÆV7FVD6öçG&öÃ°Ğ¢6öçG&öÄæWDf–ÆRÒ6VÆV7FVD6öçG&öÂæf–ÆS°Ğ¢ĞĞ¢–b†6öçG&öÄæWDf–ÆRÓÒçVÆÂ’°Ğ¢f–æÂ7G&–ær&WVW7FVD6öçG&öÂÒ7G&ÅG—S°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÀĞ¢$6öçG&öÄæWB"²&WVW7FVD6öçG&öÂ².É˜ÉÛÎË™ÙY¸©Bºª¸ÛÉØBº‹ÎÊÈJNË™ÙYÈKÉ©Bâ¸ºNº[‚Ê(^ºYÉÙ‚ºª¸ÛºÂ¸ÈË+NÙYÊxÉX®È«^¸¸¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢–b†vVæW&FT'FâÒçVÆÂ’vVæW&FT'Fâç6WDVæ&ÆVB‡G'VR“°Ğ¢–b†6æ6VÄ'FâÒçVÆÂ’6æ6VÄ'Fâç6WEf—6–&–Æ—G’…f–WrätôäR“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢ĞĞ¢f–æÂf–ÆRf–æÄ6öçG&öÄæWDf–ÆRÒ6öçG&öÄæWDf–ÆS°Ğ¢f–æÂÖöFVÄÖævW"äÖöFVÂf–æÄ6öçG&öÄÖöFVÂÒ6VÆV7FVD6öçG&öÄÖöFVÃ°Ğ¢f–æÂ×VÇF”6öçG&öÅ&WVW7B&WVW7FVD×VÇF”6öçG&öÂÒ×VÇF”6öçG&öÃ°Ğ¢f–æÂf–ÆRf–æÅ6–ævÆT6öçG&öÅ6÷W&6RÒvVæW&F–öä6öçG&öÄæWE&VfW&Væ6Tf–ÆS°Ğ¢f–æÂÖöFVÄÖævW"äÖöFVÅµÒ6VÆV7FVD×VÇF”6öçG&öÄÖöFVÇ2ÒæWrÖöFVÄÖævW"äÖöFVÅ·&WVW7FVD×VÇF”6öçG&öÂÓÒçVÆÀĞ¢ÇÂ&WVW7FVD×VÇF”6öçG&öÂçG—W2ÓÒçVÆÂò¢&WVW7FVD×VÇF”6öçG&öÂçG—W2æÆVæwF…Ó°Ğ¢–b‡&WVW7FVD×VÇF”6öçG&öÂÒçVÆÂ’°Ğ¢–b‡&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2ÓÒçVÆÂÇÂ&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2æÆVæwF‚Â Ğ¢ÇÂ&WVW7FVD×VÇF”6öçG&öÂçG—W2ÓÒçVÆÂÇÂ&WVW7FVD×VÇF”6öçG&öÂçG—W2æÆVæwF‚Ò&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2æÆVæwF‚’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.¸ºNÊI6öçG&öÄæWBÉè^º
R«ZÎÈKÉÛBÉŠÎ»	Nº[NÊxÉX®È«^¸¸¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢f–ÆUµÒ6VÆV7FVDÖöFVÇ2ÒæWrf–ÆU·&WVW7FVD×VÇF”6öçG&öÂçG—W2æÆVæwF…Ó°Ğ¢f÷"†–çB’Ò²’Â6VÆV7FVDÖöFVÇ2æÆVæwFƒ²’²²’°Ğ¢ÖöFVÄÖævW"äÖöFVÂ6VÆV7FVBÒ6öçG&öÄæWDÖöFVÅ6VÆV7F÷"æf–æB€Ğ¢ÖöFVÇ2æÆ—7D'•G—R„ÖöFVÄÖævW"ä76WEG—Rä4ôåE$ôÄäUB’Â&WVW7FVD×VÇF”6öçG&öÂçG—W5¶•Ò“°Ğ¢–b‡6VÆV7FVBÓÒçVÆÂ’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â$6öçG&öÄæWB"²&WVW7FVD×VÇF”6öçG&öÂçG—W5¶•Ò²"ºª¸ÛÉØBº‹ÎÊÈJNË™ÙYÈKÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢6VÆV7FVD×VÇF”6öçG&öÄÖöFVÇ5¶•ÒÒ6VÆV7FVC°Ğ¢6VÆV7FVDÖöFVÇ5¶•ÒÒ6VÆV7FVBæf–ÆS°Ğ¢ĞĞ¢&WVW7FVD×VÇF”6öçG&öÂæÖöFVÇ2Ò6VÆV7FVDÖöFVÇ3°Ğ¢ĞĞ Ğ¢–b†vVæW&FT'FâÒçVÆÂ’vVæW&FT'Fâç6WDVæ&ÆVB†fÇ6R“°Ğ¢–b†6æ6VÄ'FâÒçVÆÂ’6æ6VÄ'Fâç6WEf—6–&–Æ—G’…f–Wråd•4”$ÄR“°Ğ¢–b†vVå7FGW5f–WrÒçVÆÂ’vVå7FGW5f–Wrç6WEFW‡B‚.¸È«‹É{BËiN«ÊH»˜BÊIâââ"“°Ğ Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢7G&–ær–çFVw&—G”W'&÷"Ò–ç7V7DvVæW&F–öä76WG2†ÖöFVÂÂf–æÅfTÖöFVÅ&V6÷&BÂf–æÄ6öçG&öÄÖöFVÂÀĞ¢f–æÄ—ÖöFVÅ&V6÷&BÂf–æÄVæ6öFW$ÖöFVÅ&V6÷&BÂ6VÆV7FVD×VÇF”6öçG&öÄÖöFVÇ2“°Ğ¢–b†–çFVw&—G”W'&÷"ÒçVÆÂ’°Ğ¢f–ÄvVæW&F–öå&W&F–öâ†–çFVw&—G”W'&÷"“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢f–ÆR–æ—Df–ÆRÒ6fUFV×&—FÖ†–æ—D&×Â'F×ö–æ—Eò"²¦ö%V–B²"çær"“°Ğ¢f–ÆRÖ6´f–ÆRÒ6fUFV×&—FÖ†Ö6´&×Â'F×öÖ6µò"²¦ö%V–B²"çær"“°Ğ¢f–ÆR7G&Äf–ÆRÒ6fUFV×&—FÖ†7G&Ä&×Â'F×ö7G&Åò"²¦ö%V–B²"çær"“°Ğ¢f–ÆR—&VfW&Væ6Tf–ÆRÒf–æÄ—&VfW&Væ6RÓÒçVÆÂòçVÆÂ¢6fUFV×&—FÖ€Ğ¢æG&ö–Bæw&†–72ä&—FÖf7F÷'’æFV6öFTf–ÆR†f–æÄ—&VfW&Væ6RævWD'6öÇWFUF‚‚’’Â'F×ö—ò"²¦ö%V–B²"çær"“°Ğ Ğ¢vVæW&F–öåVWVRä¦ö"¦ö"ÒæWrvVæW&F–öåVWVRä¦ö"€Ğ¢¦ö%V–BÂÖöFVÄf–ÆRÂfTf–ÆRÀĞ¢f–æÄ6öçG&öÄæWDf–ÆRÂf–æÄ—ÖöFVÂÂf–æÄVæ6öFW$f–ÆRÀĞ¢Æ÷&F‡2ÂÆ÷&vV–v‡G2Âf–æÅ&ö×BÂæVu&ö×BÀĞ¢rÂ‚Â2Â6frÂ6VVBÂ&F6‚Â6Æ—6¶—ÂW&bç&V6öÖÖVæFVEF‡&VG2ÀĞ¢¦ö%6×ÆW"Â¦ö%66†VGVÆW"ÀĞ¢W6UgVÆ¶âÂ7TfÆÆ&6²ÂG'VRÂG'VRÂfUF–Æ–ærÂF—&V7D6öçbÀĞ¢†—&W2ÂãVbÂÂãVbÂ&ÆFVçB"ÀĞ¢–æ—Df–ÆRÂÖ6´f–ÆRÂ7G&VæwF‚Â7G&Äf–ÆRÂ7G&ÅG—RÂ7G&Å7G&VæwF‚ÀĞ¢—&VfW&Væ6Tf–ÆRÂ—FFW%7G&VæwF‚Â7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’“°Ğ¢¦ö"çvV'Fööå&ö¦V7EF‚ÒF&vWE&ö¦V7EFƒ°Ğ¢¦ö"çvV'Fööå66VæT–BÒF&vWE66VæT–C°Ğ¢¦ö"æ—FFW%&VfW&Væ6U&öÆW2Òf–æÄ—&VfW&Væ6U&öÆW2æ6ÆöæR‚“°Ğ¢¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2Òf–æÄ—&VfW&Væ6W2çFô'&’†æWrf–ÆU³Ò“°Ğ¢–b‡&WVW7FVD×VÇF”6öçG&öÂÒçVÆÂ’°Ğ¢¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2Ò&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2æ6ÆöæR‚“°Ğ¢ÒVÇ6R–b†f–æÅ6–ævÆT6öçG&öÅ6÷W&6RÒçVÆÂbbf–æÅ6–ævÆT6öçG&öÅ6÷W&6Ræ—4f–ÆR‚’’°Ğ¢¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2ÒæWrf–ÆUµ×¶f–æÅ6–ævÆT6öçG&öÅ6÷W&6WÓ°Ğ¢ĞĞ¢–b‡&WVW7FVD×VÇF”6öçG&öÂÒçVÆÂ’°Ğ¢f–ÆUµÒ6öçG&öÄ–çWG3°Ğ¢G'’°Ğ¢6öçG&öÄ–çWG2Ò&W&T×VÇF”6öçG&öÄf–ÆW2‡&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2Â&WVW7FVD×VÇF”6öçG&öÂçG—W2Â¦ö%V–B“°Ğ¢Ò6F6‚„”ôW†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.¸ºNÊI6öçG&öÄæWBÊNË)ºjÂÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢¦ö"æ6öçG&öÄæWDf–ÆW2Ò&WVW7FVD×VÇF”6öçG&öÂæÖöFVÇ3°Ğ¢¦ö"æ6öçG&öÄ–ÖvTf–ÆW2Ò6öçG&öÄ–çWG3°Ğ¢¦ö"æ6öçG&öÅG—W2Ò&WVW7FVD×VÇF”6öçG&öÂçG—W2æ6ÆöæR‚“°Ğ¢¦ö"æ6öçG&öÅ7G&VæwF‡2ÒæWrfÆöE¶6öçG&öÄ–çWG2æÆVæwF…Ó°Ğ¢f÷"†–çB’Ò²’Â6öçG&öÄ–çWG2æÆVæwFƒ²’²²’¦ö"æ6öçG&öÅ7G&VæwF‡5¶•ÒÒã†c°Ğ¢ĞĞ¢–b†f–æÄ—&VfW&Væ6W2ç6—¦R‚’â’°Ğ¢¦fçWF–Âä'&”Æ—7CÄf–ÆSâ6÷–VBÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ğ¢f÷"†–çB’Ò²’Âf–æÄ—&VfW&Væ6W2ç6—¦R‚“²’²²’°Ğ¢&—FÖ"Ò&—FÖf7F÷'’æFV6öFTf–ÆR†f–æÄ—&VfW&Væ6W2ævWB†’’ævWD'6öÇWFUF‚‚’“°Ğ¢f–ÆRbÒ6fUFV×&—FÖ†"Â'F×ö—ò"²¦ö%V–B²%ò"²’²"çær"“°Ğ¢–b†"ÒçVÆÂbb"æ—5&V7–6ÆVB‚’’"ç&V7–6ÆR‚“°Ğ¢–b†bÒçVÆÂ’6÷–VBæFB†b“°Ğ¢ĞĞ¢¦ö"æ—FFW$–ÖvTf–ÆW2Ò6÷–VBçFô'&’†æWrf–ÆU³Ò“°Ğ¢Vç7W&T—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ğ¢¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2Ò—FFW%&VfW&Væ6U7G&VæwF‡2æ6ÆöæR‚“°Ğ¢ĞĞ Ğ¢'VäöåV•F‡&VB‚‚’Óâ°Ğ¢–b†vVå7FGW5f–WrÒçVÆÂ’vVå7FGW5f–Wrç6WEFW‡B‚.¸È«‹É{BËiN«¹
‚+r¸*ÉØÉéÉxR"²†vVæW&F–öåVWVRçVæF–æt6÷VçB‚’²’“°Ğ¢Ò“°Ğ¢vVæW&F–öäf÷&Vw&÷VæE6W'f–6Rç7F'D–dæVVFVB‡F†—2Â.È9ŞÈKÊI¢"²&u&ö×B“°Ğ¢vVæW&F–öåVWVRç7V&Ö—B†¦ö"ÂæWrvVæW&F–öåVWVRäÆ—7FVæW"‚’°Ğ¢V&Æ–2fö–B7F'FVB†–çB–æFW‚Â–çBF÷FÂ’²Ö–ä†æFÆW"ç÷7B‡&öw&W75öÆÆW"“²ĞĞ¢V&Æ–2fö–B6ö×ÆWFVB„&—FÖ–ÖvRÂ–çB–æFW‚’·ĞĞ¢V&Æ–2fö–Bf–ÆVB…7G&–ærÖW76vRÂ–çB–æFW‚’·ĞĞ¢Ò“°Ğ¢Ò“°Ğ¢ĞĞ Ğ¢&—fFRfö–BVçVWVT&—FÖVF—B„&—FÖ–æ—BÂ&—FÖÖ6²Â&—FÖ7G&ÂÂ7G&–ær7G&ÅG—RÂfÆöBFVæö—6R’°Ğ¢VF—E6÷W&6T&—FÖÒ–æ—C°Ğ¢VçVWVTvVæW&F–öâ†–æ—BÂÖ6²Â7G&ÂÂ7G&ÅG—RÂFVæö—6RÂã†b“°Ğ¢ĞĞ Ğ¢ò¢¢W&f÷&×2÷FVçF–ÆÇ’W‡Vç6—fRÖöFVÂ†6†–æröfbF†RT’F‡&VB&Vf÷&RVWVR7V&Ö—76–öââ¢ğĞ¢&—fFR7G&–ær–ç7V7DvVæW&F–öä76WG2„ÖöFVÄÖævW"äÖöFVÂ6†V6·ö–çBÂÖöFVÄÖævW"äÖöFVÂfRÀĞ¢ÖöFVÄÖævW"äÖöFVÂ6öçG&öÄæWBÂÖöFVÄÖævW"äÖöFVÂ—FFW"ÀĞ¢ÖöFVÄÖævW"äÖöFVÂ–ÖvTVæ6öFW"ÀĞ¢ÖöFVÄÖævW"äÖöFVÅµÒ×VÇF”6öçG&öÄæWG2’°Ğ¢ÖöFVÄÖævW"äÖöFVÅµÒ76WG2Ò¶6†V6·ö–çBÂfRÂ6öçG&öÄæWBÂ—FFW"Â–ÖvTVæ6öFW'Ó°Ğ¢7G&–æuµÒÆ&VÇ2Ò².«‹»;‚ºª¸Û‚"Â%dR"Â$6öçG&öÄæWB"Â$•ÔFFW""Â.ÉÛNºûÊxÉÛËÙN¸ÙB'Ó°Ğ¢f÷"†–çB’Ò²’Â76WG2æÆVæwFƒ²’²²’°Ğ¢7G&–ærW'&÷"Ò–ç7V7DvVæW&F–öä76WB†76WG5¶•ÒÂÆ&VÇ5¶•Ò“°Ğ¢–b†W'&÷"ÒçVÆÂ’&WGW&âW'&÷#°Ğ¢ĞĞ¢–b†×VÇF”6öçG&öÄæWG2ÒçVÆÂ’°Ğ¢f÷"†–çB’Ò²’Â×VÇF”6öçG&öÄæWG2æÆVæwFƒ²’²²’°Ğ¢7G&–ærW'&÷"Ò–ç7V7DvVæW&F–öä76WB†×VÇF”6öçG&öÄæWG5¶•ÒÂ.¸ºNÊI6öçG&öÄæWB"²’“°Ğ¢–b†W'&÷"ÒçVÆÂ’&WGW&âW'&÷#°Ğ¢ĞĞ¢ĞĞ¢&WGW&âçVÆÃ°Ğ¢ĞĞ Ğ¢&—fFR7G&–ær–ç7V7DvVæW&F–öä76WB„ÖöFVÄÖævW"äÖöFVÂ76WBÂ7G&–ærÆ&VÂ’°Ğ¢–b†76WBÓÒçVÆÂ’&WGW&âçVÆÃ°Ğ¢ÖöFVÄÖævW"äÖöFVÅ7FGW27FGW2ÒÖöFVÇ2æ–ç7V7B†76WB“°Ğ¢–b‡7FGW2ÒÖöFVÄÖævW"äÖöFVÅ7FGW2å$TE’’°Ğ¢&WGW&âÆ&VÂ²"«(ÊiÒÈºNØÊƒ¢"²ÖöFVÄÖævW"ç7FGW4Æ&VÂ‡7FGW2“°Ğ¢ĞĞ¢&WGW&âçVÆÃ°Ğ¢ĞĞ Ğ¢&—fFRfö–Bf–ÄvVæW&F–öå&W&F–öâ…7G&–ærÖW76vR’°Ğ¢'VäöåV•F‡&VB‚‚’Óâ°Ğ¢–b†vVå7FGW5f–WrÒçVÆÂ’vVå7FGW5f–Wrç6WEFW‡B‚.ÊH»˜BÈºNØÊƒ¢"²ÖW76vR“°Ğ¢–b†vVæW&FT'FâÒçVÆÂ’vVæW&FT'Fâç6WDVæ&ÆVB‡G'VR“°Ğ¢–b†6æ6VÄ'FâÒçVÆÂ’6æ6VÄ'Fâç6WEf—6–&–Æ—G’…f–WrätôäR“°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2ÂÖW76vRÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ğ¢Ò“°Ğ¢ĞĞ Ğ¢&—fFRf–ÆR6fUFV×&—FÖ„&—FÖ"Â7G&–æræÖR’°Ğ¢–b†"ÓÒçVÆÂ’&WGW&âçVÆÃ°Ğ¢f–ÆRbÒæWrf–ÆR†vWD66†TF—"‚’ÂæÖR“°Ğ¢–ÖvTVF—E&ö6W76÷"ç6fUæuv—F„ÖWFFF†"ÂbÂçVÆÂÂçVÆÂ“°Ğ¢&WGW&âc°Ğ¢ĞĞ Ğ¢&—fFRf–ÆUµÒ&W&T×VÇF”6öçG&öÄf–ÆW2„f–ÆUµÒ6÷W&6W2Â7G&–æuµÒG—W2Â7G&–ær¦ö%V–B’F‡&÷w2”ôW†6WF–öâ°Ğ¢–b‡6÷W&6W2ÓÒçVÆÂÇÂG—W2ÓÒçVÆÂÇÂ6÷W&6W2æÆVæwF‚ÒG—W2æÆVæwF‚ÇÂ6÷W&6W2æÆVæwF‚Â"’°Ğ¢F‡&÷ræWr”ôW†6WF–öâ‚.¸ºNÊI6öçG&öÄæWBÉè^º
^ÉÛBÉŠÎ»	Nº[NÊxÉX®È«^¸¸¸ºB"“°Ğ¢ĞĞ¢f–ÆUµÒ÷WBÒæWrf–ÆU·6÷W&6W2æÆVæwF…Ó°Ğ¢G'’°Ğ¢f÷"†–çB’Ò²’Â6÷W&6W2æÆVæwFƒ²’²²’°Ğ¢–b‡6÷W&6W5¶•ÒÓÒçVÆÂÇÂ6÷W&6W5¶•Òæ—4f–ÆR‚’’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûÊx«ÉxnÈ«^¸¸¸ºC¢"²’“°Ğ¢&—FÖ6÷W&6RÒ&—FÖf7F÷'’æFV6öFTf–ÆR‡6÷W&6W5¶•ÒævWD'6öÇWFUF‚‚’“°Ğ¢–b‡6÷W&6RÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûÊxº[ÂÉÛŞÉØBÈ‰‚ÉxnÈ«^¸¸¸ºC¢"²’“°Ğ¢G'’°Ğ¢&—FÖ6öçG&öÂÒ–ÖvTVF—E&ö6W76÷"æ6öçG&öÅ&Wf–Wr‡6÷W&6RÂG—W5¶•Ò“°Ğ¢÷WE¶•ÒÒ6fUFV×&—FÖ†6öçG&öÂÂ'F×ö7G&Åò"²¦ö%V–B²%ò"²’²"çær"“°Ğ¢–b†6öçG&öÂÒ6÷W&6Rbb6öçG&öÂæ—5&V7–6ÆVB‚’’6öçG&öÂç&V7–6ÆR‚“°Ğ¢Òf–æÆÇ’°Ğ¢–b‚6÷W&6Ræ—5&V7–6ÆVB‚’’6÷W&6Rç&V7–6ÆR‚“°Ğ¢ĞĞ¢–b†÷WE¶•ÒÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûÊxÊNË)ºjÎÉyÈºNØÊÙhÈ«^¸¸¸ºC¢"²’“°Ğ¢ĞĞ¢&WGW&â÷WC°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢f÷"„f–ÆRb¢÷WB’–b†bÒçVÆÂ’bæFVÆWFR‚“°Ğ¢–b†R–ç7Fæ6Vöb”ôW†6WF–öâ’F‡&÷r„”ôW†6WF–öâ’S°Ğ¢F‡&÷ræWr”ôW†6WF–öâ‚.¸ºNÊI6öçG&öÄæWBÊNË)ºjÂÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂR“°Ğ¢ĞĞ¢ĞĞ Ğ¢&—fFRf–ÆR6fTvVæW&FVEær„vVæW&F–öåVWVRä¦ö"¦ö"Â&—FÖ"Â7G&–ærvVä–æfòÂ–çB–G‚’°Ğ¢f–ÆRF&vWBÒæWrf–ÆR†vÆÆW'•&WòæF—&V7F÷'’‚’Â$Æö6Ä6çf5ò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²%ò"²–G‚²"çær"“°Ğ¢¥4ôäö&¦V7BÖWFÒæWr¥4ôäö&¦V7B‚“°Ğ¢G'’°Ğ¢ÖWFçWB‚'&ö×B"Â¦ö"ç&ö×B“°Ğ¢ÖWFçWB‚&æVvF—fR"Â¦ö"ææVvF—fR“°Ğ¢ÖWFçWB‚&ÖöFVÂ"Â¦ö"æÖöFVÂÒçVÆÂò¦ö"æÖöFVÂævWDæÖR‚’¢""“°Ğ¢–b†¦ö"æÖöFVÂÒçVÆÂ’°Ğ¢f÷"„ÖöFVÄÖævW"äÖöFVÂ6æF–FFR¢ÖöFVÇ2æÆ—7B‚’’°Ğ¢–b†¦ö"æÖöFVÂæWVÇ2†6æF–FFRæf–ÆR’’²ÖWFçWB‚&ÖöFVÅö–B"Â6æF–FFRæ–B“²'&V³²ĞĞ¢ĞĞ¢ĞĞ¢ÖWFçWB‚'7FW2"Â¦ö"ç7FW2“°Ğ¢ÖWFçWB‚&6fr"Â¦ö"æ6fr“°Ğ¢ÖWFçWB‚'6VVB"Â¦ö"ç6VVB“°Ğ¢ÖWFçWB‚'v–GF‚"Â¦ö"çv–GF‚“°Ğ¢ÖWFçWB‚&†V–v‡B"Â¦ö"æ†V–v‡B“°Ğ¢ÖWFçWB‚&&F6‚"Â¦ö"æ&F6„6÷VçB“°Ğ¢ÖWFçWB‚&6Æ—÷6¶—"Â¦ö"æ6Æ—6¶—“°Ğ¢ÖWFçWB‚'6×ÆW""Â¦ö"ç6×ÆW"“°Ğ¢ÖWFçWB‚'66†VGVÆW""Â¦ö"ç66†VGVÆW"“°Ğ¢ÖWFçWB‚&†—&W2"Â¦ö"æ†—&W4Væ&ÆVB“°Ğ¢ÖWFçWB‚&6öçG&öÅ÷G—R"Â¦ö"æ6öçG&öÅG—RÓÒçVÆÂò&æöæR"¢¦ö"æ6öçG&öÅG—R“°Ğ¢ÖWFçWB‚&6öçG&öÅ÷7G&VæwF‚"Â¦ö"æ6öçG&öÅ7G&VæwF‚“°Ğ¢–b†¦ö"æ—FFW"ÒçVÆÂ’°Ğ¢ÖWFçWB‚&—öFFW%÷&VfW&Væ6U÷&öÆR"Â6VÆV7FVE&VfW&Væ6U&öÆRææÖR‚’“°Ğ¢÷&ræ§6öâä¥4ôä'&’&öÆW2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢–b†¦ö"æ—FFW%&VfW&Væ6U&öÆW2ÒçVÆÂ’°Ğ¢f÷"…7G&–ær&öÆR¢¦ö"æ—FFW%&VfW&Væ6U&öÆW2’&öÆW2çWB‡&öÆRÓÒçVÆÂò$4„$5DU""¢&öÆR“°Ğ¢ĞĞ¢ÖWFçWB‚&—öFFW%÷&VfW&Væ6U÷&öÆW2"Â&öÆW2“°Ğ¢ĞĞ¢–b†¦ö"æ6öçG&öÄæWDf–ÆW2ÒçVÆÂbb¦ö"æ6öçG&öÄæWDf–ÆW2æÆVæwF‚â’°Ğ¢÷&ræ§6öâä¥4ôä'&’6öçG&öÄÖöFVÇ2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢÷&ræ§6öâä¥4ôä'&’6öçG&öÄ–ÖvW2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢÷&ræ§6öâä¥4ôä'&’6öçG&öÅG—W2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢÷&ræ§6öâä¥4ôä'&’6öçG&öÅ7G&VæwF‡2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢f÷"†–çB’Ò²’Â¦ö"æ6öçG&öÄæWDf–ÆW2æÆVæwFƒ²’²²’°Ğ¢f–ÆRÖöFVÂÒ¦ö"æ6öçG&öÄæWDf–ÆW5¶•Ó°Ğ¢f–ÆR–ÖvRÒ¦ö"æ6öçG&öÄ–ÖvTf–ÆW2ÒçVÆÂbb’Â¦ö"æ6öçG&öÄ–ÖvTf–ÆW2æÆVæwF€Ğ¢ò¦ö"æ6öçG&öÄ–ÖvTf–ÆW5¶•Ò¢çVÆÃ°Ğ¢7G&–ærG—RÒ¦ö"æ6öçG&öÅG—W2ÒçVÆÂbb’Â¦ö"æ6öçG&öÅG—W2æÆVæwF€Ğ¢ò¦ö"æ6öçG&öÅG—W5¶•Ò¢&6æç’#°Ğ¢fÆöB7G&VæwF‚Ò¦ö"æ6öçG&öÅ7G&VæwF‡2ÒçVÆÂbb’Â¦ö"æ6öçG&öÅ7G&VæwF‡2æÆVæwF€Ğ¢ò¦ö"æ6öçG&öÅ7G&VæwF‡5¶•Ò¢ã†c°Ğ¢6öçG&öÄÖöFVÇ2çWB†ÖöFVÂÓÒçVÆÂò""¢ÖöFVÂævWD'6öÇWFUF‚‚’“°Ğ¢6öçG&öÄ–ÖvW2çWB†–ÖvRÓÒçVÆÂò""¢–ÖvRævWD'6öÇWFUF‚‚’“°Ğ¢6öçG&öÅG—W2çWB‡G—RÓÒçVÆÂò&6æç’"¢G—R“°Ğ¢6öçG&öÅ7G&VæwF‡2çWB„ÖF‚æÖ‚ƒbÂÖF‚æÖ–âƒ&bÂ7G&VæwF‚’’“°Ğ¢ĞĞ¢ÖWFçWB‚&6öçG&öÆæWEöÖöFVÇ2"Â6öçG&öÄÖöFVÇ2“°Ğ¢ÖWFçWB‚&6öçG&öÆæWEö–ÖvW2"Â6öçG&öÄ–ÖvW2“°Ğ¢ÖWFçWB‚&6öçG&öÆæWE÷G—W2"Â6öçG&öÅG—W2“°Ğ¢ÖWFçWB‚&6öçG&öÆæWE÷7G&VæwF‡2"Â6öçG&öÅ7G&VæwF‡2“°Ğ¢ĞĞ¢–b†¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2ÒçVÆÂbb¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2æÆVæwF‚â’°Ğ¢÷&ræ§6öâä¥4ôä'&’6÷W&6T6öçG&öÇ2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢f÷"„f–ÆR6÷W&6R¢¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2’°Ğ¢–b‡6÷W&6RÒçVÆÂbb6÷W&6Ræ—4f–ÆR‚’’6÷W&6T6öçG&öÇ2çWB‡6÷W&6RævWD'6öÇWFUF‚‚’“°Ğ¢ĞĞ¢–b‡6÷W&6T6öçG&öÇ2æÆVæwF‚‚’â’ÖWFçWB‚&6öçG&öÅ÷6÷W&6Uö–ÖvW2"Â6÷W&6T6öçG&öÇ2“°Ğ¢ĞĞ¢ÖWFçWB‚&—öFFW""Â¦ö"æ—FFW"ÒçVÆÂ“°Ğ¢ÖWFçWB‚&—öFFW%÷7G&VæwF‚"Â¦ö"æ—FFW%7G&VæwF‚“°Ğ¢–b†¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2ÒçVÆÂbb¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2æÆVæwF‚â’°Ğ¢÷&ræ§6öâä¥4ôä'&’&VfW&Væ6U7G&VæwF‡2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢f÷"†fÆöBfÇVR¢¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2’&VfW&Væ6U7G&VæwF‡2çWB†6Æ×&VfW&Væ6U7G&VæwF‚‡fÇVR’“°Ğ¢ÖWFçWB‚&—öFFW%÷&VfW&Væ6U÷7G&VæwF‡2"Â&VfW&Væ6U7G&VæwF‡2“°Ğ¢ĞĞ¢–b†¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2ÒçVÆÂbb¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2æÆVæwF‚â’°Ğ¢÷&ræ§6öâä¥4ôä'&’6÷W&6U&VfW&Væ6W2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢f÷"„f–ÆR6÷W&6R¢¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2’°Ğ¢–b‡6÷W&6RÒçVÆÂbb6÷W&6Ræ—4f–ÆR‚’’6÷W&6U&VfW&Væ6W2çWB‡6÷W&6RævWD'6öÇWFUF‚‚’“°Ğ¢ĞĞ¢–b‡6÷W&6U&VfW&Væ6W2æÆVæwF‚‚’â’ÖWFçWB‚&—öFFW%÷6÷W&6U÷&VfW&Væ6W2"Â6÷W&6U&VfW&Væ6W2“°Ğ¢ĞĞ¢÷&ræ§6öâä¥4ôä'&’Æ÷&f–ÆW2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢÷&ræ§6öâä¥4ôä'&’Æ÷&vV–v‡G2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ğ¢–b†¦ö"æÆ÷&F‡2ÒçVÆÂ’°Ğ¢f÷"†–çB’Ò²’Â¦ö"æÆ÷&F‡2æÆVæwFƒ²’²²’°Ğ¢Æ÷&f–ÆW2çWB†¦ö"æÆ÷&F‡5¶•Ò“°Ğ¢Æ÷&vV–v‡G2çWB†¦ö"æÆ÷&vV–v‡G2ÒçVÆÂbb’Â¦ö"æÆ÷&vV–v‡G2æÆVæwF‚ò¦ö"æÆ÷&vV–v‡G5¶•Ò¢ã†b“°Ğ¢ĞĞ¢ĞĞ¢ÖWFçWB‚&Æ÷&÷F‡2"ÂÆ÷&f–ÆW2“°Ğ¢ÖWFçWB‚&Æ÷&÷vV–v‡G2"ÂÆ÷&vV–v‡G2“°Ğ¢–b†¦ö"çfRÒçVÆÂ’°Ğ¢f÷"„ÖöFVÄÖævW"äÖöFVÂ6æF–FFR¢ÖöFVÇ2æÆ—7B‚’’°Ğ¢–b†¦ö"çfRæWVÇ2†6æF–FFRæf–ÆR’’²ÖWFçWB‚'fUö–B"Â6æF–FFRæ–B“²'&V³²ĞĞ¢ĞĞ¢ĞĞ¢–b†vVä–æfòÒçVÆÂbbvVä–æfòæ—4V×G’‚’’ÖWFçWB‚&Væv–æUö–æfò"ÂvVä–æfò“°Ğ¢Ò6F6‚„W†6WF–öâ–væ÷&VB’·ĞĞ¢&WGW&â–ÖvTVF—E&ö6W76÷"ç6fUæuv—F„ÖWFFF†"ÂF&vWBÂ$Æö6Ä6çf2"ÂÖWFçFõ7G&–ær‚’’òF&vWB¢çVÆÃ°Ğ¢ĞĞ Ğ¢&—fFRfö–B6öæf—&Õ&VÖ÷fR„ÖöFVÄÖævW"äÖöFVÂÒ’°Ğ¢–b„æF—fTVæv–æRæ—4vVæW&F–æu6fR‚’ÇÂvVæW&F–öåVWVRæ—4ÖöFVÄ–åW6R†Òæf–ÆRævWD'6öÇWFUF‚‚’’’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.È9ŞÈK¹‰¸©B¸È«‹É{NÉyÈIÂÈ*ÎÉª’ÊIÉÛ‚ºª¸ÛÉØÈ*ŞÊ	ÎÙZÈ‰‚ÉxnÈ«^¸¸¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ºª¸Û‚ôdb"Ğ¢ç6WDÖW76vR†ÒææÖR²"ØÈÎÉÛÎÉØBÈ*ŞÊ	ÎÙY«:º™NºªºjÎº[ÂÙ[NÊ	ÎÙZ«˜ÎÉ©Cò"Ğ¢ç6WE÷6—F—fT'WGFöâ‚.È*ŞÊ	Â"Â†BÂr’Óâ°Ğ¢–b†ÖöFVÇ2ç&VÖ÷fR†Òæ–BÂÒçG—R’’°Ğ¢–b‡6VÆV7FVDÖöFVÂæWVÇ2†Òæ–B’’6VÆV7FVDÖöFVÂÒ'6CR#°Ğ¢–b‡6VÆV7FVEfRæWVÇ2†Òæ–B’’6VÆV7FVEfRÒ"#°Ğ¢6†÷tÖöFVÅ7F÷&R‚“°Ğ¢ÒVÇ6RFö7BæÖ¶UFW‡B‡F†—2Â.È*ŞÊ	Â¹‰¸©Bº™NºªºjÂÙ[NÊ	ÂÈºNØÊ‚"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ğ¢Ò’ç6WDæVvF—fT'WGFöâ‚.ËzÈhÂ"ÂçVÆÂ’ç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B6†÷tF÷væÆöDF–Æör…7G&–ær–BÂÖöFVÄÖævW"ä76WEG—RG—RÂ7G&–æræÖRÂ7G&–ærW&ÂÂ7G&–ær6†#Sb’°Ğ¢Æ–æV$Æ–÷WB&öG’ÒV’æ6öÂ‚“°Ğ¢&öw&W74&"&"ÒæWr&öw&W74&"‡F†—2ÂçVÆÂÂæG&ö–Bå"æGG"ç&öw&W74&%7G–ÆT†÷&—¦öçFÂ“°Ğ¢&"ç6WDÖ‚ƒ“°Ğ¢FW‡Ef–Wr×6rÒV’çFW‡B‚.¸È«‹ÊI"Â2ÂV’æ×WFVB“°Ğ¢&öG’æFEf–Wr†&"“°Ğ¢&öG’æFEf–Wr†×6r“°Ğ Ğ¢ÆW'DF–ÆörF–ÆörÒæWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR†æÖR²"¸ºNÉ«NºÎ¹9Â"’ç6WEf–Wr†&öG’Ğ¢ç6WE÷6—F—fT'WGFöâ‚.È¹ÎÉé"ÂçVÆÂ’ç6WDæWWG&Ä'WGFöâ‚.ÉÛÎÈ¹ÎÊ	^ÊxşËzÈhÂ"ÂçVÆÂ’ç6WDæVvF—fT'WGFöâ‚.¸º¾«‹"ÂçVÆÂ’æ7&VFR‚“°Ğ Ğ¢F÷væÆöD6ö÷&F–æF÷"äö'6W'fW"FÆtö'2ÒæWrF÷væÆöD6ö÷&F–æF÷"äö'6W'fW"‚’°Ğ¢÷fW'&–FRV&Æ–2fö–BöäF÷væÆöEWFFVB„F÷væÆöD6ö÷&F–æF÷"äF÷væÆöE7FGW27B’°Ğ¢–b‚7BæÖöFVÄ–BæWVÇ2†–B’’&WGW&ã°Ğ¢'VäöåV•F‡&VB‚‚’Óâ°Ğ¢–b‡7BæW'&÷"ÒçVÆÂ’°Ğ¢×6rç6WEFW‡B‚.ÉŠNºYƒ¢"²7BæW'&÷"“°Ğ¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB‡G'VR“°Ğ¢ÒVÇ6R°Ğ¢&"ç6WE&öw&W72‡7BçW&6VçB‚’“°Ğ¢F÷V&ÆRÖ'2Ò7Bç7VVD'—FW5W%6V2‚’òƒ#Bã¢#Bã“°Ğ¢ÆöærWFÒ7BæWF6V6öæG2‚“°Ğ¢×6rç6WEFW‡B…7G&–æræf÷&ÖB„Æö6ÆRåU2Â"VBRR+rRãbÔ"÷2W2"ÀĞ¢7BçW&6VçB‚’ÂÖ'2ÂWFãÒò"+r¸*ÉØÈ¹Î«B"²WF²'2"¢""’“°Ğ¢ĞĞ¢Ò“°Ğ¢ĞĞ¢÷fW'&–FRV&Æ–2fö–BöäF÷væÆöD6ö×ÆWFVB…7G&–ærÖöFVÄ–BÂf–ÆRf–ÆR’°Ğ¢–b†ÖöFVÄ–BæWVÇ2†–B’’'VäöåV•F‡&VB†F–Æös£¦F—6Ö—72“°Ğ¢ĞĞ¢Ó°Ğ Ğ¢F–Æörç6WDöå6†÷tÆ—7FVæW"‡‚Óâ°Ğ¢F÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’æFDö'6W'fW"†FÆtö'2“°Ğ¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ğ¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB†fÇ6R“°Ğ¢F÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’ç7F'DF÷væÆöB†ÖöFVÇ2Â–BÂG—RÂW&ÂÂ6†#Sb“°Ğ¢Ò“°Ğ¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåôäUUE$Â’ç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ğ¢F÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’æ6æ6VÂ†–B“°Ğ¢×6rç6WEFW‡B‚.ËzÈhÂÉ©NË*Ş¹
‚+r¸ºNÉØÂôîÉyÈIÂÉêÎ«	Â"“°Ğ¢Ò“°Ğ¢Ò“°Ğ¢F–Æörç6WDöäF—6Ö—74Æ—7FVæW"†BÓâF÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’ç&VÖ÷fTö'6W'fW"†FÆtö'2’“°Ğ¢F–Æörç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B6†÷tÆ÷&F÷væÆöDF–Æör„ÖöFVÅ7F÷&U&W÷6—F÷'’å7F÷&T—FVÒ—FVÒ’°Ğ¢Æ–æV$Æ–÷WB&öG’ÒV’æ6öÂ‚“°Ğ¢&öw&W74&"&"ÒæWr&öw&W74&"‡F†—2ÂçVÆÂÂæG&ö–Bå"æGG"ç&öw&W74&%7G–ÆT†÷&—¦öçFÂ“°Ğ¢&"ç6WDÖ‚ƒ“°Ğ¢FW‡Ef–Wr×6rÒV’çFW‡B‚.¸È«‹ÊI"Â2ÂV’æ×WFVB“°Ğ¢&öG’æFEf–Wr†&"“°Ğ¢&öG’æFEf–Wr†×6r“°Ğ¢ÆW'DF–ÆörF–ÆörÒæWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR†—FVÒææÖR²"Æõ$ÈJNË™‚"Ğ¢ç6WEf–Wr†&öG’’ç6WE÷6—F—fT'WGFöâ‚.È¹ÎÉé"ÂçVÆÂ’ç6WDæVvF—fT'WGFöâ‚.¸º¾«‹"ÂçVÆÂ’æ7&VFR‚“°Ğ¢¦fçWF–Âæ6öæ7W'&VçBæFöÖ–2äFöÖ–4&ööÆVâ6æ6VÂÒæWr¦fçWF–Âæ6öæ7W'&VçBæFöÖ–2äFöÖ–4&ööÆVâ†fÇ6R“°Ğ¢F–Æörç6WDöå6†÷tÆ—7FVæW"‡‚ÓâF–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ğ¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB†fÇ6R“°Ğ¢F6µ'VçF–ÖRææWGv÷&´W†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢7G&–ær–BÒ&6—f—F•ò"²—FVÒæ–Bç&WÆ6TÆÂ‚%µäÕ¦×£Ó’åòÕÒ"Â%ò"“°Ğ¢f–ÆR÷WBÒÆ÷&2æF÷væÆöB†–BÂ—FVÒæF÷væÆöEW&ÂÂçVÆÂÂ†FöæRÂF÷FÂÂVÆ6VB’Óâ'VäöåV•F‡&VB‚‚’Óâ°Ğ¢–çBW&6VçBÒF÷FÂâò†–çB’ÖF‚æÖ–âƒÂÂFöæR¢ÂòF÷FÂ’¢°Ğ¢&"ç6WE&öw&W72‡W&6VçB“°Ğ¢F÷V&ÆR7VVBÒVÆ6VBâòFöæR¢ãòVÆ6VBòƒ#Bã¢#Bã’¢°Ğ¢×6rç6WEFW‡B…7G&–æræf÷&ÖB„Æö6ÆRåU2Â"VBRR+rRãbÔ"÷2"ÂW&6VçBÂ7VVB’“°Ğ¢Ò’Â6æ6VÂÂ—FVÒææÖRÂ%7G–ÆR"Â—FVÒæ&6†—FV7GW&RÂ""“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²F–ÆöræF—6Ö—72‚“²Fö7BæÖ¶UFW‡B‡F†—2Â$Æõ$ÈJNË™‚É˜Nº8Ã¢"²÷WBævWDæÖR‚’ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷tÖöFVÅ7F÷&R‚“²Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²×6rç6WEFW‡B‚.ÉŠNºYƒ¢"²RævWDÖW76vR‚’“²F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB‡G'VR“²Ò“°Ğ¢ĞĞ¢Ò“°Ğ¢Ò’“°Ğ¢F–Æörç6WDöäF—6Ö—74Æ—7FVæW"†BÓâ6æ6VÂç6WB‡G'VR’“°Ğ¢F–Æörç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B6†÷u&ö×EvV–v‡DF–Æör‚’°Ğ¢–b‡&ö×D–çWBÓÒçVÆÂ’&WGW&ã°Ğ¢7G&–ær&rÒ&ö×D–çWBævWEFW‡B‚’çFõ7G&–ær‚“°Ğ¢–çB6öÖÖÒ&ræÆ7D–æFW„öb‚rÂr“°Ğ¢7G&–ærFrÒ&rç7V'7G&–ær†6öÖÖ²’çG&–Ò‚“°Ğ¢–b‡Fræ—4V×G’‚’’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÙHNØ«‚¸ŞÉy«ÊIË™º[ÂÊÉªÙZØ9Î«{º[ÂÉè^º
^ÙYÈKÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢Æ–æV$Æ–÷WB&öG’ÒV’æ6öÂ‚“°Ğ¢FW‡Ef–WrfÇVRÒV’çFW‡B‚.«ÊIË™ƒ¢ã"ÂBÂV’çFW‡B“°Ğ¢6VV´&"&"ÒæWr6VV´&"‡F†—2“°Ğ¢&"ç6WDÖ‚ƒsR“²òòã#Rââ"ã Ğ¢&"ç6WE&öw&W72ƒsR“°Ğ¢&"ç6WD6öçFVçDFW67&—F–öâ‚.ÙHNºÎÙHNØ«‚Ø9Î«{‚«ÊIË™‚"“°Ğ¢&"ç6WDöå6VV´&$6†ævTÆ—7FVæW"†æWr6VV´&"äöå6VV´&$6†ævTÆ—7FVæW"‚’°Ğ¢V&Æ–2fö–Böå&öw&W746†ævVB…6VV´&"6VV´&"Â–çB&öw&W72Â&ööÆVâg&öÕW6W"’°Ğ¢fÇVRç6WEFW‡B…7G&–æræf÷&ÖB„Æö6ÆRåU2Â.«ÊIË™ƒ¢Rã&b"Âã#Vb²&öw&W72òb’“°Ğ¢ĞĞ¢V&Æ–2fö–Böå7F'EG&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ĞĞ¢V&Æ–2fö–Böå7F÷G&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ĞĞ¢Ò“°Ğ¢&öG’æFEf–Wr‡fÇVR“°Ğ¢&öG’æFEf–Wr†&"“°Ğ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.Ø9Î«{‚«ÊIË™‚"Ğ¢ç6WDÖW76vR‡FrĞ¢ç6WEf–Wr†&öG’Ğ¢ç6WE÷6—F—fT'WGFöâ‚.ÊÉª’"Â†BÂv†–6‚’Óâ°Ğ¢fÆöBvV–v‡BÒã#Vb²&"ævWE&öw&W72‚’òc°Ğ¢7G&–ær&Vf—‚Ò6öÖÖãÒò&rç7V'7G&–ærƒÂ6öÖÖ²’²""¢"#°Ğ¢&ö×D–çWBç6WEFW‡B‡&Vf—‚²&ö×G2æÇ•vV–v‡B‡FrÂvV–v‡B’“°Ğ¢&ö×D–çWBç6WE6VÆV7F–öâ‡&ö×D–çWBæÆVæwF‚‚’“°Ğ¢ÒĞ¢ç6WDæVvF—fT'WGFöâ‚.ËzÈhÂ"ÂçVÆÂ’ç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B&W6WDF–Æör‚’°Ğ¢Æ–æV$Æ–÷WB&÷‚ÒV’æ6öÂ‚“°Ğ¢VF—EFW‡BæÖRÒV’æ–çWB‚.ÙHNºjÎÈX²ÉÛNºhB"Â.È8‚ÙHNºjÎÈX²"“°Ğ¢&÷‚æFEf–Wr†æÖR“°Ğ¢f÷"…7G&–ærâ¢&ö×G2ææÖW2‚’’°Ğ¢Æ–æV$Æ–÷WB&W6WE&÷rÒV’ç&÷r‚“°Ğ¢'WGFöâÆöBÒV’æ'WGFöâ‚.»h¹úÎÉŠN«‹¢"²â“°Ğ¢ÆöBç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ğ¢–b‡&ö×D–çWBÒçVÆÂ’&ö×D–çWBç6WEFW‡B‡&ö×G2ç&ö×B†â’“°Ğ¢–b†æVvF—fT–çWBÒçVÆÂ’æVvF—fT–çWBç6WEFW‡B‡&ö×G2ææVvF—fR†â’“°Ğ¢Ò“°Ğ¢'WGFöâFVÆWFRÒV’æ'WGFöâ‚.È*ŞÊ	Â"“°Ğ¢FVÆWFRç6WD6öçFVçDFW67&—F–öâ‚.ÙHNºÎÙHNØ«‚ÙHNºjÎÈX²È*ŞÊ	Ã¢"²â“°Ğ¢FVÆWFRç6WDöä6Æ–6´Æ—7FVæW"‡bÓâæWrÆW'DF–Æörä'V–ÆFW"‡F†—2Ğ¢ç6WEF—FÆR‚.ÙHNºjÎÈX²È*ŞÊ	Â"Ğ¢ç6WDÖW76vR†â²"ÙHNºjÎÈX¾ÉØBÈ*ŞÊ	ÎÙZ«˜ÎÉ©Cò"Ğ¢ç6WE÷6—F—fT'WGFöâ‚.È*ŞÊ	Â"Â†BÂr’Óâ°Ğ¢–b‡&ö×G2æFVÆWFR†â’’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºjÎÈX¾ÉØBÈ*ŞÊ	ÎÙhÈ«^¸¸¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ğ¢&W6WDF–Æör‚“°Ğ¢ĞĞ¢ÒĞ¢ç6WDæVvF—fT'WGFöâ‚.ËzÈhÂ"ÂçVÆÂ’ç6†÷r‚’“°Ğ¢&W6WE&÷ræFEf–Wr†ÆöBÂV’æÇƒÂV’æGƒCB’Â’“°Ğ¢&W6WE&÷ræFEf–Wr†FVÆWFRÂV’æÇ‡V’æGƒs’ÂV’æGƒCB’’“°Ğ¢&÷‚æFEf–Wr‡&W6WE&÷r“°Ğ¢ĞĞ¢Æ—7CÅ7G&–æsâ&V6VçBÒ&ö×G2æ†—7F÷'’‚“°Ğ¢–b‚&V6VçBæ—4V×G’‚’’°Ğ¢&÷‚æFEf–Wr‡V’çFW‡B‚.ËYÎ«{ÂÈ*ÎÉª’ÙHNºÎÙHNØ«‚"Â2ÂV’æ×WFVB’“°Ğ¢f÷"†–çB’Ò²’ÂÖF‚æÖ–âƒÂ&V6VçBç6—¦R‚’“²’²²’°Ğ¢f–æÂ7G&–ærfÇVRÒ&V6VçBævWB†’“°Ğ¢'WGFöâÆöE&V6VçBÒV’æ'WGFöâ‚†’²’²"â"²fÇVR“°Ğ¢ÆöE&V6VçBç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ğ¢–b‡&ö×D–çWBÒçVÆÂ’&ö×D–çWBç6WEFW‡B‡fÇVR“°Ğ¢–b‡&ö×D–çWBÒçVÆÂ’&ö×D–çWBç6WE6VÆV7F–öâ‡&ö×D–çWBæÆVæwF‚‚’“°Ğ¢Ò“°Ğ¢&÷‚æFEf–Wr†ÆöE&V6VçB“°Ğ¢ĞĞ¢ĞĞ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ÙHNºÎÙHNØ«‚ÙHNºjÎÈX²"’ç6WEf–Wr†&÷‚Ğ¢ç6WE÷6—F—fT'WGFöâ‚.ÙˆNÉêÂÈJNÊ	RÊÉêR"Â†BÂr’Óâ&ö×G2ç6fR†æÖRævWEFW‡B‚’çFõ7G&–ær‚’ÀĞ¢&ö×D–çWBÒçVÆÂò&ö×D–çWBævWEFW‡B‚’çFõ7G&–ær‚’¢""ÀĞ¢æVvF—fT–çWBÒçVÆÂòæVvF—fT–çWBævWEFW‡B‚’çFõ7G&–ær‚’¢""’Ğ¢ç6WDæVvF—fT'WGFöâ‚.¸º¾«‹"ÂçVÆÂ’ç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B6†&7FW$F–Æör‚’°Ğ¢6WCÅ7G&–æsâæÖW2Ò6†&7FW'2ææÖW2‚“°Ğ¢–b†æÖW2æ—4V×G’‚’’²Fö7BæÖ¶UFW‡B‡F†—2Â.ÈªNØ©Î¹INÉŠNÉyÈIÂË©ºjŞØKº[Âº‹ÎÊÊÉê^ÙYÈKÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²&WGW&ã²ĞĞ¢7G&–æuµÒÒæÖW2çFô'&’†æWr7G&–æu³Ò“°Ğ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.Ë©ºjŞØKÈJØ9Ò"’ç6WD—FV×2†Â†BÂr’Óâ°Ğ¢6†&7FW%7GVF–òä6†&7FW%&öf–ÆR2Ò6†&7FW'2ævWB†·uÒ“°Ğ¢–b†2ÒçVÆÂ’°Ğ¢–b‚7F—fT6†&7FW$Æ÷&–Bæ—4V×G’‚’bb7F—fT6†&7FW$Æ÷&–BæWVÇ2†2æÆ–æ¶VDÆ÷&–B’’°Ğ¢Æ÷&2çWFFU7FFR†7F—fT6†&7FW$Æ÷&–BÂfÇ6RÂã†bÂfÇ6R“°Ğ¢ĞĞ¢7F—fT6†&7FW$Æ÷&–BÒ2æÆ–æ¶VDÆ÷&–BÓÒçVÆÂò""¢2æÆ–æ¶VDÆ÷&–C°Ğ¢—FFW$Væ&ÆVBÒfÇ6S°Ğ¢6VÆV7FVE&VfW&Væ6U&öÆRÒ&VfW&Væ6T–ÖvU7F÷&Rå&öÆRä4„$5DU#°Ğ¢—FFW%&VfW&Væ6Tf–ÆRÒçVÆÃ°Ğ¢—FFW%&VfW&Væ6Tf–ÆW2æ6ÆV"‚“°Ğ¢&Vg2æVF—B‚’çWD&ööÆVâ‚&—öFFW%öVæ&ÆVB"ÂfÇ6R’ç&VÖ÷fR‚&—öFFW%÷&VfW&Væ6R"’æÇ’‚“°Ğ¢–b‡&ö×D–çWBÒçVÆÂ’°Ğ¢&ö×D–çWBæVæB‚‡&ö×D–çWBæÆVæwF‚‚’ÓÒò""¢"Â"’²2ç&ö×B‚’“°Ğ¢ĞĞ¢–b†2æf—†VE6VVBãÒbb6VVD–çWBÒçVÆÂ’°Ğ¢6VVD–çWBç6WEFW‡B…7G&–ærçfÇVTöb†2æf—†VE6VVB’“°Ğ¢ĞĞ¢–b‚2ç&Vd–ÖvUF‚æ—4V×G’‚’’°Ğ¢f–ÆR&VfW&Væ6RÒæWrf–ÆR†2ç&Vd–ÖvUF‚“°Ğ¢–b‡&VfW&Væ6Ræ—4f–ÆR‚’’°Ğ¢—FFW%&VfW&Væ6Tf–ÆRÒ&VfW&Væ6S°Ğ¢—FFW%&VfW&Væ6Tf–ÆW2æFB‡&VfW&Væ6R“°Ğ¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæWrfÆöEµ×¶6Æ×&VfW&Væ6U7G&VæwF‚†2æÆ÷&vV–v‡Bâbò2æÆ÷&vV–v‡B¢—FFW%7G&VæwF‚—Ó°Ğ¢—FFW$Væ&ÆVBÒG'VS°Ğ¢&Vg2æVF—B‚’çWD&ööÆVâ‚&—öFFW%öVæ&ÆVB"ÂG'VRĞ¢çWE7G&–ær‚&—öFFW%÷&VfW&Væ6R"Â&VfW&Væ6RævWD'6öÇWFUF‚‚’Ğ¢çWE7G&–ær‚&—öFFW%÷&VfW&Væ6W2"Â&VfW&Væ6RævWD'6öÇWFUF‚‚’’æÇ’‚“°Ğ¢W'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ğ¢ÒVÇ6R°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.Ë©ºjŞØKËÊÉÛNºûÊxØÈÎÉÛÎÉØBËîÉØBÈ‰‚ÉxnÈ«^¸¸¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ğ¢ĞĞ¢ĞĞ¢–b‚2æÆ–æ¶VDÆ÷&–Bæ—4V×G’‚’’°Ğ¢Æ÷&2çWFFU7FFR†2æÆ–æ¶VDÆ÷&–BÂG'VRÂ2æÆ÷&vV–v‡BÂfÇ6R“°Ğ¢ĞĞ¢ĞĞ¢Ò’ç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B÷Vå–6¶W"†–çB&W6öFR’°Ğ¢–çFVçB’ÒæWr–çFVçB„–çFVçBä5D”ôåôõTåôDô5TÔTåB“°Ğ¢’ç6WEG—R‚"¢ò¢"“°Ğ¢’æFD6FVv÷'’„–çFVçBä4DTtõ%•ôõTä$ÄR“°Ğ¢7F'D7F—f—G”f÷%&W7VÇB†’Â&W6öFR“°Ğ¢ĞĞ Ğ¢&—fFRfö–B&Vv–äÖöFVÄW‡÷'B„ÖöFVÄÖævW"äÖöFVÂÖöFVÂ’°Ğ¢–b†ÖöFVÂÓÒçVÆÂÇÂÖöFVÂæ—4–ç7FÆÆVB‚’’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÈJNË™¹	Âºª¸ÛºxÂ¸+N»;N¸+ÂÈ‰‚ÉèÈ«^¸¸¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢VæF–ætW‡÷'DÖöFVÂÒÖöFVÃ°Ğ¢–çFVçB÷WBÒæWr–çFVçB„–çFVçBä5D”ôåô5$TDUôDô5TÔTåB“°Ğ¢÷WBç6WEG—R‚&Æ–6F–öâöö7FWB×7G&VÒ"“°Ğ¢÷WBçWDW‡G&„–çFVçBäU…E$õD•DÄRÂÖöFVÂæf–ÆRævWDæÖR‚’“°Ğ¢÷WBæFD6FVv÷'’„–çFVçBä4DTtõ%•ôõTä$ÄR“°Ğ¢7F'D7F—f—G”f÷%&W7VÇB†÷WBÂ$UôU…õ%EôÔôDTÂ“°Ğ¢ĞĞ Ğ¢&—fFRVF—EFW‡BçVÖW&–4–çWB…7G&–ær†–çBÂ7G&–ærfÇVR’°Ğ¢VF—EFW‡B‚ÒV’æ–çWB††–çBÂfÇVR“°Ğ¢‚ç6WD–çWEG—R„–çWEG—RåE•Uô4Ä55ôåTÔ$U"Â–çWEG—RåE•UôåTÔ$U%ôdÄuõ4”täTBÂ–çWEG—RåE•UôåTÔ$U%ôdÄuôDT4”ÔÂ“°Ğ¢&WGW&âƒ°Ğ¢ĞĞ Ğ¢&—fFRfö–BvF6‚„VF—EFW‡Bf–WrÂ7G&–ær¶W’’°Ğ¢f–WræFEFW‡D6†ævVDÆ—7FVæW"†æWrFW‡EvF6†W"‚’°Ğ¢V&Æ–2fö–B&Vf÷&UFW‡D6†ævVB„6†%6WVVæ6R2Â–çB7BÂ–çB2Â–çB’·ĞĞ¢V&Æ–2fö–BöåFW‡D6†ævVB„6†%6WVVæ6R2Â–çB7BÂ–çB"Â–çB2’²&Vg2æVF—B‚’çWE7G&–ær†¶W’Â2çFõ7G&–ær‚’’æÇ’‚“²ĞĞ¢V&Æ–2fö–BgFW%FW‡D6†ævVB„VF—F&ÆRR’·ĞĞ¢Ò“°Ğ¢ĞĞ Ğ¢&—fFR–çB–çFVvW"„VF—EFW‡BRÂ–çBfÆÆ&6²’°Ğ¢–b†RÓÒçVÆÂ’&WGW&âfÆÆ&6³°Ğ¢G'’²&WGW&â–çFVvW"ç'6T–çB†RævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’“²Ò6F6‚„W†6WF–öâ‚’²&WGW&âfÆÆ&6³²ĞĞ¢ĞĞ Ğ¢&—fFRÆöærÆöæufÂ„VF—EFW‡BRÂÆöærfÆÆ&6²’°Ğ¢–b†RÓÒçVÆÂ’&WGW&âfÆÆ&6³°Ğ¢G'’²&WGW&âÆöærç'6TÆöær†RævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’“²Ò6F6‚„W†6WF–öâ‚’²&WGW&âfÆÆ&6³²ĞĞ¢ĞĞ Ğ¢&—fFRfÆöBfÆöEfÂ„VF—EFW‡BRÂfÆöBfÆÆ&6²’°Ğ¢–b†RÓÒçVÆÂ’&WGW&âfÆÆ&6³°Ğ¢G'’²&WGW&âfÆöBç'6TfÆöB†RævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’“²Ò6F6‚„W†6WF–öâ‚’²&WGW&âfÆÆ&6³²ĞĞ¢ĞĞ Ğ¢&—fFR7FF–2fÆöB6Æ×&VfW&Væ6U7G&VæwF‚†fÆöBfÇVR’°Ğ¢–b‚fÆöBæ—4f–æ—FR‡fÇVR’’&WGW&âã†c°Ğ¢&WGW&âÖF‚æÖ‚ƒbÂÖF‚æÖ–âƒ&bÂfÇVR’“°Ğ¢ĞĞ Ğ¢&—fFRfö–BVç7W&T—FFW%&VfW&Væ6U7G&VæwF‡2‚’°Ğ¢–çB6÷VçBÒ—FFW%&VfW&Væ6Tf–ÆW2ç6—¦R‚“°Ğ¢–b†6÷VçBÓÒ’°Ğ¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæWrfÆöE³Ó°Ğ¢&WGW&ã°Ğ¢ĞĞ¢–b†—FFW%&VfW&Væ6U7G&VæwF‡2æÆVæwF‚ÓÒ6÷VçB’&WGW&ã°Ğ¢fÆöEµÒæW‡BÒæWrfÆöE¶6÷VçEÓ°Ğ¢¦fçWF–Âä'&—2æf–ÆÂ†æW‡BÂ—FFW%7G&VæwF‚“°Ğ¢7—7FVÒæ'&–6÷’†—FFW%&VfW&Væ6U7G&VæwF‡2ÂÂæW‡BÂÀĞ¢ÖF‚æÖ–â†—FFW%&VfW&Væ6U7G&VæwF‡2æÆVæwF‚ÂæW‡BæÆVæwF‚’“°Ğ¢f÷"†–çB’Ò²’ÂæW‡BæÆVæwFƒ²’²²’æW‡E¶•ÒÒ6Æ×&VfW&Væ6U7G&VæwF‚†æW‡E¶•Ò“°Ğ¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæW‡C°Ğ¢ĞĞ Ğ¢&—fFR7G&–æuµÒ&VfW&Væ6U&öÆW4f÷$f–ÆW2„f–ÆUµÒf–ÆW2’°Ğ¢–b†f–ÆW2ÓÒçVÆÂÇÂf–ÆW2æÆVæwF‚ÓÒ’&WGW&âæWr7G&–æu³Ó°Ğ¢7G&–æuµÒ&öÆW2ÒæWr7G&–æu¶f–ÆW2æÆVæwF…Ó°Ğ¢¦fçWF–ÂäÆ—7CÅ&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6Sâ7F÷&VBÒ&VfW&Væ6U7F÷&RÓÒçVÆÀĞ¢ò¦fçWF–Âä6öÆÆV7F–öç2æV×G”Æ—7B‚’¢&VfW&Væ6U7F÷&RæÆ—7B†çVÆÂ“°Ğ¢f÷"†–çB’Ò²’Âf–ÆW2æÆVæwFƒ²’²²’°Ğ¢7G&–ær&öÆRÒ6VÆV7FVE&VfW&Væ6U&öÆRÓÒçVÆÂò$4„$5DU""¢6VÆV7FVE&VfW&Væ6U&öÆRææÖR‚“°Ğ¢–b†f–ÆW5¶•ÒÒçVÆÂ’°Ğ¢f÷"…&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6R&Vb¢7F÷&VB’°Ğ¢–b‡&Vbæf–ÆRÒçVÆÂbbf–ÆW5¶•ÒævWD'6öÇWFUF‚‚’æWVÇ2‡&Vbæf–ÆRævWD'6öÇWFUF‚‚’’’°Ğ¢&öÆRÒ&Vbç&öÆRÓÒçVÆÂò&öÆR¢&Vbç&öÆRææÖR‚“°Ğ¢'&V³°Ğ¢ĞĞ¢ĞĞ¢ĞĞ¢&öÆW5¶•ÒÒ&öÆS°Ğ¢ĞĞ¢&WGW&â&öÆW3°Ğ¢ĞĞ Ğ¢&—fFRfö–BW'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚’°Ğ¢7G&–æt'V–ÆFW"fÇVRÒæWr7G&–æt'V–ÆFW"‚“°Ğ¢f÷"†fÆöB7G&VæwF‚¢—FFW%&VfW&Væ6U7G&VæwF‡2’°Ğ¢–b‡fÇVRæÆVæwF‚‚’â’fÇVRæVæB‚wÂr“°Ğ¢fÇVRæVæB…7G&–æræf÷&ÖB„Æö6ÆRåU2Â"RãFb"Â6Æ×&VfW&Væ6U7G&VæwF‚‡7G&VæwF‚’’“°Ğ¢ĞĞ¢&Vg2æVF—B‚’çWE7G&–ær‚&—öFFW%÷&VfW&Væ6U÷7G&VæwF‡2"ÂfÇVRçFõ7G&–ær‚’’æÇ’‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B6†÷t—FFW%&VfW&Væ6U7G&VæwF„F–Æör‚’°Ğ¢Vç7W&T—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ğ¢–b†—FFW%&VfW&Væ6Tf–ÆW2æ—4V×G’‚’’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.º‹ÎÊ•ÔFFW"ËÊÉÛNºûÊxº[ÂÈJØ9ŞÙYÈKÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢f–æÂfÆöEµÒv÷&¶–ærÒ—FFW%&VfW&Væ6U7G&VæwF‡2æ6ÆöæR‚“°Ğ¢Æ–æV$Æ–÷WBæVÂÒæWrÆ–æV$Æ–÷WB‡F†—2“°Ğ¢æVÂç6WD÷&–VçFF–öâ„Æ–æV$Æ–÷WBådU%D”4Â“°Ğ¢æVÂç6WEFF–ær‡V’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒB’“°Ğ¢f÷"†–çB’Ò²’Âv÷&¶–æræÆVæwFƒ²’²²’°Ğ¢FW‡Ef–WrÆ&VÂÒV’çFW‡B‚.ËÊ"²†’²’²"+r Ğ¢²7G&–æræf÷&ÖB„Æö6ÆRåU2Â"Rã&b"Âv÷&¶–æu¶•Ò’Â"ÂV’æ×WFVB“°Ğ¢6VV´&"&"ÒæWr6VV´&"‡F†—2“°Ğ¢&"ç6WDÖ‚ƒ#“°Ğ¢&"ç6WE&öw&W72„ÖF‚ç&÷VæB†6Æ×&VfW&Væ6U7G&VæwF‚‡v÷&¶–æu¶•Ò’¢b’“°Ğ¢&"ç6WD6öçFVçDFW67&—F–öâ‚$•ÔFFW"ËÊ"²†’²’²"«	^¸øB"“°Ğ¢f–æÂ–çB–æFW‚Ò“°Ğ¢&"ç6WDöå6VV´&$6†ævTÆ—7FVæW"†æWr6VV´&"äöå6VV´&$6†ævTÆ—7FVæW"‚’°Ğ¢V&Æ–2fö–Böå&öw&W746†ævVB…6VV´&"6VV´&"Â–çB&öw&W72Â&ööÆVâg&öÕW6W"’°Ğ¢v÷&¶–æu¶–æFW…ÒÒ&öw&W72òc°Ğ¢Æ&VÂç6WEFW‡B‚.ËÊ"²†–æFW‚²’²"+r Ğ¢²7G&–æræf÷&ÖB„Æö6ÆRåU2Â"Rã&b"Âv÷&¶–æu¶–æFW…Ò’“°Ğ¢ĞĞ¢V&Æ–2fö–Böå7F'EG&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ĞĞ¢V&Æ–2fö–Böå7F÷G&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ĞĞ¢Ò“°Ğ¢æVÂæFEf–Wr†Æ&VÂ“°Ğ¢æVÂæFEf–Wr†&"ÂV’æÇ‚ÓÂV’æGƒCB’’“°Ğ¢ĞĞ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ËÊÉÛNºûÊx»8B«	^¸øB"Ğ¢ç6WDÖW76vR‚.«ËÊÉÛNºûÊx¸©BDtÂ«{¹éÙHNÉy¸ø^ºkŞÊÉÛ‚7G&VæwFºÂÊN¸ºÎ¹
¸¸¸ºBâ"Ğ¢ç6WEf–Wr‡æVÂĞ¢ç6WDæVvF—fT'WGFöâ‚.ËzÈhÂ"ÂçVÆÂĞ¢ç6WE÷6—F—fT'WGFöâ‚.ÊÉêR"Â†F–ÆörÂv†–6‚’Óâ°Ğ¢—FFW%&VfW&Væ6U7G&VæwF‡2Òv÷&¶–æræ6ÆöæR‚“°Ğ¢W'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ğ¢Ò’ç6†÷r‚“°Ğ¢ĞĞ Ğ¢&—fFRfö–B6†÷t—FFW%&VfW&Væ6U&öÆTF–Æör‚’°Ğ¢–b†—FFW%&VfW&Væ6Tf–ÆW2æ—4V×G’‚’’°Ğ¢Fö7BæÖ¶UFW‡B‡F†—2Â.º‹ÎÊ•ÔFFW"ËÊÉÛNºûÊxº[ÂÈJØ9ŞÙYÈKÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ğ¢&WGW&ã°Ğ¢ĞĞ¢f–æÂ&VfW&Væ6T–ÖvU7F÷&Rå&öÆUµÒ&öÆW2Ò&VfW&Væ6T–ÖvU7F÷&Rå&öÆRçfÇVW2‚“°Ğ¢7G&–æuµÒ6fVE&öÆW2Ò&VfW&Væ6U&öÆW4f÷$f–ÆW2†—FFW%&VfW&Væ6Tf–ÆW2çFô'&’†æWrf–ÆU³Ò’“°Ğ¢f–æÂ&VfW&Væ6T–ÖvU7F÷&Rå&öÆUµÒv÷&¶–ærÒæWr&VfW&Væ6T–ÖvU7F÷&Rå&öÆU·6fVE&öÆW2æÆVæwF…Ó°Ğ¢f÷"†–çB’Ò²’Â6fVE&öÆW2æÆVæwFƒ²’²²’°Ğ¢G'’²v÷&¶–æu¶•ÒÒ&VfW&Væ6T–ÖvU7F÷&Rå&öÆRçfÇVTöb‡6fVE&öÆW5¶•Ò“²ĞĞ¢6F6‚„W†6WF–öâ–væ÷&VB’²v÷&¶–æu¶•ÒÒ&VfW&Væ6T–ÖvU7F÷&Rå&öÆRä4„$5DU#²ĞĞ¢ĞĞ¢Æ–æV$Æ–÷WBæVÂÒæWrÆ–æV$Æ–÷WB‡F†—2“°Ğ¢æVÂç6WD÷&–VçFF–öâ„Æ–æV$Æ–÷WBådU%D”4Â“°Ğ¢æVÂç6WEFF–ær‡V’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒB’“°Ğ¢f÷"†–çB’Ò²’Âv÷&¶–æræÆVæwFƒ²’²²’°Ğ¢f–æÂ–çB–æFW‚Ò“°Ğ¢Æ–æV$Æ–÷WB&÷rÒV’ç&÷r‚“°Ğ¢&÷ræFEf–Wr‡V’çFW‡B‚.ËÊ"²†’²’Â"ÂV’æ×WFVB’ÂV’æÇƒÂV’æGƒCB’Â’“°Ğ¢'WGFöâ&öÆRÒV’æ'WGFöâ‡&VfW&Væ6U&öÆTÆ&VÂ‡v÷&¶–æu¶•Ò’“°Ğ¢&öÆRç6WD6öçFVçDFW67&—F–öâ‚.ËÊ"²†’²’²"ÉzŞÙZ"“°Ğ¢&öÆRç6WDöä6Æ–6´Æ—7FVæW"‡bÓâæWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ËÊ"²†–æFW‚²’²"ÉzŞÙZ"Ğ¢ç6WD—FV×2†æWr7G&–æuµ×².Ë©ºjŞØK"Â.ÈªNØ8ÉÛÂ"Â.ÉÙÈ8"Â.«ZÎ¸øB"Â.È8«	'ÒÂ†F–ÆörÂv†–6‚’Óâ°Ğ¢v÷&¶–æu¶–æFW…ÒÒ&öÆW5·v†–6…Ó°Ğ¢&öÆRç6WEFW‡B‡&VfW&Væ6U&öÆTÆ&VÂ‡v÷&¶–æu¶–æFW…Ò’“°Ğ¢Ò’ç6†÷r‚’“°Ğ¢&÷ræFEf–Wr‡&öÆRÂV’æÇ‡V’æGƒ#’ÂV’æGƒCB’’“°Ğ¢æVÂæFEf–Wr‡&÷r“°Ğ¢ĞĞ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ËÊÉÛNºûÊx»8BÉzŞÙZ"Ğ¢ç6WDÖW76vR‚.ÉzŞÙZÉØØÈÎÉÛÎ«;ÂÈ9ŞÈKº™NØ8¸ÛÉÛNØKÉyÊÉê^¹
¸¸¸ºBâÙˆNÉêÂÉyNÊxNÉØÉzŞÙZ»8B¸ø^ºkÒÊ«BÊÉªÉØBÊxÉ¹ÙYÊxÉX®È«^¸¸¸ºBâ"Ğ¢ç6WEf–Wr‡æVÂĞ¢ç6WDæVvF—fT'WGFöâ‚.ËzÈhÂ"ÂçVÆÂĞ¢ç6WE÷6—F—fT'WGFöâ‚.ÊÉêR"Â†F–ÆörÂv†–6‚’Óâ°Ğ¢¦fçWF–ÂäÆ—7CÅ&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6Sâ7F÷&VBÒ&VfW&Væ6U7F÷&RæÆ—7B†çVÆÂ“°Ğ¢f÷"†–çB’Ò²’Âv÷&¶–æræÆVæwFƒ²’²²’°Ğ¢f÷"…&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6R&Vb¢7F÷&VB’°Ğ¢–b‡&Vbæf–ÆRÒçVÆÂbb—FFW%&VfW&Væ6Tf–ÆW2ævWB†’’ævWD'6öÇWFUF‚‚’æWVÇ2‡&Vbæf–ÆRævWD'6öÇWFUF‚‚’’’°Ğ¢&VfW&Væ6U7F÷&Rç6WE&öÆR‡&Vbæ–BÂv÷&¶–æu¶•Ò“°Ğ¢'&V³°Ğ¢ĞĞ¢ĞĞ¢ĞĞ¢6†÷tvVæW&FR‚“°Ğ¢Ò’ç6†÷r‚“°Ğ¢ĞĞ Ğ¢÷fW'&–FPĞ¢&÷FV7FVBfö–Böä7F—f—G•&W7VÇB†–çB&WÂ–çB&W7VÇD6öFRÂ–çFVçBFF’°Ğ¢7WW"æöä7F—f—G•&W7VÇB‡&WÂ&W7VÇD6öFRÂFF“°Ğ¢–b‡&W7VÇD6öFRÒ$U5TÅEôô²ÇÂFFÓÒçVÆÂ’&WGW&ã°Ğ¢W&’W&’ÒFFævWDFF‚“°Ğ¢–b‡&WÓÒ$UôU…õ%EôÔôDTÂ’°Ğ¢f–æÂÖöFVÄÖævW"äÖöFVÂÖöFVÂÒVæF–ætW‡÷'DÖöFVÃ°Ğ¢VæF–ætW‡÷'DÖöFVÂÒçVÆÃ°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢Æöær'—FW2ÒÖöFVÇ2æW‡÷'Df–ÆR†ÖöFVÂÂW&’“°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÀĞ¢.ºª¸Û‚¸+N»;N¸+N«‹É˜Nº8Ã¢"²†'—FW2òƒ#B¢#B’’²"Ô""ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ºª¸Û‚¸+N»;N¸+N«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uô”Õõ%EôÔôDTÂÇÂ&WÓÒ$Uô”Õõ%EõdPĞ¢ÇÂ&WÓÒ$Uô”Õõ%EõU44ÄU"ÇÂ&WÓÒ$Uô”Õõ%Eõ$U$ô4U54õ"’°Ğ¢ÖöFVÄÖævW"ä76WEG—RG—RÒ‡&WÓÒ$Uô”Õõ%EõdR’òÖöFVÄÖævW"ä76WEG—RådPĞ¢¢‡&WÓÒ$Uô”Õõ%EõU44ÄU"òÖöFVÄÖævW"ä76WEG—RåU44ÄU Ğ¢¢‡&WÓÒ$Uô”Õõ%Eõ$U$ô4U54õ"òÖöFVÄÖævW"ä76WEG—Rå$U$ô4U54õ Ğ¢¢ÖöFVÄÖævW"ä76WEG—Rä4„T4µô”åB’“°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢f–ÆRbÒÖöFVÇ2æ–×÷'Df–ÆR‡W&’Â&7W7FöÕò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’ÂG—RÀĞ¢G—RÓÒÖöFVÄÖævW"ä76WEG—Rå$U$ô4U54õ"òFö7VÖVçDF—7Æ”æÖR‡W&’’¢çVÆÂ“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ°Ğ¢–b‡G—RÓÒÖöFVÄÖævW"ä76WEG—Rä4„T4µô”åB’°Ğ¢6VÆV7FVDÖöFVÂÒbævWDæÖR‚’ç&WÆ6R‚"æÖöFVÂ"Â""“°Ğ¢&Vg2æVF—B‚’çWE7G&–ær‚&ÖöFVÂ"Â6VÆV7FVDÖöFVÂ’æÇ’‚“°Ğ¢ĞĞ¢6†÷tÖöFVÅ7F÷&R‚“°Ğ¢Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.«ÊÉŠN«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uô”Õõ%EôÄõ$’°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢Æ÷&2æ–×÷'DÆ÷&‡W&’Â&Æ÷&ò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’Â.«ÊÉŠ‚Æõ$"Â%7G–ÆR"Â%4BãR"Â""“°Ğ¢'VäöåV•F‡&VB‡F†—3£§6†÷tÖöFVÅ7F÷&R“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â$Æõ$«ÊÉŠN«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uô”Õõ%Eõ$ô¤T5Eô$4„•dR’°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢f–ÆR7FvVBÒæWrf–ÆR†vWD66†TF—"‚’Â'&ö¦V7Eö–×÷'Eò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²"ç¦—"“°Ğ¢f–ÆR'BÒæWrf–ÆR‡7FvVBævWEF‚‚’²"ç'B"“°Ğ¢G'’°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’“°Ğ¢¦fæ–òä÷WGWE7G&VÒ÷WBÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ‡'B’’’°Ğ¢–b†–âÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚%¤•ØÈÎÉÛÎÉØBÉ{BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢'—FUµÒ'VffW"ÒæWr'—FU³cB¢#EÓ²–çB&VC°Ğ¢v†–ÆR‚‡&VBÒ–âç&VB†'VffW"’’ÒÓ’÷WBçw&—FR†'VffW"ÂÂ&VB“°Ğ¢ĞĞ¢¦fææ–òæf–ÆRäf–ÆW2æÖ÷fR‡'BçFõF‚‚’Â7FvVBçFõF‚‚’Â¦fææ–òæf–ÆRå7FæF&D6÷”÷F–öâå$UÄ4UôU„•5D”är“°Ğ¢G'’°Ğ¢f–ÆR–×÷'FVBÒ&ö¦V7G2æ–×÷'E&ö¦V7D&6†—fR‡7FvVB“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÊ	ŞØ«‚»;^É¹É˜Nº8Ã¢"²–×÷'FVBævWDæÖR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“²6†÷u&ö¦V7DVF—F÷"‚“²Ò“°Ğ¢Òf–æÆÇ’°Ğ¢7FvVBæFVÆWFR‚“°Ğ¢'BæFVÆWFR‚“°Ğ¢ĞĞ¢Ò6F6‚„W†6WF–öâR’°Ğ¢7FvVBæFVÆWFR‚“°Ğ¢'BæFVÆWFR‚“°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÊ	ŞØ«‚»;^É¹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µôÕTÅD•ô4ôåE$ôÄäUEõ$TdU$Tä4R’°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢¦fçWF–Âä'&”Æ—7CÅW&“âW&—2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ğ¢–b†FFævWD6Æ—FF‚’ÒçVÆÂ’°Ğ¢f÷"†–çB’Ò²’ÂFFævWD6Æ—FF‚’ævWD—FVÔ6÷VçB‚’bb’Âƒ²’²²’°Ğ¢W&—2æFB†FFævWD6Æ—FF‚’ævWD—FVÔB†’’ævWEW&’‚’“°Ğ¢ĞĞ¢ÒVÇ6R–b‡W&’ÒçVÆÂ’W&—2æFB‡W&’“°Ğ¢–b‡W&—2ç6—¦R‚’Â"’F‡&÷ræWr”ôW†6WF–öâ‚.¸ºNÊI6öçG&öÄæWNÉØÉÛNºûÊx.ÉêRÉÛNÈ8ÉÛBÙXNÉ©NÙZ¸¸¸ºB"“°Ğ¢f–ÆRF—"ÒæWrf–ÆR†vWDf–ÆW4F—"‚’Â'&VfW&Væ6W2"“°Ğ¢–b‚F—"æW†—7G2‚’bbF—"æÖ¶F—'2‚’’F‡&÷ræWr”ôW†6WF–öâ‚.ËÊØûN¸ÙNº[ÂºxÎ¹:BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢¦fçWF–Âä'&”Æ—7CÄf–ÆSâ–×÷'FVBÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ğ¢f÷"†–çB’Ò²’ÂW&—2ç6—¦R‚“²’²²’°Ğ¢f–ÆR÷WBÒæWrf–ÆR†F—"Â&6öçG&öÆæWEö×VÇF•ò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²%ò"²’²"çær"“°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&—2ævWB†’’“°Ğ¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ†÷WB’’’°Ğ¢–b†–âÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûÊxÈªNØ«ºkÎÉØBÉ{BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢'—FUµÒ'VbÒæWr'—FU³cB¢#EÓ²–çBã°Ğ¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ÒÓ’÷2çw&—FR†'VbÂÂâ“°Ğ¢ĞĞ¢&—FÖ6†V6²Ò&—FÖf7F÷'’æFV6öFTf–ÆR†÷WBævWD'6öÇWFUF‚‚’“°Ğ¢–b†6†V6²ÓÒçVÆÂ’²÷WBæFVÆWFR‚“²F‡&÷ræWr”ôW†6WF–öâ‚.ÉÛNºûÊxØÈÎÉÛÎÉØBÉÛŞÉØBÈ‰‚ÉxnÈ«^¸¸¸ºB"“²ĞĞ¢6†V6²ç&V7–6ÆR‚“°Ğ¢–×÷'FVBæFB†÷WB“°Ğ¢ĞĞ¢vVæW&F–öä×VÇF”6öçG&öÅ&VfW&Væ6W2æ6ÆV"‚“°Ğ¢vVæW&F–öä×VÇF”6öçG&öÅ&VfW&Væ6W2æFDÆÂ†–×÷'FVB“°Ğ¢vVæW&F–öä×VÇF”6öçG&öÅG—W2æ6ÆV"‚“°Ğ¢vVæW&F–öä6öçG&öÄæWDVæ&ÆVBÒfÇ6S°Ğ¢W'6—7D×VÇF”6öçG&öÅ&VfW&Væ6W2‚“°Ğ¢&Vg2æVF—B‚’çWD&ööÆVâ‚&vVæW&F–öåö6öçG&öÆæWEöVæ&ÆVB"ÂfÇ6R’æÇ’‚“°Ğ¢'VäöåV•F‡&VB‡F†—3£¦6öæf–wW&T×VÇF”6öçG&öÅG—W2“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.¸ºNÊI6öçG&öÄæWBÉÛNºûÊxÊÉêRÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µô4ôåE$ôÄäUEõ$TdU$Tä4R’°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢f–ÆRF—"ÒæWrf–ÆR†vWDf–ÆW4F—"‚’Â'&VfW&Væ6W2"“°Ğ¢F—"æÖ¶F—'2‚“°Ğ¢f–ÆR÷WBÒæWrf–ÆR†F—"Â&6öçG&öÆæWEövVæW&F–öå÷&VfW&Væ6Rçær"“°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’“°Ğ¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òäf–ÆT÷WGWE7G&VÒ†÷WB’’°Ğ¢–b†–âÓÒçVÆÂ’F‡&÷ræWr¦fæ–òä”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûÊxÈªNØ«ºkÎÉØBÉ{BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢'—FUµÒ'VbÒæWr'—FU³ƒ“%Ó²–çBã°Ğ¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ãÒ’÷2çw&—FR†'VbÂÂâ“°Ğ¢ĞĞ¢vVæW&F–öä6öçG&öÄæWE&VfW&Væ6Tf–ÆRÒ÷WC°Ğ¢vVæW&F–öä×VÇF”6öçG&öÅ&VfW&Væ6W2æ6ÆV"‚“°Ğ¢vVæW&F–öä×VÇF”6öçG&öÅG—W2æ6ÆV"‚“°Ğ¢&Vg2æVF—B‚’çWE7G&–ær‚&vVæW&F–öåö6öçG&öÆæWE÷&VfW&Væ6R"Â÷WBævWD'6öÇWFUF‚‚’’æÇ’‚“°Ğ¢&Vg2æVF—B‚’ç&VÖ÷fR‚&vVæW&F–öåö6öçG&öÆæWEö×VÇF•÷&VfW&Væ6W2"Ğ¢ç&VÖ÷fR‚&vVæW&F–öåö6öçG&öÆæWEö×VÇF•÷G—W2"’æÇ’‚“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â$6öçG&öÄæWBÊ	ÎÉkBÉÛNºûÊx«ÊÉê^¹	ÉxÈ«^¸¸¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷tvVæW&FR‚“²Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â$6öçG&öÄæWBÉÛNºûÊxÊÉêRÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µô•ôDDU%õ$TdU$Tä4R’°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢¦fçWF–Âä'&”Æ—7CÅW&“âW&—2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ğ¢–b†FFævWD6Æ—FF‚’ÒçVÆÂ’°Ğ¢f÷"†–çB’Ò²’ÂFFævWD6Æ—FF‚’ævWD—FVÔ6÷VçB‚’bb’Âc²’²²’°Ğ¢W&—2æFB†FFævWD6Æ—FF‚’ævWD—FVÔB†’’ævWEW&’‚’“°Ğ¢ĞĞ¢ÒVÇ6R–b‡W&’ÒçVÆÂ’W&—2æFB‡W&’“°Ğ¢–b‡W&—2æ—4V×G’‚’’F‡&÷ræWr–ÆÆVvÄ&wVÖVçDW†6WF–öâ‚.ËÊÉÛNºûÊx«ÉxnÈ«^¸¸¸ºB"“°Ğ¢¦fçWF–Âä'&”Æ—7CÄf–ÆSâ–×÷'FVBÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ğ¢f÷"†–çB’Ò²’ÂW&—2ç6—¦R‚“²’²²’°Ğ¢–×÷'FVBæFB‡&VfW&Væ6U7F÷&Ræ–×÷'EW&’‡W&—2ævWB†’’Â6VÆV7FVE&VfW&Væ6U&öÆRÂ—FFW%7G&VæwF‚’æf–ÆR“°Ğ¢ĞĞ¢—FFW%&VfW&Væ6Tf–ÆW2æ6ÆV"‚“²—FFW%&VfW&Væ6Tf–ÆW2æFDÆÂ†–×÷'FVB“°Ğ¢—FFW%&VfW&Væ6Tf–ÆRÒ–×÷'FVBævWBƒ“°Ğ¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæWrfÆöE¶–×÷'FVBç6—¦R‚•Ó°Ğ¢¦fçWF–Âä'&—2æf–ÆÂ†—FFW%&VfW&Væ6U7G&VæwF‡2Â—FFW%7G&VæwF‚“°Ğ¢W'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ğ¢7G&–æt'V–ÆFW"F‡2ÒæWr7G&–æt'V–ÆFW"‚“°Ğ¢f÷"„f–ÆRb¢–×÷'FVB’²–b‡F‡2æÆVæwF‚‚’â’F‡2æVæB‚wÂr“²F‡2æVæB†bævWD'6öÇWFUF‚‚’“²ĞĞ¢&Vg2æVF—B‚’çWE7G&–ær‚&—öFFW%÷&VfW&Væ6R"Â—FFW%&VfW&Væ6Tf–ÆRævWD'6öÇWFUF‚‚’Ğ¢çWE7G&–ær‚&—öFFW%÷&VfW&Væ6W2"ÂF‡2çFõ7G&–ær‚’’æÇ’‚“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â$•ÔFFW"ËÊÉÛNºûÊx"²–×÷'FVBç6—¦R‚’².ÉêRÊÉê^¹
‚"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷t—FFW%&VfW&Væ6U&öÆTF–Æör‚“²Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ËÊÉÛNºûÊxÊÉêRÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µôTD•Eô”ÔtR’°Ğ¢F6µ'VçF–ÖRæFV6öFTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’’’°Ğ¢&—FÖ&×Ò&—FÖf7F÷'’æFV6öFU7G&VÒ†–â“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ°Ğ¢VF—E6÷W&6T&—FÖÒ&×°Ğ¢VF—D†—7F÷'’ç&W6WB†&×“°Ğ¢6†÷t6ö×&TgFW"ÒfÇ6S°Ğ¢6†÷tVF—E67&VVâ‚“°Ğ¢Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ÉÛNºûÊxºÎ¹9ÂÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µõtT%Dôôåô”ÔtR’°Ğ¢f–æÂf–ÆR&ö¦V7BÒ7F—fUvV'Fööå&ö¦V7C°Ğ¢f–æÂ–çB66VæT–æFW‚Ò7F—fUvV'Fööå66VæT–æFWƒ°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢–b‡&ö¦V7BÓÒçVÆÂÇÂ66VæT–æFW‚Â’F‡&÷ræWr”ôW†6WF–öâ‚.Éê^º›NÉÛBÈJØ9Ş¹	ÊxÉX®ÉYÈ«^¸¸¸ºB"“°Ğ¢Æ—7CÅ&ö¦V7DÖævW"å66VæSâ66VæW2Ò&ö¦V7G2æÆöE66VæW2‡&ö¦V7B“°Ğ¢–b‡66VæT–æFW‚ãÒ66VæW2ç6—¦R‚’’F‡&÷ræWr”ôW†6WF–öâ‚.Éê^º›NÉØBËîÉØBÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢&ö¦V7DÖævW"å66VæR66VæRÒ66VæW2ævWB‡66VæT–æFW‚“°Ğ¢f–ÆRF—"ÒæWrf–ÆR‡&ö¦V7BÂ&–ÖvW2"“°Ğ¢–b‚F—"æW†—7G2‚’bbF—"æÖ¶F—'2‚’’F‡&÷ræWr”ôW†6WF–öâ‚.Éê^º›BÉÛNºûÊxØûN¸ÙNº[ÂºxÎ¹:BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢f–ÆR÷WBÒæWrf–ÆR†F—"Â'66VæUò"²66VæRæ–B²"æ–Ör"“°Ğ¢f–ÆRFV×ÒæWrf–ÆR†÷WBævWEF‚‚’²"ç'B"“°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’“°Ğ¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ‡FV×’’’°Ğ¢–b†–âÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.ÉÛNºûÊxº[ÂÉ{BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢'—FUµÒ'VbÒæWr'—FU³cB¢#EÓ²–çBã°Ğ¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ÒÓ’÷2çw&—FR†'VbÂÂâ“°Ğ¢ĞĞ¢–b‚FV×æ—4f–ÆR‚’ÇÂFV×æÆVæwF‚‚’ÓÒ’F‡&÷ræWr”ôW†6WF–öâ‚.»˜‚ÉÛNºûÊxØÈÎÉÛÎÉè^¸¸¸ºB"“°Ğ¢¦fææ–òæf–ÆRäf–ÆW2æÖ÷fR‡FV×çFõF‚‚’Â÷WBçFõF‚‚’Â¦fææ–òæf–ÆRå7FæF&D6÷”÷F–öâå$UÄ4UôU„•5D”är“°Ğ¢66VæRæ–ÖvUF‚Ò÷WBævWD'6öÇWFUF‚‚“°Ğ¢&ö¦V7G2ç6fU66VæW2‡&ö¦V7BÂ66VæW2“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â.Éê^º›BÉÛNºûÊx«É{«+¹	ÉxÈ«^¸¸¸ºB"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷u&ö¦V7DFWF–Â‡&ö¦V7B“²Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.Éê^º›BÉÛNºûÊx«ÊÉŠN«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µôÄõ$ôDD4UB’°Ğ¢f–æÂ7G&–ær&ö¦V7D–BÒVæF–ætÆ÷&&ö¦V7D–C°Ğ¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ğ¢G'’°Ğ¢–b‡&ö¦V7D–BÓÒçVÆÂÇÂ&ö¦V7D–Bæ—4V×G’‚’’F‡&÷ræWr”ôW†6WF–öâ‚$Æõ$ÙHNºÎÊ	ŞØ««ÈJØ9Ş¹	ÊxÉX®ÉYÈ«^¸¸¸ºB"“°Ğ¢f–ÆR&ö¦V7DF—"ÒæWrf–ÆR†Æ÷&2çG&–æ–ætF—&V7F÷'’‚’Â&ö¦V7D–B“°Ğ¢Æ÷&G&–æ–æu&ö¦V7B&ö¦V7BÒÆ÷&G&–æ–æu&ö¦V7BæÆöB‡&ö¦V7DF—"“°Ğ¢f–ÆR–ÖvTF—"ÒæWrf–ÆR‡&ö¦V7DF—"Â&–ÖvW2"“°Ğ¢–b‚–ÖvTF—"æW†—7G2‚’bb–ÖvTF—"æÖ¶F—'2‚’’F‡&÷ræWr”ôW†6WF–öâ‚.ÙYÈ«RÉÛNºûÊxØûN¸ÙNº[ÂºxÎ¹:BÈ‰‚ÉxnÈ«^¸¸¸ºB"“°Ğ¢Æ—7CÅW&“âW&—2ÒæWr'&”Æ—7CÃâ‚“°Ğ¢–b†FFævWD6Æ—FF‚’ÒçVÆÂ’°Ğ¢f÷"†–çB’Ò²’ÂFFævWD6Æ—FF‚’ævWD—FVÔ6÷VçB‚“²’²²’W&—2æFB†FFævWD6Æ—FF‚’ævWD—FVÔB†’’ævWEW&’‚’“°Ğ¢ÒVÇ6R–b†FFævWDFF‚’ÒçVÆÂ’W&—2æFB†FFævWDFF‚’“°Ğ¢ÖÅ7G&–ærÂ7G&–æsâ6VÆV7FVD6F–öç2ÒæWr¦fçWF–Âä†6„ÖÃâ‚“°Ğ¢f÷"…W&’6VÆV7FVB¢W&—2’°Ğ¢7G&–ærF—7Æ”æÖRÒFö7VÖVçDF—7Æ”æÖR‡6VÆV7FVB“°Ğ¢–b‚F—7Æ”æÖRçFôÆ÷vW$66R„Æö6ÆRå$ôõB’æVæG5v—F‚‚"çG‡B"’’6öçF–çVS°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡6VÆV7FVB“°Ğ¢¦fæ–òå&VFW"&VFW"Ò–âÓÒçVÆÂòçVÆÀĞ¢¢æWr¦fæ–òä–çWE7G&VÕ&VFW"†–âÂ¦fææ–òæ6†'6WBå7FæF&D6†'6WG2åUDeó‚’’°Ğ¢–b‡&VFW"ÓÒçVÆÂ’6öçF–çVS°Ğ¢7G&–æt'V–ÆFW"FW‡BÒæWr7G&–æt'V–ÆFW"‚“°Ğ¢6†%µÒ6†'2ÒæWr6†%³C“eÓ°Ğ¢–çB6÷VçC°Ğ¢v†–ÆR‚†6÷VçBÒ&VFW"ç&VB†6†'2’’ÒÓ’FW‡BæVæB†6†'2ÂÂ6÷VçB“°Ğ¢7G&–ær6F–öâÒFF6WD6F–öäÖF6†W"ææ÷&ÖÆ—¦R‡FW‡BçFõ7G&–ær‚’“°Ğ¢–b‚6F–öâæ—4V×G’‚’’6VÆV7FVD6F–öç2çWB„FF6WD6F–öäÖF6†W"æ¶W’†F—7Æ”æÖR’Â6F–öâ“°Ğ¢ĞĞ¢ĞĞ¢–çBFFVBÒ°Ğ¢f÷"…W&’6VÆV7FVB¢W&—2’°Ğ¢7G&–ærF—7Æ”æÖRÒFö7VÖVçDF—7Æ”æÖR‡6VÆV7FVB“°Ğ¢–b†F—7Æ”æÖRçFôÆ÷vW$66R„Æö6ÆRå$ôõB’æVæG5v—F‚‚"çG‡B"’’6öçF–çVS°Ğ¢7G&–ærf–ÆVæÖRÒ&–ÖvUò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²%ò"²FFVB²"æ–Ör#°Ğ¢f–ÆR÷WBÒæWrf–ÆR†–ÖvTF—"Âf–ÆVæÖR“°Ğ¢f–ÆRFV×ÒæWrf–ÆR†÷WBævWEF‚‚’²"ç'B"“°Ğ¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡6VÆV7FVB“°Ğ¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ‡FV×’’’°Ğ¢–b†–âÓÒçVÆÂ’6öçF–çVS°Ğ¢'—FUµÒ'VbÒæWr'—FU³cB¢#EÓ²–çBã°Ğ¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ÒÓ’÷2çw&—FR†'VbÂÂâ“°Ğ¢ĞĞ¢–b‚FV×æ—4f–ÆR‚’ÇÂFV×æÆVæwF‚‚’ÓÒ’²FV×æFVÆWFR‚“²6öçF–çVS²ĞĞ¢¦fææ–òæf–ÆRäf–ÆW2æÖ÷fR‡FV×çFõF‚‚’Â÷WBçFõF‚‚’Â¦fææ–òæf–ÆRå7FæF&D6÷”÷F–öâå$UÄ4UôU„•5D”är“°Ğ¢G'’°Ğ¢&—FÖ6†V6²Ò&—FÖf7F÷'’æFV6öFTf–ÆR†÷WBævWD'6öÇWFUF‚‚’“°Ğ¢–b†6†V6²ÓÒçVÆÂ’²÷WBæFVÆWFR‚“²6öçF–çVS²ĞĞ¢6†V6²ç&V7–6ÆR‚“°Ğ¢Ò6F6‚„W†6WF–öâ–çfÆ–B’²÷WBæFVÆWFR‚“²6öçF–çVS²ĞĞ¢7G&–ær6F–öâÒ6VÆV7FVD6F–öç2ævWB„FF6WD6F–öäÖF6†W"æ¶W’†F—7Æ”æÖR’“°Ğ¢&ö¦V7BæFD–ÖvR†÷WBÂ6F–öâÓÒçVÆÂÇÂ6F–öâæ—4V×G’‚’ò&ö¦V7BçG&–vvW%v÷&G2¢6F–öâ“°Ğ¢FFVB²³°Ğ¢ĞĞ¢&ö¦V7Bç6fR‡&ö¦V7DF—"“°Ğ¢–çB–×÷'FVBÒFFVC°Ğ¢–çB6F–öç2Ò6VÆV7FVD6F–öç2ç6—¦R‚“°Ğ¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â.ÙYÈ«RÉÛNºûÊx"²–×÷'FVB².«	ÂËiN«¹
‚ËªÈY‚"²6F–öç2².«	ÂºzNËšÒ’"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷tÖöFVÅ7F÷&R‚“²Ò“°Ğ¢Ò6F6‚„W†6WF–öâR’°Ğ¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ÙYÈ«RÉÛNºûÊxËiN«ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ğ¢ĞĞ¢Ò“°Ğ¢ĞĞ¢ĞĞ Ğ¢&—fFR7G&–ærFö7VÖVçDF—7Æ”æÖR…W&’W&’’°Ğ¢G'’„7W'6÷"7W'6÷"ÒvWD6öçFVçE&W6öÇfW"‚’çVW'’‡W&’ÀĞ¢æWr7G&–æuµ×´÷Væ&ÆT6öÇVÖç2äD•5Ä•ôäÔWÒÂçVÆÂÂçVÆÂÂçVÆÂ’’°Ğ¢–b†7W'6÷"ÒçVÆÂbb7W'6÷"æÖ÷fUFôf—'7B‚’’°Ğ¢–çB–æFW‚Ò7W'6÷"ævWD6öÇVÖä–æFW‚„÷Væ&ÆT6öÇVÖç2äD•5Ä•ôäÔR“°Ğ¢–b†–æFW‚ãÒ’°Ğ¢7G&–ærfÇVRÒ7W'6÷"ævWE7G&–ær†–æFW‚“°Ğ¢–b‡fÇVRÒçVÆÂbbfÇVRçG&–Ò‚’æ—4V×G’‚’’&WGW&âfÇVRçG&–Ò‚“°Ğ¢ĞĞ¢ĞĞ¢Ò6F6‚„W†6WF–öâ–væ÷&VB’°Ğ¢òò6öÖRFö7VÖVçB&÷f–FW'2Fòæ÷BW‡÷6RD•5Ä•ôäÔS²W6RF†RU$’&VÆ÷ràĞ¢ĞĞ¢7G&–ærfÆÆ&6²ÒW&’ÓÒçVÆÂò""¢W&’ævWDÆ7EF…6VvÖVçB‚“°Ğ¢&WGW&âfÆÆ&6²ÓÒçVÆÂò""¢fÆÆ&6³°Ğ¢ĞĞ Ğ§ĞĞ