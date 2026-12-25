package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.utils.PermissionUtils;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.inventory.Inventory;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EmptyBlockView;

import java.util.LinkedHashSet;
import java.util.Set;

public final class OpenableTakeover
{
    private static final int MAX_BLOCKS = 4;
    private static final double REACH = 16D;
    private static final float TOO_HARD = 50F;

    private OpenableTakeover()
    {}

    private static boolean openable(BlockState state)
    {
        Block block = state.getBlock();

        return block instanceof DoorBlock || block instanceof TrapdoorBlock || block instanceof FenceGateBlock || isPushable(state);
    }

    public static boolean isContainer(BlockState state)
    {
        Block block = state.getBlock();

        return block instanceof ChestBlock || block instanceof EnderChestBlock || block instanceof BarrelBlock || block instanceof ShulkerBoxBlock;
    }

    public static boolean isPushable(BlockState state)
    {
        if (isContainer(state))
        {
            return true;
        }

        float hardness = state.getHardness(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);

        return !state.isAir() && hardness >= 0F && hardness < TOO_HARD && state.isFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)
            && !state.isIn(BlockTags.DIRT) && !state.isIn(BlockTags.SAND) && !state.isIn(BlockTags.LEAVES) && !state.isIn(BlockTags.LOGS)
            && !state.isIn(BlockTags.BASE_STONE_OVERWORLD) && !state.isIn(BlockTags.BASE_STONE_NETHER);
    }

    public static void open(MinecraftServer server, ServerPlayerEntity player, MapType data)
    {
        server.execute(() ->
        {
            if (PermissionUtils.arePanelsAllowed(server, player) || player.isCreative())
            {
                OpenableContents.open(player, data.get("contents"), data.getBool("shulker"), data.getString("title"));
            }
        });
    }

    public static void clear(ServerWorld world, Film film)
    {
        Set<BlockPos> all = new LinkedHashSet<>();

        for (Replay replay : film.replays.getList())
        {
            if (!replay.enabled.get() || !(replay.form.get() instanceof BlockForm form) || !form.takenOver.get())
            {
                continue;
            }

            BlockPos pos = BlockPos.ofFloored(replay.keyframes.x.interpolateDouble(0F), replay.keyframes.y.interpolateDouble(0F) + 0.01D, replay.keyframes.z.interpolateDouble(0F));
            BlockState state = world.getBlockState(pos);

            if (state.isOf(form.blockState.get().getBlock()) && openable(state))
            {
                collect(all, pos, state);
            }
        }

        for (BlockPos pos : all)
        {
            BBSMod.getActions().changedBlock(pos, world.getBlockState(pos), world.getBlockEntity(pos));
        }

        for (BlockPos pos : all)
        {
            if (BBSMod.getActions().willRestore(world, pos))
            {
                remove(world, pos);
            }
        }
    }

    private static void collect(Set<BlockPos> all, BlockPos pos, BlockState state)
    {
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

    private static void remove(ServerWorld world, BlockPos pos)
    {
        world.removeBlockEntity(pos);
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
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
            Set<BlockPos> all = new LinkedHashSet<>();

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

                collect(all, pos, state);
            }

            for (BlockPos pos : all)
            {
                BBSMod.getActions().changedBlock(pos, world.getBlockState(pos), world.getBlockEntity(pos));
            }

            for (BlockPos pos : positions)
            {
                PovSlotSet contents = all.contains(pos) ? OpenableContents.read(world, player, pos) : null;

                if (contents != null)
                {
                    OpenableContents.send(player, pos, contents);
                }
            }

            for (BlockPos pos : all)
            {
                if (world.getBlockState(pos).isAir())
                {
                    continue;
                }

                BlockEntity entity = world.getBlockEntity(pos);

                if (entity instanceof Inventory inventory && !BBSMod.getActions().willRestore(world, pos))
                {
                    ItemScatterer.spawn(world, pos, inventory);
                }

                remove(world, pos);
                player.networkHandler.sendPacket(new BlockUpdateS2CPacket(world, pos));
            }
        });
    }
}
