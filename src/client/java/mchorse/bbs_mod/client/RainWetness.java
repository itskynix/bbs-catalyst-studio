package mchorse.bbs_mod.client;

import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.camera.clips.fx.RainClip;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.Replays;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class RainWetness
{
    private static final int STEP = RainClip.SOAK_STEP;
    private static final int MAX_STEPS = 20000;
    private static final long REFRESH = 1000L;
    private static final int MAX_ANCHORS = 4;
    private static final byte UNKNOWN = 0;
    private static final byte OPEN = 1;
    private static final byte COVERED = 2;

    private static final Map<Replay, Timeline> TIMELINES = new WeakHashMap<>();

    public static float get(Replay replay, World world, RainShape shape, FxOverlay rain)
    {
        float tick = rain.source.tick.get() + rain.tick;

        if (!replay.keyframes.wetness.isEmpty())
        {
            return MathUtils.clamp(replay.keyframes.wetness.interpolate(replay.getTime(tick)).floatValue(), 0F, 1F);
        }

        Timeline timeline = TIMELINES.get(replay);

        if (timeline == null || timeline.source != rain.source)
        {
            timeline = new Timeline(rain.source);

            TIMELINES.put(replay, timeline);
        }

        long now = System.currentTimeMillis();

        if (now >= timeline.expires)
        {
            timeline.build(replay, world, Math.max(shape.getMax().y - shape.getMin().y, 0.5F));
            timeline.expires = now + REFRESH + (System.identityHashCode(replay) & 511);
        }

        return timeline.at(rain.tick);
    }

    public static int tint(int color, float wet)
    {
        float dark = MathUtils.clamp(wet, 0F, 1F);
        int r = Math.round((color >> 16 & 0xFF) * (1F - dark * 0.42F));
        int g = Math.round((color >> 8 & 0xFF) * (1F - dark * 0.39F));
        int b = Math.round((color & 0xFF) * (1F - dark * 0.34F));

        return color & ~Colors.RGB | r << 16 | g << 8 | b;
    }

    private static Replay follow(Replay replay)
    {
        for (int i = 0; i < MAX_ANCHORS; i++)
        {
            Form form = replay.form.get();
            Replay target = form == null || !form.anchor.get().hasTarget() || !(replay.getParent() instanceof Replays replays)
                ? null
                : replays.getById(form.anchor.get().replay);

            if (target == null || target == replay)
            {
                return replay;
            }

            if (target.rainShelter.get())
            {
                return null;
            }

            replay = target;
        }

        return replay;
    }

    private static List<Roof> collectRoofs(Replay replay, World world)
    {
        List<Roof> roofs = new ArrayList<>();

        if (replay.getParent() instanceof Replays replays)
        {
            for (Replay other : replays.getList())
            {
                Matrix4f rest = other != replay && other.rainShelter.get() && other.enabled.get() ? RainShelters.getRest(other, world) : null;

                if (rest != null)
                {
                    roofs.add(new Roof(other, RainShelters.getShape(other, world), rest));
                }
            }
        }

        return roofs;
    }

    private record Roof(Replay replay, RainShape shape, Matrix4f rest)
    {
        private boolean covers(float tick, double x, double y, double z)
        {
            ReplayKeyframes keyframes = this.replay.keyframes;
            float time = this.replay.getTime(tick);
            float dx = (float) (x - keyframes.x.interpolate(time));
            float dy = (float) (y - keyframes.y.interpolate(time));
            float dz = (float) (z - keyframes.z.interpolate(time));
            float reach = this.shape.getRadius() * 2F;

            if (dx * dx + dy * dy + dz * dz > reach * reach)
            {
                return false;
            }

            Vector3f point = new Matrix4f()
                .rotateY(MathUtils.toRad(-keyframes.bodyYaw.interpolate(time).floatValue()))
                .mul(this.rest)
                .invert()
                .transformPosition(new Vector3f(dx, dy, dz));

            return this.shape.covers(point.x, point.y, point.z);
        }
    }

    private static class Timeline
    {
        private final RainClip source;
        private long expires;
        private long[] cells = new long[0];
        private byte[] sky = new byte[0];
        private float[] wet = new float[0];

        private Timeline(RainClip source)
        {
            this.source = source;
        }

        private float at(float tick)
        {
            if (this.wet.length == 0)
            {
                return 0F;
            }

            float index = MathUtils.clamp(tick / STEP, 0F, this.wet.length - 1F);
            int whole = (int) index;
            float next = this.wet[Math.min(whole + 1, this.wet.length - 1)];

            return this.wet[whole] + (next - this.wet[whole]) * (index - whole);
        }

        private void build(Replay replay, World world, float height)
        {
            int count = Math.min(this.source.duration.get() / STEP + 2, MAX_STEPS);

            if (this.sky.length != count)
            {
                this.cells = new long[count];
                this.sky = new byte[count];
                this.wet = new float[count];
            }

            Replay carrier = follow(replay);
            boolean[] open = new boolean[count];

            if (carrier != null)
            {
                this.look(carrier, world, height, collectRoofs(carrier, world), open);
            }

            float value = open[0] ? this.source.getSoaked() : 0F;

            for (int i = 0; i < count; i++)
            {
                this.wet[i] = value;

                value = this.source.soak(value, i * STEP, open[i], RainClip.ACTOR_SECONDS);
            }
        }

        private void look(Replay replay, World world, float height, List<Roof> roofs, boolean[] open)
        {
            ReplayKeyframes keyframes = replay.keyframes;
            int first = -1;

            for (int i = 0; i < open.length; i++)
            {
                float film = this.source.tick.get() + i * STEP;
                float time = replay.getTime(film);
                double x = keyframes.x.interpolate(time);
                double y = keyframes.y.interpolate(time);
                double z = keyframes.z.interpolate(time);
                int blockX = (int) Math.floor(x);
                int blockZ = (int) Math.floor(z);
                long cell = BlockPos.asLong(blockX, (int) Math.floor(y), blockZ);
                float top = RainGround.height(world, blockX, blockZ);

                if (this.cells[i] != cell)
                {
                    this.cells[i] = cell;
                    this.sky[i] = UNKNOWN;
                }

                if (!Float.isNaN(top))
                {
                    this.sky[i] = top <= y + height + 0.2F ? OPEN : COVERED;
                }

                boolean known = this.sky[i] != UNKNOWN;

                if (known && first < 0)
                {
                    first = i;
                }

                open[i] = known ? this.sky[i] == OPEN : i > 0 && open[i - 1];
            }

            for (int i = 0; i < first; i++)
            {
                open[i] = open[first];
            }

            for (int i = 0; i < open.length && !roofs.isEmpty(); i++)
            {
                float film = this.source.tick.get() + i * STEP;
                float time = replay.getTime(film);

                for (Roof roof : roofs)
                {
                    open[i] &= !roof.covers(film, keyframes.x.interpolate(time), keyframes.y.interpolate(time) + height * 0.5F, keyframes.z.interpolate(time));
                }
            }
        }
    }
}
