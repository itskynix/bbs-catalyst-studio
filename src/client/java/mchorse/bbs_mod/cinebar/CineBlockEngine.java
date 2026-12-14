package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.block.BlockState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class CineBlockEngine
{
    public static final String WORN = "Worn block #";
    public static final List<String> BLOCK_ANIMS = List.of(
        "tnt_prime", "explode", "blink", "pulse", "glitch", "overheat", "orbit", "throw", "bounce", "anvil_drop",
        "meteor", "recoil", "topple", "vortex", "magnet", "pop_in", "shrink_out", "squash", "melt", "wobble",
        "float", "flip", "spiral_up", "shockwave", "shake", "spin", "shield_ring", "collapse", "teleport", "shatter"
    );

    private static final int MAX_DURATION = 1200;
    private static final int MAX_ORBIT_BLOCKS = 12;

    private CineBlockEngine()
    {}

    public static boolean isValidAnim(String name)
    {
        return name != null && BLOCK_ANIMS.contains(name.trim().toLowerCase(Locale.ROOT));
    }

    public static void apply(Film film, Replay replay, CineItemCatalog.Action action, float tick)
    {
        if (film == null || replay == null || action == null)
        {
            throw new IllegalArgumentException("Block actions need a film, selected actor and action.");
        }

        switch (normalizeKind(action.kind()))
        {
            case "wearblock" -> wearBlock(replay, action, tick);
            case "removeblock" -> removeBlock(replay, action, tick);
            case "orbitblocks" -> orbitBlocks(film, replay, action, tick);
            case "throwblock" -> throwBlock(film, replay, action, tick);
            case "dropblock" -> dropBlock(film, replay, action, tick);
            case "blockanim" -> blockAnim(film, replay, action, tick);
            default -> throw new IllegalArgumentException("Unknown block command '" + action.kind() + "'.");
        }
    }

    public static BodyPart wearBlock(Replay replay, String blockId, String slot, float scale, float tick, int duration)
    {
        requireActor(replay);
        BlockForm block = createForm(blockId);
        block.name.set(WORN + shortId());
        block.scripted.set(true);

        BodyPart part = new BodyPart("");
        part.bone.set(boneForSlot(slot));
        part.setForm(block);
        part.transform.get().scale.set(0.01F);
        replay.form.get().parts.addBodyPart(part);

        Transform from = new Transform();
        from.scale.set(0.01F);
        Transform to = new Transform();
        to.scale.set(clampScale(scale));
        insertPartTransform(replay, part, tick, from, CineEasingSpec.of(Interpolations.SINE_INOUT));
        insertPartTransform(replay, part, tick + boundedDuration(duration), to, easing(CineEasingSpec.DEFAULT));

        return part;
    }

    public static int removeBlock(Replay replay, String slot, float tick, int duration)
    {
        requireActor(replay);
        String filter = slot == null || slot.isBlank() ? "" : boneForSlot(slot);
        List<BodyPart> worn = new ArrayList<>();

        for (BodyPart part : replay.form.get().parts.getAllTyped())
        {
            Form child = part.getForm();
            if (child instanceof BlockForm block && CineNames.isScripted(block) && block.name.get().startsWith(WORN)
                && (filter.isEmpty() || part.bone.get().equalsIgnoreCase(filter)))
            {
                worn.add(part);
            }
        }

        for (BodyPart part : worn)
        {
            Transform from = part.transform.get().copy();
            Transform to = from.copy();
            to.scale.set(0.001F);
            insertPartTransform(replay, part, tick, from, CineEasingSpec.of(Interpolations.SINE_INOUT));
            insertPartTransform(replay, part, tick + boundedDuration(duration), to, CineEasingSpec.of(Interpolations.SINE_INOUT));
        }

        return worn.size();
    }

    public static List<Replay> orbitBlocks(Film film, Replay actor, String blockId, int count, double radius,
                                           int duration, double speed, double height, float tick, String easing)
    {
        requireFilmActor(film, actor);
        int amount = Math.max(1, Math.min(MAX_ORBIT_BLOCKS, count));
        int span = boundedDuration(duration);
        double safeRadius = Math.max(0.1D, Math.min(32D, finite(radius, 1.5D)));
        double safeSpeed = Math.max(-8D, Math.min(8D, finite(speed, 1D)));
        double safeHeight = finite(height, 1.2D);
        CineEasingSpec spec = parseEasing(easing);
        double[] center = CineMovementEngine.position(actor, tick);
        List<Replay> blocks = new ArrayList<>();

        for (int i = 0; i < amount; i++)
        {
            Replay block = createActor(film, blockId, "orbit");
            blocks.add(block);
            List<float[]> path = new ArrayList<>();
            int samples = Math.max(8, Math.min(48, span / 2));
            double phase = Math.PI * 2D * i / amount;

            for (int step = 0; step <= samples; step++)
            {
                double progress = step / (double) samples;
                double angle = phase + Math.PI * 2D * safeSpeed * progress;
                double x = center[0] + Math.cos(angle) * safeRadius;
                double z = center[2] + Math.sin(angle) * safeRadius;
                double y = center[1] + safeHeight + 0.18D * Math.sin(angle * 2D);
                path.add(point(tick + span * progress, x, y, z, 0D, angle, 0D, 1D));
            }

            animatePath(block, path, spec);
        }

        return blocks;
    }

    public static Replay throwBlock(Film film, Replay actor, String blockId, double dx, double dy, double dz,
                                    int duration, double spin, double arc, float tick, String easing)
    {
        requireFilmActor(film, actor);
        int span = boundedDuration(duration);
        double[] start = CineMovementEngine.position(actor, tick);
        double[] origin = localToWorld(start, dx * 0D, 0.8D, 0.55D);
        double[] target = localToWorld(start, dx, dy, dz);
        Replay block = createActor(film, blockId, "throw");
        List<float[]> path = new ArrayList<>();
        int samples = Math.max(4, Math.min(24, span / 2));

        for (int step = 0; step <= samples; step++)
        {
            double progress = step / (double) samples;
            double x = lerp(origin[0], target[0], progress);
            double y = lerp(origin[1], target[1], progress) + Math.max(0D, finite(arc, 1D)) * 4D * progress * (1D - progress);
            double z = lerp(origin[2], target[2], progress);
            double turn = Math.toRadians(finite(spin, 720D)) * progress;
            path.add(point(tick + span * progress, x, y, z, turn, turn, turn, 1D));
        }

        animatePath(block, path, parseEasing(easing));

        return block;
    }

    public static Replay dropBlock(Film film, Replay actor, String blockId, double height, int duration, float tick, String easing)
    {
        return dropBlock(film, actor, blockId, height, duration, tick, easing, 0D, 0D);
    }

    public static Replay dropBlock(Film film, Replay actor, String blockId, double height, int duration, float tick, String easing,
                                   double offsetX, double offsetZ)
    {
        requireFilmActor(film, actor);
        int span = boundedDuration(duration);
        double[] p = CineMovementEngine.position(actor, tick);
        double dropHeight = Math.max(0.1D, Math.min(64D, finite(height, 4D)));
        double[] head = localToWorld(p, finite(offsetX, 0D), 1.8D, finite(offsetZ, 0D));
        Replay block = createActor(film, blockId, "drop");
        List<float[]> path = new ArrayList<>();
        int samples = Math.max(4, Math.min(20, span));

        for (int step = 0; step <= samples; step++)
        {
            double progress = step / (double) samples;
            double eased = progress * progress;
            double y = head[1] + dropHeight * (1D - eased);
            double squash = progress >= 0.9D ? 0.72D + 0.28D * Math.abs(Math.sin((progress - 0.9D) * Math.PI * 10D)) : 1D;
            path.add(point(tick + span * progress, head[0], y, head[2], 0D, progress * Math.PI * 2D, 0D, squash));
        }

        path.add(point(tick + span + 2, head[0], head[1], head[2], 0D, Math.PI * 2D, 0D, 1D));
        animatePath(block, path, parseEasing(easing == null || easing.isBlank() ? "quad_in" : easing));

        return block;
    }

    public static Replay blockAnim(Film film, Replay actor, String blockId, String animation, float tick, Map<String, String> options)
    {
        requireFilmActor(film, actor);
        String effect = animation == null ? "" : animation.trim().toLowerCase(Locale.ROOT);
        if (!isValidAnim(effect)) throw new IllegalArgumentException("Unknown block animation '" + animation + "'. Choose: " + String.join(", ", BLOCK_ANIMS));

        Map<String, String> opts = options == null ? Map.of() : options;
        int duration = boundedDuration(parseInt(opts.get("duration"), 30));
        double x = parseNumber(opts.get("x"), 0D);
        double y = parseNumber(opts.get("y"), 1D);
        double z = parseNumber(opts.get("z"), 1D);
        double scale = clampScale(parseNumber(opts.get("scale"), 1D));
        double[] actorPosition = CineMovementEngine.position(actor, tick);
        double[] origin = localToWorld(actorPosition, x, y, z);
        Replay block = createActor(film, blockId, effect);
        CineEasingSpec spec = parseEasing(opts.get("easing"));
        List<float[]> path = presetPath(effect, tick, duration, origin, scale);
        animatePath(block, path, spec);

        return block;
    }

    public static Replay blockAnim(Film film, Replay actor, String blockId, String animation, float tick, int duration)
    {
        return blockAnim(film, actor, blockId, animation, tick, Map.of("duration", Integer.toString(duration)));
    }

    public static Replay orbitBlocks(Film film, Replay actor, String blockId, int count, double radius,
                                     int duration, float tick)
    {
        return orbitBlocks(film, actor, blockId, count, radius, duration, 1D, 1.2D, tick, "sine_inout").get(0);
    }

    public static Replay throwBlock(Film film, Replay actor, String blockId, double dx, double dy, double dz,
                                    int duration, float tick)
    {
        return throwBlock(film, actor, blockId, dx, dy, dz, duration, 720D, 1D, tick, "cubic_out");
    }

    public static Replay dropBlock(Film film, Replay actor, String blockId, double height, int duration, float tick)
    {
        return dropBlock(film, actor, blockId, height, duration, tick, "quad_in");
    }

    private static void wearBlock(Replay replay, CineItemCatalog.Action action, float tick)
    {
        String slot = option(action, "slot", "head");
        double scale = optionNumber(action, "scale", value(action, 1, 1D));
        int duration = (int) Math.round(optionNumber(action, "duration", value(action, 0, 8D)));
        wearBlock(replay, action.value(), slot, (float) scale, tick, duration);
    }

    private static void removeBlock(Replay replay, CineItemCatalog.Action action, float tick)
    {
        int duration = (int) Math.round(optionNumber(action, "duration", value(action, 0, 8D)));
        removeBlock(replay, action.options().get("slot"), tick, duration);
    }

    private static void orbitBlocks(Film film, Replay replay, CineItemCatalog.Action action, float tick)
    {
        int count = (int) Math.round(value(action, 0, 4D));
        double radius = value(action, 1, 1.8D);
        int duration = (int) Math.round(value(action, 2, 60D));
        double speed = optionNumber(action, "speed", value(action, 3, 1D));
        double height = optionNumber(action, "height", value(action, 4, 1.2D));
        orbitBlocks(film, replay, action.value(), count, radius, duration, speed, height, tick, option(action, "easing", "sine_inout"));
    }

    private static void throwBlock(Film film, Replay replay, CineItemCatalog.Action action, float tick)
    {
        int duration = (int) Math.round(optionNumber(action, "duration", value(action, 3, 20D)));
        double spin = optionNumber(action, "spin", value(action, 4, 720D));
        double arc = optionNumber(action, "arc", value(action, 5, 1D));
        throwBlock(film, replay, action.value(), value(action, 0, 0D), value(action, 1, 1D), value(action, 2, 5D),
            duration, spin, arc, tick, option(action, "easing", "cubic_out"));
    }

    private static void dropBlock(Film film, Replay replay, CineItemCatalog.Action action, float tick)
    {
        double height = optionNumber(action, "height", value(action, 0, 4D));
        int duration = (int) Math.round(optionNumber(action, "duration", value(action, 1, 20D)));
        dropBlock(film, replay, action.value(), height, duration, tick, option(action, "easing", "quad_in"));
    }

    private static void blockAnim(Film film, Replay replay, CineItemCatalog.Action action, float tick)
    {
        String animation = option(action, "animation", action.target());
        blockAnim(film, replay, action.value(), animation, tick, action.options());
    }

    private static List<float[]> presetPath(String effect, float tick, int duration, double[] origin, double scale)
    {
        List<float[]> path = new ArrayList<>();
        int samples = Math.max(6, Math.min(24, duration / 2));
        double radius = effect.equals("orbit") || effect.equals("shield_ring") || effect.equals("shockwave") ? 1.4D : 0D;

        for (int i = 0; i <= samples; i++)
        {
            double p = i / (double) samples;
            double angle = Math.PI * 2D * p;
            double x = origin[0];
            double y = origin[1];
            double z = origin[2];
            double rx = 0D;
            double ry = 0D;
            double rz = 0D;
            double size = scale;

            switch (effect)
            {
                case "tnt_prime" -> size = scale * (1D + 0.25D * Math.sin(angle * Math.max(2D, duration / 5D)));
                case "explode", "shatter" -> { size = scale * (p < 0.2D ? p * 5D : Math.max(0.01D, 1D - p)); x += Math.sin(angle) * p; z += Math.cos(angle) * p; }
                case "blink", "glitch", "teleport" -> { size = p < 0.25D || p > 0.75D ? 0.01D : scale; x += effect.equals("glitch") ? Math.sin(p * 90D) * 0.2D : 0D; }
                case "pulse", "overheat" -> size = scale * (1D + (effect.equals("overheat") ? 0.35D : 0.2D) * Math.sin(angle));
                case "orbit", "shield_ring", "shockwave" -> { x += Math.cos(angle) * radius; z += Math.sin(angle) * radius; y += 0.15D * Math.sin(angle); ry = angle; size = effect.equals("shield_ring") ? scale * 0.65D : scale; }
                case "throw", "meteor" -> { x += (p - 0.5D) * 2D; y += 1.5D * Math.sin(Math.PI * p); rz = angle; }
                case "bounce", "anvil_drop" -> { y += (effect.equals("anvil_drop") ? 2D : 0.8D) * (1D - p) + Math.abs(Math.sin(p * Math.PI * 3D)) * (1D - p) * 0.55D; size = p > 0.82D && p < 0.92D ? scale * 0.72D : scale; }
                case "recoil" -> x += Math.sin(Math.PI * p) * 1.2D;
                case "topple" -> rz = p * Math.PI / 2D;
                case "vortex", "spiral_up" -> { x += Math.cos(angle * 2D) * 0.6D; z += Math.sin(angle * 2D) * 0.6D; y += p * 1.5D; ry = angle * 2D; }
                case "magnet" -> { x += (1D - p) * 1.5D; y += (1D - p) * 0.8D; }
                case "pop_in" -> size = scale * Math.min(1D, p * 4D);
                case "shrink_out", "collapse" -> size = scale * (1D - p);
                case "squash" -> { size = scale * (p < 0.5D ? 0.65D : 1.2D); y += p < 0.5D ? -0.15D : 0D; }
                case "melt" -> { y -= p * 0.8D; size = scale * (1D - 0.55D * p); }
                case "wobble", "shake" -> { x += 0.18D * Math.sin(angle * 5D); z += 0.18D * Math.cos(angle * 5D); rz = 0.2D * Math.sin(angle * 4D); }
                case "float" -> y += 0.35D * Math.sin(angle);
                case "flip" -> rx = angle;
                case "spin" -> ry = angle * 2D;
                default -> {  ry = angle; }
            }

            path.add(point(tick + duration * p, x, y, z, rx, ry, rz, Math.max(0.01D, size)));
        }

        return path;
    }

    private static void animatePath(Replay replay, List<float[]> path, CineEasingSpec spec)
    {
        if (path.isEmpty()) return;

        Form form = replay.form.get();

        BaseValue.edit(replay, values ->
        {
            for (float[] p : path)
            {
                insertValue(replay.keyframes.x, p[0], p[1], spec);
                insertValue(replay.keyframes.y, p[0], p[2], spec);
                insertValue(replay.keyframes.z, p[0], p[3], spec);
                Transform transform = new Transform();
                transform.rotate.set(p[4], p[5], p[6]);
                transform.scale.set(p[7]);
                insertTransform(replay, form, p[0], transform, spec);
            }
        });
    }

    private static void insertPartTransform(Replay replay, BodyPart part, float tick, Transform transform, CineEasingSpec spec)
    {
        insertTransform(replay, replay.form.get(), tick, transform, spec, FormUtils.getPropertyPath(part.transform));
    }

    private static void insertTransform(Replay replay, Form root, float tick, Transform transform, CineEasingSpec spec)
    {
        insertTransform(replay, root, tick, transform, spec, FormUtils.getPath(root).isEmpty()
            ? "transform" : FormUtils.getPath(root) + FormUtils.PATH_SEPARATOR + "transform");
    }

    @SuppressWarnings("unchecked")
    private static void insertTransform(Replay replay, Form root, float tick, Transform transform, CineEasingSpec spec, String propertyPath)
    {
        TrackId id = TrackId.parse(propertyPath);
        KeyframeChannel<Transform> channel = (KeyframeChannel<Transform>) replay.properties.getOrCreate(root, id);

        if (channel != null)
        {
            int index = channel.insert(tick, transform.copy());
            if (index >= 0 && index < channel.getKeyframes().size()) spec.applyTo(channel.get(index));
        }
    }

    private static void insertValue(KeyframeChannel<Double> channel, float tick, double value, CineEasingSpec spec)
    {
        int index = channel.insert(tick, value);
        if (index >= 0 && index < channel.getKeyframes().size()) spec.applyTo(channel.get(index));
    }

    private static String shortId()
    {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static Replay createActor(Film film, String blockId, String purpose)
    {
        BlockForm form = createForm(blockId);
        String id = CineNames.title(purpose) + " block #" + shortId();
        form.name.set(id);
        form.scripted.set(true);

        Replay block = film.replays.addReplay();
        BaseValue.edit(block, values ->
        {
            block.label.set(id);
            block.category.set("");
            block.enabled.set(true);
            block.shadow.set(false);
            block.form.set(form);
        });

        return block;
    }

    private static BlockForm createForm(String blockId)
    {
        BlockState state = CineWorldActions.blockState(blockId);
        if (state.isAir()) throw new IllegalArgumentException("CineBar block effects need a visible block, not air.");

        BlockForm block = new BlockForm();
        block.blockState.set(state);

        return block;
    }

    private static void requireActor(Replay replay)
    {
        if (replay == null || replay.form.get() == null)
        {
            throw new IllegalArgumentException("Select a replay with a form before using block commands.");
        }
    }

    private static void requireFilmActor(Film film, Replay replay)
    {
        if (film == null) throw new IllegalArgumentException("Select a film before creating block actors.");
        requireActor(replay);
    }

    private static String boneForSlot(String slot)
    {
        String value = slot == null ? "head" : slot.trim().toLowerCase(Locale.ROOT);

        return switch (value)
        {
            case "head", "helmet" -> "head";
            case "body", "chest", "torso" -> "body";
            case "hand", "right_hand", "mainhand" -> "right_arm";
            case "left_hand", "offhand" -> "left_arm";
            default ->
            {
                if (!value.matches("[a-z0-9_]+")) throw new IllegalArgumentException("Invalid body slot '" + slot + "'.");
                yield value;
            }
        };
    }

    private static double[] localToWorld(double[] actor, double right, double up, double forward)
    {
        double yaw = Math.toRadians(actor[3]);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);

        return new double[] {actor[0] + rx * right + fx * forward, actor[1] + up, actor[2] + rz * right + fz * forward};
    }

    private static float[] point(double tick, double x, double y, double z, double rx, double ry, double rz, double scale)
    {
        return new float[] {(float) tick, (float) x, (float) y, (float) z, (float) rx, (float) ry, (float) rz, (float) scale};
    }

    private static CineEasingSpec parseEasing(String value)
    {
        if (value == null || value.isBlank()) return CineEasingSpec.DEFAULT;
        try
        {
            return CineEasingSpec.parse(value);
        }
        catch (IllegalArgumentException exception)
        {
            throw new IllegalArgumentException("Invalid block easing: " + exception.getMessage(), exception);
        }
    }

    private static CineEasingSpec easing(CineEasingSpec spec)
    {
        return spec == null ? CineEasingSpec.DEFAULT : spec;
    }

    private static String normalizeKind(String kind)
    {
        if (kind == null) return "";
        String normalized = kind.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        if (normalized.startsWith("block")) normalized = normalized.substring("block".length());
        return normalized;
    }

    private static String option(CineItemCatalog.Action action, String key, String fallback)
    {
        String value = action.options().get(key);
        return value == null || value.isBlank() ? fallback : unquote(value);
    }

    private static double optionNumber(CineItemCatalog.Action action, String key, double fallback)
    {
        return parseNumber(action.options().get(key), fallback);
    }

    private static double value(CineItemCatalog.Action action, int index, double fallback)
    {
        double[] values = action.values();
        return values != null && index >= 0 && index < values.length && Double.isFinite(values[index]) ? values[index] : fallback;
    }

    private static double parseNumber(String raw, double fallback)
    {
        if (raw == null || raw.isBlank()) return fallback;
        try
        {
            double value = Double.parseDouble(unquote(raw));
            return Double.isFinite(value) ? value : fallback;
        }
        catch (NumberFormatException exception)
        {
            return fallback;
        }
    }

    private static int parseInt(String raw, int fallback)
    {
        double value = parseNumber(raw, fallback);
        return Math.abs(value) > Integer.MAX_VALUE ? fallback : (int) Math.round(value);
    }

    private static double finite(double value, double fallback)
    {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clampScale(double scale)
    {
        return Math.max(0.01D, Math.min(16D, finite(scale, 1D)));
    }

    private static int boundedDuration(int duration)
    {
        return Math.max(1, Math.min(MAX_DURATION, duration));
    }

    private static double lerp(double a, double b, double t)
    {
        return a + (b - a) * t;
    }

    private static String unquote(String value)
    {
        String text = value == null ? "" : value.trim();
        if (text.length() >= 2 && (text.startsWith("\"") && text.endsWith("\"") || text.startsWith("'") && text.endsWith("'")))
        {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }
}
