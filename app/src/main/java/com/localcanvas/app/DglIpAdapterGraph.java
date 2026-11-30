package com.localcanvas.app;

import java.io.File;

/** Builds the fixed SD1.5 IP-Adapter graph; user text is escaped as DGL string data. */
final class DglIpAdapterGraph {
    /**
     * The Android build supports Vulkan and CPU, not CUDA.  DGL's RNG is an
     * independent algorithm selector, so keeping the seeded stream on CPU
     * avoids accidentally requiring a CUDA backend while tensors execute on
     * the selected diffusion backend.
     */
    private static final String RNG_ALGORITHM = "cpu";

    private DglIpAdapterGraph() {}

    static String build(File model, File encoder, File adapter, String prompt, String negative,
                        int width, int height, int steps, float cfg, long seed, float strength) {
        return build(model, encoder, adapter, prompt, negative, width, height, steps, cfg, seed, strength, "dpm++2m", "karras");
    }

    /**
     * Builds the real multi-reference IP-Adapter graph. Each host image is
     * encoded independently and applied as a separate IP-Adapter binding;
     * references are not flattened into prompt text.
     */
    static String buildWithReferences(File model, File encoder, File adapter, int referenceCount,
                                      String prompt, String negative, int width, int height,
                                      int steps, float cfg, long seed, float strength,
                                      String method, String scheduler) {
        float[] strengths = new float[referenceCount];
        java.util.Arrays.fill(strengths, strength);
        return buildWithReferences(model, encoder, adapter, referenceCount, prompt, negative,
                width, height, steps, cfg, seed, strengths, method, scheduler);
    }

    /** Builds the multi-reference graph with one independently persisted weight per image. */
    static String buildWithReferences(File model, File encoder, File adapter, int referenceCount,
                                      String prompt, String negative, int width, int height,
                                      int steps, float cfg, long seed, float[] strengths,
                                      String method, String scheduler) {
        require(model, "model");
        require(encoder, "vision encoder");
        require(adapter, "IP-Adapter");
        if (referenceCount < 2 || referenceCount > 16 || width < 64 || height < 64
                || width % 8 != 0 || height % 8 != 0 || steps < 1 || steps > 200
                || !Float.isFinite(cfg) || cfg < 1f || cfg > 30f
                || strengths == null || strengths.length != referenceCount
                || method == null || method.trim().isEmpty()
                || scheduler == null || scheduler.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid multi-reference IP-Adapter generation settings");
        }
        for (float value : strengths) {
            if (!Float.isFinite(value) || value < 0f || value > 2f) {
                throw new IllegalArgumentException("Invalid multi-reference IP-Adapter strength");
            }
        }
        StringBuilder b = new StringBuilder(3000 + referenceCount * 260);
        b.append("# version: 0.0.0\nvar {\n")
                .append(" weights = \"").append(q(model.getAbsolutePath())).append("\"\n")
                .append(" vision_encoder_path = \"").append(q(encoder.getAbsolutePath())).append("\"\n")
                .append(" ip_adapter_path = \"").append(q(adapter.getAbsolutePath())).append("\"\n")
                .append(" prompt = \"").append(q(prompt == null ? "" : prompt)).append("\"\n")
                .append(" negative_prompt = \"").append(q(negative == null ? "" : negative)).append("\"\n")
                .append(" width = ").append(width).append("\n height = ").append(height)
                .append("\n steps = ").append(steps).append("\n cfg_scale = ").append(cfg)
                .append("\n seed = ").append(seed)
                .append("\n}\nfn main(");
        for (int i = 0; i < referenceCount; i++) {
            if (i > 0) b.append(", ");
            b.append("image").append(i);
        }
        b.append(") {\n")
                .append(" unet = load_unet(weights)\n text = load_text_encoder(weights)\n")
                .append(" vae = load_vae(weights)\n vision = load_vision_encoder(vision_encoder_path)\n")
                .append(" adapter = ip_adapter::load(ip_adapter_path, family = \"sd1\")\n")
                .append(" positive = encode_prompt(text, prompt, width = width, height = height)\n")
                .append(" negative = encode_prompt(text, negative_prompt, width = width, height = height)\n");
        for (int i = 0; i < referenceCount; i++) {
            b.append(" embedding").append(i).append(" = encode_vision(vision, image").append(i).append(", pooled = true)\n")
                    .append(" positive_tokens").append(i).append(" = ip_adapter::project(adapter, embedding").append(i).append(")\n")
                    .append(" negative_tokens").append(i).append(" = ip_adapter::project(adapter, tensor::zeros_like(embedding").append(i).append("))\n")
                    .append(" positive = ip_adapter::apply(positive, adapter, positive_tokens").append(i).append(", strength = ")
                    .append(strengths[i]).append(")\n")
                    .append(" negative = ip_adapter::apply(negative, adapter, negative_tokens").append(i).append(", strength = ")
                    .append(strengths[i]).append(")\n");
        }
        b.append(" pos = predictor(unet, positive, prediction = \"eps\")\n")
                .append(" neg = predictor(unet, negative, prediction = \"eps\")\n")
                .append(" base = tensor::zeros(latent_shape(vae, width = width, height = height))\n")
                .append(" guided = cfg(pos, neg, scale = cfg_scale)\n")
                .append(" sigmas = make_sigmas(guided, latent = base, scheduler = \"").append(q(scheduler)).append("\", steps = steps)\n")
                .append(" rng = make_rng(\"").append(RNG_ALGORITHM).append("\", seed = seed)\n")
                .append(" start = add_noise(guided, base, tensor::randn_like(base, rng = rng), sigma = sigmas[0])\n")
                .append(" latent = sample(start, sigmas, predict = guided, method = \"").append(q(method)).append("\", rng = rng)\n")
                .append(" image = vae_decode(vae, unet_to_vae_latents(vae, latent))\n return { image = image }\n}\n");
        return b.toString();
    }

