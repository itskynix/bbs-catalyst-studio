package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.world.WorldBlockChange;
import mchorse.bbs_mod.film.world.WorldEventBlock;
import mchorse.bbs_mod.film.world.WorldTimeline;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.List;

public class WorldChangePlayer implements WorldTimeline.IWorldChangeBridge
{
    private static boolean applying;

    public static boolean isApplying()
    {
        return applying;
    }

    @Override
    public void apply(WorldEventBlock block, float tick)
    {
        if (!block.enabled)
        {
            this.reset(block);

            return;
        }

        float local = tick - block.startTick;

        if (block.isMobDeath())
        {
            this.playDeath(block, local);

            return;
        }

        this.moveTo(block, this.countUntil(block.changes, local));
    }

    @Override
    public void reset(WorldEventBlock block)
    {
        if (block.isMobDeath())
        {
            block.appliedChanges = 0;
        }
        else if (block.appliedChanges > 0)
        {
            this.moveTo(block, 0);
        }
    }

    private int countUntil(List<WorldBlockChange> changes, float local)
    {
        int low = 0;
        int high = changes.size();

        while (low < high)
        {
            int mid = (low + high) >>> 1;

            if (changes.get(mid).tick <= local)
            {
                low = mid + 1;
            }
            else
            {
                high = mid;
            }
        }

        return low;
    }

    private void moveTo(WorldEventBlock block, int target)
    {
        int current = Math.min(block.appliedChanges, block.changes.size());

        if (target == current)
        {
            block.appliedChanges = current;

            return;
        }

        ClientWorld world = MinecraftClient.getInstance().world;

        if (world == null)
        {
            block.appliedChanges = 0;

            return;
        }

        applying = true;

        try
        {
            if (target > current)
            {
                for (int i = current; i < target; i++)
                {
                    this.set(world, block.changes.get(i), true);
                }
            }
            else
            {
                for (int i = current - 1; i >= target; i--)
                {
                    this.set(world, block.changes.get(i), false);
                }
            }
        }
        finally
        {
            applying = false;
        }

        block.appliedChanges = target;

        if (current == 0 && target > 0 && WorldEventBlock.TYPE_EXPLOSION.equals(block.operationType))
        {
            world.addParticle(ParticleTypes.EXPLOSION_EMITTER, block.originX, block.originY, block.originZ, 1D, 0D, 0D);
            net.minecraft.sound.SoundEvent sound = Registries.SOUND_EVENT.get(Identifier.tryParse("entity.generic.explode"));

            if (sound != null)
            {
                world.playSound(block.originX, block.originY, block.originZ, sound, SoundCategory.BLOCKS, 4F, 1F, false);
            }
        }
    }

    private void playDeath(WorldEventBlock block, float local)
    {
        if (local < block.deathAt || local > block.duration)
        {
            block.appliedChanges = 0;

            return;
        }

        if (block.appliedChanges > 0)
        {
            return;
        }

        block.appliedChanges = 1;

        ClientWorld world = MinecraftClient.getInstance().world;
        Identifier id = Identifier.tryParse(block.entityType);

        if (world == null || id == null)
        {
            return;
        }

        EntityType<?> type = Registries.ENTITY_TYPE.getOrEmpty(id).orElse(null);

        if (type == null)
        {
            return;
        }

        try
        {
            net.minecraft.entity.Entity entity = type.create(world);

            if (entity instanceof LivingEntity living)
            {
                living.setPosition(block.originX, block.originY, block.originZ);
                living.handleStatus((byte) 3);

                for (int i = 0; i < 20; i++)
                {
                    double ox = (world.random.nextDouble() - 0.5D) * living.getWidth();
                    double oy = world.random.nextDouble() * living.getHeight();
                    double oz = (world.random.nextDouble() - 0.5D) * living.getWidth();

                    world.addParticle(ParticleTypes.POOF, block.originX + ox, block.originY + oy, block.originZ + oz, 0D, 0.02D, 0D);
                }
            }
        }
        catch (Exception e)
        {}
    }

    private void set(ClientWorld world, WorldBlockChange change, boolean forward)
    {
        BlockPos pos = new BlockPos(change.x, change.y, change.z);

        if (world.isChunkLoaded(pos))
        {
            world.setBlockState(pos, forward ? change.to : change.from, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
    }
}
