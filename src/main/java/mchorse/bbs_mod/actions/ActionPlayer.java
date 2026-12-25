package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.mixin.EntityInvoker;
import mchorse.bbs_mod.mixin.LivingEntityRollAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.DataPath;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import mchorse.bbs_mod.camera.clips.misc.StopMotionClip;
import mchorse.bbs_mod.utils.clips.TimeWarpMap;
import java.util.List;
import java.util.Map;

public class ActionPlayer
{
    public Film film;
    public int tick;
    public boolean playing = true;
    public int countdown;
    public int exception;
    public PlayerType type;

    public boolean syncing;
    private boolean pendingResync;

    private static final int SEEK_WALK_LIMIT = 20;
    private static final int REVIVE_INTERVAL = 40;
    private int reviveCounter;
    private boolean initialized;

    private ServerPlayerEntity serverPlayer;
    private ServerWorld world;
    private int duration;

    private Map<String, LivingEntity> actors = new HashMap<>();

    private final Map<String, Integer> sceneTicks = new HashMap<>();

    private Form cachedForm;

    private boolean borrowedEquipment;
    private List<ItemStack> cachedHotbar = new ArrayList<>();
    private Map<EquipmentSlot, ItemStack> cachedEquipment = new EnumMap<>(EquipmentSlot.class);
    private int cacheSelectedSlot;
    private IEntity fpEntity;

    private float cacheHp;
    private int cacheHunger;
    private int cacheXpLevel;
    private float cacheXpProgress;

    public ActionPlayer(ServerPlayerEntity serverPlayer, ServerWorld world, Film film, int tick, int countdown, int exception, PlayerType type)
    {
        this.world = world;
        this.film = film;
        this.tick = tick;
        this.countdown = countdown;
        this.exception = exception;
        this.type = type;

        this.serverPlayer = serverPlayer;
        this.duration = film.calculateDuration();
    }

    public void init()
    {
        if (this.initialized)
        {
            return;
        }

        this.initialized = true;

        this.updateReplayEntities();

        Replay fpReplay = this.film.getFirstPersonReplay();

        if (this.type == PlayerType.NORMAL && this.serverPlayer != null && fpReplay != null)
        {
            this.borrowEquipment(fpReplay.keyframes);

            Morph morph = Morph.getMorph(this.serverPlayer);

            if (morph != null)
            {
                this.cachedForm = FormUtils.copy(morph.getForm());
            }

            ServerNetwork.sendMorphToTracked(this.serverPlayer, fpReplay.form.get());

            this.cacheHp = this.serverPlayer.getHealth();
            this.cacheHunger = this.serverPlayer.getHungerManager().getFoodLevel();
            this.cacheXpLevel = this.serverPlayer.experienceLevel;
            this.cacheXpProgress = this.serverPlayer.experienceProgress;

            applyFilmPlayerSettingsTo(this.serverPlayer, this.film.hp.get(), this.film.hunger.get(), this.film.xpLevel.get(), this.film.xpProgress.get());
        }
    }