    /**
     * Builds a DGL graph with multiple real ControlNet bindings. Each model
     * and hint is independent and is applied to both CFG branches; no hint is
     * merged into prompt text. The caller must provide matching arrays.
     */
    static String buildWithControls(File model, File[] controlModels, String[] controlTypes,
                                    int width, int height, int steps, float cfg, long seed,
                                    String prompt, String negative, float[] strengths,
                                    String method, String scheduler) {
        require(model, "model");
        if (controlModels == null || controlTypes == null || strengths == null
                || controlModels.length < 2 || controlModels.length > 8
                || controlModels.length != controlTypes.length || controlModels.length != strengths.length
                || width < 64 || height < 64 || width % 8 != 0 || height % 8 != 0
                || steps < 1 || steps > 200 || !Float.isFinite(cfg) || cfg < 1f || cfg > 30f
                || method == null || method.trim().isEmpty() || scheduler == null || scheduler.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid multi-ControlNet generation settings");
        }
        StringBuilder b = new StringBuilder(2600 + controlModels.length * 240);
        b.append("# version: 0.0.0\nvar {\n weights = \"").append(q(model.getAbsolutePath())).append("\"\n")
                .append(" prompt = \"").append(q(prompt == null ? "" : prompt)).append("\"\n")
                .append(" negative_prompt = \"").append(q(negative == null ? "" : negative)).append("\"\n")
                .append(" width = ").append(width).append("\n height = ").append(height)
                .append("\n steps = ").append(steps).append("\n cfg_scale = ").append(cfg)
                .append("\n seed = ").append(seed).append("\n}\nfn main(");
        for (int i = 0; i < controlModels.length; i++) {
            if (i > 0) b.append(", ");
            b.append("control_image").append(i);
        }
        b.append(") {\n unet = load_unet(weights)\n text = load_text_encoder(weights)\n vae = load_vae(weights)\n")
                .append(" positive = encode_prompt(text, prompt, width = width, height = height)\n")
                .append(" negative = encode_prompt(text, negative_prompt, width = width, height = height)\n");
        for (int i = 0; i < controlModels.length; i++) {
            require(controlModels[i], "ControlNet " + i);
            String type = controlTypes[i] == null || controlTypes[i].trim().isEmpty() ? "none" : controlTypes[i].trim();
            if (!Float.isFinite(strengths[i]) || strengths[i] < 0f || strengths[i] > 2f) {
                throw new IllegalArgumentException("ControlNet strength is invalid");
            }
            b.append(" control").append(i).append(" = controlnet::load(\"")
                    .append(q(controlModels[i].getAbsolutePath())).append("\", family = \"sd1\")\n")
                    .append(" positive = controlnet::apply(positive, control").append(i)
                    .append(", tensor::interpolate(control_image").append(i)
                    .append(", size = [width, height], axes = [1, 2], mode = \"nearest\"), strength = ")
                    .append(strengths[i]).append(", type = \"").append(q(type)).append("\")\n")
                    .append(" negative = controlnet::apply(negative, control").append(i)
                    .append(", tensor::interpolate(control_image").append(i)
                    .append(", size = [width, height], axes = [1, 2], mode = \"nearest\"), strength = ")
                    .append(strengths[i]).append(", type = \"").append(q(type)).append("\")\n");
        }
        b.append(" pos = predictor(unet, positive, prediction = \"eps\")\n neg = predictor(unet, negative, prediction = \"eps\")\n")
                .append(" base = tensor::zeros(latent_shape(vae, width = width, height = height))\n")
                .append(" guided = cfg(pos, neg, scale = cfg_scale)\n")
                .append(" sigmas = make_sigmas(guided, latent = base, scheduler = \"").append(q(scheduler)).append("\", steps = steps)\n")
                .append(" rng = make_rng(\"").append(RNG_ALGORITHM).append("\", seed = seed)\n start = add_noise(guided, base, tensor::randn_like(base, rng = rng), sigma = sigmas[0])\n")
                .append(" latent = sample(start, sigmas, predict = guided, method = \"").append(q(method)).append("\", rng = rng)\n")
                .append(" image = vae_decode(vae, unet_to_vae_latents(vae, latent))\n return { image = image }\n}\n");
        return b.toString();
    }

