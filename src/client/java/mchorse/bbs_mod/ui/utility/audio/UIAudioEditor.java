package mchorse.bbs_mod.ui.utility.audio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.ColorCode;
import mchorse.bbs_mod.audio.EditorOutput;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.Waveform;
import mchorse.bbs_mod.audio.edit.AudioDocument;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UIAudioEditor extends UIElement
{
    private static final int OVERVIEW_HEIGHT = 30;
    private static final int RULER_HEIGHT = 14;
    private static final int INFO_HEIGHT = 16;
    private static final int HANDLE = 7;
    private static final double MIN_SPP = 0.05D;

    private enum Drag
    {
        NONE, SELECT, SCRUB, PAN, OVERVIEW, FADE_IN, FADE_OUT, CODE
    }

    public UIColor color;
    public Runnable onChange = () -> {};
    public Runnable contextActions;

    private AudioDocument document;

    private double viewStart;
    private double spp = 1D;
    private boolean fit = true;

    private int cursor;
    private int selectionStart;
    private int selectionEnd;
    private int anchor;
    private int fadeSample;

    private Drag drag = Drag.NONE;
    private int dragButton;
    private int lastX;
    private long lastClick;
    private int lastClickX;

    private ColorCode current;
    private ColorCode created;
    private ColorCode pressed;

    private EditorOutput output;
    private long builtState = -1L;
    private AudioDocument builtDocument;
    private float sentVolume = -1F;

    private final List<Waveform> waveforms = new ArrayList<>();
    private long waveformState = -1L;
    private AudioDocument waveformDocument;
    private boolean playing;
    private boolean looping;
    private int loopStart;
    private int playEnd;

    private final float[] levels = new float[2];
    private final float[] range = new float[2];

    public UIAudioEditor()
    {
        this.color = new UIColor((c) ->
        {
            if (this.current != null)
            {
                this.current.color = c;
                this.document.markCodes();
                this.onChange.run();
            }
        });
        this.color.relative(this).x(1F, -6).y(OVERVIEW_HEIGHT + RULER_HEIGHT + 4).wh(70, 16).anchorX(1F);
        this.color.setVisible(false);

        this.add(this.color);
    }

    public AudioDocument getDocument()
    {
        return this.document;
    }

    public void setDocument(AudioDocument document)
    {
        if (this.document == document)
        {
            return;
        }

        this.stop();

        this.document = document;
        this.cursor = this.selectionStart = this.selectionEnd = 0;
        this.viewStart = 0D;
        this.fit = true;
        this.drag = Drag.NONE;
        this.setCurrent(null);
    }

    public void documentChanged()
    {
        if (this.document == null)
        {
            return;
        }

        boolean wasPlaying = this.playing;

        if (wasPlaying)
        {
            this.stop();
        }

        int length = this.document.getLength();

        this.cursor = Math.min(this.cursor, length);
        this.selectionStart = Math.min(this.selectionStart, length);
        this.selectionEnd = Math.min(this.selectionEnd, length);

        if (this.current != null && !this.document.getCodes().contains(this.current))
        {
            this.setCurrent(null);
        }

        this.clampView();
    }

    public boolean hasSelection()
    {
        return this.selectionEnd > this.selectionStart;
    }

    public int getSelectionStart()
    {
        return this.hasSelection() ? this.selectionStart : this.cursor;
    }

    public int getSelectionEnd()
    {
        return this.hasSelection() ? this.selectionEnd : this.cursor;
    }

    public int getRangeStart()
    {
        return this.hasSelection() ? this.selectionStart : 0;
    }

    public int getRangeEnd()
    {
        return this.hasSelection() ? this.selectionEnd : this.document == null ? 0 : this.document.getLength();
    }

    public void select(int start, int end)
    {
        if (this.document == null)
        {
            return;
        }

        int length = this.document.getLength();

        this.selectionStart = Math.max(0, Math.min(length, Math.min(start, end)));
        this.selectionEnd = Math.max(0, Math.min(length, Math.max(start, end)));
        this.cursor = this.selectionStart;
    }

    public void selectAll()
    {
        if (this.document != null)
        {
            this.select(0, this.document.getLength());
        }
    }

    public void setCursor(int sample)
    {
        this.select(sample, sample);
    }

    public void addCode()
    {
        if (this.document == null || !this.hasSelection())
        {
            return;
        }

        ColorCode code = this.createCode(this.selectionStart);

        code.end = (float) this.document.toSeconds(this.selectionEnd);

        this.document.getCodes().add(code);
        this.document.markCodes();
        this.setCurrent(code);
        this.onChange.run();
    }

    public void removeCode(ColorCode code)
    {
        if (this.document != null && this.document.getCodes().remove(code))
        {
            this.document.markCodes();
            this.setCurrent(null);
            this.onChange.run();
        }
    }

    private ColorCode createCode(int sample)
    {
        float time = (float) this.document.toSeconds(sample);

        return new ColorCode(time, time, Colors.HSVtoRGB((float) Math.random(), 0.8F, 1F).getRGBColor());
    }

    private void setCurrent(ColorCode code)
    {
        this.current = code;
        this.color.setVisible(code != null);

        if (code != null)
        {
            this.color.setColor(code.color);
        }
    }

    public boolean isPlaying()
    {
        return this.playing && this.output != null && this.output.isPlaying();
    }

    public boolean isLooping()
    {
        return this.looping;
    }

    public void toggleLooping()
    {
        this.looping = !this.looping;
    }

    private int getPlayPosition()
    {
        return this.output == null || !this.playing ? this.cursor : this.document.toSample(this.output.getPosition());
    }

    private static String wantedDevice()
    {
        String chosen = BBSSettings.audioEditorOutput.get();

        return chosen.isEmpty() ? MinecraftClient.getInstance().options.getSoundDevice().getValue() : chosen;
    }

    public static float getVolume()
    {
        float volume = BBSSettings.audioEditorVolume.get();

        return volume < 0F ? MinecraftClient.getInstance().options.getSoundVolume(SoundCategory.MASTER) : volume;
    }

    private boolean prepareOutput()
    {
        if (this.document == null || this.document.getLength() == 0)
        {
            return false;
        }

        String device = wantedDevice();

        if (this.output != null && (this.output.hasFailed() || !this.output.getDeviceName().equals(device)))
        {
            this.releaseOutput();
        }

        if (this.output == null)
        {
            this.output = new EditorOutput(device);
        }

        if (this.builtDocument != this.document || this.builtState != this.document.getState())
        {
            Wave wave = this.document.toWave();

            this.output.load(wave.data, wave.numChannels, wave.sampleRate);
            this.builtDocument = this.document;
            this.builtState = this.document.getState();
        }

        this.sentVolume = getVolume();
        this.output.setVolume(this.sentVolume);

        return true;
    }

    private void releaseOutput()
    {
        if (this.output != null)
        {
            this.output.close();
            this.output = null;
        }

        this.playing = false;
        this.builtDocument = null;
        this.builtState = -1L;
    }

    public void restartOutput()
    {
        this.stop();
        this.releaseOutput();
    }

    public void togglePlayback()
    {
        if (this.playing)
        {
            this.cursor = this.getPlayPosition();
            this.output.stop();
            this.playing = false;

            return;
        }

        if (!this.prepareOutput())
        {
            return;
        }

        int length = this.document.getLength();
        int start = this.cursor >= length ? 0 : this.cursor;
        boolean inside = this.hasSelection() && start >= this.selectionStart && start < this.selectionEnd;

        this.loopStart = inside ? this.selectionStart : start;
        this.playEnd = inside ? this.selectionEnd : length;
        this.output.play((float) this.document.toSeconds(start), this.looping && this.loopStart == 0 && this.playEnd == length);
        this.playing = true;
    }

    private void scrub(int sample)
    {
        if (sample == this.cursor && !this.playing)
        {
            return;
        }

        this.cursor = sample;

        if (this.playing)
        {
            boolean inside = this.hasSelection() && sample >= this.selectionStart && sample < this.selectionEnd;

            this.loopStart = inside ? this.selectionStart : sample;
            this.playEnd = inside ? this.selectionEnd : this.document.getLength();
            this.output.seek((float) this.document.toSeconds(sample));
        }
    }

    public void stop()
    {
        if (this.output != null)
        {
            this.output.stop();
        }

        this.playing = false;
        this.levels[0] = this.levels[1] = 0F;
    }

    public void delete()
    {
        this.stop();
        this.releaseOutput();
    }

    private void updatePlayback()
    {
        float decayLeft = this.levels[0] * 0.86F;
        float decayRight = this.levels[1] * 0.86F;

        if (this.output != null && this.output.hasFailed())
        {
            this.releaseOutput();
            this.getContext().notifyError(L10n.lang("bbs.ui.audio_editor.wave.no_output"));
        }

        if (this.output != null && this.sentVolume != getVolume())
        {
            this.sentVolume = getVolume();
            this.output.setVolume(this.sentVolume);
        }

        if (this.playing && this.output != null)
        {
            int position = this.getPlayPosition();
            boolean ended = !this.output.isPlaying();

            if (ended || position >= this.playEnd)
            {
                if (this.looping)
                {
                    float from = (float) this.document.toSeconds(this.loopStart);

                    if (ended)
                    {
                        this.output.play(from, false);
                    }
                    else
                    {
                        this.output.seek(from);
                    }
                }
                else
                {
                    this.cursor = this.loopStart;
                    this.stop();
                }
            }

            if (this.playing)
            {
                for (int channel = 0; channel < 2; channel++)
                {
                    this.document.range(Math.min(channel, this.document.getChannels() - 1), position, position + 1024, this.range);

                    float peak = Math.max(Math.abs(this.range[0]), Math.abs(this.range[1]));

                    if (channel == 0) decayLeft = Math.max(decayLeft, peak);
                    else decayRight = Math.max(decayRight, peak);
                }

                this.follow(position);
            }
        }

        this.levels[0] = decayLeft;
        this.levels[1] = decayRight;
    }

    public float getLevel(int channel)
    {
        return this.levels[channel];
    }

    public double getPlayheadSeconds()
    {
        return this.document == null ? 0D : this.document.toSeconds(this.getPlayPosition());
    }

    private int waveTop()
    {
        return this.area.y + OVERVIEW_HEIGHT + RULER_HEIGHT;
    }

    private int waveBottom()
    {
        return this.area.ey() - INFO_HEIGHT;
    }

    private int toX(double sample)
    {
        return this.area.x + (int) Math.round(Math.max(-10000D, Math.min(10000D, (sample - this.viewStart) / this.spp)));
    }

    private int toSample(int x)
    {
        int sample = (int) Math.round(this.viewStart + (x - this.area.x) * this.spp);

        return Math.max(0, Math.min(this.document.getLength(), sample));
    }

    private double fitSpp()
    {
        return Math.max(MIN_SPP, this.document.getLength() / (double) Math.max(1, this.area.w));
    }

    private void clampView()
    {
        if (this.document == null)
        {
            return;
        }

        double max = this.fitSpp();

        if (this.fit || this.spp >= max)
        {
            this.spp = max;
            this.fit = true;
        }

        this.spp = Math.max(MIN_SPP, this.spp);
        this.viewStart = Math.max(0D, Math.min(this.document.getLength() - this.area.w * this.spp, this.viewStart));
    }

    private void follow(int position)
    {
        if (this.drag == Drag.NONE && !this.fit && (position < this.viewStart || position > this.viewStart + this.area.w * this.spp))
        {
            this.viewStart = position - this.area.w * this.spp * 0.05D;
            this.clampView();
        }
    }

    public void zoom(double factor, int x)
    {
        if (this.document == null)
        {
            return;
        }

        double at = this.viewStart + (x - this.area.x) * this.spp;

        this.spp = Math.max(MIN_SPP, Math.min(this.fitSpp(), this.spp * factor));
        this.fit = this.spp >= this.fitSpp();
        this.viewStart = at - (x - this.area.x) * this.spp;
        this.clampView();
    }

    private ColorCode codeAt(int x, int y)
    {
        if (y < this.waveTop() || y >= this.waveBottom())
        {
            return null;
        }

        for (int i = this.document.getCodes().size() - 1; i >= 0; i--)
        {
            ColorCode code = this.document.getCodes().get(i);

            if (x >= this.codeX(code.start) && x < this.codeX(code.end))
            {
                return code;
            }
        }

        return null;
    }

    private int codeX(float seconds)
    {
        return this.toX(seconds * (double) this.document.getSampleRate());
    }

    private boolean grabCodeEdge(int x, int y)
    {
        if (this.current == null || y < this.waveTop() || y >= this.waveBottom())
        {
            return false;
        }

        boolean start = Math.abs(x - this.codeX(this.current.start)) <= 3;
        boolean end = Math.abs(x - this.codeX(this.current.end)) <= 3;

        if (!start && !end)
        {
            return false;
        }

        this.created = this.current;
        this.anchor = this.document.toSample(start && !end ? this.current.end : this.current.start);
        this.drag = Drag.CODE;

        return true;
    }

    private boolean isHandle(int mouseX, int mouseY, int x)
    {
        return mouseY >= this.waveTop() && mouseY < this.waveTop() + HANDLE + 2 && Math.abs(mouseX - x) <= HANDLE;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.document == null || !this.area.isInside(context))
        {
            return super.subMouseClicked(context);
        }

        if (this.color.isVisible() && this.color.area.isInside(context))
        {
            return super.subMouseClicked(context);
        }

        this.lastX = context.mouseX;
        this.dragButton = context.mouseButton;

        if (context.mouseButton == 2)
        {
            this.drag = Drag.PAN;

            return true;
        }

        if (context.mouseButton == 1)
        {
            ColorCode code = this.codeAt(context.mouseX, context.mouseY);

            context.replaceContextMenu((menu) ->
            {
                if (this.contextActions != null)
                {
                    this.contextActions.run();
                }

                if (this.hasSelection())
                {
                    menu.action(Icons.ADD, L10n.lang("bbs.ui.audio_editor.context.add"), this::addCode);
                }

                if (code != null)
                {
                    menu.action(Icons.REMOVE, L10n.lang("bbs.ui.audio_editor.context.remove"), () -> this.removeCode(code));
                }

                menu.action(Icons.COPY, L10n.lang("bbs.ui.audio_editor.wave.select_all"), this::selectAll);
            });

            return true;
        }

        if (context.mouseY < this.area.y + OVERVIEW_HEIGHT)
        {
            this.drag = Drag.OVERVIEW;
            this.centerAt(context.mouseX);

            return true;
        }

        if (context.mouseY < this.waveTop())
        {
            this.drag = Drag.SCRUB;
            this.scrub(this.toSample(context.mouseX));

            return true;
        }

        if (this.isHandle(context.mouseX, context.mouseY, this.toX(0)))
        {
            this.drag = Drag.FADE_IN;
            this.fadeSample = 0;

            return true;
        }

        if (this.isHandle(context.mouseX, context.mouseY, this.toX(this.document.getLength())))
        {
            this.drag = Drag.FADE_OUT;
            this.fadeSample = this.document.getLength();

            return true;
        }

        int sample = this.toSample(context.mouseX);

        if (!Window.isCtrlPressed() && this.grabCodeEdge(context.mouseX, context.mouseY))
        {
            return true;
        }

        if (Window.isCtrlPressed())
        {
            this.created = this.createCode(sample);
            this.anchor = sample;
            this.document.getCodes().add(this.created);
            this.setCurrent(this.created);
            this.drag = Drag.CODE;

            return true;
        }

        long now = System.currentTimeMillis();

        if (now - this.lastClick < 280L && Math.abs(context.mouseX - this.lastClickX) < 4)
        {
            if (this.pressed != null)
            {
                this.select(this.document.toSample(this.pressed.start), this.document.toSample(this.pressed.end));
            }
            else
            {
                this.selectAll();
            }

            this.lastClick = 0L;

            return true;
        }

        this.lastClick = now;
        this.lastClickX = context.mouseX;
        this.pressed = this.codeAt(context.mouseX, context.mouseY);

        if (this.playing)
        {
            this.stop();
        }

        if (Window.isShiftPressed())
        {
            this.anchor = this.hasSelection() && sample < (this.selectionStart + this.selectionEnd) / 2 ? this.selectionEnd : this.getSelectionStart();
            this.select(this.anchor, sample);
        }
        else
        {
            this.anchor = sample;
            this.setCursor(sample);
        }

        this.drag = Drag.SELECT;

        return true;
    }

    private void centerAt(int x)
    {
        double sample = (x - this.area.x) / (double) Math.max(1, this.area.w) * this.document.getLength();

        this.viewStart = sample - this.area.w * this.spp * 0.5D;
        this.clampView();
    }

    private void finishDrag()
    {
        Drag finished = this.drag;

        this.drag = Drag.NONE;

        if (finished == Drag.FADE_IN && this.fadeSample > 0)
        {
            this.document.fadeIn(L10n.lang("bbs.ui.audio_editor.wave.fade_in").get(), 0, this.fadeSample);
            this.documentChanged();
            this.onChange.run();
        }
        else if (finished == Drag.FADE_OUT && this.fadeSample < this.document.getLength())
        {
            this.document.fadeOut(L10n.lang("bbs.ui.audio_editor.wave.fade_out").get(), this.fadeSample, this.document.getLength());
            this.documentChanged();
            this.onChange.run();
        }
        else if (finished == Drag.SELECT && !this.hasSelection())
        {
            this.setCurrent(this.pressed);
        }
        else if (finished == Drag.CODE && this.created != null)
        {
            if (this.created.end - this.created.start < 0.01F)
            {
                this.document.getCodes().remove(this.created);
                this.setCurrent(null);
            }
            else
            {
                this.document.markCodes();
                this.onChange.run();
            }

            this.created = null;
        }
    }

    private void handleDrag(UIContext context)
    {
        if (this.drag == Drag.NONE)
        {
            return;
        }

        if (!Window.isMouseButtonPressed(this.dragButton))
        {
            this.finishDrag();

            return;
        }

        if (this.drag == Drag.PAN)
        {
            this.viewStart -= (context.mouseX - this.lastX) * this.spp;
            this.clampView();
        }
        else if (this.drag == Drag.OVERVIEW)
        {
            this.centerAt(context.mouseX);
        }
        else if (this.drag == Drag.SCRUB)
        {
            int sample = this.toSample(context.mouseX);

            if (sample != this.cursor)
            {
                this.scrub(sample);
            }
        }
        else
        {
            if (context.mouseX < this.area.x || context.mouseX > this.area.ex())
            {
                this.viewStart += (context.mouseX < this.area.x ? -8D : 8D) * this.spp;
                this.clampView();
            }

            int sample = this.toSample(context.mouseX);

            if (this.drag == Drag.SELECT && Math.abs(context.mouseX - this.toX(this.anchor)) > 1)
            {
                this.select(this.anchor, sample);
            }
            else if (this.drag == Drag.FADE_IN || this.drag == Drag.FADE_OUT)
            {
                this.fadeSample = sample;
            }
            else if (this.drag == Drag.CODE && this.created != null)
            {
                this.created.start = (float) this.document.toSeconds(Math.min(this.anchor, sample));
                this.created.end = (float) this.document.toSeconds(Math.max(this.anchor, sample));
            }
        }

        this.lastX = context.mouseX;
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.drag != Drag.NONE && context.mouseButton == this.dragButton)
        {
            this.finishDrag();
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.document != null && this.area.isInside(context) && context.mouseWheel != 0D)
        {
            if (Window.isShiftPressed())
            {
                this.viewStart -= Math.signum(context.mouseWheel) * this.area.w * this.spp * 0.15D;
                this.clampView();
            }
            else
            {
                this.zoom(context.mouseWheel > 0D ? 0.8D : 1.25D, context.mouseX);
            }

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.document != null)
        {
            this.clampView();
            this.updatePlayback();
            this.handleDrag(context);
            this.renderDocument(context);
        }

        super.render(context);
    }

    private void renderDocument(UIContext context)
    {
        Batcher2D batcher = context.batcher;
        Area area = this.area;
        int accent = Colors.A100 | BBSSettings.primaryColor.get();
        int top = this.waveTop();
        int bottom = this.waveBottom();
        int channels = this.document.getChannels();
        int height = (bottom - top) / channels;

        batcher.box(area.x, area.y, area.ex(), area.ey(), BBSSettings.deepSurface());
        batcher.clip(area, context);

        this.updateWaveforms();
        this.renderOverview(context, accent);
        this.renderRuler(context, top);

        this.renderWaveforms(context, accent, top, height);

        if (this.hasSelection())
        {
            batcher.box(this.toX(this.selectionStart), top, this.toX(this.selectionEnd), bottom, Colors.setA(Colors.WHITE, 0.18F));
        }

        if (channels > 1)
        {
            batcher.box(area.x, top + height, area.ex(), top + height + 1, BBSSettings.deepSurface());
        }

        this.renderCurrentCode(context, top, bottom);
        this.renderFades(context, top, bottom);

        if (this.hasSelection())
        {
            int a = this.toX(this.selectionStart);
            int b = this.toX(this.selectionEnd);

            batcher.box(a, top, a + 1, bottom, Colors.WHITE);
            batcher.box(b, top, b + 1, bottom, Colors.WHITE);
        }

        int playhead = this.toX(this.getPlayPosition());

        batcher.box(playhead, top - RULER_HEIGHT, playhead + 1, bottom, 0xffff3f8a);

        this.renderInfo(context, bottom);
        batcher.unclip(context);
    }

    private void updateWaveforms()
    {
        if (this.waveformDocument == this.document && this.waveformState == this.document.getState())
        {
            return;
        }

        this.waveforms.clear();

        for (int channel = 0; channel < this.document.getChannels(); channel++)
        {
            Waveform waveform = new Waveform();

            waveform.populate(this.document.toWave(channel), 100, 100);
            this.waveforms.add(waveform);
        }

        this.waveformDocument = this.document;
        this.waveformState = this.document.getState();
    }

    private void renderWaveforms(UIContext context, int accent, int top, int height)
    {
        float start = (float) (this.viewStart / this.document.getSampleRate());
        float end = (float) ((this.viewStart + this.area.w * this.spp) / this.document.getSampleRate());

        for (int channel = 0; channel < this.waveforms.size(); channel++)
        {
            Waveform waveform = this.waveforms.get(channel);
            int y = top + height * channel;

            context.batcher.box(this.area.x, y, this.area.ex(), y + height, Colors.A100 | Colors.mulRGB(accent, 0.38F));
            waveform.render(this.document.getCodes(), null);
            waveform.render(context.batcher, Colors.WHITE, this.area.x, y, this.area.w, height, start, end);
        }
    }

    private void renderCurrentCode(UIContext context, int top, int bottom)
    {
        if (this.current == null)
        {
            return;
        }

        int a = this.codeX(this.current.start);
        int b = this.codeX(this.current.end);
        int color = Colors.A100 | (this.current.color & Colors.RGB);

        context.batcher.outline(a, top, b, bottom, color);
        context.batcher.box(a - 1, top + (bottom - top) / 2 - 10, a + 2, top + (bottom - top) / 2 + 10, Colors.WHITE);
        context.batcher.box(b - 2, top + (bottom - top) / 2 - 10, b + 1, top + (bottom - top) / 2 + 10, Colors.WHITE);
    }

    private void renderOverview(UIContext context, int accent)
    {
        Batcher2D batcher = context.batcher;
        Area area = this.area;
        Waveform waveform = this.waveforms.get(0);

        batcher.box(area.x, area.y, area.ex(), area.y + OVERVIEW_HEIGHT, Colors.A100 | Colors.mulRGB(accent, 0.25F));
        waveform.render(this.document.getCodes(), null);
        waveform.render(batcher, 0x99ffffff, area.x, area.y, area.w, OVERVIEW_HEIGHT, 0F, this.document.getDuration());

        if (this.document.getLength() > 0)
        {
            int a = area.x + (int) (this.viewStart / this.document.getLength() * area.w);
            int b = area.x + (int) (Math.min(1D, (this.viewStart + area.w * this.spp) / this.document.getLength()) * area.w);

            batcher.box(a, area.y, b, area.y + OVERVIEW_HEIGHT, Colors.setA(Colors.WHITE, 0.1F));
            batcher.outline(a, area.y, b, area.y + OVERVIEW_HEIGHT, Colors.setA(Colors.WHITE, 0.8F));
        }
    }

    private void renderRuler(UIContext context, int top)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        double secondsPerPixel = this.spp / this.document.getSampleRate();
        double[] steps = {0.001D, 0.002D, 0.005D, 0.01D, 0.02D, 0.05D, 0.1D, 0.2D, 0.5D, 1D, 2D, 5D, 10D, 15D, 30D, 60D, 120D, 300D, 600D};
        double step = steps[steps.length - 1];

        for (double candidate : steps)
        {
            if (candidate / secondsPerPixel >= 60D)
            {
                step = candidate;

                break;
            }
        }

        int y = top - RULER_HEIGHT;
        long index = (long) Math.floor(this.viewStart / this.document.getSampleRate() / step);

        batcher.box(this.area.x, top - 1, this.area.ex(), top, BBSSettings.dividerColor());

        while (true)
        {
            double time = index * step;
            int x = this.toX(time * this.document.getSampleRate());

            if (x > this.area.ex())
            {
                break;
            }

            batcher.box(x, y, x + 1, top, BBSSettings.dividerColor());
            batcher.text(format(time, step < 1D), x + 3, y + (RULER_HEIGHT - font.getHeight()) / 2 + 1, Colors.setA(Colors.WHITE, 0.55F));
            index++;
        }
    }

    public static String format(double seconds, boolean precise)
    {
        int minutes = (int) (seconds / 60D);
        double rest = seconds - minutes * 60D;

        return precise ? String.format(Locale.ROOT, "%d:%06.3f", minutes, rest) : String.format(Locale.ROOT, "%d:%02d", minutes, (int) Math.floor(rest + 0.0005D));
    }

    private void renderFades(UIContext context, int top, int bottom)
    {
        int length = this.document.getLength();
        int start = this.toX(0);
        int end = this.toX(length);
        int orange = 0xffffb52e;

        if (this.drag == Drag.FADE_IN)
        {
            this.renderSlope(context, start, bottom, this.toX(this.fadeSample), top, orange);
        }
        else if (this.drag == Drag.FADE_OUT)
        {
            this.renderSlope(context, this.toX(this.fadeSample), top, end, bottom, orange);
        }

        int in = this.drag == Drag.FADE_IN ? this.toX(this.fadeSample) : start;
        int out = this.drag == Drag.FADE_OUT ? this.toX(this.fadeSample) : end;

        context.batcher.box(in, top + 1, in + HANDLE, top + 1 + HANDLE, orange);
        context.batcher.box(out - HANDLE, top + 1, out, top + 1 + HANDLE, orange);
    }

    private void renderSlope(UIContext context, int x1, int y1, int x2, int y2, int color)
    {
        int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));

        context.batcher.beginBatch();

        for (int i = 0; i <= steps; i++)
        {
            float x = x1 + (x2 - x1) * i / (float) steps;
            float y = y1 + (y2 - y1) * i / (float) steps;

            context.batcher.box(x, y, x + 1, y + 1, color);
        }

        context.batcher.endBatch();
    }

    private void renderInfo(UIContext context, int bottom)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        int y = bottom + (INFO_HEIGHT - font.getHeight()) / 2 + 1;
        int start = this.getRangeStart();
        int end = this.getRangeEnd();
        String left = L10n.lang("bbs.ui.audio_editor.wave.info").format(
            format(this.document.toSeconds(this.getSelectionStart()), true),
            format(this.document.toSeconds(this.getSelectionEnd()), true),
            format(this.document.toSeconds(this.getSelectionEnd() - this.getSelectionStart()), true)
        ).get();
        String right = this.document.getSampleRate() + " Hz · " + L10n.lang(this.document.getChannels() > 1 ? "bbs.ui.audio_editor.wave.stereo" : "bbs.ui.audio_editor.wave.mono").get();

        if (end - start <= this.document.getSampleRate() * 30 || this.drag == Drag.NONE)
        {
            right = String.format(Locale.ROOT, "%.1f dB · RMS %.1f dB · ", AudioDocument.toDecibels(this.peak(start, end)), AudioDocument.toDecibels(this.rms(start, end))) + right;
        }

        batcher.box(this.area.x, bottom, this.area.ex(), this.area.ey(), BBSSettings.baseSurface());
        batcher.text(left, this.area.x + 4, y, Colors.LIGHTEST_GRAY);

        if (font.getWidth(left) + font.getWidth(right) + 16 < this.area.w)
        {
            batcher.text(right, this.area.ex() - font.getWidth(right) - 4, y, Colors.setA(Colors.WHITE, 0.55F));
        }
    }

    private long statsKey = Long.MIN_VALUE;
    private AudioDocument statsDocument;
    private float statsPeak;
    private float statsRms;

    private void updateStats(int start, int end)
    {
        long key = ((long) start << 32 | end) * 31L + this.document.getState();

        if (key != this.statsKey || this.statsDocument != this.document)
        {
            this.statsKey = key;
            this.statsDocument = this.document;
            this.statsPeak = this.document.getPeak(start, end);
            this.statsRms = this.document.getRms(start, end);
        }
    }

    private float peak(int start, int end)
    {
        if (this.drag == Drag.NONE)
        {
            this.updateStats(start, end);
        }

        return this.statsPeak;
    }

    private float rms(int start, int end)
    {
        return this.statsRms;
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.document != null && (context.isPressed(GLFW.GLFW_KEY_HOME) || context.isPressed(GLFW.GLFW_KEY_END)))
        {
            this.setCursor(context.isPressed(GLFW.GLFW_KEY_HOME) ? 0 : this.document.getLength());
            this.viewStart = this.cursor - this.area.w * this.spp * 0.5D;
            this.clampView();

            return true;
        }

        return super.subKeyPressed(context);
    }
}
