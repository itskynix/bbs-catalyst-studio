package mchorse.bbs_mod.client.renderer;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayItemUse;
import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.Map;
import java.util.WeakHashMap;

public class ItemUseEffects
{
    private static final Map<IEntity, int[]> LAST = new WeakHashMap<>();

    public static void tick(Replay replay, IEntity entity, int tick)
    {
        emit(replay, entity, tick, true);
        emit(replay, entity, tick, false);
    }

    public static void clear()
    {
        LAST.clear();
    }

    private static void emit(Replay replay, IEntity entity, int tick, boolean mainHand)
    {
        int[] last = LAST.computeIfAbsent(entity, (e) -> new int[] {Integer.MIN_VALUE, Integer.MIN_VALUE});
        int index = mainHand ? 0 : 1;
        int previous = last[index];

        last[index] = tick;

        if (tick != previous + 1)
        {
            return;
        }

        ItemUsePose.Use use = ReplayItemUse.compute(replay, tick, mainHand);

        if (use == null)
        {
            ItemUsePose.Use before = ReplayItemUse.compute(replay, tick - 1, mainHand);

            if (before != null && before.action() == UseAction.EAT)
            {
                spawn(entity, before.stack(), UseAction.EAT, 16);
                burp(entity, before.stack());
            }

            return;
        }

        if (use.action() != UseAction.EAT && use.action() != UseAction.DRINK)
        {
            return;
        }

        int left = Math.round(use.window() - use.elapsed());
        boolean due = VersionCompat.isSnack(use.stack());

        due |= left <= use.window() - 7F;

        if (due && left % 4 == 0)
        {
            spawn(entity, use.stack(), use.action(), 5);
        }
    }

    private static void spawn(IEntity entity, ItemStack stack, UseAction action, int count)
    {
        World world = entity.getWorld();

        if (world == null || stack.isEmpty())
        {
            return;
        }

        Random random = world.random;
        double x = entity.getX();
        double y = entity.getY() + entity.getEyeHeight();
        double z = entity.getZ();

        if (action == UseAction.DRINK)
        {
            playSound(world, x, y, z, stack.getDrinkSound(), 0.5F, random.nextFloat() * 0.1F + 0.9F);

            return;
        }

        float pitch = -entity.getPitch() * 0.017453292F;
        float yaw = -entity.getYaw() * 0.017453292F;

        for (int i = 0; i < count; i++)
        {
            Vec3d velocity = new Vec3d((random.nextFloat() - 0.5D) * 0.1D, Math.random() * 0.1D + 0.1D, 0D)
                .rotateX(pitch)
                .rotateY(yaw);
            Vec3d position = new Vec3d((random.nextFloat() - 0.5D) * 0.3D, -random.nextFloat() * 0.6D - 0.3D, 0.6D)
                .rotateX(pitch)
                .rotateY(yaw)
                .add(x, y, z);

            world.addParticle(new ItemStackParticleEffect(ParticleTypes.ITEM, stack), position.x, position.y, position.z, velocity.x, velocity.y + 0.05D, velocity.z);
        }

        playSound(world, x, y, z, stack.getEatSound(),
            0.5F + 0.5F * random.nextInt(2),
            (random.nextFloat() - random.nextFloat()) * 0.2F + 1F);
    }

    private static void playSound(World world, double x, double y, double z, SoundEvent sound, float volume, float pitch)
    {
        if (sound != null && world instanceof ClientWorld clientWorld)
        {
            clientWorld.playSound(x, y, z, sound, SoundCategory.PLAYERS, volume, pitch, false);
        }
    }

    private static void burp(IEntity entity, ItemStack stack)
    {
        World world = entity.getWorld();

        if (world == null || !VersionCompat.isFood(stack))
        {
            return;
        }

        playSound(world, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ENTITY_PLAYER_BURP, 0.5F, world.random.nextFloat() * 0.1F + 0.9F);
    }
}
