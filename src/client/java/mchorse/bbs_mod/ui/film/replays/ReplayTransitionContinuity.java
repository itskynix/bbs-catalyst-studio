package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.actions.ActionRelocation;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

import java.util.List;

final class ReplayTransitionContinuity
{
    private static final TrackId ROOT_ANCHOR = TrackId.property("", "anchor");
    private static final List<EquipmentSlot> EQUIPMENT = List.of(EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
        EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    @SuppressWarnings("unchecked")
    private static KeyframeChannel<Anchor> anchorChannel(Replay replay)
    {
        return (KeyframeChannel<Anchor>) replay.properties.get(ROOT_ANCHOR);
    }

    static boolean supportsAnchors(Replay replay)
    {
        KeyframeChannel<Anchor> channel = anchorChannel(replay);

        if (replay.properties.tracks.entrySet().stream().anyMatch(entry -> !ROOT_ANCHOR.equals(entry.getKey())
            && entry.getValue().getFactory() == KeyframeFactories.ANCHOR && !entry.getValue().isEmpty()))
        {
            return false;
        }

        if (channel == null)
        {
            return true;
        }

        Anchor first = anchorAt(replay, 0F);

        return channel.getLoops().isEmpty() && channel.getKeyframes().stream().allMatch(key -> first.hasSameTarget(key.getValue()));
    }

    static boolean compatibleAnchors(Replay source, Replay target)
    {
        Anchor first = anchorAt(source, 0F);
        Anchor second = anchorAt(target, 0F);

        return first.hasSameTarget(second) && (!first.hasTarget() || !pointsAt(first, source, target));
    }

    static Anchor anchorAt(Replay replay, float tick)
    {
        KeyframeChannel<Anchor> channel = anchorChannel(replay);
        Anchor initial = replay.form.get().anchor.getOriginalValue();

        return channel == null ? initial.copy() : channel.interpolate(tick, initial).copy();
    }

    static boolean anchorsResolved(Film film, Replay source, Replay target)
    {
        Anchor anchor = anchorAt(source, 0F);

        if (!compatibleAnchors(source, target))
        {
            return false;
        }

        if (!anchor.hasTarget())
        {
            return true;
        }

        Replay linked = film.replays.getById(anchor.replay);

        return linked != null && linked.enabled.get();
    }

    private static boolean pointsAt(Anchor anchor, Replay source, Replay target)
    {
        return anchor.replay.equals(source.getId()) || anchor.replay.equals(target.getId());
    }

    static boolean hasDependents(Film film, Replay source, Replay target)
    {
        for (Clip camera : film.camera.get())
        {
            if (references(camera, source, target))
            {
                return true;
            }
        }

        for (Replay candidate : film.replays.getList())
        {
            if (candidate == source || candidate == target)
            {
                continue;
            }

            if (formDepends(candidate.form.get(), source, target) || pointsAt(candidate.lookAtTarget.get(), source, target)
                || pointsAt(candidate.aiFollowTarget.get(), source, target))
            {
                return true;
            }

            for (KeyframeChannel<?> channel : candidate.properties.tracks.values())
            {
                if (channel.getFactory() == KeyframeFactories.ANCHOR && channel.getKeyframes().stream()
                    .anyMatch(key -> key.getValue() instanceof Anchor anchor && pointsAt(anchor, source, target)))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean references(BaseValue value, Replay source, Replay target)
    {
        if (value instanceof ValueString string)
        {
            return pointsAt(string.get(), source, target);
        }

        return value instanceof BaseValueGroup group && group.getAll().stream().anyMatch(child -> references(child, source, target));
    }

    private static boolean formDepends(Form form, Replay source, Replay target)
    {
        if (form == null)
        {
            return false;
        }

        if (pointsAt(form.anchor.getOriginalValue(), source, target))
        {
            return true;
        }

        return formDependsOnChildren(form, source, target);
    }

    private static boolean pointsAt(String id, Replay source, Replay target)
    {
        return id.equals(source.getId()) || id.equals(target.getId());
    }

    private static boolean formDependsOnChildren(Form form, Replay source, Replay target)
    {
        return form.parts.getAllTyped().stream().anyMatch(part -> formDepends(part.getForm(), source, target));
    }

    @SuppressWarnings("unchecked")
    static KeyframeChannel<Anchor> createAnchorTrack(Replay output)
    {
        return (KeyframeChannel<Anchor>) output.properties.register(ROOT_ANCHOR, KeyframeFactories.ANCHOR);
    }

    static void equipment(ReplayTransition.Plan plan, IEntity entity, float tick)
    {
        ReplayKeyframes keys = tick < plan.end() ? plan.source.keyframes : plan.target.keyframes;
        float sourceTime = tick < plan.end() ? Math.min(tick, plan.exit) : plan.entry + tick - plan.end();

        for (int i = 0; i < keys.hotbar.size(); i++)
        {
            entity.setHotbarStack(i, keys.hotbar.get(i).interpolate(sourceTime, ItemStack.EMPTY).copy());
        }

        entity.setEquipmentStack(EquipmentSlot.MAINHAND, keys.getMainHandStack(sourceTime).copy());

        for (EquipmentSlot slot : EQUIPMENT)
        {
            entity.setEquipmentStack(slot, keys.getEquipmentChannel(slot).interpolate(sourceTime, ItemStack.EMPTY).copy());
        }
    }

    static void bake(ReplayTransition.Plan plan, Replay output, ActionRelocation relocation)
    {
        ReplayKeyframes a = plan.source.keyframes;
        ReplayKeyframes b = plan.target.keyframes;
        ReplayKeyframes c = output.keyframes;

        for (int i = 0; i < c.hotbar.size(); i++)
        {
            stitch(plan, c.hotbar.get(i), a.hotbar.get(i), b.hotbar.get(i), ItemStack.EMPTY);
        }

        for (EquipmentSlot slot : EQUIPMENT)
        {
            stitch(plan, c.getEquipmentChannel(slot), a.getEquipmentChannel(slot), b.getEquipmentChannel(slot), ItemStack.EMPTY);
        }

        stitch(plan, c.selectedSlot, a.selectedSlot, b.selectedSlot, 0);
        stitch(plan, c.grounded, a.grounded, b.grounded, 0D);
        stitch(plan, c.sprinting, a.sprinting, b.sprinting, 0D);
        stitch(plan, c.sneaking, a.sneaking, b.sneaking, 0D);
        copyActions(plan, output, relocation);
    }

    private static <T> void stitch(ReplayTransition.Plan plan, KeyframeChannel<T> output, KeyframeChannel<T> source, KeyframeChannel<T> target, T fallback)
    {
        if (source.isEmpty() && target.isEmpty())
        {
            return;
        }

        for (Keyframe<T> key : source.getKeyframes())
        {
            if (key.getTick() < plan.exit)
            {
                put(output, key.getTick(), key.getValue());
            }
        }

        put(output, plan.exit, source.interpolate(plan.exit, fallback));
        put(output, plan.end(), target.interpolate(plan.entry, fallback));

        for (Keyframe<T> key : target.getKeyframes())
        {
            if (key.getTick() > plan.entry)
            {
                put(output, plan.end() + (key.getTick() - plan.entry), key.getValue());
            }
        }

        output.sync();
    }

    static <T> void put(KeyframeChannel<T> channel, float tick, T value)
    {
        Keyframe<T> key = new Keyframe<>("", channel.getFactory(), tick, channel.getFactory().copy(value));

        key.getInterpolation().setInterp(Interpolations.CONST);
        channel.add(key);
    }

    private static void copyActions(ReplayTransition.Plan plan, Replay output, ActionRelocation relocation)
    {
        for (Clip clip : plan.source.actions.get())
        {
            int remaining = (int) Math.floor(plan.exit) - clip.tick.get() + 1;

            if (remaining > 0)
            {
                Clip copy = clip.copy();

                copy.duration.set(Math.min(copy.duration.get(), remaining));
                output.actions.addClip(copy);
            }
        }

        for (Clip clip : plan.target.actions.get())
        {
            if (clip.tick.get() < plan.entry || (!relocation.isIdentity() && clip instanceof CommandActionClip))
            {
                continue;
            }

            Clip copy = clip.copy();

            copy.tick.set((int) Math.ceil(plan.end() + (clip.tick.get() - plan.entry)));

            if (copy instanceof ActionClip action && !relocation.isIdentity())
            {
                action.relocate(relocation);
            }

            output.actions.addClip(copy);
        }
    }

}
