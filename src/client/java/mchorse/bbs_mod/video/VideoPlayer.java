package mchorse.bbs_mod.video;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.MathUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VideoPlayer
{
    private static final Pattern SIZE_PATTERN = Pattern.compile("Video:.*?(\\d{2,5})x(\\d{2,5})");
    private static final Pattern FPS_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?) fps");
    private static final Pattern DURATION_PATTERN = Pattern.compile("Duration: (\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");

    private static final float SEQUENTIAL_AHEAD_SECONDS = 0.5F;

    private static final long JUMP_SETTLE_MS = 150;

    private static final int MAX_CATCH_UP_FRAMES = 4;

    private static final int STATE_UNPROBED = 0;
    private static final int STATE_VALID = 1;
    private static final int STATE_INVALID = 2;

    public static volatile boolean forcedRecording = false;

    private final File file;

    private int width;
    private int height;
    private float fps;
    private float duration;
    private boolean hasAudio;

    private int maxRenderWidth;
    private int maxRenderHeight;
    private int renderWidth;
    private int renderHeight;

    private volatile int state = STATE_UNPROBED;

    private Process process;
    private ReadableByteChannel channel;
    private ByteBuffer frameBuffer;
    private Texture texture;

    private int currentFrame = -1;
    private volatile int streamFrame;
    private volatile boolean ended;

    private int settlingTarget = -1;
    private long settlingSince;

    private ExecutorService seekExecutor;
    private Future<?> seekFuture;
    private final AtomicInteger seekGeneration = new AtomicInteger();
    private volatile boolean seeking;
    private volatile boolean pendingReady;
    private volatile int pendingFrame = -1;

    private int uploadVersion;

    private byte[] alphaMask;
    private int alphaMaskWidth;
    private int alphaMaskHeight;
    private int alphaMaskVersion = -1;

    public VideoPlayer(File file)
    {
        this.file = file != null ? new File(file.getAbsolutePath().replace('\\', '/')) : null;
    }

    public void setMaxSize(int maxW, int maxH)
    {
        int newMaxW = maxW > 0 ? maxW : 0;
        int newMaxH = maxH > 0 ? maxH : 0;

        if (this.maxRenderWidth != newMaxW || this.maxRenderHeight != newMaxH)
        {
            this.maxRenderWidth = newMaxW;
            this.maxRenderHeight = newMaxH;

            if (this.state == STATE_VALID)
            {
                this.updateRenderSize();
            }
        }
    }

    private void updateRenderSize()
    {
        int oldRenderW = this.renderWidth;
        int oldRenderH = this.renderHeight;

        int capW = this.maxRenderWidth > 0 ? this.maxRenderWidth : 1920;
        int capH = this.maxRenderHeight > 0 ? this.maxRenderHeight : 1080;

        if (this.width > capW || this.height > capH)
        {
            float scaleW = (float) capW / this.width;
            float scaleH = (float) capH / this.height;
            float scale = Math.min(scaleW, scaleH);

            this.renderWidth = Math.max(2, ((int) (this.width * scale)) & ~1);
            this.renderHeight = Math.max(2, ((int) (this.height * scale)) & ~1);
        }
        else
        {
            this.renderWidth = this.width;
            this.renderHeight = this.height;
        }

        if (oldRenderW != 0 && (oldRenderW != this.renderWidth || oldRenderH != this.renderHeight))
        {
            this.stopPrefetch();
            this.stop();
            if (this.frameBuffer != null)
            {
                MemoryUtil.memFree(this.frameBuffer);
                this.frameBuffer = null;
            }
            if (this.texture != null)
            {
                this.texture.delete();
                this.texture = null;
            }
            this.currentFrame = -1;
        }
    }

    public int getRenderWidth()
    {
        return this.renderWidth > 0 ? this.renderWidth : this.width;
    }

    public int getRenderHeight()
    {
        return this.renderHeight > 0 ? this.renderHeight : this.height;
    }

    public boolean isValid()
    {
        return this.state == STATE_VALID;
    }

    public boolean isInvalid()
    {
        return this.state == STATE_INVALID;
    }

    public float getDuration()
    {
        return this.duration;
    }

    public int getWidth()
    {
        return this.width;
    }

    public int getHeight()
    {
        return this.height;
    }

    public float getFps()
    {
        return this.fps;
    }

    public boolean hasAudio()
    {
        return this.hasAudio;
    }

    public void ensureProbed()
    {
        if (this.state == STATE_UNPROBED)
        {
            this.finishSeek();

            if (this.state == STATE_UNPROBED)
            {
                this.probe();
            }
        }
    }

    private void probe()
    {
        if (this.file == null || !this.file.exists() || !this.file.isFile())
        {
            this.state = STATE_INVALID;
            return;
        }

        try
        {
            String ffmpeg = FFMpegUtils.getFFMPEG();
            ProcessBuilder builder = new ProcessBuilder(ffmpeg, "-nostdin", "-i", this.file.getAbsolutePath());

            builder.redirectErrorStream(true);

            Process probe = builder.start();
            String output;

            try (InputStream stream = probe.getInputStream())
            {
                output = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            finally
            {
                probe.destroyForcibly();
            }

            this.hasAudio = output.contains("Audio:");

            Matcher size = SIZE_PATTERN.matcher(output);
            Matcher fps = FPS_PATTERN.matcher(output);
            Matcher duration = DURATION_PATTERN.matcher(output);

            if (!size.find() || !duration.find())
            {
                BBSMod.LOGGER.warn("Failed to probe video " + this.file.getName() + " with " + ffmpeg + ". Output:\n" + output);
                this.state = STATE_INVALID;

                return;
            }

            this.width = Integer.parseInt(size.group(1));
            this.height = Integer.parseInt(size.group(2));
            this.fps = fps.find() ? Float.parseFloat(fps.group(1)) : 30F;
            this.duration = Integer.parseInt(duration.group(1)) * 3600
                + Integer.parseInt(duration.group(2)) * 60
                + Float.parseFloat(duration.group(3));

            if (this.width <= 0 || this.height <= 0 || this.fps <= 0 || this.duration <= 0)
            {
                BBSMod.LOGGER.warn("Invalid video properties for " + this.file.getName() + ": " + this.width + "x" + this.height + " @ " + this.fps + " FPS, dur: " + this.duration);
                this.state = STATE_INVALID;

                return;
            }

            this.updateRenderSize();
            this.state = STATE_VALID;
            BBSMod.LOGGER.info("Probed video " + this.file.getName() + ": " + this.width + "x" + this.height + " @ " + this.fps + " FPS, " + this.duration + "s, hasAudio=" + this.hasAudio);
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.error("Exception while probing video " + this.file.getAbsolutePath(), e);

            this.state = STATE_INVALID;
        }
    }

    public Texture getFrame(float seconds)
    {
        if (this.state == STATE_INVALID)
        {
            return null;
        }

        boolean recording = BBSModClient.getVideoRecorder().isRecording() || forcedRecording;

        if (recording)
        {
            this.finishSeek();

            if (this.state == STATE_UNPROBED)
            {
                this.probe();
            }
        }
        else if (this.state == STATE_UNPROBED)
        {
            if (!this.seeking)
            {
                this.startSeek(seconds);
            }

            return null;
        }

        if (this.state != STATE_VALID)
        {
            return null;
        }

        seconds = MathUtils.clamp(seconds, 0F, this.duration);

        int target = Math.min((int) (seconds * this.fps), (int) (this.duration * this.fps));

        if (this.texture != null && target == this.currentFrame)
        {
            this.settlingTarget = -1;

            return this.texture;
        }

        if (this.seeking)
        {
            return this.texture;
        }

        if (this.pendingReady)
        {
            this.pendingReady = false;

            if (this.pendingFrame >= 0)
            {
                this.upload(this.pendingFrame);

                if (this.pendingFrame == target)
                {
                    return this.texture;
                }
            }
        }

        int window = Math.max(2, (int) (this.fps * SEQUENTIAL_AHEAD_SECONDS));
        boolean jumpBackward = this.currentFrame >= 0 && target < this.currentFrame - window;
        boolean jumpForward = target > this.streamFrame + window;
        boolean needsSeek = this.process == null || !this.process.isAlive() || jumpBackward || jumpForward;

        if (needsSeek)
        {
            if (this.ended && this.texture != null && target >= this.streamFrame)
            {
                return this.texture;
            }

            if (!recording)
            {
                long now = System.currentTimeMillis();

                if (this.settlingTarget < 0 || Math.abs(target - this.settlingTarget) > window)
                {
                    this.settlingTarget = target;
                    this.settlingSince = now;

                    return this.texture;
                }

                this.settlingTarget = target;

                if (now - this.settlingSince < JUMP_SETTLE_MS)
                {
                    return this.texture;
                }

                this.settlingTarget = -1;
                this.startSeek(seconds);

                return this.texture;
            }

            this.settlingTarget = -1;
            this.restart(target / this.fps, target);
        }

        if (target < this.streamFrame && this.texture != null)
        {
            return this.texture;
        }

        int read = 0;
        long startDecodeMs = System.currentTimeMillis();

        while (this.streamFrame <= target)
        {
            if (!recording && (read++ >= MAX_CATCH_UP_FRAMES || (System.currentTimeMillis() - startDecodeMs > 16)))
            {
                break;
            }

            if (!this.readFrame())
            {
                this.ended = true;

                break;
            }

            this.streamFrame++;

            if (this.streamFrame - 1 == target)
            {
                this.upload(target);
            }
        }

        if (!recording && this.streamFrame - 1 > this.currentFrame && this.frameBuffer != null)
        {
            this.upload(this.streamFrame - 1);
        }

        return this.texture;
    }

    public Texture seekFrame(float seconds)
    {
        if (this.state == STATE_INVALID)
        {
            return null;
        }

        this.finishSeek();

        if (this.state == STATE_UNPROBED)
        {
            this.probe();
        }

        if (this.state != STATE_VALID)
        {
            return null;
        }

        seconds = MathUtils.clamp(seconds, 0F, this.duration);
        int target = Math.min((int) (seconds * this.fps), (int) (this.duration * this.fps));

        if (this.texture != null && this.texture.isValid() && target == this.currentFrame)
        {
            return this.texture;
        }

        this.settlingTarget = -1;
        this.restart(target / this.fps, target);

        if (this.readFrame())
        {
            this.streamFrame = target + 1;
            this.upload(target);
        }
        else
        {
            this.streamFrame = target;
            this.ended = true;
        }

        return this.texture;
    }

    private void startSeek(float seconds)
    {
        int generation = this.seekGeneration.incrementAndGet();
        Future<?> previous = this.seekFuture;

        if (previous != null && !previous.isDone())
        {
            previous.cancel(true);

            Process running = this.process;

            if (running != null)
            {
                running.destroyForcibly();
            }
        }

        if (this.seekExecutor == null)
        {
            this.seekExecutor = Executors.newSingleThreadExecutor((runnable) ->
            {
                Thread thread = new Thread(runnable, "BBS Video Seek");

                thread.setDaemon(true);

                return thread;
            });
        }

        this.seeking = true;
        this.seekFuture = this.seekExecutor.submit(() ->
        {
            try
            {
                if (this.isSeekStale(generation))
                {
                    return;
                }

                if (this.state == STATE_UNPROBED)
                {
                    this.probe();
                }

                if (this.state != STATE_VALID || this.isSeekStale(generation))
                {
                    return;
                }

                float clamped = MathUtils.clamp(seconds, 0F, this.duration);
                int target = Math.min((int) (clamped * this.fps), (int) (this.duration * this.fps));

                this.restart(target / this.fps, target);

                if (this.isSeekStale(generation))
                {
                    return;
                }

                boolean read = this.readFrame();

                if (this.isSeekStale(generation))
                {
                    return;
                }

                if (read)
                {
                    this.streamFrame = target + 1;
                    this.pendingFrame = target;
                    this.pendingReady = true;
                }
                else
                {
                    this.streamFrame = target;
                    this.ended = true;
                }
            }
            finally
            {
                if (generation == this.seekGeneration.get())
                {
                    this.seeking = false;
                }
            }
        });
    }

    private boolean isSeekStale(int generation)
    {
        return generation != this.seekGeneration.get() || Thread.currentThread().isInterrupted();
    }

    private void finishSeek()
    {
        Future<?> future = this.seekFuture;

        if (future != null && !future.isDone())
        {
            try
            {
                future.get(1000, TimeUnit.MILLISECONDS);
            }
            catch (TimeoutException e)
            {
                this.seekGeneration.incrementAndGet();
                future.cancel(true);
                this.stop();
                this.seeking = false;
            }
            catch (InterruptedException | ExecutionException | CancellationException e)
            {}
        }
    }

    private void restart(float seconds, int frame)
    {
        this.stop();

        if (this.file == null || !this.file.exists() || !this.file.isFile())
        {
            this.state = STATE_INVALID;
            return;
        }

        try
        {
            if (this.frameBuffer == null)
            {
                this.frameBuffer = MemoryUtil.memAlloc(this.renderWidth * this.renderHeight * 4);
            }

            java.util.List<String> cmd = new java.util.ArrayList<>();
            cmd.add(FFMpegUtils.getFFMPEG());
            cmd.add("-nostdin");
            cmd.add("-loglevel"); cmd.add("error");
            cmd.add("-ss");  cmd.add(String.valueOf(seconds));
            cmd.add("-i");   cmd.add(this.file.getAbsolutePath());
            cmd.add("-an");  cmd.add("-sn");  cmd.add("-dn");

            if (this.renderWidth != this.width || this.renderHeight != this.height)
            {
                cmd.add("-vf");
                cmd.add("scale=" + this.renderWidth + ":" + this.renderHeight);
            }

            cmd.add("-f");   cmd.add("rawvideo");
            cmd.add("-pix_fmt"); cmd.add("rgba");
            cmd.add("pipe:1");

            ProcessBuilder builder = new ProcessBuilder(cmd);

            builder.redirectError(ProcessBuilder.Redirect.DISCARD);

            this.process = builder.start();
            this.channel = Channels.newChannel(this.process.getInputStream());
            this.streamFrame = frame;
            this.ended = false;
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.error("Failed to start FFmpeg decode stream for " + this.file.getAbsolutePath(), e);

            this.stop();
            this.state = STATE_INVALID;
        }
    }

    private boolean readFrame()
    {
        if (this.channel == null)
        {
            return false;
        }

        try
        {
            this.frameBuffer.clear();

            while (this.frameBuffer.hasRemaining())
            {
                if (this.channel.read(this.frameBuffer) < 0)
                {
                    return false;
                }
            }

            this.frameBuffer.flip();

            return true;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    private void upload(int frame)
    {
        if (this.texture != null && this.currentFrame == frame && this.texture.isValid())
        {
            return;
        }

        if (this.texture == null)
        {
            this.texture = new Texture();

            this.texture.setFilter(GL11.GL_LINEAR);
            this.texture.setWrap(GL13.GL_CLAMP_TO_EDGE);
        }

        this.uploadPixels(this.frameBuffer);

        this.currentFrame = frame;
        this.uploadVersion++;
    }

    private void uploadPixels(ByteBuffer pixels)
    {
        this.texture.bind();

        if (this.texture.width == this.renderWidth && this.texture.height == this.renderHeight)
        {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, this.renderWidth);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, this.renderWidth, this.renderHeight, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        }
        else
        {
            this.texture.uploadTexture(GL11.GL_TEXTURE_2D, 0, this.renderWidth, this.renderHeight, pixels);
        }

        this.texture.unbind();
    }

    private static final class Frame
    {
        public final int index;
        public final ByteBuffer data;

        public Frame(int index, ByteBuffer data)
        {
            this.index = index;
            this.data = data;
        }
    }

    private static final long PREFETCH_BUDGET = 96L * 1024L * 1024L;

    private final Object ringLock = new Object();
    private final java.util.ArrayDeque<Frame> ready = new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<ByteBuffer> free = new java.util.ArrayDeque<>();
    private Thread prefetchThread;
    private volatile boolean prefetchRunning;
    private int prefetchSeek = -1;
    private volatile int prefetchNext = -1;
    private volatile boolean prefetchEnded;
    private int lastSeekRequest = -1;
    private int prefetchFrameBytes;
    private volatile Process prefetchProcess;

    public Texture getFramePrefetched(float seconds)
    {
        if (this.state == STATE_INVALID)
        {
            return null;
        }

        if (BBSModClient.getVideoRecorder().isRecording() || forcedRecording)
        {
            this.stopPrefetch();

            return this.getFrame(seconds);
        }

        if (this.state == STATE_UNPROBED)
        {
            this.ensureProbed();
        }

        if (this.state != STATE_VALID || this.renderWidth <= 0 || this.renderHeight <= 0)
        {
            return null;
        }

        seconds = MathUtils.clamp(seconds, 0F, this.duration);

        int target = Math.min((int) (seconds * this.fps), (int) (this.duration * this.fps));

        if (this.texture != null && target == this.currentFrame)
        {
            return this.texture;
        }

        this.startPrefetch();

        Frame best = null;

        synchronized (this.ringLock)
        {
            while (!this.ready.isEmpty() && this.ready.peekFirst().index <= target)
            {
                if (best != null)
                {
                    this.free.add(best.data);
                }

                best = this.ready.pollFirst();
            }

            if (best != null)
            {
                this.ringLock.notifyAll();
            }
        }

        if (best != null)
        {
            if (this.texture == null)
            {
                this.texture = new Texture();
                this.texture.setFilter(GL11.GL_LINEAR);
                this.texture.setWrap(GL13.GL_CLAMP_TO_EDGE);
            }

            this.uploadPixels(best.data);
            this.currentFrame = best.index;
            this.uploadVersion++;
            this.lastSeekRequest = -1;

            synchronized (this.ringLock)
            {
                this.free.add(best.data);
                this.ringLock.notifyAll();
            }

            if (best.index == target)
            {
                return this.texture;
            }
        }

        int window = Math.max(2, (int) (this.fps * SEQUENTIAL_AHEAD_SECONDS));
        int next = this.prefetchNext;
        boolean behind = this.currentFrame >= 0 && target < this.currentFrame;
        boolean ahead = next < 0 || target > next + window;

        if (this.prefetchEnded && next >= 0 && target >= next && !behind)
        {
            return this.texture;
        }

        if ((behind || ahead) && target != this.lastSeekRequest)
        {
            this.lastSeekRequest = target;

            synchronized (this.ringLock)
            {
                this.prefetchSeek = target;
                this.ringLock.notifyAll();
            }
        }

        return this.texture;
    }

    public void prewarm(float seconds)
    {
        if (this.state == STATE_INVALID || BBSModClient.getVideoRecorder().isRecording() || forcedRecording)
        {
            return;
        }

        if (this.state == STATE_UNPROBED)
        {
            this.ensureProbed();
        }

        if (this.state != STATE_VALID || this.renderWidth <= 0 || this.renderHeight <= 0)
        {
            return;
        }

        int target = Math.min((int) (MathUtils.clamp(seconds, 0F, this.duration) * this.fps), (int) (this.duration * this.fps));

        if (this.texture != null && target == this.currentFrame)
        {
            return;
        }

        this.startPrefetch();

        synchronized (this.ringLock)
        {
            if ((!this.ready.isEmpty() && this.ready.peekFirst().index == target) || target == this.lastSeekRequest)
            {
                return;
            }

            this.lastSeekRequest = target;
            this.prefetchSeek = target;
            this.ringLock.notifyAll();
        }
    }

    public boolean isWarm()
    {
        if (this.texture != null && this.currentFrame >= 0)
        {
            return true;
        }

        synchronized (this.ringLock)
        {
            return !this.ready.isEmpty();
        }
    }

    private void startPrefetch()
    {
        if (this.prefetchThread != null && this.prefetchThread.isAlive())
        {
            return;
        }

        this.prefetchFrameBytes = this.renderWidth * this.renderHeight * 4;
        this.prefetchRunning = true;
        this.prefetchNext = -1;
        this.prefetchEnded = false;
        this.lastSeekRequest = -1;
        this.prefetchThread = new Thread(this::prefetchLoop, "BBS Video Prefetch");
        this.prefetchThread.setDaemon(true);
        this.prefetchThread.start();
    }

    private void stopPrefetch()
    {
        Thread thread = this.prefetchThread;

        if (thread == null)
        {
            return;
        }

        this.prefetchRunning = false;

        synchronized (this.ringLock)
        {
            this.ringLock.notifyAll();
        }

        Process running = this.prefetchProcess;

        if (running != null)
        {
            running.destroyForcibly();
        }

        thread.interrupt();

        try
        {
            thread.join(1000);
        }
        catch (InterruptedException e)
        {}

        this.prefetchThread = null;

        if (!thread.isAlive())
        {
            synchronized (this.ringLock)
            {
                for (Frame frame : this.ready)
                {
                    MemoryUtil.memFree(frame.data);
                }

                for (ByteBuffer buffer : this.free)
                {
                    MemoryUtil.memFree(buffer);
                }

                this.ready.clear();
                this.free.clear();
            }
        }

        this.prefetchNext = -1;
        this.lastSeekRequest = -1;
    }

    private void prefetchLoop()
    {
        Process process = null;
        ReadableByteChannel channel = null;
        int bytes = this.prefetchFrameBytes;
        int ring = (int) Math.max(2L, Math.min(6L, PREFETCH_BUDGET / Math.max(1, bytes)));
        int allocated = 0;
        int next = -1;

        try
        {
            while (this.prefetchRunning)
            {
                int seek;
                ByteBuffer buffer = null;

                synchronized (this.ringLock)
                {
                    seek = this.prefetchSeek;
                    this.prefetchSeek = -1;

                    if (seek >= 0)
                    {
                        for (Frame frame : this.ready)
                        {
                            this.free.add(frame.data);
                        }

                        this.ready.clear();
                    }
                    else if (channel == null || this.prefetchEnded || this.ready.size() >= ring)
                    {
                        this.ringLock.wait(20);

                        continue;
                    }
                    else
                    {
                        buffer = this.free.pollFirst();
                    }
                }

                if (seek >= 0)
                {
                    close(process, channel);

                    process = this.startDecoder(seek / this.fps);
                    this.prefetchProcess = process;
                    channel = process == null ? null : Channels.newChannel(process.getInputStream());
                    next = seek;
                    this.prefetchNext = next;
                    this.prefetchEnded = channel == null;

                    continue;
                }

                if (buffer == null)
                {
                    if (allocated >= ring + 2)
                    {
                        Thread.sleep(1);

                        continue;
                    }

                    buffer = MemoryUtil.memAlloc(bytes);
                    allocated += 1;
                }

                buffer.clear();

                boolean complete = true;

                while (buffer.hasRemaining())
                {
                    if (channel.read(buffer) < 0)
                    {
                        complete = false;

                        break;
                    }
                }

                buffer.flip();

                synchronized (this.ringLock)
                {
                    if (!complete || this.prefetchSeek >= 0)
                    {
                        this.free.add(buffer);
                        this.prefetchEnded = !complete;
                    }
                    else
                    {
                        this.ready.add(new Frame(next, buffer));
                        next += 1;
                        this.prefetchNext = next;
                    }
                }
            }
        }
        catch (InterruptedException e)
        {}
        catch (Throwable e)
        {
            if (this.prefetchRunning)
            {
                BBSMod.LOGGER.error("Video prefetch failed for " + this.file, e);
            }

            this.prefetchEnded = true;
        }
        finally
        {
            close(process, channel);
            this.prefetchProcess = null;
        }
    }

    private static void close(Process process, ReadableByteChannel channel)
    {
        try
        {
            if (channel != null) channel.close();
        }
        catch (Exception e)
        {}

        if (process != null)
        {
            process.destroyForcibly();
        }
    }

    private Process startDecoder(float seconds)
    {
        if (this.file == null || !this.file.isFile())
        {
            return null;
        }

        try
        {
            java.util.List<String> cmd = new java.util.ArrayList<>();

            cmd.add(FFMpegUtils.getFFMPEG());
            cmd.add("-nostdin");
            cmd.add("-loglevel"); cmd.add("error");
            cmd.add("-ss"); cmd.add(String.valueOf(seconds));
            cmd.add("-i"); cmd.add(this.file.getAbsolutePath());
            cmd.add("-an"); cmd.add("-sn"); cmd.add("-dn");

            if (this.renderWidth != this.width || this.renderHeight != this.height)
            {
                cmd.add("-vf");
                cmd.add("scale=" + this.renderWidth + ":" + this.renderHeight + ":flags=fast_bilinear");
            }

            cmd.add("-f"); cmd.add("rawvideo");
            cmd.add("-pix_fmt"); cmd.add("rgba");
            cmd.add("pipe:1");

            ProcessBuilder builder = new ProcessBuilder(cmd);

            builder.redirectError(ProcessBuilder.Redirect.DISCARD);

            return builder.start();
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.error("Failed to start the video prefetch stream for " + this.file, e);

            return null;
        }
    }

    public int updateAlphaMask(int maxSide)
    {
        if (this.alphaMaskVersion == this.uploadVersion && this.alphaMask != null)
        {
            return this.alphaMaskVersion;
        }

        if (this.seeking || this.pendingReady || this.frameBuffer == null || this.texture == null || this.renderWidth <= 0 || this.renderHeight <= 0)
        {
            return this.alphaMask == null ? -1 : this.alphaMaskVersion;
        }

        float scale = Math.min(1F, maxSide / (float) Math.max(this.renderWidth, this.renderHeight));
        int w = Math.max(1, Math.round(this.renderWidth * scale));
        int h = Math.max(1, Math.round(this.renderHeight * scale));

        if (this.alphaMask == null || this.alphaMask.length != w * h)
        {
            this.alphaMask = new byte[w * h];
        }

        for (int j = 0; j < h; j++)
        {
            int y = Math.min(this.renderHeight - 1, (int) ((j + 0.5F) * this.renderHeight / h));

            for (int i = 0; i < w; i++)
            {
                int x = Math.min(this.renderWidth - 1, (int) ((i + 0.5F) * this.renderWidth / w));

                this.alphaMask[j * w + i] = this.frameBuffer.get((y * this.renderWidth + x) * 4 + 3);
            }
        }

        this.alphaMaskWidth = w;
        this.alphaMaskHeight = h;
        this.alphaMaskVersion = this.uploadVersion;

        return this.alphaMaskVersion;
    }

    public byte[] getAlphaMask()
    {
        return this.alphaMask;
    }

    public int getAlphaMaskWidth()
    {
        return this.alphaMaskWidth;
    }

    public int getAlphaMaskHeight()
    {
        return this.alphaMaskHeight;
    }

    public void stop()
    {
        if (this.channel != null)
        {
            try
            {
                this.channel.close();
            }
            catch (Exception e)
            {}

            this.channel = null;
        }

        if (this.process != null)
        {
            try
            {
                this.process.destroyForcibly();
            }
            catch (Exception e)
            {}

            this.process = null;
        }

        this.ended = false;
    }

    public void delete()
    {
        this.stopPrefetch();
        this.stop();
        this.finishSeek();

        if (this.seekExecutor != null)
        {
            this.seekExecutor.shutdownNow();
            this.seekExecutor = null;
        }

        if (this.texture != null)
        {
            this.texture.delete();
            this.texture = null;
        }

        if (this.frameBuffer != null)
        {
            MemoryUtil.memFree(this.frameBuffer);
            this.frameBuffer = null;
        }

        this.state = STATE_INVALID;
    }
}
