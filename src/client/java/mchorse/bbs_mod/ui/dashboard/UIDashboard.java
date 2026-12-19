package mchorse.bbs_mod.ui.dashboard;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.OrbitCamera;
import mchorse.bbs_mod.camera.controller.OrbitCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.api.client.events.RegisterDashboardPanelsEvent;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.menu.UIAboutModal;
import mchorse.bbs_mod.ui.dashboard.menu.UIGlobalMenuBar;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UIChangelogView;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UICatalystPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UICentralHubPanel;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIGlobalTabs;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.panels.ClassicTargets;
import mchorse.bbs_mod.ui.dashboard.panels.UIClassicStrip;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.dashboard.panels.UIEditorDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.motion.UIMMotionPanel;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureManagerPanel;
import mchorse.bbs_mod.ui.dashboard.utils.UIOrbitCamera;
import mchorse.bbs_mod.ui.dashboard.utils.UIOrbitCameraKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIRenderingContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.dashboard.panels.sandbox.UISandboxPanel;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.onboarding.Onboarding;
import mchorse.bbs_mod.ui.onboarding.TourAnchors;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.selectors.UISelectorsOverlayPanel;
import mchorse.bbs_mod.ui.utility.UIUtilityOverlayPanel;
import mchorse.bbs_mod.ui.utility.audio.UIAudioEditorPanel;
import mchorse.bbs_mod.ui.utils.UIChalkboard;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;
import java.util.List;

public class UIDashboard extends UIBaseMenu
{
    private static Class<? extends UIDashboardPanel> lastClassicTarget;

    private final Deque<Runnable> buildSteps = new ArrayDeque<>();

    private UIDashboardPanels panels;
    private UIGlobalTabs globalTabs;
    private UIGlobalMenuBar menuBar;

    public UIIcon settings;
    public UIIcon selectors;

    public final UIOrbitCamera orbitUI = new UIOrbitCamera();
    public final UIOrbitCameraKeys orbitKeysUI = new UIOrbitCameraKeys(this);
    public final OrbitCamera orbit = this.orbitUI.orbit;
    public final OrbitCameraController camera = new OrbitCameraController(this.orbit, 5);

    private UISettingsOverlayPanel settingsPanel;
    private Perspective lastPerspective = Perspective.FIRST_PERSON;

    private UIChalkboard chalkboard;

