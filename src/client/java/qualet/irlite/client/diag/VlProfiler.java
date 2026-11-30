package qualet.irlite.client.diag;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.opengl.GL33C;

public final class VlProfiler
{
    private static volatile boolean enabled = Boolean.getBoolean("irlite.profileVl");

    private static volatile Boolean pendingEnabled;

    public static boolean isEnabled()
    {
        return enabled;
    }

    public static boolean isEnabledOrPending()
    {
        Boolean pending = pendingEnabled;

        return pending != null ? pending : enabled;
    }

    public static void toggle()
    {
        pendingEnabled = !isEnabledOrPending();
    }

    public static final String PASS_BAKE = "bake-head";

    private static final String BAKE_PREFIX = "bake-";

    public static final String PASS_VL = "deferred2";

    private static final int POOL_LIMIT = 4096;
    private static final boolean DETAILED = Boolean.getBoolean("irlite.profileShadowDetail");
    private static final boolean SWEEP = Boolean.getBoolean("irlite.profileVlSweep");
    private static final long WINDOW_NS = 1_000_000_000L;

    private static final int STUCK_FRAMES = 120;

    private static final Map<Object, String> PASS_NAMES = new WeakHashMap<>();

    private static final ArrayDeque<Integer> freeQueries = new ArrayDeque<>();
    private static int allocatedQueries;

    private static final ArrayDeque<Pending> pending = new ArrayDeque<>();

    private static int activeQuery = -1;
    private static String activePass;
    private static long frameNo;
    private static int droppedSamples;
    private static int externalTimerSkips;

    private static final Map<String, TimingStats> window = new HashMap<>();
    private static int completedGpuFrames;
    private static int rejectedGpuFrames;
    private static final FrameGpuTimings frameTimings = new FrameGpuTimings(
        VlProfiler::recordFrame, frame -> {
            rejectedGpuFrames++;
            ProfileCapture.sample("frame", frame, "gpu-rejected", 1L);
        });
    private static boolean sessionStarted;
    private static boolean pipelineChanged;
    private static WeakReference<Object> sessionWorld;
    private static long windowStart;
    private static volatile List<String> hudLines = List.of();

    private static final Map<String, TimingStats> cpuWindow = new HashMap<>();
    private static long lastFrameTickNs;

    private static final Map<String, long[]> counters = new HashMap<>();
    private static int windowFrames;

    private static final int NVX_DEDICATED_VIDMEM = 0x9047;
    private static final int NVX_TOTAL_AVAILABLE = 0x9048;
    private static final int NVX_CURRENT_AVAILABLE = 0x9049;
    private static final int NVX_EVICTION_COUNT = 0x904A;
    private static final int NVX_EVICTED_MEMORY = 0x904B;
    private static Boolean nvxMemoryInfo;
    private static long lastEvictionCount = -1;
    private static long lastEvictedKb = -1;

    private VlProfiler()
    {}

    private static final class Pending
    {
        final int query;
        final String pass;
        final long frame;

        Pending(int query, String pass, long frame)
        {
            this.query = query;
            this.pass = pass;
            this.frame = frame;
        }
    }

    public static void registerPassName(Object program, String name)
    {
        if (program == null || name == null)
        {
            return;
        }
        PASS_NAMES.put(program, name);
        pipelineChanged = true;
    }

    public static String irisPassName(Object program)
    {
        String name = PASS_NAMES.get(program);
        return name == null ? "unnamed" : name;
    }

    public static void frameTick()
    {
        if (enabled)
        {
            if (activeQuery != -1)
            {
                frameTimings.invalidate(frameNo);
                endPass();
            }
            frameTimings.seal(frameNo);
        }
        Boolean requested = pendingEnabled;

        if (requested != null)
        {
            pendingEnabled = null;

            if (requested != enabled)
            {
                enabled = requested;

                if (!enabled)
                {
                    hudLines = List.of();
                    resetSession();
                }
            }
        }

        if (!enabled)
        {
            return;
        }
        Object world = MinecraftClient.getInstance().world;
        if (!sessionStarted || pipelineChanged || sessionWorld == null || sessionWorld.get() != world)
        {
            resetSession();
            sessionStarted = true;
            pipelineChanged = false;
            sessionWorld = new WeakReference<>(world);
            ProfileCapture.start(DETAILED, SWEEP);
        }
        frameNo += 1;
        frameTimings.begin(frameNo);
        long nowNs = System.nanoTime();
        if (lastFrameTickNs != 0L)
        {
            cpuWindow.computeIfAbsent("frame", key -> new TimingStats()).add(nowNs - lastFrameTickNs);
            ProfileCapture.sample("cpu", frameNo - 1, "frame", nowNs - lastFrameTickNs);
        }
        lastFrameTickNs = nowNs;
        drainCompleted();
        if (SWEEP) VlSweep.tick(frameNo);
        maybeFlushWindow();
        windowFrames += 1;
    }

