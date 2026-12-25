package mchorse.bbs.compat.mtr;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Set;

public final class MtrStagePath
{
    public static final double CRUISE = 1D;
    public static final double ACCELERATION = 0.006D;
    public static final double DOOR_TICKS = 64D;
    public static final double DEPART_DELAY = 74D;
    public static final double HIDDEN_DISTANCE = 120D;

    private static final int MAX_SEGMENTS = 128;
    private static final double MAX_TURN = 40D;

    private MtrStagePath()
    {}

    public static double travelled(double ticks)
    {
        if (ticks <= 0D)
        {
            return 0D;
        }

        double ramp = CRUISE / ACCELERATION;

        return ticks <= ramp ? 0.5D * ACCELERATION * ticks * ticks : CRUISE * (ticks - ramp * 0.5D);
    }

    public static double speed(double ticks)
    {
        return Math.max(0D, Math.min(CRUISE, ACCELERATION * ticks));
    }

    public static double doors(double tick, double open, double close)
    {
        double opened = (tick - open) / DOOR_TICKS;
        double closed = 1D - (tick - close) / DOOR_TICKS;

        return Math.max(0D, Math.min(1D, Math.min(opened, closed)));
    }

    public static Platform findPlatform(Object data, double x, double y, double z, boolean airplane, long target) throws Exception
    {
        Platform nearest = null;
        Platform wanted = null;

        for (Map.Entry<?, ?> start : ((Map<?, ?>) MtrReflect.get(data, "positionsToRail")).entrySet())
        {
            for (Map.Entry<?, ?> end : ((Map<?, ?>) start.getValue()).entrySet())
            {
                Object rail = end.getValue();

                if (!((Boolean) MtrReflect.call(rail, "isPlatform")) || airplane != "AIRPLANE".equals(MtrReflect.call(rail, "getTransportMode").toString()))
                {
                    continue;
                }

                Platform platform = new Platform(start.getKey(), end.getKey(), rail);

                platform.distance = distance(platform.from, platform.to, x, y, z);

                if (nearest == null || platform.distance < nearest.distance)
                {
                    nearest = platform;
                }

                if (target != 0L && (wanted == null || platform.distance < wanted.distance) && matches(data, platform, target))
                {
                    wanted = platform;
                }
            }
        }

        Platform result = wanted == null ? nearest : wanted;

        if (result != null)
        {
            matches(data, result, 0L);
        }

        return result;
    }

    private static boolean matches(Object data, Platform platform, long target) throws Exception
    {
        for (Object object : (Iterable<?>) MtrReflect.get(data, "platforms"))
        {
            if (!((Boolean) MtrReflect.call(object, "containsPos", platform.from)) || !((Boolean) MtrReflect.call(object, "containsPos", platform.to)))
            {
                continue;
            }

            Object area = MtrReflect.get(object, "area");

            platform.id = (Long) MtrReflect.call(object, "getId");

            return platform.id == target || area != null && (Long) MtrReflect.call(area, "getId") == target;
        }

        return false;
    }

    private static double distance(Object from, Object to, double x, double y, double z) throws Exception
    {
        double[] a = position(from);
        double[] b = position(to);
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double dz = b[2] - a[2];
        double length = dx * dx + dy * dy + dz * dz;
        double t = length <= 0D ? 0D : Math.max(0D, Math.min(1D, ((x - a[0]) * dx + (y - a[1]) * dy + (z - a[2]) * dz) / length));

        return Math.sqrt(Math.pow(a[0] + dx * t - x, 2D) + Math.pow(a[1] + dy * t - y, 2D) + Math.pow(a[2] + dz * t - z, 2D));
    }

    private static double[] position(Object position) throws Exception
    {
        return new double[] {
            MtrReflect.number(MtrReflect.call(position, "getX")),
            MtrReflect.number(MtrReflect.call(position, "getY")),
            MtrReflect.number(MtrReflect.call(position, "getZ"))
        };
    }

    public static boolean canTravel(Object rail, Object from) throws Exception
    {
        return MtrReflect.number(MtrReflect.call(rail, "getSpeedLimitMetersPerMillisecond", from)) > 0D;
    }

