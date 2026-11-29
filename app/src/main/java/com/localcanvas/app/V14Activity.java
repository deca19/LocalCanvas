Warning: truncated output (original token count: 36079)
Total output lines: 2477

package com.localcanvas.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
    private static final int REQ_PICK_IP_ADAPTER_REFERENCE = 86;
    private static final int REQ_PICK_WEBTOON_IMAGE = 87;
    private static final int REQ_PICK_LORA_DATASET = 88;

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
    private String activeCharacterLoraId = "";

    // Webtoon scene generation target
    private File activeWebtoonProject;
    private int activeWebtoonSceneIndex = -1;
    private String pendingLoraProjectId = "";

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
                if (genStatusView != null) genStatusView.setText("생성 중... " + p + "%");
                mainHandler.postDelayed(this, 350);
            }
        }
    };

    private final GenerationQueue.QueueObserver queueObserver = new GenerationQueue.QueueObserver() {
        @Override public void onQueueChanged() {
            runOnUiThread(() -> {
                if ("queue".equals(currentTab)) showQueueScreen();
                if (genStatusView != null && generationQueue.currentJob() != null) {
                    genStatusView.setText("생성 중 · 대기 " + generationQueue.pendingCount() + "건");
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
                if (firstSaved != null && activeWebtoonProject != null && activeWebtoonSceneIndex >= 0) {
                    try {
                        List<ProjectManager.Scene> scenes = projects.loadScenes(activeWebtoonProject);
                        if (activeWebtoonSceneIndex < scenes.size()) {
                            scenes.get(activeWebtoonSceneIndex).imagePath = firstSaved.getAbsolutePath();
                            projects.saveScenes(activeWebtoonProject, scenes);
                        }
                    } catch (Exception ignored) {}
                    activeWebtoonProject = null;
                    activeWebtoonSceneIndex = -1;
                }
                final int saved = savedCount;
                DiagnosticsCenter.log("GEN", "완료: " + saved + "장 (" + job.width + "x" + job.height + ")");
                runOnUiThread(() -> {
                    if (images.length > 0) editCompareBitmap = images[0];
                    if (genPreviewView != null && images.length > 0) genPreviewView.setImageBitmap(images[0]);
                    if (genStatusView != null) genStatusView.setText("완료 · " + saved + "장 갤러리 저장됨");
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
                if (genStatusView != null) genStatusView.setText("실패: " + message);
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
            DiagnosticsCenter.log("DL", "설치 완료: " + modelId);
            runOnUiThread(() -> {
                selectedModel = modelId;
                prefs.edit().putString("model", selectedModel).apply();
                Toast.makeText(V14Activity.this, "설치 완료: " + file.getName(), Toast.LENGTH_SHORT).show();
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
        String savedReference = prefs.getString("ip_adapter_reference", "");
        ipAdapterReferenceFile = savedReference.isEmpty() ? null : new File(savedReference);
        String savedReferences = prefs.getString("ip_adapter_references", "");
        if (!savedReferences.isEmpty()) for (String path : savedReferences.split("\\|")) {
            File f = new File(path); if (f.isFile()) ipAdapterReferenceFiles.add(f);
        }
        if (ipAdapterReferenceFiles.isEmpty() && ipAdapterReferenceFile != null && ipAdapterReferenceFile.isFile()) {
            ipAdapterReferenceFiles.add(ipAdapterReferenceFile);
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
        Button qBtn = ui.button("대기열(" + generationQueue.pendingCount() + ")");
        qBtn.setOnClickListener(v -> showQueueScreen());
        header.addView(qBtn, ui.lp(-2, ui.dp(44)));
        Button setBtn = ui.button("⚙");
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
        String[][] tabs = {{"home", "홈"}, {"gen", "생성"}, {"edit", "편집"}, {"reward", "보상"}, {"store", "모델"}, {"studio", "스튜디오"}, {"gallery", "갤러리"}};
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

    private void showHome() {
        screen("home", "LocalCanvas V16.0");
        PerformanceMonitor.Snapshot perf = PerformanceMonitor.capture(this);
        ui.card(content, ui.text("엔진 상태\n" + (engineReady() ? "● " + NativeEngine.nativeRuntimeStatus()
                : "○ 네이티브 엔진 미연결 (APK에 stable-diffusion.cpp 필요)"), 13, engineReady() ? ui.good : ui.warn));
        ui.card(content, ui.text("선택 모델: " + selectedModel
                + "\n활성 LoRA: " + loras.activeLoras().size() + "개"
                + "\nRAM: " + perf.availRamMb + "/" + perf.totalRamMb + " MB · 발열: " + perf.thermalLabel
                + (perf.batteryTempC > 0 ? " (" + perf.batteryTempC + "°C)" : ""), 13, ui.text));
        ui.card(content, ui.text(storage.report(), 13, ui.muted));

        Button go = ui.accentButton("＋ 이미지 생성 시작");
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
        screen("reward", "보상 센터");

        LinearLayout wallet = ui.col();
        wallet.addView(ui.text("내 크레딧", 13, ui.muted));
        TextView balance = ui.text(String.format(Locale.US, "%,d", rewardCredits), 34, ui.accent);
        wallet.addView(balance);
        wallet.addView(ui.text("이미지 생성에 사용할 수 있는 테스트 크레딧", 12, ui.muted));
        ui.card(content, wallet);

        LinearLayout mission = ui.col();
        mission.addView(ui.text("오늘의 리워드", 18, ui.text));
        mission.addView(ui.text("짧은 광고를 직접 시작하고 끝까지 시청하면\n크레딧 5,000을 받을 수 있어요.", 14, ui.text));
        TextView progress = ui.text(String.format(Locale.US, "오늘 시청 %d / 10회", rewardViews), 13, ui.muted);
        mission.addView(progress);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(10);
        bar.setProgress(Math.min(10, rewardViews));
        mission.addView(bar, ui.lp(-1, ui.dp(8)));

        Button watch = ui.accentButton("시청 시작");
        TextView status = ui.text("광고를 자동으로 실행하거나 클릭하지 않습니다.", 12, ui.warn);
        mission.addView(watch, ui.lp(-1, ui.dp(52)));
        mission.addView(status);
        ui.card(content, mission);

        LinearLayout info = ui.col();
        info.addView(ui.text("연동 안내", 16, ui.text));
        info.addView(ui.text("이 화면은 안전한 UI 데모입니다. 실제 서비스에서는\nAdMob·Unity Ads 등 승인된 리워드 광고 SDK를 사용하고,\n검증된 보상 콜백에서만 크레딧을 지급하세요.", 13, ui.muted));
        Button usage = ui.button("크레딧 사용량 보기");
        usage.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("크레딧 사용량")
                .setMessage("현재 잔액: " + String.format(Locale.US, "%,d", rewardCredits) + "\n최근 생성 기능에서 사용할 수 있어요.")
                .setPositiveButton("확인", null).show());
        info.addView(usage);
        ui.card(content, info);

        watch.setOnClickListener(v -> startRewardDemo(balance, progress, bar, status, watch));
    }

    private void startRewardDemo(TextView balance, TextView progress, ProgressBar bar,
                                 TextView status, Button watch) {
        if (rewardViews >= 10) {
            status.setText("오늘의 시청 횟수를 모두 사용했어요.");
            return;
        }
        watch.setEnabled(false);
        final int[] remaining = {5};
        status.setText("시청 중 · " + remaining[0] + "초 남음");
        Runnable tick = new Runnable() {
            @Override public void run() {
                remaining[0]--;
                if (remaining[0] > 0) {
                    status.setText("시청 중 · " + remaining[0] + "초 남음");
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
        progress.setText(String.format(Locale.US, "오늘 시청 %d / 10회", rewardViews));
        bar.setProgress(Math.min(10, rewardViews));
        status.setText("완료 · 크레딧 5,000을 받았어요.");
        watch.setEnabled(rewardViews < 10);
    }

    private void showGenerate() {
        screen("gen", "이미지 생성");
        LinearLayout form = ui.col();
        form.addView(ui.text("모델: " + selectedModel + (selectedVae.isEmpty() ? "" : " · VAE: " + selectedVae), 14, ui.text));

        genPreviewView = new ImageView(this);
        genPreviewView.setAdjustViewBounds(true);
        genPreviewView.setContentDescription("생성된 이미지 미리보기");
        form.addView(genPreviewView, ui.lp(-1, -2));
        genPreviewView.setMinimumHeight(ui.dp(180));
        promptInput = ui.input("프롬프트 (한글 또는 영어 태그)", prefs.getString("prompt", ""));
        negativeInput = ui.input("네거티브 프롬프트", prefs.getString("negative", "lowres, bad anatomy, blurry"));
        ui.field(form, "프롬프트", promptInput);
        ui.field(form, "네거티브 프롬프트", negativeInput);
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
        Button koBtn = ui.button("한글→태그");
        koBtn.setOnClickListener(v -> promptInput.setText(prompts.translateKoreanInput(promptInput.getText().toString())));
        Button conflictBtn = ui.button("중복/충돌");
        conflictBtn.setOnClickListener(v -> {
            String dedup = prompts.deduplicate(promptInput.getText().toString());
            promptInput.setText(dedup);
            List<String> c = prompts.detectConflicts(dedup);
            Toast.makeText(this, c.isEmpty() ? "충돌 없음 (중복 정리됨)" : "충돌 감지: " + String.join(", ", c), Toast.LENGTH_LONG).show();
        });
        Button presetBtn = ui.button("프리셋");
        presetBtn.setOnClickListener(v -> presetDialog());
        Button randomBtn = ui.button("랜덤 태그");
        randomBtn.setOnClickListener(v -> promptInput.append((promptInput.length() == 0 ? "" : ", ") + prompts.randomTags(4)));
        Button mixBtn = ui.button("프롬프트 혼합");
        mixBtn.setOnClickListener(v -> {
            EditText second = ui.input("혼합할 두 번째 프롬프트", "");
            new AlertDialog.Builder(this).setTitle("프롬프트 혼합").setView(second)
                    .setPositiveButton("혼합", (d, w) -> promptInput.setText(prompts.mix(promptInput.getText().toString(), second.getText().toString(), 0.5f)))
                    .setNegativeButton("취소", null).show();
        });
        pTools.addView(koBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(conflictBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(presetBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(randomBtn, ui.lp(0, ui.dp(44), 1));
        pTools.addView(mixBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(pTools);
        LinearLayout tagTools = ui.row();
        Button favoriteTagBtn = ui.button("현재 태그 즐겨찾기");
        favoriteTagBtn.setOnClickListener(v -> {
            String raw = promptInput.getText().toString();
            int comma = raw.lastIndexOf(',');
            String tag = raw.substring(comma + 1).trim();
            if (tag.isEmpty()) {
                Toast.makeText(this, "프롬프트 끝에 저장할 태그를 입력하세요.", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean active = prompts.toggleFavorite(tag);
            favoriteTagBtn.setText(active ? "즐겨찾기 해제" : "현재 태그 즐겨찾기");
            Toast.makeText(this, active ? "태그를 즐겨찾기에 추가했습니다." : "태그 즐겨찾기를 해제했습니다.", Toast.LENGTH_SHORT).show();
        });
        Button customTagBtn = ui.button("사용자 태그 저장");
        customTagBtn.setOnClickListener(v -> {
            String raw = promptInput.getText().toString();
            int comma = raw.lastIndexOf(',');
            String tag = raw.substring(comma + 1).trim();
            if (tag.isEmpty()) {
                Toast.makeText(this, "프롬프트 끝에 저장할 사용자 태그를 입력하세요.", Toast.LENGTH_SHORT).show();
                return;
            }
            prompts.addCustomTag(tag);
            Toast.makeText(this, "사용자 태그로 저장했습니다.", Toast.LENGTH_SHORT).show();
        });
        tagTools.addView(favoriteTagBtn, ui.lp(0, ui.dp(44), 1));
        tagTools.addView(customTagBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(tagTools);
        TextView tokenCountView = ui.text("추정 태그 토큰: " + prompts.estimatedTokenCount(promptInput.getText().toString()), 12, ui.muted);
        form.addView(tokenCountView);
        promptInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tokenCountView.setText("추정 태그 토큰: " + prompts.estimatedTokenCount(s.toString()));
            }
            public void afterTextChanged(Editable e) {}
        });

        LinearLayout cTools = ui.row();
        Button charBtn = ui.button("캐릭터 삽입");
        charBtn.setOnClickListener(v -> characterDialog());
        Button loraBtn = ui.button("활성 LoRA(" + loras.activeLoras().size() + ")");
        loraBtn.setOnClickListener(v -> { storeFilter = "lora"; showModelStore(); });
        Button lastSeedBtn = ui.button("마지막 Seed");
        lastSeedBtn.setOnClickListener(v -> {
            long last = prefs.getLong("last_seed", -1L);
            if (seedInput != null) seedInput.setText(String.valueOf(last));
        });
        cTools.addView(charBtn, ui.lp(0, ui.dp(44), 1));
        cTools.addView(loraBtn, ui.lp(0, ui.dp(44), 1));
        cTools.addView(lastSeedBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(cTools);

        LinearLayout qualRow = ui.row();
        Button qFast = ui.button("빠름(12)");
        qFast.setOnClickListener(v -> { stepsInput.setText("12"); cfgInput.setText("6.0"); });
        Button qBal = ui.button("균형(20)");
        qBal.setOnClickListener(v -> { stepsInput.setText("20"); cfgInput.setText("7.0"); });
        Button qHigh = ui.button("고품질(30)");
        qHigh.setOnClickListener(v -> { stepsInput.setText("30"); cfgInput.setText("7.5"); });
        qualRow.addView(qFast, ui.lp(0, ui.dp(40), 1));
        qualRow.addView(qBal, ui.lp(0, ui.dp(40), 1));
        qualRow.addView(qHigh, ui.lp(0, ui.dp(40), 1));
        ui.field(form, "품질 프리셋", qualRow);

        LinearLayout ratioRow = ui.row();
        String[][] ratios = {{"1:1", "512", "512"}, {"3:4", "576", "768"}, {"16:9", "768", "432"}, {"SDXL", "1024", "1024"}};
        for (String[] r : ratios) {
            Button rb = ui.button(r[0]);
            rb.setOnClickListener(v -> { widthInput.setText(r[1]); heightInput.setText(r[2]); });
            ratioRow.addView(rb, ui.lp(0, ui.dp(40), 1));
        }
        ui.field(form, "비율 프리셋", ratioRow);

        widthInput = numericInput("가로 (64~2048)", prefs.getString("width", "512"));
        heightInput = numericInput("세로 (64~2048)", prefs.getString("height", "512"));
        LinearLayout dimRow = ui.row();
        dimRow.addView(widthInput, ui.lp(0, ui.dp(48), 1));
        dimRow.addView(heightInput, ui.lp(0, ui.dp(48), 1));
        ui.field(form, "해상도 (8의 배수)", dimRow);

        stepsInput = numericInput("Steps (1~200)", prefs.getString("steps", "20"));
        cfgInput = numericInput("CFG (1~30)", prefs.getString("cfg", "7.0"));
        seedInput = numericInput("Seed (-1=랜덤)", prefs.getString("seed", "-1"));
        LinearLayout optRow = ui.row();
        optRow.addView(stepsInput, ui.lp(0, ui.dp(48), 1));
        optRow.addView(cfgInput, ui.lp(0, ui.dp(48), 1));
        optRow.addView(seedInput, ui.lp(0, ui.dp(48), 1));
        ui.field(form, "Steps · CFG · Seed", optRow);

        batchInput = numericInput("Batch (1~8)", prefs.getString("batch", "1"));
        clipSkipInput = numericInput("CLIP Skip (1~12)", prefs.getString("clip_skip", "1"));
        LinearLayout advNumRow = ui.row();
        advNumRow.addView(batchInput, ui.lp(0, ui.dp(48), 1));
        advNumRow.addView(clipSkipInput, ui.lp(0, ui.dp(48), 1));
        ui.field(form, "배치 수 · CLIP Skip", advNumRow);

        watch(widthInput, "width"); watch(heightInput, "height");
        watch(stepsInput, "steps"); watch(cfgInput, "cfg"); watch(seedInput, "seed");
        watch(batchInput, "batch"); watch(clipSkipInput, "clip_skip");

        LinearLayout sampRow = ui.row();
        Button sampBtn = ui.button("샘플러: " + selectedSampler);
        sampBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("샘플러 선택")
                .setItems(SAMPLERS, (d, w) -> { selectedSampler = SAMPLERS[w]; prefs.edit().putString("sampler", selectedSampler).apply(); sampBtn.setText("샘플러: " + selectedSampler); }).show());
        Button schedBtn = ui.button("스케줄러: " + selectedScheduler);
        schedBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("스케줄러 선택")
                .setItems(SCHEDULERS, (d, w) -> { selectedScheduler = SCHEDULERS[w]; prefs.edit().putString("scheduler", selectedScheduler).apply(); schedBtn.setText("스케줄러: " + selectedScheduler); }).show());
        sampRow.addView(sampBtn, ui.lp(0, ui.dp(44), 1));
        sampRow.addView(schedBtn, ui.lp(0, ui.dp(44), 1));
        form.addView(sampRow);

        CheckBox hiresCb = new CheckBox(this);
        hiresCb.setText("Hires.fix 2단계 고해상도 (1.5x)");
        hiresCb.setTextColor(ui.text);
        hiresCb.setChecked(prefs.getBoolean("hires", false));
        hiresCb.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("hires", c).apply());
        form.addView(hiresCb);

        LinearLayout ipRow = ui.row();
        CheckBox ipCb = new CheckBox(this);
        ipCb.setText("IP-Adapter 참조 사용");
        ipCb.setTextColor(ui.text);
        ipCb.setChecked(ipAdapterEnabled);
        ipCb.setOnCheckedChangeListener((b, c) -> {
            ipAdapterEnabled = c;
            prefs.edit().putBoolean("ip_adapter_enabled", c).apply();
        });
        Button ipRefBtn = ui.button(ipAdapterReferenceFiles.size() > 1 ? "참조 이미지 " + ipAdapterReferenceFiles.size() + "장"
                : (ipAdapterReferenceFile != null && ipAdapterReferenceFile.isFile() ? "참조 이미지 변경" : "참조 이미지 선택"));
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
        form.addView(ui.text("IP-Adapter는 설치된 SD1.5 모델과 이미지 인코더가 모두 필요합니다. 현재 JNI는 참조 이미지와 어댑터 모델만 전달하며, 인코더 별도 경로는 아직 엔진 계약에 없습니다.", 11, ui.muted));



        genProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        genProgressBar.setMax(100);
        genProgressBar.setVisibility(View.GONE);
        form.addView(genProgressBar);

        genStatusView = ui.text("대기 중", 13, ui.muted);
        form.addView(genStatusView);

        generateBtn = ui.accentButton("실제 이미지 생성 / 대기열 추가");
        generateBtn.setOnClickListener(v -> enqueueGeneration(null, null, null, "none", 0.75f, 0.8f));
        form.addView(generateBtn, ui.lp(-1, ui.dp(50)));

        Button compareParamsBtn = ui.button("파라미터 비교 생성 (대기열)");
        compareParamsBtn.setOnClickListener(v -> showParameterComparisonDialog());
        form.addView(compareParamsBtn, ui.lp(-1, ui.dp(46)));

        cancelBtn = ui.button("현재 생성 중단 및 대기열 비우기");
        cancelBtn.setVisibility(generationQueue.currentJob() != null ? View.VISIBLE : View.GONE);
        cancelBtn.setOnClickListener(v -> {
            generationQueue.cancelPending();
            if (NativeEngine.isNativeLibraryLoaded()) NativeEngine.nativeCancel();
            genStatusView.setText("취소 요청됨");
        });
        form.addView(cancelBtn, ui.lp(-1, ui.dp(46)));
        ui.card(content, form);
    }

    private void showParameterComparisonDialog() {
        LinearLayout box = ui.col();
        EditText steps = ui.input("Steps 목록 (예: 12,20,30)", stepsInput == null ? "20" : stepsInput.getText().toString());
        EditText cfg = ui.input("CFG 목록 (예: 6,7,8)", cfgInput == null ? "7" : cfgInput.getText().toString());
        EditText seed = ui.input("Seed 목록 (-1=각 작업 랜덤)", seedInput == null ? "-1" : seedInput.getText().toString());
        box.addView(steps);
        box.addView(cfg);
        box.addView(seed);
        box.addView(ui.text("현재 모델·프롬프트·LoRA·편집 설정을 유지하고 Steps/CFG만 비교합니다. 실제 생성 작업이므로 모델과 엔진이 필요합니다.", 12, ui.muted));
        new AlertDialog.Builder(this).setTitle("생성 파라미터 비교")
                .setView(box)
                .setPositiveButton("대기열에 추가", (d, w) -> {
                    try {
                        List<GenerationComparisonPlan.Variant> plan = GenerationComparisonPlan.parseCartesian(
                                steps.getText().toString(), cfg.getText().toString(), seed.getText().toString(), 32);
                        String oldSteps = stepsInput.getText().toString();
                        String oldCfg = cfgInput.getText().toString();
                        String oldSeed = seedInput.getText().toString();
                        for (GenerationComparisonPlan.Variant variant : plan) {
                            stepsInput.setText(String.valueOf(variant.steps));
                            cfgInput.setText(String.valueOf(variant.cfg));
                            seedInput.setText(String.valueOf(variant.seed));
                            enqueueGeneration(null, null, null, "none", 0.75f, 0.8f);
                        }
                        stepsInput.setText(oldSteps);
                        cfgInput.setText(oldCfg);
                        seedInput.setText(oldSeed);
                        Toast.makeText(this, plan.size() + "개 비교 작업을 대기열에 추가했습니다.", Toast.LENGTH_SHORT).show();
                    } catch (RuntimeException e) {
                        Toast.makeText(this, "비교 설정 오류: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("취소", null).show();
    }

    private void showEditScreen() {
        screen("edit", "편집 · Inpaint · Outpaint · ControlNet");
        LinearLayout box = ui.col();
        if (editSourceBitmap != null && editHistory.current() == null) editHistory.reset(editSourceBitmap);

        LinearLayout topRow = ui.row();
        Button pickBtn = ui.button("이미지 불러오기");
        pickBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_PICK_EDIT_IMAGE);
        });
        Button compareBtn = ui.button("전/후 비교");
        topRow.addView(pickBtn, ui.lp(0, ui.dp(44), 1));
        topRow.addView(compareBtn, ui.lp(0, ui.dp(44), 1));
        box.addView(topRow);

        MaskCanvasView maskView = new MaskCanvasView(this);
        if (editSourceBitmap != null) {
            maskView.setBackgroundBitmap(showCompareAfter && editCompareBitmap != null ? editCompareBitmap : editSourceBitmap);
        }
        compareBtn.setOnClickListener(v -> {
            if (editSourceBitmap == null || editCompareBitmap == null) {
                Toast.makeText(this, "비교할 원본과 생성 결과 이미지가 필요합니다.", Toast.LENGTH_SHORT).show();
                return;
            }
            showCompareAfter = !showCompareAfter;
            maskView.setBackgroundBitmap(showCompareAfter ? editCompareBitmap : editSourceBitmap);
            Toast.makeText(this, showCompareAfter ? "편집 후" : "원본", Toast.LENGTH_SHORT).show();
        });
        box.addView(maskView, ui.lp(-1, ui.dp(270)));

        LinearLayout brushRow = ui.row();
        Button brushBtn = ui.button("브러시");
        brushBtn.setOnClickListener(v -> maskView.setEraseMode(false));
        Button eraseBtn = ui.button("지우개");
        eraseBtn.setOnClickListener(v -> maskView.setEraseMode(true));
        Button undoBtn = ui.button("실행취소");
        undoBtn.setOnClickListener(v -> maskView.undo());
        Button redoBtn = ui.button("다시실행");
        redoBtn.setOnClickListener(v -> maskView.redo());
        Button clearBtn = ui.button("초기화");
        clearBtn.setOnClickListener(v -> maskView.clearMask());
        Button invertBtn = ui.button("마스크 반전");
        invertBtn.setOnClickListener(v -> maskView.invertMask());
        for (Button b : new Button[]{brushBtn, eraseBtn, undoBtn, redoBtn, clearBtn, invertBtn}) {
            brushRow.addView(b, ui.lp(0, ui.dp(42), 1));
        }
        box.addView(brushRow);

        TextView brushSizeLabel = ui.text("브러시 크기: 32px", 12, ui.muted);
        SeekBar brushSizeBar = new SeekBar(this);
        brushSizeBar.setMax(134);
        brushSizeBar.setProgress(26);
        brushSizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                float size = 6f + p;
                maskView.setBrushSize(size);
                brushSizeLabel.setText("브러시 크기: " + Math.round(size) + "px");
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(brushSizeLabel);
        box.addView(brushSizeBar);
        TextView opacityLabel = ui.text("브러시 불투명도: 100%", 12, ui.muted);
        …16079 tokens truncated…
            dlg.dismiss();
            showGallery();
        });
        dlg.show();
    }

    /** Restores persisted generation controls without claiming that expired input files still exist. */
    private void restoreGenerationSettings(JSONObject o) {
        String modelId = o.optString("model_id", "");
        ModelManager.Model restoredModel = modelId.isEmpty() ? null : models.find(modelId);
        if (restoredModel != null && restoredModel.isInstalled()) selectedModel = restoredModel.id;
        String vaeId = o.optString("vae_id", "");
        ModelManager.Model restoredVae = vaeId.isEmpty() ? null : models.find(vaeId);
        if (restoredVae != null && restoredVae.isInstalled()) selectedVae = restoredVae.id;
        selectedSampler = o.optString("sampler", selectedSampler);
        selectedScheduler = o.optString("scheduler", selectedScheduler);
        prefs.edit()
                .putString("prompt", o.optString("prompt", ""))
                .putString("negative", o.optString("negative", ""))
                .putString("width", String.valueOf(o.optInt("width", 512)))
                .putString("height", String.valueOf(o.optInt("height", 512)))
                .putString("steps", String.valueOf(o.optInt("steps", 20)))
                .putString("cfg", String.valueOf(o.optDouble("cfg", 7.0)))
                .putString("seed", String.valueOf(o.optLong("seed", -1L)))
                .putString("batch", String.valueOf(o.optInt("batch", 1)))
                .putString("clip_skip", String.valueOf(o.optInt("clip_skip", 1)))
                .putString("sampler", selectedSampler)
                .putString("scheduler", selectedScheduler)
                .putBoolean("hires", o.optBoolean("hires", false))
                .apply();
    }

    private void showSettings() {
        screen("settings", "설정 · 저장공간 · 진단");
        PerformanceMonitor.Snapshot perf = PerformanceMonitor.capture(this);

        LinearLayout perfCard = ui.col();
        perfCard.addView(ui.text("시스템 진단\n" + (engineReady() ? NativeEngine.nativeBackendStatus() : "네이티브 라이브러리 없음")
                + "\nRAM: " + perf.availRamMb + "/" + perf.totalRamMb + " MB · 발열: " + perf.thermalLabel
                + "\n권장 스레드: " + perf.recommendedThreads, 13, ui.text));

        CheckBox vkCb = new CheckBox(this);
        vkCb.setText("Vulkan GPU 가속 사용 (권장)");
        vkCb.setTextColor(ui.text);
        vkCb.setChecked(prefs.getBoolean("use_vulkan", true));
        vkCb.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("use_vulkan", c).apply());
        perfCard.addView(vkCb);

        CheckBox cpuCb = new CheckBox(this);
        cpuCb.setText("Vulkan 실패 시 CPU 폴백 허용");
        cpuCb.setTextColor(ui.text);
        cpuCb.setChecked(prefs.getBoolean("cpu_fallback", true));
        cpuCb.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("cpu_fallback", c).apply());
        perfCard.addView(cpuCb);

        CheckBox lowMemCb = new CheckBox(this);
        lowMemCb.setText("저메모리 모드 (VAE Tiling + Direct Conv)");
        lowMemCb.setTextColor(ui.text);
        lowMemCb.setChecked(prefs.getBoolean("low_mem_mode", perf.recommendLowMemMode));
        lowMemCb.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("low_mem_mode", c).apply());
        perfCard.addView(lowMemCb);

        Button themeBtn = ui.button(ui.dark ? "라이트 테마로 전환" : "다크 테마로 전환");
        themeBtn.setOnClickListener(v -> {
            boolean next = !ui.dark;
            prefs.edit().putBoolean("dark_theme", next).apply();
            ui = new UiKit(this, next);
            showSettings();
        });
        perfCard.addView(themeBtn);
        ui.card(content, perfCard);

        LinearLayout storCard = ui.col();
        storCard.addView(ui.text("저장 공간 센터\n" + storage.report(), 13, ui.muted));
        Button cleanBtn = ui.button("캐시 및 임시 파일 정리");
        cleanBtn.setOnClickListener(v -> {
            int n = storage.cleanCacheAndOrphans();
            Toast.makeText(this, n + "개 파일 정리됨", Toast.LENGTH_SHORT).show();
            showSettings();
        });
        Button dupBtn = ui.button("중복 모델 SHA-256 검사");
        dupBtn.setOnClickListener(v -> TaskRuntime.fileExecutor().submit(() -> {
            List<String> dups = storage.findDuplicateModels();
            runOnUiThread(() -> Toast.makeText(this, dups.isEmpty() ? "중복 모델 없음" : "중복 발견: " + String.join(", ", dups), Toast.LENGTH_LONG).show());
        }));
        Button backupBtn = ui.button("설정/스튜디오 JSON 백업");
        backupBtn.setOnClickListener(v -> TaskRuntime.fileExecutor().submit(() -> {
            try {
                File f = storage.exportBackup(characters);
                runOnUiThread(() -> Toast.makeText(this, "백업 완료: " + f.getName(), Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }));
        Button restoreBtn = ui.button("최신 백업 복원");
        restoreBtn.setOnClickListener(v -> {
            boolean ok = storage.restoreLatestBackup(characters);
            if (ok) {
                boolean queueReloaded = generationQueue.reloadFromDiskIfIdle(new GenerationQueue.Listener() {
                    public void started(int index, int total) { mainHandler.post(progressPoller); }
                    public void completed(Bitmap image, int index) {}
                    public void failed(String message, int index) {}
                });
                Toast.makeText(this, queueReloaded
                        ? "캐릭터/설정/대기열 복원 완료"
                        : "캐릭터/설정 복원 완료 · 실행 중인 대기열은 다음 앱 시작에 적용됩니다.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "복원할 백업 파일이 없습니다.", Toast.LENGTH_SHORT).show();
            }
        });
        Button diagBtn = ui.button("진단 리포트 내보내기 (개인정보 제외)");
        diagBtn.setOnClickListener(v -> TaskRuntime.fileExecutor().submit(() -> {
            try {
                File f = DiagnosticsCenter.exportSanitizedReport(this);
                runOnUiThread(() -> Toast.makeText(this, "리포트 저장: " + f.getName(), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }));
        Button shareDiagBtn = ui.button("진단 리포트 공유");
        shareDiagBtn.setOnClickListener(v -> TaskRuntime.fileExecutor().submit(() -> {
            try {
                File f = DiagnosticsCenter.exportSanitizedReport(this);
                runOnUiThread(() -> {
                    try {
                        DiagnosticsCenter.shareSanitizedReport(this, f);
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }));
        storCard.addView(cleanBtn);
        storCard.addView(dupBtn);
        storCard.addView(backupBtn);
        storCard.addView(restoreBtn);
        storCard.addView(diagBtn);
        storCard.addView(shareDiagBtn);
        ui.card(content, storCard);
    }

    private void enqueueGeneration(Bitmap initBmp, Bitmap maskBmp, Bitmap ctrlBmp, String ctrlType, float strength, float ctrlStrength) {
        if (ipAdapterEnabled) {
            List<LoraManager.LoraEntry> activeLoras = loras.activeLoras();
            if (!activeLoras.isEmpty() || ctrlBmp != null || initBmp != null || prefs.getBoolean("hires", false)) {
                Toast.makeText(this, "현재 IP-Adapter 그래프는 LoRA·ControlNet·Hires.fix·Img2Img와 함께 사용할 수 없습니다. 설정을 먼저 조정하세요.", Toast.LENGTH_LONG).show();
                return;
            }
        }
        if (!engineReady()) {
            Toast.makeText(this, "네이티브 엔진(stable-diffusion.cpp)이 없는 APK입니다.", Toast.LENGTH_LONG).show();
            return;
        }
        ModelManager.Model model = models.find(selectedModel);
        if (model == null || !model.isInstalled()) {
            Toast.makeText(this, "모델 화면에서 설치된 모델을 선택하세요.", Toast.LENGTH_LONG).show();
            showModelStore();
            return;
        }
        String rawPrompt = promptInput != null ? promptInput.getText().toString().trim() : prefs.getString("prompt", "");
        if (rawPrompt.isEmpty()) {
            Toast.makeText(this, "프롬프트를 입력하세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<LoraManager.LoraEntry> active = loras.activeLoras();
        final String[] loraPaths = new String[active.size()];
        final float[] loraWeights = new float[active.size()];
        final java.util.List<String> triggerParts = new java.util.ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            LoraManager.LoraEntry e = active.get(i);
            loraPaths[i] = e.file.getAbsolutePath();
            loraWeights[i] = e.weight;
            if (e.triggerWords != null && !e.triggerWords.trim().isEmpty()) triggerParts.add(e.triggerWords.trim());
        }
        String triggers = String.join(", ", triggerParts);
        String finalPrompt = triggers.isEmpty() ? rawPrompt : rawPrompt + ", " + triggers;
        prompts.pushHistory(rawPrompt);

        int w = integer(widthInput, 512), h = integer(heightInput, 512), s = integer(stepsInput, 20);
        int batch = integer(batchInput, 1), clipSkip = integer(clipSkipInput, 1);
        float cfg = floatVal(cfgInput, 7.0f);
        long seed = longVal(seedInput, -1L);
        if (w < 64 || h < 64 || w > 2048 || h > 2048 || w % 8 != 0 || h % 8 != 0 || s < 1 || s > 200) {
            Toast.makeText(this, "해상도(8의 배수)와 Steps(1~200)를 확인하세요.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!Float.isFinite(cfg) || cfg < 1 || cfg > 30 || batch < 1 || batch > 8 || clipSkip < 1 || clipSkip > 12) {
            Toast.makeText(this, "CFG 1~30, Batch 1~8, CLIP Skip 1~12 범위를 확인하세요.", Toast.LENGTH_LONG).show();
            return;
        }
        final String jobSampler = selectedSampler, jobScheduler = selectedScheduler;
        if (seed >= 0) prefs.edit().putLong("last_seed", seed).apply();

        PerformanceMonitor.Snapshot perf = PerformanceMonitor.capture(this);
        String jobUid = UUID.randomUUID().toString();
            ModelManager.Model vaeModel = selectedVae.isEmpty() ? null : models.find(selectedVae);
            final boolean useVulkan = prefs.getBoolean("use_vulkan", true);
            final boolean cpuFallback = prefs.getBoolean("cpu_fallback", true);
            final boolean vaeTiling = prefs.getBoolean("low_mem_mode", perf.recommendLowMemMode);
            final boolean hires = prefs.getBoolean("hires", false);
            final String negPrompt = negativeInput != null ? negativeInput.getText().toString() : prefs.getString("negative", "");
            final File vaeFile = vaeModel != null && vaeModel.isInstalled() ? vaeModel.file : null;
            final File modelFile = model.file;
            ModelManager.Model ipModel = null;
            ModelManager.Model encoderModel = null;
            if (ipAdapterEnabled) {
                for (ModelManager.Model candidate : models.listByType(ModelManager.AssetType.IP_ADAPTER)) {
                    if (candidate.isInstalled()) { ipModel = candidate; break; }
                }
                for (ModelManager.Model candidate : models.listByType(ModelManager.AssetType.IMAGE_ENCODER)) {
                    if (candidate.isInstalled()) { encoderModel = candidate; break; }
                }
                if (ipModel == null || encoderModel == null || ipAdapterReferenceFile == null || !ipAdapterReferenceFile.isFile()) {
                    runOnUiThread(() -> Toast.makeText(this, "IP-Adapter 모델·이미지 인코더·참조 이미지를 모두 준비하세요.", Toast.LENGTH_LONG).show());
                    return;
                }
            }
            final File finalIpModel = ipModel != null ? ipModel.file : null;
            final File finalEncoderFile = encoderModel != null ? encoderModel.file : null;
            final File finalIpReference = ipAdapterEnabled ? ipAdapterReferenceFile : null;
            final java.util.ArrayList<File> finalIpReferences = new java.util.ArrayList<>(
                    ipAdapterEnabled ? ipAdapterReferenceFiles : java.util.Collections.emptyList());
            File controlNetFile = null;
            if (ctrlBmp != null && ctrlType != null && !"none".equalsIgnoreCase(ctrlType)) {
                ModelManager.Model selectedControl = ControlNetModelSelector.find(
                        models.listByType(ModelManager.AssetType.CONTROLNET), ctrlType);
                if (selectedControl != null) controlNetFile = selectedControl.file;
                if (controlNetFile == null) {
                    final String requestedControl = ctrlType;
                    runOnUiThread(() -> Toast.makeText(this,
                            "ControlNet " + requestedControl + "와 일치하는 모델을 먼저 설치하세요. 다른 종류의 모델로 대체하지 않습니다.", Toast.LENGTH_LONG).show());
                    if (generateBtn != null) generateBtn.setEnabled(true);
                    if (cancelBtn != null) cancelBtn.setVisibility(View.GONE);
                    return;
                }
            }
            final File finalControlNetFile = controlNetFile;

            if (generateBtn != null) generateBtn.setEnabled(false);
            if (cancelBtn != null) cancelBtn.setVisibility(View.VISIBLE);
            if (genStatusView != null) genStatusView.setText("대기열 추가 준비 중...");

            TaskRuntime.fileExecutor().submit(() -> {
                File initFile = saveTempBitmap(initBmp, "tmp_init_" + jobUid + ".png");
                File maskFile = saveTempBitmap(maskBmp, "tmp_mask_" + jobUid + ".png");
                File ctrlFile = saveTempBitmap(ctrlBmp, "tmp_ctrl_" + jobUid + ".png");
                File ipReferenceFile = finalIpReference == null ? null : saveTempBitmap(
                        android.graphics.BitmapFactory.decodeFile(finalIpReference.getAbsolutePath()), "tmp_ipa_" + jobUid + ".png");

                GenerationQueue.Job job = new GenerationQueue.Job(
                        jobUid, modelFile, vaeFile,
                        finalControlNetFile, finalIpModel, finalEncoderFile,
                        loraPaths, loraWeights, finalPrompt, negPrompt,
                        w, h, s, cfg, seed, batch, clipSkip, perf.recommendedThreads,
                        jobSampler, jobScheduler,
                        useVulkan, cpuFallback, true, true, vaeTiling,
                        hires, 1.5f, 10, 0.5f, "latent",
                        initFile, maskFile, strength, ctrlFile, ctrlType, ctrlStrength,
                        ipReferenceFile, 0.8f, System.currentTimeMillis());
                if (finalIpReferences.size() > 1) {
                    java.util.ArrayList<File> copied = new java.util.ArrayList<>();
                    for (int i = 0; i < finalIpReferences.size(); i++) {
                        Bitmap b = BitmapFactory.decodeFile(finalIpReferences.get(i).getAbsolutePath());
                        File f = saveTempBitmap(b, "tmp_ipa_" + jobUid + "_" + i + ".png");
                        if (b != null && !b.isRecycled()) b.recycle();
                        if (f != null) copied.add(f);
                    }
                    job.ipAdapterImageFiles = copied.toArray(new File[0]);
                }

                runOnUiThread(() -> {
                    if (genStatusView != null) genStatusView.setText("대기열 추가됨 · 남은 작업 " + (generationQueue.pendingCount() + 1));
                });
                GenerationForegroundService.startIfNeeded(this, "생성 중: " + rawPrompt);
                generationQueue.submit(job, new GenerationQueue.Listener() {
                    public void started(int index, int total) { mainHandler.post(progressPoller); }
                    public void completed(Bitmap image, int index) {}
                    public void failed(String message, int index) {}
                });
            });
    }

    private void enqueueBitmapEdit(Bitmap init, Bitmap mask, Bitmap ctrl, String ctrlType, float denoise) {
        editSourceBitmap = init;
        enqueueGeneration(init, mask, ctrl, ctrlType, denoise, 0.8f);
    }

    private File saveTempBitmap(Bitmap b, String name) {
        if (b == null) return null;
        File f = new File(getCacheDir(), name);
        ImageEditProcessor.savePngWithMetadata(b, f, null, null);
        return f;
    }

    private File saveGeneratedPng(GenerationQueue.Job job, Bitmap b, String genInfo, int idx) {
        File target = new File(galleryRepo.directory(), "LocalCanvas_" + System.currentTimeMillis() + "_" + idx + ".png");
        JSONObject meta = new JSONObject();
        try {
            meta.put("prompt", job.prompt);
            meta.put("negative", job.negative);
            meta.put("model", job.model != null ? job.model.getName() : "");
            if (job.model != null) {
                for (ModelManager.Model candidate : models.list()) {
                    if (job.model.equals(candidate.file)) { meta.put("model_id", candidate.id); break; }
                }
            }
            meta.put("steps", job.steps);
            meta.put("cfg", job.cfg);
            meta.put("seed", job.seed);
            meta.put("width", job.width);
            meta.put("height", job.height);
            meta.put("batch", job.batchCount);
            meta.put("clip_skip", job.clipSkip);
            meta.put("sampler", job.sampler);
            meta.put("scheduler", job.scheduler);
            meta.put("hires", job.hiresEnabled);
            if (job.vae != null) {
                for (ModelManager.Model candidate : models.list()) {
                    if (job.vae.equals(candidate.file)) { meta.put("vae_id", candidate.id); break; }
                }
            }
            if (genInfo != null && !genInfo.isEmpty()) meta.put("engine_info", genInfo);
        } catch (Exception ignored) {}
        return ImageEditProcessor.savePngWithMetadata(b, target, "LocalCanvas", meta.toString()) ? target : null;
    }

    private void confirmRemove(ModelManager.Model m) {
        if (NativeEngine.isGeneratingSafe() || generationQueue.isModelInUse(m.file.getAbsolutePath())) {
            Toast.makeText(this, "생성 또는 대기열에서 사용 중인 모델은 삭제할 수 없습니다.", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("모델 OFF")
                .setMessage(m.name + " 파일을 삭제하고 메모리를 해제할까요?")
                .setPositiveButton("삭제", (d, w) -> {
                    if (models.remove(m.id, m.type)) {
                        if (selectedModel.equals(m.id)) selectedModel = "sd15";
                        if (selectedVae.equals(m.id)) selectedVae = "";
                        showModelStore();
                    } else Toast.makeText(this, "삭제 또는 메모리 해제 실패", Toast.LENGTH_LONG).show();
                }).setNegativeButton("취소", null).show();
    }

    private void showDownloadDialog(String id, ModelManager.AssetType type, String name, String url, String sha256) {
        LinearLayout body = ui.col();
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView msg = ui.text("대기 중", 13, ui.muted);
        body.addView(bar);
        body.addView(msg);

        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(name + " 다운로드").setView(body)
                .setPositiveButton("시작", null).setNeutralButton("일시정지/취소", null).setNegativeButton("닫기", null).create();

        DownloadCoordinator.Observer dlgObs = new DownloadCoordinator.Observer() {
            @Override public void onDownloadUpdated(DownloadCoordinator.DownloadStatus st) {
                if (!st.modelId.equals(id)) return;
                runOnUiThread(() -> {
                    if (st.error != null) {
                        msg.setText("오류: " + st.error);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    } else {
                        bar.setProgress(st.percent());
                        double mbps = st.speedBytesPerSec() / (1024.0 * 1024.0);
                        long eta = st.etaSeconds();
                        msg.setText(String.format(Locale.US, "%d%% · %.1f MB/s%s",
                                st.percent(), mbps, eta >= 0 ? " · 남은 시간 " + eta + "s" : ""));
                    }
                });
            }
            @Override public void onDownloadCompleted(String modelId, File file) {
                if (modelId.equals(id)) runOnUiThread(dialog::dismiss);
            }
        };

        dialog.setOnShowListener(x -> {
            DownloadCoordinator.shared().addObserver(dlgObs);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                DownloadCoordinator.shared().startDownload(models, id, type, url, sha256);
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                DownloadCoordinator.shared().cancel(id);
                msg.setText("취소 요청됨 · 다음 ON에서 재개");
            });
        });
        dialog.setOnDismissListener(d -> DownloadCoordinator.shared().removeObserver(dlgObs));
        dialog.show();
    }

    private void showLoraDownloadDialog(ModelStoreRepository.StoreItem item) {
        LinearLayout body = ui.col();
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView msg = ui.text("대기 중", 13, ui.muted);
        body.addView(bar);
        body.addView(msg);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(item.name + " LoRA 설치")
                .setView(body).setPositiveButton("시작", null).setNegativeButton("닫기", null).create();
        java.util.concurrent.atomic.AtomicBoolean cancel = new java.util.concurrent.atomic.AtomicBoolean(false);
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            TaskRuntime.networkExecutor().submit(() -> {
                try {
                    String id = "civitai_" + item.id.replaceAll("[^A-Za-z0-9._-]", "_");
                    File out = loras.download(id, item.downloadUrl, null, (done, total, elapsed) -> runOnUiThread(() -> {
                        int percent = total > 0 ? (int) Math.min(100L, done * 100L / total) : 0;
                        bar.setProgress(percent);
                        double speed = elapsed > 0 ? done * 1000.0 / elapsed / (1024.0 * 1024.0) : 0;
                        msg.setText(String.format(Locale.US, "%d%% · %.1f MB/s", percent, speed));
                    }), cancel, item.name, "Style", item.architecture, "");
                    runOnUiThread(() -> { dialog.dismiss(); Toast.makeText(this, "LoRA 설치 완료: " + out.getName(), Toast.LENGTH_SHORT).show(); showModelStore(); });
                } catch (Exception e) {
                    runOnUiThread(() -> { msg.setText("오류: " + e.getMessage()); dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true); });
                }
            });
        }));
        dialog.setOnDismissListener(d -> cancel.set(true));
        dialog.show();
    }

    private void presetDialog() {
        LinearLayout box = ui.col();
        EditText name = ui.input("프리셋 이름", "새 프리셋");
        box.addView(name);
        for (String n : prompts.names()) {
            Button load = ui.button("불러오기: " + n);
            load.setOnClickListener(v -> {
                if (promptInput != null) promptInput.setText(prompts.prompt(n));
                if (negativeInput != null) negativeInput.setText(prompts.negative(n));
            });
            box.addView(load);
        }
        new AlertDialog.Builder(this).setTitle("프롬프트 프리셋").setView(box)
                .setPositiveButton("현재 설정 저장", (d, w) -> prompts.save(name.getText().toString(),
                        promptInput != null ? promptInput.getText().toString() : "",
                        negativeInput != null ? negativeInput.getText().toString() : ""))
                .setNegativeButton("닫기", null).show();
    }

    private void characterDialog() {
        Set<String> names = characters.names();
        if (names.isEmpty()) { Toast.makeText(this, "스튜디오에서 캐릭터를 먼저 저장하세요.", Toast.LENGTH_SHORT).show(); return; }
        String[] a = names.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("캐릭터 선택").setItems(a, (d, w) -> {
            CharacterStudio.CharacterProfile c = characters.get(a[w]);
            if (c != null) {
                if (!activeCharacterLoraId.isEmpty() && !activeCharacterLoraId.equals(c.linkedLoraId)) {
                    loras.updateState(activeCharacterLoraId, false, 0.8f, false);
                }
                activeCharacterLoraId = c.linkedLoraId == null ? "" : c.linkedLoraId;
                ipAdapterEnabled = false;
                ipAdapterReferenceFile = null;
                    ipAdapterReferenceFiles.clear();
                prefs.edit().putBoolean("ip_adapter_enabled", false).remove("ip_adapter_reference").apply();
                if (promptInput != null) {
                    promptInput.append((promptInput.length() == 0 ? "" : ", ") + c.prompt());
                }
                if (c.fixedSeed >= 0 && seedInput != null) {
                    seedInput.setText(String.valueOf(c.fixedSeed));
                }
                if (!c.refImagePath.isEmpty()) {
                    File reference = new File(c.refImagePath);
                    if (reference.isFile()) {
                        ipAdapterReferenceFile = reference;
                        ipAdapterEnabled = true;
                        prefs.edit().putBoolean("ip_adapter_enabled", true)
                                .putString("ip_adapter_reference", reference.getAbsolutePath()).apply();
                    } else {
                        Toast.makeText(this, "캐릭터 참조 이미지 파일을 찾을 수 없습니다.", Toast.LENGTH_LONG).show();
                    }
                }
                if (!c.linkedLoraId.isEmpty()) {
                    loras.updateState(c.linkedLoraId, true, c.loraWeight, false);
                }
            }
        }).show();
    }

    private void openPicker(int reqCode) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, reqCode);
    }

    private EditText numericInput(String hint, String value) {
        EditText x = ui.input(hint, value);
        x.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return x;
    }

    private void watch(EditText view, String key) {
        view.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) { prefs.edit().putString(key, s.toString()).apply(); }
            public void afterTextChanged(Editable e) {}
        });
    }

    private int integer(EditText e, int fallback) {
        if (e == null) return fallback;
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (Exception x) { return fallback; }
    }

    private long longVal(EditText e, long fallback) {
        if (e == null) return fallback;
        try { return Long.parseLong(e.getText().toString().trim()); } catch (Exception x) { return fallback; }
    }

    private float floatVal(EditText e, float fallback) {
        if (e == null) return fallback;
        try { return Float.parseFloat(e.getText().toString().trim()); } catch (Exception x) { return fallback; }
    }

    @Override
    protected void onActivityResult(int req, int resultCode, Intent data) {
        super.onActivityResult(req, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (req == REQ_IMPORT_MODEL || req == REQ_IMPORT_VAE || req == REQ_IMPORT_UPSCALER) {
            ModelManager.AssetType type = (req == REQ_IMPORT_VAE) ? ModelManager.AssetType.VAE
                    : (req == REQ_IMPORT_UPSCALER ? ModelManager.AssetType.UPSCALER : ModelManager.AssetType.CHECKPOINT);
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    File f = models.importFile(uri, "custom_" + System.currentTimeMillis(), type);
                    runOnUiThread(() -> {
                        if (type == ModelManager.AssetType.CHECKPOINT) {
                            selectedModel = f.getName().replace(".model", "");
                            prefs.edit().putString("model", selectedModel).apply();
                        }
                        showModelStore();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "가져오기 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else if (req == REQ_IMPORT_LORA) {
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    loras.importLora(uri, "lora_" + System.currentTimeMillis(), "가져온 LoRA", "Style", "SD 1.5", "");
                    runOnUiThread(this::showModelStore);
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "LoRA 가져오기 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else if (req == REQ_PICK_IP_ADAPTER_REFERENCE) {
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    File dir = new File(getFilesDir(), "references");
                    dir.mkdirs();
                    java.util.ArrayList<Uri> uris = new java.util.ArrayList<>();
                    if (data.getClipData() != null) {
                        for (int i = 0; i < data.getClipData().getItemCount() && i < 16; i++) {
                            uris.add(data.getClipData().getItemAt(i).getUri());
                        }
                    } else if (uri != null) uris.add(uri);
                    if (uris.isEmpty()) throw new IllegalArgumentException("참조 이미지가 없습니다");
                    java.util.ArrayList<File> imported = new java.util.ArrayList<>();
                    for (int i = 0; i < uris.size(); i++) {
                        File out = new File(dir, "ip_adapter_reference_" + i + ".png");
                        try (java.io.InputStream in = getContentResolver().openInputStream(uris.get(i));
                             java.io.OutputStream os = new java.io.FileOutputStream(out)) {
                            if (in == null) throw new java.io.IOException("참조 이미지 스트림을 열 수 없습니다");
                            byte[] buf = new byte[8192]; int n;
                            while ((n = in.read(buf)) >= 0) os.write(buf, 0, n);
                        }
                        imported.add(out);
                    }
                    ipAdapterReferenceFiles.clear(); ipAdapterReferenceFiles.addAll(imported);
                    ipAdapterReferenceFile = imported.get(0);
                    StringBuilder paths = new StringBuilder();
                    for (File f : imported) { if (paths.length() > 0) paths.append('|'); paths.append(f.getAbsolutePath()); }
                    prefs.edit().putString("ip_adapter_reference", ipAdapterReferenceFile.getAbsolutePath())
                            .putString("ip_adapter_references", paths.toString()).apply();
                    runOnUiThread(() -> { Toast.makeText(this, "IP-Adapter 참조 이미지 " + imported.size() + "장 저장됨", Toast.LENGTH_SHORT).show(); showGenerate(); });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "참조 이미지 저장 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else if (req == REQ_PICK_EDIT_IMAGE) {
            TaskRuntime.decodeExecutor().submit(() -> {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    Bitmap bmp = BitmapFactory.decodeStream(in);
                    runOnUiThread(() -> {
                        editSourceBitmap = bmp;
                        editHistory.reset(bmp);
                        showCompareAfter = false;
                        showEditScreen();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "이미지 로드 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else if (req == REQ_PICK_WEBTOON_IMAGE) {
            final File project = activeWebtoonProject;
            final int sceneIndex = activeWebtoonSceneIndex;
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    if (project == null || sceneIndex < 0) throw new IOException("장면이 선택되지 않았습니다");
                    List<ProjectManager.Scene> scenes = projects.loadScenes(project);
                    if (sceneIndex >= scenes.size()) throw new IOException("장면을 찾을 수 없습니다");
                    ProjectManager.Scene scene = scenes.get(sceneIndex);
                    File dir = new File(project, "images");
                    if (!dir.exists() && !dir.mkdirs()) throw new IOException("장면 이미지 폴더를 만들 수 없습니다");
                    File out = new File(dir, "scene_" + scene.id + ".img");
                    File temp = new File(out.getPath() + ".part");
                    try (java.io.InputStream in = getContentResolver().openInputStream(uri);
                         java.io.OutputStream os = new java.io.BufferedOutputStream(new java.io.FileOutputStream(temp))) {
                        if (in == null) throw new IOException("이미지를 열 수 없습니다");
                        byte[] buf = new byte[64 * 1024]; int n;
                        while ((n = in.read(buf)) != -1) os.write(buf, 0, n);
                    }
                    if (!temp.isFile() || temp.length() == 0) throw new IOException("빈 이미지 파일입니다");
                    java.nio.file.Files.move(temp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    scene.imagePath = out.getAbsolutePath();
                    projects.saveScenes(project, scenes);
                    runOnUiThread(() -> { Toast.makeText(this, "장면 이미지가 연결되었습니다", Toast.LENGTH_SHORT).show(); showProjectDetail(project); });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "장면 이미지 가져오기 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else if (req == REQ_PICK_LORA_DATASET) {
            final String projectId = pendingLoraProjectId;
            TaskRuntime.fileExecutor().submit(() -> {
                try {
                    if (projectId == null || projectId.isEmpty()) throw new IOException("LoRA 프로젝트가 선택되지 않았습니다");
                    File projectDir = new File(loras.trainingDirectory(), projectId);
                    LoraTrainingProject project = LoraTrainingProject.load(projectDir);
                    File imageDir = new File(projectDir, "images");
                    if (!imageDir.exists() && !imageDir.mkdirs()) throw new IOException("학습 이미지 폴더를 만들 수 없습니다");
                    List<Uri> uris = new ArrayList<>();
                    if (data.getClipData() != null) {
                        for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
                    } else if (data.getData() != null) uris.add(data.getData());
                    int added = 0;
                    for (Uri selected : uris) {
                        String filename = "image_" + System.currentTimeMillis() + "_" + added + ".img";
                        File out = new File(imageDir, filename);
                        File temp = new File(out.getPath() + ".part");
                        try (java.io.InputStream in = getContentResolver().openInputStream(selected);
                             java.io.OutputStream os = new java.io.BufferedOutputStream(new java.io.FileOutputStream(temp))) {
                            if (in == null) continue;
                            byte[] buf = new byte[64 * 1024]; int n;
                            while ((n = in.read(buf)) != -1) os.write(buf, 0, n);
                        }
                        if (!temp.isFile() || temp.length() == 0) { temp.delete(); continue; }
                        java.nio.file.Files.move(temp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        try {
                            Bitmap check = BitmapFactory.decodeFile(out.getAbsolutePath());
                            if (check == null) { out.delete(); continue; }
                            check.recycle();
                        } catch (Exception invalid) { out.delete(); continue; }
                        project.addImage(out, project.triggerWords);
                        added++;
                    }
                    project.save(projectDir);
                    int imported = added;
                    runOnUiThread(() -> { Toast.makeText(this, "학습 이미지 " + imported + "개 추가됨", Toast.LENGTH_SHORT).show(); showModelStore(); });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "학습 이미지 추가 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        }
    }
}

