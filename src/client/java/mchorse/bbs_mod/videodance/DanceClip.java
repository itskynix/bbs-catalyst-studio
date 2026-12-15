package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.wav.WaveReader;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.FFMpegUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DanceClip
{
    private static final String LIMIT = "1200";
    private static int counter;

    private final File video;
    private final File picture;
    private final File sound;
    private final List<long[]> offsets = new ArrayList<>();
    private final List<Process> processes = new ArrayList<>();

    private volatile boolean closed;
    private volatile boolean finished;
    private volatile boolean voiced;
    private volatile Wave wave;

    private RandomAccessFile reader;
    private Texture texture;
    private SoundBuffer buffer;
    private int shown = -1;

    public DanceClip(File video)
    {
        File folder = BBSMod.getSettingsPath("video_dance/preview");

        folder.mkdirs();

        File[] old = folder.listFiles();

        for (int i = 0; old != null && i < old.length; i++)
        {
            old[i].delete();
        }

        String name = System.currentTimeMillis() + "_" + counter++;

        this.video = video;
        this.picture = new File(folder, name + ".mjpeg");
        this.sound = new File(folder, name + ".wav");

        this.launch(this::readPicture, "BBS dance preview");
        this.launch(this::readSound, "BBS dance sound");
    }

    public File getVideo()
    {
        return this.video;
    }

    public boolean isFinished()
    {
        return this.finished;
    }

    public int getCount()
    {
        synchronized (this.offsets)
        {
            return this.offsets.size();
        }
    }

    private void launch(Runnable task, String name)
    {
        Thread thread = new Thread(task, name);

        thread.setDaemon(true);
        thread.start();
    }

    private Process start(String... output) throws Exception
    {
        List<String> arguments = new ArrayList<>();

        arguments.add(FFMpegUtils.getFFMPEG().replace("\"", "").trim());
        arguments.add("-nostdin");
        arguments.add("-y");
        arguments.add("-loglevel");
        arguments.add("error");
        arguments.add("-t");
        arguments.add(LIMIT);
        arguments.add("-i");
        arguments.add(this.video.getAbsolutePath());
        arguments.addAll(Arrays.asList(output));

        ProcessBuilder builder = new ProcessBuilder(arguments);

        builder.redirectError(ProcessBuilder.Redirect.DISCARD);

        synchronized (this.processes)
        {
            if (this.closed)
            {
                throw new IllegalStateException("Closed");
            }

            Process process = builder.start();

            this.processes.add(process);

            return process;
        }
    }

    private void readPicture()
    {
        try (OutputStream file = Files.newOutputStream(this.picture.toPath()))
        {
            Process process = this.start("-an", "-sn", "-vf", "fps=" + DanceVideo.RATE + ",scale='min(640,iw)':-2", "-q:v", "5", "-f", "mjpeg", "-");

            try (InputStream stream = new BufferedInputStream(process.getInputStream(), 1 << 20))
            {
                byte[] chunk = new byte[1 << 16];
                long position = 0L;
                long begin = 0L;
                int previous = 0;
                int read;

                while (!this.closed && (read = stream.read(chunk)) != -1)
                {
                    List<long[]> found = new ArrayList<>();

                    for (int i = 0; i < read; i++)
                    {
                        int value = chunk[i] & 0xFF;

                        if (previous == 0xFF && value == 0xD9)
                        {
                            long end = position + i + 1;

                            found.add(new long[] {begin, end - begin});
                            begin = end;
                        }

                        previous = value;
                    }

                    file.write(chunk, 0, read);
                    file.flush();
                    position += read;

                    synchronized (this.offsets)
                    {
                        this.offsets.addAll(found);
                    }
                }
            }
        }
        catch (Exception e)
        {
            if (!this.closed)
            {
                BBSMod.LOGGER.warn("Video dance preview failed: " + e.getMessage());
            }
        }

        this.finished = true;
    }

    private void readSound()
    {
        try
        {
            Process process = this.start("-vn", "-sn", "-ac", "2", "-ar", "44100", "-c:a", "pcm_s16le", this.sound.getAbsolutePath());

            process.getInputStream().close();

            if (process.waitFor() == 0 && !this.closed && this.sound.isFile())
            {
                try (InputStream stream = new BufferedInputStream(new FileInputStream(this.sound)))
                {
                    this.wave = new WaveReader().read(stream);
                    this.voiced = true;
                }
            }
        }
        catch (Exception e)
        {
            if (!this.closed)
            {
                BBSMod.LOGGER.warn("Video dance sound failed: " + e.getMessage());
            }
        }
    }

    public boolean hasSound()
    {
        return this.voiced && !this.closed;
    }

    public boolean saveSound(File target, double from, double length)
    {
        if (!this.hasSound() || !this.sound.isFile())
        {
            return false;
        }

        try (InputStream stream = new BufferedInputStream(new FileInputStream(this.sound)))
        {
            Wave excerpt = new WaveReader().read(stream).excerpt((float) from, (float) (from + length));

            if (excerpt.data.length == 0)
            {
                return false;
            }

            target.getParentFile().mkdirs();
            WaveWriter.write(target, excerpt);

            return true;
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("Video dance sound could not be saved: " + e.getMessage());

            return false;
        }
    }

    public SoundBuffer getSound()
    {
        if (this.buffer == null && this.wave != null && !this.closed)
        {
            this.buffer = new SoundBuffer(Link.bbs("video_dance"), this.wave, null);
            this.wave = null;
        }

        return this.buffer;
    }

    public Texture getFrame(int index)
    {
        long[] place;

        synchronized (this.offsets)
        {
            if (this.offsets.isEmpty() || this.closed)
            {
                return this.texture;
            }

            index = Math.max(0, Math.min(this.offsets.size() - 1, index));
            place = this.offsets.get(index);
        }

        if (index != this.shown)
        {
            try
            {
                this.upload(place);
                this.shown = index;
            }
            catch (Exception e)
            {
                BBSMod.LOGGER.warn("Video dance frame failed: " + e.getMessage());
            }
        }

        return this.texture;
    }

    private void upload(long[] place) throws Exception
    {
        if (this.reader == null)
        {
            this.reader = new RandomAccessFile(this.picture, "r");
        }

        byte[] data = new byte[(int) place[1]];

        this.reader.seek(place[0]);
        this.reader.readFully(data);

        ByteBuffer jpeg = MemoryUtil.memAlloc(data.length);

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer width = stack.mallocInt(1);
            IntBuffer height = stack.mallocInt(1);
            IntBuffer channels = stack.mallocInt(1);

            jpeg.put(data).flip();

            ByteBuffer pixels = STBImage.stbi_load_from_memory(jpeg, width, height, channels, 3);

            if (pixels == null)
            {
                return;
            }

            int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

            if (this.texture == null)
            {
                this.texture = new Texture();
                this.texture.setFilter(GL11.GL_LINEAR);
                this.texture.setFormat(TextureFormat.RGB_U8);
            }

            this.texture.bind();
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            this.texture.uploadTexture(this.texture.target, 0, width.get(0), height.get(0), pixels);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
            STBImage.stbi_image_free(pixels);
        }
        finally
        {
            MemoryUtil.memFree(jpeg);
        }
    }

    public void close()
    {
        synchronized (this.processes)
        {
            this.closed = true;

            for (Process process : this.processes)
            {
                process.destroyForcibly();
            }
        }

        try
        {
            if (this.reader != null)
            {
                this.reader.close();
            }
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("Video dance preview did not close: " + e.getMessage());
        }

        if (this.texture != null)
        {
            this.texture.delete();
            this.texture = null;
        }

        if (this.buffer != null)
        {
            this.buffer.delete();
            this.buffer = null;
        }

        this.wave = null;
        this.picture.delete();
        this.sound.delete();
    }
}
