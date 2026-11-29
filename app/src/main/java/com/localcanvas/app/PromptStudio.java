package com.localcanvas.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.json.JSONArray;

/**
 * Offline Prompt Studio: categorized tag DB, Korean->English tag translation,
 * duplicate removal, conflict detection, weight adjustment, presets, and history.
 * Zero paid APIs required.
 */
public final class PromptStudio {
    private final SharedPreferences prefs;

    public static final Map<String, String[]> CATEGORIES = new LinkedHashMap<>();
    private static final Map<String, String> KO_TO_EN = new LinkedHashMap<>();
    private static final String[][] CONFLICTS = {
        {"day", "night"}, {"solo", "multiple girls"}, {"solo", "2girls"},
        {"monochrome", "colorful"}, {"outdoors", "indoors"},
        {"short hair", "long hair"}, {"smile", "crying"}
    };

    static {
        CATEGORIES.put("품질", new String[]{"masterpiece", "best quality", "highly detailed", "ultra-detailed", "sharp focus", "highres"});
        CATEGORIES.put("인물", new String[]{"1girl", "1boy", "solo", "2girls", "portrait", "upper body", "full body", "cowboy shot"});
        CATEGORIES.put("의상", new String[]{"school uniform", "casual wear", "hoodie", "dress", "jacket", "armor", "cyberpunk outfit", "traditional clothes"});
        CATEGORIES.put("표정", new String[]{"smile", "gentle smile", "serious", "blush", "looking at viewer", "closed eyes", "surprised", "crying"});
        CATEGORIES.put("자세", new String[]{"standing", "sitting", "walking", "running", "dynamic pose", "arms behind back", "leaning forward"});
        CATEGORIES.put("배경", new String[]{"outdoors", "indoors", "cityscape", "night sky", "forest", "cafe", "classroom", "cherry blossoms", "day", "night"});
        CATEGORIES.put("조명", new String[]{"cinematic lighting", "soft lighting", "rim light", "volumetric lighting", "sunset", "neon lights", "backlighting"});
        CATEGORIES.put("구도/화풍", new String[]{"anime style", "webtoon style", "watercolor", "oil painting", "cel shading", "depth of field", "wide shot", "close-up", "colorful", "monochrome"});

        CATEGORIES.put("자연", new String[]{"mountain", "river", "lake", "ocean", "waterfall", "meadow", "desert", "snow", "rain", "fog", "clouds", "stars", "moon", "sunrise", "autumn leaves", "pine trees", "wildflowers", "island", "valley", "cliff"});
        CATEGORIES.put("건축", new String[]{"library", "museum", "train station", "garden", "castle", "bridge", "market", "street", "rooftop", "greenhouse", "observatory", "workshop", "laboratory", "wooden house", "stone wall", "window", "courtyard"});
        CATEGORIES.put("색상", new String[]{"pastel colors", "warm colors", "cool colors", "muted colors", "vibrant colors", "blue palette", "green palette", "golden tones", "earth tones", "high contrast", "low contrast"});
        CATEGORIES.put("머리", new String[]{"black hair", "brown hair", "silver hair", "white hair", "blonde hair", "blue hair", "red hair", "curly hair", "straight hair", "wavy hair", "ponytail", "braid", "bangs", "side part", "long hair", "short hair"});
        CATEGORIES.put("카메라", new String[]{"eye level", "low angle", "high angle", "bird's-eye view", "side view", "back view", "three-quarter view", "symmetrical composition", "rule of thirds", "panorama", "macro", "foreground", "background", "bokeh"});
        CATEGORIES.put("소품", new String[]{"book", "umbrella", "backpack", "camera", "headphones", "notebook", "flower bouquet", "lantern", "teacup", "bicycle", "scarf", "glasses", "hat", "clock", "robot", "telescope"});
        CATEGORIES.put("재질", new String[]{"wood", "glass", "metal", "ceramic", "paper texture", "fabric", "stone", "brushed metal", "matte finish", "glossy finish", "soft texture", "grainy texture"});
        CATEGORIES.put("상호작용", new String[]{"holding hands", "hugging", "looking at each other", "facing each other", "sitting together", "back to back", "hand on shoulder", "sharing an umbrella", "talking", "dancing", "fighting", "high five", "carrying", "protecting", "reaching toward viewer"});
        CATEGORIES.put("구도", new String[]{"two shot", "group shot", "dynamic angle", "isometric", "centered composition", "off-center composition", "negative space", "leading lines", "depth layering", "full scene", "wide composition", "vertical composition", "thumbnail composition"});
        CATEGORIES.put("효과", new String[]{"motion blur", "sparkles", "glow", "lens flare", "light particles", "dust particles", "wind effect", "rain drops", "speed lines", "bloom", "chromatic aberration", "film grain", "dramatic shadows"});
        CATEGORIES.put("인물 디테일", new String[]{"freckles", "beauty mark", "earrings", "necklace", "hair ornament", "ribbon", "hairclip", "gloves", "boots", "socks", "tights", "wristband", "brooch", "shoulder bag", "rolled sleeves", "layered clothing", "matching accessories", "uniform details", "simple background"});
        CATEGORIES.put("동작", new String[]{"waving", "pointing", "hand gesture", "peace sign", "thumbs up", "arms crossed", "hand on hip", "hands in pockets", "looking back", "turning around", "jumping", "stretching", "kneeling", "lying down", "resting", "reading", "writing", "drinking", "eating", "playing instrument"});
        CATEGORIES.put("장면 분위기", new String[]{"peaceful atmosphere", "cozy atmosphere", "mysterious atmosphere", "romantic atmosphere", "adventurous atmosphere", "dramatic atmosphere", "hopeful atmosphere", "melancholic atmosphere", "festive atmosphere", "quiet moment", "morning mood", "late afternoon", "twilight", "midnight", "summer atmosphere", "winter atmosphere", "spring atmosphere", "autumn atmosphere", "dreamlike", "nostalgic"});
        CATEGORIES.put("렌더링", new String[]{"clean lineart", "detailed background", "consistent proportions", "soft gradients", "subtle shading", "ambient occlusion", "rim highlights", "reflective light", "color harmony", "limited palette", "natural skin tones", "clear silhouette", "fine details", "high contrast edges", "smooth texture", "illustration", "concept art", "comic panel", "cover illustration", "key visual"});
        CATEGORIES.put("카메라 추가", new String[]{"portrait orientation", "landscape orientation", "medium shot", "long shot", "extreme close-up", "dutch angle", "overhead view", "worm's-eye view", "front view", "profile view", "shallow depth of field", "deep focus", "tilt-shift", "fisheye lens", "telephoto lens", "wide-angle lens", "cinematic framing", "balanced framing", "asymmetric framing"});
        CATEGORIES.put("안전 네거티브 추가", new String[]{"bad proportions", "deformed", "disfigured", "extra limbs", "fused fingers", "malformed hands", "asymmetrical eyes", "duplicate face", "cut off", "overexposed", "underexposed", "oversaturated", "color banding", "moiré", "compression noise", "unreadable text", "logo", "artist name", "frame", "border"});
        CATEGORIES.put("환경 디테일", new String[]{"brick wall", "concrete wall", "wooden floor", "tile floor", "cobblestone", "glass window", "curtain", "bookshelf", "street lamp", "traffic sign", "power lines", "park bench", "flower bed", "fountain", "pond", "wooden fence", "stone path", "snowy ground", "wet pavement", "fallen leaves", "paper lanterns", "string lights", "stage curtain", "studio backdrop"});
        CATEGORIES.put("날씨", new String[]{"clear sky", "overcast sky", "partly cloudy", "light rain", "heavy rain", "drizzle", "snowfall", "blizzard", "mist", "haze", "thunderstorm", "rainbow", "sun rays", "cloud shadows", "windy", "calm weather", "morning mist", "sea breeze", "frost", "ice crystals", "puddle reflections", "rainbow after rain", "weathered surface", "fresh snow"});
        CATEGORIES.put("판타지 요소", new String[]{"floating islands", "ancient ruins", "crystal cave", "magic circle", "enchanted forest", "fairy lights", "glowing runes", "mystic portal", "dragon statue", "woodland spirit", "moonlit garden", "hidden temple", "sky bridge", "fantasy village", "royal courtyard", "wizard tower", "treasure chest", "ancient map", "magical artifact", "starry realm", "cloud kingdom", "spirit animals", "ethereal glow", "celestial motifs", "legendary weapon", "adventure path", "mysterious gate", "sacred tree", "water shrine", "fireflies"});
        CATEGORIES.put("기술 요소", new String[]{"holographic display", "transparent screen", "neon interface", "robot assistant", "mechanical parts", "circuit pattern", "futuristic vehicle", "space station", "orbital view", "research lab", "control room", "server racks", "electric cables", "energy core", "digital particles", "augmented reality", "smart glasses", "cyber city", "industrial machinery", "exploration suit", "drone camera", "solar panels", "metal corridor", "warning lights", "virtual landscape", "data stream", "synthetic materials", "precision tools", "maintenance bay", "technical blueprint"});
        CATEGORIES.put("안전 네거티브", new String[]{"low quality", "worst quality", "blurry", "out of focus", "bad anatomy", "bad hands", "extra fingers", "missing fingers", "duplicate", "cropped", "watermark", "signature", "text", "jpeg artifacts"});
        KO_TO_EN.put("소녀", "1girl");
        KO_TO_EN.put("소년", "1boy");
        KO_TO_EN.put("단독", "solo");
        KO_TO_EN.put("미소", "smile");
        KO_TO_EN.put("웃음", "gentle smile");
        KO_TO_EN.put("긴머리", "long hair");
        KO_TO_EN.put("단발", "short hair");
        KO_TO_EN.put("교복", "school uniform");
        KO_TO_EN.put("드레스", "dress");
        KO_TO_EN.put("후드", "hoodie");
        KO_TO_EN.put("야외", "outdoors");
        KO_TO_EN.put("실내", "indoors");
        KO_TO_EN.put("도시", "cityscape");
        KO_TO_EN.put("밤하늘", "night sky");
        KO_TO_EN.put("밤", "night");
        KO_TO_EN.put("낮", "day");
        KO_TO_EN.put("노을", "sunset");
        KO_TO_EN.put("벚꽃", "cherry blossoms");
        KO_TO_EN.put("카페", "cafe");
        KO_TO_EN.put("교실", "classroom");
        KO_TO_EN.put("애니", "anime style");
        KO_TO_EN.put("웹툰", "webtoon style");
        KO_TO_EN.put("수채화", "watercolor");
        KO_TO_EN.put("고화질", "masterpiece, best quality");
        KO_TO_EN.put("역광", "backlighting");
        KO_TO_EN.put("주근깨", "freckles");
        KO_TO_EN.put("귀걸이", "earrings");
        KO_TO_EN.put("목걸이", "necklace");
        KO_TO_EN.put("리본", "ribbon");
        KO_TO_EN.put("장갑", "gloves");
        KO_TO_EN.put("부츠", "boots");
        KO_TO_EN.put("손흔들기", "waving");
        KO_TO_EN.put("브이", "peace sign");
        KO_TO_EN.put("팔짱", "arms crossed");
        KO_TO_EN.put("무릎꿇기", "kneeling");
        KO_TO_EN.put("독서", "reading");
        KO_TO_EN.put("평화로운", "peaceful atmosphere");
        KO_TO_EN.put("신비로운", "mysterious atmosphere");
        KO_TO_EN.put("낭만적인", "romantic atmosphere");
        KO_TO_EN.put("몽환적인", "dreamlike");
        KO_TO_EN.put("향수", "nostalgic");
        KO_TO_EN.put("깔끔한 선화", "clean lineart");
        KO_TO_EN.put("세로 구도", "portrait orientation");
        KO_TO_EN.put("가로 구도", "landscape orientation");
        KO_TO_EN.put("정면", "front view");
        KO_TO_EN.put("옆모습", "profile view");
        KO_TO_EN.put("전신", "full body");
        KO_TO_EN.put("상반신", "upper body");
        KO_TO_EN.put("클로즈업", "close-up");
    }

