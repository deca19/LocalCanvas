package com.localcanvas.app;

import java.io.File;

/** Builds the fixed SD1.5 IP-Adapter graph; user text is escaped as DGL string data. */
final class DglIpAdapterGraph {
    private DglIpAdapterGraph() {}

    static String build(File model, File encoder, File adapter, String prompt, String negative,
                        int width, int height, int steps, float cfg, long seed, float strength) {
        return build(model, encoder, adapter, prompt, negative, width, height, steps, cfg, seed, strength, "dpm++2m", "karras");
    }

    static String build(File model, File encoder, File adapter, String prompt, String negative,
                        int width, int height, int steps, float cfg, long seed, float strength,
                        String method, String scheduler) {
        require(model, "model");
        require(encoder, "vision encoder");
        require(adapter, "IP-Adapter");
        if (width < 64 || height < 64 || width % 8 != 0 || height % 8 != 0 || steps < 1 || steps > 200
                || !Float.isFinite(cfg) || cfg < 1f || cfg > 30f || strength < 0f || strength > 2f
                || method == null || method.trim().isEmpty() || scheduler == null || scheduler.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid IP-Adapter generation settings");
        }
        return "# version: 0.0.0\n" +
                "var {\n" +
                " weights = \"" + q(model.getAbsolutePath()) + "\"\n" +
                " vision_encoder_path = \"" + q(encoder.getAbsolutePath()) + "\"\n" +
                " ip_adapter_path = \"" + q(adapter.getAbsolutePath()) + "\"\n" +
                " prompt = \"" + q(prompt == null ? "" : prompt) + "\"\n" +
                " negative_prompt = \"" + q(negative == null ? "" : negative) + "\"\n" +
                " width = " + width + "\n height = " + height + "\n steps = " + steps +
                "\n cfg_scale = " + Float.toString(cfg) + "\n seed = " + seed +
                "\n strength = " + Float.toString(strength) + "\n}\n" +
                "fn main(image) {\n" +
                " unet = load_unet(weights)\n" +
                " text = load_text_encoder(weights)\n" +
                " vae = load_vae(weights)\n" +
                " vision = load_vision_encoder(vision_encoder_path)\n" +
                " adapter = ip_adapter::load(ip_adapter_path, family = \"sd1\")\n" +
                " embedding = encode_vision(vision, image, pooled = true)\n" +
                " positive_image = ip_adapter::project(adapter, embedding)\n" +
                " negative_image = ip_adapter::project(adapter, tensor::zeros_like(embedding))\n" +
                " positive = ip_adapter::apply(encode_prompt(text, prompt, width = width, height = height), adapter, positive_image, strength = strength)\n" +
                " negative = ip_adapter::apply(encode_prompt(text, negative_prompt, width = width, height = height), adapter, negative_image, strength = strength)\n" +
                " pos = predictor(unet, positive, prediction = \"eps\")\n" +
                " neg = predictor(unet, negative, prediction = \"eps\")\n" +
                " base = tensor::zeros(latent_shape(vae, width = width, height = height))\n" +
                " guided = cfg(pos, neg, scale = cfg_scale)\n" +
                " sigmas = make_sigmas(guided, latent = base, scheduler = \"" + q(scheduler) + "\", steps = steps)\n" +
                " rng = make_rng(\"cuda\", seed = seed)\n" +
                " start = add_noise(guided, base, tensor::randn_like(base, rng = rng), sigma = sigmas[0])\n" +
                " latent = sample(start, sigmas, predict = guided, method = \"" + q(method) + "\", rng = rng)\n" +
                " image = vae_decode(vae, unet_to_vae_latents(vae, latent))\n" +
                " return { image = image }\n}\n";
    }

