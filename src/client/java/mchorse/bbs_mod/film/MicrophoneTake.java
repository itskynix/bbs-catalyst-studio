package mchorse.bbs_mod.film;

import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.audio.OpenALRecorder;
import mchorse.bbs_mod.ui.film.audio.UIAudioRecorder;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;

import java.io.File;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MicrophoneTake
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<MicrophoneTake> ACTIVE = ConcurrentHashMap.newKeySet();

    private final Film film;
    private final OpenALRecorder recorder;

    private volatile int tick = -1;
    private volatile boolean ended;

    public static MicrophoneTake start(Film film, boolean pausable)
    {
        MicrophoneTake take = new MicrophoneTake(film, pausable);
        Thread thread = new Thread(take::run, "BBS take microphone");

        ACTIVE.add(take);
        thread.setDaemon(true);
        thread.start();

        return take;
    }

    public static void cancelAll()
    {
        for (MicrophoneTake take : ACTIVE)
        {
            take.cancel();
        }
    }

    private MicrophoneTake(Film film, boolean pausable)
    {
        this.film = film;
        this.recorder = new OpenALRecorder(this::save, BBSSettings.audioEditorInput.get())
        {
            @Override
            protected boolean isHeld()
            {
                return super.isHeld() || pausable && MinecraftClient.getInstance().isPaused();
            }
        };

        this.recorder.hold();
    }

    public boolean isActive()
    {
        return !this.ended;
    }

    public void begin(int tick)
    {
        if (this.tick < 0 && !this.ended)
        {
            this.tick = Math.max(0, tick);
            this.recorder.release();
        }
    }

    public void stop()
    {
        if (this.tick < 0)
        {
            this.cancel();
        }
        else if (!this.ended)
        {
            this.ended = true;
            this.recorder.stop();
        }
    }

    public void cancel()
    {
        if (!this.ended)
        {
            this.ended = true;
            this.recorder.cancel();
        }
    }

    private void run()
    {
        try
        {
            this.recorder.run();
        }
        catch (Throwable e)
        {
            LOGGER.error("[BBS film] The microphone could not be recorded", e);
            MinecraftClient.getInstance().execute(() -> notify(UIKeys.FILM_MICROPHONE_FAILED, true));
        }
        finally
        {
            this.ended = true;
            ACTIVE.remove(this);
        }
    }

    private void save(Wave wave)
    {
        if (wave.data.length == 0)
        {
            return;
        }

        String name = UIAudioRecorder.suggestAudioName(this.film);
        File file = new File(BBSMod.getAudioFolder(), name + ".wav");

        try
        {
            file.getParentFile().mkdirs();
            WaveWriter.write(file, wave);
        }
        catch (Exception e)
        {
            throw new IllegalStateException("Couldn't write " + file, e);
        }

        int duration = Math.max(1, Math.round(wave.getDuration() * 20F));

        MinecraftClient.getInstance().execute(() -> this.addClip(name, duration));
    }

    private void addClip(String name, int duration)
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);
        Film opened = panel == null ? null : panel.getData();
        boolean current = opened != null && opened.getId().equals(this.film.getId());
        Film target = current ? opened : this.film;
        AudioClientClip clip = new AudioClientClip();

        clip.audio.set(Link.assets("audio/" + name + ".wav"));
        clip.tick.set(this.tick);
        clip.duration.set(duration);
        clip.layer.set(target.camera.getTopLayer() + 1);
        target.camera.addClip(clip);

        if (current)
        {
            panel.save();
        }

        notify(UIKeys.FILM_MICROPHONE_ADDED.format(name + ".wav"), false);
    }

    private static void notify(IKey message, boolean error)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu != null && error)
        {
            menu.context.notifyError(message);
        }
        else if (menu != null)
        {
            menu.context.notifySuccess(message);
        }
        else if (mc.player != null)
        {
            mc.player.sendMessage(Text.literal(message.get()), true);
        }
    }
}
