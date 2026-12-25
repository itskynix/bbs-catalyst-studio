package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.WorldFreeCam;
import mchorse.bbs_mod.client.FilmRain;
import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.climb.ClimbChannel;
import mchorse.bbs_mod.climb.ClimbFrame;
import mchorse.bbs_mod.climb.ClimbPlan;
import mchorse.bbs_mod.climb.ClimbProbe;
import mchorse.bbs_mod.climb.ClimbTimeline;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.UUID;

public class ClimbSession
{
    private static final float PACE_STEP = 1.15F;
    private static final float PACE_MIN = 0.3F;
    private static final float PACE_MAX = 2.6F;
    private static final float RATE_EASE = 0.3F;
    private static final float BACKWARD = -0.8F;
    private static final float DROP_RATE = -2.5F;
    private static final float FREE_OUT = 0.3F;
    private static final double TELEPORT = 3D;
    private static final float TIRE_REST = 0.0018F;
    private static final float TIRE_MOVE = 0.0028F;
    private static final float TIRE_HARD = 0.006F;
    private static final float RECOVER = 0.004F;
    private static final float SLOWEST = 0.35F;
    private static final float TURN_BACK = 12F;
    private static final float LOOK_DOWN = 55F;
    private static final float HEAD_LIMIT = 80F;
    private static final double HIPS = 0.703125D;
    private static final float PIXEL = 0.9375F / 16F;

    private static final Climb CLIMB = new Climb();

    private static ClimbSession session;
    private static volatile UUID climbing;
    private static boolean spent;
    private static float pace = 1F;
    private static float clock;
    private static float fatigue;
    private static ClimbPlan released;
    private static float releasedProgress;
    private static float sinceRelease;

    private final ClientPlayerEntity player;
    private final World world;

    private ClimbPlan plan;
    private Vec3d position;
    private float ticks;
    private float rate = 1F;
    private boolean dropping;
    private float blocked;
    private float view = Float.NaN;

    public static void init()
    {
        CLIMB.live = true;
        ClimbProbe.rain = FilmRain::isActive;
        MCEntity.climbSource = (entity) -> entity == MinecraftClient.getInstance().player ? CLIMB : null;

        ClientTickEvents.START_CLIENT_TICK.register((mc) ->
        {
            if (session != null && mc.player == session.player)
            {
                mc.player.setVelocity(Vec3d.ZERO);
            }
        });
    }

    public static boolean isActive()
    {
        return session != null;
    }

    public static boolean isClimbing(Entity entity)
    {
        UUID uuid = climbing;

        return uuid != null && entity != null && uuid.equals(entity.getUuid());
    }

    public static boolean holdsBody(Entity entity)
    {
        ClimbSession current = session;

        return current != null && entity == current.player;
    }

    public static void onUse()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;

        if (session != null || spent || !BBSSettings.recordingClimb.get() || player == null || mc.world == null || mc.currentScreen != null || !canClimb(player) || !looksAtWall(mc, player))
        {
            return;
        }

        GameOptions options = mc.options;
        Boolean rightFirst = options.leftKey.isPressed() == options.rightKey.isPressed() ? null : options.rightKey.isPressed();
        ClimbPlan plan = ClimbProbe.find(mc.world, player.getPos(), player.getYaw(), rightFirst, player.getRandom().nextInt(1 << 20));

        if (plan == null)
        {
            return;
        }

        session = new ClimbSession(player, plan);
        climbing = player.getUuid();
        released = null;

