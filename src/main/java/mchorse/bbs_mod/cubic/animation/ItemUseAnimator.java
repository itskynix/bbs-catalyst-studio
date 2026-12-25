package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.UseAction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class ItemUseAnimator
{
    public static final String LEFT = "_left";
    public static final List<String> NAMES = List.of(
        "consume", "consume_left", "shoot", "block", "block_left", "spear", "spear_left", "spyglass", "spyglass_left",
        "horn", "horn_left", "crossbow", "crossbow_left", "crossbow_hold", "crossbow_hold_left", "brush", "brush_left"
    );

    private final Map<String, ActionPlayback> playbacks = new HashMap<>();
    private final Track main = new Track();
    private final Track off = new Track();

    public static String nameOf(UseAction action)
    {
        return switch (action)
        {
            case EAT, DRINK -> "consume";
            case BOW -> "shoot";
            case BLOCK -> "block";
            case SPEAR -> "spear";
            case SPYGLASS -> "spyglass";
            case TOOT_HORN -> "horn";
            case CROSSBOW -> "crossbow";
            case BRUSH -> "brush";
            default -> "";
        };
    }

    public static float tickOf(ActionPlayback playback, float elapsed)
    {
        float length = (float) playback.action.getLength() * 20F;
        float tick = Math.max(0F, elapsed) * playback.config.speed;

        if (length <= 0F)
        {
            return 0F;
        }

        return playback.config.effectiveMode() == ActionConfig.PlaybackMode.LOOP ? tick % length : Math.min(tick, length);
    }

    public void setup(Function<String, ActionPlayback> factory)
    {
        this.playbacks.clear();

        for (String name : NAMES)
        {
            ActionPlayback playback = factory.apply(name);

            if (playback != null)
            {
                this.playbacks.put(name, playback);
            }
        }
    }

    public ActionPlayback get(UseAction action, boolean mainHand)
    {
        return this.playbacks.get(nameOf(action) + (mainHand ? "" : LEFT));
    }

    public void apply(IEntity target, IModel model, float transition)
    {
        if (target == null || this.playbacks.isEmpty())
        {
            return;
        }

        this.apply(target, model, this.main, true, transition);
        this.apply(target, model, this.off, false, transition);
    }

    private void apply(IEntity target, IModel model, Track track, boolean mainHand, float transition)
    {
        ItemUsePose.Use use = ItemUsePose.get(target, mainHand, transition);
        ActionPlayback playback = use == null ? this.held(target, mainHand) : this.get(use.action(), mainHand);
        float now = target.getAge() + transition;

        if (playback != null)
        {
            track.begin(playback, use == null ? -1F : use.elapsed(), now);
        }

        float weight = track.getWeight(now, playback != null);

        if (weight <= 0F)
        {
            return;
        }

        model.apply(target, track.playback.action, tickOf(track.playback, track.elapsed), weight, transition, true);
    }

    private ActionPlayback held(IEntity target, boolean mainHand)
    {
        ItemStack stack = target.getEquipmentStack(mainHand ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);

        if (ItemUsePose.get(target, !mainHand) != null || !(stack.getItem() instanceof CrossbowItem) || !CrossbowItem.isCharged(stack))
        {
            return null;
        }

        return this.playbacks.get("crossbow_hold" + (mainHand ? "" : LEFT));
    }

    private static class Track
    {
        private ActionPlayback playback;
        private float elapsed;
        private float weight;
        private float since;
        private float seen = Float.NEGATIVE_INFINITY;
        private float from;

        private void begin(ActionPlayback playback, float elapsed, float now)
        {
            boolean timed = elapsed >= 0F;
            boolean gone = now < this.seen || now - this.seen > Math.max(playback.config.fade, 1F);

            if (this.playback != playback || gone || timed && elapsed < this.elapsed)
            {
                this.from = this.playback == playback && !gone ? this.weight : 0F;
                this.since = now;
            }

            this.playback = playback;
            this.elapsed = timed ? elapsed : now - this.since;
            this.seen = now;
        }

        private float getWeight(float now, boolean active)
        {
            if (this.playback == null)
            {
                return 0F;
            }

            float fade = Math.max(this.playback.config.fade, 0.01F);

            if (active)
            {
                this.weight = Math.max(HandHold.ease(this.elapsed / fade), this.from);

                return this.weight;
            }

            float gone = now - this.seen;

            return gone < 0F || gone >= fade ? 0F : this.weight * (1F - HandHold.ease(gone / fade));
        }
    }
}
