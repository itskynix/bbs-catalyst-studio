package mchorse.bbs.compat.mtr;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.film.world.MtrDispatchTrack;
import mchorse.bbs_mod.film.world.MtrVehicleTrack;
import mchorse.bbs_mod.film.world.WorldEventBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class MtrStageTrains
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long RETRY_MILLIS = 1000L;
    private static final long HIDE_CACHE_MILLIS = 150L;
    private static final double SEARCH_DISTANCE = 192D;

    private static final Map<String, Stage> STAGES = new HashMap<>();
    private static final Map<Long, Hidden> HIDDEN = new HashMap<>();

    private static boolean failureLogged = false;

    private MtrStageTrains()
    {}

    public static long direct(WorldEventBlock block, MtrDispatchTrack track, float localTick)
    {
        Stage stage = stage(block.id, track.vehicle.snapshot);

        if (stage.data == null && !prepareArrival(stage, block, track))
        {
            return 0L;
        }

        double arrival = track.stationArriveTick >= 0 ? Math.min(track.stationArriveTick, track.openDoorsTick) : track.openDoorsTick;
        double before = arrival - localTick;
        double after = localTick - track.closeDoorsTick - MtrStagePath.DEPART_DELAY;
        double progress = stage.stop - MtrStagePath.travelled(before) + MtrStagePath.travelled(after);
        double speed = before > 0D ? MtrStagePath.speed(before) : MtrStagePath.speed(after);
        boolean early = track.dispatchTick > 0 && localTick < track.dispatchTick;

        if (early || progress < stage.stop - stage.platform - MtrStagePath.HIDDEN_DISTANCE || progress > stage.stop + stage.length + MtrStagePath.HIDDEN_DISTANCE)
        {
            hide(stage);

            return 0L;
        }

        boolean doors = track.isChannelVisible(MtrDispatchTrack.CHANNEL_OPEN_DOORS) && track.isChannelVisible(MtrDispatchTrack.CHANNEL_CLOSE_DOORS);
        double door = doors ? MtrStagePath.doors(localTick, track.openDoorsTick, track.closeDoorsTick) : 0D;
        int multiplier = doors && localTick >= track.openDoorsTick && localTick < track.closeDoorsTick ? 1 : -1;

        return show(stage, block.id, 0L, progress, speed / 50D, door, multiplier, stage.reversed);
    }

    public static long directRecorded(WorldEventBlock block, MtrVehicleTrack vehicle, MtrVehicleTrack.Sample sample)
    {
        if (vehicle.snapshot == null || vehicle.snapshot.isEmpty())
        {
            return 0L;
        }

        Stage stage = stage(block.id, vehicle.snapshot);

        if (stage.data == null)
        {
            if (System.currentTimeMillis() < stage.retry)
            {
                return 0L;
            }

            try
            {
                JsonObject json = decode(vehicle.snapshot);

                if (MtrStagePath.cover(clientData(), json, vehicle.getMinProgress(), vehicle.getMaxProgress()))
                {
                    stage.use(json);
                }
            }
            catch (Throwable t)
            {
                logFailure(t);
            }

            stage.retry = stage.data == null ? Long.MAX_VALUE : 0L;

            if (stage.data == null)
            {
                return 0L;
            }
        }

        return show(stage, block.id, vehicle.vehicleId, sample.railProgress, sample.speed, sample.doorValue, sample.doorMultiplier, sample.reversed);
    }

    private static long show(Stage stage, String owner, long recordedId, double progress, double speed, double door, int multiplier, boolean reversed)
    {
        try
        {
            Object data = clientData();
            Collection<Object> vehicles = vehicles(data);

            if (stage.vehicle == null || stage.client != data)
            {
                stage.vehicle = MtrStagePath.createVehicle(data, stage.data, stage.id);
                stage.client = data;
            }

            if (stage.edges == null || Math.abs(progress - stage.edgeProgress) > 4D)
            {
                stage.edgeProgress = progress;
                stage.edges = MtrStagePath.edges(stage.data, Math.min(progress - stage.length, stage.stop - stage.platform), Math.max(progress, stage.stop));
            }

            MtrGovernor.govern(owner, recordedId, stage.id, stage.vehicle, progress, speed, door, multiplier, reversed ? 1 : 0);

            if (!stage.shown || !vehicles.contains(stage.vehicle))
            {
                vehicles.add(stage.vehicle);
                stage.shown = true;
                HIDDEN.clear();
            }

            return stage.id;
        }
        catch (Throwable t)
        {
            logFailure(t);

            return 0L;
        }
    }

    private static boolean prepareArrival(Stage stage, WorldEventBlock block, MtrDispatchTrack track)
    {
        if (System.currentTimeMillis() < stage.retry)
        {
            return false;
        }

        stage.retry = System.currentTimeMillis() + RETRY_MILLIS;

        try
        {
            JsonObject json = !stage.snapshot.isEmpty() ? decode(stage.snapshot) : plan(block, track, track.targetStationId, false);

            if (json != null)
            {
                stage.use(json);
            }
        }
        catch (Throwable t)
        {
            logFailure(t);
        }

        return stage.data != null;
    }

    public static boolean capture(WorldEventBlock block, boolean flip)
    {
        MtrDispatchTrack track = block.subDopeSheet.getPrimaryTrack();

        try
        {
            JsonObject json = plan(block, track, 0L, flip);

            if (json == null)
            {
                return false;
            }

            release(block.id);
            track.vehicle.snapshot = encode(json);
            track.sidingId = json.getAsJsonObject("data").get("sidingId").getAsString();

            return true;
        }
        catch (Throwable t)
        {
            logFailure(t);

            return false;
        }
    }

    private static JsonObject plan(WorldEventBlock block, MtrDispatchTrack track, long target, boolean flip) throws Exception
    {
        Object data = clientData();
        Vec3d camera = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        boolean airplane = WorldEventBlock.TYPE_FLIGHT_OPERATION.equals(block.operationType);
        MtrStagePath.Platform platform = MtrStagePath.findPlatform(data, camera.x, camera.y, camera.z, airplane, target);

        if (platform == null || platform.distance > SEARCH_DISTANCE)
        {
            return null;
        }

        JsonObject saved = track.vehicle.snapshot == null || track.vehicle.snapshot.isEmpty() ? null : decode(track.vehicle.snapshot);
        Object template = null;
        double best = Double.MAX_VALUE;
        int forward = 0;
        int backward = 0;

        for (Object vehicle : vehicles(data))
        {
            long id = MtrCompatHelper.readVehicleId(vehicle);

            if (MtrGovernor.isGoverned(id) || airplane != "AIRPLANE".equals(MtrReflect.call(vehicle, "getTransportMode").toString()))
            {
                continue;
            }

            Object extra = MtrReflect.get(vehicle, "vehicleExtraData");
            boolean ahead = MtrStagePath.passes(extra, platform);
            boolean opposite = MtrStagePath.passes(extra, platform.reverse());
            double score = ahead || opposite ? 0D : 1000000D;

            if (!String.valueOf(MtrReflect.call(extra, "getSidingId")).equals(track.sidingId))
            {
                score += 500000D;
            }

            Object head = MtrReflect.call(vehicle, "getHeadPosition");

            if (head != null)
            {
                score += camera.distanceTo(new Vec3d(MtrReflect.number(MtrReflect.get(head, "x")), MtrReflect.number(MtrReflect.get(head, "y")), MtrReflect.number(MtrReflect.get(head, "z"))));
            }

            forward += ahead ? 1 : 0;
            backward += opposite ? 1 : 0;

            if (score < best)
            {
                best = score;
                template = vehicle;
            }
        }

        boolean canForward = MtrStagePath.canTravel(platform.rail, platform.from);
        boolean canBackward = MtrStagePath.canTravel(platform.rail, platform.to);
        JsonObject previous = saved == null ? null : MtrStagePath.platformSegment(saved);

        boolean reverse = !canForward && canBackward || canForward == canBackward && backward > forward;

        if (flip)
        {
            reverse = previous == null ? !reverse : platform.to.equals(MtrStagePath.parsePosition(previous.getAsJsonObject("endPosition")));
        }

        if (reverse)
        {
            platform = platform.reverse();
        }

        JsonObject source = template == null ? saved : snapshot(template);

        return source == null ? null : MtrStagePath.build(data, source, platform);
    }

    private static JsonObject snapshot(Object vehicle) throws Exception
    {
        Class<?> utilities = MtrReflect.type("core.tool.Utilities");
        JsonObject json = new JsonObject();

        json.add("vehicle", JsonParser.parseString(MtrReflect.callStatic(utilities, "getJsonObjectFromData", vehicle).toString()));
        json.add("data", JsonParser.parseString(MtrReflect.callStatic(utilities, "getJsonObjectFromData", MtrReflect.get(vehicle, "vehicleExtraData")).toString()));

        return json;
    }

    public static boolean isHidden(Object vehicle)
    {
        if (STAGES.isEmpty())
        {
            return false;
        }

        long id = MtrCompatHelper.readVehicleId(vehicle);
        long now = System.currentTimeMillis();
        Hidden hidden = HIDDEN.get(id);

        if (hidden == null || now > hidden.expires)
        {
            hidden = new Hidden(isBlocked(vehicle, id), now + HIDE_CACHE_MILLIS);
            HIDDEN.put(id, hidden);
        }

        return hidden.value;
    }

    public static Object emptyCars()
    {
        try
        {
            return MtrReflect.create(MtrReflect.type("libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList"));
        }
        catch (Throwable t)
        {
            logFailure(t);

            return null;
        }
    }

    private static boolean isBlocked(Object vehicle, long id)
    {
        if (MtrGovernor.isGoverned(id) || id == MtrCompatHelper.readRidingVehicleId())
        {
            return false;
        }

        try
        {
            Object extra = null;
            double progress = 0D;

            for (Stage stage : STAGES.values())
            {
                if (!stage.shown || stage.edges == null)
                {
                    continue;
                }

                if (extra == null)
                {
                    extra = MtrReflect.get(vehicle, "vehicleExtraData");
                    progress = MtrCompatHelper.readRailProgress(vehicle);
                }

                if (MtrStagePath.occupies(extra, progress, stage.edges))
                {
                    return true;
                }
            }
        }
        catch (Throwable t)
        {
            logFailure(t);
        }

        return false;
    }

    public static void release(String owner)
    {
        Stage stage = STAGES.remove(owner);

        if (stage != null)
        {
            hide(stage);
        }
    }

    public static void releaseStale(long id)
    {
        for (Map.Entry<String, Stage> entry : STAGES.entrySet())
        {
            if (entry.getValue().id == id)
            {
                String owner = entry.getKey();

                MinecraftClient.getInstance().send(() -> release(owner));

                return;
            }
        }
    }

    private static void hide(Stage stage)
    {
        MtrGovernor.release(stage.id);

        if (!stage.shown)
        {
            return;
        }

        stage.shown = false;
        HIDDEN.clear();

        try
        {
            Iterator<Object> it = vehicles(stage.client).iterator();

            while (it.hasNext())
            {
                if (it.next() == stage.vehicle)
                {
                    it.remove();
                }
            }
        }
        catch (Throwable t)
        {
            logFailure(t);
        }
    }

    private static Stage stage(String owner, String snapshot)
    {
        String key = snapshot == null ? "" : snapshot;
        Stage stage = STAGES.get(owner);

        if (stage != null && !stage.snapshot.equals(key))
        {
            release(owner);
            stage = null;
        }

        if (stage == null)
        {
            stage = new Stage(key, UUID.nameUUIDFromBytes(("bbs:" + owner).getBytes(StandardCharsets.UTF_8)).getMostSignificantBits());
            STAGES.put(owner, stage);
        }

        return stage;
    }

    private static Object clientData() throws Exception
    {
        return MtrReflect.callStatic(MtrReflect.type("mod.client.MinecraftClientData"), "getInstance");
    }

    @SuppressWarnings("unchecked")
    private static Collection<Object> vehicles(Object data) throws Exception
    {
        return (Collection<Object>) MtrReflect.get(data, "vehicles");
    }

    private static JsonObject decode(String snapshot) throws Exception
    {
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(snapshot))))
        {
            return JsonParser.parseString(new String(gzip.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static String encode(JsonObject json) throws Exception
    {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes))
        {
            gzip.write(json.toString().getBytes(StandardCharsets.UTF_8));
        }

        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    private static void logFailure(Throwable t)
    {
        if (!failureLogged)
        {
            failureLogged = true;
            LOGGER.error("[BBS/MTR] The train of a world clip could not be staged", t);
        }
    }

    private static final class Stage
    {
        private final String snapshot;
        private final long id;

        private JsonObject data;
        private Object vehicle;
        private Object client;
        private Set<String> edges;
        private double edgeProgress;
        private double stop;
        private double platform;
        private double length;
        private boolean reversed;
        private boolean shown;
        private long retry;

        private Stage(String snapshot, long id)
        {
            this.snapshot = snapshot;
            this.id = id;
        }

        private void use(JsonObject json)
        {
            JsonObject extra = json.getAsJsonObject("data");
            JsonObject vehicle = json.getAsJsonObject("vehicle");
            JsonObject segment = MtrStagePath.platformSegment(json);

            this.data = json;
            this.stop = extra.get("stoppingPoint").getAsDouble();
            this.length = extra.get("totalVehicleLength").getAsDouble();
            this.platform = segment == null ? this.length : segment.get("endDistance").getAsDouble() - segment.get("startDistance").getAsDouble();
            this.reversed = vehicle.has("reversed") && vehicle.get("reversed").getAsBoolean();
        }
    }

    private static final class Hidden
    {
        private final boolean value;
        private final long expires;

        private Hidden(boolean value, long expires)
        {
            this.value = value;
            this.expires = expires;
        }
    }
}