    private static final EquipmentSlot[] BORROWED_SLOTS = {EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private void borrowEquipment(ReplayKeyframes keyframes)
    {
        PlayerInventory inventory = this.serverPlayer.getInventory();

        this.borrowedEquipment = true;
        this.cacheSelectedSlot = inventory.selectedSlot;
        this.fpEntity = new MCEntity(this.serverPlayer);

        for (int i = 0; i < ReplayKeyframes.HOTBAR_SIZE; i++)
        {
            this.cachedHotbar.add(inventory.getStack(i).copy());

            if (!keyframes.drivesHotbarSlot(i))
            {
                inventory.setStack(i, ItemStack.EMPTY);
            }
        }

        for (EquipmentSlot slot : BORROWED_SLOTS)
        {
            this.cachedEquipment.put(slot, this.serverPlayer.getEquippedStack(slot).copy());

            if (keyframes.getEquipmentChannel(slot).isEmpty())
            {
                this.serverPlayer.equipStack(slot, ItemStack.EMPTY);
            }
        }
    }

    private void returnEquipment()
    {
        PlayerInventory inventory = this.serverPlayer.getInventory();

        this.borrowedEquipment = false;

        for (int i = 0; i < this.cachedHotbar.size(); i++)
        {
            inventory.setStack(i, this.cachedHotbar.get(i));
        }

        for (Map.Entry<EquipmentSlot, ItemStack> entry : this.cachedEquipment.entrySet())
        {
            this.serverPlayer.equipStack(entry.getKey(), entry.getValue());
        }

        ServerNetwork.sendSelectedSlot(this.serverPlayer, this.cacheSelectedSlot);
    }

    public static void applyFilmPlayerSettingsTo(ServerPlayerEntity player, float hp, float hunger, int xpLevel, float xpProgress)
    {
        player.setHealth(hp);
        player.getHungerManager().setFoodLevel((int) hunger);
        player.setExperienceLevel(xpLevel);
        player.experienceProgress = xpProgress;
    }

    public void updateReplayEntities()
    {
        Map<String, LivingEntity> previous = new HashMap<>(this.actors);

        this.actors.clear();

        List<Replay> list = this.film.replays.getList();

        for (int i = 0; i < list.size(); i++)
        {
            Replay replay = list.get(i);
            boolean isActor = replay.actor.get() || replay.fp.get();

            if (i == this.exception || !isActor || !replay.enabled.get())
            {
                continue;
            }

            if (replay.fp.get() && this.serverPlayer != null)
            {
                if (this.type == PlayerType.NORMAL)
                {
                    this.actors.put(replay.getId(), this.serverPlayer);
                }
            }
            else
            {
                LivingEntity kept = previous.remove(replay.getId());

                if (kept instanceof ActorEntity actor && !actor.isRemoved())
                {
                    this.actors.put(replay.getId(), actor);
                }
                else
                {
                    this.actors.put(replay.getId(), this.spawnActor(replay));
                }
            }
        }

        for (LivingEntity entity : previous.values())
        {
            if (!entity.isPlayer())
            {
                if (entity instanceof ActorEntity actor)
                {
                    actor.dropPickedUp();
                }

                entity.discard();
            }
        }

        this.broadcastActors();
    }

    private ActorEntity spawnActor(Replay replay)
    {
        ActorEntity actor = new ActorEntity(BBSMod.ACTOR_ENTITY, this.world);

        actor.setReplay(this.film.getId(), replay.getId());
        actor.setPickUpItems(replay.actorPickup.get());
        actor.setForm(FormUtils.copy(replay.form.get()));

        this.apply(actor, replay, this.tick, false);
        this.world.spawnEntity(actor);

        return actor;
    }

    private void broadcastActors()
    {
        for (ServerPlayerEntity player : this.world.getPlayers())
        {
            ServerNetwork.sendActors(player, this.film.getId(), this.actors);
        }
    }

    private void reviveLostActors()
    {
        List<String> lost = null;

        for (Map.Entry<String, LivingEntity> entry : this.actors.entrySet())
        {
            LivingEntity actor = entry.getValue();

            if (!actor.isPlayer() && actor.isRemoved())
            {
                if (lost == null)
                {
                    lost = new ArrayList<>();
                }

                lost.add(entry.getKey());
            }
        }

        if (lost == null)
        {
            return;
        }

        for (String id : lost)
        {
            Replay replay = (Replay) this.film.replays.get(id);
            LivingEntity previous = this.actors.get(id);
            boolean killed = previous != null && previous.getRemovalReason() == Entity.RemovalReason.KILLED;

            if (killed || replay == null || !replay.enabled.get())
            {
                this.actors.remove(id);
            }
            else
            {
                this.actors.put(id, this.spawnActor(replay));
            }
        }

        this.broadcastActors();
    }

    public ServerWorld getWorld()
    {
        return this.world;
    }

    public boolean isPlayedBy(ServerPlayerEntity player)
    {
        return this.serverPlayer != null && player != null && this.serverPlayer.getUuid().equals(player.getUuid());
    }

    public String getPlayerName()
    {
        return this.serverPlayer == null ? "" : this.serverPlayer.getGameProfile().getName();
    }

    public boolean isPlayedBy(java.util.UUID player)
    {
        return this.serverPlayer != null && player != null && this.serverPlayer.getUuid().equals(player);
    }

    private void refreshPlayer()
    {
        if (this.serverPlayer == null)
        {
            return;
        }

        ServerPlayerEntity live = this.world.getServer().getPlayerManager().getPlayer(this.serverPlayer.getUuid());

        if (live != null)
        {
            this.serverPlayer = live;
        }
    }

    private TimeWarpMap timeWarp()
    {
        return this.type == PlayerType.RECORDING || this.film == null ? TimeWarpMap.IDENTITY : this.film.camera.getTimeWarp();
    }

    public void apply(LivingEntity actor, Replay replay, float tick, boolean ticking)
    {
        TimeWarpMap warp = this.timeWarp();
        float before;
        boolean stopped = this.film != null && this.type != PlayerType.RECORDING;
        float heldBefore = stopped ? StopMotionClip.quantize(this.film.camera, tick - 1F, false) : tick - 1F;

        if (stopped)
        {
            tick = StopMotionClip.quantize(this.film.camera, tick, false);
        }

        if (warp.isActive())
        {
            before = replay.getTime(warp.sourceTime(heldBefore));
            tick = replay.getTime(warp.sourceTime(tick));
        }
        else
        {
            tick = replay.getTick((int) tick);
            before = stopped && heldBefore != tick - 1F ? replay.getTick((int) heldBefore) : tick - 1F;
        }

        double x = replay.keyframes.x.interpolateDouble(tick);
        double y = replay.keyframes.y.interpolateDouble(tick);
        double z = replay.keyframes.z.interpolateDouble(tick);
        float yawHead = (float) replay.keyframes.headYaw.interpolateDouble(tick);
        float yawBody = (float) replay.keyframes.bodyYaw.interpolateDouble(tick);
        float pitch = (float) replay.keyframes.pitch.interpolateDouble(tick);

        Vec3d pos = actor.getPos();
        boolean grounded = EntityState.isOn(replay.keyframes.grounded.interpolateDouble(tick));

        if (ticking)
        {
            double dY = y - pos.y - (grounded ? ReplayKeyframes.GRAVITY_PROBE : 0D);

            actor.move(MovementType.SELF, new Vec3d(x - pos.x, dY, z - pos.z));
        }

        actor.setPosition(x, y, z);
        actor.setYaw(yawHead);
        actor.setHeadYaw(yawHead);
        actor.setPitch(pitch);
        actor.setBodyYaw(yawBody);
        boolean sneaking = EntityState.isOn(replay.keyframes.state(EntityState.SNEAKING).interpolateDouble(tick));
        boolean swimming = EntityState.isOn(replay.keyframes.state(EntityState.SWIMMING).interpolateDouble(tick));
        boolean gliding = EntityState.isOn(replay.keyframes.state(EntityState.GLIDING).interpolateDouble(tick));

        actor.setSneaking(sneaking);
        actor.setOnGround(grounded);

        actor.setSprinting(EntityState.isOn(replay.keyframes.state(EntityState.SPRINTING).interpolateDouble(tick)));
        actor.setSwimming(swimming);
        ((EntityInvoker) actor).bbs$setFlag(EntityState.FALL_FLYING_FLAG, gliding);
        actor.setPose(EntityState.pose(gliding, swimming, sneaking));

        ((LivingEntityRollAccessor) actor).bbs$setRoll((int) replay.keyframes.roll.interpolateDouble(tick));

        if (actor instanceof ServerPlayerEntity player)
        {
            if (this.borrowedEquipment)
            {
                this.dressPlayer(player, replay.keyframes, tick);
            }
        }
        else
        {
            actor.equipStack(EquipmentSlot.MAINHAND, replay.keyframes.getMainHandStack(tick));
            actor.equipStack(EquipmentSlot.OFFHAND, replay.keyframes.offHand.interpolate(tick, ItemStack.EMPTY));
            actor.equipStack(EquipmentSlot.HEAD, replay.keyframes.armorHead.interpolate(tick, ItemStack.EMPTY));
            actor.equipStack(EquipmentSlot.CHEST, replay.keyframes.armorChest.interpolate(tick, ItemStack.EMPTY));
            actor.equipStack(EquipmentSlot.LEGS, replay.keyframes.armorLegs.interpolate(tick, ItemStack.EMPTY));
            actor.equipStack(EquipmentSlot.FEET, replay.keyframes.armorFeet.interpolate(tick, ItemStack.EMPTY));
        }

        double vx = x - replay.keyframes.x.interpolateDouble(before);
        double vy = y - replay.keyframes.y.interpolateDouble(before);
        double vz = z - replay.keyframes.z.interpolateDouble(before);

        if (vy == 0D && !grounded)
        {
            vy = -ReplayKeyframes.GRAVITY_PROBE;
        }

        actor.setVelocity(vx, vy, vz);

        actor.fallDistance = (float) replay.keyframes.fall.interpolateDouble(tick);
    }

    private void dressPlayer(ServerPlayerEntity player, ReplayKeyframes keyframes, float tick)
    {
        int slot = keyframes.getSelectedSlot(tick);

        if (player.getInventory().selectedSlot != slot)
        {
            ServerNetwork.sendSelectedSlot(player, slot);
        }

        keyframes.applyEquipment(tick, this.fpEntity);
    }

    public boolean tick()
    {
        this.init();

        if (this.countdown > 0)
        {
            this.countdown -= 1;

            return false;
        }

        if (++this.reviveCounter >= REVIVE_INTERVAL)
        {
            this.reviveCounter = 0;
            this.reviveLostActors();
        }

        for (Map.Entry<String, LivingEntity> entry : this.actors.entrySet())
        {
            Replay replay = (Replay) this.film.replays.get(entry.getKey());

            if (replay != null)
            {
                this.apply(entry.getValue(), replay, this.tick, true);
            }
        }

        if (!this.playing)
        {
            return false;
        }

        if (this.tick >= 0)
        {
            this.applyAction();
        }

        this.tick += 1;

        return !this.syncing && this.tick >= this.duration;
    }

    private void applyAction()
    {
        SuperFakePlayer fakePlayer = SuperFakePlayer.get(this.world);
        List<Replay> list = this.film.replays.getList();
        TimeWarpMap warp = this.timeWarp();

        for (int i = 0; i < list.size(); i++)
        {
            if (i == this.exception)
            {
                continue;
            }

            Replay replay = list.get(i);

            if (!replay.enabled.get())
            {
                continue;
            }

            LivingEntity actor = this.actors.get(replay.getId());

            if (!warp.isActive())
            {
                replay.applyActions(actor, fakePlayer, this.film, replay.getTick(this.tick));

                continue;
            }

            int now = (int) Math.floor(replay.getTime(warp.sourceTime(this.tick)));
            Integer last = this.sceneTicks.put(replay.getId(), now);

            if (last != null && now > last && now - last <= SEEK_WALK_LIMIT)
            {
                for (int tick = last + 1; tick <= now; tick++)
                {
                    replay.applyActions(actor, fakePlayer, this.film, tick);
                }
            }
            else if (last == null || now != last)
            {
                replay.applyActions(actor, fakePlayer, this.film, now);
            }
        }

        fakePlayer.flushLids();
    }

    public void syncData(DataPath key, BaseType data)
    {
        this.init();

        BaseValue baseValue = this.film.findRecursively(key);

        if (baseValue != null)
        {
            this.pendingResync = false;
            baseValue.fromData(data);

            this.duration = this.film.calculateDuration();

            if (baseValue == this.film || baseValue.getId().equals("actor") || baseValue.getId().equals("fp") || baseValue.getId().equals("enabled") || baseValue.getId().equals("replays"))
            {
                this.updateReplayEntities();
                OpenableTakeover.clear(this.world, this.film);
            }
            else if (baseValue.getId().equals("actor_pickup") && baseValue.getParent() instanceof Replay replay)
            {
                if (this.actors.get(replay.getId()) instanceof ActorEntity actor)
                {
                    actor.setPickUpItems(replay.actorPickup.get());
                }
            }
            else if (baseValue.getId().equals("form") && baseValue.getParent() instanceof Replay replay)
            {
                if (this.actors.get(replay.getId()) instanceof ActorEntity actor)
                {
                    actor.setForm(FormUtils.copy(replay.form.get()));
                }
            }
        }
        else if (!this.pendingResync && this.serverPlayer != null)
        {
            this.pendingResync = true;

            ServerNetwork.requestFilmResync(this.serverPlayer, this.film.getId());
        }
    }

    public void goTo(int tick)
    {
        this.goTo(this.tick, tick);
    }

    public void goTo(int from, int tick)
    {
        this.init();

        if (from != tick)
        {
            this.tick = from;

            if (Math.abs(tick - from) > SEEK_WALK_LIMIT)
            {
                this.tick = tick;
                this.applyAction();
            }
            else
            {
                while (this.tick != tick)
                {
                    this.tick += this.tick > tick ? -1 : 1;

                    this.applyAction();
                }
            }
        }
        else
        {
            this.tick = tick;
        }

        for (Map.Entry<String, LivingEntity> entry : this.actors.entrySet())
        {
            Replay replay = (Replay) this.film.replays.get(entry.getKey());

            if (replay != null)
            {
                this.apply(entry.getValue(), replay, this.tick, false);
            }
        }
    }

    public void stop()
    {
        SuperFakePlayer fakePlayer = SuperFakePlayer.getIfPresent(this.world);

        if (fakePlayer != null)
        {
            fakePlayer.flushLids();
        }

        for (LivingEntity value : this.actors.values())
        {
            if (!value.isPlayer())
            {
                if (value instanceof ActorEntity actor)
                {
                    actor.dropPickedUp();
                }

                value.discard();
            }
        }

        BBSMod.getActions().stopDamage(this.world, this);

        if (this.borrowedEquipment)
        {
            this.refreshPlayer();

            this.returnEquipment();

            ServerNetwork.sendMorphToTracked(this.serverPlayer, this.cachedForm);

            this.serverPlayer.setHealth(this.cacheHp);
            this.serverPlayer.getHungerManager().setFoodLevel(this.cacheHunger);
            this.serverPlayer.experienceProgress = this.cacheXpProgress;
            this.serverPlayer.setExperienceLevel(this.cacheXpLevel);
        }
    }

    public void toggle()
    {
        this.playing = !this.playing;
    }
}
