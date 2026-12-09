package mchorse.bbs_mod.ui.particles;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.vfx.presets.LegacyParticleConverter;
import mchorse.bbs_mod.particles.vfx.presets.VfxTemplates;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.onboarding.TourAnchors;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UIUndoKeys;
import mchorse.bbs_mod.ui.particles.vfx.UIVfxEditor;
import mchorse.bbs_mod.ui.particles.vfx.UIVfxTemplateOverlay;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeAppearanceSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeCollisionSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeCurvesSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeExpirationSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeGeneralSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeInitializationSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeLifetimeSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeLightingSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeMotionSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeRotationSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeRateSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeShapeSection;
import mchorse.bbs_mod.ui.particles.sections.UIParticleSchemeSpaceSection;
import mchorse.bbs_mod.ui.particles.utils.MolangSyntaxHighlighter;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.utils.IOUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.undo.IUndo;
import mchorse.bbs_mod.utils.undo.UndoManager;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class UIParticleSchemePanel extends UIDataDashboardPanel<ParticleScheme>
{
    public static final Link PARTICLE_PLACEHOLDER = Link.assets("particles/default_placeholder.json");

    public UITextEditor textEditor;
    public UIParticleSchemeRenderer renderer;
    public UIVfxEditor vfxEditor;
    public UIElement legacyConvertBar;
    public UIScrollView generalView;
    public UIScrollView emitterView;
    public UIScrollView particleView;
    public UIScrollView appearanceView;
    public UIDockLayout dock;

    public List<UIParticleSchemeSection> sections = new ArrayList<>();

    private UICopyPasteController layoutPresetsController;
    private String molangId;

    private UndoManager<ParticleScheme> undoManager;
    private MapType undoSnapshot;
    private final Timer undoCheckTimer = new Timer(400);
    private boolean applyingUndo;

    public UIParticleSchemePanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.renderer = new UIParticleSchemeRenderer();

        this.textEditor = new UITextEditor(null).highlighter(new MolangSyntaxHighlighter());
        this.textEditor.background();

        this.generalView = this.createSectionView();
        this.emitterView = this.createSectionView();
        this.particleView = this.createSectionView();
        this.appearanceView = this.createSectionView();

        this.dock = new UIDockLayout();
        this.dock.relative(this.editor).w(1F).h(1F);
        this.dock.source(this.createLayoutSource())
            .locked(!BBSSettings.editorLayoutSettings.isDockUnlocked(ValueEditorLayout.PARTICLE))
            .frameless("preview")
            .gate(() -> this.data != null);
        this.dock.addPanel("general", this.generalView, Icons.GEAR, UIKeys.SNOWSTORM_PANELS_GENERAL);
        this.dock.addPanel("emitter", this.emitterView, Icons.BUBBLE, UIKeys.SNOWSTORM_PANELS_EMITTER);
        this.dock.addPanel("particle", this.particleView, Icons.PARTICLE, UIKeys.SNOWSTORM_PANELS_PARTICLE);
        this.dock.addPanel("appearance", this.appearanceView, Icons.MATERIAL, UIKeys.SNOWSTORM_PANELS_APPEARANCE);
        this.dock.addPanel("molang", this.textEditor, Icons.CODE, UIKeys.SNOWSTORM_PANELS_MOLANG);
        this.dock.addPanel("preview", this.renderer, Icons.VIDEO_CAMERA, UIKeys.SNOWSTORM_PANELS_PREVIEW);

        TourAnchors.register("particles.preview", () -> this.renderer);
        TourAnchors.register("particles.sections", () -> this.generalView, () -> this.emitterView, () -> this.particleView, () -> this.appearanceView);
        TourAnchors.register("particles.molang", () -> this.textEditor);
        this.dock.mount();

        this.vfxEditor = new UIVfxEditor();
        this.vfxEditor.relative(this.editor).w(1F).h(1F);
        this.vfxEditor.setVisible(false);

        this.legacyConvertBar = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int x = this.area.x;
                int y = this.area.y;
                int ex = this.area.ex();
                int ey = this.area.ey();

                context.batcher.box(x, y, ex, ey, 0xFF1D1A12);
                context.batcher.outline(x, y, ex, ey, 0xFFF59E0B);

                super.render(context);
            }
        };
        this.legacyConvertBar.relative(this.editor).x(0).y(0).w(1F).h(30);
        this.legacyConvertBar.setVisible(false);

        UIButton convertBtn = new UIButton(UIKeys.VFX_LEGACY_CONVERT, (b) -> this.convertLegacyToVfx());
        convertBtn.w(150);

        UIElement barRow = UI.row(6, 4, 22, UI.label(UIKeys.VFX_LEGACY_BANNER, 22).labelAnchor(0, 0.5F), convertBtn);
        barRow.relative(this.legacyConvertBar).x(8).y(4).w(1F, -16).h(22);
        this.legacyConvertBar.add(barRow);

        this.editor.add(this.dock, this.legacyConvertBar, this.vfxEditor);

        this.mountLanding();

        this.add(new UIUndoKeys(this::undo, this::redo).full(this));

        this.overlay.namesList.setFileIcon(Icons.PARTICLE);

        UIIcon restart = new UIIcon(Icons.TRASH, (b) ->
        {
            this.renderer.setScheme(this.data);
        });
        restart.tooltip(UIKeys.SNOWSTORM_RESTART_EMITTER);

        this.layoutPresetsController = new UICopyPasteController(PresetManager.PARTICLE_LAYOUTS, "_CopyParticleLayout")
            .supplier(this::getLayoutPresetData)
            .consumer(this::applyLayoutFromPreset);

        UIIcon presets = new UIIcon(Icons.LAYOUT, (b) ->
        {
            UIContext context = this.getContext();

            this.layoutPresetsController.openPresets(context, context.mouseX, context.mouseY);
        });
        presets.tooltip(UIKeys.FILM_LAYOUT_PRESETS);

        UIIcon lock = new UIIcon(() -> this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.toggleLayoutLock());
        lock.tooltip(() -> (this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK).get());

        UIIcon resetLayout = new UIIcon(Icons.REFRESH, (b) -> this.dock.resetLayout());
        resetLayout.tooltip(UIKeys.FILM_LAYOUT_RESET);

        this.actions()
            .action(restart)
            .action(presets)
            .action(resetLayout)
            .layout(lock, this.dock::isLocked);

        this.keys().register(Keys.FILM_CONTROLLER_NEXT_DOCK_TAB, () ->
        {
            if (this.dock.cycleDockStackTab(1))
            {
                UIUtils.playClick();
            }
        }).category(UIKeys.SNOWSTORM_TITLE);
        this.keys().register(Keys.FILM_CONTROLLER_PREV_DOCK_TAB, () ->
        {
            if (this.dock.cycleDockStackTab(-1))
            {
                UIUtils.playClick();
            }
        }).category(UIKeys.SNOWSTORM_TITLE);
        this.keys().register(Keys.DOCK_MAXIMIZE, () ->
        {
            if (this.dock.toggleMaximizeUnderCursor())
            {
                UIUtils.playClick();
            }
        }).category(UIKeys.SNOWSTORM_TITLE);
        this.keys().register(Keys.DOCK_UNDO_LAYOUT, () ->
        {
            if (this.dock.undoLayout())
            {
                UIUtils.playClick();
            }
        }).category(UIKeys.SNOWSTORM_TITLE);

        this.addSection(this.generalView, new UIParticleSchemeGeneralSection(this));
        this.addSection(this.generalView, new UIParticleSchemeCurvesSection(this));
        this.addSection(this.generalView, new UIParticleSchemeSpaceSection(this));
        this.addSection(this.generalView, new UIParticleSchemeInitializationSection(this));
        this.addSection(this.emitterView, new UIParticleSchemeRateSection(this));
        this.addSection(this.emitterView, new UIParticleSchemeLifetimeSection(this));
        this.addSection(this.emitterView, new UIParticleSchemeShapeSection(this));
        UIParticleSchemeMotionSection motionSection = new UIParticleSchemeMotionSection(this);
        UIParticleSchemeRotationSection rotationSection = new UIParticleSchemeRotationSection(this);

        motionSection.link(rotationSection);
        rotationSection.link(motionSection);

        this.addSection(this.particleView, motionSection);
        this.addSection(this.particleView, rotationSection);
        this.addSection(this.particleView, new UIParticleSchemeExpirationSection(this));
        this.addSection(this.appearanceView, new UIParticleSchemeAppearanceSection(this));
        this.addSection(this.appearanceView, new UIParticleSchemeLightingSection(this));
        this.addSection(this.appearanceView, new UIParticleSchemeCollisionSection(this));

        this.fill(null);

        this.onAppear(this.textEditor::updateHighlighter);
        this.onClose(this::clearParticles);
    }

    private void clearParticles()
    {
        if (this.renderer.emitter != null)
        {
            this.renderer.emitter.particles.clear();
        }

        if (this.vfxEditor != null)
        {
            this.vfxEditor.clearParticles();
        }
    }

    private void convertLegacyToVfx()
    {
        if (this.data == null || this.data.isVfx())
        {
            return;
        }

        this.data.vfxSystem = LegacyParticleConverter.convert(this.data);
        this.data.identifier = this.data.vfxSystem.name;
        this.fill(this.data);
        this.forceSave();
    }

    @Override
    public void addNewData(UIContext context)
    {
        String suggested = this.suggestNewEffectName();
        UIVfxTemplateOverlay templateOverlay = new UIVfxTemplateOverlay(suggested, (name, template) ->
        {
            this.save();
            this.overlay.namesList.addFile(name);

            ParticleScheme created = (ParticleScheme) this.getType().getRepository().create(name, VfxTemplates.create(template, name).toData());

            this.fill(created);
            this.forceSave();
        });

        UIOverlay.addOverlay(context, templateOverlay, 660, 460);
    }

    private String suggestNewEffectName()
    {
        int i = 1;

        while (i < 9999)
        {
            String candidate = "vfx_" + i;

            if (!this.overlay.namesList.hasInHierarchy(candidate))
            {
                return candidate;
            }

            i++;
        }

        return "vfx_effect";
    }

    public void editMoLang(String id, Consumer<String> callback, MolangExpression expression)
    {
        this.molangId = id;
        this.textEditor.callback = callback;
        this.textEditor.setText(expression == null ? "" : expression.toString());
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.SNOWSTORM_TITLE;
    }

    @Override
    public IKey getCreateLabel()
    {
        return UIKeys.SNOWSTORM_LANDING_NEW;
    }

    @Override
    public IKey getListLabel()
    {
        return UIKeys.SNOWSTORM_LANDING_LIST;
    }

    @Override
    public ContentType getType()
    {
        return ContentType.PARTICLES;
    }

    @Override
    public Icon getTabIcon(String id)
    {
        return id == null ? Icons.SEARCH : Icons.PARTICLE;
    }

    public void dirty()
    {
        if (this.data != null && this.data.isVfx())
        {
            if (this.vfxEditor != null && this.vfxEditor.preview.vfxRunner != null)
            {
                this.vfxEditor.preview.vfxRunner.syncEmittersStructure();
            }

            return;
        }

        this.renderer.emitter.setupVariables();
    }

    @Override
    public void update()
    {
        super.update();

        if (this.data != null && this.undoManager != null && this.undoCheckTimer.checkRepeat())
        {
            MapType current = ParticleScheme.toData(this.data);

            if (!current.equals(this.undoSnapshot))
            {
                this.undoManager.pushUndo(new SchemeSnapshotUndo(this.undoSnapshot, current));
                this.undoSnapshot = current;
            }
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
        if (this.data != null && this.undoManager != null && this.undoManager.undo(this.data))
        {
            UIUtils.playClick();
        }
    }

    public void redo()
    {
        if (this.data != null && this.undoManager != null && this.undoManager.redo(this.data))
        {
            UIUtils.playClick();
        }
    }

    private void applySnapshot(MapType state)
    {
        ParticleScheme fresh = ParticleScheme.parse(state.copy().asMap());

        if (fresh == null)
        {
            return;
        }

        fresh.setId(this.data.getId());

        this.applyingUndo = true;
        this.fill(fresh);
        this.undoSnapshot = ParticleScheme.toData(fresh);
        this.applyingUndo = false;
    }

    private class SchemeSnapshotUndo implements IUndo<ParticleScheme>
    {
        private final MapType before;
        private final MapType after;

        public SchemeSnapshotUndo(MapType before, MapType after)
        {
            this.before = before;
            this.after = after;
        }

        @Override
        public IUndo<ParticleScheme> noMerging()
        {
            return this;
        }

        @Override
        public boolean isMergeable(IUndo<ParticleScheme> undo)
        {
            return false;
        }

        @Override
        public void merge(IUndo<ParticleScheme> undo)
        {}

        @Override
        public void undo(ParticleScheme context)
        {
            UIParticleSchemePanel.this.applySnapshot(this.before);
        }

        @Override
        public void redo(ParticleScheme context)
        {
            UIParticleSchemePanel.this.applySnapshot(this.after);
        }
    }

    public void restartEmitter()
    {
        if (this.data != null)
        {
            if (this.data.isVfx())
            {
                this.vfxEditor.restartPreview();
            }
            else
            {
                this.renderer.setScheme(this.data);
            }
        }
    }

    private MapType getLayoutPresetData()
    {
        MapType data = new MapType();

        data.put("particle_layout", this.dock.getLayoutRoot().toData());

        return data;
    }

    private void applyLayoutFromPreset(MapType data, int mouseX, int mouseY)
    {
        BaseType layoutData = data.get("particle_layout");

        if (layoutData == null)
        {
            return;
        }

        this.dock.applyLayoutRoot(EditorLayoutNode.fromData(layoutData));
    }

    private void toggleLayoutLock()
    {
        this.dock.toggleLock();
        BBSSettings.editorLayoutSettings.setDockUnlocked(ValueEditorLayout.PARTICLE, !this.dock.isLocked());
    }

    private ILayoutSource createLayoutSource()
    {
        ValueEditorLayout layout = BBSSettings.editorLayoutSettings;

        return new ILayoutSource()
        {
            @Override
            public EditorLayoutNode getRoot()
            {
                return layout.getLayout(ValueEditorLayout.PARTICLE, EditorLayoutNode::defaultParticleLayout);
            }

            @Override
            public void setRoot(EditorLayoutNode root)
            {
                layout.setLayout(ValueEditorLayout.PARTICLE, root);
            }

            @Override
            public EditorLayoutNode getDefault()
            {
                return EditorLayoutNode.defaultParticleLayout();
            }

            @Override
            public Set<String> getHiddenPanels()
            {
                return layout.getHiddenPanels(ValueEditorLayout.PARTICLE);
            }

            @Override
            public void setHiddenPanels(Set<String> hidden)
            {
                layout.setHiddenPanels(ValueEditorLayout.PARTICLE, hidden);
            }
        };
    }

    private UIScrollView createSectionView()
    {
        UIScrollView view = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        view.scroll.cancelScrolling().opposite().scrollSpeed *= 3;

        return view;
    }

    private void addSection(UIScrollView view, UIParticleSchemeSection section)
    {
        this.sections.add(section);
        view.add(section);
    }

    @Override
    protected void fillData(ParticleScheme data)
    {
        if (!this.applyingUndo)
        {
            this.undoManager = data == null ? null : new UndoManager<>(100);
            this.undoSnapshot = data == null ? null : ParticleScheme.toData(data);
        }

        this.editMoLang(null, null, null);

        boolean isVfx = this.data != null && this.data.isVfx();
        boolean isLegacy = this.data != null && !isVfx;

        this.vfxEditor.setVisible(isVfx);
        this.dock.setVisible(!isVfx);
        this.legacyConvertBar.setVisible(isLegacy);

        if (isLegacy)
        {
            this.dock.y(30).h(1F, -30);
        }
        else
        {
            this.dock.y(0).h(1F);
        }

        if (isVfx)
        {
            this.renderer.setScheme(null);
            this.vfxEditor.setScheme(this.data);
        }
        else if (this.data != null)
        {
            this.vfxEditor.setScheme(null);
            this.renderer.setScheme(this.data);

            for (UIParticleSchemeSection section : this.sections)
            {
                section.setScheme(this.data);
            }

            this.generalView.resize();
            this.emitterView.resize();
            this.particleView.resize();
            this.appearanceView.resize();
        }
        else
        {
            this.vfxEditor.setScheme(null);
            this.renderer.setScheme(null);
        }

        this.dock.setupFlex(true);
        this.editor.resize();
    }

    @Override
    public void forceSave()
    {
        super.forceSave();

        ParticleFormRenderer.lastUpdate = System.currentTimeMillis();

        if (this.data != null)
        {
            mchorse.bbs_mod.BBSModClient.getFormCategories().registerParticle(this.data.getId());
        }
    }

    @Override
    public void fillDefaultData(ParticleScheme data)
    {
        super.fillDefaultData(data);

        data.vfxSystem = VfxTemplates.create(VfxTemplates.Template.EMPTY, "new_vfx");
        data.identifier = data.vfxSystem.name;
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.dock != null)
        {
            this.dock.refreshVisibility();
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (this.data != null && this.data.isVfx())
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());
        }

        super.render(context);

        if (this.molangId != null)
        {
            FontRenderer font = context.batcher.getFont();
            int w = font.getWidth(this.molangId);

            context.batcher.textCard(this.molangId, this.textEditor.area.ex() - 6 - w, this.textEditor.area.ey() - 6 - font.getHeight());
        }
    }

    @Override
    protected void mountLanding()
    {
        this.landing = new UIParticlesHubScreen(this);

        this.add(this.layoutUnderTopBar(this.landing));

        this.syncLanding();
    }
}