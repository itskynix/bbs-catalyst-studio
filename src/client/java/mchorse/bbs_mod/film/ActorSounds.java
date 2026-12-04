package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.api.client.events.FilmEvents;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public class ActorSounds
{
    private static final double MAX_STEP_DISTANCE = 4D;

    private static final Map<BaseFilmController, Integer> lastTicks = new WeakHashMap<>();
    private static final Map<IEntity, State> states = new WeakHashMap<>();
    private static final Map<String, Optional<SoundEvent>> mobSounds = new HashMap<>();

    private static boolean reported;

    public static void init()
    {
        FilmEvents.TICK_AFTER.register(ActorSounds::tick);
    }

    private static void tick(BaseFilmController controller, int ticks)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;

        if (world == null || controller.film == null || !BBSModClient.getMinecraftSoundCapture().isActive())
        {
            lastTicks.remove(controller);
            reported = false;

            return;
        }

        Integer last = lastTicks.put(controller, ticks);

        if (last != null && last == ticks)
        {
            return;
        }

        boolean playing = last != null && ticks > last && ticks - last <= 5;
        Map<String, Integer> actors = controller.getActors();
        Map<String, IEntity> entities = controller.getEntities();

        if (playing && !reported)
        {
            reported = true;

            mchorse.bbs_mod.BBSMod.LOGGER.info("[BBS] Actor sounds: {} replays, {} entities, {} actors, step {}", controller.film.replays.getList().size(), entities.size(), actors == null ? 0 : actors.size(), ticks - last);
        }

        for (Replay replay : controller.film.replays.getList())
        {
            IEntity entity = entities.get(replay.getId());

            if (entity == null)
            {
                continue;
            }

            State state = states.computeIfAbsent(entity, (k) -> new State());

            if (playing)
            {
                try
                {
                    play(world, controller, replay, entity, state, ticks, actors == null || !actors.containsKey(replay.getId()));
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            }

            state.remember(entity);
        }
    }

    private static void play(ClientWorld world, BaseFilmController controller, Replay replay, IEntity entity, State state, int ticks, boolean voiced)
    {
        Form form = entity.getForm();
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();

        if (state.valid)
        {
            double dx = x - state.x;
            double dz = z - state.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);

            if (horizontal > MAX_STEP_DISTANCE)
            {
                state.walked = 0D;
                state.nextStep = 1D;
            }
            else if ((entity.isOnGround() || (Math.abs(y - state.y) < 0.05D && !world.getBlockState(BlockPos.ofFloored(x, y - 0.2D, z)).isAir())) && !entity.isSneaking() && horizontal > 0.001D)
            {
                state.walked += horizontal * 0.6D;

                if (state.walked > state.nextStep)
                {
                    state.nextStep = state.walked + 1D;

                    step(world, form, x, y, z);
                }
            }

            if (voiced && entity.getHurtTimer() > 0 && state.hurt <= 0 && entity.getHealth() > 0F && entity.getDeathTime() <= 0)
            {
                SoundEvent hurt = mobSound(form, "hurt");

                playAt(world, x, y, z, hurt == null ? SoundEvents.ENTITY_PLAYER_HURT : hurt, 1F, voicePitch(world));
            }

            if (voiced && entity.getDeathTime() > 0 && state.death <= 0)
            {
                SoundEvent death = mobSound(form, "death");

                playAt(world, x, y, z, death == null ? SoundEvents.ENTITY_PLAYER_DEATH : death, 1F, voicePitch(world));
            }
        }

        int tick = replay.getTick((int) Math.floor(controller.replayTime(replay, ticks, 0F)));

        if (tick != state.actionTick)
        {
            state.actionTick = tick;

            blockActions(world, replay, tick);
        }
    }

    private static void blockActions(ClientWorld world, Replay replay, int tick)
    {
        List<Clip> clips = replay.actions.getClips(tick);

        for (Clip clip : clips)
        {
            if (clip instanceof PlaceBlockActionClip place && clip.tick.get() == tick)
            {
                BlockState block = place.state.get();

                if (block == null || block.isAir())
                {
                    continue;
                }

                BlockSoundGroup group = block.getSoundGroup();

                playAt(world, place.x.get() + 0.5D, place.y.get() + 0.5D, place.z.get() + 0.5D, group.getPlaceSound(), SoundCategory.BLOCKS, (group.getVolume() + 1F) / 2F, group.getPitch() * 0.8F);
            }
            else if (clip instanceof BreakBlockActionClip breaking && (tick - clip.tick.get()) % 4 == 0 && breaking.progress.get() >= 0)
            {
                BlockPos pos = new BlockPos(breaking.x.get(), breaking.y.get(), breaking.z.get());
                BlockState block = world.getBlockState(pos);

                if (block.isAir())
                {
                    continue;
                }

                BlockSoundGroup group = block.getSoundGroup();

                playAt(world, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, group.getHitSound(), SoundCategory.BLOCKS, (group.getVolume() + 1F) / 8F, group.getPitch() * 0.5F);
            }
        }
    }

    private static void step(ClientWorld world, Form form, double x, double y, double z)
    {
        SoundEvent mob = mobSound(form, "step");

        if (mob != null)
        {
            playAt(world, x, y, z, mob, 0.15F, 1F);

            return;
        }

        BlockPos below = BlockPos.ofFloored(x, y - 0.2D, z);
        BlockState block = world.getBlockState(below);
        BlockState above = world.getBlockState(below.up());

        if (above.isIn(BlockTags.INSIDE_STEP_SOUND_BLOCKS))
        {
            block = above;
        }

        if (block.isAir())
        {
            return;
        }

        BlockSoundGroup group = block.getSoundGroup();

        playAt(world, x, y, z, group.getStepSound(), group.getVolume() * 0.15F, group.getPitch());
    }

    private static SoundEvent mobSound(Form form, String kind)
    {
        if (!(form instanceof MobForm mob))
        {
            return null;
        }

        String id = mob.mobID.get();

        if (id == null || id.isEmpty())
        {
            return null;
        }

        return mobSounds.computeIfAbsent(id + "#" + kind, (key) ->
        {
            try
            {
                Identifier entity = Ids.of(id);

                if (entity.getPath().equals("player"))
                {
                    return Optional.empty();
                }

                Identifier sound = Ids.of(entity.getNamespace(), "entity." + entity.getPath() + "." + kind);

                return Optional.ofNullable(Registries.SOUND_EVENT.get(sound));
            }
            catch (Exception e)
            {
                return Optional.empty();
            }
        }).orElse(null);
    }

    private static float voicePitch(ClientWorld world)
    {
        return (world.random.nextFloat() - world.random.nextFloat()) * 0.2F + 1F;
    }

    private static void playAt(ClientWorld world, double x, double y, double z, SoundEvent sound, float volume, float pitch)
    {
        playAt(world, x, y, z, sound, SoundCategory.PLAYERS, volume, pitch);
    }

    private static void playAt(ClientWorld world, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch)
    {
        if (sound != null)
        {
            world.playSound(x, y, z, sound, category, volume, pitch, false);
        }
    }

    private static class State
    {
        private boolean valid;
        private double x;
        private double y;
        private double z;
        private double walked;
        private double nextStep = 1D;
        private int hurt;
        private int death;
        private int actionTick = Integer.MIN_VALUE;

        private void remember(IEntity entity)
        {
            this.valid = true;
            this.x = entity.getX();
            this.y = entity.getY();
            this.z = entity.getZ();
            this.hurt = entity.getHurtTimer();
            this.death = entity.getDeathTime();
        }
    }
}
