package mchorse.bbs_mod.actions;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

public class ContainerLid
{
    private static final int VIEWER_COUNT = 1;

    public static boolean isLidded(World world, BlockPos pos)
    {
        BlockEntity entity = world.getBlockEntity(pos);

        return entity instanceof ChestBlockEntity || entity instanceof EnderChestBlockEntity;
    }

    public static void setOpen(World world, BlockPos pos, boolean open)
    {
        BlockEntity entity = world.getBlockEntity(pos);

        if (entity instanceof ChestBlockEntity)
        {
            BlockState state = world.getBlockState(pos);

            setChestHalfOpen(world, pos, state, open);

            if (chestType(state) != ChestType.SINGLE)
            {
                BlockPos other = pos.offset(ChestBlock.getFacing(state));
                BlockState otherState = world.getBlockState(other);

                if (otherState.isOf(state.getBlock()))
                {
                    setChestHalfOpen(world, other, otherState, open);
                }
            }
        }
        else if (entity instanceof EnderChestBlockEntity)
        {
            BlockState state = world.getBlockState(pos);

            world.addSyncedBlockEvent(pos, state.getBlock(), VIEWER_COUNT, open ? 1 : 0);
            playSound(world, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, open ? SoundEvents.BLOCK_ENDER_CHEST_OPEN : SoundEvents.BLOCK_ENDER_CHEST_CLOSE);
        }
    }

    private static void setChestHalfOpen(World world, BlockPos pos, BlockState state, boolean open)
    {
        world.addSyncedBlockEvent(pos, state.getBlock(), VIEWER_COUNT, open ? 1 : 0);

        playChestSound(world, pos, state, open ? SoundEvents.BLOCK_CHEST_OPEN : SoundEvents.BLOCK_CHEST_CLOSE);
    }

    private static void playChestSound(World world, BlockPos pos, BlockState state, SoundEvent sound)
    {
        ChestType type = chestType(state);

        if (type == ChestType.LEFT)
        {
            return;
        }

        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;

        if (type == ChestType.RIGHT)
        {
            Direction direction = ChestBlock.getFacing(state);

            x += direction.getOffsetX() * 0.5D;
            z += direction.getOffsetZ() * 0.5D;
        }

        playSound(world, x, y, z, sound);
    }

    private static void playSound(World world, double x, double y, double z, SoundEvent sound)
    {
        world.playSound(null, x, y, z, sound, SoundCategory.BLOCKS, 0.5F, world.getRandom().nextFloat() * 0.1F + 0.9F);
    }

    private static ChestType chestType(BlockState state)
    {
        return state.contains(ChestBlock.CHEST_TYPE) ? state.get(ChestBlock.CHEST_TYPE) : ChestType.SINGLE;
    }
}
