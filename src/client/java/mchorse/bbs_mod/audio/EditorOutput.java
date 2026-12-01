package mchorse.bbs_mod.audio;

import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.ALUtil;
import org.lwjgl.openal.EXTThreadLocalContext;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class EditorOutput
{
    private static final String PREFIX = "OpenAL Soft on ";

    private final LinkedBlockingQueue<Runnable> queue = new LinkedBlockingQueue<>();
    private final String deviceName;
    private final Thread thread;

    private volatile boolean running = true;
    private volatile boolean failed;
    private volatile boolean playing;
    private volatile float position;

    private int source;
    private int buffer;

    public EditorOutput(String deviceName)
    {
        this.deviceName = deviceName == null ? "" : deviceName;
        this.thread = new Thread(this::run, "BBS audio editor output");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    public static List<String> outputDevices()
    {
        return devices("ALC_ENUMERATE_ALL_EXT", ALC11.ALC_ALL_DEVICES_SPECIFIER);
    }

    public static List<String> inputDevices()
    {
        return devices("ALC_EXT_CAPTURE", ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
    }

    private static List<String> devices(String extension, int token)
    {
        try
        {
            if (ALC10.alcIsExtensionPresent(0L, extension))
            {
                List<String> names = ALUtil.getStringList(0L, token);

                if (names != null)
                {
                    return names;
                }
            }
        }
        catch (Throwable e)
        {
            e.printStackTrace();
        }

        return new ArrayList<>();
    }

    public static String label(String device)
    {
        return device.startsWith(PREFIX) ? device.substring(PREFIX.length()) : device;
    }

    public String getDeviceName()
    {
        return this.deviceName;
    }

    public boolean hasFailed()
    {
        return this.failed;
    }

    public boolean isPlaying()
    {
        return this.playing && !this.failed;
    }

    public float getPosition()
    {
        return this.position;
    }

    private synchronized void submit(Runnable command)
    {
        this.queue.add(command);
    }

    public synchronized void load(byte[] pcm, int channels, int sampleRate)
    {
        this.playing = false;
        this.position = 0F;
        this.submit(() ->
        {
            AL10.alSourceStop(this.source);
            AL10.alSourcei(this.source, AL10.AL_BUFFER, 0);

            if (this.buffer != 0)
            {
                AL10.alDeleteBuffers(this.buffer);
            }

            ByteBuffer data = MemoryUtil.memAlloc(pcm.length);

            data.put(pcm).flip();
            this.buffer = AL10.alGenBuffers();
            AL10.alBufferData(this.buffer, channels > 1 ? AL10.AL_FORMAT_STEREO16 : AL10.AL_FORMAT_MONO16, data, sampleRate);
            MemoryUtil.memFree(data);
            AL10.alSourcei(this.source, AL10.AL_BUFFER, this.buffer);
        });
    }

    public synchronized void play(float seconds, boolean looping)
    {
        this.playing = true;
        this.position = seconds;
        this.submit(() ->
        {
            AL10.alSourcei(this.source, AL10.AL_LOOPING, looping ? AL10.AL_TRUE : AL10.AL_FALSE);
            AL10.alSourceStop(this.source);
            AL10.alSourcef(this.source, AL11.AL_SEC_OFFSET, seconds);
            AL10.alSourcePlay(this.source);
        });
    }

    public synchronized void seek(float seconds)
    {
        this.position = seconds;
        this.submit(() -> AL10.alSourcef(this.source, AL11.AL_SEC_OFFSET, seconds));
    }

    public synchronized void stop()
    {
        this.playing = false;
        this.submit(() -> AL10.alSourceStop(this.source));
    }

    public synchronized void setVolume(float volume)
    {
        this.submit(() -> AL10.alSourcef(this.source, AL10.AL_GAIN, Math.max(0F, Math.min(1F, volume))));
    }

    public void close()
    {
        this.running = false;
        this.playing = false;
        this.submit(() -> {});
    }

    private synchronized void publish()
    {
        if (!this.queue.isEmpty())
        {
            return;
        }

        int state = AL10.alGetSourcei(this.source, AL10.AL_SOURCE_STATE);

        this.playing = state == AL10.AL_PLAYING;

        if (this.playing)
        {
            this.position = AL10.alGetSourcef(this.source, AL11.AL_SEC_OFFSET);
        }
    }

    private long openDevice()
    {
        long device = this.deviceName.isEmpty() ? 0L : ALC10.alcOpenDevice(this.deviceName);

        return device == 0L ? ALC10.alcOpenDevice((ByteBuffer) null) : device;
    }

    private void run()
    {
        long device = 0L;
        long context = 0L;
        boolean bound = false;

        try
        {
            device = this.openDevice();

            if (device == 0L)
            {
                this.failed = true;

                return;
            }

            ALCCapabilities capabilities = ALC.createCapabilities(device);

            if (!capabilities.ALC_EXT_thread_local_context)
            {
                this.failed = true;

                return;
            }

            context = ALC10.alcCreateContext(device, (IntBuffer) null);
            bound = context != 0L && EXTThreadLocalContext.alcSetThreadContext(context);

            if (!bound)
            {
                this.failed = true;

                return;
            }

            AL.createCapabilities(capabilities);

            this.source = AL10.alGenSources();
            AL10.alSourcei(this.source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);

            while (this.running)
            {
                Runnable command = this.queue.poll(8, TimeUnit.MILLISECONDS);

                if (command != null)
                {
                    command.run();
                }

                this.publish();
            }

            AL10.alSourceStop(this.source);
            AL10.alSourcei(this.source, AL10.AL_BUFFER, 0);
            AL10.alDeleteSources(this.source);

            if (this.buffer != 0)
            {
                AL10.alDeleteBuffers(this.buffer);
            }
        }
        catch (InterruptedException e)
        {
            this.failed = true;
        }
        catch (Throwable e)
        {
            this.failed = true;
            e.printStackTrace();
        }
        finally
        {
            if (bound)
            {
                EXTThreadLocalContext.alcSetThreadContext(0L);
                AL.setCurrentThread(null);
            }

            if (context != 0L)
            {
                ALC10.alcDestroyContext(context);
            }

            if (device != 0L)
            {
                ALC10.alcCloseDevice(device);
            }
        }
    }

    public void join(long millis) throws InterruptedException
    {
        this.thread.join(millis);
    }
}
