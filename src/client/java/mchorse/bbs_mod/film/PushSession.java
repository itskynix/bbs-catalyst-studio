package mchorse.bbs_mod.film;

import mchorse.bbs_mod.actions.OpenableTakeover;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

public final class PushSession
{
    private static final double ACCELERATION = 0.004D;
    private static final double DISTANCE = 0.48D;
    private static final double DISTANCE_SWAY = 0.06D;
    private static final double CORRECTION = 0.04D;
    private static final double GRAB = 1.6D;
    private static final double ASIDE = 0.8D;
    private static final double STEP = 0.3D;
    private static final double GRAVITY = 0.04D;
    private static final double DEPTH = 1.3D;
    private static final double LIFT_GRAB = 1.2D;
    private static final double LIFT_LEAN = 0.35D;
    private static final double LIFT_SPEED = 0.035D;
    private static final double SUPPORT = 0.05D;
    private static final double SKIN = 1.0E-3D;
    private static final float STRAIN_EASE = 0.2F;
    private static final float TURN_EASE = 0.3F;

    private static PushSession session;
    private static PushSession falling;

    private final OpenableAnimator.Target target;
    private final Replay replay;
    private final BlockState state;
    private final Direction direction;
    private final Box box;

    private Vec3d position;
    private Vec3d player;
    private double speed;
    private double correction;
    private double fall;
    private float strain;
    private boolean lifted;
    private double floor;
    private double rise;

    private PushSession(OpenableAnimator.Target target, Replay replay, BlockForm form, Vec3d position, Direction direction, Vec3d player)
    {
        this.target = target;
        this.replay = replay;
        this.state = form.blockState.get();
        this.direction = direction;
        this.position = position;
        this.player = player;
        this.box = shape(this.state, form.openablePair.get()).offset(-0.5D, 0D, -0.5D).contract(SKIN);
    }

    public static Box shape(BlockState state, boolean pair)
    {
        Box box = OpenableModel.outline(state);
        BlockPos partner = pair ? OpenableModel.partnerOffset(state) : null;

        return partner == null ? box : box.union(box.offset(partner.getX(), partner.getY(), partner.getZ()));
    }

    public static double distance(float strain)
    {
        return DISTANCE - DISTANCE_SWAY * strain;
    }

    public static boolean isActive()
    {
        return session != null;
    }

    public static boolean holdsBody(Entity entity)
    {
        return session != null && entity == MinecraftClient.getInstance().player;
    }

    public static boolean isPushed(IEntity entity)
    {
        return session != null && entity == session.target.entity().apply(session.replay.getId());
    }

    static String heldId()
    {
        return session == null ? null : session.replay.getId();
    }

    static OpenableAnimator.Target heldTarget()
    {
        return session == null ? null : session.target;
    }

    static float getStrain()
    {
        return session == null ? 0F : session.strain;
    }

    public static boolean onUse()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;

        if (session != null)
        {
            return true;
        }

        if (player == null || mc.world == null || mc.currentScreen != null || !player.isSneaking() || !player.isOnGround() || player.isSpectator() || player.hasVehicle()
            || !player.getMainHandStack().isEmpty() || !player.getOffHandStack().isEmpty() || OpenableAnimator.isDragging() || SeatSession.isActive())
        {
            return false;
        }

        Form settings = OpenableAnimator.settingsForm(mc);
        OpenableAnimator.Target target = settings == null ? null : OpenableAnimator.target();

        if (target == null)
        {
            return false;
        }

        OpenableAnimator.Grab grab = OpenableAnimator.grab(mc, target, OpenableTakeover::isPushable);