    /**
     * Composes independently named IP-Adapter references and ControlNet hints
     * in one graph. This is a real tensor-input path; no image is serialized
     * into prompt text and every model/strength remains independently bound.
     */
    static String buildWithReferencesAndControls(File model, File encoder, File adapter,
                                                 int referenceCount, File[] controlModels,
                                                 String[] controlTypes, int width, int height,
                                                 int steps, float cfg, long seed, String prompt,
                                                 String negative, float[] referenceStrengths,
                                                 float[] controlStrengths, String method,
                                                 String scheduler) {
        require(model, "model");
        require(encoder, "vision encoder");
        require(adapter, "IP-Adapter");
        if (referenceCount < 1 || referenceCount > 16 || controlModels == null
                || controlTypes == null || controlStrengths == null || controlModels.length < 2
                || controlModels.length > 8 || controlModels.length != controlTypes.length
                || controlModels.length != controlStrengths.length || referenceStrengths == null
                || referenceStrengths.length != referenceCount || width < 64 || height < 64
                || width % 8 != 0 || height % 8 != 0 || steps < 1 || steps > 200
                || !Float.isFinite(cfg) || cfg < 1f || cfg > 30f
                || method == null || method.trim().isEmpty()
                || scheduler == null || scheduler.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid IP-Adapter/multi-ControlNet settings");
        }
        for (float value : referenceStrengths) {
            if (!Float.isFinite(value) || value < 0f || value > 2f) {
                throw new IllegalArgumentException("Invalid IP-Adapter reference strength");
            }
        }
        StringBuilder b = new StringBuilder(4200 + referenceCount * 240 + controlModels.length * 260);
        b.append("# version: 0.0.0\nvar {\n")
                .append(" weights = \"").append(q(model.getAbsolutePath())).append("\"\n")
                .append(" vision_encoder_path = \"").append(q(encoder.getAbsolutePath())).append("\"\n")
                .append(" ip_adapter_path = \"").append(q(adapter.getAbsolutePath())).append("\"\n")
                .append(" prompt = \"").append(q(prompt == null ? "" : prompt)).append("\"\n")
                .append(" negative_prompt = \"").append(q(negative == null ? "" : negative)).append("\"\n")
                .append(" width = ").append(width).append("\n height = ").append(height)
                .append("\n steps = ").append(steps).append("\n cfg_scale = ").append(cfg)
                .append("\n seed = ").append(seed).append("\n}\nfn main(");
        for (int i = 0; i < referenceCount; i++) {
            if (i > 0) b.append(", ");
            b.append("image").append(i);
        }
        for (int i = 0; i < controlModels.length; i++) {
            b.append(", control_image").append(i);
        }
        b.append(") {\n unet = load_unet(weights)\n text = load_text_encoder(weights)\n")
                .append(" vae = load_vae(weights)\n vision = load_vision_encoder(vision_encoder_path)\n")
                .append(" adapter = ip_adapter::load(ip_adapter_path, family = \"sd1\")\n")
                .append(" positive = encode_prompt(text, prompt, width = width, height = height)\n")
                .append(" negative = encode_prompt(text, negative_prompt, width = width, height = height)\n");
        for (int i = 0; i < referenceCount; i++) {
            b.append(" embedding").append(i).append(" = encode_vision(vision, image").append(i)
                    .append(", pooled = true)\n positive_tokens").append(i)
                    .append(" = ip_adapter::project(adapter, embedding").append(i)
                    .append(")\n negative_tokens").append(i)
                    .append(" = ip_adapter::project(adapter, tensor::zeros_like(embedding").append(i)
                    .append("))\n positive = ip_adapter::apply(positive, adapter, positive_tokens")
                    .append(i).append(", strength = ").append(referenceStrengths[i])
                    .append(")\n negative = ip_adapter::apply(negative, adapter, negative_tokens")
                    .append(i).append(", strength = ").append(referenceStrengths[i]).append(")\n");
        }
        for (int i = 0; i < controlModels.length; i++) {
            require(controlModels[i], "ControlNet " + i);
            String type = controlTypes[i] == null || controlTypes[i].trim().isEmpty()
                    ? "none" : controlTypes[i].trim();
            if (!Float.isFinite(controlStrengths[i]) || controlStrengths[i] < 0f || controlStrengths[i] > 2f) {
                throw new IllegalArgumentException("ControlNet strength is invalid");
            }
            b.append(" control").append(i).append(" = controlnet::load(\"")
                    .append(q(controlModels[i].getAbsolutePath())).append("\", family = \"sd1\")\n")
                    .append(" hint").append(i).append(" = tensor::interpolate(control_image").append(i)
                    .append(", size = [width, height], axes = [1, 2], mode = \"nearest\")\n")
                    .append(" positive = controlnet::apply(positive, control").append(i)
                    .append(", hint").append(i).append(", strength = ").append(controlStrengths[i])
                    .append(", type = \"").append(q(type)).append("\")\n")
                    .append(" negative = controlnet::apply(negative, control").append(i)
                    .append(", hint").append(i).append(", strength = ").append(controlStrengths[i])
                    .append(", type = \"").append(q(type)).append("\")\n");
        }
        b.append(" pos = predictor(unet, positive, prediction = \"eps\")\n")
                .append(" neg = predictor(unet, negative, prediction = \"eps\")\n")
                .append(" base = tensor::zeros(latent_shape(vae, width = width, height = height))\n")
                .append(" guided = cfg(pos, neg, scale = cfg_scale)\n")
                .append(" sigmas = make_sigmas(guided, latent = base, scheduler = \"")
                .append(q(scheduler)).append("\", steps = steps)\n")
                .append(" rng = make_rng(\"").append(RNG_ALGORITHM).append("\", seed = seed)\n")
                .append(" start = add_noise(guided, base, tensor::randn_like(base, rng = rng), sigma = sigmas[0])\n")
                .append(" latent = sample(start, sigmas, predict = guided, method = \"")
                .append(q(method)).append("\", rng = rng)\n")
                .append(" image = vae_decode(vae, unet_to_vae_latents(vae, latent))\n")
                .append(" return { image = image }\n}\n");
        return b.toString();
    }

