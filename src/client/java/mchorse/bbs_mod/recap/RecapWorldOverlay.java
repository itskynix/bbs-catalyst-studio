package mchorse.bbs_mod.recap;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.utils.VersionCompat;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

import java.lang.ref.SoftReference;
import java.util.HashMap;
import java.util.Map;

public final class RecapWorldOverlay
{
    public static final int BUDGET = 2000;

    private static RecapEvents source;
    private static int sourceRevision;

    private static ClientWorld world;
    private static String dimension;
    private static Index index;

    private static final Long2ObjectOpenHashMap<BlockState> live = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<NbtCompound> liveNbt = new Long2ObjectOpenHashMap<>();
    private static final NbtCompound NO_NBT = new NbtCompound();
    private static final Map<String, SoftReference<CachedIndex>> indexCache = new HashMap<>();

    private record CachedIndex(RecapEvents events, int revision, Index index)
    {}
    private static final Long2ObjectLinkedOpenHashMap<LongOpenHashSet> queue = new Long2ObjectLinkedOpenHashMap<>();
    private static int queued;
    private static final LongOpenHashSet changed = new LongOpenHashSet();
    private static int appliedTick = Integer.MIN_VALUE;

    private static boolean applying;
    private static boolean warned;

    private RecapWorldOverlay()
    {}

    public static boolean isApplying()
    {
        return applying;
    }

    public static boolean isAttached()
    {
        return source != null;
    }

    public static ClientWorld getWorld()
    {
        return world;
    }

    public static int getQueued()
    {
        return queued;
    }

    public static boolean isSettled()
    {
        if (source == null || world == null)
        {
            return true;
        }

        return queued == 0 && !world.getLightingProvider().hasUpdates();
    }

    private static boolean hold;
    private static int holds;

    public static boolean holdFrame()
    {
        if (holds < 200)
        {
            holds += 1;
            hold = true;

            return true;
        }

        BBSMod.LOGGER.warn("A recap video frame waited too long for the world to settle; it is taken as it is");
        holds = 0;
        hold = false;

        return false;
    }

    public static void frameTaken()
    {
        holds = 0;
        hold = false;
    }

    public static boolean takeHold()
    {
        if (!hold)
        {
            return false;
        }

        hold = false;

        return true;
    }

    public static void attach(RecapEvents events)
    {
        if (events == source)
        {
            return;
        }

        detach();

        source = events;
        sourceRevision = events == null ? 0 : events.getRevision();
    }

    public static void detach()
    {
        ClientWorld current = MinecraftClient.getInstance().world;

        if (world != null && world == current)
        {
            writeBack();
        }

        release();
        source = null;
    }

    public static void drop()
    {
        release();
        source = null;
    }

    private static void release()
    {
        world = null;
        dimension = null;
        index = null;
        live.clear();
        liveNbt.clear();
        queue.clear();
        queued = 0;
        changed.clear();
        appliedTick = Integer.MIN_VALUE;
    }

    public static void tick(MinecraftClient mc)
    {
        if (world != null && mc.world != world)
        {
            release();
        }
    }

    public static String dimensionOf(ClientWorld world)
    {
        return world == null ? null : world.getRegistryKey().getValue().toString();
    }

    private static boolean isExporting()
    {
        return mchorse.bbs_mod.BBSModClient.getVideoRecorder().isRecording();
    }

    public static void update(ClientWorld into, int tick)
    {
        if (source == null || into == null)
        {
            return;
        }

        if (into != world)
        {
            release();
            world = into;
            dimension = dimensionOf(into);
        }

        if (index == null || sourceRevision != source.getRevision())
        {
            index = getOrBuildIndex(source, dimension);
            sourceRevision = source.getRevision();
            appliedTick = Integer.MIN_VALUE;
        }

        if (index.isEmpty())
        {
            return;
        }

        if (appliedTick == Integer.MIN_VALUE)
        {
            for (Long2ObjectMap.Entry<long[]> entry : index.byChunk.long2ObjectEntrySet())
            {
                if (isLoaded(entry.getLongKey()))
                {
                    for (long pos : entry.getValue())
                    {
                        enqueue(pos);
                    }
                }
            }
        }
        else if (tick != appliedTick)
        {
            index.changedBetween(appliedTick, tick, changed);

            LongIterator it = changed.iterator();

            while (it.hasNext())
            {
                enqueue(it.nextLong());
            }

            changed.clear();
        }

        appliedTick = tick;

        boolean exporting = isExporting();

        drain(exporting ? Integer.MAX_VALUE : BUDGET, exporting);

        if (exporting)
        {
            settleLight();
        }
    }

