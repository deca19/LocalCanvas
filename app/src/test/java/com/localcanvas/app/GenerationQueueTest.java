package com.localcanvas.app;

import android.graphics.Bitmap;
import org.junit.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertArrayEquals;

public class GenerationQueueTest {
    @Test
    public void singleIpAdapterWithLoraUsesNativeContractInsteadOfDglRestriction() {
        assertTrue(GenerationQueue.shouldUseDglSingleIpAdapter(true, true, false, false, false));
        assertFalse(GenerationQueue.shouldUseDglSingleIpAdapter(true, true, true, false, false));
        assertFalse(GenerationQueue.shouldUseDglSingleIpAdapter(true, true, false, true, false));
        assertFalse(GenerationQueue.shouldUseDglSingleIpAdapter(true, true, false, false, true));
    }

    @Test
    public void singleIpAdapterWithLoraAndControlNetAlsoFallsThroughToNativeContract() {
        // ControlNet is carried by the native ABI for this one-reference case;
        // active LoRA must prevent the DGL-only branch from rejecting the job.
        assertFalse(GenerationQueue.shouldUseDglSingleIpAdapter(true, true, true, false, false));
    }
    @Test
    public void queuedJobsAreConsumedOneAtATimeAndBothFinish() throws Exception {
        GenerationQueue q = new GenerationQueue();
        CountDownLatch done = new CountDownLatch(2);
        AtomicInteger callbacks = new AtomicInteger();
        GenerationQueue.Listener listener = new GenerationQueue.Listener() {
            public void started(int i, int t) {}
            public void completed(Bitmap b, int i) { callbacks.incrementAndGet(); done.countDown(); }
            public void failed(String m, int i) { callbacks.incrementAndGet(); done.countDown(); }
        };
        q.submit(new GenerationQueue.Job(new File("/missing/a.model"), "a", "", 64, 64, 1, 1, 1, 1, "euler", "auto"), listener);
        q.submit(new GenerationQueue.Job(new File("/missing/b.model"), "b", "", 64, 64, 1, 1, 2, 1, "euler", "auto"), listener);
        assertTrue(done.await(3, TimeUnit.SECONDS));
        assertEquals(2, callbacks.get());
        q.shutdown();
    }

    @Test
    public void modelLeasePreventsWriteWhileReadHeld() {
        String path = "/tmp/lease-test-" + System.nanoTime() + ".model";
        assertTrue(ModelLeaseManager.shared().tryAcquireRead(path));
        assertFalse(ModelLeaseManager.shared().tryAcquireWrite(path));
        ModelLeaseManager.shared().releaseRead(path);
        assertTrue(ModelLeaseManager.shared().tryAcquireWrite(path));
        ModelLeaseManager.shared().releaseWrite(path);
    }

