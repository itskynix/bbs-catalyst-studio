package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.modifiers.FovPunchClip;
import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.camera.controller.ICameraController;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.function.IntSupplier;

public final class RecapScene implements ICameraController
{
    public static final RecapScene INSTANCE = new RecapScene();

    private static boolean active;
    private static RecapRecord record;
    private static RecapTrack track;
    private static IntSupplier cursor = () -> 0;
    private static boolean playing;
    private static float transition;
    private static long baseDayTime;

    private static final CameraClipContext CONTEXT = new CameraClipContext();
    private static final Position LAST = new Position();
    private static Position manual;

    private static RecapMotion motion;
    private static RecapEnvironment environment;
    private static final RecapEnvironment.Sample AROUND = new RecapEnvironment.Sample();
    private static RecapData data = new RecapData();
    private static RecapPov.Playback povPlayback;
    private static final RecapGear.Frame GEAR = new RecapGear.Frame();
    private static final RecapHudStream.Snapshot HUD_NOW = new RecapHudStream.Snapshot();
    private static final RecapGhosts GHOSTS = new RecapGhosts();

    private static final Position FREE = new Position();
    private static boolean freeSet;

    private final RecapMotion.Frame frame = new RecapMotion.Frame();
    private final RecapMotion.Frame auxFrame = new RecapMotion.Frame();
    private final RecapMotion.Frame auxFrameNext = new RecapMotion.Frame();

    private static boolean renderingSeatedActor;
    private static boolean lendingActor;
    private static boolean recordedSpectator;
    private static boolean lendingItemUse;
    private static net.minecraft.util.Hand lentUseHand = net.minecraft.util.Hand.MAIN_HAND;
    private static net.minecraft.item.ItemStack lentUseStack = net.minecraft.item.ItemStack.EMPTY;
    private static int lentUseTimeLeft;

    public static boolean isLendingActor(net.minecraft.entity.LivingEntity entity)
    {
        return lendingActor && entity == MinecraftClient.getInstance().player;
    }

    public static boolean isRecordedSpectator()
    {
        return recordedSpectator;
    }

    public static boolean isRenderingSeatedActor(net.minecraft.entity.LivingEntity entity)
    {
        return renderingSeatedActor && entity == MinecraftClient.getInstance().player;
    }

    public static boolean isLendingItemUse(net.minecraft.entity.LivingEntity entity)
    {
        return lendingItemUse && entity == MinecraftClient.getInstance().player;
    }

    public static net.minecraft.util.Hand lentUseHand()
    {
        return lentUseHand;
    }

    public static net.minecraft.item.ItemStack lentUseStack()
    {
        return lentUseStack;
    }

    public static int lentUseTimeLeft()
    {
        return lentUseTimeLeft;
    }

    private final RecapTrack.Sample sample = new RecapTrack.Sample();
    private final Position position = new Position();
    private RecapActor actor;
    private static final String OTHER = "recap:";
    private final java.util.Map<String, RecapActor> others = new java.util.HashMap<>();
    private final RecapEntities.Frame otherFrame = new RecapEntities.Frame();
    private final java.util.WeakHashMap<Entity, IEntity> wrapped = new java.util.WeakHashMap<>();

    private RecapScene()
    {}

    public static void show(RecapRecord shown, RecapData recorded, IntSupplier at)
    {
        RecapData all = recorded == null ? new RecapData() : recorded;

        RecapWorldOverlay.attach(all.events);

        if (record != shown || data != all)
        {
            freeSet = record != shown ? false : freeSet;
            GHOSTS.clear();
            RecapSettler.reset();

            if (all.baseline != null)
            {
                all.baseline.invalidateCache();
            }
        }

        if (povPlayback == null || data != all)
        {
            povPlayback = new RecapPov.Playback(all.pov, all.gear, all.motion);
        }

        if (record != shown)
        {
            clearOwnView();
        }

        if (shown != null)
        {
            RecapDress.prepare(shown.looks.values());
        }

        data = all;
        motion = all.motion;
        environment = all.environment;

        MinecraftClient mc = MinecraftClient.getInstance();

        active = false;
        baseDayTime = mc.world == null ? 6000L : mc.world.getTimeOfDay() % 24000L;

        active = shown != null;
        record = shown;
        track = all.track;
        cursor = at;
    }

    public static RecapData getData()
    {
        return data;
    }

    public static void hide()
    {
        if (active)
        {
            stopSounds();
            RecapSounds.stopActive();
            RecapParticles.clearSpawned();
        }

        RecapSettler.reset();

        RecapWorldOverlay.detach();

        manual = null;
        active = false;
        record = null;
        track = null;
        motion = null;
        environment = null;
        data = new RecapData();
        povPlayback = null;
        clearOwnView();
        RecapDress.setHovered(null);
        RecapDress.setSelected(null);
        GHOSTS.clear();
        traveling = false;
        freeSet = false;
        playing = false;
    }

    public static void reset()
    {
        boolean wasShown = active;

        RecapWorldOverlay.drop();
        hide();
        mchorse.bbs_mod.BBSModClient.getCameraController().remove(INSTANCE);

        if (wasShown)
        {
            mchorse.bbs_mod.client.BBSRendering.setCustomSize(false);
        }
    }

    public static void setPlaying(boolean isPlaying)
    {
        playing = isPlaying;
    }

    private static boolean traveling;

    public static void setTraveling(boolean isTraveling)
    {
        traveling = isTraveling;
    }

    public static boolean isTraveling()
    {
        return traveling && active;
    }

    public static boolean isActive()
    {
        return active && record != null && MinecraftClient.getInstance().world != null;
    }

    public static String recordedDimension()
    {
        if (!isActive() || record.dimensions.isEmpty())
        {
            return null;
        }

        return record.dimensions.at((int) Math.floor(RecapClips.sourceTime(record.clips, time())));
    }

    public static boolean needsServerTravel()
    {
        String at = recordedDimension();

        return at != null && !at.equals(RecapWorldOverlay.dimensionOf(MinecraftClient.getInstance().world));
    }

    public static boolean showsIsolatedStage()
    {
        if (!isActive() || !needsServerTravel() || MinecraftClient.getInstance().getServer() != null)
        {
            return false;
        }

        return data.baseline != null && data.baseline.hasDimension(recordedDimension());
    }