    /**
     * Official stable-diffusion.cpp DGL composition: IP-Adapter and one
     * ControlNet are applied to both CFG branches before prediction. The
     * native ABI currently has one ControlNet slot, so this method deliberately
     * represents one real ControlNet, not a fake multi-model prompt merge.
     */
    static String buildWithControl(File model, File encoder, File adapter, File controlNet,
                                   String controlType, String prompt, String negative,
                                   int width, int height, int steps, float cfg, long seed,
                                   float ipStrength, float controlStrength,
                                   String method, String scheduler) {
        require(model, "model");
        require(encoder, "vision encoder");
        require(adapter, "IP-Adapter");
        require(controlNet, "ControlNet");
        if (width < 64 || height < 64 || width % 8 != 0 || height % 8 != 0 || steps < 1 || steps > 200
                || !Float.isFinite(cfg) || cfg < 1f || cfg > 30f
                || !Float.isFinite(ipStrength) || ipStrength < 0f || ipStrength > 2f
                || !Float.isFinite(controlStrength) || controlStrength < 0f || controlStrength > 2f
                || method == null || method.trim().isEmpty() || scheduler == null || scheduler.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid IP-Adapter/ControlNet generation settings");
        }
        String type = controlType == null || controlType.trim().isEmpty() ? "none" : controlType.trim();
        return "# version: 0.0.0\n" +
                "var {\n" +
                " weights = \"" + q(model.getAbsolutePath()) + "\"\n" +
                " vision_encoder_path = \"" + q(encoder.getAbsolutePath()) + "\"\n" +
                " ip_adapter_path = \"" + q(adapter.getAbsolutePath()) + "\"\n" +
                " control_path = \"" + q(controlNet.getAbsolutePath()) + "\"\n" +
                " control_type = \"" + q(type) + "\"\n" +
                " prompt = \"" + q(prompt == null ? "" : prompt) + "\"\n" +
                " negative_prompt = \"" + q(negative == null ? "" : negative) + "\"\n" +
                " width = " + width + "\n height = " + height + "\n steps = " + steps +
                "\n cfg_scale = " + Float.toString(cfg) + "\n seed = " + seed +
                "\n ip_strength = " + Float.toString(ipStrength) +
                "\n control_strength = " + Float.toString(controlStrength) + "\n" +
                "}\n" +
                "fn main(image, control_image) {\n" +
                " unet = load_unet(weights)\n" +
                " text = load_text_encoder(weights)\n" +
                " vae = load_vae(weights)\n" +
                " vision = load_vision_encoder(vision_encoder_path)\n" +
                " adapter = ip_adapter::load(ip_adapter_path, family = \"sd1\")\n" +
                " control = controlnet::load(control_path, family = \"sd1\")\n" +
                " embedding = encode_vision(vision, image, pooled = true)\n" +
                " positive_image = ip_adapter::project(adapter, embedding)\n" +
                " negative_image = ip_adapter::project(adapter, tensor::zeros_like(embedding))\n" +
                " positive = ip_adapter::apply(encode_prompt(text, prompt, width = width, height = height), adapter, positive_image, strength = ip_strength)\n" +
                " negative = ip_adapter::apply(encode_prompt(text, negative_prompt, width = width, height = height), adapter, negative_image, strength = ip_strength)\n" +
                " hint = tensor::interpolate(control_image, size = [width, height], axes = [1, 2], mode = \"nearest\")\n" +
                " controlled_positive = controlnet::apply(positive, control, hint, strength = control_strength, type = control_type)\n" +
                " controlled_negative = controlnet::apply(negative, control, hint, strength = control_strength, type = control_type)\n" +
                " pos = predictor(unet, controlled_positive, prediction = \"eps\")\n" +
                " neg = predictor(unet, controlled_negative, prediction = \"eps\")\n" +
                " base = tensor::zeros(latent_shape(vae, width = width, height = height))\n" +
                " guided = cfg(pos, neg, scale = cfg_scale)\n" +
                " sigmas = make_sigmas(guided, latent = base, scheduler = scheduler, steps = steps)\n" +
                " rng = make_rng(\"cuda\", seed = seed)\n" +
                " start = add_noise(guided, base, tensor::randn_like(base, rng = rng), sigma = sigmas[0])\n" +
                " latent = sample(start, sigmas, predict = guided, method = method, rng = rng)\n" +
                " image = vae_decode(vae, unet_to_vae_latents(vae, latent))\n" +
                " return { image = image }\n}\n";
    }

    private static void require(File f, String name) {
        if (f == null || !f.isFile()) throw new IllegalArgumentException(name + " model is not installed");
    }

    private static String q(String value) {
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '"') out.append('\\');
            if (c == '\n') out.append("\\n");
            else if (c == '\r') out.append("\\r");
            else out.append(c);
        }
        return out.toString();
    }
}