    public static JsonObject build(Object data, JsonObject template, Platform platform) throws Exception
    {
        JsonObject result = template.deepCopy();
        JsonObject vehicle = result.getAsJsonObject("vehicle");
        JsonObject extra = result.getAsJsonObject("data");
        double length = extra.get("totalVehicleLength").getAsDouble();
        LinkedList<JsonObject> path = new LinkedList<>();
        JsonObject stop = segment(platform.from, platform.to, platform.rail);

        stop.addProperty("savedRailBaseId", platform.id);
        stop.addProperty("dwellTime", 10000L);
        path.add(stop);

        extend(data, path, false, HIDDEN_DISTANCE + length + 20D);
        extend(data, path, true, HIDDEN_DISTANCE + length + 20D);

        double distance = 0D;
        double stopDistance = 0D;
        JsonArray array = new JsonArray();

        for (JsonObject segment : path)
        {
            double size = length(segment);

            segment.addProperty("startDistance", distance);
            distance += size;
            segment.addProperty("endDistance", distance);
            array.add(segment);

            if (segment == stop)
            {
                stopDistance = distance;
            }
        }

        extra.add("path", array);
        extra.addProperty("stoppingPoint", stopDistance);
        vehicle.addProperty("railProgress", stopDistance);

        return result;
    }

    public static boolean cover(Object data, JsonObject snapshot, double min, double max) throws Exception
    {
        JsonObject extra = snapshot.getAsJsonObject("data");
        LinkedList<JsonObject> path = new LinkedList<>();
        JsonArray source = extra.getAsJsonArray("path");

        for (int i = source.size() - 1; i >= 0; i--)
        {
            JsonObject segment = source.get(i).getAsJsonObject();

            if (!path.isEmpty() && Math.abs(segment.get("endDistance").getAsDouble() - path.getFirst().get("startDistance").getAsDouble()) > 0.01D)
            {
                break;
            }

            path.addFirst(segment);
        }

        if (path.isEmpty())
        {
            return false;
        }

        double first = path.getFirst().get("startDistance").getAsDouble();
        double last = path.getLast().get("endDistance").getAsDouble();
        double before = first - (min - extra.get("totalVehicleLength").getAsDouble() - 2D);
        double after = max + 2D - last;

        if (before > 500D || after > 500D)
        {
            return false;
        }

        double extended = extend(data, path, false, Math.max(0D, before));

        extend(data, path, true, Math.max(0D, after));

        double distance = first - extended;
        JsonArray array = new JsonArray();

        for (JsonObject segment : path)
        {
            double size = length(segment);

            segment.addProperty("startDistance", distance);
            distance += size;
            segment.addProperty("endDistance", distance);
            array.add(segment);
        }

        extra.add("path", array);

        return true;
    }

    private static double extend(Object data, LinkedList<JsonObject> path, boolean forward, double amount) throws Exception
    {
        Map<?, ?> positions = (Map<?, ?>) MtrReflect.get(data, "positionsToRail");
        Set<String> visited = new HashSet<>();
        double covered = 0D;

        for (JsonObject segment : path)
        {
            visited.add(key(segment));
        }

        while (covered < amount && visited.size() < MAX_SEGMENTS)
        {
            JsonObject edge = forward ? path.getLast() : path.getFirst();
            Object node = parsePosition(edge.getAsJsonObject(forward ? "endPosition" : "startPosition"));
            Object inward = MtrReflect.callStatic(MtrReflect.type("core.tool.Angle"), "valueOf", edge.get(forward ? "endAngle" : "startAngle").getAsString());
            Object outward = MtrReflect.call(inward, "getOpposite");
            JsonObject next = null;
            double best = MAX_TURN;

            if (positions.get(node) instanceof Map<?, ?> neighbors)
            {
                for (Map.Entry<?, ?> entry : neighbors.entrySet())
                {
                    Object other = entry.getKey();
                    Object rail = entry.getValue();
                    double turn = turn(MtrReflect.call(rail, "getStartAngle", node), outward);

                    if (turn >= best || !canTravel(rail, forward ? node : other))
                    {
                        continue;
                    }

                    JsonObject candidate = forward ? segment(node, other, rail) : segment(other, node, rail);

                    if (!visited.contains(key(candidate)))
                    {
                        best = turn;
                        next = candidate;
                    }
                }
            }

            if (next == null)
            {
                next = straight(node, inward, outward, forward, Math.max(32D, amount - covered));
            }

            visited.add(key(next));
            covered += length(next);

            if (forward)
            {
                path.addLast(next);
            }
            else
            {
                path.addFirst(next);
            }
        }

        return covered;
    }

