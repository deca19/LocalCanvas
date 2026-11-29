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
        original.ipAdapterImageFiles = new File[]{new File("/tmp/ref-a.png"), new File("/tmp/ref-b.png")};
        original.ipAdapterReferenceRoles = new String[]{"CHARACTER", "STYLE"};
        original.sourceIpAdapterImageFiles = new File[]{new File("/source/ref-a.png"), new File("/source/ref-b.png")};
        original.sourceControlImageFiles = new File[]{new File("/source/canny.png"), new File("/source/depth.png")};
        original.webtoonProjectPath = "/projects/storyboard";
        original.webtoonSceneId = "scene-stable-id";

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
        assertArrayEquals(original.controlTypes, restored.controlTypes);
        assertEquals(2, restored.controlNetFiles.length);
        assertEquals(2, restored.ipAdapterImageFiles.length);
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
}

