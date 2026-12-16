package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import mchorse.bbs_mod.api.client.editor.FormEditorTool;
import mchorse.bbs_mod.ui.forms.editors.forms.UIModelForm;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIGeneralFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMaskFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMaterialFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public abstract class UIForm <T extends Form> extends UIPanelBase<UIFormPanel<T>>
{
    private static final int HEADER_HEIGHT = 18;
    private static final int SEPARATOR_HEIGHT = 7;

    private final List<IKey> panelTitles = new ArrayList<>();
    private final List<Icon> panelIcons = new ArrayList<>();

    private static final List<Consumer<UIForm<?>>> PANEL_EXTENSIONS = new ArrayList<>();

    public static void registerPanelExtension(Consumer<UIForm<?>> factory)
    {
        PANEL_EXTENSIONS.add(Objects.requireNonNull(factory));
    }

    public UIFormEditor editor;

    public T form;
    public UIFormPanel<T> defaultPanel;
    public UIGeneralFormPanel generalPanel;

    private UIPropTransform general;

    private int lastGroup = -1;

    public UIForm()
    {
        super(Direction.RIGHT);

        this.buttons.activeEdge(Direction.RIGHT);
        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_EDITORS, this::cyclePanels);
    }

    public UIPropTransform getEditableTransform()
    {
        if (this.view instanceof FormEditorTool tool && tool.getGizmoTransform() != null)
        {
            return tool.getGizmoTransform();
        }

        UIPoseEditor poseEditor = this.getPoseEditor();

        if (poseEditor != null)
        {
            return poseEditor.transform;
        }

        this.setPanel(this.generalPanel);

        return this.general;
    }

    public UIPoseEditor getPoseEditor()
    {
        return null;
    }

    public IKey getDefaultTitle()
    {
        int index = this.panels.indexOf(this.defaultPanel);

        return index < 0 ? IKey.EMPTY : this.panelTitles.get(index);
    }

    public Icon getDefaultIcon()
    {
        int index = this.panels.indexOf(this.defaultPanel);

        return index < 0 ? Icons.GEAR : this.panelIcons.get(index);
    }

    public IKey getPanelTitle(UIFormPanel<?> panel)
    {
        int index = this.panels.indexOf(panel);

        return index < 0 ? IKey.EMPTY : this.panelTitles.get(index);
    }

    protected String bonePath()
    {
        UIPoseEditor poseEditor = this.getPoseEditor();
        String bone = poseEditor == null ? null : poseEditor.groups.list.getCurrentFirst();
        String path = FormUtils.getPath(this.form);

        return bone == null || bone.isEmpty() ? path : StringUtils.combinePaths(path, bone);
    }

    private void cyclePanels()
    {
        int index = this.panels.indexOf(this.view);
        int newIndex = MathUtils.cycler(index + (Window.isShiftPressed() ? -1 : 1), this.panels);

        this.setPanel(this.panels.get(newIndex));
        UIUtils.playClick();
    }

    public Matrix4f getOrigin(float transition)
    {
        return this.anchored(this.getOrigin(transition, this.bonePath(), this.getGizmoSpace()), this.bonePath());
    }

    private Matrix4f anchored(Matrix4f matrix, String path)
    {
        if (matrix == null || matrix == Matrices.EMPTY_4F || !path.equals(FormUtils.getPath(this.form)))
        {
            return matrix;
        }

        Vector3f anchor = this.form.transform.get().anchor;

        return anchor.x == 0F && anchor.y == 0F && anchor.z == 0F ? matrix : new Matrix4f(matrix).translate(anchor);
    }

    public TransformSpace getGizmoSpace()
    {
        UIPoseEditor poseEditor = this.getPoseEditor();

        if (poseEditor != null)
        {
            return poseEditor.transform.getSpace();
        }

        return this.generalPanel != null ? this.generalPanel.transform.getSpace() : TransformSpace.LOCAL;
    }

    public Matrix4f getOriginMatrix(float transition)
    {
        return this.anchored(this.getOrigin(transition, this.bonePath(), TransformSpace.LOCAL), this.bonePath());
    }

    public Matrix4f getParentOriginMatrix(float transition)
    {
        return this.anchored(this.getOrigin(transition, this.bonePath(), TransformSpace.PARENT), this.bonePath());
    }

    public Matrix4f getBodyPartGizmoOrigin(float transition, TransformSpace space)
    {
        return this.getOrigin(transition, FormUtils.getPath(this.form), space);
    }

    protected Matrix4f getOrigin(float transition, String path, TransformSpace space)
    {
        Form root = FormUtils.getRoot(this.form);
        MatrixCache map = FormUtilsClient.getRenderer(root).collectMatrices(this.editor.renderer.getTargetEntity(), transition);
        Matrix4f matrix = space.placesOnOwnFrame() ? map.get(path).matrix() : map.get(path).origin();

        return matrix == null ? Matrices.EMPTY_4F : matrix;
    }

    protected Vector3f getEvaluatedRotation(float transition, String path)
    {
        Form root = FormUtils.getRoot(this.form);

        return FormUtilsClient.getRenderer(root).collectMatrices(this.editor.renderer.getTargetEntity(), transition).get(path).evaluatedRotation();
    }

    protected void registerDefaultPanels()
    {
        for (var factory : PANEL_EXTENSIONS)
        {
            factory.accept(this);
        }

        this.registerPanel(new UIMaterialFormPanel(this), UIKeys.FORMS_EDITORS_MATERIAL, Icons.MATERIAL);
        this.registerPanel(new mchorse.bbs_mod.ui.forms.editors.panels.UIIllusionsFormPanel<T>(this), L10n.lang("bbs.ui.forms.editors.illusions.title"), Icons.ILLUSIONS);
        this.registerPanel(new mchorse.bbs_mod.ui.forms.editors.panels.UIFormEffectStackPanel<T>(this), UIKeys.FORMS_EDITORS_EFFECTS, Icons.POST_PROCESS_STACK);

        UIGeneralFormPanel panel = new UIGeneralFormPanel(this);

        this.registerPanel(panel, UIKeys.FORMS_EDITORS_GENERAL, Icons.GEAR);

        this.generalPanel = panel;
        this.general = panel.transform;
        this.general.hotkeyDrag(() -> this.editor == null ? null : this.editor.buildHotkeyDrag(this.general));
    }

    protected void attachFx(java.util.function.Function<T, mchorse.bbs_mod.forms.forms.utils.FormFxValues> values)
    {
        for (UIFormPanel<T> panel : this.panels)
        {
            if (panel instanceof mchorse.bbs_mod.ui.forms.editors.panels.UIFormEffectStackPanel stack)
            {
                stack.attachFx(values);

                return;
            }
        }
    }

    protected void registerMaskPanel()
    {
        this.registerPanel(new UIMaskFormPanel(this), UIKeys.FORMS_EDITORS_MASK, Icons.MASK);
    }

    @Override
    public void setPanel(UIFormPanel<T> panel)
    {
        super.setPanel(panel);

        if (this.view != null)
        {
            this.view.y(HEADER_HEIGHT).h(1F, -HEADER_HEIGHT);
            this.view.resize();
        }
    }

    @Override
    protected void renderOverlay(UIContext context)
    {
        super.renderOverlay(context);

        int index = this.panels.indexOf(this.view);

        if (index < 0 || this.view.options == null)
        {
            return;
        }

        Area options = this.view.options.area;
        Area header = new Area(options.x, options.y - HEADER_HEIGHT, options.w, HEADER_HEIGHT);

        context.batcher.box(header.x, header.y, header.ex(), header.ey(), BBSSettings.deepSurface());
        SlantedShapes.header(context, header, this.panelIcons.get(index), this.panelTitles.get(index).get(), HEADER_HEIGHT);
    }

    @Override
    public UIIcon registerPanel(UIFormPanel<T> panel, IKey tooltip, Icon icon)
    {
        this.panelTitles.add(tooltip == null ? IKey.EMPTY : tooltip);
        this.panelIcons.add(icon);

        int group = groupOf(icon);

        if (this.lastGroup >= 0 && group != this.lastGroup)
        {
            this.addSeparator();
        }

        this.lastGroup = group;

        return super.registerPanel(panel, tooltip, icon);
    }

    private static int groupOf(Icon icon)
    {
        if (icon == Icons.LATTICE || icon == Icons.CONSTRAINTS || icon == Icons.ACTION_STATES)
        {
            return 1;
        }

        if (icon == Icons.MATERIAL || icon == Icons.ILLUSIONS || icon == Icons.GEAR)
        {
            return 2;
        }

        if (icon == Icons.MASK || icon == Icons.DISSOLVE_SHATTER)
        {
            return 3;
        }

        return 0;
    }

    private void addSeparator()
    {
        UIElement separator = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int y = this.area.my();

                context.batcher.box(this.area.x + 4, y, this.area.ex() - 4, y + 1, Colors.setA(Colors.WHITE, 0.18F));
            }
        };

        separator.h(SEPARATOR_HEIGHT);
        this.buttons.add(separator);
    }

    public void setEditor(UIFormEditor editor)
    {
        this.editor = editor;
    }

    public void startEdit(T form)
    {
        this.startEdit(form, null);
    }

    public void startEdit(T form, Class<?> preferredPanel)
    {
        this.form = form;

        for (UIFormPanel<T> panel : this.panels)
        {
            panel.startEdit(form);
        }

        this.setPanel(this.findPanel(preferredPanel));
    }

    private UIFormPanel<T> findPanel(Class<?> panelClass)
    {
        if (panelClass != null)
        {
            for (UIFormPanel<T> panel : this.panels)
            {
                if (panel.getClass() == panelClass)
                {
                    return panel;
                }
            }
        }

        return this.defaultPanel;
    }

    public void finishEdit()
    {
        for (UIFormPanel<T> panel : this.panels)
        {
            panel.finishEdit();
        }
    }

    public void pickBone(String bone)
    {
        if (this.view != null)
        {
            this.view.pickBone(bone);
        }
    }

    public boolean toggleBoneSelection(String bone)
    {
        UIPoseEditor poseEditor = this.getPoseEditor();

        if (poseEditor == null || !poseEditor.hasBone(bone))
        {
            return false;
        }

        poseEditor.selectBone(bone, true);

        return true;
    }

    public Vector3f poseRotationBase(UIPropTransform transform, float transition)
    {
        UIPoseEditor poseEditor = this.getPoseEditor();

        if (poseEditor == null || transform != poseEditor.transform || !(this.form instanceof IPosedForm posedForm))
        {
            return null;
        }

        String bone = poseEditor.groups.list.getCurrentFirst();

        if (bone == null)
        {
            return null;
        }

        return FormUtils.additivePoseRotationBase(posedForm.getPose(), bone, this.getEvaluatedRotation(transition, this.bonePath()));
    }

    public Class<?> getActivePanelClass()
    {
        return this.view == null ? null : this.view.getClass();
    }

    public void pickBoneFromViewport(String bone, Class<?> preferredPanel)
    {
        if (preferredPanel != null)
        {
            for (UIFormPanel<T> panel : this.panels)
            {
                if (panel.getClass() == preferredPanel)
                {
                    if (panel.pickBoneInList(bone))
                    {
                        this.setPanel(panel);

                        return;
                    }

                    break;
                }
            }
        }

        this.setPanel(this.defaultPanel);
        this.pickBone(bone);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.view != null)
        {
            this.view.options.area.render(context.batcher, BBSSettings.deepSurface());
        }

        super.render(context);
    }

    @Override
    protected void renderBackground(UIContext context, int x, int y, int w, int h)
    {
        context.batcher.box(x, y, x + w, y + h, BBSSettings.deepSurface());
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("panel", this.panels.indexOf(this.view));
        data.putDouble("scroll", this.view.options.scroll.getScroll());
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        this.setPanel(this.panels.get(data.getInt("panel")));
        this.view.options.scroll.setScroll(data.getDouble("scroll"));
    }
}
