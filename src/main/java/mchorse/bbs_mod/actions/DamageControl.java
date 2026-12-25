package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.entity.ActorEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DamageControl
{
    private static final int PRUNE_FLOOR = 256;

    private Map<BlockPos, BlockCapture> blocks = new LinkedHashMap<>();
    private List<Entity> entities = new ArrayList<>();
    private int pruneAt = PRUNE_FLOOR;

    private Set<Object> owners = Collections.newSetFromMap(new IdentityHashMap<>());
    private int manualHolds;

    private ServerWorld world;

    public boolean enable;

    public DamageControl(ServerWorld world)
    {
        this.world = world;
        this.enable = BBSSettings.damageControl.get();
    }

    public void acquire(Object owner)
    {
        if (owner == null)
        {
            this.manualHolds += 1;
        }
        else
        {
            this.owners.add(owner);
        }
    }

    public boolean release(Object owner)
    {
        if (owner == null)
        {
            if (this.manualHolds > 0)
            {
                this.manualHolds -= 1;
            }
        }
        else
        {
            this.owners.remove(owner);
        }

        return this.owners.isEmpty() && this.manualHolds <= 0;
    }

    public void addBlock(BlockPos pos, BlockState state, BlockEntity entity, boolean foreign)
    {
        if (!this.enable)
        {
            return;
        }

        if (foreign)
        {
            this.blocks.remove(pos);

            return;
        }

        if (this.blocks.containsKey(pos))
        {
            return;
        }

        BlockPos key = new BlockPos(pos);

        this.blocks.put(key, new BlockCapture(key, state, entity == null ? null : VersionCompat.createNbtWithId(entity)));
    }

    public boolean hasBlock(BlockPos pos)
    {
        return this.blocks.containsKey(pos);
    }

    public void forget(BlockPos min, BlockPos max)
    {
        this.blocks.keySet().removeIf((pos) ->
            pos.getX() >= min.getX() && pos.getX() <= max.getX() &&
            pos.getY() >= min.getY() && pos.getY() <= max.getY() &&
            pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ());
    }

    public void addEntity(Entity entity)
    {
        if (!this.enable)
        {
            return;
        }

        if (entity instanceof ActorEntity)
        {
            return;
        }

        if (this.entities.size() >= this.pruneAt)
        {
            this.entities.removeIf(Entity::isRemoved);
            this.pruneAt = Math.max(PRUNE_FLOOR, this.entities.size() * 2);
        }

        this.entities.add(entity);
    }

    public void restore()
    {
        try
        {
            for (BlockCapture block : new ArrayList<>(this.blocks.values()))
            {
                this.restoreBlock(block);
            }

            for (Entity entity : new ArrayList<>(this.entities))
            {
                try
                {
                    if (!entity.isRemoved())
                    {
                        entity.remove(Entity.RemovalReason.DISCARDED);
                    }
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            }
        }
        finally
        {
            this.blocks.clear();
            this.entities.clear();
        }
    }

    private void restoreBlock(BlockCapture block)
    {
        try
        {
            this.world.setBlockState(block.pos, block.lastState, 2);

            if (block.blockEntity != null)
            {
                BlockEntity blockEntity = VersionCompat.createBlockEntity(this.world, block.pos, block.lastState, block.blockEntity);

                if (blockEntity != null)
                {
                    this.world.addBlockEntity(blockEntity);
                }
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private static class BlockCapture
    {
        public BlockPos pos;
        public BlockState lastState;
        public NbtCompound blockEntity;

        public BlockCapture(BlockPos pos, BlockState lastState, NbtCompound blockEntity)
        {
            this.pos = pos;
            this.lastState = lastState;
            this.blockEntity = blockEntity;
        }
    }
}