    @Test
    public void persistedJobRoundTripsEngineSettingsAndBindings() throws Exception {
        GenerationQueue.Job original = new GenerationQueue.Job(
                "persisted", new File("/models/base.gguf"), new File("/models/vae.gguf"),
                new File("/models/canny.gguf"), new File("/models/ip.safetensors"),
                new File("/models/clip.safetensors"),
                new String[]{"/loras/style.safetensors"}, new float[]{0.65f},
                "masterpiece, city", "bad hands", 768, 512, 28, 6.5f, 1234L,
                2, 2, 6, "dpm++2m", "karras", true, true, false, true, true, true,
                true, 1.5f, 12, 0.42f, "latent", new File("/tmp/init.png"),
                new File("/tmp/mask.png"), 0.61f, new File("/tmp/control.png"),
                "canny", 0.77f, new File("/tmp/reference.png"), 0.83f, 99L);
        original.controlNetFiles = new File[]{new File("/models/canny.gguf"), new File("/models/depth.gguf")};
        original.controlImageFiles = new File[]{new File("/tmp/canny.png"), new File("/tmp/depth.png")};
        original.controlTypes = new String[]{"canny", "depth"};
        original.controlStrengths = new float[]{0.7f, 0.4f};
        original.modelArchitecture = "SDXL";
        original.loraArchitectures = new String[]{"SDXL"};
        original.ipAdapterImageFiles = new File[]{new File("/tmp/ref-a.png"), new File("/tmp/ref-b.png")};
        original.ipAdapterReferenceStrengths = new float[]{0.63f, 0.91f};
        original.ipAdapterReferenceRoles = new String[]{"CHARACTER", "STYLE"};
        original.sourceIpAdapterImageFiles = new File[]{new File("/source/ref-a.png"), new File("/source/ref-b.png")};
        original.sourceControlImageFiles = new File[]{new File("/source/canny.png"), new File("/source/depth.png")};
        original.webtoonProjectPath = "/projects/storyboard";
        original.webtoonSceneId = "scene-stable-id";
        original.scheduledAt = System.currentTimeMillis() + 120000L;
        original.priority = 1;

        GenerationQueue.Job restored = GenerationQueue.Job.fromPersistenceJson(
                new org.json.JSONObject(original.toPersistenceJson().toString()));
        assertEquals(original.id, restored.id);
        assertEquals(original.prompt, restored.prompt);
        assertEquals(original.width, restored.width);
        assertEquals(original.height, restored.height);
        assertEquals(original.steps, restored.steps);
        assertEquals(original.cfg, restored.cfg, 0.0001f);
        assertEquals(original.sampler, restored.sampler);
        assertEquals(original.scheduler, restored.scheduler);
        assertArrayEquals(original.loraPaths, restored.loraPaths);
        assertArrayEquals(original.loraWeights, restored.loraWeights, 0.0001f);
        assertEquals(original.modelArchitecture, restored.modelArchitecture);
        assertArrayEquals(original.loraArchitectures, restored.loraArchitectures);
        assertArrayEquals(original.controlTypes, restored.controlTypes);
        assertArrayEquals(original.controlStrengths, restored.controlStrengths, 0.0001f);
        assertEquals(2, restored.controlNetFiles.length);
        assertEquals(2, restored.ipAdapterImageFiles.length);
        assertArrayEquals(original.ipAdapterReferenceStrengths, restored.ipAdapterReferenceStrengths, 0.0001f);
        assertArrayEquals(original.ipAdapterReferenceRoles, restored.ipAdapterReferenceRoles);
        assertEquals(2, restored.sourceIpAdapterImageFiles.length);
        assertTrue(restored.sourceIpAdapterImageFiles[0].getPath().replace('\\', '/').endsWith("/source/ref-a.png"));
        assertEquals(2, restored.sourceControlImageFiles.length);
        assertTrue(restored.sourceControlImageFiles[1].getPath().replace('\\', '/').endsWith("/source/depth.png"));
        assertEquals(original.webtoonProjectPath, restored.webtoonProjectPath);
        assertEquals(original.webtoonSceneId, restored.webtoonSceneId);
        assertEquals(original.hiresEnabled, restored.hiresEnabled);
        assertEquals(original.hiresDenoise, restored.hiresDenoise, 0.0001f);
        assertEquals(original.directConv, restored.directConv);
        assertEquals(original.scheduledAt, restored.scheduledAt);
        assertEquals(original.priority, restored.priority);
    }

    @Test
    public void submitAtPersistsAndAllowsExplicitScheduleTime() throws Exception {
        GenerationQueue.Job job = new GenerationQueue.Job(new File("/missing/scheduled.model"), "scheduled", "", 64, 64, 1, 1, 9, 1, "euler", "auto");
        long at = System.currentTimeMillis() + 60000L;
        job.scheduledAt = at;
        GenerationQueue.Job restored = GenerationQueue.Job.fromPersistenceJson(
                new org.json.JSONObject(job.toPersistenceJson().toString()));
        assertEquals(at, restored.scheduledAt);
    }

    @Test
    public void priorityIsClampedDuringPersistence() throws Exception {
        GenerationQueue.Job job = new GenerationQueue.Job(new File("/missing/priority.model"), "priority", "", 64, 64, 1, 1, 10, 1, "euler", "auto");
        job.priority = 99;
        GenerationQueue.Job restored = GenerationQueue.Job.fromPersistenceJson(
                new org.json.JSONObject(job.toPersistenceJson().toString()));
        assertEquals(1, restored.priority);
        job.priority = -99;
        restored = GenerationQueue.Job.fromPersistenceJson(new org.json.JSONObject(job.toPersistenceJson().toString()));
        assertEquals(-1, restored.priority);
    }