    public PromptStudio(Context c) {
        prefs = c.getSharedPreferences("prompt_studio", Context.MODE_PRIVATE);
    }

    public List<String> suggestions(String prefix) {
        List<String> out = new ArrayList<>();
        String q = prefix == null ? "" : prefix.trim().toLowerCase(Locale.US);
        // User choices are intentionally ranked first, but all suggestions remain
        // deterministic so the cursor autocomplete does not jump while typing.
        for (String t : favorites()) addMatch(out, t, q);
        for (String t : customTags()) addMatch(out, t, q);
        for (Map.Entry<String, String> ko : KO_TO_EN.entrySet()) {
            if (q.isEmpty() || ko.getKey().contains(q) || ko.getValue().contains(q)) {
                if (!out.contains(ko.getValue())) out.add(ko.getValue());
            }
        }
        for (String[] arr : CATEGORIES.values()) {
            for (String t : arr) {
                if ((q.isEmpty() || t.contains(q)) && !out.contains(t)) out.add(t);
            }
        }
        return out;
    }

    private static void addMatch(List<String> out, String value, String query) {
        if (value == null || value.trim().isEmpty()) return;
        String normalized = value.trim();
        if (query.isEmpty() || normalized.toLowerCase(Locale.US).contains(query)) {
            if (!out.contains(normalized)) out.add(normalized);
        }
    }

