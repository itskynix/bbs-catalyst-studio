package mchorse.bbs_mod.film.world;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.IntArrayType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.block.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import java.util.UUID;

public class WorldEventBlock
{
    public static final String TYPE_DISPATCH_TRAIN = "mtr_dispatch_train";
    public static final String TYPE_FLIGHT_OPERATION = "mtr_flight_operation";
    public static final String TYPE_STATION_DOORS = "mtr_station_doors";
    public static final String TYPE_BLOCK_BATCH = "world_block_batch";
    public static final String TYPE_TREE_GROWTH = "world_tree_growth";
    public static final String TYPE_CROP_GROWTH = "world_crop_growth";
    public static final String TYPE_EXPLOSION = "world_explosion";
    public static final String TYPE_FIRE = "world_fire";
    public static final String TYPE_FLUID = "world_fluid";
    public static final String TYPE_MOB_DEATH = "world_mob_death";

    private static final float STAGE_MARGIN = 800F;

    public static final int COLOR_DISPATCH_TRAIN = 0xFF1E88E5;
    public static final int COLOR_FLIGHT_OPERATION = 0xFF00ACC1;
    public static final int COLOR_STATION_DOORS = 0xFF43A047;
    public static final int COLOR_BLOCK_BATCH = 0xFFB07A3C;
    public static final int COLOR_TREE_GROWTH = 0xFF3E9B4F;
    public static final int COLOR_CROP_GROWTH = 0xFFC8B22E;
    public static final int COLOR_EXPLOSION = 0xFFD9542B;
    public static final int COLOR_FIRE = 0xFFE8872B;
    public static final int COLOR_FLUID = 0xFF2F8FD6;
    public static final int COLOR_MOB_DEATH = 0xFF8A5CC7;

    public String id;
    public String title;
    public int startTick;
    public int duration;
    public boolean enabled = true;
    public SubDopeSheet subDopeSheet = new SubDopeSheet();

    public int layer = 0;
    public String operationType = TYPE_DISPATCH_TRAIN;
    public int color = COLOR_DISPATCH_TRAIN;

    public final List<WorldBlockChange> changes = new ArrayList<>();

    public String entityType = "";
    public double originX;
    public double originY;
    public double originZ;
    public float originYaw;
    public int deathAt;

    public transient int appliedChanges = 0;
    public transient boolean playedOnce = false;
    public transient long activeVehicleId = 0L;
    public transient boolean dispatched = false;
    public transient Boolean lastDoorOpenState = null;
    public transient boolean recording = false;

    public WorldEventBlock()
    {
        this.id = UUID.randomUUID().toString();
        this.title = "MTR Seferi";
        this.startTick = 0;
        this.duration = 200;
    }

    public WorldEventBlock(String title, int startTick, int duration, int layer, String operationType, int color)
    {
        this.id = UUID.randomUUID().toString();
        this.title = title;
        this.startTick = Math.max(0, startTick);
        this.duration = Math.max(1, duration);
        this.layer = Math.max(0, layer);
        this.operationType = operationType;
        this.color = color;
    }

    public static WorldEventBlock createDispatchTrain(String title, int startTick, int duration, int layer)
    {
        WorldEventBlock block = new WorldEventBlock(title, startTick, duration, layer, TYPE_DISPATCH_TRAIN, COLOR_DISPATCH_TRAIN);
        MtrDispatchTrack track = block.subDopeSheet.getPrimaryTrack();

        track.dispatchTick = 0;
        track.openDoorsTick = Math.min(60, Math.max(10, duration / 3));
        track.dwellTimeTicks = Math.max(20, duration / 2);
        track.closeDoorsTick = track.openDoorsTick + track.dwellTimeTicks;
        track.syncChannelFromTicks();

        return block;
    }

