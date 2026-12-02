package com.localcanvas.app;

import android.graphics.Bitmap;
import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Pure-JVM unit tests for AtomicModelFile cleanup, GenerationQueue controls, and ModelLeaseManager. */
public class StorageAndStudioTest {
    @Test
    public void cleanupRemovesOnlyStaleTempArtifacts() throws Exception {
        File dir = Files.createTempDirectory("lc-clean").toFile();
        File valid = new File(dir, "sd15.model");
        File staleImport = new File(dir, "sd15.model.import.part");
        File staleBak = new File(dir, "sd15.model.bak");
        Files.write(valid.toPath(), new byte[]{1, 2, 3});
        Files.write(staleImport.toPath(), new byte[]{4});
        Files.write(staleBak.toPath(), new byte[]{5});

        int removed = AtomicModelFile.cleanupStaleArtifacts(dir);
        assertEquals(2, removed);
        assertTrue(valid.exists());
        assertFalse(staleImport.exists());
        assertFalse(staleBak.exists());
    }

    @Test
    public void backupWritesAtomicallyAndRemovesPartialFile() throws Exception {
        File dir = Files.createTempDirectory("lc-backup-atomic").toFile();
        File target = new File(dir, "nested/backup.json");
        byte[] bytes = "{\"schema\":15}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        StorageCenter.writeAtomically(target, bytes);
        assertTrue(target.isFile());
        assertTrue(java.util.Arrays.equals(bytes, Files.readAllBytes(target.toPath())));
        assertFalse(new File(target.getPath() + ".part").exists());
    }

    @Test
    public void backupSha256IsDeterministicAndDetectsTampering() throws Exception {
        byte[] original = "{\"schema\":15}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String hash = StorageCenter.sha256(original);
        assertEquals(hash, StorageCenter.sha256(original));
        byte[] changed = "{\"schema\":16}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertFalse(hash.equals(StorageCenter.sha256(changed)));
    }

    @Test
    public void galleryFolderNamesAreSafeAndBounded() {
        String normalized = GalleryRepository.normalizeFolder("  scenes\\episode/01\n  ");
        assertEquals("scenes_episode_01", normalized);
        assertEquals("", GalleryRepository.normalizeFolder(null));
        String longName = GalleryRepository.normalizeFolder("123456789012345678901234567890123456789012345678901234");
        assertEquals(48, longName.length());
    }

    @Test
    public void galleryThumbnailKeyChangesWhenSourceChanges() throws Exception {
        File dir = Files.createTempDirectory("lc-thumb-key").toFile();
        File source = new File(dir, "image.png");
        Files.write(source.toPath(), new byte[]{1, 2, 3});
        String first = GalleryRepository.thumbnailKey(source, 320, 240);
        Thread.sleep(5L);
        Files.write(source.toPath(), new byte[]{1, 2, 3, 4});
        String second = GalleryRepository.thumbnailKey(source, 320, 240);
        assertFalse(first.equals(second));
        assertFalse(first.equals(GalleryRepository.thumbnailKey(source, 640, 480)));
    }

    @Test
    public void projectArchiveEntryValidationRejectsTraversal() {
        assertTrue(ProjectManager.isSafeArchiveEntryName("storyboard.json"));
        assertTrue(ProjectManager.isSafeArchiveEntryName("scenes/scene-1.json"));
        assertFalse(ProjectManager.isSafeArchiveEntryName("../outside.txt"));
        assertFalse(ProjectManager.isSafeArchiveEntryName("scenes\\outside.txt"));
        assertFalse(ProjectManager.isSafeArchiveEntryName("/absolute.txt"));
        assertFalse(ProjectManager.isSafeArchiveEntryName(""));
    }

    @Test
    public void webtoonBubbleLayoutRoundTripsThroughSceneJson() {
        ProjectManager.Scene scene = new ProjectManager.Scene("scene-1", "컷 1", "city");
        scene.negative = "blurry";
        scene.characterName = "Mina";
        scene.modelId = "sdxl";
        scene.dialogue = "안녕";
        scene.sfx = "쾅";
        scene.bubbleX = 0.72f;
        scene.bubbleY = 0.31f;
        scene.textSizeSp = 26f;
        scene.spacingPx = 44;
        scene.imageX = -0.22f;
        scene.imageY = 0.14f;
        scene.imageScale = 1.35f;
        ProjectManager.Scene restored = ProjectManager.Scene.fromJson(scene.toJson());
        assertEquals(scene.dialogue, restored.dialogue);
        assertEquals(scene.sfx, restored.sfx);
        assertEquals(scene.negative, restored.negative);
        assertEquals(scene.characterName, restored.characterName);
        assertEquals(scene.modelId, restored.modelId);
        assertEquals(scene.bubbleX, restored.bubbleX, 0.0001f);
        assertEquals(scene.bubbleY, restored.bubbleY, 0.0001f);
        assertEquals(scene.textSizeSp, restored.textSizeSp, 0.0001f);
        assertEquals(scene.spacingPx, restored.spacingPx);
        assertEquals(scene.imageX, restored.imageX, 0.0001f);
        assertEquals(scene.imageY, restored.imageY, 0.0001f);
        assertEquals(scene.imageScale, restored.imageScale, 0.0001f);
    }

    @Test
    public void queuePauseReorderAndCancelWork() throws Exception {
        GenerationQueue q = new GenerationQueue();
        q.setPaused(true);
        assertTrue(q.isPaused());

        GenerationQueue.Listener noop = new GenerationQueue.Listener() {
            public void started(int i, int t) {}
            public void completed(Bitmap b, int i) {}
            public void failed(String m, int i) {}
        };
        GenerationQueue.Job j1 = new GenerationQueue.Job(new File("/missing/1.model"), "p1", "", 64, 64, 1, 1, 1, 1, "euler", "auto");
        GenerationQueue.Job j2 = new GenerationQueue.Job(new File("/missing/2.model"), "p2", "", 64, 64, 1, 1, 2, 1, "euler", "auto");
        q.submit(j1, noop);
        q.submit(j2, noop);
        assertEquals(2, q.pendingCount());

        assertTrue(q.moveUp(j2.id));
        assertEquals(j2.id, q.queuedIds().get(0));
        assertTrue(q.cancelJob(j1.id));
        assertEquals(1, q.pendingCount());
        assertEquals(GenerationQueue.State.CANCELLED, q.state(j1.id));

        CountDownLatch done = new CountDownLatch(1);
        q.submit(new GenerationQueue.Job(new File("/missing/3.model"), "p3", "", 64, 64, 1, 1, 3, 1, "euler", "auto"),
                new GenerationQueue.Listener() {
                    public void started(int i, int t) {}
                    public void completed(Bitmap b, int i) { done.countDown(); }
                    public void failed(String m, int i) { done.countDown(); }
                });
        q.setPaused(false);
        assertTrue(done.await(3, TimeUnit.SECONDS));
        q.shutdown();
    }
}
