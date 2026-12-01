package mchorse.bbs_mod.ui.utility.audio;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.AudioReader;
import mchorse.bbs_mod.audio.ColorCode;
import mchorse.bbs_mod.audio.EditorOutput;
import mchorse.bbs_mod.audio.SoundManager;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.edit.AudioDocument;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.panels.UIEditorDashboardPanel;
import mchorse.bbs_mod.ui.film.audio.OpenALRecorder;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UISoundOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.onboarding.Onboarding;
import mchorse.bbs_mod.ui.onboarding.TourAnchors;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.openal.ALC11;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public class UIAudioEditorPanel extends UIEditorDashboardPanel
{
    private static final String RECENT = "audio";
    private static final int SIDE_WIDTH = 120;
    private static final int TOOLS_WIDTH = 110;
    private static final int HEADER = 18;
    private static final int TRANSPORT_HEIGHT = 24;

    private static float[][] clipboard;
    private static int clipboardRate;

    public UIIcon pickAudio;
    public UIIcon plause;
    public UIIcon saveColors;
    public UIAudioEditor audioEditor;

    private final UIStringList files;
    private final UIStringList history;
    private final UITrackpad gain;
    private final UITrackpad volume;
    private final UIButton back;

    private final Map<String, AudioDocument> documents = new HashMap<>();
    private String current;

    private AudioDocument historyDocument;
    private long historyState = -1L;

    private UIDashboardPanel returnPanel;
    private String returnSource;
    private Consumer<Link> onSaved;

    private OpenALRecorder recorder;
    private AudioDocument recordTarget;

    public UIAudioEditorPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.audioEditor = new UIAudioEditor();
        this.audioEditor.onChange = this::refreshHistory;

        this.pickAudio = new UIIcon(Icons.MORE, (b) -> this.openDataManager());
        this.pickAudio.tooltip(UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER);
        this.plause = new UIIcon(() -> this.audioEditor.isPlaying() ? Icons.PAUSE : Icons.PLAY, (b) -> this.audioEditor.togglePlayback());
        this.plause.tooltip(key("play"));
        this.saveColors = new UIIcon(Icons.SAVED, (b) -> this.save());
        this.saveColors.tooltip(UIKeys.GENERAL_SAVE);

        this.actions().action(this.plause).common(this.pickAudio).common(this.saveColors);

        this.files = new UIStringList((list) ->
        {
            if (!list.isEmpty())
            {
                this.pickData("assets:audio/" + list.get(0));
            }
        });
        this.files.background();
        this.history = new UIStringList((list) ->
        {
            AudioDocument document = this.audioEditor.getDocument();

            if (document != null && UIAudioEditorPanel.this.history.getIndex() >= 0)
            {
                document.goTo(UIAudioEditorPanel.this.history.getIndex());
                this.changed();
            }
        })
        {
            @Override
            protected String elementToString(UIContext context, int i, String element)
            {
                AudioDocument document = UIAudioEditorPanel.this.audioEditor.getDocument();

                return document != null && i > document.getHistoryPosition() ? "§8" + element : element;
            }
        };
        this.history.background();

        this.files.relative(this.editor).x(0).y(HEADER).w(SIDE_WIDTH).h(0.55F, -HEADER);
        this.history.relative(this.editor).x(0).y(0.55F, HEADER).w(SIDE_WIDTH).h(0.45F, -HEADER);

        this.audioEditor.relative(this.editor).x(SIDE_WIDTH).y(0).w(1F, -SIDE_WIDTH - TOOLS_WIDTH).h(1F, -TRANSPORT_HEIGHT);

        this.gain = new UITrackpad((v) -> {});
        this.gain.limit(-48D, 48D);
        this.gain.setValue(3D);

        this.volume = new UITrackpad((v) -> BBSSettings.audioEditorVolume.set(v.floatValue() / 100F));
        this.volume.limit(0D, 100D, true);
        this.volume.tooltip(key("volume"));

        UIScrollView tools = UI.scrollView(2, 4,
            this.tool("cut", () -> this.cut()),
            this.tool("copy", () -> this.copy()),
            this.tool("paste", () -> this.paste()),
            this.tool("delete", () -> this.deleteSelection()),
            this.tool("trim", () -> this.trim()),
            this.tool("silence", () -> this.apply("silence", (d, n) -> d.silence(n, this.audioEditor.getSelectionStart(), this.audioEditor.getSelectionEnd()))),
            this.tool("fade_in", () -> this.apply("fade_in", (d, n) -> d.fadeIn(n, this.audioEditor.getRangeStart(), this.audioEditor.getRangeEnd()))),
            this.tool("fade_out", () -> this.apply("fade_out", (d, n) -> d.fadeOut(n, this.audioEditor.getRangeStart(), this.audioEditor.getRangeEnd()))),
            this.tool("normalize", () -> this.apply("normalize", (d, n) -> d.normalize(n, this.audioEditor.getRangeStart(), this.audioEditor.getRangeEnd(), -1F))),
            this.tool("reverse", () -> this.apply("reverse", (d, n) -> d.reverse(n, this.audioEditor.getRangeStart(), this.audioEditor.getRangeEnd()))),
            this.gain.marginTop(8),
            this.tool("gain", () -> this.apply("gain", (d, n) -> d.gain(n, this.audioEditor.getRangeStart(), this.audioEditor.getRangeEnd(), (float) this.gain.getValue()))),
            UI.label(key("volume")).marginTop(8),
            this.volume
        );
        tools.relative(this.editor).x(1F, -TOOLS_WIDTH).y(HEADER).w(TOOLS_WIDTH).h(1F, -HEADER - TRANSPORT_HEIGHT);

        UIElement transport = new UIElement();
        transport.relative(this.editor).x(SIDE_WIDTH).y(1F, -TRANSPORT_HEIGHT).w(1F, -SIDE_WIDTH).h(TRANSPORT_HEIGHT);

        UIIcon play = new UIIcon(() -> this.audioEditor.isPlaying() ? Icons.PAUSE : Icons.PLAY, (b) -> this.audioEditor.togglePlayback());
        UIIcon stop = new UIIcon(Icons.STOP, (b) -> this.audioEditor.stop());
        UIIcon loop = new UIIcon(Icons.REFRESH, (b) -> this.audioEditor.toggleLooping())
        {
            @Override
            protected void renderSkin(UIContext context)
            {
                if (UIAudioEditorPanel.this.audioEditor.isLooping())
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.setA(BBSSettings.primaryColor.get(), 0.55F));
                }

                super.renderSkin(context);
            }
        };
        UIIcon record = new UIIcon(() -> this.recorder == null ? Icons.SPHERE : Icons.STOP, (b) -> this.toggleRecording())
        {
            @Override
            protected void renderSkin(UIContext context)
            {
                if (UIAudioEditorPanel.this.recorder != null)
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xaaff4d5e);
                }

                super.renderSkin(context);
            }
        };

        play.tooltip(key("play"));
        stop.tooltip(key("stop"));
        loop.tooltip(key("loop"));
        record.tooltip(key("record"));
        play.relative(transport).x(4).y(2).wh(20, 20);
        stop.relative(transport).x(26).y(2).wh(20, 20);
        loop.relative(transport).x(48).y(2).wh(20, 20);
        record.relative(transport).x(70).y(2).wh(20, 20);

        UIButton save = new UIButton(UIKeys.GENERAL_SAVE, (b) -> this.save());
        UIButton saveAs = new UIButton(key("save_as"), (b) -> this.saveAs());
        this.back = new UIButton(key("back"), (b) -> this.goBack());

        save.relative(transport).x(1F, -64).y(2).w(60).h(20);
        saveAs.relative(transport).x(1F, -150).y(2).w(82).h(20);
        this.back.relative(transport).x(1F, -256).y(2).w(102).h(20);

        transport.add(new UIRenderable((context) -> this.renderTransport(context, transport.area)), play, stop, loop, record, this.back, saveAs, save);

        UIRenderable frame = new UIRenderable((context) ->
        {
            Area area = this.editor.area;
            int split = this.history.area.y - HEADER;

            context.batcher.box(area.x, area.y, area.ex(), area.ey(), BBSSettings.baseSurface());
            SlantedShapes.header(context, new Area(area.x, area.y, SIDE_WIDTH, HEADER), Icons.SOUND, key("files").get(), HEADER);
            SlantedShapes.header(context, new Area(area.x, split, SIDE_WIDTH, HEADER), Icons.UNDO, key("history").get(), HEADER);
            SlantedShapes.header(context, new Area(area.ex() - TOOLS_WIDTH, area.y, TOOLS_WIDTH, HEADER), Icons.EDITOR, key("tools").get(), HEADER);
        });

        this.editor.add(frame, this.files, this.history, this.audioEditor, tools, transport);

        this.mountLanding();
        this.openAudio(null);
        this.registerKeys();

        this.onDisappear(() ->
        {
            this.audioEditor.delete();
            this.cancelRecording();
        });
        this.onAppear(this::fillFiles);
        this.onAppear(() -> this.volume.setValue(Math.round(UIAudioEditor.getVolume() * 100F)));

        TourAnchors.register("audio.waveform", () -> this.audioEditor);
        TourAnchors.register("audio.play", () -> this.plause);
        TourAnchors.register("audio.save", () -> this.saveColors);
    }

    private static IKey key(String name)
    {
        return L10n.lang("bbs.ui.audio_editor.wave." + name);
    }

    private UIButton tool(String name, Runnable action)
    {
        UIButton button = new UIButton(key(name), (b) -> action.run());

        button.h(18);

        return button;
    }

    private void registerKeys()
    {
        this.bind(Keys.PLAUSE, this.audioEditor::togglePlayback);
        this.bind(Keys.SAVE, this::save);
        this.bind(Keys.UNDO, this::menuUndo);
        this.bind(Keys.REDO, this::menuRedo);
        this.bind(Keys.COPY, this::copy);
        this.bind(Keys.PASTE, this::paste);
        this.bind(new KeyCombo("audio_cut", key("cut"), GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_LEFT_CONTROL), this::cut);
        this.bind(new KeyCombo("audio_delete", key("delete"), GLFW.GLFW_KEY_DELETE), this::deleteSelection);
        this.bind(new KeyCombo("audio_select_all", key("select_all"), GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_LEFT_CONTROL), this.audioEditor::selectAll);
        this.bind(new KeyCombo("audio_trim", key("trim"), GLFW.GLFW_KEY_T, GLFW.GLFW_KEY_LEFT_CONTROL), this::trim);
        this.bind(new KeyCombo("audio_silence", key("silence"), GLFW.GLFW_KEY_L, GLFW.GLFW_KEY_LEFT_CONTROL), () -> this.apply("silence", (d, n) -> d.silence(n, this.audioEditor.getSelectionStart(), this.audioEditor.getSelectionEnd())));
        this.bind(Keys.OPEN_DATA_MANAGER, this.pickAudio::clickItself);
    }

    private void bind(KeyCombo combo, Runnable action)
    {
        this.keys().register(combo, action).active(() -> this.editor.isVisible());
    }

    private interface Operation
    {
        public void run(AudioDocument document, String name);
    }

    private void apply(String name, Operation operation)
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document == null || this.recorder != null)
        {
            return;
        }

        operation.run(document, key(name).get());
        this.changed();
    }

    private void changed()
    {
        this.audioEditor.documentChanged();
        this.refreshHistory();
    }

    private void copy()
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document != null && this.audioEditor.hasSelection())
        {
            clipboard = document.copy(this.audioEditor.getSelectionStart(), this.audioEditor.getSelectionEnd());
            clipboardRate = document.getSampleRate();
        }
    }

    private void cut()
    {
        if (this.audioEditor.hasSelection())
        {
            this.copy();
            this.remove("cut");
        }
    }

    private void deleteSelection()
    {
        if (this.audioEditor.hasSelection())
        {
            this.remove("delete");
        }
    }

    private void remove(String name)
    {
        int start = this.audioEditor.getSelectionStart();
        int end = this.audioEditor.getSelectionEnd();

        this.apply(name, (d, n) -> d.delete(n, start, end));
        this.audioEditor.setCursor(start);
    }

    private void paste()
    {
        if (clipboard == null)
        {
            return;
        }

        int start = this.audioEditor.getSelectionStart();
        int end = this.audioEditor.getSelectionEnd();

        this.apply("paste", (d, n) ->
        {
            int before = d.getLength();

            d.insert(n, start, end, clipboard, clipboardRate);
            this.audioEditor.select(start, end + d.getLength() - before);
        });
    }

    private void trim()
    {
        if (!this.audioEditor.hasSelection())
        {
            return;
        }

        this.apply("trim", (d, n) -> d.trim(n, this.audioEditor.getSelectionStart(), this.audioEditor.getSelectionEnd()));
        this.audioEditor.setCursor(0);
    }

    @Override
    public boolean hasToolsMenu()
    {
        return true;
    }

    @Override
    public void fillToolsMenu(ContextMenuManager menu)
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document != null)
        {
            menu.action(Icons.CUT, key("trim_silence"), this::trimSilence);
            menu.action(Icons.SAVED, key("export_selection"), this::exportSelection);
            menu.action(Icons.FOLDER, key("show_file"), this::showFile);
        }

        String output = BBSSettings.audioEditorOutput.get();
        String input = BBSSettings.audioEditorInput.get();

        this.deviceAction(menu, Icons.HEADPHONES, key("output").format(key("same_as_game").get()), output.isEmpty(), () -> this.setOutput(""));

        for (String device : EditorOutput.outputDevices())
        {
            this.deviceAction(menu, Icons.HEADPHONES, key("output").format(EditorOutput.label(device)), device.equals(output), () -> this.setOutput(device));
        }

        this.deviceAction(menu, Icons.MICROPHONE, key("input").format(key("system_default").get()), input.isEmpty(), () -> BBSSettings.audioEditorInput.set(""));

        for (String device : EditorOutput.inputDevices())
        {
            this.deviceAction(menu, Icons.MICROPHONE, key("input").format(EditorOutput.label(device)), device.equals(input), () -> BBSSettings.audioEditorInput.set(device));
        }
    }

    private void deviceAction(ContextMenuManager menu, Icon icon, IKey label, boolean selected, Runnable action)
    {
        menu.action(selected ? Icons.CHECKMARK : icon, label, action);
    }

    private void setOutput(String device)
    {
        BBSSettings.audioEditorOutput.set(device);
        this.audioEditor.restartOutput();
    }

    private void trimSilence()
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document == null || this.recorder != null)
        {
            return;
        }

        int[] sound = document.findSound(-50F);

        if (sound[1] <= sound[0] || (sound[0] == 0 && sound[1] == document.getLength()))
        {
            this.getContext().notifyInfo(key("no_silence"));

            return;
        }

        document.trim(key("trim_silence").get(), sound[0], sound[1]);
        this.changed();
        this.audioEditor.setCursor(0);
    }

    private void exportSelection()
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document == null || !this.audioEditor.hasSelection())
        {
            this.getContext().notifyError(key("need_selection"));

            return;
        }

        float[][] part = document.copy(this.audioEditor.getSelectionStart(), this.audioEditor.getSelectionEnd());
        int rate = document.getSampleRate();
        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(key("export_selection"), key("save_as_description"), (text) ->
        {
            String name = this.checkName(text);

            if (name == null)
            {
                return;
            }

            if (fileOf(name).exists())
            {
                this.getContext().notifyError(key("exists"));
            }
            else if (this.writeFile(fileOf(name), new AudioDocument(part, rate).toWave()))
            {
                this.fillFiles();
                this.notifySaved("assets:audio/" + name + ".wav");
            }
        });

        panel.text.setText(relativeName(Link.create(this.current)) + "_part");
        panel.text.path();

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void showFile()
    {
        if (this.current != null)
        {
            File file = BBSMod.getProvider().getFile(Link.create(this.current));

            UIUtils.openFolder(file != null && file.exists() ? file.getParentFile() : BBSMod.getAudioFolder());
        }
    }

    private String checkName(String text)
    {
        String name = text.trim().replace('\\', '/');

        if (name.toLowerCase(Locale.ROOT).endsWith(".wav"))
        {
            name = name.substring(0, name.length() - 4);
        }

        if (name.isEmpty() || name.contains("..") || name.startsWith("/") || name.contains(":"))
        {
            this.getContext().notifyError(key("bad_name"));

            return null;
        }

        return name;
    }

    private boolean writeFile(File file, Wave wave)
    {
        try
        {
            File temporary = new File(file.getPath() + ".tmp");

            file.getParentFile().mkdirs();
            WaveWriter.write(temporary, wave);
            java.nio.file.Files.move(temporary.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            return true;
        }
        catch (Exception e)
        {
            e.printStackTrace();
            this.getContext().notifyError(key("save_failed"));

            return false;
        }
    }

    @Override
    protected boolean canMenuUndo()
    {
        return this.audioEditor.getDocument() != null;
    }

    @Override
    protected void menuUndo()
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document != null && document.canUndo())
        {
            document.undo();
            this.changed();
        }
    }

    @Override
    protected void menuRedo()
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document != null && document.canRedo())
        {
            document.redo();
            this.changed();
        }
    }

    private void refreshHistory()
    {
        AudioDocument document = this.audioEditor.getDocument();

        this.historyDocument = document;
        this.history.clear();

        if (document != null)
        {
            this.historyState = document.getState();
            this.history.add(key("opened").get());
            this.history.add(document.getHistory());
            this.history.update();
            this.history.setIndex(document.getHistoryPosition());
        }
    }

    private void fillFiles()
    {
        List<String> names = new ArrayList<>();

        collect(BBSMod.getAudioFolder(), "", names, 0);

        this.files.clear();
        this.files.add(names);
        this.files.sort();
        this.files.update();

        if (this.current != null && this.current.startsWith("assets:audio/"))
        {
            this.files.setCurrent(this.current.substring("assets:audio/".length()));
        }
    }

    private static void collect(File folder, String prefix, List<String> names, int depth)
    {
        File[] children = folder.listFiles();

        if (children == null || depth > 6)
        {
            return;
        }

        for (File child : children)
        {
            String name = child.getName();
            String lower = name.toLowerCase(Locale.ROOT);

            if (child.isDirectory())
            {
                collect(child, prefix + name + "/", names, depth + 1);
            }
            else if (lower.endsWith(".wav") || lower.endsWith(".ogg") || lower.endsWith(".mp3"))
            {
                names.add(prefix + name);
            }
        }
    }

    private void renderTransport(UIContext context, Area area)
    {
        AudioDocument document = this.audioEditor.getDocument();
        int y = area.y + (area.h - context.batcher.getFont().getHeight()) / 2 + 1;

        context.batcher.box(area.x, area.y, area.ex(), area.ey(), BBSSettings.deepSurface());

        if (document == null)
        {
            return;
        }

        if (document != this.historyDocument || document.getState() != this.historyState)
        {
            this.refreshHistory();
        }

        String time = this.recorder == null
            ? UIAudioEditor.format(this.audioEditor.getPlayheadSeconds(), true)
            : "● " + UIAudioEditor.format(this.recorder.getTime() / 1000D, true);
        int x = area.x + 98;

        context.batcher.text(time, x, y, this.recorder == null ? 0xff6ff0b0 : 0xffff4d5e);
        x += 62;

        int meter = Math.min(110, area.ex() - 262 - x);

        if (meter > 20)
        {
            for (int channel = 0; channel < 2; channel++)
            {
                int top = area.y + 7 + channel * 6;
                float level = this.recorder == null ? this.audioEditor.getLevel(channel) : Math.min(1F, this.recorder.getVolume() * 2F);
                float decibels = AudioDocument.toDecibels(level);
                int width = (int) (meter * Math.max(0F, Math.min(1F, (decibels + 48F) / 48F)));
                int color = decibels > -3F ? 0xffff4d5e : decibels > -12F ? 0xffffd02e : 0xff35d07a;

                context.batcher.box(x, top, x + meter, top + 4, 0x66000000);
                context.batcher.box(x, top, x + width, top + 4, color);
            }
        }

        if (document.isChanged())
        {
            String label = key("unsaved").get();
            int labelX = x + Math.max(0, meter) + 8;

            if (labelX + context.batcher.getFont().getWidth(label) < area.ex() - 262)
            {
                context.batcher.text(label, labelX, y, 0xffffb52e);
            }
        }
    }

    private void toggleRecording()
    {
        if (this.recorder != null)
        {
            this.recorder.stop();
            this.recorder = null;

            return;
        }

        if (this.audioEditor.getDocument() == null)
        {
            return;
        }

        if (ALC11.alcGetString(0, ALC11.ALC_CAPTURE_DEFAULT_DEVICE_SPECIFIER) == null)
        {
            this.getContext().notifyError(key("no_microphone"));

            return;
        }

        this.audioEditor.stop();
        this.recordTarget = this.audioEditor.getDocument();

        AudioDocument target = this.recordTarget;
        int start = this.audioEditor.getSelectionStart();
        int end = this.audioEditor.getSelectionEnd();
        OpenALRecorder recorder = new OpenALRecorder((wave) -> MinecraftClient.getInstance().execute(() -> this.insertRecording(target, start, end, wave)), BBSSettings.audioEditorInput.get());

        this.recorder = recorder;

        Thread thread = new Thread(() ->
        {
            try
            {
                recorder.run();
            }
            catch (Throwable e)
            {
                e.printStackTrace();

                MinecraftClient.getInstance().execute(() ->
                {
                    if (this.recorder == recorder)
                    {
                        this.recorder = null;
                    }

                    if (this.getContext() != null)
                    {
                        this.getContext().notifyError(key("no_microphone"));
                    }
                });
            }
        }, "BBS audio editor recorder");

        thread.start();
    }

    private void cancelRecording()
    {
        if (this.recorder != null)
        {
            this.recorder.cancel();
            this.recorder = null;
        }
    }

    private void insertRecording(AudioDocument target, int start, int end, Wave wave)
    {
        AudioDocument recorded = AudioDocument.fromWave(wave);

        if (recorded.getLength() == 0)
        {
            return;
        }

        int before = target.getLength();

        target.insert(key("record").get(), start, end, recorded.copy(0, recorded.getLength()), recorded.getSampleRate());

        if (this.audioEditor.getDocument() == target)
        {
            this.changed();
            this.audioEditor.select(start, end + target.getLength() - before);
        }
    }

    private static String relativeName(Link link)
    {
        String path = link.path.startsWith("audio/") ? link.path.substring("audio/".length()) : link.path.substring(link.path.lastIndexOf('/') + 1);
        int dot = path.lastIndexOf('.');

        return dot > path.lastIndexOf('/') ? path.substring(0, dot) : path;
    }

    private static boolean isEditedCopy(Link link)
    {
        return Link.isAssets(link) && link.path.startsWith("audio/") && link.path.toLowerCase(Locale.ROOT).matches(".*_edit[0-9]*\\.wav");
    }

    private static File fileOf(String name)
    {
        return new File(BBSMod.getAudioFolder(), name + ".wav");
    }

    private void save()
    {
        AudioDocument document = this.audioEditor.getDocument();

        if (document == null || this.current == null || this.recorder != null)
        {
            return;
        }

        Link link = Link.create(this.current);

        if (!document.isAudioChanged())
        {
            this.saveCodes(link, document);
            document.markSaved();
            this.notifySaved(this.current);

            return;
        }

        if (isEditedCopy(link))
        {
            this.write(relativeName(link));

            return;
        }

        String base = relativeName(link) + "_edit";
        String name = base;

        for (int i = 2; fileOf(name).exists(); i++)
        {
            name = base + i;
        }

        this.write(name);
    }

    private void saveAs()
    {
        if (this.audioEditor.getDocument() == null || this.current == null || this.recorder != null)
        {
            return;
        }

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(key("save_as"), key("save_as_description"), (text) ->
        {
            String name = this.checkName(text);

            if (name == null)
            {
                return;
            }

            if (fileOf(name).exists() && !this.current.equals("assets:audio/" + name + ".wav"))
            {
                this.getContext().notifyError(key("exists"));
            }
            else
            {
                this.write(name);
            }
        });

        panel.text.setText(relativeName(Link.create(this.current)) + "_edit");
        panel.text.path();

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void write(String name)
    {
        AudioDocument document = this.audioEditor.getDocument();
        Link link = Link.assets("audio/" + name + ".wav");

        if (!this.writeFile(fileOf(name), document.toWave()))
        {
            return;
        }

        String previous = this.current;
        String next = link.toString();

        this.saveCodes(link, document);
        document.markSaved();

        if (!next.equals(previous))
        {
            this.documents.remove(previous);
            this.documents.put(next, document);
            this.current = next;
            this.pickData(next);
        }

        this.fillFiles();

        if (this.onSaved != null && previous.equals(this.returnSource))
        {
            this.returnSource = next;
            this.onSaved.accept(link);
        }

        this.notifySaved(next);
    }

    private void notifySaved(String id)
    {
        this.getContext().notifySuccess(key("saved").format(id.substring(id.lastIndexOf('/') + 1)));
    }

    private void saveCodes(Link audio, AudioDocument document)
    {
        SoundManager sounds = BBSModClient.getSounds();

        sounds.saveColorCodes(new Link(audio.source, audio.path + ".json"), document.getCodes());
        sounds.deleteSound(audio);
    }

    public static boolean edit(UIContext context, Link link, Consumer<Link> onSaved)
    {
        if (context == null || link == null || link.path.isEmpty())
        {
            return false;
        }

        for (UIDashboardPanels panels : context.menu.getRoot().getChildren(UIDashboardPanels.class))
        {
            UIAudioEditorPanel panel = panels.getPanel(UIAudioEditorPanel.class);

            if (panel != null)
            {
                UIDashboardPanel origin = panels.panel;

                context.closeContextMenu();
                panels.setPanel(panel);

                panel.returnPanel = origin == panel ? null : origin;
                panel.returnSource = link.toString();
                panel.onSaved = onSaved;
                panel.openAudio(link);

                return true;
            }
        }

        return false;
    }

    private void goBack()
    {
        UIDashboardPanel panel = this.returnPanel;
        UIContext context = this.getContext();

        if (panel == null || context == null)
        {
            return;
        }

        this.returnPanel = null;
        this.onSaved = null;

        for (UIDashboardPanels panels : context.menu.getRoot().getChildren(UIDashboardPanels.class))
        {
            panels.setPanel(panel);

            return;
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.back.setVisible(this.returnPanel != null);

        super.render(context);
    }

    @Override
    protected void showTab(String id)
    {
        this.setAudio(id == null ? null : Link.create(id));
    }

    @Override
    public String getOpenId()
    {
        return this.current;
    }

    @Override
    public Icon getTabIcon(String id)
    {
        return id == null ? Icons.SEARCH : Icons.SOUND;
    }

    private void openAudio(Link link)
    {
        this.pickData(link == null ? null : link.toString());
    }

    private AudioDocument load(Link link)
    {
        try
        {
            Wave wave = AudioReader.read(BBSMod.getProvider(), link);

            if (wave == null)
            {
                return null;
            }

            AudioDocument document = AudioDocument.fromWave(wave);
            List<ColorCode> codes = BBSModClient.getSounds().readColorCodes(link);

            document.setCodes(codes == null ? new ArrayList<>() : codes);

            return document;
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return null;
    }

    private void setAudio(Link link)
    {
        this.cancelRecording();

        String next = link == null ? null : link.toString();
        AudioDocument previous = this.current == null ? null : this.documents.get(this.current);

        if (previous != null && !this.current.equals(next) && !previous.isChanged())
        {
            this.documents.remove(this.current);
        }

        AudioDocument document = next == null ? null : this.documents.computeIfAbsent(next, (id) -> this.load(link));

        this.current = document == null ? null : next;
        this.audioEditor.setDocument(document);
        this.editor.setVisible(link != null);
        this.saveColors.setEnabled(document != null);
        this.refreshHistory();

        if (link != null)
        {
            this.fillFiles();

            if (document != null)
            {
                BBSSettings.recentData.touch(RECENT, next);
                Onboarding.dataOpened(this);
            }
            else if (this.getContext() != null)
            {
                this.getContext().notifyError(key("load_failed"));
            }
        }
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.AUDIO_TITLE;
    }

    @Override
    public String getRecentType()
    {
        return RECENT;
    }

    @Override
    public IKey getListLabel()
    {
        return UIKeys.AUDIO_LANDING_LIST;
    }

    @Override
    public void openDataManager()
    {
        UIOverlay.addOverlay(this.getContext(), new UISoundOverlayPanel(this::openAudio));
    }

    @Override
    public void showInList(String id)
    {
        UISoundOverlayPanel panel = new UISoundOverlayPanel(this::openAudio);

        UIOverlay.addOverlay(this.getContext(), panel);
        panel.set(id);
    }

    @Override
    public File getDataFolder()
    {
        return BBSMod.getAudioFolder();
    }

    @Override
    public void requestNames()
    {
        this.fillNames(UISoundOverlayPanel.getSoundEvents());
    }

    @Override
    protected void mountLanding()
    {
        this.landing = new UIAudioHubScreen(this);

        this.add(this.layoutUnderTopBar(this.landing));

        this.syncLanding();
    }
}