    public static void settleImmediate(ClientWorld into, int tick)
    {
        update(into, tick);

        if (world != null && world == into)
        {
            drain(Integer.MAX_VALUE, true);
            settleLight();
        }
    }

    public static void playActions(int fromTick, int toTick, String activeDimension)
    {
        if (source == null || world == null || toTick <= fromTick || activeDimension == null || !activeDimension.equals(dimension))
        {
            return;
        }

        applying = true;

        try
        {
            for (int i = source.firstActionAtOrAfter(fromTick + 1); i < source.actionSize() && source.actionTick(i) <= toTick; i++)
            {
                if (!source.isActionIn(i, activeDimension) || !isLoaded(chunkOf(source.actionPos(i))))
                {
                    continue;
                }

                BlockPos pos = BlockPos.fromLong(source.actionPos(i));

                world.addSyncedBlockEvent(pos, source.actionBlock(i), source.actionType(i), source.actionData(i));
            }
        }
        catch (RuntimeException ignored)
        {}
        finally
        {
            applying = false;
        }
    }

    private static Index getOrBuildIndex(RecapEvents events, String dim)
    {
        String key = dim == null ? "" : dim;
        SoftReference<CachedIndex> ref = indexCache.get(key);
        CachedIndex cached = ref == null ? null : ref.get();

        if (cached != null && cached.events() == events && cached.revision() == events.getRevision())
        {
            return cached.index();
        }

        Index built = new Index(events, dim);

        indexCache.put(key, new SoftReference<>(new CachedIndex(events, events.getRevision(), built)));

        return built;
    }

    private static void enqueue(long pos)
    {
        if (queue.computeIfAbsent(ChunkSectionPos.fromBlockPos(pos), (key) -> new LongOpenHashSet()).add(pos))
        {
            queued += 1;
        }
    }

    private static void drain(int budget, boolean onTheSpot)
    {
        if (queue.isEmpty())
        {
            return;
        }

        int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | (onTheSpot ? Block.REDRAW_ON_MAIN_THREAD : 0);
        int done = 0;

        applying = true;

        try
        {
            while (!queue.isEmpty() && done < budget)
            {
                LongOpenHashSet section = queue.removeFirst();

                queued -= section.size();

                LongIterator it = section.iterator();

                while (it.hasNext())
                {
                    long pos = it.nextLong();

                    if (isLoaded(chunkOf(pos)))
                    {
                        put(pos, appliedTick, flags);
                    }

                    done += 1;
                }
            }
        }
        finally
        {
            applying = false;
        }
    }

    private static void settleLight()
    {
        LightingProvider light = world.getLightingProvider();

        for (int i = 0; i < 64 && light.hasUpdates(); i++)
        {
            light.doLightUpdates();
        }
    }

    private static void put(long packed, int tick, int flags)
    {
        BlockState wanted = index.stateAt(packed, tick);

        if (wanted == null)
        {
            return;
        }

        BlockPos pos = BlockPos.fromLong(packed);
        BlockState current = world.getBlockState(pos);

        if (!live.containsKey(packed))
        {
            live.put(packed, current);
            liveNbt.put(packed, captureLiveNbt(pos));
        }

        if (wanted != current)
        {
            if (current.isOf(Blocks.MOVING_PISTON) && !wanted.isOf(Blocks.MOVING_PISTON))
            {
                world.removeBlockEntity(pos);
            }

            set(pos, wanted, flags);
        }

        String wantedNbt = index.nbtAt(packed, tick);

        if (wantedNbt != null && !wantedNbt.isEmpty() && wanted.hasBlockEntity())
        {
            applyBlockEntityNbt(pos, wanted, wantedNbt);
        }
    }