        if (grab != null)
        {
            Vec3d at = OpenableAnimator.place(target, grab.replay());

            return start(player, target, grab.replay(), grab.form(), at);
        }

        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
        {
            return false;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        Vec3d at = Vec3d.ofBottomCenter(pos);

        if (!OpenableTakeover.isPushable(state) || !mc.world.getBlockState(pos.up()).getCollisionShape(mc.world, pos.up()).isEmpty() || !fits(player, shape(state, OpenableModel.partnerOffset(state) != null).offset(-0.5D, 0D, -0.5D), at))
        {
            return false;
        }

        OpenableAnimator.Adopted adopted = OpenableAnimator.adopt(mc, target.film(), pos, state, settings.openableAngle.get());

        if (adopted == null)
        {
            return false;
        }

        if (OpenableModel.isContainer(state))
        {
            ContainerSession.expect(adopted.taken().get(0), target, adopted.replay());
        }

        ClientNetwork.sendOpenableTakeover(adopted.taken());
        target.rebuild().run();

        return start(player, target, adopted.replay(), (BlockForm) adopted.replay().form.get(), at);
    }

    private static boolean start(ClientPlayerEntity player, OpenableAnimator.Target target, Replay replay, BlockForm form, Vec3d at)
    {
        Box box = shape(form.blockState.get(), form.openablePair.get()).offset(-0.5D, 0D, -0.5D);
        boolean below = isBelow(player.getPos(), player.getHorizontalFacing(), box.offset(at));

        if (!below && !fits(player, box, at))
        {
            return false;
        }

        session = new PushSession(target, replay, form, at, player.getHorizontalFacing(), player.getPos());
        session.lifted = below;
        session.floor = player.getY();

        if (falling != null && falling.replay == replay)
        {
            falling = null;
        }

        session.key();
        player.setSprinting(false);

        return true;
    }

    static boolean fits(Entity player, Box box, Vec3d at)
    {
        return fits(player.getPos(), player.getHorizontalFacing(), box.offset(at));
    }

    static boolean fits(Vec3d player, Direction direction, Box box)
    {
        double distance = gap(player, direction, box);

        return distance > 0D && distance < GRAB && Math.abs(player.y - box.minY) < STEP && isInFront(player, direction, box);
    }

    static boolean isBelow(Vec3d player, Direction direction, Box box)
    {
        double distance = gap(player, direction, box);
        double depth = player.y - box.minY;

        return distance > -LIFT_LEAN && distance < LIFT_GRAB && depth >= STEP && depth < DEPTH && isInFront(player, direction, box);
    }

    private static boolean isInFront(Vec3d player, Direction direction, Box box)
    {
        Direction side = direction.rotateYClockwise();
        double across = player.getComponentAlongAxis(side.getAxis());

        return across > box.getMin(side.getAxis()) - ASIDE + 0.5D && across < box.getMax(side.getAxis()) + ASIDE - 0.5D;
    }

    private static double gap(Vec3d player, Direction direction, Box box)
    {
        double at = player.getComponentAlongAxis(direction.getAxis());

        return direction.getDirection() == Direction.AxisDirection.POSITIVE ? box.getMin(direction.getAxis()) - at : at - box.getMax(direction.getAxis());
    }

    static void tick(MinecraftClient mc)
    {
        if (falling != null && !falling.drop(mc))
        {
            falling = null;
        }

        PushSession current = session;

        if (current == null)
        {
            return;
        }

        if (mc.player == null || mc.world == null || mc.currentScreen != null || !mc.options.useKey.isPressed() || !mc.player.isOnGround() || OpenableAnimator.target() == null)
        {
            session = null;

            if (current.lifted && mc.world != null && !current.isSupported(mc.world))
            {
                falling = current;
            }

            return;
        }

        current.update(mc);
    }

    private boolean isSupported(World world)
    {
        return this.collide(world, new Vec3d(0D, -SUPPORT, 0D)).y > -SUPPORT * 0.8D;
    }

    private void lift(World world, int input)
    {
        this.rise += MathHelper.clamp(-input * LIFT_SPEED - this.rise, -ACCELERATION, ACCELERATION);

        Vec3d moved = this.collide(world, new Vec3d(0D, Math.min(this.rise, this.floor - this.position.y), 0D));

        if (Math.abs(moved.y) < 1.0E-5D)
        {
            this.rise = 0D;

            return;
        }

        this.position = this.position.add(moved);
        this.key();
    }