    private static double turn(Object a, Object b) throws Exception
    {
        double difference = Math.abs(MtrReflect.number(MtrReflect.get(a, "angleDegrees")) - MtrReflect.number(MtrReflect.get(b, "angleDegrees"))) % 360D;

        return Math.min(difference, 360D - difference);
    }

    private static JsonObject straight(Object node, Object inward, Object outward, boolean forward, double amount) throws Exception
    {
        double[] origin = position(node);
        long dx = Math.round(MtrReflect.number(MtrReflect.get(outward, "cos")) * Math.ceil(amount));
        long dz = Math.round(MtrReflect.number(MtrReflect.get(outward, "sin")) * Math.ceil(amount));
        JsonObject far = new JsonObject();
        JsonObject near = positionJson(node);

        far.addProperty("x", (long) origin[0] + dx);
        far.addProperty("y", (long) origin[1]);
        far.addProperty("z", (long) origin[2] + dz);

        JsonObject segment = empty();

        segment.add("startPosition", forward ? near : far);
        segment.addProperty("startAngle", ((Enum<?>) (forward ? outward : inward)).name());
        segment.add("endPosition", forward ? far : near);
        segment.addProperty("endAngle", ((Enum<?>) (forward ? inward : outward)).name());
        segment.addProperty("shape", "QUADRATIC");
        segment.addProperty("verticalRadius", 0D);
        segment.addProperty("speedLimit", 80L);
        segment.addProperty("startDistance", 0D);
        segment.addProperty("endDistance", Math.sqrt((double) (dx * dx + dz * dz)));

        return segment;
    }

    private static JsonObject segment(Object from, Object to, Object rail) throws Exception
    {
        Object math = MtrReflect.get(rail, "railMath");
        JsonObject segment = empty();

        segment.add("startPosition", positionJson(from));
        segment.addProperty("startAngle", ((Enum<?>) MtrReflect.call(rail, "getStartAngle", from)).name());
        segment.add("endPosition", positionJson(to));
        segment.addProperty("endAngle", ((Enum<?>) MtrReflect.call(rail, "getStartAngle", to)).name());
        segment.addProperty("shape", ((Enum<?>) MtrReflect.call(math, "getShape")).name());
        segment.addProperty("verticalRadius", MtrReflect.number(MtrReflect.call(math, "getVerticalRadius")));
        segment.addProperty("speedLimit", 80L);
        segment.addProperty("startDistance", 0D);
        segment.addProperty("endDistance", MtrReflect.number(MtrReflect.call(math, "getLength")));

        return segment;
    }

    private static JsonObject empty()
    {
        JsonObject segment = new JsonObject();

        segment.addProperty("savedRailBaseId", 0L);
        segment.addProperty("dwellTime", 0L);
        segment.addProperty("stopIndex", 1L);

        return segment;
    }

    private static double length(JsonObject segment)
    {
        return segment.get("endDistance").getAsDouble() - segment.get("startDistance").getAsDouble();
    }

    private static JsonObject positionJson(Object position) throws Exception
    {
        JsonObject json = new JsonObject();

        json.addProperty("x", (Long) MtrReflect.call(position, "getX"));
        json.addProperty("y", (Long) MtrReflect.call(position, "getY"));
        json.addProperty("z", (Long) MtrReflect.call(position, "getZ"));

        return json;
    }

    public static Object parsePosition(JsonObject json) throws Exception
    {
        return MtrReflect.create(MtrReflect.type("core.data.Position"), json.get("x").getAsLong(), json.get("y").getAsLong(), json.get("z").getAsLong());
    }

    public static JsonObject platformSegment(JsonObject snapshot)
    {
        JsonObject result = null;
        JsonObject extra = snapshot.getAsJsonObject("data");
        double stop = extra.get("stoppingPoint").getAsDouble();

        for (int i = 0; i < extra.getAsJsonArray("path").size(); i++)
        {
            JsonObject segment = extra.getAsJsonArray("path").get(i).getAsJsonObject();

            if (segment.get("startDistance").getAsDouble() < stop - 0.01D)
            {
                result = segment;
            }
        }

        return result;
    }

    private static String key(JsonObject segment)
    {
        return key(positionKey(segment.getAsJsonObject("startPosition")), positionKey(segment.getAsJsonObject("endPosition")));
    }

    private static String positionKey(JsonObject json)
    {
        return json.get("x").getAsLong() + "," + json.get("y").getAsLong() + "," + json.get("z").getAsLong();
    }

