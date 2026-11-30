package mchorse.bbs_mod.recap;

import com.mojang.authlib.GameProfile;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.mixin.client.RecapBoatAccessor;
import mchorse.bbs_mod.mixin.client.RecapEntityFlagInvoker;
import mchorse.bbs_mod.mixin.client.RecapItemEntityAccessor;
import mchorse.bbs_mod.mixin.client.RecapLimbAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Saddleable;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The recorded entities drawn: for each look of each track a copy of the entity made from the look
 * once, in no world's list (it never ticks, is never hit, never heard), placed and posed as the
 * track has it at the moment drawn and drawn by the game's own renderer for its kind.
 *
 * <p>An entity that cannot be made or drawn (a kind gone from the game, a renderer that needs what
 * a copy does not have) is left out from then on, once noted in the log; it never stops the others
 * or the picture.</p>
 */
public final class RecapGhosts
{
    private static final double DRAW_RANGE = 192D;

    private final Map<RecapEntities.Look, Entity> made = new IdentityHashMap<>();
    /* The copy last drawn of each recorded entity, for the studio's card of it */
    private final Map<String, Entity> shown = new java.util.HashMap<>();
    /* The copies made of players who were spectating then */
    private final Set<Entity> spectators = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<RecapEntities.Track> broken = Collections.newSetFromMap(new IdentityHashMap<>());
    private final RecapEntities.Frame frame = new RecapEntities.Frame();
    private ClientWorld world;
    private boolean warned;

    public void clear()
    {
        this.made.clear();
        this.shown.clear();
        this.spectators.clear();
        this.broken.clear();
        this.world = null;
    }

    /**
     * A recorded player the client no longer knows, from a server it has left, is drawn with its
     * account's skin all the same, unless the studio gave it another.
     */
    private static RecapLook ownSkin(MinecraftClient mc, String uuid, RecapLook look)
    {
        java.util.UUID id = RecapDress.parse(uuid);

        if (id == null || (look != null && (!look.skinOwner.isEmpty() || !look.skinFile.isEmpty()))
            || mc.getNetworkHandler() == null || mc.getNetworkHandler().getPlayerListEntry(id) != null)
        {
            return look;
        }

        RecapLook dressed = look == null ? new RecapLook() : RecapLook.fromData(look.toData());

        dressed.skinOwner = uuid;

        return dressed;
    }

    public Entity drawn(String uuid)
    {
        return this.shown.get(uuid);
    }

    /** Draws every track there at {@code source}, of the client's dimension. */
    public void render(RecapEntities entities, float source, boolean players, boolean others, Vec3d camera, MatrixStack matrices, VertexConsumerProvider consumers)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld current = mc.world;

        if (entities == null || current == null)
        {
            return;
        }

        if (current != this.world)
        {
            /* Copies are of a world: a new one makes them anew */
            this.clear();
            this.world = current;
        }

        String here = RecapScene.effectiveDimension();
        boolean isolated = RecapScene.showsIsolatedStage();
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        int tick = (int) Math.floor(source);
        float subTick = Math.max(0F, Math.min(1F, source - tick));
        double range = DRAW_RANGE * DRAW_RANGE;

