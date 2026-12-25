package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class OpenableContents
{
    public static final int SINGLE = 27;
    public static final int DOUBLE = 54;

    private OpenableContents()
    {}

    public static PovSlotSet read(ServerWorld world, ServerPlayerEntity player, BlockPos pos)
    {
        BlockState state = world.getBlockState(pos);
        Inventory inventory = null;

        if (state.getBlock() instanceof ChestBlock chest)
        {
            inventory = ChestBlock.getInventory(chest, state, world, pos, true);
        }
        else if (state.getBlock() instanceof EnderChestBlock)
        {
            inventory = player.getEnderChestInventory();
        }
        else if (OpenableTakeover.isContainer(state) && world.getBlockEntity(pos) instanceof Inventory own)
        {
            inventory = own;
        }

        if (inventory == null)
        {
            return null;
        }

        List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < inventory.size(); i++)
        {
            items.add(inventory.getStack(i));
        }

        return new PovSlotSet(items);
    }

    public static void open(ServerPlayerEntity player, BaseType contents, boolean shulker, String title)
    {
        PovSlotSet slots = KeyframeFactories.POV_SLOTS.fromData(contents);
        int size = !shulker && slots.size() > SINGLE ? DOUBLE : SINGLE;
        SimpleInventory inventory = new SimpleInventory(size);

        for (int i = 0; i < size; i++)
        {
            inventory.setStack(i, slots.get(i).copy());
        }

        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, own, viewer) ->
        {
            if (shulker)
            {
                return new ShulkerBoxScreenHandler(id, own, inventory);
            }

            return size == DOUBLE ? GenericContainerScreenHandler.createGeneric9x6(id, own, inventory) : GenericContainerScreenHandler.createGeneric9x3(id, own, inventory);
        }, Text.literal(title)));
    }

    public static void send(ServerPlayerEntity player, BlockPos pos, PovSlotSet contents)
    {
        ServerNetwork.sendOpenableContents(player, pos, DataStorageUtils.writeToBytes(KeyframeFactories.POV_SLOTS.toData(contents)));
    }
}
