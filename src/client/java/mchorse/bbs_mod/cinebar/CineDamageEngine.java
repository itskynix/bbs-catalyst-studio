package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.camera.clips.fx.ScreenShakeClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.registry.Registries;

import java.util.List;
import java.util.Locale;

public final class CineDamageEngine
{
    public static final List<String> DAMAGE_TYPES = List.of("hit", "heavy", "crush", "explosion", "fire", "freeze", "poison", "knockout");

    private static final String FALLBACK_SOUND = "minecraft:entity.player.hurt";

    private CineDamageEngine()
    {}

    public static boolean isValidType(String type)
    {
        return type != null && DAMAGE_TYPES.contains(type.trim().toLowerCase(Locale.ROOT));
    }

    public static void applyDamage(Film film, Replay replay, float tick, double amount, String type, double knockback, String dir, double shake, boolean sound)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("Select a replay before applying damage.");
        }

        String damageType = type == null || type.isBlank() ? "hit" : type.trim().toLowerCase(Locale.ROOT);

        if (!isValidType(damageType))
        {
            throw new IllegalArgumentException("Unknown damage type '" + type + "'. Use: " + String.join(", ", DAMAGE_TYPES) + ".");
        }

        double power = clamp(amount <= 0D ? 1D : amount, 0.1D, 10D);
        float at = Math.max(0F, tick);
        int duration = duration(damageType, power);

        applyHurtFlash(replay, at, Math.max(2, duration / 2), flashColor(damageType));

        applyReaction(replay, at, damageType, power, duration);

        double distance = knockback > 0D ? knockback : defaultKnockback(damageType) * power;
        double[] delta = direction(replay, at, damageType, dir, distance);

        if (delta != null && (Math.abs(delta[0]) + Math.abs(delta[1]) + Math.abs(delta[2])) > 0.001D)
        {
            applyKnockback(replay, at + 1F, delta[0], delta[1], delta[2],
                Math.max(3, duration / 2), CineEasingSpec.of(Interpolations.CUBIC_OUT));
        }

        if (shake > 0D && film != null)
        {
            cameraShake(film, at, Math.min(2D, shake * (0.5D + power * 0.1D)), duration);
        }

        if (sound)
        {
            emit(replay, at, damageType, power);
        }
    }

    public static void applyHurtFlash(Replay replay, float tick, int duration, String hexColor)
    {
        if (replay == null) return;

        Form form = replay.form.get();

        if (form == null) return;

        KeyframeChannel channel;

        try
        {
            channel = replay.properties.getOrCreate(form, TrackId.property(FormUtils.getPath(form), "color_overlay"));
        }
        catch (RuntimeException exception)
        {
            return;
        }

        if (channel == null) return;

        Color color = parseColor(hexColor);
        Color clear = new Color(color.r, color.g, color.b, 0F);
        int span = Math.max(1, duration);
        float start = Math.max(0F, tick);
        @SuppressWarnings("unchecked")
        KeyframeChannel<Color> colors = (KeyframeChannel<Color>) channel;

        BaseValue.edit(replay, (v) ->
        {
            insert(colors, start, color, CineEasingSpec.of(Interpolations.LINEAR));
            insert(colors, start + span, clear, CineEasingSpec.of(Interpolations.SINE_OUT));
        });
    }

    public static void applyKnockback(Replay replay, float tick, double dx, double dy, double dz, int duration, CineEasingSpec easing)
    {
        if (replay == null) return;

        CineEasingSpec spec = easing == null ? CineEasingSpec.of(Interpolations.CUBIC_OUT) : easing;
        int span = Math.max(1, duration);
        float start = Math.max(0F, tick);
        double[] p = CineMovementEngine.position(replay, start);
        double endX = p[0] + dx;
        double endY = p[1] + dy;
        double endZ = p[2] + dz;

        BaseValue.edit(replay, (v) ->
        {
            insert(replay.keyframes.x, start, p[0], spec);
            insert(replay.keyframes.y, start, p[1], spec);
            insert(replay.keyframes.z, start, p[2], spec);

            insert(replay.keyframes.x, start + span, endX, spec);
            insert(replay.keyframes.y, start + span, endY, spec);
            insert(replay.keyframes.z, start + span, endZ, spec);

            if (dy > 0.05D)
            {
                double ground = CineWorldScanner.groundY(endX, endZ, endY);

                if (endY > ground + 0.01D)
                {
                    insert(replay.keyframes.y, start + span + 8F, ground, CineEasingSpec.of(Interpolations.SINE_IN));
                }
            }
        });
    }

    private static void applyReaction(Replay replay, float tick, String type, double power, int duration)
    {
        KeyframeChannel<Pose> channel;

        try
        {
            channel = CineMovementEngine.poseChannel(replay, true);
        }
        catch (RuntimeException exception)
        {
            return;
        }

        if (channel == null) return;

        float peak = tick + Math.max(1F, duration / 3F);
        float end = tick + duration;
        Pose reaction = reactionPose(type, power);

        BaseValue.edit(replay, (v) ->
        {
            insertPose(channel, tick, new Pose(), CineEasingSpec.of(Interpolations.LINEAR));
            insertPose(channel, peak, reaction, CineEasingSpec.of(Interpolations.CUBIC_OUT));
            insertPose(channel, end, new Pose(), CineEasingSpec.of(Interpolations.SINE_INOUT));
        });
    }

    private static Pose reactionPose(String type, double power)
    {
        Pose pose = new Pose();
        float p = (float) Math.min(2D, power);

        switch (type)
        {
            case "hit" ->
            {
                rot(pose, "body", 10 * p, 0, 0);
                rot(pose, "head", -8 * p, 0, 0);
                rot(pose, "right_arm", 8 * p, 0, 0);
                rot(pose, "left_arm", 6 * p, 0, 0);
            }
            case "heavy" ->
            {
                rot(pose, "body", 24 * p, 0, 0);
                rot(pose, "head", -20 * p, 0, 0);
                rot(pose, "right_arm", 24 * p, 0, 0);
                rot(pose, "left_arm", 18 * p, 0, 0);
                rot(pose, "right_leg", 10 * p, 0, 0);
            }
            case "crush" ->
            {
                pose.getOrCreate("anchor").scale.set(1.3F, 0.62F, 1.3F);
                pose.getOrCreate("anchor").translate.set(0F, -4F, 0F);
                rot(pose, "body", 6 * p, 0, 0);
                rot(pose, "head", 8 * p, 0, 0);
            }
            case "explosion" ->
            {
                rot(pose, "body", -22 * p, 0, 0);
                rot(pose, "head", -26 * p, 0, 0);
                rot(pose, "right_arm", -55 * p, 0, 25);
                rot(pose, "left_arm", -55 * p, 0, -25);
                pose.getOrCreate("anchor").translate.set(0F, 3F, 0F);
            }
            case "fire" ->
            {
                rot(pose, "body", 8 * p, 0, 0);
                rot(pose, "head", 10 * p, 0, 0);
                rot(pose, "right_arm", -35 * p, 0, 10);
                rot(pose, "left_arm", -35 * p, 0, -10);
            }
            case "freeze" ->
            {
                rot(pose, "body", 4 * p, 0, 0);
                rot(pose, "head", -5 * p, 0, 0);
                rot(pose, "right_arm", 22 * p, 0, 0);
                rot(pose, "left_arm", 22 * p, 0, 0);
            }
            case "poison" ->
            {
                rot(pose, "body", 0, 0, 8 * p);
                rot(pose, "head", 8 * p, 0, 10 * p);
                rot(pose, "right_arm", 12 * p, 0, 0);
                rot(pose, "left_arm", 12 * p, 0, 0);
            }
            case "knockout" ->
            {
                rot(pose, "anchor", -90, 0, 0);
                pose.getOrCreate("anchor").translate.set(0F, -10F, 0F);
                rot(pose, "head", 10, 0, 0);
                rot(pose, "right_arm", 20, 0, 15);
                rot(pose, "left_arm", 20, 0, -15);
            }
            default ->
            {
                rot(pose, "body", 10, 0, 0);
            }
        }

        return pose;
    }

    private static void cameraShake(Film film, float tick, double intensity, int duration)
    {
        try
        {
            ScreenShakeClip shake = new ScreenShakeClip();
            int span = Math.max(4, duration);

            shake.tick.set(Math.max(0, Math.round(tick)));
            shake.duration.set(span);
            shake.frequency.channel.insert(0F, 14D);
            shake.amplitude.channel.insert(0F, clamp(intensity, 0D, 2D));
            shake.amplitude.channel.insert(span, 0D);

            BaseValue.edit(film, (v) ->
            {
                shake.layer.set(film.camera.findFreeLayer(shake));
                film.camera.addClip(shake);
            });
        }
        catch (Throwable ignored)
        {
        }
    }

    private static void emit(Replay replay, float tick, String type, double power)
    {
        try
        {
            String sound = soundId(type);
            int count = (int) Math.round(clamp(8D + power * 4D, 4D, 40D));

            CineWorldActions.command(replay, tick, "playsound " + sound + " master @a ~ ~1 ~ 0.8 1");
            CineWorldActions.command(replay, tick, "particle minecraft:" + particleId(type) + " ~ ~1 ~ 0.3 0.4 0.3 0.05 " + count);
        }
        catch (Throwable ignored)
        {
        }
    }

    private static String soundId(String type)
    {
        String id = switch (type)
        {
            case "heavy" -> "minecraft:entity.player.attack.crit";
            case "crush" -> "minecraft:block.stone.break";
            case "explosion" -> "minecraft:entity.generic.explode";
            case "fire" -> "minecraft:entity.blaze.hurt";
            case "freeze" -> "minecraft:block.glass.break";
            case "poison" -> "minecraft:entity.witch.hurt";
            case "knockout" -> "minecraft:entity.player.hurt";
            default -> FALLBACK_SOUND;
        };

        try
        {
            return Registries.SOUND_EVENT.containsId(Ids.of(id)) ? id : FALLBACK_SOUND;
        }
        catch (Throwable ignored)
        {
            return FALLBACK_SOUND;
        }
    }

    private static String particleId(String type)
    {
        return switch (type)
        {
            case "explosion" -> "explosion";
            case "fire" -> "flame";
            case "freeze" -> "snowflake";
            default -> "crit";
        };
    }

    private static double[] direction(Replay replay, float tick, String type, String dir, double magnitude)
    {
        String value = dir == null || dir.isBlank() ? "back" : dir.trim().toLowerCase(Locale.ROOT);
        double[] raw = parseVector(value);

        if (raw != null)
        {
            if (magnitude <= 0D)
            {
                return raw;
            }

            double length = Math.sqrt(raw[0] * raw[0] + raw[1] * raw[1] + raw[2] * raw[2]);

            if (length < 1.0E-4D)
            {
                return new double[] {0D, 0D, 0D};
            }

            return new double[] {raw[0] / length * magnitude, raw[1] / length * magnitude, raw[2] / length * magnitude};
        }

        double yaw = Math.toRadians(CineMovementEngine.position(replay, tick)[3]);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);

        double[] unit = switch (value)
        {
            case "forward", "ileri" -> new double[] {fx, 0D, fz};
            case "left", "sol" -> new double[] {-rx, 0D, -rz};
            case "right", "sag", "sağ" -> new double[] {rx, 0D, rz};
            case "up", "yukari", "yukarı" -> new double[] {0D, 1D, 0D};
            case "down", "asagi", "aşağı" -> new double[] {0D, -1D, 0D};
            default -> new double[] {-fx, 0D, -fz};
        };

        double[] delta = {unit[0] * magnitude, unit[1] * magnitude, unit[2] * magnitude};

        if (type.equals("explosion") && delta[1] == 0D)
        {
            delta[1] = magnitude * 0.45D;
        }

        return delta;
    }

    private static double[] parseVector(String value)
    {
        String[] parts = value.split("[,\\s]+");

        if (parts.length != 3) return null;

        try
        {
            return new double[] {Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2])};
        }
        catch (NumberFormatException exception)
        {
            return null;
        }
    }

    private static int duration(String type, double power)
    {
        int base = switch (type)
        {
            case "hit" -> 8;
            case "heavy" -> 14;
            case "crush" -> 16;
            case "explosion" -> 20;
            case "fire" -> 12;
            case "freeze" -> 14;
            case "poison" -> 16;
            case "knockout" -> 24;
            default -> 8;
        };

        return Math.max(4, (int) Math.round(base * (0.75D + Math.min(power, 4D) * 0.15D)));
    }

    private static double defaultKnockback(String type)
    {
        return switch (type)
        {
            case "hit" -> 0.6D;
            case "heavy" -> 1.5D;
            case "crush" -> 0.4D;
            case "explosion" -> 2.5D;
            case "fire" -> 0.8D;
            case "freeze" -> 0.3D;
            case "poison" -> 0.2D;
            case "knockout" -> 1.2D;
            default -> 0.6D;
        };
    }

    private static String flashColor(String type)
    {
        return switch (type)
        {
            case "heavy" -> "#ff1a1a";
            case "crush" -> "#d43b3b";
            case "explosion" -> "#ff8c1a";
            case "fire" -> "#ff5a00";
            case "freeze" -> "#36a8ff";
            case "poison" -> "#59d13a";
            case "knockout" -> "#8a1010";
            default -> "#ff3b30";
        };
    }

    private static Color parseColor(String hex)
    {
        String value = hex == null ? "" : hex.trim();

        if (value.startsWith("#")) value = value.substring(1);
        if (value.startsWith("0x") || value.startsWith("0X")) value = value.substring(2);

        try
        {
            if (value.length() == 8)
            {
                return new Color().set((int) Long.parseLong(value, 16), true);
            }

            if (value.length() == 6)
            {
                Color color = new Color().set((int) Long.parseLong(value, 16), false);

                color.a = 0.85F;

                return color;
            }
        }
        catch (NumberFormatException ignored)
        {}

        return new Color(1F, 0.23F, 0.19F, 0.85F);
    }

    private static void rot(Pose pose, String bone, float x, float y, float z)
    {
        pose.getOrCreate(bone).rotate.set((float) Math.toRadians(x), (float) Math.toRadians(y), (float) Math.toRadians(z));
    }

    private static void insertPose(KeyframeChannel<Pose> channel, float tick, Pose pose, CineEasingSpec spec)
    {
        int index = channel.insert(tick, pose);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            spec.applyTo(channel.get(index));
        }
    }

    private static void insert(KeyframeChannel<Double> channel, float tick, double value, CineEasingSpec spec)
    {
        int index = channel.insert(tick, value);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            spec.applyTo(channel.get(index));
        }
    }

    private static void insert(KeyframeChannel<Color> channel, float tick, Color value, CineEasingSpec spec)
    {
        int index = channel.insert(tick, value);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            Keyframe<Color> keyframe = channel.get(index);

            spec.applyTo(keyframe);
        }
    }

    private static double clamp(double value, double min, double max)
    {
        return Math.max(min, Math.min(max, value));
    }
}
