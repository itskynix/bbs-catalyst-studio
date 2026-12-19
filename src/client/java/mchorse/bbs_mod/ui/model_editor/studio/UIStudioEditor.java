package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformGesture;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformOp;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.model_editor.ModelBranchScale;
import mchorse.bbs_mod.ui.model_editor.ModelCubeEdit;
import mchorse.bbs_mod.ui.model_editor.ModelEditUndo;
import mchorse.bbs_mod.ui.model_editor.ModelNode;
import mchorse.bbs_mod.ui.model_editor.ModelSlotKind;
import mchorse.bbs_mod.ui.model_editor.ModelSlotTarget;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorRenderer;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.io.File;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Blockbench-style model studio controller coordinating the top toolbar,
 * UE5/Blender outliner, numeric inspector, and UV/Texture dock.
 */
public class UIStudioEditor extends UIElement implements
    UIStudioToolbar.Host,
    UIStudioOutliner.Host,
    UIStudioInspector.Host,
    UIStudioUVPanel.Host
{
    private static final float EPSILON = 1E-4F;

    private final UIModelEditorPanel modelPanel;
    private final UIStudioToolbar toolbar;
    private final UIStudioOutliner outliner;
    private final UIStudioInspector inspector;
    private final UIStudioUVPanel uvPanel;

    private final Set<ModelGroup> dirty = Collections.newSetFromMap(new IdentityHashMap<>());

    private StudioTool tool = StudioTool.MOVE;
    private boolean showSkeleton = true;
    private boolean showOutlines = true;

    private Model model;
    private ModelInstance instance;
    private MapType before;
    private ModelCubeEdit cubeEdit;
    private ModelBranchScale branchScale;
    private boolean unsettled;

    public UIStudioEditor(UIModelEditorPanel panel)
    {
        this.modelPanel = panel;

        this.toolbar = new UIStudioToolbar(this);
        this.outliner = new UIStudioOutliner(this);
        this.inspector = new UIStudioInspector(this);
        this.uvPanel = new UIStudioUVPanel(this);

        this.outliner.relative(this).x(0).y(0).w(1F).h(0.46F);
        this.inspector.relative(this).x(0).y(0.46F, 2).w(1F).h(0.54F, -2);

        this.add(this.outliner, this.inspector);
        this.registerKeybinds();
    }

    private void registerKeybinds()
    {
        IKey category = UIKeys.MODEL_EDITOR_TITLE;
        Supplier<Boolean> open = () -> this.model != null;
        Supplier<Boolean> any = () -> !this.outliner.getSelected().isEmpty();
        Supplier<Boolean> inGroup = () -> this.leaderNode() != null;

        this.outliner.keys().register(Keys.MODEL_EDITOR_GROUP_ADD, () -> this.onAddBone(this.leaderNode())).inside().active(open).category(category);
        this.outliner.keys().register(Keys.MODEL_EDITOR_CUBE_ADD, () -> this.onAddCube(this.leaderNode())).inside().active(inGroup).category(category);
        this.outliner.keys().register(Keys.MODEL_EDITOR_GROUP_DUPE, this::onDuplicate).inside().active(any).category(category);
        this.outliner.keys().register(Keys.DELETE, this::onDelete).inside().active(any).category(category);
        this.outliner.keys().register(Keys.MODEL_EDITOR_GROUP_RENAME, this::onFocusRename).inside().active(this::isSingle).category(category);

        this.keys().register(Keys.MODEL_EDITOR_EXPAND_ALL, () -> this.outliner.setAllExpanded(true)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_COLLAPSE_ALL, () -> this.outliner.setAllExpanded(false)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_STUDIO_TOOL_SELECT, () -> this.setTool(StudioTool.SELECT)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_STUDIO_TOOL_MOVE, () -> this.setTool(StudioTool.MOVE)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_STUDIO_TOOL_RESIZE, () -> this.setTool(StudioTool.RESIZE)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_STUDIO_TOOL_ROTATE, () -> this.setTool(StudioTool.ROTATE)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_PIVOT_ONLY, () -> this.setTool(StudioTool.PIVOT)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_STUDIO_MIRROR_X, this::onMirrorX).active(any).category(category);
    }

    public void arrangeClassic(UIElement host, int top, int leftWidth, int bottomReserve)
    {
        if (mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme.on())
        {
            this.outliner.relative(host).x(0).y(top).w(leftWidth).h(1F, -top - bottomReserve);
            this.inspector.relative(this).x(0).y(0).w(1F).h(1F);

            return;
        }

        this.outliner.relative(this).x(0).y(0).w(1F).h(0.46F);
        this.inspector.relative(this).x(0).y(0.46F, 2).w(1F).h(0.54F, -2);
    }

    public UIStudioToolbar toolbar()
    {
        return this.toolbar;
    }

    public UIElement uvPanel()
    {
        return this.uvPanel;
    }

    public boolean isSkeletonVisible()
    {
        return this.showSkeleton;
    }

    public String selectedBone()
    {
        ModelNode leader = this.leaderNode();

        return leader == null ? null : leader.group();
    }

    public void fill(ModelInstance instance)
    {
        this.instance = instance;
        this.model = instance != null && instance.getModel() instanceof Model cubic ? cubic : null;
        this.dirty.clear();
        this.unsettled = false;
        this.cubeEdit = null;
        this.branchScale = null;

        List<ModelNode> picked = new ArrayList<>(this.outliner.getSelected());

        this.outliner.fill(this.model);
        this.outliner.setSelected(picked);
        this.fillSelection();
    }

    public boolean selectPick(String bone, int cube)
    {
        ModelGroup group = this.model == null ? null : this.model.getGroup(bone);

        if (group == null)
        {
            return false;
        }

        ModelNode node = cube >= 0 && cube < group.cubes.size() ? ModelNode.cube(bone, cube) : ModelNode.group(bone);

        if (this.outliner.isLocked(node))
        {
            return false;
        }

        this.outliner.clearFilter();

        if (Window.isCtrlPressed())
        {
            this.outliner.toggleSelected(node);
        }
        else
        {
            this.outliner.setSelected(node);
        }

        this.fillSelection();

        return true;
    }

    public List<UIModelEditorRenderer.Outline> outlines()
    {
        List<UIModelEditorRenderer.Outline> outlines = new ArrayList<>();

        if (this.model == null || !this.showOutlines)
        {
            return outlines;
        }

        int accent = Colors.A100 | BBSSettings.primaryColor.get();

        for (ModelNode node : this.pickedCubes())
        {
            outlines.add(new UIModelEditorRenderer.Outline(node, accent));
        }

        ModelNode hovered = this.getContext() == null ? null : this.hoverNodeAtOutliner();
        ModelGroup owner = hovered == null ? null : this.model.getGroup(hovered.group());

        if (owner != null && hovered.isGroup())
        {
            this.outlineSubtree(owner, UIModelEditorRenderer.HOVER_COLOR, outlines);
        }
        else if (owner != null && hovered.cube() >= 0 && hovered.cube() < owner.cubes.size())
        {
            outlines.add(new UIModelEditorRenderer.Outline(hovered, UIModelEditorRenderer.HOVER_COLOR));
        }

        return outlines;
    }

    private ModelNode hoverNodeAtOutliner()
    {
        UIContext context = this.getContext();

        if (context == null || !this.outliner.area.isInside(context))
        {
            return null;
        }

        int index = this.outliner.getList().getHoveredIndex(context);
        List<ModelNode> list = this.outliner.getList().getList();

        return index >= 0 && index < list.size() ? list.get(index) : null;
    }

    private void outlineSubtree(ModelGroup group, int color, List<UIModelEditorRenderer.Outline> outlines)
    {
        for (int i = 0; i < group.cubes.size(); i++)
        {
            outlines.add(new UIModelEditorRenderer.Outline(ModelNode.cube(group.id, i), color));
        }

        for (ModelGroup child : group.children)
        {
            this.outlineSubtree(child, color, outlines);
        }
    }

    public ModelSlotTarget shownTarget()
    {
        ModelNode leader = this.leaderNode();

        if (leader == null || this.outliner.isLocked(leader) || this.tool == StudioTool.SELECT)
        {
            return null;
        }

        boolean single = this.isSingle();

        if (leader.isCube())
        {
            if (this.leadCube() == null)
            {
                return null;
            }

            return new ModelSlotTarget(
                leader.group(),
                ModelSlotKind.CUBE,
                this.inspector.cubeTransform,
                this::applyCube,
                this.tool.maskFor(true, single && this.cubesOnly()),
                leader.cube()
            );
        }

        return new ModelSlotTarget(
            leader.group(),
            ModelSlotKind.ANCHOR,
            this.inspector.groupTransform,
            this::applyAnchor,
            this.tool.maskFor(false, single)
        );
    }

    private void fillSelection()
    {
        this.cubeEdit = null;
        this.branchScale = null;

        this.inspector.fill(
            this.leaderNode(),
            this.leadGroup(),
            this.leadCube(),
            this.sectionGroup(),
            this.sectionCube(),
            this.isSingle()
        );
        this.uvPanel.fill();
        this.toolbar.syncState();
    }

    private ModelNode leaderNode()
    {
        return this.model == null ? null : this.outliner.getSelectedFirst();
    }

    private boolean isSingle()
    {
        return this.model != null && this.outliner.getSelected().size() == 1;
    }

    private boolean isSingleGroup()
    {
        ModelNode node = this.leaderNode();

        return node != null && node.isGroup() && this.isSingle();
    }

    private boolean cubesOnly()
    {
        List<ModelNode> sel = this.outliner.getSelected();

        if (this.model == null || sel.isEmpty())
        {
            return false;
        }

        for (ModelNode node : sel)
        {
            if (!node.isCube())
            {
                return false;
            }
        }

        return true;
    }

    private ModelGroup leadGroup()
    {
        ModelNode node = this.leaderNode();

        return node != null && node.isGroup() ? this.model.getGroup(node.group()) : null;
    }

    private ModelCube leadCube()
    {
        ModelNode node = this.leaderNode();
        ModelGroup group = node != null && node.isCube() ? this.model.getGroup(node.group()) : null;

        return group != null && node.cube() >= 0 && node.cube() < group.cubes.size() ? group.cubes.get(node.cube()) : null;
    }

    private ModelGroup sectionGroup()
    {
        ModelGroup lead = this.leadGroup();

        if (lead != null || this.model == null)
        {
            return lead;
        }

        for (ModelNode node : this.outliner.getSelected())
        {
            ModelGroup group = node.isGroup() ? this.model.getGroup(node.group()) : null;

            if (group != null)
            {
                return group;
            }
        }

        return null;
    }

    private ModelNode sectionCubeNode()
    {
        ModelNode leader = this.leaderNode();

        if (leader == null)
        {
            return null;
        }

        if (leader.isCube())
        {
            return this.leadCube() == null ? null : leader;
        }

        List<ModelNode> cubes = this.pickedCubes();

        return cubes.isEmpty() ? null : cubes.get(0);
    }

    private ModelCube sectionCube()
    {
        ModelNode node = this.sectionCubeNode();

        return node == null ? null : this.model.getGroup(node.group()).cubes.get(node.cube());
    }

    private List<ModelGroup> pickedGroups()
    {
        List<ModelGroup> groups = new ArrayList<>();

        if (this.model == null)
        {
            return groups;
        }

        for (ModelNode node : this.outliner.getSelected())
        {
            ModelGroup group = node.isGroup() ? this.model.getGroup(node.group()) : null;

            if (group != null)
            {
                groups.add(group);
            }
        }

        return groups;
    }

    private List<ModelNode> pickedCubes()
    {
        List<ModelNode> cubes = new ArrayList<>();

        if (this.model != null)
        {
            this.collectPickedCubes(this.model.topGroups, false, new HashSet<>(this.outliner.getSelected()), cubes);
        }

        return cubes;
    }

    private void collectPickedCubes(List<ModelGroup> groups, boolean carried, Set<ModelNode> picked, List<ModelNode> out)
    {
        for (ModelGroup group : groups)
        {
            boolean whole = carried || picked.contains(ModelNode.group(group.id));

            for (int i = 0; i < group.cubes.size(); i++)
            {
                ModelNode cube = ModelNode.cube(group.id, i);

                if (whole || picked.contains(cube))
                {
                    out.add(cube);
                }
            }

            this.collectPickedCubes(group.children, whole, picked, out);
        }
    }

    private void applyAnchor()
    {
        ModelGroup group = this.sectionGroup();

        if (group == null || UIStudioInspector.sameTransform(this.inspector.anchor, this.inspector.anchorApplied))
        {
            return;
        }

        boolean gesture = this.inspector.groupTransform.isEditing();

        if (!gesture)
        {
            this.inspector.anchor.scale.set(1F, 1F, 1F);
        }

        boolean typed = this.inspector.isRowEdit() && this.inspector.isTypedEdit();
        Vector3f degrees = UIStudioInspector.degreesOf(this.inspector.anchor, group.initial.rotate);
        Vector3f step = new Vector3f(this.inspector.anchor.translate).sub(this.inspector.anchorApplied.translate);
        Vector3f turned = new Vector3f(this.inspector.anchor.rotate).sub(this.inspector.anchorApplied.rotate);
        boolean euler = this.inspector.anchor.rotationMode == Transform.RotationMode.EULER
            && this.inspector.anchorApplied.rotationMode == Transform.RotationMode.EULER;
        boolean scaled = !this.inspector.anchor.scale.equals(this.inspector.anchorApplied.scale);

        this.inspector.anchorApplied.copy(this.inspector.anchor);

        if (step.x != 0F || step.y != 0F || step.z != 0F)
        {
            if (typed)
            {
                for (ModelGroup picked : this.pickedGroups())
                {
                    for (int i = 0; i < 3; i++)
                    {
                        if (step.get(i) != 0F)
                        {
                            picked.initial.translate.setComponent(i, this.inspector.anchor.translate.get(i));
                        }
                    }
                }
            }
            else
            {
                boolean moveGeometry = this.tool != StudioTool.PIVOT && gesture;

                this.distributeStep(step, moveGeometry, gesture);
            }

            group.initial.translate.set(this.inspector.anchor.translate);
        }

        if (!group.initial.rotate.equals(degrees, EPSILON))
        {
            group.initial.rotate.set(degrees);
        }

        if (this.inspector.isRowEdit() && euler && (turned.x != 0F || turned.y != 0F || turned.z != 0F))
        {
            for (ModelGroup picked : this.pickedGroups())
            {
                if (picked == group)
                {
                    continue;
                }

                for (int i = 0; i < 3; i++)
                {
                    if (turned.get(i) != 0F)
                    {
                        picked.initial.rotate.setComponent(i, typed ? degrees.get(i) : picked.initial.rotate.get(i) + MathUtils.toDeg(turned.get(i)));
                    }
                }
            }
        }

        if (scaled)
        {
            if (this.branchScale == null)
            {
                this.branchScale = new ModelBranchScale(group);
            }

            if (this.branchScale.scale(this.inspector.anchor.scale))
            {
                this.dirty.addAll(this.branchScale.groups());
            }
        }
    }

    private void applyCube()
    {
        ModelCube cube = this.sectionCube();

        if (cube == null)
        {
            return;
        }

        if (this.cubeEdit == null && (UIStudioInspector.sameTransform(this.inspector.standin, this.inspector.applied) || this.inspector.standinMatches(cube)))
        {
            this.inspector.applied.copy(this.inspector.standin);

            return;
        }

        boolean gesture = this.inspector.cubeTransform.isEditing();
        boolean geometry = this.tool != StudioTool.PIVOT || !gesture;
        ModelCubeEdit edit = this.cubeEdit();
        Vector3f step = new Vector3f(this.inspector.standin.translate).sub(this.inspector.applied.translate);
        ModelNode leader = this.leaderNode();

        if (leader != null && leader.isCube() && !this.inspector.isRowEdit() && (step.x != 0F || step.y != 0F || step.z != 0F))
        {
            this.distributeStep(step, geometry, false);
        }

        ModelCubeEdit.Source source = gesture
            ? (this.turnsOwnAxes() ? ModelCubeEdit.Source.GIZMO_OWN_AXES : ModelCubeEdit.Source.GIZMO)
            : (this.inspector.isRowEdit() && this.inspector.isTypedEdit() ? ModelCubeEdit.Source.TYPED : ModelCubeEdit.Source.ROW);

        if (edit.carry(this.inspector.standin, geometry, source))
        {
            this.dirty.addAll(edit.groups());
        }

        if (!geometry)
        {
            this.inspector.syncCubeRows(cube);
        }

        this.inspector.applied.copy(this.inspector.standin);
    }

    private boolean turnsOwnAxes()
    {
        TransformGesture gesture = this.inspector.cubeTransform.getGesture();

        return gesture.getOp() == TransformOp.ROTATE && !gesture.isViewRotate() && !gesture.isSphereRotate() && gesture.space().isLocal();
    }

    private ModelCubeEdit cubeEdit()
    {
        if (this.cubeEdit != null)
        {
            return this.cubeEdit;
        }

        ModelNode shown = this.sectionCubeNode();
        ModelNode leader = this.leaderNode();
        boolean own = this.inspector.isRowEdit() || leader == null || !leader.isCube();
        Set<ModelNode> picked = new HashSet<>(this.outliner.getSelected());
        Set<ModelNode> outermost = new HashSet<>(ModelOps.outermostNodes(this.model, this.outliner.getSelected()));
        ModelCubeEdit edit = new ModelCubeEdit(this.inspector.applied);

        for (ModelNode node : this.pickedCubes())
        {
            ModelGroup group = this.model.getGroup(node.group());

            edit.add(group, group.cubes.get(node.cube()), own || picked.contains(node), own || outermost.contains(node), node.equals(shown));
        }

        return this.cubeEdit = edit;
    }

    private void distributeStep(Vector3f step, boolean geometry, boolean includeCubes)
    {
        List<ModelNode> nodes = geometry
            ? ModelOps.outermostNodes(this.model, this.outliner.getSelected())
            : this.outliner.getSelected();

        for (ModelNode node : nodes)
        {
            ModelGroup group = this.model.getGroup(node.group());

            if (group == null || (node.isCube() && !includeCubes))
            {
                continue;
            }

            if (node.isGroup())
            {
                if (geometry)
                {
                    this.model.shiftGroup(group, step);
                    this.dirty.addAll(this.model.collectSubtree(group, new ArrayList<>()));
                }
                else
                {
                    group.initial.translate.add(step);
                }
            }
            else if (node.cube() < group.cubes.size())
            {
                ModelCube cube = group.cubes.get(node.cube());

                if (geometry)
                {
                    cube.shift(step);
                }
                else
                {
                    cube.pivot.add(step);
                }

                this.dirty.add(group);
            }
        }
    }

    private void bake()
    {
        if (this.dirty.isEmpty() || this.model == null)
        {
            return;
        }

        this.model.refreshGeometry(this.dirty);

        if (this.instance != null)
        {
            this.instance.rebakeGroups(this.dirty);
        }

        this.dirty.clear();
        this.unsettled = true;
    }

    private void settle()
    {
        this.bake();

        if (this.unsettled)
        {
            this.unsettled = false;
            this.modelPanel.refresh();
        }
    }

    private void syncStandins()
    {
        ModelGroup group = this.sectionGroup();

        if (group != null && !this.inspector.anchorMatches(group))
        {
            this.inspector.loadAnchor(group);
            this.inspector.groupTransform.setTransform(this.inspector.anchor);
        }

        ModelCube cube = this.sectionCube();

        if (cube != null && !this.inspector.standinMatches(cube))
        {
            this.inspector.loadCube(cube);
            this.inspector.cubeTransform.setTransform(this.inspector.standin);
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.applyAnchor();
        this.applyCube();

        boolean active = this.inspector.groupTransform.isEditing()
            || this.inspector.cubeTransform.isEditing()
            || this.inspector.isPadDragging()
            || this.uvPanel.isDragging();

        if (active)
        {
            this.bake();
        }
        else
        {
            this.settle();
            this.cubeEdit = null;
            this.branchScale = null;
            this.syncStandins();
        }

        context.batcher.box(this.area.x, this.inspector.area.y - 2, this.area.ex(), this.inspector.area.y, Colors.setA(Colors.WHITE, 0.12F));

        super.render(context);
    }

    private MapType snapshot()
    {
        return this.model == null ? null : this.model.toData();
    }

    private void runStructureEdit(IKey label, Runnable mutation)
    {
        if (this.model == null)
        {
            return;
        }

        MapType prev = this.snapshot();

        mutation.run();
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), null, prev, this.snapshot()));
        this.modelPanel.closeModelEdit();
        this.modelPanel.modelStructureChanged();
    }

    @Override
    public StudioTool getTool()
    {
        return this.tool;
    }

    @Override
    public void setTool(StudioTool tool)
    {
        this.tool = tool;
    }

    @Override
    public boolean hasSelection()
    {
        return this.model != null && !this.outliner.getSelected().isEmpty();
    }

    @Override
    public boolean hasBoneTarget()
    {
        return this.model != null && (this.leaderNode() != null || !this.model.topGroups.isEmpty());
    }

    @Override
    public boolean isShowSkeleton()
    {
        return this.showSkeleton;
    }

    @Override
    public void toggleShowSkeleton()
    {
        this.showSkeleton = !this.showSkeleton;
        this.modelPanel.renderer.setShowSkeleton(this.showSkeleton);
    }

    @Override
    public boolean isShowOutlines()
    {
        return this.showOutlines;
    }

    @Override
    public void toggleShowOutlines()
    {
        this.showOutlines = !this.showOutlines;
    }

    @Override
    public void onToolbarAddCube()
    {
        this.onAddCube(this.leaderNode());
    }

    @Override
    public void onToolbarAddBone()
    {
        this.onAddBone(this.leaderNode());
    }

    @Override
    public void onToolbarDuplicate()
    {
        this.onDuplicate();
    }

    @Override
    public void onToolbarMirrorX()
    {
        this.onMirrorX();
    }

    @Override
    public void onToolbarCenterPivot()
    {
        this.onCenterPivot();
    }

    @Override
    public void onToolbarDelete()
    {
        this.onDelete();
    }

    @Override
    public void onToolbarAutoRig()
    {
        if (this.model == null)
        {
            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.POSE, UIKeys.MODEL_EDITOR_STUDIO_RIG_HUMANOID, () -> this.applyRigPreset(AutoRigHelper.RigPreset.HUMANOID));
            menu.action(Icons.LIMB, UIKeys.MODEL_EDITOR_STUDIO_RIG_QUADRUPED, () -> this.applyRigPreset(AutoRigHelper.RigPreset.QUADRUPED));
            menu.action(Icons.BLOCK, UIKeys.MODEL_EDITOR_STUDIO_RIG_FREE, () -> this.applyRigPreset(AutoRigHelper.RigPreset.FREE));
            menu.action(Icons.WRENCH, UIKeys.MODEL_EDITOR_STUDIO_RIG_AUTO_MAP, this::autoMapRig);
        });
    }

    private void applyRigPreset(AutoRigHelper.RigPreset preset)
    {
        if (this.model == null)
        {
            return;
        }

        MapType prev = this.snapshot();

        AutoRigHelper.applyPreset(this.model, this.modelPanel.getData(), preset);

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_STUDIO_AUTO_RIG.get(), null, prev, this.snapshot()));
        this.modelPanel.closeModelEdit();
        this.modelPanel.modelStructureChanged();
        this.modelPanel.reloadAllEditors();
        this.getContext().notifySuccess(UIKeys.MODEL_EDITOR_STUDIO_RIG_APPLIED);
    }

    private void autoMapRig()
    {
        if (this.model == null)
        {
            return;
        }

        MapType prev = this.snapshot();
        UIMixamoAutoRigOverlay overlay = new UIMixamoAutoRigOverlay(this.model, this.modelPanel.getData(), (result) ->
        {
            this.showSkeleton = true;
            this.modelPanel.renderer.setShowSkeleton(true);
            this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_TITLE.get(), null, prev, this.snapshot()));
            this.modelPanel.closeModelEdit();
            this.modelPanel.modelStructureChanged();
            this.modelPanel.reloadAllEditors();

            if (this.getContext() != null && result != null && result.message != null)
            {
                this.getContext().notifySuccess(result.message);
            }
        });

        UIOverlay.addOverlay(this.getContext(), overlay, 0.84F, 0.86F);
    }

    @Override
    public void onToolbarExportBBModel()
    {
        if (this.instance == null)
        {
            return;
        }

        File dir = this.resolveModelDir();
        String baseName = this.instance.id != null && !this.instance.id.isEmpty() ? this.instance.id.replace('/', '_') : "model";
        File outFile = new File(dir, baseName + ".bbmodel");

        if (BBModelCodec.exportToFile(this.instance, outFile))
        {
            this.getContext().notifySuccess(UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_EXPORTED.format(outFile.getName()));
        }
        else
        {
            this.getContext().notifyError(UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_FAILED);
        }
    }

    @Override
    public void onToolbarImportBBModel()
    {
        if (this.instance == null || this.model == null)
        {
            return;
        }

        List<File> found = new ArrayList<>();

        this.scanBBModels(this.resolveModelDir(), 1, found);
        this.scanBBModels(BBSMod.getAssetsPath(ModelManager.MODELS_PREFIX), 2, found);

        this.getContext().replaceContextMenu((menu) ->
        {
            for (File f : found)
            {
                menu.action(Icons.UPLOAD, IKey.raw(f.getName()), () -> this.importBBModelFile(f));
            }

            menu.action(Icons.FOLDER, UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_FROM_PATH, () ->
            {
                UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(
                    UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_IMPORT,
                    UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_PATH_PROMPT,
                    (path) ->
                    {
                        if (path != null && !path.isBlank())
                        {
                            this.importBBModelFile(new File(path.trim()));
                        }
                    }
                );

                UIOverlay.addOverlay(this.getContext(), prompt);
            });
        });
    }

    private File resolveModelDir()
    {
        Link link = this.instance != null ? this.instance.getModelFile() : null;
        File file = link == null ? null : BBSMod.getProvider().getFile(link);

        if (file != null && file.getParentFile() != null)
        {
            return file.getParentFile();
        }

        String id = this.instance != null && this.instance.id != null ? this.instance.id : "model";

        return BBSMod.getAssetsPath(ModelManager.MODELS_PREFIX + id + "/");
    }

    private void scanBBModels(File dir, int depth, List<File> out)
    {
        if (dir == null || !dir.isDirectory() || depth < 0)
        {
            return;
        }

        File[] files = dir.listFiles();

        if (files == null)
        {
            return;
        }

        for (File f : files)
        {
            if (f.isFile() && f.getName().toLowerCase().endsWith(".bbmodel") && !out.contains(f))
            {
                out.add(f);
            }
            else if (f.isDirectory() && depth > 0)
            {
                this.scanBBModels(f, depth - 1, out);
            }
        }
    }

    private void importBBModelFile(File file)
    {
        if (this.instance == null || this.model == null)
        {
            return;
        }

        MapType prev = this.snapshot();

        if (BBModelCodec.importFromFile(file, this.instance))
        {
            this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_IMPORT.get(), null, prev, this.snapshot()));
            this.modelPanel.closeModelEdit();
            this.modelPanel.modelStructureChanged();
            this.modelPanel.reloadAllEditors();
            this.getContext().notifySuccess(UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_IMPORTED.format(file.getName()));
        }
        else
        {
            this.getContext().notifyError(UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_FAILED);
        }
    }

    @Override
    public void onSelectionChanged(List<ModelNode> selection)
    {
        this.fillSelection();
    }

    @Override
    public void onAddBone(ModelNode contextNode)
    {
        if (this.model == null)
        {
            return;
        }

        ModelNode base = contextNode != null ? contextNode : this.leaderNode();
        ModelGroup parent = base == null ? null : this.model.getGroup(base.group());
        String[] created = new String[1];

        this.runStructureEdit(UIKeys.MODEL_EDITOR_MODEL_UNDO_ADD.format("bone"), () ->
        {
            ModelGroup group = ModelOps.addGroup(this.model, parent, "bone");

            created[0] = group == null ? null : group.id;
        });

        if (created[0] != null)
        {
            this.outliner.setSelected(ModelNode.group(created[0]));
            this.fillSelection();
        }
    }

    @Override
    public void onAddCube(ModelNode contextNode)
    {
        if (this.model == null)
        {
            return;
        }

        ModelNode base = contextNode != null ? contextNode : this.leaderNode();
        ModelGroup group = base != null ? this.model.getGroup(base.group()) : (this.model.topGroups.isEmpty() ? null : this.model.topGroups.get(0));

        if (group == null)
        {
            group = ModelOps.addGroup(this.model, null, "bone");
        }

        ModelGroup target = group;
        int insertAt = base != null && base.isCube() && base.group().equals(target.id) ? base.cube() + 1 : target.cubes.size();
        int[] landed = new int[1];

        this.runStructureEdit(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_ADD.format(target.id), () ->
        {
            landed[0] = ModelOps.addCube(this.model, target, insertAt);
        });

        if (landed[0] >= 0)
        {
            this.outliner.setSelected(ModelNode.cube(target.id, landed[0]));
            this.fillSelection();
        }
    }

    @Override
    public void onDuplicate()
    {
        List<ModelNode> sel = this.outliner.getSelected();

        if (this.model == null || sel.isEmpty())
        {
            return;
        }

        List<ModelNode> created = new ArrayList<>();
        IKey label = sel.size() == 1
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_DUPLICATE.format(this.nodeLabel(sel.get(0)))
            : UIKeys.MODEL_EDITOR_MODEL_UNDO_DUPLICATE_MANY.format(sel.size());

        this.runStructureEdit(label, () -> created.addAll(ModelOps.duplicateNodes(this.model, sel)));

        if (!created.isEmpty())
        {
            this.outliner.setSelected(created);
            this.fillSelection();
        }
    }

    @Override
    public void onMirrorX()
    {
        List<ModelNode> outer = this.model == null ? List.of() : ModelOps.outermostNodes(this.model, this.outliner.getSelected());

        if (outer.isEmpty())
        {
            return;
        }

        MapType prev = this.snapshot();
        boolean any = false;

        for (ModelNode node : outer)
        {
            any |= ModelOps.mirrorNodeX(this.model, node);

            ModelGroup g = this.model.getGroup(node.group());

            if (g != null)
            {
                this.dirty.addAll(this.model.collectSubtree(g, new ArrayList<>()));
            }
        }

        if (!any)
        {
            return;
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_STUDIO_MIRROR_X.get(), null, prev, this.snapshot()));
        this.modelPanel.closeModelEdit();
        this.settle();
        this.fillSelection();
    }

    @Override
    public void onCenterPivot()
    {
        if (this.model == null || this.outliner.getSelected().isEmpty())
        {
            return;
        }

        MapType prev = this.snapshot();
        int centered = 0;

        for (ModelNode node : this.outliner.getSelected())
        {
            ModelGroup group = this.model.getGroup(node.group());

            if (group == null)
            {
                continue;
            }

            if (node.isGroup() && ModelOps.centerGroupPivot(group))
            {
                centered++;
            }
            else if (node.isCube() && node.cube() >= 0 && node.cube() < group.cubes.size() && ModelOps.centerCubePivot(group.cubes.get(node.cube())))
            {
                this.dirty.add(group);
                centered++;
            }
        }

        if (centered == 0)
        {
            return;
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_STUDIO_CENTER_PIVOT.get(), null, prev, this.snapshot()));
        this.modelPanel.closeModelEdit();
        this.endTransformEdit();
    }

    @Override
    public void onResetRotation()
    {
        if (this.model == null || this.outliner.getSelected().isEmpty())
        {
            return;
        }

        MapType prev = this.snapshot();
        boolean changed = false;

        for (ModelNode node : this.outliner.getSelected())
        {
            ModelGroup group = this.model.getGroup(node.group());

            if (group == null)
            {
                continue;
            }

            if (node.isGroup() && !group.initial.rotate.equals(0F, 0F, 0F))
            {
                group.initial.rotate.set(0F, 0F, 0F);
                changed = true;
            }
            else if (node.isCube() && node.cube() >= 0 && node.cube() < group.cubes.size())
            {
                ModelCube cube = group.cubes.get(node.cube());

                if (!cube.rotate.equals(0F, 0F, 0F))
                {
                    cube.rotate.set(0F, 0F, 0F);
                    this.dirty.add(group);
                    changed = true;
                }
            }
        }

        if (!changed)
        {
            return;
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_STUDIO_RESET_ROTATION.get(), null, prev, this.snapshot()));
        this.modelPanel.closeModelEdit();
        this.endTransformEdit();
    }

    @Override
    public void onFocusRename()
    {
        this.inspector.focusName();
    }

    @Override
    public void onDelete()
    {
        List<ModelNode> outer = this.model == null ? List.of() : ModelOps.outermostNodes(this.model, this.outliner.getSelected());

        if (outer.isEmpty())
        {
            return;
        }

        int groups = 0;

        for (ModelNode node : outer)
        {
            if (node.isGroup())
            {
                groups++;
            }
        }

        if (groups == 0)
        {
            this.performDelete(outer);

            return;
        }

        IKey question = groups < outer.size()
            ? UIKeys.MODEL_EDITOR_MODEL_REMOVE_CONFIRM_ROWS.format(outer.size())
            : outer.size() == 1
                ? UIKeys.MODEL_EDITOR_MODEL_GROUP_REMOVE_CONFIRM.format(outer.get(0).group())
                : UIKeys.MODEL_EDITOR_MODEL_GROUP_REMOVE_CONFIRM_MANY.format(outer.size());

        UIOverlay.addOverlay(this.getContext(), new UIConfirmOverlayPanel(
            UIKeys.MODEL_EDITOR_MODEL_REMOVE,
            question,
            (confirm) ->
            {
                if (confirm)
                {
                    this.performDelete(outer);
                }
            }
        ));
    }

    private void performDelete(List<ModelNode> nodes)
    {
        IKey label = nodes.size() == 1
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_REMOVE.format(this.nodeLabel(nodes.get(0)))
            : UIKeys.MODEL_EDITOR_MODEL_UNDO_REMOVE_MANY.format(nodes.size());

        this.outliner.setSelected((ModelNode) null);
        this.runStructureEdit(label, () -> ModelOps.deleteNodes(this.model, nodes));

        List<ModelNode> remaining = this.outliner.getList().getList();

        if (!remaining.isEmpty())
        {
            this.outliner.setSelected(remaining.get(0));
        }

        this.fillSelection();
    }

    @Override
    public void onReparent(ModelNode dragged, String targetGroupId, int insertIndex)
    {
        if (this.model == null || dragged == null)
        {
            return;
        }

        ModelNode[] landed = new ModelNode[1];

        this.runStructureEdit(UIKeys.MODEL_EDITOR_MODEL_UNDO_MOVE.format(this.nodeLabel(dragged)), () ->
        {
            landed[0] = ModelOps.reparentNode(this.model, dragged, targetGroupId, insertIndex);
        });

        if (landed[0] != null)
        {
            this.outliner.setSelected(landed[0]);
            this.fillSelection();
        }
    }

    @Override
    public void onVisibilityChanged(ModelGroup group)
    {
        this.modelPanel.markModelEdited();
        this.modelPanel.refresh();
    }

    @Override
    public void beginTransformEdit()
    {
        this.beginModelEdit();
    }

    @Override
    public void commitGroupTransform()
    {
        ModelGroup group = this.sectionGroup();

        if (group == null || this.before == null)
        {
            this.before = null;

            return;
        }

        this.applyAnchor();

        boolean scaling = this.inspector.groupTransform.isEditing() && this.inspector.groupTransform.getGesture().getOp() == TransformOp.SCALE;
        int count = this.pickedGroups().size();
        IKey label = scaling
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_SCALE.format(group.id)
            : count > 1
                ? UIKeys.MODEL_EDITOR_MODEL_UNDO_TRANSFORM_MANY.format(count)
                : UIKeys.MODEL_EDITOR_MODEL_UNDO_TRANSFORM.format(group.id);

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), (scaling ? "scale:" : "transform:") + group.id, this.before, this.snapshot()));
        this.before = null;
    }

    @Override
    public void commitCubeTransform()
    {
        ModelNode shown = this.sectionCubeNode();

        if (shown == null || this.before == null)
        {
            this.before = null;

            return;
        }

        this.applyCube();

        int count = this.pickedCubes().size();
        IKey label = count > 1
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_TRANSFORM_MANY.format(count)
            : UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_TRANSFORM.format(this.nodeLabel(shown));

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), "transform:" + shown.key(), this.before, this.snapshot()));
        this.before = null;
    }

    @Override
    public void endTransformEdit()
    {
        this.cubeEdit = null;
        this.branchScale = null;
        this.modelPanel.closeModelEdit();
        this.settle();

        ModelCube cube = this.sectionCube();

        if (cube != null)
        {
            this.inspector.loadCube(cube);
            this.inspector.cubeTransform.setTransform(this.inspector.standin);
        }

        ModelGroup group = this.sectionGroup();

        if (group != null && !this.inspector.anchorMatches(group))
        {
            this.inspector.loadAnchor(group);
            this.inspector.groupTransform.setTransform(this.inspector.anchor);
        }

        this.uvPanel.fill();
    }

    @Override
    public void onRename(String to)
    {
        ModelNode leader = this.leaderNode();

        if (leader == null || this.model == null)
        {
            return;
        }

        String trimmed = to.trim();

        if (leader.isCube() && this.isSingle())
        {
            ModelCube cube = this.leadCube();

            if (cube == null || trimmed.equals(cube.name))
            {
                this.inspector.setNameText(cube == null ? "" : cube.name);

                return;
            }

            String from = UIStudioOutliner.formatCubeLabel(cube, leader.cube());
            String named = trimmed.isEmpty() ? UIKeys.MODEL_EDITOR_MODEL_CUBE_LABEL.format(leader.cube() + 1).get() : trimmed;

            this.runStructureEdit(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_RENAME.format(from, named), () -> cube.name = trimmed);
            this.outliner.setSelected(leader);
            this.fillSelection();

            return;
        }

        ModelGroup group = this.leadGroup();
        String from = group == null ? null : group.id;

        if (from == null || trimmed.isEmpty() || trimmed.equals(from) || this.model.getGroup(trimmed) != null)
        {
            this.inspector.setNameText(from == null ? "" : from);

            return;
        }

        MapType modelBefore = this.snapshot();
        MapType configBefore = this.modelPanel.getData().toData().asMap();

        this.modelPanel.renameBone(from, trimmed);
        this.modelPanel.pushModelEdit(new ModelEditUndo(
            this.modelPanel,
            UIKeys.MODEL_EDITOR_MODEL_UNDO_RENAME.format(from, trimmed).get(),
            null,
            modelBefore,
            this.snapshot(),
            configBefore,
            this.modelPanel.getData().toData().asMap(),
            from,
            trimmed
        ));
        this.modelPanel.closeModelEdit();
        this.modelPanel.modelStructureChanged();
        this.outliner.setSelected(ModelNode.group(trimmed));
        this.fillSelection();
    }

    @Override
    public void onSetCubePivot(int axis, float value, boolean typed)
    {
        ModelNode shown = this.sectionCubeNode();
        ModelCube cube = this.sectionCube();

        if (cube == null || cube.pivot.get(axis) == value)
        {
            return;
        }

        MapType prev = this.snapshot();
        ModelCubeEdit edit = this.cubeEdit();

        if (edit.pivot(axis, value, typed))
        {
            this.dirty.addAll(edit.groups());
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(
            this.modelPanel,
            UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_PIVOT.format(this.nodeLabel(shown)).get(),
            "pivot:" + shown.key(),
            prev,
            this.snapshot()
        ));
    }

    @Override
    public void onSetInflate(float value, boolean typed)
    {
        ModelNode shown = this.sectionCubeNode();
        ModelCube cube = this.sectionCube();

        if (cube == null || cube.inflate == value)
        {
            return;
        }

        MapType prev = this.snapshot();
        ModelCubeEdit edit = this.cubeEdit();

        if (edit.inflate(value, typed))
        {
            this.dirty.addAll(edit.groups());
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(
            this.modelPanel,
            UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_INFLATE.format(this.nodeLabel(shown)).get(),
            "inflate:" + shown.key(),
            prev,
            this.snapshot()
        ));
    }

    @Override
    public void onPasteCubes(Vector3d origin, Vector3d size, Vector3d rotation)
    {
        if (this.sectionCube() == null)
        {
            return;
        }

        List<ModelNode> nodes = this.pickedCubes();
        MapType prev = this.snapshot();

        this.cubeEdit = null;

        for (ModelNode node : nodes)
        {
            ModelGroup group = this.model.getGroup(node.group());
            ModelCube cube = group.cubes.get(node.cube());

            if (origin != null)
            {
                Vector3f to = new Vector3f((float) origin.x, (float) origin.y, (float) origin.z);

                cube.pivot.add(new Vector3f(to).sub(cube.origin));
                cube.origin.set(to);
            }

            if (size != null)
            {
                cube.size.set((float) size.x, (float) size.y, (float) size.z);
            }

            if (rotation != null)
            {
                cube.rotate.set((float) rotation.x, (float) rotation.y, (float) rotation.z);
            }

            this.dirty.add(group);
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(
            this.modelPanel,
            UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_TRANSFORM.format(nodes.size()).get(),
            null,
            prev,
            this.snapshot()
        ));
        this.endTransformEdit();
    }

    @Override
    public GizmoDrag buildHotkeyDrag()
    {
        ModelSlotTarget target = this.shownTarget();

        return target == null ? null : this.modelPanel.renderer.buildGizmoDrag(target);
    }

    @Override
    public boolean isTargetKind(ModelSlotKind kind)
    {
        ModelSlotTarget target = this.shownTarget();

        return target != null && target.kind() == kind;
    }

    @Override
    public boolean canHotkeyGroupTransform(TransformOp op)
    {
        return op == TransformOp.TRANSLATE || this.isSingleGroup();
    }

    @Override
    public boolean canHotkeyCubeTransform(TransformOp op)
    {
        return op == TransformOp.TRANSLATE || this.cubesOnly();
    }

    @Override
    public ModelInstance getInstance()
    {
        return this.instance;
    }

    @Override
    public Model getModel()
    {
        return this.model;
    }

    @Override
    public ModelCube getSelectedCube()
    {
        return this.leadCube();
    }

    @Override
    public void beginModelEdit()
    {
        if (this.model != null)
        {
            this.before = this.snapshot();
        }
    }

    @Override
    public void editCube(IKey label, String mergeKey, Runnable mutation)
    {
        ModelNode leader = this.leaderNode();

        if (this.model == null || leader == null || !leader.isCube())
        {
            return;
        }

        MapType prev = this.before != null ? this.before : this.snapshot();

        mutation.run();
        this.dirty.add(this.model.getGroup(leader.group()));
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), mergeKey == null ? null : mergeKey + ":" + leader.key(), prev, this.snapshot()));
        this.before = null;
    }

    @Override
    public void editModel(IKey label, String mergeKey, Runnable mutation)
    {
        if (this.model == null)
        {
            return;
        }

        MapType prev = this.before != null ? this.before : this.snapshot();

        mutation.run();
        this.dirty.addAll(this.model.getOrderedGroups());
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), mergeKey, prev, this.snapshot()));
        this.before = null;
    }

    @Override
    public void closeEdit()
    {
        this.endTransformEdit();
    }

    private String nodeLabel(ModelNode node)
    {
        if (node == null)
        {
            return "";
        }

        ModelGroup group = this.model == null ? null : this.model.getGroup(node.group());
        ModelCube cube = node.isCube() && group != null && node.cube() >= 0 && node.cube() < group.cubes.size()
            ? group.cubes.get(node.cube())
            : null;

        return cube == null ? node.group() : UIStudioOutliner.formatCubeLabel(cube, node.cube());
    }
}
