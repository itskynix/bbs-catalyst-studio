package mchorse.bbs_mod.triggers;

import com.mojang.brigadier.StringReader;
import net.minecraft.command.EntitySelector;
import net.minecraft.command.EntitySelectorReader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class FlowEntities
{
    public static final String SOURCE = "@entity";

    private static MinecraftServer server;

    private FlowEntities()
    {}

    public static void use(MinecraftServer server)
    {
        if (server != null)
        {
            FlowEntities.server = server;
        }
    }

    public static String raw(Object value)
    {
        String v = value == null ? "" : String.valueOf(value).trim();
        int label = v.indexOf("  ");
        int bracket = v.indexOf('[');

        if (label > 0 && (bracket < 0 || bracket > label || v.indexOf(']') < label))
        {
            v = v.substring(0, label).trim();
        }

        return v;
    }

    public static boolean isSource(Object value)
    {
        String v = raw(value);

        return v.isEmpty() || v.equals(SOURCE) || v.equals("@s");
    }

    public static boolean isSelector(Object value)
    {
        String v = raw(value);

        return v.startsWith("@") && !isSource(v);
    }

    public static boolean isMany(Object value)
    {
        String v = raw(value);

        return v.startsWith("@a") || v.startsWith("@e");
    }

    public static Entity resolveEntity(Entity source, Object value)
    {
        return resolveEntity(source, null, null, value);
    }

    public static Entity resolveEntity(Entity source, ServerWorld world, Vec3d origin, Object value)
    {
        if (value instanceof Entity entity)
        {
            return entity;
        }

        List<Entity> list = resolveEntities(source, world, origin, value);

        return list.isEmpty() ? null : list.get(0);
    }

    public static List<Entity> resolveEntities(Entity source, Object value)
    {
        return resolveEntities(source, null, null, value);
    }

    public static List<Entity> resolveEntities(Entity source, ServerWorld world, Vec3d origin, Object value)
    {
        if (value instanceof Entity entity)
        {
            return List.of(entity);
        }

        if (value instanceof Iterable<?> iterable)
        {
            List<Entity> list = new ArrayList<>();

            for (Object item : iterable)
            {
                list.addAll(resolveEntities(source, world, origin, item));
            }

            return list;
        }

        String v = raw(value);

        if (isSource(v))
        {
            return source == null ? Collections.emptyList() : List.of(source);
        }

        MinecraftServer server = server(source, world);

        if (server == null)
        {
            return Collections.emptyList();
        }

        if (isSelector(v))
        {
            return select(server, source, world, origin, v);
        }

        if (v.indexOf(',') >= 0)
        {
            List<Entity> list = new ArrayList<>();

            for (String part : FlowValues.list(v))
            {
                list.addAll(resolveEntities(source, world, origin, part));
            }

            return list;
        }

        Entity found = byReference(server, v);

        return found == null ? Collections.emptyList() : List.of(found);
    }

    public static Entity byReference(MinecraftServer server, String v)
    {
        UUID uuid = uuid(v);

        if (uuid != null)
        {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

            if (player != null)
            {
                return player;
            }

            for (ServerWorld w : server.getWorlds())
            {
                Entity entity = w.getEntity(uuid);

                if (entity != null)
                {
                    return entity;
                }
            }

            return null;
        }

        if (v.isEmpty())
        {
            return null;
        }

        ServerPlayerEntity player = server.getPlayerManager().getPlayer(v);

        if (player != null)
        {
            return player;
        }

        for (ServerPlayerEntity online : server.getPlayerManager().getPlayerList())
        {
            if (online.getGameProfile().getName().equalsIgnoreCase(v) || online.getName().getString().equalsIgnoreCase(v))
            {
                return online;
            }
        }

        return null;
    }

    public static String reference(Entity source, ServerWorld world, Vec3d origin, Object value)
    {
        if (isSelector(value) && isMany(value))
        {
            return raw(value);
        }

        Entity entity = resolveEntity(source, world, origin, value);

        return entity == null ? raw(value) : entity.getUuidAsString();
    }

    public static String commandTarget(Entity source, ServerWorld world, Vec3d origin, Object value)
    {
        if (isSelector(value))
        {
            return raw(value);
        }

        return commandName(resolveEntity(source, world, origin, value));
    }

    public static String commandName(Entity entity)
    {
        if (entity == null)
        {
            return "@s";
        }

        if (entity instanceof PlayerEntity player)
        {
            return player.getGameProfile().getName();
        }

        return entity.getUuidAsString();
    }

    private static List<Entity> select(MinecraftServer server, Entity source, ServerWorld world, Vec3d origin, String v)
    {
        try
        {
            //? if >=1.21 {
            /*EntitySelector selector = new EntitySelectorReader(new StringReader(v), true).read();
            *///?} else {
            EntitySelector selector = new EntitySelectorReader(new StringReader(v)).read();
            //?}
            ServerWorld at = world != null ? world : source != null && source.getWorld() instanceof ServerWorld w ? w : server.getOverworld();
            ServerCommandSource command = server.getCommandSource().withWorld(at).withLevel(2).withSilent();

            if (origin != null)
            {
                command = command.withPosition(origin);
            }

            if (source != null)
            {
                command = command.withEntity(source).withPosition(source.getPos());
            }

            return new ArrayList<>(selector.getEntities(command));
        }
        catch (Exception e)
        {
            return Collections.emptyList();
        }
    }

    private static MinecraftServer server(Entity source, ServerWorld world)
    {
        if (world != null && world.getServer() != null)
        {
            return world.getServer();
        }

        if (source != null && source.getServer() != null)
        {
            return source.getServer();
        }

        return server;
    }

    private static UUID uuid(String v)
    {
        if (v.length() != 36 || v.indexOf('-') < 0)
        {
            return null;
        }

        try
        {
            return UUID.fromString(v);
        }
        catch (IllegalArgumentException e)
        {
            return null;
        }
    }
}
