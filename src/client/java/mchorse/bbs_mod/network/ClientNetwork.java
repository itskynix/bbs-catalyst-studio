package mchorse.bbs_mod.network;

import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.film.ContainerSession;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.structure.StructureCut;
import mchorse.bbs_mod.forms.structure.StructureWand;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.entity.IEntityFormProvider;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.repos.RepositoryOperation;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ClientNetwork
{
    private static int ids = 0;
    private static Map<Integer, Consumer<BaseType>> callbacks = new HashMap<>();
    private static ClientPacketCrusher crusher = new ClientPacketCrusher();

    private static boolean isBBSModOnServer;

    public static void resetHandshake()
    {
        isBBSModOnServer = false;
        rangeRecordingSupported = false;
        pendingHello = false;
        crusher.reset();
        FilmSyncClient.reset();
        PresenceClient.reset();
    }

    public static boolean isIsBBSModOnServer()
    {
        return isBBSModOnServer;
    }

    public static void setup()
    {
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_CLICKED_MODEL_BLOCK_PACKET, (client, buf) -> handleClientModelBlockPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_PLAYER_FORM_PACKET, (client, buf) -> handlePlayerFormPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_PLAY_FILM_PACKET, (client, buf) -> handlePlayFilmPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_MANAGER_DATA_PACKET, (client, buf) -> handleManagerDataPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_STOP_FILM_PACKET, (client, buf) -> handleStopFilmPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_HANDSHAKE, (client, buf) -> handleHandshakePacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_RECORDED_ACTIONS, (client, buf) -> handleRecordedActionsPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_ANIMATION_STATE_TRIGGER, (client, buf) -> handleFormTriggerPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_CHEATS_PERMISSION, (client, buf) -> handleCheatsPermissionPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_SHARED_FORM, (client, buf) -> handleShareFormPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_ENTITY_FORM, (client, buf) -> handleEntityFormPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_ACTORS, (client, buf) -> handleActorsPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_GUN_PROPERTIES, (client, buf) -> handleGunPropertiesPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_PAUSE_FILM, (client, buf) -> handlePauseFilmPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_SELECTED_SLOT, (client, buf) -> handleSelectedSlotPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER, (client, buf) -> handleAnimationStateModelBlockPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_REFRESH_MODEL_BLOCKS, (client, buf) -> handleRefreshModelBlocksPacket(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_REQUEST_FILM_RESYNC, (client, buf) -> handleRequestFilmResync(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_STRUCTURE_SAVED, (client, buf) -> handleStructureSaved(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_STRUCTURE_CUT, (client, buf) -> handleStructureCut(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_STUDIO_LOCKS, (client, buf) -> handleStudioLocks(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_RECORDING_DENIED, (client, buf) -> handleRecordingDenied(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_FILM_PATCH_RESULT, (client, buf) -> handleFilmPatchResult(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_FILM_PATCH, (client, buf) -> handleFilmPatch(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_FILM_REVISIONS, (client, buf) -> handleFilmRevisions(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_OPENABLE_CONTENTS, (client, buf) -> handleOpenableContents(client, buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_PRESENCE, (client, buf) -> PresenceClient.receive(buf));
        BBSClientNetworking.registerReceiver(ServerNetwork.CLIENT_ACTIVE_PHYSICS, (client, buf) -> handleActivePhysics(client, buf));
    }

    private static UIFilmPanel filmPanel()
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

        return dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);
    }

    private static void handleFilmPatchResult(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            BaseType raw = DataStorageUtils.readFromBytes(bytes);

            if (!(raw instanceof MapType map))
            {
                return;
            }

            client.execute(() ->
            {
                String film = map.getString("film");
                FilmSyncClient.Applied applied = FilmSyncClient.result(film, map.getList("results"));
                UIFilmPanel panel = filmPanel();

                if (panel != null)
                {
                    panel.receiveFilmChanges(film, applied, "");
                }
            });
        });
    }

    private static void handleFilmPatch(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            BaseType raw = DataStorageUtils.readFromBytes(bytes);

            if (!(raw instanceof MapType map))
            {
                return;
            }

            client.execute(() ->
            {
                String film = map.getString("film");
                FilmSyncClient.Applied applied = FilmSyncClient.broadcast(film, map.getList("sections"));
                UIFilmPanel panel = filmPanel();

                if (panel != null)
                {
                    panel.receiveFilmChanges(film, applied, map.getString("by"));
                }
            });
        });
    }

    private static void handleFilmRevisions(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            BaseType raw = DataStorageUtils.readFromBytes(bytes);

            if (raw instanceof MapType map)
            {
                client.execute(() -> FilmSyncClient.revisions(map.getString("film"), map.getMap("revs")));
            }
        });
    }

    public static void sendFilmPatch(MapType request)
    {
        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_FILM_PATCH, request, (packetByteBuf) ->
        {});
    }

    private static void handleStudioLocks(MinecraftClient client, PacketByteBuf buf)
    {
        StudioLocks.read(buf);
    }

    private static void handleRecordingDenied(MinecraftClient client, PacketByteBuf buf)
    {
        String film = buf.readString();
        int replay = buf.readInt();
        buf.readString();
        int token = buf.readableBytes() >= 4 ? buf.readInt() : 0;

        client.execute(() ->
        {
            Recorder recorder = BBSModClient.getFilms().getRecorder();

            if (recorder != null && (recorder.rangeRecording == null ? token == 0 : recorder.rangeRecording.token() == token))
            {
                BBSModClient.getFilms().cancelRecording(film);
            }
            else if (token != 0)
            {
                UIFilmPanel panel = filmPanel();
                if (panel != null && panel.rangeRecording != null && panel.rangeRecording.token() == token)
                {
                    panel.rangeRecording.finished(null);
                }
            }
        });
    }

    public static void sendReplayEditing(String film, int replay)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(film);
        buf.writeInt(replay);

        BBSClientNetworking.send(ServerNetwork.SERVER_REPLAY_EDITING, buf);
    }

    private static void handleStructureCut(MinecraftClient client, PacketByteBuf buf)
    {
        boolean ok = buf.readBoolean();
        String name = buf.readString();

        client.execute(() -> StructureCut.onCut(ok, name));
    }

    private static void handleStructureSaved(MinecraftClient client, PacketByteBuf buf)
    {
        boolean saved = buf.readBoolean();
        String name = buf.readString();

        client.execute(() -> StructureWand.onSaved(saved, name));
    }

    private static void handleClientModelBlockPacket(MinecraftClient client, PacketByteBuf buf)
    {
        BlockPos pos = buf.readBlockPos();

        client.execute(() ->
        {
            BlockEntity entity = client.world.getBlockEntity(pos);

            if (!(entity instanceof ModelBlockEntity))
            {
                return;
            }

            UIBaseMenu menu = UIScreen.getCurrentMenu();
            UIDashboard dashboard = BBSModClient.getDashboard();

            if (menu != dashboard)
            {
                UIScreen.open(dashboard);
            }

            UIModelBlockPanel panel = dashboard.getPanels().getPanel(UIModelBlockPanel.class);

            dashboard.setPanel(panel);
            panel.fill((ModelBlockEntity) entity, true);
        });
    }

    private static void handlePlayerFormPacket(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            int id = packetByteBuf.readInt();
            Form form = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            final Form finalForm = form;

            client.execute(() ->
            {
                Entity entity = client.world.getEntityById(id);
                Morph morph = Morph.getMorph(entity);

                if (morph != null)
                {
                    morph.setForm(finalForm);
                }
            });
        });
    }

    private static void handlePlayFilmPacket(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readString();
            boolean withCamera = packetByteBuf.readBoolean();
            Film film = new Film();

            film.setId(filmId);
            film.fromData(DataStorageUtils.readFromBytes(bytes));

            client.execute(() -> Films.playFilm(film, withCamera));
        });
    }

    private static void handleManagerDataPacket(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            int callbackId = packetByteBuf.readInt();
            RepositoryOperation op = RepositoryOperation.values()[packetByteBuf.readInt()];
            BaseType data = DataStorageUtils.readFromBytes(bytes);

            client.execute(() ->
            {
                Consumer<BaseType> callback = callbacks.remove(callbackId);

                if (callback != null)
                {
                    callback.accept(data);
                }
            });
        });
    }

    private static void handleActivePhysics(MinecraftClient client, PacketByteBuf buf)
    {
        String filmId = buf.readString();
        float strength = buf.readFloat();
        float stagger = buf.readFloat();
        boolean knockdown = buf.readBoolean();

        client.execute(() -> mchorse.bbs_mod.physics.client.scene.FilmScenes.applyActive(filmId, new mchorse.bbs_mod.physics.client.scene.ActiveSceneState.Event(strength, stagger, knockdown)));
    }

    private static void handleStopFilmPacket(MinecraftClient client, PacketByteBuf buf)
    {
        String filmId = buf.readString();

        client.execute(() -> Films.stopFilm(filmId));
    }

    private static void handleRequestFilmResync(MinecraftClient client, PacketByteBuf buf)
    {
        String filmId = buf.readString();

        client.execute(() ->
        {
            UIFilmPanel panel = BBSModClient.getDashboard().getPanel(UIFilmPanel.class);
            Film film = panel == null ? null : panel.getData();

            if (film != null && film.getId().equals(filmId))
            {
                sendSyncData(filmId, film);
            }
        });
    }

    private static void handleHandshakePacket(MinecraftClient client, PacketByteBuf buf)
    {
        buf.readString();

        int protocol = buf.readableBytes() >= 4 ? buf.readInt() : 0;
        rangeRecordingSupported = protocol == BBSNetworking.PROTOCOL && buf.isReadable() && buf.readBoolean();

        StudioLocks.reset();

        if (protocol != BBSNetworking.PROTOCOL)
        {
            isBBSModOnServer = false;

            client.execute(() ->
            {
                if (client.player != null)
                {
                    client.player.sendMessage(net.minecraft.text.Text.translatable("bbs.multiplayer.incompatible"), false);
                }
            });

            return;
        }

        isBBSModOnServer = true;

        client.execute(ClientNetwork::sendHello);
    }

    public static boolean rangeRecordingSupported;
    private static boolean pendingHello;

    private static void sendHello()
    {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.getNetworkHandler() == null || client.player == null)
        {
            pendingHello = true;

            return;
        }

        pendingHello = false;

        PacketByteBuf hello = PacketByteBufs.create();

        hello.writeInt(BBSNetworking.PROTOCOL);

        try
        {
            BBSClientNetworking.send(ServerNetwork.SERVER_HELLO, hello);
        }
        catch (IllegalStateException e)
        {
            pendingHello = true;
        }
    }

    public static void tickHello()
    {
        if (pendingHello && isBBSModOnServer)
        {
            sendHello();
        }
    }

    private static void handleRecordedActionsPacket(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readString();
            int replayId = packetByteBuf.readInt();
            int tick = packetByteBuf.readInt();
            int token = packetByteBuf.readableBytes() >= 4 ? packetByteBuf.readInt() : 0;
            BaseType data = DataStorageUtils.readFromBytes(bytes);

            client.execute(() ->
            {
                UIFilmPanel panel = BBSModClient.getDashboard().getPanels().getPanel(UIFilmPanel.class);

                if (token != 0)
                {
                    if (panel.rangeRecording != null)
                    {
                        panel.rangeRecording.receiveActions(filmId, token, data);
                    }

                    return;
                }

                panel.receiveActions(filmId, replayId, tick, data);
            });
        });
    }

    private static void handleFormTriggerPacket(MinecraftClient client, PacketByteBuf buf)
    {
        int id = buf.readInt();
        String triggerId = buf.readString();
        int type = buf.readInt();

        client.execute(() ->
        {
            Entity entity = client.world.getEntityById(id);
            Morph morph = Morph.getMorph(entity);

            if (morph != null && morph.getForm() != null)
            {
                morph.getForm().playState(triggerId);
            }

            if (entity instanceof LivingEntity livingEntity && type > 0)
            {
                ItemStack stackInHand = livingEntity.getStackInHand(type == 1 ? Hand.MAIN_HAND : Hand.OFF_HAND);
                ModelProperties properties = BBSModClient.getItemStackProperties(stackInHand);

                if (properties != null && properties.getForm() != null)
                {
                    properties.getForm().playState(triggerId);
                }
            }
        });
    }

    private static void handleCheatsPermissionPacket(MinecraftClient client, PacketByteBuf buf)
    {
        boolean cheats = buf.readBoolean();

        client.execute(() ->
        {
            client.player.setClientPermissionLevel(cheats ? 4 : 0);
        });
    }

    private static void handleShareFormPacket(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            final Form finalForm = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            if (finalForm == null)
            {
                return;
            }

            client.execute(() ->
            {
                UIBaseMenu menu = UIScreen.getCurrentMenu();
                UIDashboard dashboard = BBSModClient.getDashboard();

                if (menu == null)
                {
                    UIScreen.open(dashboard);
                }

                dashboard.setPanel(dashboard.getPanel(UIMorphingPanel.class));
                BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).addForm(finalForm);
                dashboard.context.notifyInfo(UIKeys.FORMS_SHARED_NOTIFICATION.format(finalForm.getDisplayName()));
            });
        });
    }

    private static void handleEntityFormPacket(MinecraftClient client, PacketByteBuf buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            final Form finalForm = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            if (finalForm == null)
            {
                return;
            }

            int entityId = buf.readInt();

            client.execute(() ->
            {
                Entity entity = client.world.getEntityById(entityId);

                if (entity instanceof IEntityFormProvider provider)
                {
                    provider.setForm(finalForm);
                }
            });
        });
    }

    private static void handleActorsPacket(MinecraftClient client, PacketByteBuf buf)
    {
        Map<String, Integer> actors = new HashMap<>();
        String filmId = buf.readString();
        boolean merge = buf.readBoolean();

        for (int i = 0, c = buf.readInt(); i < c; i++)
        {
            String key = buf.readString();
            int entityId = buf.readInt();

            actors.put(key, entityId);
        }

        client.execute(() ->
        {
            BBSModClient.getFilms().updateActors(filmId, actors, merge);

            UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
            UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

            if (panel != null)
            {
                panel.updateActors(filmId, BBSModClient.getFilms().getActors(filmId));
            }
        });
    }

    private static void handleGunPropertiesPacket(MinecraftClient client, PacketByteBuf buf)
    {
        GunProperties properties = new GunProperties();
        int entityId = buf.readInt();

        properties.fromNetwork(buf);

        client.execute(() ->
        {
            Entity entity = client.world.getEntityById(entityId);

            if (entity instanceof GunProjectileEntity projectile)
            {
                projectile.setProperties(properties);
                projectile.calculateDimensions();
            }
        });
    }

    private static void handlePauseFilmPacket(MinecraftClient client, PacketByteBuf buf)
    {
        String filmId = buf.readString();

        client.execute(() ->
        {
            Films.togglePauseFilm(filmId);
        });
    }

    private static void handleSelectedSlotPacket(MinecraftClient client, PacketByteBuf buf)
    {
        int slot = buf.readInt();

        client.execute(() ->
        {
            client.player.getInventory().selectedSlot = slot;
        });
    }

    private static void handleAnimationStateModelBlockPacket(MinecraftClient client, PacketByteBuf buf)
    {
        BlockPos pos = buf.readBlockPos();
        String state = buf.readString();

        client.execute(() ->
        {
            BlockEntity blockEntity = client.world.getBlockEntity(pos);

            if (blockEntity instanceof ModelBlockEntity block)
            {
                if (block.getProperties().getForm() != null)
                {
                    block.getProperties().getForm().playState(state);
                }
            }
        });
    }

    private static void handleRefreshModelBlocksPacket(MinecraftClient client, PacketByteBuf buf)
    {
        int range = buf.readInt();

        client.execute(() ->
        {
            for (ModelBlockEntity mb : BBSRendering.capturedModelBlocks)
            {
                ModelProperties properties = mb.getProperties();
                int random = (int) (Math.random() * range);

                properties.setForm(FormUtils.copy(properties.getForm()));

                while (random > 0)
                {
                    properties.update(mb.getEntity());

                    random -= 1;
                }
            }
        });
    }

    public static void sendModelBlockForm(BlockPos pos, ModelBlockEntity modelBlock)
    {
        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_MODEL_BLOCK_FORM_PACKET, modelBlock.getProperties().toData(), (packetByteBuf) ->
        {
            packetByteBuf.writeBlockPos(pos);
        });
    }

    public static void sendPlayerForm(Form form)
    {
        MapType mapType = FormUtils.toData(form);

        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_PLAYER_FORM_PACKET, mapType == null ? new MapType() : mapType, (packetByteBuf) ->
        {});
    }

    public static void sendModelBlockTransforms(MapType data)
    {
        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, data, (packetByteBuf) ->
        {});
    }

    public static void sendManagerDataSnapshot(String id, Consumer<BaseType> consumer)
    {
        MapType request = new MapType();
        int callbackId = ids++;

        request.putString("id", id);
        callbacks.put(callbackId, consumer);
        sendManagerData(callbackId, RepositoryOperation.READ_SNAPSHOT, request);

        CompletableFuture.delayedExecutor(10, TimeUnit.SECONDS).execute(() ->
            MinecraftClient.getInstance().execute(() ->
            {
                Consumer<BaseType> pending = callbacks.remove(callbackId);

                if (pending != null)
                {
                    pending.accept(null);
                }
            })
        );
    }

    public static void sendManagerDataLoad(String id, Consumer<BaseType> consumer)
    {
        MapType mapType = new MapType();

        mapType.putString("id", id);
        ClientNetwork.sendManagerData(RepositoryOperation.LOAD, mapType, consumer);
    }

    public static void sendManagerData(RepositoryOperation op, BaseType data, Consumer<BaseType> consumer)
    {
        int id = ids;

        callbacks.put(id, consumer);
        sendManagerData(id, op, data);

        ids += 1;
    }

    public static void sendManagerData(int callbackId, RepositoryOperation op, BaseType data)
    {
        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_MANAGER_DATA_PACKET, data, (packetByteBuf) ->
        {
            packetByteBuf.writeInt(callbackId);
            packetByteBuf.writeInt(op.ordinal());
        });
    }

    public static void sendActionRecording(String filmId, int replayId, int tick, int countdown, boolean state)
    {
        sendRangeRecording(filmId, replayId, tick, countdown, state, 0, 0);
    }

    public static void sendRangeRecording(String filmId, int replayId, int tick, int countdown, boolean state, int token, int length)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);
        buf.writeInt(replayId);
        buf.writeInt(tick);
        buf.writeInt(countdown);
        buf.writeBoolean(state);

        if (token != 0)
        {
            buf.writeInt(token);
            buf.writeInt(length);
        }

        BBSClientNetworking.send(ServerNetwork.SERVER_ACTION_RECORDING, buf);
    }

    public static void sendToggleFilm(String filmId, boolean withCamera)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);
        buf.writeBoolean(withCamera);

        BBSClientNetworking.send(ServerNetwork.SERVER_TOGGLE_FILM, buf);
    }

    public static void sendActionState(String filmId, ActionState state, int tick)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);
        buf.writeByte(state.ordinal());
        buf.writeInt(tick);

        BBSClientNetworking.send(ServerNetwork.SERVER_ACTION_CONTROL, buf);
    }

    public static void sendSyncData(String filmId, BaseValue data)
    {
        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_FILM_DATA_SYNC, data.toData(), (packetByteBuf) ->
        {
            DataPath path = data.getPath();

            packetByteBuf.writeString(filmId);
            packetByteBuf.writeInt(path.strings.size());

            for (String string : path.strings)
            {
                packetByteBuf.writeString(string);
            }
        });
    }

    public static void sendCutStructure(String name, BlockPos from, BlockPos to)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(name);
        buf.writeBlockPos(from);
        buf.writeBlockPos(to);

        BBSClientNetworking.send(ServerNetwork.SERVER_CUT_STRUCTURE, buf);
    }

    public static void sendSaveStructure(String name, BlockPos from, BlockPos to)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(name);
        buf.writeBlockPos(from);
        buf.writeBlockPos(to);

        BBSClientNetworking.send(ServerNetwork.SERVER_SAVE_STRUCTURE, buf);
    }

    public static void sendTeleport(PlayerEntity entity, double x, double y, double z)
    {
        sendTeleport(x, y, z, entity.getHeadYaw(), entity.getHeadYaw(), entity.getPitch());
    }

    public static void sendTeleport(double x, double y, double z, float yaw, float bodyYaw, float pitch)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(yaw);
        buf.writeFloat(bodyYaw);
        buf.writeFloat(pitch);

        BBSClientNetworking.send(ServerNetwork.SERVER_PLAYER_TP, buf);
    }

    public static void sendChunkFocus(Vec3d position)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBoolean(position != null);

        if (position != null)
        {
            buf.writeDouble(position.x);
            buf.writeDouble(position.y);
            buf.writeDouble(position.z);
        }

        BBSClientNetworking.send(ServerNetwork.SERVER_CHUNK_FOCUS, buf);
    }

    public static void sendFormTrigger(String triggerId, int type)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(triggerId);
        buf.writeInt(type);

        BBSClientNetworking.send(ServerNetwork.SERVER_ANIMATION_STATE_TRIGGER, buf);
    }

    public static void sendSharedForm(Form form, UUID uuid)
    {
        MapType mapType = FormUtils.toData(form);

        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_SHARED_FORM, mapType == null ? new MapType() : mapType, (packetByteBuf) ->
        {
            packetByteBuf.writeUuid(uuid);
        });
    }

    public static void sendZoom(boolean zoom)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeBoolean(zoom);

        BBSClientNetworking.send(ServerNetwork.SERVER_ZOOM, buf);
    }

    public static void sendOpenableTakeover(java.util.List<net.minecraft.util.math.BlockPos> positions)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeVarInt(positions.size());

        for (net.minecraft.util.math.BlockPos pos : positions)
        {
            buf.writeBlockPos(pos);
        }

        BBSClientNetworking.send(ServerNetwork.SERVER_OPENABLE_TAKEOVER, buf);
    }

    private static void handleOpenableContents(MinecraftClient client, PacketByteBuf buf)
    {
        BlockPos pos = buf.readBlockPos();
        PovSlotSet contents = KeyframeFactories.POV_SLOTS.fromData(DataStorageUtils.readFromBytes(buf.readByteArray()));

        client.execute(() -> ContainerSession.receive(pos, contents));
    }

    public static void sendOpenableOpen(PovSlotSet contents, boolean shulker, String title)
    {
        MapType data = new MapType();

        data.put("contents", KeyframeFactories.POV_SLOTS.toData(contents));
        data.putBool("shulker", shulker);
        data.putString("title", title);
        crusher.send(MinecraftClient.getInstance().player, ServerNetwork.SERVER_OPENABLE_OPEN, data, (packetByteBuf) -> {});
    }

    public static void sendPauseFilm(String filmId)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(filmId);

        BBSClientNetworking.send(ServerNetwork.SERVER_PAUSE_FILM, buf);
    }

    public static void sendApplyFilmPlayerSettingsToPlayer(Film film, int tick)
    {
        PacketByteBuf buf = PacketByteBufs.create();
        Replay replay = film.getFirstPersonReplay();

        buf.writeFloat(film.hp.get());
        buf.writeFloat(film.hunger.get());
        buf.writeInt(film.xpLevel.get());
        buf.writeFloat(film.xpProgress.get());
        buf.writeInt(replay == null ? 0 : replay.keyframes.getSelectedSlot(tick));

        if (replay == null)
        {
            buf.writeInt(0);
        }
        else
        {
            byte[] dressBytes = DataStorageUtils.writeToBytes(replay.keyframes.packEquipment(tick));

            buf.writeInt(dressBytes.length);
            buf.writeBytes(dressBytes);
        }

        BBSClientNetworking.send(ServerNetwork.SERVER_APPLY_FILM_PLAYER_SETTINGS, buf);
    }
}
