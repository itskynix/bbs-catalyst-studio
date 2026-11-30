package mchorse.bbs_mod.camera.clips.misc;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashSet;
import java.util.Set;

public class ThirdPersonFade
{
    private static final long EXPIRE_MS = 250L;

    private static volatile Set<Long> hidden = Set.of();
    private static long lastSubmit;

    public static boolean isHidden(BlockPos pos)
    {
        Set<Long> set = hidden;

        return !set.isEmpty() && set.contains(pos.asLong());
    }

    public static void submit(Set<Long> positions)
    {
        lastSubmit = System.currentTimeMillis();

        swap(positions);
    }

    public static void tick()
    {
        if (!hidden.isEmpty() && System.currentTimeMillis() - lastSubmit > EXPIRE_MS)
        {
            swap(Set.of());
        }
    }

    private static void swap(Set<Long> positions)
    {
        Set<Long> previous = hidden;

        if (previous.equals(positions))
        {
            return;
        }

        hidden = positions.isEmpty() ? Set.of() : Set.copyOf(positions);

        Set<Long> changed = new HashSet<>(previous);

        for (Long l : positions)
        {
            if (!changed.remove(l))
            {
                changed.add(l);
            }
        }

        rebuild(changed);
    }

    private static void rebuild(Set<Long> changed)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;

        if (world == null || mc.worldRenderer == null)
        {
            return;
        }

        for (Long l : changed)
        {
            BlockPos pos = BlockPos.fromLong(l);
            BlockState state = world.getBlockState(pos);

            mc.worldRenderer.updateBlock(world, pos, state, state, 8);
            mc.worldRenderer.scheduleBlockRender(pos.getX(), pos.getY(), pos.getZ());
        }
    }
}
