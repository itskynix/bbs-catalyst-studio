package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.utils.ModelViewStack;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.AudioRenderer;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.eye.PovGuiRenderer;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import net.minecraft.client.gl.Framebuffer;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import java.util.function.Supplier;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.controller.UIMotionPathContextMenu;
import mchorse.bbs_mod.ui.film.controller.UIOnionSkinContextMenu;
import mchorse.bbs_mod.ui.film.controller.OrbitViewGizmo;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.viewport.ViewportLayout;
import mchorse.bbs_mod.ui.film.viewport.ViewportPane;
import mchorse.bbs_mod.ui.film.viewport.ViewportSet;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.GuiState;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector2i;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class UIFilmPreview extends UIElement
{
    private static final List<Function<UIFilmPreview, UIElement>> OVERLAYS = new ArrayList<>();

    private List<AudioClip> clips = new ArrayList<>();
    private UIFilmPanel panel;
    private UIPlacementGizmo placementGizmo;

    public UIElement icons;
    public UIElement leftWing;
    public UIElement centerCapsule;
    public UIElement rightWing;

    public UIIcon onionSkin;
    public UIIcon teleport;
    public UIIcon motionPath;
    public UIIcon flight;
    public UIIcon plause;
    public UIIcon screenshot;
    public UIIcon recordReplay;
    public UIIcon loop;
    public UIIcon recordVideo;

    public UIIcon fullbright;

    public UIIcon viewportLayout;

    public UIIcon control;
    public UIIcon perspective;

    public UIIcon greenScreen;
    public UIIcon shaders;

    private UICapsule panelsWing;
    private UIElement transport;
    private UIIcon prevClip;
    private UIIcon nextClip;
    private boolean classicBar;

    private static final boolean IRIS_LOADED = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");

    private static final float MIN_ZOOM = 0.25F;
    private static final float MAX_ZOOM = 4F;

    private float zoom = 1F;
    private float panX;
    private float panY;
    private boolean panning;
    private int panLastX;
    private int panLastY;

    private boolean iconsVisible = true;

    private static final int CURSOR_SIZE = 24;

    private final PreviewHud hud = new PreviewHud();

    private final Area navBlock = new Area();

    public UIFilmPreview(UIFilmPanel filmPanel)
    {
        this.panel = filmPanel;
        ViewportSet.reset();
        this.placementGizmo = new UIPlacementGizmo(filmPanel);

        this.icons = new UIElement()
        {
            @Override
            public void resize()
            {
                UIFilmPreview.this.updateToolbarLayout();
            }

            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                if (this.area.isInside(context))
                {
                    return true;
                }

                return super.subMouseClicked(context);
            }
        };
        this.icons.noCulling();

        this.leftWing = new UICapsule(false);
        this.leftWing.noCulling();

        this.centerCapsule = new UICapsule(true)
        {
            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                if (this.area.isInside(context))
                {
                    if (context.mouseButton == 0)
                    {
                        UIFilmPreview.this.plause.clickItself();
                    }
                    return true;
                }

                return super.subMouseClicked(context);
            }
        };
        this.centerCapsule.noCulling();

        this.rightWing = new UICapsule(false);
        this.rightWing.noCulling();

        this.onionSkin = new UIIcon(Icons.ONION_SKIN, (b) -> this.openOnionSkin());
        this.onionSkin.highlight(() -> this.panel.getController().getOnionSkin().enabled.get(), Direction.BOTTOM);
        this.onionSkin.tooltip(UIKeys.FILM_CONTROLLER_ONION_SKIN_TITLE);

        this.teleport = new UIIcon(Icons.MOVE_TO, (b) -> this.panel.teleportToCamera());
        this.teleport.tooltip(UIKeys.FILM_TELEPORT_TITLE);
        this.teleport.context((menu) ->
        {
            menu.action(Icons.MOVE_TO, UIKeys.FILM_TELEPORT_CONTEXT_PLAYER, this.panel.playerToCamera, () -> this.panel.setPlayerToCamera(!this.panel.playerToCamera));
            menu.action(Icons.COPY, UIKeys.CAMERA_PANELS_CONTEXT_COPY_POSITION, () ->
            {
                Position current = new Position(this.panel.getCamera());

                Map<String, Double> map = new LinkedHashMap<>();

                UICameraUtils.copyPoint(map, current.point);
                UICameraUtils.copyAngle(map, current.angle);

                Window.setClipboard(UICameraUtils.mapToString(map));
            });

            Map<String, Double> map = UICameraUtils.stringToMap(Window.getClipboard());

            if (!map.isEmpty())
            {
                menu.action(Icons.PASTE, UIKeys.CAMERA_PANELS_CONTEXT_PASTE_POSITION, () ->
                {
                    Position position = new Position();
                    Point point = UICameraUtils.createPoint(map);
                    Angle angle = UICameraUtils.createAngle(map);

                    if (point != null && angle != null)
                    {
                        position.point.set(point);
                        position.angle.set(angle);
                    }

                    this.panel.cameraEditor.editClip(position);
                });
            }
        });

        this.motionPath = new UIIcon(Icons.CURVES, (b) -> this.openMotionPath());
        this.motionPath.highlight(() -> this.panel.getController().getMotionPath().enabled.get(), Direction.BOTTOM);
        this.motionPath.tooltip(UIKeys.FILM_CONTROLLER_MOTION_PATH_TITLE);

        this.flight = new UIIcon(Icons.PLANE, (b) -> this.panel.toggleFlight());
        this.flight.highlight(this.panel::isFlying, Direction.BOTTOM);
        this.flight.tooltip(UIKeys.CAMERA_EDITOR_KEYS_MODES_FLIGHT);
        this.flight.context((menu) ->
        {
            menu.action(Icons.CAMERA, UIKeys.FILM_SCENE_CAMERA_TOGGLE, this.panel.isSceneCamera(), this.panel::toggleSceneCamera);
            menu.action(Icons.KEY, UIKeys.FILM_ADD_CAMERA_POSE, this.panel::addCameraPose);
            menu.action(Icons.FULLSCREEN, UIKeys.FILM_PREVIEW_RESET_ZOOM, this::resetZoom);
            menu.action(Icons.POSE, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL, this.panel.getController().isControlling(), () -> this.panel.getController().toggleControl());
            menu.action(this.panel.getController().getOrbitModeIcon(), UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE, () -> this.panel.getController().toggleOrbitMode());

            UIFilmController controller = this.panel.getController();

            if (controller.getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
            {
                menu.action(Icons.MOVE_TO, UIKeys.FILM_REPLAY_ORBIT_TELEPORT_TO_RECORDING, controller::teleportOrbitPivotToReplay);
                menu.action(Icons.LINK, UIKeys.FILM_CONTROLLER_KEYS_ATTACH_ORBIT, controller.orbit.isAttached(), controller::toggleOrbitAttachment);
                menu.action(Icons.FRUSTUM, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_ORTHO, controller.orbit.isOrtho(), controller.orbit::toggleOrtho);
            }
        });

        this.plause = new UIIcon(() -> this.panel.isRunning() ? Icons.PAUSE : Icons.PLAY, (b) -> this.panel.togglePlayback())
        {
            @Override
            protected void renderSkin(UIContext context)
            {
                Icon icon = this.getIcon();
                int color;

                if (this.isEnabled())
                {
                    if (this.isActive())
                    {
                        color = this.activeColor;
                    }
                    else
                    {
                        boolean isHovered = this.area.isInside(context.mouseX, context.mouseY)
                            || UIFilmPreview.this.centerCapsule.area.isInside(context.mouseX, context.mouseY);
                        color = isHovered ? this.hoverColor : this.iconColor;
                    }
                }
                else
                {
                    color = this.disabledColor;
                }

                float size = 19F;
                context.batcher.scaledIcon(icon, color, this.area.mx() - size / 2F, this.area.my() - size / 2F, size);
            }
        };
        this.plause.noCulling();
        this.plause.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE);
        this.plause.context((menu) ->
        {
            menu.action(Icons.PLAY, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAY_FILM, () ->
            {
                if (!this.panel.checkShowNoCamera())
                {
                    this.panel.dashboard.closeThisMenu();

                    Films.playFilm(this.panel.getData().getId(), true);
                }
            });

            menu.action(Icons.PAUSE, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FREEZE_PAUSED, !this.panel.getController().isPaused(), () ->
            {
                this.panel.getController().setPaused(!this.panel.getController().isPaused());
            });
        });

        this.screenshot = new UIIcon(Icons.CAMERA, (b) -> this.takeScreenshot());
        this.screenshot.tooltip(UIKeys.FILM_SCREENSHOT);
        this.screenshot.context((menu) ->
        {
            menu.action(Icons.FOLDER, UIKeys.TEXTURE_OPEN_FOLDER, () -> UIUtils.openFolder(BBSModClient.getScreenshotRecorder().getScreenshots()));
        });

        this.recordReplay = new UIIcon(Icons.SPHERE, (b) -> this.panel.getController().pickRecording());
        this.recordReplay.highlight(() -> this.panel.getController().isRecording(), Direction.BOTTOM);
        this.recordReplay.tooltip(UIKeys.FILM_REPLAY_RECORD);
        this.recordReplay.context((menu) ->
        {
            menu.action(Icons.KEY, UIKeys.FILM_AUTO_KEYFRAME, BBSSettings.autoKeyframe.get(), this::toggleAutoKeyframe);

            menu.action(Icons.DOWNLOAD, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_INSTANT_KEYFRAMES, this.panel.getController().isInstantKeyframes(), () ->
            {
                this.panel.getController().toggleInstantKeyframes();
            });

            menu.action(Icons.MOVE_TO, UIKeys.FILM_REPLAY_TELEPORT_TO_PLAYER, () -> this.panel.getController().keyframes.insertPlayerFrame());
            menu.action(Icons.SOUND, UIKeys.FILM_RENDER_AUDIO, this::renderAudio);
        });

        this.loop = new UIIcon(Icons.REFRESH, (b) ->
        {
            BBSSettings.editorLoop.set(!BBSSettings.editorLoop.get());
            UIUtils.playClick();
        });
        this.loop.highlight(() -> BBSSettings.editorLoop.get(), Direction.BOTTOM);
        this.loop.tooltip(UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TITLE);
        this.loop.context((menu) ->
        {
            menu.action(Icons.REFRESH, UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TITLE, BBSSettings.editorLoop.get(), () ->
            {
                BBSSettings.editorLoop.set(!BBSSettings.editorLoop.get());
                UIUtils.playClick();
            });
            menu.action(Icons.IN, UIKeys.CAMERA_EDITOR_KEYS_LOOPING_SET_MIN, () -> this.panel.cameraEditor.clips.setLoopMin());
            menu.action(Icons.OUT, UIKeys.CAMERA_EDITOR_KEYS_LOOPING_SET_MAX, () -> this.panel.cameraEditor.clips.setLoopMax());
            menu.action(Icons.LEFT_HANDLE, UIKeys.FILM_TIMELINE_MARK_IN, () -> this.panel.cameraEditor.clips.setInPoint());
            menu.action(Icons.RIGHT_HANDLE, UIKeys.FILM_TIMELINE_MARK_OUT, () -> this.panel.cameraEditor.clips.setOutPoint());
            menu.action(Icons.FULLSCREEN, UIKeys.FILM_TIMELINE_MARK_CLIP, () -> this.panel.cameraEditor.clips.markClip());
            menu.action(Icons.CLOSE, UIKeys.FILM_TIMELINE_CLEAR_IN_OUT, () -> this.panel.cameraEditor.clips.clearInOut());
        });

        this.recordVideo = new UIIcon(Icons.VIDEO_CAMERA, (b) ->
        {
            if (!this.canExport())
            {
                return;
            }

            mchorse.bbs_mod.ui.film.export.UIDeliverOverlayPanel deliver = new mchorse.bbs_mod.ui.film.export.UIDeliverOverlayPanel(this.panel);
            UIOverlay.addOverlay(this.getContext(), deliver, 720, 480);
        });
        this.recordVideo.tooltip(UIKeys.CAMERA_TOOLTIPS_RECORD);
        this.recordVideo.context((menu) ->
        {
            menu.action(Icons.CAMERA, UIKeys.FILM_SCREENSHOT, this::takeScreenshot);

            menu.action(Icons.FILM, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEOS, () -> this.panel.recorder.openMovies());
            menu.action(Icons.GEAR, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEO_SETTINGS, () ->
            {
                UISettingsOverlayPanel panel = new UISettingsOverlayPanel();

                panel.showCategory("bbs", "video");
                UIOverlay.addOverlay(this.getContext(), panel, 430, 400);
            });

            menu.action(Icons.VIDEO_CAMERA, UIKeys.FILM_RENDER_QUEUE, this::exportQueueFromTabs);
            menu.action(Icons.SOUND, UIKeys.FILM_RENDER_AUDIO, this::renderAudio);
            menu.action(Icons.REFRESH, UIKeys.FILM_RESET_REPLAYS, this.panel.recorder.resetReplays, () ->
            {
                this.panel.recorder.resetReplays = !this.panel.recorder.resetReplays;
            });
        });

        this.control = new UIIcon(Icons.POSE, (b) -> this.panel.getController().toggleControl());
        this.control.highlight(() -> this.panel.getController().isControlling(), Direction.BOTTOM);
        this.control.tooltip(UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL);
        this.control.area.set(-100, -100, 0, 0);
        this.control.setVisible(false);
        this.control.setEnabled(false);

        this.perspective = new UIIcon(this.panel.getController()::getOrbitModeIcon, (b) -> this.panel.getController().toggleOrbitMode());
        this.perspective.tooltip(UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE);
        this.perspective.area.set(-100, -100, 0, 0);
        this.perspective.setVisible(false);
        this.perspective.setEnabled(false);
        this.perspective.context((menu) ->
        {
            UIFilmController controller = this.panel.getController();

            if (controller.getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
            {
                menu.action(Icons.MOVE_TO, UIKeys.FILM_REPLAY_ORBIT_TELEPORT_TO_RECORDING, controller::teleportOrbitPivotToReplay);
                menu.action(Icons.LINK, UIKeys.FILM_CONTROLLER_KEYS_ATTACH_ORBIT, controller.orbit.isAttached(), controller::toggleOrbitAttachment);
                menu.action(Icons.FRUSTUM, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_ORTHO, controller.orbit.isOrtho(), controller.orbit::toggleOrtho);
            }
        });

        this.greenScreen = new UIIcon(Icons.GREEN_SCREEN, (b) ->
        {
            BBSRendering.setGreenScreen(!BBSRendering.isGreenScreen());
            UIUtils.playClick();
        });
        this.greenScreen.highlight(BBSRendering::isGreenScreen, Direction.BOTTOM);
        this.greenScreen.tooltip(UIKeys.FILM_GREEN_SCREEN);
        this.greenScreen.noCulling();

        if (IRIS_LOADED)
        {
            this.shaders = new UIIcon(() -> mchorse.bbs_mod.utils.iris.IrisUtils.areShadersEnabled() ? Icons.SHADER_ON : Icons.SHADER_OFF, (b) ->
            {
                if (mchorse.bbs_mod.utils.iris.IrisUtils.toggleShaders())
                {
                    UIUtils.playClick();
                }
            });
            this.shaders.highlight(mchorse.bbs_mod.utils.iris.IrisUtils::areShadersEnabled, Direction.BOTTOM);
            this.shaders.tooltip(UIKeys.FILM_TOGGLE_SHADERS);
            this.shaders.noCulling();
        }

        this.fullbright = new UIIcon(Icons.FULLBRIGHT, (b) ->
        {
            BBSRendering.setFullbright(!BBSRendering.isFullbright());
            UIUtils.playClick();
        });
        this.fullbright.highlight(BBSRendering::isFullbright, Direction.BOTTOM);
        this.fullbright.tooltip(UIKeys.FILM_FULLBRIGHT);
        this.fullbright.noCulling();

        this.viewportLayout = new UIIcon(Icons.LAYOUT, (b) -> ViewportSet.openLayoutMenu(b.getContext(), this));
        this.viewportLayout.highlight(() -> ViewportSet.getLayout() != ViewportLayout.SINGLE, Direction.BOTTOM);
        this.viewportLayout.tooltip(UIKeys.FILM_VIEWPORT_LAYOUT);
        this.viewportLayout.noCulling();

        this.onionSkin.noCulling();
        this.teleport.noCulling();
        this.motionPath.noCulling();
        this.flight.noCulling();
        this.screenshot.noCulling();
        this.recordReplay.noCulling();
        this.loop.noCulling();
        this.recordVideo.noCulling();

        this.leftWing.add(this.onionSkin, this.teleport, this.motionPath, this.flight, this.greenScreen, this.fullbright);
        this.centerCapsule.add(this.plause);
        this.rightWing.add(this.screenshot, this.recordReplay, this.loop, this.viewportLayout, this.recordVideo);

        if (this.shaders != null)
        {
            this.rightWing.add(this.shaders);
        }

        this.panelsWing = new UICapsule(false);
        this.panelsWing.noCulling();
        this.panelsWing.setVisible(false);
        this.panelsWing.add(
            this.timelineIcon(Icons.FRUSTUM, UIKeys.FILM_OPEN_CAMERA_EDITOR, 0, () -> this.panel.openCameraEditor),
            this.timelineIcon(Icons.SCENE, UIKeys.FILM_OPEN_REPLAY_EDITOR, 1, () -> this.panel.openReplayEditor),
            this.timelineIcon(Icons.LOOKING, UIKeys.FILM_OPEN_POV_EDITOR, 2, () -> this.panel.openPovEditor),
            this.timelineIcon(Icons.GLOBE, UIKeys.FILM_OPEN_WORLD_EDITOR, 3, () -> this.panel.openWorldEditor)
        );

        this.prevClip = new UIIcon(Icons.FRAME_PREV, (b) -> this.stepClip(false));
        this.prevClip.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PREV_CLIP);
        this.prevClip.noCulling();
        this.nextClip = new UIIcon(Icons.FRAME_NEXT, (b) -> this.stepClip(true));
        this.nextClip.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_NEXT_CLIP);
        this.nextClip.noCulling();

        this.transport = new UIElement()
        {
            @Override
            public void resize()
            {}

            @Override
            public void render(UIContext context)
            {
                if (!this.isVisible())
                {
                    return;
                }

                Area a = this.area;
                FontRenderer font = context.batcher.getFont();
                String time = UIFilmPreview.this.panel.getTimelineTime();

                context.batcher.box(a.x, a.y, a.ex(), a.ey(), 0xcc111111);

                for (UIIcon icon : new UIIcon[] {UIFilmPreview.this.prevClip, UIFilmPreview.this.nextClip})
                {
                    if (icon.area.isInside(context))
                    {
                        context.batcher.box(icon.area.x, icon.area.y, icon.area.ex(), icon.area.ey(), 0x33ffffff);
                    }
                }

                context.batcher.text(time, a.ex() - font.getWidth(time) - 6, a.y + (a.h - font.getHeight()) / 2 + 1, Colors.WHITE);

                super.render(context);
            }
        };
        this.transport.noCulling();
        this.transport.setVisible(false);
        this.transport.add(this.prevClip, this.nextClip);

        this.icons.add(this.transport, this.leftWing, this.centerCapsule, this.rightWing, this.panelsWing);
        this.add(this.icons);

        this.updateToolbarLayout();

        for (Function<UIFilmPreview, UIElement> factory : OVERLAYS)
        {
            this.add(factory.apply(this));
        }
    }

    private UIIcon timelineIcon(Icon icon, IKey tooltip, int index, Supplier<UIIcon> target)
    {
        UIIcon result = new UIIcon(icon, (b) -> target.get().clickItself());

        result.tooltip(tooltip);
        result.highlight(() -> this.panel.getTimelineIndex() == index, Direction.BOTTOM);
        result.noCulling();

        return result;
    }

    private void stepClip(boolean next)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        int cursor = this.panel.getCursor();

        this.panel.setCursor(next ? film.camera.findNextTick(cursor) : film.camera.findPreviousTick(cursor));
    }

    private void syncClassicBar()
    {
        boolean classic = ClassicTheme.on();

        if (classic == this.classicBar)
        {
            return;
        }

        this.classicBar = classic;
        this.transport.setVisible(classic);
        this.panelsWing.setVisible(classic);
        this.updateToolbarLayout();
    }

    private void layoutClassicBar()
    {
        int size = 20;
        int y = this.area.y;
        int timeW = 116;
        int transportW = size * 3 + timeW;
        int tx = this.area.x + (this.area.w - transportW) / 2;

        this.icons.area.set(this.area.x, y, this.area.w, size);

        this.transport.area.set(tx, y, transportW, size);
        this.prevClip.area.set(tx, y, size, size);
        this.centerCapsule.area.set(tx + size, y, size, size);
        this.plause.area.set(tx + size, y, size, size);
        this.nextClip.area.set(tx + size * 2, y, size, size);

        int leftW = this.leftWing.getChildren().size() * size;

        this.leftWing.area.set(this.area.x + 2, y, leftW, size);
        layoutWing(this.leftWing, this.area.x + 2, leftW, y, size);

        int panelsW = this.panelsWing.getChildren().size() * size;
        int panelsX = this.area.ex() - 2 - panelsW;

        this.panelsWing.area.set(panelsX, y, panelsW, size);
        layoutWing(this.panelsWing, panelsX, panelsW, y, size);

        int rightW = this.rightWing.getChildren().size() * size;
        int rightX = panelsX - 4 - rightW;

        this.rightWing.area.set(rightX, y, rightW, size);
        layoutWing(this.rightWing, rightX, rightW, y, size);
    }

    public class UICapsule extends UIElement
    {
        public boolean rounded = false;

        public UICapsule()
        {}

        public UICapsule(boolean rounded)
        {
            this.rounded = rounded;
        }

        @Override
        public void resize()
        {
        }

        @Override
        public void render(UIContext context)
        {
            if (!this.isVisible())
            {
                return;
            }

            Area a = this.area;

            if (ClassicTheme.on())
            {
                if (this.rounded)
                {
                    ClassicTheme.button(context.batcher, a, true, a.isInside(context));
                }
                else
                {
                    context.batcher.box(a.x, a.y, a.ex(), a.ey(), 0xcc111111);

                    for (IUIElement child : this.getChildren())
                    {
                        if (child instanceof UIIcon icon && icon.isEnabled() && icon.isVisible() && (icon.area.isInside(context) || (this == UIFilmPreview.this.centerCapsule && a.isInside(context))))
                        {
                            context.batcher.box(icon.area.x, icon.area.y, icon.area.ex(), icon.area.ey(), 0x33ffffff);
                        }
                    }
                }

                super.render(context);

                return;
            }

            if (MinecraftTheme.on())
            {
                if (this.rounded)
                {
                    MinecraftTheme.button(context.batcher, a, false, a.isInside(context));
                }
                else
                {
                    MinecraftTheme.plate(context.batcher, a);

                    for (IUIElement child : this.getChildren())
                    {
                        if (child instanceof UIIcon icon && icon.isEnabled() && icon.isVisible())
                        {
                            MinecraftTheme.button(context.batcher, icon.area, false, icon.area.isInside(context));
                        }
                    }
                }

                super.render(context);

                return;
            }

            int bgColor = BBSSettings.lightSurfaces() ? 0xDDEDEDED : 0xDD181818;
            int outlineColor = BBSSettings.lightSurfaces() ? 0x44000000 : 0x22FFFFFF;

            if (this.rounded)
            {
                bgColor = Colors.setA(BBSSettings.primaryColor.get(), 0.85F);
            }

            if (this.rounded)
            {
                context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 3, 0x00000000, 0x33000000);
                context.batcher.box(a.x + 1, a.y, a.ex() - 1, a.ey(), bgColor);
                context.batcher.box(a.x, a.y + 1, a.x + 1, a.ey() - 1, bgColor);
                context.batcher.box(a.ex() - 1, a.y + 1, a.ex(), a.ey() - 1, bgColor);

                context.batcher.box(a.x + 2, a.y, a.ex() - 2, a.y + 1, outlineColor);
                context.batcher.box(a.x + 2, a.ey() - 1, a.ex() - 2, a.ey(), outlineColor);
                context.batcher.box(a.x, a.y + 2, a.x + 1, a.ey() - 2, outlineColor);
                context.batcher.box(a.ex() - 1, a.y + 2, a.ex(), a.ey() - 2, outlineColor);

                context.batcher.box(a.x + 1, a.y + 1, a.x + 2, a.y + 2, outlineColor);
                context.batcher.box(a.ex() - 2, a.y + 1, a.ex() - 1, a.y + 2, outlineColor);
                context.batcher.box(a.x + 1, a.ey() - 2, a.x + 2, a.ey() - 1, outlineColor);
                context.batcher.box(a.ex() - 2, a.ey() - 2, a.ex() - 1, a.ey() - 1, outlineColor);
            }
            else
            {
                boolean left = this == UIFilmPreview.this.leftWing;

                for (int row = 0; row < a.h; row++)
                {
                    int slant = Math.round(6F * row / Math.max(1, a.h - 1));
                    int from = left ? a.x - 6 + slant : a.x;
                    int to = left ? a.ex() : a.ex() + 6 - slant;

                    context.batcher.box(from, a.y + row, to, a.y + row + 1, bgColor);
                }
            }

            for (IUIElement child : this.getChildren())
            {
                if (child instanceof UIIcon && child.isEnabled())
                {
                    Area ca = ((UIIcon) child).area;
                    boolean hovered = ca.isInside(context.mouseX, context.mouseY)
                        || (this == UIFilmPreview.this.centerCapsule && this.area.isInside(context.mouseX, context.mouseY));

                    if (hovered)
                    {
                        int hoverTile = BBSSettings.lightSurfaces() ? 0x22000000 : 0x22FFFFFF;

                        if (this.rounded)
                        {
                            context.batcher.box(ca.x + 1, ca.y, ca.ex() - 1, ca.ey(), hoverTile);
                            context.batcher.box(ca.x, ca.y + 1, ca.x + 1, ca.ey() - 1, hoverTile);
                            context.batcher.box(ca.ex() - 1, ca.y + 1, ca.ex(), ca.ey() - 1, hoverTile);
                        }
                        else
                        {
                            context.batcher.box(ca.x, ca.y, ca.ex(), ca.ey(), hoverTile);
                        }
                    }
                }
            }

            super.render(context);
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (this.area.isInside(context))
            {
                return true;
            }

            return super.subMouseClicked(context);
        }
    }

    public static void registerOverlay(Function<UIFilmPreview, UIElement> factory)
    {
        OVERLAYS.add(factory);
    }

    public void takeScreenshot()
    {
        ScreenshotRecorder recorder = BBSModClient.getScreenshotRecorder();
        File output = Window.isAltPressed() ? null : recorder.getScreenshotFile();

        UIFilmPanel.applyExportSizeToBBS();
        BBSRendering.scheduleAfterNextExportFrame(() ->
        {
            Texture texture = BBSRendering.getTexture();
            int w = BBSRendering.getVideoWidth();
            int h = BBSRendering.getVideoHeight();
            recorder.takeScreenshot(output, texture.id, w, h);
            this.panel.restorePreviewSize();

            UIBaseMenu currentMenu = UIScreen.getCurrentMenu();
            if (currentMenu != null)
            {
                UIMessageFolderOverlayPanel overlayPanel = new UIMessageFolderOverlayPanel(
                    UIKeys.FILM_SCREENSHOT_TITLE,
                    UIKeys.FILM_SCREENSHOT_DESCRIPTION,
                    recorder.getScreenshots()
                );
                UIOverlay.addOverlay(currentMenu.context, overlayPanel);
            }
        });
    }

    private void toggleAutoKeyframe()
    {
        BBSSettings.autoKeyframe.set(!BBSSettings.autoKeyframe.get());
        UIUtils.playClick();
    }

    public void openOnionSkin()
    {
        this.getContext().replaceContextMenu(new UIOnionSkinContextMenu(this.panel, this.panel.getController().getOnionSkin()));
    }

    public void openMotionPath()
    {
        this.getContext().replaceContextMenu(new UIMotionPathContextMenu(this.panel, this.panel.getController().getMotionPath()));
    }

    private void exportQueueFromTabs()
    {
        if (this.canExport())
        {
            this.panel.startQueueExportFromOpenTabs();
        }
    }

    private boolean canExport()
    {
        if (this.panel.checkShowNoCamera())
        {
            return false;
        }

        if (!FFMpegUtils.checkFFMPEG())
        {
            UIMessageOverlayPanel panel = new UIMessageOverlayPanel(UIKeys.GENERAL_WARNING, UIKeys.GENERAL_FFMPEG_ERROR_DESCRIPTION);
            UIIcon guide = new UIIcon(Icons.HELP, (bb) -> UIUtils.openWebLink(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE_LINK.get()));

            guide.tooltip(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE, Direction.LEFT);
            panel.icons.add(guide);

            UIOverlay.addOverlay(this.getContext(), panel);

            return false;
        }

        return true;
    }

    private void renderAudio()
    {
        Clips camera = this.panel.getData().camera;
        List<AudioClip> audioClips = camera.getClips(AudioClip.class);

        String name = StringUtils.createTimestampFilename() + ".wav";
        File videos = BBSRendering.getVideoFolder();
        UIContext context = this.getContext();
        Vector2i range = BBSSettings.editorLoop.get() ? this.panel.getLoopingRange() : new Vector2i();

        if (AudioRenderer.renderAudio(new File(videos, name), audioClips, camera.calculateDuration(), 48000, TimeUtils.toSeconds(range.x), TimeUtils.toSeconds(range.y)))
        {
            UIOverlay.addOverlay(context, new UIMessageFolderOverlayPanel(UIKeys.GENERAL_SUCCESS, UIKeys.FILM_RENDER_AUDIO_SUCCESS, videos));
        }
        else
        {
            UIOverlay.addOverlay(context, new UIMessageOverlayPanel(UIKeys.GENERAL_ERROR, UIKeys.FILM_RENDER_AUDIO_ERROR));
        }
    }

    public UIFilmPanel getFilmPanel()
    {
        return this.panel;
    }

    public Area bounds()
    {
        return ViewportSet.focusedRect(this.area);
    }

    public void exportView(ViewportPane pane)
    {
        pane.zoom = this.zoom;
        pane.panX = this.panX;
        pane.panY = this.panY;
    }

    public void importView(ViewportPane pane)
    {
        this.zoom = pane.zoom;
        this.panX = pane.panX;
        this.panY = pane.panY;
        this.panning = false;
    }

    private static Area fit(Area bounds)
    {
        int width = BBSRendering.getVideoWidth();
        int height = BBSRendering.getVideoHeight();

        Vector2i size = Vectors.resize(width / (float) Math.max(1, height), bounds.w, bounds.h);
        Area area = new Area();

        area.setSize(size.x, size.y);
        area.setPos(bounds.mx() - area.w / 2, bounds.my() - area.h / 2);

        return area;
    }

    public Area getFrameArea()
    {
        return fit(this.bounds());
    }

    public Area getViewport()
    {
        Area frame = this.getFrameArea();

        if (this.zoom == 1F && this.panX == 0F && this.panY == 0F)
        {
            return frame;
        }

        int w = Math.max(1, Math.round(frame.w * this.zoom));
        int h = Math.max(1, Math.round(frame.h * this.zoom));
        Area area = new Area();

        area.setSize(w, h);
        area.setPos(frame.mx() - w / 2 + Math.round(this.panX), frame.my() - h / 2 + Math.round(this.panY));

        return area;
    }

    public float getZoom()
    {
        return this.zoom;
    }

    public void resetZoom()
    {
        this.zoom = 1F;
        this.panX = this.panY = 0F;
        this.panning = false;
    }

    private void zoomAt(int mouseX, int mouseY, double wheel)
    {
        Area frame = this.getFrameArea();
        float old = this.zoom;
        float next = MathHelperCompat.clamp(old * (float) Math.pow(1.15D, wheel), MIN_ZOOM, MAX_ZOOM);

        if ((old < 1F && next > 1F) || (old > 1F && next < 1F) || Math.abs(next - 1F) < 0.02F)
        {
            next = 1F;
        }

        float k = next / old;
        float cx = frame.mx() + this.panX;
        float cy = frame.my() + this.panY;

        this.panX = mouseX - (mouseX - cx) * k - frame.mx();
        this.panY = mouseY - (mouseY - cy) * k - frame.my();
        this.zoom = next;

        this.clampPan();
    }

    private void clampPan()
    {
        if (this.zoom <= 1F)
        {
            this.panX = this.panY = 0F;

            return;
        }

        Area frame = this.getFrameArea();
        float maxX = frame.w * this.zoom / 2F + frame.w / 4F;
        float maxY = frame.h * this.zoom / 2F + frame.h / 4F;

        this.panX = MathHelperCompat.clamp(this.panX, -maxX, maxX);
        this.panY = MathHelperCompat.clamp(this.panY, -maxY, maxY);
    }

    private boolean cameraOwnsMouse()
    {
        UIFilmController controller = this.panel.getController();

        return this.panel.isFlying() || controller.orbit.enabled;
    }

    private static final class MathHelperCompat
    {
        static float clamp(float value, float min, float max)
        {
            return value < min ? min : Math.min(value, max);
        }
    }

    @Override
    protected IUIElement childrenMouseClicked(UIContext context)
    {
        boolean onToolbar = this.icons.isVisible() && this.icons.area.isInside(context);

        if (!onToolbar && mchorse.bbs_mod.physics.PhysicsToolController.mouseClicked(context, this.panel, this.getViewport()))
        {
            return this;
        }

        return super.childrenMouseClicked(context);
    }

    @Override
    protected IUIElement childrenMouseReleased(UIContext context)
    {
        if (mchorse.bbs_mod.physics.PhysicsToolController.mouseReleased(context, this.panel))
        {
            return this;
        }

        return super.childrenMouseReleased(context);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {

        if (ViewportSet.showHeaders())
        {
            ViewportSet.place(this.area);

            if (this.area.isInside(context) && ViewportSet.click(context, this))
            {
                return true;
            }

            if (context.mouseButton == 2)
            {
                ViewportSet.focusUnder(context, this);
            }
        }

        Area area = this.getViewport();

        if (context.mouseButton == 2 && this.bounds().isInside(context) && (Window.isAltPressed() || !this.cameraOwnsMouse()))
        {
            this.panning = true;
            this.panLastX = context.mouseX;
            this.panLastY = context.mouseY;

            return true;
        }

        if (area.isInside(context) && this.bounds().isInside(context))
        {
            if (context.mouseButton == 0 && PovGuiRenderer.click((context.mouseX - area.x) / (float) area.w, (context.mouseY - area.y) / (float) area.h))
            {
                return true;
            }

            if (this.panel.getController().picker.pickTarget(context))
            {
                return true;
            }

            if (this.panel.getController().orbitGizmo.mouseClicked(context, this.navBlock))
            {
                return true;
            }

            if (this.placementGizmo.mouseClicked(context, area))
            {
                return true;
            }

            return this.panel.replayEditor.clickViewport(context, area);
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {

        if (this.panning && context.mouseButton == 2)
        {
            this.panning = false;

            return true;
        }

        if (this.placementGizmo.mouseReleased(context))
        {
            return true;
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (!this.area.isInside(context) || context.mouseWheel == 0D)
        {
            return super.subMouseScrolled(context);
        }

        ViewportSet.focusUnder(context, this);

        if (mchorse.bbs_mod.physics.PhysicsToolController.mouseScrolled(context))
        {
            return true;
        }

        if (Window.isAltPressed() || !this.cameraOwnsMouse())
        {
            this.zoomAt(context.mouseX, context.mouseY, context.mouseWheel);

            return true;
        }

        Area area = this.getViewport();

        if (area.isInside(context) && !this.panel.isFlying() && this.panel.getController().getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
        {
            return this.panel.getController().zoomOrbit(context.mouseWheel);
        }

        return super.subMouseScrolled(context);
    }

    private static void layoutWing(UIElement wing, int x, int width, int y, int size)
    {
        List<UIIcon> buttons = new ArrayList<>();

        for (IUIElement child : wing.getChildren())
        {
            if (child instanceof UIIcon icon)
            {
                buttons.add(icon);
            }
        }

        int bx = x + (width - buttons.size() * size) / 2;

        for (UIIcon button : buttons)
        {
            button.area.set(bx, y, size, size);
            bx += size;
        }
    }

    public void updateToolbarLayout()
    {
        if (ClassicTheme.on())
        {
            this.layoutClassicBar();

            return;
        }

        int slots = Math.max(this.leftWing.getChildren().size(), this.rightWing.getChildren().size());
        int leftWingW = slots * 18 + 2;
        int rightWingW = leftWingW;
        int playW = 26;
        int playH = 26;
        int wingH = 20;
        int gap = 3;

        int totalW = leftWingW + gap + playW + gap + rightWingW;
        int toolbarX = this.area.x + (this.area.w - totalW) / 2;
        int toolbarY = this.area.y + 8;

        int wingY = toolbarY + (playH - wingH) / 2;
        int playX = toolbarX + leftWingW + gap;
        int playY = toolbarY;
        int rightX = playX + playW + gap;

        this.icons.area.set(toolbarX, toolbarY, totalW, playH);
        this.leftWing.area.set(toolbarX, wingY, leftWingW, wingH);
        this.centerCapsule.area.set(playX, playY, playW, playH);
        this.rightWing.area.set(rightX, wingY, rightWingW, wingH);

        int btnW = 18;
        int btnH = 18;
        int btnY = wingY + (wingH - btnH) / 2;

        layoutWing(this.leftWing, toolbarX, leftWingW, btnY, btnW);

        int px = playX + (playW - 22) / 2;
        int py = playY + (playH - 22) / 2;
        this.plause.area.set(px, py, 22, 22);

        layoutWing(this.rightWing, rightX, rightWingW, btnY, btnH);
    }

    @Override
    public void resize()
    {
        super.resize();
        this.updateToolbarLayout();
    }

    private void updateIconsVisibility(UIContext context)
    {
        if (BBSModClient.getVideoRecorder().isRecording())
        {
            this.iconsVisible = false;
            this.icons.setVisible(false);
            this.icons.setEnabled(false);
            return;
        }

        if (!BBSSettings.editorPreviewIconsAutoHide.get())
        {
            this.iconsVisible = true;
        }
        else if (!context.hasContextMenu())
        {
            this.iconsVisible = this.area.isInside(context.mouseX, context.mouseY);
        }

        this.icons.setVisible(this.iconsVisible);
        this.icons.setEnabled(this.iconsVisible);
    }

    @Override
    public void render(UIContext context)
    {
        GuiState.restoreInMenu();

        try
        {
            this.renderPreview(context);
        }
        finally
        {
            GuiState.restoreInMenu();
        }
    }

    private void renderPreview(UIContext context)
    {
        this.syncClassicBar();

        Framebuffer fb = BBSRendering.getFramebuffer();
        Texture texture = BBSRendering.getTexture();

        if (this.panning)
        {
            if (context.mouseX >= 0 && context.mouseY >= 0)
            {
                this.panX += context.mouseX - this.panLastX;
                this.panY += context.mouseY - this.panLastY;
                this.panLastX = context.mouseX;
                this.panLastY = context.mouseY;

                this.clampPan();
            }
        }

        if (BBSModClient.getVideoRecorder().isRecording() && this.zoom != 1F)
        {
            this.resetZoom();
        }

        boolean multi = ViewportSet.isMulti();
        boolean headers = ViewportSet.showHeaders();

        if (headers)
        {
            ViewportSet.place(this.area);
        }

        if (multi)
        {
            ViewportSet.capture(fb);
        }

        Area frame = this.getFrameArea();
        Area area = this.getViewport();
        Camera camera = this.panel.getCamera();

        camera.copy(headers ? ViewportSet.getFocusedCamera() : this.panel.getWorldCamera());
        camera.view.set(this.panel.lastView);
        camera.projection.set(this.panel.lastProjection);
        int fogColor = new Color(BBSRendering.getFogRed(), BBSRendering.getFogGreen(), BBSRendering.getFogBlue(), 1F).getARGBColor();

        if (multi)
        {
            for (int i = 0; i < ViewportSet.getVisibleCount(); i++)
            {
                ViewportPane pane = ViewportSet.visiblePane(i);

                if (pane != ViewportSet.getFocused())
                {
                    this.renderOtherPane(context, pane, fogColor);
                }
            }

            ViewportPane live = ViewportSet.getFocused();

            fb = live.hasContent() ? live.getTarget() : null;
            texture = null;
        }

        context.batcher.clip(this.bounds(), context);

        context.batcher.box(area.x, area.y, area.ex(), area.ey(), fogColor);

        if (fb != null && fb.getColorAttachment() > 0)
        {
            context.batcher.opaqueTexturedBox(fb.getColorAttachment(), Colors.WHITE, area.x, area.y, area.w, area.h, 0, fb.textureHeight, fb.textureWidth, 0, fb.textureWidth, fb.textureHeight);
        }
        else if (texture != null && texture.id > 0)
        {
            context.batcher.opaqueTexturedBox(texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, texture.height, texture.width, 0, texture.width, texture.height);
        }

        this.updateToolbarLayout();
        this.updateIconsVisibility(context);

        this.hud.begin(frame);

        if (this.iconsVisible && this.icons.area.ey() > frame.y)
        {
            this.hud.reserve(PreviewHud.Anchor.TOP_CENTER, this.icons.area.ey() - frame.y);
        }

        OrbitViewGizmo orbitGizmo = this.panel.getController().orbitGizmo;
        boolean ball = orbitGizmo.isActive();
        int navSize = ball ? orbitGizmo.getSize() : CURSOR_SIZE;

        this.navBlock.copy(this.hud.push(PreviewHud.Anchor.BOTTOM_LEFT, navSize, navSize));

        if (!ball)
        {
            this.renderCursor(context);
        }

        boolean needGuides = BBSSettings.editorRuleOfThirds.get()
            || BBSSettings.editorGoldenRatio.get()
            || BBSSettings.editorCenterLines.get()
            || BBSSettings.editorCrosshair.get();
        if (needGuides)
        {
            if (BBSSettings.editorRuleOfThirds.get())
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();

                context.batcher.box(area.x + area.w / 3 - 1, area.y, area.x + area.w / 3, area.y + area.h, guidesColor);
                context.batcher.box(area.x + area.w - area.w / 3, area.y, area.x + area.w - area.w / 3 + 1, area.y + area.h, guidesColor);

                context.batcher.box(area.x, area.y + area.h / 3 - 1, area.x + area.w, area.y + area.h / 3, guidesColor);
                context.batcher.box(area.x, area.y + area.h - area.h / 3, area.x + area.w, area.y + area.h - area.h / 3 + 1, guidesColor);
            }

            if (BBSSettings.editorGoldenRatio.get())
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();
                int gx1 = area.x + (int) Math.round(area.w * 0.381966F);
                int gx2 = area.x + (int) Math.round(area.w * 0.618034F);
                int gy1 = area.y + (int) Math.round(area.h * 0.381966F);
                int gy2 = area.y + (int) Math.round(area.h * 0.618034F);

                context.batcher.box(gx1 - 1, area.y, gx1, area.y + area.h, guidesColor);
                context.batcher.box(gx2 - 1, area.y, gx2, area.y + area.h, guidesColor);

                context.batcher.box(area.x, gy1 - 1, area.x + area.w, gy1, guidesColor);
                context.batcher.box(area.x, gy2 - 1, area.x + area.w, gy2, guidesColor);
            }

            if (BBSSettings.editorCenterLines.get())
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();
                int x = area.mx();
                int y = area.my();

                context.batcher.box(area.x, y, area.ex(), y + 1, guidesColor);
                context.batcher.box(x, area.y, x + 1, area.ey(), guidesColor);
            }

            if (BBSSettings.editorCrosshair.get())
            {
                int x = area.mx() + 1;
                int y = area.my() + 1;

                context.batcher.box(x - 4, y - 1, x + 3, y, Colors.setA(Colors.WHITE, 0.5F));
                context.batcher.box(x - 1, y - 4, x, y + 3, Colors.setA(Colors.WHITE, 0.5F));
            }
        }

        int ratioMode = BBSSettings.editorCinematicAspectRatio.get();
        if (ratioMode > 0)
        {
            float targetAspect = 1F;
            if (ratioMode == 1) targetAspect = 2.39F;
            else if (ratioMode == 2) targetAspect = 1.85F;
            else if (ratioMode == 3) targetAspect = 4.0F / 3.0F;

            float currentAspect = (float) area.w / (float) Math.max(1, area.h);
            int barColor = 0xd0000000;

            if (currentAspect > targetAspect)
            {
                int targetW = Math.round(area.h * targetAspect);
                int barW = (area.w - targetW) / 2;
                context.batcher.box(area.x, area.y, area.x + barW, area.ey(), barColor);
                context.batcher.box(area.ex() - barW, area.y, area.ex(), area.ey(), barColor);
            }
            else if (currentAspect < targetAspect)
            {
                int targetH = Math.round(area.w / targetAspect);
                int barH = (area.h - targetH) / 2;
                context.batcher.box(area.x, area.y, area.ex(), area.y + barH, barColor);
                context.batcher.box(area.x, area.ey() - barH, area.ex(), area.ey(), barColor);
            }
        }

        this.panel.replayEditor.sceneMarkers.draw(context, area);
        if (!this.panel.recorder.isRecording() && !this.panel.recorder.isExporting() && BBSModClient.getFilms().getRecorder() == null)
        {
            boolean recording = this.panel.getController().isRecording();
            Replay recorded = recording ? this.panel.replayEditor.getReplay() : null;

            DialogueGuide.render(context.batcher, frame, this.panel.getData(), this.panel.getCursor(), recording, recorded == null ? null : recorded.getName());
        }
        this.placementGizmo.render(context, area);
        mchorse.bbs_mod.physics.PhysicsToolController.render(context, this.panel, area);

        context.batcher.unclip(context);

        if (headers)
        {
            ViewportSet.layoutHeaders(context, this, this.icons.area);

            for (int i = 0; i < ViewportSet.getVisibleCount(); i++)
            {
                ViewportSet.renderHeader(context, ViewportSet.visiblePane(i), this);
            }
        }

        this.panel.getController().renderHUD(context, this.hud, this.navBlock);

        if (this.zoom != 1F)
        {
            String zoomLabel = Math.round(this.zoom * 100F) + "%  (" + KeyCodes.getName(Keys.PREVIEW_RESET_ZOOM.getMainKey()) + ")";

            this.hud.label(context, PreviewHud.Anchor.BOTTOM_RIGHT, zoomLabel, Colors.WHITE, Colors.A50);
        }

        if (this.panel.replayEditor.isVisible() && BBSSettings.audioWaveformVisibleInPreview.get())
        {
            RunnerCameraController runner = this.panel.getRunner();
            int w = (int) (frame.w * BBSSettings.audioWaveformWidth.get());
            int x = frame.x(0.5F, w);
            float tick = this.panel.getCursor() + (runner.isRunning() ? context.getTransition() : 0);

            this.clips.clear();

            if (this.panel.getData() != null && this.panel.getData().camera != null)
            {
                for (Clip clip : this.panel.getData().camera.get())
                {
                    if (clip instanceof AudioClip)
                    {
                        this.clips.add((AudioClip) clip);
                    }
                }
            }

            int h = BBSSettings.audioWaveformHeight.get();
            int waveY = frame.y + (this.iconsVisible && this.icons.area.ey() > frame.y ? Math.max(10, this.icons.area.ey() - frame.y + 4) : 10);

            if (BBSSettings.audioWaveformPreviewCombined.get())
            {
                AudioRenderer.renderPreviewCombined(context.batcher, this.clips, tick, x, waveY, w, h, context.menu.width, context.menu.height);
            }
            else
            {
                AudioRenderer.renderAll(context.batcher, this.clips, tick, x, waveY, w, h, context.menu.width, context.menu.height);
            }
        }

        if (this.panel.getController().isControlling())
        {
            String s = UIKeys.FILM_CONTROLLER_CONTROL_MODE_TOOLTIP.format(KeyCodes.getName(Keys.FILM_CONTROLLER_TOGGLE_CONTROL.getMainKey())).get();

            this.hud.label(context, PreviewHud.Anchor.BOTTOM_CENTER, s, Colors.WHITE, Colors.A50);
        }
        else if (this.panel.dashboard.orbitUI.isFreeLook())
        {
            String s = UIKeys.FILM_CONTROLLER_FREE_LOOK_TOOLTIP.format(KeyCodes.getName(Keys.FLIGHT.getMainKey())).get();

            this.hud.label(context, PreviewHud.Anchor.BOTTOM_CENTER, s, Colors.WHITE, Colors.A50);
        }

        this.hud.flush(context);

        this.renderLoadingGate(context, frame);

        context.batcher.clip(this.area, context);
        super.render(context);
        context.batcher.unclip(context);
    }

    private void renderOtherPane(UIContext context, ViewportPane pane, int fogColor)
    {
        Area frame = fit(pane.rect);
        int w = Math.max(1, Math.round(frame.w * pane.zoom));
        int h = Math.max(1, Math.round(frame.h * pane.zoom));
        Area picture = new Area();

        picture.set(frame.mx() - w / 2 + Math.round(pane.panX), frame.my() - h / 2 + Math.round(pane.panY), w, h);

        context.batcher.clip(pane.rect, context);
        context.batcher.box(picture.x, picture.y, picture.ex(), picture.ey(), fogColor);

        if (pane.hasContent())
        {
            Framebuffer buffer = pane.getTarget();

            context.batcher.opaqueTexturedBox(buffer.getColorAttachment(), Colors.WHITE, picture.x, picture.y, picture.w, picture.h, 0, buffer.textureHeight, buffer.textureWidth, 0, buffer.textureWidth, buffer.textureHeight);
        }

        context.batcher.unclip(context);
    }

    private void renderLoadingGate(UIContext context, Area area)
    {
        if (this.panel == null || !this.panel.isSceneWarmingUp() || BBSModClient.getVideoRecorder().isRecording())
        {
            return;
        }

        context.batcher.box(area.x, area.y, area.ex(), area.ey(), Colors.A50 | 0x000000);

        String baseText = UIKeys.FILM_PREVIEW_LOADING_SCENE.get();
        long now = System.currentTimeMillis();
        int dotIndex = (int) ((now / 350L) % 4);
        String label = baseText + ".".repeat(dotIndex);

        FontRenderer font = context.batcher.getFont();
        int textW = font.getWidth(label);
        int badgeW = Math.max(140, textW + 36);
        int badgeH = 24;
        int bx = area.x + (area.w - badgeW) / 2;
        int by = area.y + (area.h - badgeH) / 2;

        context.batcher.box(bx, by, bx + badgeW, by + badgeH, Colors.A75 | 0x141414);
        context.batcher.outline(bx, by, bx + badgeW, by + badgeH, Colors.A50 | 0x484848);

        context.batcher.icon(Icons.REFRESH, bx + 8, by + (badgeH - 16) / 2);
        context.batcher.text(label, bx + 28, by + (badgeH - font.getHeight()) / 2, Colors.WHITE);
    }

    private void renderCursor(UIContext context)
    {
        net.minecraft.client.render.Camera mcCamera = MinecraftClient.getInstance().gameRenderer.getCamera();
        ModelViewStack.push();

        ModelViewStack.multiply(context.batcher.getContext().getMatrices().peek().getPositionMatrix());

        Matrix4f top = ModelViewStack.top();

        top.translate(this.navBlock.mx(), this.navBlock.my(), 0F);
        top.rotate(RotationAxis.NEGATIVE_X.rotationDegrees(mcCamera.getPitch()));
        top.rotate(RotationAxis.POSITIVE_Y.rotationDegrees(mcCamera.getYaw()));
        top.scale(-1F, -1F, -1F);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.renderCrosshair(10);

        ModelViewStack.pop();
        RenderSystem.applyModelViewMatrix();
    }
}
