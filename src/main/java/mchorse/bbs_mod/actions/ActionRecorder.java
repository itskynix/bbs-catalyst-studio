package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.clips.Clips;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;

import java.util.ArrayList;
import java.util.List;

public class ActionRecorder
{
    private Film film;
    private ServerPlayerEntity entity;
    private ServerWorld world;
    private Clips clips = new Clips("...", BBSMod.getFactoryActionClips());
    private int tick;
    private int countdown;
    private int initialTick;

    private List<ItemStack> inventory;
    private int selectedSlot;
    private ItemStack cursorStack;
    private int rangeToken;
    private int rangeLength;

    private UseItemActionClip useClip;
    private InteractBlockActionClip interactClip;

    public void beginRange(int token, int length, ReplayKeyframes frames, int start)
    {
        this.rangeToken = token;
        this.rangeLength = length;
        this.inventory = new ArrayList<>();
        this.selectedSlot = this.entity.getInventory().selectedSlot;
        this.cursorStack = this.entity.currentScreenHandler.getCursorStack().copy();

        for (int i = 0; i < this.entity.getInventory().size(); i++)
        {
            this.inventory.add(this.entity.getInventory().getStack(i).copy());
        }

        for (int i = 0; i < ReplayKeyframes.HOTBAR_SIZE; i++)
        {
            if (frames.drivesHotbarSlot(i))
            {
                this.entity.getInventory().setStack(i, frames.hotbar.get(i).interpolate(start, ItemStack.EMPTY).copy());
            }
        }

        for (EquipmentSlot slot : ReplayKeyframes.DRESS_SLOTS)
        {
            if (!frames.getEquipmentChannel(slot).isEmpty())
            {
                this.entity.equipStack(slot, frames.getEquipmentChannel(slot).interpolate(start, ItemStack.EMPTY).copy());
            }
        }

        if (!frames.selectedSlot.isEmpty())
        {
            ServerNetwork.sendSelectedSlot(this.entity, Math.max(0, Math.min(8, frames.selectedSlot.interpolate(start))));
        }

        this.entity.playerScreenHandler.syncState();
    }

    public int getRangeToken()
    {
        return this.rangeToken;
    }

    public void restoreInventory()
    {
        if (this.inventory == null)
        {
            return;
        }

        if (this.entity.currentScreenHandler != this.entity.playerScreenHandler)
        {
            this.entity.closeHandledScreen();
        }

        for (int i = 0; i < this.inventory.size(); i++)
        {
            this.entity.getInventory().setStack(i, this.inventory.get(i));
        }

        ServerNetwork.sendSelectedSlot(this.entity, this.selectedSlot);
        this.entity.playerScreenHandler.setCursorStack(this.cursorStack);
        this.entity.getInventory().markDirty();
        this.entity.playerScreenHandler.syncState();
        this.inventory = null;
    }

    public ActionRecorder(Film film, ServerPlayerEntity entity, int tick, int countdown)
    {
        this.film = film;
        this.entity = entity;
        this.world = entity.getServerWorld();
        this.tick = tick;
        this.countdown = countdown;
        this.initialTick = tick;
    }

    public Film getFilm()
    {
        return this.film;
    }

    public ServerWorld getWorld()
    {
        return this.world;
    }

    public Clips getClips()
    {
        return this.clips;
    }

    public int getInitialTick()
    {
        return this.initialTick;
    }

    public Clips composeClips()
    {
        Clips clips = this.clips;

        clips.sortLayers();

        return clips;
    }

    public void add(ActionClip clip)
    {
        if (this.countdown > 0 || this.rangeToken != 0 && this.tick >= this.rangeLength)
        {
            return;
        }

        clip.tick.set(this.tick);
        clip.duration.set(1);

        this.clips.addClip(clip);

        if (clip instanceof UseItemActionClip useClip)
        {
            this.useClip = useClip;
        }
        else if (clip instanceof InteractBlockActionClip interactClip)
        {
            this.interactClip = interactClip;
        }
    }

    public void tick(ServerPlayerEntity player)
    {
        if (this.countdown > 0)
        {
            this.countdown -= 1;

            return;
        }

        if (this.rangeToken != 0 && this.tick >= this.rangeLength)
        {
            return;
        }

        this.trackItemUse(player);
        this.trackContainer(player);

        if (player.handSwingTicks == -1)
        {
            this.add(new SwipeActionClip());

            if (BBSSettings.recordingSwipeDamage.get())
            {
                AttackActionClip clip = new AttackActionClip();

                clip.damage.set(2F);
                this.add(clip);
            }
        }

        this.tick += 1;
    }

    private void trackItemUse(ServerPlayerEntity player)
    {
        if (this.useClip == null)
        {
            return;
        }

        boolean sameHand = player.getActiveHand() == (this.useClip.hand.get() ? Hand.MAIN_HAND : Hand.OFF_HAND);

        if (player.isUsingItem() && sameHand)
        {
            this.useClip.duration.set(Math.max(1, this.tick - this.useClip.tick.get() + 1));
        }
        else
        {
            this.useClip = null;
        }
    }

    private void trackContainer(ServerPlayerEntity player)
    {
        if (this.interactClip == null)
        {
            return;
        }

        if (player.currentScreenHandler != player.playerScreenHandler)
        {
            this.interactClip.duration.set(Math.max(1, this.tick - this.interactClip.tick.get() + 1));
        }
        else
        {
            this.interactClip = null;
        }
    }
}
