package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.utils.clips.Clips;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.server.world.ServerWorld;

public class ActionRecorder
{
    private Film film;
    private ServerPlayerEntity entity;
    private ServerWorld world;
    private Clips clips = new Clips("...", BBSMod.getFactoryActionClips());
    private int tick;
    private int countdown;
    private int initialTick;

    private UseItemActionClip useClip;

    private InteractBlockActionClip interactClip;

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
        if (this.countdown > 0)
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