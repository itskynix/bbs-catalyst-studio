package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.utils.DataPath;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class ActionManager
{
    private List<ActionPlayer> players = new ArrayList<>();
    private Map<ServerPlayerEntity, ActionRecorder> recorders = new HashMap<>();
    private Map<ServerWorld, DamageControl> dc = new HashMap<>();

    public void reset()
    {
        for (ActionPlayer player : this.players)
        {
            player.stop();
        }

        for (ActionRecorder recorder : this.recorders.values())
        {
            recorder.restoreInventory();
            this.stopDamage(recorder.getWorld(), recorder);
        }

        this.players.clear();
        this.recorders.clear();

        List<DamageControl> remaining = new ArrayList<>(this.dc.values());

        this.dc.clear();

        for (DamageControl control : remaining)
        {
            control.restore();
        }
    }

    public void stopFor(ServerPlayerEntity player)
    {
        this.players.removeIf((next) ->
        {
            if (next.isPlayedBy(player))
            {
                next.stop();

                return true;
            }

            return false;
        });

        ActionRecorder recorder = this.recorders.remove(player);

        if (recorder != null)
        {
            recorder.restoreInventory();
            this.stopDamage(recorder.getWorld(), recorder);
        }
    }

    public void tick()
    {
        this.players.removeIf((player) ->
        {
            boolean tick = player.tick();

            if (tick)
            {
                player.stop();
            }

            return tick;
        });

        for (Map.Entry<ServerPlayerEntity, ActionRecorder> entry : this.recorders.entrySet())
        {
            entry.getValue().tick(entry.getKey());
        }
    }

    public void syncData(String filmId, DataPath key, BaseType data)
    {
        for (ActionPlayer player : this.players)
        {
            if (player.film.getId().equals(filmId))
            {
                player.syncData(key, data);
            }
        }
    }

    public ActionPlayer getPlayer(String filmId)
    {
        for (ActionPlayer player : this.players)
        {
            if (player.film.getId().equals(filmId))
            {
                return player;
            }
        }

        return null;
    }

    public ActionPlayer play(ServerPlayerEntity serverPlayer, ServerWorld world, Film film, int tick)
    {
        return this.play(serverPlayer, world, film, tick, 0, -1, PlayerType.NORMAL);
    }

    public ActionPlayer play(ServerPlayerEntity serverPlayer, ServerWorld world, Film film, int tick, PlayerType type)
    {
        return this.play(serverPlayer, world, film, tick, 0, -1, type);
    }

    public ActionPlayer play(ServerPlayerEntity serverPlayer, ServerWorld world, Film film, int tick, int countdown, int exception, PlayerType type)
    {
        if (film != null)
        {
            this.stop(film.getId());

            ActionPlayer player = new ActionPlayer(serverPlayer, world, film, tick, countdown, exception, type);

            this.players.add(player);

            player.init();

            this.trackDamage(world, player);
            OpenableTakeover.clear(world, film);

            return player;
        }

        return null;
    }

    public void stop(String filmId)
    {
        Iterator<ActionPlayer> it = this.players.iterator();

        while (it.hasNext())
        {
            ActionPlayer next = it.next();

            if (next.film.getId().equals(filmId))
            {
                next.stop();
                it.remove();
            }
        }
    }

    public void startRecording(Film film, ServerPlayerEntity entity, int tick, int countdown, int replayId)
    {
        this.beginRecording(film, entity, tick, countdown, replayId, 0, 0);
    }

    public ActionRecorder recordingFor(ServerPlayerEntity entity)
    {
        return this.recorders.get(entity);
    }

    public void beginRecording(Film film, ServerPlayerEntity entity, int tick, int countdown, int replayId, int token, int length)
    {
        ActionRecorder recorder = new ActionRecorder(film, entity, token == 0 ? tick : 0, countdown);

        if (token != 0)
        {
            recorder.beginRange(token, length, film.replays.getList().get(replayId).keyframes, tick);
        }

        this.play(entity, entity.getServerWorld(), film, tick, countdown, replayId, PlayerType.RECORDING);

        this.trackDamage(recorder.getWorld(), recorder);

        this.recorders.put(entity, recorder);
    }

    public void addAction(ServerPlayerEntity entity, Supplier<ActionClip> supplier)
    {
        ActionRecorder recorder = this.recorders.get(entity);

        if (recorder != null && supplier != null)
        {
            ActionClip actionClip = supplier.get();

            if (actionClip != null)
            {
                recorder.add(actionClip);
            }
        }
    }

    public ActionRecorder stopRecording(ServerPlayerEntity entity)
    {
        ActionRecorder remove = this.recorders.remove(entity);

        if (remove == null)
        {
            return null;
        }

        this.stop(remove.getFilm().getId());
        this.stopDamage(remove.getWorld(), remove);
        remove.restoreInventory();

        return remove;
    }

    public boolean isTracking()
    {
        return !this.dc.isEmpty();
    }

    public void trackDamage(ServerWorld world)
    {
        this.trackDamage(world, null);
    }

    public void trackDamage(ServerWorld world, Object owner)
    {
        this.dc.computeIfAbsent(world, DamageControl::new).acquire(owner);
    }

    public void stopDamage(ServerWorld world)
    {
        this.stopDamage(world, null);
    }

    public void stopDamage(ServerWorld world, Object owner)
    {
        DamageControl damageControl = this.dc.get(world);

        if (damageControl != null && damageControl.release(owner))
        {
            this.dc.remove(world);

            damageControl.restore();
        }
    }

    public void resetDamage(ServerWorld world)
    {
        DamageControl dc = this.dc.remove(world);

        if (dc != null)
        {
            dc.restore();
        }
    }

    public void restoreDamage(ServerWorld world)
    {
        DamageControl damageControl = this.dc.remove(world);

        if (damageControl != null)
        {
            damageControl.restore();
            this.dc.put(world, damageControl);

            for (ActionPlayer player : this.players)
            {
                if (player.getWorld() == world)
                {
                    OpenableTakeover.clear(world, player.film);
                }
            }
        }
    }

    public boolean isParticipant(java.util.UUID player)
    {
        for (ServerPlayerEntity recorder : this.recorders.keySet())
        {
            if (recorder.getUuid().equals(player))
            {
                return true;
            }
        }

        for (ActionPlayer next : this.players)
        {
            if (next.isPlayedBy(player))
            {
                return true;
            }
        }

        return false;
    }

    private boolean isForeignChange()
    {
        java.util.UUID cause = ChangeCause.get();

        return cause != null && !this.isParticipant(cause);
    }

    public void changedBlock(BlockPos pos, BlockState state, BlockEntity blockEntity)
    {
        boolean foreign = this.isForeignChange();

        for (DamageControl control : this.dc.values())
        {
            control.addBlock(pos, state, blockEntity, foreign);
        }
    }

    public boolean willRestore(ServerWorld world, BlockPos pos)
    {
        DamageControl control = this.dc.get(world);

        return control != null && control.hasBlock(pos);
    }

    public void forgetBlocks(BlockPos min, BlockPos max)
    {
        for (DamageControl control : this.dc.values())
        {
            control.forget(min, max);
        }
    }

    public void spawnedEntity(Entity entity)
    {
        if (this.dc.isEmpty() || this.isForeignChange())
        {
            return;
        }

        for (DamageControl control : this.dc.values())
        {
            control.addEntity(entity);
        }
    }
}
