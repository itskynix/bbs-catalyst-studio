package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class CineSceneExporter
{
    private static final int MAX_MOVE_POINTS = 120;

    private CineSceneExporter()
    {}

    public record Result(String script, int actors, int cameraClips, int unsupported, List<String> characters)
    {}

    private static final class Blocks
    {
        final TreeMap<Float, StringBuilder> lines = new TreeMap<>();
        final Map<Float, String> easing = new HashMap<>();

        StringBuilder at(float tick)
        {
            return this.lines.computeIfAbsent(round(tick), (k) -> new StringBuilder());
        }

        void ease(float tick, String value)
        {
            this.easing.putIfAbsent(round(tick), value);
        }

        void write(StringBuilder out)
        {
            for (Map.Entry<Float, StringBuilder> entry : this.lines.entrySet())
            {
                if (entry.getValue().length() == 0) continue;

                out.append("@tick ").append(format(entry.getKey())).append(" ").append(this.easing.getOrDefault(entry.getKey(), "linear")).append("\n");
                out.append(entry.getValue());
            }
        }

        private static float round(float tick)
        {
            return Math.round(tick * 100F) / 100F;
        }
    }

    private static final class Context
    {
        final boolean ranged;
        final float from;
        final float to;
        final List<String> unsupported = new ArrayList<>();
        final List<String> characters = new ArrayList<>();

        Context(boolean ranged, float in, float out)
        {
            this.ranged = ranged && in != out;
            this.from = this.ranged ? Math.min(in, out) : 0F;
            this.to = this.ranged ? Math.max(in, out) : Float.MAX_VALUE;
        }

        boolean inRange(float tick)
        {
            return tick >= this.from - 0.0001F && tick <= this.to + 0.0001F;
        }

        float rel(float tick)
        {
            return Math.max(0F, tick - this.from);
        }

        void unsupported(StringBuilder out, String text)
        {
            this.unsupported.add(text);
            out.append("// UNSUPPORTED: ").append(text.replace("\n", " ")).append("\n");
        }
    }

    public static Result export(Film film, Replay selected, boolean ranged, float rangeIn, float rangeOut)
    {
        if (film == null || selected == null)
        {
            throw new IllegalArgumentException("Open a film and select a replay first.");
        }

        Context context = new Context(ranged, rangeIn, rangeOut);
        List<Replay> others = new ArrayList<>();
        Map<Replay, String> labels = new HashMap<>();
        Set<String> used = new HashSet<>();
        StringBuilder notes = new StringBuilder();

        used.add(selected.label.get().trim().toLowerCase(Locale.ROOT));

        int index = 1;

        for (Replay replay : film.replays.getList())
        {
            if (replay == selected) continue;

            if (!replay.enabled.get())
            {
                context.unsupported(notes, "disabled replay '" + replay.getName() + "' skipped");
                continue;
            }

            String label = replay.label.get().trim();

            if (label.isEmpty() || label.contains("\"") || label.startsWith("#"))
            {
                label = "Actor" + index;
            }

            String unique = label;
            int suffix = 2;

            while (used.contains(unique.toLowerCase(Locale.ROOT))) unique = label + "_" + suffix++;

            used.add(unique.toLowerCase(Locale.ROOT));
            labels.put(replay, unique);
            others.add(replay);
            index++;
        }

        StringBuilder out = new StringBuilder();
        Blocks main = new Blocks();
        StringBuilder mainNotes = new StringBuilder();

        String selectedCharacter = saveCharacter(context, selected, selected.label.get(), mainNotes);
        if (selectedCharacter != null) main.at(0).append("char(\"").append(selectedCharacter).append("\")\n");

        double[] selectedStart = firstPosition(context, selected);
        main.at(0).append("pos(").append(format3(selectedStart[0])).append(", ").append(format3(selectedStart[1])).append(", ").append(format3(selectedStart[2])).append(")\n");

        for (Replay replay : others)
        {
            String character = saveCharacter(context, replay, labels.get(replay), mainNotes);
            double[] start = firstPosition(context, replay);

            main.at(0).append("spawnActor(\"").append(labels.get(replay)).append("\"")
                .append(character == null ? "" : ", \"" + CineCharacterRegistry.SPEC_PREFIX + character + "\"")
                .append(", ").append(format3(start[0])).append(", ").append(format3(start[1])).append(", ").append(format3(start[2]))
                .append(", ").append(format((float) start[3])).append(", true)\n");
        }

        writeActor(context, selected, main, mainNotes);
        int cameraClips = writeCamera(context, film, selected, main, mainNotes);

        out.append("// BBS CineBar Full Scene Export (v1)\n");
        out.append("// Actors: ").append(1 + others.size()).append(" (selected: ").append(selected.getName()).append(")")
            .append("; camera clips: ").append(cameraClips).append("\n");
        out.append("// Ticks are relative to tick ").append(format(context.from))
            .append(": put the playhead there before Apply. World coordinates (#camera=absolute).\n");
        if (context.ranged) out.append("// Range: In ").append(format(context.from)).append(" - Out ").append(format(context.to)).append("\n");
        out.append("#units=deg\n#mode=absolute\n#camera=absolute\n");
        out.append(notes);
        out.append("// ---- selected character (default) ----\n");
        out.append(mainNotes);
        main.write(out);

        for (Replay replay : others)
        {
            Blocks blocks = new Blocks();
            StringBuilder actorNotes = new StringBuilder();

            writeActor(context, replay, blocks, actorNotes);

            out.append("@actor ").append(labels.get(replay)).append("\n");
            out.append(actorNotes);

            if (blocks.lines.isEmpty())
            {
                out.append("// (no keyframes)\n");
            }
            else
            {
                blocks.write(out);
            }
        }

        return new Result(out.toString(), 1 + others.size(), cameraClips, context.unsupported.size(), List.copyOf(context.characters));
    }

    private static String saveCharacter(Context context, Replay replay, String label, StringBuilder notes)
    {
        Form form = replay.form.get();

        if (form == null)
        {
            context.unsupported(notes, "replay '" + replay.getName() + "' has no form");
            return null;
        }

        String base = CineCharacterRegistry.sanitize("scene_" + (label == null || label.isBlank() ? replay.getId() : label));

        if (base == null) base = "scene_actor";

        try
        {
            String name = CineCharacterRegistry.saveUnique(base, form);

            if (!context.characters.contains(name)) context.characters.add(name);

            return name;
        }
        catch (Exception e)
        {
            context.unsupported(notes, "form of '" + replay.getName() + "' could not be saved (" + e.getMessage() + ")");
            return null;
        }
    }

    private static double[] firstPosition(Context context, Replay replay)
    {
        float tick = context.from;

        return new double[] {
            replay.keyframes.x.interpolate(tick, 0D),
            replay.keyframes.y.interpolate(tick, 0D),
            replay.keyframes.z.interpolate(tick, 0D),
            replay.keyframes.yaw.interpolate(tick, 0D)
        };
    }

    private static void writeActor(Context context, Replay replay, Blocks blocks, StringBuilder notes)
    {
        writeMovement(context, replay, blocks);
        writePose(context, replay, blocks);
        writeItems(context, replay, blocks);
        writeProperties(context, replay, blocks, notes);
    }

    private static void writeMovement(Context context, Replay replay, Blocks blocks)
    {
        TreeSet<Float> ticks = new TreeSet<>();

        for (KeyframeChannel<Double> channel : List.of(replay.keyframes.x, replay.keyframes.y, replay.keyframes.z))
        {
            for (Keyframe<Double> keyframe : channel.getKeyframes())
            {
                if (context.inRange(keyframe.getTick())) ticks.add(keyframe.getTick());
            }
        }

        for (float tick : thin(ticks))
        {
            blocks.at(context.rel(tick)).append("pos(")
                .append(format3(replay.keyframes.x.interpolate(tick, 0D))).append(", ")
                .append(format3(replay.keyframes.y.interpolate(tick, 0D))).append(", ")
                .append(format3(replay.keyframes.z.interpolate(tick, 0D))).append(")\n");
        }

        TreeSet<Float> yaws = new TreeSet<>();

        for (Keyframe<Double> keyframe : replay.keyframes.yaw.getKeyframes())
        {
            if (context.inRange(keyframe.getTick())) yaws.add(keyframe.getTick());
        }

        for (float tick : thin(yaws))
        {
            float at = Math.max(0F, context.rel(tick) - 1F);

            blocks.at(at).append("turnTo(").append(format(replay.keyframes.yaw.interpolate(tick, 0D).floatValue())).append(", 1, \"linear\")\n");
        }
    }

    private static List<Float> thin(TreeSet<Float> ticks)
    {
        List<Float> list = new ArrayList<>(ticks);

        if (list.size() <= MAX_MOVE_POINTS) return list;

        List<Float> result = new ArrayList<>();
        double step = (list.size() - 1) / (double) (MAX_MOVE_POINTS - 1);

        for (int i = 0; i < MAX_MOVE_POINTS; i++) result.add(list.get((int) Math.round(i * step)));

        return result;
    }

    private static void writePose(Context context, Replay replay, Blocks blocks)
    {
        Form form = replay.form.get();

        if (form == null) return;

        String formPath = FormUtils.getPath(form);
        List<String> bones = new ArrayList<>(FormUtilsClient.getBones(form));
        TreeMap<Float, Pose> merged = new TreeMap<>();
        Map<Float, String> easings = new HashMap<>();

        for (Map.Entry<TrackId, KeyframeChannel> entry : replay.properties.tracks.entrySet())
        {
            TrackId id = entry.getKey();
            KeyframeChannel<?> channel = entry.getValue();

            if (channel == null || channel.isEmpty() || !formPath.equals(id.formPath())) continue;

            boolean poseTrack = id.is(TrackKind.PROPERTY) && (id.subject().equals("pose") || id.subject().startsWith("pose_overlay"));
            boolean boneTrack = id.is(TrackKind.BONE);

            if (!poseTrack && !boneTrack) continue;

            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                float tick = keyframe.getTick();

                if (!context.inRange(tick)) continue;

                Object value = keyframe.getValue();
                Pose target = merged.computeIfAbsent(tick, (k) -> new Pose());

                if (poseTrack && value instanceof Pose pose)
                {
                    for (Map.Entry<String, PoseTransform> bone : pose.transforms.entrySet()) mergeTransform(target.getOrCreate(bone.getKey()), bone.getValue());
                }
                else if (boneTrack && value instanceof Transform transform)
                {
                    mergeTransform(target.getOrCreate(id.subject()), transform);
                }
                else
                {
                    continue;
                }

                easings.putIfAbsent(tick, keyframe.getInterpolation().getInterp().getKey());
            }
        }

        for (Map.Entry<Float, Pose> entry : merged.entrySet())
        {
            float tick = context.rel(entry.getKey());
            String easing = easings.getOrDefault(entry.getKey(), "linear");

            blocks.ease(tick, CineEasingSpec.isValid(easing) ? easing : "linear");
            appendPose(blocks.at(tick), entry.getValue(), bones);
        }
    }

    private static void writeItems(Context context, Replay replay, Blocks blocks)
    {
        for (int slot = 0; slot < replay.keyframes.hotbar.size(); slot++)
        {
            for (Keyframe<net.minecraft.item.ItemStack> keyframe : replay.keyframes.hotbar.get(slot).getKeyframes())
            {
                if (context.inRange(keyframe.getTick())) appendItem(blocks.at(context.rel(keyframe.getTick())), keyframe.getValue(), String.valueOf(slot));
            }
        }

        for (Keyframe<net.minecraft.item.ItemStack> keyframe : replay.keyframes.offHand.getKeyframes())
        {
            if (context.inRange(keyframe.getTick())) appendItem(blocks.at(context.rel(keyframe.getTick())), keyframe.getValue(), "off");
        }
    }

    private static void appendItem(StringBuilder out, net.minecraft.item.ItemStack stack, String slot)
    {
        if (stack == null || stack.isEmpty()) out.append("hideItem(\"").append(slot).append("\")\n");
        else out.append("item(\"").append(net.minecraft.registry.Registries.ITEM.getId(stack.getItem())).append("\", \"").append(slot).append("\")\n");
    }

    private static void writeProperties(Context context, Replay replay, Blocks blocks, StringBuilder notes)
    {
        Form form = replay.form.get();
        String formPath = form == null ? "" : FormUtils.getPath(form);

        for (Map.Entry<TrackId, KeyframeChannel> entry : replay.properties.tracks.entrySet())
        {
            TrackId id = entry.getKey();
            KeyframeChannel<?> channel = entry.getValue();

            if (channel == null || channel.isEmpty() || id.is(TrackKind.BONE)) continue;
            if (id.is(TrackKind.PROPERTY) && (id.subject().equals("pose") || id.subject().startsWith("pose_overlay")) && formPath.equals(id.formPath())) continue;

            boolean root = formPath.equals(id.formPath()) && id.is(TrackKind.PROPERTY);
            int skipped = 0;

            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                if (!context.inRange(keyframe.getTick())) continue;

                Object value = keyframe.getValue();
                StringBuilder at = blocks.at(context.rel(keyframe.getTick()));

                if (root && id.subject().equals("visible") && value instanceof Boolean visible)
                {
                    at.append("actorVisible(").append(visible).append(")\n");
                }
                else if (root && id.subject().equals("transform") && value instanceof Transform transform && isUniformScaleOnly(transform))
                {
                    at.append("actorScale(").append(format3(transform.scale.x)).append(")\n");
                }
                else
                {
                    skipped++;
                }
            }

            if (skipped > 0)
            {
                context.unsupported(notes, "track '" + (id.formPath().isEmpty() ? "" : id.formPath() + "/") + id.subject() + "' of '" + replay.getName() + "' (" + skipped + " keyframe(s))");
            }
        }
    }

    private static boolean isUniformScaleOnly(Transform transform)
    {
        Vector3f s = transform.scale;

        return s.x > 0F && Math.abs(s.x - s.y) < 1.0E-4F && Math.abs(s.x - s.z) < 1.0E-4F
            && isNear(transform.translate, 0F) && isNear(transform.getEulerRotation(new Vector3f()), 0F);
    }

    private static int writeCamera(Context context, Film film, Replay selected, Blocks blocks, StringBuilder notes)
    {
        int count = 0;

        for (Clip clip : film.camera.get())
        {
            int tick = clip.tick.get();

            if (!context.inRange(tick)) continue;

            int duration = clip.duration.get();
            float rel = context.rel(tick);

            double base = selected.keyframes.yaw.interpolate((float) tick, 0D);
            StringBuilder at = blocks.at(rel);
            String type = clipType(clip);

            if (!clip.enabled.get())
            {
                context.unsupported(notes, "disabled camera clip '" + type + "' at tick " + tick);
                continue;
            }

            if (clip instanceof DollyClip dolly)
            {
                Position p = dolly.position.get();

                at.append("camDolly(").append(duration).append(", ").append(format(dolly.distance.get())).append(", ")
                    .append(format((float) (dolly.yaw.get() - base))).append(", ").append(format(dolly.pitch.get())).append(", ")
                    .append(point(p.point)).append(", ").append(format((float) (p.angle.yaw - base))).append(", ").append(format(p.angle.pitch)).append(")\n");
            }
            else if (clip instanceof IdleClip idle)
            {
                Position p = idle.position.get();

                at.append("camera(\"idle\", ").append(duration).append(", ").append(point(p.point)).append(", ")
                    .append(format((float) (p.angle.yaw - base))).append(", ").append(format(p.angle.pitch)).append(")\n");

                if (Math.abs(p.angle.fov - 70F) > 0.01F || Math.abs(p.angle.roll) > 0.01F)
                {
                    context.unsupported(at, "idle camera fov/roll (" + format(p.angle.fov) + "/" + format(p.angle.roll) + ") at tick " + tick);
                }
            }
            else if (clip instanceof OrbitClip orbit)
            {
                Point offset = orbit.offset.get();

                at.append("camOrbit(").append(duration).append(", ").append(format(orbit.distance.get())).append(", ")
                    .append(format((float) (orbit.yaw.get() - base))).append(", ").append(format(-orbit.pitch.get())).append(", ")
                    .append(format((float) offset.x)).append(", ").append(format((float) offset.y)).append(", ").append(format((float) offset.z)).append(")\n");

                if (!orbit.selector.get().isEmpty() && !orbit.selector.get().equals(selected.getId()))
                {
                    context.unsupported(at, "orbit at tick " + tick + " targeted another actor; it will orbit the selected one");
                }
            }
            else if (clip instanceof PathClip path)
            {
                if (path.points.size() < 2)
                {
                    context.unsupported(at, "camera path with " + path.points.size() + " point(s) at tick " + tick);
                    continue;
                }

                at.append("camPath(").append(duration);

                for (int i = 0; i < path.points.size(); i++)
                {
                    Position p = path.points.get(i);

                    at.append(", ").append(point(p.point)).append(", ").append(format((float) (p.angle.yaw - base))).append(", ").append(format(p.angle.pitch));
                }

                String easing = path.interpolationPoint.getInterp().getKey();

                at.append(", \"").append(CineEasingSpec.isValid(easing) ? easing : "sine_inout").append("\")\n");
            }
            else if (clip instanceof KeyframeClip keyframe)
            {
                if (!keyframe.x.isEmpty() || !keyframe.yaw.isEmpty())
                {
                    int samples = Math.max(2, Math.min(30, duration / 10 + 1));

                    at.append("camPath(").append(duration);

                    for (int i = 0; i < samples; i++)
                    {
                        float t = duration * i / (float) (samples - 1);

                        at.append(", ").append(format3(keyframe.x.interpolate(t, 0D))).append(", ").append(format3(keyframe.y.interpolate(t, 0D)))
                            .append(", ").append(format3(keyframe.z.interpolate(t, 0D))).append(", ")
                            .append(format((float) (keyframe.yaw.interpolate(t, 0D) - base)))
                            .append(", ").append(format(keyframe.pitch.interpolate(t, 0D).floatValue()));
                    }

                    at.append(", \"linear\")\n");
                }

                if (!keyframe.fov.isEmpty())
                {
                    at.append("camFov(").append(duration).append(", ").append(format(keyframe.fov.interpolate(0F, 70D).floatValue())).append(")\n");
                }

                if (keyframe.x.isEmpty() && keyframe.yaw.isEmpty() && keyframe.fov.isEmpty())
                {
                    context.unsupported(at, "empty keyframe camera clip at tick " + tick);
                    continue;
                }

                if (!keyframe.roll.isEmpty() || !keyframe.distance.isEmpty() || keyframe.additive.get())
                {
                    context.unsupported(at, "keyframe camera roll/distance/additive at tick " + tick);
                }
            }
            else
            {
                context.unsupported(at, "camera clip '" + type + "' at tick " + tick + " (" + duration + " ticks)"
                    + (clip.title.get().isEmpty() ? "" : " \"" + clip.title.get() + "\""));
                continue;
            }

            count++;
        }

        return count;
    }

    private static String clipType(Clip clip)
    {
        try
        {
            Link type = BBSMod.getFactoryCameraClips().getTypeSilent(clip);

            return type == null ? clip.getClass().getSimpleName() : type.toString();
        }
        catch (RuntimeException e)
        {
            return clip.getClass().getSimpleName();
        }
    }

    private static String point(Point point)
    {
        return format3(point.x) + ", " + format3(point.y) + ", " + format3(point.z);
    }

    private static void mergeTransform(PoseTransform target, Transform source)
    {
        Vector3f rotate = source.getEulerRotation(new Vector3f());

        target.setModeEuler();
        target.rotate.add(rotate);
        target.translate.add(source.translate);
        target.scale.mul(source.scale);
    }

    private static void appendPose(StringBuilder out, Pose pose, List<String> bones)
    {
        List<String> order = new ArrayList<>();

        for (String bone : bones)
        {
            if (pose.transforms.containsKey(bone)) order.add(bone);
        }

        List<String> rest = new ArrayList<>(pose.transforms.keySet());

        rest.removeAll(order);
        rest.sort(String::compareTo);
        order.addAll(rest);

        for (String bone : order)
        {
            PoseTransform transform = pose.transforms.get(bone);

            if (transform == null) continue;

            Vector3f rotate = transform.getEulerRotation(new Vector3f());
            String name = bone.replace("\\", "\\\\").replace("\"", "\\\"");

            if (!isNear(rotate, 0F))
            {
                out.append("animate(\"").append(name).append("\", ")
                    .append(format((float) Math.toDegrees(rotate.x))).append(", ")
                    .append(format((float) Math.toDegrees(rotate.y))).append(", ")
                    .append(format((float) Math.toDegrees(rotate.z))).append(")\n");
            }

            if (!isNear(transform.translate, 0F))
            {
                out.append("animatePos(\"").append(name).append("\", ")
                    .append(format(transform.translate.x)).append(", ")
                    .append(format(transform.translate.y)).append(", ")
                    .append(format(transform.translate.z)).append(")\n");
            }

            if (!isNear(transform.scale, 1F))
            {
                out.append("animateScale(\"").append(name).append("\", ")
                    .append(format(transform.scale.x)).append(", ")
                    .append(format(transform.scale.y)).append(", ")
                    .append(format(transform.scale.z)).append(")\n");
            }
        }
    }

    private static boolean isNear(Vector3f vector, float value)
    {
        return Math.abs(vector.x - value) < 1.0E-4F && Math.abs(vector.y - value) < 1.0E-4F && Math.abs(vector.z - value) < 1.0E-4F;
    }

    static String format(float value)
    {
        String text = String.format(Locale.ROOT, "%.2f", value);

        return text.equals("-0.00") ? "0.00" : text;
    }

    static String format3(double value)
    {
        String text = String.format(Locale.ROOT, "%.3f", value);

        return text.equals("-0.000") ? "0.000" : text;
    }
}
