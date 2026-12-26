package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.dialogue.VoiceFiles;
import mchorse.bbs_mod.film.dialogue.VoiceTranscript;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.dashboard.panels.catalyst.CatalystAudioAnalysis;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AudioSubtitles
{
    private static final long INSTALL_POLL = 200L;

    private static AudioSubtitles current;

    private final UIContext context;
    private final UIFilmPanel panel;
    private final IUIClipsDelegate editor;
    private final Film film;
    private final AudioClip clip;
    private final Link link;
    private final File file;
    private volatile boolean running;
    private volatile double progress;

    private AudioSubtitles(UIContext context, UIFilmPanel panel, IUIClipsDelegate editor, AudioClip clip, Link link, File file)
    {
        this.context = context;
        this.panel = panel;
        this.editor = editor;
        this.film = editor.getFilm();
        this.clip = clip;
        this.link = link;
        this.file = file;
    }

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.camera.subtitles." + id);
    }

    public static UIButton button(AudioClip clip, IUIClipsDelegate editor)
    {
        UIButton button = new UIButton(() -> label(clip), (b) -> click(b, clip, editor));

        button.tooltip(key("extract_tip"));

        return button;
    }

    private static String label(AudioClip clip)
    {
        AudioSubtitles job = current;

        if (job == null || job.clip != clip)
        {
            return key("extract").get();
        }

        if (VoiceFiles.isDownloading())
        {
            return UIVoiceArrange.key("downloading").format(VoiceFiles.getDownloaded() / 1048576L, Math.max(1L, VoiceFiles.getTotal()) / 1048576L).get();
        }

        return job.running ? UIVoiceArrange.key("running").format((int) Math.round(job.progress * 100D)).get() : UIVoiceArrange.key("queued").get();
    }

    private static void click(UIButton button, AudioClip clip, IUIClipsDelegate editor)
    {
        UIContext context = button.getContext();
        AudioSubtitles job = current;

        if (job != null)
        {
            if (job.clip == clip && VoiceFiles.isDownloading())
            {
                VoiceFiles.cancel();
            }
            else
            {
                context.notifyError(key("busy"));
            }

            return;
        }

        if (!VoiceFiles.isSupported())
        {
            context.notifyError(UIVoiceArrange.key("unsupported"));

            return;
        }

        Link link = clip.audio.get();
        File file = link == null ? null : BBSMod.getProvider().getFile(link);

        if (file == null || !file.isFile())
        {
            context.notifyError(key("no_audio"));

            return;
        }

        AudioSubtitles next = new AudioSubtitles(context, button.getParent(UIFilmPanel.class), editor, clip, link, file);

        if (!next.canApply())
        {
            context.notifyError(UIVoiceArrange.key("locked"));

            return;
        }

        VoiceTranscript known = VoiceTranscript.cached(file);

        if (known != null || VoiceFiles.isInstalled() || VoiceFiles.isDownloading())
        {
            next.start(known);

            return;
        }

        IKey message = key("install").format(Math.max(1L, VoiceFiles.getMissingBytes() / 1048576L));

        UIOverlay.addOverlay(context, new UIConfirmOverlayPanel(key("extract"), message, (confirmed) ->
        {
            if (confirmed && current == null)
            {
                VoiceFiles.install();
                next.start(null);
            }
        }));
    }

    private boolean canApply()
    {
        if (this.film == null || this.editor.getFilm() != this.film || !(this.clip.getParent() instanceof Clips clips) || clips.getIndex(this.clip) < 0)
        {
            return false;
        }

        if (this.panel == null)
        {
            return true;
        }

        return !this.panel.isFilmReadOnly() && !this.panel.isRecording() && !this.panel.recorder.isExporting()
            && (!StudioLocks.isShared() || FilmSyncClient.isActive(this.film.getId()));
    }

    private void start(VoiceTranscript known)
    {
        List<String> lines = new ArrayList<>();

        for (Clip other : this.film.camera.get())
        {
            if (other instanceof DialogueClip cue)
            {
                lines.add(cue.line.get());
            }
            else if (other instanceof SubtitleClip subtitle)
            {
                lines.add(subtitle.title.get());
            }
        }

        String language = VoiceTranscript.language(lines);

        current = this;
        UIVoiceArrange.WORKER.submit(() -> this.run(known, language));
    }

    private void run(VoiceTranscript known, String language)
    {
        VoiceTranscript transcript = known;
        CatalystAudioAnalysis.Envelope envelope = null;

        try
        {
            while (transcript == null && VoiceFiles.isDownloading())
            {
                Thread.sleep(INSTALL_POLL);
            }

            if (transcript == null && !VoiceFiles.isInstalled())
            {
                boolean failed = VoiceFiles.hasFailed();

                MinecraftClient.getInstance().execute(() -> this.fail(failed ? UIVoiceArrange.key("failed") : null));

                return;
            }

            this.running = true;

            if (transcript == null)
            {
                transcript = VoiceTranscript.transcribe(this.file, this.link, language, (value) -> this.progress = value);
            }

            envelope = CatalystAudioAnalysis.envelope(this.file.getAbsolutePath());
        }
        catch (Throwable e)
        {
            this.reportFailure(e);

            return;
        }

        VoiceTranscript result = transcript;
        CatalystAudioAnalysis.Envelope levels = envelope;

        MinecraftClient.getInstance().execute(() -> this.apply(result, levels));
    }

    private void reportFailure(Throwable e)
    {
        BBSMod.LOGGER.warn("Failed to extract subtitles from " + this.file.getName() + ": " + e.getMessage());
        MinecraftClient.getInstance().execute(() -> this.fail(UIVoiceArrange.key("unreadable")));
    }

    private void fail(IKey message)
    {
        current = null;

        if (message != null)
        {
            this.context.notifyError(message);
        }
    }

    private void apply(VoiceTranscript transcript, CatalystAudioAnalysis.Envelope envelope)
    {
        current = null;

        if (!this.canApply() || !this.link.equals(this.clip.audio.get()))
        {
            this.context.notifyError(UIVoiceArrange.key("locked"));

            return;
        }

        int start = this.clip.tick.get();
        int end = start + this.clip.duration.get();
        double offset = this.clip.offset.get() / 20D;
        List<VoiceTranscript.Caption> captions = transcript.captions(offset, offset + this.clip.duration.get() / 20D);

        if (captions.isEmpty())
        {
            this.context.notifyError(key("nothing"));

            return;
        }

        Clips clips = (Clips) this.clip.getParent();
        int layer = clips.findEmptyLayer(this.clip.layer.get() + 1, start, end);
        String group = this.clip.link.get().isEmpty() ? UUID.randomUUID().toString() : this.clip.link.get();
        List<Clip> additions = new ArrayList<>();
        int free = start;

        for (int i = 0; i < captions.size(); i++)
        {
            VoiceTranscript.Caption caption = captions.get(i);
            double speech = envelope == null ? caption.from() : envelope.soundStart(caption.from(), caption.to(), UIVoiceArrange.SNAP_DB);
            int from = Math.max(free, start + (int) Math.floor((speech - offset) * 20D));
            int limit = i + 1 < captions.size() ? Math.min(end, start + (int) Math.floor((captions.get(i + 1).from() - offset) * 20D)) : end;
            int to = Math.min(limit, start + (int) Math.ceil((caption.to() + VoiceTranscript.LINGER - offset) * 20D));

            from = Math.min(from, end - 1);
            to = Math.min(end, Math.max(to, from + 1));

            if (from < free)
            {
                break;
            }

            SubtitleClip subtitle = UIVoiceArrange.caption(caption.text(), from, to - from, layer);

            subtitle.link.set(group);
            additions.add(subtitle);
            free = to;
        }

        clips.arrange(additions, () -> this.clip.link.set(group));
        this.context.notifySuccess(key("done").format(additions.size()));
    }
}