    public static boolean detailedTimings()
    {
        return enabled && DETAILED;
    }

    public static void invalidateFrame()
    {
        if (enabled) frameTimings.invalidate(frameNo);
    }

    private static void resetSession()
    {
        for (Pending p : pending)
        {
            GL33C.glDeleteQueries(p.query);
            allocatedQueries--;
        }
        pending.clear();
        frameTimings.clear();
        window.clear();
        cpuWindow.clear();
        counters.clear();
        completedGpuFrames = rejectedGpuFrames = windowFrames = 0;
        droppedSamples = externalTimerSkips = 0;
        lastFrameTickNs = windowStart = 0L;
        lastEvictionCount = lastEvictedKb = -1L;
        sessionStarted = false;
        sessionWorld = null;
        hudLines = List.of();
        ProfileCapture.close();
        if (SWEEP) VlSweep.reset();
    }

    public static void switchPass(String name)
    {
        if (!enabled)
        {
            return;
        }
        endPass();
        beginPass(name);
    }

    public static void cpuSample(String name, long ns)
    {
        if (!enabled)
        {
            return;
        }
        cpuWindow.computeIfAbsent(name, key -> new TimingStats()).add(ns);
        ProfileCapture.sample("cpu", frameNo, name, ns);
    }

    public static void counter(String key, int amount)
    {
        if (!enabled)
        {
            return;
        }
        counters.computeIfAbsent(key, k -> new long[1])[0] += amount;
        ProfileCapture.sample("work", frameNo, key, amount);
    }

    public static void beginPass(String name)
    {
        if (!enabled)
        {
            return;
        }
        if (activeQuery != -1)
        {
            droppedSamples += 1;
            frameTimings.invalidate(frameNo);
            return;
        }
        if (GL33C.glGetQueryi(GL33C.GL_TIME_ELAPSED, GL33C.GL_CURRENT_QUERY) != 0)
        {
            externalTimerSkips += 1;
            frameTimings.invalidate(frameNo);
            return;
        }
        int query = allocQuery();
        if (query == -1)
        {
            droppedSamples += 1;
            frameTimings.invalidate(frameNo);
            return;
        }
        GL33C.glBeginQuery(GL33C.GL_TIME_ELAPSED, query);
        if (GL33C.glGetQueryi(GL33C.GL_TIME_ELAPSED, GL33C.GL_CURRENT_QUERY) != query)
        {
            freeQueries.addLast(query);
            droppedSamples += 1;
            frameTimings.invalidate(frameNo);
            return;
        }
        activeQuery = query;
        activePass = name;
        frameTimings.issued(frameNo);
    }

    public static void endPass()
    {
        if (!enabled || activeQuery == -1)
        {
            return;
        }
        if (GL33C.glGetQueryi(GL33C.GL_TIME_ELAPSED, GL33C.GL_CURRENT_QUERY) != activeQuery)
        {
            GL33C.glDeleteQueries(activeQuery);
            allocatedQueries--;
            droppedSamples++;
            frameTimings.resolved(frameNo, activePass, -1L);
            activeQuery = -1;
            activePass = null;
            return;
        }
        GL33C.glEndQuery(GL33C.GL_TIME_ELAPSED);
        pending.addLast(new Pending(activeQuery, activePass, frameNo));
        activeQuery = -1;
        activePass = null;
    }

    public static void overrideVlGlobals()
    {
        if (!enabled || !SWEEP)
        {
            return;
        }
        VlSweep.overrideVlGlobals();
    }

    private static int allocQuery()
    {
        Integer free = freeQueries.pollFirst();
        if (free != null)
        {
            return free;
        }
        if (allocatedQueries >= POOL_LIMIT)
        {
            return -1;
        }
        allocatedQueries += 1;
        return GL33C.glGenQueries();
    }