    /** Stores a user tag without pretending it is part of the shipped catalog. */
    public void addCustomTag(String tag) {
        String t = tag == null ? "" : tag.trim();
        if (t.isEmpty() || t.length() > 96) return;
        JSONArray next = new JSONArray();
        for (String v : customTags()) if (!v.equalsIgnoreCase(t)) next.put(v);
        next.put(t);
        prefs.edit().putString("custom_tags", next.toString()).apply();
    }

    public List<String> customTags() { return readTagArray("custom_tags"); }

    /** Toggles a tag in the persisted favorite list and returns its new state. */
    public boolean toggleFavorite(String tag) {
        String t = tag == null ? "" : tag.trim();
        if (t.isEmpty()) return false;
        List<String> next = new ArrayList<>(favorites());
        int found = -1;
        for (int i = 0; i < next.size(); i++) if (next.get(i).equalsIgnoreCase(t)) { found = i; break; }
        if (found >= 0) next.remove(found); else next.add(t);
        JSONArray arr = new JSONArray();
        for (String v : next) arr.put(v);
        prefs.edit().putString("favorite_tags", arr.toString()).apply();
        return found < 0;
    }

    public boolean isFavorite(String tag) {
        if (tag == null) return false;
        for (String v : favorites()) if (v.equalsIgnoreCase(tag.trim())) return true;
        return false;
    }

