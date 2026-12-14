package mchorse.bbs_mod.cinebar;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CineMotionLearner
{
    private static final SecureRandom RNG = new SecureRandom();

    private static final Pattern TICK_LINE = Pattern.compile(
        "^(\\s*@tick\\s+)(-?\\d+(?:\\.\\d+)?)(?:\\s+([A-Za-z0-9_\\-]+))?(.*)$",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NON_ANIM_CALL = Pattern.compile(
        "^\\s*(?:camera|hideItem|item|form|morph|sound|command|subtitle|chat)\\s*\\(",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ANIM_CALL = Pattern.compile(
        "^(\\s*)(animate|animatePos|animateScale)\\s*\\(\\s*\"([^\"]+)\"\\s*,\\s*([^,]+)\\s*,\\s*([^,]+)\\s*,\\s*([^)]+)\\)(\\s*)$",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TAG_COMMENT = Pattern.compile(
        "^\\s*#\\s*(tags|label|etiket)\\s*[:=]\\s*(.+)$",
        Pattern.CASE_INSENSITIVE
    );

    private static final String[] SMOOTH_EASINGS = { "sine_inout", "quad_inout", "cubic_inout", "sine_out", "quad_out", "hermite" };
    private static final String[] SNAPPY_EASINGS = { "cubic_out", "quart_out", "exp_out", "back_out", "cubic_in", "quint_out" };
    private static final String[] BOUNCY_EASINGS = { "back_out", "back_inout", "elastic_out", "bounce_out", "sine_inout" };

    private static final List<String> FALLBACK_BONES = List.of("anchor", "body", "head", "right_arm", "left_arm", "right_leg", "left_leg");

    private static final Map<String, List<String>> VERBS = new LinkedHashMap<>();

    static
    {
        VERBS.put("jump", List.of("zipla", "ziplama", "zıpla", "zıplama", "atla", "atlama", "jump", "hop", "leap", "sıçra", "sicra"));
        VERBS.put("walk", List.of("yuru", "yurume", "yürü", "yürüme", "adim", "adım", "walk", "step", "yuruyus"));
        VERBS.put("run", List.of("kos", "kosma", "koş", "koşma", "kosu", "run", "sprint", "jog"));
        VERBS.put("attack", List.of("saldir", "saldiri", "saldır", "saldırı", "vur", "vurus", "vuruş", "yumruk", "tekme", "punch", "hit", "attack", "kick", "strike", "slash"));
        VERBS.put("wave", List.of("selam", "el salla", "salla", "wave", "hello", "greet", "bye"));
        VERBS.put("idle", List.of("bekle", "bekleme", "dur", "idle", "breath", "nefes", "stand"));
        VERBS.put("dance", List.of("dans", "oyna", "oynama", "dance", "groove"));
        VERBS.put("crouch", List.of("comel", "comelme", "çömel", "egil", "eğil", "crouch", "sneak", "duck"));
        VERBS.put("spin", List.of("don", "donme", "dön", "dönme", "spin", "turn", "rotate"));
        VERBS.put("fall", List.of("dus", "dusme", "düş", "düşme", "fall", "drop"));
        VERBS.put("hurt", List.of("hasar", "aci", "acı", "hurt", "damage", "hit reaction"));
        VERBS.put("nod", List.of("bas salla", "baş salla", "nod", "onayla"));
        VERBS.put("shake", List.of("titret", "titre", "salla", "shake", "tremble"));
    }

    private CineMotionLearner()
    {}

    public record Result(String script, String summary) {}

    public record Hint(
        String verb,
        double energy,
        int durationTicks,
        List<String> bones,
        List<String> easings,
        boolean loop,
        int samples
    ) {}

    private record Call(String fn, String bone, double[] values) {}

    private static final class Phase
    {
        final double u;
        final List<Call> calls;
        final String easing;

        Phase(double u, List<Call> calls, String easing)
        {
            this.u = u;
            this.calls = calls;
            this.easing = easing;
        }
    }

    private static final class Motion
    {
        final String name;
        final Set<String> tags = new LinkedHashSet<>();
        final Set<String> bones = new LinkedHashSet<>();
        final List<Phase> phases = new ArrayList<>();
        final List<String> easings = new ArrayList<>();
        boolean radians;
        int durationTicks = 40;
        double amplitude = 30D;

        Motion(String name)
        {
            this.name = name;
        }
    }

    private static final class Mods
    {
        double energy = 1D;
        double duration = 1D;
        boolean soft;
        boolean strong;
        boolean wild;
    }

    private static final class Request
    {
        String verb;
        final Set<String> keys = new LinkedHashSet<>();
        final Mods mods = new Mods();
    }

    public static Result generate(String request, List<String> liveBones, int defaultFrames, boolean loop, List<CineStyleLibrary.StyleSample> samples)
    {
        Request req = resolve(request);
        List<Motion> styleMotions = load(samples);

        Motion current = parseMotion("current script", request == null ? "" : request);

        if (current != null && !current.phases.isEmpty() && !current.bones.isEmpty())
        {
            Result result = synthesizeFromBase(current, styleMotions, req, liveBones, loop, true);
            String extras = extractNonAnimBlocks(request);

            return extras.isEmpty() ? result : new Result(result.script() + "\n\n" + extras, result.summary());
        }

        if (styleMotions.isEmpty())
        {
            return fallback(liveBones, defaultFrames, req.mods, loop);
        }

        List<Motion> matched = match(styleMotions, req);

        if (matched.size() == 1)
        {
            return synthesizeFromBase(matched.get(0), styleMotions, req, liveBones, loop, false);
        }

        if (matched.isEmpty())
        {
            Motion chosen = styleMotions.get(RNG.nextInt(styleMotions.size()));
            return synthesizeFromBase(chosen, styleMotions, req, liveBones, loop, false);
        }

        return blend(matched, req, liveBones, defaultFrames, loop, false);
    }

    public static Hint hint(String request, List<CineStyleLibrary.StyleSample> samples, List<String> liveBones, int defaultFrames)
    {
        Request req = resolve(request);
        List<Motion> motions = load(samples);
        List<Motion> matched = motions.isEmpty() ? motions : match(motions, req);

        if (matched.isEmpty())
        {
            matched = motions;
        }

        Motion current = parseMotion("current script", request == null ? "" : request);

        if (current != null && !current.phases.isEmpty() && !current.bones.isEmpty())
        {
            matched = new ArrayList<>(matched);
            matched.add(0, current);
        }

        Set<String> bones = new LinkedHashSet<>();
        Set<String> easings = new LinkedHashSet<>();
        double amplitude = 0D;
        int durationSum = 0;
        int durationCount = 0;

        for (Motion m : matched)
        {
            bones.addAll(m.bones);
            easings.addAll(m.easings);

            if (m.amplitude > amplitude) amplitude = m.amplitude;

            if (m.durationTicks >= 8)
            {
                durationSum += m.durationTicks;
                durationCount++;
            }
        }

        int duration = durationCount > 0
            ? (int) Math.round((double) durationSum / durationCount)
            : (defaultFrames >= 16 && defaultFrames <= 240 ? defaultFrames : 40);

        return new Hint(
            req.verb,
            amplitude > 1D ? amplitude : 0D,
            duration,
            List.copyOf(bones),
            List.copyOf(easings),
            req.mods.duration > 1D || req.mods.soft,
            matched.size()
        );
    }

    private static List<Motion> load(List<CineStyleLibrary.StyleSample> samples)
    {
        List<Motion> motions = new ArrayList<>();

        if (samples == null)
        {
            return motions;
        }

        for (CineStyleLibrary.StyleSample sample : samples)
        {
            if (sample == null) continue;

            Motion motion = parseMotion(sample.name(), sample.content());

            if (motion != null && !motion.phases.isEmpty() && !motion.bones.isEmpty())
            {
                motions.add(motion);
            }
        }

        return motions;
    }

    private static Motion parseMotion(String name, String content)
    {
        if (content == null || content.isBlank())
        {
            return null;
        }

        Motion motion = new Motion(name == null ? "reference" : name);
        String base = motion.name.toLowerCase(Locale.ROOT);

        for (String token : base.replaceAll("\\.[a-z0-9]+$", "").split("[^a-z0-9]+"))
        {
            if (token.length() >= 2) motion.tags.add(token);
        }

        String[] lines = content.split("\\R", -1);
        Map<Integer, List<Call>> byTick = new LinkedHashMap<>();
        Map<Integer, String> easingByTick = new LinkedHashMap<>();
        Set<Integer> nonAnimTicks = new LinkedHashSet<>();
        int currentTick = 0;
        boolean sawTick = false;
        boolean sawAnimCall = false;
        boolean inBlock = false;
        boolean blockHasAnim = false;
        boolean blockHasNonAnim = false;
        String blockEasing = null;

        for (String line : lines)
        {
            String trimmed = line.trim();
            String lower = trimmed.toLowerCase(Locale.ROOT);

            if (lower.startsWith("#units=") && lower.contains("rad"))
            {
                motion.radians = true;
            }

            Matcher tagMatcher = TAG_COMMENT.matcher(trimmed);

            if (tagMatcher.matches())
            {
                for (String token : normalize(tagMatcher.group(2)).split(" "))
                {
                    if (token.length() >= 2) motion.tags.add(token);
                }
            }

            Matcher tickMatcher = TICK_LINE.matcher(line);

            if (tickMatcher.matches())
            {
                if (inBlock)
                {
                    finalizeTickBlock(byTick, easingByTick, nonAnimTicks, motion.easings, currentTick, blockEasing, blockHasAnim, blockHasNonAnim);
                }

                Double parsedTick = tryParseDouble(tickMatcher.group(2));
                currentTick = parsedTick != null ? (int) Math.round(parsedTick) : 0;
                sawTick = true;
                inBlock = true;
                blockHasAnim = false;
                blockHasNonAnim = false;
                blockEasing = (tickMatcher.group(3) != null && !tickMatcher.group(3).isBlank())
                    ? tickMatcher.group(3).toLowerCase(Locale.ROOT)
                    : null;

                continue;
            }

            if (NON_ANIM_CALL.matcher(trimmed).find())
            {
                blockHasNonAnim = true;
                continue;
            }

            Matcher callMatcher = ANIM_CALL.matcher(line);

            if (callMatcher.matches())
            {
                Double x = tryParseDouble(callMatcher.group(4));
                Double y = tryParseDouble(callMatcher.group(5));
                Double z = tryParseDouble(callMatcher.group(6));

                if (x == null || y == null || z == null) continue;

                String fn = callMatcher.group(2).toLowerCase(Locale.ROOT);
                String bone = callMatcher.group(3);

                motion.bones.add(bone);
                byTick.computeIfAbsent(currentTick, (k) -> new ArrayList<>()).add(new Call(fn, bone, new double[] { x, y, z }));
                blockHasAnim = true;
                sawAnimCall = true;

                double mag = fn.equals("animatescale")
                    ? Math.max(Math.abs(x - 1D), Math.max(Math.abs(y - 1D), Math.abs(z - 1D)))
                    : Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));

                if (!fn.equals("animatescale") && mag > motion.amplitude) motion.amplitude = mag;
            }
        }

        if (inBlock)
        {
            finalizeTickBlock(byTick, easingByTick, nonAnimTicks, motion.easings, currentTick, blockEasing, blockHasAnim, blockHasNonAnim);
        }

        if (!sawAnimCall)
        {
            return null;
        }

        int minTick = sawTick ? Integer.MAX_VALUE : 0;
        int maxTick = sawTick ? Integer.MIN_VALUE : 0;

        for (int t : byTick.keySet())
        {
            if (t < minTick) minTick = t;
            if (t > maxTick) maxTick = t;
        }

        if (!sawTick || minTick == Integer.MAX_VALUE)
        {
            minTick = 0;
            maxTick = 0;
        }

        int span = Math.max(1, maxTick - minTick);
        motion.durationTicks = sawTick ? Math.max(8, span) : 40;

        for (Map.Entry<Integer, List<Call>> entry : byTick.entrySet())
        {
            int tick = entry.getKey();
            double u = sawTick ? (double) (tick - minTick) / (double) span : 0D;
            motion.phases.add(new Phase(clamp01(u), entry.getValue(), easingByTick.get(tick)));
        }

        motion.phases.sort((a, b) -> Double.compare(a.u, b.u));

        return motion;
    }

    private static void finalizeTickBlock(
        Map<Integer, List<Call>> byTick,
        Map<Integer, String> easingByTick,
        Set<Integer> nonAnimTicks,
        List<String> motionEasings,
        int tick,
        String easing,
        boolean hasAnim,
        boolean hasNonAnim
    )
    {
        if (hasNonAnim && !hasAnim)
        {
            nonAnimTicks.add(tick);
            return;
        }

        byTick.computeIfAbsent(tick, (k) -> new ArrayList<>());

        if (easing != null)
        {
            easingByTick.put(tick, easing);
            motionEasings.add(easing);
        }
    }

    private static Request resolve(String request)
    {
        Request out = new Request();
        String naturalText = extractNaturalText(request);
        String norm = normalize(naturalText);

        if (norm.isEmpty())
        {
            return out;
        }

        if (mentions(norm, "sert") || mentions(norm, "guclu") || mentions(norm, "abartili")
            || mentions(norm, "buyuk") || mentions(norm, "strong") || mentions(norm, "hard")
            || mentions(norm, "intense") || mentions(norm, "powerful"))
        {
            out.mods.energy *= 1.35D;
            out.mods.strong = true;
        }

        if (mentions(norm, "yumusak") || mentions(norm, "hafif") || mentions(norm, "soft") || mentions(norm, "gentle"))
        {
            out.mods.energy *= 0.72D;
            out.mods.soft = true;
        }

        if (mentions(norm, "yavas") || mentions(norm, "slow"))
        {
            out.mods.duration *= 1.5D;
        }

        if (mentions(norm, "hizli") || mentions(norm, "cabuk") || mentions(norm, "fast") || mentions(norm, "quick"))
        {
            out.mods.duration *= 0.7D;
            out.mods.energy *= 1.1D;
        }

        if (mentions(norm, "kisa") || mentions(norm, "short") || mentions(norm, "brief"))
        {
            out.mods.duration *= 0.62D;
        }

        if (mentions(norm, "uzun") || mentions(norm, "long"))
        {
            out.mods.duration *= 1.45D;
        }

        if (mentions(norm, "cilgin") || mentions(norm, "deli") || mentions(norm, "wild")
            || mentions(norm, "random") || mentions(norm, "rastgele"))
        {
            out.mods.wild = true;
            out.mods.energy *= 1.15D;
        }

        outer:
        for (Map.Entry<String, List<String>> entry : VERBS.entrySet())
        {
            for (String synonym : entry.getValue())
            {
                String key = normalize(synonym);

                if (!key.isEmpty() && mentions(norm, key))
                {
                    out.verb = entry.getKey();

                    for (String other : entry.getValue())
                    {
                        String normalized = normalize(other);
                        if (normalized.length() >= 3) out.keys.add(normalized);
                    }

                    break outer;
                }
            }
        }

        return out;
    }

    private static List<Motion> match(List<Motion> motions, Request req)
    {
        if (req.verb == null)
        {
            return new ArrayList<>();
        }

        List<Motion> matched = new ArrayList<>();

        for (Motion motion : motions)
        {
            int score = 0;

            for (String tag : motion.tags)
            {
                for (String key : req.keys)
                {
                    if (tag.equals(key))
                    {
                        score += 5;
                    }
                    else if (tag.contains(key) || (key.contains(tag) && tag.length() >= 3))
                    {
                        score += 3;
                    }
                }
            }

            String name = normalize(motion.name);

            for (String key : req.keys)
            {
                if (mentions(name, key)) score += 2;
            }

            if (score > 0)
            {
                matched.add(motion);
            }
        }

        return matched;
    }

    private static String extractNonAnimBlocks(String request)
    {
        StringBuilder sb = new StringBuilder();
        String tickLine = null;

        for (String line : request.split("\\R", -1))
        {
            String trimmed = line.trim();

            if (TICK_LINE.matcher(line).matches())
            {
                tickLine = trimmed;
                continue;
            }

            if (NON_ANIM_CALL.matcher(trimmed).find())
            {
                if (tickLine != null) sb.append(tickLine).append('\n');
                sb.append(trimmed).append('\n');
                tickLine = null;
            }
        }

        return sb.toString().trim();
    }

    private static String extractNaturalText(String request)
    {
        if (request == null || request.isBlank())
        {
            return "";
        }

        StringBuilder sb = new StringBuilder();

        for (String line : request.split("\\R", -1))
        {
            String trimmed = line.trim();

            if (trimmed.isEmpty()) continue;

            Matcher tagMatcher = TAG_COMMENT.matcher(trimmed);

            if (tagMatcher.matches())
            {
                sb.append(' ').append(tagMatcher.group(2));
                continue;
            }

            if (trimmed.startsWith("//") || trimmed.startsWith("#")) continue;
            if (TICK_LINE.matcher(line).matches()) continue;
            if (ANIM_CALL.matcher(line).matches()) continue;
            if (NON_ANIM_CALL.matcher(trimmed).find()) continue;

            sb.append(' ').append(trimmed);
        }

        return sb.toString().trim();
    }

    private static Result synthesizeFromBase(
        Motion base,
        List<Motion> styleMotions,
        Request req,
        List<String> liveBones,
        boolean loop,
        boolean fromCurrentScript
    )
    {
        List<String> bones = chooseBones(base.bones, liveBones);

        double styleEnergy = 1D;
        double styleTempo = 1D;
        int styleCount = 0;

        if (styleMotions != null && !styleMotions.isEmpty())
        {
            double ampSum = 0D;
            double durSum = 0D;

            for (Motion m : styleMotions)
            {
                if (m == base) continue;
                ampSum += Math.max(5D, m.amplitude);
                durSum += Math.max(8, m.durationTicks);
                styleCount++;
            }

            if (styleCount > 0)
            {
                double avgAmp = ampSum / styleCount;
                double baseAmp = Math.max(5D, base.amplitude);
                double ampRatio = Math.sqrt(avgAmp / baseAmp);
                styleEnergy = Math.max(0.90D, Math.min(1.14D, ampRatio));

                double avgDur = durSum / styleCount;
                double durRatio = Math.pow(avgDur / Math.max(8D, base.durationTicks), 0.25D);
                styleTempo = Math.max(0.92D, Math.min(1.08D, durRatio));
            }
        }

        double jitterTempo = 1D + (RNG.nextDouble() * 2D - 1D) * (req.mods.soft ? 0.04D : 0.07D);
        int duration = (int) Math.round(base.durationTicks * styleTempo * req.mods.duration * jitterTempo);
        duration = Math.max(8, Math.min(600, duration));

        double clipEnergy = req.mods.energy * styleEnergy * (1D + (RNG.nextDouble() * 2D - 1D) * (req.mods.soft ? 0.04D : 0.08D));
        clipEnergy = Math.max(0.75D, Math.min(1.30D, clipEnergy));

        Map<String, double[]> axisMin = new LinkedHashMap<>();
        Map<String, double[]> axisMax = new LinkedHashMap<>();

        for (Phase phase : base.phases)
        {
            for (Call call : phase.calls)
            {
                String key = call.bone.toLowerCase(Locale.ROOT) + "|" + call.fn;
                double[] deg = toDegrees(base, call.fn, call.values);
                double[] mn = axisMin.computeIfAbsent(key, (k) -> new double[] { Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY });
                double[] mx = axisMax.computeIfAbsent(key, (k) -> new double[] { Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY });

                for (int a = 0; a < 3; a++)
                {
                    if (deg[a] < mn[a]) mn[a] = deg[a];
                    if (deg[a] > mx[a]) mx[a] = deg[a];
                }
            }
        }

        Map<String, double[]> staticScale = new LinkedHashMap<>();

        for (String key : axisMin.keySet())
        {
            double[] scales = new double[3];
            for (int a = 0; a < 3; a++)
            {
                scales[a] = 1D + (RNG.nextDouble() * 2D - 1D) * (req.mods.soft ? 0.03D : 0.06D);
            }
            staticScale.put(key, scales);
        }

        String[] fallbackEasings = pickEasingPool(List.of(base), req.mods);

        StringBuilder sb = new StringBuilder();
        sb.append("#units=deg\n");
        sb.append("#mode=absolute\n");

        int lastTick = -1;
        int phaseCount = base.phases.size();

        Map<String, double[]> firstOut = new LinkedHashMap<>();
        int firstKeyedPhase = -1;

        for (int p = 0; p < phaseCount; p++)
        {
            Phase phase = base.phases.get(p);
            int tick = (int) Math.round(phase.u * duration);

            if (p > 0 && p < phaseCount - 1 && duration >= 16)
            {
                tick += RNG.nextInt(3) - 1;
            }

            if (p == 0) tick = 0;
            if (lastTick >= 0 && tick <= lastTick) tick = lastTick + 1;
            lastTick = tick;

            String easing = phase.easing != null && !phase.easing.isBlank()
                ? phase.easing
                : fallbackEasings[RNG.nextInt(fallbackEasings.length)];

            if (req.mods.soft && !easing.contains("sine") && !easing.contains("quad") && !easing.contains("cubic"))
            {
                easing = SMOOTH_EASINGS[RNG.nextInt(SMOOTH_EASINGS.length)];
            }

            sb.append("\n@tick ").append(tick).append(" ").append(easing).append("\n");

            if (phase.calls.isEmpty())
            {
                continue;
            }

            for (String bone : bones)
            {
                for (Call call : phase.calls)
                {
                    if (!call.bone.equalsIgnoreCase(bone)) continue;

                    String key = call.bone.toLowerCase(Locale.ROOT) + "|" + call.fn;
                    double[] deg = toDegrees(base, call.fn, call.values);
                    double[] mn = axisMin.get(key);
                    double[] mx = axisMax.get(key);
                    double[] held = staticScale.get(key);
                    double[] out = new double[3];
                    double localJitter = req.mods.soft ? 0.03D : (req.mods.wild ? 0.10D : 0.05D);

                    for (int a = 0; a < 3; a++)
                    {
                        double v = deg[a];
                        double rest = call.fn.equals("animatescale") ? 1D : 0D;
                        double eps = call.fn.equals("animatescale") ? 0.01D : 0.05D;
                        double span = (mn != null && mx != null) ? (mx[a] - mn[a]) : 0D;

                        if (Math.abs(v - rest) < eps)
                        {
                            out[a] = rest;
                            continue;
                        }

                        if (call.fn.equals("animatescale"))
                        {
                            double delta = (v - 1D) * clipEnergy * (1D + (RNG.nextDouble() * 2D - 1D) * localJitter);
                            out[a] = Math.max(0.25D, Math.min(4D, 1D + delta));
                        }
                        else if (call.fn.equals("animatepos"))
                        {
                            double factor = span < 0.25D && held != null ? held[a] : clipEnergy * (1D + (RNG.nextDouble() * 2D - 1D) * localJitter);
                            out[a] = Math.max(-30D, Math.min(30D, v * factor));
                        }
                        else
                        {
                            if (span < 1.5D && held != null)
                            {
                                out[a] = Math.max(-360D, Math.min(360D, v * held[a]));
                            }
                            else
                            {
                                double mid = (mn[a] + mx[a]) * 0.5D;
                                double rel = v - mid;
                                double variedMid = mid * (held != null ? held[a] : 1D);
                                double variedRel = rel * clipEnergy * (1D + (RNG.nextDouble() * 2D - 1D) * localJitter);
                                out[a] = Math.max(-360D, Math.min(360D, variedMid + variedRel));
                            }
                        }
                    }

                    if (firstKeyedPhase < 0) firstKeyedPhase = p;

                    if (p == firstKeyedPhase)
                    {
                        firstOut.put(bone + "|" + call.fn, out.clone());
                    }
                    else if (loop && phaseCount >= 3 && p == phaseCount - 1 && firstOut.containsKey(bone + "|" + call.fn))
                    {
                        out = firstOut.get(bone + "|" + call.fn).clone();
                    }

                    String name = call.fn.equals("animatepos") ? "animatePos" : call.fn.equals("animatescale") ? "animateScale" : call.fn;

                    sb.append("  ").append(name).append("(\"").append(bone).append("\", ")
                        .append(formatNum(out[0])).append(", ")
                        .append(formatNum(out[1])).append(", ")
                        .append(formatNum(out[2])).append(")\n");
                }
            }
        }

        if (loop && phaseCount <= 2 && !firstOut.isEmpty())
        {
            sb.append("\n@tick ").append(lastTick + Math.max(4, lastTick)).append(" sine_inout\n");

            for (Map.Entry<String, double[]> entry : firstOut.entrySet())
            {
                String[] parts = entry.getKey().split("\\|", 2);
                String name = parts[1].equals("animatepos") ? "animatePos" : parts[1].equals("animatescale") ? "animateScale" : parts[1];
                double[] v = entry.getValue();

                sb.append("  ").append(name).append("(\"").append(parts[0]).append("\", ")
                    .append(formatNum(v[0])).append(", ")
                    .append(formatNum(v[1])).append(", ")
                    .append(formatNum(v[2])).append(")\n");
            }
        }

        String summary = fromCurrentScript
            ? "Random Light (hareket korunarak varyasyon): " + duration + "t, " + bones.size() + " kemik" + (styleCount > 0 ? " (+" + styleCount + " stil)" : "")
            : "Random Light ('" + base.name + "' tabanli): " + duration + "t, " + bones.size() + " kemik";

        return new Result(sb.toString().trim(), summary);
    }

    private static Result blend(List<Motion> motions, Request req, List<String> liveBones, int defaultFrames, boolean loop, boolean fallbackBlend)
    {
        Set<String> boneSet = new LinkedHashSet<>();
        Set<String> fnSet = new LinkedHashSet<>();
        Set<Double> usSet = new LinkedHashSet<>();

        double durationSum = 0D;
        int durationN = 0;

        for (Motion motion : motions)
        {
            boneSet.addAll(motion.bones);
            usSet.add(0D);
            usSet.add(1D);

            for (Phase phase : motion.phases)
            {
                usSet.add(round2(phase.u));

                for (Call call : phase.calls)
                {
                    fnSet.add(call.fn);
                }
            }

            if (motion.durationTicks >= 8)
            {
                durationSum += motion.durationTicks;
                durationN++;
            }
        }

        List<String> bones = chooseBones(boneSet, liveBones);

        List<Double> us = new ArrayList<>(usSet);
        us.sort(Double::compare);

        double base = defaultFrames >= 16 && defaultFrames <= 240
            ? defaultFrames
            : (durationN > 0 ? durationSum / durationN : 40D);
        int duration = (int) Math.round(base * req.mods.duration);
        duration = Math.max(8, Math.min(600, duration));

        String[] easingPool = pickEasingPool(motions, req.mods);

        StringBuilder sb = new StringBuilder();
        sb.append("#units=deg\n");
        sb.append("#mode=absolute\n");

        int lastTick = -1;

        for (double u : us)
        {
            int tick = (int) Math.round(u * duration);

            if (lastTick >= 0 && tick <= lastTick) tick = lastTick + 1;

            lastTick = tick;

            sb.append("\n@tick ").append(tick).append(" ").append(easingPool[RNG.nextInt(easingPool.length)]).append("\n");

            for (String bone : bones)
            {
                for (String fn : fnSet)
                {
                    double[] value = blendValue(motions, bone, fn, u);

                    if (value == null) continue;

                    value = vary(fn, value, req.mods, loop, u);

                    String name = fn.equals("animatepos") ? "animatePos" : fn.equals("animatescale") ? "animateScale" : fn;

                    sb.append("  ").append(name).append("(\"").append(bone).append("\", ")
                        .append(formatNum(value[0])).append(", ")
                        .append(formatNum(value[1])).append(", ")
                        .append(formatNum(value[2])).append(")\n");
                }
            }
        }

        String summary = fallbackBlend
            ? "Random Light (genel tarz harmani): " + motions.size() + " referans, " + duration + "t, " + bones.size() + " kemik"
            : "Random Light ('" + (req.verb == null ? "serbest" : req.verb) + "'): " + motions.size() + " referans harmanlandi, " + duration + "t, " + bones.size() + " kemik";

        return new Result(sb.toString().trim(), summary);
    }

    private static double[] blendValue(List<Motion> motions, String bone, String fn, double u)
    {
        double[] sum = new double[3];
        double weightSum = 0D;

        for (Motion motion : motions)
        {
            double[] value = sampleMotion(motion, bone, fn, u);

            if (value == null) continue;

            double weight = 1D + Math.min(3, motion.tags.size()) * 0.05D;

            for (int a = 0; a < 3; a++) sum[a] += value[a] * weight;

            weightSum += weight;
        }

        if (weightSum <= 0D)
        {
            return null;
        }

        for (int a = 0; a < 3; a++) sum[a] /= weightSum;

        return sum;
    }

    private static double[] sampleMotion(Motion motion, String bone, String fn, double u)
    {
        Phase before = null;
        Phase after = null;

        for (Phase phase : motion.phases)
        {
            Call call = findCall(phase.calls, bone, fn);

            if (call == null) continue;

            if (phase.u <= u + 1e-6D) before = phase;
            if (phase.u >= u - 1e-6D && after == null) after = phase;
        }

        if (before == null && after != null && after.u > 1e-6D)
        {
            Call first = findCall(after.calls, bone, fn);
            double rest = fn.equals("animatescale") ? 1D : 0D;
            double[] bv = toDegrees(motion, fn, first.values);
            double t = Math.max(0D, Math.min(1D, u / after.u));
            double[] out = new double[3];

            for (int i = 0; i < 3; i++) out[i] = rest + (bv[i] - rest) * t;

            return out;
        }

        if (before == null) before = after;
        if (after == null) after = before;
        if (before == null) return null;

        Call a = findCall(before.calls, bone, fn);
        Call b = findCall(after.calls, bone, fn);

        if (a == null) return null;
        if (b == null || Math.abs(after.u - before.u) < 1e-6D) return toDegrees(motion, fn, a.values);

        double t = (u - before.u) / (after.u - before.u);
        t = Math.max(0D, Math.min(1D, t));

        double[] av = toDegrees(motion, fn, a.values);
        double[] bv = toDegrees(motion, fn, b.values);
        double[] out = new double[3];

        for (int i = 0; i < 3; i++) out[i] = av[i] + (bv[i] - av[i]) * t;

        return out;
    }

    private static Call findCall(List<Call> calls, String bone, String fn)
    {
        for (Call call : calls)
        {
            if (call.fn.equals(fn) && call.bone.equalsIgnoreCase(bone)) return call;
        }

        return null;
    }

    private static double[] toDegrees(Motion motion, String fn, double[] values)
    {
        if (!motion.radians || fn.equals("animatepos") || fn.equals("animatescale"))
        {
            return new double[] { values[0], values[1], values[2] };
        }

        return new double[] {
            Math.toDegrees(values[0]),
            Math.toDegrees(values[1]),
            Math.toDegrees(values[2])
        };
    }

    private static double[] vary(String fn, double[] value, Mods mods, boolean loop, double u)
    {
        double[] out = value.clone();
        double jitter = mods.soft ? 0.06D : (mods.wild ? 0.18D : 0.10D);

        if (fn.equals("animatescale"))
        {
            for (int i = 0; i < 3; i++)
            {
                out[i] = 1D + (out[i] - 1D) * mods.energy * (1D + (RNG.nextDouble() * 2D - 1D) * jitter);
                out[i] = Math.max(0.25D, Math.min(4D, out[i]));
            }

            return out;
        }

        if (fn.equals("animatepos"))
        {
            for (int i = 0; i < 3; i++)
            {
                out[i] = out[i] * mods.energy * (1D + (RNG.nextDouble() * 2D - 1D) * jitter);
                out[i] = Math.max(-30D, Math.min(30D, out[i]));
            }

            return out;
        }

        for (int i = 0; i < 3; i++)
        {
            if (Math.abs(out[i]) < 0.05D)
            {
                out[i] = 0D;
                continue;
            }

            out[i] = out[i] * mods.energy * (1D + (RNG.nextDouble() * 2D - 1D) * jitter);
            out[i] = Math.max(-360D, Math.min(360D, out[i]));
        }

        return out;
    }

    private static String[] pickEasingPool(List<Motion> motions, Mods mods)
    {
        if (mods.soft)
        {
            return SMOOTH_EASINGS;
        }

        List<String> found = new ArrayList<>();

        for (Motion motion : motions)
        {
            for (String easing : motion.easings)
            {
                if (!found.contains(easing)) found.add(easing);
            }
        }

        if (!found.isEmpty())
        {
            String[] pool = found.toArray(new String[0]);

            if (mods.strong)
            {
                List<String> merged = new ArrayList<>(List.of(pool));
                for (String easing : SNAPPY_EASINGS) if (!merged.contains(easing)) merged.add(easing);
                pool = merged.toArray(new String[0]);
            }

            return pool;
        }

        return mods.strong ? SNAPPY_EASINGS : BOUNCY_EASINGS;
    }

    private static List<String> chooseBones(Set<String> sampleBones, List<String> liveBones)
    {
        List<String> out = new ArrayList<>();

        if (liveBones != null && !liveBones.isEmpty())
        {
            for (String bone : sampleBones)
            {
                for (String live : liveBones)
                {
                    if (live != null && live.equalsIgnoreCase(bone))
                    {
                        out.add(live);
                        break;
                    }
                }
            }

            if (out.size() >= 2)
            {
                return out;
            }
        }

        out.clear();
        out.addAll(sampleBones);

        if (out.isEmpty() && liveBones != null)
        {
            for (String live : liveBones)
            {
                if (live != null && !live.isBlank()) out.add(live);
            }
        }

        if (out.isEmpty()) out.addAll(FALLBACK_BONES);

        return out;
    }

    private static Result fallback(List<String> liveBones, int defaultFrames, Mods mods, boolean loop)
    {
        List<String> bones = new ArrayList<>();

        if (liveBones != null)
        {
            for (String bone : liveBones)
            {
                if (bone != null && !bone.isBlank()) bones.add(bone);
            }
        }

        if (bones.isEmpty()) bones.addAll(FALLBACK_BONES);

        int duration = defaultFrames >= 16 && defaultFrames <= 240 ? defaultFrames : 40;
        duration = (int) Math.round(duration * mods.duration);
        duration = Math.max(8, Math.min(600, duration));

        double[] ups = { 0D, 0.25D, 0.5D, 0.75D, 1D };
        String[] easings = mods.soft ? SMOOTH_EASINGS : BOUNCY_EASINGS;

        StringBuilder sb = new StringBuilder();
        sb.append("#units=deg\n");
        sb.append("#mode=absolute\n");

        for (int i = 0; i < ups.length; i++)
        {
            double u = ups[i];
            sb.append("\n@tick ").append((int) Math.round(u * duration)).append(" ")
                .append(easings[RNG.nextInt(easings.length)]).append("\n");

            for (String bone : bones)
            {
                String lower = bone.toLowerCase(Locale.ROOT);
                double amp = 24D * energyFactor(lower) * mods.energy;
                double wave = Math.sin(u * Math.PI * 2D);

                sb.append("  animate(\"").append(bone).append("\", ")
                    .append(formatNum(amp * 0.45D * wave)).append(", ")
                    .append(formatNum(amp * wave)).append(", ")
                    .append(formatNum(amp * 0.5D * Math.sin(u * Math.PI * 4D))).append(")\n");
            }
        }

        String summary = "Random Light (referans yok, prosedurel): " + duration + "t, " + bones.size() + " kemik";

        return new Result(sb.toString().trim(), summary);
    }

    private static double energyFactor(String boneLower)
    {
        if (boneLower.contains("arm") || boneLower.contains("hand") || boneLower.contains("wing")) return 1.10D;
        if (boneLower.contains("leg") || boneLower.contains("foot")) return 0.80D;
        if (boneLower.contains("head")) return 0.55D;
        if (boneLower.contains("body") || boneLower.contains("torso") || boneLower.contains("anchor")) return 0.45D;

        return 0.75D;
    }

    private static String normalize(String text)
    {
        if (text == null) return "";

        String lower = text.toLowerCase(Locale.ROOT)
            .replace('ı', 'i').replace('İ', 'i')
            .replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o')
            .replace('ç', 'c').replace('â', 'a')
            .replace('î', 'i').replace('û', 'u');

        return lower.replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean mentions(String normalized, String word)
    {
        if (word == null || word.isEmpty()) return false;

        int idx = normalized.indexOf(word);

        while (idx >= 0)
        {
            int end = idx + word.length();
            boolean leftOk = idx == 0 || normalized.charAt(idx - 1) == ' ';
            boolean rightOk = end >= normalized.length() || normalized.charAt(end) == ' ';

            if (word.length() >= 4 || (leftOk && rightOk)) return true;

            idx = normalized.indexOf(word, idx + 1);
        }

        return false;
    }

    private static double clamp01(double value)
    {
        return Math.max(0D, Math.min(1D, value));
    }

    private static double round2(double value)
    {
        return Math.round(value * 100D) / 100D;
    }

    private static Double tryParseDouble(String raw)
    {
        if (raw == null) return null;

        try
        {
            double value = Double.parseDouble(raw.trim());
            return Double.isFinite(value) ? value : null;
        }
        catch (NumberFormatException ignored)
        {
            return null;
        }
    }

    private static String formatNum(double value)
    {
        if (Math.abs(value) < 0.05D) return "0";

        if (Math.abs(value - Math.round(value)) < 0.05D) return Integer.toString((int) Math.round(value));

        return String.format(Locale.ROOT, "%.2f", value);
    }
}