    private static void drainCompleted()
    {
        Pending head;
        while ((head = pending.peekFirst()) != null)
        {
            if (GL33C.glGetQueryObjecti(head.query, GL33C.GL_QUERY_RESULT_AVAILABLE) == 0)
            {
                if (frameNo - head.frame > STUCK_FRAMES)
                {
                    pending.pollFirst();
                    GL33C.glDeleteQueries(head.query);
                    allocatedQueries -= 1;
                    frameTimings.resolved(head.frame, head.pass, -1L);
                    System.out.println("[irlite] gpu: evicted stuck timer query for pass " + head.pass);
                    continue;
                }
                break;
            }
            long ns = GL33C.glGetQueryObjecti64(head.query, GL33C.GL_QUERY_RESULT);
            pending.pollFirst();
            freeQueries.addLast(head.query);
            frameTimings.resolved(head.frame, head.pass, ns);
        }
    }

    private static void recordFrame(long frame, Map<String, Long> nanos)
    {
        long bake = 0L;
        boolean hasBake = false;
        for (Map.Entry<String, Long> e : nanos.entrySet())
        {
            if (e.getKey().startsWith(BAKE_PREFIX))
            {
                bake += e.getValue();
                hasBake = true;
            }
        }
        if (hasBake) nanos.put("bake", bake);
        for (Map.Entry<String, TimingStats> e : window.entrySet())
        {
            if (!nanos.containsKey(e.getKey())) e.getValue().add(0L);
        }
        for (Map.Entry<String, Long> e : nanos.entrySet())
        {
            TimingStats stats = window.get(e.getKey());
            if (stats == null)
            {
                stats = new TimingStats();
                stats.addZeros(completedGpuFrames);
                window.put(e.getKey(), stats);
            }
            stats.add(e.getValue());
            ProfileCapture.sample("gpu", frame, e.getKey(), e.getValue());
        }
        completedGpuFrames++;
        ProfileCapture.sample("frame", frame, "gpu-complete", 1L);
        if (SWEEP && nanos.containsKey(PASS_VL)) VlSweep.addSample(frame, nanos.get(PASS_VL));
    }

    private static void maybeFlushWindow()
    {
        long now = System.nanoTime();
        if (windowStart == 0L)
        {
            windowStart = now;
            return;
        }
        if (now - windowStart < WINDOW_NS)
        {
            return;
        }

        List<Map.Entry<String, TimingStats>> entries = new ArrayList<>(window.entrySet());
        entries.sort((a, b) -> Long.compare(b.getValue().sumNs, a.getValue().sumNs));

        StringBuilder line = new StringBuilder("[irlite] gpu:");
        List<String> hud = new ArrayList<>();
        int shown = 0;
        for (Map.Entry<String, TimingStats> e : entries)
        {
            TimingStats s = e.getValue();
            String cell = timingCell(e.getKey(), s);
            line.append(shown == 0 ? " " : " | ").append(cell);
            if (hud.size() < 14)
            {
                hud.add(hudCell(e.getKey(), s));
            }
            shown += 1;
        }
        if (shown == 0)
        {
            line.append(" (no samples — shaders off or no passes yet)");
        }
        line.append(" | complete frames ").append(completedGpuFrames)
            .append(" | rejected frames ").append(rejectedGpuFrames);
        if (droppedSamples > 0)
        {
            line.append(" | dropped ").append(droppedSamples);
            droppedSamples = 0;
        }
        if (externalTimerSkips > 0)
        {
            line.append(" | skipped ").append(externalTimerSkips).append(" (F3 timer active)");
            externalTimerSkips = 0;
        }
        System.out.println(line);

        if (!cpuWindow.isEmpty())
        {
            List<Map.Entry<String, TimingStats>> cpuEntries = new ArrayList<>(cpuWindow.entrySet());
            cpuEntries.sort((a, b) -> Long.compare(b.getValue().sumNs, a.getValue().sumNs));
            StringBuilder cpuLine = new StringBuilder("[irlite] cpu:");
            boolean firstCell = true;
            for (Map.Entry<String, TimingStats> e : cpuEntries)
            {
                TimingStats s = e.getValue();
                String cell = timingCell(e.getKey(), s);
                cpuLine.append(firstCell ? " " : " | ").append(cell);
                if (hud.size() < 20)
                {
                    hud.add(hudCell(e.getKey(), s));
                }
                firstCell = false;
            }
            int uploaded = org.qualet.irl.light.LightRegistry.getUploadedCount();
            String uploadedCell = "uploaded " + uploaded;
            cpuLine.append(" | ").append(uploadedCell);
            hud.add(uploadedCell);
            System.out.println(cpuLine);
            cpuWindow.clear();
        }

        if (!counters.isEmpty())
        {
            List<String> keys = new ArrayList<>(counters.keySet());
            Collections.sort(keys);
            StringBuilder bakeLine = new StringBuilder("[irlite] bake:");
            List<String> cells = new ArrayList<>(keys.size());
            for (String key : keys)
            {
                String cell = key + " " + counters.get(key)[0];
                bakeLine.append(cells.isEmpty() ? " " : " | ").append(cell);
                cells.add(cell);
            }
            bakeLine.append(" | ").append(windowFrames).append(" frames");
            System.out.println(bakeLine);

            for (int i = 0; i < cells.size(); i += 4)
            {
                hud.add(String.join(" | ", cells.subList(i, Math.min(i + 4, cells.size()))));
            }
            hud.add(windowFrames + " frames");
            counters.clear();
        }
        windowFrames = 0;

        String vram = vramLine();
        if (vram != null)
        {
            System.out.println("[irlite] vram: " + vram);
            hud.add(vram);
        }

        hudLines = hud;
        window.clear();
        completedGpuFrames = rejectedGpuFrames = 0;
        ProfileCapture.flush();
        windowStart = now;
    }

