package mchorse.bbs_mod.film;

import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import mchorse.bbs.compat.mtr.MtrCompatHelper;
import mchorse.bbs.compat.mtr.MtrConfig;
import mchorse.bbs.compat.mtr.MtrEventTracker;
import mchorse.bbs.compat.mtr.mixin.VehicleRidingMovementAccessor;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.replays.RecordFrame;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.film.replays.UIRangeRecording;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.EntityState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

public class Recorder extends WorldFilmController
{
    @Override
    protected boolean usesTimeWarp()
    {
        return false;
    }

    private static final Logger LOGGER = LogUtils.getLogger();

    public ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
    public final mchorse.bbs_mod.film.eye.PovRecorder pov = new mchorse.bbs_mod.film.eye.PovRecorder();
    public final MtrEventTracker mtrTracker = new MtrEventTracker();
    public final WorldChangeRecorder worldChanges = new WorldChangeRecorder();
    public final SaccadeRecorder saccades = new SaccadeRecorder();

    public final List<RecordedMob> mobs = new ArrayList<>();

    public float hp;
    public float hunger;
    public int xpLevel;
    public float xpProgress;

    private static Matrix4f perspective = new Matrix4f();

    public Form lastForm;
    public Vector3d lastPosition;
    public Vector4f lastRotation;

    public MicrophoneTake microphone;
    public int countdown;
    public final int initialTick;
    public UIRangeRecording rangeRecording;
    private Vector3d rangeOrigin;
    private Vector4f rangeRotation;
    private int rangeStart;

    private Vector3d mark;
    private int markWait;

    private static final double MARK_REACHED = 1D;

    private static final int MARK_TIMEOUT = 20;

    private static final int RANGE_SETTLE = 10;

    public static void renderCameraPreview(Position position, Camera camera, MatrixStack stack)
    {
        if (!BBSSettings.recordingOverlays.get())
        {
            return;
        }

        Vector4f vector = Vectors.TEMP_4F;
        Matrix4f matrix = Matrices.TEMP_4F;
        float x = (float) (position.point.x - camera.getPos().x);
        float y = (float) (position.point.y - camera.getPos().y);
        float z = (float) (position.point.z - camera.getPos().z);
        float fov = MathUtils.toRad(position.angle.fov);
        float aspect = BBSRendering.getVideoWidth() / (float) BBSRendering.getVideoHeight();
        float thickness = 0.025F;

        perspective.identity().perspective(fov, aspect, 0.001F, 100F).invert();

        matrix.identity()
            .rotateY(MathUtils.toRad(position.angle.yaw + 180))
            .rotateX(MathUtils.toRad(-position.angle.pitch));

        BufferBuilder builder;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        transformFrustum(vector, matrix, 1F, 1F);
        Draw.fillBoxTo(builder, stack, x, y, z, x + vector.x, y + vector.y, z + vector.z, thickness, 1F, 1F, 1F, 1F);

        transformFrustum(vector, matrix, -1F, 1F);
        Draw.fillBoxTo(builder, stack, x, y, z, x + vector.x, y + vector.y, z + vector.z, thickness, 1F, 1F, 1F, 1F);

        transformFrustum(vector, matrix, 1F, -1F);
        Draw.fillBoxTo(builder, stack, x, y, z, x + vector.x, y + vector.y, z + vector.z, thickness, 1F, 1F, 1F, 1F);

        transformFrustum(vector, matrix, -1F, -1F);
        Draw.fillBoxTo(builder, stack, x, y, z, x + vector.x, y + vector.y, z + vector.z, thickness, 1F, 1F, 1F, 1F);

        transformFrustum(vector, matrix, 0F, 0F);
        Draw.fillBoxTo(builder, stack, x, y, z, x + vector.x, y + vector.y, z + vector.z, thickness, 0F, 0.5F, 1F, 1F);

        Bufs.draw(builder);

        RenderSystem.disableDepthTest();
    }

    private static void transformFrustum(Vector4f vector, Matrix4f matrix, float x, float y)
    {
        vector.set(x, y, 0F, 1F);
        vector.mul(perspective);
        vector.w = 1F;
        vector.normalize().mul(100F);
        vector.w = 1F;
        vector.mul(matrix);
    }

