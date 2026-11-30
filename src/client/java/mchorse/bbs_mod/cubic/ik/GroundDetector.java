package mchorse.bbs_mod.cubic.ik;

import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class GroundDetector
{
    public static final float MAX_STEP_UP = 1F;

    public static final float MAX_STEP_DOWN = 1.25F;

    public static final float FOOT_OFFSET = 0.05F;

    private static final float FADE_START = 0.1F;

    private static final float FADE_END = 0.5F;

    private static final double EPS = 1.0e-4;

    private static final float LANDING_TICKS = 3F;

    private static final float[] TAPS = {1F, 2F, 3F, 2F, 1F};
    private static final float TAP_SPACING = 0.15F;

    private static final Map<IEntity, Float> LAST_AIRBORNE = new WeakHashMap<>();

    private static final float HEIGHT_TAU = 1.2F;

    private static final float HEIGHT_GAP = 3F;

    public static final float MAX_SINK = 0.12F;

    private static final Map<IEntity, Map<String, float[]>> HEIGHTS = new WeakHashMap<>();

    public record Context(World world, Matrix4f base, Matrix4f inverse, float influence, IEntity entity, float time)
    {
        public float glide(String key, float target)
        {
            Map<String, float[]> byKey = HEIGHTS.computeIfAbsent(this.entity, (e) -> new HashMap<>());
            float[] state = byKey.get(key);

            if (state == null)
            {
                byKey.put(key, new float[] {this.time, target});

                return target;
            }

            float dt = this.time - state[0];

            if (dt == 0F)
            {
                return state[1];
            }

            if (dt < 0F || dt > HEIGHT_GAP)
            {
                state[1] = target;
            }
            else
            {
                state[1] += (target - state[1]) * (1F - (float) Math.exp(-dt / HEIGHT_TAU));
            }

            state[0] = this.time;

            return state[1];
        }

        public static Context of(World world, Matrix4f base, IEntity entity, float transition)
        {
            if (world == null || base == null || entity == null)
            {
                return null;
            }

            float time = entity.getAge() + transition;

            if (!entity.isOnGround())
            {
                LAST_AIRBORNE.put(entity, time);

                return null;
            }

            float ramp = 1F;
            Float airborne = LAST_AIRBORNE.get(entity);

            if (airborne != null)
            {
                float elapsed = time - airborne;

                if (elapsed < 0F)
                {
                    LAST_AIRBORNE.remove(entity);
                }
                else
                {
                    float u = Math.min(1F, elapsed / LANDING_TICKS);

                    ramp = u * u * (3F - 2F * u);
                }
            }

            Matrix4f inverse = new Matrix4f(base);

            if (Math.abs(inverse.determinant()) < 1.0e-9f)
            {
                return null;
            }

            org.joml.Vector3f origin = base.transformPosition(new org.joml.Vector3f());
            float hit = find(world, origin.x, origin.z, origin.y);

            if (Float.isNaN(hit))
            {
                return null;
            }

            float t = Math.max(0F, Math.min(1F, (origin.y - hit - FADE_START) / (FADE_END - FADE_START)));
            float influence = (1F - t * t * (3F - 2F * t)) * ramp;

            return influence < 0.001F ? null : new Context(world, new Matrix4f(base), inverse.invert(), influence, entity, time);
        }
    }

    private GroundDetector()
    {
    }

    public static float findSmooth(World world, double x, double z, double floorY)
    {
        float center = find(world, x, z, floorY);

        if (Float.isNaN(center))
        {
            return Float.NaN;
        }

        double sum = 0;
        double weight = 0;
        int half = TAPS.length / 2;

        for (int i = -half; i <= half; i++)
        {
            for (int j = -half; j <= half; j++)
            {
                float height = i == 0 && j == 0 ? center : find(world, x + i * TAP_SPACING, z + j * TAP_SPACING, floorY);
                float w = TAPS[i + half] * TAPS[j + half];

                sum += (Float.isNaN(height) ? center : height) * w;
                weight += w;
            }
        }

        return (float) (sum / weight);
    }

    public static float find(World world, double x, double z, double floorY)
    {
        double top = floorY + MAX_STEP_UP + EPS;
        double bottom = floorY - MAX_STEP_DOWN - EPS;
        int bx = MathHelper.floor(x);
        int bz = MathHelper.floor(z);
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int by = MathHelper.floor(top); by >= MathHelper.floor(bottom); by--)
        {
            pos.set(bx, by, bz);

            if (!world.isChunkLoaded(pos))
            {
                continue;
            }

            BlockState state = world.getBlockState(pos);

            if (state == null)
            {
                continue;
            }

            VoxelShape shape = state.getCollisionShape(world, pos, ShapeContext.absent());

            if (shape.isEmpty())
            {
                continue;
            }

            double best = Double.NaN;

            for (Box box : shape.getBoundingBoxes())
            {
                if (x < bx + box.minX || x > bx + box.maxX || z < bz + box.minZ || z > bz + box.maxZ)
                {
                    continue;
                }

                double surface = by + box.maxY;

                if (surface > top || surface < bottom)
                {
                    continue;
                }

                best = Double.isNaN(best) ? surface : Math.max(best, surface);
            }

            if (!Double.isNaN(best))
            {
                return (float) best;
            }
        }

        return Float.NaN;
    }
}
