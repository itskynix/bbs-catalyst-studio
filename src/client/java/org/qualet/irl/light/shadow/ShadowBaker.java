package org.qualet.irl.light.shadow;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.qualet.irl.light.LightRegistry;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ShadowBaker
{
    private static final int MAX_OCCLUDERS = 128;
    private static final float OVERLAP_MARGIN = 0.5f;
    private static final int COVERS_MOST_NUM = 15;
    private static final int COVERS_MOST_DEN = 16;

    private static final long FNV_OFFSET = 1469598103934665603L;
    private static final long FNV_PRIME = 1099511628211L;
    private static final long STATIC_COUNT_MIX = 0x9E3779B97F4A7C15L;

    private static final Object[] occ = new Object[MAX_OCCLUDERS];
    private static final int[] occType = new int[MAX_OCCLUDERS];
    private static final float[] ox = new float[MAX_OCCLUDERS];
    private static final float[] oy = new float[MAX_OCCLUDERS];
    private static final float[] oz = new float[MAX_OCCLUDERS];
    private static final float[] orad = new float[MAX_OCCLUDERS];
    private static final float[] orh = new float[MAX_OCCLUDERS];
    private static final float[] ohv = new float[MAX_OCCLUDERS];
    private static final boolean[] oStatic = new boolean[MAX_OCCLUDERS];
    private static final long[] ostatichash = new long[MAX_OCCLUDERS];
    private static final CasterRevision[] oRevision = new CasterRevision[MAX_OCCLUDERS];
    private static final ShadowOverlayCache spotOverlays = new ShadowOverlayCache();
    private static final ShadowOverlayCache pointOverlays = new ShadowOverlayCache();
    private static final ShadowOverlayCache.Members overlayMembers = new ShadowOverlayCache.Members();
    private static final ShadowOverlayCache.Member[] spotMembersBySlot =
        new ShadowOverlayCache.Member[MAX_OCCLUDERS];
    private static final boolean NO_OVERLAY_REUSE = Boolean.getBoolean("irlite.noOverlayReuse");
    private static ClientWorld overlayWorld;
    private static final float[] odist2 = new float[MAX_OCCLUDERS];
    private static final FarthestCasterHeap farthestOccHeap = new FarthestCasterHeap(odist2);
    private static int occCount;
    private static int farthestOccIdx;
    private static float farthestOccDist2;

    private static float occCamX;
    private static float occCamY;
    private static float occCamZ;

    private static final Long2LongOpenHashMap lastSig = new Long2LongOpenHashMap();
    private static final Long2IntOpenHashMap lastTile = new Long2IntOpenHashMap();
    private static final Long2ObjectOpenHashMap<List<BlockShadowEntry>> lastBlocks = new Long2ObjectOpenHashMap<>();
    private static final LongOpenHashSet wasDynamic = new LongOpenHashSet();

    private static final Long2LongOpenHashMap lastStaticSig = new Long2LongOpenHashMap();
    private static final Long2IntOpenHashMap lastStaticTile = new Long2IntOpenHashMap();
    private static final Long2ObjectOpenHashMap<List<BlockShadowEntry>> lastStaticBlocks = new Long2ObjectOpenHashMap<>();
    private static final Long2IntOpenHashMap lastFaceDynamic = new Long2IntOpenHashMap();

    private static final Long2LongOpenHashMap lastDynRect = new Long2LongOpenHashMap();

    private static final boolean NO_PARTIAL = Boolean.getBoolean("irlite.noPartialFilter");

    private static final boolean PARTIAL_FULL_FILTERS = Boolean.getBoolean("irlite.partialFullFilters");

    private static final boolean DYNRECT_DEBUG = Boolean.getBoolean("irlite.dynRectDebug");

    private static final Matrix4f dynRectMatrix = new Matrix4f();
    private static final Vector4f dynRectVec = new Vector4f();

    private static boolean dynamicInRangeScratch;
    private static long staticOccSigScratch;
    private static int staticInRangeScratch;

    private static final int[] shortIdx = new int[MAX_OCCLUDERS];
    private static final int[] shortFaceMask = new int[MAX_OCCLUDERS];
    private static int shortCount;
    private static int dynFaceMaskScratch;

    private static final long NO_OWNER = Long.MIN_VALUE;
    private static final int STALE_FRAMES = 2;
    private static final long[] spotTileOwner = new long[SpotlightDepthAtlas.tileCount()];
    private static final int[] spotTileActive = new int[SpotlightDepthAtlas.tileCount()];
    private static final long[] pointSlotOwner = new long[PointDepthAtlas.blockCount()];
    private static final int[] pointSlotActive = new int[PointDepthAtlas.blockCount()];

    private static final int[] SPOT_TIER_END;
    private static final int[] POINT_TIER_END;
    private static final int[] POINT_TIER_CAP = new int[3];
    private static final int TIER_NONE = Integer.MAX_VALUE;
    private static final int DEMOTE_MARGIN = 2;
    private static final int CONTENTION_HOLD_FRAMES = 8;
    private static final Long2IntOpenHashMap contentionHold = new Long2IntOpenHashMap();

    private static int holdCap(long id)
    {
        return CONTENTION_HOLD_FRAMES + (int) (id & 3L);
    }
    private static int frameIndex;
    private static int staticBakeBudget;
    private static int mandatoryBakeBudget;
    private static int lastQuality = Integer.MIN_VALUE;

    static
    {
        Arrays.fill(spotTileOwner, NO_OWNER);
        Arrays.fill(pointSlotOwner, NO_OWNER);
        SPOT_TIER_END = new int[3];
        for (int t = 0; t < SPOT_TIER_END.length; t++)
        {
            SPOT_TIER_END[t] = SpotlightDepthAtlas.tierStartTile(t) + SpotlightDepthAtlas.tierTileCount(t);
        }
        POINT_TIER_END = new int[3];
        for (int t = 0; t < POINT_TIER_END.length; t++)
        {
            POINT_TIER_END[t] = PointDepthAtlas.tierStartBlock(t) + PointDepthAtlas.tierBlockCount(t);
            POINT_TIER_CAP[t] = POINT_TIER_END[t];
        }
    }

    private static final LongOpenHashSet ownerIdScratch = new LongOpenHashSet();

    private static final boolean PROFILE = Boolean.getBoolean("irlite.profileShadows");
    private static long profWindowStart;
    private static long profNanos;
    private static long profMaxNanos;
    private static int profFrames;
    private static int profSpotBakes;
    private static int profPointBakes;
    private static int profSpotOverlays;
    private static int profPointOverlays;
    private static int profSpotDemand;
    private static int profPointDemand;
    private static int profSpotBehind;
    private static int profPointBehind;
    private static final LongOpenHashSet liveIds = new LongOpenHashSet();

    private static final String[] SPOT_BAKE_KEY = {"sp.bake.t0", "sp.bake.t1", "sp.bake.t2"};
    private static final String[] POINT_BAKE_KEY = {"pt.bake.t0", "pt.bake.t1", "pt.bake.t2"};

    private static void probeSection(String name)
    {
        ShadowBakeProbe p = ShadowEngine.bakeProbe();
        if (p != null)
        {
            p.section(name);
        }
    }

    private static void probeCount(String key, int amount)
    {
        ShadowBakeProbe p = ShadowEngine.bakeProbe();
        if (p != null && amount != 0)
        {
            p.counter(key, amount);
        }
    }

    private static void probeDetailedSection(String name)
    {
        ShadowBakeProbe p = ShadowEngine.bakeProbe();
        if (p != null && p.detailedTimings())
        {
            p.section(name);
        }
    }

    private ShadowBaker()
    {}

    public static void bake(ClientWorld world, Vec3d cameraPos, Vec3d cameraForward, float tickDelta)
    {
        try
        {
            bakeProfiled(world, cameraPos, cameraForward, tickDelta);
        }
        catch (RuntimeException | Error failure)
        {
            spotOverlays.clear();
            pointOverlays.clear();
            throw failure;
        }
    }

    private static void bakeProfiled(ClientWorld world, Vec3d cameraPos, Vec3d cameraForward, float tickDelta)
    {
        if (!PROFILE)
        {
            bakeInner(world, cameraPos, cameraForward, tickDelta);
            if (ShadowClipTelemetry.ENABLED)
            {
                ShadowClipTelemetry.recordFrame();
            }
            return;
        }

        long t0 = System.nanoTime();
        try
        {
            bakeInner(world, cameraPos, cameraForward, tickDelta);
        }
        finally
        {
            profRecordFrame(System.nanoTime() - t0);
            if (ShadowClipTelemetry.ENABLED)
            {
                ShadowClipTelemetry.recordFrame();
            }
        }
    }

    private static void bakeInner(ClientWorld world, Vec3d cameraPos, Vec3d cameraForward, float tickDelta)
    {
        if (overlayWorld != world)
        {
            resetTileState();
            overlayWorld = world;
        }
        if (world == null || cameraPos == null)
        {
            return;
        }
        if (!ShadowEngine.config().shadowsEnabled() || LightRegistry.getCount() == 0)
        {
            resetTileState();
            liveIds.clear();
            BlockShadowCache.retainOnly(liveIds);
            ShadowRenderer.retainBlockVbos(liveIds);
            return;
        }

        int quality = ShadowEngine.config().shadowQuality();
        IRLShadowQuality.applyFromSetting(quality);
        if (quality != lastQuality)
        {
            resetTileState();
            lastQuality = quality;
        }

        ShadowVramBudget.updatePointCaps();
        for (int t = 0; t < POINT_TIER_CAP.length; t++)
        {
            POINT_TIER_CAP[t] = PointDepthAtlas.tierStartBlock(t) + ShadowVramBudget.approvedPointBlocks(t);
        }

        collect(world, cameraPos, tickDelta);

        int n = LightRegistry.getCount();
        boolean cache = ShadowEngine.config().shadowCache();
        if (!cache || NO_OVERLAY_REUSE)
        {
            spotOverlays.clear();
            pointOverlays.clear();
        }
        frameIndex++;
        int budget = ShadowEngine.config().shadowBakeBudget();
        staticBakeBudget = budget <= 0 ? Integer.MAX_VALUE : budget;
        mandatoryBakeBudget = budget <= 0 ? Integer.MAX_VALUE : Math.max(1, budget);
        ShadowRenderer.beginBake();

        double camX = cameraPos.x, camY = cameraPos.y, camZ = cameraPos.z;
        boolean haveFwd = cameraForward != null;
        double fwdX = haveFwd ? cameraForward.x : 0.0;
        double fwdY = haveFwd ? cameraForward.y : 0.0;
        double fwdZ = haveFwd ? cameraForward.z : 0.0;

        probeSection("bake-spot");

        int spotRank = 0;
        int behindSpots = 0;
        for (int k = 0; k < n; k++)
        {
            int i = LightRegistry.orderedIndex(k);
            if (LightRegistry.getType(i) != 1)
            {
                continue;
            }

            float lx = LightRegistry.getX(i);
            float ly = LightRegistry.getY(i);
            float lz = LightRegistry.getZ(i);
            double lxD = LightRegistry.getXd(i), lyD = LightRegistry.getYd(i), lzD = LightRegistry.getZd(i);
            float range = LightRegistry.getRange(i);
            if (range < 1e-3f)
            {
                continue;
            }
            boolean behind = haveFwd && (lx - camX) * fwdX + (ly - camY) * fwdY + (lz - camZ) * fwdZ < -range;
            boolean castsShadows = LightRegistry.getShadows(i);
            long id = LightRegistry.getId(i);

            float dx = LightRegistry.getDirX(i);
            float dy = LightRegistry.getDirY(i);
            float dz = LightRegistry.getDirZ(i);
            float cosOuter = LightRegistry.getCosOuter(i);
            float coneTheta = (float) Math.acos(MathHelper.clamp(cosOuter, -1f, 1f));
            float dlen = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean cone = dlen > 1e-4f;
            float ndx = cone ? dx / dlen : 0f;
            float ndy = cone ? dy / dlen : 0f;
            float ndz = cone ? dz / dlen : 0f;

            if (ShadowClipTelemetry.ENABLED)
            {
                ShadowClipTelemetry.beginScan(id, true);
            }
            int entInRange = castsShadows ? scanInRange(lx, ly, lz, range, ndx, ndy, ndz, coneTheta, cone) : 0;
            List<BlockShadowEntry> blocks = castsShadows && (!behind || entInRange == 0)
                ? collectBlocks(id, world, lx, ly, lz, range) : Collections.emptyList();
            if (entInRange == 0 && blocks.isEmpty())
            {
                continue;
            }

            int rank = spotRank++;
            int prevTile = ownedPrevTile(spotTileOwner, id);
            int lastTier = prevTile >= 0 ? tierForIndex(prevTile, SPOT_TIER_END) : TIER_NONE;
            int desired = desiredTier(rank, lastTier, SPOT_TIER_END);
            boolean pastPool = tierForIndex(rank, SPOT_TIER_END) == TIER_NONE;
            if (pastPool && desired != TIER_NONE)
            {
                int held = (contentionHold.containsKey(id) ? contentionHold.get(id) : 0) + 1;
                if (held <= holdCap(id))
                {
                    contentionHold.put(id, held);
                }
                else
                {
                    desired = TIER_NONE;
                }
            }
            if (behind)
            {
                behindSpots++;
                if (prevTile >= 0 && desired != TIER_NONE && desired <= lastTier)
                {
                    spotTileActive[prevTile] = frameIndex;
                }
                continue;
            }
            int myTile;
            if (desired == TIER_NONE)
            {
                myTile = acquireSpareTile(spotTileOwner, spotTileActive, id, SPOT_TIER_END, SPOT_TIER_END);
                if (myTile < 0)
                {
                    continue;
                }
            }
            else
            {
                myTile = acquireTileTiered(spotTileOwner, spotTileActive, id, desired, SPOT_TIER_END, SPOT_TIER_END);
                if (myTile < 0)
                {
                    if (prevTile >= 0)
                    {
                        int held = (contentionHold.containsKey(id) ? contentionHold.get(id) : 0) + 1;
                        if (held <= holdCap(id))
                        {
                            contentionHold.put(id, held);
                            LightRegistry.setShadowTile(i, prevTile);
                            spotTileActive[prevTile] = frameIndex;
                        }
                    }
                    continue;
                }
                if (!pastPool)
                {
                    contentionHold.remove(id);
                }
            }
            long sig = lightGeomSig(lx, ly, lz, dx, dy, dz, range, cosOuter, castsShadows) + staticOccSigScratch;
            sig ^= staticInRangeScratch * STATIC_COUNT_MIX;
            boolean dyn = dynamicInRangeScratch;
            boolean hasStatic = staticInRangeScratch > 0 || !blocks.isEmpty();
            float outerDeg = (float) Math.toDegrees(coneTheta * 2.0);
            LightRegistry.setShadowTile(i, myTile);

            if (!cache)
            {
                if (PROFILE)
                {
                    profSpotBakes++;
                }
                probeCount(SPOT_BAKE_KEY[tierForIndex(myTile, SPOT_TIER_END)], 1);
                ShadowRenderer.beginSpot(myTile, lxD, lyD, lzD, dx, dy, dz, range, outerDeg, false, true);
                if (entInRange > 0)
                {
                    renderInRangeCone(CASTERS_ALL, tickDelta);
                }
                if (!blocks.isEmpty())
                {
                    ShadowRenderer.renderBlocksDepth(id, blocks);
                }
                ShadowRenderer.endPass();
                SpotShadowPyramid.markDirty(myTile);
                SpotShadowEvsm.markDirty(myTile, range);
                lastDynRect.remove(id);
                rememberLive(id, sig, myTile, blocks, dyn);
                releaseOldTile(spotTileOwner, id, prevTile, myTile);
                continue;
            }

            if (!dyn && !wasDynamic.contains(id))
            {
                boolean dirty = !lastTile.containsKey(id)
                    || lastSig.get(id) != sig
                    || lastBlocks.get(id) != blocks
                    || lastTile.get(id) != myTile;
                if (dirty)
                {
                    boolean mustBake = !lastTile.containsKey(id) || lastTile.get(id) != myTile;
                    if (allowStaticBake(mustBake ? BAKE_MANDATORY : BAKE_DEFERRABLE))
                    {
                        if (PROFILE)
                        {
                            profSpotBakes++;
                        }
                        probeCount(SPOT_BAKE_KEY[tierForIndex(myTile, SPOT_TIER_END)], 1);
                        ShadowRenderer.beginSpot(myTile, lxD, lyD, lzD, dx, dy, dz, range, outerDeg, false, true);
                        if (staticInRangeScratch > 0)
                        {
                            renderInRangeCone(CASTERS_STATIC, tickDelta);
                        }
                        if (!blocks.isEmpty())
                        {
                            ShadowRenderer.renderBlocksDepth(id, blocks);
                        }
                        ShadowRenderer.endPass();
                        SpotShadowPyramid.markDirty(myTile);
                        SpotShadowEvsm.markDirty(myTile, range);
                        rememberLive(id, sig, myTile, blocks, false);
                        releaseOldTile(spotTileOwner, id, prevTile, myTile);
                    }
                    else if (mustBake)
                    {
                        if (prevTile >= 0 && prevTile != myTile)
                        {
                            LightRegistry.setShadowTile(i, prevTile);
                            spotTileActive[prevTile] = frameIndex;
                            spotTileOwner[myTile] = NO_OWNER;
                        }
                        else
                        {
                            LightRegistry.setShadowPending(i);
                        }
                    }
                }
                else
                {
                    rememberLive(id, sig, myTile, blocks, false);
                }
                continue;
            }

            long overlayPolicy = overlayPolicy(lxD, lyD, lzD);
            if (dyn && !NO_OVERLAY_REUSE && SpotShadowPyramid.readyForReuse() && SpotShadowEvsm.readyForReuse()
                && staticBaseCurrent(id, sig, myTile, blocks, hasStatic)
                && spotOverlays.reusable(id, myTile, sig, blocks, overlayPolicy, overlayMembers))
            {
                probeCount("sp.reuse", 1);
                continue;
            }
            long overlayFailures = ShadowRenderer.casterFailures();

            long filterRect = ShadowRect.FULL;
            if (hasStatic)
            {
                boolean staticStale = !lastStaticTile.containsKey(id)
                    || lastStaticSig.get(id) != sig
                    || lastStaticBlocks.get(id) != blocks
                    || lastStaticTile.get(id) != myTile;
                boolean staticMustBake = !dyn
                    || !lastStaticTile.containsKey(id)
                    || lastStaticTile.get(id) != myTile;
                boolean bakedStatic = false;
                if (staticStale && allowStaticBake(staticMustBake ? BAKE_FORCED : BAKE_DEFERRABLE))
                {
                    bakedStatic = true;
                    if (PROFILE)
                    {
                        profSpotBakes++;
                    }
                    probeCount(SPOT_BAKE_KEY[tierForIndex(myTile, SPOT_TIER_END)], 1);
                    ShadowRenderer.beginSpot(myTile, lxD, lyD, lzD, dx, dy, dz, range, outerDeg, true, true);
                    if (staticInRangeScratch > 0)
                    {
                        renderInRangeCone(CASTERS_STATIC, tickDelta);
                    }
                    if (!blocks.isEmpty())
                    {
                        ShadowRenderer.renderBlocksDepth(id, blocks);
                    }
                    ShadowRenderer.endPass();
                    lastStaticSig.put(id, sig);
                    lastStaticTile.put(id, myTile);
                    lastStaticBlocks.put(id, blocks);
                    releaseOldTile(spotTileOwner, id, prevTile, myTile);
                }

                int ts = SpotlightDepthAtlas.tileSizePx(myTile);
                long dynRect = ShadowRect.FULL;
                if (!NO_PARTIAL && ShadowEngine.config().shadowPartialTile() && dyn && !bakedStatic)
                {
                    dynRect = computeSpotDynRect(lx, ly, lz, lxD, lyD, lzD,
                        ndx, ndy, ndz, cone, range, outerDeg, ts, id);
                }
                long copyRect = (bakedStatic || PARTIAL_FULL_FILTERS) ? ShadowRect.FULL
                    : ShadowRect.union(dynRect, lastDynRect.containsKey(id) ? lastDynRect.get(id) : ShadowRect.FULL);
                if (copyRect != ShadowRect.FULL && ShadowRect.coversMost(copyRect, ts, COVERS_MOST_NUM, COVERS_MOST_DEN))
                {
                    copyRect = ShadowRect.FULL;
                }
                probeDetailedSection("bake-spot-copy");
                if (copyRect == ShadowRect.FULL)
                {
                    SpotlightDepthAtlas.copyStaticToLive(myTile);
                }
                else
                {
                    SpotlightDepthAtlas.copyStaticToLiveRect(myTile,
                        ShadowRect.x0(copyRect), ShadowRect.y0(copyRect),
                        ShadowRect.x1(copyRect) - ShadowRect.x0(copyRect),
                        ShadowRect.y1(copyRect) - ShadowRect.y0(copyRect));
                    probeCount("sp.rect", 1);
                }
                probeCount("sp.copy", 1);
                probeDetailedSection("bake-spot");
                if (dyn)
                {
                    if (PROFILE)
                    {
                        profSpotOverlays++;
                    }
                    probeCount("sp.dyn", 1);
                    ShadowRenderer.beginSpot(myTile, lxD, lyD, lzD, dx, dy, dz, range, outerDeg, false, false);
                    if (dynRect != ShadowRect.FULL)
                    {
                        ShadowRenderer.restrictScissorSpot(myTile,
                            ShadowRect.x0(dynRect), ShadowRect.y0(dynRect),
                            ShadowRect.x1(dynRect) - ShadowRect.x0(dynRect),
                            ShadowRect.y1(dynRect) - ShadowRect.y0(dynRect));
                        if (DYNRECT_DEBUG)
                        {
                            ShadowRenderer.debugFillScissoredDepth();
                        }
                    }
                    renderInRangeCone(CASTERS_DYNAMIC, tickDelta);
                    ShadowRenderer.endPass();
                    lastDynRect.put(id, dynRect);
                }
                else
                {
                    lastDynRect.remove(id);
                }
                filterRect = copyRect;
            }
            else
            {
                if (PROFILE && dyn)
                {
                    profSpotOverlays++;
                }
                probeCount("sp.clear", 1);
                if (dyn)
                {
                    probeCount("sp.dyn", 1);
                }
                ShadowRenderer.beginSpot(myTile, lxD, lyD, lzD, dx, dy, dz, range, outerDeg, false, true);
                if (dyn)
                {
                    renderInRangeCone(CASTERS_DYNAMIC, tickDelta);
                }
                ShadowRenderer.endPass();
                lastDynRect.remove(id);
                releaseOldTile(spotTileOwner, id, prevTile, myTile);
            }
            spotOverlays.completed(id, myTile, sig, blocks, overlayPolicy, overlayMembers,
                dyn && !NO_OVERLAY_REUSE && ShadowRenderer.casterFailures() == overlayFailures
                    && staticBaseCurrent(id, sig, myTile, blocks, hasStatic));
            if (filterRect == ShadowRect.FULL)
            {
                SpotShadowPyramid.markDirty(myTile);
                SpotShadowEvsm.markDirty(myTile, range);
            }
            else
            {
                SpotShadowPyramid.markDirtyRect(myTile, filterRect);
                SpotShadowEvsm.markDirtyRect(myTile, filterRect, range);
            }

            if (dyn)
            {
                wasDynamic.add(id);
                lastTile.put(id, myTile);
            }
            else
            {
                rememberLive(id, sig, myTile, blocks, false);
            }
        }

        probeSection("bake-spot-pyr");
        SpotShadowPyramid.flushDirty();
        probeSection("bake-spot-evsm");
        SpotShadowEvsm.flushDirty();
        probeSection("bake-point");

        mandatoryBakeBudget = budget <= 0 ? Integer.MAX_VALUE : Math.max(1, budget);

        int pointRank = 0;
        int behindPoints = 0;
        for (int k = 0; k < n; k++)
        {
            int i = LightRegistry.orderedIndex(k);
            if (LightRegistry.getType(i) != 0)
            {
                continue;
            }

            float lx = LightRegistry.getX(i);
            float ly = LightRegistry.getY(i);
            float lz = LightRegistry.getZ(i);
            double lxD = LightRegistry.getXd(i), lyD = LightRegistry.getYd(i), lzD = LightRegistry.getZd(i);
            float radius = LightRegistry.getRange(i);
            if (radius < 1e-3f)
            {
                continue;
            }
            boolean behind = haveFwd && (lx - camX) * fwdX + (ly - camY) * fwdY + (lz - camZ) * fwdZ < -radius;
            boolean castsShadows = LightRegistry.getShadows(i);
            long id = LightRegistry.getId(i);

            if (ShadowClipTelemetry.ENABLED)
            {
                ShadowClipTelemetry.beginScan(id, false);
            }
            int entInRange = castsShadows ? scanInRange(lx, ly, lz, radius, 0f, 0f, 0f, 0f, false) : 0;
            List<BlockShadowEntry> blocks = castsShadows && (!behind || entInRange == 0)
                ? collectBlocks(id, world, lx, ly, lz, radius) : Collections.emptyList();
            if (entInRange == 0 && blocks.isEmpty())
            {
                continue;
            }

            int rank = pointRank++;
            int prevTile = ownedPrevTile(pointSlotOwner, id);
            int lastTier = prevTile >= 0 ? tierForIndex(prevTile, POINT_TIER_END) : TIER_NONE;
            int desired = desiredTier(rank, lastTier, POINT_TIER_END);
            boolean pastPool = tierForIndex(rank, POINT_TIER_END) == TIER_NONE;
            if (pastPool && desired != TIER_NONE)
            {
                int held = (contentionHold.containsKey(id) ? contentionHold.get(id) : 0) + 1;
                if (held <= holdCap(id))
                {
                    contentionHold.put(id, held);
                }
                else
                {
                    desired = TIER_NONE;
                }
            }
            if (behind)
            {
                behindPoints++;
                if (prevTile >= 0 && desired != TIER_NONE && desired <= lastTier)
                {
                    pointSlotActive[prevTile] = frameIndex;
                }
                continue;
            }
            int myBlock;
            if (desired == TIER_NONE)
            {
                myBlock = acquireSpareTile(pointSlotOwner, pointSlotActive, id, POINT_TIER_END, POINT_TIER_CAP);
                if (myBlock < 0)
                {
                    continue;
                }
            }
            else
            {
                myBlock = acquireTileTiered(pointSlotOwner, pointSlotActive, id, desired, POINT_TIER_END, POINT_TIER_CAP);
                if (myBlock < 0)
                {
                    if (prevTile >= 0)
                    {
                        int held = (contentionHold.containsKey(id) ? contentionHold.get(id) : 0) + 1;
                        if (held <= holdCap(id))
                        {
                            contentionHold.put(id, held);
                            LightRegistry.setShadowTile(i, prevTile);
                            pointSlotActive[prevTile] = frameIndex;
                        }
                    }
                    continue;
                }
                if (!pastPool)
                {
                    contentionHold.remove(id);
                }
            }
            long sig = lightGeomSig(lx, ly, lz, 0f, 0f, 0f, radius, 1f, castsShadows) + staticOccSigScratch;
            sig ^= staticInRangeScratch * STATIC_COUNT_MIX;
            boolean dyn = dynamicInRangeScratch;
            boolean hasStatic = staticInRangeScratch > 0 || !blocks.isEmpty();
            LightRegistry.setShadowTile(i, myBlock);

            if (!cache)
            {
                if (PROFILE)
                {
                    profPointBakes++;
                }
                probeCount(POINT_BAKE_KEY[tierForIndex(myBlock, POINT_TIER_END)], 1);
                for (int face = 0; face < 6; face++)
                {
                    ShadowRenderer.beginPointFace(myBlock, face, lxD, lyD, lzD, radius, false, true);
                    if (entInRange > 0)
                    {
                        renderInRangeFace(face, CASTERS_ALL, tickDelta);
                    }
                    if (!blocks.isEmpty())
                    {
                        ShadowRenderer.renderBlocksDepth(id, blocks);
                    }
                    ShadowRenderer.endPass();
                }
                PointShadowPyramid.markDirty(myBlock);
                PointShadowEvsm.markDirty(myBlock, radius);
                rememberLive(id, sig, myBlock, blocks, dyn);
                releaseOldTile(pointSlotOwner, id, prevTile, myBlock);
                continue;
            }

            if (!dyn && !wasDynamic.contains(id))
            {
                boolean dirty = !lastTile.containsKey(id)
                    || lastSig.get(id) != sig
                    || lastBlocks.get(id) != blocks
                    || lastTile.get(id) != myBlock;
                if (dirty)
                {
                    boolean mustBake = !lastTile.containsKey(id) || lastTile.get(id) != myBlock;
                    if (allowStaticBake(mustBake ? BAKE_MANDATORY : BAKE_DEFERRABLE))
                    {
                        if (PROFILE)
                        {
                            profPointBakes++;
                        }
                        probeCount(POINT_BAKE_KEY[tierForIndex(myBlock, POINT_TIER_END)], 1);
                        for (int face = 0; face < 6; face++)
                        {
                            ShadowRenderer.beginPointFace(myBlock, face, lxD, lyD, lzD, radius, false, true);
                            if (staticInRangeScratch > 0)
                            {
                                renderInRangeFace(face, CASTERS_STATIC, tickDelta);
                            }
                            if (!blocks.isEmpty())
                            {
                                ShadowRenderer.renderBlocksDepth(id, blocks);
                            }
                            ShadowRenderer.endPass();
                        }
                        PointShadowPyramid.markDirty(myBlock);
                        PointShadowEvsm.markDirty(myBlock, radius);
                        rememberLive(id, sig, myBlock, blocks, false);
                        releaseOldTile(pointSlotOwner, id, prevTile, myBlock);
                    }
                    else if (mustBake)
                    {
                        if (prevTile >= 0 && prevTile != myBlock)
                        {
                            LightRegistry.setShadowTile(i, prevTile);
                            pointSlotActive[prevTile] = frameIndex;
                            pointSlotOwner[myBlock] = NO_OWNER;
                        }
                        else
                        {
                            LightRegistry.setShadowPending(i);
                        }
                    }
                }
                else
                {
                    rememberLive(id, sig, myBlock, blocks, false);
                }
                continue;
            }

            long overlayPolicy = overlayPolicy(lxD, lyD, lzD);
            int overlayTier = tierForIndex(myBlock, POINT_TIER_END);
            int overlayLocal = myBlock - PointDepthAtlas.tierStartBlock(overlayTier);
            if (dyn && !NO_OVERLAY_REUSE && PointShadowPyramid.readyForReuse(overlayTier, overlayLocal)
                && PointShadowEvsm.readyForReuse(overlayTier, overlayLocal)
                && staticBaseCurrent(id, sig, myBlock, blocks, hasStatic)
                && pointOverlays.reusable(id, myBlock, sig, blocks, overlayPolicy, overlayMembers))
            {
                probeCount("pt.reuse", 1);
                continue;
            }
            long overlayFailures = ShadowRenderer.casterFailures();

            if (hasStatic)
            {
                boolean staticStale = !lastStaticTile.containsKey(id)
                    || lastStaticSig.get(id) != sig
                    || lastStaticBlocks.get(id) != blocks
                    || lastStaticTile.get(id) != myBlock;
                boolean staticMustBake = !dyn
                    || !lastStaticTile.containsKey(id)
                    || lastStaticTile.get(id) != myBlock;
                boolean bakedStatic = false;
                if (staticStale && allowStaticBake(staticMustBake ? BAKE_FORCED : BAKE_DEFERRABLE))
                {
                    bakedStatic = true;
                    if (PROFILE)
                    {
                        profPointBakes++;
                    }
                    probeCount(POINT_BAKE_KEY[tierForIndex(myBlock, POINT_TIER_END)], 1);
                    for (int face = 0; face < 6; face++)
                    {
                        ShadowRenderer.beginPointFace(myBlock, face, lxD, lyD, lzD, radius, true, true);
                        if (staticInRangeScratch > 0)
                        {
                            renderInRangeFace(face, CASTERS_STATIC, tickDelta);
                        }
                        if (!blocks.isEmpty())
                        {
                            ShadowRenderer.renderBlocksDepth(id, blocks);
                        }
                        ShadowRenderer.endPass();
                    }
                    lastStaticSig.put(id, sig);
                    lastStaticTile.put(id, myBlock);
                    lastStaticBlocks.put(id, blocks);
                    releaseOldTile(pointSlotOwner, id, prevTile, myBlock);
                }

                int dynNow = dynFaceMaskScratch;
                probeDetailedSection("bake-point-copy");
                if (bakedStatic)
                {
                    PointDepthAtlas.copyStaticToLive(myBlock);
                    probeCount("pt.copy.f", 6);
                }
                else
                {
                    int copyMask = dynNow | lastFaceDynamic.get(id);
                    probeCount("pt.copy.f", Integer.bitCount(copyMask));
                    for (int face = 0; face < 6; face++)
                    {
                        if ((copyMask & (1 << face)) != 0)
                        {
                            PointDepthAtlas.copyStaticFaceToLive(myBlock, face);
                        }
                    }
                }

                probeDetailedSection("bake-point");
                if (dyn)
                {
                    if (PROFILE)
                    {
                        profPointOverlays++;
                    }
                    probeCount("pt.dyn.f", Integer.bitCount(dynNow));
                    for (int face = 0; face < 6; face++)
                    {
                        if ((dynNow & (1 << face)) == 0)
                        {
                            continue;
                        }
                        ShadowRenderer.beginPointFace(myBlock, face, lxD, lyD, lzD, radius, false, false);
                        renderInRangeFace(face, CASTERS_DYNAMIC, tickDelta);
                        ShadowRenderer.endPass();
                    }
                }
                lastFaceDynamic.put(id, dynNow);
            }
            else
            {
                if (PROFILE && dyn)
                {
                    profPointOverlays++;
                }
                probeCount("pt.clear.f", 6);
                if (dyn)
                {
                    probeCount("pt.dyn.f", Integer.bitCount(dynFaceMaskScratch));
                }
                for (int face = 0; face < 6; face++)
                {
                    ShadowRenderer.beginPointFace(myBlock, face, lxD, lyD, lzD, radius, false, true);
                    if (dyn)
                    {
                        renderInRangeFace(face, CASTERS_DYNAMIC, tickDelta);
                    }
                    ShadowRenderer.endPass();
                }
                releaseOldTile(pointSlotOwner, id, prevTile, myBlock);
            }
            pointOverlays.completed(id, myBlock, sig, blocks, overlayPolicy, overlayMembers,
                dyn && !NO_OVERLAY_REUSE && ShadowRenderer.casterFailures() == overlayFailures
                    && staticBaseCurrent(id, sig, myBlock, blocks, hasStatic));
            PointShadowPyramid.markDirty(myBlock);
            PointShadowEvsm.markDirty(myBlock, radius);

            if (dyn)
            {
                wasDynamic.add(id);
                lastTile.put(id, myBlock);
            }
            else
            {
                rememberLive(id, sig, myBlock, blocks, false);
            }
        }

        probeSection("bake-point-pyr");
        PointShadowPyramid.flushDirty();
        probeSection("bake-point-evsm");
        PointShadowEvsm.flushDirty();
        probeSection("bake-tail");

        if (PROFILE)
        {
            profSpotDemand = Math.max(profSpotDemand, spotRank);
            profPointDemand = Math.max(profPointDemand, pointRank);
            profSpotBehind = Math.max(profSpotBehind, behindSpots);
            profPointBehind = Math.max(profPointBehind, behindPoints);
        }

        ownerIdScratch.clear();
        for (int t = 0; t < spotTileOwner.length; t++)
        {
            if (spotTileOwner[t] != NO_OWNER)
            {
                ownerIdScratch.add(spotTileOwner[t]);
            }
        }
        for (int t = 0; t < pointSlotOwner.length; t++)
        {
            if (pointSlotOwner[t] != NO_OWNER)
            {
                ownerIdScratch.add(pointSlotOwner[t]);
            }
        }
        retainDirtyState(ownerIdScratch);

        liveIds.clear();
        if (ShadowEngine.config().shadowBlocks())
        {
            for (int i = 0; i < n; i++)
            {
                liveIds.add(LightRegistry.getId(i));
            }
        }
        BlockShadowCache.retainOnly(liveIds);
        ShadowRenderer.retainBlockVbos(liveIds);
    }

    private static int acquireTile(long[] owner, int[] active, long id, int from, int to, int capTo)
    {
        int free = -1;
        int stale = -1;
        int staleAge = Integer.MAX_VALUE;
        for (int t = from; t < to; t++)
        {
            if (owner[t] == id)
            {
                active[t] = frameIndex;
                return t;
            }
            if (t >= capTo)
            {
                continue;
            }
            if (owner[t] == NO_OWNER)
            {
                if (free < 0)
                {
                    free = t;
                }
            }
            else if (frameIndex - active[t] >= STALE_FRAMES && active[t] < staleAge)
            {
                stale = t;
                staleAge = active[t];
            }
        }

        int take = free >= 0 ? free : stale;
        if (take < 0)
        {
            return -1;
        }
        if (free < 0)
        {
            purgeDirtyState(owner[take]);
        }
        owner[take] = id;
        active[take] = frameIndex;
        return take;
    }

    static int ownedPointBlocks(int t)
    {
        int start = PointDepthAtlas.tierStartBlock(t);
        for (int b = POINT_TIER_END[t] - 1; b >= start; b--)
        {
            if (pointSlotOwner[b] != NO_OWNER)
            {
                return b - start + 1;
            }
        }
        return 0;
    }

    private static int tierForIndex(int index, int[] tierEnd)
    {
        for (int t = 0; t < tierEnd.length; t++)
        {
            if (index < tierEnd[t])
            {
                return t;
            }
        }
        return TIER_NONE;
    }

    private static int ownedPrevTile(long[] owner, long id)
    {
        int p = ownedTileFrom(lastTile, owner, id);
        return p >= 0 ? p : ownedTileFrom(lastStaticTile, owner, id);
    }

    private static int ownedTileFrom(Long2IntOpenHashMap map, long[] owner, long id)
    {
        if (!map.containsKey(id))
        {
            return -1;
        }
        int p = map.get(id);
        return p >= 0 && p < owner.length && owner[p] == id ? p : -1;
    }

    private static int desiredTier(int rank, int lastTier, int[] tierEnd)
    {
        int raw = tierForIndex(rank, tierEnd);
        if (lastTier == TIER_NONE || raw <= lastTier)
        {
            return raw;
        }
        return rank >= tierEnd[lastTier] + DEMOTE_MARGIN ? raw : lastTier;
    }

    private static int acquireTileTiered(long[] owner, int[] active, long id, int desired, int[] tierEnd, int[] tierCap)
    {
        for (int t = desired; t < tierEnd.length; t++)
        {
            int tile = acquireTile(owner, active, id, t == 0 ? 0 : tierEnd[t - 1], tierEnd[t], tierCap[t]);
            if (tile >= 0)
            {
                return tile;
            }
        }
        return -1;
    }

    private static int acquireSpareTile(long[] owner, int[] active, long id, int[] tierEnd, int[] tierCap)
    {
        int last = tierEnd[tierEnd.length - 1];
        for (int t = 0; t < last; t++)
        {
            if (owner[t] == id)
            {
                active[t] = frameIndex - 1;
                return t;
            }
        }
        int free = -1;
        int dead = -1;
        int deadAge = Integer.MAX_VALUE;
        for (int tier = tierEnd.length - 1; tier >= 0; tier--)
        {
            int from = tier == 0 ? 0 : tierEnd[tier - 1];
            int to = Math.min(tierEnd[tier], tierCap[tier]);
            for (int t = from; t < to; t++)
            {
                if (owner[t] == NO_OWNER)
                {
                    if (free < 0)
                    {
                        free = t;
                    }
                }
                else if (frameIndex - active[t] > STALE_FRAMES && active[t] < deadAge)
                {
                    dead = t;
                    deadAge = active[t];
                }
            }
        }
        int take = free >= 0 ? free : dead;
        if (take < 0)
        {
            return -1;
        }
        if (free < 0)
        {
            purgeDirtyState(owner[take]);
        }
        owner[take] = id;
        active[take] = frameIndex - 1;
        return take;
    }

    private static void releaseOldTile(long[] owner, long id, int prevTile, int myTile)
    {
        for (int t = 0; t < owner.length; t++)
        {
            if (owner[t] == id && t != myTile)
            {
                owner[t] = NO_OWNER;
                if (lastStaticTile.containsKey(id) && lastStaticTile.get(id) == t)
                {
                    lastStaticSig.remove(id);
                    lastStaticTile.remove(id);
                    lastStaticBlocks.remove(id);
                }
            }
        }
    }

    private static final int BAKE_DEFERRABLE = 0;
    private static final int BAKE_MANDATORY = 1;
    private static final int BAKE_FORCED = 2;

    private static boolean allowStaticBake(int kind)
    {
        if (kind == BAKE_MANDATORY && mandatoryBakeBudget <= 0)
        {
            return false;
        }
        if (kind == BAKE_DEFERRABLE && staticBakeBudget <= 0)
        {
            return false;
        }
        staticBakeBudget--;
        if (kind != BAKE_DEFERRABLE)
        {
            mandatoryBakeBudget--;
        }
        return true;
    }

    private static void purgeDirtyState(long id)
    {
        spotOverlays.forget(id);
        pointOverlays.forget(id);
        lastSig.remove(id);
        lastTile.remove(id);
        lastBlocks.remove(id);
        lastStaticSig.remove(id);
        lastStaticTile.remove(id);
        lastStaticBlocks.remove(id);
        lastFaceDynamic.remove(id);
        lastDynRect.remove(id);
        wasDynamic.remove(id);
        contentionHold.remove(id);
    }

    private static void resetTileState()
    {
        spotOverlays.clear();
        pointOverlays.clear();
        overlayMembers.clear();
        Arrays.fill(occ, null);
        Arrays.fill(oRevision, null);
        Arrays.fill(spotMembersBySlot, null);
        Arrays.fill(spotTileOwner, NO_OWNER);
        Arrays.fill(pointSlotOwner, NO_OWNER);
        lastSig.clear();
        lastTile.clear();
        lastBlocks.clear();
        lastStaticSig.clear();
        lastStaticTile.clear();
        lastStaticBlocks.clear();
        lastFaceDynamic.clear();
        lastDynRect.clear();
        wasDynamic.clear();
        contentionHold.clear();
    }

    public static void onShadersDisabled()
    {
        resetTileState();
        liveIds.clear();
        BlockShadowCache.retainOnly(liveIds);
        ShadowRenderer.retainBlockVbos(liveIds);
        SpotlightDepthAtlas.delete();
        PointDepthAtlas.delete();
    }

    private static void rememberLive(long id, long sig, int tile, List<BlockShadowEntry> blocks, boolean dyn)
    {
        lastSig.put(id, sig);
        lastTile.put(id, tile);
        lastBlocks.put(id, blocks);
        if (dyn)
        {
            wasDynamic.add(id);
        }
        else
        {
            wasDynamic.remove(id);
        }
    }

    private static void profRecordFrame(long nanos)
    {
        profNanos += nanos;
        if (nanos > profMaxNanos)
        {
            profMaxNanos = nanos;
        }
        profFrames++;

        long now = System.nanoTime();
        if (profWindowStart == 0L)
        {
            profWindowStart = now;
            return;
        }
        if (now - profWindowStart < 1_000_000_000L)
        {
            return;
        }

        System.out.println(String.format(Locale.ROOT,
            "[irlite] shadows: bake avg %.2f ms, max %.2f ms | static bakes: %d spot, %d point(x6) | overlays: %d spot, %d point | demand: spot %d/%d (behind %d), point %d/%d (behind %d) | occluders %d, lights %d | %d frames",
            profNanos / 1e6 / Math.max(profFrames, 1), profMaxNanos / 1e6,
            profSpotBakes, profPointBakes, profSpotOverlays, profPointOverlays,
            profSpotDemand, SPOT_TIER_END[SPOT_TIER_END.length - 1], profSpotBehind,
            profPointDemand, POINT_TIER_END[POINT_TIER_END.length - 1], profPointBehind,
            occCount, LightRegistry.getCount(), profFrames));

        profWindowStart = now;
        profNanos = 0L;
        profMaxNanos = 0L;
        profFrames = 0;
        profSpotBakes = 0;
        profPointBakes = 0;
        profSpotOverlays = 0;
        profPointOverlays = 0;
        profSpotDemand = 0;
        profPointDemand = 0;
        profSpotBehind = 0;
        profPointBehind = 0;
    }

    private static void retainDirtyState(LongSet keep)
    {
        spotOverlays.retain(keep::contains);
        pointOverlays.retain(keep::contains);
        if (!lastSig.isEmpty())
        {
            lastSig.keySet().retainAll(keep);
        }
        if (!lastTile.isEmpty())
        {
            lastTile.keySet().retainAll(keep);
        }
        if (!lastBlocks.isEmpty())
        {
            lastBlocks.keySet().retainAll(keep);
        }
        if (!lastStaticSig.isEmpty())
        {
            lastStaticSig.keySet().retainAll(keep);
        }
        if (!lastStaticTile.isEmpty())
        {
            lastStaticTile.keySet().retainAll(keep);
        }
        if (!lastStaticBlocks.isEmpty())
        {
            lastStaticBlocks.keySet().retainAll(keep);
        }
        if (!lastFaceDynamic.isEmpty())
        {
            lastFaceDynamic.keySet().retainAll(keep);
        }
        if (!lastDynRect.isEmpty())
        {
            lastDynRect.keySet().retainAll(keep);
        }
        if (!wasDynamic.isEmpty())
        {
            wasDynamic.retainAll(keep);
        }
        if (!contentionHold.isEmpty())
        {
            contentionHold.keySet().retainAll(keep);
        }
    }

    private static List<BlockShadowEntry> collectBlocks(long id, ClientWorld world, float lx, float ly, float lz, float range)
    {
        if (!ShadowEngine.config().shadowBlocks() || world == null)
        {
            return Collections.emptyList();
        }
        return BlockShadowCache.getOrCompute(id, world, lx, ly, lz, Math.min(range, (float) ShadowEngine.config().shadowBlockRadius()));
    }

    private static long mix(long h, float v)
    {
        return (h ^ (Float.floatToRawIntBits(v) & 0xffffffffL)) * FNV_PRIME;
    }

    private static long mix64(long z)
    {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static long lightGeomSig(float lx, float ly, float lz, float dx, float dy, float dz, float range, float cosOuter, boolean shadows)
    {
        long h = FNV_OFFSET;
        h = mix(h, lx); h = mix(h, ly); h = mix(h, lz);
        h = mix(h, dx); h = mix(h, dy); h = mix(h, dz);
        h = mix(h, range); h = mix(h, cosOuter);
        h = (h ^ (shadows ? 1L : 0L)) * FNV_PRIME;
        return h;
    }

    private static int scanInRange(float lx, float ly, float lz, float reachBase,
                                   float dirX, float dirY, float dirZ, float coneTheta, boolean cone)
    {
        overlayMembers.clear(!NO_OVERLAY_REUSE && ShadowEngine.config().shadowCache());
        int sc = 0;
        int statics = 0;
        boolean dyn = false;
        long sig = 0L;
        int dynFaces = 0;
        for (int k = 0; k < occCount; k++)
        {
            float ddx = ox[k] - lx, ddy = oy[k] - ly, ddz = oz[k] - lz;
            float reach = reachBase + orad[k];
            float d2c = ddx * ddx + ddy * ddy + ddz * ddz;
            if (d2c > reach * reach)
            {
                if (ShadowClipTelemetry.ENABLED)
                {
                    float probeReach = reachBase
                        + orad[k] * ShadowClipTelemetry.PROBE_MUL + ShadowClipTelemetry.PROBE_ADD;
                    if (d2c <= probeReach * probeReach)
                    {
                        ShadowClipTelemetry.noteRangeMiss(occType[k], ox[k], oy[k], oz[k],
                            (float) Math.sqrt(d2c) - reach);
                    }
                }
                continue;
            }
            if (cone && !insideCone(dirX, dirY, dirZ, coneTheta, ddx, ddy, ddz, orad[k]))
            {
                if (ShadowClipTelemetry.ENABLED
                    && insideCone(dirX, dirY, dirZ, coneTheta, ddx, ddy, ddz,
                        orad[k] * ShadowClipTelemetry.PROBE_MUL + ShadowClipTelemetry.PROBE_ADD))
                {
                    ShadowClipTelemetry.noteConeMiss(occType[k], ox[k], oy[k], oz[k]);
                }
                continue;
            }
            if (ShadowClipTelemetry.ENABLED)
            {
                float axial = cone
                    ? ddx * dirX + ddy * dirY + ddz * dirZ
                    : Math.max(Math.abs(ddx), Math.max(Math.abs(ddy), Math.abs(ddz)));
                float overhang = axial + orad[k] - reachBase;
                if (overhang > 0f)
                {
                    ShadowClipTelemetry.noteFarCross(occType[k], ox[k], oy[k], oz[k], overhang);
                }
            }
            int faceMask = 0;
            if (!cone)
            {
                float kr = orad[k] * SQRT2;
                for (int face = 0; face < 6; face++)
                {
                    if (sphereTouchesFace(face, ddx, ddy, ddz, kr))
                    {
                        faceMask |= 1 << face;
                    }
                }
                if (ShadowClipTelemetry.ENABLED)
                {
                    float pkr = (orad[k] * ShadowClipTelemetry.PROBE_MUL
                        + ShadowClipTelemetry.PROBE_ADD) * SQRT2;
                    int probeMask = 0;
                    for (int face = 0; face < 6; face++)
                    {
                        if (sphereTouchesFace(face, ddx, ddy, ddz, pkr))
                        {
                            probeMask |= 1 << face;
                        }
                    }
                    int missingFaces = probeMask & ~faceMask;
                    if (missingFaces != 0)
                    {
                        ShadowClipTelemetry.noteFaceMiss(occType[k], ox[k], oy[k], oz[k],
                            missingFaces);
                    }
                }
            }
            shortIdx[sc] = k;
            shortFaceMask[sc] = faceMask;
            sc++;
            if (oStatic[k])
            {
                sig ^= mix64(ostatichash[k]);
                statics++;
            }
            else
            {
                dyn = true;
                dynFaces |= faceMask;
                if (cone)
                {
                    overlayMembers.addSpot(spotMembersBySlot, k, occ[k], occType[k], oRevision[k],
                        ox[k], oy[k], oz[k], orad[k], orh[k], ohv[k]);
                }
                else
                {
                    overlayMembers.add(occ[k], occType[k], oRevision[k],
                        ox[k], oy[k], oz[k], orad[k], orh[k], ohv[k], faceMask);
                }
            }
        }
        shortCount = sc;
        dynFaceMaskScratch = dynFaces;
        dynamicInRangeScratch = dyn;
        staticOccSigScratch = sig;
        staticInRangeScratch = statics;
        return sc;
    }

    private static final int CASTERS_ALL = 0;
    private static final int CASTERS_STATIC = 1;
    private static final int CASTERS_DYNAMIC = 2;

    private static boolean casterMatches(int filter, boolean isStatic)
    {
        if (filter == CASTERS_STATIC)
        {
            return isStatic;
        }
        if (filter == CASTERS_DYNAMIC)
        {
            return !isStatic;
        }
        return true;
    }

    private static void renderInRangeCone(int filter, float tickDelta)
    {
        ShadowRenderer.beginCasterBatch();
        for (int s = 0; s < shortCount; s++)
        {
            int k = shortIdx[s];
            if (!casterMatches(filter, oStatic[k]))
            {
                continue;
            }
            ShadowRenderer.emitCaster(ShadowEngine.source(), occ[k], occType[k], tickDelta);
        }
        ShadowRenderer.endCasterBatch();
    }

    private static void renderInRangeFace(int face, int filter, float tickDelta)
    {
        int bit = 1 << face;
        ShadowRenderer.beginCasterBatch();
        for (int s = 0; s < shortCount; s++)
        {
            if ((shortFaceMask[s] & bit) == 0)
            {
                continue;
            }
            int k = shortIdx[s];
            if (!casterMatches(filter, oStatic[k]))
            {
                continue;
            }
            ShadowRenderer.emitCaster(ShadowEngine.source(), occ[k], occType[k], tickDelta);
        }
        ShadowRenderer.endCasterBatch();
    }

    private static long computeSpotDynRect(float lx, float ly, float lz,
                                           double lxD, double lyD, double lzD,
                                           float ndx, float ndy, float ndz, boolean validDir,
                                           float range, float outerDeg, int ts, long id)
    {
        if (!validDir)
        {
            return ShadowRect.FULL;
        }
        if (Math.abs(lx) > 8_388_608f || Math.abs(ly) > 8_388_608f || Math.abs(lz) > 8_388_608f)
        {
            return ShadowRect.FULL;
        }
        int axi = Math.round(lx), ayi = Math.round(ly), azi = Math.round(lz);
        float ex = (float) (lxD - axi), ey = (float) (lyD - ayi), ez = (float) (lzD - azi);
        float fovDeg = Math.max(outerDeg, 1.0f);
        float far = Math.max(range, 0.05f + 0.1f);
        boolean zUp = Math.abs(ndy) > 0.99f;
        dynRectMatrix.identity()
            .perspective((float) Math.toRadians(fovDeg), 1.0f, 0.05f, far)
            .lookAt(ex, ey, ez, ex + ndx, ey + ndy, ez + ndz,
                    0f, zUp ? 0f : 1f, zUp ? 1f : 0f);

        float poseReach = ShadowEngine.config().shadowPoseReach();
        if (!(poseReach >= 0f))
        {
            poseReach = 1.0f;
        }
        float minU = Float.POSITIVE_INFINITY, minV = Float.POSITIVE_INFINITY;
        float maxU = Float.NEGATIVE_INFINITY, maxV = Float.NEGATIVE_INFINITY;
        boolean any = false;
        float pMinU = Float.POSITIVE_INFINITY, pMinV = Float.POSITIVE_INFINITY;
        float pMaxU = Float.NEGATIVE_INFINITY, pMaxV = Float.NEGATIVE_INFINITY;
        boolean probeBailed = false;
        for (int s = 0; s < shortCount; s++)
        {
            int k = shortIdx[s];
            if (oStatic[k])
            {
                continue;
            }
            any = true;
            float cx = ox[k] - axi, cy = oy[k] - ayi, cz = oz[k] - azi;
            float slack = Math.max(OVERLAP_MARGIN, poseReach * ohv[k]);
            float hh = orh[k] + slack;
            float hy = ohv[k] + slack;
            for (int corner = 0; corner < 8; corner++)
            {
                dynRectVec.set(
                    cx + (((corner & 1) == 0) ? -hh : hh),
                    cy + (((corner & 2) == 0) ? -hy : hy),
                    cz + (((corner & 4) == 0) ? -hh : hh),
                    1f);
                dynRectMatrix.transform(dynRectVec);
                if (dynRectVec.w < 0.05f)
                {
                    return ShadowRect.FULL;
                }
                float u = (dynRectVec.x / dynRectVec.w * 0.5f + 0.5f) * ts;
                float v = (dynRectVec.y / dynRectVec.w * 0.5f + 0.5f) * ts;
                minU = Math.min(minU, u);
                minV = Math.min(minV, v);
                maxU = Math.max(maxU, u);
                maxV = Math.max(maxV, v);
            }
            if (ShadowClipTelemetry.ENABLED && !probeBailed)
            {
                float phh = orh[k] * ShadowClipTelemetry.PROBE_MUL + ShadowClipTelemetry.PROBE_ADD + slack;
                float phy = ohv[k] * ShadowClipTelemetry.PROBE_MUL + ShadowClipTelemetry.PROBE_ADD + slack;
                for (int corner = 0; corner < 8; corner++)
                {
                    dynRectVec.set(
                        cx + (((corner & 1) == 0) ? -phh : phh),
                        cy + (((corner & 2) == 0) ? -phy : phy),
                        cz + (((corner & 4) == 0) ? -phh : phh),
                        1f);
                    dynRectMatrix.transform(dynRectVec);
                    if (dynRectVec.w < 0.05f)
                    {
                        probeBailed = true;
                        break;
                    }
                    float pu = (dynRectVec.x / dynRectVec.w * 0.5f + 0.5f) * ts;
                    float pv = (dynRectVec.y / dynRectVec.w * 0.5f + 0.5f) * ts;
                    pMinU = Math.min(pMinU, pu);
                    pMinV = Math.min(pMinV, pv);
                    pMaxU = Math.max(pMaxU, pu);
                    pMaxV = Math.max(pMaxV, pv);
                }
            }
        }
        if (!any)
        {
            return ShadowRect.FULL;
        }
        int x0 = Math.max(0, (int) Math.floor(minU) - 1);
        int y0 = Math.max(0, (int) Math.floor(minV) - 1);
        int x1 = Math.min(ts, (int) Math.ceil(maxU) + 1);
        int y1 = Math.min(ts, (int) Math.ceil(maxV) + 1);
        if (x1 <= x0 || y1 <= y0)
        {
            return ShadowRect.FULL;
        }
        long rect = ShadowRect.pack(x0, y0, x1, y1);
        if (ShadowRect.coversMost(rect, ts, COVERS_MOST_NUM, COVERS_MOST_DEN))
        {
            return ShadowRect.FULL;
        }
        if (ShadowClipTelemetry.ENABLED)
        {
            if (probeBailed)
            {
                ShadowClipTelemetry.noteRectTight(id, ts);
            }
            else
            {
                int px0 = Math.max(0, (int) Math.floor(pMinU) - 1);
                int py0 = Math.max(0, (int) Math.floor(pMinV) - 1);
                int px1 = Math.min(ts, (int) Math.ceil(pMaxU) + 1);
                int py1 = Math.min(ts, (int) Math.ceil(pMaxV) + 1);
                int escape = Math.max(Math.max(x0 - px0, px1 - x1), Math.max(y0 - py0, py1 - y1));
                if (escape > 0)
                {
                    ShadowClipTelemetry.noteRectTight(id, escape);
                }
            }
        }
        return rect;
    }

    private static final float CONE_ANGLE_MARGIN = 0.05f;
    private static final float SQRT2 = 1.4142135f;

    private static boolean insideCone(float dirX, float dirY, float dirZ, float coneTheta,
                                      float vx, float vy, float vz, float r)
    {
        float d2 = vx * vx + vy * vy + vz * vz;
        if (d2 <= r * r)
        {
            return true;
        }
        float dist = (float) Math.sqrt(d2);
        float cosPhi = (vx * dirX + vy * dirY + vz * dirZ) / dist;
        float phi = (float) Math.acos(MathHelper.clamp(cosPhi, -1f, 1f));
        float alpha = (float) Math.asin(MathHelper.clamp(r / dist, 0f, 1f));
        return phi - alpha <= coneTheta + CONE_ANGLE_MARGIN;
    }

    private static boolean sphereTouchesFace(int face, float vx, float vy, float vz, float k)
    {
        float pd, a, b;
        switch (face)
        {
            case 0:  pd =  vx; a = Math.abs(vy); b = Math.abs(vz); break;
            case 1:  pd = -vx; a = Math.abs(vy); b = Math.abs(vz); break;
            case 2:  pd =  vy; a = Math.abs(vx); b = Math.abs(vz); break;
            case 3:  pd = -vy; a = Math.abs(vx); b = Math.abs(vz); break;
            case 4:  pd =  vz; a = Math.abs(vx); b = Math.abs(vy); break;
            default: pd = -vz; a = Math.abs(vx); b = Math.abs(vy); break;
        }
        float lim = pd + k;
        return lim >= a && lim >= b;
    }

    private static final OccluderSink SINK = new OccluderSink()
    {
        @Override
        public void emitFromBox(Object caster, int type, boolean isStatic,
                                double interpX, double interpY, double interpZ,
                                Box box, float scale, long staticHash)
        {
            double ex = box.maxX - box.minX, ey = box.maxY - box.minY, ez = box.maxZ - box.minZ;
            float rad = (float) (0.5 * Math.sqrt(ex * ex + ey * ey + ez * ez) * scale) + OVERLAP_MARGIN;
            float rh = (float) (0.5 * Math.sqrt(ex * ex + ez * ez) * scale);
            float hv = (float) (0.5 * ey * scale);
            put(caster, type, isStatic, (float) interpX, (float) (interpY + ey * 0.5), (float) interpZ, rad, rh, hv, staticHash);
        }

        @Override
        public void emit(Object caster, int type, boolean isStatic,
                         float cx, float cy, float cz, float radius, long staticHash)
        {
            put(caster, type, isStatic, cx, cy, cz, radius, radius, radius, staticHash);
        }
    };

    private static void put(Object caster, int type, boolean isStatic,
                            float cx, float cy, float cz, float radius,
                            float rh, float hv, long staticHash)
    {
        float ddx = cx - occCamX, ddy = cy - occCamY, ddz = cz - occCamZ;
        float d2 = ddx * ddx + ddy * ddy + ddz * ddz;
        if (!Float.isFinite(d2) || !Float.isFinite(radius) || radius < 0f)
        {
            return;
        }
        if (!(rh >= 0f) || !(hv >= 0f))
        {
            rh = radius;
            hv = radius;
        }
        int idx;
        boolean replacedFarthest = false;
        if (occCount < MAX_OCCLUDERS)
        {
            idx = occCount++;
        }
        else
        {
            if (ShadowClipTelemetry.ENABLED)
            {
                ShadowClipTelemetry.notePoolDrop();
            }
            if (d2 >= farthestOccDist2)
            {
                return;
            }
            idx = farthestOccIdx;
            replacedFarthest = true;
        }
        occ[idx] = caster;
        occType[idx] = type;
        oStatic[idx] = isStatic;
        ox[idx] = cx;
        oy[idx] = cy;
        oz[idx] = cz;
        orad[idx] = radius;
        orh[idx] = rh;
        ohv[idx] = hv;
        ostatichash[idx] = staticHash;
        odist2[idx] = d2;

        if (!replacedFarthest)
        {
            if (d2 > farthestOccDist2)
            {
                farthestOccIdx = idx;
                farthestOccDist2 = d2;
            }
            return;
        }

        farthestOccIdx = farthestOccHeap.afterReplace();
        farthestOccDist2 = odist2[farthestOccIdx];
    }

    private static void collect(ClientWorld world, Vec3d cameraPos, float tickDelta)
    {
        occCamX = (float) cameraPos.x;
        occCamY = (float) cameraPos.y;
        occCamZ = (float) cameraPos.z;
        occCount = 0;
        farthestOccIdx = 0;
        farthestOccDist2 = Float.NEGATIVE_INFINITY;
        farthestOccHeap.reset();
        Arrays.fill(spotMembersBySlot, null);
        ShadowEngine.source().collect(world, cameraPos, tickDelta, SINK);
        for (int k = 0; k < occCount; k++)
        {
            CasterRevision revision = CasterRevision.UNKNOWN;
            if (!oStatic[k] && !NO_OVERLAY_REUSE && ShadowEngine.config().shadowCache())
            {
                try
                {
                    revision = ShadowEngine.source().revision(occ[k], occType[k], tickDelta);
                }
                catch (RuntimeException | LinkageError unavailable)
                {
                }
            }
            oRevision[k] = revision == null ? CasterRevision.UNKNOWN : revision;
            if (!oStatic[k]) probeCount(oRevision[k].known() ? "caster.known" : "caster.unknown", 1);
        }
        Arrays.fill(occ, occCount, MAX_OCCLUDERS, null);
        Arrays.fill(oRevision, occCount, MAX_OCCLUDERS, null);
    }

    private static boolean staticBaseCurrent(long id, long sig, int tile,
                                             List<BlockShadowEntry> blocks, boolean hasStatic)
    {
        return !hasStatic || (lastStaticTile.containsKey(id) && lastStaticTile.get(id) == tile
            && lastStaticSig.get(id) == sig && lastStaticBlocks.get(id) == blocks);
    }

    public static void invalidateOverlays()
    {
        spotOverlays.clear();
        pointOverlays.clear();
    }

    private static long overlayPolicy(double x, double y, double z)
    {
        long h = mix64(Double.doubleToLongBits(x));
        h = mix64(h ^ Double.doubleToLongBits(y));
        h = mix64(h ^ Double.doubleToLongBits(z));
        h = mix64(h ^ Float.floatToIntBits(ShadowEngine.config().shadowPoseReach()));
        return mix64(h ^ (ShadowEngine.config().shadowPartialTile() ? 1L : 0L));
    }
}
