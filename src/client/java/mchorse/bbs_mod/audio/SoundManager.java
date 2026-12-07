package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.IOUtils;
import mchorse.bbs_mod.utils.watchdog.IWatchDogListener;
import mchorse.bbs_mod.utils.watchdog.WatchDogEvent;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.video.VideoPlayer;

import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SoundManager implements IWatchDogListener
{
    private static final long OWNED_IDLE_MS = 5_000;

    private long lastErrorLog;
    private AssetProvider provider;
    private Map<Link, SoundBuffer> buffers = new HashMap<>();
    private List<SoundPlayer> sounds = new ArrayList<>();
    private final Set<Link> loadingBuffers = Collections.synchronizedSet(new HashSet<>());
    private final Map<Link, Wave> pendingWaves = new HashMap<>();

    public SoundManager(AssetProvider provider)
    {
        this.provider = provider;
    }

    public Collection<SoundPlayer> getPlayers()
    {
        return this.sounds;
    }

    public boolean isBufferLoaded(Link link)
    {
        if (link == null)
        {
            return true;
        }

        synchronized (this.pendingWaves)
        {
            if (this.pendingWaves.containsKey(link))
            {
                return true;
            }
        }

        return this.buffers.containsKey(link);
    }

    public void preload(Link link)
    {
        if (link == null || this.buffers.containsKey(link) || this.loadingBuffers.contains(link))
        {
            return;
        }

        synchronized (this.pendingWaves)
        {
            if (this.pendingWaves.containsKey(link))
            {
                return;
            }
        }

        this.loadingBuffers.add(link);
        Thread loader = new Thread(() ->
        {
            try
            {
                Wave wave = AudioReader.read(this.provider, link);
                if (wave != null && (wave.bitsPerSample != 16 || wave.numChannels > 2 || wave.sampleRate > 48000 || wave.audioFormat != 1))
                {
                    wave = wave.normalize();
                }
                synchronized (this.pendingWaves)
                {
                    this.pendingWaves.put(link, wave);
                }
            }
            catch (Exception e)
            {
                BBSMod.LOGGER.error("Failed to preload audio for " + link, e);
                synchronized (this.pendingWaves)
                {
                    this.pendingWaves.put(link, null);
                }
            }
            finally
            {
                this.loadingBuffers.remove(link);
            }
        }, "BBS-AudioPreloader-" + (link.path != null ? link.path : "audio"));
        loader.setDaemon(true);
        loader.start();
    }

    public SoundBuffer load(Link link, boolean includeWaveform)
    {
        try
        {
            Wave wave = AudioReader.read(this.provider, link);

            if (wave != null && (wave.bitsPerSample != 16 || wave.numChannels > 2 || wave.sampleRate > 48000 || wave.audioFormat != 1))
            {
                wave = wave.normalize();
            }

            Waveform waveform = null;

            if (includeWaveform && wave != null)
            {
                waveform = new Waveform();
                waveform.generate(wave, this.readColorCodes(link), BBSSettings.audioWaveformDensity.get(), 40);
            }

            SoundBuffer buffer = new SoundBuffer(link, wave, waveform);

            this.buffers.put(link, buffer);

            System.out.println("Sound \"" + link + "\" was loaded!");

            return buffer;
        }
        catch (Exception e)
        {
            this.buffers.put(link, null);

            e.printStackTrace();
        }

        return null;
    }

    public List<ColorCode> readColorCodes(Link link)
    {
        try (InputStream stream = this.provider.getAsset(new Link(link.source, link.path + ".json")))
        {
            String string = IOUtils.readText(stream);
            ListType data = DataToString.listFromString(string);

            if (data != null && !data.isEmpty())
            {
                List<ColorCode> colorCodes = new ArrayList<>();

                for (BaseType type : data)
                {
                    if (!type.isList())
                    {
                        continue;
                    }

                    ColorCode colorCode = new ColorCode();

                    colorCode.fromData(type.asList());
                    colorCodes.add(colorCode);
                }

                if (!colorCodes.isEmpty())
                {
                    return colorCodes;
                }
            }
        }
        catch (IOException e)
        {}

        return null;
    }

    public void saveColorCodes(Link link, List<ColorCode> colorCodes)
    {
        File file = this.provider.getFile(link);

        if (file != null)
        {
            ListType data = new ListType();

            for (ColorCode color : colorCodes)
            {
                data.add(color.toData());
            }

            try
            {
                IOUtils.writeText(file, DataToString.toString(data, true));
            }
            catch (IOException e)
            {
                e.printStackTrace();
            }
        }
    }

    public boolean isLoading(Link link)
    {
        return link != null && this.loadingBuffers.contains(link);
    }

    public SoundBuffer get(Link link, boolean includeWaveform)
    {
        synchronized (this.pendingWaves)
        {
            if (this.pendingWaves.containsKey(link))
            {
                Wave wave = this.pendingWaves.remove(link);
                this.loadingBuffers.remove(link);

                if (wave != null)
                {
                    try
                    {
                        Waveform waveform = null;
                        if (includeWaveform)
                        {
                            waveform = new Waveform();
                            waveform.generate(wave, this.readColorCodes(link), BBSSettings.audioWaveformDensity.get(), 40);
                        }
                        SoundBuffer buffer = new SoundBuffer(link, wave, waveform);
                        this.buffers.put(link, buffer);
                        System.out.println("Sound \"" + link + "\" was loaded asynchronously!");
                        return buffer;
                    }
                    catch (Throwable t)
                    {
                        BBSMod.LOGGER.error("Failed to initialize SoundBuffer for " + link, t);
                        this.buffers.put(link, null);
                        return null;
                    }
                }
                else
                {
                    this.buffers.put(link, null);
                    return null;
                }
            }
        }

        if (this.buffers.containsKey(link))
        {
            SoundBuffer player = this.buffers.get(link);

            if (player != null && player.isValid() && includeWaveform && player.getWaveform() == null && player.getWave() != null)
            {
                try
                {
                    Waveform waveform = new Waveform();

                    waveform.generate(player.getWave(), this.readColorCodes(link), BBSSettings.audioWaveformDensity.get(), 40);
                    player.setWaveform(waveform);

                    return player;
                }
                catch (Throwable t)
                {
                    BBSMod.LOGGER.error("Failed to generate waveform for " + link, t);
                }
            }

            if (player != null && (!player.isValid() || (includeWaveform && player.getWaveform() == null)))
            {
                this.detachBuffer(player);
                player.delete();
                this.buffers.remove(link);

                return this.load(link, includeWaveform);
            }

            return player;
        }

        if (this.loadingBuffers.contains(link))
        {
            return null;
        }

        boolean recording = BBSModClient.getVideoRecorder().isRecording() || VideoPlayer.forcedRecording;
        String pathLower = link != null && link.path != null ? link.path.toLowerCase(Locale.ROOT) : "";
        if (!recording && !includeWaveform && AudioReader.isVideo(pathLower))
        {
            this.loadingBuffers.add(link);
            Thread loader = new Thread(() ->
            {
                try
                {
                    Wave wave = AudioReader.read(this.provider, link);
                    if (wave != null && (wave.bitsPerSample != 16 || wave.numChannels > 2 || wave.sampleRate > 48000 || wave.audioFormat != 1))
                    {
                        wave = wave.normalize();
                    }
                    synchronized (this.pendingWaves)
                    {
                        this.pendingWaves.put(link, wave);
                    }
                }
                catch (Exception e)
                {
                    BBSMod.LOGGER.error("Failed to load video audio for " + link, e);
                    synchronized (this.pendingWaves)
                    {
                        this.pendingWaves.put(link, null);
                    }
                }
            }, "BBS-AudioLoader-" + (link != null ? link.path : "video"));
            loader.setDaemon(true);
            loader.start();

            return null;
        }

        return this.load(link, includeWaveform);
    }

    public SoundPlayer play(Link link)
    {
        SoundBuffer buffer = this.get(link, false);

        if (buffer != null)
        {
            SoundPlayer player = new SoundPlayer(buffer);

            player.play();
            this.sounds.add(player);

            return player;
        }

        return null;
    }

    public SoundPlayer playUnique(Object owner, Link link)
    {
        Iterator<SoundPlayer> it = this.sounds.iterator();

        while (it.hasNext())
        {
            SoundPlayer player = it.next();

            if (player.getOwner() != owner)
            {
                continue;
            }

            if (!player.isValid())
            {
                player.delete();
                it.remove();
                break;
            }

            if (player.getBuffer() != null && player.getBuffer().getId().equals(link))
            {
                player.refresh();

                return player;
            }

            player.stop();
            player.delete();
            it.remove();

            break;
        }

        SoundBuffer buffer = this.get(link, true);

        if (buffer != null)
        {
            SoundPlayer player = new SoundPlayer(buffer).unique().owner(owner);

            player.setRelative(true);
            player.play();
            this.sounds.add(player);

            return player;
        }

        return null;
    }

    public void stopOwned(Object owner)
    {
        Iterator<SoundPlayer> it = this.sounds.iterator();

        while (it.hasNext())
        {
            SoundPlayer player = it.next();

            if (player.getOwner() == owner)
            {
                player.stop();
                player.delete();
                it.remove();
            }
        }
    }

    public void stop(Link link)
    {
        Iterator<SoundPlayer> it = this.sounds.iterator();

        while (it.hasNext())
        {
            SoundPlayer player = it.next();

            if (player.getBuffer().getId().equals(link))
            {
                player.stop();
                player.delete();

                it.remove();
            }
        }
    }

    public void update()
    {
        mchorse.bbs_mod.forms.renderers.AudioFormRenderer.updateActiveRenderers();

        long now = System.currentTimeMillis();
        Iterator<SoundPlayer> it = this.sounds.iterator();

        while (it.hasNext())
        {
            SoundPlayer player = it.next();
            boolean orphaned = player.getOwner() != null && now - player.getLastUsed() > OWNED_IDLE_MS;

            if (!player.isValid() || player.canBeRemoved() || orphaned)
            {
                player.stop();
                player.delete();
                it.remove();
            }
            else
            {
                player.updateRamp();
            }
        }

        this.drainErrors();
    }

    public void deleteSounds()
    {
        mchorse.bbs_mod.forms.renderers.AudioFormRenderer.stopAll();

        for (SoundPlayer player : this.sounds)
        {
            if (player != null)
            {
                player.delete();
            }
        }

        this.sounds.clear();

        for (SoundBuffer buffer : this.buffers.values())
        {
            if (buffer != null)
            {
                buffer.delete();
            }
        }

        this.buffers.clear();
        this.loadingBuffers.clear();
        synchronized (this.pendingWaves)
        {
            this.pendingWaves.clear();
        }
    }

    public void deleteSound(Link audio)
    {
        SoundBuffer buffer = this.buffers.remove(audio);

        if (buffer != null)
        {
            this.detachBuffer(buffer);
            buffer.delete();
        }
    }

    private void detachBuffer(SoundBuffer buffer)
    {
        Iterator<SoundPlayer> it = this.sounds.iterator();

        while (it.hasNext())
        {
            SoundPlayer player = it.next();

            if (player.getBuffer() == buffer)
            {
                player.stop();
                player.delete();
                it.remove();
            }
        }
    }

    private void drainErrors()
    {
        int error;

        try
        {
            if (AL.getCapabilities() == null)
            {
                return;
            }

            error = AL10.alGetError();
        }
        catch (Throwable t)
        {
            return;
        }

        if (error != AL10.AL_NO_ERROR && System.currentTimeMillis() - this.lastErrorLog > 2000L)
        {
            this.lastErrorLog = System.currentTimeMillis();
            BBSMod.LOGGER.warn("Cleared pending OpenAL error 0x" + Integer.toHexString(error) + " left by BBS audio");
        }
    }

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        if (!Files.isRegularFile(path))
        {
            return;
        }

        Link link = BBSMod.getProvider().getLink(path.toFile());
        String pathLower = link.path.toLowerCase();

        if (!(pathLower.endsWith(".ogg") || pathLower.endsWith(".wav") || pathLower.endsWith(".mp3")))
        {
            return;
        }

        if (this.buffers.containsKey(link))
        {
            this.stop(link);

            SoundBuffer buffer = this.buffers.remove(link);

            if (buffer != null)
            {
                buffer.delete();
            }
        }
    }
}