    public static String effectiveDimension()
    {
        return showsIsolatedStage() ? recordedDimension() : RecapWorldOverlay.dimensionOf(MinecraftClient.getInstance().world);
    }

    public static boolean isElsewhere()
    {
        return needsServerTravel() && !showsIsolatedStage();
    }

    public static boolean hasCamera()
    {
        return isActive() && track != null && !track.isEmpty();
    }

    public static float time()
    {
        return cursor.getAsInt() + (playing ? transition : 0F);
    }

    public static float sourceNow()
    {
        return isActive() ? RecapClips.sourceTime(record.clips, time()) : 0F;
    }

    public static float subTick()
    {
        float source = sourceNow();

        return Math.max(0F, Math.min(1F, source - (float) Math.floor(source)));
    }

    private static boolean on(RecapOption option)
    {
        return isActive() && record.isOn(option);
    }

    public static boolean hidesBlocks()
    {
        return isActive() && (!record.isOn(RecapOption.BLOCKS) || showsIsolatedStage());
    }

    public static boolean hidesSky()
    {
        return isActive() && !record.isOn(RecapOption.SKY);
    }

    public static boolean hidesParticles()
    {
        return isActive() && !record.isOn(RecapOption.PARTICLES);
    }

    public static boolean hidesLabels()
    {
        return isActive() && !record.isOn(RecapOption.NAME_TAGS);
    }

    public static boolean hidesBeacons()
    {
        return isActive() && !record.isOn(RecapOption.BEACON_BEAMS);
    }

    public static boolean hides(Entity entity)
    {
        if (!isActive())
        {
            return false;
        }

        if (record.hiddenTypes.contains(net.minecraft.entity.EntityType.getId(entity.getType()).toString()))
        {
            return true;
        }

        if (data.hasEntities())
        {
            return true;
        }

        return entity instanceof PlayerEntity ? !record.isOn(RecapOption.PLAYERS) : !record.isOn(RecapOption.ENTITIES);
    }

    public static boolean mutesLiveSound(net.minecraft.client.sound.SoundInstance sound)
    {
        if (RecapSounds.replaying || !isActive() || !data.hasSounds() || sound == null)
        {
            return false;
        }

        net.minecraft.sound.SoundCategory category = sound.getCategory();

        return category == net.minecraft.sound.SoundCategory.BLOCKS || category == net.minecraft.sound.SoundCategory.HOSTILE
            || category == net.minecraft.sound.SoundCategory.NEUTRAL || category == net.minecraft.sound.SoundCategory.PLAYERS
            || category == net.minecraft.sound.SoundCategory.RECORDS || category == net.minecraft.sound.SoundCategory.VOICE;
    }

    public static boolean mutesLiveParticles()
    {
        return !RecapParticles.replaying && !RecapRecorder.ambient && isActive() && data.hasParticles();
    }

    public static void playEffects(int from, int to)
    {
        if (!isActive() || to <= from)
        {
            return;
        }

        int sourceFrom = (int) Math.floor(RecapClips.sourceTime(record.clips, from));
        int sourceTo = (int) Math.floor(RecapClips.sourceTime(record.clips, to));

        if (sourceTo <= sourceFrom)
        {
            return;
        }

        String here = effectiveDimension();

        if (!showsIsolatedStage())
        {
            RecapWorldOverlay.playActions(sourceFrom, sourceTo, here);
        }

        if (data.sounds != null)
        {
            data.sounds.play(sourceFrom, sourceTo, here);
        }

        if (data.particles != null && record.isOn(RecapOption.PARTICLES))
        {
            data.particles.play(sourceFrom, sourceTo, here);
        }
    }

    public static mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip povClip()
    {
        if (!isActive())
        {
            return null;
        }

        int tick = cursor.getAsInt();
        mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip found = null;

        for (Clip clip : record.clips.get())
        {
            if (on(clip, tick) && clip instanceof mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip eye && (found == null || eye.layer.get() >= found.layer.get()))
            {
                found = eye;
            }
        }

        return found;
    }

    public static RecapGear.Frame gearNow()
    {
        if (!isActive() || data.gear == null || !data.gear.sample(RecapClips.sourceTime(record.clips, time()), GEAR))
        {
            return null;
        }

        return GEAR;
    }

    public static RecapHudStream.Snapshot hudNow()
    {
        if (!isActive() || data.hud == null)
        {
            return null;
        }

        data.hud.sample(sourceNow(), HUD_NOW);

        return HUD_NOW;
    }

    public static boolean placesCamera(Clip clip)
    {
        return !(clip instanceof FxClip || clip instanceof mchorse.bbs_mod.camera.clips.misc.KeyedToolClip || clip instanceof AudioClip
            || clip instanceof ShakeClip || clip instanceof FovPunchClip);
    }

    private static boolean on(Clip clip, int tick)
    {
        return clip.enabled.get() && tick >= clip.tick.get() && tick < clip.tick.get() + clip.duration.get();
    }

    public static boolean hasCameraClip()
    {
        if (!isActive())
        {
            return false;
        }

        int tick = cursor.getAsInt();

        for (Clip clip : record.clips.get())
        {
            if (on(clip, tick) && placesCamera(clip))
            {
                return true;
            }
        }

        return false;
    }

    public static boolean isPointOfView()
    {
        return isActive() && manual == null && (!hasOwnView() || mchorse.bbs_mod.BBSModClient.getVideoRecorder().isRecording()) && !isElsewhere() && povClip() != null;
    }

    public static boolean isFirstPerson()
    {
        return isPointOfView() && povClip().perspective.get() == mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip.PERSPECTIVE_FIRST;
    }

    public static mchorse.bbs_mod.film.replays.Replay povReplay()
    {
        return isActive() && povPlayback != null ? povPlayback.replay(RecapClips.sourceTime(record.clips, time())) : null;
    }

    public static float povTick()
    {
        if (povReplay() == null)
        {
            return 0F;
        }

        return Math.max(0F, RecapClips.sourceTime(record.clips, time()) - povPlayback.start());
    }

    public static boolean isFreeCamera()
    {
        return isActive() && manual == null && (!hasCameraClip() || isElsewhere());
    }

    public static void setFree(Position position)
    {
        FREE.set(position);
        freeSet = true;
    }