    public static WorldEventBlock createFlightOperation(String title, int startTick, int duration, int layer)
    {
        WorldEventBlock block = new WorldEventBlock(title, startTick, duration, layer, TYPE_FLIGHT_OPERATION, COLOR_FLIGHT_OPERATION);
        MtrDispatchTrack track = block.subDopeSheet.getPrimaryTrack();

        track.dispatchTick = 0;
        track.openDoorsTick = Math.min(80, Math.max(10, duration / 3));
        track.dwellTimeTicks = Math.max(20, duration / 2);
        track.closeDoorsTick = track.openDoorsTick + track.dwellTimeTicks;
        track.syncChannelFromTicks();

        return block;
    }

    public static WorldEventBlock createStationDoors(String title, int startTick, int duration, int layer)
    {
        WorldEventBlock block = new WorldEventBlock(title, startTick, duration, layer, TYPE_STATION_DOORS, COLOR_STATION_DOORS);
        MtrDispatchTrack track = block.subDopeSheet.getPrimaryTrack();

        track.dispatchTick = 0;
        track.openDoorsTick = 0;
        track.dwellTimeTicks = Math.max(10, duration - 20);
        track.closeDoorsTick = track.openDoorsTick + track.dwellTimeTicks;
        track.syncChannelFromTicks();

        return block;
    }

    public static WorldEventBlock createBlockBatch(String title, int startTick, int duration, int layer)
    {
        return new WorldEventBlock(title, startTick, duration, layer, TYPE_BLOCK_BATCH, COLOR_BLOCK_BATCH);
    }

    public static WorldEventBlock createWorldEvent(String type, String title, int startTick, int duration, int layer)
    {
        return new WorldEventBlock(title, startTick, duration, layer, type, colorOf(type));
    }

    public static int colorOf(String type)
    {
        if (TYPE_TREE_GROWTH.equals(type))
        {
            return COLOR_TREE_GROWTH;
        }
        else if (TYPE_CROP_GROWTH.equals(type))
        {
            return COLOR_CROP_GROWTH;
        }
        else if (TYPE_EXPLOSION.equals(type))
        {
            return COLOR_EXPLOSION;
        }
        else if (TYPE_FIRE.equals(type))
        {
            return COLOR_FIRE;
        }
        else if (TYPE_FLUID.equals(type))
        {
            return COLOR_FLUID;
        }
        else if (TYPE_MOB_DEATH.equals(type))
        {
            return COLOR_MOB_DEATH;
        }

        return COLOR_BLOCK_BATCH;
    }

    public boolean isBlockBatch()
    {
        return TYPE_BLOCK_BATCH.equals(this.operationType)
            || TYPE_TREE_GROWTH.equals(this.operationType)
            || TYPE_CROP_GROWTH.equals(this.operationType)
            || TYPE_EXPLOSION.equals(this.operationType)
            || TYPE_FIRE.equals(this.operationType)
            || TYPE_FLUID.equals(this.operationType);
    }

    public boolean isMobDeath()
    {
        return TYPE_MOB_DEATH.equals(this.operationType);
    }

    public boolean isWorldEvent()
    {
        return this.isBlockBatch() || this.isMobDeath();
    }

    public int getEndTick()
    {
        return this.startTick + this.duration;
    }

    public boolean isStagedTrain()
    {
        if (this.recording || this.subDopeSheet == null || !TYPE_DISPATCH_TRAIN.equals(this.operationType) && !TYPE_FLIGHT_OPERATION.equals(this.operationType))
        {
            return false;
        }

        MtrDispatchTrack track = this.subDopeSheet.getPrimaryTrack();

        return !track.vehicle.hasData() && Double.isNaN(track.initialRailProgress);
    }

    public void applyStaged(float localTick, WorldTimeline.IMtrWorldBridge bridge)
    {
        MtrDispatchTrack track = this.subDopeSheet.getPrimaryTrack();

        if (localTick < track.openDoorsTick - STAGE_MARGIN || localTick > track.closeDoorsTick + STAGE_MARGIN)
        {
            this.onScrubBeforeStart(bridge);

            return;
        }

        this.activeVehicleId = bridge.stageTrain(this, track, localTick);
        this.dispatched = this.dispatched || this.activeVehicleId != 0L;
    }

