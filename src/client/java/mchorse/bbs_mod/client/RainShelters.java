package mchorse.bbs_mod.client;

import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.ModelCollisionBaker;
import mchorse.bbs_mod.mixin.client.ParticleAccessor;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class RainShelters
{
    private static final long CHECK_INTERVAL = 2000L;
    private static final int KEEP_FRAMES = 2;
    private static final float SHEET_SIZE = 1F;
    private static final float SHEET_STEP = 0.5F;
    private static final float STREAK_STEP = 0.25F;
    private static final float ROOF_LIFT = 0.015F;

    private static final Map<Replay, Baked> BAKED = new WeakHashMap<>();
    private static final Map<IEntity, Shelter> SHELTERS = new HashMap<>();
    private static final Map<IEntity, Wet> WET = new HashMap<>();
    private static final Vector3f POINT = new Vector3f();

    private static int frame;

    public static void nextFrame()
    {
        frame += 1;

        if (!SHELTERS.isEmpty())
        {
            SHELTERS.values().removeIf((shelter) -> frame - shelter.frame > KEEP_FRAMES);
        }

        if (!WET.isEmpty())
        {
            WET.values().removeIf((wet) -> frame - wet.place.frame > KEEP_FRAMES);
        }
    }

    public static void add(Map<String, IEntity> entities, Replay replay, IEntity entity, float transition)
    {
        FxOverlay rain = WorldRain.getRain();
        boolean shelter = replay.rainShelter.get();

        if (!shelter && rain == null)
        {
            return;
        }

        Form form = entity.getForm();

        if (form == null || !form.visible.get())
        {
            SHELTERS.remove(entity);
            WET.remove(entity);

            return;
        }

        Baked baked = bake(replay, entity.getWorld());

        if (baked == null || baked.shape == null)
        {
            return;
        }

        Vector3d origin = new Vector3d(
            Lerps.lerp(entity.getPrevX(), entity.getX(), transition),
            Lerps.lerp(entity.getPrevY(), entity.getY(), transition),
            Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition)
        );
        Matrix4f matrix = FilmMatrices.getMatrixForRenderWithRotation(entity, origin.x, origin.y, origin.z, transition);
        Pair<Matrix4f, Float> total = FilmMatrices.getTotalMatrix(entities, form.anchor.get(), matrix, origin.x, origin.y, origin.z, transition, 0);
        Matrix4f inverse = new Matrix4f(total.a == null ? matrix : total.a)
            .mul(form.transform.get().createMatrix())
            .mul(baked.rest)
            .invert();

        if (!inverse.isFinite())
        {
            return;
        }

        Shelter placed = new Shelter(baked.shape, origin, inverse, frame);

        if (shelter)
        {
            SHELTERS.put(entity, placed);
        }

        if (rain != null)
        {
            WET.put(entity, new Wet(placed, RainWetness.get(replay, entity.getWorld(), baked.shape, rain) * Math.min(rain.params[16], 1F), shelter));
        }
    }

    public static Collection<Wet> getWet()
    {
        return WET.values();
    }

    public static float getWetness(IEntity entity)
    {
        Wet wet = WET.get(entity);

        return wet == null || WorldRain.getRain() == null ? 0F : wet.amount;
    }

    public static RainShape getShape(Replay replay, World world)
    {
        Baked baked = bake(replay, world);

        return baked == null ? null : baked.shape;
    }

    public static Matrix4f getRest(Replay replay, World world)
    {
        Baked baked = bake(replay, world);

        return baked == null || baked.shape == null ? null : new Matrix4f(replay.form.get().transform.get().createMatrix()).mul(baked.rest);
    }

    private static Baked bake(Replay replay, World world)
    {
        Baked baked = BAKED.get(replay);
        long now = System.currentTimeMillis();

        if (baked != null && now - baked.checked < CHECK_INTERVAL + (System.identityHashCode(replay) & 1023))
        {
            return baked;
        }

        Form form = replay.form.get();

        if (form == null)
        {
            return null;
        }

        String source = String.valueOf(FormUtils.toData(form));

        if (baked != null && baked.source.equals(source))
        {
            baked.checked = now;

            return baked;
        }

        Form copy = FormUtils.copy(form);
        RainShape shape = new RainShape();

        copy.visible.set(true);
        ModelCollisionBaker.collect(copy, world, shape);

        Matrix4f rest = copy.transform.get().createMatrix().invert();

        baked = new Baked(source, shape.finish() && rest.isFinite() ? shape : null, rest);
        baked.checked = now;

        BAKED.put(replay, baked);

        return baked;
    }

    public static boolean hides(BillboardParticle particle, Camera camera, float tickDelta)
    {
        if (SHELTERS.isEmpty())
        {
            return false;
        }

        ParticleAccessor access = (ParticleAccessor) particle;
        double x = Lerps.lerp(access.bbs$getPrevX(), access.bbs$getX(), tickDelta);
        double y = Lerps.lerp(access.bbs$getPrevY(), access.bbs$getY(), tickDelta);
        double z = Lerps.lerp(access.bbs$getPrevZ(), access.bbs$getZ(), tickDelta);
        float size = particle.getSize(tickDelta);

        for (Shelter shelter : SHELTERS.values())
        {
            if (shelter.touches(x, y, z, size, camera))
            {
                particle.markDead();

                return true;
            }
        }

        return false;
    }

    public static boolean covers(double x, double y, double z)
    {
        for (Shelter shelter : SHELTERS.values())
        {
            if (shelter.covers(x, y, z))
            {
                return true;
            }
        }

        return false;
    }

    public static boolean crosses(Vec3d camera, Vector3f from, Vector3f to)
    {
        if (SHELTERS.isEmpty())
        {
            return false;
        }

        int steps = Math.max(1, (int) Math.ceil(from.distance(to) / STREAK_STEP));

        for (int i = 0; i <= steps; i++)
        {
            float t = i / (float) steps;

            if (covers(camera.x + Lerps.lerp(from.x, to.x, t), camera.y + Lerps.lerp(from.y, to.y, t), camera.z + Lerps.lerp(from.z, to.z, t)))
            {
                return true;
            }
        }

        return false;
    }

    public static void roof(Vec3d camera, float across, float along, Consumer<Vector3f> out)
    {
        for (Shelter shelter : SHELTERS.values())
        {
            Vector3f point = new Vector3f();

            if (shelter.shape.roof(across, along, point))
            {
                shelter.matrix.transformPosition(point);
                point.add((float) (shelter.origin.x - camera.x), (float) (shelter.origin.y - camera.y) + ROOF_LIFT, (float) (shelter.origin.z - camera.z));
                out.accept(point);
            }
        }
    }

    private static class Baked
    {
        private final String source;
        private final RainShape shape;
        private final Matrix4f rest;
        private long checked;

        private Baked(String source, RainShape shape, Matrix4f rest)
        {
            this.source = source;
            this.shape = shape;
            this.rest = rest;
        }
    }

    public static class Wet
    {
        public final float amount;
        public final boolean hollow;
        private final Shelter place;

        private Wet(Shelter place, float amount, boolean hollow)
        {
            this.place = place;
            this.amount = amount;
            this.hollow = hollow;
        }

        public RainShape getShape()
        {
            return this.place.shape;
        }

        public Matrix4f getMatrix(Vec3d camera)
        {
            return new Matrix4f()
                .translation((float) (this.place.origin.x - camera.x), (float) (this.place.origin.y - camera.y), (float) (this.place.origin.z - camera.z))
                .mul(this.place.matrix);
        }
    }

    private static class Shelter
    {
        private final RainShape shape;
        private final Vector3d origin;
        private final Matrix4f inverse;
        private final Matrix4f matrix;
        private final int frame;
        private final Vector3f center;
        private final float radius;

        private Shelter(RainShape shape, Vector3d origin, Matrix4f inverse, int frame)
        {
            Matrix4f matrix = new Matrix4f(inverse).invert();

            this.shape = shape;
            this.matrix = matrix;
            this.origin = origin;
            this.inverse = inverse;
            this.frame = frame;
            this.center = matrix.getTranslation(new Vector3f());
            this.radius = shape.getRadius() * matrix.getScale(new Vector3f()).get(matrix.getScale(new Vector3f()).maxComponent());
        }

        private boolean covers(double x, double y, double z)
        {
            float px = (float) (x - this.origin.x);
            float py = (float) (y - this.origin.y);
            float pz = (float) (z - this.origin.z);

            if (this.center.distanceSquared(px, py, pz) > this.radius * this.radius)
            {
                return false;
            }

            this.inverse.transformPosition(px, py, pz, POINT);

            return this.shape.covers(POINT.x, POINT.y, POINT.z);
        }

        private boolean touches(double x, double y, double z, float size, Camera camera)
        {
            float px = (float) (x - this.origin.x);
            float py = (float) (y - this.origin.y);
            float pz = (float) (z - this.origin.z);
            float reach = this.radius + size * 1.5F;

            if (this.center.distanceSquared(px, py, pz) > reach * reach)
            {
                return false;
            }

            double yaw = Math.toRadians(camera.getYaw());
            float sideX = (float) Math.cos(yaw);
            float sideZ = (float) Math.sin(yaw);
            float wide = size > SHEET_SIZE ? size : 0F;
            int columns = (int) Math.ceil(wide / SHEET_STEP);
            int rows = Math.max(1, (int) Math.ceil(size / SHEET_STEP));

            for (int i = -columns; i <= columns; i++)
            {
                float side = columns == 0 ? 0F : wide * i / columns;

                for (int j = -rows; j <= rows; j++)
                {
                    this.inverse.transformPosition(px + sideX * side, py + size * j / rows, pz + sideZ * side, POINT);

                    if (this.shape.covers(POINT.x, POINT.y, POINT.z))
                    {
                        return true;
                    }
                }
            }

            return false;
        }
    }
}
