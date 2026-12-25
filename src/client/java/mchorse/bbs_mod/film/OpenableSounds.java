package mchorse.bbs_mod.film;

import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.block.BlockState;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

final class OpenableSounds
{
    private static final float JUMP = 0.45F;
    private static final float STILL = 0.002F;
    private static final float FAST = 0.16F;
    private static final double SLIDE_JUMP = 1D;

    private static final Map<BlockPos, Lid> LIDS = new HashMap<>();
    private static final Map<IEntity, Slide> SLIDES = new HashMap<>();

    private static int clock;

    private static class Lid
    {
        private float openness;
        private float recent;
        private int seen;
        private MotionSound sound;
    }

    private static class Slide
    {
        private double x;
        private double y;
        private double z;
        private int seen;
        private MotionSound sound;
    }

    private OpenableSounds()
    {}

    static void tick(MinecraftClient mc)
    {
        clock += 1;

        if (mc.world != null && !mc.isPaused())
        {
            for (IEntity entity : DoorCollision.actors())
            {
                if (entity.getForm() instanceof OpenableForm form && form.sound.get())
                {
                    lid(mc, entity, form);
                }

                slide(mc, entity.getHold());
            }

            slide(mc, OpenableAnimator.liveHold());
        }

        for (Iterator<Lid> it = LIDS.values().iterator(); it.hasNext();)
        {
            Lid lid = it.next();

            if (lid.seen < clock)
            {
                stop(lid.sound);
                it.remove();
            }
        }

        for (Iterator<Slide> it = SLIDES.values().iterator(); it.hasNext();)
        {
            Slide slide = it.next();

            if (slide.seen < clock)
            {
                stop(slide.sound);
                it.remove();
            }
        }
    }

    private static void stop(MotionSound sound)
    {
        if (sound != null)
        {
            sound.stop();
        }
    }

    private static void lid(MinecraftClient mc, IEntity entity, OpenableForm form)
    {
        BlockPos key = BlockPos.ofFloored(entity.getX(), entity.getY() + 0.01D, entity.getZ());
        float openness = MathUtils.clamp(form.openness.get(), 0F, 1F);
        Lid lid = LIDS.get(key);

        if (lid == null)
        {
            lid = new Lid();
            lid.openness = openness;
            LIDS.put(key, lid);
        }
        else if (lid.seen == clock)
        {
            return;
        }

        float change = openness - lid.openness;
        float speed = Math.abs(change);
        boolean opens = lid.openness <= 0F && openness > 0F;
        boolean shuts = lid.openness > 0F && openness <= 0F;

        lid.openness = openness;
        lid.seen = clock;

        if (speed > JUMP)
        {
            return;
        }

        lid.recent = Math.max(speed, lid.recent * 0.75F);

        BlockState state = form.blockState.get();
        boolean wooden = OpenableModel.kindOf(state) != OpenableModel.Kind.SHULKER && !(state.getBlock() instanceof EnderChestBlock);

        if (shuts || opens && !wooden)
        {
            float force = MathUtils.clamp(lid.recent / FAST, 0F, 1F);

            mc.world.playSound(entity.getX(), entity.getY() + 0.5D, entity.getZ(), vanilla(state, opens), SoundCategory.BLOCKS, 0.2F + 0.4F * force, 0.85F + 0.2F * force, false);
        }

        if (wooden)
        {
            lid.sound = drive(mc, lid.sound, MotionSound.CREAK, entity, volume(speed), pitch(speed));
        }
    }

    private static SoundEvent vanilla(BlockState state, boolean opens)
    {
        if (state.getBlock() instanceof EnderChestBlock)
        {
            return opens ? SoundEvents.BLOCK_ENDER_CHEST_OPEN : SoundEvents.BLOCK_ENDER_CHEST_CLOSE;
        }

        return switch (OpenableModel.kindOf(state))
        {
            case SHULKER -> opens ? SoundEvents.BLOCK_SHULKER_BOX_OPEN : SoundEvents.BLOCK_SHULKER_BOX_CLOSE;
            case BARREL -> SoundEvents.BLOCK_BARREL_CLOSE;
            default -> SoundEvents.BLOCK_CHEST_CLOSE;
        };
    }

    static float volume(float speed)
    {
        return speed < STILL ? 0F : 0.16F + 0.5F * (float) Math.sqrt(MathUtils.clamp(speed / FAST, 0F, 1F));
    }

    static float pitch(float speed)
    {
        return 0.6F + 0.9F * (float) Math.sqrt(MathUtils.clamp(speed / FAST, 0F, 1F));
    }

    private static MotionSound drive(MinecraftClient mc, MotionSound sound, String id, IEntity entity, float volume, float pitch)
    {
        if (sound == null || sound.isDone())
        {
            if (volume <= 0F)
            {
                return null;
            }

            sound = new MotionSound(id);
            sound.drive(entity.getX(), entity.getY() + 0.5D, entity.getZ(), volume, pitch);
            mc.getSoundManager().play(sound);
        }

        sound.drive(entity.getX(), entity.getY() + 0.5D, entity.getZ(), volume, pitch);

        return sound;
    }

    private static void slide(MinecraftClient mc, HandHold hold)
    {
        IEntity target = hold == null ? null : hold.getPushed();

        if (target == null || !(target.getForm() instanceof BlockForm))
        {
            return;
        }

        Slide slide = SLIDES.get(target);

        if (slide == null)
        {
            slide = new Slide();
            slide.x = target.getX();
            slide.y = target.getY();
            slide.z = target.getZ();
            SLIDES.put(target, slide);
        }
        else if (slide.seen == clock)
        {
            return;
        }

        double moved = Math.hypot(Math.hypot(target.getX() - slide.x, target.getZ() - slide.z), target.getY() - slide.y);

        slide.x = target.getX();
        slide.y = target.getY();
        slide.z = target.getZ();
        slide.seen = clock;

        if (moved < SLIDE_JUMP)
        {
            float share = (float) Math.min(moved / HandHold.PUSH_SPEED, 1D);

            slide.sound = drive(mc, slide.sound, MotionSound.SCRAPE, target, share < 0.05F ? 0F : 0.15F + 0.45F * share, 0.75F + 0.35F * share);
        }
    }
}
