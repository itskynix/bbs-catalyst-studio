package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.utils.PermissionUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public final class OpenableTakeover
{
    private static final int MAX_BLOCKS = 4;
    private static final double REACH = 16D;

    private OpenableTakeover()
    {}

    private static boolean openable(BlockState state)
    {
        Block block = state.getBlock();

        return block instanceof DoorBlock || block instanceof TrapdoorBlock || block instanceof FenceGateBlock || block instanceof ChestBlock;
    }

    public static void receive(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        int count = Math.min(MAX_BLOCKS, buf.readVarInt());
        BlockPos[] positions = new BlockPos[count];

        for (int i = 0; i < count; i++)
        {
            positions[i] = buf.readBlockPos();
        }

        server.execute(() ->
        {
            ServerWorld denied = player.getServerWorld();

            if (!PermissionUtils.arePanelsAllowed(server, player) && !player.isCreative())
            {
                for (BlockPos pos : positions)
                {
                    player.networkHandler.sendPacket(new BlockUpdateS2CPacket(denied, pos));
                }

                return;
            }

            ServerWorld world = player.getServerWorld();
            boolean trusted = PermissionUtils.arePanelsAllowed(server, player);
            java.util.Set<BlockPos> all = new java.util.LinkedHashSet<>();

            for (BlockPos pos : positions)
            {
                if (!trusted && pos.getSquaredDistance(player.getPos()) > REACH * REACH)
                {
                    continue;
                }

                BlockState state = world.getBlockState(pos);

                if (!openable(state))
                {
                    player.networkHandler.sendPacket(new BlockUpdateS2CPacket(world, pos));

                    continue;
                }

                all.add(pos);

                if (state.getBlock() instanceof DoorBlock)
                {
                    all.add(state.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.up() : pos.down());
                }
                else if (state.getBlock() instanceof ChestBlock && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE)
                {
                    all.add(pos.offset(ChestBlock.getFacing(state)));
                }
            }

            for (BlockPos pos : all)
            {
                if (world.getBlockState(pos).isAir())
                {
                    continue;
                }

                world.removeBlockEntity(pos);

                world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                player.networkHandler.sendPacket(new BlockUpdateS2CPacket(world, pos));
            }
        });
    }
}