    public static boolean showsHud(RecapOption option)
    {
        return option.group == RecapOption.Group.HUD && isPointOfView() && record.isOn(option);
    }

    private static boolean around()
    {
        return isActive() && environment != null && environment.sample(RecapClips.sourceTime(record.clips, time()), AROUND);
    }

    public static Long timeOfDay()
    {
        if (!isActive())
        {
            return null;
        }

        boolean set = on(RecapOption.TIME_OF_DAY);
        Long recorded = !set && around() ? AROUND.time : null;
        long base = set ? record.getValue(RecapOption.TIME_OF_DAY) : (recorded != null ? recorded : baseDayTime);
        Long clipped = RecapClips.dayTime(record.clips, time(), base);

        if (clipped != null)
        {
            return clipped;
        }

        return set ? (long) record.getValue(RecapOption.TIME_OF_DAY) : recorded;
    }

    public static Double weather()
    {
        if (on(RecapOption.WEATHER))
        {
            return record.getValue(RecapOption.WEATHER) > 0 ? 1D : 0D;
        }

        return around() ? (double) AROUND.rain : null;
    }

    public static Double thunder()
    {
        if (on(RecapOption.WEATHER))
        {
            return record.getValue(RecapOption.WEATHER) > 1 ? 1D : 0D;
        }

        return around() ? (double) AROUND.thunder : null;
    }

    public static Integer fogColor()
    {
        if (on(RecapOption.FOG_COLOR))
        {
            return record.getValue(RecapOption.FOG_COLOR);
        }

        return showsIsolatedStage() ? RecapBaseline.atmosphereColor(recordedDimension()) : null;
    }

    public static Float fogDistance()
    {
        return on(RecapOption.FOG) ? (float) record.getValue(RecapOption.FOG) : null;
    }

    public static boolean nightVision()
    {
        return on(RecapOption.NIGHT_VISION);
    }

    public static final String RECORDER = "player";

    private static Position peek;
    private static int peekTick;
    private static String watched;
    private static Vec3d watchOffset;
    private static String eyesOf;

    public static RecapLook look(String id)
    {
        return isActive() ? record.looks.get(id) : null;
    }

    public static boolean showsNames()
    {
        return isActive() && record.isOn(RecapOption.NAME_TAGS);
    }

    public static Entity drawnEntity(String id)
    {
        return RECORDER.equals(id) ? MinecraftClient.getInstance().player : GHOSTS.drawn(id);
    }

    public static Vec3d entityFeet(String id)
    {
        if (!isActive() || id == null || id.isEmpty() || isElsewhere())
        {
            return null;
        }

        float source = RecapClips.sourceTime(record.clips, time());

        if (RECORDER.equals(id))
        {
            RecapMotion.Frame at = new RecapMotion.Frame();

            return frameAt(track, motion, source, at, 1.62D) ? new Vec3d(at.x, at.y, at.z) : null;
        }

        if (data.entities != null)
        {
            String here = effectiveDimension();
            RecapEntities.Frame at = new RecapEntities.Frame();

            for (RecapEntities.Track other : data.entities.getTracks())
            {
                if (other.uuid.equals(id) && (other.dimension == null || here == null || other.dimension.equals(here)) && other.sample(source, at))
                {
                    return new Vec3d(at.x, at.y, at.z);
                }
            }
        }

        return null;
    }

    public static Vec3d listenerPosition()
    {
        Vec3d feet = isActive() ? entityFeet(record.listener) : null;

        return feet == null ? null : feet.add(0D, 1.5D, 0D);
    }

    private static Position lookingAt(Vec3d from, Vec3d at, float fov)
    {
        double dx = at.x - from.x, dy = at.y - from.y, dz = at.z - from.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        Position position = new Position();

        position.point.set(from.x, from.y, from.z);
        position.angle.set(yaw + 180F, pitch, 0F, fov);

        return position;
    }

    public static void peekAt(String id)
    {
        Vec3d feet = entityFeet(id);

        if (feet == null)
        {
            return;
        }

        Vec3d middle = feet.add(0D, 1D, 0D);
        Vec3d forward = Vec3d.fromPolar(LAST.angle.pitch, LAST.angle.yaw - 180F);

        watched = null;
        eyesOf = null;
        peek = lookingAt(middle.subtract(forward.multiply(3.5D)), middle, LAST.angle.fov);
        peekTick = cursor.getAsInt();
    }

    public static void watch(String id)
    {
        Vec3d feet = id == null ? null : entityFeet(id);

        peek = null;
        watched = null;
        eyesOf = null;

        if (feet == null)
        {
            return;
        }

        Vec3d offset = new Vec3d(LAST.point.x, LAST.point.y, LAST.point.z).subtract(feet);
        double distance = offset.length();

        if (distance < 2D || distance > 8D)
        {
            Vec3d forward = Vec3d.fromPolar(Math.max(15F, LAST.angle.pitch), LAST.angle.yaw - 180F);

            offset = new Vec3d(0D, 1D, 0D).subtract(forward.multiply(4D));
        }

        watched = id;
        watchOffset = offset;
    }

    public static String watched()
    {
        return watched;
    }

    public static boolean hasOwnView()
    {
        return peek != null || watched != null || eyesOf != null;
    }

    public static void clearOwnView()
    {
        peek = null;
        watched = null;
        eyesOf = null;
    }

    private static Position ownView()
    {
        if (mchorse.bbs_mod.BBSModClient.getVideoRecorder().isRecording())
        {
            return null;
        }

        if (peek != null && (playing || cursor.getAsInt() != peekTick))
        {
            peek = null;
        }

        if (eyesOf != null)
        {
            return eyesView();
        }

        if (watched != null)
        {
            Vec3d feet = entityFeet(watched);

            return feet == null ? null : lookingAt(feet.add(watchOffset), feet.add(0D, 1D, 0D), LAST.angle.fov);
        }

        return peek;
    }

