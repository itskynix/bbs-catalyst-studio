package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.dialogue.ScriptParser;
import mchorse.bbs_mod.film.dialogue.VoiceFiles;
import mchorse.bbs_mod.film.dialogue.VoiceTranscript;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.dashboard.panels.catalyst.CatalystAudioAnalysis;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.clips.Clip;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

public final class UIVoiceArrange extends UIOverlayPanel
{
    private static final double MIN_SCORE = 0.5D;
    private static final double SNAP_DB = -50D;
    private static final double SNAP_BACK = 0.8D;
    private static final Pattern ALIAS = Pattern.compile("([\\p{L}]+)['’\\p{L}]*\\s*\\(([^)]+)\\)");
    private static final double SNAP_FORWARD = 0.8D;
    private static final double LEAD = 0.05D;
    private static final double TAIL = 0.1D;
    private static final int MENU_LIMIT = 80;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable ->
    {
        Thread thread = new Thread(runnable, "BBS voice match");

        thread.setDaemon(true);

        return thread;
    });

    private final UIFilmPanel panel;
    private final Film film;
    private final List<Voice> voices = new ArrayList<>();
    private final List<File> files = new ArrayList<>();
    private final UIScrollView rows = UI.scrollView(5, 4);
    private final UIButton download;
    private boolean resequence = true;
    private boolean subtitles = true;
    private double gap = 0.25D;

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.camera.voice." + id);
    }

    public static void open(UIFilmPanel panel)
    {
        if (panel.getData() == null || panel.isFilmReadOnly() || panel.isRecording() || panel.recorder.isExporting())
        {
            panel.getContext().notifyError(key("locked"));
            return;
        }

        if (!VoiceFiles.isSupported())
        {
            panel.getContext().notifyError(key("unsupported"));
            return;
        }

        for (Clip clip : panel.getData().camera.get())
        {
            if (clip instanceof DialogueClip cue && !cue.speaker.get().isBlank())
            {
                UIOverlay.addOverlay(panel.getContext(), new UIVoiceArrange(panel), 0.8F, 0.7F);
                return;
            }
        }

        panel.getContext().notifyError(key("empty"));
    }

    private UIVoiceArrange(UIFilmPanel panel)
    {
        super(key("title"));
        this.panel = panel;
        this.film = panel.getData();
        this.scanFiles();
        this.collect();

        UIButton help = new UIButton(IKey.raw("?"), b -> UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(key("title"), key("help"))));
        UIToggle sequence = new UIToggle(key("sequence"), true, b -> this.resequence = b.getValue());
        UIToggle subtitle = new UIToggle(key("subtitles"), true, b -> this.subtitles = b.getValue());
        UIToggle gpu = new UIToggle(key("gpu"), VoiceFiles.useGpu(), b ->
        {
            if (BBSSettings.audioVoiceGpu != null)
            {
                BBSSettings.audioVoiceGpu.set(b.getValue());
            }
        });
        UITrackpad pause = new UITrackpad(v -> this.gap = v).limit(0, 10).increment(0.05D);
        pause.setValue(this.gap);
        pause.tooltip(key("gap"));
        gpu.tooltip(key("gpu_tip"));
        subtitle.tooltip(key("subtitles_tip"));

        this.download = new UIButton(() -> VoiceFiles.isDownloading() ? key("cancel").get() : key("download").format(Math.max(1L, VoiceFiles.getMissingBytes() / 1048576L)).get(), b ->
        {
            if (VoiceFiles.isDownloading())
            {
                VoiceFiles.cancel();
            }
            else
            {
                VoiceFiles.install();
            }
        });
        UIElement install = UI.row(UI.label(() -> this.installStatus()), gpu.w(230), this.download.w(170));
        UIButton apply = new UIButton(key("apply"), b -> this.applyClips()).primary();

        UIElement head = UI.row(UI.label(key("speaker")).w(90), UI.label(key("file")), UI.label(key("result")).w(220));
        head.relative(this.content).x(6).y(5).w(1F, -12).h(16);
        this.rows.relative(this.content).x(6).y(24).w(1F, -12).h(1F, -108);
        install.relative(this.content).x(6).y(1F, -78).w(1F, -12).h(20);
        UIElement options = UI.row(sequence.w(230), subtitle.w(190), UI.label(key("gap")), pause.w(56), help.w(20));
        options.relative(this.content).x(6).y(1F, -52).w(1F, -12).h(20);
        UIElement bottom = UI.row(apply);
        bottom.relative(this.content).x(6).y(1F, -26).w(1F, -12).h(20);
        this.content.add(head, this.rows, install, options, bottom);

        for (Voice voice : this.voices)
        {
            this.addRow(voice);
        }

        this.rows.resize();
    }

    @Override
    public void render(UIContext context)
    {
        this.download.setVisible(VoiceFiles.isDownloading() || !VoiceFiles.isInstalled());
        super.render(context);
    }

    private String installStatus()
    {
        if (VoiceFiles.isDownloading())
        {
            long total = Math.max(1L, VoiceFiles.getTotal());

            return key("downloading").format(VoiceFiles.getDownloaded() / 1048576L, total / 1048576L).get();
        }

        if (VoiceFiles.isInstalled())
        {
            return key(VoiceFiles.useGpu() ? "ready_gpu" : "ready_cpu").get();
        }

        return key(VoiceFiles.hasFailed() ? "failed" : "missing").get();
    }

    private void scanFiles()
    {
        Path root = BBSMod.getAudioFolder().toPath();

        if (!Files.isDirectory(root))
        {
            return;
        }

        try (Stream<Path> walk = Files.walk(root, 4))
        {
            walk.filter(Files::isRegularFile).forEach(path ->
            {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);

                if (name.endsWith(".wav") || name.endsWith(".mp3") || name.endsWith(".ogg"))
                {
                    this.files.add(path.toFile());
                }
            });
        }
        catch (Exception ignored)
        {}

        this.files.sort(Comparator.comparing(file -> file.getName().toLowerCase(Locale.ROOT)));
    }

    private static String stem(File file)
    {
        String name = file.getName();
        int dot = name.lastIndexOf('.');

        return VoiceTranscript.fold(dot > 0 ? name.substring(0, dot) : name);
    }

    private void collect()
    {
        List<DialogueClip> cues = new ArrayList<>();

        for (Clip clip : this.film.camera.get())
        {
            if (clip instanceof DialogueClip cue && !cue.speaker.get().isBlank())
            {
                cues.add(cue);
            }
        }

        cues.sort(Comparator.comparingInt((DialogueClip c) -> c.tick.get()).thenComparingInt(c -> c.layer.get()));
        Map<String, Voice> map = new LinkedHashMap<>();

        for (DialogueClip cue : cues)
        {
            String name = ScriptParser.normalize(cue.speaker.get());

            map.computeIfAbsent(name, k -> new Voice(cue.speaker.get().strip(), VoiceTranscript.fold(cue.speaker.get()))).lines.add(cue);
        }

        Map<String, Set<String>> aliases = new HashMap<>();

        for (DialogueClip cue : cues)
        {
            for (String text : new String[] {cue.speaker.get(), cue.line.get(), cue.note.get()})
            {
                Matcher matcher = ALIAS.matcher(text);

                while (matcher.find())
                {
                    String actor = VoiceTranscript.fold(matcher.group(2));

                    if (!actor.isEmpty())
                    {
                        aliases.computeIfAbsent(VoiceTranscript.fold(matcher.group(1)), k -> new HashSet<>()).add(actor);
                    }
                }
            }
        }

        for (Voice voice : map.values())
        {
            Set<String> names = new HashSet<>();

            names.add(voice.key);
            names.addAll(aliases.getOrDefault(voice.key, Set.of()));

            for (DialogueClip cue : voice.lines)
            {
                names.add(VoiceTranscript.fold(cue.actor.get()));
            }

            names.remove("");

            for (File file : this.files)
            {
                String stem = stem(file);

                for (String name : names)
                {
                    if (stem.equals(name) || stem.startsWith(name) && stem.substring(name.length()).chars().allMatch(Character::isDigit))
                    {
                        voice.candidates.add(file);
                        break;
                    }
                }
            }

            if (voice.candidates.size() == 1)
            {
                voice.pick(voice.candidates.get(0));
            }

            this.voices.add(voice);
        }
    }

    private void addRow(Voice voice)
    {
        UIButton file = new UIButton(() -> voice.file == null ? key(voice.candidates.size() > 1 ? "choose_many" : "choose").get() : voice.file.getName(), b -> this.choose(voice));

        this.rows.add(UI.row(UI.label(IKey.raw(voice.name)).w(90), file, UI.label(() -> voice.status()).w(220)));
    }

    private void choose(Voice voice)
    {
        this.getContext().replaceContextMenu(menu ->
        {
            menu.action(Icons.NONE, key("clear"), () -> voice.pick(null));

            for (File file : voice.candidates)
            {
                menu.action(Icons.SOUND, IKey.raw(file.getName()), () -> voice.pick(file));
            }

            int count = 0;

            for (File file : this.files)
            {
                if (!voice.candidates.contains(file) && count++ < MENU_LIMIT)
                {
                    menu.action(Icons.SOUND, IKey.raw(file.getName()), () -> voice.pick(file));
                }
            }
        });
    }

    private void applyClips()
    {
        if (this.panel.getData() != this.film || this.panel.isFilmReadOnly() || this.panel.isRecording() || this.panel.recorder.isExporting()
            || StudioLocks.isShared() && !FilmSyncClient.isActive(this.film.getId()))
        {
            this.getContext().notifyError(key("locked"));
            return;
        }

        Map<DialogueClip, Found> assigned = new LinkedHashMap<>();
        Map<DialogueClip, Voice> owners = new LinkedHashMap<>();
        boolean busy = false;

        for (Voice voice : this.voices)
        {
            if (voice.file == null)
            {
                continue;
            }

            Map<DialogueClip, Found> found = voice.matches;

            if (found == null)
            {
                busy = busy || voice.state == State.RUNNING || voice.state == State.QUEUED;
                continue;
            }

            for (Map.Entry<DialogueClip, Found> entry : found.entrySet())
            {
                assigned.put(entry.getKey(), entry.getValue());
                owners.put(entry.getKey(), voice);
            }
        }

        if (busy)
        {
            this.getContext().notifyError(key("wait"));
            return;
        }

        if (assigned.isEmpty())
        {
            this.getContext().notifyError(key("nothing"));
            return;
        }

        List<DialogueClip> order = new ArrayList<>();

        for (Voice voice : this.voices)
        {
            order.addAll(voice.lines);
        }

        order.sort(Comparator.comparingInt((DialogueClip c) -> c.tick.get()).thenComparingInt(c -> c.layer.get()));

        int top = this.film.camera.getTopLayer();
        Map<Voice, Integer> layers = new LinkedHashMap<>();

        for (Voice voice : owners.values())
        {
            layers.putIfAbsent(voice, top + 1 + layers.size());
        }

        int captions = top + 1 + layers.size();
        int pause = (int) Math.round(this.gap * 20D);
        List<Clip> additions = new ArrayList<>();
        int voiced = 0;
        List<Runnable> changes = new ArrayList<>();
        int next = order.get(0).tick.get();

        for (DialogueClip cue : order)
        {
            Found found = assigned.get(cue);
            double[] segment = found == null ? null : found.segment();
            int tick = this.resequence ? next : cue.tick.get();
            int duration = segment == null ? cue.duration.get() : Math.max(1, (int) Math.ceil((segment[1] - segment[0]) * 20D));

            if (this.resequence)
            {
                next = tick + duration + pause;
            }

            String link = segment == null ? cue.link.get() : java.util.UUID.randomUUID().toString();

            if (segment != null)
            {
                Voice voice = owners.get(cue);
                AudioClientClip clip = new AudioClientClip();

                clip.tick.set(tick);
                clip.duration.set(duration);
                clip.layer.set(layers.get(voice));
                clip.offset.set((int) Math.floor(segment[0] * 20D));
                clip.audio.set(link(voice.file));
                clip.link.set(link);
                additions.add(clip);
                voiced++;

                if (this.subtitles)
                {
                    for (int i = 0; i < found.parts().size(); i++)
                    {
                        double[] time = found.times().get(i);
                        int from = tick + Math.max(0, (int) Math.round((time[0] - segment[0]) * 20D));
                        int to = i == found.parts().size() - 1 ? tick + duration : tick + Math.max(0, (int) Math.round((time[1] - segment[0]) * 20D));

                        from = Math.min(from, tick + duration - 1);
                        to = Math.min(Math.max(to, from + 1), tick + duration);
                        SubtitleClip caption = caption(found.parts().get(i), from, to - from, captions);

                        caption.link.set(link);
                        additions.add(caption);
                    }
                }
            }

            int finalTick = tick;
            int finalDuration = duration;

            changes.add(() ->
            {
                cue.tick.set(finalTick);
                cue.duration.set(finalDuration);
                cue.link.set(link);
            });
        }

        this.film.camera.arrange(additions, () -> changes.forEach(Runnable::run));
        this.close();
        this.panel.showPanel(this.panel.cameraEditor);
        this.panel.getContext().notifySuccess(key("done").format(voiced, order.size() - voiced));
    }

    private static SubtitleClip caption(String text, int tick, int duration, int layer)
    {
        SubtitleClip clip = new SubtitleClip();
        float ui = BBSModClient.getCustomGUIScale();
        float scale = Math.max(2F, Math.min(8F, (ui > 0F ? ui : BBSModClient.getGUIScale()) * 2F));
        Placement placement = new Placement(scale);

        placement.windowX = 0.5F;
        placement.windowY = 0.94F;
        placement.anchorX = 0.5F;
        placement.anchorY = 1F;
        clip.placement.set(placement);
        clip.title.set(text);
        clip.fontSize.set(9);
        clip.background.set(0x99000000);
        clip.backgroundOffset.set(3F);
        clip.maxWidth.set(Math.round(1440F / scale));
        clip.tick.set(tick);
        clip.duration.set(Math.max(1, duration));
        clip.layer.set(layer);

        return clip;
    }

    private record Found(double[] segment, List<String> parts, List<double[]> times)
    {}

    private static Link link(File file)
    {
        Path root = BBSMod.getAudioFolder().toPath();
        String relative = root.relativize(file.toPath()).toString().replace('\\', '/');

        return Link.assets("audio/" + relative);
    }

    private enum State
    {
        NONE, WAITING, QUEUED, RUNNING, DONE, FAILED
    }

    private static final class Voice
    {
        final String name;
        final String key;
        final List<DialogueClip> lines = new ArrayList<>();
        final List<File> candidates = new ArrayList<>();
        volatile State state = State.NONE;
        volatile double progress;
        volatile Map<DialogueClip, Found> matches;
        File file;
        private boolean cacheChecked;
        private int ticket;

        Voice(String name, String key)
        {
            this.name = name;
            this.key = key;
        }

        synchronized void pick(File chosen)
        {
            this.file = chosen;
            this.matches = null;
            this.progress = 0D;
            this.ticket++;
            this.cacheChecked = false;
            this.state = chosen == null ? State.NONE : State.WAITING;
            this.start();
        }

        private synchronized void start()
        {
            if (this.state != State.WAITING || this.file == null)
            {
                return;
            }

            File chosen = this.file;
            boolean ready = VoiceFiles.isInstalled() && !VoiceFiles.isDownloading();

            if (!ready && this.cacheChecked)
            {
                return;
            }

            this.cacheChecked = true;
            VoiceTranscript known = VoiceTranscript.cached(chosen);

            if (known == null && !ready)
            {
                return;
            }

            int mine = this.ticket;
            List<DialogueClip> cues = new ArrayList<>(this.lines);

            this.state = State.QUEUED;
            WORKER.submit(() ->
            {
                if (mine != this.ticket)
                {
                    return;
                }

                this.state = State.RUNNING;

                try
                {
                    VoiceTranscript transcript = known != null ? known : VoiceTranscript.transcribe(chosen, link(chosen), VoiceTranscript.language(cues.stream().map(c -> c.line.get()).toList()), p ->
                    {
                        if (mine == this.ticket)
                        {
                            this.progress = p;
                        }
                    });
                    Map<DialogueClip, Found> found = match(transcript, cues, chosen);

                    synchronized (this)
                    {
                        if (mine == this.ticket)
                        {
                            this.matches = found;
                            this.state = State.DONE;
                        }
                    }
                }
                catch (Throwable e)
                {
                    BBSMod.LOGGER.warn("Voice match failed for " + chosen.getName() + ": " + e.getMessage());

                    synchronized (this)
                    {
                        if (mine == this.ticket)
                        {
                            this.state = State.FAILED;
                        }
                    }
                }
            });
        }

        private static Map<DialogueClip, Found> match(VoiceTranscript transcript, List<DialogueClip> cues, File file)
        {
            CatalystAudioAnalysis.Envelope envelope = CatalystAudioAnalysis.envelope(file.getAbsolutePath());
            Map<DialogueClip, Found> found = new LinkedHashMap<>();

            for (DialogueClip cue : cues)
            {
                VoiceTranscript.Match match = transcript.find(cue.line.get());

                if (match == null || match.score() < MIN_SCORE)
                {
                    continue;
                }

                List<String> parts = VoiceTranscript.chunks(cue.line.get());

                found.put(cue, new Found(snap(envelope, match.from(), match.to()), parts, transcript.times(match, parts)));
            }

            return found;
        }

        private static double[] snap(CatalystAudioAnalysis.Envelope envelope, double from, double to)
        {
            if (envelope == null)
            {
                return new double[] {Math.max(0D, from - LEAD), to + TAIL};
            }

            double level = Math.pow(10D, SNAP_DB / 20D);
            double window = CatalystAudioAnalysis.WINDOW_SECONDS;
            double length = envelope.seconds();
            double start = from;
            double end = to;

            while (start - window >= 0D && from - start < SNAP_BACK && envelope.peakIn(start - window, start) >= level)
            {
                start -= window;
            }

            while (end + window <= length && end - to < SNAP_FORWARD && envelope.peakIn(end, end + window) >= level)
            {
                end += window;
            }

            return new double[] {Math.max(0D, start - LEAD), Math.min(length, end + TAIL)};
        }

        String status()
        {
            if (this.state == State.WAITING)
            {
                this.start();
            }

            return switch (this.state)
            {
                case NONE -> key("no_file").get();
                case WAITING -> key(VoiceFiles.isInstalled() ? "queued" : "need_files").get();
                case QUEUED -> key("queued").get();
                case RUNNING -> key("running").format((int) Math.round(this.progress * 100D)).get();
                case FAILED -> key("unreadable").get();
                case DONE -> key("found").format(this.matches == null ? 0 : this.matches.size(), this.lines.size()).get();
            };
        }
    }
}
