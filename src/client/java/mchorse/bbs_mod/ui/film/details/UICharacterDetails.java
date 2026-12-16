package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.film.UIFilmDetailsOverlayPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplayPropertiesPanel;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIActionsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormEffectStackPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIIllusionsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UILabelEffectsPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UILatticeFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMaskFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMaterialFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelConstraintsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelIKFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelPhysicsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIVehicleIkFormPanel;
import mchorse.bbs_mod.ui.forms.editors.UIForms;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.IDetailsCover;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class UICharacterDetails extends UIElement implements IDetailsCover
{
    private static final int CARD_HEIGHT = 50;
    private static final int TABS_HEIGHT = 19;
    private static final int THUMBNAIL = 40;
    private static final int PARTS_LABEL_HEIGHT = 18;
    private static final int PARTS_ROWS = 3;
    private static final int HANDLE_HEIGHT = 14;
    private static final int MIN_PROPERTIES = 100;

    private static final Map<String, Boolean> SECTION_FOLDS = new HashMap<>();

    private static boolean partsFolded;

    private final UIFilmPanel filmPanel;
    private final UIReplayPropertiesPanel properties;
    private final UIMovementPage movement;

    private final UIDetailsPosePage pose;
    private final UIDetailsTabs tabs;
    private final UIElement parts;
    private final UIElement handle;
    private final UIElement hosts = new UIElement();
    private final UIScrollView appearance;
    private final UIScrollView physics;
    private final List<UIElement> movementSections = new ArrayList<>();
    private final List<UIFormPanel<?>> panels = new ArrayList<>();
    private final List<UIElement> pages = new ArrayList<>();

    private Replay replay;
    private Form form;
    private Form working;
    private String snapshot;
    private String path = "";
    private UIElement page;
    private boolean loading;
    private int partsHeight = -1;
    private int bottom = -1;
    private int inset;
    private boolean dragging;
    private UIElement split;
    private UISection latticeSection;
    private UILatticeFormPanel<?> latticePanel;
    private UISection maskSection;
    private boolean holding;

    public UICharacterDetails(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
        this.properties = filmPanel.replayEditor.replayProperties;
        this.movement = new UIMovementPage(filmPanel);

        this.pose = new UIDetailsPosePage(filmPanel);
        this.tabs = new UIDetailsTabs((index) ->
        {
            this.page = this.pages.get(index);

            this.showPage();
        });
        this.page = this.properties;

        UIElement card = this.createCard();

        this.parts = this.createParts();
        this.handle = this.createHandle();
        this.appearance = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.physics = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.hosts.relative(this).wh(0, 0);
        this.hosts.setVisible(false);

        card.relative(this).w(1F).h(CARD_HEIGHT);
        this.layout(0, 0);

        this.add(card, this.parts, this.tabs, this.properties, this.movement.view, this.pose.view, this.physics, this.appearance, this.handle, this.hosts);
        this.showPage();
        this.setVisible(false);
    }

    private UIElement createCard()
    {
        UIElement card = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                UICharacterDetails.this.renderCard(context, this.area);

                super.render(context);
            }
        };
        UIButton film = new UIButton(L10n.lang("bbs.ui.film.character.film"), (b) ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmDetailsOverlayPanel(this.filmPanel.getData()), 320, 310);
        });

        film.relative(card).x(1F, -39).y(4).w(34).h(16);
        this.properties.pickEdit.relative(card).x(THUMBNAIL + 10).y(25).w(1F, -THUMBNAIL - 15).h(20);
        card.add(film, this.properties.pickEdit);

        return card;
    }

    private UIElement createParts()
    {
        UIElement element = new UIElement()
        {
            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                if (context.mouseButton == 0 && this.area.isInside(context) && context.mouseY < this.area.y + PARTS_LABEL_HEIGHT)
                {
                    partsFolded = !partsFolded;

                    return true;
                }

                return super.subMouseClicked(context);
            }

            @Override
            public void render(UIContext context)
            {
                UICharacterDetails.this.renderPartsHeader(context, this.area);

                super.render(context);
            }
        };
        UIElement list = this.filmPanel.replayEditor.replaysList.bodyParts;

        list.relative(element).y(PARTS_LABEL_HEIGHT).w(1F).h(1F, -PARTS_LABEL_HEIGHT);
        element.add(list);

        return element;
    }

    private void renderPartsHeader(UIContext context, Area area)
    {
        Area header = new Area(area.x + 1, area.y + 1, area.w - 2, PARTS_LABEL_HEIGHT - 2);
        boolean hover = area.isInside(context) && header.isInside(context);

        context.batcher.box(area.x, area.y, area.ex(), area.ey(), BBSSettings.raisedSurface());

        if (MinecraftTheme.on())
        {
            MinecraftTheme.button(context.batcher, header, false, hover);
        }
        else if (hover)
        {
            RowStyle.hover(context.batcher, header.x, header.y, header.w, header.h, 0);
        }

        header.set(area.x + 6, area.y + 2, area.w - 12, PARTS_LABEL_HEIGHT - 4);
        UISection.renderHeader(context, header, L10n.lang("bbs.ui.film.replays.body_parts"), null, !partsFolded, Colors.WHITE);
    }

    private UIElement createHandle()
    {
        return new UIElement()
        {
            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                if (context.mouseButton == 0 && this.area.isInside(context))
                {
                    UICharacterDetails.this.dragging = true;

                    return true;
                }

                return super.subMouseClicked(context);
            }

            @Override
            public boolean subMouseReleased(UIContext context)
            {
                UICharacterDetails.this.dragging = false;

                return super.subMouseReleased(context);
            }

            @Override
            public void render(UIContext context)
            {
                UICharacterDetails.this.renderHandle(context, this.area);

                super.render(context);
            }
        };
    }

    private void renderHandle(UIContext context, Area area)
    {
        UIElement parent = this.getParent();

        if (this.dragging && parent != null && parent.area.h > 0)
        {
            float ratio = (parent.area.ey() - context.mouseY) / (float) parent.area.h;

            BBSSettings.detailsSplit.set(Math.max(0.2F, Math.min(0.8F, ratio)));
        }

        boolean keyframe = this.split == this.getKeyframeProperties();
        int primary = BBSSettings.primaryColor.get();

        IKey title = L10n.lang(keyframe ? "bbs.ui.film.character.keyframe_properties" : "bbs.ui.film.character.clip_properties");

        SlantedShapes.header(context, area, null, title.get(), area.h);

        if (this.dragging || area.isInside(context))
        {
            context.batcher.box(area.x, area.y, area.ex(), area.ey(), Colors.setA(primary, 0.2F));
        }
    }

    private UIElement getKeyframeProperties()
    {
        UIKeyframeEditor editor = this.filmPanel.replayEditor.keyframeEditor;

        return editor == null ? null : editor.getCurrentPropertiesPanel();
    }

    public void setInset(int inset)
    {
        if (this.inset != inset)
        {
            this.inset = inset;
            this.partsHeight = -1;
        }
    }

    private void layout(int height, int bottom)
    {
        if (height == this.partsHeight && bottom == this.bottom)
        {
            return;
        }

        this.partsHeight = height;
        this.bottom = bottom;

        int top = CARD_HEIGHT + height + TABS_HEIGHT;
        int rest = bottom > 0 ? HANDLE_HEIGHT : 0;

        this.y(0F, this.inset).h(1F, -bottom - this.inset);
        this.parts.relative(this).y(CARD_HEIGHT).w(1F).h(height);
        this.parts.setVisible(height > 0);
        this.tabs.relative(this).y(CARD_HEIGHT + height).w(1F).h(TABS_HEIGHT);
        this.properties.relative(this).y(top).w(1F).h(1F, -top - rest);
        this.movement.view.relative(this).y(top).w(1F).h(1F, -top - rest);
        this.pose.view.relative(this).y(top).w(1F).h(1F, -top - rest);
        this.physics.relative(this).y(top).w(1F).h(1F, -top - rest);
        this.appearance.relative(this).y(top).w(1F).h(1F, -top - rest);
        this.handle.relative(this).y(1F, -HANDLE_HEIGHT).w(1F).h(HANDLE_HEIGHT);
        this.handle.setVisible(bottom > 0);

        if (this.hasParent())
        {
            this.resize();
        }
    }

    private void layoutProperties(UIElement open)
    {
        UIElement parent = this.getParent();

        if (this.split != null && this.split != open)
        {
            this.restoreProperties();
        }

        if (open == null || parent == null)
        {
            return;
        }

        this.split = open;

        if (open.area.y != parent.area.ey() - this.bottom || open.area.h != this.bottom)
        {
            open.relative(parent).x(0).y(1F, -this.bottom).w(1F).h(this.bottom);
            open.resize();
        }
    }

    private void restoreProperties()
    {
        UIElement parent = this.split.getParent();

        if (parent != null)
        {
            this.split.relative(parent).x(0).y(0).w(1F).h(1F);
            this.split.resize();
        }

        this.split = null;
    }

    private void showPage()
    {
        UIElement shown = this.pages.contains(this.page) ? this.page : this.properties;

        this.properties.setVisible(shown == this.properties);
        this.movement.view.setVisible(shown == this.movement.view);
        this.pose.view.setVisible(shown == this.pose.view);
        this.physics.setVisible(shown == this.physics);
        this.appearance.setVisible(shown == this.appearance);
    }

    private void addPage(UIElement view, IKey title, Icon icon)
    {
        this.pages.add(view);
        this.tabs.addTab(title, icon);
    }

    public boolean pickBone(Form form, String bone)
    {
        if (!this.isVisible() || !this.pose.view.isVisible() || !(form instanceof IPosedForm) || bone == null || bone.isEmpty())
        {
            return false;
        }

        if (FormUtils.getPath(form).equals(this.path))
        {
            this.pose.selectBone(bone, Window.isCtrlPressed());
        }
        else
        {
            this.filmPanel.replayEditor.getBoneSelection().set(bone);
        }

        return this.filmPanel.replayEditor.getOpenProperties() == null;
    }

    @Override
    public boolean isCovering()
    {
        return this.isVisible();
    }

    public void sync(boolean shown)
    {
        Replay current = shown ? this.filmPanel.replayEditor.getReplay() : null;
        boolean visible = current != null;

        if (visible && this.isOutdated(current))
        {
            this.fill(current);
        }

        UIElement open = visible ? this.filmPanel.replayEditor.getOpenProperties() : null;

        if (visible)
        {
            UIForms list = this.filmPanel.replayEditor.replaysList.bodyParts;
            int count = list.getList().size();
            int rows = partsFolded ? 0 : Math.min(count, PARTS_ROWS) * list.scroll.scrollItemSize;
            int height = count > 1 ? PARTS_LABEL_HEIGHT + rows : 0;
            int bottom = 0;

            list.setVisible(!partsFolded);

            if (open != null && this.hasParent())
            {
                int total = this.getParent().area.h;
                int most = total - CARD_HEIGHT - height - TABS_HEIGHT - HANDLE_HEIGHT - 40;

                bottom = Math.max(Math.min(MIN_PROPERTIES, total / 2), Math.min(Math.round(total * BBSSettings.detailsSplit.get()), most));
            }

            this.layout(height, bottom);
        }

        this.layoutProperties(open);

        if (visible != this.isVisible())
        {
            this.setVisible(visible);

            if (visible && this.hasParent())
            {
                this.showPage();
                this.resize();
            }
        }
    }

    private boolean isOutdated(Replay current)
    {
        if (current != this.replay || current.form.get() != this.form || !this.filmPanel.replayEditor.getSelectedPart().equals(this.path))
        {
            return true;
        }

        return this.loading && !this.isLoading(this.getTarget());
    }

    private boolean isLoading(Form target)
    {
        return target instanceof ModelForm modelForm
            && ((ModelFormRenderer) FormUtilsClient.getRenderer(modelForm)).getModel() == null;
    }

    private Form getTarget()
    {
        if (this.form == null || this.path.isEmpty())
        {
            return this.form;
        }

        Form part = FormUtils.getForm(this.form, this.path);

        return part == null ? this.form : part;
    }

    private void fill(Replay replay)
    {
        this.replay = replay;
        this.path = this.filmPanel.replayEditor.getSelectedPart();
        this.form = replay.form.get();
        this.working = null;
        this.snapshot = null;

        this.clearPanels();

        Form target = this.getTarget();
        UIForm<?> editor = UIFormEditor.createPanel(target);
        List<UIElement> sections = new ArrayList<>();
        IKey title = L10n.lang("bbs.ui.film.character.general");
        Icon icon = Icons.GEAR;

        if (editor != null && editor.defaultPanel != null)
        {
            icon = editor.getDefaultIcon();
        }

        if (target instanceof ModelForm)
        {
            title = L10n.lang("bbs.ui.film.character.model");
        }
        else if (editor != null && editor.defaultPanel != null)
        {
            title = editor.getDefaultTitle();
        }

        this.loading = this.isLoading(target);

        boolean posable = this.pose.fill(replay, target, this.path);

        if (editor != null)
        {
            this.fillSections(editor, target, sections);
        }

        this.properties.setFormSections(sections);

        if (this.working != null)
        {
            this.addNavigators(sections);
        }

        this.pages.clear();
        this.tabs.clear();
        this.addPage(this.properties, title, icon);
        this.addPage(this.movement.view, L10n.lang("bbs.ui.film.character.movement"), Icons.ALL_DIRECTIONS);

        if (posable)
        {
            this.addPage(this.pose.view, L10n.lang("bbs.ui.film.character.pose"), Icons.LIMB);
        }

        if (!this.physics.getChildren().isEmpty())
        {
            this.addPage(this.physics, L10n.lang("bbs.ui.film.character.physics"), Icons.PHYSICS);
        }

        if (!this.appearance.getChildren().isEmpty())
        {
            this.addPage(this.appearance, L10n.lang("bbs.ui.film.character.appearance"), Icons.MATERIAL);
        }

        int index = Math.max(0, this.pages.indexOf(this.page));
        UIElement remembered = this.page;

        this.tabs.select(index);
        this.page = remembered;
        this.showPage();
    }

    private void addNavigators(List<UIElement> sections)
    {
        UIKeyedFields fields = new UIKeyedFields(this.filmPanel, this.working, this.path);
        List<UIElement> roots = new ArrayList<>(sections);

        roots.addAll(this.getElements(this.appearance));
        roots.addAll(this.getElements(this.physics));
        roots.addAll(this.movementSections);

        for (UIElement element : roots)
        {
            UIElement parent = element.getParent();

            fields.attach(element instanceof UISection || parent == null ? element : parent);
        }
    }

    private List<UIElement> getElements(UIElement page)
    {
        List<UIElement> elements = new ArrayList<>();

        for (IUIElement child : page.getChildren())
        {
            if (child instanceof UIElement element)
            {
                elements.add(element);
            }
        }

        return elements;
    }

    private void clearPanels()
    {
        for (UIFormPanel<?> panel : this.panels)
        {
            panel.finishEdit();
        }

        this.panels.clear();
        this.latticeSection = null;
        this.latticePanel = null;
        this.maskSection = null;
        this.hosts.removeAll();
        this.physics.removeAll();
        this.appearance.removeAll();

        for (UIElement section : this.movementSections)
        {
            section.removeFromParent();
        }

        this.movementSections.clear();
    }

    private <T extends Form> void fillSections(UIForm<T> editor, Form target, List<UIElement> sections)
    {
        this.working = FormUtils.copy(target);
        editor.form = (T) this.working;

        for (UIFormPanel<T> panel : editor.panels)
        {
            if (panel == editor.defaultPanel)
            {
                if (!(target instanceof MobForm))
                {
                    this.takeSettings(panel, sections);
                }
            }
            else if (panel instanceof UIActionsFormPanel)
            {
                UISection section = this.createSection(editor, panel);

                if (section != null)
                {
                    this.movement.addFormSection(section);
                    this.movementSections.add(section);
                }
            }
            else if (panel instanceof UIModelPhysicsFormPanel)
            {
                this.addPanel(editor, panel, this.physics);
            }
            else if (panel instanceof UIModelIKFormPanel || panel instanceof UIModelConstraintsFormPanel || panel instanceof UIVehicleIkFormPanel)
            {
                this.pose.addSection(this.createSection(editor, panel));
            }
            else if (panel instanceof UIMaterialFormPanel || panel instanceof UIIllusionsFormPanel || panel instanceof UILatticeFormPanel
                || panel instanceof UIMaskFormPanel || panel instanceof UIFormEffectStackPanel || panel instanceof UILabelEffectsPanel)
            {
                this.addPanel(editor, panel, this.appearance);
            }
        }

        this.snapshot = this.working.toData().toString();
    }

    private <T extends Form> void addPanel(UIForm<T> editor, UIFormPanel<T> panel, UIElement page)
    {
        UISection section = this.createSection(editor, panel);

        if (section != null)
        {
            if (panel instanceof UILatticeFormPanel<?> lattice)
            {
                this.latticeSection = section;
                this.latticePanel = lattice;
            }
            else if (panel instanceof UIMaskFormPanel)
            {
                this.maskSection = section;
            }

            page.add(section);
        }
    }

    private <T extends Form> UISection createSection(UIForm<T> editor, UIFormPanel<T> panel)
    {
        List<UIElement> fields = new ArrayList<>();

        this.takeSettings(panel, fields);

        if (fields.isEmpty())
        {
            return null;
        }

        UISection section = new UISection(editor.getPanelTitle(panel)).remember(SECTION_FOLDS, panel.getClass().getName(), false);

        section.fields.add(fields.toArray(new UIElement[0]));

        return section;
    }

    @SuppressWarnings("unchecked")
    private <T extends Form> void takeSettings(UIFormPanel<T> panel, List<UIElement> fields)
    {
        try
        {
            panel.startEdit((T) this.working);

            List<IUIElement> children = new ArrayList<>(panel.options.getChildren());

            if (panel instanceof UIModelFormPanel model)
            {
                int bones = children.indexOf(model.poseEditor);

                if (bones > 0)
                {
                    children.remove(bones - 1);
                }

                children.remove(model.poseEditor);
                children.remove(model.pickModel);
                children.remove(model.pickDamagedModel);
            }

            this.hosts.add(panel);
            this.panels.add(panel);

            for (IUIElement child : children)
            {
                if (child instanceof UIElement element)
                {
                    element.removeFromParent();
                    fields.add(element);
                }
            }
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("Failed to show form settings in the details panel", e);
        }
    }

    private boolean isOpen(UISection section)
    {
        return section != null && this.appearance.isVisible() && section.isExpanded();
    }

    UILatticeFormPanel<?> getLatticeGuide()
    {
        return this.isOpen(this.latticeSection) ? this.latticePanel : null;
    }

    boolean isMaskGuideOpen()
    {
        return this.isOpen(this.maskSection);
    }

    String getPath()
    {
        return this.path;
    }

    Form getWorkingForm()
    {
        return this.working;
    }

    void holdCommit(boolean holding)
    {
        this.holding = holding;
    }

    public void commit()
    {
        if (this.holding || !this.isVisible() || this.working == null || this.replay.form.get() != this.form)
        {
            return;
        }

        String data = this.working.toData().toString();

        if (Objects.equals(data, this.snapshot))
        {
            return;
        }

        Form root = FormUtils.copy(this.path.isEmpty() ? this.working : this.form);

        if (!this.path.isEmpty())
        {
            Form part = FormUtils.getForm(root, this.path);

            if (part == null)
            {
                return;
            }

            part.fromData(this.working.toData());
        }

        this.replay.form.set(root);
        this.pose.refreshForm(this.path.isEmpty() ? root : FormUtils.getForm(root, this.path));
        this.form = this.replay.form.get();
        this.snapshot = data;

        this.filmPanel.replayEditor.updateChannelsList();
        this.filmPanel.getController().createEntities();
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());

        if (this.pose.view.isVisible())
        {
            this.pose.sync();
        }

        super.render(context);
    }

    private void renderSlot(UIContext context, int x, int y)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.slot(context.batcher, x, y, THUMBNAIL, THUMBNAIL);
        }
        else if (MinecraftTheme.on())
        {
            MinecraftTheme.slot(context.batcher, x, y, THUMBNAIL, THUMBNAIL);
        }
        else
        {
            context.batcher.box(x, y, x + THUMBNAIL, y + THUMBNAIL, Colors.A50);
            context.batcher.outline(x, y, x + THUMBNAIL, y + THUMBNAIL, Colors.setA(BBSSettings.primaryColor.get(), 0.6F));
        }
    }

    private void renderCard(UIContext context, Area area)
    {
        int primary = BBSSettings.primaryColor.get();
        FontRenderer font = context.batcher.getFont();

        context.batcher.gradientHBox(area.x, area.y, area.ex(), area.ey(), Colors.setA(primary, 0.25F), Colors.setA(primary, 0.03F));
        this.renderSlot(context, area.x + 5, area.y + 5);

        if (this.form == null)
        {
            return;
        }

        context.batcher.clip(area.x + 6, area.y + 6, THUMBNAIL - 2, THUMBNAIL - 2, context);
        FormUtilsClient.renderUI(this.form, context, area.x + 5, area.y + 5, area.x + 5 + THUMBNAIL, area.y + 5 + THUMBNAIL);
        context.batcher.unclip(context);

        String label = this.replay.label.get();
        String name = label.isEmpty() ? this.form.getDisplayName() : label;

        context.batcher.textShadow(font.limitToWidth(name, area.w - THUMBNAIL - 56), area.x + THUMBNAIL + 11, area.y + 8);
    }
}
