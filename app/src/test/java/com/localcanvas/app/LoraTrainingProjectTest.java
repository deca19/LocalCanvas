package com.localcanvas.app;

import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import java.util.zip.ZipFile;
import java.io.InputStream;

public class LoraTrainingProjectTest {
    @Test
    public void validatesDatasetAndRoundTripsJson() throws Exception {
        File root = Files.createTempDirectory("lc-lora-project").toFile();
        File imageDir = new File(root, "images");
        assertTrue(imageDir.mkdirs());
        LoraTrainingProject p = new LoraTrainingProject("demo", "캐릭터 LoRA");
        p.triggerWords = "demo_character";
        for (int i = 0; i < 3; i++) {
            File image = new File(imageDir, "image" + i + ".png");
            Files.write(image.toPath(), new byte[]{1, 2, 3});
            p.addImage(image, "demo_character, portrait");
        }
        assertTrue(p.validate().isEmpty());
        File projectDir = new File(root, "project");
        p.save(projectDir);
        LoraTrainingProject restored = LoraTrainingProject.load(projectDir);
        assertEquals("demo_character", restored.triggerWords);
        assertEquals(3, restored.imagePaths.size());
        assertEquals("demo_character, portrait", restored.captions.get(0));
    }

    @Test
    public void rejectsInsufficientDataset() throws Exception {
        LoraTrainingProject p = new LoraTrainingProject("demo", "demo");
        p.triggerWords = "demo";
        assertTrue(p.validate().toString().contains("최소 3개"));
    }

    @Test
    public void rejectsCorruptRestoredTrainingMetadata() throws Exception {
        LoraTrainingProject p = new LoraTrainingProject("corrupt", "corrupt");
        p.architecture = "";
        p.imagePaths.add("missing-0.png");
        p.captions.add("caption-0");
        p.captions.add("orphan-caption");
        String errors = p.validate().toString();
        assertTrue(errors.contains("아키텍처"));
        assertTrue(errors.contains("캡션 수"));
    }

    @Test
    public void exportsValidatedJsonlManifestWithoutClaimingTraining() throws Exception {
        File root = Files.createTempDirectory("lc-lora-manifest").toFile();
        LoraTrainingProject p = new LoraTrainingProject("manifest", "manifest");
        p.triggerWords = "subject";
        for (int i = 0; i < 3; i++) {
            File image = new File(root, "subject" + i + ".png");
            Files.write(image.toPath(), new byte[]{1});
            p.addImage(image, "subject, portrait " + i);
        }
        File manifest = p.exportDatasetManifest(new File(root, "export"));
        String[] lines = new String(Files.readAllBytes(manifest.toPath()), java.nio.charset.StandardCharsets.UTF_8).trim().split("\\n");
        assertEquals(3, lines.length);
        assertTrue(lines[0].contains("\"file_name\":\"subject0.png\""));
        assertTrue(lines[0].contains("\"text\":\"subject, portrait 0\""));
        assertTrue(lines[0].contains("\"sha256\":\""));
    }

    @Test
    public void exportsSelfContainedTrainingPackage() throws Exception {
        File root = Files.createTempDirectory("lc-lora-package").toFile();
        LoraTrainingProject p = new LoraTrainingProject("package", "package");
        p.triggerWords = "subject";
        for (int i = 0; i < 3; i++) {
            File image = new File(root, "same name " + i + ".png");
            Files.write(image.toPath(), new byte[]{(byte) i, 2, 3});
            p.addImage(image, "subject " + i);
        }
        File zip = p.exportTrainingPackage(new File(root, "exports"));
        assertTrue(zip.isFile());
        try (ZipFile archive = new ZipFile(zip)) {
            assertTrue(archive.getEntry("project.json") != null);
            assertTrue(archive.getEntry("metadata.jsonl") != null);
            assertTrue(archive.getEntry("trainer_config.json") != null);
            InputStream in = archive.getInputStream(archive.getEntry("trainer_config.json"));
            String config = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(config.contains("\"requiresExternalTrainer\": true"));
            assertTrue(config.contains("\"trainingPerformedByApp\": false"));
            assertTrue(config.contains("\"datasetManifest\": \"metadata.jsonl\""));
            String manifest = new String(archive.getInputStream(archive.getEntry("metadata.jsonl")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(manifest.contains("\"sha256\":\""));
            assertEquals(3, archive.stream().filter(e -> e.getName().startsWith("images/")).count());
        }
    }

    @Test
    public void exportsTrainerConfigOnlyAfterValidation() throws Exception {
        File root = Files.createTempDirectory("lc-lora-config").toFile();
        LoraTrainingProject p = new LoraTrainingProject("config", "config");
        p.architecture = "SDXL";
        p.triggerWords = "hero";
        for (int i = 0; i < 3; i++) {
            File image = new File(root, "hero" + i + ".png");
            Files.write(image.toPath(), new byte[]{1, 2, 3});
            p.addImage(image, "hero");
        }
        File config = p.exportTrainerConfig(new File(root, "export"));
        String text = new String(Files.readAllBytes(config.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(text.contains("localcanvas-external-lora-preflight"));
        assertTrue(text.contains("\"baseArchitecture\": \"SDXL\""));
        assertTrue(text.contains("\"rank\": 16"));
        assertTrue(text.contains("\"steps\": 1200"));
        assertTrue(text.contains("\"requiresExternalTrainer\": true"));
    }

    @Test
    public void importsUtf8SidecarCaptionsWithoutOverwritingManualText() throws Exception {
        File root = Files.createTempDirectory("lc-lora-sidecar").toFile();
        File image = new File(root, "hero.png");
        Files.write(image.toPath(), new byte[]{1, 2, 3});
        Files.write(new File(root, "hero.txt").toPath(), "hero,\nblue jacket".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        LoraTrainingProject p = new LoraTrainingProject("sidecar", "sidecar");
        p.addImage(image, "manual caption");
        assertEquals(0, p.importSidecarCaptions(false));
        assertEquals("manual caption", p.captions.get(0));
        assertEquals(1, p.importSidecarCaptions(true));
        assertEquals("hero, blue jacket", p.captions.get(0));
    }
}