    public void onScrubBeforeStart(WorldTimeline.IMtrWorldBridge bridge)
    {
        if (bridge != null && (this.dispatched || this.activeVehicleId != 0L))
        {
            MtrDispatchTrack track = this.subDopeSheet.getPrimaryTrack();

            bridge.recallOrResetVehicle(track.sidingId, this.activeVehicleId);
            bridge.releaseVehicle(this.id);
        }

        this.dispatched = false;
        this.activeVehicleId = 0L;
        this.lastDoorOpenState = null;
    }

    public void onAfterEnd(WorldTimeline.IMtrWorldBridge bridge)
    {
        if (bridge != null && this.activeVehicleId != 0L && Boolean.TRUE.equals(this.lastDoorOpenState))
        {
            bridge.setTrainDoorState(this.activeVehicleId, false);
            this.lastDoorOpenState = Boolean.FALSE;
        }

        if (bridge != null && (this.dispatched || this.activeVehicleId != 0L))
        {
            bridge.releaseVehicle(this.id);
            this.dispatched = false;
            this.activeVehicleId = 0L;
        }
    }

    public void apply(float localTick, float masterTick, WorldTimeline.IMtrWorldBridge bridge)
    {
        if (!this.enabled || this.recording || this.subDopeSheet == null)
        {
            return;
        }

        this.subDopeSheet.apply(this, localTick, masterTick, bridge);
    }

    public MapType toNbt()
    {
        MapType map = new MapType();

        this.toNbt(map);

        return map;
    }

    public void toNbt(MapType map)
    {
        if (map == null)
        {
            return;
        }

        map.putString("id", this.id == null ? UUID.randomUUID().toString() : this.id);
        map.putString("title", this.title == null ? "" : this.title);
        map.putInt("start_tick", this.startTick);
        map.putInt("duration", this.duration);
        map.putBool("enabled", this.enabled);
        map.putInt("layer", this.layer);
        map.putString("operation_type", this.operationType == null ? TYPE_DISPATCH_TRAIN : this.operationType);
        map.putInt("color", this.color);

        if (this.subDopeSheet != null && !this.isWorldEvent())
        {
            map.put("sub_dope_sheet", this.subDopeSheet.toNbt());
        }

        if (this.isBlockBatch())
        {
            this.changesToNbt(map);
        }

        if (this.isMobDeath() || this.isBlockBatch())
        {
            map.putString("entity_type", this.entityType == null ? "" : this.entityType);
            map.putDouble("origin_x", this.originX);
            map.putDouble("origin_y", this.originY);
            map.putDouble("origin_z", this.originZ);
            map.putFloat("origin_yaw", this.originYaw);
            map.putInt("death_at", this.deathAt);
        }
    }

    private void changesToNbt(MapType map)
    {
        ListType palette = new ListType();
        Map<BlockState, Integer> indices = new HashMap<>();
        int[] data = new int[this.changes.size() * 6];
        int i = 0;

        for (WorldBlockChange change : this.changes)
        {
            data[i++] = change.tick;
            data[i++] = change.x;
            data[i++] = change.y;
            data[i++] = change.z;
            data[i++] = this.paletteIndex(palette, indices, change.from);
            data[i++] = this.paletteIndex(palette, indices, change.to);
        }

        map.put("palette", palette);
        map.put("changes", new IntArrayType(data));
    }

    private int paletteIndex(ListType palette, Map<BlockState, Integer> indices, BlockState state)
    {
        Integer index = indices.get(state);

        if (index == null)
        {
            BaseType data = KeyframeFactories.BLOCK_STATE.toData(state);

            index = palette.size();
            palette.add(data == null ? new MapType() : data);
            indices.put(state, index);
        }

        return index;
    }