    private void update(MinecraftClient mc)
    {
        ClientPlayerEntity player = mc.player;
        Vec3d forward = Vec3d.of(this.direction.getVector());
        double moved = player.getPos().subtract(this.player).dotProduct(forward) - this.correction;
        double carried = this.speed > 0D ? MathHelper.clamp(moved, 0D, this.speed) : MathHelper.clamp(moved, this.speed, 0D);

        this.player = player.getPos();

        if (Math.abs(carried) > 1.0E-5D)
        {
            this.position = this.position.add(collide(mc.world, forward.multiply(carried)));
            this.key();
        }

        boolean deep = this.lifted && this.position.y < this.floor - 1.0E-4D;
        int input = (mc.options.forwardKey.isPressed() ? 1 : 0) - (mc.options.backKey.isPressed() ? 1 : 0);

        if (deep)
        {
            this.lift(mc.world, input);
        }
        else if (this.isSupported(mc.world))
        {
            this.lifted = false;
        }
        else if (!this.lifted)
        {
            falling = this;
            session = null;

            return;
        }

        double wanted = deep ? 0D : input * HandHold.PUSH_SPEED;

        this.speed += MathHelper.clamp(wanted - this.speed, -ACCELERATION, ACCELERATION);

        boolean blocked = this.speed != 0D && collide(mc.world, forward.multiply(this.speed)).dotProduct(forward) / this.speed < 0.5D;

        if (blocked)
        {
            this.speed = 0D;
        }

        this.correction = MathHelper.clamp((gap(this.player, this.direction, this.box.offset(this.position)) - distance(this.strain)) * 0.3D, -CORRECTION, CORRECTION);

        Vec3d velocity = forward.multiply(this.speed + this.correction);

        player.setVelocity(velocity.x, player.getVelocity().y, velocity.z);

        float strain = HandHold.strain(blocked ? input : (float) (this.speed / HandHold.PUSH_SPEED));

        this.strain += (strain - this.strain) * STRAIN_EASE;
        player.setBodyYaw(player.prevBodyYaw + MathHelper.wrapDegrees(this.direction.asRotation() - player.prevBodyYaw) * TURN_EASE);
    }

    private Vec3d collide(World world, Vec3d movement)
    {
        Box box = this.box.offset(this.position);
        List<VoxelShape> others = new ArrayList<>();

        for (Box other : DoorCollision.touching(box.stretch(movement), (entity) -> entity == this.target.entity().apply(this.replay.getId())))
        {
            others.add(VoxelShapes.cuboid(other));
        }

        return Entity.adjustMovementForCollisions(null, movement, box, world, others);
    }

    private boolean drop(MinecraftClient mc)
    {
        if (mc.world == null || OpenableAnimator.target() == null || this.position.y < mc.world.getBottomY())
        {
            return false;
        }

        this.fall += GRAVITY;

        Vec3d down = collide(mc.world, new Vec3d(0D, -this.fall, 0D));

        this.position = this.position.add(down);
        this.key();

        if (down.y > -this.fall + SKIN)
        {
            mc.world.playSound(this.position.x, this.position.y, this.position.z, this.state.getSoundGroup().getFallSound(), SoundCategory.BLOCKS, MathUtils.clamp((float) this.fall * 2F, 0.3F, 1F), 0.7F, false);

            return false;
        }

        return true;
    }

    private void key()
    {
        int tick = this.target.tick().getAsInt();

        key(this.replay.keyframes.x, tick, this.position.x);
        key(this.replay.keyframes.y, tick, this.position.y);
        key(this.replay.keyframes.z, tick, this.position.z);

        IEntity entity = this.target.entity().apply(this.replay.getId());

        if (entity != null)
        {
            entity.setPosition(this.position.x, this.position.y, this.position.z);
        }
    }

    private static void key(KeyframeChannel<Double> channel, int tick, double value)
    {
        Keyframe<Double> keyframe = channel.get(channel.insert(tick, value));

        if (keyframe != null)
        {
            keyframe.getInterpolation().setInterp(Interpolations.LINEAR);
        }
    }
}
