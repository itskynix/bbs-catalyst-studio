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
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.utils.IUIOrbitKeysHandler;
import mchorse.bbs.compat.mtr.MtrCompatHelper;
import mchorse.bbs_mod.film.world.WorldEventBlock;
import mchorse.bbs_mod.ui.film.audio.UIAudioRecorder;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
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
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout.UIDockSlot;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.network.StudioLocks;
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
    public UIDockLayout dock;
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

    /** "Unpack Film": shown on the right of the top bar while a tutorial film is open, see {@link #openTutorial}. */
    public UIIcon unpackTutorial;

    /** The block each tutorial film was first laid out around this session, so reopening it gives the same film. */
    private static final java.util.Map<String, net.minecraft.util.math.BlockPos> TUTORIAL_ORIGINS = new java.util.HashMap<>();

    /* Main editors */
    public UIClipsPanel cameraEditor;
    public UIReplaysEditor replayEditor;
    public UIClipsPanel actionEditor;
    /** The overlay clips of the picked replay's point of view, on the POV timeline. */
    public UIClipsPanel povActionEditor;
    public UIWorldTimelinePanel worldEditor;

    /* Icon bar buttons */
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

    /* Entity control */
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
    /* Vertical timeline scrolls per film id, so switching film tabs restores where each one was left */
    private final ScrollMemory<String> cameraScrolls = new ScrollMemory<>();
    private final ScrollMemory<String> actionScrolls = new ScrollMemory<>();
    private final ScrollMemory<String> replayScrolls = new ScrollMemory<>();
    private final ScrollMemory<String> worldScrolls = new ScrollMemory<>();

    private FilmQueueExporter queueExporter;

    /* Docking: panel ids arranged by the dock layout */
    private static final String PANEL_MAIN_ID = "main";
    private static final String PANEL_PREVIEW_ID = "preview";
    private static final String PANEL_EDIT_AREA_ID = "editArea";
    private static final String PANEL_REPLAYS_LIST_ID = "replaysList";
    private static final String PANEL_REPLAY_PROPS_ID = "replayProps";
    private UIElement selectedMainEditorPanel;

    /**
     * Initialize the camera editor with a camera profile.
     */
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

        /* Editors */
        this.cameraEditor = new UIClipsPanel(this, BBSMod.getFactoryCameraClips()).target(this.editArea);
        this.cameraEditor.full(this.main);

        this.cameraEditor.clips.context((menu) ->
        {
            UIAudioRecorder.addOption(this, menu);
        });

        this.replayEditor = new UIReplaysEditor(this);
        this.replayEditor.full(this.main).setVisible(false);
        this.actionEditor = new UIClipsPanel(this, BBSMod.getFactoryActionClips()).target(this.editArea);
        this.actionEditor.setVisible(false);
        this.replayEditor.attachActionTimeline(this.actionEditor);
        this.povActionEditor = new UIClipsPanel(this, BBSMod.getFactoryPovActionClips()).target(this.editArea);
        this.povActionEditor.setVisible(false);
        this.replayEditor.attachPovActionTimeline(this.povActionEditor);

        this.worldEditor = new UIWorldTimelinePanel(this).target(this.editArea);
        this.worldEditor.full(this.main).setVisible(false);

        this.selectedMainEditorPanel = this.cameraEditor;

        /* Not MORE: that icon is the film list now, and the menu beside it must not read the same */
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
        this.openPovEditor = new UIIcon(Icons.USER, (b) -> this.openPovEditor());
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

        /* What the tour of this editor points at. The three editor buttons (camera, character, POV) are one place: they
         * only mean something as a pair. */
        TourAnchors.register("film.preview", () -> this.preview);
        TourAnchors.register("film.editors", () -> this.openCameraEditor, () -> this.openReplayEditor, () -> this.openPovEditor);
        TourAnchors.register("film.timeline", () -> this.main);
        TourAnchors.register("film.properties", () -> this.editArea);
        TourAnchors.register("film.export", () -> this.preview.recordVideo);

        /* The right of the top bar keeps the core actions only: the editors (camera, replay, and the
         * point of view one the POV integration adds), and saving. The layout lock, the data
         * manager and what the film menu held live in the menu bar at the top left. */
        this.actions()
            .editor(this.openCameraEditor, this.cameraEditor::isVisible)
            .editor(this.openReplayEditor, () -> this.replayEditor.isVisible() && !this.replayEditor.isPovMode())
            .editor(this.openPovEditor, () -> this.replayEditor.isVisible() && this.replayEditor.isPovMode());

        if (MtrCompatHelper.isMtrLoaded())
        {
            this.actions().editor(this.openWorldEditor, this.worldEditor::isVisible);
        }

        this.unpackTutorial = new UIIcon(Icons.UNLOCKED, (b) -> this.confirmUnpackTutorial());
        this.unpackTutorial.tooltip(UIKeys.FILM_TUTORIAL_UNPACK_TOOLTIP);
        this.unpackTutorial.setVisible(false);
        this.actions().action(this.unpackTutorial);
        mchorse.bbs_mod.api.client.events.FilmEditEvents.CHANGED.register((film, values, cause) -> this.onTutorialEdited(film));

        this.openOverlay.setVisible(false);
        this.actions().sync();

        /* Setup elements */

        this.main.add(this.cameraEditor, this.replayEditor, this.worldEditor);
        this.add(this.controller);
        this.overlay.namesList.setFileIcon(Icons.FILM);

        /* Register keybinds */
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

        /* Dockable layout, shared with the particle editor. The menus live in the dashboard's menu bar. */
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
        this.dock.addPanel(PANEL_REPLAY_PROPS_ID, this.replayEditor.replayProperties, Icons.PROPERTIES, UIKeys.FILM_PANELS_REPLAY_PROPS);
        this.dock.mount();

        this.setupDrawers();
        this.editor.add(this.dock, this.leftDrawerTabBtn, this.rightDrawerTabBtn, this.leftDrawerOverlay, this.rightDrawerOverlay);

        this.fill(null);

        this.flightEditTime.mark();

        this.panels.add(this.cameraEditor);
        this.panels.add(this.replayEditor);

        if (MtrCompatHelper.isMtrLoaded())
        {
            this.panels.add(this.worldEditor);
        }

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

        /* Only while the editor is on screen and holding the custom size (enterEditing turns it on,
         * leaveEditing off). isVisible() alone stays true for a panel the dashboard has taken off
         * screen, and turning the custom size on from there - a preview setting changed in the
         * settings window over another panel - makes the world render at that size and get drawn
         * over the whole window, interface and all, since no film panel is showing to hold it. */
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
        this.onClose(this::leaveScreen);
        /* Out of the editor: the server lets go of what this player was working on */
        this.onClose(() -> StudioLocks.sendEditing("", -1));
        /* The green screen is the editor's: the world comes back as the editor is left */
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
        /* The card's own name with the hub suffix, so the tab follows the language and the rename to Film Studio */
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

    /** Runs after every dock layout pass; the dock owns panel visibility, this owns what's inside them. */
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
        boolean visible = hasFilm && (mainActive || editAreaActive);
        boolean cameraVisible = visible && selected == this.cameraEditor;
        boolean replayVisible = visible && selected == this.replayEditor;
        boolean worldVisible = visible && selected == this.worldEditor && MtrCompatHelper.isMtrLoaded();

        this.cameraEditor.setVisible(cameraVisible);
        this.replayEditor.setVisible(replayVisible);
        this.worldEditor.setVisible(worldVisible);

        this.cameraEditor.setTimelineVisible(mainActive && cameraVisible);
        this.cameraEditor.setPropertiesVisible(editAreaActive && cameraVisible);

        /* The recording editor toggles internally between its keyframe and action
         * timelines; both share main (timeline) and editArea (parameters). */
        this.replayEditor.setTimelineVisible(mainActive && replayVisible);
        this.replayEditor.setPropertiesVisible(editAreaActive && replayVisible);

        this.worldEditor.setTimelineVisible(mainActive && worldVisible);
        this.worldEditor.setPropertiesVisible(editAreaActive && worldVisible);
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

    /**
     * Whether the replay editor is the chosen main editor, as opposed to the camera one.
     * Deliberately not {@code replayEditor.isVisible()}: that also goes false when both
     * dock panels are collapsed for a full-screen preview, which is precisely when
     * dragging an actor around in the viewport is most useful.
     */
    public boolean isReplayEditorSelected()
    {
        return this.selectedMainEditorPanel == this.replayEditor;
    }

    /** Which editor's own layout id the current view corresponds to. */
    private String currentEditorLayoutId()
    {
        return this.selectedMainEditorPanel == this.replayEditor
            ? ValueEditorLayout.FILM_REPLAY
            : ValueEditorLayout.FILM_CAMERA;
    }

    /** Bound editors read and write their own tree; the rest share one. */
    private String currentLayoutId()
    {
        String id = this.currentEditorLayoutId();

        return this.getFilmLayoutSettings().isBound(id) ? id : ValueEditorLayout.FILM;
    }

    private EditorLayoutNode getCurrentFilmLayoutRoot()
    {
        return this.getFilmLayoutSettings().getLayout(this.currentLayoutId(), EditorLayoutNode::defaultFilmLayout);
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

        /* Binding starts from whatever is on screen rather than from the default. */
        layout.setBound(id, !layout.isBound(id), this.getCurrentFilmLayoutRoot());
        this.dock.refresh();
    }

    /**
     * Which layout tree the dock reads and writes. The camera and recording editors can each be
     * bound to their own tree, so the source resolves per call rather than being swapped out.
     */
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
                return EditorLayoutNode.defaultFilmLayout();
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

    /** A layout preset from outside the preset menu — the welcome screen offers the shipped ones. */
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

    /**
     * Preferred placement for the recording panels when an older layout, saved before they existed,
     * is loaded: the replay list under the edit area, its properties to the right of the list.
     */
    private EditorLayoutNode ensureFilmLayoutPanels(EditorLayoutNode root)
    {
        HashSet<String> ids = new HashSet<>();
        EditorLayoutNode.collectPanelIds(root, ids);

        boolean hasList = ids.contains(PANEL_REPLAYS_LIST_ID);
        boolean hasProps = ids.contains(PANEL_REPLAY_PROPS_ID);

        boolean listHidden = this.dock != null && this.dock.isPanelHidden(PANEL_REPLAYS_LIST_ID);
        boolean propsHidden = this.dock != null && this.dock.isPanelHidden(PANEL_REPLAY_PROPS_ID);

        /* If hidden or already present in tree, do not force/re-dock */
        if ((hasList || listHidden) && (hasProps || propsHidden))
        {
            return root;
        }

        EditorLayoutNode out = root;

        /* If neither is present and neither is hidden, re-dock the entire left column on the LEFT */
        if (!hasList && !listHidden && !hasProps && !propsHidden)
        {
            EditorLayoutNode leftCol = new EditorLayoutNode.SplitterNode(
                true,
                0.28479657F,
                new EditorLayoutNode.PanelNode(PANEL_REPLAY_PROPS_ID),
                new EditorLayoutNode.PanelNode(PANEL_REPLAYS_LIST_ID)
            );

            return new EditorLayoutNode.SplitterNode(false, 0.25F, leftCol, out);
        }

        if (!hasList && !listHidden)
        {
            if (hasProps)
            {
                out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_REPLAY_PROPS_ID, PANEL_REPLAYS_LIST_ID, EditorLayoutNode.EDGE_BOTTOM);
            }
            else
            {
                out = EditorLayoutNode.copyWithInsertSplitAtRoot(out, PANEL_REPLAYS_LIST_ID, EditorLayoutNode.EDGE_LEFT, 0.25F);
            }
        }

        if (!hasProps && !propsHidden)
        {
            if (hasList)
            {
                out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_REPLAYS_LIST_ID, PANEL_REPLAY_PROPS_ID, EditorLayoutNode.EDGE_TOP);
            }
            else
            {
                out = EditorLayoutNode.copyWithInsertSplitAtRoot(out, PANEL_REPLAY_PROPS_ID, EditorLayoutNode.EDGE_LEFT, 0.25F);
            }
        }

        return out;
    }

    /* UE5-style top menu bar */

    public static final List<String> LEFT_PANEL_IDS = List.of(PANEL_REPLAYS_LIST_ID, PANEL_REPLAY_PROPS_ID);

    public boolean isLeftPanelVisible()
    {
        return !this.dock.isPanelHidden(PANEL_REPLAYS_LIST_ID) || !this.dock.isPanelHidden(PANEL_REPLAY_PROPS_ID) || this.leftDrawerActive;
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

    /** The menu bar's Window and Layout menu: the side panels, the presets, binding, reset, the lock and hidden panels. */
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

    /* Tutorial films */

    /** Whether the open film is one of the mod's tutorial films, which is never written anywhere. */
    public boolean isTutorial()
    {
        return this.data != null && TutorialFilms.isTutorial(this.data.getId());
    }

    /**
     * Opens a tutorial film read only: built around the block the player stands on the first time
     * it is opened this session, then the same film every time after. It plays, scrubs and can be
     * looked through like any film; nothing about it is saved, synced or put in the recent list.
     */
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

    /**
     * The ground a tutorial's actors are stood on, for Process Replays' Fit to Ground: the first
     * block met going down from a little above where the film was opened, so a roof or a tree top
     * high above the spot is not taken for it; NaN, leaving the actor as it is, when there is none
     * within reach.
     */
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
        /* A tab left on a tutorial: built again here, there is no file to ask for */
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

    /**
     * "Unpack Film": the open tutorial becomes an ordinary film of the author's, a copy of every
     * value it holds (replays, keyframes, forms with their physics, camera, effects and action
     * clips) under a free name next to their other films. The tutorial itself is untouched and
     * stays in the list.
     */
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
        /* The editors of the film and the assistant, the same switches as the icons at the right of the bar */
        menu.action(Icons.CAMERA, UIKeys.MENU_TOOLS_CAMERA_EDITOR, this.cameraEditor.isVisible(), () -> this.openCameraEditor.clickItself());
        menu.action(Icons.EDITOR, UIKeys.MENU_TOOLS_REPLAY_EDITOR, this.replayEditor.isVisible() && !this.replayEditor.isPovMode(), () -> this.openReplayEditor.clickItself());
        menu.action(Icons.VIDEO_CAMERA, UIKeys.MENU_TOOLS_POV_EDITOR, this.replayEditor.isVisible() && this.replayEditor.isPovMode(), () -> this.openPovEditor.clickItself());

        if (MtrCompatHelper.isMtrLoaded())
        {
            menu.action(Icons.BLOCK, UIKeys.MENU_TOOLS_WORLD_EDITOR, this.worldEditor.isVisible(), () -> this.openWorldEditor.clickItself());
        }

        menu.action(Icons.CAMERA, UIKeys.FILM_SCREENSHOT, () -> this.preview.takeScreenshot());
        menu.action(Icons.REFRESH, UIKeys.FILM_RESET_REPLAYS, this.recorder.resetReplays, () -> this.recorder.resetReplays = !this.recorder.resetReplays);
        menu.action(Icons.FILM, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEOS, () -> this.recorder.openMovies());
    }

    @Override
    public void fillFileMenu(ContextMenuManager menu)
    {
        super.fillFileMenu(menu);

        menu.action(this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK, this::toggleLayoutLock);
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
    }

    /* Left Drawer Methods */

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
            UIDockSlot propsSlot = this.dock.getSlot(PANEL_REPLAY_PROPS_ID);
            UIDockSlot listSlot = this.dock.getSlot(PANEL_REPLAYS_LIST_ID);

            if (propsSlot != null)
            {
                propsSlot.remove(this.replayEditor.replayProperties);
            }
            if (listSlot != null)
            {
                listSlot.remove(this.replayEditor.replaysList);
            }

            this.replayEditor.replayProperties.relative(content).x(0).y(0).w(1F).h(140);
            this.replayEditor.replaysList.relative(content).x(0).y(140).w(1F).h(1F, -140);

            this.replayEditor.replayProperties.setVisible(true);
            this.replayEditor.replaysList.setVisible(true);

            content.add(this.replayEditor.replayProperties, this.replayEditor.replaysList);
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
            content.remove(this.replayEditor.replayProperties);
            content.remove(this.replayEditor.replaysList);
        }

        UIDockSlot propsSlot = this.dock.getSlot(PANEL_REPLAY_PROPS_ID);
        UIDockSlot listSlot = this.dock.getSlot(PANEL_REPLAYS_LIST_ID);

        if (propsSlot != null)
        {
            int inset = propsSlot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            propsSlot.add(this.replayEditor.replayProperties);
            this.replayEditor.replayProperties.relative(propsSlot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }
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
            content.remove(this.replayEditor.replayProperties);
            content.remove(this.replayEditor.replaysList);
        }

        UIDockSlot propsSlot = this.dock.getSlot(PANEL_REPLAY_PROPS_ID);
        UIDockSlot listSlot = this.dock.getSlot(PANEL_REPLAYS_LIST_ID);

        if (propsSlot != null)
        {
            int inset = propsSlot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            propsSlot.add(this.replayEditor.replayProperties);
            this.replayEditor.replayProperties.relative(propsSlot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }
        if (listSlot != null)
        {
            int inset = listSlot.dragHandle.isVisible() ? UIDockLayout.TAB_HEADER_HEIGHT_PX : 0;
            listSlot.add(this.replayEditor.replaysList);
            this.replayEditor.replaysList.relative(listSlot).x(0F).y(0F, inset).w(1F).h(1F, -inset);
        }

        this.dock.hidePanels(LEFT_PANEL_IDS);
    }

    /* Right Drawer Methods */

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

        /* The slide in from its edge and back out (the interface animation settings time it); null
         * while it sits in place */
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
                    this.area.x = this.getParent().area.ex() - targetW;
                }
            }
        }

        /** Slides in from its edge (turning a slide out around), or simply is there with the animations off. */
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

        /**
         * Slides back out and hides itself at the end; hidden at once with the animations off. A
         * drawer the restore or close-for-good paths hide right away simply stops sliding.
         */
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
            /* On its way out it is no longer there for the mouse */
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
                /* Off by its own width plus its gap to its edge at 0, in place at 1 */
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

            /* Through the context, so the scissors inside and the mouse move along with the drawing */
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
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xF5181818);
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

    /* Multiplayer studio */

    /** The index of the replay picked in the replay editor, -1 for none. */
    public int getSelectedReplayIndex()
    {
        if (this.data == null || this.replayEditor == null)
        {
            return -1;
        }

        return this.data.replays.getList().indexOf(this.replayEditor.getReplay());
    }

    /* The replays the open film had when last looked at (by identity), to notice one added,
     * removed, duplicated or moved here, and the film they belong to */
    private final List<Replay> knownReplays = new ArrayList<>();
    private Film knownReplaysFilm;

    /** Whether the changes here go out to the other players: a shared world, a BBS server, the right to write. */
    private boolean isSyncingReplays()
    {
        return this.data != null && StudioLocks.isShared() && ClientNetwork.isIsBBSModOnServer() && StudioLocks.canWrite();
    }

    /** Send a replay (index) or the whole list (-1) to the server, which writes it and passes it on. */
    public void sendReplaySync(int index)
    {
        if (!this.isSyncingReplays() || this.isTutorial())
        {
            return;
        }

        List<Replay> replays = this.data.replays.getList();

        if (index < 0)
        {
            ClientNetwork.sendReplaySync(this.data.getId(), -1, this.data.replays.toData());
            this.rememberReplays();
        }
        else if (index < replays.size())
        {
            ClientNetwork.sendReplaySync(this.data.getId(), index, replays.get(index).toData());
        }
    }

    private void rememberReplays()
    {
        this.knownReplays.clear();
        this.knownReplaysFilm = this.data;

        if (this.data != null)
        {
            this.knownReplays.addAll(this.data.replays.getList());
        }
    }

    /** Once a frame: a replay added, removed, duplicated or reordered here goes out as the whole list. */
    private void watchReplayList()
    {
        if (this.data != this.knownReplaysFilm)
        {
            this.rememberReplays();

            return;
        }

        if (this.data == null)
        {
            return;
        }

        List<Replay> now = this.data.replays.getList();
        boolean same = now.size() == this.knownReplays.size();

        for (int i = 0; same && i < now.size(); i++)
        {
            same = now.get(i) == this.knownReplays.get(i);
        }

        if (!same)
        {
            this.rememberReplays();
            this.sendReplaySync(-1);
        }
    }

    /**
     * Another player's change to a replay (index) or to the list of replays (-1) of the film open
     * here: taken in at once, and the replay list, the actors and the timeline built again - the
     * same replay stays picked where it still exists.
     */
    public void receiveReplaySync(String filmId, int index, BaseType data)
    {
        if (this.data == null || data == null || !this.data.getId().equals(filmId))
        {
            return;
        }

        int picked = this.getSelectedReplayIndex();
        List<Replay> replays = this.data.replays.getList();

        if (index < 0)
        {
            if (!data.isList())
            {
                return;
            }

            this.data.replays.fromData(data);
        }
        else
        {
            if (!data.isMap() || index >= replays.size())
            {
                return;
            }

            replays.get(index).fromData(data);
        }

        /* Taken in from outside: not a change of this player's to send back */
        this.rememberReplays();

        replays = this.data.replays.getList();

        if (this.replayEditor.replaysList != null && this.replayEditor.replaysList.replays != null)
        {
            this.replayEditor.replaysList.replays.refreshReplayList();
        }

        this.controller.createEntities();
        this.replayEditor.setReplay(picked >= 0 && picked < replays.size() ? replays.get(picked) : null, false, UIReplaysEditor.OrbitReaction.KEEP);
    }

    /** Another player who has this film open for editing (its saves are theirs), or null. */
    public StudioLocks.Entry getFilmLock()
    {
        return this.data == null ? null : StudioLocks.filmHolder(this.data.getId());
    }

    /** Another player recording the picked replay live: it is read only here meanwhile. */
    public StudioLocks.Entry getSelectedReplayRecording()
    {
        int index = this.getSelectedReplayIndex();

        return index < 0 ? null : StudioLocks.recordingOf(this.data.getId(), index);
    }

    /**
     * Once a frame: tell the server what is being worked on (it only goes out when it changes),
     * and put the editor in step with what other players hold - saving off for a film someone
     * else has open, the picked replay's editors off while someone else records it.
     */
    private void syncStudioLocks()
    {
        StudioLocks.sendEditing(this.data == null ? "" : this.data.getId(), this.getSelectedReplayIndex());

        if (StudioLocks.isShared())
        {
            this.watchReplayList();
        }

        boolean filmLocked = this.isFilmReadOnly();
        boolean replayLocked = this.getSelectedReplayRecording() != null;

        /* Only on a change: what else turns these on and off is left alone the rest of the time */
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
        }
    }

    /* What syncStudioLocks last put on the editor */
    private boolean studioFilmLocked;
    private boolean studioReplayLocked;
    private UIElement studioLockedEditor;

    /** Nothing here may be written: another player has the film open, or the server lets this player only look. */
    public boolean isFilmReadOnly()
    {
        return this.isTutorial() || this.getFilmLock() != null || (this.data != null && !StudioLocks.canWrite());
    }

    @Override
    public void save()
    {
        /* Another player has this film open (it would be written over their work), or there is no permission */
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

    /** The menu bar's Edit menu: history and the operations on the whole film. Needs a film. */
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

        /* The film's own physics settings: gravity, speed, precision and how much of the world takes part */
        if (mchorse.bbs_mod.physics.BBSPhysics.integrated())
        {
            Film film = this.data;

            menu.action(Icons.PHYSICS, mchorse.bbs_mod.physics.client.forms.PhysicsKeys.FILM_PHYSICS, () ->
                UIOverlay.addOverlay(this.getContext(), new mchorse.bbs_mod.physics.client.scene.UIFilmPhysicsOverlayPanel(film)));

            /* The hand tools in the preview, and the same two as items for the world */
            mchorse.bbs_mod.physics.PhysicsToolController.Tool picked = mchorse.bbs_mod.physics.PhysicsToolController.picked();

            menu.action(picked == mchorse.bbs_mod.physics.PhysicsToolController.Tool.PHYSICS ? Icons.CHECKMARK : Icons.MAGNET, UIKeys.FILM_PHYSICS_TOOL_PHYSICS,
                () -> mchorse.bbs_mod.physics.PhysicsToolController.pick(mchorse.bbs_mod.physics.PhysicsToolController.Tool.PHYSICS));
            menu.action(picked == mchorse.bbs_mod.physics.PhysicsToolController.Tool.GRAVITY ? Icons.CHECKMARK : Icons.SHARD, UIKeys.FILM_PHYSICS_TOOL_GRAVITY,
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

    /**
     * Relative move that snaps the scene's first position keyframe onto the
     * player's current position ({@code round} optionally snaps the player's
     * position to whole coordinates) — offered through the move overlay's menu.
     */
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

    /**
     * Builds a queue exporter from all currently-open film tabs and starts it.
     * If a single-film export is already in progress, or no tabs hold a film,
     * the call is a no-op and notifies the user.
     */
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

    /**
     * Invoked by {@link FilmQueueExporter} once it has fully shut down.
     * Guarded so a stale exporter cannot clear a newer one.
     */
    public void clearQueueExporter(FilmQueueExporter exporter)
    {
        if (this.queueExporter == exporter)
        {
            this.queueExporter = null;
        }
    }

    /**
     * Sets BBS fake window size to export resolution (from video settings).
     * Use when starting record, or when entering F1 fullscreen in film panel.
     */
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

    /**
     * Restores BBS fake window size to the preview block size. Call after recording
     * ends so the preview is no longer at export resolution.
     */
    public void restorePreviewSize()
    {
        this.applyPreviewSizeToBBS();
    }

    /**
     * Applies the preview or export size to BBSRendering. When the camera editor is
     * visible, uses export resolution so the preview matches export proportions.
     * Otherwise uses the UI preview area size. Called when the user finishes resizing
     * the preview, when the panel is laid out, and when switching to/from camera editor.
     */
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

    /**
     * Camera -> replay -> point of view (the replay editor on its POV timeline) -> world (when MTR
     * is loaded) -> camera. The POV editor shares the replay panel, so it is its own step here.
     */
    private void cycleEditors()
    {
        UIElement current = this.panels.get(Math.max(0, this.getPanelIndex()));

        /* Replay -> POV; when no replay has a point of view the step is skipped without a complaint */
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

    /** The replay editor on its POV timeline: the picked replay's, or the first one with a point of view. */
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

        /* Switching editors switches the layout tree too when each one is bound to its own. */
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

        /* Scroll size depends on the freshly loaded clips, so recompute it before clamping the restored scroll. */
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

        crudPanel.icons.add(this.duplicateFilm);

        return crudPanel;
    }

    private void dupeData(String name)
    {
        /* A tutorial is copied only through Unpack Film, which asks first */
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

    /**
     * Runs for every panel the dashboard owns, not just the one being looked at - so nothing here may
     * touch the world. Playback is started from {@link #enterEditing()} instead: a film left open in
     * this panel used to be replayed into the world the moment any BBS screen was opened, damage
     * control and all, while the user was in the model editor.
     */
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

        if (film != null && film.getId().equals(filmId) && CollectionUtils.inRange(film.replays.getList(), replayId))
        {
            BaseValue.edit(film.replays.getList().get(replayId), IValueListener.FLAG_UNMERGEABLE, (replay) ->
            {
                Clips newClips = new Clips("", BBSMod.getFactoryActionClips());

                newClips.fromData(clips);
                replay.actions.copyOver(newClips, tick);
            });

            /* The actions of the take arrive after its keyframes: the replay goes out again whole */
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

            /* Every track of the take, to the server and the others */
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
            });
        }

        if (this.worldEditor != null)
        {
            this.worldEditor.fillData();
        }

        this.applyRecordedMobs(recorder, film);

        /* The take, to the server and the other players' open films */
        this.sendReplaySync(replayId);
    }

    /**
     * Turn every mob captured during recording into its own replay (with a mob form
     * and the recorded position/rotation keyframes), then refresh the replay list.
     */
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
        /* This also fires while the dashboard is being lazily constructed (the
         * teleport/record keybinds create it on first use), at which point there's no
         * context and the editor isn't actually shown. Running the side effects below
         * there leaks editor state into the plain world — most importantly it adds the
         * film camera controller (runner) to the GLOBAL camera controller, which then
         * hijacks the world view and is never removed (the screen is never closed),
         * freezing the screen until another BBS screen resets the camera controller.
         * So only do this once the panel is genuinely on screen. */
        if (this.getContext() == null)
        {
            return;
        }

        /* The editor renders the film itself again, so the frame it left standing in the world when
         * it last closed (see freezeFrame) has to go, or it would double every replay. */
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

        /* The server drives the film - actors, actions, damage control - only while the editor is the
         * panel on screen, so this is where playback is picked up and disappear() is where it is let go. */
        this.notifyServer(ActionState.RESTART);
    }

    private long lastThumbnailCaptureTime;

    /**
     * Automatically capture current viewport/FBO frame and save as a compact PNG thumbnail
     * for the film hub project selector cards.
     */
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
                    /* Silent ignore thumbnail write exceptions */
                }
            }, "BBS-Film-Thumbnail-Saver");

            thread.setDaemon(true);
            thread.start();
        }
        catch (Throwable t)
        {
            /* Silent ignore GL read errors */
        }
    }

    @Override
    public void forceSave()
    {
        /* A tutorial is read only, whichever way a save is asked for */
        if (this.isTutorial())
        {
            return;
        }

        super.forceSave();
        this.captureFilmThumbnail();
    }

    /**
     * Leaving the screen. The world effects are not undone here: an editor that was on screen has
     * already been through {@link #leaveEditing()} by the time this runs (see
     * {@code UIDashboardPanels.close}), and one that was not never put them up.
     */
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

    /**
     * Opt-in: instead of vanishing with the editor, the tick that was on screen stays in the world,
     * handed over to a controller that keeps rendering it (see {@link FrozenFilmController}).
     *
     * <p>Only when the film editor is the panel being looked at &mdash; {@link #leaveScreen()} runs
     * for every panel the dashboard owns, so a film nobody had open must not pop into the world on
     * the way out of, say, the model editor. For the same reason a frame frozen on an earlier exit
     * is left alone there: it is taken down when the editor genuinely comes back (see
     * {@link #enterEditing()}).
     */
    private void freezeFrame()
    {
        /* No world to leave the frame in: the editor's screen is also torn down on disconnect, and
         * the replay entities the frozen controller builds would have nowhere to live. */
        if (this.data == null || MinecraftClient.getInstance().world == null || this.dashboard.getPanels().panel != this)
        {
            return;
        }

        if (BBSSettings.editorKeepFrameOnExit.get())
        {
            /* "Freeze when paused" ruled the forms on a stopped timeline while the editor was open,
             * so it rules them once the frame is left behind too — isPaused() is that toggle off. */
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
        }
        else
        {
            this.undoHandler = null;
        }

        /* Everything left in the film menu needs an open film, and so does the layout it locks */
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

    /**
     * Put a recording that is still being collected into the history before the history is walked
     * or shown — a take in flight is one entry, but it is not in the list until it is sealed.
     */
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

    /**
     * Set flight mode
     */
    public void setFlight(boolean flight)
    {
        if (flight)
        {
            this.controller.stopGizmoInteraction();
        }

        /* Flying while the film plays detaches the camera from the clips instead of freezing time;
         * leaving flight (or opening a camera editor) locks it back onto the active clip. */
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

    /** The scene camera mode the 0 key goes back to: orbit until another one was used. */
    private int sceneCameraMode = UIFilmController.CAMERA_MODE_ORBIT;

    /** Whether the preview shows a scene camera of the editor's own rather than the render camera. */
    public boolean isSceneCamera()
    {
        return this.controller.getPovMode() != UIFilmController.CAMERA_MODE_CAMERA;
    }

    /**
     * Switches the preview between the render camera (the camera clips, what is exported) and the
     * editor's scene camera. The scene camera keeps where it was left - the orbit holds its own pivot,
     * distance and angles - and flying or turning it never writes into the camera clips.
     */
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

    /**
     * Keys what the preview looks through right now - position, yaw, pitch, roll and FOV - into the
     * selected camera clip at the playhead, the same way flying the render camera does, but once
     * and on request: the way to take a framing found with the scene camera into the render.
     */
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

    @Override
    public void update()
    {
        if (this.getContext() != null && this.secretPlay.getParent() == null)
        {
            this.getContext().menu.getRoot().add(this.secretPlay);
        }

        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();
        this.controller.update();
        this.updateRestartOnSeek();

        if (this.playerToCamera && this.data != null && !this.controller.isControlling())
        {
            this.teleportToCamera();
        }

        super.update();
    }

    /* Rendering code */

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

    /**
     * Draw everything on the screen
     */
    @Override
    public void render(UIContext context)
    {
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

            /* Batch updates to once per second to avoid undo history pollution
             * and reduce set() overhead; display already refreshes every 1s */
            if (this.timeSpentActiveAccumulator >= 1000)
            {
                long ticks = (long) (this.timeSpentActiveAccumulator / 50);

                this.getData().timeSpentActive.set(this.getData().timeSpentActive.get() + ticks);
                this.timeSpentActiveAccumulator -= ticks * 50;
            }
        }

        /* The mouse is the flight camera's for as long as the flight lasts, no setting and no
         * button involved: the pointer is grabbed and hidden the moment flight starts, and given
         * back the moment it ends. Only when nothing else needs the mouse - an overlay that has
         * to be clicked through, or an actor whose head that very same movement would be turning. */
        this.dashboard.orbitUI.setFreeLook(this.isFlying()
            && !this.controller.isControlling()
            && !UIOverlay.has(context));

        /* Both hide the pointer, so there is no cursor for the interface to answer to - a
         * button lighting up under a mouse that isn't there reads as a ghost. */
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

        /* The world was drawn into the preview just before this: nothing it left in the GL state
         * (blending, masks, the depth function, a stencil) is the dock's to inherit. */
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

    /**
     * Update logic for such components as repeat fixture, minema recording,
     * sync mode, flight mode, etc.
     */
    private void updateLogic(UIContext context)
    {
        Clip clip = this.cameraEditor.getClip();

        /* Loop fixture */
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

        /* Animate flight mode */
        if (this.dashboard.orbitUI.canControl())
        {
            this.dashboard.orbit.apply(this.position);

            Position current = new Position(this.getCamera());
            boolean check = this.flightEditTime.check();

            /* Only flying the render camera keys its clip. Every other mode is a scene camera of
             * the editor's own (orbit, free, an actor's eyes), and flying it must leave the
             * render camera's keyframes exactly as they are - its pose is keyed on request only,
             * through addCameraPose */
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

        /* Rewind playback back to 0 */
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

        /* Only the main view's camera: a portal or mirror draws the scene again from its own,
         * and the pick pass and the gizmos would then line up with that view instead */
        if (!BBSRendering.isIrisShadowPass() && !mchorse.bbs_mod.forms.FormPortals.isPassActive() && mchorse.bbs_mod.ui.film.viewport.ViewportSet.tracksFocusedView())
        {
            this.lastProjection.set(RenderSystem.getProjectionMatrix());
            this.lastView.set(context.matrixStack().peek().getPositionMatrix());
        }

        this.controller.renderFrame(context);
    }

    /* IUICameraWorkDelegate implementation */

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

    /**
     * Drops a marker where the playhead stands, or opens the one already standing there &mdash;
     * pressing the key twice on the same tick is how you get to naming it without the mouse.
     */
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

    /**
     * Restart the actions and recreate the actors, the same way {@link Keys#FILM_CONTROLLER_RESTART_ACTIONS}
     * does it manually.
     */
    public void restartActions()
    {
        this.restartPending = false;

        this.notifyServer(ActionState.RESTART);
        this.controller.createEntities();
    }

    /**
     * Automatic restart of the actions upon scrubbing the cursor (see the "restart on seek" setting).
     * <p>
     * Both restarting the actions on the server and recreating the actors are way too expensive to
     * run them on every frame of a scrubbing drag, so the restart waits until the cursor stops
     * moving for a tick and only then fires once.
     */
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

    /**
     * Recreating the actors stops the recording and drops the character control, and both the
     * playback and the video export move the cursor on their own, so an automatic restart must
     * stay out of all of those.
     */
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
                this.replayEditor.keyframeEditor.view.getXAxis().shiftIntoMiddle(this.getCursor());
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

    public boolean isRecording()
    {
        return (this.recorder != null && this.recorder.isRecording())
            || (this.controller != null && this.controller.isRecording());
    }

    public boolean canUseKeybinds()
    {
        return !this.isFlying();
    }

    /**
     * Whether a visible clips timeline has a clip selected — i.e. the clip
     * keybinds (like {@code M} for duration) would claim the key. Preview
     * shortcuts that share a key with a clip keybind (the motion path toggle)
     * step aside when this is true, since the clips editor sits before the
     * controller in the key dispatch and would otherwise never see the press.
     */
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

    /* The tutorial lock: a tutorial film can be played, scrubbed and looked at, and nothing else */

    /** When the open tutorial was last built again by the safety net. */
    private long tutorialRebuiltAt;

    /** Where and when a refused click was: [x, y, millis]. */
    private final List<long[]> tutorialRipples = new ArrayList<>();

    /** How many rings a refused click sends out, how far apart in time, and how long each lives. */
    private static final int RIPPLE_RINGS = 3;
    private static final long RIPPLE_GAP = 110L;
    private static final long RIPPLE_LIFE = 420L;

    /**
     * Whether a click on the open tutorial is to be refused. Let through: the top bar and its
     * buttons (Unpack Film among them), the viewport's buttons — play, loop, flight and the
     * like, but not recording a replay — and the strip of the camera timeline's ruler, where a
     * click scrubs. Everything else would select, drag, type or open something that edits.
     */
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

    /** A refused click or key on a tutorial: the critical sound, and three rings out from the pointer. */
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

    /** The keys a tutorial still answers: playing and pausing, stepping, flying the camera, leaving. */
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

    /**
     * The safety net under the lock: should anything still change the open tutorial, it is built
     * again as it was, and the change answered like a refused click.
     */
    private void onTutorialEdited(Film film)
    {
        if (film == null || film != this.data || !this.isTutorial())
        {
            return;
        }

        /* Something the editor does on its own right after a film opens must not set off a loop of rebuilding */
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
        /* Escape lands the flight with the pointer hidden: it gives the pointer back first, and
         * leaves the editor open, rather than closing the whole screen from under the user. */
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