    public Recorder(Film film, Form form, int replayId, int tick)
    {
        super(film);

        this.lastForm = FormUtils.copy(form);
        this.exception = replayId;
        this.tick = tick;
        this.countdown = TimeUtils.toTick(BBSSettings.recordingCountdown.get());
        this.initialTick = tick;
    }

    public void prepareRange(UIRangeRecording range, ClientPlayerEntity player, int start)
    {
        this.rangeRecording = range;
        this.rangeStart = start;
        this.rangeOrigin = new Vector3d(player.getX(), player.getY(), player.getZ());
        this.rangeRotation = new Vector4f(player.getYaw(), player.getPitch(), player.getHeadYaw(), player.getBodyYaw());
        this.countdown = Math.min(this.countdown, RANGE_SETTLE);
    }

    public boolean missedRangeStart()
    {
        return this.rangeRecording != null && this.markWait > 0;
    }

    public boolean isPreRolling()
    {
        return this.rangeRecording != null && !this.hasNotStarted() && this.tick < this.rangeStart;
    }

    public int getRangeStart()
    {
        return this.rangeStart;
    }

    private void rideAlong(ClientPlayerEntity player)
    {
        Replay replay = CollectionUtils.getSafe(this.film.replays.getList(), this.exception);

        if (replay == null || replay.keyframes.x.isEmpty())
        {
            return;
        }

        ReplayKeyframes frames = replay.keyframes;
        int tick = replay.getTick(this.tick);

        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0F;
        player.setPosition(frames.x.interpolate(tick), frames.y.interpolate(tick), frames.z.interpolate(tick));
        player.setYaw(frames.yaw.interpolate(tick).floatValue());
        player.setPitch(frames.pitch.interpolate(tick).floatValue());
        player.setHeadYaw(frames.headYaw.interpolate(tick).floatValue());
        player.setBodyYaw(frames.bodyYaw.interpolate(tick).floatValue());
    }

    public void awaitMark(Vector3d mark)
    {
        this.mark = mark;
    }

    public boolean hasNotStarted()
    {
        return this.countdown > 0 || this.mark != null;
    }

    public void update()
    {
        this.landMark();

        if (this.countdown > 0)
        {
            this.countdown -= 1;

            return;
        }

        if (this.mark != null && !this.giveUpOnMark())
        {
            return;
        }

        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (this.lastPosition == null)
        {
            this.lastPosition = new Vector3d(player.getX(), player.getY(), player.getZ());
            this.lastRotation = new Vector4f(player.getYaw(), player.getPitch(), player.getHeadYaw(), player.getBodyYaw());

            this.hp = player.getHealth();
            this.hunger = player.getHungerManager().getFoodLevel();
            this.xpLevel = player.experienceLevel;
            this.xpProgress = player.experienceProgress;

            this.captureMobs(player);
            this.startRecording();

            if (this.microphone != null)
            {
                this.microphone.begin(this.tick);
            }
        }

        if (this.isPreRolling())
        {
            this.rideAlong(player);
        }

        if (this.tick >= 0)
        {
            Morph morph = Morph.getMorph(player);

            IEntity vehicle = VehicleRide.getRecorded(this.film, this.exception);

            this.keyframes.record(this.tick, vehicle != null ? vehicle : morph.entity, null);

            if (vehicle == null && VehicleRide.isSeated(player))
            {
                this.keyframes.state(EntityState.RIDING).insert(this.tick, 1D);
            }

            if (MtrConfig.isLocalSpaceRecord() && MtrCompatHelper.isPlayerInVehicle())
            {
                RecordFrame frame = new RecordFrame();

                frame.isMtrRiding = true;
                frame.mtrVehicleId = VehicleRidingMovementAccessor.getRidingVehicleId();
                frame.mtrCarNumber = VehicleRidingMovementAccessor.getRidingVehicleCarNumber();
                frame.mtrLocalX = (float) VehicleRidingMovementAccessor.getRidingVehicleX();
                frame.mtrLocalY = (float) VehicleRidingMovementAccessor.getRidingVehicleY();
                frame.mtrLocalZ = (float) VehicleRidingMovementAccessor.getRidingVehicleZ();
                frame.mtrLocalYaw = MtrCompatHelper.getRelativeYaw(player.getYaw());
                frame.mtrLocalPitch = player.getPitch();
                MtrCompatHelper.populateRecordedVehicleProgress(frame);

                this.keyframes.recordMtrFrame(this.tick, frame);
            }

            this.mtrTracker.update(this.film, this.tick);
            this.worldChanges.update(this.tick);
            this.recordMobs();
            this.pov.record(this.tick, player);
            mchorse.bbs_mod.film.replays.Replay saccadeReplay = mchorse.bbs_mod.utils.CollectionUtils.getSafe(this.film.replays.getList(), this.exception);

            if (saccadeReplay == null || saccadeReplay.saccadicMovement.get())
            {
                this.saccades.record(this.tick, player.getYaw(), player.getPitch(), 0F);
            }
        }

        super.update();
    }

