package mchorse.bbs.compat.mtr;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class MtrGovernor
{
    private static final long STALE_MILLIS = 2000L;

    private static final Map<Long, Target> TARGETS = new ConcurrentHashMap<>();
    private static final Map<Long, Long> ALIASES = new ConcurrentHashMap<>();

    private static boolean simulateHookSeen = false;

    private MtrGovernor()
    {}

    public static boolean isActive()
    {
        return !TARGETS.isEmpty();
    }

    public static boolean isGoverned(long vehicleId)
    {
        return vehicleId != 0L && TARGETS.containsKey(vehicleId);
    }

    public static boolean isSimulateHookSeen()
    {
        return simulateHookSeen;
    }

    public static long resolveLiveId(long recordedVehicleId)
    {
        Long alias = ALIASES.get(recordedVehicleId);

        return alias == null ? recordedVehicleId : alias.longValue();
    }

    public static void govern(String owner, long recordedVehicleId, long liveVehicleId, Object vehicle, double railProgress, double speed, double doorValue, int doorMultiplier, int reversed)
    {
        if (liveVehicleId == 0L || Double.isNaN(railProgress))
        {
            return;
        }

        Target target = TARGETS.get(liveVehicleId);

        if (target == null)
        {
            target = new Target();
            TARGETS.put(liveVehicleId, target);
        }

        target.owner = owner == null ? "" : owner;
        target.recordedVehicleId = recordedVehicleId;
        target.railProgress = railProgress;
        target.speed = speed;
        target.doorValue = doorValue;
        target.doorMultiplier = doorMultiplier;
        target.reversed = reversed;
        target.touched = System.currentTimeMillis();

        if (recordedVehicleId != 0L)
        {
            ALIASES.put(recordedVehicleId, liveVehicleId);
        }

        if (vehicle != null)
        {
            MtrCompatHelper.writeGovernedState(vehicle, target, false);
        }
    }

    public static void release(long liveVehicleId)
    {
        Target target = TARGETS.remove(liveVehicleId);

        if (target != null)
        {
            ALIASES.remove(target.recordedVehicleId, liveVehicleId);
        }
    }

    public static void releaseOwner(String owner)
    {
        if (owner == null)
        {
            return;
        }

        Iterator<Map.Entry<Long, Target>> it = TARGETS.entrySet().iterator();

        while (it.hasNext())
        {
            Map.Entry<Long, Target> entry = it.next();

            if (owner.equals(entry.getValue().owner))
            {
                ALIASES.remove(entry.getValue().recordedVehicleId, entry.getKey());
                it.remove();
            }
        }

        MtrStageTrains.release(owner);
    }

    public static void releaseAll()
    {
        TARGETS.clear();
        ALIASES.clear();
    }

    public static void enforce(Object vehicle)
    {
        simulateHookSeen = true;

        if (TARGETS.isEmpty() || vehicle == null)
        {
            return;
        }

        long id = MtrCompatHelper.readVehicleId(vehicle);
        Target target = id == 0L ? null : TARGETS.get(id);

        if (target == null)
        {
            return;
        }

        if (System.currentTimeMillis() - target.touched > STALE_MILLIS)
        {
            release(id);
            MtrStageTrains.releaseStale(id);

            return;
        }

        MtrCompatHelper.writeGovernedState(vehicle, target, true);
    }

    public static Predicate<Object> wrapRemoval(Predicate<Object> original)
    {
        return (object) ->
        {
            if (!TARGETS.isEmpty() && MtrCompatHelper.isVehicle(object) && isGoverned(MtrCompatHelper.readVehicleId(object)))
            {
                return false;
            }

            return original.test(object);
        };
    }

    public static void afterServerUpdate()
    {
        if (TARGETS.isEmpty())
        {
            return;
        }

        MtrCompatHelper.dedupeAndEnforceGoverned(TARGETS);
    }

    public static final class Target
    {
        public String owner = "";
        public long recordedVehicleId;
        public double railProgress;
        public double speed;
        public double doorValue = Double.NaN;
        public int doorMultiplier;
        public int reversed = -1;
        public long touched;
    }
}