    public static String pickEntity(float x, float y, float aspect)
    {
        if (!isActive())
        {
            return null;
        }

        double tan = Math.tan(Math.toRadians(LAST.angle.fov) / 2D);
        Vec3d forward = Vec3d.fromPolar(LAST.angle.pitch, LAST.angle.yaw - 180F);
        double yaw = Math.toRadians(LAST.angle.yaw - 180F);
        Vec3d right = new Vec3d(-Math.cos(yaw), 0D, -Math.sin(yaw));
        Vec3d up = right.crossProduct(forward);
        double roll = Math.toRadians(LAST.angle.roll);
        double px = x * tan * aspect, py = y * tan;
        double rx = px * Math.cos(roll) - py * Math.sin(roll);
        double ry = px * Math.sin(roll) + py * Math.cos(roll);
        Vec3d direction = forward.add(right.multiply(rx)).add(up.multiply(ry)).normalize();
        Vec3d from = new Vec3d(LAST.point.x, LAST.point.y, LAST.point.z);

        return RecapDress.pick(from, from.add(direction.multiply(256D)));
    }

    public static RecapRecord getRecord()
    {
        return isActive() ? record : null;
    }

    public static boolean isFlown()
    {
        return manual != null;
    }

    public static boolean viewsThroughClips()
    {
        return manual == null && !hasOwnView();
    }

    public static boolean showsEntity(String id, String type)
    {
        if (!isActive())
        {
            return true;
        }

        RecapLook look = record.looks.get(id);

        if (record.hiddenTypes.contains(type) || (look != null && look.hidden))
        {
            return false;
        }

        return !id.equals(eyesOf) || mchorse.bbs_mod.BBSModClient.getVideoRecorder().isRecording();
    }

    public static boolean hidesSpectators()
    {
        return isActive() && record.hideSpectators;
    }

    public static boolean hidesParticleType(String id)
    {
        return isActive() && record.hiddenParticles.contains(id);
    }

    public static void lookThrough(String id)
    {
        clearOwnView();
        eyesOf = id != null && entityFeet(id) != null ? id : null;
    }

    public static String lookingThrough()
    {
        return eyesOf;
    }

    private static Position eyesView()
    {
        float source = RecapClips.sourceTime(record.clips, time());
        float fov = LAST.angle.fov;

        if (RECORDER.equals(eyesOf))
        {
            RecapMotion.Frame at = new RecapMotion.Frame();

            if (!frameAt(track, motion, source, at, 1.62D))
            {
                return null;
            }

            Position eyes = new Position();

            eyes.point.set(at.x, at.y + (at.pose == net.minecraft.entity.EntityPose.CROUCHING ? 1.27D : 1.62D), at.z);
            eyes.angle.set(at.headYaw + 180F, at.pitch, 0F, fov);

            return eyes;
        }

        if (data.entities == null)
        {
            return null;
        }

        RecapEntities.Frame at = new RecapEntities.Frame();

        for (RecapEntities.Track other : data.entities.getTracks())
        {
            if (other.uuid.equals(eyesOf) && other.sample(source, at))
            {
                Position eyes = new Position();

                eyes.point.set(at.x, at.y + 1.62D, at.z);
                eyes.angle.set(at.head + 180F, at.pitch, 0F, fov);

                return eyes;
            }
        }

        return null;
    }

    public static void visit(String id)
    {
        peekAt(id);

        if (peek != null && isFreeCamera())
        {
            setFree(peek);
            peek = null;
        }
    }

    public static void setManual(Position position)
    {
        if (position != null)
        {
            clearOwnView();
        }

        manual = position;
    }

    public static Position getLast()
    {
        return LAST;
    }

    public static CameraClipContext getContext()
    {
        return CONTEXT;
    }

    @Override
    public int getPriority()
    {
        return 100400;
    }

    public boolean base(float time, RecapTrack.Sample out)
    {
        if (!isActive())
        {
            return false;
        }

        float source = RecapClips.sourceTime(record.clips, time);

        if (track != null && track.sample(source, out))
        {
            return true;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return false;
        }

        Vec3d eye = mc.player.getCameraPosVec(1F);

        out.x = eye.x;
        out.y = eye.y;
        out.z = eye.z;
        out.yaw = mc.player.getYaw();
        out.pitch = mc.player.getPitch();
        out.fov = mc.options.getFov().getValue();

        return true;
    }

    @Override
    public void setup(Camera camera, float frameTransition)
    {
        transition = Math.max(0F, Math.min(1F, frameTransition));

        float time = time();
        int now = cursor.getAsInt();

        if (isActive())
        {
            float source = RecapClips.sourceTime(record.clips, time);
            boolean exporting = mchorse.bbs_mod.BBSModClient.getVideoRecorder().isRecording();

            if (!showsIsolatedStage())
            {
                RecapWorldOverlay.update(MinecraftClient.getInstance().world, (int) Math.floor(RecapClips.sourceTime(record.clips, now)));
            }

            RecapSettler.update(record, data, effectiveDimension(), source, playing, exporting);
        }

        if (manual != null)
        {
            manual.apply(camera);
            LAST.set(manual);

            return;
        }

        Position own = ownView();

        if (own != null)
        {
            own.apply(camera);
            LAST.set(own);

            return;
        }

        if (!this.base(time, this.sample))
        {
            return;
        }

        boolean elsewhere = isElsewhere();
        boolean free = !hasCameraClip() || elsewhere;

        if (free && !freeSet)
        {
            Position outside = elsewhere ? liveView() : outsideView(record, track, motion, time);

            if (outside != null)
            {
                setFree(outside);
            }
        }

        float yaw = this.sample.yaw;
        float pitch = this.sample.pitch;
        float fov = this.sample.fov;

        if (isFirstPerson() && motion != null && motion.sample(RecapClips.sourceTime(record.clips, time), this.auxFrame) && this.auxFrame.useLeft >= 0)
        {
            RecapGear.Frame g = gearNow();

            if (g != null)
            {
                net.minecraft.item.ItemStack activeStack = this.auxFrame.is(RecapMotion.USING_OFF_HAND) ? g.item(RecapGear.OFF_HAND) : g.mainHand();

                if (activeStack.getItem() instanceof net.minecraft.item.BowItem)
                {
                    int maxUse = mchorse.bbs_mod.utils.VersionCompat.getMaxUseTime(activeStack, null);
                    float used = Math.max(0F, maxUse - this.auxFrame.useLeft);
                    float pull = Math.min(1F, used / 20F);

                    fov *= 1F - pull * pull * 0.15F;
                }
                else if (activeStack.getItem() instanceof net.minecraft.item.SpyglassItem)
                {
                    fov *= 0.1F;
                }
            }
        }

        if (free && freeSet)
        {
            this.position.set(FREE);
        }
        else
        {
            this.position.point.set(this.sample.x, this.sample.y, this.sample.z);
            this.position.angle.set(yaw + 180F, pitch, 0F, fov);
        }

        int tick = cursor.getAsInt();
        float sub = playing ? transition : 0F;

        this.fillEntities();
        CONTEXT.clips = record.clips;
        CONTEXT.playing = playing;
        CONTEXT.clipData.clear();
        CONTEXT.setup(tick, sub);

        for (Clip clip : record.clips.getClips(tick))
        {
            CONTEXT.apply(clip, this.position);
        }

        AudioClientClip.manageSounds(CONTEXT);
        CONTEXT.currentLayer = 0;

        this.position.angle.fov = Math.max(1F, Math.min(170F, this.position.angle.fov));
        this.position.apply(camera);
        LAST.set(this.position);
    }

