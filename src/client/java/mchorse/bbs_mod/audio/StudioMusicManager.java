package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.ogg.VorbisReader;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.dashboard.panels.UICatalystPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UICentralHubPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.hub.UICommunityHubPanel;
import mchorse.bbs_mod.ui.dashboard.panels.motion.UIMMotionPanel;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureManagerPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.utils.MathUtils;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class StudioMusicManager
{
    public enum Category
    {
        HUB("hub"),
        OOBE("oobe"),
        CATALYST("catalyst"),
        FILM("film"),
        WORKSHOP("workshop");

        public final String id;

        Category(String id)
        {
            this.id = id;
        }
    }

    private static final StudioMusicManager INSTANCE = new StudioMusicManager();

    private static final float CROSSFADE_SECONDS = 1.2F;
    private static final float DUCK_SECONDS = 0.4F;

    public static StudioMusicManager get()
    {
        return INSTANCE;
    }

    public static Category categoryOf(UIDashboardPanel panel)
    {
        if (panel instanceof UICentralHubPanel || panel instanceof UICommunityHubPanel)
        {
            return Category.HUB;
        }
        else if (panel instanceof UICatalystPanel)
        {
            return Category.CATALYST;
        }
        else if (panel instanceof UIFilmPanel || panel instanceof UIMMotionPanel)
        {
            return Category.FILM;
        }
        else if (panel instanceof UIParticleSchemePanel || panel instanceof UIModelBlockPanel || panel instanceof UITextureManagerPanel)
        {
            return Category.WORKSHOP;
        }

        return null;
    }

    private static class Voice
    {
        final Category category;
        int index;
        Link link;
        SoundBuffer buffer;
        SoundPlayer player;
        float level;
        float target = 1F;
        volatile Wave decoded;
        volatile boolean loading;
        boolean failed;
        int retries;
        long retryAt;

        Voice(Category category)
        {
            this.category = category;
        }

        void release()
        {
            if (this.player != null)
            {
                this.player.stop();
                this.player.delete();
                this.player = null;
            }

            if (this.buffer != null)
            {
                this.buffer.delete();
                this.buffer = null;
            }
        }
    }

    private final Map<Category, List<Link>> tracks = new EnumMap<>(Category.class);
    private final List<Voice> leaving = new ArrayList<>();

    private Voice current;
    private Category wanted;
    private float duck = 1F;
    private boolean ducked;
    private boolean unclaimed;
    private long last;

    private StudioMusicManager()
    {
        for (Category category : Category.values())
        {
            List<Link> list = new ArrayList<>();

            list.add(Link.bbs("sounds/studio_music/" + category.id + ".ogg"));
            this.tracks.put(category, list);
        }
    }

    public void addTrack(Category category, Link link)
    {
        this.tracks.get(category).add(link);
    }

    public void setCategory(Category category)
    {
        if (category == null)
        {
            return;
        }

        this.unclaimed = false;

        if (category == this.wanted)
        {
            return;
        }

        this.wanted = category;
    }

    public void setDucked(boolean ducked)
    {
        this.ducked = ducked;
    }

    public void stopUnlessTaken()
    {
        this.unclaimed = true;

        net.minecraft.client.MinecraftClient.getInstance().send(() ->
        {
            if (this.unclaimed)
            {
                this.unclaimed = false;
                this.stop();
            }
        });
    }

    public void stop()
    {
        this.wanted = null;
        this.releaseAll();
    }

    private void releaseAll()
    {
        if (this.current != null)
        {
            this.current.release();
            this.current = null;
        }

        for (Voice voice : this.leaving)
        {
            voice.release();
        }

        this.leaving.clear();
        this.last = 0L;
    }

    public void frame()
    {
        long now = System.nanoTime();
        float dt = this.last == 0L ? 0F : Math.min(0.1F, (now - this.last) / 1.0E9F);

        this.last = now;

        if (!BBSSettings.studioMusicEnabled.get() || this.wanted == null)
        {
            if (this.current != null || !this.leaving.isEmpty())
            {
                this.releaseAll();
            }

            return;
        }

        if (this.current == null || this.current.category != this.wanted)
        {
            if (this.current != null)
            {
                this.current.target = 0F;
                this.leaving.add(this.current);
            }

            this.current = new Voice(this.wanted);
        }

        this.duck = MathUtils.clamp(this.duck + (this.ducked ? -dt : dt) / DUCK_SECONDS, 0F, 1F);

        this.update(this.current, dt);

        for (int i = this.leaving.size() - 1; i >= 0; i--)
        {
            Voice voice = this.leaving.get(i);

            this.update(voice, dt);

            if (voice.level <= 0F)
            {
                voice.release();
                this.leaving.remove(i);
            }
        }
    }

    private float base(Category category)
    {
        return MathUtils.clamp(category == Category.HUB || category == Category.OOBE ?BBSSettings.welcomeMusicVolume.get() : BBSSettings.studioMusicVolume.get(), 0F, 1F);
    }

    private void update(Voice voice, float dt)
    {
        voice.level = MathUtils.clamp(voice.level + (voice.target > voice.level ? dt : -dt) / CROSSFADE_SECONDS, 0F, 1F);

        List<Link> list = this.tracks.get(voice.category);

        if (voice.player == null)
        {
            if (voice.target > 0F && !voice.failed && System.nanoTime() >= voice.retryAt && alReady())
            {
                this.load(voice, list);
            }

            return;
        }

        voice.player.setVolume(this.base(voice.category) * voice.level * this.duck);

        if (list.size() > 1 && voice.target > 0F && !voice.player.isPlaying())
        {
            voice.release();
            voice.index = (voice.index + 1) % list.size();
            voice.decoded = null;
        }
    }

    private static boolean alReady()
    {
        try
        {
            return org.lwjgl.openal.AL.getCapabilities() != null;
        }
        catch (Throwable e)
        {
            return false;
        }
    }

    private void retryLater(Voice voice, Wave wave, Throwable e)
    {
        if (++voice.retries > 5)
        {
            voice.failed = true;
            BBSMod.LOGGER.warn("The studio music " + voice.category.id + " could not be started", e);

            return;
        }

        voice.decoded = wave;
        voice.retryAt = System.nanoTime() + 1_000_000_000L;
    }

    private void load(Voice voice, List<Link> list)
    {
        if (voice.decoded != null)
        {
            Wave wave = voice.decoded;

            voice.decoded = null;

            try
            {
                voice.buffer = new SoundBuffer(voice.link, wave, null);
                voice.player = new SoundPlayer(voice.buffer).configure2DStereo();

                if (!voice.player.isValid())
                {
                    throw new IllegalStateException("No OpenAL source for the studio music");
                }

                voice.player.setLooping(list.size() == 1);
                voice.player.setVolume(0F);
                voice.player.play();
            }
            catch (Throwable e)
            {
                voice.release();
                this.retryLater(voice, wave, e);
            }

            return;
        }

        if (voice.loading)
        {
            return;
        }

        voice.link = list.get(voice.index % list.size());
        voice.loading = true;

        Link link = voice.link;
        Thread thread = new Thread(() ->
        {
            try
            {
                Wave wave = decode(link);

                if (wave == null)
                {
                    voice.failed = true;
                }
                else
                {
                    voice.decoded = wave;
                }
            }
            catch (Throwable e)
            {
                voice.failed = true;
            }
            finally
            {
                voice.loading = false;
            }
        }, "BBS-StudioMusic");

        thread.setDaemon(true);
        thread.start();
    }

    private static Wave decode(Link link) throws Exception
    {
        try (InputStream stream = BBSMod.class.getResourceAsStream("/assets/bbs/" + link.path))
        {
            if (stream != null)
            {
                Wave wave = VorbisReader.read(link, stream);

                return wave == null ? null : wave.normalize();
            }
        }

        if (BBSMod.getProvider() != null && BBSMod.getProvider().hasAsset(link))
        {
            return AudioReader.read(BBSMod.getProvider(), link);
        }

        return null;
    }
}
