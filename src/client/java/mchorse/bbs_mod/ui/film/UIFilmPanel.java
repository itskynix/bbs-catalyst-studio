package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.camera.clips.modifiers.TranslateClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.tutorials.TutorialFilms;
import mchorse.bbs_mod.film.FrozenFilmController;
import mchorse.bbs_mod.film.markers.FilmMarker;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.MultiTrackRecorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.film.sync.FilmSections;
import net.minecraft.text.Text;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.details.UICharacterDetails;
import mchorse.bbs_mod.ui.film.details.UIDetailsTabs;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.framework.elements.utils.UITimelinePanel;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.utils.IUIOrbitKeysHandler;
import mchorse.bbs_mod.film.world.WorldEventBlock;
import mchorse.bbs_mod.ui.film.audio.UIAudioRecorder;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.replays.UIRangeRecording;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.replays.UISceneMarkers;
import mchorse.bbs_mod.ui.film.utils.UIFilmUndoHandler;
import mchorse.bbs_mod.ui.film.utils.undo.UIUndoHistoryOverlay;
import mchorse.bbs_mod.ui.film.world.UIWorldTimelinePanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.onboarding.TourAnchors;
import mchorse.bbs_mod.ui.onboarding.Tours;
import mchorse.bbs_mod.ui.onboarding.UITour;
import mchorse.bbs_mod.ui.framework.elements.utils.ScrollMemory;
import mchorse.bbs_mod.ui.framework.elements.utils.UIUndoKeys;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout.UIDockSlot;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.network.BBSClientNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import mchorse.bbs_mod.network.PresenceClient;
import mchorse.bbs_mod.network.ServerNetwork;
import net.minecraft.network.PacketByteBuf;
import mchorse.bbs_mod.ui.framework.elements.overlay.OverlayAnimation;
import mchorse.bbs_mod.ui.framework.elements.overlay.SlideState;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.GuiState;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.gl.Framebuffer;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.presets.PresetManager;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector2i;
import org.joml.Vector3d;
import com.mojang.blaze3d.platform.GlStateManager;
import mchorse.bbs_mod.utils.PNGEncoder;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;

public class UIFilmPanel extends UIDataDashboardPanel<Film> implements IFlightSupported, IUIOrbitKeysHandler, ICursor
{
    private static final int PREVIEW_MODE_EXPORT = 0;
    private static final int PREVIEW_MODE_CUSTOM = 1;
    private static final int PREVIEW_MODE_AUTO = 2;

    private RunnerCameraController runner;
    private boolean lastRunning;
    private boolean restartPending;
    private int lastRestartCursor = -1;
    private final Position position = new Position(0, 0, 0, 0, 0);
    private final Position lastPosition = new Position(0, 0, 0, 0, 0);

    private boolean sceneWarmingUp = false;
    private long sceneWarmUpStartTime = 0L;
    private static final long SCENE_WARMUP_TIMEOUT_MS = 2000L;


    public UIElement main;
    public UIElement editArea;
    public UICharacterDetails characterDetails;
    public UIDockLayout dock;
    private boolean classicLayoutApplied = ClassicTheme.on();
    private boolean classicDrawerPending = ClassicTheme.on();
    private boolean classicStripApplied;
    private UIElement classicRightStrip;
    private UIIcon classicRightToggle;
    public UIFilmRecorder recorder;
    public UIFilmPreview preview;
    public boolean leftDrawerActive;
    public boolean leftDrawerOpen;
    public boolean leftDrawerPinned;
    public boolean rightDrawerActive;
    public boolean rightDrawerOpen;
    public boolean rightDrawerPinned;

    public UIElement leftDrawerTabBtn;
    public UIElement rightDrawerTabBtn;
    public UIFilmDrawerContainer leftDrawerOverlay;
    public UIFilmDrawerContainer rightDrawerOverlay;

    public UIIcon duplicateFilm;

    public UIIcon unpackTutorial;
    public UIIcon backupIcon;

    private static final java.util.Map<String, net.minecraft.util.math.BlockPos> TUTORIAL_ORIGINS = new java.util.HashMap<>();

    public UIClipsPanel cameraEditor;
    public UIReplaysEditor replayEditor;
    public UIClipsPanel actionEditor;
    public UIClipsPanel povActionEditor;
    public UIWorldTimelinePanel worldEditor;

    public UIIcon openFilmMenu;
    public UIIcon openCameraEditor;
    public UIIcon openReplayEditor;
    public UIIcon openPovEditor;
    public UIIcon openWorldEditor;
    public UIIcon layoutLock;

    private UICopyPasteController layoutPresetsController;

    private Camera camera = new Camera();
    private boolean entered;
    public boolean playerToCamera;

    private UIFilmController controller = new UIFilmController(this);
    private UIFilmUndoHandler undoHandler;

    public final Matrix4f lastView = new Matrix4f();
    public final Matrix4f lastProjection = new Matrix4f();

    private Timer flightEditTime = new Timer(100);
    private long lastTime;
    private double timeSpentActiveAccumulator;
    private final FilmEditorUserActivity filmUserActivity = new FilmEditorUserActivity();

    private List<UIElement> panels = new ArrayList<>();
    private UIElement secretPlay;

    private boolean newFilm;
    private double timelineXMin = Double.NaN;
    private double timelineXMax = Double.NaN;
    private final ScrollMemory<String> cameraScrolls = new ScrollMemory<>();
    private final ScrollMemory<String> actionScrolls = new ScrollMemory<>();
    private final ScrollMemory<String> replayScrolls = new ScrollMemory<>();
    private final ScrollMemory<String> worldScrolls = new ScrollMemory<>();

    private FilmQueueExporter queueExporter;

    private static final String PANEL_MAIN_ID = "main";
    private static final String PANEL_PREVIEW_ID = "preview";
    private static final String PANEL_EDIT_AREA_ID = "editArea";
    private static final String PANEL_REPLAYS_LIST_ID = "replaysList";
    private UIElement selectedMainEditorPanel;
    private UITimelineHeader timelineHeader;
    private UIDetailsTabs detailsModes;
    private int detailsMode;
    private final java.util.List<Integer> detailsModeIds = new java.util.ArrayList<>();
    private String detailsModeSignature = "";
    private boolean detailsModesActive;
    private int detailsKeyBaseline = -1;
    private UIElement lastModeClip;
    private UIElement lastModeKey;

