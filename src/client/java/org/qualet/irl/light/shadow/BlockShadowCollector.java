package org.qualet.irl.light.shadow;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.List;

public final class BlockShadowCollector
{
    private BlockShadowCollector()
    {
    }

    public static List<BlockShadowEntry> collectForLight(ClientWorld world,
                                                         float lx, float ly, float lz,
                                                         float radius,
                                                         int hostX, int hostY, int hostZ)
    {
        List<BlockShadowEntry> out = new ArrayList<>();
        if (world == null || radius < 1e-3f)
        {
            return out;
        }

        int minX = (int) Math.floor(lx - radius);
        int minY = (int) Math.floor(ly - radius);
        int minZ = (int) Math.floor(lz - radius);
        int maxX = (int) Math.floor(lx + radius);
        int maxY = (int) Math.floor(ly + radius);
        int maxZ = (int) Math.floor(lz + radius);

        float r2 = radius * radius;
        BlockPos.Mutable mut = new BlockPos.Mutable();

        for (int x = minX; x <= maxX; x++)
        {
            float dx = (x + 0.5f) - lx;
            float dx2 = dx * dx;
            if (dx2 > r2) continue;

            for (int z = minZ; z <= maxZ; z++)
            {
                float dz = (z + 0.5f) - lz;
                float dxz2 = dx2 + dz * dz;
                if (dxz2 > r2) continue;

                for (int y = minY; y <= maxY; y++)
                {
                    float dy = (y + 0.5f) - ly;
                    if (dxz2 + dy * dy > r2) continue;

                    mut.set(x, y, z);
                    BlockState state = world.getBlockState(mut);
                    if (state.isAir()) continue;

                    if (x == hostX && y == hostY && z == hostZ && state.getLuminance() > 0) continue;

                    if (state.getRenderType() == BlockRenderType.INVISIBLE) continue;

                    boolean cutout;
                    try
                    {
                        RenderLayer layer = RenderLayers.getBlockLayer(state);
                        cutout = layer == RenderLayer.getCutout() || layer == RenderLayer.getCutoutMipped();
                    }
                    catch (Throwable t)
                    {
                        cutout = false;
                    }
                    if (cutout)
                    {
                        out.add(new BlockShadowEntry(mut.toImmutable(), null, true));
                        continue;
                    }

                    VoxelShape shape;
                    try
                    {
                        shape = state.getCullingShape(world, mut);
                        if (shape == null || shape.isEmpty())
                        {
                            shape = state.getCollisionShape(world, mut);
                        }
                        if (shape == null || shape.isEmpty())
                        {
                            shape = state.getOutlineShape(world, mut);
                        }
                    }
                    catch (Throwable t)
                    {
                        continue;
                    }
                    if (shape == null || shape.isEmpty()) continue;

                    out.add(new BlockShadowEntry(mut.toImmutable(), shape, false));
                }
            }
        }

        return out;
    }

    private static final int KIND_NONE = 0;
    private static final int KIND_CUTOUT = 1;
    private static final int KIND_SHAPE = 2;

    public static boolean sameSilhouette(BlockView world, BlockPos pos,
                                         BlockState oldState, BlockState newState)
    {
        try
        {
            VoxelShape[] shapeOut = new VoxelShape[2];
            int oldKind = casterKind(world, pos, oldState, shapeOut, 0);
            int newKind = casterKind(world, pos, newState, shapeOut, 1);
            if (oldKind == KIND_NONE && newKind == KIND_NONE)
            {
                return true;
            }
            if (oldKind != newKind)
            {
                return false;
            }
            if ((oldState.getLuminance() > 0) != (newState.getLuminance() > 0))
            {
                return false;
            }
            if (oldKind == KIND_CUTOUT)
            {
                BlockModels models = MinecraftClient.getInstance().getBakedModelManager().getBlockModels();
                return models.getModel(oldState) == models.getModel(newState);
            }
            VoxelShape a = shapeOut[0], b = shapeOut[1];
            return a == b || a.getBoundingBoxes().equals(b.getBoundingBoxes());
        }
        catch (Throwable t)
        {
            return false;
        }
    }

    private static int casterKind(BlockView world, BlockPos pos, BlockState state,
                                  VoxelShape[] shapeOut, int slot)
    {
        if (state.isAir() || state.getRenderType() == BlockRenderType.INVISIBLE)
        {
            return KIND_NONE;
        }
        try
        {
            RenderLayer layer = RenderLayers.getBlockLayer(state);
            if (layer == RenderLayer.getCutout() || layer == RenderLayer.getCutoutMipped())
            {
                return KIND_CUTOUT;
            }
        }
        catch (Throwable t)
        {
        }
        VoxelShape shape = state.getCullingShape(world, pos);
        if (shape == null || shape.isEmpty())
        {
            shape = state.getCollisionShape(world, pos);
        }
        if (shape == null || shape.isEmpty())
        {
            shape = state.getOutlineShape(world, pos);
        }
        if (shape == null || shape.isEmpty())
        {
            return KIND_NONE;
        }
        shapeOut[slot] = shape;
        return KIND_SHAPE;
    }
}
