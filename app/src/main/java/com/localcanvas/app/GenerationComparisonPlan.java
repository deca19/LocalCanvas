package com.localcanvas.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Validates the finite parameter variants used by the comparison queue. */
public final class GenerationComparisonPlan {
    public static final class Variant {
        public final int steps;
        public final float cfg;
        public final long seed;
        public final String sampler;
        public final String scheduler;

        public Variant(int steps, float cfg, long seed) {
            this(steps, cfg, seed, "euler", "auto");
        }

        public Variant(int steps, float cfg, long seed, String sampler, String scheduler) {
            this.steps = steps;
            this.cfg = cfg;
            this.seed = seed;
            this.sampler = sampler == null ? "euler" : sampler.trim();
            this.scheduler = scheduler == null ? "auto" : scheduler.trim();
        }
    }

    private GenerationComparisonPlan() {}

    public static List<Variant> parse(String stepsCsv, String cfgCsv, long seed) {
        return parseCartesian(stepsCsv, cfgCsv, String.valueOf(seed), 32);
    }

    /** Builds a bounded Cartesian comparison plan for the selected axes. */
    public static List<Variant> parseCartesian(String stepsCsv, String cfgCsv, String seedsCsv, int maxJobs) {
        return parseCartesian(stepsCsv, cfgCsv, seedsCsv, "euler", "auto", maxJobs);
    }

    /** Builds a bounded Cartesian plan including sampler and scheduler axes. */
    public static List<Variant> parseCartesian(String stepsCsv, String cfgCsv, String seedsCsv,
                                               String samplersCsv, String schedulersCsv, int maxJobs) {
        List<Integer> steps = parseInts(stepsCsv, 1, 200, "Steps");
        List<Float> cfg = parseFloats(cfgCsv, 1f, 30f, "CFG");
        List<Long> seeds = parseLongs(seedsCsv, "Seed");
        List<String> samplers = parseChoices(samplersCsv, "Sampler", new String[]{
                "euler", "euler_a", "heun", "dpm2", "dpm++2s_a", "dpm++2m", "dpm++2mv2", "ddim_trailing", "lcm"});
        List<String> schedulers = parseChoices(schedulersCsv, "Scheduler", new String[]{
                "auto", "discrete", "karras", "exponential", "sgm_uniform", "simple"});
        long count = (long) steps.size() * cfg.size() * seeds.size() * samplers.size() * schedulers.size();
        if (count > Math.max(1, maxJobs)) throw new IllegalArgumentException("비교 작업은 최대 " + maxJobs + "개까지 추가할 수 있습니다.");
        List<Variant> result = new ArrayList<>((int) count);
        for (int s : steps) for (float c : cfg) for (long seed : seeds)
            for (String sampler : samplers) for (String scheduler : schedulers) {
            result.add(new Variant(s, c, seed, sampler, scheduler));
        }
        return Collections.unmodifiableList(result);
    }

    private static List<String> parseChoices(String raw, String label, String[] allowed) {
        List<String> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) throw new IllegalArgumentException(label + " 목록이 비어 있습니다.");
        for (String token : raw.split(",")) {
            String value = token.trim();
            boolean supported = false;
            for (String candidate : allowed) if (candidate.equalsIgnoreCase(value)) { value = candidate; supported = true; break; }
            if (!supported) throw new IllegalArgumentException("지원하지 않는 " + label + ": " + value);
            if (!result.contains(value)) result.add(value);
        }
        return result;
    }

    private static List<Integer> parseInts(String raw, int min, int max, String label) {
        List<Integer> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) throw new IllegalArgumentException(label + " 목록이 비어 있습니다.");
        for (String token : raw.split(",")) {
            try {
                int value = Integer.parseInt(token.trim());
                if (value < min || value > max) throw new NumberFormatException();
                result.add(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(label + " 값은 " + min + "~" + max + " 범위의 정수여야 합니다.");
            }
        }
        return result;
    }

    private static List<Float> parseFloats(String raw, float min, float max, String label) {
        List<Float> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) throw new IllegalArgumentException(label + " 목록이 비어 있습니다.");
        for (String token : raw.split(",")) {
            try {
                float value = Float.parseFloat(token.trim());
                if (!Float.isFinite(value) || value < min || value > max) throw new NumberFormatException();
                result.add(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(label + " 값은 " + min + "~" + max + " 범위여야 합니다.");
            }
        }
        return result;
    }

    private static List<Long> parseLongs(String raw, String label) {
        List<Long> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) throw new IllegalArgumentException(label + " 목록이 비어 있습니다.");
        for (String token : raw.split(",")) {
            try { result.add(Long.parseLong(token.trim())); }
            catch (NumberFormatException e) { throw new IllegalArgumentException(label + " 값은 정수여야 합니다."); }
        }
        return result;
    }
}