    private static String timingCell(String name, TimingStats stats)
    {
        return String.format(Locale.ROOT, "%s avg %.2f p50 %.2f p95 %.2f max %.2f ms (n=%d)",
            name, stats.avgMs(), stats.medianMs(), stats.p95Ms(), stats.maxNs / 1_000_000D, stats.samples);
    }

    private static String hudCell(String name, TimingStats stats)
    {
        return String.format(Locale.ROOT, "%s %.2f | p50 %.2f p95 %.2f ms",
            name, stats.avgMs(), stats.medianMs(), stats.p95Ms());
    }

    private static String vramLine()
    {
        if (nvxMemoryInfo == null)
        {
            nvxMemoryInfo = org.lwjgl.opengl.GL.getCapabilities().GL_NVX_gpu_memory_info;
        }
        if (!nvxMemoryInfo)
        {
            return null;
        }
        long dedicatedKb = GL33C.glGetInteger(NVX_DEDICATED_VIDMEM) & 0xffffffffL;
        long totalKb = GL33C.glGetInteger(NVX_TOTAL_AVAILABLE) & 0xffffffffL;
        long freeKb = GL33C.glGetInteger(NVX_CURRENT_AVAILABLE) & 0xffffffffL;
        long evictions = GL33C.glGetInteger(NVX_EVICTION_COUNT) & 0xffffffffL;
        long evictedKb = GL33C.glGetInteger(NVX_EVICTED_MEMORY) & 0xffffffffL;
        long dEvictions = lastEvictionCount < 0 ? 0 : evictions - lastEvictionCount;
        long dEvictedKb = lastEvictedKb < 0 ? 0 : evictedKb - lastEvictedKb;
        lastEvictionCount = evictions;
        lastEvictedKb = evictedKb;
        return String.format(Locale.ROOT,
            "free %d/%d MiB (total avail %d) | evictions %d (+%d), evicted %d MiB (+%d)",
            freeKb >> 10, dedicatedKb >> 10, totalKb >> 10,
            evictions, dEvictions, evictedKb >> 10, dEvictedKb >> 10);
    }

    public static void renderHud(DrawContext ctx)
    {
        if (!enabled)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.textRenderer == null)
        {
            return;
        }
        int y = 4;
        List<String> lines = hudLines;
        String sweepStatus = SWEEP ? VlSweep.statusLine() : null;
        if (sweepStatus != null)
        {
            ctx.drawText(mc.textRenderer, sweepStatus, 4, y, 0xFFFFD080, true);
            y += 10;
        }
        for (String lineText : lines)
        {
            ctx.drawText(mc.textRenderer, lineText, 4, y, 0xFFE0E0E0, true);
            y += 10;
        }
    }

    static void log(String message)
    {
        System.out.println("[irlite] vl-sweep: " + message);
    }

    static void chat(String message)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.world != null && mc.inGameHud != null)
        {
            mc.inGameHud.getChatHud().addMessage(Text.literal(message));
        }
    }
}