    public void startRecording()
    {
        this.mtrTracker.startRecording(this.film, Math.max(0, this.tick));
        this.worldChanges.start(this.film);
    }

    public void stopRecording()
    {
        this.mtrTracker.stopRecording(this.film, Math.max(0, this.tick));
    }

    public void finishPov()
    {
        this.pov.finish(this.tick);
        this.stopRecording();
    }

    private void landMark()
    {
        if (this.mark == null)
        {
            return;
        }

        if (this.distanceToMark() <= MARK_REACHED)
        {
            this.mark = null;
        }
    }

    private boolean giveUpOnMark()
    {
        this.markWait += 1;

        if (this.markWait < MARK_TIMEOUT)
        {
            return false;
        }

        LOGGER.warn("[BBS film] Recording is starting {} blocks off the replay's mark - the teleport never landed.", String.format("%.2f", this.distanceToMark()));

        this.mark = null;

        return true;
    }

    private double distanceToMark()
    {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        return player == null ? Double.MAX_VALUE : this.mark.distance(player.getX(), player.getY(), player.getZ());
    }

    private void captureMobs(ClientPlayerEntity player)
    {
        float radius = this.film.mobRecordingRadius.get();

        if (radius <= 0)
        {
            return;
        }

        Box box = player.getBoundingBox().expand(radius);
        double radiusSq = radius * radius;

        for (LivingEntity entity : player.getWorld().getEntitiesByClass(LivingEntity.class, box, (e) -> e != player && e.isAlive() && e.squaredDistanceTo(player) <= radiusSq))
        {
            MobForm form = Morph.createMobForm(entity);

            if (form != null)
            {
                this.mobs.add(new RecordedMob(form, entity));
            }
        }
    }

    private void recordMobs()
    {
        for (RecordedMob mob : this.mobs)
        {
            if (mob.entity.getMcEntity().isAlive())
            {
                mob.keyframes.record(this.tick, mob.entity, null);
            }
        }
    }

    public static class RecordedMob
    {
        public final MobForm form;
        public final MCEntity entity;
        public final ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");

        public RecordedMob(MobForm form, Entity mcEntity)
        {
            this.form = form;
            this.entity = new MCEntity(mcEntity);
        }
    }

    public void render(WorldRenderContext context)
    {
        super.render(context);

        renderCameraPreview(this.position, context.camera(), context.matrixStack());
    }

    @Override
    public void shutdown()
    {
        this.worldChanges.stop();

        if (this.microphone != null)
        {
            this.microphone.cancel();
        }

        Vector3d pos = this.rangeOrigin == null ? this.lastPosition : this.rangeOrigin;

        if (pos != null)
        {
            Vector4f rot = this.rangeRotation == null ? this.lastRotation : this.rangeRotation;

            PlayerUtils.teleport(pos.x, pos.y, pos.z, rot.z, rot.y);
            ClientNetwork.sendPlayerForm(this.lastForm);
        }

        super.shutdown();
    }
}