    private static NbtCompound captureLiveNbt(BlockPos pos)
    {
        try
        {
            BlockEntity be = world.getBlockEntity(pos);

            return be == null ? NO_NBT : VersionCompat.createNbtWithId(be);
        }
        catch (Throwable e)
        {
            return NO_NBT;
        }
    }

    private static void applyBlockEntityNbt(BlockPos pos, BlockState state, String text)
    {
        try
        {
            NbtCompound nbt = StringNbtReader.parse(text);

            nbt.putInt("x", pos.getX());
            nbt.putInt("y", pos.getY());
            nbt.putInt("z", pos.getZ());

            if (!nbt.contains("id", 8))
            {
                BlockEntity existing = world.getBlockEntity(pos);

                if (existing != null)
                {
                    NbtCompound base = VersionCompat.createNbtWithId(existing);

                    base.copyFrom(nbt);
                    nbt = base;
                }
            }

            BlockEntity created = VersionCompat.createBlockEntity(world, pos, state, nbt);

            if (created != null)
            {
                world.addBlockEntity(created);
            }
        }
        catch (Throwable ignored)
        {}
    }

    private static void set(BlockPos pos, BlockState state, int flags)
    {
        try
        {
            world.setBlockState(pos, state, flags);
        }
        catch (RuntimeException e)
        {
            if (!warned)
            {
                warned = true;
                BBSMod.LOGGER.warn("Recap could not set a block at " + pos.toShortString(), e);
            }
        }
    }

    private static void writeBack()
    {
        if (live.isEmpty())
        {
            return;
        }

        applying = true;

        try
        {
            for (Long2ObjectMap.Entry<BlockState> entry : live.long2ObjectEntrySet())
            {
                long packed = entry.getLongKey();

                if (!isLoaded(chunkOf(packed)))
                {
                    continue;
                }

                BlockPos pos = BlockPos.fromLong(packed);
                BlockState realState = entry.getValue();

                if (world.getBlockState(pos) != realState)
                {
                    if (world.getBlockState(pos).isOf(Blocks.MOVING_PISTON) && !realState.isOf(Blocks.MOVING_PISTON))
                    {
                        world.removeBlockEntity(pos);
                    }

                    set(pos, realState, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }

                NbtCompound realNbt = liveNbt.get(packed);

                if (realNbt != null && !realNbt.isEmpty() && realState.hasBlockEntity())
                {
                    try
                    {
                        BlockEntity restored = VersionCompat.createBlockEntity(world, pos, realState, realNbt.copy());

                        if (restored != null)
                        {
                            world.addBlockEntity(restored);
                        }
                    }
                    catch (Throwable ignored)
                    {}
                }
            }
        }
        finally
        {
            applying = false;
        }
    }

    public static void onBlockChanged(ClientWorld in, BlockPos pos, BlockState to)
    {
        onBlockChanged(in, pos, to, null);
    }

    public static void onBlockChanged(ClientWorld in, BlockPos pos, BlockState to, NbtCompound toNbt)
    {
        if (applying || in != world || index == null)
        {
            return;
        }

        long packed = pos.asLong();

        if (index.touches(packed))
        {
            live.put(packed, to);
            liveNbt.put(packed, toNbt == null ? NO_NBT : toNbt.copy());
            enqueue(packed);
        }
    }

    public static void onChunkLoad(ClientWorld in, WorldChunk chunk)
    {
        if (in != world || index == null)
        {
            return;
        }

        long[] positions = index.byChunk.get(chunk.getPos().toLong());

        if (positions == null)
        {
            return;
        }

        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (long packed : positions)
        {
            pos.set(packed);
            live.put(packed, chunk.getBlockState(pos));

            BlockEntity be = chunk.getBlockEntity(pos);

            liveNbt.put(packed, be == null ? NO_NBT : VersionCompat.createNbtWithId(be));
            enqueue(packed);
        }
    }

    public static void onChunkUnload(ClientWorld in, WorldChunk chunk)
    {
        if (in != world || index == null)
        {
            return;
        }

        long[] positions = index.byChunk.get(chunk.getPos().toLong());

        if (positions == null)
        {
            return;
        }

        for (long packed : positions)
        {
            live.remove(packed);
            liveNbt.remove(packed);

            long key = ChunkSectionPos.fromBlockPos(packed);
            LongOpenHashSet section = queue.get(key);

            if (section != null && section.remove(packed))
            {
                queued -= 1;

                if (section.isEmpty())
                {
                    queue.remove(key);
                }
            }
        }
    }

    static long chunkOf(long packed)
    {
        return ChunkPos.toLong(BlockPos.unpackLongX(packed) >> 4, BlockPos.unpackLongZ(packed) >> 4);
    }

    private static boolean isLoaded(long chunk)
    {
        return world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(chunk), ChunkPos.getPackedZ(chunk));
    }