    public UIDashboard()
    {
        super();

        this.orbitUI.setControl(true);

        this.panels = new UIDashboardPanels();
        this.globalTabs = new UIGlobalTabs(this);
        this.globalTabs.setBar(this.panels.setTabStrip(new UIDataTabs(this.globalTabs)));
        this.menuBar = this.panels.setMenuBar(new UIGlobalMenuBar(this));
        this.panels.getEvents().register(UIDashboardPanels.PanelEvent.class, (e) ->
        {
            this.globalTabs.onPanelChanged();
            this.menuBar.setPanel(e.panel);

            if (e.panel != null && !(e.panel instanceof UICentralHubPanel))
            {
                lastClassicTarget = e.panel.getClass();
            }

            mchorse.bbs_mod.audio.StudioMusicManager.get().setCategory(mchorse.bbs_mod.audio.StudioMusicManager.categoryOf(e.panel));

            this.orbitUI.setControl(this.panels.isFlightSupported());

            if (this.panels.panel instanceof IFlightSupported panel)
            {
                this.orbit.setFovRoll(panel.supportsRollFOVControl());
            }

            this.copyCurrentEntityCamera();
            Onboarding.panelShown(e.panel);
        });
        this.panels.full(this.viewport);
        this.registerPanels();

        this.main.add(this.panels);

        this.settingsPanel = new UISettingsOverlayPanel();

        this.settings = new UIIcon(Icons.SETTINGS, (b) -> this.openSettings());
        this.selectors = new UIIcon(Icons.PROPERTIES, (b) -> this.openSelectors());
        this.panels.setClassicStrip(new UIClassicStrip(this));
        this.chalkboard = new UIChalkboard();
        this.chalkboard.full(this.getRoot());

        this.panels.pin(this.settings, UIKeys.CONFIG_TITLE);
        this.panels.pin(this.selectors, UIKeys.SELECTORS_TITLE);
        this.getRoot().prepend(this.orbitUI);
        this.getRoot().add(this.orbitKeysUI);
        this.getRoot().add(this.chalkboard);

        IKey category = UIKeys.DASHBOARD_CATEGORY;

        this.main.keys().register(Keys.CYCLE_PANELS, this::cyclePanels).category(category);
        this.main.keys().register(Keys.OPEN_NEW_TAB, this::openCentralHubTab).category(category);

        List<ClassicTargets.Target> classicTargets = ClassicTargets.list();

        for (int i = 0; i < classicTargets.size(); i++)
        {
            Class<? extends UIDashboardPanel> target = classicTargets.get(i).panel();

            this.main.keys().register(ClassicTargets.KEYS[i], () ->
            {
                if (this.panels.isClassicShell())
                {
                    this.openPanelTarget(target);
                }
            }).category(category);
        }

        this.overlay.keys().register(Keys.TOGGLE_VISIBILITY, () ->
        {
            if (this.panels.panel instanceof UIFilmPanel filmPanel && filmPanel.recorder != null && (filmPanel.recorder.isExporting() || filmPanel.recorder.isRecording()))
            {
                return;
            }

            if (this.panels.panel.canToggleVisibility())
            {
                this.main.toggleVisible();
                this.resize(this.width, this.height);

                if (!this.main.isVisible() && this.panels.panel instanceof UIFilmPanel)
                {
                    UIFilmPanel.applyExportSizeToBBS();
                }
                else if (this.main.isVisible() && this.panels.panel instanceof UIFilmPanel filmPanel)
                {
                    filmPanel.restorePreviewSize();
                }
            }
        }).category(category);
        this.overlay.keys().register(Keys.TOGGLE_DEBUG, () ->
        {
            boolean enabled = !(BBSSettings.ikDebug.enabled.get() || BBSSettings.physicsDebug.enabled.get());

            BBSSettings.ikDebug.enabled.set(enabled);
            BBSSettings.physicsDebug.enabled.set(enabled);
        }).category(category);
        this.overlay.keys().register(Keys.OPEN_SETTINGS, () ->
        {
            if (UIOverlay.has(this.context))
            {
                return;
            }

            this.openSettings();
        }).category(category);
        this.overlay.keys().register(Keys.OPEN_UTILITY_PANEL, () ->
        {
            if (UIOverlay.has(this.context))
            {
                return;
            }

            int height = Math.min(300, (int) (this.height * 0.9F));

            UIOverlay.addOverlay(this.context, new UIUtilityOverlayPanel(UIKeys.UTILITY_TITLE, null), 240, height);
        });

        this.showAnnoyingPopups();

        TourAnchors.register("dashboard.taskbar", () -> this.panels.taskBar);
        TourAnchors.register("dashboard.landing", () -> this.panels.panel instanceof UIEditorDashboardPanel panel && panel.landing != null ? panel.landing.getCard() : null);
    }

    private void showAnnoyingPopups()
    {
        if (BBSRendering.isOptifinePresent())
        {
            UIOverlay.addOverlay(this.context, new UIMessageOverlayPanel(
                UIKeys.DASHBOARD_OPTIFINE_EW_TITLE,
                UIKeys.DASHBOARD_OPTIFINE_EW_DESCRIPTION
            ));
        }
    }

    public void openSettings()
    {
        UIOverlay.addOverlay(this.context, this.settingsPanel, 780, 520);
    }

    public void openSelectors()
    {
        UIOverlay.addOverlay(this.context, new UISelectorsOverlayPanel(), 430, 300);
    }

    public void openGearMenu(UIContext context, int x, int y)
    {
        context.replaceContextMenu(this.menuBar::fillGearMenu, x, y);
    }

    public void openPanelTarget(Class<? extends UIDashboardPanel> target)
    {
        if (UICentralHubScreen.isLocked(target))
        {
            if (this.context != null)
            {
                this.context.notifyError(UICentralHubScreen.lockReason(target));
            }

            return;
        }

        this.globalTabs.openPanel(target);
    }

    private void openLastClassicTarget()
    {
        Class<? extends UIDashboardPanel> target = lastClassicTarget == null ? UIFilmPanel.class : lastClassicTarget;

        if (!UICentralHubScreen.isLocked(target))
        {
            this.globalTabs.openPanel(target);
        }
    }

    public void copyCurrentEntityCamera()
    {
        Entity cameraEntity = MinecraftClient.getInstance().getCameraEntity();
        Camera camera = new Camera();

        if (cameraEntity != null)
        {
            Vec3d eyePos = cameraEntity.getEyePos();

            camera.position.set(eyePos.getX(), eyePos.getY(), eyePos.getZ());
            camera.rotation.set(MathUtils.toRad(cameraEntity.getPitch()), MathUtils.toRad(cameraEntity.getHeadYaw() - 180), 0);
        }
        else
        {
            camera.position.set(0D, 70D, 0D);
            camera.rotation.set(MathUtils.toRad(20F), 0F, 0F);
        }

        camera.fov = MathUtils.toRad(MinecraftClient.getInstance().options.getFov().getValue().floatValue());

        this.orbit.setup(camera);

        if (BBSModClient.getCameraController() != null && BBSModClient.getCameraController().camera != null)
        {
            this.camera.setup(BBSModClient.getCameraController().camera, 0F);
        }
    }

