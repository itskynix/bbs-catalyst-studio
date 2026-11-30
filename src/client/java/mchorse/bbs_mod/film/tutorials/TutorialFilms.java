package mchorse.bbs_mod.film.tutorials;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.clips.fx.ColorGradeClip;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.camera.clips.fx.GrainClip;
import mchorse.bbs_mod.camera.clips.fx.LensDistortionClip;
import mchorse.bbs_mod.camera.clips.fx.LetterboxClip;
import mchorse.bbs_mod.camera.clips.fx.ScreenShakeClip;
import mchorse.bbs_mod.camera.clips.fx.VignetteClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.FovPunchClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.ui.film.replays.ReplayBatchProcessor;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.physics.actions.ImpulseActionClip;
import mchorse.bbs_mod.physics.collision.CollisionSlot;
import mchorse.bbs_mod.physics.collision.FormCollision;
import mchorse.bbs_mod.physics.collision.FormCollisions;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.forms.PhysicsType;
import mchorse.bbs_mod.physics.ragdoll.ActiveKnob;
import mchorse.bbs_mod.physics.ragdoll.ActiveRagdolls;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TutorialFilms
{
    public static final String PREFIX = "bbs_tutorial:";

    public record Tutorial(String key, Icon icon, Builder builder)
    {
        public String id()
        {
            return PREFIX + this.key;
        }

        public IKey title()
        {
            return L10n.lang("bbs.ui.film.tutorials." + this.key + ".title");
        }

        public IKey description()
        {
            return L10n.lang("bbs.ui.film.tutorials." + this.key + ".description");
        }
    }

    public interface Builder
    {
        void build(Film film, int x, int y, int z);
    }

    private static final List<Tutorial> ALL = new ArrayList<>();

    private static ReplayBatchProcessor.GroundProvider ground;

    static
    {
        register("physics", Icons.PHYSICS, TutorialFilms::physics);
        register("effects", Icons.SPARKLES, TutorialFilms::effects);
        register("cameras", Icons.CAMERA, TutorialFilms::cameras);
    }

    private TutorialFilms()
    {}

    public static void register(String key, Icon icon, Builder builder)
    {
        ALL.removeIf((tutorial) -> tutorial.key.equals(key));
        ALL.add(new Tutorial(key, icon, builder));
    }

    public static List<Tutorial> all()
    {
        return Collections.unmodifiableList(ALL);
    }

    public static boolean isTutorial(String id)
    {
        return id != null && id.startsWith(PREFIX);
    }

    public static Tutorial get(String id)
    {
        for (Tutorial tutorial : ALL)
        {
            if (tutorial.id().equals(id))
            {
                return tutorial;
            }
        }

        return null;
    }

    public static Film build(String id, int x, int y, int z)
    {
        return build(id, x, y, z, null);
    }

    public static Film build(String id, int x, int y, int z, ReplayBatchProcessor.GroundProvider ground)
    {
        TutorialFilms.ground = ground;

        try
        {
            return buildOn(id, x, y, z);
        }
        finally
        {
            TutorialFilms.ground = null;
        }
    }

    private static Film buildOn(String id, int x, int y, int z)
    {
        Tutorial tutorial = get(id);

        if (tutorial == null)
        {
            return null;
        }

        Film film = new Film();

        film.setId(id);
        film.description.set(tutorial.description().get());
        tutorial.builder.build(film, x, y, z);

        return film;
    }

    private static void physics(Film film, int x, int y, int z)
    {
        int duration = 260;

        idle(film, duration, x + 0.5, y + 2.4, z - 4.5, 180F, 14F, 70F);

        Replay left = actor(film, "a0000001", key("physics.left"), x - 4.5, y, z + 3.5, -90F);

        walk(left, 0, 32, x - 4.5, z + 3.5, x - 1.5, z + 3.5);
        turn(left, 32, 38, -90F, 180F);

        Replay right = actor(film, "a0000002", key("physics.right"), x + 2.5, y, z + 3.5, 180F);

        activeRagdoll(left, 0.8F, 50F, 0.6F);
        activeRagdoll(right, 0.6F, 40F, 0.5F);

        double leftY = standing(left);
        double rightY = standing(right);

        impulse(left, 40, x - 2.5, leftY + 1.2, z + 3.5, false, 1F, 0F, 0F, 4F, 2F);
        impulse(right, 70, x + 2.0, rightY + 0.3, z + 3.5, false, 0.35F, 1F, 0F, 9F, 2.5F);

        subtitle(film, 0, 70, key("physics.step1"), 1);
        subtitle(film, 70, 90, key("physics.step2"), 1);
        subtitle(film, 160, duration - 160, key("physics.step3"), 1);
    }

    private static void effects(Film film, int x, int y, int z)
    {
        int step = 40;
        String[] names = {"effects.color_grade", "effects.vignette", "effects.letterbox", "effects.grain", "effects.shake", "effects.lens"};
        int duration = step * names.length;

        idle(film, duration, x + 0.5, y + 1.9, z - 2.5, 180F, 8F, 60F);

        Replay actor = actor(film, "a0000001", key("effects.actor"), x - 1.5, y, z + 2.5, -90F);

        for (int i = 0; i < 4; i++)
        {
            boolean out = i % 2 == 0;
            int from = i * 60;

            walk(actor, from, from + 56, out ? x - 1.5 : x + 2.5, z + 2.5, out ? x + 2.5 : x - 1.5, z + 2.5);
            turn(actor, from + 56, from + 60, out ? -90F : 90F, out ? 90F : -90F);
        }

        ColorGradeClip grade = new ColorGradeClip();

        grade.overlayColor.set(0x3a5f9a);
        ramp(grade.overlayAlpha, step, 0D, 0.18D);
        ramp(grade.saturation, step, 1D, 0.45D);
        ramp(grade.contrast, step, 1D, 1.2D);

        VignetteClip vignette = new VignetteClip();

        ramp(vignette.intensity, step, 0D, 0.85D);
        ramp(vignette.radius, step, 0.75D, 0.6D);

        LetterboxClip letterbox = new LetterboxClip();

        GrainClip grain = new GrainClip();

        ramp(grain.strength, step, 0D, 0.6D);
        ramp(grain.size, step, 1D, 1.5D);

        ScreenShakeClip shake = new ScreenShakeClip();

        ramp(shake.amplitude, step, 0D, 0.7D);
        ramp(shake.frequency, step, 12D, 16D);

        LensDistortionClip lens = new LensDistortionClip();

        ramp(lens.distortion, step, 0D, 0.35D);
        ramp(lens.chromaticAberration, step, 0D, 0.5D);

        FxClip[] effects = {grade, vignette, letterbox, grain, shake, lens};

        for (int i = 0; i < effects.length; i++)
        {
            effects[i].title.set(key(names[i] + "_title"));
            place(film, effects[i], i * step, step, 1 + i);
            subtitle(film, i * step, step, key(names[i]), effects.length + 1);
        }
    }

    private static void cameras(Film film, int x, int y, int z)
    {
        int step = 60;
        int duration = step * 4;
        double ax = x + 0.5;
        double az = z + 3.5;

        Replay actor = actor(film, "a0000001", key("cameras.actor"), ax, y, az + 2, 180F);

        walk(actor, 0, duration, ax, az + 2, ax, az - 1);

        double ay = standing(actor);

        idle(film, duration, ax, ay + 1.7, az - 5, 180F, 4F, 60F);

        DollyClip dolly = new DollyClip();

        dolly.title.set(key("cameras.dolly_title"));
        dolly.position.set(new Position((float) ax, (float) (ay + 1.7), (float) (az - 7), 180F, 4F, 0F, 60F));
        dolly.distance.set(4F);
        place(film, dolly, 0, step, 1);

        OrbitClip orbit = new OrbitClip();

        orbit.title.set(key("cameras.orbit_title"));
        orbit.selector.set(actor.getId());
        orbit.distance.set(4F);
        orbit.yaw.set(60F);
        orbit.pitch.set(15F);
        place(film, orbit, step, step, 2);

        DollyZoomClip zoom = new DollyZoomClip();

        zoom.title.set(key("cameras.dolly_zoom_title"));
        zoom.focus.set(5F);
        place(film, zoom, step * 2, step, 3);

        FovPunchClip punch = new FovPunchClip();

        punch.title.set(key("cameras.fov_punch_title"));
        punch.intensity.set(14F);
        punch.punchDuration.set(12F);
        place(film, punch, step * 3 + 10, step - 10, 4);

        subtitle(film, 0, step, key("cameras.dolly"), 5);
        subtitle(film, step, step, key("cameras.orbit"), 5);
        subtitle(film, step * 2, step, key("cameras.dolly_zoom"), 5);
        subtitle(film, step * 3, step, key("cameras.fov_punch"), 5);
    }

    private static final float SUBTITLE_SCALE = 4F;

    private static String key(String id)
    {
        return L10n.lang("bbs.ui.film.tutorials." + id).get();
    }

    private static void idle(Film film, int duration, double x, double y, double z, float yaw, float pitch, float fov)
    {
        IdleClip idle = new IdleClip();

        idle.title.set(key("base_shot"));
        idle.position.set(new Position((float) x, (float) y, (float) z, yaw, pitch, 0F, fov));
        place(film, idle, 0, duration, 0);
    }

    private static void place(Film film, CameraClip clip, int tick, int duration, int layer)
    {
        clip.tick.set(tick);
        clip.duration.set(duration);
        clip.layer.set(layer);
        film.camera.addClip(clip);
    }

    private static void subtitle(Film film, int tick, int duration, String text, int layer)
    {
        SubtitleClip subtitle = new SubtitleClip();
        Placement placement = new Placement(SUBTITLE_SCALE);

        placement.windowX = 0.5F;
        placement.windowY = 0.94F;
        placement.anchorX = 0.5F;
        placement.anchorY = 1F;
        subtitle.placement.set(placement);
        subtitle.title.set(text);
        subtitle.fontSize.set(9);
        subtitle.background.set(0x99000000);
        subtitle.backgroundOffset.set(3F);
        subtitle.maxWidth.set(360);
        place(film, subtitle, tick, duration, layer);
    }

    private static void ramp(FxClip.Channel channel, int length, double rest, double value)
    {
        int ease = Math.max(1, Math.min(8, length / 4));

        channel.channel.insert(0F, rest);
        channel.channel.insert(ease, value);
        channel.channel.insert(length - ease, value);
        channel.channel.insert(length, rest);
    }

    private static Replay actor(Film film, String id, String label, double x, double y, double z, float yaw)
    {
        Replay replay = new Replay(id);
        ModelForm form = new ModelForm();

        form.model.set("player/steve");
        replay.form.set(form);
        replay.label.set(label);
        replay.keyframes.x.insert(0F, x);
        replay.keyframes.y.insert(0F, y);
        replay.keyframes.z.insert(0F, z);
        replay.keyframes.yaw.insert(0F, (double) yaw);
        replay.keyframes.headYaw.insert(0F, (double) yaw);
        replay.keyframes.bodyYaw.insert(0F, (double) yaw);
        film.replays.add(replay);

        if (ground != null)
        {
            ReplayBatchProcessor.NormalParams params = new ReplayBatchProcessor.NormalParams();

            params.groundProvider = ground;
            ReplayBatchProcessor.applyNormal(List.of(new ReplayBatchProcessor.VisibleReplay(replay, 0, 0)), List.of("y"), ReplayBatchProcessor.Operation.FIT_HEIGHT, params);
        }

        return replay;
    }

    private static double standing(Replay replay)
    {
        return replay.keyframes.y.interpolate(0F);
    }

    private static void walk(Replay replay, int from, int to, double x1, double z1, double x2, double z2)
    {
        double yaw = Math.toDegrees(Math.atan2(-(x2 - x1), z2 - z1));

        replay.keyframes.x.insert(from, x1);
        replay.keyframes.z.insert(from, z1);
        replay.keyframes.x.insert(to, x2);
        replay.keyframes.z.insert(to, z2);
        replay.keyframes.yaw.insert(from, yaw);
        replay.keyframes.headYaw.insert(from, yaw);
        replay.keyframes.bodyYaw.insert(from, yaw);
    }

    private static void turn(Replay replay, int from, int to, float yaw1, float yaw2)
    {
        replay.keyframes.yaw.insert(from, (double) yaw1);
        replay.keyframes.headYaw.insert(from, (double) yaw1);
        replay.keyframes.bodyYaw.insert(from, (double) yaw1);
        replay.keyframes.yaw.insert(to, (double) yaw2);
        replay.keyframes.headYaw.insert(to, (double) yaw2);
        replay.keyframes.bodyYaw.insert(to, (double) yaw2);
    }

    private static void activeRagdoll(Replay replay, float balance, float fallAngle, float recovery)
    {
        if (!(replay.form.get() instanceof ModelForm form))
        {
            return;
        }

        FormCollision collision = FormCollision.EMPTY;

        for (String bone : new String[] {"head", "torso", "left_arm", "right_arm", "left_leg", "right_leg"})
        {
            collision = collision.with(bone, CollisionSlot.AUTO);
        }

        FormCollisions.set(form, collision);
        PhysicsForms.setType(form, PhysicsType.RAGDOLL);
        PhysicsForms.setAuthority(form, 1F);
        ActiveRagdolls.set(form, ActiveKnob.STRENGTH, 1F);
        ActiveRagdolls.set(form, ActiveKnob.BALANCE, balance);
        ActiveRagdolls.set(form, ActiveKnob.FALL_ANGLE, fallAngle);
        ActiveRagdolls.set(form, ActiveKnob.RECOVERY, recovery);
        ActiveRagdolls.set(form, ActiveKnob.REFLEX, 0.8F);
        ActiveRagdolls.set(form, ActiveKnob.IMPACT, 0.8F);
    }

    private static void impulse(Replay replay, int tick, double x, double y, double z, boolean radial, float dx, float dy, float dz, float strength, float radius)
    {
        ImpulseActionClip clip = new ImpulseActionClip();

        clip.tick.set(tick);
        clip.duration.set(1);
        clip.onlyThisReplay.set(true);
        clip.point.get().set(x, y, z);
        clip.radial.set(radial);
        clip.direction.get().set(dx, dy, dz);
        clip.strength.set(strength);
        clip.radius.set(radius);
        replay.actions.addClip(clip);
    }
}
