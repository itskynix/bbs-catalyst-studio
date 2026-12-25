package mchorse.bbs_mod.film;

import net.minecraft.block.BellBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

public final class PressPoint
{
    private static final float PALM = 1.5F / 16F;
    private static final float LEVER = 10F / 16F;
    private static final float LEVER_BASE = 1F / 16F;
    private static final float LEVER_TICKS = 4F;
    private static final float BELL_HEIGHT = 0.5F;
    private static final float BELL_HALF = 4F / 16F;

    private static final Map<BlockPos, Throw> THROWS = new HashMap<>();

    private record Throw(boolean powered, float from, float start)
    {}

    private PressPoint()
    {}

    public static boolean isPressable(BlockState state)
    {
        return state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof LeverBlock || state.getBlock() instanceof BellBlock;
    }

    public static Vector3f find(BlockState state, BlockPos pos, Vector3f viewer, float time)
    {
        if (state.getBlock() instanceof LeverBlock)
        {
            return lever(state, thrown(pos, state.get(Properties.POWERED), time));
        }

        if (state.getBlock() instanceof BellBlock)
        {
            return bell(viewer);
        }

        Box box = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBox();
        Vector3f out = out(state).getUnitVector();
        Vector3f half = new Vector3f((float) box.getLengthX(), (float) box.getLengthY(), (float) box.getLengthZ()).mul(0.5F);

        return box.getCenter().toVector3f().add(out.mul(Math.abs(half.dot(out)) + PALM));
    }

    private static Vector3f bell(Vector3f viewer)
    {
        Vector3f towards = new Vector3f(viewer.x - 0.5F, 0F, viewer.z - 0.5F);

        if (towards.lengthSquared() < 1.0E-4F)
        {
            towards.set(0F, 0F, 1F);
        }

        return towards.normalize(BELL_HALF + PALM).add(0.5F, BELL_HEIGHT, 0.5F);
    }

    private static Direction out(BlockState state)
    {
        BlockFace face = state.get(Properties.BLOCK_FACE);

        return face == BlockFace.FLOOR ? Direction.UP : face == BlockFace.CEILING ? Direction.DOWN : state.get(Properties.HORIZONTAL_FACING);
    }

    static Vector3f lever(BlockState state, float powered)
    {
        Vector3f out = out(state).getUnitVector();
        Vector3f tilt = (state.get(Properties.BLOCK_FACE) == BlockFace.WALL ? Direction.DOWN : state.get(Properties.HORIZONTAL_FACING)).getUnitVector();
        float angle = (powered * 2F - 1F) * (float) Math.PI * 0.25F;
        Vector3f tip = new Vector3f(0.5F, 0.5F, 0.5F).sub(new Vector3f(out).mul(0.5F - LEVER_BASE));

        return tip.add(out.mul((float) Math.cos(angle) * LEVER)).add(tilt.mul((float) Math.sin(angle) * LEVER));
    }

    private static float thrown(BlockPos pos, boolean powered, float time)
    {
        Throw last = THROWS.get(pos);

        if (last == null || time < last.start)
        {
            last = new Throw(powered, powered ? 1F : 0F, time - LEVER_TICKS);
            THROWS.put(pos.toImmutable(), last);
        }
        else if (last.powered != powered)
        {
            last = new Throw(powered, value(last, time), time);
            THROWS.put(pos.toImmutable(), last);
        }

        return value(last, time);
    }

    private static float value(Throw last, float time)
    {
        float part = Math.max(0F, Math.min(1F, (time - last.start) / LEVER_TICKS));

        return last.from + ((last.powered ? 1F : 0F) - last.from) * part;
    }
}
