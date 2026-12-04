package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class OpenableAuto
{
    private static final int PATH_TAIL = 200 + 30 + 2;

    private static Opener live;
    private static Object liveSource;
    private static double lastX;
    private static double lastZ;

    private OpenableAuto()
    {}

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register((mc) -> tick());
    }


    private static Form recordedForm(MinecraftClient mc)
    {
        Morph morph = mc.player == null ? null : Morph.getMorph(mc.player);
        Form worn = morph == null ? null : morph.getForm();

        if (worn != null && worn.autoOpen.get())
        {
            return worn;
        }

        Recorder recorder = BBSModClient.getFilms().getRecorder();

        if (recorder != null && recorder.film != null)
        {
            List<Replay> replays = recorder.film.replays.getList();
            Replay replay = recorder.exception >= 0 && recorder.exception < replays.size() ? replays.get(recorder.exception) : null;
            Form form = replay == null ? null : replay.form.get();

            if (form != null && form.autoOpen.get())
            {
                return form;
            }
        }

        return null;
    }

    private static void tick()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null || mc.player == null)
        {
            live = null;

            return;
        }

        Form settings = recordedForm(mc);
        OpenableAnimator.Target target = settings == null ? null : OpenableAnimator.target();

        if (target == null || OpenableAnimator.isDragging())
        {
            live = null;

            return;
        }

        Recorder recorder = BBSModClient.getFilms().getRecorder();

        if (recorder != null && (recorder.hasNotStarted() || recorder.tick < 0))
        {
            return;
        }

        double x = mc.player.getX();
        double y = mc.player.getY();
        double z = mc.player.getZ();
        int tick = target.tick().getAsInt();

        Object source = recorder != null ? recorder : target.film();

        if (live != null && tick == live.lastTick)
        {
            return;
        }

        if (live == null || live.film != target.film() || liveSource != source || tick < live.lastTick)
        {
            liveSource = source;
            live = new Opener(target.film(), target.entity());
            live.index(tick);
            lastX = x;
            lastZ = z;
        }

        List<List<BlockPos>> taken = new ArrayList<>();

        live.claimFuture = true;
        live.step(mc, settings, tick, x, y, z, x - lastX, z - lastZ, taken);
        live.lastTick = tick;
        lastX = x;
        lastZ = z;

        if (!taken.isEmpty())
        {
            for (List<BlockPos> positions : taken)
            {
                ClientNetwork.sendOpenableTakeover(positions);
            }

            target.rebuild().run();
        }
    }


    public static int openAlongPaths(UIFilmPanel panel, List<Replay> replays)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Film film = panel.getData();

        if (film == null || mc.world == null)
        {
            return 0;
        }

        List<List<BlockPos>> taken = new ArrayList<>();
        int opened = 0;

        for (Replay replay : replays)
        {
            Form settings = replay.form.get();

            if (settings == null || settings instanceof BlockForm || replay.keyframes.x.isEmpty())
            {
                continue;
            }

            int length = (int) Math.ceil(Math.max(replay.keyframes.x.getLength(), replay.keyframes.z.getLength()));
            int end = length + PATH_TAIL;
            Opener opener = new Opener(film, null);
            double prevX = replay.keyframes.x.interpolateDouble(0);
            double prevZ = replay.keyframes.z.interpolateDouble(0);

            opener.index(0);

            for (int tick = 0; tick <= end; tick++)
            {
                int at = Math.min(tick, length);
                double x = replay.keyframes.x.interpolateDouble(at);
                double y = replay.keyframes.y.interpolateDouble(at);
                double z = replay.keyframes.z.interpolateDouble(at);

                opener.step(mc, settings, tick, x, y, z, x - prevX, z - prevZ, taken);
                prevX = x;
                prevZ = z;
            }

            opened += opener.opened;
        }

        for (List<BlockPos> positions : taken)
        {
            ClientNetwork.sendOpenableTakeover(positions);
        }

        if (opened > 0 || !taken.isEmpty())
        {
            panel.getController().createEntities();

            for (BaseFilmController controller : new ArrayList<>(BBSModClient.getFilms().getControllers()))
            {
                if (controller.film == film)
                {
                    controller.createEntities();
                }
            }

            if (panel.replayEditor != null && panel.replayEditor.replaysList != null)
            {
                panel.replayEditor.replaysList.replays.refreshReplayList();
            }
        }

        return opened;
    }


    private static final DoorForm DEFAULTS = new DoorForm();

    private static class Door
    {
        Replay replay;
        DoorForm settings;
        double cx;
        double cz;
        int y;
        double[] swing;

        float value;
        float from;
        float to;
        float progress = 1F;
        int started = Integer.MIN_VALUE;
        int away;
        boolean ours;
        boolean claimed;
    }

    private static class Opener
    {
        final Film film;
        final Function<String, IEntity> entities;
        final Map<BlockPos, Door> doors = new HashMap<>();
        int opened;
        int lastTick = Integer.MIN_VALUE;
        boolean claimFuture;

        Opener(Film film, Function<String, IEntity> entities)
        {
            this.film = film;
            this.entities = entities;
        }

        private static boolean wanted(BlockState state)
        {
            OpenableModel.Kind kind = OpenableModel.kindOf(state);

            return kind == OpenableModel.Kind.DOOR || kind == OpenableModel.Kind.GATE;
        }

        private static boolean wantedInWorld(BlockState state)
        {
            return wanted(state) && OpenableModel.isHandOpenable(state);
        }

        void index(int tick)
        {
            for (Replay replay : this.film.replays.getList())
            {
                if (!(replay.form.get() instanceof BlockForm form) || !replay.enabled.get() || !wanted(form.blockState.get()))
                {
                    continue;
                }

                double x = replay.keyframes.x.interpolateDouble(0);
                double y = replay.keyframes.y.interpolateDouble(0);
                double z = replay.keyframes.z.interpolateDouble(0);
                BlockPos pos = BlockPos.ofFloored(x, y + 0.01D, z);

                if (this.doors.containsKey(pos))
                {
                    continue;
                }

                Door door = this.door(replay, form, pos);
                KeyframeChannel<?> channel = replay.properties.getOrCreate(form, "openness");
                Object value = channel == null || channel.isEmpty() ? null : channel.interpolate(tick);

                door.value = door.to = value instanceof Number number ? number.floatValue() : form.openness.get();
                this.doors.put(pos, door);
            }
        }

        private Door door(Replay replay, BlockForm form, BlockPos pos)
        {
            Door door = new Door();

            door.replay = replay;
            door.settings = form instanceof DoorForm settings ? settings : DEFAULTS;
            door.cx = pos.getX() + 0.5D;
            door.cz = pos.getZ() + 0.5D;
            door.y = pos.getY();
            door.swing = OpenableModel.swingSide(form.blockState.get());

            return door;
        }

        private static boolean near(Door door, double x, double y, double z, float radius)
        {
            double dx = x - door.cx;
            double dz = z - door.cz;

            return dx * dx + dz * dz <= radius * radius && y > door.y - 1.6D && y < door.y + 1.6D;
        }

        void step(MinecraftClient mc, Form settings, int tick, double x, double y, double z, double vx, double vz, List<List<BlockPos>> taken)
        {
            float worldRadius = DEFAULTS.autoOpenRadius.get();
            double worldLead = DEFAULTS.autoOpenTicks.get() + 2;

            this.discover(mc, settings, tick, x, y, z, x + vx * worldLead, z + vz * worldLead, worldRadius, taken);

            for (Door door : this.doors.values())
            {
                DoorForm options = door.settings;
                float radius = options.autoOpenRadius.get();
                int ticks = Math.max(1, options.autoOpenTicks.get());
                int delay = options.autoCloseDelay.get();
                double lead = ticks + 2;
                double ax = x + vx * lead;
                double az = z + vz * lead;
                boolean near = near(door, x, y, z, radius) || near(door, ax, y, az, radius);

                if (near)
                {
                    door.away = 0;
                    this.claim(door, tick);

                    if (door.to == 0F)
                    {
                        this.start(door, tick, options.autoOpenAway.get() ? this.side(door, x, z) : 1F);

                        if (!door.ours)
                        {
                            door.ours = true;
                            this.opened += 1;
                        }
                    }
                }
                else if (door.ours && door.to != 0F)
                {
                    door.away += 1;

                    if (door.away > delay)
                    {
                        this.start(door, tick, 0F);
                    }
                }

                if (door.progress < 1F && door.started != tick)
                {
                    door.progress = Math.min(1F, door.progress + 1F / ticks);

                    float t = door.progress;
                    float eased = t * t * (3F - 2F * t);

                    door.value = door.from + (door.to - door.from) * eased;
                    this.key(door, tick, door.value);
                }
            }
        }

        private void claim(Door door, int tick)
        {
            if (!this.claimFuture || door.claimed)
            {
                return;
            }

            door.claimed = true;

            Form form = door.replay.form.get();
            KeyframeChannel<?> channel = form == null ? null : door.replay.properties.getOrCreate(form, "openness");

            if (channel == null || channel.isEmpty())
            {
                return;
            }

            boolean dropped = false;

            for (int i = channel.getKeyframes().size() - 1; i >= 0; i--)
            {
                if (channel.get(i).getTick() > tick)
                {
                    channel.remove(i);
                    dropped = true;
                }
            }

            if (dropped)
            {
                door.ours = true;
            }
        }

        private void discover(MinecraftClient mc, Form settings, int tick, double x, double y, double z, double ax, double az, float radius, List<List<BlockPos>> taken)
        {
            int minX = (int) Math.floor(Math.min(x, ax) - radius) - 1;
            int maxX = (int) Math.floor(Math.max(x, ax) + radius) + 1;
            int minZ = (int) Math.floor(Math.min(z, az) - radius) - 1;
            int maxZ = (int) Math.floor(Math.max(z, az) + radius) + 1;
            int feet = (int) Math.floor(y);
            BlockPos.Mutable cursor = new BlockPos.Mutable();

            for (int bx = minX; bx <= maxX; bx++)
            {
                for (int bz = minZ; bz <= maxZ; bz++)
                {
                    for (int by = feet - 1; by <= feet + 1; by++)
                    {
                        cursor.set(bx, by, bz);

                        if (this.doors.containsKey(cursor))
                        {
                            continue;
                        }

                        BlockState state = mc.world.getBlockState(cursor);

                        if (!wantedInWorld(state) || state.getBlock() instanceof DoorBlock && state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER)
                        {
                            continue;
                        }

                        BlockPos pos = cursor.toImmutable();
                        Door probe = new Door();

                        probe.cx = bx + 0.5D;
                        probe.cz = bz + 0.5D;
                        probe.y = by;

                        if (!near(probe, x, y, z, radius) && !near(probe, ax, y, az, radius))
                        {
                            continue;
                        }

                        OpenableAnimator.Adopted adopted = OpenableAnimator.adopt(mc, this.film, pos, state, settings.openableAngle.get());

                        if (adopted == null)
                        {
                            continue;
                        }

                        Door door = this.door(adopted.replay(), (BlockForm) adopted.replay().form.get(), pos);

                        door.value = door.to = adopted.open() ? 1F : 0F;
                        this.key(door, 0, door.value);
                        this.key(door, tick, door.value);
                        this.doors.put(pos, door);
                        taken.add(adopted.taken());
                    }
                }
            }
        }

        private float side(Door door, double x, double z)
        {
            if (door.swing == null)
            {
                return 1F;
            }

            double towards = (x - door.cx) * door.swing[0] + (z - door.cz) * door.swing[1];

            return towards > 0D ? -1F : 1F;
        }

        private void start(Door door, int tick, float to)
        {
            door.from = door.value;
            door.to = to;
            door.progress = 0F;
            door.started = tick;
            this.key(door, tick, door.value);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private void key(Door door, int tick, float value)
        {
            Form form = door.replay.form.get();

            if (form == null)
            {
                return;
            }

            KeyframeChannel channel = door.replay.properties.getOrCreate(form, "openness");

            if (channel == null)
            {
                return;
            }

            Keyframe keyframe = channel.get(channel.insert(tick, value));

            if (keyframe != null)
            {
                keyframe.getInterpolation().setInterp(Interpolations.LINEAR);
            }

            IEntity entity = this.entities == null ? null : this.entities.apply(door.replay.getId());

            if (entity != null && entity.getForm() instanceof BlockForm shown)
            {
                shown.openness.set(value);
            }
        }
    }
}
