package mchorse.bbs_mod.film;

import mchorse.bbs_mod.actions.OpenableContents;
import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ContainerSession
{
    private static final int TIMEOUT = 40;
    private static final int SYNC = 2;

    private static final Map<BlockPos, Expected> EXPECTED = new HashMap<>();

    private static ContainerSession session;

    private final OpenableAnimator.Target target;
    private final Replay replay;
    private final List<ItemStack> hotbar = new ArrayList<>();

    private ScreenHandler handler;
    private PovSlotSet slots;
    private int ticks;

    private record Expected(OpenableAnimator.Target target, Replay replay)
    {}

    private ContainerSession(OpenableAnimator.Target target, Replay replay, PovSlotSet slots, PlayerInventory inventory)
    {
        this.target = target;
        this.replay = replay;
        this.slots = slots;

        for (int i = 0; i < PlayerInventory.getHotbarSize(); i++)
        {
            this.hotbar.add(inventory.getStack(i).copy());
        }
    }

    public static void expect(BlockPos pos, OpenableAnimator.Target target, Replay replay)
    {
        EXPECTED.put(pos.toImmutable(), new Expected(target, replay));
    }

    public static void receive(BlockPos pos, PovSlotSet contents)
    {
        Expected expected = EXPECTED.remove(pos);

        if (expected != null && expected.replay.form.get() instanceof OpenableForm form)
        {
            form.contents.set(contents);
            show(expected.target, expected.replay, contents);
        }
    }

    public static boolean open(OpenableAnimator.Target target, Replay replay)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (session != null || mc.player == null || mc.currentScreen != null || !(replay.form.get() instanceof OpenableForm form) || !form.openInventory.get())
        {
            return false;
        }

        KeyframeChannel<PovSlotSet> channel = channel(replay);
        PovSlotSet current = channel == null || channel.isEmpty() ? form.contents.get() : channel.interpolate(target.tick().getAsInt());
        boolean wide = form.openablePair.get() && OpenableModel.isDouble(form.blockState.get());
        PovSlotSet slots = (current == null ? PovSlotSet.EMPTY : current).resized(wide ? OpenableContents.DOUBLE : OpenableContents.SINGLE);

        session = new ContainerSession(target, replay, slots, mc.player.getInventory());
        ClientNetwork.sendOpenableOpen(slots, OpenableModel.kindOf(form.blockState.get()) == OpenableModel.Kind.SHULKER, form.blockState.get().getBlock().getName().getString());

        return true;
    }

    public static boolean isActive()
    {
        return session != null;
    }

    static String heldId()
    {
        return session == null || session.handler == null ? null : session.replay.getId();
    }

    static OpenableAnimator.Target target()
    {
        return session == null ? null : session.target;
    }

    static void tick(MinecraftClient mc)
    {
        ContainerSession current = session;

        if (current == null)
        {
            return;
        }

        if (mc.player == null || OpenableAnimator.target() == null)
        {
            session = null;

            return;
        }

        current.ticks += 1;

        if (current.handler == null)
        {
            if (mc.currentScreen instanceof HandledScreen<?> screen && !(screen instanceof AbstractInventoryScreen<?>))
            {
                current.handler = screen.getScreenHandler();
                current.ticks = 0;
            }
            else if (current.ticks > TIMEOUT)
            {
                session = null;
            }

            return;
        }

        boolean closed = !(mc.currentScreen instanceof HandledScreen<?> screen) || screen.getScreenHandler() != current.handler;

        if (current.ticks > SYNC)
        {
            current.record(mc.player.getInventory());
        }

        if (closed)
        {
            session = null;
            current.takeInHand(mc.player.getInventory());
        }
    }

    private void record(PlayerInventory inventory)
    {
        List<ItemStack> own = new ArrayList<>();

        for (Slot slot : this.handler.slots)
        {
            if (slot.inventory != inventory)
            {
                own.add(slot.getStack());
            }
        }

        PovSlotSet next = new PovSlotSet(own);

        if (next.equals(this.slots))
        {
            return;
        }

        KeyframeChannel<PovSlotSet> channel = channel(this.replay);

        if (channel != null)
        {
            if (channel.isEmpty())
            {
                channel.insert(0, this.slots);
            }

            channel.insert(this.target.tick().getAsInt(), next);
        }

        this.slots = next;
        show(this.target, this.replay, next);
    }

    private void takeInHand(PlayerInventory inventory)
    {
        if (!inventory.getMainHandStack().isEmpty())
        {
            return;
        }

        int slot = taken(this.hotbar, inventory.main);

        if (slot >= 0)
        {
            inventory.selectedSlot = slot;
        }
    }

    static int taken(List<ItemStack> before, List<ItemStack> after)
    {
        for (int i = before.size() - 1; i >= 0; i--)
        {
            ItemStack stack = after.get(i);

            if (stack.isEmpty())
            {
                continue;
            }

            boolean fresh = true;

            for (ItemStack old : before)
            {
                fresh &= !ItemStack.areItemsEqual(old, stack);
            }

            if (fresh)
            {
                return i;
            }
        }

        return -1;
    }

    private static void show(OpenableAnimator.Target target, Replay replay, PovSlotSet contents)
    {
        IEntity entity = target.entity().apply(replay.getId());

        if (entity != null && entity.getForm() instanceof OpenableForm form)
        {
            form.contents.set(contents);
        }
    }

    @SuppressWarnings("unchecked")
    private static KeyframeChannel<PovSlotSet> channel(Replay replay)
    {
        Form form = replay.form.get();

        return form == null ? null : replay.properties.getOrCreate(form, "contents");
    }
}
