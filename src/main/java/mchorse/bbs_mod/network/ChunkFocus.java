package mchorse.bbs_mod.network;

import mchorse.bbs_mod.mixin.ServerWorldEntityAccessor;
import mchorse.bbs_mod.utils.PermissionUtils;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ChunkFocus
{
    private static final ChunkTicketType<UUID> TICKET = ChunkTicketType.create("bbs_chunk_focus", UUID::compareTo);
    private static final int HOME_RADIUS = 4;
    private static final int LINGER = 100;
    private static final double LIMIT = 29_999_000D;

    private static final Map<UUID, ChunkFocus> ALL = new HashMap<>();

    private final UUID uuid;
    private final ServerWorld world;
    private ChunkPos home;
    private Vec3d position;
    private int linger;

    private ChunkFocus(UUID uuid, ServerWorld world)
    {
        this.uuid = uuid;
        this.world = world;
    }

    public static Vec3d get(ServerPlayerEntity player)
    {
        if (ALL.isEmpty())
        {
            return null;
        }

        ChunkFocus focus = ALL.get(player.getUuid());

        return focus == null || focus.world != player.getServerWorld() ? null : focus.position;
    }

    public static ChunkSectionPos section(ServerPlayerEntity player, ChunkSectionPos original)
    {
        Vec3d position = get(player);

        return position == null ? original : ChunkSectionPos.from(BlockPos.ofFloored(position));
    }

    public static ChunkPos chunk(ServerPlayerEntity player, ChunkPos original)
    {
        Vec3d position = get(player);

        return position == null ? original : new ChunkPos(BlockPos.ofFloored(position));
    }

    public static void receive(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        boolean active = buf.readBoolean();
        double x = active ? buf.readDouble() : 0D;
        double y = active ? buf.readDouble() : 0D;
        double z = active ? buf.readDouble() : 0D;

        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || Math.abs(x) > LIMIT || Math.abs(z) > LIMIT)
        {
            return;
        }

        Vec3d position = new Vec3d(x, Math.max(-2048D, Math.min(2048D, y)), z);

        server.execute(() ->
        {
            if (player.isRemoved())
            {
                return;
            }

            if (active && PermissionUtils.arePanelsAllowed(server, player))
            {
                follow(player, position);
            }
            else
            {
                release(player);
            }
        });
    }

    private static void follow(ServerPlayerEntity player, Vec3d position)
    {
        ChunkFocus focus = ALL.get(player.getUuid());

        if (focus == null || focus.world != player.getServerWorld())
        {
            if (focus != null)
            {
                focus.leaveHome();
            }

            focus = new ChunkFocus(player.getUuid(), player.getServerWorld());
            ALL.put(focus.uuid, focus);
        }

        focus.position = position;
        focus.linger = LINGER;
        focus.keepHome(player);
        focus.refresh(player);
    }

    private static void release(ServerPlayerEntity player)
    {
        ChunkFocus focus = ALL.get(player.getUuid());

        if (focus != null && focus.position != null)
        {
            focus.position = null;
            focus.refresh(player);
        }
    }

    public static void forget(UUID uuid)
    {
        ChunkFocus focus = ALL.remove(uuid);

        if (focus != null)
        {
            focus.leaveHome();
        }
    }

    public static void reset()
    {
        ALL.clear();
    }

    public static void tick(MinecraftServer server)
    {
        if (ALL.isEmpty())
        {
            return;
        }

        Iterator<ChunkFocus> it = ALL.values().iterator();

        while (it.hasNext())
        {
            ChunkFocus focus = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(focus.uuid);

            if (player == null || player.getServerWorld() != focus.world || (focus.position == null && --focus.linger < 0))
            {
                focus.leaveHome();
                it.remove();

                continue;
            }

            focus.keepHome(player);

            if (focus.position != null)
            {
                focus.refresh(player);
            }
        }
    }

    public static void pump(MinecraftServer server)
    {
        Set<ServerWorld> worlds = new HashSet<>();

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList())
        {
            ServerWorld world = player.getServerWorld();

            if (worlds.add(world))
            {
                world.getChunkManager().tick(() -> true, false);
                ((ServerWorldEntityAccessor) world).bbs$getEntityManager().tick();
            }

            world.getChunkManager().updatePosition(player);
            player.networkHandler.chunkDataSender.sendChunkBatches(player);
        }
    }

    private void refresh(ServerPlayerEntity player)
    {
        this.world.getChunkManager().updatePosition(player);
    }

    private void keepHome(ServerPlayerEntity player)
    {
        ChunkPos home = player.getChunkPos();

        if (home.equals(this.home))
        {
            return;
        }

        ChunkPos previous = this.home;

        this.home = home;
        this.world.getChunkManager().addTicket(TICKET, home, HOME_RADIUS, this.uuid);

        if (previous != null)
        {
            this.world.getChunkManager().removeTicket(TICKET, previous, HOME_RADIUS, this.uuid);
        }
    }

    private void leaveHome()
    {
        if (this.home != null)
        {
            this.world.getChunkManager().removeTicket(TICKET, this.home, HOME_RADIUS, this.uuid);
            this.home = null;
        }
    }
}