    public List<String> favorites() { return readTagArray("favorite_tags"); }

    private List<String> readTagArray(String key) {
        List<String> result = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(key, "[]"));
            for (int i = 0; i < arr.length(); i++) addMatch(result, arr.optString(i), "");
        } catch (Exception ignored) {}
        return result;
    }

    public String translateKoreanInput(String input) {
        if (input == null || input.trim().isEmpty()) return "";
        String[] tokens = input.split("[,\\n]+");
        List<String> out = new ArrayList<>();
        for (String raw : tokens) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            String mapped = KO_TO_EN.get(t);
            if (mapped != null) {
                out.add(mapped);
            } else {
                String replaced = t;
                for (Map.Entry<String, String> e : KO_TO_EN.entrySet()) {
                    if (replaced.contains(e.getKey())) {
                        replaced = replaced.replace(e.getKey(), e.getValue());
                    }
                }
                out.add(replaced);
            }
        }
        return deduplicate(String.join(", ", out));
    }

    public String deduplicate(String prompt) {
        if (prompt == null) return "";
        Set<String> seen = new LinkedHashSet<>();
        for (String part : prompt.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) seen.add(t);
        }
        return String.join(", ", seen);
    }

    public List<String> detectConflicts(String prompt) {
        List<String> found = new ArrayList<>();
        if (prompt == null) return found;
        String lower = prompt.toLowerCase(Locale.US);
        for (String[] pair : CONFLICTS) {
            if (lower.contains(pair[0]) && lower.contains(pair[1])) {
                found.add(pair[0] + " ↔ " + pair[1]);
            }
        }
        return found;
    }

    public String applyWeight(String tag, float weight) {
        String clean = tag == null ? "" : tag.trim();
        if (clean.isEmpty()) return "";
        if (Math.abs(weight - 1.0f) < 0.05f) return clean;
        return String.format(Locale.US, "(%s:%.2f)", clean, weight);
    }

    public void save(String name, String prompt, String negative) {
        if (name == null || name.trim().isEmpty()) return;
        prefs.edit().putString("p." + name.trim(), prompt).putString("n." + name.trim(), negative).apply();
    }

    /** Removes one user preset without touching history or the tag catalog. */
    public boolean delete(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        String key = name.trim();
        if (!prefs.contains("p." + key) && !prefs.contains("n." + key)) return false;
        prefs.edit().remove("p." + key).remove("n." + key).apply();
        return true;
    }

    public String prompt(String name) { return prefs.getString("p." + name, ""); }
    public String negative(String name) { return prefs.getString("n." + name, ""); }

    public Set<String> names() {
        Set<String> s = new TreeSet<>();
        for (String k : prefs.getAll().keySet()) {
            if (k.startsWith("p.")) s.add(k.substring(2));
        }
        return s;
    }

    public void pushHistory(String prompt) {
        if (prompt == null || prompt.trim().isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(prefs.getString("_history", "[]"));
            JSONArray next = new JSONArray();
            next.put(prompt.trim());
            for (int i = 0; i < arr.length() && next.length() < 25; i++) {
                String v = arr.optString(i);
                if (!v.equals(prompt.trim())) next.put(v);
            }
            prefs.edit().putString("_history", next.toString()).apply();
        } catch (Exception ignored) {}
    }

    public List<String> history() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("_history", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
        } catch (Exception ignored) {}
        return out;
    }

    public String randomTags(int count) {
        List<String> all = new ArrayList<>();
        for (String[] arr : CATEGORIES.values()) all.addAll(Arrays.asList(arr));
        Collections.shuffle(all);
        return String.join(", ", all.subList(0, Math.max(0, Math.min(count, all.size()))));
    }

    /** Creates a deterministic prompt-mixing expression without hiding model limitations. */
    public String mix(String first, String second, float strength) {
        String a = deduplicate(first);
        String b = deduplicate(second);
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        float w = Math.max(0f, Math.min(1f, strength));
        return String.format(Locale.US, "(%s:%.2f), (%s:%.2f)", a, 1f - w, b, w);
    }

    /** Approximation for UI guidance; this is not a model-specific tokenizer count. */
    public int estimatedTokenCount(String prompt) {
        if (prompt == null || prompt.trim().isEmpty()) return 0;
        int count = 0;
        for (String part : prompt.split("[,\\s]+")) if (!part.trim().isEmpty()) count++;
        return count;
    }
}