    private void cyclePanels()
    {
        List<UIDashboardPanel> panels = new ArrayList<>(this.panels.panels);

        panels.removeIf((panel) -> UICentralHubScreen.isLocked(panel.getClass()));

        if (panels.isEmpty())
        {
            return;
        }

        int direction = Window.isShiftPressed() ? -1 : 1;
        int index = panels.indexOf(this.panels.panel);
        int newIndex = MathUtils.cycler(index + direction, panels);

        this.setPanel(panels.get(newIndex));
        UIUtils.playClick();
    }

    public void openHubTarget(Class<? extends UIDashboardPanel> target)
    {
        if (mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen.isLocked(target))
        {
            this.context.notifyError(UICentralHubScreen.lockReason(target));

            return;
        }

        this.globalTabs.pick(target);
    }

    public void returnToHub()
    {
        UIDashboardPanel hub = this.getPanel(UICentralHubPanel.class);

        if (hub != null && this.panels.panel != hub)
        {
            this.setPanel(hub);
        }
    }

    public void openAbout(UIContext context)
    {
        UIOverlay.addOverlay(context, new UIAboutModal(this), UIAboutModal.WIDTH, UIAboutModal.HEIGHT);
    }

    public void openChangelog(UIContext context)
    {
        UIChangelogView view = new UIChangelogView();

        view.full(this.overlay);
        this.overlay.add(view);
        this.overlay.resize();
    }

    public void openCentralHubTab()
    {
        if (ClassicTheme.on() && this.panels.panel instanceof UIEditorDashboardPanel editor)
        {
            editor.tabs.addTab();

            return;
        }

        this.globalTabs.openCentralHubTab();
    }

    public void syncGlobalTabs()
    {
        this.globalTabs.sync();
    }

    public UIDashboardPanels getPanels()
    {
        return this.panels;
    }

    @Override
    public boolean canPause()
    {
        return this.panels.panel != null && this.panels.panel.canPause();
    }

    @Override
    public boolean canRefresh()
    {
        return this.panels.panel != null && this.panels.panel.canRefresh();
    }

    @Override
    public void onOpen(UIBaseMenu oldMenu)
    {
        super.onOpen(oldMenu);

        mchorse.bbs_mod.audio.StudioMusicManager.get().setCategory(mchorse.bbs_mod.audio.StudioMusicManager.categoryOf(this.panels.panel));

        this.lastPerspective = MinecraftClient.getInstance().options.getPerspective();

        MinecraftClient.getInstance().options.setPerspective(Perspective.FIRST_PERSON);

        if (oldMenu != this)
        {
            this.panels.open();

            this.setPanel(this.panels.panel == null ? this.getPanel(UICentralHubPanel.class) : this.panels.panel);

            if (ClassicTheme.on() && this.panels.panel instanceof UICentralHubPanel)
            {
                this.openLastClassicTarget();
            }
        }

        BBSModClient.getCameraController().add(this.camera);

        Onboarding.dashboardOpened(this);
    }

    @Override
    public IUIElement getPointerOwner()
    {
        return this.orbitUI.isFreeLook() ? this.orbitUI : null;
    }

    @Override
    public void onClose(UIBaseMenu nextMenu)
    {
        super.onClose(nextMenu);

        mchorse.bbs_mod.audio.StudioMusicManager.get().stop();

        if (nextMenu != this)
        {
            this.panels.close();
        }

        this.orbit.reset();

        this.orbitUI.setFreeLook(false);

        BBSModClient.getCameraController().remove(this.camera);

        MinecraftClient.getInstance().options.setPerspective(this.lastPerspective);
    }

    @Override
    protected void closeMenu()
    {
        super.closeMenu();

        if (!this.main.isVisible())
        {
            this.main.setVisible(true);
        }
    }