    static final class Index
    {
        private final RecapEvents events;
        private final int[] order;
        private final int[] orderTicks;
        private final Long2ObjectOpenHashMap<int[]> byPos = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<long[]> byChunk = new Long2ObjectOpenHashMap<>();

        Index(RecapEvents events, String dimension)
        {
            events.sort();

            this.events = events;

            IntArrayList kept = new IntArrayList();

            for (int i = 0; i < events.size(); i++)
            {
                if (events.isIn(i, dimension))
                {
                    kept.add(i);
                }
            }

            this.order = kept.toIntArray();
            this.orderTicks = new int[this.order.length];

            Long2ObjectOpenHashMap<IntArrayList> positions = new Long2ObjectOpenHashMap<>();
            Long2ObjectOpenHashMap<LongArrayList> chunks = new Long2ObjectOpenHashMap<>();

            for (int i = 0; i < this.order.length; i++)
            {
                int at = this.order[i];
                long pos = events.pos(at);
                IntArrayList list = positions.get(pos);

                this.orderTicks[i] = events.tick(at);

                if (list == null)
                {
                    list = new IntArrayList(2);
                    positions.put(pos, list);
                    chunks.computeIfAbsent(chunkOf(pos), (key) -> new LongArrayList()).add(pos);
                }

                list.add(at);
            }

            for (Long2ObjectMap.Entry<IntArrayList> entry : positions.long2ObjectEntrySet())
            {
                this.byPos.put(entry.getLongKey(), entry.getValue().toIntArray());
            }

            for (Long2ObjectMap.Entry<LongArrayList> entry : chunks.long2ObjectEntrySet())
            {
                this.byChunk.put(entry.getLongKey(), entry.getValue().toLongArray());
            }
        }

        boolean isEmpty()
        {
            return this.order.length == 0;
        }

        boolean touches(long pos)
        {
            return this.byPos.containsKey(pos);
        }

        BlockState stateAt(long pos, int tick)
        {
            int[] list = this.byPos.get(pos);

            if (list == null || list.length == 0)
            {
                return null;
            }

            int low = 0;
            int high = list.length - 1;
            int found = -1;

            while (low <= high)
            {
                int middle = (low + high) >>> 1;

                if (this.events.tick(list[middle]) <= tick)
                {
                    found = middle;
                    low = middle + 1;
                }
                else
                {
                    high = middle - 1;
                }
            }

            return found < 0 ? this.events.from(list[0]) : this.events.to(list[found]);
        }

        String nbtAt(long pos, int tick)
        {
            int[] list = this.byPos.get(pos);

            if (list == null || list.length == 0)
            {
                return "";
            }

            int low = 0;
            int high = list.length - 1;
            int found = -1;

            while (low <= high)
            {
                int middle = (low + high) >>> 1;

                if (this.events.tick(list[middle]) <= tick)
                {
                    found = middle;
                    low = middle + 1;
                }
                else
                {
                    high = middle - 1;
                }
            }

            return found < 0 ? this.events.fromNbt(list[0]) : this.events.toNbt(list[found]);
        }

        void changedBetween(int a, int b, LongOpenHashSet out)
        {
            int from = Math.min(a, b);
            int to = Math.max(a, b);

            for (int i = firstAfter(from); i < this.order.length && this.orderTicks[i] <= to; i++)
            {
                out.add(this.events.pos(this.order[i]));
            }
        }

        private int firstAfter(int tick)
        {
            int low = 0;
            int high = this.orderTicks.length;

            while (low < high)
            {
                int middle = (low + high) >>> 1;

                if (this.orderTicks[middle] <= tick)
                {
                    low = middle + 1;
                }
                else
                {
                    high = middle;
                }
            }

            return low;
        }
    }
}
