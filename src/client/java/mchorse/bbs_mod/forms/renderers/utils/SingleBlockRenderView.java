package mchorse.bbs_mod.forms.renderers.utils;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.world.chunk.light.LightingProvider;

public class SingleBlockRenderView implements BlockRenderView
{
    private static final int DEFAULT_TINT = 0x3F76E4;

    private BlockState state = Blocks.AIR.getDefaultState();
    private FluidState fluidState = Fluids.EMPTY.getDefaultState();
    private int light;

    public SingleBlockRenderView set(BlockState state, int light)
    {
        this.state = state;
        this.fluidState = state.getFluidState();
        this.light = light;

        return this;
    }

    @Override
    public BlockState getBlockState(BlockPos pos)
    {
        return pos.equals(BlockPos.ORIGIN) ? this.state : Blocks.AIR.getDefaultState();
    }

    @Override
    public FluidState getFluidState(BlockPos pos)
    {
        return pos.equals(BlockPos.ORIGIN) ? this.fluidState : Fluids.EMPTY.getDefaultState();
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos)
    {
        return null;
    }

    @Override
    public float getBrightness(Direction direction, boolean shaded)
    {
        if (!shaded)
        {
            return 1F;
        }

        return switch (direction)
        {
            case DOWN -> 0.5F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
            default -> 1F;
        };
    }

    @Override
    public LightingProvider getLightingProvider()
    {
        return null;
    }

    @Override
    public int getLightLevel(LightType type, BlockPos pos)
    {
        return type == LightType.SKY ? (this.light >> 20) & 0xF : (this.light >> 4) & 0xF;
    }

    @Override
    public int getBaseLightLevel(BlockPos pos, int ambientDarkness)
    {
        return Math.max(this.getLightLevel(LightType.SKY, pos) - ambientDarkness, this.getLightLevel(LightType.BLOCK, pos));
    }

    @Override
    public int getColor(BlockPos pos, ColorResolver colorResolver)
    {
        ClientWorld world = MinecraftClient.getInstance().world;

        if (world != null)
        {
            return world.getColor(BlockPos.ofFloored(MinecraftClient.getInstance().gameRenderer.getCamera().getPos()), colorResolver);
        }

        return DEFAULT_TINT;
    }

    @Override
    public int getHeight()
    {
        return 384;
    }

    @Override
    public int getBottomY()
    {
        return -64;
    }
}