    private void changesFromNbt(MapType map)
    {
        this.changes.clear();

        if (!map.has("palette") || !map.has("changes") || !(map.get("changes") instanceof IntArrayType array))
        {
            return;
        }

        ListType palette = map.getList("palette");
        List<BlockState> states = new ArrayList<>();

        for (int i = 0; i < palette.size(); i++)
        {
            BlockState state = KeyframeFactories.BLOCK_STATE.fromData(palette.get(i));

            states.add(state == null ? KeyframeFactories.BLOCK_STATE.createEmpty() : state);
        }

        int[] data = array.value;

        for (int i = 0; i + 5 < data.length; i += 6)
        {
            if (data[i + 4] < 0 || data[i + 4] >= states.size() || data[i + 5] < 0 || data[i + 5] >= states.size())
            {
                continue;
            }

            this.changes.add(new WorldBlockChange(data[i], data[i + 1], data[i + 2], data[i + 3], states.get(data[i + 4]), states.get(data[i + 5])));
        }
    }

    public void fromNbt(MapType map)
    {
        if (map == null)
        {
            return;
        }

        this.id = map.has("id") ? map.getString("id") : UUID.randomUUID().toString();
        this.title = map.has("title") ? map.getString("title") : "";
        this.startTick = map.has("start_tick") ? Math.max(0, map.getInt("start_tick")) : 0;
        this.duration = map.has("duration") ? Math.max(1, map.getInt("duration")) : 200;
        this.enabled = !map.has("enabled") || map.getBool("enabled");
        this.layer = map.has("layer") ? Math.max(0, map.getInt("layer")) : 0;
        this.operationType = map.has("operation_type") ? map.getString("operation_type") : TYPE_DISPATCH_TRAIN;

        if (map.has("color"))
        {
            this.color = map.getInt("color");
        }
        else if (TYPE_FLIGHT_OPERATION.equals(this.operationType))
        {
            this.color = COLOR_FLIGHT_OPERATION;
        }
        else if (TYPE_STATION_DOORS.equals(this.operationType))
        {
            this.color = COLOR_STATION_DOORS;
        }
        else
        {
            this.color = COLOR_DISPATCH_TRAIN;
        }

        this.subDopeSheet = new SubDopeSheet();

        if (this.isWorldEvent())
        {
            this.color = colorOf(this.operationType);
            this.entityType = map.has("entity_type") ? map.getString("entity_type") : "";
            this.originX = map.has("origin_x") ? map.getDouble("origin_x") : 0D;
            this.originY = map.has("origin_y") ? map.getDouble("origin_y") : 0D;
            this.originZ = map.has("origin_z") ? map.getDouble("origin_z") : 0D;
            this.originYaw = map.has("origin_yaw") ? map.getFloat("origin_yaw") : 0F;
            this.deathAt = map.has("death_at") ? map.getInt("death_at") : 0;
        }

        if (this.isBlockBatch())
        {
            this.changesFromNbt(map);
        }

        if (map.has("sub_dope_sheet") && map.get("sub_dope_sheet").isMap())
        {
            this.subDopeSheet.fromNbt(map.getMap("sub_dope_sheet"));
        }
    }

    public WorldEventBlock copy()
    {
        WorldEventBlock copy = new WorldEventBlock();

        copy.id = UUID.randomUUID().toString();
        copy.title = this.title;
        copy.startTick = this.startTick;
        copy.duration = this.duration;
        copy.enabled = this.enabled;
        copy.layer = this.layer;
        copy.operationType = this.operationType;
        copy.color = this.color;
        copy.changes.addAll(this.changes);
        copy.entityType = this.entityType;
        copy.originX = this.originX;
        copy.originY = this.originY;
        copy.originZ = this.originZ;
        copy.originYaw = this.originYaw;
        copy.deathAt = this.deathAt;
        copy.subDopeSheet = this.subDopeSheet == null ? new SubDopeSheet() : this.subDopeSheet.copy();

        return copy;
    }
}