        for (RecapEntities.Track track : entities.getTracks())
        {
            if ((track.player ? !players : !others) || this.broken.contains(track))
            {
                continue;
            }

            if (track.dimension != null && here != null && !track.dimension.equals(here))
            {
                continue;
            }

            if (!track.sample(source, this.frame))
            {
                continue;
            }

            double dx = this.frame.x - camera.x, dy = this.frame.y - camera.y, dz = this.frame.z - camera.z;

            if (dx * dx + dy * dy + dz * dz > range)
            {
                continue;
            }

            RecapEntities.Look look = track.lookAt(tick);

            if (look == null)
            {
                continue;
            }

            if (!RecapScene.showsEntity(track.uuid, track.player ? "minecraft:player" : track.type))
            {
                continue;
            }

            Entity ghost = this.made.get(look);

            if (ghost == null && !this.made.containsKey(look))
            {
                ghost = this.make(current, track, look);
                this.made.put(look, ghost);
            }

            if (ghost == null)
            {
                this.broken.add(track);

                continue;
            }

            /* The renderer moves to the entity and back on its own; a stack of its own, so one that
             * fails half way leaves the world's as it was */
            try
            {
                MatrixStack own = new MatrixStack();

                own.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
                own.peek().getNormalMatrix().set(matrices.peek().getNormalMatrix());
                pose(ghost, this.frame, tick, subTick);

                int light = isolated
                    ? ("minecraft:the_nether".equals(here) || "minecraft:the_end".equals(here)
                        ? net.minecraft.client.render.LightmapTextureManager.pack(8, 7)
                        : net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE)
                    : dispatcher.getLight(ghost, subTick);

                /* Arrows/tridents embedded inside solid blocks read 0 light; sample just above */
                if (!isolated && light == 0 && ghost instanceof PersistentProjectileEntity)
                {
                    light = WorldRenderer.getLightmapCoordinates(current, BlockPos.ofFloored(this.frame.x, this.frame.y + 0.5D, this.frame.z));
                }

                RecapLook dressed = RecapScene.look(track.uuid);

                if (RecapDress.leavesOut(dressed) || (this.spectators.contains(ghost) && RecapScene.hidesSpectators()))
                {
                    continue;
                }

                if (track.player)
                {
                    dressed = ownSkin(mc, track.uuid, dressed);
                }

                RecapDress.drawn(track.uuid, ghost.getBoundingBox());
                this.shown.put(track.uuid, ghost);

                if (ghost instanceof FishingBobberEntity bobber && mc.player != null)
                {
                    this.renderFishingBobber(mc, dispatcher, bobber, source, dx, dy, dz, subTick, own, consumers, light);
                }
                else
                {
                    Entity shown = ghost;
                    int lit = light;

                    RecapDress.draw(track.uuid, shown, dressed, consumers, (into) -> dispatcher.render(shown, dx, dy, dz, this.frame.yaw, subTick, own, into, lit));
                }

                if (dressed != null && dressed.nameShown && RecapScene.showsNames())
                {
                    String name = dressed.name.isEmpty() ? (track.name.isEmpty() ? ghost.getName().getString() : track.name) : dressed.name;

                    RecapDress.drawName(ghost, name, dx, dy, dz, own, consumers);
                }
            }
            catch (Throwable e)
            {
                this.broken.add(track);
                this.warn("Recap could not draw a recorded " + track.type, e);
            }
        }
    }

    private Entity make(ClientWorld world, RecapEntities.Track track, RecapEntities.Look look)
    {
        try
        {
            NbtCompound nbt = StringNbtReader.parse(look.data());
            Entity entity;

            if (track.player)
            {
                UUID uuid;

                try
                {
                    uuid = UUID.fromString(track.uuid);
                }
                catch (IllegalArgumentException e)
                {
                    uuid = UUID.randomUUID();
                }

                OtherClientPlayerEntity player = new OtherClientPlayerEntity(world, new GameProfile(uuid, track.name.isEmpty() ? "Player" : track.name));

                player.readNbt(nbt);
                /* The game keeps a player's skin layers outside its NBT: a copy wears them all */
                player.getDataTracker().set(mchorse.bbs_mod.utils.PlayerUtils.ProtectedAccess.getModelParts(), (byte) 127);
                entity = player;
            }
            else
            {
                nbt.putString("id", track.type);
                entity = EntityType.getEntityFromNbt(nbt, world).orElse(null);
            }

            if (entity != null && nbt.getBoolean("bbs_spectator"))
            {
                this.spectators.add(entity);
            }

            if (entity != null)
            {
                entity.setSilent(true);
                entity.noClip = true;

                if (nbt.getBoolean("bbs_saddled") && entity instanceof Saddleable saddleable)
                {
                    saddleable.saddle(null);
                }

                if (entity instanceof FishingBobberEntity bobber && MinecraftClient.getInstance().player != null)
                {
                    bobber.setOwner(MinecraftClient.getInstance().player);
                }
            }

            return entity;
        }
        catch (Throwable e)
        {
            this.warn("Recap could not make a recorded " + track.type, e);

            return null;
        }
    }

    /** Puts the copy where, as turned and as moving as the frame has it, compensating LimbAnimator sub-tick offset. */
    private static void pose(Entity ghost, RecapEntities.Frame frame, int tick, float subTick)
    {
        ghost.setPos(frame.x, frame.y, frame.z);
        ghost.prevX = ghost.lastRenderX = frame.x;
        ghost.prevY = ghost.lastRenderY = frame.y;
        ghost.prevZ = ghost.lastRenderZ = frame.z;
        ghost.setYaw(frame.yaw);
        ghost.prevYaw = frame.yaw;
        ghost.setPitch(frame.pitch);
        ghost.prevPitch = frame.pitch;
        ghost.age = Math.max(0, tick);

        EntityPose[] poses = EntityPose.values();

        ghost.setPose(frame.pose >= 0 && frame.pose < poses.length ? poses[frame.pose] : EntityPose.STANDING);

        RecapEntityFlagInvoker flags = (RecapEntityFlagInvoker) ghost;

        for (int bit = 0; bit < 8; bit++)
        {
            flags.bbs$setFlag(bit, (frame.flags & (1 << bit)) != 0);
        }

        if (ghost instanceof LivingEntity living)
        {
            RecapLimbAccessor limbs = (RecapLimbAccessor) living.limbAnimator;

            living.bodyYaw = living.prevBodyYaw = frame.body;
            living.headYaw = living.prevHeadYaw = frame.head;
            limbs.bbs$setPos(frame.limbPos + frame.limbSpeed * (1F - subTick));
            limbs.bbs$setSpeed(frame.limbSpeed);
            limbs.bbs$setPrevSpeed(frame.limbSpeed);
            living.handSwingProgress = living.lastHandSwingProgress = frame.swing;
            living.preferredHand = net.minecraft.util.Hand.MAIN_HAND;
            living.hurtTime = frame.hurt;
            living.deathTime = frame.death;
        }
        else if (ghost instanceof BoatEntity boat)
        {
            int bits = Math.round(frame.swing);
            float[] phases = ((RecapBoatAccessor) boat).bbs$getPaddlePhases();

            boat.setPaddleMovings((bits & 1) != 0, (bits & 2) != 0);

            if (phases != null && phases.length >= 2)
            {
                phases[0] = frame.limbPos;
                phases[1] = frame.limbSpeed;
            }
        }
        else
        {
            if (ghost instanceof ItemEntity item)
            {
                ((RecapItemEntityAccessor) item).bbs$setItemAge(Math.max(0, tick));
            }
            else if (ghost instanceof EndCrystalEntity crystal)
            {
                crystal.endCrystalAge = Math.max(0, tick);
            }
            else if (ghost instanceof PersistentProjectileEntity projectile)
            {
                projectile.shake = 0;
            }

            ghost.setHeadYaw(frame.head);
        }
    }

    /** Renders a recorded fishing bobber with its line anchored to the recorded player's rod. */
    private void renderFishingBobber(MinecraftClient mc, EntityRenderDispatcher dispatcher, FishingBobberEntity bobber,
        float source, double dx, double dy, double dz, float subTick, MatrixStack matrices, VertexConsumerProvider consumers, int light)
    {
        ClientPlayerEntity player = mc.player;
        RecapMotion.Frame at = new RecapMotion.Frame();
        RecapData data = RecapScene.getData();

        if (!RecapScene.frameAt(data.track, data.motion, source, at, player.getStandingEyeHeight()))
        {
            dispatcher.render(bobber, dx, dy, dz, this.frame.yaw, subTick, matrices, consumers, light);

            return;
        }

        double ox = player.getX(), oy = player.getY(), oz = player.getZ();
        double px = player.prevX, py = player.prevY, pz = player.prevZ;
        float yaw = player.getYaw(), pyaw = player.prevYaw, pitch = player.getPitch(), ppitch = player.prevPitch;
        float bodyYaw = player.bodyYaw, pbodyYaw = player.prevBodyYaw;
        RecapGear.Frame gear = RecapScene.gearNow();
        RecapLend lent = gear == null ? null : RecapLend.lend(player, gear, false);

        try
        {
            bobber.setOwner(player);
            player.setPos(at.x, at.y, at.z);
            player.prevX = at.x;
            player.prevY = at.y;
            player.prevZ = at.z;
            player.setYaw(at.headYaw);
            player.prevYaw = at.headYaw;
            player.setPitch(at.pitch);
            player.prevPitch = at.pitch;
            player.bodyYaw = player.prevBodyYaw = at.bodyYaw;
            dispatcher.render(bobber, dx, dy, dz, this.frame.yaw, subTick, matrices, consumers, light);
        }
        finally
        {
            player.setPos(ox, oy, oz);
            player.prevX = px;
            player.prevY = py;
            player.prevZ = pz;
            player.setYaw(yaw);
            player.prevYaw = pyaw;
            player.setPitch(pitch);
            player.prevPitch = ppitch;
            player.bodyYaw = bodyYaw;
            player.prevBodyYaw = pbodyYaw;

            if (lent != null)
            {
                lent.giveBack(player);
            }
        }
    }

    private void warn(String message, Throwable e)
    {
        if (!this.warned)
        {
            this.warned = true;
            BBSMod.LOGGER.warn(message, e);
        }
    }
}