    private static String key(String a, String b)
    {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    public static Set<String> edges(JsonObject snapshot, double from, double to)
    {
        Set<String> edges = new HashSet<>();
        JsonArray path = snapshot.getAsJsonObject("data").getAsJsonArray("path");

        for (int i = 0; i < path.size(); i++)
        {
            JsonObject segment = path.get(i).getAsJsonObject();

            if (segment.get("endDistance").getAsDouble() > from && segment.get("startDistance").getAsDouble() < to)
            {
                edges.add(key(segment));
            }
        }

        return edges;
    }

    public static boolean occupies(Object extra, double progress, Set<String> edges) throws Exception
    {
        double tail = progress - MtrReflect.number(MtrReflect.call(extra, "getTotalVehicleLength"));

        for (Object segment : (Iterable<?>) MtrReflect.get(extra, "immutablePath"))
        {
            if (MtrReflect.number(MtrReflect.call(segment, "getEndDistance")) <= tail || MtrReflect.number(MtrReflect.call(segment, "getStartDistance")) >= progress)
            {
                continue;
            }

            String a = positionKey(positionJson(MtrReflect.call(segment, "getOrderedPosition1")));
            String b = positionKey(positionJson(MtrReflect.call(segment, "getOrderedPosition2")));

            if (edges.contains(key(a, b)))
            {
                return true;
            }
        }

        return false;
    }

    public static boolean passes(Object extra, Platform platform) throws Exception
    {
        JsonObject path = JsonParser.parseString(MtrReflect.callStatic(MtrReflect.type("core.tool.Utilities"), "getJsonObjectFromData", extra).toString()).getAsJsonObject();
        String from = positionKey(positionJson(platform.from));
        String to = positionKey(positionJson(platform.to));

        if (!path.has("path"))
        {
            return false;
        }

        for (int i = 0; i < path.getAsJsonArray("path").size(); i++)
        {
            JsonObject segment = path.getAsJsonArray("path").get(i).getAsJsonObject();

            if (from.equals(positionKey(segment.getAsJsonObject("startPosition"))) && to.equals(positionKey(segment.getAsJsonObject("endPosition"))))
            {
                return true;
            }
        }

        return false;
    }

    public static Object createUpdate(JsonObject snapshot, long id) throws Exception
    {
        JsonObject json = snapshot.deepCopy();
        JsonObject vehicle = json.getAsJsonObject("vehicle");
        JsonObject extra = json.getAsJsonObject("data");

        vehicle.addProperty("id", id);
        vehicle.addProperty("speed", 0D);
        vehicle.addProperty("elapsedDwellTime", 0L);
        extra.add("ridingEntities", new JsonArray());
        extra.addProperty("defaultPosition", -1000000D);
        extra.addProperty("totalDistance", 100000000D);
        extra.addProperty("repeatIndex1", 0L);
        extra.addProperty("repeatIndex2", 0L);
        extra.addProperty("doorTarget", false);
        extra.addProperty("isCurrentlyManual", false);
        extra.addProperty("isManualAllowed", false);

        Object reader = MtrReflect.callStatic(MtrReflect.type("core.serializer.JsonReader"), "parse", json.toString());

        return MtrReflect.create(MtrReflect.type("core.operation.VehicleUpdate"), reader);
    }

    public static Object createVehicle(Object data, JsonObject snapshot, long id) throws Exception
    {
        Object result = MtrReflect.create(MtrReflect.type("mod.data.VehicleExtension"), createUpdate(snapshot, id), data);

        attachRails(data, result);

        return result;
    }

    public static void attachRails(Object data, Object result) throws Exception
    {
        MtrReflect.callStatic(
            MtrReflect.type("core.data.PathData"),
            "writePathCache",
            MtrReflect.get(MtrReflect.get(result, "vehicleExtraData"), "immutablePath"),
            data,
            MtrReflect.call(result, "getTransportMode")
        );
    }

    public static final class Platform
    {
        public Object from;
        public Object to;
        public final Object rail;
        public long id;
        public double distance;

        public Platform(Object from, Object to, Object rail)
        {
            this.from = from;
            this.to = to;
            this.rail = rail;
        }

        public Platform reverse()
        {
            Platform platform = new Platform(this.to, this.from, this.rail);

            platform.id = this.id;
            platform.distance = this.distance;

            return platform;
        }
    }
}