    @Test
    public void failedJobCanBeRetriedFromHistory() throws Exception {
        GenerationQueue q = new GenerationQueue();
        GenerationQueue.Job job = new GenerationQueue.Job(new File("/missing/retry.model"), "retry", "", 64, 64, 1, 1, 7, 1, "euler", "auto");
        CountDownLatch first = new CountDownLatch(1);
        GenerationQueue.Listener listener = new GenerationQueue.Listener() {
            public void started(int i, int t) {}
            public void completed(Bitmap b, int i) { first.countDown(); }
            public void failed(String m, int i) { first.countDown(); }
        };
        q.submit(job, listener);
        assertTrue(first.await(3, TimeUnit.SECONDS));
        CountDownLatch second = new CountDownLatch(1);
        assertTrue(q.retryJob(job.id, new GenerationQueue.Listener() {
            public void started(int i, int t) {}
            public void completed(Bitmap b, int i) { second.countDown(); }
            public void failed(String m, int i) { second.countDown(); }
        }));
        assertTrue(second.await(3, TimeUnit.SECONDS));
        q.shutdown();
    }

    @Test
    public void queuePersistenceReplacesFileAtomicallyAndCleansTemp() throws Exception {
        File dir = Files.createTempDirectory("lc-queue-atomic").toFile();
        File target = new File(dir, "nested/queue.json");
        byte[] expected = "{\"jobs\":[]}".getBytes(StandardCharsets.UTF_8);
        GenerationQueue.writeAtomically(target, expected);
        assertTrue(target.isFile());
        assertArrayEquals(expected, Files.readAllBytes(target.toPath()));
        assertFalse(new File(target.getPath() + ".tmp").exists());
    }

    @Test
    public void restoredQueueCanReloadOnlyWhenIdle() throws Exception {
        File file = Files.createTempFile("lc-queue-reload", ".json").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(new File("/models/reload.model"), "reload", "", 64, 64,
                1, 1, 12, 1, "euler", "auto");
        org.json.JSONArray payload = new org.json.JSONArray().put(job.toPersistenceJson());
        Files.write(file.toPath(), payload.toString().getBytes(StandardCharsets.UTF_8));

        GenerationQueue restored = new GenerationQueue();
        restored.attachPersistence(file);
        restored.setPaused(true);
        GenerationQueue.Listener noop = new GenerationQueue.Listener() {
            public void started(int i, int t) {}
            public void completed(Bitmap b, int i) {}
            public void failed(String m, int i) {}
        };
        assertTrue(restored.reloadFromDiskIfIdle(noop));
        assertEquals(1, restored.pendingCount());
        assertFalse(restored.reloadFromDiskIfIdle(noop));
        restored.cancelPending();
        restored.shutdown();
    }

