package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.Morph;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Map;
import java.util.WeakHashMap;

public final class LocomotionSmoother
{
    private static final double TICK = 0.05D;
    private static final double TELEPORT = 8D;
    private static final double REST_DISTANCE = 0.002D;
    private static final double REST_SPEED = 0.02D;

    private static final Map<IEntity, State> ACTORS = new WeakHashMap<>();
    private static final Map<PlayerEntity, State> PLAYERS = new WeakHashMap<>();

    private static class State
    {
        double tick = Double.NaN;
        double lastX;
        double lastZ;
        double prevX;
        double prevZ;
        double x;
        double z;
        double vx;
        double vz;
        double keyVx;
        double keyVz;
    }

    private LocomotionSmoother()
    {}

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register((mc) -> tickPlayers(mc));
    }

    private static boolean step(State state, double tick, double limit, double tx, double tz, boolean smooth, double time)
    {
        if (state.tick == tick)
        {
            return true;
        }

        double dt = tick - state.tick;
        boolean next = !Double.isNaN(state.tick) && dt > 0D && dt <= limit;
        double jump = Math.hypot(tx - state.lastX, tz - state.lastZ);

        if (!next || jump > TELEPORT * Math.max(1D, dt) || !Double.isFinite(tx) || !Double.isFinite(tz))
        {
            state.tick = tick;
            state.lastX = tx;
            state.lastZ = tz;
            state.prevX = state.x = tx;
            state.prevZ = state.z = tz;
            state.vx = state.vz = 0D;
            state.keyVx = state.keyVz = 0D;

            return false;
        }

        double step = TICK * dt;
        double kx = (tx - state.lastX) / step;
        double kz = (tz - state.lastZ) / step;

        state.tick = tick;
        state.lastX = tx;
        state.lastZ = tz;
        state.keyVx = kx;
        state.keyVz = kz;
        state.prevX = state.x;
        state.prevZ = state.z;

        if (!smooth)
        {
            state.x = tx;
            state.z = tz;
            state.vx = kx;
            state.vz = kz;

            return true;
        }

        time = Math.max(0.02D, time);

        double gx = tx + kx * time;
        double gz = tz + kz * time;
        double omega = 2D / time;
        double x = omega * step;
        double damp = 1D / (1D + x + 0.48D * x * x + 0.235D * x * x * x);

        double changeX = state.x - gx;
        double tempX = (state.vx + omega * changeX) * step;

        state.vx = (state.vx - omega * tempX) * damp;
        state.x = gx + (changeX + tempX) * damp;

        double changeZ = state.z - gz;
        double tempZ = (state.vz + omega * changeZ) * step;

        state.vz = (state.vz - omega * tempZ) * damp;
        state.z = gz + (changeZ + tempZ) * damp;

        if (Math.hypot(kx, kz) < REST_SPEED && Math.hypot(state.x - tx, state.z - tz) < REST_DISTANCE && Math.hypot(state.vx, state.vz) < REST_SPEED)
        {
            state.x = tx;
            state.z = tz;
            state.vx = state.vz = 0D;
        }

        if (!Double.isFinite(state.x) || !Double.isFinite(state.z) || !Double.isFinite(state.vx) || !Double.isFinite(state.vz))
        {
            state.prevX = state.x = tx;
            state.prevZ = state.z = tz;
            state.vx = state.vz = 0D;
        }

        return true;
    }

    public static void apply(Replay replay, int ticks, IEntity entity)
    {
        apply(replay, ticks, 1F, entity);
    }

    public static void apply(Replay replay, float ticks, float limit, IEntity entity)
    {
        if (replay == null || entity == null)
        {
            return;
        }

        Form form = entity.getForm();
        boolean smooth = form != null && form.locomotionSmoothing.get();
        State state = ACTORS.computeIfAbsent(entity, (e) -> new State());
        boolean stepped = step(state, ticks, limit, entity.getX(), entity.getZ(), smooth, form == null ? 0.3D : form.locomotionTime.get());

        LocomotionState.get(entity).set(smooth ? state.vx : state.keyVx, smooth ? state.vz : state.keyVz, entity.getBodyYaw());

        if (!smooth || !stepped)
        {
            return;
        }

        entity.setPosition(state.x, entity.getY(), state.z);
        entity.setPrevX(state.prevX);
        entity.setPrevZ(state.prevZ);
    }

    private static void tickPlayers(MinecraftClient mc)
    {
        if (mc.world == null)
        {
            PLAYERS.clear();

            return;
        }

        int tick = (int) mc.world.getTime();

        for (PlayerEntity player : mc.world.getPlayers())
        {
            Morph morph = Morph.getMorph(player);
            Form form = morph == null ? null : morph.getForm();

            if (form == null || !form.locomotionSmoothing.get())
            {
                PLAYERS.remove(player);

                continue;
            }

            step(PLAYERS.computeIfAbsent(player, (p) -> new State()), tick, 1D, player.getX(), player.getZ(), true, form.locomotionTime.get());
        }
    }

    public static double[] morphOffset(PlayerEntity player, float delta)
    {
        State state = PLAYERS.get(player);

        if (state == null || state.tick == Integer.MIN_VALUE)
        {
            return null;
        }

        double shownX = state.prevX + (state.x - state.prevX) * delta;
        double shownZ = state.prevZ + (state.z - state.prevZ) * delta;
        double drawnX = player.prevX + (player.getX() - player.prevX) * delta;
        double drawnZ = player.prevZ + (player.getZ() - player.prevZ) * delta;
        double dx = shownX - drawnX;
        double dz = shownZ - drawnZ;

        if (Math.abs(dx) > TELEPORT || Math.abs(dz) > TELEPORT)
        {
            return null;
        }

        return new double[] {dx, dz};
    }

    public static void forget(IEntity entity)
    {
        ACTORS.remove(entity);
        LocomotionState.forget(entity);
    }
}