    protected void registerPanels()
    {
        this.buildStep("central hub", () -> this.panels.registerPanel(new UICentralHubPanel(this), UIKeys.CENTRAL_HUB_TAB, Icons.LAYOUT));
        this.buildStep("morphing",() -> this.panels.registerPanel(new UIMorphingPanel(this), UIKeys.MORPHING_TITLE, Icons.MORPH));
        this.buildStep("film", () -> this.panels.registerHiddenPanel(new UIFilmPanel(this)));
        this.buildStep("catalyst", () -> this.panels.registerHiddenPanel(new UICatalystPanel(this)));
        this.buildStep("mmotion", () -> this.panels.registerHiddenPanel(new UIMMotionPanel(this)));
        this.buildStep("recap", () -> this.panels.registerHiddenPanel(new mchorse.bbs_mod.ui.recap.UIRecapPanel(this)));
        this.buildStep("model blocks", () -> this.panels.registerPanel(new UIModelBlockPanel(this), UIKeys.MODEL_BLOCKS_TITLE, Icons.BLOCK));
        this.buildStep("particles", () -> this.panels.registerHiddenPanel(new UIParticleSchemePanel(this)));
        this.buildStep("model editor", () -> this.panels.registerHiddenPanel(new UIModelEditorPanel(this)));
        this.buildStep("textures", () -> this.panels.registerHiddenPanel(new UITextureManagerPanel(this)));
        this.buildStep("audio", () -> this.panels.registerHiddenPanel(new UIAudioEditorPanel(this)));

        this.buildStep("ui sandbox", () -> this.panels.registerPanel(new UISandboxPanel(this), UIKeys.SANDBOX_TITLE, Icons.PLAY));

        this.buildStep("add-ons", () -> BBSMod.events.post(new RegisterDashboardPanelsEvent(this)));
    }

    private void buildStep(String name, Runnable step)
    {
        this.buildSteps.add(() ->
        {
            long start = System.nanoTime();

            step.run();

            System.out.println(String.format("Dashboard panel \"%s\" built in %.1f ms", name, (System.nanoTime() - start) / 1_000_000D));
        });
    }

    public boolean buildNextStep()
    {
        Runnable step = this.buildSteps.poll();

        if (step != null)
        {
            step.run();
        }

        return !this.buildSteps.isEmpty();
    }

    public boolean isFullyBuilt()
    {
        return this.buildSteps.isEmpty();
    }

    public void finishBuilding()
    {
        while (this.buildNextStep());
    }

    public <T> T getPanel(Class<T> clazz)
    {
        return this.panels.getPanel(clazz);
    }

    public void setPanel(UIDashboardPanel panel)
    {
        if (panel != null && UICentralHubScreen.isLocked(panel.getClass()))
        {
            if (this.context != null)
            {
                this.context.notifyError(UICentralHubScreen.lockReason(panel.getClass()));
            }

            if (this.panels.panel != null)
            {
                return;
            }

            panel = this.getPanel(UICentralHubPanel.class);
        }

        this.panels.setPanel(panel);
    }

    @Override
    public void update()
    {
        super.update();

        if (this.panels.panel != null)
        {
            this.panels.panel.update();
        }
    }

    @Override
    protected void preRenderMenu(UIRenderingContext context)
    {
        if (!this.main.isVisible())
        {
            if (this.panels.panel != null)
            {
                this.panels.panel.renderPanelBackground(this.context);
            }

            return;
        }

        if (this.panels.panel != null && this.panels.panel.needsBackground())
        {
            this.background(context);
        }
        else
        {
            context.batcher.gradientVBox(0, 0, this.width, this.height / 8, Colors.A25, 0);
            context.batcher.gradientVBox(0, this.height - this.height / 8, this.width, this.height, 0, Colors.A25);
        }
    }

    private void background(UIRenderingContext context)
    {
        Link background = BBSSettings.backgroundImage.get();
        int color = BBSSettings.backgroundColor.get();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (background == null)
        {
            context.batcher.box(0, 0, this.width, this.height, color);
        }
        else
        {
            context.batcher.texturedBox(context.getTextures().getTexture(background), color, 0, 0, this.width, this.height, 0, 0, this.width, this.height, this.width, this.height);
        }
    }

    @Override
    public void startRenderFrame(float tickDelta)
    {
        super.startRenderFrame(tickDelta);

        UIDashboardPanel current = this.panels.panel;
        boolean busy = (current instanceof UICatalystPanel catalyst && catalyst.isStudioBusy())
            || (current instanceof UIFilmPanel film && (film.isRunning() || (film.recorder != null && (film.recorder.isRecording() || film.recorder.isExporting()))))
            || (current instanceof mchorse.bbs_mod.ui.recap.UIRecapPanel recap && (recap.editor.isPlaying() || recap.editor.isExporting()));

        mchorse.bbs_mod.audio.StudioMusicManager.get().setDucked(busy);
        mchorse.bbs_mod.audio.StudioMusicManager.get().frame();

        if (this.panels.panel != null)
        {
            this.panels.panel.startRenderFrame(tickDelta);
        }
    }

    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        if (this.panels.panel != null)
        {
            this.panels.panel.renderInWorld(context);
        }
    }
}