        player.setSprinting(false);
        CLIMB.set(session.state(), clock);
        message(!plan.open() ? "bbs.climb.no_room" : !plan.isJump() ? "bbs.climb.hanging" : "bbs.climb.started", options.useKey.getBoundKeyLocalizedText().getString(), options.sneakKey.getBoundKeyLocalizedText().getString(),
            options.leftKey.getBoundKeyLocalizedText().getString(), options.rightKey.getBoundKeyLocalizedText().getString());
    }

    private static boolean canClimb(ClientPlayerEntity player)
    {
        return player.getMainHandStack().isEmpty() && !player.isSpectator() && !player.isDead() && !player.hasVehicle() && !player.isFallFlying() && !player.isTouchingWater()
            && !player.getAbilities().flying && !player.isSneaking() && !VehicleRide.isActive() && !SeatSession.isActive() && !WorldFreeCam.isActive() && !OpenableAnimator.isDragging();
    }

    private static boolean looksAtWall(MinecraftClient mc, ClientPlayerEntity player)
    {
        HitResult target = mc.crosshairTarget;

        if (player.getPitch() > LOOK_DOWN || target != null && target.getType() == HitResult.Type.ENTITY)
        {
            return false;
        }

        return !(target instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS || hit.getSide() != Direction.UP || hit.getPos().y > player.getY() + 0.5D;
    }

    public static boolean onScroll(double vertical)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (session == null || vertical == 0D || mc.currentScreen != null)
        {
            return false;
        }

        pace = MathUtils.clamp(vertical > 0D ? pace * PACE_STEP : pace / PACE_STEP, PACE_MIN, PACE_MAX);
        message("bbs.climb.pace", String.valueOf(Math.round(pace * 100F)));

        return true;
    }

    public static void tick(MinecraftClient mc)
    {
        clock += 1F;

        if (mc.player == null || !mc.options.useKey.isPressed())
        {
            spent = false;
        }

        ClimbSession current = session;

        if (current != null && current.isBroken(mc))
        {
            current.stop();
        }

        if (session != null)
        {
            session.update(mc);
        }

        if (session != null)
        {
            CLIMB.recorded = session.plan.write();
            CLIMB.recordedProgress = session.progress();
            CLIMB.recordedTired = fatigue;
            CLIMB.advance(session.state(), clock - 1F);

            return;
        }

        CLIMB.recorded = "";
        CLIMB.recordedProgress = 0D;
        CLIMB.recordedTired = 0D;
        fatigue = Math.max(fatigue - RECOVER, 0F);
        sinceRelease += 1F;

        if (released == null || sinceRelease > Climb.RELEASE_TICKS || mc.player == null)
        {
            released = null;
            CLIMB.set(Climb.State.NONE, clock);

            return;
        }

        CLIMB.advance(new Climb.State(released, releasedProgress, Climb.fade(sinceRelease), false, fatigue), clock - 1F);
    }

    public static float getEyeHeight(Entity entity)
    {
        Vector3f eyes = holdsBody(entity) ? eyes((ClientPlayerEntity) entity, 1F) : null;

        return eyes == null ? -1F : eyes.y;
    }

    public static Vec3d getCameraOffset(Entity entity, boolean thirdPerson, float tickDelta)
    {
        if (holdsBody(entity))
        {
            session.turnView(tickDelta);
        }

        Vector3f eyes = thirdPerson || entity != MinecraftClient.getInstance().player ? null : eyes((ClientPlayerEntity) entity, tickDelta);

        return eyes == null ? null : new Vec3d(eyes.x, 0D, eyes.z);
    }

    private static Vector3f eyes(ClientPlayerEntity player, float tickDelta)
    {
        return CLIMB.getEyes(tickDelta, MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw), player.getEyeHeight(player.getPose()));
    }

    public static void transformBody(Entity entity, MatrixStack matrices, float tickDelta)
    {
        ClimbFrame frame = frame(entity, tickDelta);

        if (frame == null)
        {
            return;
        }

        float weight = weight(frame, tickDelta);
        float facing = facing((ClientPlayerEntity) entity, tickDelta);

        matrices.translate(0D, HIPS + frame.get(ClimbChannel.SINK) * weight, 0D);
        matrices.multiply(tilt(frame, tickDelta, weight).rotateLocalY(facing).rotateY(-facing));
        matrices.translate(0D, -HIPS, 0D);
    }

    public static float limitHead(Entity entity, float yaw)
    {
        return holdsBody(entity) ? MathUtils.clamp(MathHelper.wrapDegrees(yaw), -HEAD_LIMIT, HEAD_LIMIT) : yaw;
    }

    public static void poseVanilla(Entity entity, EntityModel<?> model, float tickDelta)
    {
        ClimbFrame frame = model instanceof BipedEntityModel<?> ? frame(entity, tickDelta) : null;

        if (frame == null)
        {
            return;
        }

        BipedEntityModel<?> biped = (BipedEntityModel<?>) model;
        ClientPlayerEntity player = (ClientPlayerEntity) entity;
        float weight = weight(frame, tickDelta);
        Vector3d origin = new Vector3d(
            MathHelper.lerp(tickDelta, player.prevX, player.getX()),
            MathHelper.lerp(tickDelta, player.prevY, player.getY()) + HIPS + frame.get(ClimbChannel.SINK) * weight,
            MathHelper.lerp(tickDelta, player.prevZ, player.getZ())
        );
        Quaternionf toBody = tilt(frame, tickDelta, weight).rotateLocalY(facing(player, tickDelta)).conjugate();
        float time = CLIMB.getTime(tickDelta);

        aim(biped.rightArm, toBody, origin, frame.hand(true), 5F, 22F, weight * frame.get(ClimbChannel.RIGHT_HAND));
        aim(biped.leftArm, toBody, origin, frame.hand(false), -5F, 22F, weight * frame.get(ClimbChannel.LEFT_HAND));
        aim(biped.rightLeg, toBody, origin, frame.foot(true, time), 1.9F, 12F, weight);
        aim(biped.leftLeg, toBody, origin, frame.foot(false, time), -1.9F, 12F, weight);

        if (biped instanceof PlayerEntityModel<?> skin)
        {
            skin.rightSleeve.copyTransform(skin.rightArm);
            skin.leftSleeve.copyTransform(skin.leftArm);
            skin.rightPants.copyTransform(skin.rightLeg);
            skin.leftPants.copyTransform(skin.leftLeg);
        }
    }

    private static void aim(ModelPart limb, Quaternionf toBody, Vector3d origin, Vector3d target, float side, float height, float weight)
    {
        Vector3f direction = toBody.transform(target.sub(origin).get(new Vector3f())).add(-side * PIXEL, (float) HIPS - height * PIXEL, 0F).normalize();
        Quaternionf now = new Quaternionf().rotationZYX(limb.roll, limb.yaw, limb.pitch);
        Quaternionf aimed = new Quaternionf().rotationZYX((float) Math.atan2(direction.x, -direction.y), 0F, (float) Math.asin(MathUtils.clamp(direction.z, -1F, 1F)));
        Vector3f angles = new Vector3f();

        Matrices.toCompatibleEulerZYXRadians(now.slerp(aimed, weight), new Vector3f(limb.pitch, limb.yaw, limb.roll), angles);

        limb.setAngles(angles.x, angles.y, angles.z);
    }

    private static ClimbFrame frame(Entity entity, float tickDelta)
    {
        return entity != MinecraftClient.getInstance().player || CLIMB.getWeight(tickDelta) <= 0F ? null : CLIMB.getFrame(tickDelta);
    }

    private static float weight(ClimbFrame frame, float tickDelta)
    {
        return CLIMB.getWeight(tickDelta) * frame.get(ClimbChannel.WEIGHT);
    }

    private static float facing(ClientPlayerEntity player, float tickDelta)
    {
        return MathUtils.PI - MathUtils.toRad(MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw));
    }

    private static Quaternionf tilt(ClimbFrame frame, float tickDelta, float weight)
    {
        float time = CLIMB.getTime(tickDelta);

        return new Quaternionf().rotateX(-MathUtils.toRad(frame.pitch(time) * weight)).rotateZ(-MathUtils.toRad(frame.roll(time) * weight));
    }

    private static void message(String key, Object... args)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.inGameHud != null)
        {
            mc.inGameHud.setOverlayMessage(Text.literal(L10n.lang(key).format(args).get()), false);
        }
    }

    private ClimbSession(ClientPlayerEntity player, ClimbPlan plan)
    {
        this.player = player;
        this.world = player.getWorld();
        this.plan = plan;
        this.position = player.getPos();
    }

    private void turnView(float tickDelta)
    {
        ClimbFrame frame = CLIMB.getFrame(tickDelta);

        if (frame == null)
        {
            return;
        }

        float yaw = frame.yaw();

        if (this.plan.shift() != null && !Float.isNaN(this.view))
        {
            float turn = MathHelper.wrapDegrees(yaw - this.view);

            this.player.setYaw(this.player.getYaw() + turn);
            this.player.prevYaw += turn;
        }

        this.view = yaw;
    }

    private boolean isBroken(MinecraftClient mc)
    {
        return mc.player != this.player || mc.world != this.world || this.player.isDead() || this.player.hasVehicle() || VehicleRide.isActive() || SeatSession.isActive()
            || this.player.getPos().distanceTo(this.position) > TELEPORT || !ClimbProbe.holds(this.world, this.plan);
    }

    private float progress()
    {
        return this.plan.timeline().toProgress(this.ticks);
    }

    private Climb.State state()
    {
        return new Climb.State(this.plan, this.progress(), 1F, true, fatigue);
    }

    private void update(MinecraftClient mc)
    {
        ClimbTimeline timeline = this.plan.timeline();
        boolean keys = mc.currentScreen == null;

        if (keys && mc.options.sneakKey.isPressed())
        {
            this.dropping = true;
        }

        if (this.dropping && this.isClear())
        {
            this.stop();

            return;
        }

        if (this.loseHold(timeline))
        {
            return;
        }

        this.chooseLeg(mc.options, timeline, keys);

        timeline = this.plan.timeline();

        float direction = this.direction(mc.options, timeline, keys);

        if (direction != 0F && this.ticks == timeline.getGrab())
        {
            if (this.shift(direction))
            {
                return;
            }

            direction = 0F;
        }

        float pace = this.effort();
        float before = this.ticks;
        boolean reaching = before < timeline.getGrab();

        if (before >= timeline.getLoose())
        {
            this.rate = Math.max(this.rate, pace);
        }
        else if (this.dropping)
        {
            this.rate = DROP_RATE;
        }
        else if (reaching)
        {
            this.rate = pace;
        }
        else
        {
            float wanted = !keys ? 0F : direction != 0F ? BACKWARD * pace : mc.options.backKey.isPressed() ? BACKWARD * pace : mc.options.useKey.isPressed() ? pace : 0F;

            this.rate = Math.abs(wanted - this.rate) < 0.02F ? wanted : MathHelper.lerp(RATE_EASE, this.rate, wanted);
        }

        this.ticks = Math.min(before + this.rate, timeline.getLength());

        if (!reaching)
        {
            this.ticks = Math.max(this.ticks, timeline.getGrab());
        }
        else if (!mc.options.useKey.isPressed() && !this.plan.isJump())
        {
            this.ticks = Math.min(this.ticks, timeline.getGrab());
        }

        this.tire(this.ticks != before);

        ClimbFrame frame = this.plan.frame(this.progress());
        Vector3d place = frame.position();

        this.position = new Vec3d(place.x, place.y, place.z);
        this.player.setPosition(this.position);
        this.player.setVelocity(Vec3d.ZERO);
        this.player.setNoGravity(true);
        this.player.setOnGround(true);
        this.player.fallDistance = 0F;
        this.player.setBodyYaw(this.player.prevBodyYaw + MathHelper.wrapDegrees(frame.yaw() - this.player.prevBodyYaw));

        if (this.plan.open() && this.ticks >= timeline.getLength())
        {
            if (this.plan.room() == ClimbPlan.CRAWLING)
            {
                this.player.setPose(EntityPose.SWIMMING);
            }
            else if (this.plan.room() == ClimbPlan.CROUCHING)
            {
                this.player.setPose(EntityPose.CROUCHING);
            }

            this.stop();
        }
    }

    private float effort()
    {
        return pace * (1F - SLOWEST * fatigue);
    }

    private void tire(boolean moving)
    {
        float rise = this.plan.rise();
        boolean hard = moving && this.ticks < this.plan.timeline().getGrab() && (rise > 1F || this.plan.kind() == ClimbPlan.TALL && this.plan.shift() == null);
        float rate = hard ? TIRE_HARD : moving ? TIRE_MOVE : TIRE_REST;

        fatigue = Math.min(fatigue + rate * (this.plan.isSlick() ? 1.5F : 1F), 1F);
    }

    private boolean loseHold(ClimbTimeline timeline)
    {
        if (!this.plan.hang() || this.ticks < timeline.getGrab() || this.ticks > timeline.getLeg() || this.plan.hand(true) == ClimbPlan.NONE || this.plan.hand(false) == ClimbPlan.NONE)
        {
            return false;
        }

        boolean right = ClimbProbe.holds(this.world, this.plan, true);

        if (right == ClimbProbe.holds(this.world, this.plan, false))
        {
            return false;
        }

        ClimbPlan next = ClimbProbe.regrip(this.world, this.plan, this.progress(), !right, this.player.getRandom().nextInt(1 << 20));

        if (next == null)
        {
            this.stop();

            return true;
        }

        this.plan = next;
        this.ticks = 0F;
        this.dropping = false;

        return true;
    }

    private float direction(GameOptions options, ClimbTimeline timeline, boolean keys)
    {
        boolean left = options.leftKey.isPressed();
        boolean right = options.rightKey.isPressed();

        if (!keys || left == right || options.useKey.isPressed())
        {
            this.blocked = 0F;

            return 0F;
        }

        return !this.plan.isJump() && !this.dropping && this.ticks >= timeline.getGrab() && this.ticks <= Math.min(timeline.getLeg() + TURN_BACK, timeline.getLoose()) ? right ? 1F : -1F : 0F;
    }

    private boolean shift(float direction)
    {
        if (this.blocked == direction)
        {
            return false;
        }

        ClimbPlan next = ClimbProbe.shift(this.world, this.plan, direction > 0F, this.player.getRandom().nextInt(1 << 20));

        if (next == null)
        {
            this.blocked = direction;
            message("bbs.climb.no_way");

            return false;
        }

        this.plan = next;
        this.ticks = 0F;
        this.rate = this.effort();
        this.blocked = 0F;

        return true;
    }

    private boolean isClear()
    {
        if (this.plan.shift() != null && this.ticks < this.plan.timeline().getGrab())
        {
            return true;
        }

        float out = this.plan.frame(this.progress()).get(ClimbChannel.OUT);

        return out >= FREE_OUT || this.plan.isOver() && out <= -this.plan.depth() - FREE_OUT;
    }

    private void chooseLeg(GameOptions options, ClimbTimeline timeline, boolean keys)
    {
        boolean left = options.leftKey.isPressed();
        boolean right = options.rightKey.isPressed();

        if (keys && options.useKey.isPressed() && left != right && right != this.plan.rightFirst() && this.plan.open() && this.ticks < timeline.getLeg())
        {
            this.plan = this.plan.startWith(right);
        }
    }

    private void stop()
    {
        released = this.plan;
        releasedProgress = this.progress();
        sinceRelease = 0F;
        spent = true;
        session = null;
        climbing = null;

        this.player.setNoGravity(false);
        this.player.setVelocity(Vec3d.ZERO);
    }
}
