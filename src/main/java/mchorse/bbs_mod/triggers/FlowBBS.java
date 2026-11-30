package mchorse.bbs_mod.triggers;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ServerNetwork;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class FlowBBS
{
    private static MinecraftServer server;

    private FlowBBS()
    {}

    public static void use(MinecraftServer server)
    {
        FlowBBS.server = server;
        FlowEntities.use(server);
    }

    public static void playFilm(Entity source, Object player, Object film, Object camera)
    {
        String filmId = text(film);

        if (filmId.isBlank())
        {
            return;
        }

        for (ServerPlayerEntity target : players(source, player))
        {
            ServerNetwork.sendPlayFilm(target, filmId, FlowValues.truthy(text(camera)));
        }
    }

    public static void stopFilm(Entity source, Object player, Object film)
    {
        String filmId = text(film);

        if (filmId.isBlank())
        {
            return;
        }

        BBSMod.getActions().stop(filmId);

        for (ServerPlayerEntity target : players(source, player))
        {
            ServerNetwork.sendStopFilm(target, filmId);
        }
    }

    public static void setCameraClip(Entity source, Object player, Object film)
    {
        playFilm(source, player, film, true);
    }

    public static void setForm(Entity source, Object player, Object formData)
    {
        List<ServerPlayerEntity> targets = players(source, player);

        if (targets.isEmpty())
        {
            return;
        }

        try
        {
            MapType data = DataToString.mapFromString(text(formData));
            Form form = data == null ? null : FormUtils.fromData(data);

            if (form != null)
            {
                for (ServerPlayerEntity target : targets)
                {
                    ServerNetwork.sendMorphToTracked(target, form);
                    Morph.getMorph(target).setForm(FormUtils.copy(form));
                }
            }
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("[Trigger box] Not a form: {}", text(formData));
        }
    }

    public static void clearForm(Entity source, Object player)
    {
        for (ServerPlayerEntity target : players(source, player))
        {
            ServerNetwork.sendMorphToTracked(target, null);
            Morph.getMorph(target).setForm(null);
        }
    }

    public static String formId(Entity source, Object entity)
    {
        Form form = form(resolve(source, entity));

        return form == null ? "" : form.getFormId();
    }

    public static String formData(Entity source, Object entity)
    {
        Form form = form(resolve(source, entity));

        return form == null ? "" : DataToString.toString(FormUtils.toData(form));
    }

    private static Form form(Entity entity)
    {
        Morph morph = entity == null ? null : Morph.getMorph(entity);

        return morph == null ? null : morph.getForm();
    }

    public static void setActivePhysics(Entity source, Object player, Object film, Object strength)
    {
        float value = (float) Math.max(0D, Math.min(1D, FlowValues.parse(text(strength), 1D)));

        for (ServerPlayerEntity target : players(source, player))
        {
            ServerNetwork.sendActivePhysics(target, text(film), value, 0F, false);
        }
    }

    public static void resetActivePhysics(Entity source, Object player, Object film)
    {
        for (ServerPlayerEntity target : players(source, player))
        {
            ServerNetwork.sendActivePhysics(target, text(film), -1F, 0F, false);
        }
    }

    public static void physicsStagger(Entity source, Object player, Object film, Object amount, Object knockdown)
    {
        float value = (float) Math.max(0D, Math.min(1D, FlowValues.parse(text(amount), 0.6D)));
        boolean down = FlowValues.truthy(text(knockdown));

        for (ServerPlayerEntity target : players(source, player))
        {
            ServerNetwork.sendActivePhysics(target, text(film), Float.NaN, value, down);
        }
    }

    public static void modelBlockState(Entity source, Object position, Object state)
    {
        ServerWorld world = source != null && source.getWorld() instanceof ServerWorld w ? w : server == null ? null : server.getOverworld();

        if (world == null)
        {
            return;
        }

        BlockPos pos = BlockPos.ofFloored(position(source, position));

        if (!(world.getBlockEntity(pos) instanceof ModelBlockEntity))
        {
            return;
        }

        for (ServerPlayerEntity player : world.getPlayers())
        {
            if (player.getBlockPos().getSquaredDistance(pos) <= 64 * 64)
            {
                ServerNetwork.sendModelBlockState(player, pos, text(state));
            }
        }
    }

    private static String text(Object value)
    {
        return value == null ? "" : String.valueOf(value).trim();
    }

    public static Vec3d position(Entity source, Object value)
    {
        if (value instanceof Vec3d vec)
        {
            return vec;
        }

        Vec3d base = source == null ? Vec3d.ZERO : source.getPos();
        String[] split = text(value).split("[ ,]+");
        double[] xyz = {base.x, base.y, base.z};

        for (int i = 0; i < 3 && i < split.length; i++)
        {
            String part = split[i];

            if (part.isEmpty())
            {
                continue;
            }

            xyz[i] = part.startsWith("~") ? xyz[i] + FlowValues.parse(part.substring(1), 0) : FlowValues.parse(part, xyz[i]);
        }

        return new Vec3d(xyz[0], xyz[1], xyz[2]);
    }

    public static Entity resolve(Entity source, Object value)
    {
        return FlowEntities.resolveEntity(source, value);
    }

    private static List<ServerPlayerEntity> players(Entity source, Object value)
    {
        List<ServerPlayerEntity> players = new ArrayList<>();

        for (Entity entity : FlowEntities.resolveEntities(source, value))
        {
            if (entity instanceof ServerPlayerEntity player && !players.contains(player))
            {
                players.add(player);
            }
        }

        return players;
    }
}
