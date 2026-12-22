package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.dialogue.ScriptParser;
import mchorse.bbs_mod.film.dialogue.ScriptParser.Entry;
import mchorse.bbs_mod.film.dialogue.ScriptReader;
import mchorse.bbs_mod.film.dialogue.ScriptTimeline;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.ui.film.clips.UIDialogueClip;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIFileDialogs;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class UIScriptImport extends UIOverlayPanel
{
    private static final int PAGE = 16;
    private static final String[] FORMATS = {"*.pdf", "*.txt", "*.md", "*.markdown", "*.docx", "*.srt"};
    private static File lastFile;
    private static volatile Path converter;
    private static String lastSeparator = "";
    private static boolean voices = true;
    private final UITextbox separator = new UITextbox(8, value -> this.invalidateSource());
    private final UIFilmPanel panel;
    private final Film film;
    private final int cursor;
    private final Map<String, Integer> colors = new HashMap<>();
    private final Map<UIColor, Entry> pickerEntries = new HashMap<>();
    private final UIElement strip = new UIElement()
    {
        @Override
        public void render(UIContext context)
        {
            UIScriptImport.this.drawOrder(context);
        }
    };
    private final UIScrollView rows = UI.scrollView(5, 4);
    private final UITextarea<TextLine> source = new UITextarea<>(text -> this.invalidateSource());
    private final UIButton apply;
    private final UIButton filter;
    private List<Entry> entries = List.of();
    private int page;
    private int pages = 1;
    private int speed = 145;
    private int gap = 5;
    private boolean review;
    private boolean loading;
    private boolean dirty;
    private int request;
    private String summary = "";
    private String parsed = "";

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.camera.script." + id);
    }

    public static void open(UIFilmPanel panel)
    {
        if (panel.getData() != null && !panel.isFilmReadOnly() && !panel.isRecording() && !panel.recorder.isExporting())
        {
            UIOverlay.addOverlay(panel.getContext(), new UIScriptImport(panel), 0.94F, 0.88F);
        }
        else
        {
            panel.getContext().notifyError(key("locked"));
        }
    }

    private UIScriptImport(UIFilmPanel panel)
    {
        super(key("title"));
        this.panel = panel;
        this.film = panel.getData();
        this.cursor = panel.getCursor();

        UIButton open = new UIButton(key("file"), b -> UIFileDialogs.pickFile(key("file"), lastFile, FORMATS, key("formats"), this::load));
        UIButton paste = new UIButton(key("paste"), b -> this.accept(Window.getClipboard()));
        UIButton help = new UIButton(IKey.raw("?"), b -> UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(key("title"), key("help"))));
        UIButton analyze = new UIButton(key("parse"), b -> this.analyze());
        this.filter = new UIButton(() -> key(this.review ? "lines" : "review").get(), b ->
        {
            this.review = !this.review;
            this.page = 0;
            this.refresh();
        });
        this.apply = new UIButton(key("apply"), b -> this.applyClips()).primary();
        this.apply.setEnabled(false);

        UIElement left = new UIElement();
        UIElement right = new UIElement();
        left.relative(this.content).xy(6, 5).w(0.33F, -10).h(1F, -89);
        right.relative(this.content).x(0.33F, 2).y(5).w(0.67F, -8).h(1F, -89);
        UIElement buttons = UI.row(open, paste, help.w(20));
        buttons.relative(left).xy(0, 0).w(1F).h(20);
        this.source.background().wrap(true).padding(5);
        this.source.relative(left).xy(0, 24).w(1F).h(1F, -48);
        this.separator.placeholder(key("separator")).tooltip(key("separator_tip"));
        this.separator.setText(lastSeparator);
        UIElement parse = UI.row(this.separator.w(50), analyze);
        parse.relative(left).x(0).y(1F, -20).w(1F).h(20);
        left.add(buttons, this.source, parse);

        UIElement pager = UI.row(this.filter, new UIButton(IKey.raw("<"), b -> this.change(-1)).w(22),
            UI.label(() -> (this.page + 1) + " / " + this.pages).w(58), new UIButton(IKey.raw(">"), b -> this.change(1)).w(22));
        pager.relative(right).xy(0, 0).w(1F).h(20);
        this.rows.relative(right).xy(0, 24).w(1F).h(1F, -24);
        right.add(pager, this.rows);

        UITrackpad rate = new UITrackpad((v) ->
        {
            this.speed = v.intValue();
            this.updateSummary();
        }).limit(50, 360, true);
        UITrackpad pause = new UITrackpad((v) ->
        {
            this.gap = (int) Math.round(v * 20);
            this.updateSummary();
        }).limit(0, 15).increment(0.05D);

        rate.setValue(this.speed);
        pause.setValue(this.gap / 20D);
        UIToggle voice = new UIToggle(UIVoiceArrange.key("after"), voices, b -> voices = b.getValue());
        voice.tooltip(UIVoiceArrange.key("after_tip"));
        UIElement settings = UI.row(UI.label(key("speed")), rate.w(56), UI.label(key("gap")), pause.w(56), voice.w(170), this.apply);
        settings.relative(this.content).x(6).y(1F, -26).w(1F, -12).h(20);
        UIElement status = UI.label(() -> this.loading ? key("loading").get() : this.dirty ? key("changed").get() : this.summary);
        status.relative(this.content).x(7).y(1F, -51).w(1F, -14).h(20);
        this.strip.relative(this.content).x(6).y(1F, -78).w(1F, -12).h(24);
        this.content.add(left, right, this.strip, status, settings);
        this.summary = key("formats").get();
        this.onClose(e -> this.clearPickers());
    }

    private void invalidateSource()
    {
        this.request++;
        this.loading = false;
        this.dirty = true;
        this.apply.setEnabled(false);
    }

    private void load(File file)
    {
        if (!this.hasParent())
        {
            return;
        }

        lastFile = file;
        int ticket = ++this.request;
        this.loading = true;
        this.apply.setEnabled(false);
        CompletableFuture.supplyAsync(() ->
        {
            try
            {
                if (file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf") && converter == null)
                {
                    converter = ScriptReader.converter();
                    if (converter == null)
                    {
                        return null;
                    }
                }

                return ScriptReader.read(file.toPath(), converter);
            }
            catch (Exception ex)
            {
                throw new CompletionException(ex);
            }
        }).whenComplete((text, error) -> MinecraftClient.getInstance().execute(() ->
        {
            if (!this.hasParent() || ticket != this.request)
            {
                return;
            }

            this.loading = false;
            this.updateSummary();
            if (error != null)
            {
                this.getContext().notifyError(key("error"));
            }
            else if (text == null)
            {
                this.getContext().notifyInfo(key("converter"));
                UIFileDialogs.pickFile(key("converter"), null, new String[] {"pdftotext.exe", "pdftotext"}, key("converter"), selected ->
                {
                    if (this.hasParent() && ticket == this.request && selected.getName().matches("(?i)pdftotext([.]exe)?"))
                    {
                        converter = selected.toPath();
                        this.load(file);
                    }
                });
            }
            else
            {
                this.accept(text);
            }
        }));
    }

    private void accept(String text)
    {
        if (text == null || text.isBlank() || text.length() > ScriptReader.MAX_TEXT)
        {
            this.getContext().notifyError(key("empty"));
            return;
        }

        this.invalidateSource();
        this.source.setText(text);
        this.analyze();
    }

    private void analyze()
    {
        String text = this.source.getText();
        if (text.isBlank() || text.length() > ScriptReader.MAX_TEXT)
        {
            this.getContext().notifyError(key("empty"));
            return;
        }

        this.invalidateSource();
        this.parsed = text;
        lastSeparator = this.separator.getText().strip();
        this.entries = ScriptParser.parse(text, lastSeparator);
        this.dirty = false;
        this.review = this.entries.stream().allMatch(entry -> entry.review);
        this.page = 0;
        this.colors.clear();
        Map<String, String> previous = new HashMap<>();

        for (Clip clip : this.film.camera.get())
        {
            if (clip instanceof DialogueClip cue && !cue.speaker.get().isBlank())
            {
                String speaker = ScriptParser.normalize(cue.speaker.get());

                this.colors.put(speaker, cue.accent.get());
                if (!cue.actor.get().isBlank())
                {
                    previous.put(speaker, cue.actor.get());
                }
            }
        }
        Map<String, String> names = new HashMap<>();

        for (Replay replay : this.film.replays.getList())
        {
            names.put(ScriptParser.normalize(replay.getName()), replay.getName());
        }

        for (Entry entry : this.entries)
        {
            if (!entry.review)
            {
                String name = ScriptParser.normalize(entry.speaker);
                String actor = previous.getOrDefault(name, entry.actor);
                entry.actor = names.getOrDefault(ScriptParser.normalize(actor), names.getOrDefault(name, actor));
                ScriptTimeline.color(this.colors, entry.speaker);
            }
        }

        this.refresh();
    }

    private void change(int delta)
    {
        this.page = Math.max(0, Math.min(this.pages - 1, this.page + delta));
        this.refresh();
    }

    private void clearPickers()
    {
        for (UIColor picker : this.pickerEntries.keySet())
        {
            picker.picker.removeFromParent();
        }
        this.pickerEntries.clear();
    }

    private void refresh()
    {
        this.clearPickers();
        this.rows.removeAll();
        List<Entry> visible = this.entries.stream().filter(e -> e.review == this.review).toList();
        this.pages = Math.max(1, (visible.size() + PAGE - 1) / PAGE);
        this.page = Math.min(this.page, this.pages - 1);
        for (int i = this.page * PAGE; i < Math.min(visible.size(), (this.page + 1) * PAGE); i++)
        {
            Entry entry = visible.get(i);
            if (this.review)
            {
                this.addReview(entry);
            }
            else
            {
                this.addLine(entry, i + 1);
            }
        }

        this.rows.scroll.scrollTo(0);
        this.updateSummary();
        this.resize();
    }

    private UITextarea<TextLine> text(Entry entry, boolean note)
    {
        UITextarea<TextLine> field = new UITextarea<>(value ->
        {
            if (note)
            {
                entry.note = value;
            }
            else
            {
                entry.line = value;
            }
            this.updateSummary();
        });

        field.background().wrap(true).padding(4);
        field.setText(note ? entry.note : entry.line);
        return field;
    }

    private void addReview(Entry entry)
    {
        this.rows.add(this.text(entry, false).h(46));
        this.rows.add(UI.row(new UIButton(key("previous"), b -> this.attach(entry, -1)),
            new UIButton(key("following"), b -> this.attach(entry, 1)),
            new UIButton(UIDialogueClip.key("line"), b ->
            {
                entry.review = false;
                this.refresh();
            }),
            new UIButton(key("skip"), b ->
            {
                this.entries.remove(entry);
                this.refresh();
            })));
    }

    private void attach(Entry entry, int direction)
    {
        int start = this.entries.indexOf(entry) + direction;
        for (int i = start; i >= 0 && i < this.entries.size(); i += direction)
        {
            Entry other = this.entries.get(i);
            if (!other.review && !other.skipped)
            {
                other.appendNote(entry.line);
                this.entries.remove(entry);
                this.refresh();
                return;
            }
        }
        this.getContext().notifyError(key("missing"));
    }

    private void addLine(Entry entry, int index)
    {
        UITextbox name = new UITextbox(64, value -> entry.speaker = value);
        name.setText(entry.speaker);
        name.placeholder(UIDialogueClip.key("speaker"));
        UIColor color = new UIColor(value ->
        {
            this.colors.put(ScriptParser.normalize(entry.speaker), value & Colors.RGB);
            for (UIColor other : this.pickerEntries.keySet())
            {
                if (!other.isUserEditing())
                {
                    other.setColor(ScriptTimeline.color(this.colors, this.pickerEntries.get(other).speaker));
                }
            }
        });
        color.setColor(ScriptTimeline.color(this.colors, entry.speaker));
        color.valueBinding(() -> color.setColor(ScriptTimeline.color(this.colors, entry.speaker)));
        this.pickerEntries.put(color, entry);

        UIButton actor = new UIButton(() -> entry.actor.isBlank() ? key("actor").get() : entry.actor, b -> this.choose(entry));
        actor.tooltip(key("match"));
        UIToggle toggle = new UIToggle(IKey.EMPTY, !entry.skipped, b ->
        {
            entry.skipped = !b.getValue();
            this.updateSummary();
        });
        this.rows.add(UI.row(UI.label(IKey.raw(String.valueOf(index))).w(24), name, actor, color.noLabel().w(18), toggle.w(25)));
        this.rows.add(UI.row(4, 0, 44, this.text(entry, false).tooltip(UIDialogueClip.key("line")), this.text(entry, true).tooltip(UIDialogueClip.key("note"))).h(44));
    }

    private void choose(Entry entry)
    {
        this.getContext().replaceContextMenu(menu ->
        {
            menu.action(Icons.NONE, key("clear"), () -> this.assign(entry, ""));
            for (Replay replay : this.film.replays.getList())
            {
                String name = replay.getName();
                menu.action(Icons.POINTER, IKey.raw(name), () -> this.assign(entry, name));
            }
        });
    }

    private void assign(Entry entry, String name)
    {
        String speaker = ScriptParser.normalize(entry.speaker);
        for (Entry other : this.entries)
        {
            if (entry == other || !speaker.isEmpty() && speaker.equals(ScriptParser.normalize(other.speaker)))
            {
                other.actor = name;
            }
        }
    }

    private void drawOrder(UIContext context)
    {
        int x = this.strip.area.x;
        int y = this.strip.area.y;
        int width = this.strip.area.w;
        int shown = 0;
        context.batcher.box(x, y, x + width, y + 24, 0xff06121b);

        if (this.dirty || this.loading || width < 100)
        {
            return;
        }

        for (Entry entry : this.entries)
        {
            if (entry.review || entry.skipped || entry.line.isBlank())
            {
                continue;
            }

            if (shown++ < this.page * PAGE && !this.review)
            {
                continue;
            }

            int w = Math.min(Math.max(92, entry.length(this.speed) / 2 + 70), this.strip.area.ex() - x - 2);
            if (w < 55)
            {
                break;
            }

            int color = Colors.A100 | ScriptTimeline.color(this.colors, entry.speaker);
            context.batcher.box(x, y, x + w, y + 24, 0x30000000 | (color & Colors.RGB));
            context.batcher.box(x, y, x + 2, y + 24, color);
            String title = entry.speaker + "  " + UIDialogueClip.key("remaining").format(entry.length(this.speed) / 20F).get();
            context.batcher.text(context.batcher.getFont().limitToWidth(title, w - 9), x + 5, y + 2, color);
            context.batcher.text(context.batcher.getFont().limitToWidth(entry.line.replace('\n', ' '), w - 9), x + 5, y + 13, Colors.WHITE);
            x += w + 3;
        }
    }

    private void updateSummary()
    {
        int count = 0;
        int reviewCount = 0;
        int notes = 0;
        long end = 0;
        for (Entry entry : this.entries)
        {
            if (entry.review)
            {
                reviewCount++;
            }
            else if (!entry.skipped && !entry.line.isBlank())
            {
                count++;
                notes += entry.note.isBlank() ? 0 : 1;
                end = entry.start >= 0 ? Math.max(end, (long) entry.start + entry.duration) : end + (count > 1 ? this.gap : 0) + entry.length(this.speed);
            }
        }

        this.summary = key("summary").format(count, notes, reviewCount, this.cursor / 20F, (this.cursor + end) / 20F).get();
        this.apply.setEnabled(!this.dirty && !this.loading && count > 0);
    }

    private void applyClips()
    {
        if (this.dirty || this.loading || !this.source.getText().equals(this.parsed))
        {
            this.getContext().notifyError(key("changed"));
            return;
        }

        if (this.panel.getData() != this.film || this.panel.isFilmReadOnly() || this.panel.isRecording() || this.panel.recorder.isExporting()
            || StudioLocks.isShared() && !FilmSyncClient.isActive(this.film.getId()))
        {
            this.getContext().notifyError(key("locked"));
            return;
        }

        List<DialogueClip> additions;
        try
        {
            int layer = this.film.camera.get().isEmpty() ? 0 : Math.addExact(this.film.camera.getTopLayer(), 1);
            additions = ScriptTimeline.build(this.entries, this.cursor, layer, this.speed, this.gap, this.colors);
        }
        catch (IllegalArgumentException | ArithmeticException e)
        {
            this.getContext().notifyError(key("error"));
            return;
        }

        if (!additions.isEmpty())
        {
            this.film.camera.appendBatch(additions);
            this.close();
            this.panel.showPanel(this.panel.cameraEditor);
            this.panel.cameraEditor.clips.pickClip(additions.get(0));
            this.panel.getContext().notifySuccess(key("done").format(additions.size()));

            if (voices)
            {
                UIVoiceArrange.open(this.panel);
            }
        }
    }
}