    public UIFilmPanel(UIDashboard dashboard)
    {
        super(dashboard);
        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();

        this.runner = new RunnerCameraController(this, (playing) ->
        {
            this.notifyServer(playing ? ActionState.PLAY : ActionState.PAUSE);
        });
        this.runner.getContext().captureSnapshots();

        this.recorder = new UIFilmRecorder(this);

        this.main = new UIElement();
        this.editArea = new UIElement();
        this.preview = new UIFilmPreview(this);

        int startInset = ClassicTheme.on() ? 0 : UITimelineHeader.HEIGHT;

        this.cameraEditor = new UIClipsPanel(this, BBSMod.getFactoryCameraClips()).target(this.editArea);
        this.cameraEditor.relative(this.main).y(startInset).w(1F).h(1F, -startInset);

        this.cameraEditor.clips.context((menu) ->
        {
            UIAudioRecorder.addOption(this, menu);
        });

        this.replayEditor = new UIReplaysEditor(this);
        this.replayEditor.relative(this.main).y(startInset).w(1F).h(1F, -startInset).setVisible(false);
        this.actionEditor = new UIClipsPanel(this, BBSMod.getFactoryActionClips()).target(this.editArea);
        this.actionEditor.setVisible(false);
        this.replayEditor.attachActionTimeline(this.actionEditor);
        this.cameraEditor.clips.presenceArea(() -> "camera");
        this.actionEditor.clips.presenceArea(() -> "actions:" + this.selectedReplayId());
        this.povActionEditor = new UIClipsPanel(this, BBSMod.getFactoryPovActionClips()).target(this.editArea);
        this.povActionEditor.clips.presenceArea(() -> "pov:" + this.selectedReplayId());
        this.povActionEditor.setVisible(false);
        this.replayEditor.attachPovActionTimeline(this.povActionEditor);

        this.worldEditor = new UIWorldTimelinePanel(this).target(this.editArea);
        this.worldEditor.relative(this.main).y(startInset).w(1F).h(1F, -startInset).setVisible(false);

        this.selectedMainEditorPanel = this.cameraEditor;

        this.openFilmMenu = new UIIcon(Icons.GEAR, (b) ->
        {
            this.getContext().replaceContextMenu(this::fillFilmContextMenu);
        });
        this.openCameraEditor = new UIIcon(Icons.FRUSTUM, (b) -> this.showPanel(this.cameraEditor));
        this.openReplayEditor = new UIIcon(Icons.SCENE, (b) ->
        {
            this.showPanel(this.replayEditor);
            this.replayEditor.setPovMode(false);
        });
        this.openPovEditor = new UIIcon(Icons.LOOKING, (b) -> this.openPovEditor());
        this.openWorldEditor = new UIIcon(Icons.GLOBE, (b) -> this.showPanel(this.worldEditor));

        this.layoutLock = new UIIcon(() -> this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.toggleLayoutLock());
        this.layoutLock.tooltip(() -> (this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK).get());

        this.layoutPresetsController = new UICopyPasteController(PresetManager.LAYOUTS, "_CopyFilmLayout")
            .supplier(this::getFilmLayoutPresetData)
            .consumer(this::applyFilmLayoutFromPreset);

        this.openFilmMenu.tooltip(UIKeys.FILM_OPTIONS);
        this.openCameraEditor.tooltip(UIKeys.FILM_OPEN_CAMERA_EDITOR);
        this.openReplayEditor.tooltip(UIKeys.FILM_OPEN_REPLAY_EDITOR);
        this.openPovEditor.tooltip(UIKeys.FILM_OPEN_POV_EDITOR);
        this.openWorldEditor.tooltip(UIKeys.FILM_OPEN_WORLD_EDITOR);

        TourAnchors.register("film.preview", () -> this.preview);
        TourAnchors.register("film.editors", () -> this.timelineHeader.getTabs());
        TourAnchors.register("film.timeline", () -> this.main);
        TourAnchors.register("film.properties", () -> this.editArea);
        TourAnchors.register("film.export", () -> this.preview.recordVideo);

        this.openCameraEditor.highlight(this.cameraEditor::isVisible, Direction.BOTTOM);
        this.openReplayEditor.highlight(() -> this.replayEditor.isVisible() && !this.replayEditor.isPovMode(), Direction.BOTTOM);
        this.openPovEditor.highlight(() -> this.replayEditor.isVisible() && this.replayEditor.isPovMode(), Direction.BOTTOM);
        this.openWorldEditor.highlight(this.worldEditor::isVisible, Direction.BOTTOM);

        this.timelineHeader = new UITimelineHeader(this, this.openCameraEditor, this.openReplayEditor, this.openPovEditor, this.openWorldEditor);
        this.timelineHeader.relative(this.main).w(1F).h(UITimelineHeader.HEIGHT);

        this.unpackTutorial = new UIIcon(Icons.UNLOCKED, (b) -> this.confirmUnpackTutorial());
        this.unpackTutorial.tooltip(UIKeys.FILM_TUTORIAL_UNPACK_TOOLTIP);
        this.unpackTutorial.setVisible(false);
        this.actions().action(this.unpackTutorial);

        this.backupIcon = new UIIcon(Icons.BOOKMARK, (b) -> this.takeBackup());
        this.backupIcon.tooltip(UIKeys.FILM_BACKUPS_TAKE);
        this.actions().common(this.backupIcon);
        mchorse.bbs_mod.api.client.events.FilmEditEvents.CHANGED.register((film, values, cause) -> this.onTutorialEdited(film));

        this.openOverlay.setVisible(false);
        this.actions().sync();

        this.main.add(this.timelineHeader, this.cameraEditor, this.replayEditor, this.worldEditor);
        this.add(this.controller);
        this.overlay.namesList.setFileIcon(Icons.FILM);

        IKey modes = UIKeys.CAMERA_EDITOR_KEYS_MODES_TITLE;
        IKey editor = UIKeys.CAMERA_EDITOR_KEYS_EDITOR_TITLE;
        IKey looping = UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TITLE;
        Supplier<Boolean> active = () -> !this.isFlying();
        Supplier<Boolean> hasFilm = () -> active.get() && this.data != null;

        this.keys().register(Keys.PLAUSE, () -> this.preview.plause.clickItself()).active(active).category(editor);
        this.keys().register(Keys.NAV_PREVIEW, mchorse.bbs_mod.nav.NavPreview::toggle).active(active).category(editor);
        this.keys().register(Keys.NEXT_CLIP, () -> this.setCursor(this.data.camera.findNextTick(this.getCursor()))).active(hasFilm).category(editor);
        this.keys().register(Keys.PREV_CLIP, () -> this.setCursor(this.data.camera.findPreviousTick(this.getCursor()))).active(hasFilm).category(editor);
        this.keys().register(Keys.NEXT, () -> this.setCursor(this.getCursor() + 1)).active(active).category(editor);
        this.keys().register(Keys.PREV, () -> this.setCursor(this.getCursor() - 1)).active(active).category(editor);
        this.keys().register(Keys.UNDO, this::undo).category(editor);
        this.keys().register(Keys.REDO, this::redo).category(editor);
        this.keys().register(Keys.FLIGHT, this::toggleFlight).active(() -> this.data != null).category(modes);
        this.keys().register(Keys.FREE_CAM, mchorse.bbs_mod.camera.WorldFreeCam::toggle).active(() -> this.data != null).category(modes);
        this.keys().register(Keys.SCENE_CAMERA, this::toggleSceneCamera).strict().active(() -> this.data != null).category(modes);
        this.keys().register(Keys.SCENE_CAMERA_NUMPAD, this::toggleSceneCamera).strict().active(() -> this.data != null).category(modes);
        this.keys().register(Keys.ADD_CAMERA_POSE, this::addCameraPose).active(() -> this.data != null).category(modes);
        this.keys().register(Keys.PREVIEW_RESET_ZOOM, () -> this.preview.resetZoom()).active(() -> this.data != null).category(modes);
        this.keys().register(Keys.LOOPING, () ->
        {
            BBSSettings.editorLoop.set(!BBSSettings.editorLoop.get());
            this.getContext().notifyInfo(UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TOGGLE_NOTIFICATION);
        }).active(active).category(looping);
        this.keys().register(Keys.LOOPING_SET_MIN, () -> this.cameraEditor.clips.setLoopMin()).active(active).category(looping);
        this.keys().register(Keys.LOOPING_SET_MAX, () -> this.cameraEditor.clips.setLoopMax()).active(active).category(looping);
        this.keys().register(Keys.TIMELINE_MARK_IN, () -> this.cameraEditor.clips.setInPoint()).active(active).category(looping);
        this.keys().register(Keys.TIMELINE_MARK_OUT, () -> this.cameraEditor.clips.setOutPoint()).active(active).category(looping);
        this.keys().register(Keys.TIMELINE_MARK_CLIP, () -> this.cameraEditor.clips.markClip()).active(active).category(looping);
        this.keys().register(Keys.TIMELINE_CLEAR_IN_OUT, () -> this.cameraEditor.clips.clearInOut()).active(active).category(looping);

        this.keys().register(Keys.MARKER_ADD, this::addMarkerAtCursor).active(hasFilm).category(editor);
        this.keys().register(Keys.MARKER_NEXT, () -> this.setCursor(this.data.markers.findNextTick(this.getCursor()))).active(hasFilm).category(editor);
        this.keys().register(Keys.MARKER_PREV, () -> this.setCursor(this.data.markers.findPreviousTick(this.getCursor()))).active(hasFilm).category(editor);
        this.keys().register(Keys.PREV_EDIT_POINT, () -> this.setCursor(this.findPreviousEditPoint((int) Math.round(this.getCursor())))).active(active).category(editor);
        this.keys().register(Keys.NEXT_EDIT_POINT, () -> this.setCursor(this.findNextEditPoint((int) Math.round(this.getCursor())))).active(active).category(editor);
        this.keys().register(Keys.JUMP_FORWARD, () -> this.setCursor(this.getCursor() + BBSSettings.editorJump.get())).active(active).category(editor);
        this.keys().register(Keys.JUMP_BACKWARD, () -> this.setCursor(this.getCursor() - BBSSettings.editorJump.get())).active(active).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_EDITORS, () ->
        {
            this.cycleEditors();
            UIUtils.playClick();
        }).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_ACTIONS, () ->
        {
            this.showPanel(this.replayEditor);
            this.replayEditor.setActionsMode(!this.replayEditor.isActionsMode());
            UIUtils.playClick();
        }).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_OPEN_POV, () ->
        {
            this.openPovEditor();
            UIUtils.playClick();
        }).active(hasFilm).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_NEXT_DOCK_TAB, () ->
        {
            if (this.dock.cycleDockStackTab(1))
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_PREV_DOCK_TAB, () ->
        {
            if (this.dock.cycleDockStackTab(-1))
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);
        this.keys().register(Keys.DOCK_MAXIMIZE, () ->
        {
            if (this.dock.toggleMaximizeUnderCursor())
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);
        this.keys().register(Keys.DOCK_UNDO_LAYOUT, () ->
        {
            if (this.dock.undoLayout())
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);

        this.dock = new UIDockLayout();
        this.dock.relative(this.editor).x(0).y(0).w(1F).h(1F);
        this.dock.source(this.createLayoutSource())
            .locked(!BBSSettings.editorLayoutSettings.isDockUnlocked(ValueEditorLayout.FILM))
            .frameless(PANEL_PREVIEW_ID)
            .core(PANEL_PREVIEW_ID, PANEL_MAIN_ID)
            .gate(this::hasFilmInCurrentTab)
            .ensure(this::ensureFilmLayoutPanels)
            .onChanged(this::onDockLayoutChanged)
            .onLayoutSettled(this::applyPreviewSizeToBBS)
            .closeHandler(this::handleDockPanelClose)
            .drawerHandler(this::handleDockPanelDrawer);
        this.dock.addPanel(PANEL_EDIT_AREA_ID, this.editArea, Icons.EDITOR, UIKeys.FILM_MENU_RIGHT_PANEL);
        this.dock.addPanel(PANEL_MAIN_ID, this.main, Icons.FILM, UIKeys.FILM_PANELS_MAIN);
        this.dock.addPanel(PANEL_PREVIEW_ID, this.preview, Icons.VIDEO_CAMERA, UIKeys.FILM_PANELS_PREVIEW);
        this.dock.addPanel(PANEL_REPLAYS_LIST_ID, this.replayEditor.replaysList, Icons.LIST, UIKeys.FILM_MENU_LEFT_PANEL);
        this.characterDetails = new UICharacterDetails(this);
        this.editArea.add(this.characterDetails.full(this.editArea));

        this.detailsModes = new UIDetailsTabs((index) ->
        {
            this.detailsMode = this.detailsModeIds.size() > index ? this.detailsModeIds.get(index) : 0;
            this.detailsKeyBaseline = -1;
        }).style(2);
        this.detailsModes.relative(this.editArea).x(0).y(0).w(1F).h(19);
        this.detailsModes.setVisible(false);
        this.editArea.add(this.detailsModes);
        this.dock.mount();

        this.setupDrawers();
        this.editor.add(this.dock, this.leftDrawerTabBtn, this.rightDrawerTabBtn, this.leftDrawerOverlay, this.rightDrawerOverlay, this.classicRightStrip);

        this.fill(null);

        this.flightEditTime.mark();

        this.panels.add(this.cameraEditor);
        this.panels.add(this.replayEditor);

        this.panels.add(this.worldEditor);

        this.secretPlay = new UIElement();
        this.secretPlay.keys().register(Keys.PLAUSE, () -> this.preview.plause.clickItself()).active(() -> !this.isFlying() && !this.canBeSeen() && this.data != null).category(editor);

        this.setUndoId("film_panel");
        this.cameraEditor.setUndoId("camera_editor");
        this.replayEditor.setUndoId("replay_editor");
        this.actionEditor.setUndoId("action_editor");
        this.povActionEditor.setUndoId("pov_action_editor");
        this.worldEditor.setUndoId("world_editor");

        UIElement element = new UIElement()
        {
            @Override
            protected boolean subMouseScrolled(UIContext context)
            {
                if (Window.isCtrlPressed() && !UIFilmPanel.this.isFlying() && UIFilmPanel.this.isCursorOverTimeline(context))
                {
                    int magnitude = Window.isShiftPressed() ? BBSSettings.editorJump.get() : 1;
                    int newCursor = UIFilmPanel.this.getCursor() + (int) Math.copySign(magnitude, context.mouseWheel);

                    UIFilmPanel.this.setCursor(newCursor);

                    return true;
                }

                return super.subMouseScrolled(context);
            }
        };

        this.add(element);
        this.add(new UIUndoKeys(this::undo, this::redo).full(this));

        IValueListener refreshPreviewOnVideoResolution = (v, f) ->
        {
            if (this.isVisible() && this.hasParent() && BBSRendering.isCustomSize()) this.applyPreviewSizeToBBS();
        };
        BBSSettings.videoWidth.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.videoHeight.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewSizeMode.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewCustomWidth.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewCustomHeight.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewResolutionScale.postCallback(refreshPreviewOnVideoResolution);

        this.mountLanding();

        this.onOpen(this::pickUpRecording);
        this.onAppear(this::enterEditing);
        this.onDisappear(this::leaveEditing);
        this.onDisappear(() -> this.controller.finishMicrophone());
        this.onClose(() -> this.controller.finishMicrophone());
        this.onDisappear(() -> this.replayEditor.closeCineBar());
        this.onClose(() -> this.replayEditor.closeCineBar());
        this.onClose(this::leaveScreen);
        this.onClose(() -> StudioLocks.sendEditing("", -1));
        this.onClose(() -> BBSRendering.setGreenScreen(false));
    }

    private boolean isCursorOverTimeline(UIContext context)
    {
        return this.isCursorOverClipsTimeline(this.cameraEditor, context)
            || this.isCursorOverClipsTimeline(this.actionEditor, context)
            || this.isCursorOverClipsTimeline(this.povActionEditor, context)
            || this.isCursorOverReplayTimeline(context)
            || this.isCursorOverWorldTimeline(context);
    }

    private boolean isCursorOverClipsTimeline(UIClipsPanel panel, UIContext context)
    {
        return panel != null
            && panel.isVisible()
            && panel.clips != null
            && panel.clips.isVisible()
            && panel.clips.area.isInside(context);
    }

    private boolean isCursorOverReplayTimeline(UIContext context)
    {
        return this.replayEditor != null
            && this.replayEditor.isVisible()
            && this.replayEditor.keyframeEditor != null
            && this.replayEditor.keyframeEditor.view != null
            && this.replayEditor.keyframeEditor.view.isVisible()
            && this.replayEditor.keyframeEditor.view.area.isInside(context);
    }

    private boolean isCursorOverWorldTimeline(UIContext context)
    {
        return this.worldEditor != null
            && this.worldEditor.isVisible()
            && this.worldEditor.timeline != null
            && this.worldEditor.timeline.isVisible()
            && this.worldEditor.timeline.area.isInside(context);
    }

    @Override
    protected void mountLanding()
    {
        this.landing = new UIFilmHubScreen(this);

        this.add(this.layoutUnderTopBar(this.landing));

        this.syncLanding();
    }

    @Override
    public String getHubName()
    {
        return UIKeys.CENTRAL_HUB_TAB_SUFFIX.get().replace("%s", UIKeys.CENTRAL_HUB_CARD_FILMS_TITLE.get());
    }

    @Override
    public Icon getTabIcon(String id)
    {
        return id == null ? Icons.SEARCH : Icons.FILM;
    }

    public void updateTabVisibility()
    {
        this.dock.refreshVisibility();
    }

    private void onDockLayoutChanged()
    {
        this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
        this.syncLanding();
    }

    private boolean hasFilmInCurrentTab()
    {
        return this.tabs.getCurrentId() != null;
    }

    private void updateMainEditorVisibility(boolean hasFilm)
    {
        UIElement selected = this.selectedMainEditorPanel == null ? this.cameraEditor : this.selectedMainEditorPanel;
        boolean mainActive = this.dock.isPanelActive(PANEL_MAIN_ID);
        boolean editAreaActive = this.dock.isPanelActive(PANEL_EDIT_AREA_ID) || (this.rightDrawerActive && this.rightDrawerOpen);
        boolean properties = editAreaActive && this.getDetailsTool() == null;
        boolean visible = hasFilm && (mainActive || editAreaActive);
        boolean cameraVisible = visible && selected == this.cameraEditor;
        boolean replayVisible = visible && selected == this.replayEditor;
        boolean worldVisible = visible && selected == this.worldEditor;

        this.timelineHeader.setVisible(hasFilm && !ClassicTheme.on());
        this.cameraEditor.setVisible(cameraVisible);
        this.replayEditor.setVisible(replayVisible);
        this.worldEditor.setVisible(worldVisible);

        this.cameraEditor.setTimelineVisible(mainActive && cameraVisible);
        this.cameraEditor.setPropertiesVisible(properties && cameraVisible);

        this.replayEditor.setTimelineVisible(mainActive && replayVisible);
        this.replayEditor.setPropertiesVisible(properties && replayVisible);

        this.worldEditor.setTimelineVisible(mainActive && worldVisible);
        this.worldEditor.setPropertiesVisible(properties && worldVisible);
    }

    private ValueEditorLayout getFilmLayoutSettings()
    {
        return BBSSettings.editorLayoutSettings;
    }

    private void toggleLayoutLock()
    {
        this.dock.toggleLock();
        this.getFilmLayoutSettings().setDockUnlocked(ValueEditorLayout.FILM, !this.dock.isLocked());
    }

    private static int countKeyframes(BaseValue value)
    {
        if (value instanceof KeyframeChannel<?> channel)
        {
            return channel.getKeyframes().size();
        }

        int total = 0;

        if (value instanceof ValueGroup group)
        {
            for (BaseValue child : group.getAll())
            {
                total += countKeyframes(child);
            }
        }

        return total;
    }

    private void insetModePanel(UIElement panel, int inset)
    {
        if (panel == null || panel.getParent() != this.editArea)
        {
            return;
        }

        if (panel.area.y != this.editArea.area.y + inset || panel.area.h != this.editArea.area.h - inset)
        {
            panel.relative(this.editArea).x(0).y(0F, inset).w(1F).h(1F, -inset);
            panel.resize();
        }
    }

    private void syncDetailsModes()
    {
        boolean inReplay = this.replayEditor.isVisible();
        UIElement selected = this.selectedMainEditorPanel == null ? this.cameraEditor : this.selectedMainEditorPanel;
        Replay replay = this.data == null ? null : this.replayEditor.getReplay();
        boolean free = this.getDetailsTool() == null && this.data != null;
        boolean active = free && !inReplay && replay != null && selected instanceof UITimelinePanel
            && (selected == this.cameraEditor || selected == this.worldEditor)
            && (this.cameraEditor.isVisible() || this.worldEditor.isVisible());

        UIElement clip = active ? ((UITimelinePanel) selected).getCurrentPropertiesPanel() : null;
        UIElement key = active && this.replayEditor.keyframeEditor != null ? this.replayEditor.keyframeEditor.getCurrentPropertiesPanel() : null;

        if (active)
        {
            this.detailsModeIds.clear();

            if (clip != null)
            {
                this.detailsModeIds.add(0);
            }

            this.detailsModeIds.add(1);

            if (key != null)
            {
                this.detailsModeIds.add(2);
            }

            if (clip != null && clip != this.lastModeClip)
            {
                this.detailsMode = 0;
            }

            if (!this.detailsModeIds.contains(this.detailsMode))
            {
                this.detailsMode = this.detailsModeIds.get(0);
            }

            String signature = this.detailsModeIds.toString();

            if (!signature.equals(this.detailsModeSignature))
            {
                this.detailsModeSignature = signature;
                this.detailsModes.clear();

                for (int id : this.detailsModeIds)
                {
                    this.detailsModes.addTab(id == 0 ? UIKeys.FILM_DETAILS_CLIP : id == 1 ? UIKeys.FILM_DETAILS_CHARACTER : UIKeys.FILM_DETAILS_KEYFRAME, id == 0 ? Icons.PROPERTIES : id == 1 ? Icons.SCENE : Icons.KEY);
                }

                this.detailsModes.select(this.detailsModeIds.indexOf(this.detailsMode));
            }

            int count = countKeyframes(replay.keyframes) + countKeyframes(replay.properties);

            if (this.detailsMode != 1)
            {
                this.detailsKeyBaseline = -1;
            }
            else if (this.detailsKeyBaseline < 0)
            {
                this.detailsKeyBaseline = count;
            }
            else if (count > this.detailsKeyBaseline)
            {
                this.detailsKeyBaseline = -1;
                this.detailsMode = 1;
                this.showPanel(this.replayEditor);
                this.replayEditor.setPovMode(false);
            }
        }

        if (active != this.detailsModesActive)
        {
            this.detailsModesActive = active;
            this.detailsModeSignature = "";
            this.insetModePanel(this.lastModeClip, 0);
            this.insetModePanel(this.lastModeKey, 0);
            this.characterDetails.setInset(0);
            this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
        }

        this.lastModeClip = clip != null ? clip : this.lastModeClip;
        this.lastModeKey = key != null ? key : this.lastModeKey;

        if (!active)
        {
            this.lastModeClip = null;
            this.lastModeKey = null;
        }

        this.detailsModes.setVisible(active);
        this.characterDetails.setInset(active ? 19 : 0);
        this.characterDetails.sync(free && (inReplay || (active && this.detailsMode == 1)));

        if (active)
        {
            if (clip != null)
            {
                clip.setVisible(this.detailsMode == 0 && this.propertiesVisibleNow());
                this.insetModePanel(clip, 19);
            }

            if (key != null)
            {
                key.setVisible(this.detailsMode == 2);
                this.insetModePanel(key, 19);
            }
        }
    }

    private boolean propertiesVisibleNow()
    {
        return this.dock.isPanelActive(PANEL_EDIT_AREA_ID) || (this.rightDrawerActive && this.rightDrawerOpen);
    }

    public int getTimelineIndex()
    {
        if (this.worldEditor.isVisible())
        {
            return 3;
        }

        if (this.replayEditor.isVisible())
        {
            return this.replayEditor.isPovMode() ? 2 : 1;
        }

        return 0;
    }

    public String getTimelineTime()
    {
        if (this.cameraEditor.clips.getClips() == null)
        {
            return "";
        }

        float cursor = this.cameraEditor.getTimelineCursor(this.getContext() == null ? 0F : this.getContext().getTransition());

        return this.cameraEditor.formatCursorLabel(cursor, this.cameraEditor.getTimelineDuration(this.cameraEditor.clips.getClips()));
    }

    public boolean isReplayEditorSelected()
    {
        return this.selectedMainEditorPanel == this.replayEditor;
    }

    private String currentEditorLayoutId()
    {
        return this.selectedMainEditorPanel == this.replayEditor
            ? ValueEditorLayout.FILM_REPLAY
            : ValueEditorLayout.FILM_CAMERA;
    }

    private String currentLayoutId()
    {
        if (ClassicTheme.on())
        {
            return ValueEditorLayout.FILM_CLASSIC;
        }

        String id = this.currentEditorLayoutId();

        return this.getFilmLayoutSettings().isBound(id) ? id : ValueEditorLayout.FILM;
    }

    private EditorLayoutNode getCurrentFilmLayoutRoot()
    {
        return this.getFilmLayoutSettings().getLayout(this.currentLayoutId(), ClassicTheme.on() ? EditorLayoutNode::classicFilmLayout : EditorLayoutNode::defaultFilmLayout);
    }

    private void setCurrentFilmLayoutRoot(EditorLayoutNode root)
    {
        this.getFilmLayoutSettings().setLayout(this.currentLayoutId(), root);
    }

    private boolean isCurrentFilmLayoutBound()
    {
        return this.getFilmLayoutSettings().isBound(this.currentEditorLayoutId());
    }

    private void toggleCurrentFilmLayoutBinding()
    {
        ValueEditorLayout layout = this.getFilmLayoutSettings();
        String id = this.currentEditorLayoutId();

        layout.setBound(id, !layout.isBound(id), this.getCurrentFilmLayoutRoot());
        this.dock.refresh();
    }

    private ILayoutSource createLayoutSource()
    {
        return new ILayoutSource()
        {
            @Override
            public EditorLayoutNode getRoot()
            {
                return UIFilmPanel.this.getCurrentFilmLayoutRoot();
            }

            @Override
            public void setRoot(EditorLayoutNode root)
            {
                UIFilmPanel.this.setCurrentFilmLayoutRoot(root);
            }

            @Override
            public EditorLayoutNode getDefault()
            {
                return ClassicTheme.on() ? EditorLayoutNode.classicFilmLayout() : EditorLayoutNode.defaultFilmLayout();
            }

            @Override
            public Set<String> getHiddenPanels()
            {
                return UIFilmPanel.this.getFilmLayoutSettings().getHiddenPanels(UIFilmPanel.this.currentLayoutId());
            }

            @Override
            public void setHiddenPanels(Set<String> hidden)
            {
                UIFilmPanel.this.getFilmLayoutSettings().setHiddenPanels(UIFilmPanel.this.currentLayoutId(), hidden);
            }
        };
    }

    private MapType getFilmLayoutPresetData()
    {
        MapType data = new MapType();

        data.put("film_layout", this.dock.getLayoutRoot().toData());

        return data;
    }

    public void applyLayoutPreset(MapType data)
    {
        this.applyFilmLayoutFromPreset(data, 0, 0);
    }

    private void applyFilmLayoutFromPreset(MapType data, int mouseX, int mouseY)
    {
        BaseType layoutData = data.get("film_layout");
        if (layoutData == null)
        {
            return;
        }
        if (this.leftDrawerActive)
        {
            this.restoreLeftDrawerToLayout();
        }
        if (this.rightDrawerActive)
        {
            this.restoreRightDrawerToLayout();
        }
        this.dock.applyLayoutRoot(EditorLayoutNode.fromData(layoutData));
    }

    private void resetFilmLayout()
    {
        if (this.leftDrawerActive)
        {
            this.restoreLeftDrawerToLayout();
        }
        if (this.rightDrawerActive)
        {
            this.restoreRightDrawerToLayout();
        }
        this.dock.resetLayout();
    }

    private EditorLayoutNode ensureFilmLayoutPanels(EditorLayoutNode root)
    {
        HashSet<String> ids = new HashSet<>();
        EditorLayoutNode.collectPanelIds(root, ids);

        if (ids.contains(PANEL_REPLAYS_LIST_ID) || (this.dock != null && this.dock.isPanelHidden(PANEL_REPLAYS_LIST_ID)))
        {
            return root;
        }

        return EditorLayoutNode.copyWithInsertSplitAtRoot(root, PANEL_REPLAYS_LIST_ID, EditorLayoutNode.EDGE_LEFT, 0.2F);
    }

    public static final List<String> LEFT_PANEL_IDS = List.of(PANEL_REPLAYS_LIST_ID);

    public boolean isLeftPanelVisible()
    {
        return !this.dock.isPanelHidden(PANEL_REPLAYS_LIST_ID) || this.leftDrawerActive;
    }

    public void toggleLeftPanel()
    {
        if (this.leftDrawerActive)
        {
            this.restoreLeftDrawerToLayout();
        }
        else if (this.isLeftPanelVisible())
        {
            this.dock.hidePanels(LEFT_PANEL_IDS);
        }
        else
        {
            this.dock.showPanels(LEFT_PANEL_IDS);
        }
    }

    public boolean isRightPanelVisible()
    {
        return !this.dock.isPanelHidden(PANEL_EDIT_AREA_ID) || this.rightDrawerActive;
    }

    public void showTransitionDetails()
    {
        if (this.rightDrawerActive)
        {
            this.openRightDrawer();
        }
        else
        {
            this.dock.showPanel(PANEL_EDIT_AREA_ID);
        }
    }

    public void toggleRightPanel()
    {
        if (this.rightDrawerActive)
        {
            this.restoreRightDrawerToLayout();
        }
        else if (this.isRightPanelVisible())
        {
            this.dock.hidePanel(PANEL_EDIT_AREA_ID);
        }
        else
        {
            this.dock.showPanel(PANEL_EDIT_AREA_ID);
        }
    }

    @Override
    public boolean hasWindowMenu()
    {
        return true;
    }

    @Override
    public boolean hasToolsMenu()
    {
        return true;
    }

    @Override
    public String getMenuBadge()
    {
        StudioLocks.Entry lock = this.getFilmLock();

        if (lock != null)
        {
            return L10n.lang("bbs.multiplayer.locked_badge").format(lock.playerName).get();
        }

        if (this.isTutorial())
        {
            return UIKeys.FILM_TUTORIAL_BADGE.get();
        }

        return this.isFilmReadOnly() ? L10n.lang("bbs.multiplayer.read_only_badge").get() : null;
    }

    public boolean isTutorial()
    {
        return this.data != null && TutorialFilms.isTutorial(this.data.getId());
    }

    public void openTutorial(String id)
    {
        this.openTutorial(id, true);
    }

    private void openTutorial(String id, boolean announce)
    {
        if (TutorialFilms.get(id) == null)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        net.minecraft.util.math.BlockPos origin = TUTORIAL_ORIGINS.computeIfAbsent(id, (k) -> mc.player == null ? net.minecraft.util.math.BlockPos.ORIGIN : mc.player.getBlockPos());
        Film film = TutorialFilms.build(id, origin.getX(), origin.getY(), origin.getZ(), tutorialGround(mc.world, origin.getY()));

        this.save();
        this.fill(film);
        BBSSettings.recentData.forget(this.getType().getId(), id);
        this.tutorialRebuiltAt = System.currentTimeMillis();

        if (announce && this.getContext() != null)
        {
            this.getContext().notifyInfo(UIKeys.FILM_TUTORIAL_OPENED);
        }
    }

    private static mchorse.bbs_mod.ui.film.replays.ReplayBatchProcessor.GroundProvider tutorialGround(net.minecraft.world.World world, int y)
    {
        if (world == null)
        {
            return null;
        }

        return (x, z) ->
        {
            Vec3d from = new Vec3d(x, y + 6D, z);
            net.minecraft.util.hit.BlockHitResult hit = mchorse.bbs_mod.utils.RayTracing.rayTrace(world, from, new Vec3d(0D, -1D, 0D), 24D);

            return hit == null || hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS ? Double.NaN : hit.getPos().y;
        };
    }

    @Override
    public void requestData(String id)
    {
        if (TutorialFilms.isTutorial(id))
        {
            this.openTutorial(id);

            return;
        }

        super.requestData(id);
    }

    private void confirmUnpackTutorial()
    {
        if (!this.isTutorial())
        {
            return;
        }

        UIOverlay.addOverlay(this.getContext(), new mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel(
            UIKeys.FILM_TUTORIAL_UNPACK_TITLE, UIKeys.FILM_TUTORIAL_UNPACK_MESSAGE, (confirmed) ->
        {
            if (confirmed)
            {
                this.unpackTutorial();
            }
        }));
    }

    private void unpackTutorial()
    {
        TutorialFilms.Tutorial tutorial = this.data == null ? null : TutorialFilms.get(this.data.getId());

        if (tutorial == null)
        {
            return;
        }

        String base = "tutorial_" + tutorial.key();
        String name = base;

        for (int i = 2; this.overlay.namesList.hasInHierarchy(name); i++)
        {
            name = base + "_" + i;
        }

        String tutorialId = this.data.getId();
        Film copy = new Film();

        copy.fromData(this.data.toData());
        copy.setId(name);
        copy.stampCreationTimeNow();

        this.overlay.namesList.addFile(name);
        this.fill(copy);
        this.forceSave();
        this.tabs.forgetId(tutorialId);

        if (this.getContext() != null)
        {
            this.getContext().notifySuccess(UIKeys.FILM_TUTORIAL_UNPACKED.format(name));
        }
    }

    @Override
    protected boolean canMenuUndo()
    {
        return this.data != null;
    }

    @Override
    protected void menuUndo()
    {
        this.undo();
    }

    @Override
    protected void menuRedo()
    {
        this.redo();
    }

    @Override
    public void fillWindowMenu(ContextMenuManager menu)
    {
        menu.action(this.isLeftPanelVisible() ? Icons.CHECKMARK : Icons.NONE, UIKeys.FILM_MENU_LEFT_PANEL, this::toggleLeftPanel);
        menu.action(this.isRightPanelVisible() ? Icons.CHECKMARK : Icons.NONE, UIKeys.FILM_MENU_RIGHT_PANEL, this::toggleRightPanel);
        menu.action(Icons.LAYOUT, UIKeys.FILM_LAYOUT_PRESETS, this::openLayoutPresetsMenu);
        menu.action(Icons.SAVED, L10n.lang("bbs.ui.film.layout_save_preset"), () -> UIFilmLayoutPresetsOverlayPanel.promptSave(this.getContext(), this::getFilmLayoutPresetData, null));
        menu.action(Icons.LINK, UIKeys.FILM_LAYOUT_BIND_TO_EDITOR, this.isCurrentFilmLayoutBound(), this::toggleCurrentFilmLayoutBinding);
        menu.action(Icons.REFRESH, UIKeys.FILM_MENU_RESET_LAYOUT, this::resetFilmLayout);
        menu.action(this.dock.isLocked() ? Icons.UNLOCKED : Icons.LOCKED, this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK, this::toggleLayoutLock);
        this.dock.fillHiddenPanelsMenu(menu);
    }

    @Override
    public void fillToolsMenu(ContextMenuManager menu)
    {
        menu.action(Icons.CAMERA, UIKeys.MENU_TOOLS_CAMERA_EDITOR, this.cameraEditor.isVisible(), () -> this.openCameraEditor.clickItself());
        menu.action(Icons.EDITOR, UIKeys.MENU_TOOLS_REPLAY_EDITOR, this.replayEditor.isVisible() && !this.replayEditor.isPovMode(), () -> this.openReplayEditor.clickItself());
        menu.action(Icons.LOOKING, UIKeys.MENU_TOOLS_POV_EDITOR, this.replayEditor.isVisible() && this.replayEditor.isPovMode(), () -> this.openPovEditor.clickItself());

        menu.action(Icons.BLOCK, UIKeys.MENU_TOOLS_WORLD_EDITOR, this.worldEditor.isVisible(), () -> this.openWorldEditor.clickItself());
        menu.action(Icons.REPLAY_WALK, L10n.lang("bbs.ui.video_dance.title"), () -> this.replayEditor.openVideoDance());

        menu.action(Icons.SCENE_MARKER, UISceneMarkers.key("title"), () -> this.replayEditor.sceneMarkers.open());
        menu.action(Icons.CLIP_CHAT, UIScriptImport.key("title"), () -> UIScriptImport.open(this));
        menu.action(Icons.SOUND, UIVoiceArrange.key("title"), () -> UIVoiceArrange.open(this));
        menu.action(Icons.CAMERA, UIKeys.FILM_SCREENSHOT, () -> this.preview.takeScreenshot());
        menu.action(Icons.REFRESH, UIKeys.FILM_RESET_REPLAYS, this.recorder.resetReplays, () -> this.recorder.resetReplays = !this.recorder.resetReplays);
        menu.action(Icons.FILM, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEOS, () -> this.recorder.openMovies());
    }

    @Override
    public void fillFileMenu(ContextMenuManager menu)
    {
        super.fillFileMenu(menu);

        if (this.getData() != null)
        {
            menu.action(Icons.BOOKMARK, UIKeys.FILM_BACKUPS_TAKE, this::takeBackup);
            menu.action(Icons.REFRESH, UIKeys.FILM_BACKUPS_TITLE, this::openBackups);
        }

        menu.action(this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK, this::toggleLayoutLock);
    }

    public void takeBackup()
    {
        if (this.getData() != null)
        {
            FilmBackups.take(this, this.getData().getId(), null);
        }
    }

    public void openBackups()
    {
        if (this.getData() != null)
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmBackupsOverlayPanel(this, this.overlay instanceof UIFilmOverlayPanel films ? films : null, this.getData().getId()), 0.6F, 0.6F);
        }
    }

    @Override
    protected void onLoadFailed(String id)
    {
        FilmBackups.recover(this, id);
    }

    @Override
    public void fillHelpMenu(ContextMenuManager menu)
    {
        menu.action(Icons.HELP, UIKeys.FILM_MENU_TOUR, () ->
        {
            UIElement overlay = this.getContext().menu.overlay;
            UITour tour = new UITour(Tours.FILM, () -> {});
            tour.full(overlay);
            overlay.prepend(tour);
            overlay.resize();
        });
        menu.action(Icons.PROPERTIES, UIKeys.FILM_MENU_DETAILS, () ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmDetailsOverlayPanel(this.getData()), 320, 310);
        });
    }

    public void handleDockPanelClose(String panelId)
    {
        if (LEFT_PANEL_IDS.contains(panelId))
        {
            if (this.leftDrawerActive)
            {
                this.closeLeftDrawerCompletely();
            }
            else
            {
                this.dock.hidePanels(LEFT_PANEL_IDS);
            }
        }
        else if (PANEL_EDIT_AREA_ID.equals(panelId))
        {
            if (this.rightDrawerActive)
            {
                this.closeRightDrawerCompletely();
            }
            else
            {
                this.dock.hidePanel(PANEL_EDIT_AREA_ID);
            }
        }
        else
        {
            this.dock.hidePanel(panelId);
        }
    }

    public void handleDockPanelDrawer(String panelId)
    {
        if (LEFT_PANEL_IDS.contains(panelId))
        {
            this.activateLeftDrawer();
        }
        else if (PANEL_EDIT_AREA_ID.equals(panelId))
        {
            this.activateRightDrawer();
        }
    }

    private void setupDrawers()
    {
        this.leftDrawerTabBtn = new UIDrawerTabButton(Icons.LIST, UIKeys.FILM_MENU_LEFT_PANEL, true, (b) -> this.toggleLeftDrawer());
        this.leftDrawerTabBtn.relative(this.editor).x(0).y(0.35F).anchorY(0.5F).w(20);
        this.leftDrawerTabBtn.setVisible(false);

        this.rightDrawerTabBtn = new UIDrawerTabButton(Icons.EDITOR, UIKeys.FILM_MENU_RIGHT_PANEL, false, (b) -> this.toggleRightDrawer());
        this.rightDrawerTabBtn.relative(this.editor).x(1F).anchorX(1F).y(0.35F).anchorY(0.5F).w(20);
        this.rightDrawerTabBtn.setVisible(false);

        this.leftDrawerOverlay = new UIFilmDrawerContainer(this, "left", Icons.LIST, UIKeys.FILM_MENU_LEFT_PANEL);
        this.leftDrawerOverlay.relative(this.editor).x(0).y(0).w(260).h(1F);
        this.leftDrawerOverlay.setVisible(false);

        this.rightDrawerOverlay = new UIFilmDrawerContainer(this, "right", Icons.EDITOR, UIKeys.FILM_MENU_RIGHT_PANEL);
        this.rightDrawerOverlay.relative(this.editor).x(1F).anchorX(1F).y(0).w(260).h(1F);
        this.rightDrawerOverlay.setVisible(false);

        this.classicRightToggle = new UIIcon(Icons.EDITOR, (b) -> this.toggleRightDrawer());
        this.classicRightToggle.tooltip(UIKeys.FILM_MENU_RIGHT_PANEL, Direction.LEFT);
        this.classicRightToggle.relative(this.classicRightStrip = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                if (!this.isVisible())
                {
                    return;
                }

                ClassicTheme.strip(context.batcher, this.area);

                if (UIFilmPanel.this.rightDrawerOpen)
                {
                    Area a = UIFilmPanel.this.classicRightToggle.area;

                    ClassicTheme.stripSelected(context.batcher, a.x - 1, a.y - 1, a.ex() + 1, a.ey() + 1);
                }

                super.render(context);
            }
        }).x(0).y(0).wh(20, 20);
        this.classicRightStrip.relative(this.editor).x(1F).anchorX(1F).y(0).w(20).h(1F);
        this.classicRightStrip.add(this.classicRightToggle);
        this.classicRightStrip.setVisible(false);
    }

    private void applyClassicRightStrip(boolean classic)
    {
        this.classicStripApplied = classic;
        this.classicRightStrip.setVisible(classic);
        this.dock.relative(this.editor).x(0).y(0).w(1F, classic ? -20 : 0).h(1F);

        if (classic)
        {
            this.rightDrawerOverlay.relative(this.editor).x(1F, -20).anchorX(1F).y(0).w(260).h(1F);
        }
        else
        {
            this.rightDrawerOverlay.relative(this.editor).x(1F).anchorX(1F).y(0).w(260).h(1F);
        }

        this.editor.resize();
    }

    public void toggleLeftDrawer()
    {
        if (this.leftDrawerOpen)
        {
            this.closeLeftDrawer();
        }
        else
        {
            this.openLeftDrawer();
        }
    }

    public void openLeftDrawer()
    {
        this.leftDrawerOpen = true;
        this.moveLeftPanelsToDrawer();
        if (this.leftDrawerOverlay != null)
        {
            this.leftDrawerOverlay.setVisible(true);
            this.leftDrawerOverlay.resize();
            this.leftDrawerOverlay.slideIn();
        }
    }

    public void closeLeftDrawer()
    {
        this.leftDrawerOpen = false;
        if (this.leftDrawerOverlay != null)
        {
            this.leftDrawerOverlay.slideOut();
        }
    }

    public void activateLeftDrawer()
    {
        this.leftDrawerActive = true;
        this.dock.hidePanels(LEFT_PANEL_IDS);
        if (this.leftDrawerTabBtn != null)
        {
            this.leftDrawerTabBtn.setVisible(true);
        }
        this.closeLeftDrawer();
    }

    private void moveLeftPanelsToDrawer()
    {
        if (this.leftDrawerOverlay == null)
        {
            return;
        }

        UIElement content = this.leftDrawerOverlay.content;
        if (content.getChildren().isEmpty())
        {
            UIDockSlot listSlot = this.dock.getSlot(PANEL_REPLAYS_LIST_ID);

            if (listSlot != null)
            {
                listSlot.remove(this.replayEditor.replaysList);
            }

            this.replayEditor.replaysList.relative(content).x(0).y(0).w(1F).h(1F);
            this.replayEditor.replaysList.setVisible(true);

            content.add(this.replayEditor.replaysList);
            content.resize();
        }
    }

    public void restoreLeftDrawerToLayout()
    {
        this.leftDrawerActive = false;
        this.leftDrawerOpen = false;
        this.leftDrawerPinned = false;
        if (this.leftDrawerTabBtn != null)
        {
            this.leftDrawerTabBtn.setVisible(false);
        }
        if (this.leftDrawerOverlay != null)
        {
            this.leftDrawerOverlay.setVisible(false);
            UIElement content = this.leftDrawerOverlay.content;
            content.remove(this.replayEditor.replaysList);
        }

        UIDockSlot listSlot = this.dock.getSlot(PANEL_REPLAYS_LIST_ID);

        if (listSlot != null)
        {
            int inset = listSlot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            listSlot.add(this.replayEditor.replaysList);
            this.replayEditor.replaysList.relative(listSlot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }

        this.dock.showPanels(LEFT_PANEL_IDS);
    }

    public void closeLeftDrawerCompletely()
    {
        this.closeLeftDrawer();
        this.leftDrawerActive = false;
        if (this.leftDrawerTabBtn != null)
        {
            this.leftDrawerTabBtn.setVisible(false);
        }

        if (this.leftDrawerOverlay != null)
        {
            UIElement content = this.leftDrawerOverlay.content;
            content.remove(this.replayEditor.replaysList);
        }

        UIDockSlot listSlot = this.dock.getSlot(PANEL_REPLAYS_LIST_ID);

        if (listSlot != null)
        {
            int inset = listSlot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            listSlot.add(this.replayEditor.replaysList);
            this.replayEditor.replaysList.relative(listSlot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }

        this.dock.hidePanels(LEFT_PANEL_IDS);
    }

    public void toggleRightDrawer()
    {
        if (this.rightDrawerOpen)
        {
            this.closeRightDrawer();
        }
        else
        {
            this.openRightDrawer();
        }
    }

    public void openRightDrawer()
    {
        this.rightDrawerOpen = true;
        this.moveRightPanelToDrawer();
        if (this.rightDrawerOverlay != null)
        {
            this.rightDrawerOverlay.setVisible(true);
            this.rightDrawerOverlay.resize();
            this.rightDrawerOverlay.slideIn();
        }
        this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
    }

    public void closeRightDrawer()
    {
        this.rightDrawerOpen = false;
        if (this.rightDrawerOverlay != null)
        {
            this.rightDrawerOverlay.slideOut();
        }
        this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
    }

    public void activateRightDrawer()
    {
        this.rightDrawerActive = true;
        this.dock.hidePanel(PANEL_EDIT_AREA_ID);
        if (this.rightDrawerTabBtn != null)
        {
            this.rightDrawerTabBtn.setVisible(true);
        }
        this.closeRightDrawer();
    }

    private void moveRightPanelToDrawer()
    {
        if (this.rightDrawerOverlay == null)
        {
            return;
        }

        UIElement content = this.rightDrawerOverlay.content;
        if (content.getChildren().isEmpty())
        {
            UIDockSlot slot = this.dock.getSlot(PANEL_EDIT_AREA_ID);
            if (slot != null)
            {
                slot.remove(this.editArea);
            }

            this.editArea.relative(content).x(0).y(0).w(1F).h(1F);
            this.editArea.setVisible(true);
            content.add(this.editArea);
            content.resize();
        }
    }

    public void restoreRightDrawerToLayout()
    {
        this.rightDrawerActive = false;
        this.rightDrawerOpen = false;
        this.rightDrawerPinned = false;
        if (this.rightDrawerTabBtn != null)
        {
            this.rightDrawerTabBtn.setVisible(false);
        }
        if (this.rightDrawerOverlay != null)
        {
            this.rightDrawerOverlay.setVisible(false);
            UIElement content = this.rightDrawerOverlay.content;
            content.remove(this.editArea);
        }

        UIDockSlot slot = this.dock.getSlot(PANEL_EDIT_AREA_ID);
        if (slot != null)
        {
            int inset = slot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            slot.add(this.editArea);
            this.editArea.relative(slot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }

        this.dock.showPanel(PANEL_EDIT_AREA_ID);
        this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
    }

    public void closeRightDrawerCompletely()
    {
        this.closeRightDrawer();
        this.rightDrawerActive = false;
        if (this.rightDrawerTabBtn != null)
        {
            this.rightDrawerTabBtn.setVisible(false);
        }

        if (this.rightDrawerOverlay != null)
        {
            UIElement content = this.rightDrawerOverlay.content;
            content.remove(this.editArea);
        }

        UIDockSlot slot = this.dock.getSlot(PANEL_EDIT_AREA_ID);
        if (slot != null)
        {
            int inset = slot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            slot.add(this.editArea);
            this.editArea.relative(slot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }

        this.dock.hidePanel(PANEL_EDIT_AREA_ID);
        this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
    }

    public static class UIDrawerTabButton extends UIClickable<UIDrawerTabButton>
    {
        public final Icon icon;
        public final IKey label;
        public final boolean isLeft;

        public UIDrawerTabButton(Icon icon, IKey label, boolean isLeft, Consumer<UIDrawerTabButton> callback)
        {
            super(callback);
            this.icon = icon;
            this.label = label;
            this.isLeft = isLeft;
            int textW = label != null ? Batcher2D.getDefaultTextRenderer().getWidth(label.get()) : 0;
            this.w(20).h(textW + 32);
        }

        @Override
        public void resize()
        {
            if (this.label != null)
            {
                int textW = Batcher2D.getDefaultTextRenderer().getWidth(this.label.get());
                this.h(textW + 32);
            }
            super.resize();
            this.area.w = 20;
        }

        @Override
        protected UIDrawerTabButton get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            int bg = this.hover ? 0xEE2A2A2A : 0xDD1E1E1E;
            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), 0x33FFFFFF);

            if (this.isLeft)
            {
                context.batcher.box(a.ex() - 1, a.y, a.ex(), a.ey(), this.hover ? 0x88FFFFFF : 0x44FFFFFF);
            }
            else
            {
                context.batcher.box(a.x, a.y, a.x + 1, a.ey(), this.hover ? 0x88FFFFFF : 0x44FFFFFF);
            }

            if (this.hover)
            {
                context.requestCursor(GLFW.GLFW_HAND_CURSOR);
            }

            context.batcher.flush();
            context.batcher.getContext().draw();
            MatrixStack matrices = context.batcher.getContext().getMatrices();
            matrices.push();

            try
            {
                if (this.isLeft)
                {
                    matrices.translate(a.x, a.ey(), 0);
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-90F));
                }
                else
                {
                    matrices.translate(a.ex(), a.y, 0);
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90F));
                }

                FontRenderer font = context.batcher.getFont();
                int textW = this.label != null ? font.getWidth(this.label.get()) : 0;
                int contentW = (this.icon != null ? 18 : 0) + textW;
                int curX = Math.max(4, (a.h - contentW) / 2);

                if (this.icon != null)
                {
                    context.batcher.icon(this.icon, Colors.WHITE, curX, (a.w - 16) / 2);
                    curX += 18;
                }

                if (this.label != null)
                {
                    context.batcher.text(this.label.get(), curX, (a.w - font.getHeight()) / 2 + 1, this.hover ? Colors.WHITE : 0xFFCCCCCC, false);
                }

                context.batcher.flush();
                context.batcher.getContext().draw();
            }
            finally
            {
                matrices.pop();
            }
        }
    }

    public static class UIFilmDrawerContainer extends UIElement
    {
        public final UIFilmPanel filmPanel;
        public final String side;
        public final Icon icon;
        public final IKey title;
        public final UIElement content;
        public final UIElement header;
        public final UIIcon pinBtn;
        public final UIIcon restoreBtn;
        public final UIIcon closeBtn;

        private SlideState slide;

        public UIFilmDrawerContainer(UIFilmPanel filmPanel, String side, Icon icon, IKey title)
        {
            this.filmPanel = filmPanel;
            this.side = side;
            this.icon = icon;
            this.title = title;

            this.header = new UIElement()
            {
                @Override
                public void render(UIContext context)
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xDD1E1E1E);
                    context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), 0x22FFFFFF);

                    if (UIFilmDrawerContainer.this.icon != null)
                    {
                        context.batcher.icon(UIFilmDrawerContainer.this.icon, Colors.WHITE, this.area.x + 4, this.area.y + 2, 16, 16);
                    }

                    if (UIFilmDrawerContainer.this.title != null)
                    {
                        FontRenderer font = context.batcher.getFont();
                        int y = this.area.my(font.getHeight());
                        context.batcher.text(UIFilmDrawerContainer.this.title.get(), this.area.x + 22, y, 0xFFD0D0D0, false);
                    }

                    super.render(context);
                }

                @Override
                protected boolean subMouseClicked(UIContext context)
                {
                    if (context.mouseButton == 1 && this.area.isInside(context))
                    {
                        context.replaceContextMenu((menu) ->
                        {
                            menu.action(Icons.MAXIMIZE, UIKeys.DOCK_RESTORE_TO_LAYOUT, () ->
                            {
                                if ("left".equals(UIFilmDrawerContainer.this.side))
                                {
                                    UIFilmDrawerContainer.this.filmPanel.restoreLeftDrawerToLayout();
                                }
                                else
                                {
                                    UIFilmDrawerContainer.this.filmPanel.restoreRightDrawerToLayout();
                                }
                            });
                            menu.action(Icons.CLOSE, UIKeys.DOCK_CLOSE_PANEL, () ->
                            {
                                if ("left".equals(UIFilmDrawerContainer.this.side))
                                {
                                    UIFilmDrawerContainer.this.filmPanel.closeLeftDrawerCompletely();
                                }
                                else
                                {
                                    UIFilmDrawerContainer.this.filmPanel.closeRightDrawerCompletely();
                                }
                            });
                        }, context.mouseX, context.mouseY);
                        return true;
                    }
                    return super.subMouseClicked(context);
                }
            };
            this.header.relative(this).x(0).y(0).w(1F).h(20);

            boolean isLeft = "left".equals(side);
            this.pinBtn = new UIIcon(Icons.FAVORITE, (b) ->
            {
                if (isLeft)
                {
                    this.filmPanel.leftDrawerPinned = !this.filmPanel.leftDrawerPinned;
                }
                else
                {
                    this.filmPanel.rightDrawerPinned = !this.filmPanel.rightDrawerPinned;
                }
            });
            this.pinBtn.tooltip(UIKeys.DOCK_PIN_PANEL);

            this.restoreBtn = new UIIcon(Icons.MAXIMIZE, (b) ->
            {
                if (isLeft)
                {
                    this.filmPanel.restoreLeftDrawerToLayout();
                }
                else
                {
                    this.filmPanel.restoreRightDrawerToLayout();
                }
            });
            this.restoreBtn.tooltip(UIKeys.DOCK_RESTORE_TO_LAYOUT);

            this.closeBtn = new UIIcon(Icons.CLOSE, (b) ->
            {
                if (isLeft)
                {
                    this.filmPanel.closeLeftDrawer();
                }
                else
                {
                    this.filmPanel.closeRightDrawer();
                }
            })
            {
                @Override
                protected void renderSkin(UIContext context)
                {
                    if (this.hover)
                    {
                        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0x66E81123);
                    }
                    super.renderSkin(context);
                }
            };
            this.closeBtn.tooltip(UIKeys.DOCK_CLOSE_PANEL);

            this.header.add(
                this.pinBtn.relative(this.header).x(1F, -54).y(2).w(16).h(16),
                this.restoreBtn.relative(this.header).x(1F, -36).y(2).w(16).h(16),
                this.closeBtn.relative(this.header).x(1F, -18).y(2).w(16).h(16)
            );

            this.content = new UIElement();
            this.content.relative(this).x(0).y(20).w(1F).h(1F, -20);

            this.add(this.header, this.content);
        }

        @Override
        public void resize()
        {
            super.resize();
            if (this.getParent() != null && this.getParent().area.w > 0)
            {
                int maxAllowed = Math.max(160, (int) (this.getParent().area.w * 0.45F));
                int targetW = Math.min(260, maxAllowed);
                this.area.w = targetW;
                if ("right".equals(this.side))
                {
                    this.area.x = this.getParent().area.ex() - targetW - (ClassicTheme.on() ? 20 : 0);
                }
            }
        }

        public void slideIn()
        {
            if (!OverlayAnimation.isEnabled())
            {
                this.slide = null;

                return;
            }

            if (this.slide == null)
            {
                this.slide = SlideState.opening();
            }
            else
            {
                this.slide.setTarget(1D);
            }
        }

        public void slideOut()
        {
            if (!this.isVisible() || !OverlayAnimation.isEnabled())
            {
                this.slide = null;
                this.setVisible(false);

                return;
            }

            if (this.slide == null)
            {
                this.slide = SlideState.closing();
            }
            else
            {
                this.slide.setTarget(0D);
            }
        }

        private boolean isLeaving()
        {
            return this.slide != null && this.slide.isClosing();
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            return !this.isLeaving() && this.area.isInside(context);
        }

        @Override
        protected boolean subMouseScrolled(UIContext context)
        {
            return !this.isLeaving() && this.area.isInside(context);
        }

        @Override
        public void render(UIContext context)
        {
            if (!this.isVisible())
            {
                this.slide = null;

                return;
            }

            int shift = 0;

            if (this.slide != null)
            {
                boolean done = this.slide.update();
                double shown = this.slide.shown();

                if (done)
                {
                    boolean leaving = this.slide.isClosing();

                    this.slide = null;

                    if (leaving)
                    {
                        this.setVisible(false);

                        return;
                    }
                }
                else
                {
                    shift = (int) Math.round((1D - shown) * this.area.w * ("left".equals(this.side) ? -1D : 1D));
                }
            }

            if (shift == 0)
            {
                this.renderDrawer(context);

                return;
            }

            context.shiftX(-shift);

            try
            {
                this.renderDrawer(context);
            }
            finally
            {
                context.shiftX(shift);
            }
        }

        private void renderDrawer(UIContext context)
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), ClassicTheme.on() ? 0xd0000000 : 0xF5181818);
            context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0x33FFFFFF);

            boolean pinned = "left".equals(this.side) ? this.filmPanel.leftDrawerPinned : this.filmPanel.rightDrawerPinned;
            if (pinned)
            {
                Area pa = this.pinBtn.area;
                context.batcher.box(pa.x, pa.y, pa.ex(), pa.ey(), 0x55FFFFFF);
            }

            super.render(context);
        }
    }

    public int getSelectedReplayIndex()
    {
        if (this.data == null || this.replayEditor == null)
        {
            return -1;
        }

        return this.data.replays.getList().indexOf(this.replayEditor.getReplay());
    }

    private boolean liveDirty;
    private boolean applyingRemote;
    private long livePushed;
    private long lastRejectedNotice;
    private String liveBlockedReason = "";

    private boolean isLiveSyncing()
    {
        return this.data != null && !this.isTutorial() && !this.isFilmReadOnly() && FilmSyncClient.isActive(this.data.getId());
    }

    public void sendReplaySync(int index)
    {
        this.liveDirty = true;
        this.livePushed = 0L;
    }

    private void tickLiveSync()
    {
        if (!this.liveDirty)
        {
            return;
        }

        if (!this.isLiveSyncing())
        {
            String reason = this.data == null ? "no film" : "tutorial=" + this.isTutorial() + " lock=" + (this.getFilmLock() != null) + " canWrite=" + StudioLocks.canWrite() + " active=" + FilmSyncClient.isActive(this.data.getId()) + " shared=" + StudioLocks.isShared();

            if (!reason.equals(this.liveBlockedReason))
            {
                this.liveBlockedReason = reason;
                BBSMod.LOGGER.info("[BBS sync] not pushing: " + reason);
            }

            return;
        }

        this.liveBlockedReason = "";

        long now = System.currentTimeMillis();

        if (now - this.livePushed < 400L)
        {
            return;
        }

        this.liveDirty = false;
        this.livePushed = now;

        FilmSyncClient.push(this.data.getId(), this.data.toData().asMap());
    }

    public void receiveFilmChanges(String filmId, FilmSyncClient.Applied applied, String by)
    {
        this.liveDirty = true;

        if (this.data == null || !this.data.getId().equals(filmId))
        {
            BBSMod.LOGGER.info("[BBS sync] changes for " + filmId + " ignored, open film is " + (this.data == null ? "none" : this.data.getId()));

            return;
        }

        if (!applied.sections.isEmpty())
        {
            BBSMod.LOGGER.info("[BBS sync] applying " + applied.sections.keySet() + " from " + by + ", replays before=" + this.data.replays.getList().size());
        }

        if (!applied.sections.isEmpty())
        {
            this.applyFilmSections(applied.sections);
        }

        if (applied.rejected > 0 && System.currentTimeMillis() - this.lastRejectedNotice > 3000L)
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            this.lastRejectedNotice = System.currentTimeMillis();

            if (mc.player != null)
            {
                mc.player.sendMessage(Text.translatable("bbs.multiplayer.change_rejected"), false);
            }
        }
    }

    private long lastEditAt;
    private long presenceSentAt;
    private long cursorSentAt;
    private String presenceKey = "";
    private String sentCursorArea = "";
    private float sentCursorTick;
    private float sentCursorRow;

    public String presenceSection()
    {
        if (this.data == null)
        {
            return "";
        }

        UIElement selected = this.selectedMainEditorPanel == null ? this.cameraEditor : this.selectedMainEditorPanel;

        if (selected == this.cameraEditor)
        {
            return FilmSections.KEY + "camera";
        }

        if (selected == this.worldEditor)
        {
            return FilmSections.KEY + this.data.worldTimeline.getId();
        }

        int index = this.getSelectedReplayIndex();
        List<Replay> replays = this.data.replays.getList();

        return index >= 0 && index < replays.size() ? FilmSections.REPLAY + replays.get(index).getId() : "";
    }

    public String selectedReplayId()
    {
        int index = this.getSelectedReplayIndex();
        List<Replay> replays = this.data == null ? List.of() : this.data.replays.getList();

        return index >= 0 && index < replays.size() ? replays.get(index).getId() : "";
    }

    private void tickPresence()
    {
        if (this.data == null || this.isTutorial() || !StudioLocks.isShared() || !ClientNetwork.isIsBBSModOnServer())
        {
            return;
        }

        long now = System.currentTimeMillis();
        boolean recording = BBSModClient.getFilms().getRecorder() != null;
        boolean hovering = PresenceClient.isHovering(now);
        long active = Math.max(this.lastEditAt, PresenceClient.hoverTime());
        String section = this.presenceSection();
        byte kind;

        if (recording)
        {
            kind = PresenceClient.RECORDING;
        }
        else if (now - this.lastEditAt < 6000L)
        {
            kind = PresenceClient.EDITING;
        }
        else if (now - active < 20000L && !section.isEmpty())
        {
            kind = PresenceClient.VIEWING;
        }
        else
        {
            kind = PresenceClient.WATCHING;
            section = "";
        }

        String key = this.data.getId() + "|" + kind + "|" + section;
        String area = hovering ? PresenceClient.hoverArea() : "";
        float tick = PresenceClient.hoverTick();
        float row = PresenceClient.hoverRow();
        boolean cursorMoved = hovering && (!area.equals(this.sentCursorArea) || Math.abs(tick - this.sentCursorTick) > 0.25F || Math.abs(row - this.sentCursorRow) > 0.01F);
        boolean cursorGone = !hovering && !this.sentCursorArea.isEmpty();
        boolean changed = !key.equals(this.presenceKey);
        boolean heartbeat = now - this.presenceSentAt > 4000L;

        if (!changed && !heartbeat && !cursorGone && !(cursorMoved && now - this.cursorSentAt >= 80L))
        {
            return;
        }

        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeString(this.data.getId());
        buf.writeByte(kind);
        buf.writeString(section);
        buf.writeBoolean(hovering);

        if (hovering)
        {
            buf.writeString(area);
            buf.writeFloat(tick);
            buf.writeFloat(row);
        }

        BBSClientNetworking.send(ServerNetwork.SERVER_PRESENCE, buf);

        this.presenceKey = key;
        this.presenceSentAt = now;
        this.cursorSentAt = now;
        this.sentCursorArea = hovering ? area : "";
        this.sentCursorTick = tick;
        this.sentCursorRow = row;
    }

    private void renderPresence(UIContext context)
    {
        if (this.data == null || !StudioLocks.isShared() || !ClientNetwork.isIsBBSModOnServer())
        {
            return;
        }

        PresenceUi.list(context, PresenceClient.on(this.data.getId()), this.area.ex() - 8, this.area.y + 8);
    }

    private void applyFilmSections(Map<String, BaseType> sections)
    {
        List<Replay> current = this.data.replays.getList();
        int picked = this.getSelectedReplayIndex();
        String pickedId = picked >= 0 && picked < current.size() ? current.get(picked).getId() : null;
        boolean replays = false;
        boolean other = false;
        List<String> order = null;

        this.applyingRemote = true;

        try
        {
            for (Map.Entry<String, BaseType> entry : sections.entrySet())
            {
                String section = entry.getKey();
                BaseType value = entry.getValue();

                if (FilmSections.isReplay(section))
                {
                    if (value == null)
                    {
                        this.data.replays.removeRemote(FilmSections.replayId(section));
                    }
                    else
                    {
                        this.data.replays.putRemote(FilmSections.replayId(section), value);
                    }

                    replays = true;
                }
                else if (section.equals(FilmSections.ORDER))
                {
                    order = new ArrayList<>();

                    if (value != null && value.isList())
                    {
                        for (BaseType id : value.asList())
                        {
                            order.add(id.asString());
                        }
                    }

                    replays = true;
                }
                else if (section.startsWith(FilmSections.KEY) && value != null)
                {
                    BaseValue child = this.data.get(section.substring(FilmSections.KEY.length()));

                    if (child != null)
                    {
                        if (child == this.data.worldTimeline)
                        {
                            this.data.worldTimeline.blocks.clear();
                        }

                        child.fromData(value);

                        other = true;
                    }
                }
            }

            if (order != null)
            {
                this.data.replays.reorder(order);
            }
        }
        finally
        {
            this.applyingRemote = false;
        }

        FilmSyncClient.rebase(this.data.getId(), this.data.toData().asMap(), sections.keySet());

        if (replays)
        {
            Replay selected = pickedId == null ? null : this.data.replays.getById(pickedId);

            if (this.replayEditor.replaysList != null && this.replayEditor.replaysList.replays != null)
            {
                this.replayEditor.replaysList.replays.refreshReplayList();
            }

            this.controller.createEntities();
            this.replayEditor.setReplay(selected, false, UIReplaysEditor.OrbitReaction.KEEP);
        }

        if (other)
        {
            this.fillData();
        }
    }

    public StudioLocks.Entry getFilmLock()
    {
        return this.data == null ? null : StudioLocks.filmHolder(this.data.getId());
    }

    public StudioLocks.Entry getSelectedReplayRecording()
    {
        int index = this.getSelectedReplayIndex();

        int server = FilmSyncClient.toServer(this.data, index);

        return server < 0 ? null : StudioLocks.recordingOf(this.data.getId(), server);
    }

    private void syncStudioLocks()
    {
        StudioLocks.sendEditing(this.data == null ? "" : this.data.getId(), FilmSyncClient.toServer(this.data, this.getSelectedReplayIndex()));

        this.tickLiveSync();
        this.tickPresence();

        boolean filmLocked = this.isFilmReadOnly();
        boolean replayLocked = this.getSelectedReplayRecording() != null;

        if (filmLocked != this.studioFilmLocked)
        {
            this.studioFilmLocked = filmLocked;
            this.saveIcon.setEnabled(!filmLocked);
        }

        if (replayLocked != this.studioReplayLocked || this.replayEditor.keyframeEditor != this.studioLockedEditor)
        {
            this.studioReplayLocked = replayLocked;
            this.studioLockedEditor = this.replayEditor.keyframeEditor;

            if (this.replayEditor.keyframeEditor != null)
            {
                this.replayEditor.keyframeEditor.setEnabled(!replayLocked);
            }

            if (this.replayEditor.replayProperties != null)
            {
                this.replayEditor.replayProperties.setEnabled(!replayLocked);
            }

            this.characterDetails.setEnabled(!replayLocked);
        }
    }

    private boolean studioFilmLocked;
    private boolean studioReplayLocked;
    private UIElement studioLockedEditor;

    public boolean isFilmReadOnly()
    {
        return this.isTutorial() || this.getFilmLock() != null || (this.data != null && !StudioLocks.canWrite());
    }

    @Override
    public void save()
    {
        if (this.isFilmReadOnly())
        {
            return;
        }

        super.save();
    }

    private void fillFilmContextMenu(ContextMenuManager menu)
    {
        this.fillWindowMenu(menu);
        this.fillEditMenu(menu);
    }

    @Override
    public void fillEditMenu(ContextMenuManager menu)
    {
        if (this.data == null)
        {
            return;
        }

        super.fillEditMenu(menu);

        menu.action(Icons.LIST, UIKeys.FILM_OPEN_HISTORY, () ->
        {
            this.flushUndo();

            UIOverlay.addOverlay(this.getContext(), new UIUndoHistoryOverlay(UIKeys.FILM_HISTORY_TITLE, this.getUndoHandler().getUndoManager(), this::getData, null), 200, 0.6F);
        });

        if (mchorse.bbs_mod.physics.BBSPhysics.integrated())
        {
            Film film = this.data;

            menu.action(Icons.PHYSICS, mchorse.bbs_mod.physics.client.forms.PhysicsKeys.FILM_PHYSICS, () ->
                UIOverlay.addOverlay(this.getContext(), new mchorse.bbs_mod.physics.client.scene.UIFilmPhysicsOverlayPanel(film)));

            mchorse.bbs_mod.physics.PhysicsToolController.Tool picked = mchorse.bbs_mod.physics.PhysicsToolController.picked();

            menu.action(picked == mchorse.bbs_mod.physics.PhysicsToolController.Tool.PHYSICS ? Icons.CHECKMARK : Icons.PHYSICS_GUN, UIKeys.FILM_PHYSICS_TOOL_PHYSICS,
                () -> mchorse.bbs_mod.physics.PhysicsToolController.pick(mchorse.bbs_mod.physics.PhysicsToolController.Tool.PHYSICS));
            menu.action(picked == mchorse.bbs_mod.physics.PhysicsToolController.Tool.GRAVITY ? Icons.CHECKMARK : Icons.GRAVITY_GUN, UIKeys.FILM_PHYSICS_TOOL_GRAVITY,
                () -> mchorse.bbs_mod.physics.PhysicsToolController.pick(mchorse.bbs_mod.physics.PhysicsToolController.Tool.GRAVITY));
            menu.action(Icons.DOWNLOAD, UIKeys.FILM_PHYSICS_GIVE_PHYSICS,
                () -> mchorse.bbs_mod.physics.PhysicsToolController.give(mchorse.bbs_mod.items.PhysicsToolItem.Kind.PHYSICS));
            menu.action(Icons.DOWNLOAD, UIKeys.FILM_PHYSICS_GIVE_GRAVITY,
                () -> mchorse.bbs_mod.physics.PhysicsToolController.give(mchorse.bbs_mod.items.PhysicsToolItem.Kind.GRAVITY));
        }

        menu.action(Icons.ARROW_RIGHT, UIKeys.FILM_MOVE_TITLE, () ->
        {
            UIFilmMoveOverlayPanel panel = new UIFilmMoveOverlayPanel((vector) ->
            {
                int topLayer = this.data.camera.getTopLayer() + 1;
                int duration = this.data.camera.calculateDuration();
                double dx = vector.x;
                double dy = vector.y;
                double dz = vector.z;

                BaseValue.edit(this.data, (__) ->
                {
                    TranslateClip clip = new TranslateClip();

                    clip.layer.set(topLayer);
                    clip.duration.set(duration);
                    clip.translate.get().set(dx, dy, dz);
                    __.camera.addClip(clip);

                    for (Replay replay : __.replays.getList())
                    {
                        for (Keyframe<Double> keyframe : replay.keyframes.x.getKeyframes()) keyframe.setValue(keyframe.getValue() + dx);
                        for (Keyframe<Double> keyframe : replay.keyframes.y.getKeyframes()) keyframe.setValue(keyframe.getValue() + dy);
                        for (Keyframe<Double> keyframe : replay.keyframes.z.getKeyframes()) keyframe.setValue(keyframe.getValue() + dz);

                        replay.actions.shift(dx, dy, dz);
                    }
                });
            });

            panel.difference(this::getMoveToPlayerOffset);

            UIOverlay.addOverlay(this.getContext(), panel, 240, 140);
        });

        menu.action(Icons.TIME, UIKeys.FILM_INSERT_SPACE_TITLE, () ->
        {
            UINumberOverlayPanel panel = new UINumberOverlayPanel(UIKeys.FILM_INSERT_SPACE_TITLE, UIKeys.FILM_INSERT_SPACE_DESCRIPTION, (d) ->
            {
                if (d.intValue() <= 0)
                {
                    return;
                }

                for (Replay replay : this.data.replays.getList())
                {
                    for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
                    {
                        channel.insertSpace(this.getCursor(), d.intValue());
                    }

                    for (KeyframeChannel channel : replay.properties.tracks.values())
                    {
                        channel.insertSpace(this.getCursor(), d.intValue());
                    }
                }
            });

            panel.value.limit(1).integer().setValue(1D);

            UIOverlay.addOverlay(this.getContext(), panel);
        });

        menu.action(Icons.GEAR, UIKeys.FILM_PLAYER_SETTINGS, () ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmPlayerSettingsOverlayPanel(this.getData(), this.getCursor()), 280, 0.4F);
        });

        menu.action(Icons.HELP, L10n.lang("bbs.ui.film.details.button"), () ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmDetailsOverlayPanel(this.getData()), 320, 310);
        });
    }

    private Vector3d getMoveToPlayerOffset(boolean round)
    {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player == null)
        {
            return new Vector3d();
        }

        Vector3d first = this.getFirstReplayPosition();
        double px = round ? Math.round(player.getX()) : player.getX();
        double py = round ? Math.round(player.getY()) : player.getY();
        double pz = round ? Math.round(player.getZ()) : player.getZ();

        return new Vector3d(px - first.x, py - first.y, pz - first.z);
    }

    private Vector3d getFirstReplayPosition()
    {
        Replay selected = this.replayEditor.getReplay();

        if (selected != null && (!selected.keyframes.x.isEmpty() || !selected.keyframes.y.isEmpty() || !selected.keyframes.z.isEmpty()))
        {
            return new Vector3d(
                selected.keyframes.x.isEmpty() ? 0 : selected.keyframes.x.get(0).getValue(),
                selected.keyframes.y.isEmpty() ? 0 : selected.keyframes.y.get(0).getValue(),
                selected.keyframes.z.isEmpty() ? 0 : selected.keyframes.z.get(0).getValue()
            );
        }

        for (Replay replay : this.data.replays.getList())
        {
            if (!replay.keyframes.x.isEmpty() || !replay.keyframes.y.isEmpty() || !replay.keyframes.z.isEmpty())
            {
                return new Vector3d(
                    replay.keyframes.x.isEmpty() ? 0 : replay.keyframes.x.get(0).getValue(),
                    replay.keyframes.y.isEmpty() ? 0 : replay.keyframes.y.get(0).getValue(),
                    replay.keyframes.z.isEmpty() ? 0 : replay.keyframes.z.get(0).getValue()
                );
            }
        }

        return new Vector3d();
    }

    private void openLayoutPresetsMenu()
    {
        UIOverlay.addOverlay(this.getContext(), new UIFilmLayoutPresetsOverlayPanel(this::getFilmLayoutPresetData, this::applyLayoutPreset), 560, 0.8F);
    }

    @Override
    public void resize()
    {
        super.resize();
        this.updateTabVisibility();

        if (!this.recorder.isExporting() && !this.dock.isAnySplitterDragging()
            && this.preview.area.w >= 2 && this.preview.area.h >= 2)
        {
            this.applyPreviewSizeToBBS();
        }
    }

    public void startQueueExportFromOpenTabs()
    {
        UIContext context = this.getContext();

        if (this.recorder.isExporting() || this.queueExporter != null)
        {
            return;
        }

        FilmQueueExporter exporter = FilmQueueExporter.fromOpenTabs(this);

        if (exporter == null)
        {
            if (context != null)
            {
                context.notifyError(UIKeys.FILM_RENDER_QUEUE_EMPTY);
            }

            return;
        }

        this.queueExporter = exporter;

        if (context != null)
        {
            context.notifyInfo(UIKeys.FILM_RENDER_QUEUE_STARTED.format(exporter.totalCount()));
        }

        exporter.start();
    }

    @Override
    public boolean canToggleVisibility()
    {
        if (this.recorder != null && (this.recorder.isExporting() || this.recorder.isRecording()))
        {
            return false;
        }

        return super.canToggleVisibility();
    }

    public void clearQueueExporter(FilmQueueExporter exporter)
    {
        if (this.queueExporter == exporter)
        {
            this.queueExporter = null;
        }
    }

    public static void applyExportSizeToBBS()
    {
        applyExportSizeToBBS(BBSSettings.videoWidth.get(), BBSSettings.videoHeight.get());
    }

    public static void applyExportSizeToBBS(int w, int h)
    {
        w = Math.max(2, w);
        h = Math.max(2, h);
        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;
        BBSRendering.setCustomSize(true, w, h);
    }

    public void restorePreviewSize()
    {
        this.applyPreviewSizeToBBS();
    }

    private void applyPreviewSizeToBBS()
    {
        if (this.recorder.isExporting())
        {
            return;
        }

        int w;
        int h;

        int previewMode = BBSSettings.editorPreviewSizeMode.get();

        if (previewMode == PREVIEW_MODE_EXPORT)
        {
            w = Math.max(2, BBSSettings.videoWidth.get());
            h = Math.max(2, BBSSettings.videoHeight.get());
        }
        else if (previewMode == PREVIEW_MODE_CUSTOM)
        {
            w = Math.max(2, BBSSettings.editorPreviewCustomWidth.get());
            h = Math.max(2, BBSSettings.editorPreviewCustomHeight.get());
        }
        else
        {
            float scale = BBSSettings.editorPreviewResolutionScale.get();

            if (this.cameraEditor.isVisible())
            {
                int previewW = Math.max(2, this.preview.area.w);
                int previewH = Math.max(2, this.preview.area.h);
                int exportW = Math.max(2, BBSSettings.videoWidth.get());
                int exportH = Math.max(2, BBSSettings.videoHeight.get());
                Vector2i resized = Vectors.resize(exportW / (float) exportH, previewW, previewH);

                w = Math.max(2, (int) (resized.x * scale));
                h = Math.max(2, (int) (resized.y * scale));
            }
            else
            {
                int previewW = this.preview.area.w;
                int previewH = this.preview.area.h;
                w = Math.max(2, (int) (previewW * scale));
                h = Math.max(2, (int) (previewH * scale));
            }
        }

        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;

        boolean applied = w != BBSRendering.getVideoWidth() || h != BBSRendering.getVideoHeight();

        if (applied)
        {
            BBSRendering.setCustomSize(true, w, h);
        }
    }

    public void pickClip(Clip clip, UIClipsPanel panel)
    {
        if (panel == this.cameraEditor)
        {
            this.setFlight(false);
        }
    }

    public int getPanelIndex()
    {
        for (int i = 0; i < this.panels.size(); i++)
        {
            if (this.panels.get(i).isVisible())
            {
                return i;
            }
        }

        return -1;
    }

    private void cycleEditors()
    {
        UIElement current = this.panels.get(Math.max(0, this.getPanelIndex()));

        if (current == this.replayEditor && !this.replayEditor.isPovMode() && this.data != null && this.replayEditor.openPov())
        {
            return;
        }

        if (current == this.replayEditor && this.replayEditor.isPovMode())
        {
            this.replayEditor.setPovMode(false);
        }

        int next = MathUtils.cycler(this.getPanelIndex() + 1, this.panels);

        this.showPanel(next);

        if (this.panels.get(next) == this.replayEditor)
        {
            this.replayEditor.setPovMode(false);
        }
    }

    private void openPovEditor()
    {
        if (this.data == null)
        {
            return;
        }

        this.showPanel(this.replayEditor);

        if (!this.replayEditor.openPov())
        {
            this.getContext().notifyError(UIKeys.FILM_REPLAY_POV_UNAVAILABLE);
        }
    }

    public void showPanel(int index)
    {
        if (index >= 0 && index < this.panels.size())
        {
            this.showPanel(this.panels.get(index));
        }
    }

    public void showPanel(UIElement element)
    {
        this.cameraEditor.clips.embedView(null);

        if (this.worldEditor != null)
        {
            this.worldEditor.timeline.embedView(null);
        }

        EditorLayoutNode previousRoot = this.getCurrentFilmLayoutRoot();
        int index = this.getPanelIndex();

        if (index >= 0)
        {
            this.captureTimelineViewport(this.panels.get(index));
        }

        this.selectedMainEditorPanel = element;

        if (previousRoot != this.getCurrentFilmLayoutRoot())
        {
            this.dock.refresh();
        }
        else
        {
            this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
        }

        this.applyTimelineViewport(element);
        this.applyPreviewSizeToBBS();

        if (this.isFlying())
        {
            this.toggleFlight();
        }
    }

    private void captureTimelineViewport(UIElement panel)
    {
        if (panel == this.cameraEditor)
        {
            this.timelineXMin = this.cameraEditor.clips.getXAxis().getMinValue();
            this.timelineXMax = this.cameraEditor.clips.getXAxis().getMaxValue();
        }
        else if (panel == this.replayEditor && this.replayEditor.keyframeEditor != null)
        {
            this.timelineXMin = this.replayEditor.keyframeEditor.view.getXAxis().getMinValue();
            this.timelineXMax = this.replayEditor.keyframeEditor.view.getXAxis().getMaxValue();
        }
    }

    private void applyTimelineViewport(UIElement panel)
    {
        if (Double.isNaN(this.timelineXMin) || Double.isNaN(this.timelineXMax) || this.timelineXMin >= this.timelineXMax)
        {
            return;
        }

        if (panel == this.cameraEditor)
        {
            this.cameraEditor.clips.getXAxis().view(this.timelineXMin, this.timelineXMax);
        }
        else if (panel == this.replayEditor && this.replayEditor.keyframeEditor != null)
        {
            this.replayEditor.keyframeEditor.view.getXAxis().view(this.timelineXMin, this.timelineXMax);
        }
    }

    private void captureTimelineScroll()
    {
        if (this.data == null || this.data.getId() == null)
        {
            return;
        }

        String id = this.data.getId();

        this.cameraScrolls.save(id, this.cameraEditor.clips.vertical.getScroll());
        this.actionScrolls.save(id, this.actionEditor.clips.vertical.getScroll());

        if (this.worldEditor != null)
        {
            this.worldScrolls.save(id, this.worldEditor.timeline.vertical.getScroll());
        }

        if (this.replayEditor.keyframeEditor != null)
        {
            this.replayScrolls.save(id, this.replayEditor.keyframeEditor.view.getDopeSheet().getYAxis().getScroll());
        }
    }

    private void restoreTimelineScroll()
    {
        if (this.data == null || this.data.getId() == null)
        {
            return;
        }

        String id = this.data.getId();

        if (this.cameraScrolls.has(id))
        {
            this.restoreClipsScroll(this.cameraEditor.clips, this.cameraScrolls.get(id));
        }

        if (this.actionScrolls.has(id))
        {
            this.restoreClipsScroll(this.actionEditor.clips, this.actionScrolls.get(id));
        }

        if (this.worldScrolls.has(id) && this.worldEditor != null)
        {
            this.worldEditor.timeline.updateScrollSize();
            this.worldEditor.timeline.vertical.setScroll(this.worldScrolls.get(id));
        }

        if (this.replayScrolls.has(id) && this.replayEditor.keyframeEditor != null)
        {
            this.replayEditor.keyframeEditor.view.getDopeSheet().getYAxis().setScroll(this.replayScrolls.get(id));
        }
    }

    private void restoreClipsScroll(UIClips clips, double scroll)
    {
        if (clips.getClips() == null)
        {
            return;
        }

        clips.updateScrollSize();
        clips.vertical.setScroll(scroll);
    }

    public UIFilmController getController()
    {
        return this.controller;
    }

    public UIFilmUndoHandler getUndoHandler()
    {
        return this.undoHandler;
    }

    public RunnerCameraController getRunner()
    {
        return this.runner;
    }

    @Override
    public void openDataManager()
    {
        UIContext context = this.getContext();

        if (context != null)
        {
            UIOverlay.addOverlay(context, this.overlay, 480, 270);
        }
    }

    void openFilmPackReport(String id)
    {
        if (id != null && !id.isEmpty() && this.overlay instanceof UIFilmOverlayPanel films)
        {
            films.openReport(id);
        }
    }

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        UIFilmOverlayPanel crudPanel = new UIFilmOverlayPanel(this.getTitle(), this, this::pickData);

        this.duplicateFilm = new UIIcon(Icons.SCENE, (b) ->
        {
            UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
                UIKeys.GENERAL_DUPE,
                UIKeys.PANELS_MODALS_DUPE,
                (str) -> this.dupeData(crudPanel.namesList.getPath(str).toString())
            );

            panel.text.setText(crudPanel.namesList.getCurrentFirst().getLast());
            panel.text.filename();

            UIOverlay.addOverlay(this.getContext(), panel);
        });

        crudPanel.namesList.setTimeProvider(this::getModifiedTime);
        crudPanel.setSceneDuplicate(this.duplicateFilm);

        return crudPanel;
    }

    private void dupeData(String name)
    {
        if (this.isTutorial())
        {
            this.confirmUnpackTutorial();

            return;
        }

        if (this.getData() != null && !this.overlay.namesList.hasInHierarchy(name))
        {
            this.save();
            this.overlay.namesList.addFile(name);

            Film data = this.createDuplicateFilm(name, this.data);

            this.fill(data);
            this.save();
        }
    }

    private Film createDuplicateFilm(String name, Film source)
    {
        Film data = new Film();
        Position position = new Position();
        IdleClip idle = new IdleClip();
        int tick = this.getCursor();

        position.set(this.getCamera());
        idle.duration.set(BBSSettings.getDefaultDuration());
        idle.position.set(position);
        data.camera.addClip(idle);
        data.setId(name);
        data.stampCreationTimeNow();

        for (Replay replay : source.replays.getList())
        {
            Replay copy = new Replay(replay.getId());

            copy.form.set(FormUtils.copy(replay.form.get()));

            for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
            {
                if (!channel.isEmpty())
                {
                    KeyframeChannel newChannel = (KeyframeChannel) copy.keyframes.get(channel.getId());

                    newChannel.insert(0, channel.interpolate(tick));
                }
            }

            for (Map.Entry<TrackId, KeyframeChannel> entry : replay.properties.tracks.entrySet())
            {
                KeyframeChannel channel = entry.getValue();

                if (channel.isEmpty())
                {
                    continue;
                }

                KeyframeChannel newChannel = new KeyframeChannel(channel.getId(), channel.getFactory());
                KeyframeSegment segment = channel.find(tick);

                if (segment != null)
                {
                    newChannel.insert(0, segment.createInterpolated());
                }

                if (!newChannel.isEmpty())
                {
                    copy.properties.put(entry.getKey(), newChannel);
                }
            }

            data.replays.add(copy);
        }

        return data;
    }

    public UIRangeRecording rangeRecording;
    private IFilmDetailsTool shownDetailsTool;

    public IFilmDetailsTool getDetailsTool()
    {
        for (IUIElement child : this.editArea.getChildren())
        {
            if (child instanceof IFilmDetailsTool tool)
            {
                return tool;
            }
        }

        return null;
    }

    public void showDetailsTool(UIElement tool)
    {
        IFilmDetailsTool current = this.getDetailsTool();

        if (current != null && current != tool)
        {
            current.closeTool();
        }

        this.showTransitionDetails();

        if (tool.getParent() != this.editArea)
        {
            this.editArea.add(tool.full(this.editArea));
        }

        tool.resize();
        this.syncDetailsTool();
    }

    private void syncDetailsTool()
    {
        IFilmDetailsTool tool = this.getDetailsTool();

        if (tool != this.shownDetailsTool)
        {
            this.shownDetailsTool = tool;
            this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
        }
    }

    private void pickUpRecording()
    {
        Recorder recorder = BBSModClient.getFilms().stopRecording();

        if (recorder != null && !recorder.hasNotStarted())
        {
            this.applyRecordedKeyframes(recorder, this.data);
        }
    }

    public void receiveActions(String filmId, int replayId, int tick, BaseType clips)
    {
        Film film = this.data;

        if (film != null && film.getId().equals(filmId))
        {
            replayId = FilmSyncClient.toLocal(film, replayId);
        }

        if (film != null && film.getId().equals(filmId) && CollectionUtils.inRange(film.replays.getList(), replayId))
        {
            BaseValue.edit(film.replays.getList().get(replayId), IValueListener.FLAG_UNMERGEABLE, (replay) ->
            {
                Clips newClips = new Clips("", BBSMod.getFactoryActionClips());

                newClips.fromData(clips);
                replay.actions.copyOver(newClips, tick);
            });

            this.sendReplaySync(replayId);
        }

        this.save();
    }

    public void applyRecordedKeyframes(Recorder recorder, Film film)
    {
        if (!recorder.saccades.isEmpty())
        {
            BaseValue.edit(film, (f) -> recorder.saccades.commitTo(f));
        }

        if (recorder instanceof MultiTrackRecorder multiTrack)
        {
            BaseValue.edit(film, (f) ->
            {
                multiTrack.commitToFilm(f);
                recorder.mtrTracker.commitToFilm(f);
                recorder.worldChanges.commitToFilm(f);
            });

            this.applyRecordedMobs(recorder, film);
            this.save();

            if (this.replayEditor != null && this.replayEditor.replaysList != null && this.replayEditor.replaysList.replays != null)
            {
                this.replayEditor.replaysList.replays.refreshReplayList();
                this.controller.createEntities();
            }

            if (this.worldEditor != null)
            {
                this.worldEditor.fillData();
            }

            this.sendReplaySync(-1);
            return;
        }

        int replayId = recorder.exception;
        Replay rp = CollectionUtils.getSafe(film.replays.getList(), replayId);

        recorder.keyframes.compressItemChannels();

        if (rp != null)
        {
            BaseValue.edit(film, (f) ->
            {
                rp.keyframes.copyOver(recorder.keyframes, 0);
                recorder.pov.applyTo(rp);
                recorder.mtrTracker.commitToFilm(f);
                recorder.worldChanges.commitToFilm(f);

                f.hp.set(recorder.hp);
                f.hunger.set(recorder.hunger);
                f.xpLevel.set(recorder.xpLevel);
                f.xpProgress.set(recorder.xpProgress);
            });
        }
        else if (film != null)
        {
            BaseValue.edit(film, (f) ->
            {
                recorder.mtrTracker.commitToFilm(f);
                recorder.worldChanges.commitToFilm(f);
            });
        }

        if (this.worldEditor != null)
        {
            this.worldEditor.fillData();
        }

        this.applyRecordedMobs(recorder, film);

        this.sendReplaySync(replayId);
    }

    private void applyRecordedMobs(Recorder recorder, Film film)
    {
        if (recorder.mobs.isEmpty())
        {
            return;
        }

        BaseValue.edit(film, (f) ->
        {
            for (Recorder.RecordedMob mob : recorder.mobs)
            {
                Replay replay = f.replays.addReplay();

                mob.keyframes.compressItemChannels();

                replay.category.set("");
                replay.form.set(mob.form);
                replay.keyframes.copyOver(mob.keyframes, 0);
            }
        });

        this.replayEditor.replaysList.replays.refreshReplayList();
        this.controller.createEntities();
    }

    private void enterEditing()
    {
        if (this.getContext() == null)
        {
            return;
        }

        if (this.data != null)
        {
            BBSModClient.getFilms().unfreeze(this.data.getId());
        }

        BBSRendering.setCustomSize(true);
        MorphRenderer.hidePlayer = true;

        CameraController cameraController = this.getCameraController();

        this.fillData();
        this.setFlight(false);
        cameraController.add(this.runner);

        this.getContext().menu.getRoot().add(this.secretPlay);

        this.notifyServer(ActionState.RESTART);
    }

    private long lastThumbnailCaptureTime;

    public void captureFilmThumbnail()
    {
        if (this.isTutorial() || this.data == null || this.data.getId() == null || this.data.getId().trim().isEmpty() || MinecraftClient.getInstance().world == null)
        {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - this.lastThumbnailCaptureTime < 1000L)
        {
            return;
        }
        this.lastThumbnailCaptureTime = now;

        Framebuffer fb = BBSRendering.getFramebuffer();
        Texture texture = BBSRendering.getTexture();

        int textureId = 0;
        int width = 0;
        int height = 0;

        if (fb != null && fb.getColorAttachment() > 0 && fb.textureWidth > 0 && fb.textureHeight > 0)
        {
            textureId = fb.getColorAttachment();
            width = fb.textureWidth;
            height = fb.textureHeight;
        }
        else if (texture != null && texture.id > 0 && texture.width > 0 && texture.height > 0)
        {
            textureId = texture.id;
            width = texture.width;
            height = texture.height;
        }

        if (textureId <= 0 || width <= 0 || height <= 0)
        {
            return;
        }

        try
        {
            FloatBuffer pixelData = BufferUtils.createFloatBuffer(width * height * 4);
            GlStateManager._bindTexture(textureId);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_FLOAT, pixelData);
            pixelData.rewind();

            int targetW = 320;
            int targetH = Math.max(1, (int) Math.round((double) height * targetW / width));

            if (width <= targetW)
            {
                targetW = width;
                targetH = height;
            }

            int[] targetPixels = new int[targetW * targetH];

            for (int ty = 0; ty < targetH; ty++)
            {
                int sy = (height - 1) - (ty * height / targetH);

                for (int tx = 0; tx < targetW; tx++)
                {
                    int sx = tx * width / targetW;
                    int offset = (sy * width + sx) * 4;

                    float r = pixelData.get(offset) * 255.0F;
                    float g = pixelData.get(offset + 1) * 255.0F;
                    float b = pixelData.get(offset + 2) * 255.0F;

                    int ir = Math.min(255, Math.max(0, (int) r));
                    int ig = Math.min(255, Math.max(0, (int) g));
                    int ib = Math.min(255, Math.max(0, (int) b));

                    targetPixels[ty * targetW + tx] = 0xFF000000 | (ir << 16) | (ig << 8) | ib;
                }
            }

            final String filmId = this.data.getId();
            final int fw = targetW;
            final int fh = targetH;

            Thread thread = new Thread(() ->
            {
                try
                {
                    File folder = BBSMod.getFilms() != null ? BBSMod.getFilms().getFolder() : null;

                    if (folder != null)
                    {
                        if (!folder.exists())
                        {
                            folder.mkdirs();
                        }
                        File thumbFolder = new File(folder, "thumbnails");
                        if (!thumbFolder.exists())
                        {
                            thumbFolder.mkdirs();
                        }
                        File thumbFile = new File(thumbFolder, filmId + ".png");

                        Pixels pixels = Pixels.fromIntArray(fw, fh, targetPixels);

                        try
                        {
                            PNGEncoder.writeToFile(pixels, thumbFile);
                        }
                        finally
                        {
                            pixels.delete();
                        }

                        MinecraftClient mc = MinecraftClient.getInstance();

                        if (mc != null)
                        {
                            mc.execute(() -> UIFilmHubScreen.invalidateThumbnail(filmId));
                        }
                        else
                        {
                            UIFilmHubScreen.invalidateThumbnail(filmId);
                        }
                    }
                }
                catch (Throwable t)
                {
                }
            }, "BBS-Film-Thumbnail-Saver");

            thread.setDaemon(true);
            thread.start();
        }
        catch (Throwable t)
        {
        }
    }

    @Override
    public void forceSave()
    {
        if (this.isTutorial())
        {
            return;
        }

        super.forceSave();
        this.captureFilmThumbnail();
    }

    private void leaveScreen()
    {
        this.captureFilmThumbnail();

        if (this.queueExporter != null)
        {
            this.queueExporter.cancel();
        }

        this.cameraEditor.embedView(null);
        this.replayEditor.close();

        if (this.worldEditor != null)
        {
            this.worldEditor.timeline.embedView(null);
        }

        this.freezeFrame();
    }

    private void freezeFrame()
    {
        if (this.data == null || MinecraftClient.getInstance().world == null || this.dashboard.getPanels().panel != this)
        {
            return;
        }

        if (BBSSettings.editorKeepFrameOnExit.get())
        {
            BBSModClient.getFilms().freeze(this.data, this.getCursor(), this.controller.isPaused());
        }
        else
        {
            BBSModClient.getFilms().unfreeze(this.data.getId());
        }
    }

    private void leaveEditing()
    {
        this.captureFilmThumbnail();

        BBSRendering.setCustomSize(false);
        MorphRenderer.hidePlayer = false;

        this.setFlight(false);
        this.getCameraController().remove(this.runner);
        mchorse.bbs_mod.film.eye.ActorEyeState.clear();

        this.disableContext();
        this.secretPlay.removeFromParent();

        this.notifyServer(ActionState.STOP);
    }

    private void disableContext()
    {
        this.runner.getContext().shutdown();
    }

    @Override
    public boolean needsBackground()
    {
        return true;
    }

    @Override
    public boolean canPause()
    {
        return false;
    }

    @Override
    public boolean canRefresh()
    {
        return false;
    }

    @Override
    public ContentType getType()
    {
        return ContentType.FILMS;
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.FILM_TITLE;
    }

    @Override
    public IKey getCreateLabel()
    {
        return UIKeys.FILM_LANDING_NEW;
    }

    @Override
    public IKey getListLabel()
    {
        return UIKeys.FILM_LANDING_LIST;
    }

    @Override
    public void fillDefaultData(Film data)
    {
        super.fillDefaultData(data);

        IdleClip clip = new IdleClip();
        Camera camera = new Camera();
        MinecraftClient mc = MinecraftClient.getInstance();

        camera.set(mc.player, MathUtils.toRad(mc.options.getFov().getValue()));

        clip.layer.set(8);
        clip.duration.set(BBSSettings.getDefaultDuration());
        clip.fromCamera(camera);
        data.camera.addClip(clip);

        data.stampCreationTimeNow();

        this.newFilm = true;
    }

    @Override
    public void fill(Film data)
    {
        if (data != null && (data.getId() == null || data.getId().trim().isEmpty()))
        {
            data = null;
        }

        this.notifyServer(ActionState.STOP);
        this.captureTimelineScroll();
        super.fill(data);
        this.restoreTimelineScroll();
        this.notifyServer(ActionState.RESTART);
    }

    @Override
    protected void fillData(Film data)
    {
        if (data != null && (data.getId() == null || data.getId().trim().isEmpty()))
        {
            data = null;
        }

        if (this.data != null)
        {
            this.disableContext();
        }

        if (data != null)
        {
            this.undoHandler = new UIFilmUndoHandler(this);

            data.preCallback(this.undoHandler::handlePreValues);
            Film watched = data;

            data.postCallback((value, flag) ->
            {
                if (!this.applyingRemote)
                {
                    this.liveDirty = true;

                    if (value != watched.timeSpentActive)
                    {
                        this.lastEditAt = System.currentTimeMillis();
                    }
                }
            });
        }
        else
        {
            this.undoHandler = null;
        }

        this.openFilmMenu.setEnabled(data != null);
        this.layoutLock.setEnabled(data != null);
        this.openCameraEditor.setEnabled(data != null);
        this.openReplayEditor.setEnabled(data != null);
        this.openPovEditor.setEnabled(data != null);
        this.openWorldEditor.setEnabled(data != null);

        if (this.duplicateFilm != null)
        {
            this.duplicateFilm.setEnabled(data != null);
        }

        if (this.unpackTutorial != null)
        {
            boolean tutorial = data != null && TutorialFilms.isTutorial(data.getId());

            if (this.unpackTutorial.isVisible() != tutorial)
            {
                this.unpackTutorial.setVisible(tutorial);
                this.actions().sync();
            }
        }

        this.actionEditor.setClips(null);
        this.povActionEditor.setClips(null);
        this.runner.setWork(data == null ? null : data.camera);
        this.cameraEditor.setClips(data == null ? null : data.camera);
        this.replayEditor.setFilm(data);
        this.cameraEditor.pickClip(null);
        this.worldEditor.setTimeline(data == null ? null : data.worldTimeline);
        this.worldEditor.pickBlock(null);

        this.fillData();
        this.controller.createEntities();

        if (this.newFilm && data != null && data.camera != null && !data.camera.get().isEmpty())
        {
            Clip main = data.camera.get(0);

            this.cameraEditor.clips.setSelected(main);
            this.cameraEditor.pickClip(main);
        }

        this.entered = data != null;
        this.newFilm = false;

        if (data != null)
        {
            this.filmUserActivity.onFilmOpened();
            this.startSceneWarmUp();
        }
        else
        {
            this.filmUserActivity.reset();
            this.sceneWarmingUp = false;
        }

        this.updateTabVisibility();
    }

    public void startSceneWarmUp()
    {
        if (BBSModClient.getVideoRecorder().isRecording())
        {
            this.sceneWarmingUp = false;
            return;
        }

        this.sceneWarmingUp = true;
        this.sceneWarmUpStartTime = System.currentTimeMillis();

        if (this.data != null && this.data.camera != null)
        {
            for (Clip clip : this.data.camera.get())
            {
                if (clip instanceof AudioClip audioClip)
                {
                    Link link = audioClip.audio.get();
                    if (link != null)
                    {
                        BBSModClient.getSounds().preload(link);
                    }
                }
            }
        }
    }

    public boolean isSceneWarmingUp()
    {
        if (BBSModClient.getVideoRecorder().isRecording())
        {
            return false;
        }

        if (!this.sceneWarmingUp)
        {
            return false;
        }

        long elapsed = System.currentTimeMillis() - this.sceneWarmUpStartTime;
        if (elapsed > SCENE_WARMUP_TIMEOUT_MS)
        {
            this.sceneWarmingUp = false;
            return false;
        }

        if (this.data != null && this.data.camera != null)
        {
            boolean allLoaded = true;
            for (Clip clip : this.data.camera.get())
            {
                if (clip instanceof AudioClip audioClip)
                {
                    Link link = audioClip.audio.get();
                    if (link != null && !BBSModClient.getSounds().isBufferLoaded(link))
                    {
                        allLoaded = false;
                        break;
                    }
                }
            }

            if (allLoaded && elapsed >= 150L)
            {
                this.sceneWarmingUp = false;
                return false;
            }
        }
        else
        {
            this.sceneWarmingUp = false;
            return false;
        }

        return true;
    }

    public void undo()
    {
        this.flushUndo();

        if (this.data != null && this.undoHandler.getUndoManager().undo(this.data)) UIUtils.playClick();
    }

    public void redo()
    {
        this.flushUndo();

        if (this.data != null && this.undoHandler.getUndoManager().redo(this.data)) UIUtils.playClick();
    }

    public void flushUndo()
    {
        if (this.undoHandler != null)
        {
            this.undoHandler.submitUndo(true);
        }
    }

    public boolean isFlying()
    {
        return this.dashboard.orbitUI.canControl();
    }

    public void toggleFlight()
    {
        this.setFlight(!this.isFlying());
    }

    public void setFlight(boolean flight)
    {
        if (flight)
        {
            this.controller.stopGizmoInteraction();
        }

        boolean detach = flight && this.isRunning();

        {
            if (!flight)
            {
                this.persistFlightFov();
                if (this.undoHandler != null)
                {
                    this.undoHandler.getUndoManager().markLastUndoNoMerging();
                }
                else
                {
                    this.lastPosition.set(Position.ZERO);
                }
            }
            else
            {
                this.lastPosition.set(Position.ZERO);
                this.dashboard.orbit.apply(this.position);
            }

            this.runner.setManual(flight ? this.position : null);
            this.runner.setDetached(detach);
            this.dashboard.orbitUI.setControl(flight);
        }
    }

    private int sceneCameraMode = UIFilmController.CAMERA_MODE_ORBIT;

    public boolean isSceneCamera()
    {
        return this.controller.getPovMode() != UIFilmController.CAMERA_MODE_CAMERA;
    }

    public void toggleSceneCamera()
    {
        int mode = this.controller.getPovMode();

        if (mode == UIFilmController.CAMERA_MODE_CAMERA)
        {
            this.controller.setPov(this.sceneCameraMode);
            this.getContext().notifyInfo(UIKeys.FILM_SCENE_CAMERA_ON);
        }
        else
        {
            this.sceneCameraMode = mode;
            this.controller.setPov(UIFilmController.CAMERA_MODE_CAMERA);
            this.getContext().notifyInfo(UIKeys.FILM_SCENE_CAMERA_OFF);
        }

        UIUtils.playClick();
    }

    public void addCameraPose()
    {
        if (this.data == null || this.cameraEditor.getClip() == null)
        {
            this.getContext().notifyError(UIKeys.FILM_ADD_CAMERA_POSE_NO_CLIP);

            return;
        }

        Position pose = new Position(this.getCamera());

        if (this.undoHandler != null)
        {
            this.undoHandler.getUndoManager().markLastUndoNoMerging();
        }

        this.cameraEditor.editClip(pose);
        this.lastPosition.set(pose);
        this.getContext().notifySuccess(UIKeys.FILM_ADD_CAMERA_POSE_DONE);
        UIUtils.playClick();
    }

    private void persistFlightFov()
    {
        if (BBSSettings.fov != null)
        {
            BBSSettings.fov.set(this.position.angle.fov);
        }
    }

    public Vector2i getLoopingRange()
    {
        Clip clip = this.cameraEditor.getClip();

        int min = -1;
        int max = -1;

        if (clip != null)
        {
            min = clip.tick.get();
            max = min + clip.duration.get();
        }

        UIClips clips = this.cameraEditor.clips;

        if (clips.loopMin != clips.loopMax && clips.loopMin >= 0 && clips.loopMin < clips.loopMax)
        {
            min = clips.loopMin;
            max = clips.loopMax;
        }

        if (this.data != null && this.data.camera != null)
        {
            max = Math.min(max, this.data.camera.calculateDuration());
        }

        return new Vector2i(min, max);
    }

    public boolean pickDetailsBone(Form form, String bone)
    {
        return this.characterDetails != null && this.characterDetails.pickBone(form, bone);
    }

    @Override
    public void update()
    {
        if (this.getContext() != null && this.secretPlay.getParent() == null)
        {
            this.getContext().menu.getRoot().add(this.secretPlay);
        }

        if (this.rangeRecording != null)
        {
            this.rangeRecording.advance();
        }

        this.syncDetailsTool();
        this.characterDetails.commit();
        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();
        this.controller.update();
        this.updateRestartOnSeek();

        if (this.playerToCamera && this.data != null && !this.controller.isControlling())
        {
            this.teleportToCamera();
        }

        super.update();
    }

    @Override
    public void renderPanelBackground(UIContext context)
    {
        GuiState.restoreInMenu();

        super.renderPanelBackground(context);

        Framebuffer fb = BBSRendering.getFramebuffer();
        Texture texture = BBSRendering.getTexture();

        int textureId = -1;
        int texW = 0;
        int texH = 0;

        if (fb != null && fb.getColorAttachment() > 0)
        {
            textureId = fb.getColorAttachment();
            texW = fb.textureWidth;
            texH = fb.textureHeight;
        }
        else if (texture != null && texture.id > 0)
        {
            textureId = texture.id;
            texW = texture.width;
            texH = texture.height;
        }

        if (textureId > 0 && texW > 0 && texH > 0)
        {
            context.batcher.box(0, 0, context.menu.width, context.menu.height, Colors.A100);

            int w = context.menu.width;
            int h = context.menu.height;
            float aspect = BBSRendering.getVideoWidth() > 0 && BBSRendering.getVideoHeight() > 0
                ? BBSRendering.getVideoWidth() / (float) BBSRendering.getVideoHeight()
                : texW / (float) texH;
            Vector2i resize = Vectors.resize(aspect, w, h);
            Area area = new Area();

            area.setSize(resize.x, resize.y);
            area.setPos((w - area.w) / 2, (h - area.h) / 2);

            int fogColor = new Color(BBSRendering.getFogRed(), BBSRendering.getFogGreen(), BBSRendering.getFogBlue(), 1F).getARGBColor();
            context.batcher.box(area.x, area.y, area.ex(), area.ey(), fogColor);

            context.batcher.opaqueTexturedBox(textureId, Colors.WHITE, area.x, area.y, area.w, area.h, 0, texH, texW, 0, texW, texH);
        }

        this.updateLogic(context);
    }

    private void applyTimelineInset()
    {
        int inset = ClassicTheme.on() ? 0 : UITimelineHeader.HEIGHT;

        for (UIElement editor : new UIElement[] {this.cameraEditor, this.replayEditor, this.worldEditor})
        {
            editor.relative(this.main).y(inset).w(1F).h(1F, -inset);
        }

        this.main.resize();
    }

    private void syncClassicLayout()
    {
        boolean classic = ClassicTheme.on();

        if (classic != this.classicStripApplied)
        {
            this.applyClassicRightStrip(classic);
        }

        this.classicRightStrip.setVisible(classic && this.hasFilmInCurrentTab());

        if (classic == this.classicLayoutApplied)
        {
            this.openClassicDrawer(classic);

            return;
        }

        this.classicLayoutApplied = classic;
        this.classicDrawerPending = classic;
        this.applyTimelineInset();

        if (this.leftDrawerActive)
        {
            this.restoreLeftDrawerToLayout();
        }

        if (this.rightDrawerActive)
        {
            this.restoreRightDrawerToLayout();
        }

        this.dock.applyLayoutRoot(this.getCurrentFilmLayoutRoot());
        this.openClassicDrawer(classic);
    }

    private void openClassicDrawer(boolean classic)
    {
        if (!classic)
        {
            return;
        }

        if (this.classicDrawerPending)
        {
            this.classicDrawerPending = false;
            this.activateRightDrawer();
            this.rightDrawerPinned = true;
        }

        if (this.rightDrawerTabBtn != null)
        {
            this.rightDrawerTabBtn.setVisible(false);
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.syncClassicLayout();
        this.syncDetailsModes();

        if (this.lastTime == 0)
        {
            this.lastTime = System.currentTimeMillis();
        }

        long now = System.currentTimeMillis();
        long diff = now - this.lastTime;

        this.lastTime = now;

        this.syncStudioLocks();

        if (this.getData() != null)
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (this.filmUserActivity.shouldAccumulateActiveTime(mc, context, now))
            {
                this.timeSpentActiveAccumulator += diff;
            }

            if (this.timeSpentActiveAccumulator >= 1000)
            {
                long ticks = (long) (this.timeSpentActiveAccumulator / 50);

                this.getData().timeSpentActive.set(this.getData().timeSpentActive.get() + ticks);
                this.timeSpentActiveAccumulator -= ticks * 50;
            }
        }

        this.dashboard.orbitUI.setFreeLook(this.isFlying()
            && !this.controller.isControlling()
            && !UIOverlay.has(context));

        if (this.controller.isControlling() || this.dashboard.orbitUI.isFreeLook())
        {
            context.mouseX = context.mouseY = -1;
        }

        this.controller.orbit.update(context);

        if (this.undoHandler != null)
        {
            this.undoHandler.submitUndo();
        }

        if (this.queueExporter != null)
        {
            this.queueExporter.tick(context);
        }

        this.updateLogic(context);

        RenderSystem.disableScissor();
        GuiState.restoreInMenu();
        GuiState.resetMatrices(context.batcher.getContext().getMatrices());

        this.area.render(context.batcher, BBSSettings.baseSurface());

        if (this.editor.isVisible())
        {
            this.preview.area.render(context.batcher, Colors.A75);
        }

        BBSSettings.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = false;
        }

        this.renderTutorialRipples(context);
        this.renderPresence(context);

        if (this.entered)
        {
            ClientPlayerEntity player = MinecraftClient.getInstance().player;
            Vec3d pos = player.getPos();
            Vector3d cameraPos = this.camera.position;
            double distance = cameraPos.distance(pos.x, pos.y, pos.z);
            int value = MinecraftClient.getInstance().options.getViewDistance().getValue();

            if (distance > value * 12)
            {
                this.getContext().notifyError(UIKeys.FILM_TELEPORT_DESCRIPTION);
            }

            this.entered = false;
        }
    }

    private void updateLogic(UIContext context)
    {
        Clip clip = this.cameraEditor.getClip();

        if (BBSSettings.editorLoop.get() && this.isRunning())
        {
            Vector2i loop = this.getLoopingRange();
            int min = loop.x;
            int max = loop.y;
            int ticks = this.getCursor();

            if (!this.recorder.isRecording() && !this.controller.isRecording() && min >= 0 && max >= 0 && min < max && (ticks >= max - 1 || ticks < min))
            {
                this.setCursor(min);
            }
        }

        if (this.dashboard.orbitUI.canControl())
        {
            this.dashboard.orbit.apply(this.position);

            Position current = new Position(this.getCamera());
            boolean check = this.flightEditTime.check();

            if (!this.isRunning() && this.cameraEditor.getClip() != null && this.cameraEditor.isVisible() && this.controller.getPovMode() == UIFilmController.CAMERA_MODE_CAMERA)
            {
                if (!this.lastPosition.equals(current) && check)
                {
                    this.cameraEditor.editClip(current);
                }
            }

            if (check)
            {
                this.lastPosition.set(current);
            }
        }
        else
        {
            this.dashboard.orbit.setup(this.getCamera());
        }

        if (this.lastRunning && !this.isRunning())
        {
            this.lastRunning = this.runner.isRunning();

            if (BBSSettings.editorRewind.get())
            {
                this.setCursor(0);
                this.notifyServer(ActionState.RESTART);
            }
        }
    }

    @Override
    public void startRenderFrame(float tickDelta)
    {
        super.startRenderFrame(tickDelta);

        this.controller.startRenderFrame(tickDelta);
    }

    @Override
    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        if (!BBSRendering.isIrisShadowPass() && !mchorse.bbs_mod.forms.FormPortals.isPassActive() && mchorse.bbs_mod.ui.film.viewport.ViewportSet.tracksFocusedView())
        {
            this.lastProjection.set(RenderSystem.getProjectionMatrix());
            this.lastView.set(mchorse.bbs_mod.utils.WorldViewCompat.view(context));
        }

        this.controller.renderFrame(context);
    }

    public void notifyServer(ActionState state)
    {
        if (this.data == null || !ClientNetwork.isIsBBSModOnServer())
        {
            return;
        }

        String id = this.data.getId();
        int tick = this.getCursor();

        ClientNetwork.sendActionState(id, state, tick);
    }

    public Camera getCamera()
    {
        return this.camera;
    }

    public Camera getWorldCamera()
    {
        return BBSModClient.getCameraController().camera;
    }

    public CameraController getCameraController()
    {
        return BBSModClient.getCameraController();
    }

    @Override
    public int getCursor()
    {
        return this.runner.ticks;
    }

    @Override
    public void setCursor(int value)
    {
        this.setCursor((float) value);
    }

    @Override
    public float getCursor(float transition)
    {
        return this.runner.getCursor(transition);
    }

    @Override
    public void setCursor(float value)
    {
        int ticks = (int) Math.max(0F, value);
        boolean moved = ticks != this.runner.ticks;

        this.flightEditTime.mark();
        this.lastPosition.set(Position.ZERO);

        this.runner.setCursor(value);

        this.notifyServer(ActionState.SEEK);

        if (moved && BBSSettings.editorRestartOnSeek.get())
        {
            this.restartPending = true;
        }
    }

    private void addMarkerAtCursor()
    {
        if (this.data == null)
        {
            return;
        }

        int tick = this.getCursor();
        FilmMarker marker = this.data.markers.getAt(tick);

        if (marker == null)
        {
            this.data.markers.addMarker(tick);
        }
        else
        {
            this.cameraEditor.clips.editMarker(marker);
        }
    }

    public void restartActions()
    {
        this.restartPending = false;

        this.notifyServer(ActionState.RESTART);
        this.controller.createEntities();
    }

    private void updateRestartOnSeek()
    {
        int cursor = this.getCursor();
        boolean settled = cursor == this.lastRestartCursor;

        this.lastRestartCursor = cursor;

        if (!this.restartPending || !settled)
        {
            return;
        }

        if (!BBSSettings.editorRestartOnSeek.get() || !this.canRestartOnSeek())
        {
            this.restartPending = false;

            return;
        }

        this.restartActions();
    }

    private boolean canRestartOnSeek()
    {
        return this.data != null
            && !this.isRunning()
            && !this.controller.isRecording()
            && !this.controller.isControlling()
            && !this.recorder.isRecording()
            && !this.recorder.isExporting();
    }

    public boolean isRunning()
    {
        return this.runner.isRunning();
    }

    public void togglePlayback()
    {
        if (this.isSceneWarmingUp())
        {
            return;
        }

        this.setFlight(false);

        this.runner.toggle(this.getCursor());
        this.lastRunning = this.runner.isRunning();

        if (this.runner.isRunning())
        {
            this.cameraEditor.clips.getXAxis().shiftIntoMiddle(this.getCursor());

            if (this.replayEditor.keyframeEditor != null)
            {
                this.replayEditor.keyframeEditor.view.getXAxis().shiftIntoMiddle(this.getSceneWarp().sourceTime(this.getCursor()));
            }

            if (this.worldEditor != null)
            {
                this.worldEditor.timeline.getXAxis().shiftIntoMiddle(this.getCursor());
            }
        }
    }

    public void stopPlayback()
    {
        if (this.runner != null && this.runner.isRunning())
        {
            this.runner.setPlaying(false);
            this.lastRunning = false;
        }
    }

    public mchorse.bbs_mod.utils.clips.TimeWarpMap getSceneWarp()
    {
        return this.data == null || (this.controller != null && this.controller.isRecording()) ? mchorse.bbs_mod.utils.clips.TimeWarpMap.IDENTITY : this.data.camera.getTimeWarp();
    }

    public float getReplayCursor(float transition)
    {
        return this.getSceneWarp().sourceTime(this.getKeyframeCursor(transition));
    }

    public boolean isRecording()
    {
        return (this.recorder != null && this.recorder.isRecording())
            || (this.controller != null && this.controller.isRecording());
    }

    public boolean canUseKeybinds()
    {
        return !this.isFlying();
    }

    public boolean hasSelectedClip()
    {
        return (this.cameraEditor != null && this.cameraEditor.isVisible() && this.cameraEditor.getClip() != null)
            || (this.actionEditor != null && this.actionEditor.isVisible() && this.actionEditor.getClip() != null)
            || (this.povActionEditor != null && this.povActionEditor.isVisible() && this.povActionEditor.getClip() != null);
    }

    public void fillData()
    {
        this.cameraEditor.fillData();
        this.actionEditor.fillData();
        this.povActionEditor.fillData();

        if (this.worldEditor != null)
        {
            this.worldEditor.fillData();
        }

        if (this.replayEditor.keyframeEditor != null && this.replayEditor.keyframeEditor.editor != null)
        {
            this.replayEditor.keyframeEditor.editor.update();
        }
    }

    public void teleportToCamera()
    {
        Camera camera = this.getCamera();
        Vector3d cameraPos = camera.position;
        double x = cameraPos.x;
        double y = cameraPos.y;
        double z = cameraPos.z;

        PlayerUtils.teleport(x, y, z, MathUtils.toDeg(camera.rotation.y) - 180F, MathUtils.toDeg(camera.rotation.x));
    }

    public void setPlayerToCamera(boolean value)
    {
        this.playerToCamera = value;
        BBSSettings.editorPlayerFollowsCamera.set(value);
    }

    public boolean checkShowNoCamera()
    {
        boolean noCamera = this.getData().camera.calculateDuration() <= 0;

        if (noCamera)
        {
            UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(
                UIKeys.FILM_NO_CAMERA_TITLE,
                UIKeys.FILM_NO_CAMERA_DESCRIPTION
            ));
        }

        return noCamera;
    }

    public void updateActors(String filmId, Map<String, Integer> actors)
    {
        if (this.data != null && this.data.getId().equals(filmId))
        {
            this.controller.updateActors(actors);
        }
    }

    private long tutorialRebuiltAt;

    private final List<long[]> tutorialRipples = new ArrayList<>();

    private static final int RIPPLE_RINGS = 3;
    private static final long RIPPLE_GAP = 110L;
    private static final long RIPPLE_LIFE = 420L;

    private boolean refusesTutorialClick(UIContext context)
    {
        if (!this.isTutorial() || !this.area.isInside(context))
        {
            return false;
        }

        if (this.topBar.area.isInside(context) || this.actions().area.isInside(context))
        {
            return false;
        }

        if (context.mouseButton != 0)
        {
            return true;
        }

        if (this.preview != null && this.preview.icons != null && this.preview.icons.area.isInside(context)
            && (this.preview.recordReplay == null || !this.preview.recordReplay.area.isInside(context)))
        {
            return false;
        }

        UIClips clips = this.cameraEditor == null ? null : this.cameraEditor.clips;

        return !(clips != null && clips.isVisible() && clips.area.isInside(context)
            && context.mouseY < mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer.getRulerBottom(clips.area));
    }

    private void refuseTutorial(UIContext context)
    {
        UIUtils.playCriticalError();

        long now = System.currentTimeMillis();

        this.tutorialRipples.add(new long[] {context.mouseX, context.mouseY, now});

        if (this.tutorialRipples.size() > 8)
        {
            this.tutorialRipples.remove(0);
        }
    }

    private void renderTutorialRipples(UIContext context)
    {
        if (this.tutorialRipples.isEmpty())
        {
            return;
        }

        long now = System.currentTimeMillis();

        this.tutorialRipples.removeIf((ripple) -> now - ripple[2] > RIPPLE_GAP * (RIPPLE_RINGS - 1) + RIPPLE_LIFE);

        for (long[] ripple : this.tutorialRipples)
        {
            for (int ring = 0; ring < RIPPLE_RINGS; ring++)
            {
                long age = now - ripple[2] - ring * RIPPLE_GAP;

                if (age < 0 || age > RIPPLE_LIFE)
                {
                    continue;
                }

                float t = age / (float) RIPPLE_LIFE;
                float radius = 4F + t * 22F;
                int alpha = (int) ((1F - t) * 220F);
                int color = (alpha << 24) | 0xff4d4d;
                int segments = 28;

                for (int i = 0; i < segments; i++)
                {
                    double angle = Math.PI * 2D * i / segments;
                    float x = ripple[0] + (float) Math.cos(angle) * radius;
                    float y = ripple[1] + (float) Math.sin(angle) * radius;

                    context.batcher.box(x - 1F, y - 1F, x + 1F, y + 1F, color);
                }
            }
        }
    }

    @Override
    protected IUIElement childrenKeyPressed(UIContext context)
    {
        if (this.isTutorial() && context.getKeyAction() == mchorse.bbs_mod.ui.utils.keys.KeyAction.PRESSED && !this.allowsTutorialKey(context.getKeyCode()))
        {
            this.refuseTutorial(context);

            return this;
        }

        return super.childrenKeyPressed(context);
    }

    @Override
    protected IUIElement childrenTextInput(UIContext context)
    {
        return this.isTutorial() ? this : super.childrenTextInput(context);
    }

    private boolean allowsTutorialKey(int key)
    {
        return switch (key)
        {
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN,
                 GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_END, GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_D,
                 GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_E, GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT, GLFW.GLFW_KEY_LEFT_CONTROL,
                 GLFW.GLFW_KEY_RIGHT_CONTROL, GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT, GLFW.GLFW_KEY_TAB, GLFW.GLFW_KEY_F1 -> true;
            default -> false;
        };
    }

    private void onTutorialEdited(Film film)
    {
        if (film == null || film != this.data || !this.isTutorial())
        {
            return;
        }

        long now = System.currentTimeMillis();

        if (now - this.tutorialRebuiltAt < 1000L)
        {
            return;
        }

        this.tutorialRebuiltAt = now;

        String id = film.getId();

        MinecraftClient.getInstance().execute(() ->
        {
            if (this.data == film)
            {
                if (this.getContext() != null)
                {
                    this.refuseTutorial(this.getContext());
                }

                this.openTutorial(id, false);
            }
        });
    }

    @Override
    protected IUIElement childrenMouseClicked(UIContext context)
    {
        if (this.refusesTutorialClick(context))
        {
            this.refuseTutorial(context);

            return this;
        }

        if (context.mouseButton == 0)
        {
            if (this.leftDrawerOpen && !this.leftDrawerPinned && this.leftDrawerOverlay != null && this.leftDrawerTabBtn != null)
            {
                if (!this.leftDrawerOverlay.area.isInside(context) && !this.leftDrawerTabBtn.area.isInside(context))
                {
                    this.closeLeftDrawer();
                }
            }

            if (this.rightDrawerOpen && !this.rightDrawerPinned && this.rightDrawerOverlay != null && this.rightDrawerTabBtn != null)
            {
                if (!this.rightDrawerOverlay.area.isInside(context) && !this.rightDrawerTabBtn.area.isInside(context))
                {
                    this.closeRightDrawer();
                }
            }
        }

        return super.childrenMouseClicked(context);
    }

    @Override
    public boolean handleKeyPressed(UIContext context)
    {
        if (this.dashboard.orbitUI.isFreeLook() && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.setFlight(false);

            return true;
        }

        if (!context.isFocused())
        {
            if (this.handleTimelineInOutKeys(context))
            {
                return true;
            }
        }

        return this.controller.orbit.keyPressed(context, this.preview.area);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (!context.isFocused())
        {
            if (this.handleTimelineInOutKeys(context))
            {
                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    private boolean handleTimelineInOutKeys(UIContext context)
    {
        UIClips clips = this.cameraEditor != null ? this.cameraEditor.clips : null;
        if (clips != null)
        {
            int cursorTick = (int) Math.floor(this.getCursor());

            if (context.isPressed(GLFW.GLFW_KEY_I) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                clips.setInPoint(cursorTick);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_O) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                clips.setOutPoint(cursorTick);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_X) && Window.isAltPressed() && !Window.isCtrlPressed() && !Window.isShiftPressed())
            {
                clips.clearInOut();
                return true;
            }
        }

        return false;
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        this.showPanel(data.getInt("panel"));
        this.setCursor(data.getFloat("tick"));
        this.controller.createEntities();
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("panel", this.getPanelIndex());
        data.putFloat("tick", this.getCursor(0F));
    }

    public int findNextEditPoint(int tick)
    {
        TreeSet<Integer> points = new TreeSet<>();

        if (this.data != null)
        {
            if (this.data.camera != null)
            {
                for (Clip clip : this.data.camera.get())
                {
                    points.add(clip.tick.get());
                    points.add(clip.tick.get() + clip.duration.get());
                }
            }

            if (this.data.replays != null)
            {
                for (Replay replay : this.data.replays.getList())
                {
                    for (Clip clip : replay.actions.get())
                    {
                        points.add(clip.tick.get());
                        points.add(clip.tick.get() + clip.duration.get());
                    }
                }
            }

            if (this.data.worldTimeline != null)
            {
                for (WorldEventBlock block : this.data.worldTimeline.getBlocks())
                {
                    points.add(block.startTick);
                    points.add(block.getEndTick());
                }
            }
        }

        Integer higher = points.higher(tick);

        return higher != null ? higher : tick;
    }

    public int findPreviousEditPoint(int tick)
    {
        TreeSet<Integer> points = new TreeSet<>();
        points.add(0);

        if (this.data != null)
        {
            if (this.data.camera != null)
            {
                for (Clip clip : this.data.camera.get())
                {
                    points.add(clip.tick.get());
                    points.add(clip.tick.get() + clip.duration.get());
                }
            }

            if (this.data.replays != null)
            {
                for (Replay replay : this.data.replays.getList())
                {
                    for (Clip clip : replay.actions.get())
                    {
                        points.add(clip.tick.get());
                        points.add(clip.tick.get() + clip.duration.get());
                    }
                }
            }

            if (this.data.worldTimeline != null)
            {
                for (WorldEventBlock block : this.data.worldTimeline.getBlocks())
                {
                    points.add(block.startTick);
                    points.add(block.getEndTick());
                }
            }
        }

        Integer lower = points.lower(tick);

        return lower != null ? lower : 0;
    }

    @Override
    protected boolean canSave(UIContext context)
    {
        return !this.recorder.isRecording() && !this.isTutorial();
    }
}
