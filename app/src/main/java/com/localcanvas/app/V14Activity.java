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
                DiagnosticsCenter.log("GEN", "ì™„ë£Œ: " + saved + "ìž¥ (" + job.width + "x" + job.height + ")");
                runOnUiThread(() -> {
                    if (images.length > 0) editCompareBitmap = images[0];
                    if (genPreviewView != null && images.length > 0) genPreviewView.setImageBitmap(images[0]);
                    if (genStatusView != null) genStatusView.setText("ì™„ë£Œ Â· " + saved + "ìž¥ ê°¤ëŸ¬ë¦¬ ì €ìž¥ë¨");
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
        String[][] tabs = {{"home", "í™ˆ"}, {"gen", "ìƒì„±"}, {"edit", "íŽ¸ì§‘"}, {"reward", "ë³´ìƒ"}, {"store", "ëª¨ë¸"}, {"studio", "ìŠ¤íŠœë””ì˜¤"}, {"gallery", "ê°¤ëŸ¬ë¦¬"}};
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

        Button go = ui.accentButton("ï¼‹ ì´ë¯¸ì§€ ìƒì„± ì‹œìž‘");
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
        wallet.addView(ui.text("ì´ë¯¸ì§€ ìƒì„±ì— ì‚¬ìš©í•  ìˆ˜ ìžˆëŠ” í…ŒìŠ¤íŠ¸ í¬ë ˆë”§", 12, ui.muted));
        ui.card(content, wallet);

        LinearLayout mission = ui.col();
        mission.addView(ui.text("ì˜¤ëŠ˜ì˜ ë¦¬ì›Œë“œ", 18, ui.text));
        mission.addView(ui.text("ì§§ì€ ê´‘ê³ ë¥¼ ì§ì ‘ ì‹œìž‘í•˜ê³  ëê¹Œì§€ ì‹œì²­í•˜ë©´\ní¬ë ˆë”§ 5,000ì„ ë°›ì„ ìˆ˜ ìžˆì–´ìš”.", 14, ui.text));
        TextView progress = ui.text(String.format(Locale.US, "ì˜¤ëŠ˜ ì‹œì²­ %d / 10íšŒ", rewardViews), 13, ui.muted);
        mission.addView(progress);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(10);
        bar.setProgress(Math.min(10, rewardViews));
        mission.addView(bar, ui.lp(-1, ui.dp(8)));

        Button watch = ui.accentButton("ì‹œì²­ ì‹œìž‘");
        TextView status = ui.text("ê´‘ê³ ë¥¼ ìžë™ìœ¼ë¡œ ì‹¤í–‰í•˜ê±°ë‚˜ í´ë¦­í•˜ì§€ ì•ŠìŠµë‹ˆë‹¤.", 12, ui.warn);
        mission.addView(watch, ui.lp(-1, ui.dp(52)));
        mission.addView(status);
        ui.card(content, mission);

        LinearLayout info = ui.col();
        info.addView(ui.text("ì—°ë™ ì•ˆë‚´", 16, ui.text));
        info.addView(ui.text("ì´ í™”ë©´ì€ ì•ˆì „í•œ UI ë°ëª¨ìž…ë‹ˆë‹¤. ì‹¤ì œ ì„œë¹„ìŠ¤ì—ì„œëŠ”\nAdMobÂ·Unity Ads ë“± ìŠ¹ì¸ëœ ë¦¬ì›Œë“œ ê´‘ê³  SDKë¥¼ ì‚¬ìš©í•˜ê³ ,\nê²€ì¦ëœ ë³´ìƒ ì½œë°±ì—ì„œë§Œ í¬ë ˆë”§ì„ ì§€ê¸‰í•˜ì„¸ìš”.", 13, ui.muted));
        Button usage = ui.button("í¬ë ˆë”§ ì‚¬ìš©ëŸ‰ ë³´ê¸°");
        usage.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("í¬ë ˆë”§ ì‚¬ìš©ëŸ‰")
                .setMessage("í˜„ìž¬ ìž”ì•¡: " + String.format(Locale.US, "%,d", rewardCredits) + "\nìµœê·¼ ìƒì„± ê¸°ëŠ¥ì—ì„œ ì‚¬ìš©í•  ìˆ˜ ìžˆì–´ìš”.")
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
        Button randomBtn = ui.button("ëžœë¤ íƒœê·¸");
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
        Button favoriteTagBtn = ui.button("í˜„ìž¬ íƒœê·¸ ì¦ê²¨ì°¾ê¸°");
        favoriteTagBtn.setOnClickListener(v -> {
            String raw = promptInput.getText().toString();
            int comma = raw.lastIndexOf(',');
            String tag = raw.substring(comma + 1).trim();
            if (tag.isEmpty()) {
                Toast.makeText(this, "í”„ë¡¬í”„íŠ¸ ëì— ì €ìž¥í•  íƒœê·¸ë¥¼ ìž…ë ¥í•˜ì„¸ìš”.", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean active = prompts.toggleFavorite(tag);
            favoriteTagBtn.setText(active ? "ì¦ê²¨ì°¾ê¸° í•´ì œ" : "í˜„ìž¬ íƒœê·¸ ì¦ê²¨ì°¾ê¸°");
            Toast.makeText(this, active ? "íƒœê·¸ë¥¼ ì¦ê²¨ì°¾ê¸°ì— ì¶”ê°€í–ˆìŠµë‹ˆë‹¤." : "íƒœê·¸ ì¦ê²¨ì°¾ê¸°ë¥¼ í•´ì œí–ˆìŠµë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
        });
        Button customTagBtn = ui.button("ì‚¬ìš©ìž íƒœê·¸ ì €ìž¥");
        customTagBtn.setOnClickListener(v -> {
            String raw = promptInput.getText().toString();
            int comma = raw.lastIndexOf(',');
            String tag = raw.substring(comma + 1).trim();
            if (tag.isEmpty()) {
                Toast.makeText(this, "í”„ë¡¬í”„íŠ¸ ëì— ì €ìž¥í•  ì‚¬ìš©ìž íƒœê·¸ë¥¼ ìž…ë ¥í•˜ì„¸ìš”.", Toast.LENGTH_SHORT).show();
                return;
            }
            prompts.addCustomTag(tag);
            Toast.makeText(this, "ì‚¬ìš©ìž íƒœê·¸ë¡œ ì €ìž¥í–ˆìŠµë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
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
        Button charBtn = ui.button("ìºë¦­í„° ì‚½ìž…");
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
        seedInput = numericInput("Seed (-1=ëžœë¤)", prefs.getString("seed", "-1"));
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
        Button ipRefBtn = ui.button(ipAdapterReferenceFiles.size() > 1 ? "ì°¸ì¡° ì´ë¯¸ì§€ " + ipAdapterReferenceFiles.size() + "ìž¥"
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
        form.addView(ui.text("ì—­í• ì€ ì°¸ì¡° íŒŒì¼ê³¼ í•¨ê»˜ ì €ìž¥ë©ë‹ˆë‹¤. í˜„ìž¬ DGL ì—”ì§„ì€ ì—­í• ë³„ ë…ë¦½ ê°•ë„ ì ìš©ì„ ì•„ì§ ì§€ì›í•˜ì§€ ì•ŠìŠµë‹ˆë‹¤.", 11, ui.muted));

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
        form.addView(ui.text("Depth/OpenPoseëŠ” ì‹¤ì œ ì „ì²˜ë¦¬ ëª¨ë¸ì´ ì„¤ì¹˜ëœ ê²½ìš°ì—ë§Œ ì‚¬ìš©í•  ìˆ˜ ìžˆìŠµë‹ˆë‹¤.", 11, ui.muted));

        Button multiControlBtn = ui.button(generationMultiControlReferences.size() > 1
                ? "ë‹¤ì¤‘ ControlNet " + generationMultiControlReferences.size() + "ê°œ ì„¤ì •"
                : "ë‹¤ì¤‘ ControlNet ìž…ë ¥ ì„ íƒ (DGL)");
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
        form.addView(ui.text("ë‹¤ì¤‘ DGL ê²½ë¡œëŠ” 2ê°œ ì´ìƒ ìž…ë ¥ì„ ì‹¤ì œ ControlNet ëª¨ë¸ë¡œ ë™ì‹œì— ì ìš©í•©ë‹ˆë‹¤. LoRAÂ·Hires.fixÂ·Img2ImgÂ·IP-Adapterì™€ í•¨ê»˜ ì‚¬ìš©í•  ìˆ˜ ì—†ìŠµë‹ˆë‹¤.", 11, ui.muted));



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

        cancelBtn = ui.button("í˜„ìž¬ ìƒì„± ì¤‘ë‹¨ ë° ëŒ€ê¸°ì—´ ë¹„ìš°ê¸°");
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
        EditText seed = ui.input("Seed ëª©ë¡ (-1=ê° ìž‘ì—… ëžœë¤)", seedInput == null ? "-1" : seedInput.getText().toString());
        EditText samplers = ui.input("Sampler ëª©ë¡", selectedSampler);
        EditText schedulers = ui.input("Scheduler ëª©ë¡", selectedScheduler);
        box.addView(steps);
        box.addView(cfg);
        box.addView(seed);
        box.addView(samplers);
        box.addView(schedulers);
        box.addView(ui.text("ëª¨ë¸Â·í”„ë¡¬í”„íŠ¸Â·LoRAÂ·íŽ¸ì§‘ ì„¤ì •ì„ ìœ ì§€í•˜ê³  ìž…ë ¥í•œ ì¶•ì„ ë¹„êµí•©ë‹ˆë‹¤. ì‹¤ì œ ìƒì„± ìž‘ì—…ì´ë¯€ë¡œ ëª¨ë¸ê³¼ ì—”ì§„ì´ í•„ìš”í•©ë‹ˆë‹¤.", 12, ui.muted));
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
                        Toast.makeText(this, plan.size() + "ê°œ ë¹„êµ ìž‘ì—…ì„ ëŒ€ê¸°ì—´ì— ì¶”ê°€í–ˆìŠµë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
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
                .setMessage("ê° ìž…ë ¥ ì´ë¯¸ì§€ì˜ ì˜í–¥ë„ë¥¼ ê°œë³„ ì„¤ì •í•©ë‹ˆë‹¤.")
                .setNegativeButton("ì·¨ì†Œ", null)
                .setPositiveButton("ì €ìž¥", (d, w) -> {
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
                        Toast.makeText(this, "ê°•ë„ëŠ” 0.0~2.0 ì‚¬ì´ ìˆ«ìžë¡œ ìž…ë ¥í•˜ì„¸ìš”.", Toast.LENGTH_LONG).show();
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
                .setPositiveButton("ì €ìž¥", (d, w) -> {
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
        screen("edit", "íŽ¸ì§‘ Â· Inpaint Â· Outpaint Â· ControlNet");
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
            Toast.makeText(this, showCompareAfter ? "íŽ¸ì§‘ í›„" : "ì›ë³¸", Toast.LENGTH_SHORT).show();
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
        SeekBar brushSizeBar = new SeekBar(this);
        brushSizeBar.setMax(134);
        brushSizeBar.setProgress(26);
        brushSizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                float size = 6f + p;
                maskView.setBrushSize(size);
                brushSizeLabel.setText("ë¸ŒëŸ¬ì‹œ í¬ê¸°: " + Math.round(size) + "px");
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(brushSizeLabel);
        box.addView(brushSizeBar);
        TextView opacityLabel = ui.text("ë¸ŒëŸ¬ì‹œ ë¶ˆíˆ¬ëª…ë„: 100%", 12, ui.muted);
        SeekBar opacityBar = new SeekBar(this);
        opacityBar.setMax(99);
        opacityBar.setProgress(99);
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                float opacity = (progress + 1) / 100f;
                maskView.setBrushOpacity(opacity);
                opacityLabel.setText("ë¸ŒëŸ¬ì‹œ ë¶ˆíˆ¬ëª…ë„: " + (progress + 1) + "%");
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        box.addView(opacityLabel);
        box.addView(opacityBar);

        LinearLayout geoRow = ui.row();
        Button rotBtn = ui.button("íšŒì „ 90Â°");
        rotBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) return;
            Bitmap next = ImageEditProcessor.rotate(editSourceBitmap, 90f);
            editHistory.push(next);
            editSourceBitmap = next;
            maskView.setBackgroundBitmap(editSourceBitmap);
        });
        Button cropBtn = ui.button("1:1 ìžë¥´ê¸°");
        cropBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) return;
            Bitmap next = ImageEditProcessor.centerCropSquare(editSourceBitmap);
            editHistory.push(next);
            editSourceBitmap = next;
            maskView.setBackgroundBitmap(editSourceBitmap);
        });
        Button resizeBtn = ui.button("í¬ê¸° ì¡°ì ˆ");
        resizeBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) return;
            LinearLayout fields = ui.row();
            EditText widthInput = ui.input("ë„ˆë¹„", String.valueOf(editSourceBitmap.getWidth()));
            EditText heightInput = ui.input("ë†’ì´", String.valueOf(editSourceBitmap.getHeight()));
            fields.addView(widthInput, ui.lp(0, ui.dp(52), 1));
            fields.addView(heightInput, ui.lp(0, ui.dp(52), 1));
            new AlertDialog.Builder(this).setTitle("ì´ë¯¸ì§€ í¬ê¸° ì¡°ì ˆ (ì¼ë°˜ ë³€í™˜)").setView(fields)
                    .setNegativeButton("ì·¨ì†Œ", null)
                    .setPositiveButton("ì ìš©", (d, w) -> {
                        int targetW = Math.max(64, Math.min(4096, integer(widthInput, editSourceBitmap.getWidth())));
                        int targetH = Math.max(64, Math.min(4096, integer(heightInput, editSourceBitmap.getHeight())));
                        Bitmap next = ImageEditProcessor.resizeBicubic(editSourceBitmap, targetW, targetH);
                        editHistory.push(next);
                        editSourceBitmap = next;
                        maskView.setBackgroundBitmap(editSourceBitmap);
                    }).show();
        });
        Button outpaintBtn = ui.button("Outpaint ì—¬ë°± ì„¤ì •");
        outpaintBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) return;
            LinearLayout fields = ui.row();
            EditText left = ui.input("ì™¼ìª½", "64");
            EditText top = ui.input("ìœ„", "64");
            EditText right = ui.input("ì˜¤ë¥¸ìª½", "64");
            EditText bottom = ui.input("ì•„ëž˜", "64");
            fields.addView(left, ui.lp(0, ui.dp(52), 1));
            fields.addView(top, ui.lp(0, ui.dp(52), 1));
            fields.addView(right, ui.lp(0, ui.dp(52), 1));
            fields.addView(bottom, ui.lp(0, ui.dp(52), 1));
            new AlertDialog.Builder(this).setTitle("Outpaint í™•ìž¥ ì—¬ë°±(px)").setView(fields)
                    .setNegativeButton("ì·¨ì†Œ", null)
                    .setPositiveButton("ì ìš©", (d, w) -> {
                        int l = Math.max(0, integer(left, 64));
                        int t = Math.max(0, integer(top, 64));
                        int r = Math.max(0, integer(right, 64));
                        int b = Math.max(0, integer(bottom, 64));
                        ImageEditProcessor.OutpaintPair pair = ImageEditProcessor.createOutpaintPair(editSourceBitmap, l, t, r, b);
                        enqueueBitmapEdit(pair.initBitmap, pair.maskBitmap, null, "none", editDenoise);
                    }).show();
        });
        Button imageUndoBtn = ui.button("ì´ë¯¸ì§€ ì‹¤í–‰ì·¨ì†Œ");
        imageUndoBtn.setOnClickListener(v -> {
            Bitmap state = editHistory.undo();
            if (state != null) { editSourceBitmap = state; maskView.setBackgroundBitmap(state); }
        });
        Button imageRedoBtn = ui.button("ì´ë¯¸ì§€ ë‹¤ì‹œì‹¤í–‰");
        imageRedoBtn.setOnClickListener(v -> {
            Bitmap state = editHistory.redo();
            if (state != null) { editSourceBitmap = state; maskView.setBackgroundBitmap(state); }
        });
        geoRow.addView(rotBtn, ui.lp(0, ui.dp(42), 1));
        geoRow.addView(cropBtn, ui.lp(0, ui.dp(42), 1));
        geoRow.addView(resizeBtn, ui.lp(0, ui.dp(42), 1));
        geoRow.addView(outpaintBtn, ui.lp(0, ui.dp(42), 1));
        box.addView(geoRow);
        LinearLayout imageHistoryRow = ui.row();
        imageHistoryRow.addView(imageUndoBtn, ui.lp(0, ui.dp(42), 1));
        imageHistoryRow.addView(imageRedoBtn, ui.lp(0, ui.dp(42), 1));
        box.addView(imageHistoryRow);

        LinearLayout cnRow = ui.row();
        Button cnTypeBtn = ui.button("ControlNet: " + editControlType);
        String[] cnTypes = {"none", "canny", "depth", "openpose", "lineart", "softedge", "scribble", "tile"};
        cnTypeBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("ControlNet ëª¨ë“œ")
                .setItems(cnTypes, (d, w) -> { editControlType = cnTypes[w]; cnTypeBtn.setText("ControlNet: " + editControlType); }).show());
        Button cannyPreviewBtn = ui.button("ì „ì²˜ë¦¬ ë¯¸ë¦¬ë³´ê¸°");
        cannyPreviewBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) {
                Toast.makeText(this, "ë¨¼ì € ì´ë¯¸ì§€ë¥¼ ì„ íƒí•˜ì„¸ìš”.", Toast.LENGTH_SHORT).show();
                return;
            }
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    File preprocessorModel = null;
                    if ("depth".equalsIgnoreCase(editControlType) || "openpose".equalsIgnoreCase(editControlType)) {
                        String preprocessorId = "depth".equalsIgnoreCase(editControlType) ? "midas-depth-small" : "openpose-lite";
                        ModelManager.Model preprocessor = models.find(preprocessorId);
                        if (preprocessor == null || models.inspect(preprocessor) != ModelManager.ModelStatus.READY) {
                            throw new UnsupportedOperationException(("depth".equalsIgnoreCase(editControlType) ? "Depth" : "OpenPose")
                                    + " ì „ì²˜ë¦¬ ëª¨ë¸ì„ ë¨¼ì € ì„¤ì¹˜í•˜ê³  ë¬´ê²°ì„± ê²€ì‚¬ë¥¼ í†µê³¼ì‹œì¼œì•¼ í•©ë‹ˆë‹¤");
                        }
                        preprocessorModel = preprocessor.file;
                    }
                    Bitmap preview = ImageEditProcessor.controlPreview(editSourceBitmap, editControlType, preprocessorModel);
                    editControlPreviewBitmap = preview;
                    runOnUiThread(() -> { editCompareBitmap = preview; maskView.setBackgroundBitmap(preview); });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        });
        cnRow.addView(cnTypeBtn, ui.lp(0, ui.dp(42), 1));
        cnRow.addView(cannyPreviewBtn, ui.lp(0, ui.dp(42), 1));
        box.addView(cnRow);

        LinearLayout directorRow = ui.row();
        Button sketchBtn = ui.button("CPU ìŠ¤ì¼€ì¹˜");
        sketchBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "sketch"));
        Button lineBtn = ui.button("CPU ì„ í™”");
        lineBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "lineart"));
        Button colorBtn = ui.button("CPU ìƒ‰ê°");
        colorBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "color"));
        Button grayBtn = ui.button("í‘ë°±");
        grayBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "gray"));
        Button colorInvertBtn = ui.button("ë°˜ì „");
        colorInvertBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "invert"));
        Button sharpBtn = ui.button("ì„ ëª…í™”");
        sharpBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "sharp"));
        Button denoiseBtn = ui.button("ë…¸ì´ì¦ˆ ì œê±°");
        denoiseBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "denoise"));
        Button backgroundBtn = ui.button("CPU ë°°ê²½ ì œê±°");
        backgroundBtn.setOnClickListener(v -> applyDirectorPreview(maskView, "background"));
        directorRow.addView(sketchBtn, ui.lp(0, ui.dp(42), 1));
        directorRow.addView(lineBtn, ui.lp(0, ui.dp(42), 1));
        directorRow.addView(colorBtn, ui.lp(0, ui.dp(42), 1));
        box.addView(directorRow);
        LinearLayout directorRow2 = ui.row();
        for (Button b : new Button[]{grayBtn, colorInvertBtn, sharpBtn, denoiseBtn, backgroundBtn}) directorRow2.addView(b, ui.lp(0, ui.dp(42), 1));
        box.addView(directorRow2);
        Button paletteBtn = ui.button("ëŒ€í‘œ ìƒ‰ìƒ íŒ”ë ˆíŠ¸ (CPU ìƒ‰ê°)");
        paletteBtn.setOnClickListener(v -> showPaletteDialog(maskView));
        box.addView(paletteBtn, ui.lp(-1, ui.dp(42)));

        TextView denoiseLabel = ui.text("Denoise ê°•ë„: " + String.format(Locale.US, "%.2f", editDenoise), 12, ui.muted);
        SeekBar denoiseBar = new SeekBar(this);
        denoiseBar.setMax(100);
        denoiseBar.setProgress((int) (editDenoise * 100));
        denoiseBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean f) { editDenoise = Math.max(0.05f, p / 100f); denoiseLabel.setText("Denoise ê°•ë„: " + String.format(Locale.US, "%.2f", editDenoise)); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(denoiseLabel);
        box.addView(denoiseBar);

        Button runInpaintBtn = ui.accentButton("Img2Img / Inpaint ì‹¤í–‰");
        runInpaintBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) { Toast.makeText(this, "ë¨¼ì € ì´ë¯¸ì§€ë¥¼ ì„ íƒí•˜ì„¸ìš”.", Toast.LENGTH_SHORT).show(); return; }
            Bitmap mask = maskView.exportMaskBitmap(editSourceBitmap.getWidth(), editSourceBitmap.getHeight());
            Bitmap control = "none".equals(editControlType) ? null : editControlPreviewBitmap;
            if (!"none".equals(editControlType) && control == null) {
                Toast.makeText(this, "ì„ íƒí•œ ControlNetì˜ ì „ì²˜ë¦¬ ë¯¸ë¦¬ë³´ê¸°ë¥¼ ë¨¼ì € ì‹¤í–‰í•˜ì„¸ìš”.", Toast.LENGTH_LONG).show();
                return;
            }
            enqueueBitmapEdit(editSourceBitmap, mask, control, editControlType, editDenoise);
        });
        box.addView(runInpaintBtn, ui.lp(-1, ui.dp(48)));

        LinearLayout upRow = ui.row();
        Button aiUpscaleBtn = ui.button("AI ì—…ìŠ¤ì¼€ì¼ (ESRGAN)");
        aiUpscaleBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null || !engineReady()) {
                Toast.makeText(this, "ì´ë¯¸ì§€ì™€ ë„¤ì´í‹°ë¸Œ ì—”ì§„ì´ í•„ìš”í•©ë‹ˆë‹¤.", Toast.LENGTH_SHORT).show();
                return;
            }
            List<ModelManager.Model> upscalers = models.listByType(ModelManager.AssetType.UPSCALER);
            ModelManager.Model installed = null;
            for (ModelManager.Model u : upscalers) if (u.isInstalled()) { installed = u; break; }
            if (installed == null) {
                Toast.makeText(this, "ì„¤ì¹˜ëœ ESRGAN ì—…ìŠ¤ì¼€ì¼ëŸ¬ ëª¨ë¸ì´ ì—†ìŠµë‹ˆë‹¤. ëª¨ë¸ íƒ­ì—ì„œ ê°€ì ¸ì˜¤ì„¸ìš”.", Toast.LENGTH_LONG).show();
                return;
            }
            final File modelFile = installed.file;
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    Bitmap up = NativeEngine.nativeUpscale(modelFile.getAbsolutePath(), editSourceBitmap, 128, 4, prefs.getBoolean("use_vulkan", true));
                    File out = new File(galleryRepo.directory(), "AI_Upscale_" + System.currentTimeMillis() + ".png");
                    ImageEditProcessor.savePngWithMetadata(up, out, "LocalCanvas", "upscale=esrgan");
                    runOnUiThread(() -> { editCompareBitmap = up; Toast.makeText(this, "AI ì—…ìŠ¤ì¼€ì¼ ì™„ë£Œ: " + out.getName(), Toast.LENGTH_SHORT).show(); });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "AI ì—…ìŠ¤ì¼€ì¼ ì‹¤íŒ¨: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        });
        Button swResizeBtn = ui.button("2x ì†Œí”„íŠ¸ì›¨ì–´ í™•ëŒ€");
        swResizeBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null) return;
            final Bitmap source = editSourceBitmap;
            if ((long) source.getWidth() * source.getHeight() > 4000000L) { Toast.makeText(this, "ì´ë¯¸ì§€ê°€ ë„ˆë¬´ í½ë‹ˆë‹¤.", Toast.LENGTH_SHORT).show(); return; }
            TaskRuntime.fileExecutor().submit(() -> {
            Bitmap up = ImageEditProcessor.resizeBicubic(source, source.getWidth() * 2, source.getHeight() * 2);
            File out = new File(galleryRepo.directory(), "Bicubic2x_" + System.currentTimeMillis() + ".png");
            ImageEditProcessor.savePngWithMetadata(up, out, "LocalCanvas", "resize=bicubic_2x");
            runOnUiThread(() -> Toast.makeText(this, "ì†Œí”„íŠ¸ì›¨ì–´ 2x í™•ëŒ€ ì €ìž¥ë¨: " + out.getName(), Toast.LENGTH_SHORT).show());
            });
        });
        upRow.addView(aiUpscaleBtn, ui.lp(0, ui.dp(44), 1));
        upRow.addView(swResizeBtn, ui.lp(0, ui.dp(44), 1));
        box.addView(upRow);
        ui.card(content, box);
    }

    private void showPaletteDialog(MaskCanvasView maskView) {
        if (editSourceBitmap == null) {
            Toast.makeTeÛ~ýêÚ$z{-®éÜj×2çWFFU7FFR†VçG'’æ–BÂVæ&ÆRÂvV–v‡BÂVçG'’æff÷&—FR“°Ð¢ÐÐ¢ÐÐ¢&Vg2æVF—B‚Ð¢çWE7G&–ær‚'&ö×B"Âòæ÷E7G&–ær‚'&ö×B"Â""’Ð¢çWE7G&–ær‚&æVvF—fR"Âòæ÷E7G&–ær‚&æVvF—fR"Â""’Ð¢çWE7G&–ær‚'v–GF‚"Â7G&–ærçfÇVTöb†òæ÷D–çB‚'v–GF‚"ÂS"’’Ð¢çWE7G&–ær‚&†V–v‡B"Â7G&–ærçfÇVTöb†òæ÷D–çB‚&†V–v‡B"ÂS"’’Ð¢çWE7G&–ær‚'7FW2"Â7G&–ærçfÇVTöb†òæ÷D–çB‚'7FW2"Â#’’Ð¢çWE7G&–ær‚&6fr"Â7G&–ærçfÇVTöb†òæ÷DF÷V&ÆR‚&6fr"Ârã’’Ð¢çWE7G&–ær‚'6VVB"Â7G&–ærçfÇVTöb†òæ÷DÆöær‚'6VVB"ÂÓÂ’’Ð¢çWE7G&–ær‚&&F6‚"Â7G&–ærçfÇVTöb†òæ÷D–çB‚&&F6‚"Â’’Ð¢çWE7G&–ær‚&6Æ—÷6¶—"Â7G&–ærçfÇVTöb†òæ÷D–çB‚&6Æ—÷6¶—"Â’’Ð¢çWE7G&–ær‚'6×ÆW""Â6VÆV7FVE6×ÆW"Ð¢çWE7G&–ær‚'66†VGVÆW""Â6VÆV7FVE66†VGVÆW"Ð¢çWD&ööÆVâ‚&†—&W2"Âòæ÷D&ööÆVâ‚&†—&W2"ÂfÇ6R’Ð¢çWD&ööÆVâ‚&vVæW&F–öåö6öçG&öÆæWEöVæ&ÆVB"ÂvVæW&F–öä6öçG&öÄæWDVæ&ÆVBÐ¢çWE7G&–ær‚&vVæW&F–öåö6öçG&öÆæWE÷G—R"ÂvVæW&F–öä6öçG&öÄæWEG—RÐ¢çWDfÆöB‚&vVæW&F–öåö6öçG&öÆæWE÷7G&VæwF‚"ÂvVæW&F–öä6öçG&öÄæWE7G&VæwF‚Ð¢çWD&ööÆVâ‚&—öFFW%öVæ&ÆVB"Â—FFW$Væ&ÆVBÐ¢æÇ’‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†÷u6WGF–æw2‚’°Ð¢67&VVâ‚'6WGF–æw2"Â.ÈJNÊ	R+rÊÉê^«;^«B+rÊxN¸º‚"“°Ð¢W&f÷&Öæ6TÖöæ—F÷"å6æ6†÷BW&bÒW&f÷&Öæ6TÖöæ—F÷"æ6GW&R‡F†—2“°Ð Ð¢Æ–æV$Æ–÷WBW&d6&BÒV’æ6öÂ‚“°Ð¢W&d6&BæFEf–Wr‡V’çFW‡B‚.È¹ÎÈªNØYÂÊxN¸º…Æâ"²†Væv–æU&VG’‚’òæF—fTVæv–æRææF—fT&6¶VæE7FGW2‚’¢.¸JNÉÛNØ»»ˆÂ¹ÛÎÉÛN»ˆÎ¹úÎºjÂÉxnÉØÂ"Ð¢²%Æå$Ó¢"²W&bæf–Å&ÔÖ"²"ò"²W&bçF÷FÅ&ÔÖ"²"Ô"+r»	ÎÉ{C¢"²W&bçF†W&ÖÄÆ&VÀÐ¢²%Æî«hÎÉêRÈªNºŽ¹9Ã¢"²W&bç&V6öÖÖVæFVEF‡&VG2Â2ÂV’çFW‡B’“°Ð Ð¢6†V6´&÷‚f´6"ÒæWr6†V6´&÷‚‡F†—2“°Ð¢f´6"ç6WEFW‡B‚%gVÆ¶âuR«ÈhÒÈ*ÎÉª’Ž«hÎÉêR’"“°Ð¢f´6"ç6WEFW‡D6öÆ÷"‡V’çFW‡B“°Ð¢f´6"ç6WD6†V6¶VB‡&Vg2ævWD&ööÆVâ‚'W6U÷gVÆ¶â"ÂG'VR’“°Ð¢f´6"ç6WDöä6†V6¶VD6†ævTÆ—7FVæW"‚†"Â2’Óâ&Vg2æVF—B‚’çWD&ööÆVâ‚'W6U÷gVÆ¶â"Â2’æÇ’‚’“°Ð¢W&d6&BæFEf–Wr‡f´6"“°Ð Ð¢6†V6´&÷‚7T6"ÒæWr6†V6´&÷‚‡F†—2“°Ð¢7T6"ç6WEFW‡B‚%gVÆ¶âÈºNØÊ‚È¹Â5RØûN»ÙxŽÉª’"“°Ð¢7T6"ç6WEFW‡D6öÆ÷"‡V’çFW‡B“°Ð¢7T6"ç6WD6†V6¶VB‡&Vg2ævWD&ööÆVâ‚&7UöfÆÆ&6²"ÂG'VR’“°Ð¢7T6"ç6WDöä6†V6¶VD6†ævTÆ—7FVæW"‚†"Â2’Óâ&Vg2æVF—B‚’çWD&ööÆVâ‚&7UöfÆÆ&6²"Â2’æÇ’‚’“°Ð¢W&d6&BæFEf–Wr†7T6"“°Ð Ð¢6†V6´&÷‚Æ÷tÖVÔ6"ÒæWr6†V6´&÷‚‡F†—2“°Ð¢Æ÷tÖVÔ6"ç6WEFW‡B‚.Êº™NºªŽºjÂºªŽ¹9Â…dRF–Æ–ær’"“°Ð¢Æ÷tÖVÔ6"ç6WEFW‡D6öÆ÷"‡V’çFW‡B“°Ð¢Æ÷tÖVÔ6"ç6WD6†V6¶VB‡&Vg2ævWD&ööÆVâ‚&Æ÷uöÖVÕöÖöFR"ÂW&bç&V6öÖÖVæDÆ÷tÖVÔÖöFR’“°Ð¢Æ÷tÖVÔ6"ç6WDöä6†V6¶VD6†ævTÆ—7FVæW"‚†"Â2’Óâ&Vg2æVF—B‚’çWD&ööÆVâ‚&Æ÷uöÖVÕöÖöFR"Â2’æÇ’‚’“°Ð¢W&d6&BæFEf–Wr†Æ÷tÖVÔ6"“°Ð Ð¢6†V6´&÷‚F—&V7D6öçd6"ÒæWr6†V6´&÷‚‡F†—2“°Ð¢F—&V7D6öçd6"ç6WEFW‡B‚$F—&V7B6öçbÈ*ÎÉª’ŽÈºNÙyŽÊÂ«‹»;‚ôdb’"“°Ð¢F—&V7D6öçd6"ç6WEFW‡D6öÆ÷"‡V’çFW‡B“°Ð¢F—&V7D6öçd6"ç6WD6†V6¶VB‡&Vg2ævWD&ööÆVâ‚&F—&V7Eö6öçb"ÂfÇ6R’“°Ð¢F—&V7D6öçd6"ç6WDöä6†V6¶VD6†ævTÆ—7FVæW"‚†"Â2’Óâ&Vg2æVF—B‚’çWD&ööÆVâ‚&F—&V7Eö6öçb"Â2’æÇ’‚’“°Ð¢W&d6&BæFEf–Wr†F—&V7D6öçd6"“°Ð Ð¢'WGFöâF†VÖT'FâÒV’æ'WGFöâ‡V’æF&²ò.¹ÛÎÉÛNØ«‚ØXÎºxŽºÂÊNÙ™‚"¢.¸ºNØÂØXÎºxŽºÂÊNÙ™‚"“°Ð¢F†VÖT'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢&ööÆVâæW‡BÒV’æF&³°Ð¢&Vg2æVF—B‚’çWD&ööÆVâ‚&F&µ÷F†VÖR"ÂæW‡B’æÇ’‚“°Ð¢V’ÒæWrV”¶—B‡F†—2ÂæW‡B“°Ð¢6†÷u6WGF–æw2‚“°Ð¢Ò“°Ð¢W&d6&BæFEf–Wr‡F†VÖT'Fâ“°Ð¢V’æ6&B†6öçFVçBÂW&d6&B“°Ð Ð¢Æ–æV$Æ–÷WB7F÷$6&BÒV’æ6öÂ‚“°Ð¢7F÷$6&BæFEf–Wr‡V’çFW‡B‚.ÊÉêR«;^«BÈKÎØKÆâ"²7F÷&vRç&W÷'B‚’Â2ÂV’æ×WFVB’“°Ð¢'WGFöâ6ÆVä'FâÒV’æ'WGFöâ‚.Ë©È¹Â»òÉèNÈ¹ÂØÈÎÉÛÂÊ	^ºjÂ"“°Ð¢6ÆVä'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢–çBâÒ7F÷&vRæ6ÆVä66†TæD÷'†ç2‚“°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Ââ².«	ÂØÈÎÉÛÂÊ	^ºjÎ¹
‚"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢6†÷u6WGF–æw2‚“°Ð¢Ò“°Ð¢'WGFöâGW'FâÒV’æ'WGFöâ‚.ÊI»;RºªŽ¸Û‚4„Ó#Sb«(È*Â"“°Ð¢GW'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâF6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢Æ—7CÅ7G&–æsâGW2Ò7F÷&vRæf–æDGWÆ–6FTÖöFVÇ2‚“°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÂGW2æ—4V×G’‚’ò.ÊI»;RºªŽ¸Û‚ÉxnÉØÂ"¢.ÊI»;R»	Î«*Ã¢"²7G&–æræ¦ö–â‚"Â"ÂGW2’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢Ò’“°Ð¢'WGFöâ&6·W'FâÒV’æ'WGFöâ‚.ÈJNÊ	RþÈªNØ©Î¹INÉŠB¥4ôâ»ÉxR"“°Ð¢&6·W'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâF6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢f–ÆRbÒ7F÷&vRæW‡÷'D&6·W†6†&7FW'2“°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.»ÉxRÉ˜Nº8Ã¢"²bævWDæÖR‚’ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚’“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÂRævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò’“°Ð¢'WGFöâ&W7F÷&T'FâÒV’æ'WGFöâ‚.ËYÎÈº»ÉxR»;^É¹"“°Ð¢&W7F÷&T'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢&ööÆVâö²Ò7F÷&vRç&W7F÷&TÆFW7D&6·W†6†&7FW'2“°Ð¢–b†ö²’°Ð¢&ööÆVâVWVU&VÆöFVBÒvVæW&F–öåVWVRç&VÆöDg&öÔF—6´–d–FÆR†æWrvVæW&F–öåVWVRäÆ—7FVæW"‚’°Ð¢V&Æ–2fö–B7F'FVB†–çB–æFW‚Â–çBF÷FÂ’²Ö–ä†æFÆW"ç÷7B‡&öw&W75öÆÆW"“²ÐÐ¢V&Æ–2fö–B6ö×ÆWFVB„&—FÖ–ÖvRÂ–çB–æFW‚’·ÐÐ¢V&Æ–2fö–Bf–ÆVB…7G&–ærÖW76vRÂ–çB–æFW‚’·ÐÐ¢Ò“°Ð¢Fö7BæÖ¶UFW‡B‡F†—2ÂVWVU&VÆöFV@Ð¢ò.Ë©ºjÞØKþÈJNÊ	Rþ¸È«‹É{B»;^É¹É˜Nº8Â Ð¢¢.Ë©ºjÞØKþÈJNÊ	R»;^É¹É˜Nº8Â+rÈºNÙh’ÊIÉÛ‚¸È«‹É{NÉØ¸ºNÉØÂÉ[È¹ÎÉéÉyÊÉªž¹
ž¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢ÒVÇ6R°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.»;^É¹ÙZ»ÉxRØÈÎÉÛÎÉÛBÉxnÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢ÐÐ¢Ò“°Ð¢'WGFöâF–t'FâÒV’æ'WGFöâ‚.ÊxN¸º‚ºjÎØúÎØ«‚¸+N»;N¸+N«‹Ž«	ÎÉÛŽÊ	^»;BÊ	ÎÉ›‚’"“°Ð¢F–t'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâF6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢f–ÆRbÒF–væ÷7F–746VçFW"æW‡÷'E6æ—F—¦VE&W÷'B‡F†—2“°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ºjÎØúÎØ«‚ÊÉêS¢"²bævWDæÖR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÂRævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò’“°Ð¢'WGFöâ6†&TF–t'FâÒV’æ'WGFöâ‚.ÊxN¸º‚ºjÎØúÎØ«‚«;^ÉÊ"“°Ð¢6†&TF–t'Fâç6WDöä6Æ–6´Æ—7FVæW"‡bÓâF6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢f–ÆRbÒF–væ÷7F–746VçFW"æW‡÷'E6æ—F—¦VE&W÷'B‡F†—2“°Ð¢'VäöåV•F‡&VB‚‚’Óâ°Ð¢G'’°Ð¢F–væ÷7F–746VçFW"ç6†&U6æ—F—¦VE&W÷'B‡F†—2Âb“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2ÂRævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢ÐÐ¢Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÂRævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò’“°Ð¢7F÷$6&BæFEf–Wr†6ÆVä'Fâ“°Ð¢7F÷$6&BæFEf–Wr†GW'Fâ“°Ð¢7F÷$6&BæFEf–Wr†&6·W'Fâ“°Ð¢7F÷$6&BæFEf–Wr‡&W7F÷&T'Fâ“°Ð¢7F÷$6&BæFEf–Wr†F–t'Fâ“°Ð¢7F÷$6&BæFEf–Wr‡6†&TF–t'Fâ“°Ð¢V’æ6&B†6öçFVçBÂ7F÷$6&B“°Ð¢ÐÐ Ð¢&—fFRfö–BVçVWVTvVæW&F–öâ„&—FÖ–æ—D&×Â&—FÖÖ6´&×Â&—FÖ7G&Ä&×Â7G&–ær7G&ÅG—RÂfÆöB7G&VæwF‚ÂfÆöB7G&Å7G&VæwF‚’°Ð¢VçVWVTvVæW&F–öâ†–æ—D&×ÂÖ6´&×Â7G&Ä&×Â7G&ÅG—RÂ7G&VæwF‚Â7G&Å7G&VæwF‚ÂçVÆÂÂçVÆÂÂçVÆÂ“°Ð¢ÐÐ Ð¢&—fFRfö–BVçVWVTvVæW&F–öâ„&—FÖ–æ—D&×Â&—FÖÖ6´&×Â&—FÖ7G&Ä&×Â7G&–ær7G&ÅG—RÂfÆöB7G&VæwF‚ÂfÆöB7G&Å7G&VæwF‚ÀÐ¢×VÇF”6öçG&öÅ&WVW7B×VÇF”6öçG&öÂ’°Ð¢VçVWVTvVæW&F–öâ†–æ—D&×ÂÖ6´&×Â7G&Ä&×Â7G&ÅG—RÂ7G&VæwF‚Â7G&Å7G&VæwF‚Â×VÇF”6öçG&öÂÀÐ¢7F—fUvV'Fööå&ö¦V7BÂ7F—fUvV'Fööå66VæT–æFW‚ãÒò66VæT–DB†7F—fUvV'Fööå&ö¦V7BÂ7F—fUvV'Fööå66VæT–æFW‚’¢çVÆÂ“°Ð¢ÐÐ Ð¢&—fFR7G&–ær66VæT–DB„f–ÆR&ö¦V7BÂ–çB–æFW‚’°Ð¢–b‡&ö¦V7BÓÒçVÆÂÇÂ–æFW‚Â’&WGW&âçVÆÃ°Ð¢G'’°Ð¢Æ—7CÅ&ö¦V7DÖævW"å66VæSâ66VæW2Ò&ö¦V7G2æÆöE66VæW2‡&ö¦V7B“°Ð¢&WGW&â–æFW‚Â66VæW2ç6—¦R‚’ò66VæW2ævWB†–æFW‚’æ–B¢çVÆÃ°Ð¢Ò6F6‚„W†6WF–öâ–væ÷&VB’°Ð¢&WGW&âçVÆÃ°Ð¢ÐÐ¢ÐÐ Ð¢&—fFRfö–BVçVWVTvVæW&F–öâ„&—FÖ–æ—D&×Â&—FÖÖ6´&×Â&—FÖ7G&Ä&×Â7G&–ær7G&ÅG—RÂfÆöB7G&VæwF‚ÂfÆöB7G&Å7G&VæwF‚ÀÐ¢×VÇF”6öçG&öÅ&WVW7B×VÇF”6öçG&öÂÂf–ÆRvV'Fööå&ö¦V7BÂ7G&–ærvV'Fööå66VæT–B’°Ð¢–b†—FFW$Væ&ÆVB’°Ð¢Æ—7CÄÆ÷&ÖævW"äÆ÷&VçG'“â7F—fTÆ÷&2ÒÆ÷&2æ7F—fTÆ÷&2‚“°Ð¢–b‚7F—fTÆ÷&2æ—4V×G’‚’ÇÂ7G&Ä&×ÒçVÆÂÇÂ–æ—D&×ÒçVÆÂÇÂ×VÇF”6öçG&öÂÒçVÆÂÇÂ&Vg2ævWD&ööÆVâ‚&†—&W2"ÂfÇ6R’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÙˆNÉêÂ•ÔFFW"«{Ž¹éŽÙHN¸©BÆõ$+t6öçG&öÄæWL+t†—&W2æf—Œ+t–Ös$–Ö~É˜ÙZŽ«¹‚È*ÎÉªžÙZÈ‰‚ÉxnÈ«^¸¸Ž¸ºBâÈJNÊ	^ÉØBº‹ÎÊÊÊ	^ÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢ÐÐ¢–b‚Væv–æU&VG’‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.¸JNÉÛNØ»»ˆÂÉyNÊxB‡7F&ÆRÖF–fgW6–öâæ7žÉÛBÉxn¸©B¾Éè^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢ÖöFVÄÖævW"äÖöFVÂÖöFVÂÒÖöFVÇ2æf–æB‡6VÆV7FVDÖöFVÂ“°Ð¢–b†ÖöFVÂÓÒçVÆÂÇÂÖöFVÂæ—4–ç7FÆÆVB‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.ºªŽ¸Û‚Ù™Nº›NÉyÈIÂÈJNË™Ž¹	ÂºªŽ¸ÛŽÉØBÈJØ9ÞÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢6†÷tÖöFVÅ7F÷&R‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢f÷"„Æ÷&ÖævW"äÆ÷&VçG'’VçG'’¢Æ÷&2æ7F—fTÆ÷&2‚’’°Ð¢–b‚Æ÷&ÖævW"æ—46ö×F–&ÆR†VçG'’æ&6†—FV7GW&RÂÖöFVÂæ&6†—FV7GW&R’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â$Æõ$Ù‹ŽÙ™ŽÈKÉŠNºYƒ¢"²VçG'’ææÖR²"‚"²VçG'’æ&6†—FV7GW&PÐ¢²"ž¸©BÈJØ9ÞÙYÂºªŽ¸Û‚‚"²ÖöFVÂæ&6†—FV7GW&R²"ž«;ÂÙZŽ«¹‚È*ÎÉªžÙZÈ‰‚ÉxnÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢ÐÐ¢7G&–ær&u&ö×BÒ&ö×D–çWBÒçVÆÂò&ö×D–çWBævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’¢&Vg2ævWE7G&–ær‚'&ö×B"Â""“°Ð¢–b‡&u&ö×Bæ—4V×G’‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÙHNØ«Žº[ÂÉè^º
^ÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢f–æÂÆ—7CÄÆ÷&ÖævW"äÆ÷&VçG'“â7F—fRÒÆ÷&2æ7F—fTÆ÷&2‚“°Ð¢f–æÂ7G&–æuµÒÆ÷&F‡2ÒæWr7G&–æu¶7F—fRç6—¦R‚•Ó°Ð¢f–æÂfÆöEµÒÆ÷&vV–v‡G2ÒæWrfÆöE¶7F—fRç6—¦R‚•Ó°Ð¢f–æÂ¦fçWF–ÂäÆ—7CÅ7G&–æsâG&–vvW%'G2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ð¢f÷"†–çB’Ò²’Â7F—fRç6—¦R‚“²’²²’°Ð¢Æ÷&ÖævW"äÆ÷&VçG'’RÒ7F—fRævWB†’“°Ð¢Æ÷&F‡5¶•ÒÒRæf–ÆRævWD'6öÇWFUF‚‚“°Ð¢Æ÷&vV–v‡G5¶•ÒÒRçvV–v‡C°Ð¢–b†RçG&–vvW%v÷&G2ÒçVÆÂbbRçG&–vvW%v÷&G2çG&–Ò‚’æ—4V×G’‚’’G&–vvW%'G2æFB†RçG&–vvW%v÷&G2çG&–Ò‚’“°Ð¢ÐÐ¢7G&–ærG&–vvW'2Ò7G&–æræ¦ö–â‚"Â"ÂG&–vvW%'G2“°Ð¢7G&–ærf–æÅ&ö×BÒG&–vvW'2æ—4V×G’‚’ò&u&ö×B¢&u&ö×B²"Â"²G&–vvW'3°Ð¢&ö×G2çW6„†—7F÷'’‡&u&ö×B“°Ð Ð¢–çBrÒ–çFVvW"‡v–GF„–çWBÂS"’Â‚Ò–çFVvW"††V–v‡D–çWBÂS"’Â2Ò–çFVvW"‡7FW4–çWBÂ#“°Ð¢–çB&F6‚Ò–çFVvW"†&F6„–çWBÂ’Â6Æ—6¶—Ò–çFVvW"†6Æ—6¶—–çWBÂ“°Ð¢fÆöB6frÒfÆöEfÂ†6ft–çWBÂrãb“°Ð¢Æöær6VVBÒÆöæufÂ‡6VVD–çWBÂÓÂ“°Ð¢–b‡rÂcBÇÂ‚ÂcBÇÂrâ#C‚ÇÂ‚â#C‚ÇÂrR‚ÒÇÂ‚R‚ÒÇÂ2ÂÇÂ2â#’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.Ù[NÈ8¸øBƒŽÉÙ‚»È‰‚žÉ˜7FW2ƒã#žº[ÂÙ™^ÉÛŽÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢–b‚fÆöBæ—4f–æ—FR†6fr’ÇÂ6frÂÇÂ6frâ3ÇÂ&F6‚ÂÇÂ&F6‚â‚ÇÂ6Æ—6¶—ÂÇÂ6Æ—6¶—â"’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â$4drã3Â&F6‚ã‚Â4Ä•6¶—ã"»)NÉÈNº[ÂÙ™^ÉÛŽÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢f–æÂ7G&–ær¦ö%6×ÆW"Ò6VÆV7FVE6×ÆW"Â¦ö%66†VGVÆW"Ò6VÆV7FVE66†VGVÆW#°Ð¢f–æÂ7G&–ærF&vWE&ö¦V7EF‚ÒvV'Fööå&ö¦V7BÓÒçVÆÂò""¢vV'Fööå&ö¦V7BævWD'6öÇWFUF‚‚“°Ð¢f–æÂ7G&–ærF&vWE66VæT–BÒvV'Fööå66VæT–BÓÒçVÆÂò""¢vV'Fööå66VæT–C°Ð¢–b‡6VVBãÒ’&Vg2æVF—B‚’çWDÆöær‚&Æ7E÷6VVB"Â6VVB’æÇ’‚“°Ð Ð¢W&f÷&Öæ6TÖöæ—F÷"å6æ6†÷BW&bÒW&f÷&Öæ6TÖöæ—F÷"æ6GW&R‡F†—2“°Ð¢7G&–ær¦ö%V–BÒUT”Bç&æFöÕUT”B‚’çFõ7G&–ær‚“°Ð¢ÖöFVÄÖævW"äÖöFVÂfTÖöFVÂÒ6VÆV7FVEfRæ—4V×G’‚’òçVÆÂ¢ÖöFVÇ2æf–æB‡6VÆV7FVEfR“°Ð¢f–æÂ&ööÆVâW6UgVÆ¶âÒ&Vg2ævWD&ööÆVâ‚'W6U÷gVÆ¶â"ÂG'VR“°Ð¢f–æÂ&ööÆVâ7TfÆÆ&6²Ò&Vg2ævWD&ööÆVâ‚&7UöfÆÆ&6²"ÂG'VR“°Ð¢f–æÂ&ööÆVâfUF–Æ–ærÒ&Vg2ævWD&ööÆVâ‚&Æ÷uöÖVÕöÖöFR"ÂW&bç&V6öÖÖVæDÆ÷tÖVÔÖöFR“°Ð¢f–æÂ&ööÆVâF—&V7D6öçbÒ&Vg2ævWD&ööÆVâ‚&F—&V7Eö6öçb"ÂfÇ6R“°Ð¢f–æÂ&ööÆVâ†—&W2Ò&Vg2ævWD&ööÆVâ‚&†—&W2"ÂfÇ6R“°Ð¢f–æÂ7G&–æræVu&ö×BÒæVvF—fT–çWBÒçVÆÂòæVvF—fT–çWBævWEFW‡B‚’çFõ7G&–ær‚’¢&Vg2ævWE7G&–ær‚&æVvF—fR"Â""“°Ð¢f–æÂf–ÆRfTf–ÆRÒfTÖöFVÂÒçVÆÂbbfTÖöFVÂæ—4–ç7FÆÆVB‚’òfTÖöFVÂæf–ÆR¢çVÆÃ°Ð¢f–æÂf–ÆRÖöFVÄf–ÆRÒÖöFVÂæf–ÆS°Ð¢ÖöFVÄÖævW"äÖöFVÂ—ÖöFVÂÒçVÆÃ°Ð¢ÖöFVÄÖævW"äÖöFVÂVæ6öFW$ÖöFVÂÒçVÆÃ°Ð¢–b†—FFW$Væ&ÆVB’°Ð¢f÷"„ÖöFVÄÖævW"äÖöFVÂ6æF–FFR¢ÖöFVÇ2æÆ—7D'•G—R„ÖöFVÄÖævW"ä76WEG—Rä•ôDDU"’’°Ð¢–b†6æF–FFRæ—4–ç7FÆÆVB‚’’²—ÖöFVÂÒ6æF–FFS²'&V³²ÐÐ¢ÐÐ¢f÷"„ÖöFVÄÖævW"äÖöFVÂ6æF–FFR¢ÖöFVÇ2æÆ—7D'•G—R„ÖöFVÄÖævW"ä76WEG—Rä”ÔtUôTä4ôDU"’’°Ð¢–b†6æF–FFRæ—4–ç7FÆÆVB‚’’²Væ6öFW$ÖöFVÂÒ6æF–FFS²'&V³²ÐÐ¢ÐÐ¢–b†—ÖöFVÂÓÒçVÆÂÇÂVæ6öFW$ÖöFVÂÓÒçVÆÂÇÂ—FFW%&VfW&Væ6Tf–ÆRÓÒçVÆÂÇÂ—FFW%&VfW&Væ6Tf–ÆRæ—4f–ÆR‚’’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â$•ÔFFW"ºªŽ¸ÛŒ+~ÉÛNºûŽÊxÉÛŽËÙN¸ÙL+~ËŽÊÉÛNºûŽÊxº[ÂºªŽ¹ÊH»˜NÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢&WGW&ã°Ð¢ÐÐ¢ÐÐ¢f–æÂf–ÆRf–æÄ—ÖöFVÂÒ—ÖöFVÂÒçVÆÂò—ÖöFVÂæf–ÆR¢çVÆÃ°Ð¢f–æÂf–ÆRf–æÄVæ6öFW$f–ÆRÒVæ6öFW$ÖöFVÂÒçVÆÂòVæ6öFW$ÖöFVÂæf–ÆR¢çVÆÃ°Ð¢f–æÂÖöFVÄÖævW"äÖöFVÂf–æÄ—ÖöFVÅ&V6÷&BÒ—ÖöFVÃ°Ð¢f–æÂÖöFVÄÖævW"äÖöFVÂf–æÄVæ6öFW$ÖöFVÅ&V6÷&BÒVæ6öFW$ÖöFVÃ°Ð¢f–æÂÖöFVÄÖævW"äÖöFVÂf–æÅfTÖöFVÅ&V6÷&BÒfTÖöFVÃ°Ð¢f–æÂf–ÆRf–æÄ—&VfW&Væ6RÒ—FFW$Væ&ÆVBò—FFW%&VfW&Væ6Tf–ÆR¢çVÆÃ°Ð¢f–æÂ¦fçWF–Âä'&”Æ—7CÄf–ÆSâf–æÄ—&VfW&Væ6W2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ€Ð¢—FFW$Væ&ÆVBò—FFW%&VfW&Væ6Tf–ÆW2¢¦fçWF–Âä6öÆÆV7F–öç2æV×G”Æ—7B‚’“°Ð¢f–æÂ7G&–æuµÒf–æÄ—&VfW&Væ6U&öÆW2Ò&VfW&Væ6U&öÆW4f÷$f–ÆW2€Ð¢f–æÄ—&VfW&Væ6W2çFô'&’†æWrf–ÆU³Ò’“°Ð¢f–ÆR6öçG&öÄæWDf–ÆRÒçVÆÃ°Ð¢ÖöFVÄÖævW"äÖöFVÂ6VÆV7FVD6öçG&öÄÖöFVÂÒçVÆÃ°Ð¢–b†7G&Ä&×ÒçVÆÂbb7G&ÅG—RÒçVÆÂbb&æöæR"æWVÇ4–væ÷&T66R†7G&ÅG—R’’°Ð¢ÖöFVÄÖævW"äÖöFVÂ6VÆV7FVD6öçG&öÂÒ6öçG&öÄæWDÖöFVÅ6VÆV7F÷"æf–æB€Ð¢ÖöFVÇ2æÆ—7D'•G—R„ÖöFVÄÖævW"ä76WEG—Rä4ôåE$ôÄäUB’Â7G&ÅG—R“°Ð¢–b‡6VÆV7FVD6öçG&öÂÒçVÆÂ’°Ð¢6VÆV7FVD6öçG&öÄÖöFVÂÒ6VÆV7FVD6öçG&öÃ°Ð¢6öçG&öÄæWDf–ÆRÒ6VÆV7FVD6öçG&öÂæf–ÆS°Ð¢ÐÐ¢–b†6öçG&öÄæWDf–ÆRÓÒçVÆÂ’°Ð¢f–æÂ7G&–ær&WVW7FVD6öçG&öÂÒ7G&ÅG—S°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÀÐ¢$6öçG&öÄæWB"²&WVW7FVD6öçG&öÂ².É˜ÉÛÎË™ŽÙYŽ¸©BºªŽ¸ÛŽÉØBº‹ÎÊÈJNË™ŽÙYŽÈKŽÉ©Bâ¸ºNº[‚Ê(^ºYŽÉÙ‚ºªŽ¸ÛŽºÂ¸ÈË+NÙYŽÊxÉX®È«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢–b†vVæW&FT'FâÒçVÆÂ’vVæW&FT'Fâç6WDVæ&ÆVB‡G'VR“°Ð¢–b†6æ6VÄ'FâÒçVÆÂ’6æ6VÄ'Fâç6WEf—6–&–Æ—G’…f–WrätôäR“°Ð¢&WGW&ã°Ð¢ÐÐ¢ÐÐ¢f–æÂf–ÆRf–æÄ6öçG&öÄæWDf–ÆRÒ6öçG&öÄæWDf–ÆS°Ð¢f–æÂÖöFVÄÖævW"äÖöFVÂf–æÄ6öçG&öÄÖöFVÂÒ6VÆV7FVD6öçG&öÄÖöFVÃ°Ð¢f–æÂ×VÇF”6öçG&öÅ&WVW7B&WVW7FVD×VÇF”6öçG&öÂÒ×VÇF”6öçG&öÃ°Ð¢f–æÂf–ÆRf–æÅ6–ævÆT6öçG&öÅ6÷W&6RÒvVæW&F–öä6öçG&öÄæWE&VfW&Væ6Tf–ÆS°Ð¢f–æÂÖöFVÄÖævW"äÖöFVÅµÒ6VÆV7FVD×VÇF”6öçG&öÄÖöFVÇ2ÒæWrÖöFVÄÖævW"äÖöFVÅ·&WVW7FVD×VÇF”6öçG&öÂÓÒçVÆÀÐ¢ÇÂ&WVW7FVD×VÇF”6öçG&öÂçG—W2ÓÒçVÆÂò¢&WVW7FVD×VÇF”6öçG&öÂçG—W2æÆVæwF…Ó°Ð¢–b‡&WVW7FVD×VÇF”6öçG&öÂÒçVÆÂ’°Ð¢–b‡&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2ÓÒçVÆÂÇÂ&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2æÆVæwF‚Â Ð¢ÇÂ&WVW7FVD×VÇF”6öçG&öÂçG—W2ÓÒçVÆÂÇÂ&WVW7FVD×VÇF”6öçG&öÂçG—W2æÆVæwF‚Ò&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2æÆVæwF‚’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.¸ºNÊI6öçG&öÄæWBÉè^º
R«ZÎÈKÉÛBÉŠÎ»	Nº[NÊxÉX®È«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢f–ÆUµÒ6VÆV7FVDÖöFVÇ2ÒæWrf–ÆU·&WVW7FVD×VÇF”6öçG&öÂçG—W2æÆVæwF…Ó°Ð¢f÷"†–çB’Ò²’Â6VÆV7FVDÖöFVÇ2æÆVæwFƒ²’²²’°Ð¢ÖöFVÄÖævW"äÖöFVÂ6VÆV7FVBÒ6öçG&öÄæWDÖöFVÅ6VÆV7F÷"æf–æB€Ð¢ÖöFVÇ2æÆ—7D'•G—R„ÖöFVÄÖævW"ä76WEG—Rä4ôåE$ôÄäUB’Â&WVW7FVD×VÇF”6öçG&öÂçG—W5¶•Ò“°Ð¢–b‡6VÆV7FVBÓÒçVÆÂ’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â$6öçG&öÄæWB"²&WVW7FVD×VÇF”6öçG&öÂçG—W5¶•Ò²"ºªŽ¸ÛŽÉØBº‹ÎÊÈJNË™ŽÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢6VÆV7FVD×VÇF”6öçG&öÄÖöFVÇ5¶•ÒÒ6VÆV7FVC°Ð¢6VÆV7FVDÖöFVÇ5¶•ÒÒ6VÆV7FVBæf–ÆS°Ð¢ÐÐ¢&WVW7FVD×VÇF”6öçG&öÂæÖöFVÇ2Ò6VÆV7FVDÖöFVÇ3°Ð¢ÐÐ Ð¢–b†vVæW&FT'FâÒçVÆÂ’vVæW&FT'Fâç6WDVæ&ÆVB†fÇ6R“°Ð¢–b†6æ6VÄ'FâÒçVÆÂ’6æ6VÄ'Fâç6WEf—6–&–Æ—G’…f–Wråd•4”$ÄR“°Ð¢–b†vVå7FGW5f–WrÒçVÆÂ’vVå7FGW5f–Wrç6WEFW‡B‚.¸È«‹É{BËiN«ÊH»˜BÊIâââ"“°Ð Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢7G&–ær–çFVw&—G”W'&÷"Ò–ç7V7DvVæW&F–öä76WG2†ÖöFVÂÂf–æÅfTÖöFVÅ&V6÷&BÂf–æÄ6öçG&öÄÖöFVÂÀÐ¢f–æÄ—ÖöFVÅ&V6÷&BÂf–æÄVæ6öFW$ÖöFVÅ&V6÷&BÂ6VÆV7FVD×VÇF”6öçG&öÄÖöFVÇ2“°Ð¢–b†–çFVw&—G”W'&÷"ÒçVÆÂ’°Ð¢f–ÄvVæW&F–öå&W&F–öâ†–çFVw&—G”W'&÷"“°Ð¢&WGW&ã°Ð¢ÐÐ¢f–ÆR–æ—Df–ÆRÒ6fUFV×&—FÖ†–æ—D&×Â'F×ö–æ—Eò"²¦ö%V–B²"çær"“°Ð¢f–ÆRÖ6´f–ÆRÒ6fUFV×&—FÖ†Ö6´&×Â'F×öÖ6µò"²¦ö%V–B²"çær"“°Ð¢f–ÆR7G&Äf–ÆRÒ6fUFV×&—FÖ†7G&Ä&×Â'F×ö7G&Åò"²¦ö%V–B²"çær"“°Ð¢f–ÆR—&VfW&Væ6Tf–ÆRÒf–æÄ—&VfW&Væ6RÓÒçVÆÂòçVÆÂ¢6fUFV×&—FÖ€Ð¢æG&ö–Bæw&†–72ä&—FÖf7F÷'’æFV6öFTf–ÆR†f–æÄ—&VfW&Væ6RævWD'6öÇWFUF‚‚’’Â'F×ö—ò"²¦ö%V–B²"çær"“°Ð Ð¢vVæW&F–öåVWVRä¦ö"¦ö"ÒæWrvVæW&F–öåVWVRä¦ö"€Ð¢¦ö%V–BÂÖöFVÄf–ÆRÂfTf–ÆRÀÐ¢f–æÄ6öçG&öÄæWDf–ÆRÂf–æÄ—ÖöFVÂÂf–æÄVæ6öFW$f–ÆRÀÐ¢Æ÷&F‡2ÂÆ÷&vV–v‡G2Âf–æÅ&ö×BÂæVu&ö×BÀÐ¢rÂ‚Â2Â6frÂ6VVBÂ&F6‚Â6Æ—6¶—ÂW&bç&V6öÖÖVæFVEF‡&VG2ÀÐ¢¦ö%6×ÆW"Â¦ö%66†VGVÆW"ÀÐ¢W6UgVÆ¶âÂ7TfÆÆ&6²ÂG'VRÂG'VRÂfUF–Æ–ærÂF—&V7D6öçbÀÐ¢†—&W2ÂãVbÂÂãVbÂ&ÆFVçB"ÀÐ¢–æ—Df–ÆRÂÖ6´f–ÆRÂ7G&VæwF‚Â7G&Äf–ÆRÂ7G&ÅG—RÂ7G&Å7G&VæwF‚ÀÐ¢—&VfW&Væ6Tf–ÆRÂ—FFW%7G&VæwF‚Â7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’“°Ð¢¦ö"çvV'Fööå&ö¦V7EF‚ÒF&vWE&ö¦V7EFƒ°Ð¢¦ö"çvV'Fööå66VæT–BÒF&vWE66VæT–C°Ð¢¦ö"æ—FFW%&VfW&Væ6U&öÆW2Òf–æÄ—&VfW&Væ6U&öÆW2æ6ÆöæR‚“°Ð¢¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2Òf–æÄ—&VfW&Væ6W2çFô'&’†æWrf–ÆU³Ò“°Ð¢–b‡&WVW7FVD×VÇF”6öçG&öÂÒçVÆÂ’°Ð¢¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2Ò&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2æ6ÆöæR‚“°Ð¢ÒVÇ6R–b†f–æÅ6–ævÆT6öçG&öÅ6÷W&6RÒçVÆÂbbf–æÅ6–ævÆT6öçG&öÅ6÷W&6Ræ—4f–ÆR‚’’°Ð¢¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2ÒæWrf–ÆUµ×¶f–æÅ6–ævÆT6öçG&öÅ6÷W&6WÓ°Ð¢ÐÐ¢–b‡&WVW7FVD×VÇF”6öçG&öÂÒçVÆÂ’°Ð¢f–ÆUµÒ6öçG&öÄ–çWG3°Ð¢G'’°Ð¢6öçG&öÄ–çWG2Ò&W&T×VÇF”6öçG&öÄf–ÆW2‡&WVW7FVD×VÇF”6öçG&öÂç6÷W&6W2Â&WVW7FVD×VÇF”6öçG&öÂçG—W2Â¦ö%V–B“°Ð¢Ò6F6‚„”ôW†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.¸ºNÊI6öçG&öÄæWBÊNË)ŽºjÂÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢&WGW&ã°Ð¢ÐÐ¢¦ö"æ6öçG&öÄæWDf–ÆW2Ò&WVW7FVD×VÇF”6öçG&öÂæÖöFVÇ3°Ð¢¦ö"æ6öçG&öÄ–ÖvTf–ÆW2Ò6öçG&öÄ–çWG3°Ð¢¦ö"æ6öçG&öÅG—W2Ò&WVW7FVD×VÇF”6öçG&öÂçG—W2æ6ÆöæR‚“°Ð¢¦ö"æ6öçG&öÅ7G&VæwF‡2ÒæWrfÆöE¶6öçG&öÄ–çWG2æÆVæwF…Ó°Ð¢f÷"†–çB’Ò²’Â6öçG&öÄ–çWG2æÆVæwFƒ²’²²’¦ö"æ6öçG&öÅ7G&VæwF‡5¶•ÒÒã†c°Ð¢ÐÐ¢–b†f–æÄ—&VfW&Væ6W2ç6—¦R‚’â’°Ð¢¦fçWF–Âä'&”Æ—7CÄf–ÆSâ6÷–VBÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ð¢f÷"†–çB’Ò²’Âf–æÄ—&VfW&Væ6W2ç6—¦R‚“²’²²’°Ð¢&—FÖ"Ò&—FÖf7F÷'’æFV6öFTf–ÆR†f–æÄ—&VfW&Væ6W2ævWB†’’ævWD'6öÇWFUF‚‚’“°Ð¢f–ÆRbÒ6fUFV×&—FÖ†"Â'F×ö—ò"²¦ö%V–B²%ò"²’²"çær"“°Ð¢–b†"ÒçVÆÂbb"æ—5&V7–6ÆVB‚’’"ç&V7–6ÆR‚“°Ð¢–b†bÒçVÆÂ’6÷–VBæFB†b“°Ð¢ÐÐ¢¦ö"æ—FFW$–ÖvTf–ÆW2Ò6÷–VBçFô'&’†æWrf–ÆU³Ò“°Ð¢Vç7W&T—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ð¢¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2Ò—FFW%&VfW&Væ6U7G&VæwF‡2æ6ÆöæR‚“°Ð¢ÐÐ Ð¢'VäöåV•F‡&VB‚‚’Óâ°Ð¢–b†vVå7FGW5f–WrÒçVÆÂ’vVå7FGW5f–Wrç6WEFW‡B‚.¸È«‹É{BËiN«¹
‚+r¸*ŽÉØÉéÉxR"²†vVæW&F–öåVWVRçVæF–æt6÷VçB‚’²’“°Ð¢Ò“°Ð¢vVæW&F–öäf÷&Vw&÷VæE6W'f–6Rç7F'D–dæVVFVB‡F†—2Â.È9ÞÈKÊI¢"²&u&ö×B“°Ð¢vVæW&F–öåVWVRç7V&Ö—B†¦ö"ÂæWrvVæW&F–öåVWVRäÆ—7FVæW"‚’°Ð¢V&Æ–2fö–B7F'FVB†–çB–æFW‚Â–çBF÷FÂ’²Ö–ä†æFÆW"ç÷7B‡&öw&W75öÆÆW"“²ÐÐ¢V&Æ–2fö–B6ö×ÆWFVB„&—FÖ–ÖvRÂ–çB–æFW‚’·ÐÐ¢V&Æ–2fö–Bf–ÆVB…7G&–ærÖW76vRÂ–çB–æFW‚’·ÐÐ¢Ò“°Ð¢Ò“°Ð¢ÐÐ Ð¢&—fFRfö–BVçVWVT&—FÖVF—B„&—FÖ–æ—BÂ&—FÖÖ6²Â&—FÖ7G&ÂÂ7G&–ær7G&ÅG—RÂfÆöBFVæö—6R’°Ð¢VF—E6÷W&6T&—FÖÒ–æ—C°Ð¢VçVWVTvVæW&F–öâ†–æ—BÂÖ6²Â7G&ÂÂ7G&ÅG—RÂFVæö—6RÂã†b“°Ð¢ÐÐ Ð¢ò¢¢W&f÷&×2÷FVçF–ÆÇ’W‡Vç6—fRÖöFVÂ†6†–æröfbF†RT’F‡&VB&Vf÷&RVWVR7V&Ö—76–öââ¢ðÐ¢&—fFR7G&–ær–ç7V7DvVæW&F–öä76WG2„ÖöFVÄÖævW"äÖöFVÂ6†V6·ö–çBÂÖöFVÄÖævW"äÖöFVÂfRÀÐ¢ÖöFVÄÖævW"äÖöFVÂ6öçG&öÄæWBÂÖöFVÄÖævW"äÖöFVÂ—FFW"ÀÐ¢ÖöFVÄÖævW"äÖöFVÂ–ÖvTVæ6öFW"ÀÐ¢ÖöFVÄÖævW"äÖöFVÅµÒ×VÇF”6öçG&öÄæWG2’°Ð¢ÖöFVÄÖævW"äÖöFVÅµÒ76WG2Ò¶6†V6·ö–çBÂfRÂ6öçG&öÄæWBÂ—FFW"Â–ÖvTVæ6öFW'Ó°Ð¢7G&–æuµÒÆ&VÇ2Ò².«‹»;‚ºªŽ¸Û‚"Â%dR"Â$6öçG&öÄæWB"Â$•ÔFFW""Â.ÉÛNºûŽÊxÉÛŽËÙN¸ÙB'Ó°Ð¢f÷"†–çB’Ò²’Â76WG2æÆVæwFƒ²’²²’°Ð¢7G&–ærW'&÷"Ò–ç7V7DvVæW&F–öä76WB†76WG5¶•ÒÂÆ&VÇ5¶•Ò“°Ð¢–b†W'&÷"ÒçVÆÂ’&WGW&âW'&÷#°Ð¢ÐÐ¢–b†×VÇF”6öçG&öÄæWG2ÒçVÆÂ’°Ð¢f÷"†–çB’Ò²’Â×VÇF”6öçG&öÄæWG2æÆVæwFƒ²’²²’°Ð¢7G&–ærW'&÷"Ò–ç7V7DvVæW&F–öä76WB†×VÇF”6öçG&öÄæWG5¶•ÒÂ.¸ºNÊI6öçG&öÄæWB"²’“°Ð¢–b†W'&÷"ÒçVÆÂ’&WGW&âW'&÷#°Ð¢ÐÐ¢ÐÐ¢&WGW&âçVÆÃ°Ð¢ÐÐ Ð¢&—fFR7G&–ær–ç7V7DvVæW&F–öä76WB„ÖöFVÄÖævW"äÖöFVÂ76WBÂ7G&–ærÆ&VÂ’°Ð¢–b†76WBÓÒçVÆÂ’&WGW&âçVÆÃ°Ð¢ÖöFVÄÖævW"äÖöFVÅ7FGW27FGW2ÒÖöFVÇ2æ–ç7V7B†76WB“°Ð¢–b‡7FGW2ÒÖöFVÄÖævW"äÖöFVÅ7FGW2å$TE’’°Ð¢&WGW&âÆ&VÂ²"«(ÊiÒÈºNØÊƒ¢"²ÖöFVÄÖævW"ç7FGW4Æ&VÂ‡7FGW2“°Ð¢ÐÐ¢&WGW&âçVÆÃ°Ð¢ÐÐ Ð¢&—fFRfö–Bf–ÄvVæW&F–öå&W&F–öâ…7G&–ærÖW76vR’°Ð¢'VäöåV•F‡&VB‚‚’Óâ°Ð¢–b†vVå7FGW5f–WrÒçVÆÂ’vVå7FGW5f–Wrç6WEFW‡B‚.ÊH»˜BÈºNØÊƒ¢"²ÖW76vR“°Ð¢–b†vVæW&FT'FâÒçVÆÂ’vVæW&FT'Fâç6WDVæ&ÆVB‡G'VR“°Ð¢–b†6æ6VÄ'FâÒçVÆÂ’6æ6VÄ'Fâç6WEf—6–&–Æ—G’…f–WrätôäR“°Ð¢Fö7BæÖ¶UFW‡B‡F†—2ÂÖW76vRÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢Ò“°Ð¢ÐÐ Ð¢&—fFRf–ÆR6fUFV×&—FÖ„&—FÖ"Â7G&–æræÖR’°Ð¢–b†"ÓÒçVÆÂ’&WGW&âçVÆÃ°Ð¢f–ÆRbÒæWrf–ÆR†vWD66†TF—"‚’ÂæÖR“°Ð¢–ÖvTVF—E&ö6W76÷"ç6fUæuv—F„ÖWFFF†"ÂbÂçVÆÂÂçVÆÂ“°Ð¢&WGW&âc°Ð¢ÐÐ Ð¢&—fFRf–ÆUµÒ&W&T×VÇF”6öçG&öÄf–ÆW2„f–ÆUµÒ6÷W&6W2Â7G&–æuµÒG—W2Â7G&–ær¦ö%V–B’F‡&÷w2”ôW†6WF–öâ°Ð¢–b‡6÷W&6W2ÓÒçVÆÂÇÂG—W2ÓÒçVÆÂÇÂ6÷W&6W2æÆVæwF‚ÒG—W2æÆVæwF‚ÇÂ6÷W&6W2æÆVæwF‚Â"’°Ð¢F‡&÷ræWr”ôW†6WF–öâ‚.¸ºNÊI6öçG&öÄæWBÉè^º
^ÉÛBÉŠÎ»	Nº[NÊxÉX®È«^¸¸Ž¸ºB"“°Ð¢ÐÐ¢f–ÆUµÒ÷WBÒæWrf–ÆU·6÷W&6W2æÆVæwF…Ó°Ð¢G'’°Ð¢f÷"†–çB’Ò²’Â6÷W&6W2æÆVæwFƒ²’²²’°Ð¢–b‡6÷W&6W5¶•ÒÓÒçVÆÂÇÂ6÷W&6W5¶•Òæ—4f–ÆR‚’’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûŽÊx«ÉxnÈ«^¸¸Ž¸ºC¢"²’“°Ð¢&—FÖ6÷W&6RÒ&—FÖf7F÷'’æFV6öFTf–ÆR‡6÷W&6W5¶•ÒævWD'6öÇWFUF‚‚’“°Ð¢–b‡6÷W&6RÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûŽÊxº[ÂÉÛÞÉØBÈ‰‚ÉxnÈ«^¸¸Ž¸ºC¢"²’“°Ð¢G'’°Ð¢&—FÖ6öçG&öÂÒ–ÖvTVF—E&ö6W76÷"æ6öçG&öÅ&Wf–Wr‡6÷W&6RÂG—W5¶•Ò“°Ð¢÷WE¶•ÒÒ6fUFV×&—FÖ†6öçG&öÂÂ'F×ö7G&Åò"²¦ö%V–B²%ò"²’²"çær"“°Ð¢–b†6öçG&öÂÒ6÷W&6Rbb6öçG&öÂæ—5&V7–6ÆVB‚’’6öçG&öÂç&V7–6ÆR‚“°Ð¢Òf–æÆÇ’°Ð¢–b‚6÷W&6Ræ—5&V7–6ÆVB‚’’6÷W&6Rç&V7–6ÆR‚“°Ð¢ÐÐ¢–b†÷WE¶•ÒÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûŽÊxÊNË)ŽºjÎÉyÈºNØÊŽÙhŽÈ«^¸¸Ž¸ºC¢"²’“°Ð¢ÐÐ¢&WGW&â÷WC°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢f÷"„f–ÆRb¢÷WB’–b†bÒçVÆÂ’bæFVÆWFR‚“°Ð¢–b†R–ç7Fæ6Vöb”ôW†6WF–öâ’F‡&÷r„”ôW†6WF–öâ’S°Ð¢F‡&÷ræWr”ôW†6WF–öâ‚.¸ºNÊI6öçG&öÄæWBÊNË)ŽºjÂÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂR“°Ð¢ÐÐ¢ÐÐ Ð¢&—fFRf–ÆR6fTvVæW&FVEær„vVæW&F–öåVWVRä¦ö"¦ö"Â&—FÖ"Â7G&–ærvVä–æfòÂ–çB–G‚’°Ð¢f–ÆRF&vWBÒæWrf–ÆR†vÆÆW'•&WòæF—&V7F÷'’‚’Â$Æö6Ä6çf5ò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²%ò"²–G‚²"çær"“°Ð¢¥4ôäö&¦V7BÖWFÒæWr¥4ôäö&¦V7B‚“°Ð¢G'’°Ð¢ÖWFçWB‚'&ö×B"Â¦ö"ç&ö×B“°Ð¢ÖWFçWB‚&æVvF—fR"Â¦ö"ææVvF—fR“°Ð¢ÖWFçWB‚&ÖöFVÂ"Â¦ö"æÖöFVÂÒçVÆÂò¦ö"æÖöFVÂævWDæÖR‚’¢""“°Ð¢–b†¦ö"æÖöFVÂÒçVÆÂ’°Ð¢f÷"„ÖöFVÄÖævW"äÖöFVÂ6æF–FFR¢ÖöFVÇ2æÆ—7B‚’’°Ð¢–b†¦ö"æÖöFVÂæWVÇ2†6æF–FFRæf–ÆR’’²ÖWFçWB‚&ÖöFVÅö–B"Â6æF–FFRæ–B“²'&V³²ÐÐ¢ÐÐ¢ÐÐ¢ÖWFçWB‚'7FW2"Â¦ö"ç7FW2“°Ð¢ÖWFçWB‚&6fr"Â¦ö"æ6fr“°Ð¢ÖWFçWB‚'6VVB"Â¦ö"ç6VVB“°Ð¢ÖWFçWB‚'v–GF‚"Â¦ö"çv–GF‚“°Ð¢ÖWFçWB‚&†V–v‡B"Â¦ö"æ†V–v‡B“°Ð¢ÖWFçWB‚&&F6‚"Â¦ö"æ&F6„6÷VçB“°Ð¢ÖWFçWB‚&6Æ—÷6¶—"Â¦ö"æ6Æ—6¶—“°Ð¢ÖWFçWB‚'6×ÆW""Â¦ö"ç6×ÆW"“°Ð¢ÖWFçWB‚'66†VGVÆW""Â¦ö"ç66†VGVÆW"“°Ð¢ÖWFçWB‚&†—&W2"Â¦ö"æ†—&W4Væ&ÆVB“°Ð¢ÖWFçWB‚&6öçG&öÅ÷G—R"Â¦ö"æ6öçG&öÅG—RÓÒçVÆÂò&æöæR"¢¦ö"æ6öçG&öÅG—R“°Ð¢ÖWFçWB‚&6öçG&öÅ÷7G&VæwF‚"Â¦ö"æ6öçG&öÅ7G&VæwF‚“°Ð¢–b†¦ö"æ—FFW"ÒçVÆÂ’°Ð¢ÖWFçWB‚&—öFFW%÷&VfW&Væ6U÷&öÆR"Â6VÆV7FVE&VfW&Væ6U&öÆRææÖR‚’“°Ð¢÷&ræ§6öâä¥4ôä'&’&öÆW2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢–b†¦ö"æ—FFW%&VfW&Væ6U&öÆW2ÒçVÆÂ’°Ð¢f÷"…7G&–ær&öÆR¢¦ö"æ—FFW%&VfW&Væ6U&öÆW2’&öÆW2çWB‡&öÆRÓÒçVÆÂò$4„$5DU""¢&öÆR“°Ð¢ÐÐ¢ÖWFçWB‚&—öFFW%÷&VfW&Væ6U÷&öÆW2"Â&öÆW2“°Ð¢ÐÐ¢–b†¦ö"æ6öçG&öÄæWDf–ÆW2ÒçVÆÂbb¦ö"æ6öçG&öÄæWDf–ÆW2æÆVæwF‚â’°Ð¢÷&ræ§6öâä¥4ôä'&’6öçG&öÄÖöFVÇ2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢÷&ræ§6öâä¥4ôä'&’6öçG&öÄ–ÖvW2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢÷&ræ§6öâä¥4ôä'&’6öçG&öÅG—W2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢÷&ræ§6öâä¥4ôä'&’6öçG&öÅ7G&VæwF‡2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢f÷"†–çB’Ò²’Â¦ö"æ6öçG&öÄæWDf–ÆW2æÆVæwFƒ²’²²’°Ð¢f–ÆRÖöFVÂÒ¦ö"æ6öçG&öÄæWDf–ÆW5¶•Ó°Ð¢f–ÆR–ÖvRÒ¦ö"æ6öçG&öÄ–ÖvTf–ÆW2ÒçVÆÂbb’Â¦ö"æ6öçG&öÄ–ÖvTf–ÆW2æÆVæwF€Ð¢ò¦ö"æ6öçG&öÄ–ÖvTf–ÆW5¶•Ò¢çVÆÃ°Ð¢7G&–ærG—RÒ¦ö"æ6öçG&öÅG—W2ÒçVÆÂbb’Â¦ö"æ6öçG&öÅG—W2æÆVæwF€Ð¢ò¦ö"æ6öçG&öÅG—W5¶•Ò¢&6æç’#°Ð¢fÆöB7G&VæwF‚Ò¦ö"æ6öçG&öÅ7G&VæwF‡2ÒçVÆÂbb’Â¦ö"æ6öçG&öÅ7G&VæwF‡2æÆVæwF€Ð¢ò¦ö"æ6öçG&öÅ7G&VæwF‡5¶•Ò¢ã†c°Ð¢6öçG&öÄÖöFVÇ2çWB†ÖöFVÂÓÒçVÆÂò""¢ÖöFVÂævWD'6öÇWFUF‚‚’“°Ð¢6öçG&öÄ–ÖvW2çWB†–ÖvRÓÒçVÆÂò""¢–ÖvRævWD'6öÇWFUF‚‚’“°Ð¢6öçG&öÅG—W2çWB‡G—RÓÒçVÆÂò&6æç’"¢G—R“°Ð¢6öçG&öÅ7G&VæwF‡2çWB„ÖF‚æÖ‚ƒbÂÖF‚æÖ–âƒ&bÂ7G&VæwF‚’’“°Ð¢ÐÐ¢ÖWFçWB‚&6öçG&öÆæWEöÖöFVÇ2"Â6öçG&öÄÖöFVÇ2“°Ð¢ÖWFçWB‚&6öçG&öÆæWEö–ÖvW2"Â6öçG&öÄ–ÖvW2“°Ð¢ÖWFçWB‚&6öçG&öÆæWE÷G—W2"Â6öçG&öÅG—W2“°Ð¢ÖWFçWB‚&6öçG&öÆæWE÷7G&VæwF‡2"Â6öçG&öÅ7G&VæwF‡2“°Ð¢ÐÐ¢–b†¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2ÒçVÆÂbb¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2æÆVæwF‚â’°Ð¢÷&ræ§6öâä¥4ôä'&’6÷W&6T6öçG&öÇ2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢f÷"„f–ÆR6÷W&6R¢¦ö"ç6÷W&6T6öçG&öÄ–ÖvTf–ÆW2’°Ð¢–b‡6÷W&6RÒçVÆÂbb6÷W&6Ræ—4f–ÆR‚’’6÷W&6T6öçG&öÇ2çWB‡6÷W&6RævWD'6öÇWFUF‚‚’“°Ð¢ÐÐ¢–b‡6÷W&6T6öçG&öÇ2æÆVæwF‚‚’â’ÖWFçWB‚&6öçG&öÅ÷6÷W&6Uö–ÖvW2"Â6÷W&6T6öçG&öÇ2“°Ð¢ÐÐ¢ÖWFçWB‚&—öFFW""Â¦ö"æ—FFW"ÒçVÆÂ“°Ð¢ÖWFçWB‚&—öFFW%÷7G&VæwF‚"Â¦ö"æ—FFW%7G&VæwF‚“°Ð¢–b†¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2ÒçVÆÂbb¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2æÆVæwF‚â’°Ð¢÷&ræ§6öâä¥4ôä'&’&VfW&Væ6U7G&VæwF‡2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢f÷"†fÆöBfÇVR¢¦ö"æ—FFW%&VfW&Væ6U7G&VæwF‡2’&VfW&Væ6U7G&VæwF‡2çWB†6Æ×&VfW&Væ6U7G&VæwF‚‡fÇVR’“°Ð¢ÖWFçWB‚&—öFFW%÷&VfW&Væ6U÷7G&VæwF‡2"Â&VfW&Væ6U7G&VæwF‡2“°Ð¢ÐÐ¢–b†¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2ÒçVÆÂbb¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2æÆVæwF‚â’°Ð¢÷&ræ§6öâä¥4ôä'&’6÷W&6U&VfW&Væ6W2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢f÷"„f–ÆR6÷W&6R¢¦ö"ç6÷W&6T—FFW$–ÖvTf–ÆW2’°Ð¢–b‡6÷W&6RÒçVÆÂbb6÷W&6Ræ—4f–ÆR‚’’6÷W&6U&VfW&Væ6W2çWB‡6÷W&6RævWD'6öÇWFUF‚‚’“°Ð¢ÐÐ¢–b‡6÷W&6U&VfW&Væ6W2æÆVæwF‚‚’â’ÖWFçWB‚&—öFFW%÷6÷W&6U÷&VfW&Væ6W2"Â6÷W&6U&VfW&Væ6W2“°Ð¢ÐÐ¢÷&ræ§6öâä¥4ôä'&’Æ÷&f–ÆW2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢÷&ræ§6öâä¥4ôä'&’Æ÷&vV–v‡G2ÒæWr÷&ræ§6öâä¥4ôä'&’‚“°Ð¢–b†¦ö"æÆ÷&F‡2ÒçVÆÂ’°Ð¢f÷"†–çB’Ò²’Â¦ö"æÆ÷&F‡2æÆVæwFƒ²’²²’°Ð¢Æ÷&f–ÆW2çWB†¦ö"æÆ÷&F‡5¶•Ò“°Ð¢Æ÷&vV–v‡G2çWB†¦ö"æÆ÷&vV–v‡G2ÒçVÆÂbb’Â¦ö"æÆ÷&vV–v‡G2æÆVæwF‚ò¦ö"æÆ÷&vV–v‡G5¶•Ò¢ã†b“°Ð¢ÐÐ¢ÐÐ¢ÖWFçWB‚&Æ÷&÷F‡2"ÂÆ÷&f–ÆW2“°Ð¢ÖWFçWB‚&Æ÷&÷vV–v‡G2"ÂÆ÷&vV–v‡G2“°Ð¢–b†¦ö"çfRÒçVÆÂ’°Ð¢f÷"„ÖöFVÄÖævW"äÖöFVÂ6æF–FFR¢ÖöFVÇ2æÆ—7B‚’’°Ð¢–b†¦ö"çfRæWVÇ2†6æF–FFRæf–ÆR’’²ÖWFçWB‚'fUö–B"Â6æF–FFRæ–B“²'&V³²ÐÐ¢ÐÐ¢ÐÐ¢–b†vVä–æfòÒçVÆÂbbvVä–æfòæ—4V×G’‚’’ÖWFçWB‚&Væv–æUö–æfò"ÂvVä–æfò“°Ð¢Ò6F6‚„W†6WF–öâ–væ÷&VB’·ÐÐ¢&WGW&â–ÖvTVF—E&ö6W76÷"ç6fUæuv—F„ÖWFFF†"ÂF&vWBÂ$Æö6Ä6çf2"ÂÖWFçFõ7G&–ær‚’’òF&vWB¢çVÆÃ°Ð¢ÐÐ Ð¢&—fFRfö–B6öæf—&Õ&VÖ÷fR„ÖöFVÄÖævW"äÖöFVÂÒ’°Ð¢–b„æF—fTVæv–æRæ—4vVæW&F–æu6fR‚’ÇÂvVæW&F–öåVWVRæ—4ÖöFVÄ–åW6R†Òæf–ÆRævWD'6öÇWFUF‚‚’’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.È9ÞÈK¹‰¸©B¸È«‹É{NÉyÈIÂÈ*ÎÉª’ÊIÉÛ‚ºªŽ¸ÛŽÉØÈ*ÞÊ	ÎÙZÈ‰‚ÉxnÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ºªŽ¸Û‚ôdb"Ð¢ç6WDÖW76vR†ÒææÖR²"ØÈÎÉÛÎÉØBÈ*ÞÊ	ÎÙYŽ«:º™NºªŽºjÎº[ÂÙ[NÊ	ÎÙZ«˜ÎÉ©Cò"Ð¢ç6WE÷6—F—fT'WGFöâ‚.È*ÞÊ	Â"Â†BÂr’Óâ°Ð¢–b†ÖöFVÇ2ç&VÖ÷fR†Òæ–BÂÒçG—R’’°Ð¢–b‡6VÆV7FVDÖöFVÂæWVÇ2†Òæ–B’’6VÆV7FVDÖöFVÂÒ'6CR#°Ð¢–b‡6VÆV7FVEfRæWVÇ2†Òæ–B’’6VÆV7FVEfRÒ"#°Ð¢6†÷tÖöFVÅ7F÷&R‚“°Ð¢ÒVÇ6RFö7BæÖ¶UFW‡B‡F†—2Â.È*ÞÊ	Â¹‰¸©Bº™NºªŽºjÂÙ[NÊ	ÂÈºNØÊ‚"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢Ò’ç6WDæVvF—fT'WGFöâ‚.ËzŽÈhÂ"ÂçVÆÂ’ç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†÷tF÷væÆöDF–Æör…7G&–ær–BÂÖöFVÄÖævW"ä76WEG—RG—RÂ7G&–æræÖRÂ7G&–ærW&ÂÂ7G&–ær6†#Sb’°Ð¢Æ–æV$Æ–÷WB&öG’ÒV’æ6öÂ‚“°Ð¢&öw&W74&"&"ÒæWr&öw&W74&"‡F†—2ÂçVÆÂÂæG&ö–Bå"æGG"ç&öw&W74&%7G–ÆT†÷&—¦öçFÂ“°Ð¢&"ç6WDÖ‚ƒ“°Ð¢FW‡Ef–Wr×6rÒV’çFW‡B‚.¸È«‹ÊI"Â2ÂV’æ×WFVB“°Ð¢&öG’æFEf–Wr†&"“°Ð¢&öG’æFEf–Wr†×6r“°Ð Ð¢ÆW'DF–ÆörF–ÆörÒæWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR†æÖR²"¸ºNÉ«NºÎ¹9Â"’ç6WEf–Wr†&öG’Ð¢ç6WE÷6—F—fT'WGFöâ‚.È¹ÎÉé"ÂçVÆÂ’ç6WDæWWG&Ä'WGFöâ‚.ÉÛÎÈ¹ÎÊ	^ÊxþËzŽÈhÂ"ÂçVÆÂ’ç6WDæVvF—fT'WGFöâ‚.¸º¾«‹"ÂçVÆÂ’æ7&VFR‚“°Ð Ð¢F÷væÆöD6ö÷&F–æF÷"äö'6W'fW"FÆtö'2ÒæWrF÷væÆöD6ö÷&F–æF÷"äö'6W'fW"‚’°Ð¢÷fW'&–FRV&Æ–2fö–BöäF÷væÆöEWFFVB„F÷væÆöD6ö÷&F–æF÷"äF÷væÆöE7FGW27B’°Ð¢–b‚7BæÖöFVÄ–BæWVÇ2†–B’’&WGW&ã°Ð¢'VäöåV•F‡&VB‚‚’Óâ°Ð¢–b‡7BæW'&÷"ÒçVÆÂ’°Ð¢×6rç6WEFW‡B‚.ÉŠNºYƒ¢"²7BæW'&÷"“°Ð¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB‡G'VR“°Ð¢ÒVÇ6R°Ð¢&"ç6WE&öw&W72‡7BçW&6VçB‚’“°Ð¢F÷V&ÆRÖ'2Ò7Bç7VVD'—FW5W%6V2‚’òƒ#Bã¢#Bã“°Ð¢ÆöærWFÒ7BæWF6V6öæG2‚“°Ð¢×6rç6WEFW‡B…7G&–æræf÷&ÖB„Æö6ÆRåU2Â"VBRR+rRãbÔ"÷2W2"ÀÐ¢7BçW&6VçB‚’ÂÖ'2ÂWFãÒò"+r¸*ŽÉØÈ¹Î«B"²WF²'2"¢""’“°Ð¢ÐÐ¢Ò“°Ð¢ÐÐ¢÷fW'&–FRV&Æ–2fö–BöäF÷væÆöD6ö×ÆWFVB…7G&–ærÖöFVÄ–BÂf–ÆRf–ÆR’°Ð¢–b†ÖöFVÄ–BæWVÇ2†–B’’'VäöåV•F‡&VB†F–Æös£¦F—6Ö—72“°Ð¢ÐÐ¢Ó°Ð Ð¢F–Æörç6WDöå6†÷tÆ—7FVæW"‡‚Óâ°Ð¢F÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’æFDö'6W'fW"†FÆtö'2“°Ð¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB†fÇ6R“°Ð¢F÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’ç7F'DF÷væÆöB†ÖöFVÇ2Â–BÂG—RÂW&ÂÂ6†#Sb“°Ð¢Ò“°Ð¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåôäUUE$Â’ç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢F÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’æ6æ6VÂ†–B“°Ð¢×6rç6WEFW‡B‚.ËzŽÈhÂÉ©NË*Þ¹
‚+r¸ºNÉØÂôîÉyÈIÂÉêÎ«	Â"“°Ð¢Ò“°Ð¢Ò“°Ð¢F–Æörç6WDöäF—6Ö—74Æ—7FVæW"†BÓâF÷væÆöD6ö÷&F–æF÷"ç6†&VB‚’ç&VÖ÷fTö'6W'fW"†FÆtö'2’“°Ð¢F–Æörç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†÷tÆ÷&F÷væÆöDF–Æör„ÖöFVÅ7F÷&U&W÷6—F÷'’å7F÷&T—FVÒ—FVÒ’°Ð¢Æ–æV$Æ–÷WB&öG’ÒV’æ6öÂ‚“°Ð¢&öw&W74&"&"ÒæWr&öw&W74&"‡F†—2ÂçVÆÂÂæG&ö–Bå"æGG"ç&öw&W74&%7G–ÆT†÷&—¦öçFÂ“°Ð¢&"ç6WDÖ‚ƒ“°Ð¢FW‡Ef–Wr×6rÒV’çFW‡B‚.¸È«‹ÊI"Â2ÂV’æ×WFVB“°Ð¢&öG’æFEf–Wr†&"“°Ð¢&öG’æFEf–Wr†×6r“°Ð¢ÆW'DF–ÆörF–ÆörÒæWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR†—FVÒææÖR²"Æõ$ÈJNË™‚"Ð¢ç6WEf–Wr†&öG’’ç6WE÷6—F—fT'WGFöâ‚.È¹ÎÉé"ÂçVÆÂ’ç6WDæVvF—fT'WGFöâ‚.¸º¾«‹"ÂçVÆÂ’æ7&VFR‚“°Ð¢¦fçWF–Âæ6öæ7W'&VçBæFöÖ–2äFöÖ–4&ööÆVâ6æ6VÂÒæWr¦fçWF–Âæ6öæ7W'&VçBæFöÖ–2äFöÖ–4&ööÆVâ†fÇ6R“°Ð¢F–Æörç6WDöå6†÷tÆ—7FVæW"‡‚ÓâF–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB†fÇ6R“°Ð¢F6µ'VçF–ÖRææWGv÷&´W†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢7G&–ær–BÒ&6—f—F•ò"²—FVÒæ–Bç&WÆ6TÆÂ‚%µäÕ¦×£Ó’åòÕÒ"Â%ò"“°Ð¢f–ÆR÷WBÒÆ÷&2æF÷væÆöB†–BÂ—FVÒæF÷væÆöEW&ÂÂçVÆÂÂ†FöæRÂF÷FÂÂVÆ6VB’Óâ'VäöåV•F‡&VB‚‚’Óâ°Ð¢–çBW&6VçBÒF÷FÂâò†–çB’ÖF‚æÖ–âƒÂÂFöæR¢ÂòF÷FÂ’¢°Ð¢&"ç6WE&öw&W72‡W&6VçB“°Ð¢F÷V&ÆR7VVBÒVÆ6VBâòFöæR¢ãòVÆ6VBòƒ#Bã¢#Bã’¢°Ð¢×6rç6WEFW‡B…7G&–æræf÷&ÖB„Æö6ÆRåU2Â"VBRR+rRãbÔ"÷2"ÂW&6VçBÂ7VVB’“°Ð¢Ò’Â6æ6VÂÂ—FVÒææÖRÂ%7G–ÆR"Â—FVÒæ&6†—FV7GW&RÂ""“°Ð¢'VäöåV•F‡&VB‚‚’Óâ²F–ÆöræF—6Ö—72‚“²Fö7BæÖ¶UFW‡B‡F†—2Â$Æõ$ÈJNË™‚É˜Nº8Ã¢"²÷WBævWDæÖR‚’ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷tÖöFVÅ7F÷&R‚“²Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’Óâ²×6rç6WEFW‡B‚.ÉŠNºYƒ¢"²RævWDÖW76vR‚’“²F–ÆörævWD'WGFöâ„ÆW'DF–Æörä%UEDôåõõ4•D•dR’ç6WDVæ&ÆVB‡G'VR“²Ò“°Ð¢ÐÐ¢Ò“°Ð¢Ò’“°Ð¢F–Æörç6WDöäF—6Ö—74Æ—7FVæW"†BÓâ6æ6VÂç6WB‡G'VR’“°Ð¢F–Æörç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†÷u&ö×EvV–v‡DF–Æör‚’°Ð¢–b‡&ö×D–çWBÓÒçVÆÂ’&WGW&ã°Ð¢7G&–ær&rÒ&ö×D–çWBævWEFW‡B‚’çFõ7G&–ær‚“°Ð¢–çB6öÖÖÒ&ræÆ7D–æFW„öb‚rÂr“°Ð¢7G&–ærFrÒ&rç7V'7G&–ær†6öÖÖ²’çG&–Ò‚“°Ð¢–b‡Fræ—4V×G’‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÙHNØ«‚¸ÞÉy«ÊIË™Žº[ÂÊÉªžÙZØ9Î«{Žº[ÂÉè^º
^ÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢Æ–æV$Æ–÷WB&öG’ÒV’æ6öÂ‚“°Ð¢FW‡Ef–WrfÇVRÒV’çFW‡B‚.«ÊIË™ƒ¢ã"ÂBÂV’çFW‡B“°Ð¢6VV´&"&"ÒæWr6VV´&"‡F†—2“°Ð¢&"ç6WDÖ‚ƒsR“²òòã#Rââ"ã Ð¢&"ç6WE&öw&W72ƒsR“°Ð¢&"ç6WD6öçFVçDFW67&—F–öâ‚.ÙHNºÎÙHNØ«‚Ø9Î«{‚«ÊIË™‚"“°Ð¢&"ç6WDöå6VV´&$6†ævTÆ—7FVæW"†æWr6VV´&"äöå6VV´&$6†ævTÆ—7FVæW"‚’°Ð¢V&Æ–2fö–Böå&öw&W746†ævVB…6VV´&"6VV´&"Â–çB&öw&W72Â&ööÆVâg&öÕW6W"’°Ð¢fÇVRç6WEFW‡B…7G&–æræf÷&ÖB„Æö6ÆRåU2Â.«ÊIË™ƒ¢Rã&b"Âã#Vb²&öw&W72òb’“°Ð¢ÐÐ¢V&Æ–2fö–Böå7F'EG&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ÐÐ¢V&Æ–2fö–Böå7F÷G&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ÐÐ¢Ò“°Ð¢&öG’æFEf–Wr‡fÇVR“°Ð¢&öG’æFEf–Wr†&"“°Ð¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.Ø9Î«{‚«ÊIË™‚"Ð¢ç6WDÖW76vR‡FrÐ¢ç6WEf–Wr†&öG’Ð¢ç6WE÷6—F—fT'WGFöâ‚.ÊÉª’"Â†BÂv†–6‚’Óâ°Ð¢fÆöBvV–v‡BÒã#Vb²&"ævWE&öw&W72‚’òc°Ð¢7G&–ær&Vf—‚Ò6öÖÖãÒò&rç7V'7G&–ærƒÂ6öÖÖ²’²""¢"#°Ð¢&ö×D–çWBç6WEFW‡B‡&Vf—‚²&ö×G2æÇ•vV–v‡B‡FrÂvV–v‡B’“°Ð¢&ö×D–çWBç6WE6VÆV7F–öâ‡&ö×D–çWBæÆVæwF‚‚’“°Ð¢ÒÐ¢ç6WDæVvF—fT'WGFöâ‚.ËzŽÈhÂ"ÂçVÆÂ’ç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B&W6WDF–Æör‚’°Ð¢Æ–æV$Æ–÷WB&÷‚ÒV’æ6öÂ‚“°Ð¢VF—EFW‡BæÖRÒV’æ–çWB‚.ÙHNºjÎÈX²ÉÛNºhB"Â.È8‚ÙHNºjÎÈX²"“°Ð¢&÷‚æFEf–Wr†æÖR“°Ð¢f÷"…7G&–ærâ¢&ö×G2ææÖW2‚’’°Ð¢Æ–æV$Æ–÷WB&W6WE&÷rÒV’ç&÷r‚“°Ð¢'WGFöâÆöBÒV’æ'WGFöâ‚.»hŽ¹úÎÉŠN«‹¢"²â“°Ð¢ÆöBç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢–b‡&ö×D–çWBÒçVÆÂ’&ö×D–çWBç6WEFW‡B‡&ö×G2ç&ö×B†â’“°Ð¢–b†æVvF—fT–çWBÒçVÆÂ’æVvF—fT–çWBç6WEFW‡B‡&ö×G2ææVvF—fR†â’“°Ð¢Ò“°Ð¢'WGFöâFVÆWFRÒV’æ'WGFöâ‚.È*ÞÊ	Â"“°Ð¢FVÆWFRç6WD6öçFVçDFW67&—F–öâ‚.ÙHNºÎÙHNØ«‚ÙHNºjÎÈX²È*ÞÊ	Ã¢"²â“°Ð¢FVÆWFRç6WDöä6Æ–6´Æ—7FVæW"‡bÓâæWrÆW'DF–Æörä'V–ÆFW"‡F†—2Ð¢ç6WEF—FÆR‚.ÙHNºjÎÈX²È*ÞÊ	Â"Ð¢ç6WDÖW76vR†â²"ÙHNºjÎÈX¾ÉØBÈ*ÞÊ	ÎÙZ«˜ÎÉ©Cò"Ð¢ç6WE÷6—F—fT'WGFöâ‚.È*ÞÊ	Â"Â†BÂr’Óâ°Ð¢–b‡&ö×G2æFVÆWFR†â’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºjÎÈX¾ÉØBÈ*ÞÊ	ÎÙhŽÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢&W6WDF–Æör‚“°Ð¢ÐÐ¢ÒÐ¢ç6WDæVvF—fT'WGFöâ‚.ËzŽÈhÂ"ÂçVÆÂ’ç6†÷r‚’“°Ð¢&W6WE&÷ræFEf–Wr†ÆöBÂV’æÇƒÂV’æGƒCB’Â’“°Ð¢&W6WE&÷ræFEf–Wr†FVÆWFRÂV’æÇ‡V’æGƒs’ÂV’æGƒCB’’“°Ð¢&÷‚æFEf–Wr‡&W6WE&÷r“°Ð¢ÐÐ¢Æ—7CÅ7G&–æsâ&V6VçBÒ&ö×G2æ†—7F÷'’‚“°Ð¢–b‚&V6VçBæ—4V×G’‚’’°Ð¢&÷‚æFEf–Wr‡V’çFW‡B‚.ËYÎ«{ÂÈ*ÎÉª’ÙHNºÎÙHNØ«‚"Â2ÂV’æ×WFVB’“°Ð¢f÷"†–çB’Ò²’ÂÖF‚æÖ–âƒÂ&V6VçBç6—¦R‚’“²’²²’°Ð¢f–æÂ7G&–ærfÇVRÒ&V6VçBævWB†’“°Ð¢'WGFöâÆöE&V6VçBÒV’æ'WGFöâ‚†’²’²"â"²fÇVR“°Ð¢ÆöE&V6VçBç6WDöä6Æ–6´Æ—7FVæW"‡bÓâ°Ð¢–b‡&ö×D–çWBÒçVÆÂ’&ö×D–çWBç6WEFW‡B‡fÇVR“°Ð¢–b‡&ö×D–çWBÒçVÆÂ’&ö×D–çWBç6WE6VÆV7F–öâ‡&ö×D–çWBæÆVæwF‚‚’“°Ð¢Ò“°Ð¢&÷‚æFEf–Wr†ÆöE&V6VçB“°Ð¢ÐÐ¢ÐÐ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ÙHNºÎÙHNØ«‚ÙHNºjÎÈX²"’ç6WEf–Wr†&÷‚Ð¢ç6WE÷6—F—fT'WGFöâ‚.ÙˆNÉêÂÈJNÊ	RÊÉêR"Â†BÂr’Óâ&ö×G2ç6fR†æÖRævWEFW‡B‚’çFõ7G&–ær‚’ÀÐ¢&ö×D–çWBÒçVÆÂò&ö×D–çWBævWEFW‡B‚’çFõ7G&–ær‚’¢""ÀÐ¢æVvF—fT–çWBÒçVÆÂòæVvF—fT–çWBævWEFW‡B‚’çFõ7G&–ær‚’¢""’Ð¢ç6WDæVvF—fT'WGFöâ‚.¸º¾«‹"ÂçVÆÂ’ç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†&7FW$F–Æör‚’°Ð¢6WCÅ7G&–æsâæÖW2Ò6†&7FW'2ææÖW2‚“°Ð¢–b†æÖW2æ—4V×G’‚’’²Fö7BæÖ¶UFW‡B‡F†—2Â.ÈªNØ©Î¹INÉŠNÉyÈIÂË©ºjÞØKº[Âº‹ÎÊÊÉê^ÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²&WGW&ã²ÐÐ¢7G&–æuµÒÒæÖW2çFô'&’†æWr7G&–æu³Ò“°Ð¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.Ë©ºjÞØKÈJØ9Ò"’ç6WD—FV×2†Â†BÂr’Óâ°Ð¢6†&7FW%7GVF–òä6†&7FW%&öf–ÆR2Ò6†&7FW'2ævWB†·uÒ“°Ð¢–b†2ÒçVÆÂ’°Ð¢–b‚7F—fT6†&7FW$Æ÷&–Bæ—4V×G’‚’bb7F—fT6†&7FW$Æ÷&–BæWVÇ2†2æÆ–æ¶VDÆ÷&–B’’°Ð¢Æ÷&2çWFFU7FFR†7F—fT6†&7FW$Æ÷&–BÂfÇ6RÂã†bÂfÇ6R“°Ð¢ÐÐ¢7F—fT6†&7FW$Æ÷&–BÒ2æÆ–æ¶VDÆ÷&–BÓÒçVÆÂò""¢2æÆ–æ¶VDÆ÷&–C°Ð¢—FFW$Væ&ÆVBÒfÇ6S°Ð¢6VÆV7FVE&VfW&Væ6U&öÆRÒ&VfW&Væ6T–ÖvU7F÷&Rå&öÆRä4„$5DU#°Ð¢—FFW%&VfW&Væ6Tf–ÆRÒçVÆÃ°Ð¢—FFW%&VfW&Væ6Tf–ÆW2æ6ÆV"‚“°Ð¢&Vg2æVF—B‚’çWD&ööÆVâ‚&—öFFW%öVæ&ÆVB"ÂfÇ6R’ç&VÖ÷fR‚&—öFFW%÷&VfW&Væ6R"’æÇ’‚“°Ð¢–b‡&ö×D–çWBÒçVÆÂ’°Ð¢&ö×D–çWBæVæB‚‡&ö×D–çWBæÆVæwF‚‚’ÓÒò""¢"Â"’²2ç&ö×B‚’“°Ð¢ÐÐ¢–b†2æf—†VE6VVBãÒbb6VVD–çWBÒçVÆÂ’°Ð¢6VVD–çWBç6WEFW‡B…7G&–ærçfÇVTöb†2æf—†VE6VVB’“°Ð¢ÐÐ¢–b‚2ç&Vd–ÖvUF‚æ—4V×G’‚’’°Ð¢f–ÆR&VfW&Væ6RÒæWrf–ÆR†2ç&Vd–ÖvUF‚“°Ð¢–b‡&VfW&Væ6Ræ—4f–ÆR‚’’°Ð¢—FFW%&VfW&Væ6Tf–ÆRÒ&VfW&Væ6S°Ð¢—FFW%&VfW&Væ6Tf–ÆW2æFB‡&VfW&Væ6R“°Ð¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæWrfÆöEµ×¶6Æ×&VfW&Væ6U7G&VæwF‚†2æÆ÷&vV–v‡Bâbò2æÆ÷&vV–v‡B¢—FFW%7G&VæwF‚—Ó°Ð¢—FFW$Væ&ÆVBÒG'VS°Ð¢&Vg2æVF—B‚’çWD&ööÆVâ‚&—öFFW%öVæ&ÆVB"ÂG'VRÐ¢çWE7G&–ær‚&—öFFW%÷&VfW&Væ6R"Â&VfW&Væ6RævWD'6öÇWFUF‚‚’Ð¢çWE7G&–ær‚&—öFFW%÷&VfW&Væ6W2"Â&VfW&Væ6RævWD'6öÇWFUF‚‚’’æÇ’‚“°Ð¢W'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ð¢ÒVÇ6R°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.Ë©ºjÞØKËŽÊÉÛNºûŽÊxØÈÎÉÛÎÉØBËîÉØBÈ‰‚ÉxnÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“°Ð¢ÐÐ¢ÐÐ¢–b‚2æÆ–æ¶VDÆ÷&–Bæ—4V×G’‚’’°Ð¢Æ÷&2çWFFU7FFR†2æÆ–æ¶VDÆ÷&–BÂG'VRÂ2æÆ÷&vV–v‡BÂfÇ6R“°Ð¢ÐÐ¢ÐÐ¢Ò’ç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B÷Vå–6¶W"†–çB&W6öFR’°Ð¢–çFVçB’ÒæWr–çFVçB„–çFVçBä5D”ôåôõTåôDô5TÔTåB“°Ð¢’ç6WEG—R‚"¢ò¢"“°Ð¢’æFD6FVv÷'’„–çFVçBä4DTtõ%•ôõTä$ÄR“°Ð¢7F'D7F—f—G”f÷%&W7VÇB†’Â&W6öFR“°Ð¢ÐÐ Ð¢&—fFRfö–B&Vv–äÖöFVÄW‡÷'B„ÖöFVÄÖævW"äÖöFVÂÖöFVÂ’°Ð¢–b†ÖöFVÂÓÒçVÆÂÇÂÖöFVÂæ—4–ç7FÆÆVB‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.ÈJNË™Ž¹	ÂºªŽ¸ÛŽºxÂ¸+N»;N¸+ÂÈ‰‚ÉèŽÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢VæF–ætW‡÷'DÖöFVÂÒÖöFVÃ°Ð¢–çFVçB÷WBÒæWr–çFVçB„–çFVçBä5D”ôåô5$TDUôDô5TÔTåB“°Ð¢÷WBç6WEG—R‚&Æ–6F–öâöö7FWB×7G&VÒ"“°Ð¢÷WBçWDW‡G&„–çFVçBäU…E$õD•DÄRÂÖöFVÂæf–ÆRævWDæÖR‚’“°Ð¢÷WBæFD6FVv÷'’„–çFVçBä4DTtõ%•ôõTä$ÄR“°Ð¢7F'D7F—f—G”f÷%&W7VÇB†÷WBÂ$UôU…õ%EôÔôDTÂ“°Ð¢ÐÐ Ð¢&—fFRVF—EFW‡BçVÖW&–4–çWB…7G&–ær†–çBÂ7G&–ærfÇVR’°Ð¢VF—EFW‡B‚ÒV’æ–çWB††–çBÂfÇVR“°Ð¢‚ç6WD–çWEG—R„–çWEG—RåE•Uô4Ä55ôåTÔ$U"Â–çWEG—RåE•UôåTÔ$U%ôdÄuõ4”täTBÂ–çWEG—RåE•UôåTÔ$U%ôdÄuôDT4”ÔÂ“°Ð¢&WGW&âƒ°Ð¢ÐÐ Ð¢&—fFRfö–BvF6‚„VF—EFW‡Bf–WrÂ7G&–ær¶W’’°Ð¢f–WræFEFW‡D6†ævVDÆ—7FVæW"†æWrFW‡EvF6†W"‚’°Ð¢V&Æ–2fö–B&Vf÷&UFW‡D6†ævVB„6†%6WVVæ6R2Â–çB7BÂ–çB2Â–çB’·ÐÐ¢V&Æ–2fö–BöåFW‡D6†ævVB„6†%6WVVæ6R2Â–çB7BÂ–çB"Â–çB2’²&Vg2æVF—B‚’çWE7G&–ær†¶W’Â2çFõ7G&–ær‚’’æÇ’‚“²ÐÐ¢V&Æ–2fö–BgFW%FW‡D6†ævVB„VF—F&ÆRR’·ÐÐ¢Ò“°Ð¢ÐÐ Ð¢&—fFR–çB–çFVvW"„VF—EFW‡BRÂ–çBfÆÆ&6²’°Ð¢–b†RÓÒçVÆÂ’&WGW&âfÆÆ&6³°Ð¢G'’²&WGW&â–çFVvW"ç'6T–çB†RævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’“²Ò6F6‚„W†6WF–öâ‚’²&WGW&âfÆÆ&6³²ÐÐ¢ÐÐ Ð¢&—fFRÆöærÆöæufÂ„VF—EFW‡BRÂÆöærfÆÆ&6²’°Ð¢–b†RÓÒçVÆÂ’&WGW&âfÆÆ&6³°Ð¢G'’²&WGW&âÆöærç'6TÆöær†RævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’“²Ò6F6‚„W†6WF–öâ‚’²&WGW&âfÆÆ&6³²ÐÐ¢ÐÐ Ð¢&—fFRfÆöBfÆöEfÂ„VF—EFW‡BRÂfÆöBfÆÆ&6²’°Ð¢–b†RÓÒçVÆÂ’&WGW&âfÆÆ&6³°Ð¢G'’²&WGW&âfÆöBç'6TfÆöB†RævWEFW‡B‚’çFõ7G&–ær‚’çG&–Ò‚’“²Ò6F6‚„W†6WF–öâ‚’²&WGW&âfÆÆ&6³²ÐÐ¢ÐÐ Ð¢&—fFR7FF–2fÆöB6Æ×&VfW&Væ6U7G&VæwF‚†fÆöBfÇVR’°Ð¢–b‚fÆöBæ—4f–æ—FR‡fÇVR’’&WGW&âã†c°Ð¢&WGW&âÖF‚æÖ‚ƒbÂÖF‚æÖ–âƒ&bÂfÇVR’“°Ð¢ÐÐ Ð¢&—fFRfö–BVç7W&T—FFW%&VfW&Væ6U7G&VæwF‡2‚’°Ð¢–çB6÷VçBÒ—FFW%&VfW&Væ6Tf–ÆW2ç6—¦R‚“°Ð¢–b†6÷VçBÓÒ’°Ð¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæWrfÆöE³Ó°Ð¢&WGW&ã°Ð¢ÐÐ¢–b†—FFW%&VfW&Væ6U7G&VæwF‡2æÆVæwF‚ÓÒ6÷VçB’&WGW&ã°Ð¢fÆöEµÒæW‡BÒæWrfÆöE¶6÷VçEÓ°Ð¢¦fçWF–Âä'&—2æf–ÆÂ†æW‡BÂ—FFW%7G&VæwF‚“°Ð¢7—7FVÒæ'&–6÷’†—FFW%&VfW&Væ6U7G&VæwF‡2ÂÂæW‡BÂÀÐ¢ÖF‚æÖ–â†—FFW%&VfW&Væ6U7G&VæwF‡2æÆVæwF‚ÂæW‡BæÆVæwF‚’“°Ð¢f÷"†–çB’Ò²’ÂæW‡BæÆVæwFƒ²’²²’æW‡E¶•ÒÒ6Æ×&VfW&Væ6U7G&VæwF‚†æW‡E¶•Ò“°Ð¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæW‡C°Ð¢ÐÐ Ð¢&—fFR7G&–æuµÒ&VfW&Væ6U&öÆW4f÷$f–ÆW2„f–ÆUµÒf–ÆW2’°Ð¢–b†f–ÆW2ÓÒçVÆÂÇÂf–ÆW2æÆVæwF‚ÓÒ’&WGW&âæWr7G&–æu³Ó°Ð¢7G&–æuµÒ&öÆW2ÒæWr7G&–æu¶f–ÆW2æÆVæwF…Ó°Ð¢¦fçWF–ÂäÆ—7CÅ&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6Sâ7F÷&VBÒ&VfW&Væ6U7F÷&RÓÒçVÆÀÐ¢ò¦fçWF–Âä6öÆÆV7F–öç2æV×G”Æ—7B‚’¢&VfW&Væ6U7F÷&RæÆ—7B†çVÆÂ“°Ð¢f÷"†–çB’Ò²’Âf–ÆW2æÆVæwFƒ²’²²’°Ð¢7G&–ær&öÆRÒ6VÆV7FVE&VfW&Væ6U&öÆRÓÒçVÆÂò$4„$5DU""¢6VÆV7FVE&VfW&Væ6U&öÆRææÖR‚“°Ð¢–b†f–ÆW5¶•ÒÒçVÆÂ’°Ð¢f÷"…&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6R&Vb¢7F÷&VB’°Ð¢–b‡&Vbæf–ÆRÒçVÆÂbbf–ÆW5¶•ÒævWD'6öÇWFUF‚‚’æWVÇ2‡&Vbæf–ÆRævWD'6öÇWFUF‚‚’’’°Ð¢&öÆRÒ&Vbç&öÆRÓÒçVÆÂò&öÆR¢&Vbç&öÆRææÖR‚“°Ð¢'&V³°Ð¢ÐÐ¢ÐÐ¢ÐÐ¢&öÆW5¶•ÒÒ&öÆS°Ð¢ÐÐ¢&WGW&â&öÆW3°Ð¢ÐÐ Ð¢&—fFRfö–BW'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚’°Ð¢7G&–æt'V–ÆFW"fÇVRÒæWr7G&–æt'V–ÆFW"‚“°Ð¢f÷"†fÆöB7G&VæwF‚¢—FFW%&VfW&Væ6U7G&VæwF‡2’°Ð¢–b‡fÇVRæÆVæwF‚‚’â’fÇVRæVæB‚wÂr“°Ð¢fÇVRæVæB…7G&–æræf÷&ÖB„Æö6ÆRåU2Â"RãFb"Â6Æ×&VfW&Væ6U7G&VæwF‚‡7G&VæwF‚’’“°Ð¢ÐÐ¢&Vg2æVF—B‚’çWE7G&–ær‚&—öFFW%÷&VfW&Væ6U÷7G&VæwF‡2"ÂfÇVRçFõ7G&–ær‚’’æÇ’‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†÷t—FFW%&VfW&Væ6U7G&VæwF„F–Æör‚’°Ð¢Vç7W&T—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ð¢–b†—FFW%&VfW&Væ6Tf–ÆW2æ—4V×G’‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.º‹ÎÊ•ÔFFW"ËŽÊÉÛNºûŽÊxº[ÂÈJØ9ÞÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢f–æÂfÆöEµÒv÷&¶–ærÒ—FFW%&VfW&Væ6U7G&VæwF‡2æ6ÆöæR‚“°Ð¢Æ–æV$Æ–÷WBæVÂÒæWrÆ–æV$Æ–÷WB‡F†—2“°Ð¢æVÂç6WD÷&–VçFF–öâ„Æ–æV$Æ–÷WBådU%D”4Â“°Ð¢æVÂç6WEFF–ær‡V’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒB’“°Ð¢f÷"†–çB’Ò²’Âv÷&¶–æræÆVæwFƒ²’²²’°Ð¢FW‡Ef–WrÆ&VÂÒV’çFW‡B‚.ËŽÊ"²†’²’²"+r Ð¢²7G&–æræf÷&ÖB„Æö6ÆRåU2Â"Rã&b"Âv÷&¶–æu¶•Ò’Â"ÂV’æ×WFVB“°Ð¢6VV´&"&"ÒæWr6VV´&"‡F†—2“°Ð¢&"ç6WDÖ‚ƒ#“°Ð¢&"ç6WE&öw&W72„ÖF‚ç&÷VæB†6Æ×&VfW&Væ6U7G&VæwF‚‡v÷&¶–æu¶•Ò’¢b’“°Ð¢&"ç6WD6öçFVçDFW67&—F–öâ‚$•ÔFFW"ËŽÊ"²†’²’²"«	^¸øB"“°Ð¢f–æÂ–çB–æFW‚Ò“°Ð¢&"ç6WDöå6VV´&$6†ævTÆ—7FVæW"†æWr6VV´&"äöå6VV´&$6†ævTÆ—7FVæW"‚’°Ð¢V&Æ–2fö–Böå&öw&W746†ævVB…6VV´&"6VV´&"Â–çB&öw&W72Â&ööÆVâg&öÕW6W"’°Ð¢v÷&¶–æu¶–æFW…ÒÒ&öw&W72òc°Ð¢Æ&VÂç6WEFW‡B‚.ËŽÊ"²†–æFW‚²’²"+r Ð¢²7G&–æræf÷&ÖB„Æö6ÆRåU2Â"Rã&b"Âv÷&¶–æu¶–æFW…Ò’“°Ð¢ÐÐ¢V&Æ–2fö–Böå7F'EG&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ÐÐ¢V&Æ–2fö–Böå7F÷G&6¶–æuF÷V6‚…6VV´&"6VV´&"’·ÐÐ¢Ò“°Ð¢æVÂæFEf–Wr†Æ&VÂ“°Ð¢æVÂæFEf–Wr†&"ÂV’æÇ‚ÓÂV’æGƒCB’’“°Ð¢ÐÐ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ËŽÊÉÛNºûŽÊx»8B«	^¸øB"Ð¢ç6WDÖW76vR‚.«ËŽÊÉÛNºûŽÊx¸©BDtÂ«{Ž¹éŽÙHNÉy¸ø^ºkÞÊÉÛ‚7G&VæwFŽºÂÊN¸ºÎ¹
ž¸¸Ž¸ºBâ"Ð¢ç6WEf–Wr‡æVÂÐ¢ç6WDæVvF—fT'WGFöâ‚.ËzŽÈhÂ"ÂçVÆÂÐ¢ç6WE÷6—F—fT'WGFöâ‚.ÊÉêR"Â†F–ÆörÂv†–6‚’Óâ°Ð¢—FFW%&VfW&Væ6U7G&VæwF‡2Òv÷&¶–æræ6ÆöæR‚“°Ð¢W'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ð¢Ò’ç6†÷r‚“°Ð¢ÐÐ Ð¢&—fFRfö–B6†÷t—FFW%&VfW&Væ6U&öÆTF–Æör‚’°Ð¢–b†—FFW%&VfW&Væ6Tf–ÆW2æ—4V×G’‚’’°Ð¢Fö7BæÖ¶UFW‡B‡F†—2Â.º‹ÎÊ•ÔFFW"ËŽÊÉÛNºûŽÊxº[ÂÈJØ9ÞÙYŽÈKŽÉ©Bâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“°Ð¢&WGW&ã°Ð¢ÐÐ¢f–æÂ&VfW&Væ6T–ÖvU7F÷&Rå&öÆUµÒ&öÆW2Ò&VfW&Væ6T–ÖvU7F÷&Rå&öÆRçfÇVW2‚“°Ð¢7G&–æuµÒ6fVE&öÆW2Ò&VfW&Væ6U&öÆW4f÷$f–ÆW2†—FFW%&VfW&Væ6Tf–ÆW2çFô'&’†æWrf–ÆU³Ò’“°Ð¢f–æÂ&VfW&Væ6T–ÖvU7F÷&Rå&öÆUµÒv÷&¶–ærÒæWr&VfW&Væ6T–ÖvU7F÷&Rå&öÆU·6fVE&öÆW2æÆVæwF…Ó°Ð¢f÷"†–çB’Ò²’Â6fVE&öÆW2æÆVæwFƒ²’²²’°Ð¢G'’²v÷&¶–æu¶•ÒÒ&VfW&Væ6T–ÖvU7F÷&Rå&öÆRçfÇVTöb‡6fVE&öÆW5¶•Ò“²ÐÐ¢6F6‚„W†6WF–öâ–væ÷&VB’²v÷&¶–æu¶•ÒÒ&VfW&Væ6T–ÖvU7F÷&Rå&öÆRä4„$5DU#²ÐÐ¢ÐÐ¢Æ–æV$Æ–÷WBæVÂÒæWrÆ–æV$Æ–÷WB‡F†—2“°Ð¢æVÂç6WD÷&–VçFF–öâ„Æ–æV$Æ–÷WBådU%D”4Â“°Ð¢æVÂç6WEFF–ær‡V’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒ‚’ÂV’æGƒB’“°Ð¢f÷"†–çB’Ò²’Âv÷&¶–æræÆVæwFƒ²’²²’°Ð¢f–æÂ–çB–æFW‚Ò“°Ð¢Æ–æV$Æ–÷WB&÷rÒV’ç&÷r‚“°Ð¢&÷ræFEf–Wr‡V’çFW‡B‚.ËŽÊ"²†’²’Â"ÂV’æ×WFVB’ÂV’æÇƒÂV’æGƒCB’Â’“°Ð¢'WGFöâ&öÆRÒV’æ'WGFöâ‡&VfW&Væ6U&öÆTÆ&VÂ‡v÷&¶–æu¶•Ò’“°Ð¢&öÆRç6WD6öçFVçDFW67&—F–öâ‚.ËŽÊ"²†’²’²"ÉzÞÙZ"“°Ð¢&öÆRç6WDöä6Æ–6´Æ—7FVæW"‡bÓâæWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ËŽÊ"²†–æFW‚²’²"ÉzÞÙZ"Ð¢ç6WD—FV×2†æWr7G&–æuµ×².Ë©ºjÞØK"Â.ÈªNØ8ÉÛÂ"Â.ÉÙŽÈ8"Â.«ZÎ¸øB"Â.È8ž«	'ÒÂ†F–ÆörÂv†–6‚’Óâ°Ð¢v÷&¶–æu¶–æFW…ÒÒ&öÆW5·v†–6…Ó°Ð¢&öÆRç6WEFW‡B‡&VfW&Væ6U&öÆTÆ&VÂ‡v÷&¶–æu¶–æFW…Ò’“°Ð¢Ò’ç6†÷r‚’“°Ð¢&÷ræFEf–Wr‡&öÆRÂV’æÇ‡V’æGƒ#’ÂV’æGƒCB’’“°Ð¢æVÂæFEf–Wr‡&÷r“°Ð¢ÐÐ¢æWrÆW'DF–Æörä'V–ÆFW"‡F†—2’ç6WEF—FÆR‚.ËŽÊÉÛNºûŽÊx»8BÉzÞÙZ"Ð¢ç6WDÖW76vR‚.ÉzÞÙZÉØØÈÎÉÛÎ«;ÂÈ9ÞÈKº™NØ8¸ÛÉÛNØKÉyÊÉê^¹
ž¸¸Ž¸ºBâÙˆNÉêÂÉyNÊxNÉØÉzÞÙZ»8B¸ø^ºkÒÊ«BÊÉªžÉØBÊxÉ¹ÙYŽÊxÉX®È«^¸¸Ž¸ºBâ"Ð¢ç6WEf–Wr‡æVÂÐ¢ç6WDæVvF—fT'WGFöâ‚.ËzŽÈhÂ"ÂçVÆÂÐ¢ç6WE÷6—F—fT'WGFöâ‚.ÊÉêR"Â†F–ÆörÂv†–6‚’Óâ°Ð¢¦fçWF–ÂäÆ—7CÅ&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6Sâ7F÷&VBÒ&VfW&Væ6U7F÷&RæÆ—7B†çVÆÂ“°Ð¢f÷"†–çB’Ò²’Âv÷&¶–æræÆVæwFƒ²’²²’°Ð¢f÷"…&VfW&Væ6T–ÖvU7F÷&Rå&VfW&Væ6R&Vb¢7F÷&VB’°Ð¢–b‡&Vbæf–ÆRÒçVÆÂbb—FFW%&VfW&Væ6Tf–ÆW2ævWB†’’ævWD'6öÇWFUF‚‚’æWVÇ2‡&Vbæf–ÆRævWD'6öÇWFUF‚‚’’’°Ð¢&VfW&Væ6U7F÷&Rç6WE&öÆR‡&Vbæ–BÂv÷&¶–æu¶•Ò“°Ð¢'&V³°Ð¢ÐÐ¢ÐÐ¢ÐÐ¢6†÷tvVæW&FR‚“°Ð¢Ò’ç6†÷r‚“°Ð¢ÐÐ Ð¢÷fW'&–FPÐ¢&÷FV7FVBfö–Böä7F—f—G•&W7VÇB†–çB&WÂ–çB&W7VÇD6öFRÂ–çFVçBFF’°Ð¢7WW"æöä7F—f—G•&W7VÇB‡&WÂ&W7VÇD6öFRÂFF“°Ð¢–b‡&W7VÇD6öFRÒ$U5TÅEôô²ÇÂFFÓÒçVÆÂ’&WGW&ã°Ð¢W&’W&’ÒFFævWDFF‚“°Ð¢–b‡&WÓÒ$UôU…õ%EôÔôDTÂ’°Ð¢f–æÂÖöFVÄÖævW"äÖöFVÂÖöFVÂÒVæF–ætW‡÷'DÖöFVÃ°Ð¢VæF–ætW‡÷'DÖöFVÂÒçVÆÃ°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢Æöær'—FW2ÒÖöFVÇ2æW‡÷'Df–ÆR†ÖöFVÂÂW&’“°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2ÀÐ¢.ºªŽ¸Û‚¸+N»;N¸+N«‹É˜Nº8Ã¢"²†'—FW2òƒ#B¢#B’’²"Ô""ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ºªŽ¸Û‚¸+N»;N¸+N«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uô”Õõ%EôÔôDTÂÇÂ&WÓÒ$Uô”Õõ%EõdPÐ¢ÇÂ&WÓÒ$Uô”Õõ%EõU44ÄU"ÇÂ&WÓÒ$Uô”Õõ%Eõ$U$ô4U54õ"’°Ð¢ÖöFVÄÖævW"ä76WEG—RG—RÒ‡&WÓÒ$Uô”Õõ%EõdR’òÖöFVÄÖævW"ä76WEG—RådPÐ¢¢‡&WÓÒ$Uô”Õõ%EõU44ÄU"òÖöFVÄÖævW"ä76WEG—RåU44ÄU Ð¢¢‡&WÓÒ$Uô”Õõ%Eõ$U$ô4U54õ"òÖöFVÄÖævW"ä76WEG—Rå$U$ô4U54õ Ð¢¢ÖöFVÄÖævW"ä76WEG—Rä4„T4µô”åB’“°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢f–ÆRbÒÖöFVÇ2æ–×÷'Df–ÆR‡W&’Â&7W7FöÕò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’ÂG—RÀÐ¢G—RÓÒÖöFVÄÖævW"ä76WEG—Rå$U$ô4U54õ"òFö7VÖVçDF—7Æ”æÖR‡W&’’¢çVÆÂ“°Ð¢'VäöåV•F‡&VB‚‚’Óâ°Ð¢–b‡G—RÓÒÖöFVÄÖævW"ä76WEG—Rä4„T4µô”åB’°Ð¢6VÆV7FVDÖöFVÂÒbævWDæÖR‚’ç&WÆ6R‚"æÖöFVÂ"Â""“°Ð¢&Vg2æVF—B‚’çWE7G&–ær‚&ÖöFVÂ"Â6VÆV7FVDÖöFVÂ’æÇ’‚“°Ð¢ÐÐ¢6†÷tÖöFVÅ7F÷&R‚“°Ð¢Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.«ÊŽÉŠN«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uô”Õõ%EôÄõ$’°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢Æ÷&2æ–×÷'DÆ÷&‡W&’Â&Æ÷&ò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’Â.«ÊŽÉŠ‚Æõ$"Â%7G–ÆR"Â%4BãR"Â""“°Ð¢'VäöåV•F‡&VB‡F†—3£§6†÷tÖöFVÅ7F÷&R“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â$Æõ$«ÊŽÉŠN«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uô”Õõ%Eõ$ô¤T5Eô$4„•dR’°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢f–ÆR7FvVBÒæWrf–ÆR†vWD66†TF—"‚’Â'&ö¦V7Eö–×÷'Eò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²"ç¦—"“°Ð¢f–ÆR'BÒæWrf–ÆR‡7FvVBævWEF‚‚’²"ç'B"“°Ð¢G'’°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’“°Ð¢¦fæ–òä÷WGWE7G&VÒ÷WBÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ‡'B’’’°Ð¢–b†–âÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚%¤•ØÈÎÉÛÎÉØBÉ{BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢'—FUµÒ'VffW"ÒæWr'—FU³cB¢#EÓ²–çB&VC°Ð¢v†–ÆR‚‡&VBÒ–âç&VB†'VffW"’’ÒÓ’÷WBçw&—FR†'VffW"ÂÂ&VB“°Ð¢ÐÐ¢¦fææ–òæf–ÆRäf–ÆW2æÖ÷fR‡'BçFõF‚‚’Â7FvVBçFõF‚‚’Â¦fææ–òæf–ÆRå7FæF&D6÷”÷F–öâå$UÄ4UôU„•5D”är“°Ð¢G'’°Ð¢f–ÆR–×÷'FVBÒ&ö¦V7G2æ–×÷'E&ö¦V7D&6†—fR‡7FvVB“°Ð¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÊ	ÞØ«‚»;^É¹É˜Nº8Ã¢"²–×÷'FVBævWDæÖR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚“²6†÷u&ö¦V7DVF—F÷"‚“²Ò“°Ð¢Òf–æÆÇ’°Ð¢7FvVBæFVÆWFR‚“°Ð¢'BæFVÆWFR‚“°Ð¢ÐÐ¢Ò6F6‚„W†6WF–öâR’°Ð¢7FvVBæFVÆWFR‚“°Ð¢'BæFVÆWFR‚“°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ÙHNºÎÊ	ÞØ«‚»;^É¹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µôÕTÅD•ô4ôåE$ôÄäUEõ$TdU$Tä4R’°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢¦fçWF–Âä'&”Æ—7CÅW&“âW&—2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ð¢–b†FFævWD6Æ—FF‚’ÒçVÆÂ’°Ð¢f÷"†–çB’Ò²’ÂFFævWD6Æ—FF‚’ævWD—FVÔ6÷VçB‚’bb’Âƒ²’²²’°Ð¢W&—2æFB†FFævWD6Æ—FF‚’ævWD—FVÔB†’’ævWEW&’‚’“°Ð¢ÐÐ¢ÒVÇ6R–b‡W&’ÒçVÆÂ’W&—2æFB‡W&’“°Ð¢–b‡W&—2ç6—¦R‚’Â"’F‡&÷ræWr”ôW†6WF–öâ‚.¸ºNÊI6öçG&öÄæWNÉØÉÛNºûŽÊx.ÉêRÉÛNÈ8ÉÛBÙXNÉ©NÙZž¸¸Ž¸ºB"“°Ð¢f–ÆRF—"ÒæWrf–ÆR†vWDf–ÆW4F—"‚’Â'&VfW&Væ6W2"“°Ð¢–b‚F—"æW†—7G2‚’bbF—"æÖ¶F—'2‚’’F‡&÷ræWr”ôW†6WF–öâ‚.ËŽÊØûN¸ÙNº[ÂºxÎ¹:BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢¦fçWF–Âä'&”Æ—7CÄf–ÆSâ–×÷'FVBÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ð¢f÷"†–çB’Ò²’ÂW&—2ç6—¦R‚“²’²²’°Ð¢f–ÆR÷WBÒæWrf–ÆR†F—"Â&6öçG&öÆæWEö×VÇF•ò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²%ò"²’²"çær"“°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&—2ævWB†’’“°Ð¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ†÷WB’’’°Ð¢–b†–âÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûŽÊxÈªNØ«ŽºkÎÉØBÉ{BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢'—FUµÒ'VbÒæWr'—FU³cB¢#EÓ²–çBã°Ð¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ÒÓ’÷2çw&—FR†'VbÂÂâ“°Ð¢ÐÐ¢&—FÖ6†V6²Ò&—FÖf7F÷'’æFV6öFTf–ÆR†÷WBævWD'6öÇWFUF‚‚’“°Ð¢–b†6†V6²ÓÒçVÆÂ’²÷WBæFVÆWFR‚“²F‡&÷ræWr”ôW†6WF–öâ‚.ÉÛNºûŽÊxØÈÎÉÛÎÉØBÉÛÞÉØBÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“²ÐÐ¢6†V6²ç&V7–6ÆR‚“°Ð¢–×÷'FVBæFB†÷WB“°Ð¢ÐÐ¢vVæW&F–öä×VÇF”6öçG&öÅ&VfW&Væ6W2æ6ÆV"‚“°Ð¢vVæW&F–öä×VÇF”6öçG&öÅ&VfW&Væ6W2æFDÆÂ†–×÷'FVB“°Ð¢vVæW&F–öä×VÇF”6öçG&öÅG—W2æ6ÆV"‚“°Ð¢vVæW&F–öä6öçG&öÄæWDVæ&ÆVBÒfÇ6S°Ð¢W'6—7D×VÇF”6öçG&öÅ&VfW&Væ6W2‚“°Ð¢&Vg2æVF—B‚’çWD&ööÆVâ‚&vVæW&F–öåö6öçG&öÆæWEöVæ&ÆVB"ÂfÇ6R’æÇ’‚“°Ð¢'VäöåV•F‡&VB‡F†—3£¦6öæf–wW&T×VÇF”6öçG&öÅG—W2“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.¸ºNÊI6öçG&öÄæWBÉÛNºûŽÊxÊÉêRÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µô4ôåE$ôÄäUEõ$TdU$Tä4R’°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢f–ÆRF—"ÒæWrf–ÆR†vWDf–ÆW4F—"‚’Â'&VfW&Væ6W2"“°Ð¢F—"æÖ¶F—'2‚“°Ð¢f–ÆR÷WBÒæWrf–ÆR†F—"Â&6öçG&öÆæWEövVæW&F–öå÷&VfW&Væ6Rçær"“°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’“°Ð¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òäf–ÆT÷WGWE7G&VÒ†÷WB’’°Ð¢–b†–âÓÒçVÆÂ’F‡&÷ræWr¦fæ–òä”ôW†6WF–öâ‚.Ê	ÎÉkBÉÛNºûŽÊxÈªNØ«ŽºkÎÉØBÉ{BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢'—FUµÒ'VbÒæWr'—FU³ƒ“%Ó²–çBã°Ð¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ãÒ’÷2çw&—FR†'VbÂÂâ“°Ð¢ÐÐ¢vVæW&F–öä6öçG&öÄæWE&VfW&Væ6Tf–ÆRÒ÷WC°Ð¢vVæW&F–öä×VÇF”6öçG&öÅ&VfW&Væ6W2æ6ÆV"‚“°Ð¢vVæW&F–öä×VÇF”6öçG&öÅG—W2æ6ÆV"‚“°Ð¢&Vg2æVF—B‚’çWE7G&–ær‚&vVæW&F–öåö6öçG&öÆæWE÷&VfW&Væ6R"Â÷WBævWD'6öÇWFUF‚‚’’æÇ’‚“°Ð¢&Vg2æVF—B‚’ç&VÖ÷fR‚&vVæW&F–öåö6öçG&öÆæWEö×VÇF•÷&VfW&Væ6W2"Ð¢ç&VÖ÷fR‚&vVæW&F–öåö6öçG&öÆæWEö×VÇF•÷G—W2"’æÇ’‚“°Ð¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â$6öçG&öÄæWBÊ	ÎÉkBÉÛNºûŽÊx«ÊÉê^¹	ŽÉxŽÈ«^¸¸Ž¸ºBâ"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷tvVæW&FR‚“²Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â$6öçG&öÄæWBÉÛNºûŽÊxÊÉêRÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µô•ôDDU%õ$TdU$Tä4R’°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢¦fçWF–Âä'&”Æ—7CÅW&“âW&—2ÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ð¢–b†FFævWD6Æ—FF‚’ÒçVÆÂ’°Ð¢f÷"†–çB’Ò²’ÂFFævWD6Æ—FF‚’ævWD—FVÔ6÷VçB‚’bb’Âc²’²²’°Ð¢W&—2æFB†FFævWD6Æ—FF‚’ævWD—FVÔB†’’ævWEW&’‚’“°Ð¢ÐÐ¢ÒVÇ6R–b‡W&’ÒçVÆÂ’W&—2æFB‡W&’“°Ð¢–b‡W&—2æ—4V×G’‚’’F‡&÷ræWr–ÆÆVvÄ&wVÖVçDW†6WF–öâ‚.ËŽÊÉÛNºûŽÊx«ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢¦fçWF–Âä'&”Æ—7CÄf–ÆSâ–×÷'FVBÒæWr¦fçWF–Âä'&”Æ—7CÃâ‚“°Ð¢f÷"†–çB’Ò²’ÂW&—2ç6—¦R‚“²’²²’°Ð¢–×÷'FVBæFB‡&VfW&Væ6U7F÷&Ræ–×÷'EW&’‡W&—2ævWB†’’Â6VÆV7FVE&VfW&Væ6U&öÆRÂ—FFW%7G&VæwF‚’æf–ÆR“°Ð¢ÐÐ¢—FFW%&VfW&Væ6Tf–ÆW2æ6ÆV"‚“²—FFW%&VfW&Væ6Tf–ÆW2æFDÆÂ†–×÷'FVB“°Ð¢—FFW%&VfW&Væ6Tf–ÆRÒ–×÷'FVBævWBƒ“°Ð¢—FFW%&VfW&Væ6U7G&VæwF‡2ÒæWrfÆöE¶–×÷'FVBç6—¦R‚•Ó°Ð¢¦fçWF–Âä'&—2æf–ÆÂ†—FFW%&VfW&Væ6U7G&VæwF‡2Â—FFW%7G&VæwF‚“°Ð¢W'6—7D—FFW%&VfW&Væ6U7G&VæwF‡2‚“°Ð¢7G&–æt'V–ÆFW"F‡2ÒæWr7G&–æt'V–ÆFW"‚“°Ð¢f÷"„f–ÆRb¢–×÷'FVB’²–b‡F‡2æÆVæwF‚‚’â’F‡2æVæB‚wÂr“²F‡2æVæB†bævWD'6öÇWFUF‚‚’“²ÐÐ¢&Vg2æVF—B‚’çWE7G&–ær‚&—öFFW%÷&VfW&Væ6R"Â—FFW%&VfW&Væ6Tf–ÆRævWD'6öÇWFUF‚‚’Ð¢çWE7G&–ær‚&—öFFW%÷&VfW&Væ6W2"ÂF‡2çFõ7G&–ær‚’’æÇ’‚“°Ð¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â$•ÔFFW"ËŽÊÉÛNºûŽÊx"²–×÷'FVBç6—¦R‚’².ÉêRÊÉê^¹
‚"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷t—FFW%&VfW&Væ6U&öÆTF–Æör‚“²Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ËŽÊÉÛNºûŽÊxÊÉêRÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µôTD•Eô”ÔtR’°Ð¢F6µ'VçF–ÖRæFV6öFTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’’’°Ð¢&—FÖ&×Ò&—FÖf7F÷'’æFV6öFU7G&VÒ†–â“°Ð¢'VäöåV•F‡&VB‚‚’Óâ°Ð¢VF—E6÷W&6T&—FÖÒ&×°Ð¢VF—D†—7F÷'’ç&W6WB†&×“°Ð¢6†÷t6ö×&TgFW"ÒfÇ6S°Ð¢6†÷tVF—E67&VVâ‚“°Ð¢Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ÉÛNºûŽÊxºÎ¹9ÂÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µõtT%Dôôåô”ÔtR’°Ð¢f–æÂf–ÆR&ö¦V7BÒ7F—fUvV'Fööå&ö¦V7C°Ð¢f–æÂ–çB66VæT–æFW‚Ò7F—fUvV'Fööå66VæT–æFWƒ°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢–b‡&ö¦V7BÓÒçVÆÂÇÂ66VæT–æFW‚Â’F‡&÷ræWr”ôW†6WF–öâ‚.Éê^º›NÉÛBÈJØ9Þ¹	ŽÊxÉX®ÉYŽÈ«^¸¸Ž¸ºB"“°Ð¢Æ—7CÅ&ö¦V7DÖævW"å66VæSâ66VæW2Ò&ö¦V7G2æÆöE66VæW2‡&ö¦V7B“°Ð¢–b‡66VæT–æFW‚ãÒ66VæW2ç6—¦R‚’’F‡&÷ræWr”ôW†6WF–öâ‚.Éê^º›NÉØBËîÉØBÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢&ö¦V7DÖævW"å66VæR66VæRÒ66VæW2ævWB‡66VæT–æFW‚“°Ð¢f–ÆRF—"ÒæWrf–ÆR‡&ö¦V7BÂ&–ÖvW2"“°Ð¢–b‚F—"æW†—7G2‚’bbF—"æÖ¶F—'2‚’’F‡&÷ræWr”ôW†6WF–öâ‚.Éê^º›BÉÛNºûŽÊxØûN¸ÙNº[ÂºxÎ¹:BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢f–ÆR÷WBÒæWrf–ÆR†F—"Â'66VæUò"²66VæRæ–B²"æ–Ör"“°Ð¢f–ÆRFV×ÒæWrf–ÆR†÷WBævWEF‚‚’²"ç'B"“°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡W&’“°Ð¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ‡FV×’’’°Ð¢–b†–âÓÒçVÆÂ’F‡&÷ræWr”ôW†6WF–öâ‚.ÉÛNºûŽÊxº[ÂÉ{BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢'—FUµÒ'VbÒæWr'—FU³cB¢#EÓ²–çBã°Ð¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ÒÓ’÷2çw&—FR†'VbÂÂâ“°Ð¢ÐÐ¢–b‚FV×æ—4f–ÆR‚’ÇÂFV×æÆVæwF‚‚’ÓÒ’F‡&÷ræWr”ôW†6WF–öâ‚.»˜‚ÉÛNºûŽÊxØÈÎÉÛÎÉè^¸¸Ž¸ºB"“°Ð¢¦fææ–òæf–ÆRäf–ÆW2æÖ÷fR‡FV×çFõF‚‚’Â÷WBçFõF‚‚’Â¦fææ–òæf–ÆRå7FæF&D6÷”÷F–öâå$UÄ4UôU„•5D”är“°Ð¢66VæRæ–ÖvUF‚Ò÷WBævWD'6öÇWFUF‚‚“°Ð¢&ö¦V7G2ç6fU66VæW2‡&ö¦V7BÂ66VæW2“°Ð¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â.Éê^º›BÉÛNºûŽÊx«É{«+¹	ŽÉxŽÈ«^¸¸Ž¸ºB"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷u&ö¦V7DFWF–Â‡&ö¦V7B“²Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.Éê^º›BÉÛNºûŽÊx«ÊŽÉŠN«‹ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÒVÇ6R–b‡&WÓÒ$Uõ”4µôÄõ$ôDD4UB’°Ð¢f–æÂ7G&–ær&ö¦V7D–BÒVæF–ætÆ÷&&ö¦V7D–C°Ð¢F6µ'VçF–ÖRæf–ÆTW†V7WF÷"‚’ç7V&Ö—B‚‚’Óâ°Ð¢G'’°Ð¢–b‡&ö¦V7D–BÓÒçVÆÂÇÂ&ö¦V7D–Bæ—4V×G’‚’’F‡&÷ræWr”ôW†6WF–öâ‚$Æõ$ÙHNºÎÊ	ÞØ«Ž«ÈJØ9Þ¹	ŽÊxÉX®ÉYŽÈ«^¸¸Ž¸ºB"“°Ð¢f–ÆR&ö¦V7DF—"ÒæWrf–ÆR†Æ÷&2çG&–æ–ætF—&V7F÷'’‚’Â&ö¦V7D–B“°Ð¢Æ÷&G&–æ–æu&ö¦V7B&ö¦V7BÒÆ÷&G&–æ–æu&ö¦V7BæÆöB‡&ö¦V7DF—"“°Ð¢f–ÆR–ÖvTF—"ÒæWrf–ÆR‡&ö¦V7DF—"Â&–ÖvW2"“°Ð¢–b‚–ÖvTF—"æW†—7G2‚’bb–ÖvTF—"æÖ¶F—'2‚’’F‡&÷ræWr”ôW†6WF–öâ‚.ÙYžÈ«RÉÛNºûŽÊxØûN¸ÙNº[ÂºxÎ¹:BÈ‰‚ÉxnÈ«^¸¸Ž¸ºB"“°Ð¢Æ—7CÅW&“âW&—2ÒæWr'&”Æ—7CÃâ‚“°Ð¢–b†FFævWD6Æ—FF‚’ÒçVÆÂ’°Ð¢f÷"†–çB’Ò²’ÂFFævWD6Æ—FF‚’ævWD—FVÔ6÷VçB‚“²’²²’W&—2æFB†FFævWD6Æ—FF‚’ævWD—FVÔB†’’ævWEW&’‚’“°Ð¢ÒVÇ6R–b†FFævWDFF‚’ÒçVÆÂ’W&—2æFB†FFævWDFF‚’“°Ð¢ÖÅ7G&–ærÂ7G&–æsâ6VÆV7FVD6F–öç2ÒæWr¦fçWF–Âä†6„ÖÃâ‚“°Ð¢f÷"…W&’6VÆV7FVB¢W&—2’°Ð¢7G&–ærF—7Æ”æÖRÒFö7VÖVçDF—7Æ”æÖR‡6VÆV7FVB“°Ð¢–b‚F—7Æ”æÖRçFôÆ÷vW$66R„Æö6ÆRå$ôõB’æVæG5v—F‚‚"çG‡B"’’6öçF–çVS°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡6VÆV7FVB“°Ð¢¦fæ–òå&VFW"&VFW"Ò–âÓÒçVÆÂòçVÆÀÐ¢¢æWr¦fæ–òä–çWE7G&VÕ&VFW"†–âÂ¦fææ–òæ6†'6WBå7FæF&D6†'6WG2åUDeó‚’’°Ð¢–b‡&VFW"ÓÒçVÆÂ’6öçF–çVS°Ð¢7G&–æt'V–ÆFW"FW‡BÒæWr7G&–æt'V–ÆFW"‚“°Ð¢6†%µÒ6†'2ÒæWr6†%³C“eÓ°Ð¢–çB6÷VçC°Ð¢v†–ÆR‚†6÷VçBÒ&VFW"ç&VB†6†'2’’ÒÓ’FW‡BæVæB†6†'2ÂÂ6÷VçB“°Ð¢7G&–ær6F–öâÒFF6WD6F–öäÖF6†W"ææ÷&ÖÆ—¦R‡FW‡BçFõ7G&–ær‚’“°Ð¢–b‚6F–öâæ—4V×G’‚’’6VÆV7FVD6F–öç2çWB„FF6WD6F–öäÖF6†W"æ¶W’†F—7Æ”æÖR’Â6F–öâ“°Ð¢ÐÐ¢ÐÐ¢–çBFFVBÒ°Ð¢f÷"…W&’6VÆV7FVB¢W&—2’°Ð¢7G&–ærF—7Æ”æÖRÒFö7VÖVçDF—7Æ”æÖR‡6VÆV7FVB“°Ð¢–b†F—7Æ”æÖRçFôÆ÷vW$66R„Æö6ÆRå$ôõB’æVæG5v—F‚‚"çG‡B"’’6öçF–çVS°Ð¢7G&–ærf–ÆVæÖRÒ&–ÖvUò"²7—7FVÒæ7W'&VçEF–ÖTÖ–ÆÆ—2‚’²%ò"²FFVB²"æ–Ör#°Ð¢f–ÆR÷WBÒæWrf–ÆR†–ÖvTF—"Âf–ÆVæÖR“°Ð¢f–ÆRFV×ÒæWrf–ÆR†÷WBævWEF‚‚’²"ç'B"“°Ð¢G'’†¦fæ–òä–çWE7G&VÒ–âÒvWD6öçFVçE&W6öÇfW"‚’æ÷Vä–çWE7G&VÒ‡6VÆV7FVB“°Ð¢¦fæ–òä÷WGWE7G&VÒ÷2ÒæWr¦fæ–òä'VffW&VD÷WGWE7G&VÒ†æWr¦fæ–òäf–ÆT÷WGWE7G&VÒ‡FV×’’’°Ð¢–b†–âÓÒçVÆÂ’6öçF–çVS°Ð¢'—FUµÒ'VbÒæWr'—FU³cB¢#EÓ²–çBã°Ð¢v†–ÆR‚†âÒ–âç&VB†'Vb’’ÒÓ’÷2çw&—FR†'VbÂÂâ“°Ð¢ÐÐ¢–b‚FV×æ—4f–ÆR‚’ÇÂFV×æÆVæwF‚‚’ÓÒ’²FV×æFVÆWFR‚“²6öçF–çVS²ÐÐ¢¦fææ–òæf–ÆRäf–ÆW2æÖ÷fR‡FV×çFõF‚‚’Â÷WBçFõF‚‚’Â¦fææ–òæf–ÆRå7FæF&D6÷”÷F–öâå$UÄ4UôU„•5D”är“°Ð¢G'’°Ð¢&—FÖ6†V6²Ò&—FÖf7F÷'’æFV6öFTf–ÆR†÷WBævWD'6öÇWFUF‚‚’“°Ð¢–b†6†V6²ÓÒçVÆÂ’²÷WBæFVÆWFR‚“²6öçF–çVS²ÐÐ¢6†V6²ç&V7–6ÆR‚“°Ð¢Ò6F6‚„W†6WF–öâ–çfÆ–B’²÷WBæFVÆWFR‚“²6öçF–çVS²ÐÐ¢7G&–ær6F–öâÒ6VÆV7FVD6F–öç2ævWB„FF6WD6F–öäÖF6†W"æ¶W’†F—7Æ”æÖR’“°Ð¢&ö¦V7BæFD–ÖvR†÷WBÂ6F–öâÓÒçVÆÂÇÂ6F–öâæ—4V×G’‚’ò&ö¦V7BçG&–vvW%v÷&G2¢6F–öâ“°Ð¢FFVB²³°Ð¢ÐÐ¢&ö¦V7Bç6fR‡&ö¦V7DF—"“°Ð¢–çB–×÷'FVBÒFFVC°Ð¢–çB6F–öç2Ò6VÆV7FVD6F–öç2ç6—¦R‚“°Ð¢'VäöåV•F‡&VB‚‚’Óâ²Fö7BæÖ¶UFW‡B‡F†—2Â.ÙYžÈ«RÉÛNºûŽÊx"²–×÷'FVB².«	ÂËiN«¹
‚ŽËªÈY‚"²6F–öç2².«	ÂºzNËšÒ’"ÂFö7BäÄTäuD…õ4„õ%B’ç6†÷r‚“²6†÷tÖöFVÅ7F÷&R‚“²Ò“°Ð¢Ò6F6‚„W†6WF–öâR’°Ð¢'VäöåV•F‡&VB‚‚’ÓâFö7BæÖ¶UFW‡B‡F†—2Â.ÙYžÈ«RÉÛNºûŽÊxËiN«ÈºNØÊƒ¢"²RævWDÖW76vR‚’ÂFö7BäÄTäuD…ôÄôär’ç6†÷r‚’“°Ð¢ÐÐ¢Ò“°Ð¢ÐÐ¢ÐÐ Ð¢&—fFR7G&–ærFö7VÖVçDF—7Æ”æÖR…W&’W&’’°Ð¢G'’„7W'6÷"7W'6÷"ÒvWD6öçFVçE&W6öÇfW"‚’çVW'’‡W&’ÀÐ¢æWr7G&–æuµ×´÷Væ&ÆT6öÇVÖç2äD•5Ä•ôäÔWÒÂçVÆÂÂçVÆÂÂçVÆÂ’’°Ð¢–b†7W'6÷"ÒçVÆÂbb7W'6÷"æÖ÷fUFôf—'7B‚’’°Ð¢–çB–æFW‚Ò7W'6÷"ævWD6öÇVÖä–æFW‚„÷Væ&ÆT6öÇVÖç2äD•5Ä•ôäÔR“°Ð¢–b†–æFW‚ãÒ’°Ð¢7G&–ærfÇVRÒ7W'6÷"ævWE7G&–ær†–æFW‚“°Ð¢–b‡fÇVRÒçVÆÂbbfÇVRçG&–Ò‚’æ—4V×G’‚’’&WGW&âfÇVRçG&–Ò‚“°Ð¢ÐÐ¢ÐÐ¢Ò6F6‚„W†6WF–öâ–væ÷&VB’°Ð¢òò6öÖRFö7VÖVçB&÷f–FW'2Fòæ÷BW‡÷6RD•5Ä•ôäÔS²W6RF†RU$’&VÆ÷ràÐ¢ÐÐ¢7G&–ærfÆÆ&6²ÒW&’ÓÒçVÆÂò""¢W&’ævWDÆ7EF…6VvÖVçB‚“°Ð¢&WGW&âfÆÆ&6²ÓÒçVÆÂò""¢fÆÆ&6³°Ð¢ÐÐ Ð§ÐÐ