    @Test
    public void rejectsStaleEditAndAuxiliaryFilesBeforeNativeBoundary() throws Exception {
        File dir = Files.createTempDirectory("lc-input-validation").toFile();
        File model = nonEmptyFile(dir, "base.model");
        File vae = nonEmptyFile(dir, "vae.vae");
        File lora = nonEmptyFile(dir, "style.safetensors");
        File controlModel = nonEmptyFile(dir, "canny.cn");
        File controlImage = nonEmptyFile(dir, "canny.png");
        File init = nonEmptyFile(dir, "init.png");
        File mask = nonEmptyFile(dir, "mask.png");
        GenerationQueue.Job job = new GenerationQueue.Job(
                "validated", model, vae, controlModel, null, null,
                new String[]{lora.getAbsolutePath()}, new float[]{0.7f},
                "prompt", "negative", 512, 512, 20, 7f, 1L,
                1, 1, 2, "euler", "auto", true, true, false, true, false, false,
                false, 1.5f, 10, 0.5f, "latent", init, mask, 0.6f,
                controlImage, "canny", 0.8f, null, 0.8f, 1L);
        job.controlNetFiles = new File[]{controlModel};
        job.controlImageFiles = new File[]{controlImage};
        job.controlTypes = new String[]{"canny"};
        job.controlStrengths = new float[]{0.8f};
        GenerationQueue.validateInputFiles(job);

        init.delete();
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("stale edit input was accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Img2Img 원본"));
        }
    }

    @Test
    public void rejectsMismatchedControlNetArraysBeforeNativeBoundary() throws Exception {
        File dir = Files.createTempDirectory("lc-control-validation").toFile();
        File model = nonEmptyFile(dir, "base.model");
        GenerationQueue.Job job = new GenerationQueue.Job(model, "prompt", "", 512, 512, 20, 7f, 1L, 2, "euler", "auto");
        job.controlNetFiles = new File[]{nonEmptyFile(dir, "canny.cn"), nonEmptyFile(dir, "lineart.cn")};
        job.controlImageFiles = new File[]{nonEmptyFile(dir, "hint.png")};
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("mismatched ControlNet arrays were accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("수"));
        }
    }

    @Test
    public void rejectsNonFiniteRestoredGenerationSettingsBeforeNativeBoundary() throws Exception {
        File dir = Files.createTempDirectory("lc-numeric-validation").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(nonEmptyFile(dir, "base.model"),
                "prompt", "", 512, 512, 20, 7f, 1L, 2, "euler", "auto");
        job.ipAdapterReferenceStrengths = new float[]{Float.NaN};
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("non-finite reference strength was accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("IP-Adapter"));
        }
    }

    @Test
    public void rejectsRestoredIpAdapterReferenceArrayNullMismatch() throws Exception {
        File dir = Files.createTempDirectory("lc-ip-array-null-mismatch").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(nonEmptyFile(dir, "base.model"),
                "prompt", "", 512, 512, 20, 7f, 1L, 1, "euler", "auto");
        job.ipAdapterImageFiles = new File[]{nonEmptyFile(dir, "reference.png")};
        job.ipAdapterReferenceStrengths = null;
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("IP-Adapter image/strength null mismatch was accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("IP-Adapter"));
        }
    }

    @Test
    public void rejectsRestoredControlMetadataWithoutBindings() throws Exception {
        File dir = Files.createTempDirectory("lc-control-metadata-only").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(nonEmptyFile(dir, "base.model"),
                "prompt", "", 512, 512, 20, 7f, 1L, 1, "euler", "auto");
        job.controlTypes = new String[]{"canny"};
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("orphaned ControlNet metadata was accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("ControlNet"));
        }
    }

    @Test
    public void persistsModelArchitectureForRestoredDglCompatibilityChecks() throws Exception {
        File dir = Files.createTempDirectory("lc-architecture").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(nonEmptyFile(dir, "base.model"),
                "prompt", "", 512, 512, 20, 7f, 1L, 1, "euler", "auto");
        job.modelArchitecture = "SDXL";
        job.loraArchitectures = new String[0];
        org.json.JSONObject json = job.toPersistenceJson();
        GenerationQueue.Job restored = GenerationQueue.Job.fromPersistenceJson(json);
        assertEquals("SDXL", restored.modelArchitecture);
        assertEquals(0, restored.loraArchitectures.length);
    }

    @Test
    public void rejectsRestoredIncompatibleLoraBeforeNativeBoundary() throws Exception {
        File dir = Files.createTempDirectory("lc-lora-architecture").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(
                "restored-lora", nonEmptyFile(dir, "base.model"), null, null, null, null,
                new String[]{new File(dir, "sd15.safetensors").getAbsolutePath()}, new float[]{0.8f},
                "prompt", "", 512, 512, 20, 7f, 1L,
                1, 1, 1, "euler", "auto", true, true, false, true, false, false,
                false, 1.5f, 10, 0.5f, "latent", null, null, 0.6f,
                null, "none", 0.8f, null, 0.8f, System.currentTimeMillis());
        job.modelArchitecture = "SDXL";
        job.loraArchitectures = new String[]{"SD 1.5"};
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("incompatible restored LoRA was accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("호환되지 않습니다"));
        }
    }

    @Test
    public void rejectsRestoredLoraPathAndWeightNullMismatch() throws Exception {
        File dir = Files.createTempDirectory("lc-lora-null-mismatch").toFile();
        GenerationQueue.Job job = new GenerationQueue.Job(
                "null-mismatch", nonEmptyFile(dir, "base.model"), null, null, null, null,
                null, new float[]{0.8f}, "prompt", "", 512, 512, 20, 7f, 1L,
                1, 1, 1, "euler", "auto", true, true, false, true, false, false,
                false, 1.5f, 10, 0.5f, "latent", null, null, 0.6f,
                null, "none", 0.8f, null, 0.8f, System.currentTimeMillis());
        try {
            GenerationQueue.validateInputFiles(job);
            throw new AssertionError("null-mismatched LoRA arrays were accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("함께 제공"));
        }
    }

    private static File nonEmptyFile(File dir, String name) throws Exception {
        File file = new File(dir, name);
        Files.write(file.toPath(), new byte[]{1});
        return file;
    }
}