    private void fillEntities()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        CONTEXT.entities.clear();

        if (mc.world == null || mc.player == null)
        {
            return;
        }

        if (this.actor == null || this.actor.getMcEntity() != mc.player)
        {
            this.actor = new RecapActor(mc.player);
        }

        int tick = cursor.getAsInt();

        if (!isElsewhere())
        {
            float exactSource = RecapClips.sourceTime(record.clips, time());

            this.actor.place(track, motion, exactSource, exactSource);
            CONTEXT.entities.put(RecapClips.PLAYER, this.actor.isPlaced() ? this.actor : this.wrap(mc.player));
        }

        if (!data.hasEntities())
        {
            for (PlayerEntity player : mc.world.getPlayers())
            {
                if (player != mc.player)
                {
                    CONTEXT.entities.put(player.getName().getString(), this.wrap(player));
                }
            }

            return;
        }

        float source = RecapClips.sourceTime(record.clips, time());
        String here = effectiveDimension();

        for (RecapEntities.Track other : data.entities.getTracks())
        {
            if (other.player && (here == null || other.dimension == null || other.dimension.equals(here)) && other.sample(source, this.otherFrame))
            {
                RecapActor stand = this.others.computeIfAbsent(other.uuid, (id) -> new RecapActor(mc.player, true));

                if (stand.getMcEntity() != mc.player)
                {
                    stand = new RecapActor(mc.player, true);
                    this.others.put(other.uuid, stand);
                }

                stand.place(this.otherFrame);
                CONTEXT.entities.put(OTHER + other.uuid, stand);
            }
        }
    }

    public static java.util.Map<String, String> targets()
    {
        java.util.Map<String, String> targets = new java.util.LinkedHashMap<>();

        targets.put(RecapClips.PLAYER, "");

        if (isActive() && data.entities != null)
        {
            for (RecapEntities.Track other : data.entities.getTracks())
            {
                if (other.player)
                {
                    targets.put(OTHER + other.uuid, other.name);
                }
            }
        }

        return targets;
    }

    public static java.util.Map<String, IEntity> targetEntities()
    {
        return CONTEXT.entities;
    }

    public static IEntity target(String id)
    {
        return CONTEXT.entities.get(id);
    }

    public static boolean frameAt(RecapTrack camera, RecapMotion moves, float source, RecapMotion.Frame out, double eyeHeight)
    {
        if (moves != null && moves.sample(source, out))
        {
            return true;
        }

        RecapTrack.Sample sample = new RecapTrack.Sample();

        if (camera == null || !camera.sample(source, sample))
        {
            return false;
        }

        out.x = sample.x;
        out.y = sample.y - eyeHeight;
        out.z = sample.z;
        out.bodyYaw = out.headYaw = sample.yaw;
        out.pitch = sample.pitch;
        out.limbPos = out.limbSpeed = out.swing = out.lean = 0F;
        out.pose = net.minecraft.entity.EntityPose.STANDING;
        out.flags = RecapMotion.ON_GROUND;

        return true;
    }

    public static Position outsideView(RecapRecord shown, RecapTrack camera, RecapMotion moves, float time)
    {
        RecapMotion.Frame at = new RecapMotion.Frame();
        float source = shown == null ? time : RecapClips.sourceTime(shown.clips, time);

        if (!frameAt(camera, moves, source, at, 1.62D))
        {
            return null;
        }

        double headY = at.y + 1.62D;
        double yawRad = Math.toRadians(at.headYaw);
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        double cx = at.x - fx * 4.5D;
        double cy = headY + 1.2D;
        double cz = at.z - fz * 4.5D;
        double dx = at.x - cx;
        double dy = headY - cy;
        double dz = at.z - cz;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        Position position = new Position();

        position.point.set(cx, cy, cz);
        position.angle.set(yaw + 180F, pitch, 0F, 70F);

        return position;
    }

    private static Position liveView()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return null;
        }

        Vec3d eye = mc.player.getCameraPosVec(1F);
        Position position = new Position();

        position.point.set(eye.x, eye.y, eye.z);
        position.angle.set(mc.player.getYaw() + 180F, mc.player.getPitch(), 0F, 70F);

        return position;
    }

    private IEntity wrap(Entity entity)
    {
        return this.wrapped.computeIfAbsent(entity, MCEntity::new);
    }

    public static void renderStage(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context)
    {
        RecapDress.beginFrame();

        if (!showsIsolatedStage() || !record.isOn(RecapOption.BLOCKS) || data.baseline == null)
        {
            return;
        }

        int sourceTick = (int) Math.floor(RecapClips.sourceTime(record.clips, time()));

        data.baseline.renderIsolated(context, data.events, recordedDimension(), sourceTick);
    }

    public static void renderActor(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!isActive() || mc.player == null || isFirstPerson() || isElsewhere() || !record.isOn(RecapOption.PLAYERS)
            || context.matrixStack() == null || context.consumers() == null)
        {
            return;
        }

        if ((track == null || track.isEmpty()) && (motion == null || motion.isEmpty()))
        {
            return;
        }

        net.minecraft.client.network.ClientPlayerEntity player = mc.player;
        RecapMotion.Frame at = INSTANCE.frame;
        float source = RecapClips.sourceTime(record.clips, time());

        if (!frameAt(track, motion, source, at, player.getStandingEyeHeight()))
        {
            return;
        }

        int srcTick = (int) Math.floor(source);
        float sub = Math.max(0F, Math.min(1F, source - srcTick));
        net.minecraft.client.render.entity.EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        Vec3d camera = context.camera().getPos();
        mchorse.bbs_mod.mixin.client.RecapLimbAccessor limbs = (mchorse.bbs_mod.mixin.client.RecapLimbAccessor) player.limbAnimator;
        mchorse.bbs_mod.mixin.client.RecapLivingAccessor living = (mchorse.bbs_mod.mixin.client.RecapLivingAccessor) player;
        mchorse.bbs_mod.mixin.client.RecapEntityFlagInvoker flags = (mchorse.bbs_mod.mixin.client.RecapEntityFlagInvoker) player;

        int prevAge = player.age;
        int prevRoll = living.bbs$getRoll();
        int prevHurtTime = player.hurtTime;
        int prevDeathTime = player.deathTime;
        Vec3d prevVel = player.getVelocity();
        net.minecraft.entity.projectile.FishingBobberEntity prevFishHook = player.fishHook;
        float yaw = player.getYaw(), prevYaw = player.prevYaw, pitch = player.getPitch(), prevPitch = player.prevPitch;
        float bodyYaw = player.bodyYaw, prevBodyYaw = player.prevBodyYaw, headYaw = player.headYaw, prevHeadYaw = player.prevHeadYaw;
        float limbPos = player.limbAnimator.getPos(), limbSpeed = player.limbAnimator.getSpeed(), limbPrev = limbs.bbs$getPrevSpeed();
        float swing = player.handSwingProgress, lastSwing = player.lastHandSwingProgress;
        boolean handSwinging = player.handSwinging;
        net.minecraft.util.Hand preferredHand = player.preferredHand;
        float lean = living.bbs$getLeaningPitch(), lastLean = living.bbs$getLastLeaningPitch();
        net.minecraft.entity.EntityPose pose = player.getPose();
        boolean sneaking = player.isSneaking(), sprinting = player.isSprinting(), swimming = player.isSwimming();
        boolean gliding = flags.bbs$getFlag(RecapMotion.GLIDE_FLAG);
        RecapGear.Frame gear = gearNow();
        RecapLend lent = gear == null ? null : RecapLend.lend(player, gear, false);
        boolean shadows = mc.options.getEntityShadows().getValue();

        try
        {
            lendingActor = true;
            recordedSpectator = gear != null && gear.mode == 3;
            player.age = Math.max(0, srcTick);
            living.bbs$setRoll(at.is(RecapMotion.GLIDING) ? Math.max(1, at.glideTicks) : 0);
            player.hurtTime = at.hurtTime;
            player.deathTime = at.deathTime;
            renderingSeatedActor = at.is(RecapMotion.RIDING);

            if (at.is(RecapMotion.GLIDING) && motion != null
                && motion.sample(Math.max(0F, source - 0.5F), INSTANCE.auxFrame)
                && motion.sample(source + 0.5F, INSTANCE.auxFrameNext))
            {
                player.setVelocity(INSTANCE.auxFrameNext.x - INSTANCE.auxFrame.x, INSTANCE.auxFrameNext.y - INSTANCE.auxFrame.y, INSTANCE.auxFrameNext.z - INSTANCE.auxFrame.z);
            }

            if (at.is(RecapMotion.FISHING) && player.fishHook == null)
            {
                player.fishHook = new net.minecraft.entity.projectile.FishingBobberEntity(player, mc.world, 0, 0);
            }

            if (at.useLeft >= 0)
            {
                net.minecraft.util.Hand useHand = at.is(RecapMotion.USING_OFF_HAND) ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND;
                net.minecraft.item.ItemStack useStack = player.getStackInHand(useHand);

                if (!useStack.isEmpty())
                {
                    lentUseHand = useHand;
                    lentUseStack = useStack;
                    lentUseTimeLeft = at.useLeft;
                    lendingItemUse = true;
                }
            }

            player.setYaw(at.headYaw);
            player.prevYaw = at.headYaw;
            player.setPitch(at.pitch);
            player.prevPitch = at.pitch;
            player.bodyYaw = player.prevBodyYaw = at.bodyYaw;
            player.headYaw = player.prevHeadYaw = at.headYaw;
            limbs.bbs$setPos(at.limbPos + at.limbSpeed * (1F - sub));
            limbs.bbs$setSpeed(at.limbSpeed);
            limbs.bbs$setPrevSpeed(at.limbSpeed);
            player.handSwingProgress = player.lastHandSwingProgress = at.swing;
            player.handSwinging = at.swing > 0F || at.is(RecapMotion.SWINGING);
            player.preferredHand = at.is(RecapMotion.OFF_HAND_SWING) ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND;
            living.bbs$setLeaningPitch(at.lean);
            living.bbs$setLastLeaningPitch(at.lean);
            player.setPose(at.pose);
            player.setSneaking(at.is(RecapMotion.SNEAKING));
            player.setSprinting(at.is(RecapMotion.SPRINTING));
            player.setSwimming(at.is(RecapMotion.SWIMMING));
            flags.bbs$setFlag(RecapMotion.GLIDE_FLAG, at.is(RecapMotion.GLIDING));

            dispatcher.setRenderShadows(false);

            String dim = effectiveDimension();
            int light = showsIsolatedStage()
                ? ("minecraft:the_nether".equals(dim) || "minecraft:the_end".equals(dim)
                    ? net.minecraft.client.render.LightmapTextureManager.pack(8, 7)
                    : net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE)
                : net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(mc.world, net.minecraft.util.math.BlockPos.ofFloored(at.x, at.y + 1D, at.z));

            RecapLook dressed = look(RECORDER);

            boolean spectating = gear != null && gear.mode == 3 && record.hideSpectators;

            if (showsEntity(RECORDER, "minecraft:player") && !spectating && !RecapDress.leavesOut(dressed))
            {
                double dx = at.x - camera.x, dy = at.y - camera.y, dz = at.z - camera.z;

                RecapDress.drawn(RECORDER, new net.minecraft.util.math.Box(at.x - 0.3D, at.y, at.z - 0.3D, at.x + 0.3D, at.y + player.getHeight(), at.z + 0.3D));
                RecapDress.draw(RECORDER, player, dressed, context.consumers(), (into) -> dispatcher.render(player, dx, dy, dz, at.headYaw, sub, context.matrixStack(), into, light));

                if (dressed != null && dressed.nameShown && showsNames())
                {
                    String name = dressed.name.isEmpty() ? player.getName().getString() : dressed.name;

                    RecapDress.drawName(player, name, dx, dy, dz, context.matrixStack(), context.consumers());
                }
            }
        }
        finally
        {
            lendingActor = false;
            recordedSpectator = false;
            renderingSeatedActor = false;
            lendingItemUse = false;
            lentUseStack = net.minecraft.item.ItemStack.EMPTY;
            dispatcher.setRenderShadows(shadows);
            player.age = prevAge;
            living.bbs$setRoll(prevRoll);
            player.hurtTime = prevHurtTime;
            player.deathTime = prevDeathTime;
            player.setVelocity(prevVel);
            player.fishHook = prevFishHook;
            player.setYaw(yaw);
            player.prevYaw = prevYaw;
            player.setPitch(pitch);
            player.prevPitch = prevPitch;
            player.bodyYaw = bodyYaw;
            player.prevBodyYaw = prevBodyYaw;
            player.headYaw = headYaw;
            player.prevHeadYaw = prevHeadYaw;
            limbs.bbs$setPos(limbPos);
            limbs.bbs$setSpeed(limbSpeed);
            limbs.bbs$setPrevSpeed(limbPrev);
            player.handSwingProgress = swing;
            player.lastHandSwingProgress = lastSwing;
            player.handSwinging = handSwinging;
            player.preferredHand = preferredHand;
            living.bbs$setLeaningPitch(lean);
            living.bbs$setLastLeaningPitch(lastLean);
            player.setPose(pose);
            player.setSneaking(sneaking);
            player.setSprinting(sprinting);
            player.setSwimming(swimming);
            flags.bbs$setFlag(RecapMotion.GLIDE_FLAG, gliding);

            if (lent != null)
            {
                lent.giveBack(player);
            }
        }
    }

    public static void renderEntities(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context)
    {
        if (!isActive() || !data.hasEntities() || context.matrixStack() == null || context.consumers() == null)
        {
            return;
        }

        float source = RecapClips.sourceTime(record.clips, time());

        GHOSTS.render(data.entities, source, record.isOn(RecapOption.PLAYERS), record.isOn(RecapOption.ENTITIES), context.camera().getPos(),
            context.matrixStack(), context.consumers());
    }

    public static boolean renderPovHands(net.minecraft.client.render.Camera camera, float tickDelta)
    {
        if (!isActive())
        {
            return false;
        }

        if (mchorse.bbs_mod.client.IrisHandPass.isShaderPackInUse() && mchorse.bbs_mod.client.IrisHandPass.consumeDrawn())
        {
            return true;
        }

        return drawPovHands(tickDelta, true);
    }

    public static boolean renderPovHandsIris(float tickDelta)
    {
        if (!isActive())
        {
            return false;
        }

        if (mchorse.bbs_mod.client.IrisHandPass.isTranslucent())
        {
            return true;
        }

        mchorse.bbs_mod.client.IrisHandPass.markDrawn();

        return drawPovHands(tickDelta, false);
    }

    public static boolean wantsPovHands()
    {
        mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip clip = isActive() && isFirstPerson() ? povClip() : null;

        return clip != null && clip.hands.get();
    }

    private static boolean drawPovHands(float tickDelta, boolean projected)
    {
        mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip clip = isFirstPerson() ? povClip() : null;
        MinecraftClient mc = MinecraftClient.getInstance();

        if (clip == null || !clip.hands.get() || mc.player == null || mc.world == null)
        {
            return true;
        }

        RecapGear.Frame gear = gearNow();

        if (gear != null && gear.mode == 3)
        {
            return true;
        }

        net.minecraft.client.network.ClientPlayerEntity player = mc.player;
        RecapMotion.Frame at = INSTANCE.frame;
        float source = RecapClips.sourceTime(record.clips, time());

        if (!frameAt(track, motion, source, at, player.getStandingEyeHeight()))
        {
            return true;
        }

        float sub = Math.max(0F, Math.min(1F, source - (float) Math.floor(source)));
        mchorse.bbs_mod.mixin.client.RecapHeldItemAccessor held = (mchorse.bbs_mod.mixin.client.RecapHeldItemAccessor) mc.gameRenderer.firstPersonRenderer;
        org.joml.Matrix4f projection = new org.joml.Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix());
        com.mojang.blaze3d.systems.VertexSorter sorting = com.mojang.blaze3d.systems.RenderSystem.getVertexSorting();

        net.minecraft.item.ItemStack mainHand = held.bbs$getMainHand(), offHand = held.bbs$getOffHand();
        float equipMain = held.bbs$getEquipMain(), prevEquipMain = held.bbs$getPrevEquipMain();
        float equipOff = held.bbs$getEquipOff(), prevEquipOff = held.bbs$getPrevEquipOff();
        float pitch = player.getPitch(), prevPitch = player.prevPitch, yaw = player.getYaw(), prevYaw = player.prevYaw;
        float renderPitch = player.renderPitch, lastRenderPitch = player.lastRenderPitch, renderYaw = player.renderYaw, lastRenderYaw = player.lastRenderYaw;
        float swing = player.handSwingProgress, lastSwing = player.lastHandSwingProgress;
        boolean handSwinging = player.handSwinging;
        net.minecraft.util.Hand preferredHand = player.preferredHand;
        net.minecraft.entity.projectile.FishingBobberEntity prevFishHook = player.fishHook;
        RecapLend lent = gear == null ? null : RecapLend.lend(player, gear, false);

        try
        {
            net.minecraft.item.ItemStack main = gear == null ? player.getMainHandStack() : gear.mainHand();
            net.minecraft.item.ItemStack off = gear == null ? player.getOffHandStack() : gear.item(RecapGear.OFF_HAND);

            RecapLook dressed = look(RECORDER);
            RecapLook arms = null;

            if (dressed != null)
            {
                main = dressed.hidesGear(RecapLook.MAIN_HAND) ? net.minecraft.item.ItemStack.EMPTY : main;
                off = dressed.hidesGear(RecapLook.OFF_HAND) ? net.minecraft.item.ItemStack.EMPTY : off;

                arms = new RecapLook();
                arms.skinOwner = dressed.skinOwner;
                arms.skinFile = dressed.skinFile;
                arms.hiddenLayers = dressed.hiddenLayers;
                arms.mainArm = dressed.mainArm;
            }

            held.bbs$setMainHand(main);
            held.bbs$setOffHand(off);
            mchorse.bbs_mod.film.replays.Replay pov = povReplay();
            float povTick = povTick();
            float raisedMain = pov == null || pov.pov.mainEquip.isEmpty() ? 1F : 1F - pov.pov.mainEquip.interpolate(povTick, 0D).floatValue();
            float raisedOff = pov == null || pov.pov.offhandEquip.isEmpty() ? 1F : 1F - pov.pov.offhandEquip.interpolate(povTick, 0D).floatValue();

            held.bbs$setEquipMain(raisedMain);
            held.bbs$setPrevEquipMain(raisedMain);
            held.bbs$setEquipOff(raisedOff);
            held.bbs$setPrevEquipOff(raisedOff);
            player.setPitch(at.pitch);
            player.prevPitch = at.pitch;
            player.setYaw(at.headYaw);
            player.prevYaw = at.headYaw;
            RecapMotion.Frame look = new RecapMotion.Frame();

            player.renderPitch = player.lastRenderPitch = at.pitch - mchorse.bbs_mod.film.eye.PovHands.sway(
                (t) -> frameAt(track, motion, (float) Math.max(0D, t), look, player.getStandingEyeHeight()) ? look.pitch : at.pitch, source);
            player.renderYaw = player.lastRenderYaw = at.headYaw - mchorse.bbs_mod.film.eye.PovHands.sway(
                (t) -> frameAt(track, motion, (float) Math.max(0D, t), look, player.getStandingEyeHeight()) ? look.headYaw : at.headYaw, source);
            player.handSwingProgress = player.lastHandSwingProgress = at.swing;
            player.handSwinging = at.swing > 0F || at.is(RecapMotion.SWINGING);
            player.preferredHand = at.is(RecapMotion.OFF_HAND_SWING) ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND;

            if (at.is(RecapMotion.FISHING) && player.fishHook == null)
            {
                player.fishHook = new net.minecraft.entity.projectile.FishingBobberEntity(player, mc.world, 0, 0);
            }

            if (at.useLeft >= 0)
            {
                net.minecraft.util.Hand useHand = at.is(RecapMotion.USING_OFF_HAND) ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND;
                net.minecraft.item.ItemStack useStack = useHand == net.minecraft.util.Hand.OFF_HAND ? off : main;

                if (!useStack.isEmpty())
                {
                    lentUseHand = useHand;
                    lentUseStack = useStack;
                    lentUseTimeLeft = at.useLeft;
                    lendingItemUse = true;
                }
            }

            if (projected)
            {
                com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(mchorse.bbs_mod.film.eye.ActorEyeHands.handProjection(), com.mojang.blaze3d.systems.VertexSorter.BY_DISTANCE);
            }

            mchorse.bbs_mod.client.IrisHandPass.setDrawing(true);

            net.minecraft.client.util.math.MatrixStack matrices = new net.minecraft.client.util.math.MatrixStack();
            mchorse.bbs_mod.camera.data.Point offset = clip.handOffset.get();

            if (clip.outCameraShake.get() && pov != null)
            {
                float[] bob = mchorse.bbs_mod.film.eye.PovHands.bob(pov, null, povTick, tickDelta);
                float phase = bob[0] * (float) Math.PI;
                float strength = bob[1];

                matrices.translate(Math.sin(phase) * strength * 0.5F, -Math.abs(Math.cos(phase) * strength), 0F);
                matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(phase) * strength * 3F));
                matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees((float) Math.abs(Math.cos(phase - 0.2F) * strength) * 5F));
            }

            matrices.translate(offset.x, offset.y, offset.z);
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(clip.handPitch.get()));
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(clip.handYaw.get()));

            int light = net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(mc.world, net.minecraft.util.math.BlockPos.ofFloored(at.x, at.y + player.getStandingEyeHeight(), at.z));

            mc.gameRenderer.getLightmapTextureManager().enable();
            RecapDress.draw(null, player, arms, mc.getBufferBuilders().getEntityVertexConsumers(),
                (into) -> mc.gameRenderer.firstPersonRenderer.renderItem(sub, matrices, mc.getBufferBuilders().getEntityVertexConsumers(), player, light));
            mc.gameRenderer.getLightmapTextureManager().disable();
        }
        catch (RuntimeException e)
        {
        }
        finally
        {
            mchorse.bbs_mod.client.IrisHandPass.setDrawing(false);
            lendingItemUse = false;
            lentUseStack = net.minecraft.item.ItemStack.EMPTY;
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(projection, sorting);
            held.bbs$setMainHand(mainHand);
            held.bbs$setOffHand(offHand);
            held.bbs$setEquipMain(equipMain);
            held.bbs$setPrevEquipMain(prevEquipMain);
            held.bbs$setEquipOff(equipOff);
            held.bbs$setPrevEquipOff(prevEquipOff);
            player.setPitch(pitch);
            player.prevPitch = prevPitch;
            player.setYaw(yaw);
            player.prevYaw = prevYaw;
            player.renderPitch = renderPitch;
            player.lastRenderPitch = lastRenderPitch;
            player.renderYaw = renderYaw;
            player.lastRenderYaw = lastRenderYaw;
            player.handSwingProgress = swing;
            player.lastHandSwingProgress = lastSwing;
            player.handSwinging = handSwinging;
            player.preferredHand = preferredHand;
            player.fishHook = prevFishHook;

            if (lent != null)
            {
                lent.giveBack(player);
            }
        }

        return true;
    }

    public static void stopSounds()
    {
        CONTEXT.playing = false;

        if (CONTEXT.clips != null)
        {
            AudioClientClip.manageSounds(CONTEXT);
        }

        CONTEXT.shutdown();
        CONTEXT.clips = null;
        INSTANCE.wrapped.clear();
        INSTANCE.actor = null;
        INSTANCE.others.clear();
    }
}