    static String build(File model, File encoder, File adapter, String prompt, String negative,
                        int width, int height, int steps, float cfg, long seed, float strength,
                        String method, String scheduler) {
        require(model, "model");
        require(encoder, "vision encoder");
        require(adapter, "IP-Adapter");
        if (width < 64 || height < 64 || width % 8 != 0 || height % 8 != 0 || steps < 1 || steps > 200
                || !Float.isFinite(cfg) || cfg < 1f || cfg > 30f
                || !Float.isFinite(strength) || strength < 0f || strength > 2f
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
                " rng = make_rng(\"cpu\", seed = seed)\n" +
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
                " sigmas = make_sigmas(guided, latent = base, scheduler = \"" + q(scheduler) + "\", steps = steps)\n" +
                " rng = make_rng(\"cpu\", seed = seed)\n" +
                " start = add_noise(guided, base, tensor::randn_like(base, rng = rng), sigma = sigmas[0])\n" +
                " latent = sample(start, sigmas, predict = guided, method = \"" + q(method) + "\", rng = rng)\n" +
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

    /** Current generated graphs use the stable-diffusion.cpp SD1 family contracts. */
    static boolean supportsSd1Family(String architecture) {
        if (architecture == null) return false;
        String value = architecture.toLowerCase(java.util.Locale.ROOT).replace(" ", "");
        return value.contains("sd1.x") || value.contains("sd1.5") || value.equals("sd1")
                || value.contains("sd1.x/");
    }
}
