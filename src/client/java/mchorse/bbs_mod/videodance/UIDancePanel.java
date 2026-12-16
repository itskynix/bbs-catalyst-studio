package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.SoundPlayer;
import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIFileDialogs;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class UIDancePanel extends UIOverlayPanel
{
    public static final int SIDE = 190;
    private static final int LEFT = SIDE + 6;
    private static final int MEGABYTE = 1024 * 1024;
    private static final int MOST_DANCERS = 8;
    private static final double FORMATION_LIMIT = 6D;
    private static final int[] COLORS = {0xFF1FC8E3, 0xFFFF3D81, 0xFFFFB02E, 0xFF37D67A, 0xFFA45CFF, 0xFF4C8DFF, 0xFFFF6B4A, 0xFFD6E35A};
    private static final int IDLE = 0xFF2A3B4F;

    private static File lastVideo;

    private final Film film;
    private final Runnable refresh;
    private final List<Replay> actors = new ArrayList<>();
    private final List<DanceSlot> slots = new ArrayList<>();
    private final Map<Replay, ModelForm> previews = new IdentityHashMap<>();
    private final Map<Replay, Pose> poses = new IdentityHashMap<>();
    private final boolean ffmpeg;

    private final UIDanceVideo video;
    private final UIDanceStage stage;
    private final UIDanceLock lock;
    private final UIElement previewTitle;

    private final UIScrollView settings;
    private final UIElement dancerList;
    private final UIElement manualTools;
    final UIDanceDepth depthEditor;
    private final UIButton videoButton;
    private final UIButton autoButton;
    private final UIButton manualButton;
    private final UIText help;
    private final UITrackpad from;
    private final UITrackpad length;
    private final UITrackpad tick;
    private final UIToggle onlyNew;
    private final UIButton settingsButton;
    private boolean walking = BBSSettings.danceWalk.get();
    private boolean advancedDepth = BBSSettings.danceAdvancedDepth.get();
    private boolean depthMap = DanceFiles.useDepth();
    private boolean contacts = BBSSettings.danceContacts.get();
    private final List<DanceMotion> contactPreview = new ArrayList<>();
    private final List<DanceScene.Track> previewTracks = new ArrayList<>();
    private boolean sharedPreview;
    private final UIButton copyButton;
    private final UIIcon playIcon;
    private final UIButton bones;
    private final UIButton speedButton;
    private final UIButton analyse;
    private final UIButton apply;
    private final UIButton resetButton;
    private final UIButton clearPosesButton;
    private final UIButton redetect;
    private final UIButton peopleButton;
    private final UIButton frontButton;
    private final UIButton sideButton;
    private final UIElement videoHeader;
    private final UIElement previewHeader;

    private DanceClip clip;
    private SoundPlayer player;
    private DanceJob job;
    private IKey message;

    private double time;
    private long last = System.nanoTime();
    private float speed = 1F;
    private boolean playing;
    private boolean manual;
    private boolean showBones = true;
    private boolean analysed;
    private boolean closed;
    private boolean stale;
    private boolean rangeStale;
    private boolean applied;
    private boolean leaving;
    private boolean asking;
    private boolean partialShown;
    private List<DanceTracker.Sight> sightsCache;
    private int analysedStart;
    private int selected;
    private boolean detected;
    private boolean detectedShown;
    private boolean showPeople = true;
    private boolean fitted;
    private float[][][] people;
    private int peopleCount;
    private int detectedStart;
    private int imageWidth = 1;
    private int imageHeight = 1;
    private long lastShown;
    private int shownReady;

    public UIDancePanel(Film film, Replay replay, int cursor, Runnable refresh)
    {
        super(L10n.lang("bbs.ui.video_dance.title"));

        this.film = film;
        this.refresh = refresh;
        this.ffmpeg = FFMpegUtils.checkFFMPEG();
        this.actors.add(replay);
        this.slots.add(new DanceSlot());

        this.video = new UIDanceVideo(this);
        this.stage = new UIDanceStage(this);
        this.lock = new UIDanceLock(this, this::cancelJob);

        this.videoButton = new UIButton(L10n.lang("bbs.ui.video_dance.video"), (b) -> this.pickVideo());
        this.from = new UITrackpad((v) -> this.rangeChanged()).limit(0D, 1200D);
        this.length = new UITrackpad((v) -> this.rangeChanged()).limit(1D, 600D);
        this.tick = new UITrackpad().limit(0D, 1000000D, true);
        this.from.setValue(0D);
        this.length.setValue(10D);
        this.tick.setValue(cursor);

        UIButton setIn = new UIButton(L10n.lang("bbs.ui.video_dance.set_in"), (b) -> this.markIn());
        UIButton setOut = new UIButton(L10n.lang("bbs.ui.video_dance.set_out"), (b) -> this.markOut());

        this.resetButton = new UIButton(L10n.lang("bbs.ui.video_dance.reset"), (b) -> this.askReset());
        this.resetButton.color(0xFF8A2F2F);
        this.resetButton.tooltip(L10n.lang("bbs.ui.video_dance.reset_tooltip"));
        this.clearPosesButton = new UIButton(L10n.lang("bbs.ui.video_dance.clear_poses"), (b) -> this.askClearPoses());
        this.clearPosesButton.color(0xFF8A2F2F);
        this.clearPosesButton.tooltip(L10n.lang("bbs.ui.video_dance.clear_poses_tooltip"));
        this.redetect = new UIButton(L10n.lang("bbs.ui.video_dance.redetect"), (b) -> this.detect());
        this.redetect.tooltip(L10n.lang("bbs.ui.video_dance.redetect_tooltip"));
        this.redetect.setVisible(false);

        this.autoButton = new UIButton(L10n.lang("bbs.ui.video_dance.auto"), (b) -> this.setManual(false));
        this.manualButton = new UIButton(L10n.lang("bbs.ui.video_dance.manual"), (b) -> this.setManual(true));
        this.help = new UIText(IKey.raw(""));
        this.dancerList = UI.column(2);

        UIButton add = new UIButton(L10n.lang("bbs.ui.video_dance.add_dancer"), (b) -> this.pickDancer());
        UIButton dropPin = new UIButton(L10n.lang("bbs.ui.video_dance.drop_pin"), (b) -> this.dropPin());
        UIButton clearPins = new UIButton(L10n.lang("bbs.ui.video_dance.clear_pins"), (b) -> this.clearPins());

        this.depthEditor = new UIDanceDepth(this);
        this.manualTools = UI.column(2, dropPin, clearPins, this.depthEditor.controls);

        this.onlyNew = new UIToggle(L10n.lang("bbs.ui.video_dance.only_new"), BBSSettings.danceOnlyNew.get(), (b) -> BBSSettings.danceOnlyNew.set(b.getValue()));
        this.settingsButton = new UIButton(L10n.lang("bbs.ui.video_dance.open_settings"), (b) -> this.openSettings());
        this.settingsButton.h(18);
        this.settingsButton.tooltip(L10n.lang("bbs.ui.video_dance.open_settings_tooltip"));
        this.onlyNew.tooltip(L10n.lang("bbs.ui.video_dance.only_new_tooltip"));
        this.onlyNew.setVisible(false);
        this.copyButton = new UIButton(L10n.lang("bbs.ui.video_dance.copy_script"), (b) -> this.copyScript());
        this.copyButton.h(18);
        this.copyButton.tooltip(L10n.lang("bbs.ui.video_dance.copy_script_tooltip"));

        for (UIButton button : new UIButton[] {this.videoButton, setIn, setOut, this.autoButton, this.manualButton, add, dropPin, clearPins, this.resetButton, this.clearPosesButton, this.redetect})
        {
            button.h(18);
        }

        this.settings = UI.scrollView(4, 6,
            section("bbs.ui.video_dance.section.video"),
            this.videoButton,
            this.resetButton,
            UI.label(L10n.lang("bbs.ui.video_dance.from")),
            this.from,
            UI.label(L10n.lang("bbs.ui.video_dance.length")),
            this.length,
            setIn,
            setOut,
            UI.label(L10n.lang("bbs.ui.video_dance.tick")),
            this.tick,
            section("bbs.ui.video_dance.section.tracking"),
            UI.row(0, this.autoButton, this.manualButton),
            this.help,
            section("bbs.ui.video_dance.dancers"),
            this.dancerList,
            add,
            this.redetect,
            this.onlyNew,
            this.manualTools,
            section("bbs.ui.video_dance.section.options"),
            this.settingsButton,
            this.clearPosesButton,
            section("bbs.ui.video_dance.section.export"),
            this.copyButton
        );
        this.settings.relative(this.content).xy(2, 2).w(SIDE).h(1F, -4);

        UIElement videoHeader = header("bbs.ui.video_dance.section.video");
        UIElement previewHeader = new UIElement();

        this.videoHeader = videoHeader;
        this.previewHeader = previewHeader;

        this.previewTitle = header("bbs.ui.video_dance.preview");
        this.previewTitle.relative(previewHeader).wh(1F, 1F);
        previewHeader.add(this.previewTitle);

        videoHeader.relative(this.content).xy(LEFT, 4).w(0.5F, 77 - LEFT).h(14);
        previewHeader.relative(this.content).x(0.5F, 81).y(4).w(0.5F, -85).h(14);
        this.video.relative(this.content).xy(LEFT, 18).w(0.5F, 77 - LEFT).h(1F, -160);
        this.stage.relative(this.content).x(0.5F, 81).y(18).w(0.5F, -85).h(1F, -160);

        this.bones = new UIButton(L10n.lang("bbs.ui.video_dance.bones"), (b) -> this.toggleBones());
        this.peopleButton = new UIButton(L10n.lang("bbs.ui.video_dance.people"), (b) -> this.showPeople = !this.showPeople);
        this.peopleButton.tooltip(L10n.lang("bbs.ui.video_dance.people_tooltip"));
        this.bones.relative(videoHeader).x(1F, -62).y(0).wh(62, 14);
        this.peopleButton.relative(videoHeader).x(1F, -110).y(0).wh(46, 14);

        this.frontButton = new UIButton(L10n.lang("bbs.ui.video_dance.view_front"), (b) -> this.stage.look(0F));
        this.sideButton = new UIButton(L10n.lang("bbs.ui.video_dance.view_side"), (b) -> this.stage.look(90F));

        this.frontButton.relative(previewHeader).x(1F, -106).y(0).wh(64, 14);
        this.sideButton.relative(previewHeader).x(1F, -40).y(0).wh(40, 14);

        UIElement transport = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                UIDancePanel.this.renderTime(context, this.area.x + 134, this.area.y + 5);
                super.render(context);
            }
        };

        transport.relative(this.content).x(LEFT).y(1F, -139).w(1F, -(LEFT + 4)).h(18);

        UIIcon home = new UIIcon(Icons.SHIFT_BACKWARD, (b) -> this.seek(this.getRangeStart()));
        UIIcon previous = new UIIcon(Icons.FRAME_PREV, (b) -> this.nudge(-1));
        UIIcon next = new UIIcon(Icons.FRAME_NEXT, (b) -> this.nudge(1));
        UIIcon end = new UIIcon(Icons.SHIFT_FORWARD, (b) -> this.seek(this.getRangeEnd() - 1));

        this.playIcon = new UIIcon(Icons.PLAY, (b) -> this.togglePlay());
        this.speedButton = new UIButton(IKey.raw("1x"), (b) -> this.cycleSpeed());

        UIIcon[] icons = {home, previous, this.playIcon, next, end};

        for (int i = 0; i < icons.length; i++)
        {
            icons[i].relative(transport).x(i * 19).y(0).wh(18, 18);
            transport.add(icons[i]);
        }

        this.speedButton.relative(transport).x(98).y(1).wh(30, 16);
        transport.add(this.speedButton);

        UIDanceTimeline timeline = new UIDanceTimeline(this);

        timeline.relative(this.content).x(LEFT).y(1F, -119).w(1F, -(LEFT + 4)).h(82);

        UIElement status = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                UIDancePanel.this.renderStatus(context, this.area.x, this.area.y, this.area.w);
                super.render(context);
            }
        };

        status.relative(this.content).x(LEFT).y(1F, -33).w(1F, -(LEFT + 240)).h(30);
        this.analyse = new UIButton(L10n.lang("bbs.ui.video_dance.create"), (b) -> this.act());
        this.analyse.relative(this.content).x(1F, -232).y(1F, -28).wh(150, 20);
        this.apply = new UIButton(L10n.lang("bbs.ui.video_dance.apply"), (b) -> this.write());
        this.apply.relative(this.content).x(1F, -76).y(1F, -28).wh(72, 20);
        this.apply.color(0xFF2E9E63);
        this.lock.full(this.content);
        this.lock.setVisible(false);

        this.content.add(this.settings, videoHeader, previewHeader, this.video, this.stage, transport, timeline, status, this.analyse, this.apply);
        videoHeader.add(this.bones, this.peopleButton);
        previewHeader.add(this.frontButton, this.sideButton);
        this.content.add(this.lock);

        this.rebuildDancers();
        this.setManual(false);
        this.stage.look(0F);

        if (lastVideo != null && lastVideo.isFile() && this.ffmpeg)
        {
            this.openVideo(lastVideo);
        }
    }

    @Override
    public int getMinWidth()
    {
        return 660;
    }

    @Override
    public int getMinHeight()
    {
        return 330;
    }

    private static UIElement section(String key)
    {
        return UI.label(L10n.lang(key), 12).labelAnchor(0F, 0.5F).background(() -> BBSSettings.primaryColor(Colors.A50)).marginTop(5);
    }

    private static UIElement header(String key)
    {
        return UI.label(L10n.lang(key), 14).labelAnchor(0F, 0.5F).background(() -> BBSSettings.primaryColor(Colors.A50));
    }

    public int getDancerCount()
    {
        return this.actors.size();
    }

    public boolean isWorking()
    {
        return this.job != null;
    }

    public boolean isOverViewport(UIContext context)
    {
        return this.video.area.isInside(context) || this.stage.area.isInside(context);
    }

    public boolean peopleVisible()
    {
        return this.showPeople && this.people != null && this.job == null;
    }

    public float[][] peopleNow()
    {
        if (this.people == null)
        {
            return null;
        }

        int index = this.getFrame() - this.detectedStart;

        return index >= 0 && index < this.people.length ? this.people[index] : null;
    }

    public int imageWidth()
    {
        return this.imageWidth;
    }

    public int imageHeight()
    {
        return this.imageHeight;
    }

    public int owner(int person)
    {
        for (int i = 0; i < this.slots.size(); i++)
        {
            if (this.slots.get(i).person == person)
            {
                return i;
            }
        }

        return -1;
    }

    public void assign(int person)
    {
        this.give(this.selected, this.slots.get(this.selected).person == person ? -1 : person);
    }

    private void give(int index, int person)
    {
        DanceSlot slot = this.slots.get(index);
        int other = person < 0 ? -1 : this.owner(person);

        if (other >= 0 && other != index)
        {
            this.slots.get(other).person = slot.person;
        }

        slot.person = person;
        this.applied = false;

        if (this.analysed)
        {
            this.stale = true;
        }

        this.rebuildDancers();
    }

    private void cyclePerson(int index)
    {
        int next = this.slots.get(index).person + 1;

        this.give(index, next >= this.peopleCount ? -1 : next);
    }

    private void autoAssign(boolean all)
    {
        if (this.people == null || this.peopleCount <= 0)
        {
            return;
        }

        double[] weight = new double[this.peopleCount];
        double[] sideSum = new double[this.peopleCount];
        int[] seen = new int[this.peopleCount];

        for (float[][] boxes : this.people)
        {
            if (boxes == null)
            {
                continue;
            }

            for (int p = 0; p < Math.min(boxes.length, this.peopleCount); p++)
            {
                if (boxes[p] != null)
                {
                    weight[p] += DanceTracker.area(boxes[p]);
                    sideSum[p] += (boxes[p][0] + boxes[p][2]) / 2D;
                    seen[p] += 1;
                }
            }
        }

        List<Integer> order = new ArrayList<>();

        for (int p = 0; p < this.peopleCount; p++)
        {
            order.add(p);
        }

        order.sort((a, b) -> Double.compare(weight[b], weight[a]));

        if (all)
        {
            for (DanceSlot slot : this.slots)
            {
                slot.person = -1;
            }
        }

        for (DanceSlot slot : this.slots)
        {
            if (slot.person >= 0 && slot.person < this.peopleCount)
            {
                continue;
            }

            slot.person = -1;

            for (int p : order)
            {
                if (this.owner(p) < 0 && seen[p] > 0)
                {
                    slot.person = p;

                    break;
                }
            }
        }

        if (all)
        {
            List<Integer> chosen = new ArrayList<>();

            for (DanceSlot slot : this.slots)
            {
                if (slot.person >= 0)
                {
                    chosen.add(slot.person);
                }
            }

            chosen.sort((a, b) -> Double.compare(sideSum[a] / Math.max(1, seen[a]), sideSum[b] / Math.max(1, seen[b])));

            int next = 0;

            for (DanceSlot slot : this.slots)
            {
                if (slot.person >= 0)
                {
                    slot.person = chosen.get(next++);
                }
            }
        }
    }

    public int getSelected()
    {
        return this.selected;
    }

    public DanceSlot slot(int index)
    {
        return this.slots.get(index);
    }

    public String name(int index)
    {
        return this.actors.get(index).getName();
    }

    public int color(int index)
    {
        return COLORS[index % COLORS.length];
    }

    public boolean isManual()
    {
        return this.manual;
    }

    public boolean showBones()
    {
        return this.showBones;
    }

    public int getAnalysedStart()
    {
        return this.analysedStart;
    }

    public int getTotalFrames()
    {
        int count = this.clip == null ? 0 : this.clip.getCount();

        return count > 0 ? count : 200;
    }

    public int getRangeStart()
    {
        return Math.max(0, Math.min(this.getTotalFrames() - 1, (int) Math.round(this.from.getValue() * DanceVideo.RATE)));
    }

    public int getRangeEnd()
    {
        int end = this.getRangeStart() + (int) Math.round(this.length.getValue() * DanceVideo.RATE);

        return Math.min(this.getTotalFrames(), end);
    }

    public int getFrame()
    {
        return Math.max(0, Math.min(this.getTotalFrames() - 1, (int) Math.round(this.time * DanceVideo.RATE)));
    }

    public Texture picture()
    {
        return this.clip == null ? null : this.clip.getFrame(this.getFrame());
    }

    public DancePin figure(int index)
    {
        DanceSlot slot = this.slots.get(index);
        int frame = this.getFrame();
        DancePin pin = slot.pins.get(frame);

        if (pin != null)
        {
            return pin.copy();
        }

        int offset = frame - this.analysedStart;

        if (slot.frames != null && offset >= 0 && offset < slot.frames.size() && slot.frames.get(offset).found)
        {
            DanceFrame found = slot.frames.get(offset);
            DancePin figure = new DancePin();

            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                figure.x[joint] = found.x[joint] / found.width;
                figure.y[joint] = found.y[joint] / found.height;
                figure.hidden[joint] = joint >= 7 && !found.valid[joint];
            }

            for (int joint = 7; joint <= 10; joint++)
            {
                if (figure.hidden[joint])
                {
                    figure.x[joint] = figure.x[joint - 2] + (joint % 2 == 1 ? -0.012F : 0.012F);
                    figure.y[joint] = Math.min(joint <= 8 ? 0.93F : 0.98F, figure.y[joint - 2] + 0.11F);
                }
            }

            return figure;
        }

        if (!this.manual)
        {
            return null;
        }

        DancePin sampled = DanceEdits.sample(slot.pins, frame);

        return sampled != null ? sampled : DancePin.standing((index + 1F) / (this.actors.size() + 1F));
    }

    public void keep(int index, DancePin pin)
    {
        this.applied = false;
        this.slots.get(index).pins.put(this.getFrame(), pin);
    }

    public void edited(int index, boolean whole)
    {
        this.applied = false;

        if (whole && this.analysed)
        {
            this.stale = true;
        }

        this.rebuild(index);
    }

    public void select(int index)
    {
        if (index != this.selected)
        {
            this.selected = index;
            this.rebuildDancers();
        }
    }

    void depthChanged()
    {
        this.pause();
        this.applied = false;
        this.message = null;
        this.previewTracks.clear();
        this.contactPreview.clear();
    }

    boolean prepareFormation()
    {
        boolean groupMode = this.advancedDepth && this.walking && this.slots.size() >= 2;
        boolean edits = this.slots.stream().anyMatch(slot -> !slot.depth.empty());

        if (!groupMode && !edits)
        {
            return false;
        }

        boolean changed = this.previewTracks.size() != this.slots.size();
        boolean complete = true;

        for (int i = 0; i < this.slots.size(); i++)
        {
            DanceMotion motion = this.slots.get(i).motion;

            complete &= motion != null;
            changed |= i >= this.previewTracks.size() || (this.previewTracks.get(i) == null ? null : this.previewTracks.get(i).motion) != motion;
        }

        if (changed)
        {
            this.previewTracks.clear();

            for (DanceSlot slot : this.slots)
            {
                this.previewTracks.add(slot.motion == null ? null : new DanceScene.Track(slot.motion, slot.frames, new double[slot.motion.length()]));
            }

            this.sharedPreview = groupMode && complete && DanceScene.solve(this.previewTracks, FORMATION_LIMIT);
            this.contactPreview.clear();

            if (this.sharedPreview && this.contacts || edits)
            {
                List<DanceContact.Actor> group = new ArrayList<>();
                List<DanceDepthKeys> keys = new ArrayList<>();

                for (int i = 0; i < this.previewTracks.size(); i++)
                {
                    DanceScene.Track track = this.previewTracks.get(i);

                    if (track == null)
                    {
                        this.contactPreview.add(null);

                        continue;
                    }

                    Replay actor = this.actors.get(i);
                    Matrix3d[] rest = restRotations(actor);

                    if (rest == null)
                    {
                        this.contactPreview.clear();

                        return false;
                    }

                    DanceMotion copy = track.motion.copyForContacts();
                    Vector3d scale = contactScale(actor);
                    Vector3d[] positions = new Vector3d[copy.length()];

                    for (int t = 0; t < positions.length; t++)
                    {
                        positions[t] = this.sharedPreview
                            ? new Vector3d(track.side[t] * scale.x, 0D, -track.away[t] * scale.z)
                            : new Vector3d(UIDanceStage.spacing(i, this.slots.size()), 0D, 0D);
                    }

                    group.add(new DanceContact.Actor(copy, track.frames, rest, scale, positions, track.turns));
                    keys.add(this.slots.get(i).depth);
                    this.contactPreview.add(copy);
                }

                if (this.sharedPreview && this.contacts)
                {
                    DanceContact.solve(group);
                }

                DanceManual.solve(group, keys, this.analysedStart, 0D);
            }
        }

        int frame = this.getFrame() - this.analysedStart;

        return this.sharedPreview && frame >= 0 && frame < this.previewTracks.get(0).motion.length();
    }

    Vector3d previewOffset(int index)
    {
        DanceScene.Track track = this.previewTracks.get(index);
        int frame = this.getFrame() - this.analysedStart;

        ModelForm form = (ModelForm) this.actors.get(index).form.get();
        Vector3f scale = ModelFormRenderer.getModel(form).getScale();
        Vector3f own = form.transform.get().scale;

        return new Vector3d(track.side[frame] * scale.x * own.x, 0D, -track.away[frame] * scale.z * own.z);
    }

    public Form preview(int index)
    {
        Replay actor = this.actors.get(index);
        ModelForm form = this.previews.get(actor);

        if (form == null)
        {
            if (!(FormUtils.copy(actor.form.get()) instanceof ModelForm copy))
            {
                return null;
            }

            form = copy;
            form.poseOverlay.set(new Pose());
            this.previews.put(actor, form);
            this.poses.put(actor, form.pose.get().copy());
        }

        DanceMotion motion = this.contactPreview.size() == this.slots.size()
            ? this.contactPreview.get(index) : this.slots.get(index).motion;
        int offset = this.getFrame() - this.analysedStart;
        Pose base = this.poses.get(actor);
        boolean moving = motion != null && offset >= 0 && offset < motion.length();

        form.pose.set(moving ? DanceWriter.dancePose(base, motion, offset) : base.copy());

        return form;
    }

    public float progress()
    {
        return this.job == null ? 0F : this.job.getProgress();
    }

    public IKey phase()
    {
        if (this.job == null || this.job.getState() == DanceJob.State.LOADING)
        {
            return L10n.lang("bbs.ui.video_dance.status.loading");
        }

        if (this.job.getKind() == DanceJob.Kind.DETECT)
        {
            return L10n.lang("bbs.ui.video_dance.status.detecting");
        }

        if (this.job.getKind() == DanceJob.Kind.FULL && this.job.getProgress() < 0.5F)
        {
            return L10n.lang("bbs.ui.video_dance.status.finding");
        }

        return L10n.lang(this.job.isGpu() ? "bbs.ui.video_dance.status.reading" : "bbs.ui.video_dance.status.reading_cpu");
    }

    public void seek(int frame)
    {
        this.time = Math.max(0, Math.min(this.getTotalFrames() - 1, frame)) / (double) DanceVideo.RATE;
    }

    private void nudge(int frames)
    {
        this.pause();
        this.seek(this.getFrame() + frames);
    }

    public void pause()
    {
        this.playing = false;
    }

    public void togglePlay()
    {
        if (this.clip == null)
        {
            return;
        }

        if (!this.playing && (this.getFrame() >= this.getRangeEnd() - 1 || this.getFrame() < this.getRangeStart()))
        {
            this.seek(this.getRangeStart());
        }

        this.playing = !this.playing;
    }

    private void cycleSpeed()
    {
        this.speed = this.speed == 1F ? 0.5F : this.speed == 0.5F ? 0.25F : 1F;
        this.speedButton.label = IKey.raw(this.speed == 1F ? "1x" : this.speed == 0.5F ? "0.5x" : "0.25x");
    }

    private void toggleBones()
    {
        this.showBones = !this.showBones;
    }

    private void rangeChanged()
    {
        this.rangeStale = true;
        this.invalidateDetection();
        this.changed();
    }

    private void invalidateDetection()
    {
        this.detected = false;
        this.people = null;
        this.peopleCount = 0;
        this.sightsCache = null;
    }

    private boolean partial()
    {
        if (!this.analysed || this.sightsCache == null || this.rangeStale || this.job != null)
        {
            return false;
        }

        boolean any = false;
        boolean fresh = false;

        for (DanceSlot slot : this.slots)
        {
            boolean has = slot.raw != null && !slot.raw.isEmpty();

            any |= has;
            fresh |= !has;
        }

        return any && fresh;
    }

    private boolean pending()
    {
        if (this.applied)
        {
            return false;
        }

        for (DanceSlot slot : this.slots)
        {
            if (slot.raw != null && !slot.raw.isEmpty() || !slot.pins.isEmpty())
            {
                return true;
            }
        }

        return false;
    }

    private void changed()
    {
        if (this.analysed)
        {
            this.stale = true;
        }
    }

    private void markIn()
    {
        double end = this.from.getValue() + this.length.getValue();
        double start = this.getFrame() / (double) DanceVideo.RATE;

        this.from.setValue(start);
        this.length.setValue(Math.max(1D, end - start));
        this.rangeChanged();
    }

    private void markOut()
    {
        this.length.setValue(Math.max(1D, this.getFrame() / (double) DanceVideo.RATE - this.from.getValue()));
        this.rangeChanged();
    }

    private void setManual(boolean manual)
    {
        this.manual = manual;
        this.autoButton.color(manual ? IDLE : BBSSettings.primaryColor(Colors.A100));
        this.manualButton.color(manual ? BBSSettings.primaryColor(Colors.A100) : IDLE);
        this.help.text(L10n.lang(manual ? "bbs.ui.video_dance.manual_help" : "bbs.ui.video_dance.auto_help").get());
        this.manualTools.setVisible(manual);

        if (manual)
        {
            this.showBones = true;
            this.pause();
        }

        this.settings.resize();
    }

    private void dropPin()
    {
        this.slots.get(this.selected).pins.remove(this.getFrame());
        this.rebuild(this.selected);
    }

    private void clearPins()
    {
        for (DanceSlot slot : this.slots)
        {
            slot.pins.clear();
        }

        this.rebuildAll();
    }

    private void openSettings()
    {
        UISettingsOverlayPanel panel = new UISettingsOverlayPanel();

        panel.showCategory("bbs", "video_dance");
        UIOverlay.addOverlay(this.getContext(), panel, 430, 400);
    }

    private void rebuildAll()
    {
        for (int i = 0; i < this.slots.size(); i++)
        {
            this.rebuild(i);
        }
    }

    private void rebuild(int index)
    {
        this.contactPreview.clear();
        DanceSlot slot = this.slots.get(index);

        slot.frames = null;
        slot.motion = null;

        if (slot.raw == null || slot.raw.isEmpty())
        {
            return;
        }

        slot.frames = DanceEdits.apply(slot.raw, slot.pins, this.analysedStart);

        if (BBSSettings.danceAdvancedDepth.get())
        {
            DanceDepth.stabilize(slot.raw, slot.frames);

            if (DanceFiles.useDepth())
            {
                for (int i = 0; i < slot.frames.size(); i++)
                {
                    slot.frames.get(i).surface = slot.raw.get(i).surface;
                }
            }
        }

        Matrix3d[] rest = restRotations(this.actors.get(index));

        if (rest != null)
        {
            slot.motion = this.retarget(slot, rest, new double[slot.frames.size()]);
        }
    }

    private DanceMotion retarget(DanceSlot slot, Matrix3d[] rest, double[] turns)
    {
        DanceOcclusion occlusion = BBSSettings.danceAdvancedDepth.get() ? new DanceOcclusion(slot, this.slots) : null;

        return DanceRetargeter.retarget(slot.frames, rest, turns, BBSSettings.danceWalk.get(), occlusion);
    }

    private void rebuildDancers()
    {
        this.dancerList.removeAll();

        for (int i = 0; i < this.actors.size(); i++)
        {
            int index = i;
            UIButton name = new UIButton(IKey.raw((i + 1) + ". " + this.name(i)), (b) -> this.select(index));
            UIIcon up = new UIIcon(Icons.ARROW_UP, (b) -> this.moveDancer(index, -1));
            UIIcon down = new UIIcon(Icons.ARROW_DOWN, (b) -> this.moveDancer(index, 1));
            UIIcon remove = new UIIcon(Icons.REMOVE, (b) -> this.removeDancer(index));
            int color = this.color(i);
            boolean on = i == this.selected;
            UIElement row = new UIElement()
            {
                @Override
                public void render(UIContext context)
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.x + 3, this.area.ey(), color);
                    super.render(context);
                }
            };

            name.color(on ? 0xFF17485A : 0xFF142030);
            name.relative(row).x(4).w(1F, -58).h(18);
            up.relative(row).x(1F, -52).wh(17, 18);
            down.relative(row).x(1F, -35).wh(17, 18);
            remove.relative(row).x(1F, -18).wh(18, 18);
            row.h(this.people != null ? 38 : 18);
            row.add(name, up, down, remove);

            if (this.people != null)
            {
                int person = this.slots.get(i).person;
                UIButton who = new UIButton(person < 0 ? L10n.lang("bbs.ui.video_dance.person_none") : L10n.lang("bbs.ui.video_dance.person").format(person + 1), (b) -> this.cyclePerson(index));

                who.color(person < 0 ? 0xFF3A2A2A : 0xFF1B3A2C);
                who.tooltip(L10n.lang("bbs.ui.video_dance.person_tooltip"));
                who.relative(row).x(4).y(20).w(1F, -4).h(16);
                row.add(who);
            }

            this.dancerList.add(row);
        }

        this.settings.resize();
    }

    private void moveDancer(int index, int direction)
    {
        int other = index + direction;

        if (other < 0 || other >= this.actors.size())
        {
            return;
        }

        Collections.swap(this.actors, index, other);
        this.selected = other;
        this.rebuild(index);
        this.rebuild(other);
        this.rebuildDancers();
    }

    private void removeDancer(int index)
    {
        if (this.actors.size() <= 1)
        {
            return;
        }

        this.actors.remove(index);
        DanceSlot removed = this.slots.remove(index);

        for (DanceSlot slot : this.slots)
        {
            slot.depth.forget(removed.depth);
        }

        this.depthChanged();
        this.selected = Math.min(this.selected, this.actors.size() - 1);

        if (this.advancedDepth)
        {
            this.rebuildAll();
        }

        this.rebuildDancers();
        this.stage.look(0F);
    }

    private void pickDancer()
    {
        if (this.actors.size() >= MOST_DANCERS)
        {
            return;
        }

        List<Replay> others = new ArrayList<>();

        for (Replay other : this.film.replays.getList())
        {
            if (!this.actors.contains(other) && restRotations(other) != null)
            {
                others.add(other);
            }
        }

        if (others.isEmpty())
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.no_other");

            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Replay other : others)
            {
                menu.action(Icons.ADD, IKey.raw(other.getName()), () ->
                {
                    this.actors.add(other);
                    this.slots.add(new DanceSlot());
                    this.autoAssign(false);
                    this.selected = this.actors.size() - 1;
                    this.message = null;
                    this.changed();
                    this.rebuildDancers();
                    this.stage.look(0F);
                });
            }
        });
    }

    private void pickVideo()
    {
        UIFileDialogs.pickFile(
            L10n.lang("bbs.ui.video_dance.video"),
            lastVideo,
            new String[] {"*.mp4", "*.mkv", "*.webm", "*.mov", "*.avi"},
            L10n.lang("bbs.ui.video_dance.video_filter"),
            (file) ->
            {
                if (file == null || this.closed)
                {
                    return;
                }

                if (!this.ffmpeg)
                {
                    this.message = L10n.lang("bbs.ui.video_dance.status.ffmpeg");

                    return;
                }

                this.openVideo(file);
                this.from.setValue(0D);
                this.length.setValue(10D);
            }
        );
    }

    private void openVideo(File file)
    {
        this.closeVideo();
        this.previewTracks.clear();
        this.contactPreview.clear();

        lastVideo = file;
        this.clip = new DanceClip(file);
        this.videoButton.label = IKey.raw(file.getName());
        this.videoButton.tooltip(IKey.raw(file.getName()));
        this.time = 0D;
        this.playing = false;
        this.analysed = false;
        this.stale = false;
        this.rangeStale = false;
        this.applied = false;
        this.sightsCache = null;
        this.message = null;
        this.invalidateDetection();

        for (DanceSlot slot : this.slots)
        {
            slot.pins.clear();
            slot.depth.clear();
            slot.raw = null;
            slot.frames = null;
            slot.motion = null;
            slot.person = -1;
        }
    }

    private void askReset()
    {
        if (this.getContext() == null)
        {
            return;
        }

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(L10n.lang("bbs.ui.video_dance.reset"), L10n.lang("bbs.ui.video_dance.reset_confirm"), (yes) ->
        {
            if (yes)
            {
                this.reset();
            }
        });

        UIOverlay.addOverlay(this.getContext(), confirm);
    }

    private void reset()
    {
        this.cancelJob();
        this.closeVideo();
        this.previewTracks.clear();
        this.contactPreview.clear();

        lastVideo = null;
        this.videoButton.label = L10n.lang("bbs.ui.video_dance.video");
        this.time = 0D;
        this.playing = false;
        this.analysed = false;
        this.stale = false;
        this.rangeStale = false;
        this.applied = false;
        this.message = null;
        this.invalidateDetection();
        this.from.setValue(0D);
        this.length.setValue(10D);

        for (DanceSlot slot : this.slots)
        {
            slot.pins.clear();
            slot.depth.clear();
            slot.raw = null;
            slot.frames = null;
            slot.motion = null;
            slot.person = -1;
        }

        this.rebuildDancers();
    }

    private void askClearPoses()
    {
        if (this.getContext() == null)
        {
            return;
        }

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(L10n.lang("bbs.ui.video_dance.clear_poses"), L10n.lang("bbs.ui.video_dance.clear_poses_confirm"), (yes) ->
        {
            if (yes)
            {
                this.clearPoses();
            }
        });

        UIOverlay.addOverlay(this.getContext(), confirm);
    }

    private void clearPoses()
    {
        int[] cleared = new int[1];

        for (Replay actor : this.actors)
        {
            BaseValue.edit(actor.properties, (properties) ->
            {
                for (KeyframeChannel<?> channel : new ArrayList<KeyframeChannel>(properties.tracks.values()))
                {
                    if (channel.getFactory() == KeyframeFactories.POSE && !channel.isEmpty())
                    {
                        channel.removeAll();
                        cleared[0] += 1;
                    }
                }
            });
        }

        this.message = cleared[0] == 0
            ? L10n.lang("bbs.ui.video_dance.status.no_poses")
            : L10n.lang("bbs.ui.video_dance.status.poses_cleared").format(this.actors.size());
        this.refresh.run();
    }

    private void closeVideo()
    {
        if (this.player != null)
        {
            this.player.stop();
            this.player.delete();
            this.player = null;
        }

        if (this.clip != null)
        {
            this.clip.close();
            this.clip = null;
        }
    }

    private void act()
    {
        if (DanceFiles.isDownloading())
        {
            DanceFiles.cancel();
        }
        else if (!DanceFiles.isSupported())
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.windows");
        }
        else if (!DanceFiles.isInstalled())
        {
            this.message = null;
            DanceFiles.install();
        }
        else if (this.detected || this.analysed && this.partial() && this.onlyNew.getValue())
        {
            this.analyse();
        }
        else
        {
            this.detect();
        }
    }

    private boolean ready()
    {
        for (Replay actor : this.actors)
        {
            if (restRotations(actor) == null)
            {
                this.message = L10n.lang("bbs.ui.video_dance.status.model");

                return false;
            }
        }

        if (!this.ffmpeg)
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.ffmpeg");

            return false;
        }

        if (this.clip == null || this.clip.getCount() == 0)
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.no_video");

            return false;
        }

        return !DanceJob.isBusy();
    }

    private void detect()
    {
        if (!this.ready())
        {
            return;
        }

        int start = this.getRangeStart();
        int limit = this.clip.isFinished() ? this.getRangeEnd() - start : (int) Math.round(this.length.getValue() * DanceVideo.RATE);

        this.pause();
        this.message = null;
        this.analysed = false;
        this.stale = false;
        this.applied = false;
        this.invalidateDetection();

        for (DanceSlot slot : this.slots)
        {
            slot.raw = null;
            slot.frames = null;
            slot.motion = null;
        }

        this.job = DanceJob.detect(this.clip.getVideo(), start, Math.max(1, limit), this.slots.size());
        this.job.start();
        this.lock.setVisible(true);
        this.seek(start);
    }

    private void finishDetect()
    {
        this.people = this.job.getPeople();
        this.peopleCount = this.job.getPeopleCount();
        this.sightsCache = this.job.getSights();
        this.imageWidth = Math.max(1, this.job.getWidth());
        this.imageHeight = Math.max(1, this.job.getHeight());
        this.detectedStart = this.job.getStart();
        this.detected = true;
        this.rangeStale = false;
        this.showPeople = true;
        this.job = null;
        this.lock.setVisible(false);
        this.autoAssign(true);
        this.rebuildDancers();
        this.seek(this.detectedStart);
        this.message = L10n.lang("bbs.ui.video_dance.status.detected").format(this.peopleCount);
    }

    private void discardPartial()
    {
        for (DanceSlot slot : this.slots)
        {
            slot.raw = null;
            slot.frames = null;
            slot.motion = null;
        }

        this.analysed = false;
    }

    private void syncJob()
    {
        DanceJob.Kind kind = this.job.getKind();

        if (kind == DanceJob.Kind.DETECT)
        {
            this.seek(this.job.getStart() + this.job.getSeen());

            return;
        }

        if (kind != DanceJob.Kind.POSE)
        {
            return;
        }

        int ready = this.job.getReady();
        long now = System.nanoTime();

        this.analysedStart = this.job.getStart();
        this.seek(this.analysedStart + Math.max(0, ready - 1));

        List<List<DanceFrame>> partial = this.job.getPartial();

        if (partial == null || ready < 8 || ready == this.shownReady || now - this.lastShown < 250_000_000L)
        {
            return;
        }

        this.lastShown = now;
        this.shownReady = ready;

        try
        {
            for (int i = 0; i < this.slots.size() && i < partial.size(); i++)
            {
                this.slots.get(i).raw = new ArrayList<>(partial.get(i));
            }

            for (int i = 0; i < this.slots.size() && i < partial.size(); i++)
            {
                this.rebuild(i);
            }
        }
        catch (RuntimeException e)
        {
            this.shownReady = 0;
        }
    }

    private void analyse()
    {
        if (!this.ready())
        {
            return;
        }

        if (!(this.onlyNew.getValue() && this.partial()) && this.people != null && this.sightsCache != null)
        {
            this.extract();

            return;
        }

        if (!this.detected && !(this.onlyNew.getValue() && this.partial()))
        {
            this.detect();

            return;
        }

        int start = this.getRangeStart();
        int limit = this.clip.isFinished() ? this.getRangeEnd() - start : (int) Math.round(this.length.getValue() * DanceVideo.RATE);
        List<TreeMap<Integer, DancePin>> pins = null;

        if (this.manual)
        {
            pins = new ArrayList<>();

            for (DanceSlot slot : this.slots)
            {
                pins.add(new TreeMap<>(slot.pins));
            }
        }

        boolean again = this.onlyNew.getValue() && this.partial();
        List<List<DanceFrame>> kept = null;

        if (again)
        {
            kept = new ArrayList<>();

            for (DanceSlot slot : this.slots)
            {
                kept.add(slot.raw != null && !slot.raw.isEmpty() ? slot.raw : null);
            }
        }

        this.pause();
        this.message = null;
        this.job = new DanceJob(this.clip.getVideo(), start, Math.max(1, limit), this.slots.size(), pins, kept, again ? this.sightsCache : null);
        this.job.start();
        this.lock.setVisible(true);
    }

    private void extract()
    {
        int[] assign = new int[this.slots.size()];
        boolean any = false;

        for (int i = 0; i < assign.length; i++)
        {
            assign[i] = this.slots.get(i).person;
            any |= assign[i] >= 0;
        }

        if (!any)
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.pick_person");

            return;
        }

        List<TreeMap<Integer, DancePin>> pins = null;

        if (this.manual)
        {
            pins = new ArrayList<>();

            for (DanceSlot slot : this.slots)
            {
                pins.add(new TreeMap<>(slot.pins));
            }
        }

        this.pause();
        this.message = null;
        this.discardPartial();
        this.applied = false;
        this.stale = false;
        this.shownReady = 0;
        this.analysedStart = this.detectedStart;
        this.showPeople = false;
        this.job = DanceJob.pose(this.clip.getVideo(), this.detectedStart, this.slots.size(), pins, this.sightsCache, this.people, assign, this.imageWidth, this.imageHeight);
        this.job.start();
        this.lock.setVisible(true);
        this.seek(this.detectedStart);
    }

    private void cancelJob()
    {
        if (this.job != null)
        {
            this.job.cancel();

            if (this.job.getKind() == DanceJob.Kind.POSE)
            {
                this.discardPartial();
            }

            this.job = null;
        }

        this.lock.setVisible(false);
    }

    private void updateJob()
    {
        DanceJob.State state = this.job.getState();

        if (state == DanceJob.State.DONE && this.job.getKind() == DanceJob.Kind.DETECT)
        {
            this.finishDetect();
        }
        else if (state == DanceJob.State.DONE)
        {
            List<List<DanceFrame>> found = this.job.getDancers();

            this.analysedStart = this.job.getStart();
            this.analysed = true;
            this.stale = false;
            this.rangeStale = false;
            this.applied = false;
            this.sightsCache = this.job.getSights();

            for (int i = 0; i < this.slots.size(); i++)
            {
                this.slots.get(i).raw = i < found.size() ? found.get(i) : null;
            }

            this.showPeople = false;
            if (this.job.depthFailed())
            {
                this.message = L10n.lang("bbs.ui.video_dance.status.depth_fallback");
            }

            this.job = null;
            this.lock.setVisible(false);
            this.rebuildAll();
            this.seek(this.analysedStart);
            this.playing = true;
        }
        else if (state == DanceJob.State.FAILED)
        {
            DanceJob.Failure failure = this.job.getFailure();

            if (this.job.getKind() == DanceJob.Kind.POSE)
            {
                this.discardPartial();
            }

            this.job = null;
            this.lock.setVisible(false);
            this.message = switch (failure)
            {
                case JAVA -> L10n.lang("bbs.ui.video_dance.status.failed_java");
                case VIDEO -> L10n.lang("bbs.ui.video_dance.status.failed_video");
                case NOBODY -> L10n.lang("bbs.ui.video_dance.status.failed_nobody");
                default -> L10n.lang("bbs.ui.video_dance.status.failed");
            };
        }
    }

    private void write()
    {
        if (!this.analysed || this.stale || this.job != null)
        {
            return;
        }

        int start = (int) this.tick.getValue();
        Camera view = BBSModClient.getCameraController().camera;
        double x = 0D;
        double z = 0D;

        for (Replay actor : this.actors)
        {
            x += actor.keyframes.x.interpolate((float) start) / this.actors.size();
            z += actor.keyframes.z.interpolate((float) start) / this.actors.size();
        }

        double seen = Math.toDegrees(Math.atan2(-(view.position.x - x), view.position.z - z));
        double facing = BBSSettings.danceFaceCamera.get() ? seen : this.actors.get(0).keyframes.bodyYaw.interpolate((float) start);
        List<List<DanceFrame>> frames = new ArrayList<>();
        List<Vector3d[][]> points = new ArrayList<>();
        int[] missing = new int[1];
        boolean fewer = BBSSettings.danceSimplify.get();
        int[] length = new int[1];
        List<Take> takes = this.compose(start, seen, missing);

        BaseValue.edit(this.film.replays, (replays) ->
        {
            for (Take take : takes)
            {
                ModelForm form = (ModelForm) take.actor.form.get();

                DanceWriter.write(take.actor, form, start, take.motion, fewer);
                frames.add(take.slot.frames);
                points.add(world(take.actor, form, take.motion, start));
                length[0] = Math.max(length[0], take.motion.length());
            }
        });

        boolean filmed = !BBSSettings.danceCamera.get() || this.writeCamera(frames, points, start, facing);

        this.applied = true;

        if (length[0] > 0)
        {
            BaseValue.edit(this.film.camera, (clips) -> DanceWriter.extend(clips, start + length[0], view, L10n.lang("bbs.ui.video_dance.title").get()));

            if (BBSSettings.danceSound.get())
            {
                this.writeSound(start, length[0]);
            }
        }

        this.pause();
        this.message = !filmed
            ? L10n.lang("bbs.ui.video_dance.status.no_camera")
            : missing[0] == 0
                ? L10n.lang("bbs.ui.video_dance.status.done")
                : L10n.lang("bbs.ui.video_dance.status.partial").format(missing[0]);
        this.refresh.run();
    }

    private void writeSound(int start, int duration)
    {
        String base = this.film.getId() == null || this.film.getId().isEmpty() ? "video_dance" : this.film.getId();
        String name = base + "/koreograf_" + System.currentTimeMillis();
        double from = this.getRangeStart() / (double) DanceVideo.RATE;

        if (this.clip.saveSound(new File(BBSMod.getAudioFolder(), name + ".wav"), from, duration / 20D))
        {
            BaseValue.edit(this.film.camera, (clips) -> DanceWriter.writeSound(clips, Link.assets("audio/" + name + ".wav"), start, duration, L10n.lang("bbs.ui.video_dance.title").get()));
        }
    }

    private static class Take
    {
        private final Replay actor;
        private final DanceSlot slot;
        private final DanceMotion motion;

        private Take(Replay actor, DanceSlot slot, DanceMotion motion)
        {
            this.actor = actor;
            this.slot = slot;
            this.motion = motion;
        }
    }

    private List<Take> compose(int start, double seen, int[] missing)
    {
        List<Take> takes = new ArrayList<>();
        List<Matrix3d[]> rests = new ArrayList<>();
        List<double[]> allTurns = new ArrayList<>();
        boolean sharedScene = BBSSettings.danceAdvancedDepth.get() && BBSSettings.danceWalk.get() && this.actors.size() > 1;
        double sceneYaw = BBSSettings.danceFaceCamera.get() ? seen : this.actors.get(0).keyframes.bodyYaw.interpolate((float) start);

        for (int i = 0; i < this.actors.size(); i++)
        {
            Replay actor = this.actors.get(i);
            DanceSlot slot = this.slots.get(i);
            Matrix3d[] rest = restRotations(actor);
            DanceMotion motion = null;
            double[] turns = null;

            if (slot.frames != null && rest != null)
            {
                turns = new double[slot.frames.size()];

                for (int j = 0; j < turns.length; j++)
                {
                    double yaw = actor.keyframes.bodyYaw.interpolate((float) (start + j));

                    turns[j] = BBSSettings.danceFaceCamera.get() || sharedScene ? Math.toRadians(yaw - sceneYaw) : 0D;
                }

                motion = this.retarget(slot, rest, turns);
            }

            if (motion == null)
            {
                missing[0] += 1;

                continue;
            }

            takes.add(new Take(actor, slot, motion));
            rests.add(rest);
            allTurns.add(turns);
        }

        List<DanceMotion> motions = new ArrayList<>();

        for (Take take : takes)
        {
            motions.add(take.motion);
        }

        if (BBSSettings.danceAdvancedDepth.get() && BBSSettings.danceWalk.get() && takes.size() > 1)
        {
            List<DanceScene.Track> tracks = new ArrayList<>();

            for (int i = 0; i < takes.size(); i++)
            {
                tracks.add(new DanceScene.Track(motions.get(i), takes.get(i).slot.frames, allTurns.get(i)));
            }

            if (DanceScene.solve(tracks, FORMATION_LIMIT))
            {
                Vector3d centrePoint = new Vector3d();

                for (Take take : takes)
                {
                    centrePoint.add(take.actor.keyframes.x.interpolate(start), 0D, take.actor.keyframes.z.interpolate(start));
                }

                centrePoint.div(takes.size());

                for (int i = 0; i < tracks.size(); i++)
                {
                    Replay actor = takes.get(i).actor;
                    ModelForm form = (ModelForm) actor.form.get();
                    Vector3f scale = ModelFormRenderer.getModel(form).getScale();
                    Vector3f own = form.transform.get().scale;
                    Vector3d offset = new Vector3d(centrePoint).sub(actor.keyframes.x.interpolate(start), 0D, actor.keyframes.z.interpolate(start));

                    tracks.get(i).apply(rests.get(i)[0], offset, scale.x * own.x, scale.z * own.z, Math.toRadians(sceneYaw), FORMATION_LIMIT);
                }

                this.finishMotion(takes, rests, start, sceneYaw, BBSSettings.danceContacts.get());

                return takes;
            }
        }

        double[] centre = formation(motions);

        for (int i = 0; i < takes.size(); i++)
        {
            DanceMotion motion = takes.get(i).motion;

            if (centre != null && !Double.isNaN(motion.originX))
            {
                DanceRetargeter.place(motion, rests.get(i), allTurns.get(i), clamp(motion.originX - centre[0]), clamp(motion.originDistance - centre[1]));
            }
        }

        this.finishMotion(takes, rests, start, sceneYaw, false);

        return takes;
    }

    private void finishMotion(List<Take> takes, List<Matrix3d[]> rests, int start, double seen, boolean contacts)
    {
        if (!contacts && takes.stream().allMatch(take -> take.slot.depth.empty()))
        {
            return;
        }

        List<DanceDepthKeys> keys = new ArrayList<>();
        List<DanceContact.Actor> group = new ArrayList<>();

        for (int i = 0; i < takes.size(); i++)
        {
            Take take = takes.get(i);
            Replay actor = take.actor;
            Vector3d[] positions = new Vector3d[take.motion.length()];
            double[] yaw = new double[positions.length];

            for (int t = 0; t < positions.length; t++)
            {
                float tick = start + t;

                positions[t] = new Vector3d(actor.keyframes.x.interpolate(tick), actor.keyframes.y.interpolate(tick), actor.keyframes.z.interpolate(tick));
                yaw[t] = Math.toRadians(actor.keyframes.bodyYaw.interpolate(tick));
            }

            group.add(new DanceContact.Actor(take.motion, take.slot.frames, rests.get(i), contactScale(actor), positions, yaw));
            keys.add(take.slot.depth);
        }

        if (contacts)
        {
            DanceContact.solve(group);
        }

        DanceManual.solve(group, keys, this.analysedStart, Math.toRadians(seen));
    }

    private void copyScript()
    {
        if (!this.analysed || this.stale || this.job != null)
        {
            return;
        }

        int start = (int) this.tick.getValue();
        Camera view = BBSModClient.getCameraController().camera;
        double x = 0D;
        double z = 0D;

        for (Replay actor : this.actors)
        {
            x += actor.keyframes.x.interpolate((float) start) / this.actors.size();
            z += actor.keyframes.z.interpolate((float) start) / this.actors.size();
        }

        double seen = Math.toDegrees(Math.atan2(-(view.position.x - x), view.position.z - z));
        int[] missing = new int[1];
        List<Take> takes = this.compose(start, seen, missing);

        if (takes.isEmpty())
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.partial").format(missing[0]);

            return;
        }

        StringBuilder out = new StringBuilder();

        out.append("// BBS Koreograf dance copied from a video\n");
        out.append("// Characters: ").append(takes.size()).append(". Ticks start at 0: put the playhead at tick ").append(start).append(" before Apply.\n");

        if (takes.size() == 1)
        {
            out.append("// Applies to the character selected in the film, pick the one you want first.\n");
        }

        out.append("#units=deg\n#mode=absolute\n");

        for (Take take : takes)
        {
            int index = this.film.replays.getList().indexOf(take.actor);

            if (takes.size() > 1)
            {
                out.append("@actor #").append(index).append("\n");
            }

            out.append("// ").append(take.actor.getName()).append("\n");
            DanceScript.write(out, take.motion, BBSSettings.danceSimplify.get());
        }

        Window.setClipboard(out.toString());
        this.message = L10n.lang("bbs.ui.video_dance.status.copied").format(takes.size());
    }

    private static double[] formation(List<DanceMotion> motions)
    {
        double side = 0D;
        double away = 0D;
        int count = 0;

        for (DanceMotion motion : motions)
        {
            if (!Double.isNaN(motion.originX))
            {
                side += motion.originX;
                away += motion.originDistance;
                count += 1;
            }
        }

        return count > 1 ? new double[] {side / count, away / count} : null;
    }

    private static double clamp(double value)
    {
        return Math.max(-FORMATION_LIMIT, Math.min(FORMATION_LIMIT, value));
    }

    private static Vector3d[][] world(Replay actor, ModelForm form, DanceMotion motion, int start)
    {
        Vector3f model = ModelFormRenderer.getModel(form).getScale();
        Vector3f own = form.transform.get().scale;
        Vector3d[][] points = new Vector3d[motion.length()][];

        for (int i = 0; i < motion.length(); i++)
        {
            float tick = start + i;
            double bodyYaw = Math.toRadians(actor.keyframes.bodyYaw.interpolate(tick));
            Vector3d position = new Vector3d(
                actor.keyframes.x.interpolate(tick),
                actor.keyframes.y.interpolate(tick),
                actor.keyframes.z.interpolate(tick)
            );

            points[i] = new Vector3d[motion.points[i].length];

            for (int j = 0; j < points[i].length; j++)
            {
                points[i][j] = new Vector3d(motion.points[i][j])
                    .mul(model.x * own.x, model.y * own.y, model.z * own.z)
                    .rotateY(-bodyYaw)
                    .add(position);
            }
        }

        return points;
    }

    private boolean writeCamera(List<List<DanceFrame>> frames, List<Vector3d[][]> points, int start, double facing)
    {
        if (frames.isEmpty())
        {
            return false;
        }

        List<DanceCameraSolver.Shot> shots = DanceCameraSolver.solve(frames, points.toArray(new Vector3d[0][][]), Math.toRadians(facing));

        if (shots == null)
        {
            return false;
        }

        String name = L10n.lang("bbs.ui.video_dance.title").get();

        BaseValue.edit(this.film.camera, (clips) -> DanceWriter.writeCamera(clips, shots, start, facing, name));

        return true;
    }

    private static Vector3d contactScale(Replay actor)
    {
        ModelForm form = (ModelForm) actor.form.get();
        Vector3f model = ModelFormRenderer.getModel(form).getScale();
        Vector3f own = form.transform.get().scale;

        return new Vector3d(model.x * own.x, model.y * own.y, model.z * own.z);
    }

    private static Matrix3d[] restRotations(Replay replay)
    {
        if (!(replay.form.get() instanceof ModelForm modelForm))
        {
            return null;
        }

        ModelInstance instance = ModelFormRenderer.getModel(modelForm);

        if (instance == null || !(instance.getModel() instanceof BOBJModel model))
        {
            return null;
        }

        BOBJArmature armature = model.getArmature();
        Matrix3d[] rest = new Matrix3d[DanceMotion.BONES.length];

        for (int i = 0; i < rest.length; i++)
        {
            BOBJBone bone = armature.bones.get(DanceMotion.BONES[i]);

            if (bone == null)
            {
                return null;
            }

            rest[i] = bone.boneMat.get3x3(new Matrix3d());
        }

        return rest;
    }

    private void updatePlayback()
    {
        long now = System.nanoTime();
        double passed = Math.min(0.1D, (now - this.last) / 1.0E9D);

        this.last = now;

        if (this.playing)
        {
            this.time += passed * this.speed;

            if (this.time * DanceVideo.RATE >= this.getRangeEnd() - 0.5D)
            {
                this.seek(this.getRangeStart());
            }
        }

        SoundBuffer sound = this.clip == null ? null : this.clip.getSound();

        if (sound != null && this.player == null)
        {
            this.player = new SoundPlayer(sound).configure2DStereo();
            this.player.setVolume(1F);
        }

        if (this.player == null)
        {
            return;
        }

        if (!this.playing || this.time >= sound.getDuration() - 0.1D)
        {
            if (this.player.isPlaying())
            {
                this.player.pause();
            }

            return;
        }

        this.player.setPitch(this.speed);

        if (!this.player.isPlaying())
        {
            this.player.setPlaybackPosition((float) this.time);
            this.player.play();
        }
        else if (Math.abs(this.player.getPlaybackPosition() - this.time) > 0.15D)
        {
            this.player.setPlaybackPosition((float) this.time);
        }

        this.player.updateRamp();
    }

    private void renderTime(UIContext context, int x, int y)
    {
        String text = String.format(
            Locale.ROOT,
            "%.2f / %.1f  [%.1f - %.1f]",
            this.time,
            this.getTotalFrames() / (double) DanceVideo.RATE,
            this.getRangeStart() / (double) DanceVideo.RATE,
            this.getRangeEnd() / (double) DanceVideo.RATE
        );

        context.batcher.textShadow(text, x, y);
    }

    private void renderStatus(UIContext context, int x, int y, int width)
    {
        if (this.job != null)
        {
            return;
        }

        IKey text;
        int color = 0xFFAAB6C3;

        if (DanceFiles.isDownloading())
        {
            text = L10n.lang("bbs.ui.video_dance.status.downloading").format(DanceFiles.getDownloaded() / MEGABYTE, DanceFiles.getTotal() / MEGABYTE);

            float done = DanceFiles.getDownloaded() / (float) Math.max(1L, DanceFiles.getTotal());

            context.batcher.box(x, y + 24, x + width - 8, y + 27, Colors.A50);
            context.batcher.box(x, y + 24, x + (width - 8) * Math.min(1F, done), y + 27, BBSSettings.primaryColor(Colors.A100));
        }
        else if (this.message != null)
        {
            text = this.message;
            color = 0xFFFFB02E;
        }
        else if (!DanceFiles.isSupported())
        {
            text = L10n.lang("bbs.ui.video_dance.status.windows");
        }
        else if (DanceFiles.hasFailed())
        {
            text = L10n.lang("bbs.ui.video_dance.status.download_failed");
        }
        else if (!DanceFiles.isInstalled())
        {
            text = L10n.lang(DanceFiles.useDepth() ? "bbs.ui.video_dance.consent_depth" : "bbs.ui.video_dance.consent").format(DanceFiles.getMissingBytes() / MEGABYTE);
        }
        else if (this.analysed && this.stale)
        {
            text = L10n.lang("bbs.ui.video_dance.status.stale");
            color = 0xFFFFB02E;
        }
        else if (this.detected && !this.analysed)
        {
            text = L10n.lang("bbs.ui.video_dance.status.detected").format(this.peopleCount);
            color = 0xFF37D67A;
        }
        else if (this.analysed)
        {
            text = L10n.lang("bbs.ui.video_dance.status.watch");
            color = 0xFF37D67A;
        }
        else
        {
            text = L10n.lang("bbs.ui.video_dance.status.ready");
        }

        context.batcher.wallText(text.get(), x, y + 2, color, width - 8, 9);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.job == null && !context.isFocused())
        {
            if (context.isPressed(GLFW.GLFW_KEY_SPACE))
            {
                this.togglePlay();

                return true;
            }

            if (context.isPressed(GLFW.GLFW_KEY_LEFT))
            {
                this.nudge(-1);

                return true;
            }

            if (context.isPressed(GLFW.GLFW_KEY_RIGHT))
            {
                this.nudge(1);

                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void close()
    {
        IKey message = this.job != null
            ? L10n.lang("bbs.ui.video_dance.close_working")
            : this.pending() ? L10n.lang("bbs.ui.video_dance.close_unapplied") : null;

        if (message == null || this.leaving || this.asking || this.getContext() == null)
        {
            super.close();

            return;
        }

        this.asking = true;

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(L10n.lang("bbs.ui.video_dance.close_title"), message, (yes) ->
        {
            this.asking = false;

            if (yes)
            {
                this.leaving = true;
                this.close();
            }
        });

        UIOverlay.addOverlay(this.getContext(), confirm);
    }

    private void fit(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int right = 0;

        right = place(font, this.sideButton, this.previewHeader, right);
        place(font, this.frontButton, this.previewHeader, right);
        right = place(font, this.bones, this.videoHeader, 0);
        place(font, this.peopleButton, this.videoHeader, right);
        this.videoHeader.resize();
        this.previewHeader.resize();
    }

    private static int place(FontRenderer font, UIButton button, UIElement parent, int right)
    {
        int width = font.getWidth(button.label.get()) + 14;

        button.relative(parent).x(1F, -(right + width)).y(0).wh(width, 14);

        return right + width + 2;
    }

    @Override
    public void onClose()
    {
        this.closed = true;
        this.cancelJob();
        this.closeVideo();
        super.onClose();
    }

    @Override
    public void render(UIContext context)
    {
        if (!this.fitted)
        {
            this.fitted = true;
            this.fit(context);
        }

        if (this.job != null)
        {
            this.updateJob();
        }

        if (this.job != null)
        {
            this.syncJob();
        }

        this.updatePlayback();

        String key = this.analysed ? "bbs.ui.video_dance.again" : this.detected ? "bbs.ui.video_dance.create" : "bbs.ui.video_dance.detect";

        if (DanceFiles.isDownloading())
        {
            key = "bbs.ui.video_dance.cancel";
        }
        else if (DanceFiles.isSupported() && !DanceFiles.isInstalled())
        {
            key = "bbs.ui.video_dance.download";
        }

        this.analyse.label = L10n.lang(key);
        this.analyse.setVisible(this.job == null);
        this.apply.setVisible(this.job == null);
        this.apply.setEnabled(this.analysed && !this.stale);
        this.copyButton.setEnabled(this.analysed && !this.stale);
        this.peopleButton.setVisible(this.people != null);
        this.peopleButton.color(this.showPeople ? 0xFF0F6F82 : IDLE);

        if (this.detected != this.detectedShown)
        {
            this.detectedShown = this.detected;
            this.redetect.setVisible(this.detected);
            this.rebuildDancers();
        }

        boolean partial = this.partial();

        if (partial != this.partialShown)
        {
            this.partialShown = partial;
            this.onlyNew.setVisible(partial);
            this.settings.resize();
        }

        if (this.contacts != BBSSettings.danceContacts.get())
        {
            this.contacts = BBSSettings.danceContacts.get();
            this.previewTracks.clear();
            this.contactPreview.clear();
        }

        if (this.walking != BBSSettings.danceWalk.get() || this.advancedDepth != BBSSettings.danceAdvancedDepth.get()
            || this.depthMap != DanceFiles.useDepth())
        {
            this.walking = BBSSettings.danceWalk.get();
            this.advancedDepth = BBSSettings.danceAdvancedDepth.get();
            this.depthMap = DanceFiles.useDepth();
            this.rebuildAll();
        }

        if (this.onlyNew.getValue() != BBSSettings.danceOnlyNew.get())
        {
            this.onlyNew.setValue(BBSSettings.danceOnlyNew.get());
        }

        if (this.manual)
        {
            this.depthEditor.refresh(this.analysed && !this.stale && this.job == null);
        }

        this.playIcon.both(this.playing ? Icons.PAUSE : Icons.PLAY);
        this.bones.color(this.showBones ? 0xFF0F6F82 : IDLE);
        this.previewTitle.setVisible(this.previewTitle.area.w > 180);

        super.render(context);
    }
}
