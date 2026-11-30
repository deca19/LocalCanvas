package com.localcanvas.app;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ModelStoreRepositoryTest {
    @Test
    public void storeItemKeepsValidSha256ForDownloadVerification() {
        String hash = "ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789";
        ModelStoreRepository.StoreItem item = new ModelStoreRepository.StoreItem(
                "Civitai", "id", "name", "SD 1.5", "LoRA", "license",
                "https://example.invalid/model.safetensors", 123L, 456L, "desc",
                "v1", "model.safetensors", hash);
        assertTrue(item.sha256.length() == 64);
        assertEquals(hash.toLowerCase(), item.sha256);
    }

    @Test
    public void storeItemRejectsMalformedSha256InsteadOfPassingItToDownloader() {
        ModelStoreRepository.StoreItem item = new ModelStoreRepository.StoreItem(
                "Civitai", "id", "name", "SD 1.5", "LoRA", "license",
                "https://example.invalid/model.safetensors", 123L, 456L, "desc",
                "v1", "model.safetensors", "not-a-hash");
        assertEquals("", item.sha256);
    }

    @Test
    public void onlineResultsOnlyAllowKindCompatibleModelFiles() {
        assertTrue(ModelStoreRepository.isSupportedDownloadFile("Checkpoint", "model.safetensors"));
        assertTrue(ModelStoreRepository.isSupportedDownloadFile("LoRA", "style.lora"));
        assertTrue(ModelStoreRepository.isSupportedDownloadFile("VAE", "vae.ckpt"));
        assertTrue(ModelStoreRepository.isSupportedDownloadFile("ControlNet", "control.safetensors"));
        assertTrue(!ModelStoreRepository.isSupportedDownloadFile("LoRA", "preview.png"));
        assertTrue(!ModelStoreRepository.isSupportedDownloadFile("ControlNet", "model.zip"));
        assertTrue(!ModelStoreRepository.isSupportedDownloadFile("Checkpoint", "config.json"));
    }
}
