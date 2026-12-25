package mchorse.bbs_mod.network;

import net.minecraft.nbt.NbtCompound;
import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.ActionManager;
import mchorse.bbs_mod.actions.OpenableTakeover;
import mchorse.bbs_mod.actions.ActionPlayer;
import mchorse.bbs_mod.actions.ActionRecorder;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.actions.PlayerType;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ByteType;
import mchorse.bbs_mod.utils.manager.BackupInfo;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.entity.IEntityFormProvider;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.sync.FilmHub;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.EnumUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PermissionUtils;
import mchorse.bbs_mod.utils.StructureSaver;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.repos.RepositoryOperation;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ServerNetwork
{
    public static final int STATE_TRIGGER_MORPH = 0;
    public static final int STATE_TRIGGER_MAIN_HAND_ITEM = 1;
    public static final int STATE_TRIGGER_OFF_HAND_ITEM = 2;

    public static final Identifier CLIENT_CLICKED_MODEL_BLOCK_PACKET = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c1"));
    public static final Identifier CLIENT_PLAYER_FORM_PACKET = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c2"));
    public static final Identifier CLIENT_PLAY_FILM_PACKET = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c3"));
    public static final Identifier CLIENT_MANAGER_DATA_PACKET = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c4"));
    public static final Identifier CLIENT_STOP_FILM_PACKET = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c5"));
    public static final Identifier CLIENT_HANDSHAKE = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c6"));
    public static final Identifier CLIENT_RECORDED_ACTIONS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c7"));
    public static final Identifier CLIENT_ANIMATION_STATE_TRIGGER = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c8"));
    public static final Identifier CLIENT_CHEATS_PERMISSION = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c9"));
    public static final Identifier CLIENT_SHARED_FORM = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c10"));
    public static final Identifier CLIENT_ENTITY_FORM = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c11"));
    public static final Identifier CLIENT_ACTORS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c12"));
    public static final Identifier CLIENT_GUN_PROPERTIES = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c13"));
    public static final Identifier CLIENT_PAUSE_FILM = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c14"));
    public static final Identifier CLIENT_SELECTED_SLOT = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c15"));
    public static final Identifier CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c16"));
    public static final Identifier CLIENT_REFRESH_MODEL_BLOCKS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c17"));
    public static final Identifier CLIENT_REQUEST_FILM_RESYNC = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c18"));
    public static final Identifier CLIENT_STRUCTURE_SAVED = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c19"));
    public static final Identifier CLIENT_STRUCTURE_CUT = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c20"));
    public static final Identifier CLIENT_STUDIO_LOCKS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c21"));
    public static final Identifier CLIENT_RECORDING_DENIED = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c22"));
    public static final Identifier CLIENT_ACTIVE_PHYSICS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c24"));
    public static final Identifier CLIENT_FILM_PATCH_RESULT = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c25"));
    public static final Identifier CLIENT_FILM_PATCH = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c26"));
    public static final Identifier CLIENT_FILM_REVISIONS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c27"));
    public static final Identifier CLIENT_PRESENCE = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c28"));
    public static final Identifier CLIENT_OPENABLE_CONTENTS = BBSNetworking.s2c(Ids.of(BBSMod.MOD_ID, "c29"));

    public static final Identifier SERVER_MODEL_BLOCK_FORM_PACKET = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s1"));
    public static final Identifier SERVER_MODEL_BLOCK_TRANSFORMS_PACKET = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s2"));
    public static final Identifier SERVER_PLAYER_FORM_PACKET = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s3"));
    public static final Identifier SERVER_MANAGER_DATA_PACKET = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s4"));
    public static final Identifier SERVER_ACTION_RECORDING = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s5"));
    public static final Identifier SERVER_TOGGLE_FILM = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s6"));
    public static final Identifier SERVER_ACTION_CONTROL = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s7"));
    public static final Identifier SERVER_FILM_DATA_SYNC = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s8"));
    public static final Identifier SERVER_PLAYER_TP = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s9"));
    public static final Identifier SERVER_ANIMATION_STATE_TRIGGER = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s10"));
    public static final Identifier SERVER_SHARED_FORM = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s11"));
    public static final Identifier SERVER_ZOOM = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s12"));
    public static final Identifier SERVER_PAUSE_FILM = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s13"));
    public static final Identifier SERVER_APPLY_FILM_PLAYER_SETTINGS = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s14"));
    public static final Identifier SERVER_SAVE_STRUCTURE = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s15"));
    public static final Identifier SERVER_CUT_STRUCTURE = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s16"));
    public static final Identifier SERVER_REPLAY_EDITING = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s17"));
    public static final Identifier SERVER_PHYSICS_TOOL = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s19"));

    public static final Identifier SERVER_OPENABLE_TAKEOVER = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s20"));
    public static final Identifier SERVER_HELLO = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s21"));
    public static final Identifier SERVER_FILM_PATCH = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s22"));
    public static final Identifier SERVER_PRESENCE = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s23"));
    public static final Identifier SERVER_CHUNK_FOCUS = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s24"));
    public static final Identifier SERVER_OPENABLE_OPEN = BBSNetworking.c2s(Ids.of(BBSMod.MOD_ID, "s25"));

    private static final Map<UUID, Integer> clientProtocols = new ConcurrentHashMap<>();

    private static final ServerPacketCrusher outgoingCrusher = new ServerPacketCrusher();

    private static final Map<UUID, ServerPacketCrusher> incomingCrushers = new ConcurrentHashMap<>();

    private static ServerPacketCrusher getIncomingCrusher(ServerPlayerEntity player)
    {
        return incomingCrushers.computeIfAbsent(player.getUuid(), (uuid) -> new ServerPacketCrusher());
    }

    public static void forgetPlayer(UUID uuid)
    {
        incomingCrushers.remove(uuid);
        clientProtocols.remove(uuid);
        toldKey.remove(uuid);
        toldTime.remove(uuid);
    }

    public static boolean isCompatible(MinecraftServer server, ServerPlayerEntity player)
    {
        Integer protocol = clientProtocols.get(player.getUuid());

        if (protocol == null)
        {
            return !server.isDedicated();
        }

        return protocol == BBSNetworking.PROTOCOL;
    }

    public static final long MAX_STRUCTURE_VOLUME = 2_000_000L;
    public static final int MAX_STRUCTURE_AXIS = 512;

    private static boolean isValidStructureRegion(BlockPos from, BlockPos to)
    {
        if (from == null || to == null)
        {
            return false;
        }

        long dx = Math.abs((long) to.getX() - from.getX()) + 1L;
        long dy = Math.abs((long) to.getY() - from.getY()) + 1L;
        long dz = Math.abs((long) to.getZ() - from.getZ()) + 1L;

        if (dx > MAX_STRUCTURE_AXIS || dy > MAX_STRUCTURE_AXIS || dz > MAX_STRUCTURE_AXIS)
        {
            return false;
        }

        long volume = dx * dy * dz;

        return volume > 0L && volume <= MAX_STRUCTURE_VOLUME;
    }

    public static void reset()
    {
        outgoingCrusher.reset();
        incomingCrushers.clear();
        FilmSync.reset();
        Presence.reset();
    }

    public static void setup()
    {
        BBSNetworking.registerServerReceiver(SERVER_MODEL_BLOCK_FORM_PACKET, (server, player, buf) -> handleModelBlockFormPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, (server, player, buf) -> handleModelBlockTransformsPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_PLAYER_FORM_PACKET, (server, player, buf) -> handlePlayerFormPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_MANAGER_DATA_PACKET, (server, player, buf) -> handleManagerDataPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_ACTION_RECORDING, (server, player, buf) -> handleActionRecording(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_TOGGLE_FILM, (server, player, buf) -> handleToggleFilm(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_ACTION_CONTROL, (server, player, buf) -> handleActionControl(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_FILM_DATA_SYNC, (server, player, buf) -> handleSyncData(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_PLAYER_TP, (server, player, buf) -> handleTeleportPlayer(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_ANIMATION_STATE_TRIGGER, (server, player, buf) -> handleAnimationStateTriggerPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_SHARED_FORM, (server, player, buf) -> handleSharedFormPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_ZOOM, (server, player, buf) -> handleZoomPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_PAUSE_FILM, (server, player, buf) -> handlePauseFilmPacket(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_APPLY_FILM_PLAYER_SETTINGS, (server, player, buf) -> handleApplyFilmPlayerSettings(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_SAVE_STRUCTURE, (server, player, buf) -> handleSaveStructure(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_CUT_STRUCTURE, (server, player, buf) -> handleCutStructure(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_REPLAY_EDITING, (server, player, buf) -> handleReplayEditing(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_FILM_PATCH, (server, player, buf) -> handleFilmPatch(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_PRESENCE, (server, player, buf) -> Presence.receive(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_CHUNK_FOCUS, (server, player, buf) -> ChunkFocus.receive(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_PHYSICS_TOOL, (server, player, buf) -> mchorse.bbs_mod.items.PhysicsToolServer.handle(server, player, buf));
        mchorse.bbs_mod.items.PhysicsToolServer.register();
        BBSNetworking.registerServerReceiver(SERVER_OPENABLE_TAKEOVER, (server, player, buf) -> OpenableTakeover.receive(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_OPENABLE_OPEN, (server, player, buf) -> handleOpenableOpen(server, player, buf));
        BBSNetworking.registerServerReceiver(SERVER_HELLO, (server, player, buf) -> clientProtocols.put(player.getUuid(), buf.readInt()));
    }

    private static final Map<UUID, String> toldKey = new java.util.HashMap<>();
    private static final Map<UUID, Long> toldTime = new java.util.HashMap<>();
    private static final long TELL_INTERVAL = 4000L;

    public static void tell(ServerPlayerEntity player, String key, Object... args)
    {
        long now = System.currentTimeMillis();
        String said = key + java.util.Arrays.toString(args);

        if (said.equals(toldKey.get(player.getUuid())) && now - toldTime.getOrDefault(player.getUuid(), 0L) < TELL_INTERVAL)
        {
            return;
        }

        toldKey.put(player.getUuid(), said);
        toldTime.put(player.getUuid(), now);
        player.sendMessage(net.minecraft.text.Text.translatable(key, args), false);
    }

    public static void broadcastLocks(MinecraftServer server)
    {
        if (!EditSessions.isShared(server))
        {
            return;
        }

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList())
        {
            sendLocks(player);
        }
    }

    public static void sendLocks(ServerPlayerEntity player)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBoolean(player.getServer() != null && PermissionUtils.arePanelsAllowed(player.getServer(), player));
        EditSessions.write(buf);
        BBSNetworking.send(player, CLIENT_STUDIO_LOCKS, buf);
    }

    private static void handleReplayEditing(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        String film = buf.readString();
        int replay = buf.readInt();

        server.execute(() ->
        {
            if (!EditSessions.isShared(server))
            {
                return;
            }

            Presence.changeFilm(server, player, film);
            EditSessions.setEditing(player, film, replay);
            broadcastLocks(server);
        });
    }

    public static void sendCrushed(ServerPlayerEntity player, Identifier id, BaseType data)
    {
        outgoingCrusher.send(player, id, data, (packetByteBuf) ->
        {});
    }

    private static void handleFilmPatch(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            BaseType raw = DataStorageUtils.readFromBytes(bytes);

            if (!(raw instanceof MapType map))
            {
                return;
            }

            String film = map.getString("film");
            List<FilmHub.Patch> patches = FilmSync.decode(map.getList("patches"));

            server.execute(() ->
            {
                if (!film.isEmpty() && !patches.isEmpty())
                {
                    FilmSync.apply(server, player, film, patches);
                }
            });
        });
    }

    private static void handleCutStructure(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        String name = buf.readString();
        BlockPos from = buf.readBlockPos();
        BlockPos to = buf.readBlockPos();

        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        if (!isValidStructureRegion(from, to))
        {
            PacketByteBuf reply = PacketByteBufs.create();

            reply.writeBoolean(false);
            reply.writeString(name);

            BBSNetworking.send(player, CLIENT_STRUCTURE_CUT, reply);

            return;
        }

        server.execute(() ->
        {
            ServerWorld world = player.getServerWorld();
            boolean saved = StructureSaver.save(world, name, from, to);

            if (saved)
            {
                StructureSaver.clear(world, from, to);
            }

            PacketByteBuf reply = PacketByteBufs.create();

            reply.writeBoolean(saved);
            reply.writeString(name);

            BBSNetworking.send(player, CLIENT_STRUCTURE_CUT, reply);
        });
    }

    private static void handleSaveStructure(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        String name = buf.readString();
        BlockPos from = buf.readBlockPos();
        BlockPos to = buf.readBlockPos();

        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        if (!isValidStructureRegion(from, to))
        {
            PacketByteBuf reply = PacketByteBufs.create();

            reply.writeBoolean(false);
            reply.writeString(name);

            BBSNetworking.send(player, CLIENT_STRUCTURE_SAVED, reply);

            return;
        }

        server.execute(() ->
        {
            boolean saved = StructureSaver.save(player.getServerWorld(), name, from, to);
            PacketByteBuf reply = PacketByteBufs.create();

            reply.writeBoolean(saved);
            reply.writeString(name);

            BBSNetworking.send(player, CLIENT_STRUCTURE_SAVED, reply);
        });
    }

    private static void handleModelBlockFormPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            BlockPos pos = buf.readBlockPos();

            try
            {
                MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

                server.execute(() ->
                {
                    World world = player.getWorld();
                    BlockEntity be = world.getBlockEntity(pos);

                    if (be instanceof ModelBlockEntity modelBlock)
                    {
                        modelBlock.updateForm(data, world);
                    }
                });
            }
            catch (Exception e)
            {
                BBSMod.LOGGER.error("Failed to parse model block form packet!", e);
            }
        });
    }

    private static void handleModelBlockTransformsPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            try
            {
                MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

                server.execute(() ->
                {
                    ItemStack stack = player.getEquippedStack(EquipmentSlot.MAINHAND).copy();

                    if (stack.getItem() == BBSMod.MODEL_BLOCK_ITEM)
                    {
                        NbtCompound tag = VersionCompat.getBlockEntityData(stack);

                        if (tag == null)
                        {
                            tag = new NbtCompound();
                        }

                        tag.put("Properties", DataStorageUtils.toNbt(data));
                        VersionCompat.setBlockEntityData(stack, tag);
                    }
                    else if (stack.getItem() == BBSMod.GUN_ITEM)
                    {
                        NbtCompound tag = VersionCompat.getOrCreateStackData(stack);

                        tag.put("GunData", DataStorageUtils.toNbt(data));
                        VersionCompat.setStackData(stack, tag);
                    }

                    player.equipStack(EquipmentSlot.MAINHAND, stack);
                });
            }
            catch (Exception e)
            {
                BBSMod.LOGGER.error("Failed to parse model block transforms packet!", e);
            }
        });
    }

    private static void handlePlayerFormPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            Form form = null;

            try
            {
                if (DataStorageUtils.readFromBytes(bytes) instanceof MapType data)
                {
                    form = BBSMod.getForms().fromData(data);
                }
            }
            catch (Exception e)
            {
                BBSMod.LOGGER.error("Failed to parse player form packet!", e);
            }

            final Form finalForm = form;

            server.execute(() ->
            {
                Morph.getMorph(player).setForm(FormUtils.copy(finalForm));

                sendMorphToTracked(player, finalForm);
            });
        });
    }

    private static void tellLocked(ServerPlayerEntity player, EditSessions.Lock held)
    {
        tell(player, "bbs.multiplayer.film_locked", held.playerName);
    }

    private static boolean canReadFilms(MinecraftServer server, ServerPlayerEntity player)
    {
        return PermissionUtils.arePanelsAllowed(server, player) || (!server.isDedicated() && server.isRemote());
    }

    private static void denyManagerData(ServerPlayerEntity player, int callbackId, RepositoryOperation op)
    {
        tell(player, "bbs.multiplayer.no_permission");

        if (callbackId < 0)
        {
            return;
        }

        if (op == RepositoryOperation.KEYS || op == RepositoryOperation.BACKUPS)
        {
            sendManagerData(player, callbackId, op, new ListType());
        }
        else
        {
            sendManagerData(player, callbackId, op, new ByteType(false));
        }
    }

    private static void handleManagerDataPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            BaseType rawData = DataStorageUtils.readFromBytes(bytes);

            if (!(rawData instanceof MapType data))
            {
                return;
            }

            int callbackId = packetByteBuf.readInt();
            int opOrdinal = packetByteBuf.readInt();
            RepositoryOperation[] operations = RepositoryOperation.values();

            if (opOrdinal < 0 || opOrdinal >= operations.length)
            {
                return;
            }

            RepositoryOperation op = operations[opOrdinal];
            FilmManager films = BBSMod.getFilms();
            boolean reading = op == RepositoryOperation.LOAD || op == RepositoryOperation.KEYS || op == RepositoryOperation.BACKUPS || op == RepositoryOperation.BACKUP_LIST || op == RepositoryOperation.READ_SNAPSHOT;

            if (reading ? !canReadFilms(server, player) : !PermissionUtils.arePanelsAllowed(server, player))
            {
                denyManagerData(player, callbackId, op);

                return;
            }

            if (op == RepositoryOperation.READ_SNAPSHOT)
            {
                Film film = films.load(data.getString("id"));

                sendManagerData(player, callbackId, op, film == null ? new ByteType(false) : film.toData());
            }
            else if (op == RepositoryOperation.LOAD)
            {
                String id = data.getString("id");
                Film film = films.load(id);
                boolean shared = EditSessions.isShared(server);
                BaseType whole = film == null ? new ByteType(false) : film.toData();

                BBSMod.LOGGER.info("[BBS sync] server load " + id + " by " + player.getGameProfile().getName() + " found=" + (film != null) + " shared=" + shared);

                if (film != null && shared)
                {
                    MapType snapshot = FilmSync.hub().snapshot(id);

                    whole = snapshot == null ? whole : snapshot;

                    Presence.changeFilm(server, player, id);
                }

                sendManagerData(player, callbackId, op, whole);

                if (film != null && shared)
                {
                    FilmSync.sendRevisions(player, id);
                }
            }
            else if (op == RepositoryOperation.SAVE)
            {
                String id = data.getString("id");
                MapType whole = data.getMap("data");

                if (!EditSessions.isShared(server) || films.load(id) == null)
                {
                    films.save(id, whole);
                }
                else if (EditSessions.viewer(id, player.getUuid()) != null)
                {
                    tell(player, "bbs.multiplayer.reload_film");
                }
                else
                {
                    List<FilmHub.Patch> patches = FilmSync.hub().diff(id, whole);

                    patches.removeIf((patch) -> patch.data == null);

                    if (!patches.isEmpty())
                    {
                        FilmSync.apply(server, player, id, patches);
                    }
                }
            }
            else if (op == RepositoryOperation.RENAME)
            {
                String from = data.getString("from");
                String to = data.getString("to");
                EditSessions.Lock viewer = EditSessions.isShared(server) ? EditSessions.viewer(from, player.getUuid()) : null;

                if (viewer != null)
                {
                    tell(player, "bbs.multiplayer.film_locked", viewer.playerName);

                    return;
                }

                films.rename(from, to);
                FilmSync.hub().rename(from, to);
            }
            else if (op == RepositoryOperation.DELETE)
            {
                String id = data.getString("id");
                EditSessions.Lock viewer = EditSessions.isShared(server) ? EditSessions.viewer(id, player.getUuid()) : null;

                if (viewer != null)
                {
                    tell(player, "bbs.multiplayer.film_locked", viewer.playerName);

                    return;
                }

                films.delete(id);
                FilmSync.hub().forget(id);
            }
            else if (op == RepositoryOperation.KEYS)
            {
                ListType list = DataStorageUtils.stringListToData(films.getKeys());

                sendManagerData(player, callbackId, op, list);
            }
            else if (op == RepositoryOperation.BACKUPS)
            {
                sendManagerData(player, callbackId, op, DataStorageUtils.stringListToData(films.getBackupKeys(data.getString("id"))));
            }
            else if (op == RepositoryOperation.BACKUP_LIST)
            {
                sendManagerData(player, callbackId, op, BackupInfo.toList(films.getBackups(data.getString("id"))));
            }
            else if (op == RepositoryOperation.BACKUP_CREATE)
            {
                String id = data.getString("id");
                EditSessions.Lock held = EditSessions.holder(EditSessions.film(id));

                if (held != null && !held.session.equals(EditSessions.session(player)))
                {
                    tellLocked(player, held);
                    sendManagerData(player, callbackId, op, new ByteType(false));

                    return;
                }

                sendManagerData(player, callbackId, op, new ByteType(films.backUpManually(id, data.getMap("data"), data.getString("label"))));
            }
            else if (op == RepositoryOperation.ADD_FOLDER)
            {
                sendManagerData(player, callbackId, op, new ByteType(films.addFolder(data.getString("folder"))));
            }
            else if (op == RepositoryOperation.RENAME_FOLDER)
            {
                sendManagerData(player, callbackId, op, new ByteType(films.renameFolder(data.getString("from"), data.getString("to"))));
            }
            else if (op == RepositoryOperation.DELETE_FOLDER)
            {
                sendManagerData(player, callbackId, op, new ByteType(films.deleteFolder(data.getString("folder"))));
            }
        });
    }

    private static void handleActionRecording(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readString();
        int replayId = buf.readInt();
        int tick = buf.readInt();
        int countdown = buf.readInt();
        boolean recording = buf.readBoolean();
        int token = buf.readableBytes() >= 8 ? buf.readInt() : 0;
        int length = token != 0 ? buf.readInt() : 0;

        server.execute(() ->
        {
            ActionRecorder active = BBSMod.getActions().recordingFor(player);

            if (token < 0 || !recording && (active == null || active.getRangeToken() != token))
            {
                return;
            }

            if (recording && active != null && (token != 0 || active.getRangeToken() != 0))
            {
                denyRecording(player, filmId, replayId, "", token);
                return;
            }

            if (recording)
            {
                ActionPlayer busy = otherPlayerOf(server, player, filmId);

                if (busy != null)
                {
                    tell(player, "bbs.multiplayer.film_busy", busy.getPlayerName());

                    denyRecording(player, filmId, replayId, busy.getPlayerName(), token);

                    return;
                }

                if (EditSessions.isShared(server))
                {
                    EditSessions.Lock filmLock = EditSessions.holder(EditSessions.film(filmId));
                    if (token != 0 && filmLock != null && !filmLock.session.equals(EditSessions.session(player)))
                    {
                        denyRecording(player, filmId, replayId, filmLock.playerName, token);
                        return;
                    }

                    EditSessions.Lock held = EditSessions.startRecording(player, filmId, replayId);

                    if (held != null)
                    {
                        tell(player, "bbs.multiplayer.replay_busy", held.playerName);

                        denyRecording(player, filmId, replayId, held.playerName, token);

                        return;
                    }

                    broadcastLocks(server);
                }

                Film film = BBSMod.getFilms().load(filmId);

                if (film != null)
                {
                    if (token == 0)
                    {
                        BBSMod.getActions().startRecording(film, player, 0, countdown, replayId);
                        return;
                    }

                    if (tick >= 0 && length > 0 && (long) tick + length <= film.calculateDuration()
                        && replayId >= 0 && replayId < film.replays.getList().size())
                    {
                        BBSMod.getActions().beginRecording(film, player, tick, countdown, replayId, token, length);
                        return;
                    }
                }

                if (token != 0)
                {
                    if (EditSessions.stopRecording(player))
                    {
                        broadcastLocks(server);
                    }

                    denyRecording(player, filmId, replayId, "", token);
                }
            }
            else
            {
                if (EditSessions.isShared(server) && EditSessions.stopRecording(player))
                {
                    broadcastLocks(server);
                }

                ActionRecorder recorder = BBSMod.getActions().stopRecording(player);

                if (recorder != null)
                {
                    Clips clips = recorder.composeClips();

                    sendRecordedActions(player, recorder.getFilm().getId(), replayId, tick, clips, recorder.getRangeToken());
                }
            }
        });
    }

    private static void denyRecording(ServerPlayerEntity player, String filmId, int replayId, String owner, int token)
    {
        PacketByteBuf denied = PacketByteBufs.create();
        denied.writeString(filmId);
        denied.writeInt(replayId);
        denied.writeString(owner);

        if (token != 0)
        {
            denied.writeInt(token);
        }

        BBSNetworking.send(player, CLIENT_RECORDING_DENIED, denied);
    }

    private static ActionPlayer otherPlayerOf(MinecraftServer server, ServerPlayerEntity player, String filmId)
    {
        if (!EditSessions.isShared(server))
        {
            return null;
        }

        ActionPlayer other = BBSMod.getActions().getPlayer(filmId);

        if (other == null || other.getPlayerName().isEmpty() || other.isPlayedBy(player.getUuid()))
        {
            return null;
        }

        return other;
    }

    private static void handleToggleFilm(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readString();
        boolean withCamera = buf.readBoolean();

        server.execute(() ->
        {
            ActionPlayer actionPlayer = BBSMod.getActions().getPlayer(filmId);
            ActionPlayer busy = otherPlayerOf(server, player, filmId);

            if (busy != null)
            {
                tell(player, "bbs.multiplayer.film_busy", busy.getPlayerName());

                return;
            }

            if (actionPlayer != null)
            {
                BBSMod.getActions().stop(filmId);

                for (ServerPlayerEntity otherPlayer : server.getPlayerManager().getPlayerList())
                {
                    sendStopFilm(otherPlayer, filmId);
                }
            }
            else
            {
                sendPlayFilm(player, player.getServerWorld(), filmId, withCamera);
            }
        });
    }

    private static void handleActionControl(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        ActionManager actions = BBSMod.getActions();
        String filmId = buf.readString();
        ActionState state = EnumUtils.getValue(buf.readByte(), ActionState.values(), ActionState.STOP);
        int tick = buf.readInt();

        server.execute(() ->
        {
            ActionPlayer busy = otherPlayerOf(server, player, filmId);

            if (busy != null && !(state == ActionState.STOP && server.getPlayerManager().isOperator(player.getGameProfile())))
            {
                tell(player, "bbs.multiplayer.film_busy", busy.getPlayerName());

                return;
            }

            if (state == ActionState.SEEK)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer != null)
                {
                    actionPlayer.goTo(tick);
                }
            }
            else if (state == ActionState.PLAY)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer != null)
                {
                    actionPlayer.goTo(tick);
                    actionPlayer.playing = true;
                }
            }
            else if (state == ActionState.PAUSE)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer != null)
                {
                    actionPlayer.goTo(tick);
                    actionPlayer.playing = false;
                }
            }
            else if (state == ActionState.RESTART)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                boolean rewind = actionPlayer != null
                    && actionPlayer.type == PlayerType.FILM_EDITOR
                    && actionPlayer.isPlayedBy(player)
                    && actionPlayer.getWorld() == player.getServerWorld();

                if (!rewind)
                {
                    Film film = actionPlayer == null ? BBSMod.getFilms().load(filmId) : actionPlayer.film;

                    if (actionPlayer != null)
                    {
                        actions.stop(filmId);
                    }

                    actionPlayer = film == null ? null : actions.play(player, player.getServerWorld(), film, tick, PlayerType.FILM_EDITOR);
                }
                else
                {
                    actions.restoreDamage(actionPlayer.getWorld());
                }

                if (actionPlayer != null)
                {
                    actionPlayer.syncing = true;
                    actionPlayer.playing = false;

                    actionPlayer.goTo(0, tick);
                }

                sendStopFilm(player, filmId);
            }
            else if (state == ActionState.STOP)
            {
                actions.stop(filmId);
            }
        });
    }

    private static void handleSyncData(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readString();
            EditSessions.Lock held = EditSessions.holder(EditSessions.film(filmId));

            if (held != null && !held.session.equals(EditSessions.session(player)))
            {
                return;
            }

            List<String> path = new ArrayList<>();

            for (int i = 0, c = buf.readInt(); i < c; i++)
            {
                path.add(buf.readString());
            }

            BaseType data = DataStorageUtils.readFromBytes(bytes);

            server.execute(() ->
            {
                BBSMod.getActions().syncData(filmId, new DataPath(path), data);
            });
        });
    }

    private static void handleTeleportPlayer(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        float yaw = buf.readFloat();
        float bodyYaw = buf.readFloat();
        float pitch = buf.readFloat();

        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
            || !Float.isFinite(yaw) || !Float.isFinite(bodyYaw) || !Float.isFinite(pitch))
        {
            return;
        }

        if (Math.abs(x) > 30_000_000D || Math.abs(z) > 30_000_000D || y < -2000D || y > 2000D)
        {
            return;
        }

        server.execute(() ->
        {
            player.setYaw(yaw);
            player.setHeadYaw(yaw);
            player.setBodyYaw(bodyYaw);
            player.setPitch(pitch);

            player.requestTeleport(x, y, z);
        });
    }

    private static void handleAnimationStateTriggerPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String string = buf.readString();
        int type = buf.readInt();
        PacketByteBuf newBuf = PacketByteBufs.create();

        newBuf.writeInt(player.getId());
        newBuf.writeString(string);
        newBuf.writeInt(type);

        for (ServerPlayerEntity otherPlayer : PlayerLookup.tracking(player))
        {
            BBSNetworking.send(otherPlayer, CLIENT_ANIMATION_STATE_TRIGGER, newBuf);
        }

        server.execute(() ->
        {
        });
    }

    private static void handleOpenableOpen(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            if (DataStorageUtils.readFromBytes(bytes) instanceof MapType data)
            {
                OpenableTakeover.open(server, player, data);
            }
        });
    }

    public static void sendOpenableContents(ServerPlayerEntity player, BlockPos pos, byte[] contents)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBlockPos(pos);
        buf.writeByteArray(contents);

        BBSNetworking.send(player, CLIENT_OPENABLE_CONTENTS, buf);
    }

    private static void handleSharedFormPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        getIncomingCrusher(player).receive(buf, (bytes, packetByteBuf) ->
        {
            UUID playerUuid = packetByteBuf.readUuid();
            BaseType raw = DataStorageUtils.readFromBytes(bytes);

            if (!(raw instanceof MapType data))
            {
                return;
            }

            server.execute(() ->
            {
                ServerPlayerEntity otherPlayer = server.getPlayerManager().getPlayer(playerUuid);

                if (otherPlayer != null)
                {
                    sendSharedForm(otherPlayer, data);
                }
            });
        });
    }

    private static void handleZoomPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        boolean zoom = buf.readBoolean();
        ItemStack main = player.getMainHandStack();

        if (main.getItem() == BBSMod.GUN_ITEM)
        {
            GunProperties properties = GunProperties.get(main);
            String command = zoom ? properties.cmdZoomOn : properties.cmdZoomOff;

            if (!command.isEmpty())
            {
                server.getCommandManager().executeWithPrefix(player.getCommandSource(), command);
            }
        }
    }

    private static void handlePauseFilmPacket(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readString();

        ActionPlayer actionPlayer = BBSMod.getActions().getPlayer(filmId);

        if (actionPlayer != null)
        {
            actionPlayer.toggle();
        }

        for (ServerPlayerEntity playerEntity : server.getPlayerManager().getPlayerList())
        {
            sendPauseFilm(playerEntity, filmId);
        }
    }

    private static void handleApplyFilmPlayerSettings(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        float hp = buf.readFloat();
        float hunger = buf.readFloat();
        int xpLevel = buf.readInt();
        float xpProgress = buf.readFloat();
        int selectedSlot = buf.readInt();
        int dressSize = buf.readInt();

        if (!Float.isFinite(hp) || !Float.isFinite(hunger) || !Float.isFinite(xpProgress))
        {
            return;
        }

        if (dressSize < 0 || dressSize > 1_000_000)
        {
            return;
        }

        byte[] dressBytes = dressSize > 0 ? new byte[dressSize] : null;

        if (dressBytes != null)
        {
            buf.readBytes(dressBytes);
        }

        final byte[] dressBytesFinal = dressBytes;

        server.execute(() ->
        {
            ActionPlayer.applyFilmPlayerSettingsTo(player, hp, hunger, xpLevel, xpProgress);

            if (dressBytesFinal != null)
            {
                BaseType dressData = DataStorageUtils.readFromBytes(dressBytesFinal);

                if (dressData.isList())
                {
                    ReplayKeyframes.applyPackedEquipment(new MCEntity(player), dressData.asList());

                    sendSelectedSlot(player, MathUtils.clamp(selectedSlot, 0, ReplayKeyframes.HOTBAR_SIZE - 1));
                }
            }
        });
    }

    public static void sendMorph(ServerPlayerEntity player, int playerId, Form form)
    {
        outgoingCrusher.send(player, CLIENT_PLAYER_FORM_PACKET, FormUtils.toData(form), (packetByteBuf) ->
        {
            packetByteBuf.writeInt(playerId);
        });
    }

    public static void sendMorphToTracked(ServerPlayerEntity player, Form form)
    {
        sendMorph(player, player.getId(), form);

        for (ServerPlayerEntity otherPlayer : PlayerLookup.tracking(player))
        {
            sendMorph(otherPlayer, player.getId(), form);
        }
    }

    public static void sendClickedModelBlock(ServerPlayerEntity player, BlockPos pos)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBlockPos(pos);

        BBSNetworking.send(player, CLIENT_CLICKED_MODEL_BLOCK_PACKET, buf);
    }

    public static void sendPlayFilm(ServerPlayerEntity player, ServerWorld world, String filmId, boolean withCamera)
    {
        try
        {
            Film film = BBSMod.getFilms().load(filmId);

            if (film != null)
            {
                BBSMod.getActions().play(player, world, film, 0);

                BaseType data = film.toData();

                outgoingCrusher.send(world.getPlayers().stream().map((p) -> (PlayerEntity) p).toList(), CLIENT_PLAY_FILM_PACKET, data, (packetByteBuf) ->
                {
                    packetByteBuf.writeString(filmId);
                    packetByteBuf.writeBoolean(withCamera);
                });
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void sendPlayFilm(ServerPlayerEntity player, String filmId, boolean withCamera)
    {
        try
        {
            Film film = BBSMod.getFilms().load(filmId);

            if (film != null)
            {
                BBSMod.getActions().play(player, player.getServerWorld(), film, 0);

                outgoingCrusher.send(player, CLIENT_PLAY_FILM_PACKET, film.toData(), (packetByteBuf) ->
                {
                    packetByteBuf.writeString(filmId);
                    packetByteBuf.writeBoolean(withCamera);
                });
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void sendActivePhysics(ServerPlayerEntity player, String filmId, float strength, float stagger, boolean knockdown)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);
        buf.writeFloat(strength);
        buf.writeFloat(stagger);
        buf.writeBoolean(knockdown);

        BBSNetworking.send(player, CLIENT_ACTIVE_PHYSICS, buf);
    }

    public static void sendStopFilm(ServerPlayerEntity player, String filmId)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);

        BBSNetworking.send(player, CLIENT_STOP_FILM_PACKET, buf);
    }

    public static void requestFilmResync(ServerPlayerEntity player, String filmId)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);

        BBSNetworking.send(player, CLIENT_REQUEST_FILM_RESYNC, buf);
    }

    public static void sendManagerData(ServerPlayerEntity player, int callbackId, RepositoryOperation op, BaseType data)
    {
        outgoingCrusher.send(player, CLIENT_MANAGER_DATA_PACKET, data, (packetByteBuf) ->
        {
            packetByteBuf.writeInt(callbackId);
            packetByteBuf.writeInt(op.ordinal());
        });
    }

    public static void sendRecordedActions(ServerPlayerEntity player, String filmId, int replayId, int tick, Clips clips)
    {
        sendRecordedActions(player, filmId, replayId, tick, clips, 0);
    }

    private static void sendRecordedActions(ServerPlayerEntity player, String filmId, int replayId, int tick, Clips clips, int token)
    {
        outgoingCrusher.send(player, CLIENT_RECORDED_ACTIONS, clips.toData(), (packetByteBuf) ->
        {
            packetByteBuf.writeString(filmId);
            packetByteBuf.writeInt(replayId);
            packetByteBuf.writeInt(tick);
            if (token != 0)
            {
                packetByteBuf.writeInt(token);
            }
        });
    }

    public static void sendHandshake(MinecraftServer server, PacketSender packetSender)
    {
        //? if >=1.21 {
        /*packetSender.sendPacket(BBSNetworking.payload(CLIENT_HANDSHAKE, createHandshakeBuf(server)));
        *///?} else {
        packetSender.sendPacket(ServerNetwork.CLIENT_HANDSHAKE, createHandshakeBuf(server));
        //?}
    }

    public static void sendHandshake(MinecraftServer server, ServerPlayerEntity player)
    {
        BBSNetworking.send(player, ServerNetwork.CLIENT_HANDSHAKE, createHandshakeBuf(server));
    }

    private static PacketByteBuf createHandshakeBuf(MinecraftServer server)
    {
        PacketByteBuf buf = PacketByteBufs.create();
        String id = "";

        if (server.isSingleplayer())
        {
            id = "";
        }

        buf.writeString(id);
        buf.writeInt(BBSNetworking.PROTOCOL);
        buf.writeBoolean(true);

        return buf;
    }

    public static void sendCheatsPermission(ServerPlayerEntity player, boolean cheats)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBoolean(cheats);

        BBSNetworking.send(player, ServerNetwork.CLIENT_CHEATS_PERMISSION, buf);
    }

    public static void sendSharedForm(ServerPlayerEntity player, MapType data)
    {
        outgoingCrusher.send(player, CLIENT_SHARED_FORM, data, (packetByteBuf) ->
        {});
    }

    public static void sendEntityForm(ServerPlayerEntity player, IEntityFormProvider actor)
    {
        outgoingCrusher.send(player, CLIENT_ENTITY_FORM, FormUtils.toData(actor.getForm()), (packetByteBuf) ->
        {
            packetByteBuf.writeInt(actor.getEntityId());
        });
    }

    public static void sendActors(ServerPlayerEntity player, String filmId, Map<String, LivingEntity> actors)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);
        buf.writeBoolean(false);
        buf.writeInt(actors.size());

        for (Map.Entry<String, LivingEntity> entry : actors.entrySet())
        {
            buf.writeString(entry.getKey());
            buf.writeInt(entry.getValue().getId());
        }

        BBSNetworking.send(player, CLIENT_ACTORS, buf);
    }

    public static void sendActor(ServerPlayerEntity player, String filmId, String replayId, int entityId)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);
        buf.writeBoolean(true);
        buf.writeInt(1);
        buf.writeString(replayId);
        buf.writeInt(entityId);

        BBSNetworking.send(player, CLIENT_ACTORS, buf);
    }

    public static void sendGunProperties(ServerPlayerEntity player, GunProjectileEntity projectile)
    {
        PacketByteBuf buf = PacketByteBufs.create();
        GunProperties properties = projectile.getProperties();

        buf.writeInt(projectile.getEntityId());
        properties.toNetwork(buf);

        BBSNetworking.send(player, CLIENT_GUN_PROPERTIES, buf);
    }

    public static void sendPauseFilm(ServerPlayerEntity player, String filmId)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);

        BBSNetworking.send(player, CLIENT_PAUSE_FILM, buf);
    }

    public static void sendSelectedSlot(ServerPlayerEntity player, int slot)
    {
        player.getInventory().selectedSlot = slot;

        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeInt(slot);

        BBSNetworking.send(player, CLIENT_SELECTED_SLOT, buf);
    }

    public static void sendModelBlockState(ServerPlayerEntity player, BlockPos pos, String trigger)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBlockPos(pos);
        buf.writeString(trigger);

        BBSNetworking.send(player, CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER, buf);
    }

    public static void sendReloadModelBlocks(ServerPlayerEntity player, int tickRandom)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeInt(tickRandom);

        BBSNetworking.send(player, CLIENT_REFRESH_MODEL_BLOCKS, buf);
    }
}
