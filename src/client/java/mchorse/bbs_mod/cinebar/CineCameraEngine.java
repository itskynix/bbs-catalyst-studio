package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.clips.fx.CinematicEffectsClip;
import mchorse.bbs_mod.camera.clips.fx.ColorGradeClip;
import mchorse.bbs_mod.camera.clips.fx.EyeClip;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.camera.clips.fx.GrainClip;
import mchorse.bbs_mod.camera.clips.fx.LensDistortionClip;
import mchorse.bbs_mod.camera.clips.fx.LetterboxClip;
import mchorse.bbs_mod.camera.clips.fx.MotionBlurClip;
import mchorse.bbs_mod.camera.clips.fx.PostEffect;
import mchorse.bbs_mod.camera.clips.fx.PostEffectStack;
import mchorse.bbs_mod.camera.clips.fx.ScreenShakeClip;
import mchorse.bbs_mod.camera.clips.fx.VignetteClip;
import mchorse.bbs_mod.camera.clips.fx.WorldWobbleClip;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.FovPunchClip;
import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.markers.FilmMarker;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CineCameraEngine
{
    private static final Pattern CALL = Pattern.compile("^([A-Za-z][A-Za-z0-9]*)\\s*\\((.*)\\)$");
    private static final Pattern NAMED = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.+)$");

    private static final Map<String, String> COMMANDS = new LinkedHashMap<>();
    private static final java.util.Set<String> PLACEMENT = java.util.Set.of("x", "y", "z", "yaw", "pitch");

    static
    {
        COMMANDS.put("fxletterbox", "letterbox");
        COMMANDS.put("fxvignette", "vignette");
        COMMANDS.put("fxshake", "shake");
        COMMANDS.put("fxcolorgrade", "colorgrade");
        COMMANDS.put("fxmotionblur", "motionblur");
        COMMANDS.put("fxgrain", "grain");
        COMMANDS.put("fxlens", "lens");
        COMMANDS.put("fxwobble", "wobble");
        COMMANDS.put("fxblink", "blink");
        COMMANDS.put("fxcinematic", "cinematic");
        COMMANDS.put("postfx", "postfx");
        COMMANDS.put("fxspeedlines", "speedlines");
        COMMANDS.put("fx", "fx");
        COMMANDS.put("camfovpunch", "fovpunch");
        COMMANDS.put("camdollyzoom", "dollyzoom");
        COMMANDS.put("camslowmo", "slowmo");
        COMMANDS.put("cameye", "eye");
        COMMANDS.put("camtrack", "track");
        COMMANDS.put("subtitle", "subtitle");
        COMMANDS.put("altyazi", "subtitle");
        COMMANDS.put("audio", "audio");
        COMMANDS.put("music", "audio");
        COMMANDS.put("marker", "marker");
        COMMANDS.put("clip", "clip");
        COMMANDS.put("action", "action");
    }

    private static final Map<String, String> FX_IDS = Map.ofEntries(
        Map.entry("letterbox", "letterbox"), Map.entry("vignette", "vignette"), Map.entry("shake", "screen_shake"),
        Map.entry("screen_shake", "screen_shake"), Map.entry("colorgrade", "color_grade"), Map.entry("color_grade", "color_grade"),
        Map.entry("motionblur", "motion_blur"), Map.entry("motion_blur", "motion_blur"), Map.entry("grain", "grain"),
        Map.entry("lens", "lens_distortion"), Map.entry("lens_distortion", "lens_distortion"), Map.entry("wobble", "world_wobble"),
        Map.entry("world_wobble", "world_wobble"), Map.entry("eye", "eye"), Map.entry("cinematic", "cinematic_effects"),
        Map.entry("cinematic_effects", "cinematic_effects")
    );

    public record ParsedCinemaAction(String kind, List<String> args, Map<String, String> options, String source)
    {
        public String arg(int index, String fallback)
        {
            return index < this.args.size() ? this.args.get(index) : fallback;
        }

        public double number(int index, double fallback)
        {
            if (index >= this.args.size()) return fallback;
            return parseNumber(this.args.get(index), this.kind);
        }

        public double option(String key, double fallback)
        {
            String value = this.options.get(key);
            return value == null ? fallback : parseNumber(value, this.kind);
        }

        public double value(int index, String key, double fallback)
        {
            return index < this.args.size() ? this.number(index, fallback) : this.option(key, fallback);
        }
    }

    public static final float AI_SUBTITLE_TAG = 2.0005F;

    private CineCameraEngine()
    {}

    public static int span(ParsedCinemaAction action)
    {
        return switch (action.kind)
        {
            case "marker" -> 0;
            case "clip", "action" -> duration(action, 1);
            case "fx", "eye", "track", "subtitle", "audio", "postfx" -> duration(action, 1);
            default -> duration(action, 0);
        };
    }

    public static boolean isGenerated(Clip clip)
    {
        if (clip instanceof SubtitleClip subtitle)
        {
            return Math.abs(subtitle.backgroundOffset.get() - AI_SUBTITLE_TAG) < 0.00001F;
        }

        return clip.scripted.get();
    }

    public static List<String> commandNames()
    {
        return List.of("fxLetterbox", "fxVignette", "fxShake", "fxColorGrade", "fxMotionBlur", "fxGrain", "fxLens", "fxWobble",
            "fxBlink", "fxCinematic", "postFx", "fxSpeedLines", "fx", "camFovPunch", "camDollyZoom", "camSlowMo", "camEye", "camTrack", "subtitle", "audio", "marker", "clip", "action");
    }

    public static boolean isCinemaCommand(String expr)
    {
        Matcher matcher = CALL.matcher(expr == null ? "" : expr.trim());

        return matcher.matches() && COMMANDS.containsKey(matcher.group(1).toLowerCase(Locale.ROOT));
    }

    public static ParsedCinemaAction parse(String expr)
    {
        Matcher matcher = CALL.matcher(expr == null ? "" : expr.trim());

        if (!matcher.matches())
        {
            return null;
        }

        String kind = COMMANDS.get(matcher.group(1).toLowerCase(Locale.ROOT));

        if (kind == null)
        {
            return null;
        }

        List<String> args = new ArrayList<>();
        Map<String, String> options = new LinkedHashMap<>();

        for (String raw : splitArgs(matcher.group(2)))
        {
            String arg = raw.trim();

            if (arg.isEmpty()) continue;

            Matcher named = NAMED.matcher(arg);

            if (named.matches() && !arg.startsWith("\"") && !arg.startsWith("'"))
            {
                options.put(named.group(1).toLowerCase(Locale.ROOT), unquote(named.group(2)));
            }
            else
            {
                args.add(unquote(arg));
            }
        }

        ParsedCinemaAction action = new ParsedCinemaAction(kind, args, options, expr.trim());

        validate(action);

        return action;
    }

    private static void validate(ParsedCinemaAction a)
    {
        switch (a.kind)
        {
            case "subtitle", "audio" -> {
                require(a.args.size() >= 2, a.kind + "(\"" + (a.kind.equals("audio") ? "path" : "text") + "\", duration, ...) expects at least 2 arguments");
                duration(a, 1);
            }
            case "eye", "track" -> {
                require(a.args.size() >= 2, "cam" + (a.kind.equals("eye") ? "Eye" : "Track") + "(\"actor\", duration) expects an actor and a duration");
                duration(a, 1);
            }
            case "marker" -> require(a.args.size() >= 1, "marker(\"label\" [, color]) expects a label");
            case "clip", "action" -> {
                require(a.args.size() >= 2, a.kind + "(\"name\", duration, setting=value, ...) expects a clip name and a duration");
                configure(a, duration(a, 1));
            }
            case "fx" -> {
                require(a.args.size() >= 2, "fx(\"type\", duration, channel=value, ...) expects a type and a duration");
                require(FX_IDS.containsKey(a.args.get(0).toLowerCase(Locale.ROOT)), "unknown fx type '" + a.args.get(0) + "' (" + String.join(", ", FX_IDS.keySet()) + ")");
                duration(a, 1);
            }
            case "postfx" -> {
                require(a.args.size() >= 2, "postfx(\"effect_id\", duration, intensity=1.0, ...) expects an effect id and a duration");
                require(PostEffect.get(a.arg(0, "").trim().toLowerCase(Locale.ROOT)) != null, "unknown postfx effect '" + a.arg(0, "") + "' (use an id from PostEffect, e.g. speed_lines, glitch, neon...)");
                duration(a, 1);
            }
            case "speedlines" -> {
                require(a.args.size() >= 1, "fxSpeedLines(duration, density=80, length=0.5, intensity=1.0, ...) expects a duration");
                duration(a, 0);
            }
            case "colorgrade", "cinematic" -> {
                require(a.args.size() >= 1, a.kind + " expects a duration");
                duration(a, 0);
            }
            default -> {
                require(a.args.size() >= 1, a.kind + " expects a duration");
                duration(a, 0);
            }
        }
    }

    public static void apply(Replay activeReplay, Film film, ParsedCinemaAction action, int tick)
    {
        if (film == null)
        {
            throw new IllegalArgumentException("Cinema commands require an open film.");
        }

        int start = Math.max(0, tick);

        switch (action.kind)
        {
            case "marker" -> applyMarker(film, action, start);
            case "clip" -> addClip(film, place(configure(action, duration(action, 1)), activeReplay, action, start), start, duration(action, 1), action);
            case "action" -> addAction(activeReplay, configure(action, duration(action, 1)), start, duration(action, 1), action);
            case "letterbox" -> addClip(film, letterbox(action), start, duration(action, 0), action);
            case "vignette" -> addClip(film, vignette(action), start, duration(action, 0), action);
            case "shake" -> addClip(film, shake(action), start, duration(action, 0), action);
            case "colorgrade" -> addClip(film, colorGrade(action, duration(action, 0)), start, duration(action, 0), action);
            case "motionblur" -> {
                MotionBlurClip clip = create("motion_blur", MotionBlurClip.class);
                constant(clip.intensity, action.value(1, "strength", 1D));
                addClip(film, clip, start, duration(action, 0), action);
            }
            case "grain" -> {
                GrainClip clip = create("grain", GrainClip.class);
                constant(clip.strength, action.value(1, "intensity", 0.35D));
                if (action.options.containsKey("size")) constant(clip.size, action.option("size", 1D));
                addClip(film, clip, start, duration(action, 0), action);
            }
            case "lens" -> {
                LensDistortionClip clip = create("lens_distortion", LensDistortionClip.class);
                constant(clip.distortion, action.value(1, "distortion", 0.3D));
                if (action.options.containsKey("chroma")) constant(clip.chromaticAberration, action.option("chroma", 0D));
                addClip(film, clip, start, duration(action, 0), action);
            }
            case "wobble" -> {
                WorldWobbleClip clip = create("world_wobble", WorldWobbleClip.class);
                constant(clip.amplitude, action.value(1, "intensity", 0.02D));
                if (action.options.containsKey("speed")) constant(clip.speed, action.option("speed", 1.2D));
                addClip(film, clip, start, duration(action, 0), action);
            }
            case "blink" -> addClip(film, blink(action, duration(action, 0)), start, duration(action, 0), action);
            case "cinematic" -> addClip(film, cinematic(action), start, duration(action, 0), action);
            case "postfx" -> addClip(film, postEffect(action), start, duration(action, 1), action);
            case "speedlines" -> addClip(film, speedLines(action), start, duration(action, 0), action);
            case "fx" -> addClip(film, genericFx(action), start, duration(action, 1), action);
            case "fovpunch" -> {
                FovPunchClip clip = create("fov_punch", FovPunchClip.class);
                int duration = duration(action, 0);
                clip.intensity.set((float) clamp(action.value(1, "amount", 10D), -30D, 30D));
                clip.punchDuration.set((float) clamp(action.option("punch", Math.min(duration, 12)), 1D, 200D));
                if ("elastic".equalsIgnoreCase(action.options.get("decay"))) clip.decay.set(FovPunchClip.DECAY_ELASTIC);
                addClip(film, clip, start, duration, action);
            }
            case "dollyzoom" -> {
                DollyZoomClip clip = create("dolly_zoom", DollyZoomClip.class);
                clip.focus.set((float) action.value(1, "distance", 4D));
                addClip(film, clip, start, duration(action, 0), action);
            }
            case "slowmo" -> {
                RemapperClip clip = create("remapper", RemapperClip.class);
                int duration = duration(action, 0);
                double speed = clamp(action.value(1, "speed", 0.5D), 0.01D, 1D);
                clip.channel.removeAll();
                clip.channel.insert(0, 0D);
                clip.channel.insert(duration, speed);
                addClip(film, clip, start, duration, action);
            }
            case "eye" -> {
                ActorEyeClip clip = create("actor_eye", ActorEyeClip.class);
                clip.selector.set(resolveActor(film, activeReplay, action.arg(0, "")));
                if (action.options.containsKey("fov")) clip.fov.set((float) clamp(action.option("fov", 70D), 1D, 170D));
                String view = action.options.getOrDefault("view", "first").toLowerCase(Locale.ROOT);
                clip.perspective.set(view.equals("back") ? ActorEyeClip.PERSPECTIVE_BACK : view.equals("front") ? ActorEyeClip.PERSPECTIVE_FRONT : ActorEyeClip.PERSPECTIVE_FIRST);
                addClip(film, clip, start, duration(action, 1), action);
            }
            case "track" -> {
                TrackerClip clip = create("tracker", TrackerClip.class);
                clip.selector.set(resolveActor(film, activeReplay, action.arg(0, "")));
                if (action.options.containsKey("fov")) clip.fov.set((float) action.option("fov", 70D));
                clip.lookAt.set(!"false".equalsIgnoreCase(action.options.getOrDefault("look", "true")));
                addClip(film, clip, start, duration(action, 1), action);
            }
            case "subtitle" -> addClip(film, subtitle(action), start, duration(action, 1), action);
            case "audio" -> {
                AudioClip clip = create("audio", AudioClip.class);
                String path = action.arg(0, "");
                clip.audio.set(Link.create(path.contains(":") ? path : "assets:" + path));
                clip.volume.set((float) clamp(action.value(2, "volume", 1D), 0D, 2D));
                clip.offset.set((int) Math.round(action.value(3, "offset", 0D)));
                addClip(film, clip, start, duration(action, 1), action);
            }
            default -> throw new IllegalArgumentException("Unknown cinema command '" + action.kind + "'.");
        }
    }

    private static LetterboxClip letterbox(ParsedCinemaAction a)
    {
        LetterboxClip clip = create("letterbox", LetterboxClip.class);

        clip.tiltAspect.set((float) clamp(a.value(1, "ratio", 2.39D), 1D, 4D));
        fades(clip, a, 2, 3);
        if (a.options.containsKey("color")) clip.color.set(color(a.options.get("color")));

        return clip;
    }

    private static VignetteClip vignette(ParsedCinemaAction a)
    {
        VignetteClip clip = create("vignette", VignetteClip.class);

        constant(clip.intensity, a.value(1, "intensity", 0.6D));
        constant(clip.softness, a.value(2, "softness", 0.5D));
        if (a.args.size() > 3 || a.options.containsKey("color")) clip.color.set(color(a.args.size() > 3 ? a.args.get(3) : a.options.get("color")));
        if (a.options.containsKey("radius")) constant(clip.radius, a.option("radius", 0.75D));
        fades(clip, a, -1, -1);

        return clip;
    }

    private static ScreenShakeClip shake(ParsedCinemaAction a)
    {
        ScreenShakeClip clip = create("screen_shake", ScreenShakeClip.class);
        double intensity = Math.max(0D, a.value(1, "intensity", 0.5D));

        constant(clip.amplitude, intensity);
        constant(clip.rotationalAmplitude, a.option("roll", intensity));
        constant(clip.frequency, Math.max(0D, a.value(2, "frequency", 12D)));
        constant(clip.fade, a.option("fade", 1D));

        return clip;
    }

    private static ColorGradeClip colorGrade(ParsedCinemaAction a, int duration)
    {
        ColorGradeClip clip = create("color_grade", ColorGradeClip.class);
        String second = a.arg(1, a.options.getOrDefault("preset", ""));

        if (!second.isEmpty() && !isNumber(second))
        {
            switch (second.toLowerCase(Locale.ROOT))
            {
                case "warm" -> { clip.overlayColor.set(0xFF6A1A); constant(clip.overlayAlpha, 0.12D); constant(clip.saturation, 1.1D); constant(clip.gainR, 1.06D); constant(clip.gainB, 0.92D); }
                case "cold" -> { clip.overlayColor.set(0x2A6AFF); constant(clip.overlayAlpha, 0.12D); constant(clip.gainB, 1.08D); constant(clip.gainR, 0.92D); }
                case "noir" -> { constant(clip.saturation, 0D); constant(clip.contrast, 1.3D); }
                case "cinema" -> { constant(clip.saturation, 0.9D); constant(clip.contrast, 1.15D); constant(clip.liftB, 0.03D); constant(clip.gainR, 1.05D); }
                case "vibrant" -> { constant(clip.saturation, 1.4D); constant(clip.contrast, 1.1D); }
                case "fade_black", "fadeblack", "karart" -> {
                    clip.overlayColor.set(0x000000);
                    clip.overlayAlpha.channel.insert(0, 0D);
                    clip.overlayAlpha.channel.insert(duration, 1D);
                }
                case "fade_white", "fadewhite" -> {
                    clip.overlayColor.set(0xFFFFFF);
                    clip.overlayAlpha.channel.insert(0, 0D);
                    clip.overlayAlpha.channel.insert(duration, 1D);
                }
                default -> throw new IllegalArgumentException("unknown color grade preset '" + second + "' (warm, cold, noir, cinema, vibrant, fade_black, fade_white)");
            }
        }
        else
        {
            if (a.args.size() > 1 || a.options.containsKey("saturation")) constant(clip.saturation, a.value(1, "saturation", 1D));
            if (a.args.size() > 2 || a.options.containsKey("contrast")) constant(clip.contrast, a.value(2, "contrast", 1D));
            if (a.args.size() > 3 || a.options.containsKey("brightness")) constant(clip.brightness, a.value(3, "brightness", 0D));
            if (a.args.size() > 4 || a.options.containsKey("hue")) constant(clip.hue, a.value(4, "hue", 0D));
        }

        if (a.options.containsKey("tint"))
        {
            clip.overlayColor.set(color(a.options.get("tint")));
            constant(clip.overlayAlpha, a.option("tint_alpha", 0.15D));
        }

        fades(clip, a, -1, -1);

        return clip;
    }

    private static EyeClip blink(ParsedCinemaAction a, int duration)
    {
        EyeClip clip = create("eye", EyeClip.class);
        double open = clamp(a.value(1, "open", 1D), 0D, 1D);

        clip.blink.channel.insert(0, 0D);
        clip.blink.channel.insert(Math.round(duration * 0.55F), open);
        clip.blink.channel.insert(Math.round(duration * 0.7F), open * 0.15D);
        clip.blink.channel.insert(duration, open);

        return clip;
    }

    private static CinematicEffectsClip createCinematic()
    {
        CinematicEffectsClip clip = create("cinematic_effects", CinematicEffectsClip.class);

        clip.chromaIntensity.channel.removeAll();

        return clip;
    }

    private static CinematicEffectsClip cinematic(ParsedCinemaAction a)
    {
        CinematicEffectsClip clip = createCinematic();
        String preset = a.arg(1, a.options.getOrDefault("preset", "vintage")).toLowerCase(Locale.ROOT);
        double amount = a.option("amount", 1D);

        switch (preset)
        {
            case "vhs" -> constant(clip.vhs, amount);
            case "vintage", "old", "eski" -> { constant(clip.vintage, amount); constant(clip.dust, amount * 0.5D); }
            case "dream", "ruya" -> { constant(clip.radialBlur, amount * 0.4D); constant(clip.lightLeak, amount * 0.6D); }
            case "dirty", "dust" -> { constant(clip.lensDirt, amount); constant(clip.dust, amount); }
            case "heat" -> constant(clip.heatStrength, amount);
            case "fisheye" -> constant(clip.fishIntensity, amount);
            case "chroma" -> constant(clip.chromaIntensity, amount);
            default -> {
                if (!setChannel(clip, preset, amount))
                {
                    throw new IllegalArgumentException("unknown cinematic preset '" + preset + "' (vhs, vintage, dream, dirty, heat, fisheye, chroma or a channel id)");
                }
            }
        }

        for (Map.Entry<String, String> entry : a.options.entrySet())
        {
            if (!entry.getKey().equals("amount") && !entry.getKey().equals("preset") && isNumber(entry.getValue()))
            {
                setChannel(clip, entry.getKey(), Double.parseDouble(entry.getValue()));
            }
        }

        fades(clip, a, -1, -1);

        return clip;
    }

    private static CinematicEffectsClip postEffect(ParsedCinemaAction a)
    {
        String id = a.arg(0, "").trim().toLowerCase(Locale.ROOT);
        PostEffect effect = PostEffect.get(id);

        require(effect != null, "unknown postfx effect '" + a.arg(0, "") + "'");

        CinematicEffectsClip clip = createCinematic();
        PostEffectStack.Layer layer = addLayer(clip, effect, a, duration(a, 1));

        if (effect.hasColor())
        {
            String hex = a.options.get("color");

            if (hex != null)
            {
                layer.color.set(color(hex));
            }
        }

        return clip;
    }

    private static CinematicEffectsClip speedLines(ParsedCinemaAction a)
    {
        PostEffect effect = PostEffect.get("speed_lines");

        if (effect == null)
        {
            throw new IllegalArgumentException("speed_lines post effect is not available.");
        }

        CinematicEffectsClip clip = createCinematic();

        if (a.args.size() > 1) a.options.putIfAbsent("density", a.args.get(1));
        if (a.args.size() > 2) a.options.putIfAbsent("length", a.args.get(2));

        addLayer(clip, effect, a, duration(a, 0));

        return clip;
    }

    private static PostEffectStack.Layer addLayer(CinematicEffectsClip clip, PostEffect effect, ParsedCinemaAction a, int duration)
    {
        PostEffectStack.Layer layer = clip.stack.add(effect);
        double intensity = clamp(a.option("intensity", 1D), 0D, 1D);
        double fadeIn = Math.max(0D, a.option("fadein", 0D));
        double fadeOut = Math.max(0D, a.option("fadeout", 0D));

        if (fadeIn > 0D || fadeOut > 0D)
        {
            int in = (int) Math.round(Math.min(fadeIn, duration));
            int out = (int) Math.round(Math.min(fadeOut, duration));

            layer.intensityChannel.insert(0, fadeIn > 0D ? 0D : intensity);

            if (in > 0) layer.intensityChannel.insert(in, intensity);
            if (out > 0)
            {
                layer.intensityChannel.insert(Math.max(in, duration - out), intensity);
                layer.intensityChannel.insert(duration, 0D);
            }
        }
        else
        {
            layer.intensity.set((float) intensity);
        }

        for (int i = 0; i < effect.params.length && i < PostEffectStack.PARAMS; i++)
        {
            PostEffect.Param param = effect.params[i];
            String value = a.options.get(param.name().toLowerCase(Locale.ROOT));

            if (value != null)
            {
                layer.values[i].set((float) clamp(parseNumber(value, a.kind), param.min(), param.max()));
            }
        }

        return layer;
    }

    private static FxClip genericFx(ParsedCinemaAction a)
    {
        String id = FX_IDS.get(a.args.get(0).toLowerCase(Locale.ROOT));
        FxClip clip = create(id, FxClip.class);

        for (Map.Entry<String, String> entry : a.options.entrySet())
        {
            if (entry.getKey().equals("fadein") || entry.getKey().equals("fadeout")) continue;
            if (!isNumber(entry.getValue()) || !setChannel(clip, entry.getKey(), Double.parseDouble(entry.getValue())))
            {
                throw new IllegalArgumentException("fx '" + id + "' has no numeric channel '" + entry.getKey() + "'");
            }
        }

        if (clip instanceof LetterboxClip letterbox && !a.options.isEmpty()) letterbox.useKeyframes.set(true);
        fades(clip, a, -1, -1);

        return clip;
    }

    private static SubtitleClip subtitle(ParsedCinemaAction a)
    {
        SubtitleClip clip = create("subtitle", SubtitleClip.class);
        Placement placement = new Placement((float) a.value(3, "size", SubtitleClip.DEFAULT_SCALE));

        placement.windowX = (float) clamp(a.value(4, "x", 0.5D), 0D, 1D);
        placement.windowY = (float) clamp(a.value(5, "y", 0.88D), 0D, 1D);
        clip.placement.set(placement);
        clip.backgroundOffset.set(AI_SUBTITLE_TAG);
        if (a.args.size() > 2 || a.options.containsKey("color")) clip.color.set(0xFF000000 | color(a.args.size() > 2 ? a.args.get(2) : a.options.get("color")));
        if (a.options.containsKey("background")) clip.background.set(color(a.options.get("background")) | 0x88000000);
        fades(clip, a, -1, -1);

        return clip;
    }

    private static void applyMarker(Film film, ParsedCinemaAction a, int tick)
    {
        String label = a.arg(0, "");
        String color = a.arg(1, a.options.getOrDefault("color", ""));

        BaseValue.edit(film, (values) ->
        {
            for (FilmMarker old : List.copyOf(film.markers.getList()))
            {
                if (old.tick.get() == tick && old.scripted.get() && old.title.get().equals(label)) film.markers.remove(old);
            }

            FilmMarker marker = film.markers.addMarker(tick);

            marker.title.set(label);
            marker.scripted.set(true);
            if (!color.isEmpty()) marker.color.set(color(color));
        });
    }

    private static Clip configure(ParsedCinemaAction action, int duration)
    {
        boolean isAction = action.kind.equals("action");
        Clip clip = CineClipFields.create(action.arg(0, ""), isAction);

        for (Map.Entry<String, String> option : action.options.entrySet())
        {
            if (!isAction && PLACEMENT.contains(option.getKey()) && hasPosition(clip))
            {
                continue;
            }

            CineClipFields.set(clip, option.getKey(), option.getValue(), duration);
        }

        return clip;
    }

    private static boolean hasPosition(Clip clip)
    {
        return clip instanceof IdleClip || clip instanceof DollyClip;
    }

    private static Clip place(Clip clip, Replay replay, ParsedCinemaAction action, int tick)
    {
        if (replay == null || !hasPosition(clip))
        {
            return clip;
        }

        Position position = clip instanceof IdleClip idle ? idle.position.get() : ((DollyClip) clip).position.get();
        double[] world = CineItemCatalog.toWorld(replay, tick, action.value(Integer.MAX_VALUE, "x", 0D), action.value(Integer.MAX_VALUE, "y", 1.5D), action.value(Integer.MAX_VALUE, "z", 3.5D));
        float yaw = (float) (CineItemCatalog.bodyYaw(replay, tick) + action.value(Integer.MAX_VALUE, "yaw", 180D));

        position.point.set(world[0], world[1], world[2]);
        position.angle.set(yaw, (float) action.value(Integer.MAX_VALUE, "pitch", 0D));

        return clip;
    }

    private static void addAction(Replay replay, Clip clip, int tick, int duration, ParsedCinemaAction action)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("Action clips need a selected character.");
        }

        clip.tick.set(tick);
        clip.duration.set(Math.max(1, duration));
        CineNames.tag(clip, action.arg(0, ""));

        BaseValue.edit(replay, (values) ->
        {
            clip.layer.set(replay.actions.findFreeLayer(clip));
            replay.actions.addClip(clip);
        });
    }

    private static <T> T create(String id, Class<T> type)
    {
        Clip clip = BBSMod.getFactoryCameraClips().create(Link.bbs(id));

        if (!type.isInstance(clip))
        {
            throw new IllegalArgumentException("Camera clip '" + id + "' is not available.");
        }

        return type.cast(clip);
    }

    private static void addClip(Film film, Clip clip, int tick, int duration, ParsedCinemaAction action)
    {
        clip.tick.set(tick);
        clip.duration.set(Math.max(1, duration));

        if (!(clip instanceof SubtitleClip))
        {
            CineNames.tag(clip, action.kind);
        }
        else
        {
            clip.title.set(action.arg(0, ""));
        }

        BaseValue.edit(film, (values) ->
        {
            clip.layer.set(film.camera.findFreeLayer(clip));
            film.camera.addClip(clip);
        });
    }

    private static void fades(Clip clip, ParsedCinemaAction a, int inIndex, int outIndex)
    {
        boolean hasIn = (inIndex >= 0 && a.args.size() > inIndex) || a.options.containsKey("fadein");
        boolean hasOut = (outIndex >= 0 && a.args.size() > outIndex) || a.options.containsKey("fadeout");

        if (!hasIn && !hasOut)
        {
            return;
        }

        clip.envelope.enabled.set(true);
        clip.envelope.fadeIn.set((float) Math.max(0D, hasIn ? a.value(inIndex < 0 ? Integer.MAX_VALUE : inIndex, "fadein", 0D) : 0D));
        clip.envelope.fadeOut.set((float) Math.max(0D, hasOut ? a.value(outIndex < 0 ? Integer.MAX_VALUE : outIndex, "fadeout", 0D) : 0D));
    }

    private static void constant(FxClip.Channel channel, double value)
    {
        channel.channel.removeAll();
        channel.channel.insert(0, value);
    }

    private static boolean setChannel(FxClip clip, String id, double value)
    {
        for (FxClip.Channel channel : clip.fxChannels)
        {
            if (channel.id.equalsIgnoreCase(id))
            {
                constant(channel, value);
                return true;
            }
        }

        return false;
    }

    private static String resolveActor(Film film, Replay active, String wanted)
    {
        if (wanted != null && !wanted.isEmpty())
        {
            Replay replay = CineMultiActorEngine.findActor(film, wanted);

            if (replay != null)
            {
                return replay.getId();
            }

            if (!wanted.equalsIgnoreCase("self") && !wanted.equalsIgnoreCase("me"))
            {
                throw new IllegalArgumentException("Actor '" + wanted + "' not found in this film.");
            }
        }

        if (active == null)
        {
            throw new IllegalArgumentException("Select a replay or give an actor name.");
        }

        return active.getId();
    }

    private static int duration(ParsedCinemaAction a, int index)
    {
        double value = a.number(index, -1D);

        if (!(value >= 1D))
        {
            throw new IllegalArgumentException(a.kind + ": duration must be at least 1 tick");
        }

        return (int) Math.round(value);
    }

    private static int color(String text)
    {
        String value = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);

        switch (value)
        {
            case "black", "siyah": return 0x000000;
            case "white", "beyaz": return 0xFFFFFF;
            case "red", "kirmizi": return 0xFF3030;
            case "green", "yesil": return 0x30D040;
            case "blue", "mavi": return 0x3070FF;
            case "yellow", "sari": return 0xFFD030;
            case "orange", "turuncu": return 0xFF8A20;
            case "purple", "mor": return 0x9040FF;
            default: break;
        }

        if (value.startsWith("#")) value = value.substring(1);
        else if (value.startsWith("0x")) value = value.substring(2);

        try
        {
            return (int) (Long.parseLong(value, 16) & 0xFFFFFF);
        }
        catch (NumberFormatException e)
        {
            throw new IllegalArgumentException("invalid color '" + text + "' (use #RRGGBB or a name like red, blue)");
        }
    }

    private static boolean isNumber(String text)
    {
        try
        {
            Double.parseDouble(text.trim());
            return true;
        }
        catch (NumberFormatException e)
        {
            return false;
        }
    }

    private static double parseNumber(String text, String kind)
    {
        try
        {
            double value = Double.parseDouble(text.trim());
            if (!Double.isFinite(value)) throw new NumberFormatException();
            return value;
        }
        catch (NumberFormatException e)
        {
            throw new IllegalArgumentException(kind + ": '" + text + "' is not a number");
        }
    }

    private static double clamp(double value, double min, double max)
    {
        return Math.max(min, Math.min(max, value));
    }

    private static void require(boolean condition, String message)
    {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private static String unquote(String value)
    {
        String text = value.trim();

        return text.length() >= 2 && ((text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"')
            || (text.charAt(0) == '\'' && text.charAt(text.length() - 1) == '\''))
            ? text.substring(1, text.length() - 1) : text;
    }

    private static List<String> splitArgs(String source)
    {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        char quote = 0;
        int depth = 0;

        for (int i = 0; i < source.length(); i++)
        {
            char c = source.charAt(i);

            if (quoted)
            {
                if (c == '\\' && i + 1 < source.length()) { current.append(source.charAt(++i)); continue; }
                if (c == quote) quoted = false;
            }
            else if (c == '"' || c == '\'') { quoted = true; quote = c; }
            else if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') depth--;
            else if (c == ',' && depth == 0)
            {
                out.add(current.toString());
                current.setLength(0);
                continue;
            }

            current.append(c);
        }

        if (!current.toString().isBlank()) out.add(current.toString());

        return out;
    }
}
