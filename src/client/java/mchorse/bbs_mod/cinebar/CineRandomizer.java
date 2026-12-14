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

public final class CineRandomizer
{
    private static final SecureRandom RNG = new SecureRandom();

    private static final Pattern TICK_LINE = Pattern.compile(
        "^(\\s*@tick\\s+)(-?\\d+)(?:\\s+([A-Za-z0-9_\\-]+))?(.*)$",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ANIM_CALL = Pattern.compile(
        "^(\\s*)(animate|animatePos|animateScale)\\s*\\(\\s*\"([^\"]+)\"\\s*,\\s*([^,]+)\\s*,\\s*([^,]+)\\s*,\\s*([^)]+)\\)(\\s*)$",
        Pattern.CASE_INSENSITIVE
    );

    private static final String[] SMOOTH_EASINGS = { "sine_inout", "quad_inout", "cubic_inout", "sine_out", "quad_out", "hermite" };
    private static final String[] SNAPPY_EASINGS = { "cubic_out", "quart_out", "exp_out", "back_out", "cubic_in", "quint_out" };
    private static final String[] BOUNCY_EASINGS = { "back_out", "back_inout", "elastic_out", "bounce_out", "sine_inout" };
    private static final String[] LINEAR_EASINGS = { "linear", "sine_inout", "quad_inout" };

    private static final String[] FALLBACK_BONES = { "anchor", "body", "head", "right_arm", "left_arm", "right_leg", "left_leg" };

    private enum EasingFamily
    {
        SMOOTH, SNAPPY, BOUNCY, LINEAR
    }

    private enum SymmetryMode
    {
        MIRROR("mirror"),
        ANTI_PHASE("anti-phase"),
        ASYMMETRIC("asymmetric");

        final String label;

        SymmetryMode(String label)
        {
            this.label = label;
        }
    }

    public record Result(String script, String summary) {}

    public enum Mode
    {
        LIGHT, HARD
    }

    private static final class HarmonicAxis
    {
        final int count;
        final double[] freq;
        final double[] phase;
        final double[] weight;
        final double bias;

        HarmonicAxis(double maxFreq)
        {
            this.count = 2 + RNG.nextInt(2);
            this.freq = new double[this.count];
            this.phase = new double[this.count];
            this.weight = new double[this.count];

            double sumW = 0D;

            for (int i = 0; i < this.count; i++)
            {
                this.freq[i] = 0.45D + RNG.nextDouble() * Math.max(0.6D, maxFreq - 0.45D);
                this.phase[i] = RNG.nextDouble() * Math.PI * 2D;
                this.weight[i] = 0.35D + RNG.nextDouble();
                sumW += this.weight[i];
            }

            for (int i = 0; i < this.count; i++)
            {
                this.weight[i] /= sumW;
            }

            this.bias = (RNG.nextDouble() - 0.5D) * 0.35D;
        }

        double sample(double u, double phaseShift)
        {
            double value = this.bias;

            for (int i = 0; i < this.count; i++)
            {
                value += this.weight[i] * Math.sin(Math.PI * 2D * this.freq[i] * u + this.phase[i] + phaseShift);
            }

            return Math.max(-1.15D, Math.min(1.15D, value));
        }
    }

    private static final class BoneCurve
    {
        final HarmonicAxis x;
        final HarmonicAxis y;
        final HarmonicAxis z;
        final double[] amp;

        BoneCurve(double[] amp, double maxFreq)
        {
            this.x = new HarmonicAxis(maxFreq);
            this.y = new HarmonicAxis(maxFreq);
            this.z = new HarmonicAxis(maxFreq);
            this.amp = amp;
        }

        double[] sample(double u, boolean loopClose, double phaseShift, double signX, double signY, double signZ)
        {
            double envelope = 1D;

            if (loopClose)
            {
                double edge = Math.sin(Math.PI * u);
                envelope = 0.25D + 0.75D * Math.pow(Math.max(0D, edge), 0.55D);
            }

            double vx = this.x.sample(u, phaseShift) * this.amp[0] * envelope * signX;
            double vy = this.y.sample(u, phaseShift) * this.amp[1] * envelope * signY;
            double vz = this.z.sample(u, phaseShift) * this.amp[2] * envelope * signZ;

            return new double[] { vx, vy, vz };
        }
    }

    private static final class ParsedCall
    {
        final int lineIndex;
        final int blockIndex;
        final String indent;
        final String fn;
        final String bone;
        final double[] values;
        final String suffix;

        ParsedCall(int lineIndex, int blockIndex, String indent, String fn, String bone, double[] values, String suffix)
        {
            this.lineIndex = lineIndex;
            this.blockIndex = blockIndex;
            this.indent = indent;
            this.fn = fn;
            this.bone = bone;
            this.values = values;
            this.suffix = suffix;
        }
    }

    private static final class ParsedTick
    {
        final int lineIndex;
        final String prefix;
        final int tick;
        final String easing;
        final String tail;

        ParsedTick(int lineIndex, String prefix, int tick, String easing, String tail)
        {
            this.lineIndex = lineIndex;
            this.prefix = prefix;
            this.tick = tick;
            this.easing = easing;
            this.tail = tail;
        }
    }

    private CineRandomizer()
    {}

    public static Result randomize(String script, List<String> modelBones, int fallbackLengthTicks)
    {
        String trimmed = script == null ? "" : script.trim();

        if (!trimmed.isEmpty())
        {
            Result mutated = mutateExistingScript(script, modelBones);

            if (mutated != null)
            {
                return mutated;
            }
        }

        return generateProceduralFromScratch(modelBones, fallbackLengthTicks);
    }

    public static Result randomize(
        String script,
        List<String> liveBones,
        int defaultFrames,
        boolean loop,
        List<CineStyleLibrary.StyleSample> styleSamples,
        Mode mode
    )
    {
        if (mode == Mode.LIGHT)
        {
            CineMotionLearner.Result learned = CineMotionLearner.generate(script, liveBones, defaultFrames, loop, styleSamples);

            return new Result(learned.script(), learned.summary());
        }

        if (mode == Mode.HARD)
        {
            return generateHard(script, liveBones, defaultFrames, loop, styleSamples);
        }

        return randomize(script, liveBones, defaultFrames);
    }

    private static Result generateHard(
        String script,
        List<String> modelBones,
        int fallbackLengthTicks,
        boolean loop,
        List<CineStyleLibrary.StyleSample> styleSamples
    )
    {
        CineMotionLearner.Hint hint = CineMotionLearner.hint(script, styleSamples, modelBones, fallbackLengthTicks);
        List<String> pool = new ArrayList<>();

        if (modelBones != null)
        {
            for (String bone : modelBones)
            {
                if (bone != null && !bone.isBlank() && !pool.contains(bone)) pool.add(bone);
            }
        }

        if (pool.isEmpty() && hint != null)
        {
            for (String bone : hint.bones())
            {
                if (bone != null && !bone.isBlank() && !pool.contains(bone)) pool.add(bone);
            }
        }

        if (pool.isEmpty())
        {
            for (String bone : FALLBACK_BONES) pool.add(bone);
        }

        List<String> chosen = selectRandomBones(pool);

        int baseDuration = hint != null && hint.durationTicks() >= 16 && hint.durationTicks() <= 240
            ? hint.durationTicks()
            : (fallbackLengthTicks >= 16 && fallbackLengthTicks <= 240 ? fallbackLengthTicks : 30 + RNG.nextInt(55));
        int duration = Math.max(16, (int) Math.round(baseDuration * (0.80D + RNG.nextDouble() * 0.45D)));
        int beats = 4 + RNG.nextInt(5);

        List<String> easingPool = new ArrayList<>();

        if (hint != null)
        {
            for (String easing : hint.easings())
            {
                if (easing != null && !easing.isBlank() && !easingPool.contains(easing)) easingPool.add(easing);
            }
        }

        if (easingPool.isEmpty())
        {
            EasingFamily[] families = EasingFamily.values();

            for (String easing : familyPool(families[RNG.nextInt(families.length)]))
            {
                if (!easingPool.contains(easing)) easingPool.add(easing);
            }
        }

        double baseEnergy = hint != null && hint.energy() > 1D
            ? Math.max(10D, Math.min(120D, hint.energy() * (0.85D + RNG.nextDouble() * 0.45D)))
            : 18D + RNG.nextDouble() * 72D;
        double maxFreq = 0.9D + RNG.nextDouble() * 1.4D;
        boolean loopClose = loop || RNG.nextDouble() < 0.6D;
        SymmetryMode symmetry = randomSymmetry();

        int[] tickTimes = new int[beats];
        tickTimes[0] = 0;
        tickTimes[beats - 1] = duration;

        for (int i = 1; i < beats - 1; i++)
        {
            double ideal = (double) duration * i / (beats - 1);
            double jitter = ((double) duration / beats) * 0.30D * (RNG.nextDouble() * 2D - 1D);
            int candidate = (int) Math.round(ideal + jitter);
            int minAllowed = tickTimes[i - 1] + 2;
            int maxAllowed = duration - (beats - 1 - i) * 2;
            tickTimes[i] = Math.max(minAllowed, Math.min(maxAllowed, candidate));
        }

        Map<String, BoneCurve> curves = new LinkedHashMap<>();

        for (String bone : chosen)
        {
            String lower = bone.toLowerCase(Locale.ROOT);
            String canonical = symmetry == SymmetryMode.ASYMMETRIC ? lower : canonicalBoneKey(lower);

            if (!curves.containsKey(canonical))
            {
                double scale = boneEnergyFactor(lower);
                curves.put(canonical, new BoneCurve(
                    new double[] {
                        baseEnergy * scale * (0.45D + RNG.nextDouble() * 0.85D),
                        baseEnergy * scale * (0.20D + RNG.nextDouble() * 0.65D),
                        baseEnergy * scale * (0.20D + RNG.nextDouble() * 0.65D)
                    },
                    maxFreq
                ));
            }
        }

        boolean includeAnchorPos = containsIgnoreCase(pool, "anchor") && RNG.nextDouble() < 0.55D;
        BoneCurve anchorPosCurve = includeAnchorPos
            ? new BoneCurve(new double[] { RNG.nextDouble() * 2.5D, 1.0D + RNG.nextDouble() * 4.5D, RNG.nextDouble() * 2.5D }, maxFreq)
            : null;

        StringBuilder sb = new StringBuilder();
        sb.append("#units=deg\n");
        sb.append("#mode=absolute\n");

        for (int i = 0; i < beats; i++)
        {
            double u = (double) tickTimes[i] / (double) Math.max(1, duration);
            sb.append("\n@tick ").append(tickTimes[i]).append(" ")
                .append(easingPool.get(RNG.nextInt(easingPool.size()))).append("\n");

            if (anchorPosCurve != null)
            {
                double[] p = anchorPosCurve.sample(u, loopClose, 0D, 1D, 1D, 1D);
                sb.append("  animatePos(\"anchor\", ")
                    .append(formatNum(p[0], false)).append(", ")
                    .append(formatNum(p[1], false)).append(", ")
                    .append(formatNum(p[2], false)).append(")\n");
            }

            for (String bone : chosen)
            {
                String lower = bone.toLowerCase(Locale.ROOT);
                String canonical = symmetry == SymmetryMode.ASYMMETRIC ? lower : canonicalBoneKey(lower);
                BoneCurve curve = curves.get(canonical);
                boolean isLeft = isLeftBone(lower);
                double phaseShift = (symmetry == SymmetryMode.ANTI_PHASE && isLeft) ? Math.PI : 0D;
                double signY = (symmetry != SymmetryMode.ASYMMETRIC && isLeft) ? -1D : 1D;
                double signZ = (symmetry != SymmetryMode.ASYMMETRIC && isLeft) ? -1D : 1D;

                double[] v = curve.sample(u, loopClose, phaseShift, 1D, signY, signZ);
                sb.append("  animate(\"").append(bone).append("\", ")
                    .append(formatNum(v[0], false)).append(", ")
                    .append(formatNum(v[1], false)).append(", ")
                    .append(formatNum(v[2], false)).append(")\n");
            }
        }

        String summary = "Random Hard (sifirdan): "
            + beats + " tick (" + duration + "t), "
            + chosen.size() + " kemik, " + symmetry.label
            + (hint != null && hint.samples() > 0 ? " | " + hint.samples() + " referanstan sadece tarz" : " | referans yok");

        return new Result(sb.toString().trim(), summary);
    }

    private static String[] familyPool(EasingFamily family)
    {
        return switch (family)
        {
            case SNAPPY -> SNAPPY_EASINGS;
            case BOUNCY -> BOUNCY_EASINGS;
            case LINEAR -> LINEAR_EASINGS;
            case SMOOTH -> SMOOTH_EASINGS;
        };
    }

    private static Result mutateExistingScript(String script, List<String> modelBones)
    {
        String[] lines = script.split("\\R", -1);
        List<ParsedTick> ticks = new ArrayList<>();
        List<ParsedCall> calls = new ArrayList<>();
        boolean radians = false;

        int currentBlock = -1;

        for (int i = 0; i < lines.length; i++)
        {
            String line = lines[i];
            String lower = line.trim().toLowerCase(Locale.ROOT);

            if (lower.startsWith("#units=") && lower.contains("rad"))
            {
                radians = true;
            }

            Matcher tickMatcher = TICK_LINE.matcher(line);

            if (tickMatcher.matches())
            {
                int tickVal = Integer.parseInt(tickMatcher.group(2));
                String easing = tickMatcher.group(3);
                String tail = tickMatcher.group(4) == null ? "" : tickMatcher.group(4);
                currentBlock = ticks.size();
                ticks.add(new ParsedTick(i, tickMatcher.group(1), tickVal, easing, tail));
                continue;
            }

            Matcher callMatcher = ANIM_CALL.matcher(line);

            if (callMatcher.matches())
            {
                Double vx = tryParseDouble(callMatcher.group(4));
                Double vy = tryParseDouble(callMatcher.group(5));
                Double vz = tryParseDouble(callMatcher.group(6));

                if (vx != null && vy != null && vz != null)
                {
                    calls.add(new ParsedCall(
                        i,
                        currentBlock,
                        callMatcher.group(1),
                        callMatcher.group(2),
                        callMatcher.group(3),
                        new double[] { vx, vy, vz },
                        callMatcher.group(7)
                    ));
                }
            }
        }

        if (calls.isEmpty())
        {
            return null;
        }

        EasingFamily family = detectEasingFamily(ticks);
        SymmetryMode symmetry = randomSymmetry();

        Map<String, double[]> maxAbsByKey = new LinkedHashMap<>();
        Map<String, double[]> firstByKey = new LinkedHashMap<>();
        Map<String, double[]> lastByKey = new LinkedHashMap<>();
        Set<String> usedBones = new LinkedHashSet<>();

        double globalRotEnergy = 0D;
        double globalPosEnergy = 0D;

        for (ParsedCall c : calls)
        {
            String key = c.fn.toLowerCase(Locale.ROOT) + "|" + c.bone.toLowerCase(Locale.ROOT);
            usedBones.add(c.bone);

            double[] max = maxAbsByKey.computeIfAbsent(key, (k) -> new double[3]);

            for (int a = 0; a < 3; a++)
            {
                double val = c.fn.equalsIgnoreCase("animateScale") ? Math.abs(c.values[a] - 1D) : Math.abs(c.values[a]);
                if (val > max[a]) max[a] = val;
            }

            firstByKey.putIfAbsent(key, c.values);
            lastByKey.put(key, c.values);

            double mag = Math.max(Math.abs(c.values[0]), Math.max(Math.abs(c.values[1]), Math.abs(c.values[2])));

            if (c.fn.equalsIgnoreCase("animate"))
            {
                globalRotEnergy = Math.max(globalRotEnergy, mag);
            }
            else if (c.fn.equalsIgnoreCase("animatePos"))
            {
                globalPosEnergy = Math.max(globalPosEnergy, mag);
            }
        }

        if (globalRotEnergy < (radians ? 0.08D : 5D))
        {
            globalRotEnergy = radians ? 0.55D : 32D;
        }

        boolean loopClose = detectLoopClose(firstByKey, lastByKey, radians);

        int[] newTicks = new int[ticks.size()];
        String[] newEasings = new String[ticks.size()];

        for (int i = 0; i < ticks.size(); i++)
        {
            ParsedTick pt = ticks.get(i);
            int t = pt.tick;

            if (i > 0 && i < ticks.size() - 1)
            {
                int prev = ticks.get(i - 1).tick;
                int next = ticks.get(i + 1).tick;
                int span = Math.max(1, Math.min(t - prev, next - t));
                int maxShift = Math.max(1, (int) Math.round(span * 0.22D));
                int shifted = t + RNG.nextInt(maxShift * 2 + 1) - maxShift;
                int minAllowed = newTicks[i - 1] + 1;
                int maxAllowed = Math.max(minAllowed, next - 1);
                t = Math.max(minAllowed, Math.min(maxAllowed, shifted));
            }
            else if (i > 0)
            {
                t = Math.max(newTicks[i - 1] + 1, t);
            }

            newTicks[i] = t;
            newEasings[i] = pt.easing != null ? pickEasing(family) : null;
        }

        double energyScale = 0.78D + RNG.nextDouble() * 0.52D;
        double maxFreq = Math.min(2.4D, 0.85D + Math.max(1, ticks.size()) * 0.16D);
        Map<String, BoneCurve> curves = new LinkedHashMap<>();

        for (Map.Entry<String, double[]> entry : maxAbsByKey.entrySet())
        {
            String key = entry.getKey();
            int sep = key.indexOf('|');
            String fn = key.substring(0, sep);
            String bone = key.substring(sep + 1);
            String canonical = symmetry == SymmetryMode.ASYMMETRIC ? key : fn + "|" + canonicalBoneKey(bone);

            if (!curves.containsKey(canonical))
            {
                double[] observed = entry.getValue();
                double[] amp = computeStyleAmplitude(fn, bone, observed, globalRotEnergy, globalPosEnergy, radians, energyScale);
                curves.put(canonical, new BoneCurve(amp, maxFreq));
            }
        }

        String[] out = lines.clone();

        for (int i = 0; i < ticks.size(); i++)
        {
            ParsedTick pt = ticks.get(i);
            String easingPart = newEasings[i] == null ? "" : " " + newEasings[i];
            out[pt.lineIndex] = pt.prefix + newTicks[i] + easingPart + pt.tail;
        }

        int totalTicks = ticks.size() >= 2
            ? Math.max(1, newTicks[newTicks.length - 1] - newTicks[0])
            : Math.max(1, calls.size());

        for (int i = 0; i < calls.size(); i++)
        {
            ParsedCall c = calls.get(i);
            String fnLower = c.fn.toLowerCase(Locale.ROOT);
            String boneLower = c.bone.toLowerCase(Locale.ROOT);
            String canonical = symmetry == SymmetryMode.ASYMMETRIC
                ? fnLower + "|" + boneLower
                : fnLower + "|" + canonicalBoneKey(boneLower);

            BoneCurve curve = curves.get(canonical);
            double u;

            if (c.blockIndex >= 0 && ticks.size() >= 2)
            {
                u = (double) (newTicks[c.blockIndex] - newTicks[0]) / (double) totalTicks;
            }
            else
            {
                u = calls.size() <= 1 ? 0.5D : (double) i / (double) (calls.size() - 1);
            }

            boolean isLeftSide = isLeftBone(boneLower);
            double phaseShift = (symmetry == SymmetryMode.ANTI_PHASE && isLeftSide) ? Math.PI : 0D;
            double signX = 1D;
            double signY = (symmetry != SymmetryMode.ASYMMETRIC && isLeftSide) ? -1D : 1D;
            double signZ = (symmetry != SymmetryMode.ASYMMETRIC && isLeftSide) ? -1D : 1D;

            double[] sampled = curve.sample(u, loopClose, phaseShift, signX, signY, signZ);

            if (fnLower.equals("animatescale"))
            {
                sampled[0] = Math.max(0.25D, 1D + sampled[0]);
                sampled[1] = Math.max(0.25D, 1D + sampled[1]);
                sampled[2] = Math.max(0.25D, 1D + sampled[2]);
            }

            out[c.lineIndex] = c.indent + c.fn + "(\"" + c.bone + "\", "
                + formatNum(sampled[0], radians || fnLower.equals("animatescale")) + ", "
                + formatNum(sampled[1], radians || fnLower.equals("animatescale")) + ", "
                + formatNum(sampled[2], radians || fnLower.equals("animatescale")) + ")" + c.suffix;
        }

        String injectedBone = null;

        if (!ticks.isEmpty() && modelBones != null && !modelBones.isEmpty() && RNG.nextDouble() < 0.30D)
        {
            List<String> candidates = new ArrayList<>();

            for (String b : modelBones)
            {
                if (b != null && !b.isBlank() && !containsIgnoreCase(usedBones, b))
                {
                    candidates.add(b);
                }
            }

            if (!candidates.isEmpty())
            {
                injectedBone = candidates.get(RNG.nextInt(candidates.size()));
                double subtleAmp = globalRotEnergy * (0.28D + RNG.nextDouble() * 0.25D);
                BoneCurve extraCurve = new BoneCurve(
                    new double[] { subtleAmp * 0.85D, subtleAmp * 0.55D, subtleAmp * 0.45D },
                    maxFreq
                );

                List<String> expanded = new ArrayList<>(out.length + ticks.size());
                Map<Integer, Integer> tickLineToIdx = new LinkedHashMap<>();

                for (int i = 0; i < ticks.size(); i++)
                {
                    tickLineToIdx.put(ticks.get(i).lineIndex, i);
                }

                for (int lineIdx = 0; lineIdx < out.length; lineIdx++)
                {
                    expanded.add(out[lineIdx]);

                    Integer tIdx = tickLineToIdx.get(lineIdx);

                    if (tIdx != null)
                    {
                        double u = ticks.size() <= 1 ? 0.5D : (double) (newTicks[tIdx] - newTicks[0]) / (double) totalTicks;
                        double[] v = extraCurve.sample(u, loopClose, 0D, 1D, 1D, 1D);
                        expanded.add("  animate(\"" + injectedBone + "\", "
                            + formatNum(v[0], radians) + ", "
                            + formatNum(v[1], radians) + ", "
                            + formatNum(v[2], radians) + ")");
                    }
                }

                out = expanded.toArray(new String[0]);
            }
        }

        String joined = String.join("\n", out);
        String summary = "Random (tarz korundu): "
            + Math.max(1, ticks.size()) + " tick, "
            + (usedBones.size() + (injectedBone != null ? 1 : 0)) + " kemik, "
            + symmetry.label + " | " + family.name().toLowerCase(Locale.ROOT)
            + (injectedBone != null ? " (+" + injectedBone + ")" : "");

        return new Result(joined, summary);
    }

    private static Result generateProceduralFromScratch(List<String> modelBones, int fallbackLengthTicks)
    {
        List<String> pool = new ArrayList<>();

        if (modelBones != null)
        {
            for (String b : modelBones)
            {
                if (b != null && !b.isBlank() && !pool.contains(b))
                {
                    pool.add(b);
                }
            }
        }

        if (pool.isEmpty())
        {
            for (String b : FALLBACK_BONES) pool.add(b);
        }

        List<String> chosen = selectRandomBones(pool);
        int baseDuration = fallbackLengthTicks >= 16 && fallbackLengthTicks <= 240
            ? fallbackLengthTicks
            : (30 + RNG.nextInt(55));
        int duration = Math.max(20, (int) Math.round(baseDuration * (0.75D + RNG.nextDouble() * 0.55D)));
        int beats = 4 + RNG.nextInt(5);

        EasingFamily[] families = EasingFamily.values();
        EasingFamily family = families[RNG.nextInt(families.length)];
        SymmetryMode symmetry = randomSymmetry();
        boolean loopClose = RNG.nextDouble() < 0.65D;
        double baseEnergy = 18D + RNG.nextDouble() * 72D;
        double maxFreq = 0.9D + RNG.nextDouble() * 1.4D;

        int[] tickTimes = new int[beats];
        tickTimes[0] = 0;
        tickTimes[beats - 1] = duration;

        for (int i = 1; i < beats - 1; i++)
        {
            double ideal = (double) duration * i / (beats - 1);
            double jitter = ((double) duration / beats) * 0.30D * (RNG.nextDouble() * 2D - 1D);
            int candidate = (int) Math.round(ideal + jitter);
            int minAllowed = tickTimes[i - 1] + 2;
            int maxAllowed = duration - (beats - 1 - i) * 2;
            tickTimes[i] = Math.max(minAllowed, Math.min(maxAllowed, candidate));
        }

        Map<String, BoneCurve> curves = new LinkedHashMap<>();

        for (String bone : chosen)
        {
            String lower = bone.toLowerCase(Locale.ROOT);
            String canonical = symmetry == SymmetryMode.ASYMMETRIC ? lower : canonicalBoneKey(lower);

            if (!curves.containsKey(canonical))
            {
                double scale = boneEnergyFactor(lower);
                double ax = baseEnergy * scale * (0.45D + RNG.nextDouble() * 0.85D);
                double ay = baseEnergy * scale * (0.20D + RNG.nextDouble() * 0.65D);
                double az = baseEnergy * scale * (0.20D + RNG.nextDouble() * 0.65D);
                curves.put(canonical, new BoneCurve(new double[] { ax, ay, az }, maxFreq));
            }
        }

        boolean includeAnchorPos = containsIgnoreCase(pool, "anchor") && RNG.nextDouble() < 0.65D;
        BoneCurve anchorPosCurve = includeAnchorPos
            ? new BoneCurve(new double[] { RNG.nextDouble() * 2.5D, 1.0D + RNG.nextDouble() * 4.5D, RNG.nextDouble() * 2.5D }, maxFreq)
            : null;

        StringBuilder sb = new StringBuilder();
        sb.append("#units=deg\n");
        sb.append("#mode=absolute\n");

        for (int i = 0; i < beats; i++)
        {
            double u = (double) tickTimes[i] / (double) Math.max(1, duration);
            sb.append("\n@tick ").append(tickTimes[i]).append(" ").append(pickEasing(family)).append("\n");

            if (anchorPosCurve != null)
            {
                double[] p = anchorPosCurve.sample(u, loopClose, 0D, 1D, 1D, 1D);
                sb.append("  animatePos(\"anchor\", ")
                    .append(formatNum(p[0], false)).append(", ")
                    .append(formatNum(p[1], false)).append(", ")
                    .append(formatNum(p[2], false)).append(")\n");
            }

            for (String bone : chosen)
            {
                String lower = bone.toLowerCase(Locale.ROOT);
                String canonical = symmetry == SymmetryMode.ASYMMETRIC ? lower : canonicalBoneKey(lower);
                BoneCurve curve = curves.get(canonical);
                boolean isLeft = isLeftBone(lower);
                double phaseShift = (symmetry == SymmetryMode.ANTI_PHASE && isLeft) ? Math.PI : 0D;
                double signY = (symmetry != SymmetryMode.ASYMMETRIC && isLeft) ? -1D : 1D;
                double signZ = (symmetry != SymmetryMode.ASYMMETRIC && isLeft) ? -1D : 1D;

                double[] v = curve.sample(u, loopClose, phaseShift, 1D, signY, signZ);
                sb.append("  animate(\"").append(bone).append("\", ")
                    .append(formatNum(v[0], false)).append(", ")
                    .append(formatNum(v[1], false)).append(", ")
                    .append(formatNum(v[2], false)).append(")\n");
            }
        }

        String summary = "Random (sifirdan prosedurel): "
            + beats + " tick (" + duration + "t), "
            + chosen.size() + " kemik, "
            + symmetry.label + " | " + family.name().toLowerCase(Locale.ROOT);

        return new Result(sb.toString().trim(), summary);
    }

    private static double[] computeStyleAmplitude(
        String fnLower,
        String boneLower,
        double[] observed,
        double globalRotEnergy,
        double globalPosEnergy,
        boolean radians,
        double energyScale
    )
    {
        double[] out = new double[3];

        if (fnLower.equals("animatescale"))
        {
            for (int a = 0; a < 3; a++)
            {
                double base = Math.max(0.05D, observed[a]);
                out[a] = Math.min(0.6D, base * (0.7D + RNG.nextDouble() * 0.7D));
            }
            return out;
        }

        if (fnLower.equals("animatepos"))
        {
            double fallback = Math.max(1.5D, globalPosEnergy * 0.5D);
            for (int a = 0; a < 3; a++)
            {
                double base = observed[a] > 0.05D ? observed[a] : fallback * 0.35D;
                out[a] = base * energyScale * (0.65D + RNG.nextDouble() * 0.7D);
            }
            return out;
        }

        double boneMax = Math.max(observed[0], Math.max(observed[1], observed[2]));
        double targetEnergy = boneMax > (radians ? 0.04D : 2.5D)
            ? boneMax * energyScale
            : globalRotEnergy * boneEnergyFactor(boneLower) * energyScale * 0.6D;

        double[] randWeights = { 0.35D + RNG.nextDouble(), 0.25D + RNG.nextDouble(), 0.25D + RNG.nextDouble() };
        double maxRand = Math.max(randWeights[0], Math.max(randWeights[1], randWeights[2]));

        for (int a = 0; a < 3; a++)
        {
            double obsRatio = boneMax > 1e-4D ? (observed[a] / boneMax) : 0.45D;
            double randRatio = randWeights[a] / maxRand;
            double blended = obsRatio * 0.55D + randRatio * 0.45D;
            out[a] = targetEnergy * blended;
        }

        return out;
    }

    private static List<String> selectRandomBones(List<String> pool)
    {
        List<String> shuffled = new ArrayList<>(pool);

        for (int i = shuffled.size() - 1; i > 0; i--)
        {
            int j = RNG.nextInt(i + 1);
            String tmp = shuffled.get(i);
            shuffled.set(i, shuffled.get(j));
            shuffled.set(j, tmp);
        }

        int minCount = Math.min(4, shuffled.size());
        int maxCount = Math.min(8, shuffled.size());
        int count = minCount == maxCount ? minCount : (minCount + RNG.nextInt(maxCount - minCount + 1));

        List<String> picked = new ArrayList<>(shuffled.subList(0, count));

        List<String> extra = new ArrayList<>();

        for (String b : picked)
        {
            String counterpart = findCounterpart(b, pool);

            if (counterpart != null && !picked.contains(counterpart) && !extra.contains(counterpart) && RNG.nextDouble() < 0.75D)
            {
                extra.add(counterpart);
            }
        }

        picked.addAll(extra);
        return picked;
    }

    private static String findCounterpart(String bone, List<String> pool)
    {
        String lower = bone.toLowerCase(Locale.ROOT);
        String target = null;

        if (lower.contains("left")) target = lower.replace("left", "right");
        else if (lower.contains("right")) target = lower.replace("right", "left");

        if (target == null) return null;

        for (String candidate : pool)
        {
            if (candidate.equalsIgnoreCase(target)) return candidate;
        }

        return null;
    }

    private static boolean detectLoopClose(Map<String, double[]> first, Map<String, double[]> last, boolean radians)
    {
        if (first.isEmpty()) return false;

        double threshold = radians ? 0.12D : 7D;
        int checked = 0;
        int close = 0;

        for (String key : first.keySet())
        {
            double[] a = first.get(key);
            double[] b = last.get(key);
            if (a == null || b == null || a == b) continue;

            checked++;
            double diff = Math.max(Math.abs(a[0] - b[0]), Math.max(Math.abs(a[1] - b[1]), Math.abs(a[2] - b[2])));
            if (diff <= threshold) close++;
        }

        return checked > 0 && (double) close / checked >= 0.6D;
    }

    private static EasingFamily detectEasingFamily(List<ParsedTick> ticks)
    {
        int smooth = 0;
        int snappy = 0;
        int bouncy = 0;
        int linear = 0;

        for (ParsedTick pt : ticks)
        {
            if (pt.easing == null) continue;
            String e = pt.easing.toLowerCase(Locale.ROOT);

            if (e.contains("elastic") || e.contains("bounce")) bouncy++;
            else if (e.contains("back") || e.contains("exp") || e.contains("quart") || e.contains("quint") || e.endsWith("_out")) snappy++;
            else if (e.contains("linear")) linear++;
            else smooth++;
        }

        if (bouncy >= snappy && bouncy >= smooth && bouncy >= linear && bouncy > 0) return EasingFamily.BOUNCY;
        if (snappy >= smooth && snappy >= linear && snappy > 0) return EasingFamily.SNAPPY;
        if (linear > smooth && linear > 0) return EasingFamily.LINEAR;
        return EasingFamily.SMOOTH;
    }

    private static String pickEasing(EasingFamily family)
    {
        EasingFamily chosen = family;

        if (RNG.nextDouble() < 0.20D)
        {
            EasingFamily[] all = EasingFamily.values();
            chosen = all[RNG.nextInt(all.length)];
        }

        return switch (chosen)
        {
            case SNAPPY -> SNAPPY_EASINGS[RNG.nextInt(SNAPPY_EASINGS.length)];
            case BOUNCY -> BOUNCY_EASINGS[RNG.nextInt(BOUNCY_EASINGS.length)];
            case LINEAR -> LINEAR_EASINGS[RNG.nextInt(LINEAR_EASINGS.length)];
            case SMOOTH -> SMOOTH_EASINGS[RNG.nextInt(SMOOTH_EASINGS.length)];
        };
    }

    private static SymmetryMode randomSymmetry()
    {
        double r = RNG.nextDouble();
        if (r < 0.35D) return SymmetryMode.ANTI_PHASE;
        if (r < 0.65D) return SymmetryMode.MIRROR;
        return SymmetryMode.ASYMMETRIC;
    }

    private static boolean isLeftBone(String boneLower)
    {
        return boneLower.contains("left") || boneLower.startsWith("l_") || boneLower.endsWith("_l");
    }

    private static String canonicalBoneKey(String boneLower)
    {
        return boneLower
            .replace("left", "side")
            .replace("right", "side");
    }

    private static double boneEnergyFactor(String boneLower)
    {
        if (boneLower.contains("arm") || boneLower.contains("hand") || boneLower.contains("wing")) return 1.10D;
        if (boneLower.contains("leg") || boneLower.contains("foot")) return 0.78D;
        if (boneLower.contains("head")) return 0.55D;
        if (boneLower.contains("body") || boneLower.contains("torso") || boneLower.contains("anchor")) return 0.42D;
        return 0.75D;
    }

    private static boolean containsIgnoreCase(Iterable<String> list, String target)
    {
        for (String item : list)
        {
            if (item != null && item.equalsIgnoreCase(target)) return true;
        }
        return false;
    }

    private static Double tryParseDouble(String raw)
    {
        if (raw == null) return null;

        try
        {
            double v = Double.parseDouble(raw.trim());
            return Double.isFinite(v) ? v : null;
        }
        catch (NumberFormatException ignored)
        {
            return null;
        }
    }

    private static String formatNum(double value, boolean highPrecision)
    {
        if (Math.abs(value) < (highPrecision ? 0.005D : 0.05D))
        {
            return "0";
        }

        if (highPrecision)
        {
            String s = String.format(Locale.ROOT, "%.3f", value);
            return stripTrailingZeros(s);
        }

        double rounded = Math.round(value * 10D) / 10D;

        if (Math.abs(rounded - Math.rint(rounded)) < 1e-6D)
        {
            return Integer.toString((int) Math.rint(rounded));
        }

        return String.format(Locale.ROOT, "%.1f", rounded);
    }

    private static String stripTrailingZeros(String s)
    {
        if (!s.contains(".")) return s;
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '0') end--;
        if (end > 0 && s.charAt(end - 1) == '.') end--;
        return end == 0 ? "0" : s.substring(0, end);
    }
}
