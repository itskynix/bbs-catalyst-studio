package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.cubic.model.config.ModelConfig;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.film.utils.undo.UIUndoHistoryOverlay;
import mchorse.bbs_mod.ui.forms.editors.UIFormUndoHandler;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.onboarding.TourAnchors;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.OverlayAnimation;
import mchorse.bbs_mod.ui.framework.elements.overlay.SlideState;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.elements.utils.UISplitter;
import mchorse.bbs_mod.ui.framework.elements.utils.UIUndoKeys;
import mchorse.bbs_mod.ui.model_editor.animate.UIAnimationEditor;
import mchorse.bbs_mod.ui.model_editor.animate.UIAnimationTimeline;
import mchorse.bbs_mod.ui.model_editor.paint.UIPaintEditor;
import mchorse.bbs_mod.ui.model_editor.paint.UIPaintToolbar;
import mchorse.bbs_mod.ui.model_editor.studio.UIStudioEditor;
import mchorse.bbs_mod.ui.model_editor.studio.UIStudioToolbar;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class UIModelEditorPanel extends UIDataDashboardPanel<ModelConfig>
{
    public enum Editor
    {
        MODEL(Icons.POSE, UIKeys.MODEL_EDITOR_STUDIO_MODE_MODEL, UIKeys.MODEL_EDITOR_OPEN_MODEL_EDITOR),
        PAINT(Icons.BRUSH, UIKeys.MODEL_EDITOR_STUDIO_MODE_PAINT, UIKeys.MODEL_EDITOR_STUDIO_TAB_PAINT),
        ANIMATE(Icons.GRAPH, UIKeys.MODEL_EDITOR_STUDIO_MODE_ANIMATE, UIKeys.MODEL_EDITOR_STUDIO_TAB_ANIMATE),
        CONFIG(Icons.GEAR, UIKeys.MODEL_EDITOR_STUDIO_MODE_CONFIG, UIKeys.MODEL_EDITOR_OPEN_CONFIG_EDITOR);

        public final Icon icon;
        public final IKey shortLabel;
        public final IKey label;

        Editor(Icon icon, IKey shortLabel, IKey label)
        {
            this.icon = icon;
            this.shortLabel = shortLabel;
            this.label = label;
        }
    }

    private static final int MODE_BAR_HEIGHT = 24;
    private static final int CLASSIC_MODE_BAR_HEIGHT = 20;

    private static int modeBarHeight()
    {
        return ClassicTheme.on() ? CLASSIC_MODE_BAR_HEIGHT : MODE_BAR_HEIGHT;
    }

    private static final Editor[] EDITORS = Editor.values();

    private static Editor lastEditor = Editor.MODEL;

    public UIElement pane;
    public UIModelEditorRenderer renderer;
    public UISplitter splitter;

    private final UIElement[] editors = new UIElement[EDITORS.length];
    private final UIButton[] modeButtons = new UIButton[EDITORS.length];
    private UIElement modeBar;
    private UIElement modeRow;
    private boolean classicLayoutApplied;

    private SlideState panelTransition;
    private int prevModeIndex = lastEditor.ordinal();
    private int activeModeIndex = lastEditor.ordinal();
    private double transitionProgress = 1D;

    private UIModelConfigEditor configEditor;

    private UIStudioEditor modelEditor;

    private UIPaintEditor paintEditor;
    private UIAnimationEditor animateEditor;

    private boolean modelDirty;

    private final List<String[]> renames = new ArrayList<>();

    private final ModelForm form = new ModelForm();

    private String pendingId;

    private ModelInstance bound;

    private UIElement miniPreview;

    private UIElement uvPane;
    public UISplitter uvSplitter;

    private UIIcon folderIcon;
    private UIIcon historyIcon;
    private UIIcon animationIcon;

    private UIFormUndoHandler undoHandler;

    private final Set<ModelConfig> hookedConfigs = Collections.newSetFromMap(new IdentityHashMap<>());

    private boolean preserveUndo;

    public UIModelEditorPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.pane = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int shift = UIModelEditorPanel.this.transitionShift();

                if (shift == 0)
                {
                    super.render(context);

                    return;
                }

                context.shiftX(-shift);

                try
                {
                    super.render(context);
                }
                finally
                {
                    context.shiftX(shift);
                }
            }
        };
        this.uvPane = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int shift = UIModelEditorPanel.this.transitionShift();

                if (shift == 0)
                {
                    super.render(context);

                    return;
                }

                context.shiftX(shift);

                try
                {
                    super.render(context);
                }
                finally
                {
                    context.shiftX(-shift);
                }
            }
        };

        TourAnchors.register("model_editor.preview", () -> this.renderer);
        TourAnchors.register("model_editor.settings", () -> this.pane);
        TourAnchors.register("model_editor.editors", () -> this.modeButtons[Editor.CONFIG.ordinal()], () -> this.modeButtons[Editor.MODEL.ordinal()]);

        this.renderer = new UIModelEditorRenderer()
            .target(this::shownTarget)
            .onPick(this::selectPick)
            .outlines(() -> lastEditor == Editor.MODEL ? this.modelEditor.outlines() : List.of())
            .selectedBone(() -> lastEditor == Editor.MODEL ? this.modelEditor.selectedBone() : (lastEditor == Editor.ANIMATE ? this.animateEditor.selectedBone() : null));
        this.renderer.form = this.form;

        this.uvSplitter = new UISplitter("model_editor.uv_split", false, 200);
        this.uvSplitter.measure(this.editor).range(160, () -> (float) (this.editor.area.w - this.splitter.getPixels() - 160)).onChange(() ->
        {
            this.layoutPanes();
            this.resize();
        });

        this.splitter = new UISplitter("model_editor.split", false, 220).fromEnd();
        this.splitter.measure(this.editor).range(160, () -> (float) (this.editor.area.w - 160)).onChange(() ->
        {
            this.layoutPanes();
            this.resize();
        });

        this.createModeBar();
        this.createEditors();
        this.layoutPanes();

        this.miniPreview = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int x1 = this.area.x;
                int y1 = this.area.y;
                int x2 = this.area.ex();
                int y2 = this.area.ey();

                context.batcher.box(x1, y1, x2, y2, ClassicTheme.on() ? ClassicTheme.BLACK : BBSSettings.deepSurface());
                FormUtilsClient.renderUI(UIModelEditorPanel.this.form, context, x1, y1, x2, y2);
                context.batcher.outline(x1, y1, x2, y2, ClassicTheme.on() ? ClassicTheme.LINE : Colors.setA(Colors.WHITE, 0.2F));

                super.render(context);
            }

            @Override
            public boolean subMouseClicked(UIContext context)
            {
                return this.area.isInside(context);
            }
        };
        this.miniPreview.relative(this.renderer).x(1F, -6).y(6).wh(64, 64).anchor(1F, 0F);
        this.renderer.add(this.miniPreview);

        this.uvPane.add(this.modelEditor.uvPanel().full(this.uvPane), this.paintEditor.canvasPanel().full(this.uvPane));
        this.renderer.paintHandler(this.paintEditor);

        this.editor.add(this.modeBar, this.uvPane, this.pane, this.modelEditor.toolbar(), this.paintEditor.toolbar(), this.animateEditor.timeline(), this.renderer, this.splitter, this.uvSplitter);

        this.showEditor(lastEditor);
        this.syncPreview();

        this.openOverlay.tooltip(UIKeys.FORMS_EDITOR_MODEL_PICK_MODEL);

        this.folderIcon = new UIIcon(Icons.FOLDER, (b) -> this.openModelFolder());
        this.folderIcon.tooltip(UIKeys.FORMS_CATEGORIES_CONTEXT_OPEN_MODEL_FOLDER);

        this.historyIcon = new UIIcon(Icons.UNDO, (b) -> this.openHistory());
        this.historyIcon.tooltip(UIKeys.MODEL_EDITOR_OPEN_HISTORY);

        this.animationIcon = new UIIcon(Icons.PLAY, (b) -> this.openAnimations());
        this.animationIcon.tooltip(UIKeys.MODEL_EDITOR_ANIMATION_PLAY);

        this.actions()
            .action(this.folderIcon)
            .action(this.historyIcon)
            .action(this.animationIcon);

        this.mountLanding();

        this.add(new UIUndoKeys(this::undo, this::redo).full(this));

        this.onAppear(this::ensureCurrentTabLoaded);
        this.onOpen(this::ensureCurrentTabLoaded);

        this.registerKeybinds();

        this.fill(null);
    }

    private void createModeBar()
    {
        this.modeBar = new UIElement();
        this.modeBar.add(new UIRenderable((context) ->
        {
            context.batcher.box(this.modeBar.area.x, this.modeBar.area.y, this.modeBar.area.ex(), this.modeBar.area.ey(), ClassicTheme.on() ? ClassicTheme.BAR : BBSSettings.chromeSurface());

            if (!ClassicTheme.on())
            {
                context.batcher.box(this.modeBar.area.x, this.modeBar.area.ey() - 1, this.modeBar.area.ex(), this.modeBar.area.ey(), Colors.setA(Colors.WHITE, 0.14F));
            }

            float t = (float) Math.max(0D, Math.min(1D, this.transitionProgress));
            float idx = this.prevModeIndex + (this.activeModeIndex - this.prevModeIndex) * t;
            int barX = Math.round(this.modeBar.area.x + 6 + idx * 108F);

            if (!ClassicTheme.on())
            {
                context.batcher.box(barX, this.modeBar.area.ey() - 2, barX + 104, this.modeBar.area.ey(), BBSSettings.primaryColor.get());
            }
        }));

        UIElement row = UI.row(4, 0, 18);

        for (Editor pick : EDITORS)
        {
            UIButton button = new mchorse.bbs_mod.ui.model_editor.UIModeTab(pick.icon, pick.shortLabel, (b) -> this.openEditor(pick));
            IKey tip = pick == Editor.CONFIG ? pick.label : () -> (this.isModelEditable() ? pick.label : UIKeys.MODEL_EDITOR_OPEN_MODEL_EDITOR_UNAVAILABLE).get();

            button.tooltip(tip, Direction.BOTTOM);
            button.w(104).h(18);
            ((mchorse.bbs_mod.ui.model_editor.UIModeTab) button).slantLeft = pick.ordinal() > 0;
            this.modeButtons[pick.ordinal()] = button;
            row.add(button);
        }

        row.relative(this.modeBar).x(6).y(3).w(EDITORS.length * 108).h(18);
        this.modeRow = row;
        this.modeBar.add(row);
    }

    private void createEditors()
    {
        this.configEditor = new UIModelConfigEditor(this);
        this.modelEditor = new UIStudioEditor(this);
        this.paintEditor = new UIPaintEditor(this);
        this.animateEditor = new UIAnimationEditor(this);

        this.editors[Editor.MODEL.ordinal()] = this.modelEditor;
        this.editors[Editor.PAINT.ordinal()] = this.paintEditor;
        this.editors[Editor.ANIMATE.ordinal()] = this.animateEditor;
        this.editors[Editor.CONFIG.ordinal()] = this.configEditor;

        for (Editor pick : EDITORS)
        {
            UIElement element = this.editorPane(pick);

            element.full(this.pane);
            this.pane.add(element);
        }
    }

    private UIElement editorPane(Editor editor)
    {
        return this.editors[editor.ordinal()];
    }

    private void openEditor(Editor editor)
    {
        this.startPanelTransition(lastEditor, editor);
        this.showEditor(editor);
        this.refreshPreview();
    }

    private void startPanelTransition(Editor from, Editor to)
    {
        this.prevModeIndex = from == null ? 0 : from.ordinal();
        this.activeModeIndex = to == null ? 0 : to.ordinal();

        if (!OverlayAnimation.isEnabled())
        {
            this.panelTransition = null;
            this.transitionProgress = 1D;

            return;
        }

        this.panelTransition = SlideState.opening();
        this.transitionProgress = 0D;
    }

    private int transitionShift()
    {
        if (this.panelTransition == null)
        {
            return 0;
        }

        return (int) Math.round((1D - this.transitionProgress) * 28D);
    }

    private void ensureCurrentTabLoaded()
    {
        String tabId = this.tabs.getCurrentId();

        if (tabId == null)
        {
            return;
        }

        if (this.data == null || !tabId.equals(this.data.getId()) || this.bound == null || !this.editor.isVisible())
        {
            this.pendingId = tabId;
            this.tryLoadPending();
        }
    }

    private void showEditor(Editor editor)
    {
        lastEditor = editor;

        if (this.renderer != null && this.paintEditor != null)
        {
            this.renderer.setTexelGrid(editor == Editor.PAINT && this.paintEditor.isShowGrid());
        }

        for (Editor pick : EDITORS)
        {
            this.editorPane(pick).setVisible(pick == editor);

            if (this.modeButtons[pick.ordinal()] != null)
            {
                this.modeButtons[pick.ordinal()].primaryStyle = (pick == editor);
            }
        }
    }

    private void cycleEditor()
    {
        this.openEditor(EDITORS[MathUtils.cycler(lastEditor.ordinal() + (Window.isShiftPressed() ? -1 : 1), 0, EDITORS.length - 1)]);
        UIUtils.playClick();
    }

    public void syncPreview()
    {
        boolean inModel = lastEditor == Editor.MODEL;
        boolean inPaint = lastEditor == Editor.PAINT;
        boolean inAnimate = lastEditor == Editor.ANIMATE;

        if (!inAnimate && this.animateEditor != null)
        {
            this.animateEditor.stopPlayback();
        }

        this.miniPreview.setVisible(!inModel && !inPaint && !inAnimate);
        this.uvPane.setVisible(inModel || inPaint);
        this.modelEditor.uvPanel().setVisible(inModel);
        this.paintEditor.canvasPanel().setVisible(inPaint);
        this.modelEditor.toolbar().setVisible(inModel);
        this.paintEditor.toolbar().setVisible(inPaint);
        this.animateEditor.timeline().setVisible(inAnimate);
        this.layoutPanes();

        ModelFormRenderer renderer = this.formRenderer();

        if (renderer != null)
        {
            renderer.setRest(inModel || inPaint);
        }

        this.renderer.setCubePicking(inModel);
        this.renderer.setPaintMode(inPaint);
        this.renderer.setShowSkeleton(inAnimate || (inModel && this.modelEditor.isSkeletonVisible()));
        this.syncAnimatePreview();

        if (lastEditor == Editor.CONFIG)
        {
            this.configEditor.applyPreview();

            return;
        }

        this.renderer.setProceduralPreview(-1);
        this.renderer.setFirstPerson(false);
        this.renderer.setEquipment(false, false);
        this.renderer.getEntity().setSneaking(false);
    }

    public void syncAnimatePreview()
    {
        if (lastEditor == Editor.ANIMATE && this.animateEditor != null)
        {
            this.renderer.setAnimationPreview(this.animateEditor.getPreviewAnimation(), this.animateEditor.getPreviewTick());
        }
        else
        {
            this.renderer.clearAnimationPreview();
        }
    }

    public void refreshPreview()
    {
        this.syncPreview();
        this.layoutPanes();
        this.resize();
    }

    public ModelInstance getInstance()
    {
        return this.bound;
    }

    private ModelSlotTarget shownTarget()
    {
        if (lastEditor == Editor.CONFIG)
        {
            return this.configEditor.shownTarget();
        }

        if (lastEditor == Editor.ANIMATE)
        {
            return this.animateEditor.shownTarget();
        }

        return lastEditor == Editor.MODEL ? this.modelEditor.shownTarget() : null;
    }

    private boolean selectPick(String bone, int cube)
    {
        if (lastEditor == Editor.CONFIG)
        {
            return this.configEditor.selectBone(bone);
        }

        if (lastEditor == Editor.ANIMATE)
        {
            return this.animateEditor.selectBone(bone);
        }

        return lastEditor == Editor.MODEL && this.modelEditor.selectPick(bone, cube);
    }

    private boolean isModelEditable()
    {
        return this.bound != null && this.bound.isEditable();
    }

    private void layoutPanes()
    {
        int splitWidth = this.splitter.getPixels();
        int uvWidth = this.uvPane.isVisible() ? this.uvSplitter.getPixels() : 0;
        boolean classic = ClassicTheme.on();
        boolean classicModel = classic && this.modelEditor.toolbar().isVisible();
        int topBarHeight = this.modelEditor.toolbar().isVisible()
            ? UIStudioToolbar.height()
            : (this.paintEditor.toolbar().isVisible() ? UIPaintToolbar.HEIGHT : 0);
        int timelineHeight = this.animateEditor.timeline().isVisible() ? UIAnimationTimeline.HEIGHT : 0;
        int modeY = modeBarHeight();
        int contentTop = modeY + topBarHeight;
        int columnTop = classicModel ? contentTop : modeY;

        this.modeBar.relative(this.editor).x(0).y(0).w(1F).h(modeY);

        if (this.modeRow != null)
        {
            if (classic)
            {
                this.modeRow.relative(this.modeBar).x(4).y(0).w(EDITORS.length * 92).h(20);

                for (UIButton button : this.modeButtons)
                {
                    if (button != null)
                    {
                        button.w(88).h(20);
                    }
                }
            }
            else
            {
                this.modeRow.relative(this.modeBar).x(6).y(3).w(EDITORS.length * 108).h(18);

                for (UIButton button : this.modeButtons)
                {
                    if (button != null)
                    {
                        button.w(104).h(18);
                    }
                }
            }
        }

        int uvHeight = classicModel ? Math.min(uvWidth, (this.editor.area.h - contentTop) * 45 / 100) : 0;

        this.pane.relative(this.editor).x(1F, -splitWidth).y(columnTop).w(splitWidth).h(1F, -columnTop);
        this.splitter.relative(this.editor).x(1F, -splitWidth).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        if (classicModel)
        {
            this.uvPane.relative(this.editor).x(0).y(1F, -uvHeight).w(uvWidth).h(uvHeight);
        }
        else
        {
            this.uvPane.relative(this.editor).x(0).y(modeY).w(uvWidth).h(1F, -modeY);
        }

        this.modelEditor.arrangeClassic(this.editor, columnTop, uvWidth, uvHeight);
        this.uvSplitter.relative(this.editor).x(uvWidth).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.uvSplitter.setVisible(uvWidth > 0);

        if (classicModel)
        {
            this.modelEditor.toolbar().relative(this.editor).x(0).y(modeY).w(1F).h(topBarHeight);
        }
        else
        {
            this.modelEditor.toolbar().relative(this.editor).x(uvWidth).y(modeY).w(1F, -splitWidth - uvWidth).h(topBarHeight);
        }
        this.paintEditor.toolbar().relative(this.editor).x(uvWidth).y(modeY).w(1F, -splitWidth - uvWidth).h(topBarHeight);
        this.animateEditor.timeline().relative(this.editor).x(uvWidth).y(1F, -timelineHeight).w(1F, -splitWidth - uvWidth).h(timelineHeight);

        if (!this.renderer.isFirstPerson())
        {
            this.renderer.relative(this.editor).x(uvWidth).y(contentTop).w(1F, -splitWidth - uvWidth).h(1F, -contentTop - timelineHeight);

            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        float aspect = mc.getWindow().getFramebufferWidth() / (float) Math.max(1, mc.getWindow().getFramebufferHeight());
        int roomW = Math.max(1, this.editor.area.w - splitWidth - uvWidth);
        int roomH = Math.max(1, this.editor.area.h - contentTop - timelineHeight);
        int w = roomW;
        int h = Math.round(w / aspect);

        if (h > roomH)
        {
            h = roomH;
            w = Math.round(h * aspect);
        }

        this.renderer.relative(this.editor).x(uvWidth + (roomW - w) / 2).y(contentTop + (roomH - h) / 2).w(w).h(h);
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.renderer.isFirstPerson())
        {
            this.layoutPanes();
            this.renderer.resize();
        }
    }

    private void registerKeybinds()
    {
        IKey category = UIKeys.MODEL_EDITOR_TITLE;
        Supplier<Boolean> open = () -> this.data != null;

        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_EDITORS, this::cycleEditor).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_FIND_BONE, this::findBone).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_OPEN_HISTORY, this::openHistory).active(open).category(category);
    }

    private void findBone()
    {
        this.showEditor(Editor.CONFIG);
        this.configEditor.findBone();
    }

    @Override
    public void render(UIContext context)
    {
        this.ensureCurrentTabLoaded();
        this.tryLoadPending();

        if (ClassicTheme.on() != this.classicLayoutApplied)
        {
            this.classicLayoutApplied = ClassicTheme.on();
            this.layoutPanes();
            this.resize();
        }

        if (this.panelTransition != null)
        {
            boolean done = this.panelTransition.update();

            this.transitionProgress = this.panelTransition.shown();

            if (done)
            {
                this.panelTransition = null;
                this.transitionProgress = 1D;
            }
        }

        if (this.animateEditor != null)
        {
            this.animateEditor.timeline().setSlideY(this.transitionShift());
        }

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());

        BBSSettings.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = false;
        }

        if (this.editor.isVisible() && !this.uvPane.isVisible())
        {
            int size = 120;

            context.batcher.clip(this.editor.area, context);
            if (!ClassicTheme.on())
            {
                SlantedShapes.watermark(context, Icons.POSE, this.editor.area.x - size / 5, this.editor.area.ey() - size, size, 0.08F);
            }
            context.batcher.unclip(context);
        }
    }

    @Override
    public ContentType getType()
    {
        return ContentType.MODELS;
    }

    @Override
    public Icon getTabIcon(String id)
    {
        return id == null ? Icons.SEARCH : Icons.POSE;
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.MODEL_EDITOR_TITLE;
    }

    @Override
    public IKey getListLabel()
    {
        return UIKeys.MODEL_EDITOR_LANDING_LIST;
    }

    @Override
    public IKey getCreateLabel()
    {
        return UIKeys.MODEL_EDITOR_LANDING_NEW;
    }

    @Override
    public void requestData(String id)
    {
        this.pendingId = id;
        this.tryLoadPending();
    }

    @Override
    public void update()
    {
        super.update();

        this.tryLoadPending();
        this.checkReload();

        if (this.undoHandler != null)
        {
            this.undoHandler.submitUndo();
        }
    }

    private void checkReload()
    {
        if (this.data == null || this.bound == null || this.pendingId != null)
        {
            return;
        }

        String id = this.form.model.get();

        if (id == null || id.isEmpty())
        {
            return;
        }

        ModelInstance instance = BBSModClient.getModels().getModel(id);

        if (instance != null && instance != this.bound)
        {
            this.preserveUndo = true;
            this.hookedConfigs.remove(this.data);
            this.bound = instance;
            this.fill(instance.config);
        }
    }

    private void tryLoadPending()
    {
        if (this.pendingId == null)
        {
            return;
        }

        ModelInstance instance = BBSModClient.getModels().getModel(this.pendingId);

        if (instance != null)
        {
            this.bound = instance;
            this.form.model.set(this.pendingId);
            this.pendingId = null;
            this.fill(instance.config);
        }
    }

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        return new UIModelOverlayPanel(this.getTitle(), this, this::pickData);
    }

    @Override
    protected void fillData(ModelConfig data)
    {
        if (data == null)
        {
            this.bound = null;
        }

        this.setupUndo(data);
        this.fillEditors();

        this.modelDirty = false;
        this.renames.clear();

        boolean open = data != null;
        boolean editable = this.isModelEditable();

        if (open && !editable && lastEditor != Editor.CONFIG)
        {
            this.openEditor(Editor.CONFIG);
        }

        for (Editor pick : EDITORS)
        {
            boolean enabled = open && (pick == Editor.CONFIG || editable);

            if (this.modeButtons[pick.ordinal()] != null)
            {
                this.modeButtons[pick.ordinal()].setEnabled(enabled);
                this.modeButtons[pick.ordinal()].primaryStyle = (pick == lastEditor);
            }
        }

        for (UIIcon icon : new UIIcon[] {this.folderIcon, this.historyIcon, this.animationIcon})
        {
            if (icon != null)
            {
                icon.setEnabled(open);
            }
        }

        if (open)
        {
            this.syncPreview();
            this.layoutPanes();
            this.resize();
            this.startPanelTransition(lastEditor, lastEditor);
        }
    }

    public void reloadAllEditors()
    {
        this.fillEditors();
        this.refresh();
    }

    private void fillEditors()
    {
        this.configEditor.fill(this.data);
        this.modelEditor.fill(this.bound);
        this.paintEditor.fill(this.bound);
        this.animateEditor.fill(this.bound);
    }

    @Override
    public void forceSave()
    {
        super.forceSave();

        if (this.paintEditor != null && this.paintEditor.isDirty())
        {
            this.paintEditor.saveTexture();
        }

        if (this.modelDirty && this.bound != null && BBSModClient.getModels().saveModel(this.bound, this.renames))
        {
            this.modelDirty = false;
            this.renames.clear();
        }
    }

    public void modelStructureChanged()
    {
        if (this.bound != null && this.bound.getModel() instanceof Model model)
        {
            model.initialize();
        }

        this.refresh();
        this.fillEditors();
    }

    public void renameBone(String from, String to)
    {
        if (this.bound == null || !(this.bound.getModel() instanceof Model model))
        {
            return;
        }

        ModelGroup group = model.getGroup(from);

        if (group == null)
        {
            return;
        }

        group.id = to;
        model.initialize();
        this.data.renameBone(from, to);
        this.renameAnimations(from, to);
    }

    public void markModelEdited()
    {
        this.modelDirty = true;
    }

    public void pushModelEdit(ModelEditUndo undo)
    {
        if (this.undoHandler != null)
        {
            this.undoHandler.getUndoManager().pushUndo(undo);
        }

        this.markModelEdited();
    }

    public void closeModelEdit()
    {
        if (this.undoHandler != null)
        {
            this.undoHandler.getUndoManager().markLastUndoNoMerging();
        }
    }

    public void restoreModel(MapType model, MapType config)
    {
        if (this.bound != null && this.bound.getModel() instanceof Model live)
        {
            live.reload(model);
        }

        if (config != null && this.data != null)
        {
            this.data.fromData(config);
            this.data.rebuild();
        }

        this.markModelEdited();
    }

    public void renameAnimations(String from, String to)
    {
        if (this.bound == null)
        {
            return;
        }

        for (Animation animation : this.bound.animations.getAll())
        {
            AnimationPart part = animation.parts.remove(from);

            if (part != null)
            {
                animation.parts.put(to, part);
            }
        }

        this.renames.add(new String[] {from, to});
        this.markModelEdited();
    }

    private void openHistory()
    {
        if (this.data == null || this.undoHandler == null)
        {
            return;
        }

        UIOverlay.addOverlay(this.getContext(), new UIUndoHistoryOverlay(UIKeys.MODEL_EDITOR_HISTORY_TITLE, this.undoHandler.getUndoManager(), () -> this.data, this::afterUndo), 200, 0.6F);
    }

    private void setupUndo(ModelConfig data)
    {
        if (data == null)
        {
            return;
        }

        if (this.undoHandler == null)
        {
            this.undoHandler = new UIFormUndoHandler(this);
        }
        else if (!this.preserveUndo)
        {
            this.undoHandler.reset();
        }

        this.preserveUndo = false;

        if (this.hookedConfigs.add(data))
        {
            data.preCallback(this.undoHandler::handlePreValues);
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

    public void undo()
    {
        if (lastEditor == Editor.PAINT && this.paintEditor != null && this.paintEditor.undo())
        {
            UIUtils.playClick();

            return;
        }

        if (lastEditor == Editor.ANIMATE && this.animateEditor != null && this.animateEditor.undo())
        {
            UIUtils.playClick();

            return;
        }

        if (this.data != null && this.undoHandler != null && this.undoHandler.getUndoManager().undo(this.data))
        {
            this.afterUndo();
            UIUtils.playClick();
        }
    }

    public void redo()
    {
        if (lastEditor == Editor.PAINT && this.paintEditor != null && this.paintEditor.redo())
        {
            UIUtils.playClick();

            return;
        }

        if (lastEditor == Editor.ANIMATE && this.animateEditor != null && this.animateEditor.redo())
        {
            UIUtils.playClick();

            return;
        }

        if (this.data != null && this.undoHandler != null && this.undoHandler.getUndoManager().redo(this.data))
        {
            this.afterUndo();
            UIUtils.playClick();
        }
    }

    private void afterUndo()
    {
        this.data.rebuild();
        this.refresh();
        this.fillEditors();
    }

    private void openModelFolder()
    {
        String id = this.form.model.get();

        if (id != null && !id.isEmpty())
        {
            UIUtils.openFolder(BBSMod.getAssetsPath(ModelManager.MODELS_PREFIX + id + "/"));
        }
    }

    private void openAnimations()
    {
        if (this.bound == null)
        {
            return;
        }

        List<String> names = new ArrayList<>();

        if (this.bound.animations != null)
        {
            for (Animation animation : this.bound.animations.getAll())
            {
                names.add(animation.id);
            }
        }

        names.sort(String::compareToIgnoreCase);

        this.getContext().replaceContextMenu((menu) ->
        {
            if (names.isEmpty())
            {
                menu.action(Icons.NONE, UIKeys.MODEL_EDITOR_ANIMATION_NONE, () -> {});
            }

            for (String name : names)
            {
                menu.action(Icons.PLAY, IKey.raw(name), () -> this.playAnimation(name));
            }

            menu.action(Icons.REFRESH, UIKeys.MODEL_EDITOR_ANIMATION_RESET, this::resetAnimator);
        });
    }

    private void playAnimation(String name)
    {
        ModelFormRenderer renderer = this.formRenderer();

        if (renderer != null && renderer.getAnimator() != null)
        {
            renderer.getAnimator().playAnimation(name);
        }
    }

    private ModelFormRenderer formRenderer()
    {
        return FormUtilsClient.getRenderer(this.form) instanceof ModelFormRenderer renderer ? renderer : null;
    }

    public void refresh()
    {
        if (this.bound == null)
        {
            return;
        }

        this.bound.invalidateWelds();
        this.bound.delete();
        this.bound.setup();
        this.resetAnimator();
    }

    private void resetAnimator()
    {
        ModelFormRenderer renderer = this.formRenderer();

        if (renderer != null)
        {
            renderer.resetAnimator();
        }
    }

    @Override
    protected void mountLanding()
    {
        this.landing = new UIModelHubScreen(this);

        this.add(this.layoutUnderTopBar(this.landing));

        this.syncLanding();
    }
}
