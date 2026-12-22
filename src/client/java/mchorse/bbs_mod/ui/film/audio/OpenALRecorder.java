package mchorse.bbs_mod.ui.film.audio;

import mchorse.bbs_mod.audio.Wave;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.function.Consumer;

public class OpenALRecorder implements Runnable
{
    private static final int SAMPLE_RATE = 44100;
    private static final int FORMAT = AL10.AL_FORMAT_MONO16;
    private static final int BUFFER_SAMPLES = SAMPLE_RATE;

    private static final int WAVEFORM_RESOLUTION = 256;
    private static final int WAVEFORM_POINTS_PER_POLL = 8;

    private long captureDevice;
    private ByteBuffer buffer;
    private volatile boolean running = true;
    private volatile boolean cancelled;
    private volatile boolean held;
    private volatile long releaseTime;
    private Consumer<Wave> consumer;
    private final String device;
    private long startTime;
    private float volume;

    private final float[] waveformPeak = new float[WAVEFORM_RESOLUTION];
    private final float[] waveformAverage = new float[WAVEFORM_RESOLUTION];
    private int waveformHead;

    public OpenALRecorder(Consumer<Wave> consumer)
    {
        this(consumer, "");
    }

    public OpenALRecorder(Consumer<Wave> consumer, String device)
    {
        this.consumer = consumer;
        this.device = device;
    }

    public void stop()
    {
        this.running = false;
    }

    public void cancel()
    {
        this.cancelled = true;
        this.running = false;
    }

    public void hold()
    {
        this.held = true;
    }

    public void release()
    {
        this.releaseTime = System.nanoTime();
        this.held = false;
    }

    protected boolean isHeld()
    {
        return this.held;
    }

    private static int samplesSince(long time)
    {
        return (int) ((System.nanoTime() - time) * SAMPLE_RATE / 1_000_000_000L);
    }

    public long getTime()
    {
        return System.currentTimeMillis() - this.startTime;
    }

    public float getVolume()
    {
        return this.volume;
    }

    public synchronized float[][] getWaveform(float[][] out)
    {
        int n = this.waveformPeak.length;

        if (out == null || out.length != 2 || out[0].length != n)
        {
            out = new float[][] { new float[n], new float[n] };
        }

        for (int i = 0; i < n; i++)
        {
            int idx = (this.waveformHead + i) % n;

            out[0][i] = this.waveformPeak[idx];
            out[1][i] = this.waveformAverage[idx];
        }

        return out;
    }

    private synchronized void captureWaveform(ByteBuffer chunk, int available)
    {
        int per = Math.max(1, available / WAVEFORM_POINTS_PER_POLL);

        for (int p = 0; p < WAVEFORM_POINTS_PER_POLL; p++)
        {
            int start = p * per;
            int end = p == WAVEFORM_POINTS_PER_POLL - 1 ? available : Math.min(available, start + per);
            float peak = 0F;
            float sum = 0F;
            int count = 0;

            for (int i = start; i < end; i++)
            {
                float sample = Math.abs(chunk.getShort(i * 2) / 32768F);

                peak = Math.max(peak, sample);
                sum += sample;
                count++;
            }

            this.waveformPeak[this.waveformHead] = peak;
            this.waveformAverage[this.waveformHead] = count > 0 ? sum / count : 0F;
            this.waveformHead = (this.waveformHead + 1) % this.waveformPeak.length;
        }
    }

    public void init()
    {
        String defaultDeviceName = ALC11.alcGetString(0, ALC11.ALC_CAPTURE_DEFAULT_DEVICE_SPECIFIER);

        if (defaultDeviceName == null)
        {
            throw new IllegalStateException("No capture devices available.");
        }

        this.captureDevice = this.device.isEmpty() ? 0L : ALC11.alcCaptureOpenDevice(this.device, SAMPLE_RATE, FORMAT, BUFFER_SAMPLES);

        if (this.captureDevice == 0)
        {
            this.captureDevice = ALC11.alcCaptureOpenDevice(defaultDeviceName, SAMPLE_RATE, FORMAT, BUFFER_SAMPLES);
        }

        if (this.captureDevice == 0)
        {
            throw new RuntimeException("Failed to open capture device.");
        }

        ALC11.alcCaptureStart(this.captureDevice);

        this.buffer = MemoryUtil.memAlloc(SAMPLE_RATE * 2);
        this.startTime = System.currentTimeMillis();

        if (!this.held && this.releaseTime != 0L)
        {
            this.append(ByteBuffer.allocate(samplesSince(this.releaseTime) * 2));
            this.releaseTime = 0L;
        }
    }

    private void append(ByteBuffer chunk)
    {
        int needed = this.buffer.position() + chunk.remaining();

        if (needed > this.buffer.capacity())
        {
            ByteBuffer newBuffer = MemoryUtil.memAlloc(Math.max(needed, this.buffer.capacity() * 2));

            this.buffer.flip();
            newBuffer.put(this.buffer);
            MemoryUtil.memFree(this.buffer);

            this.buffer = newBuffer;
        }

        this.buffer.put(chunk);
    }

    public void pollAndProcess()
    {
        int available = ALC10.alcGetInteger(this.captureDevice, ALC11.ALC_CAPTURE_SAMPLES);

        if (available > 0)
        {
            ByteBuffer buffer = BufferUtils.createByteBuffer(available * 2);

            ALC11.alcCaptureSamples(this.captureDevice, buffer, available);

            if (this.isHeld())
            {
                return;
            }

            if (this.releaseTime != 0L)
            {
                int stale = Math.max(0, available - samplesSince(this.releaseTime));

                buffer.position(stale * 2);
                this.releaseTime = 0L;
            }

            this.append(buffer);

            this.volume = 0F;

            for (int i = 0; i < available; i++)
            {
                this.volume = Math.max(Math.abs(buffer.getShort(0) / 65535F), this.volume);
            }

            this.captureWaveform(buffer, available);
        }
    }

    public void cleanup()
    {
        ALC11.alcCaptureStop(this.captureDevice);
        ALC11.alcCaptureCloseDevice(this.captureDevice);

        this.buffer.flip();

        if (!this.cancelled && this.consumer != null)
        {
            byte[] pcm = new byte[this.buffer.limit()];

            this.buffer.get(pcm);
            this.consumer.accept(new Wave(1, 1, SAMPLE_RATE, 16, pcm));
        }

        MemoryUtil.memFree(this.buffer);
        this.buffer = null;
    }

    @Override
    public void run()
    {
        this.init();

        while (this.running)
        {
            this.pollAndProcess();

            try
            {
                Thread.sleep(50);
            }
            catch (InterruptedException e)
            {
                e.printStackTrace();
            }
        }

        this.cleanup();
    }
}
