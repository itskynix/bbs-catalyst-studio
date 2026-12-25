package mchorse.bbs_mod.client;

import mchorse.bbs.compat.mtr.MtrFarView;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.recap.RecapScene;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.server.network.ChunkFilter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class FilmChunks
{
    private static final int START_DISTANCE = 2;
    private static final long SEND_INTERVAL = 100L;

    private static final double CUT_DISTANCE = 16D;
    private static final float CUT_ANGLE = 25F;
    private static final int STABLE_FRAMES = 8;
    private static final long SETTLE_TIME = 800L;
    private static final long PATIENCE = 10_000L;
    private static final long SHORT_PATIENCE = 1500L;
    private static final long MESH_LIMIT = 20_000L;

    private static ClientWorld world;
    private static boolean following;
    private static ChunkSectionPos sent;
    private static long sentAt;

    private static Vec3d lastPosition;
    private static float lastYaw;
    private static float lastPitch;

    private static volatile boolean holding;
    private static boolean hold;
    private static boolean far;
    private static boolean skipped;
    private static long patience = PATIENCE;
    private static long progressAt;
    private static long loadedAt;
    private static int best;
    private static int stable;

    public static boolean isFollowing()
    {
        return following;
    }

    public static boolean isHolding()
    {
        return holding;
    }

    public static BlockPos cameraBlock()
    {
        return MinecraftClient.getInstance().gameRenderer.getCamera().getBlockPos();
    }

    public static boolean takeHold()
    {
        boolean held = hold;

        hold = false;

        return held;
    }

    public static boolean update(boolean exporting, boolean frame)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera camera = mc.gameRenderer.getCamera();

        if (mc.world != world)
        {
            world = mc.world;
            following = false;
            sent = null;
        }

        if (mc.world == null || mc.player == null || !camera.isReady())
        {
            stopWaiting();

            return true;
        }

        boolean allowed = BBSSettings.editorChunksFollowCamera.get() && !RecapScene.isActive();

        follow(mc, camera.getPos(), exporting, allowed
            && ClientNetwork.isIsBBSModOnServer()
            && BBSModClient.getCameraController().getCurrent() != null
            && BBSModClient.getFilms().getRecorder() == null);

        if (!exporting || !allowed)
        {
            stopWaiting();

            return true;
        }

        return !frame || ready(mc, camera);
    }

    private static void follow(MinecraftClient mc, Vec3d position, boolean exporting, boolean film)
    {
        if (!film)
        {
            if (following)
            {
                following = false;
                sent = null;

                ClientNetwork.sendChunkFocus(null);
            }

            return;
        }

        ChunkSectionPos section = ChunkSectionPos.from(BlockPos.ofFloored(position));

        if (!following)
        {
            ChunkPos player = mc.player.getChunkPos();

            if (Math.max(Math.abs(section.getSectionX() - player.x), Math.abs(section.getSectionZ() - player.z)) < START_DISTANCE)
            {
                return;
            }
        }

        long now = System.currentTimeMillis();

        if (section.equals(sent) || (!exporting && now - sentAt < SEND_INTERVAL))
        {
            return;
        }

        following = true;
        sent = section;
        sentAt = now;

        ClientNetwork.sendChunkFocus(position);
    }

    private static boolean ready(MinecraftClient mc, Camera camera)
    {
        Vec3d position = camera.getPos();
        boolean cut = lastPosition == null
            || lastPosition.squaredDistanceTo(position) > CUT_DISTANCE * CUT_DISTANCE
            || Math.abs(MathHelper.wrapDegrees(camera.getYaw() - lastYaw)) > CUT_ANGLE
            || Math.abs(camera.getPitch() - lastPitch) > CUT_ANGLE;

        lastPosition = position;
        lastYaw = camera.getYaw();
        lastPitch = camera.getPitch();

        long now = System.currentTimeMillis();
        int missing = countMissing(mc, position);

        if (cut)
        {
            skipped = false;
        }

        if (!holding)
        {
            if (!cut && (missing == 0 || skipped))
            {
                return true;
            }

            holding = true;
            far = cut && missing > 0;
            best = missing;
            stable = 0;
            loadedAt = 0L;
            progressAt = now;
        }

        if (settled(mc, missing, now))
        {
            holding = false;

            return true;
        }

        hold = true;

        return false;
    }

    private static boolean settled(MinecraftClient mc, int missing, long now)
    {
        if (missing > 0)
        {
            loadedAt = 0L;
            stable = 0;

            if (missing < best)
            {
                best = missing;
                progressAt = now;
            }

            if (now - progressAt > patience)
            {
                System.err.println("[BBS] " + missing + " chunks around the film camera did not load in time; the video goes on without them");
                patience = SHORT_PATIENCE;
                skipped = true;

                return true;
            }

            return false;
        }

        if (loadedAt == 0L)
        {
            loadedAt = now;

            if (far)
            {
                MtrFarView.request();
            }
        }

        stable = mc.worldRenderer.isTerrainRenderComplete() ? stable + 1 : 0;

        return (stable >= STABLE_FRAMES && (!far || now - loadedAt >= SETTLE_TIME)) || now - loadedAt > MESH_LIMIT;
    }

    private static int countMissing(MinecraftClient mc, Vec3d position)
    {
        ChunkPos center = following ? new ChunkPos(BlockPos.ofFloored(position)) : mc.player.getChunkPos();
        int distance = mc.options.getClampedViewDistance();
        ChunkFilter filter = ChunkFilter.cylindrical(center, distance);
        int missing = 0;

        for (int x = center.x - distance; x <= center.x + distance; x++)
        {
            for (int z = center.z - distance; z <= center.z + distance; z++)
            {
                if (filter.isWithinDistanceExcludingEdge(x, z) && !mc.world.getChunkManager().isChunkLoaded(x, z))
                {
                    missing += 1;
                }
            }
        }

        return missing;
    }

    private static void stopWaiting()
    {
        holding = false;
        hold = false;
        skipped = false;
        patience = PATIENCE;
        lastPosition = null;
    }
}
