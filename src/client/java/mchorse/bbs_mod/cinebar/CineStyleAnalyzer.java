package mchorse.bbs_mod.cinebar;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CineStyleAnalyzer
{
    private static final Pattern CALL = Pattern.compile("(?i)\\b([a-z][a-z0-9_]*)\\s*\\(([^()]*)\\)");
    private static final Pattern TICK = Pattern.compile("(?i)^\\s*@tick\\s+([-+]?\\d+(?:\\.\\d+)?)\\s*(\\S+)?");
    private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][-+]?\\d+)?");
    private static final int MAX_EXAMPLE_CHARS = 1400;

    private CineStyleAnalyzer()
    {}

    public static StyleProfile analyze(List<CineStyleLibrary.StyleSample> samples)
    {
        Accumulator result = new Accumulator();
        if (samples != null)
        {
            for (CineStyleLibrary.StyleSample sample : samples)
            {
                if (sample == null || sample.content() == null) continue;
                result.sampleCount++;
                if ("json".equalsIgnoreCase(sample.extension())) analyzeJson(sample.content(), result);
                else analyzeDsl(sample.content(), result);
            }
        }

        return result.build();
    }

    public static String buildAIPrompt(List<CineStyleLibrary.StyleSample> samples, String extraEnvironmentSummary)
    {
        StyleProfile profile = analyze(samples);
        StringBuilder prompt = new StringBuilder(5000);
        prompt.append("""
            Produce a BBS CineBar animation in the user's observed style. Treat the style profile below as preferences, not as permission to invent unsupported commands or alter project files.

            STYLE PROFILE
            """);
        prompt.append("Reference samples analyzed: ").append(profile.sampleCount()).append('\n');
        prompt.append("Frequently used bones: ").append(formatCounts(profile.boneUseCounts())).append('\n');
        prompt.append("Observed rotation ranges: ").append(formatRanges(profile.rotationRanges())).append('\n');
        prompt.append("Preferred easing: ").append(formatCounts(profile.easingCounts())).append('\n');
        prompt.append("Camera patterns: ").append(formatCounts(profile.cameraShotCounts())).append('\n');
        prompt.append("Keyframe camera usage: ").append(formatCounts(profile.keyframeCameraCounts())).append('\n');
        prompt.append("Orbit camera usage: ").append(formatCounts(profile.orbitCameraCounts())).append('\n');
        prompt.append("Camera angle range: ").append(profile.cameraAngleRange().format()).append('\n');
        prompt.append("Average camera clip duration: ").append(profile.averageCameraDuration() < 0 ? "not observed" : String.format(Locale.ROOT, "%.1f ticks", profile.averageCameraDuration())).append('\n');
        prompt.append("Average keyframe spacing: ").append(profile.averageKeyframeInterval() < 0 ? "not enough tick samples" : String.format(Locale.ROOT, "%.1f ticks", profile.averageKeyframeInterval())).append('\n');
        prompt.append("Item patterns: ").append(formatCounts(profile.itemUsageCounts())).append('\n');
        prompt.append("Particle patterns: ").append(formatCounts(profile.particleUsageCounts())).append("\n\n");
        if (profile.invalidJsonCount() > 0)
        {
            prompt.append("Note: ").append(profile.invalidJsonCount()).append(" JSON reference(s) could not be parsed and were excluded from structural analysis.\n\n");
        }

        if (extraEnvironmentSummary != null && !extraEnvironmentSummary.isBlank())
        {
            prompt.append("ENVIRONMENT CONTEXT\n").append(extraEnvironmentSummary.trim()).append("\n\n");
        }

        prompt.append("""
            OUTPUT RULES
            - Keep the source's cinematic pacing: use sparse, meaningful keyframes, easing changes, expressive head/torso/arm poses, and item/particle beats when they fit the request.
            - Output a complete, copyable script. Start with #units=deg and #mode=absolute unless the user specifically asks for relative layering. Include @tick blocks and explicit bone names.
            - Preserve positions and the floor: for Alex's BBS cubic rig, pose translations are model pixels; do not lower low_body as a substitute for moving the character's world position.
            - For layered facial/body accents, use pose_overlay only when the active CineBar build explicitly supports that track syntax. Use walkForward/goToBlock only when their exact supported syntax is available; otherwise do not fabricate signatures.
            - Pose: with #mode=absolute unmentioned bones keep their previous value. Sit = anchor pos y -10 + legs 90; lie on back = anchor rotate x -90 + anchor pos y -10; never move the character through the world with anchor translation (use walkForward/walkTo).
            - Camera: positions are RELATIVE to the actor (x = right, y = up, z = in front, in blocks). Prefer camLook(ticks, x, y, z [, x2, y2, z2] [, "head"|"chest"|"feet"] [, "easing"]) which always aims at the actor, and camShot(...) presets. Never use world coordinates. Keep distances 1.5..10 and heights 0.3..6. In camOrbitMove the pitch values are elevations: positive = camera above looking down. Each new camera command ends the previous one.
            - Supported established commands include animate(bone, rx, ry, rz), animatePos(bone, px, py, pz), animateScale(bone, sx, sy, sz), item(id, slot), hideItem(slot), particle(effect, bone, x, y, z, key=value...), particleBurst(...), particleStop(bone|id|all), particleDef(...), particleJson(...), prop(property, value, target), walkForward/walkTo/goToBlock(...), breakBlock/placeBlock/fill/breakBlocks(...), sound(id), time(...), weather(...), atmosphere(...), command(...), camLook(...), camShot(...), camPath(...), camera(...), camDolly(...), camOrbit(...), camMove(...), camOrbitMove(...), and camFov(...). Do not use animateRot.
            - Use the reference snippets below as style evidence; adapt their timing and motifs rather than copying unrelated story beats verbatim.

            REFERENCE SNIPPETS
            """);

        if (samples != null)
        {
            int shown = 0;
            for (CineStyleLibrary.StyleSample sample : samples)
            {
                if (sample == null || sample.content() == null || shown >= 4) continue;
                prompt.append("\n--- ").append(sample.name()).append(" ---\n");
                String snippet = sample.content().strip();
                if (snippet.length() > MAX_EXAMPLE_CHARS) snippet = snippet.substring(0, MAX_EXAMPLE_CHARS) + "\n... [sample excerpt truncated]";
                prompt.append(snippet).append('\n');
                shown++;
            }
            if (shown == 0) prompt.append("(No reference samples were loaded.)\n");
        }

        return prompt.toString();
    }

    private static void analyzeDsl(String content, Accumulator result)
    {
        boolean degrees = false;
        List<Double> ticks = new ArrayList<>();
        for (String line : content.split("\\R"))
        {
            String text = line.trim();
            if (text.startsWith("#"))
            {
                String directive = text.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
                if (directive.equals("#units=deg") || directive.equals("#units=degrees")) degrees = true;
                else if (directive.equals("#units=rad") || directive.equals("#units=radians")) degrees = false;
            }
            Matcher tick = TICK.matcher(text);
            if (tick.find())
            {
                double value = parseNumber(tick.group(1));
                if (Double.isFinite(value)) ticks.add(value);
                if (tick.group(2) != null) result.easing(tick.group(2));
            }

            Matcher calls = CALL.matcher(text);
            while (calls.find())
            {
                String command = calls.group(1).toLowerCase(Locale.ROOT);
                List<String> args = splitArgs(calls.group(2));
                if (command.equals("animate") && args.size() >= 2)
                {
                    String bone = unquote(args.get(0));
                    result.bone(bone);
                    List<Double> values = numericArgs(args, 1);
                    result.rotation(bone, values, degrees ? 1D : 180D / Math.PI);
                }
                else if (command.equals("animatepos") && !args.isEmpty())
                {
                    result.bone(unquote(args.get(0)));
                }
                if (command.equals("camshot") && !args.isEmpty())
                {
                    String shot = unquote(args.get(0));
                    result.camera("camshot:" + shot);
                    result.cameraMethod("orbit", "camshot:" + shot);
                    if (args.size() > 1 && isNumber(args.get(1))) result.cameraDuration(parseNumber(args.get(1)));
                    if (args.size() > 3 && isNumber(args.get(3))) result.cameraYaw(parseNumber(args.get(3)));
                }
                else if (command.startsWith("cam") || command.equals("camera"))
                {
                    result.camera(command);
                    String cameraMethod = isOrbitCommand(command) ? "orbit"
                        : isKeyframeCommand(command, args) ? "keyframe" : "other";
                    result.cameraMethod(cameraMethod, command);
                    int durationIndex = command.equals("camera") ? 1 : 0;
                    if (args.size() > durationIndex && isNumber(args.get(durationIndex))) result.cameraDuration(parseNumber(args.get(durationIndex)));
                    if ((command.equals("camorbit") || command.equals("camdolly")) && args.size() > 3)
                    {
                        if (isNumber(args.get(2))) result.cameraYaw(parseNumber(args.get(2)));
                        if (isNumber(args.get(3))) result.cameraPitch(parseNumber(args.get(3)));
                    }
                }
                if ((command.equals("item") || command.equals("give") || command.equals("equip")) && !args.isEmpty())
                {
                    result.item(unquote(args.get(0)));
                }
                else if (command.equals("particle") && !args.isEmpty())
                {
                    result.particle(unquote(args.get(0)));
                }
            }
        }

        ticks.stream().distinct().sorted().reduce((previous, current) ->
        {
            result.spacing(current - previous);
            return current;
        });
    }

    private static void analyzeJson(String content, Accumulator result)
    {
        try
        {
            JsonElement root = JsonParser.parseString(content);
            visitJson(root, result, "", false);
        }
        catch (RuntimeException ignored)
        {
            result.invalidJsonCount++;
        }
    }

    private static void visitJson(JsonElement element, Accumulator result, String key, boolean inCamera)
    {
        if (element == null || element.isJsonNull()) return;
        if (element.isJsonObject())
        {
            JsonObject object = element.getAsJsonObject();
            if (object.has("interp")) result.easing(object.get("interp").getAsString());
            if (object.has("interpolation")) result.easing(object.get("interpolation").getAsString());
            if (object.has("easing")) result.easing(object.get("easing").getAsString());

            for (Map.Entry<String, JsonElement> entry : object.entrySet())
            {
                String childKey = entry.getKey();
                JsonElement child = entry.getValue();
                boolean cameraContext = inCamera || childKey.toLowerCase(Locale.ROOT).contains("camera");
                if (isBoneName(childKey) && child.isJsonObject())
                {
                    result.bone(childKey);
                    JsonObject bone = child.getAsJsonObject();
                    JsonElement rotation = first(bone, "r", "rotate", "rotation", "rotate2");
                    if (rotation != null && rotation.isJsonArray())
                    {
                        result.rotation(childKey, numberArray(rotation), 180D / Math.PI);
                    }
                }
                if (isTickKey(childKey) && child.isJsonPrimitive() && child.getAsJsonPrimitive().isNumber())
                {
                    double tick = child.getAsDouble();
                    result.jsonTick(tick);
                }
                if (cameraContext && child.isJsonPrimitive() && child.getAsJsonPrimitive().isNumber())
                {
                    if (childKey.equalsIgnoreCase("duration")) result.cameraDuration(child.getAsDouble());
                    else if (childKey.equalsIgnoreCase("yaw")) result.cameraYaw(child.getAsDouble());
                    else if (childKey.equalsIgnoreCase("pitch")) result.cameraPitch(child.getAsDouble());
                }
                if (childKey.toLowerCase(Locale.ROOT).contains("camera") || childKey.equalsIgnoreCase("camShot"))
                {
                    result.camera(childKey);
                }
                if (cameraContext && child.isJsonPrimitive() && child.getAsJsonPrimitive().isString()
                    && (childKey.equalsIgnoreCase("type") || childKey.equalsIgnoreCase("clip") || childKey.equalsIgnoreCase("name")))
                {
                    result.cameraMethodForClip(child.getAsString());
                }
                if (childKey.equalsIgnoreCase("effect") && child.isJsonPrimitive())
                {
                    result.particle(child.getAsString());
                }
                if (childKey.equalsIgnoreCase("item") || childKey.equalsIgnoreCase("item_id"))
                {
                    if (child.isJsonPrimitive()) result.item(child.getAsString());
                }
                visitJson(child, result, childKey, cameraContext);
            }
        }
        else if (element.isJsonArray())
        {
            for (JsonElement child : element.getAsJsonArray()) visitJson(child, result, key, inCamera);
        }
    }

    private static JsonElement first(JsonObject object, String... names)
    {
        for (String name : names)
        {
            if (object.has(name)) return object.get(name);
        }
        return null;
    }

    private static boolean isTickKey(String key)
    {
        return key.equalsIgnoreCase("tick") || key.equalsIgnoreCase("time") || key.equalsIgnoreCase("frame");
    }

    private static boolean isBoneName(String name)
    {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return key.matches(".*(head|body|torso|spine|pelvis|arm|hand|leg|foot|hip|shoulder|neck|anchor).*");
    }

    private static List<Double> numberArray(JsonElement element)
    {
        List<Double> result = new ArrayList<>();
        for (JsonElement value : element.getAsJsonArray())
        {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) result.add(value.getAsDouble());
        }
        return result;
    }

    private static List<String> splitArgs(String source)
    {
        List<String> result = new ArrayList<>();
        boolean quoted = false;
        char quote = 0;
        int depth = 0;
        int start = 0;
        for (int i = 0; i < source.length(); i++)
        {
            char c = source.charAt(i);
            if (quoted)
            {
                if (c == '\\') i++;
                else if (c == quote) quoted = false;
            }
            else if (c == '"' || c == '\'')
            {
                quoted = true;
                quote = c;
            }
            else if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') depth--;
            else if (c == ',' && depth == 0)
            {
                result.add(source.substring(start, i).trim());
                start = i + 1;
            }
        }
        result.add(source.substring(start).trim());
        return result;
    }

    private static List<Double> numericArgs(List<String> values, int start)
    {
        List<Double> numbers = new ArrayList<>();
        for (int i = start; i < values.size(); i++)
        {
            if (isNumber(values.get(i))) numbers.add(parseNumber(values.get(i)));
        }
        return numbers;
    }

    private static boolean isNumber(String value)
    {
        return NUMBER.matcher(unquote(value).trim()).matches();
    }

    private static double parseNumber(String value)
    {
        try
        {
            return Double.parseDouble(value);
        }
        catch (NumberFormatException exception)
        {
            return Double.NaN;
        }
    }

    private static String unquote(String value)
    {
        String text = value.trim();
        if (text.length() >= 2 && ((text.startsWith("\"") && text.endsWith("\"")) || (text.startsWith("'") && text.endsWith("'"))))
        {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }

    private static String formatCounts(Map<String, Integer> counts)
    {
        if (counts.isEmpty()) return "none observed";
        return counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
            .limit(10).map(entry -> entry.getKey() + " (" + entry.getValue() + ")").reduce((a, b) -> a + ", " + b).orElse("none observed");
    }

    private static String formatRanges(Map<String, AngleRange> ranges)
    {
        if (ranges.isEmpty()) return "none observed";
        return ranges.entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(10)
            .map(entry -> entry.getKey() + " " + entry.getValue().format()).reduce((a, b) -> a + "; " + b).orElse("none observed");
    }

    public record AngleRange(double minX, double maxX, double minY, double maxY, double minZ, double maxZ, int samples)
    {
        private String format()
        {
            if (this.samples == 0) return "none observed";
            return String.format(Locale.ROOT, "X %.1f..%.1f°, Y %.1f..%.1f°, Z %.1f..%.1f°", minX, maxX, minY, maxY, minZ, maxZ);
        }
    }

    public record StyleProfile(
        int sampleCount,
        Map<String, Integer> boneUseCounts,
        Map<String, AngleRange> rotationRanges,
        Map<String, Integer> easingCounts,
        Map<String, Integer> cameraShotCounts,
        double averageKeyframeInterval,
        double averageCameraDuration,
        AngleRange cameraAngleRange,
        Map<String, Integer> keyframeCameraCounts,
        Map<String, Integer> orbitCameraCounts,
        Map<String, Integer> itemUsageCounts,
        Map<String, Integer> particleUsageCounts,
        int invalidJsonCount
    )
    {}

    private static final class Accumulator
    {
        private int sampleCount;
        private int invalidJsonCount;
        private final Map<String, Integer> bones = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, Integer> easing = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, Integer> cameras = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, Integer> keyframeCameras = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, Integer> orbitCameras = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, Integer> items = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, Integer> particles = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final Map<String, RangeAccumulator> rotations = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final RangeAccumulator cameraAngles = new RangeAccumulator();
        private double totalSpacing;
        private int spacingCount;
        private double totalCameraDuration;
        private int cameraDurationCount;
        private double previousJsonTick = Double.NaN;

        private void bone(String name)
        {
            if (name != null && !name.isBlank()) this.bones.merge(name, 1, Integer::sum);
        }

        private void rotation(String bone, List<Double> values, double factor)
        {
            if (values.isEmpty()) return;
            RangeAccumulator range = this.rotations.computeIfAbsent(bone, key -> new RangeAccumulator());
            range.add(values, factor);
        }

        private void easing(String name)
        {
            if (name != null && !name.isBlank()) this.easing.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }

        private void camera(String name)
        {
            if (name != null && !name.isBlank()) this.cameras.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }

        private void cameraMethod(String method, String name)
        {
            if (name == null || name.isBlank()) return;
            Map<String, Integer> target = method.equals("orbit") ? this.orbitCameras
                : method.equals("keyframe") ? this.keyframeCameras : null;
            if (target != null) target.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }

        private void cameraMethodForClip(String clipType)
        {
            String type = clipType.toLowerCase(Locale.ROOT);
            if (type.contains("orbit"))
            {
                cameraMethod("orbit", type);
            }
            else if (type.contains("keyframe") || type.equals("move") || type.equals("fov"))
            {
                cameraMethod("keyframe", type);
            }
        }

        private void cameraDuration(double duration)
        {
            if (duration > 0 && Double.isFinite(duration))
            {
                this.totalCameraDuration += duration;
                this.cameraDurationCount++;
            }
        }

        private void cameraYaw(double yaw)
        {
            this.cameraAngles.addAxis(1, yaw);
        }

        private void cameraPitch(double pitch)
        {
            this.cameraAngles.addAxis(0, pitch);
        }

        private void item(String name)
        {
            if (name != null && !name.isBlank()) this.items.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }

        private void particle(String name)
        {
            if (name != null && !name.isBlank()) this.particles.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }

        private void spacing(double spacing)
        {
            if (spacing > 0 && Double.isFinite(spacing))
            {
                this.totalSpacing += spacing;
                this.spacingCount++;
            }
        }

        private void jsonTick(double tick)
        {
            if (Double.isFinite(this.previousJsonTick)) this.spacing(Math.abs(tick - this.previousJsonTick));
            this.previousJsonTick = tick;
        }

        private StyleProfile build()
        {
            Map<String, AngleRange> ranges = new LinkedHashMap<>();
            this.rotations.forEach((key, value) -> ranges.put(key, value.build()));
            double average = this.spacingCount == 0 ? -1D : this.totalSpacing / this.spacingCount;
            return new StyleProfile(
                this.sampleCount,
                Map.copyOf(this.bones),
                Map.copyOf(ranges),
                Map.copyOf(this.easing),
                Map.copyOf(this.cameras),
                average,
                this.cameraDurationCount == 0 ? -1D : this.totalCameraDuration / this.cameraDurationCount,
                this.cameraAngles.build(),
                Map.copyOf(this.keyframeCameras),
                Map.copyOf(this.orbitCameras),
                Map.copyOf(this.items),
                Map.copyOf(this.particles),
                this.invalidJsonCount
            );
        }
    }

    private static boolean isOrbitCommand(String command)
    {
        return command.equals("camorbit") || command.equals("camorbitmove");
    }

    private static boolean isKeyframeCommand(String command, List<String> args)
    {
        if (command.equals("cammove") || command.equals("camfov") || command.equals("campath")) return true;
        if (command.equals("camera") && !args.isEmpty())
        {
            String type = unquote(args.get(0)).toLowerCase(Locale.ROOT);
            return type.equals("move") || type.equals("fov") || type.equals("keyframe") || type.equals("path");
        }
        return false;
    }

    private static final class RangeAccumulator
    {
        private final double[] min = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        private final double[] max = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        private int samples;

        private void add(List<Double> values, double factor)
        {
            for (int i = 0; i < Math.min(3, values.size()); i++)
            {
                double value = values.get(i) * factor;
                if (!Double.isFinite(value)) continue;
                this.min[i] = Math.min(this.min[i], value);
                this.max[i] = Math.max(this.max[i], value);
            }
            this.samples++;
        }

        private void addAxis(int axis, double value)
        {
            if (!Double.isFinite(value)) return;
            this.min[axis] = Math.min(this.min[axis], value);
            this.max[axis] = Math.max(this.max[axis], value);
            this.samples++;
        }

        private AngleRange build()
        {
            return new AngleRange(
                finite(this.min[0]), finite(this.max[0]),
                finite(this.min[1]), finite(this.max[1]),
                finite(this.min[2]), finite(this.max[2]),
                this.samples
            );
        }

        private static double finite(double value)
        {
            return Double.isFinite(value) ? value : 0D;
        }
    }
}
