package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UITrackpadDragEndEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformGesture;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformOp;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.bones.UIBonePickerContextMenu;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector2f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIModelGeometryEditor extends UIElement
{
    private static final float EPSILON = 1E-4F;

    private static final float NEW_CUBE_SIDE = 4F;

    private static final Gizmo.HandleMask ANCHOR_MASK = Gizmo.HandleMask.of(
        EnumSet.of(Gizmo.Op.MOVE, Gizmo.Op.SCREEN, Gizmo.Op.ROTATE, Gizmo.Op.VIEW, Gizmo.Op.TRACKBALL, Gizmo.Op.SCALE, Gizmo.Op.SCALE_ALL),
        EnumSet.allOf(Axis.class)
    );

    private static final Gizmo.HandleMask MANY_MASK = Gizmo.HandleMask.of(
        EnumSet.of(Gizmo.Op.MOVE, Gizmo.Op.SCREEN),
        EnumSet.noneOf(Axis.class)
    );

    private final UIModelEditorPanel modelPanel;

    private final UIScrollView page;
    private final UIModelTree tree;
    private final UISearchList<ModelNode> search;
    private final UIIcon addCube;
    private final UIIcon ikBones;
    private final UIElement body;
    private final UITextbox name;

    private final UIPropTransform transform;
    private final Transform anchor = new Transform();

    private final Transform anchorApplied = new Transform();

    private boolean rowEdit;
    private boolean typedEdit;

    private final UIPropTransform cubeTransform;
    private final Transform standin = new Transform();

    private final Transform applied = new Transform();

    private ModelCubeEdit cubeEdit;

    private ModelBranchScale branchScale;

    private final UIElement pivotRow;
    private final UIIcon pivotIcon;
    private final UITrackpad[] pivotFields = new UITrackpad[3];
    private final UITrackpad inflate;
    private final UIElement inflateRow;

    private final UIModelCubeUV cubeUV;

    private final Set<ModelGroup> dirty = Collections.newSetFromMap(new IdentityHashMap<>());

    private boolean unsettled;

    private MapType before;

    private Model model;

    private ModelInstance instance;

    private static boolean pivotOnly;

    public UIModelGeometryEditor(UIModelEditorPanel panel)
    {
        this.modelPanel = panel;

        this.tree = new UIModelTree((list) -> this.fillSelection())
            .onReorder(this::moveNode)
            .onDrop(this::dropNode);
        this.tree.context(this::fillNodeMenu);
        this.search = new UISearchList<>(this.tree);
        this.search.label(UIKeys.GENERAL_SEARCH);
        this.search.h(20 + UIModelTree.ROW * 6).expand();

        UIIcon add = new UIIcon(Icons.ADD, (b) -> this.addGroup());

        add.tooltip(UIKeys.MODEL_EDITOR_MODEL_GROUP_ADD);
        this.addCube = new UIIcon(Icons.BLOCK, (b) -> this.addCube());
        this.addCube.tooltip(UIKeys.MODEL_EDITOR_MODEL_CUBE_ADD);
        this.ikBones = new UIIcon(Icons.IK, (b) -> this.pickIKParent());
        this.ikBones.tooltip(UIKeys.MODEL_EDITOR_MODEL_GROUP_IK_BONES);

        UIIcon pivot = new UIIcon(Icons.SPHERE, (b) -> togglePivotOnly());

        pivot.highlight(UIModelGeometryEditor::isPivotOnly, Direction.BOTTOM);
        pivot.tooltip(UIKeys.MODEL_EDITOR_MODEL_PIVOT_ONLY);

        this.name = new UITextbox(64, this::rename);
        this.name.delayedInput();

        this.transform = new UIPropTransform().noScale();
        this.transform.labels(UIKeys.MODEL_EDITOR_MODEL_PIVOT, UIKeys.TRANSFORMS_SCALE, UIKeys.MODEL_EDITOR_MODEL_ROTATION);
        this.transform.callbacks(this::beginEdit, this::commitGroupEdit, this::endEdit);
        this.transform.hotkeyDrag(() ->
        {
            ModelSlotTarget target = this.shownTarget();

            return target == null ? null : this.modelPanel.renderer.buildGizmoDrag(target);
        });
        this.transform.enableHotkeys(() -> this.targetIs(ModelSlotKind.ANCHOR), (op) -> op == TransformOp.TRANSLATE || this.singleGroup());
        this.transform.translateAction(UIKeys.MODEL_EDITOR_MODEL_GROUP_CENTER_ANCHOR, Icons.SPHERE, this::centerAnchor);

        this.cubeTransform = new UICubeTransform().noUniformScale();
        this.cubeTransform.labels(UIKeys.MODEL_EDITOR_MODEL_CUBE_POSITION, UIKeys.MODEL_EDITOR_MODEL_CUBE_SIZE, UIKeys.MODEL_EDITOR_MODEL_ROTATION);
        this.cubeTransform.callbacks(this::beginEdit, this::commitCubeEdit, this::endEdit);
        this.cubeTransform.hotkeyDrag(() ->
        {
            ModelSlotTarget target = this.shownTarget();

            return target == null ? null : this.modelPanel.renderer.buildGizmoDrag(target);
        });
        this.cubeTransform.enableHotkeys(() -> this.targetIs(ModelSlotKind.CUBE), (op) -> op == TransformOp.TRANSLATE || this.cubesOnly());

        IKey raw = IKey.constant("%s (%s)");
        IKey[] axes = {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z};
        int[] colors = {Colors.RED, Colors.GREEN, Colors.BLUE};

        for (int i = 0; i < 3; i++)
        {
            int axis = i;
            UITrackpad field = new UITrackpad((v) -> this.setCubePivot(axis, v.floatValue())).block().onlyNumbers();

            field.tooltip(raw.format(UIKeys.MODEL_EDITOR_MODEL_PIVOT, axes[i]));
            field.textbox.setColor(colors[i]);
            field.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.endEdit());
            this.pivotFields[i] = field;
        }

        this.pivotIcon = new UIIcon(Icons.SPHERE, (b) -> this.centerCubePivots());
        this.pivotIcon.disabledColor = this.pivotIcon.hoverColor = Colors.WHITE;
        this.pivotIcon.tooltip(UIKeys.MODEL_EDITOR_MODEL_CUBE_CENTER_PIVOT);
        this.pivotRow = this.cubeTransform.addRow(this.pivotIcon, this.pivotFields[0], this.pivotFields[1], this.pivotFields[2]);

        this.inflate = new UITrackpad((v) -> this.setInflate(v.floatValue()));
        this.inflate.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.endEdit());
        this.inflateRow = UI.labelRow(UIKeys.MODEL_EDITOR_MODEL_CUBE_INFLATE, this.inflate);

        this.cubeUV = new UIModelCubeUV(this);

        this.trackRowEdits(
            this.cubeTransform.tx, this.cubeTransform.ty, this.cubeTransform.tz,
            this.cubeTransform.sx, this.cubeTransform.sy, this.cubeTransform.sz,
            this.cubeTransform.rx, this.cubeTransform.ry, this.cubeTransform.rz,
            this.transform.tx, this.transform.ty, this.transform.tz,
            this.transform.rx, this.transform.ry, this.transform.rz,
            this.pivotFields[0], this.pivotFields[1], this.pivotFields[2],
            this.inflate
        );

        this.body = new UIElement();
        this.body.column(UIConstants.MARGIN).vertical().stretch();
        this.body.add(UI.labelRow(UIKeys.MODEL_EDITOR_MODEL_GROUP_NAME, this.name), this.cubeTransform, this.transform, this.inflateRow);

        this.page = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, UI.strip(UIConstants.ICON_SIZE, add, this.addCube, this.ikBones, pivot), this.search, this.body);
        this.page.full(this);
        this.add(this.page);

        this.registerKeybinds();
    }

    private void registerKeybinds()
    {
        IKey category = UIKeys.MODEL_EDITOR_TITLE;
        Supplier<Boolean> open = () -> this.model != null;
        Supplier<Boolean> any = () -> !this.tree.getCurrent().isEmpty();
        Supplier<Boolean> inGroup = () -> this.leaderNode() != null;

        this.tree.keys().register(Keys.MODEL_EDITOR_GROUP_ADD, this::addGroup).inside().active(open).category(category);
        this.tree.keys().register(Keys.MODEL_EDITOR_CUBE_ADD, this::addCube).inside().active(inGroup).category(category);
        this.tree.keys().register(Keys.MODEL_EDITOR_GROUP_DUPE, this::duplicateNodes).inside().active(any).category(category);
        this.tree.keys().register(Keys.DELETE, this::askRemoveNodes).inside().active(any).category(category);
        this.tree.keys().register(Keys.MODEL_EDITOR_GROUP_RENAME, this::editName).inside().active(this::single).category(category);
        this.tree.keys().register(Keys.MODEL_EDITOR_GROUP_IK_BONES, this::pickIKParent).inside().active(this::singleGroup).category(category);

        this.keys().register(Keys.MODEL_EDITOR_EXPAND_ALL, () -> this.tree.setAllExpanded(true)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_COLLAPSE_ALL, () -> this.tree.setAllExpanded(false)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_PIVOT_ONLY, UIModelGeometryEditor::togglePivotOnly).active(open).category(category);
    }

    private void trackRowEdits(UITrackpad... pads)
    {
        for (UITrackpad pad : pads)
        {
            Consumer<Double> callback = pad.callback;

            pad.callback = (value) ->
            {
                boolean row = this.rowEdit;
                boolean typed = this.typedEdit;

                this.rowEdit = true;
                this.typedEdit = pad.textbox.isFocused() && !pad.isDragging();

                try
                {
                    callback.accept(value);
                }
                finally
                {
                    this.rowEdit = row;
                    this.typedEdit = typed;
                }
            };
        }
    }

    private void editName()
    {
        this.getContext().focus(this.name);
    }

    public static boolean isPivotOnly()
    {
        return pivotOnly;
    }

    public static void togglePivotOnly()
    {
        pivotOnly = !pivotOnly;
    }

    private ModelNode leaderNode()
    {
        return this.model == null ? null : this.tree.getCurrentFirst();
    }

    public String getSelected()
    {
        ModelNode node = this.leaderNode();

        return node != null && node.isGroup() && this.tree.getCurrent().size() == 1 ? node.group() : null;
    }

    public ModelSlotTarget shownTarget()
    {
        ModelNode leader = this.leaderNode();

        if (leader == null)
        {
            return null;
        }

        if (leader.isCube())
        {
            return this.leadCube() == null
                ? null
                : new ModelSlotTarget(leader.group(), ModelSlotKind.CUBE, this.cubeTransform, this::applyCube, this.cubesOnly() ? Gizmo.HandleMask.ALL : MANY_MASK, leader.cube());
        }

        return new ModelSlotTarget(leader.group(), ModelSlotKind.ANCHOR, this.transform, this::applyAnchor, this.single() ? ANCHOR_MASK : MANY_MASK);
    }

    private String leader()
    {
        ModelNode node = this.leaderNode();

        return node != null && node.isGroup() ? node.group() : null;
    }

    private boolean single()
    {
        return this.model != null && this.tree.getCurrent().size() == 1;
    }

    private boolean cubesOnly()
    {
        if (this.model == null || this.tree.getCurrent().isEmpty())
        {
            return false;
        }

        for (ModelNode node : this.tree.getCurrent())
        {
            if (!node.isCube())
            {
                return false;
            }
        }

        return true;
    }

    private boolean singleGroup()
    {
        return this.getSelected() != null;
    }

    private ModelGroup leadGroup()
    {
        String id = this.leader();

        return id == null ? null : this.model.getGroup(id);
    }

    ModelCube pickedCube()
    {
        return this.leadCube();
    }

    Model pickedModel()
    {
        return this.model;
    }

    ModelInstance pickedInstance()
    {
        return this.instance;
    }

    public UIElement uvPanel()
    {
        return this.cubeUV;
    }

    private ModelCube leadCube()
    {
        ModelNode node = this.leaderNode();
        ModelGroup group = node != null && node.isCube() ? this.model.getGroup(node.group()) : null;

        return group != null && node.cube() < group.cubes.size() ? group.cubes.get(node.cube()) : null;
    }

    private ModelGroup sectionGroup()
    {
        ModelGroup lead = this.leadGroup();

        if (lead != null || this.model == null)
        {
            return lead;
        }

        for (ModelNode node : this.tree.getCurrent())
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

    private boolean targetIs(ModelSlotKind kind)
    {
        ModelSlotTarget target = this.shownTarget();

        return target != null && target.kind() == kind;
    }

    public void fill(ModelInstance instance)
    {
        this.instance = instance;
        this.model = instance != null && instance.getModel() instanceof Model model ? model : null;
        this.dirty.clear();
        this.unsettled = false;
        this.cubeEdit = null;
        this.branchScale = null;

        List<ModelNode> picked = new ArrayList<>(this.tree.getCurrent());

        this.tree.fill(this.model);
        this.tree.setCurrent(picked);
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

        this.search.filter("", true);
        this.tree.reveal(node);

        if (Window.isCtrlPressed())
        {
            this.tree.toggleIndex(this.tree.getList().indexOf(node));
        }
        else
        {
            this.tree.setCurrent(node);
        }

        this.fillSelection();

        return true;
    }

    private void select(String group)
    {
        this.select(ModelNode.group(group));
    }

    private void select(ModelNode node)
    {
        this.tree.reveal(node);
        this.tree.setCurrent(node);
        this.fillSelection();
    }

    private void selectGroups(List<String> ids)
    {
        List<ModelNode> nodes = new ArrayList<>();

        for (String id : ids)
        {
            nodes.add(ModelNode.group(id));
        }

        this.selectAll(nodes);
    }

    private void selectAll(List<ModelNode> nodes)
    {
        if (!nodes.isEmpty())
        {
            this.tree.reveal(nodes.get(0));
        }

        this.tree.setCurrent(nodes);
        this.fillSelection();
    }

    private ModelGroup picked()
    {
        String id = this.getSelected();

        return id == null ? null : this.model.getGroup(id);
    }

    private List<ModelGroup> pickedGroups()
    {
        List<ModelGroup> groups = new ArrayList<>();

        if (this.model == null)
        {
            return groups;
        }

        for (ModelNode node : this.tree.getCurrent())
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
            this.collectPickedCubes(this.model.topGroups, false, new HashSet<>(this.tree.getCurrent()), cubes);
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

    public List<UIModelEditorRenderer.Outline> outlines()
    {
        List<UIModelEditorRenderer.Outline> outlines = new ArrayList<>();

        if (this.model == null)
        {
            return outlines;
        }

        int accent = BBSSettings.primaryColor.get();

        for (ModelNode node : this.pickedCubes())
        {
            outlines.add(new UIModelEditorRenderer.Outline(node, Colors.A100 | accent));
        }

        ModelNode hovered = this.getContext() == null ? null : this.tree.atCursor(this.getContext());
        ModelGroup owner = hovered == null ? null : this.model.getGroup(hovered.group());

        if (owner != null && hovered.isGroup())
        {
            this.outlineSubtree(owner, UIModelEditorRenderer.HOVER_COLOR, outlines);
        }
        else if (owner != null && hovered.cube() < owner.cubes.size())
        {
            outlines.add(new UIModelEditorRenderer.Outline(hovered, UIModelEditorRenderer.HOVER_COLOR));
        }

        return outlines;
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

    private void fillSelection()
    {
        ModelNode leader = this.leaderNode();
        ModelGroup lead = this.leadGroup();
        ModelCube leadCube = this.leadCube();
        ModelGroup group = this.sectionGroup();
        ModelCube cube = this.sectionCube();

        boolean any = group != null || cube != null;
        boolean single = this.single();
        boolean singleGroup = this.singleGroup();

        this.cubeEdit = null;
        this.branchScale = null;

        this.name.setText(lead != null ? lead.id : leadCube != null ? leadCube.name : "");
        this.name.textbox.setPlaceholder(leadCube != null && leadCube.name.isEmpty() ? IKey.constant(UIModelTree.cubeLabel(leadCube, leader.cube())) : IKey.EMPTY);
        this.loadAnchor(group);
        this.transform.setTransform(this.anchor);
        this.loadCube(cube);
        this.cubeTransform.setTransform(this.standin);

        this.cubeTransform.setVisible(cube != null);
        this.cubeTransform.setRotationVisible(group == null);
        this.cubeTransform.setRowVisible(this.pivotRow, group == null);
        this.transform.setVisible(group != null || cube == null);
        this.transform.shareSpace(group != null && cube != null ? this.cubeTransform : null);
        this.inflateRow.setVisible(cube != null);

        UIUtils.setEnabledDeep(this.body, any);
        this.transform.setRotationEnabled(group != null);
        this.cubeTransform.setScaleEnabled(cube != null);
        this.cubeTransform.setRotationEnabled(cube != null);
        UIUtils.setEnabledDeep(this.pivotRow, cube != null);
        this.inflate.setEnabled(cube != null);
        this.name.setEnabled(single);
        this.addCube.setEnabled(leader != null);
        this.ikBones.setEnabled(singleGroup);

        this.cubeUV.fill();

        this.page.resize();
        this.page.scroll.clamp();
    }

    private void fillNodeMenu(ContextMenuManager menu)
    {
        ModelNode node = this.model == null ? null : this.tree.atCursor(this.getContext());

        if (node == null)
        {
            return;
        }

        if (!this.tree.getCurrent().contains(node))
        {
            this.select(node);
        }

        menu.icon(MenuVerb.ADD, this::addGroup).label(UIKeys.MODEL_EDITOR_MODEL_GROUP_ADD);
        menu.action(Icons.BLOCK, UIKeys.MODEL_EDITOR_MODEL_CUBE_ADD, this::addCube);

        if (!this.tree.getCurrent().isEmpty())
        {
            menu.action(Icons.DUPE, UIKeys.MODEL_EDITOR_MODEL_DUPLICATE, this::duplicateNodes);
            menu.icon(MenuVerb.REMOVE, this::askRemoveNodes).label(UIKeys.MODEL_EDITOR_MODEL_REMOVE);
        }

        if (this.getSelected() != null)
        {
            menu.action(Icons.IK, UIKeys.MODEL_EDITOR_MODEL_GROUP_IK_BONES, this::pickIKParent);
        }
    }

    private void loadAnchor(ModelGroup group)
    {
        this.anchor.identity();

        if (group != null)
        {
            Vector3f rotate = group.initial.rotate;

            this.anchor.translate.set(group.initial.translate);
            this.anchor.rotate.set(MathUtils.toRad(rotate.x), MathUtils.toRad(rotate.y), MathUtils.toRad(rotate.z));
        }

        this.anchorApplied.copy(this.anchor);
    }

    private boolean anchorMatches(ModelGroup group)
    {
        return group.initial.translate.equals(this.anchor.translate, EPSILON)
            && group.initial.rotate.equals(degreesOf(this.anchor, group.initial.rotate), EPSILON)
            && this.anchor.scale.equals(1F, 1F, 1F);
    }

    private void applyAnchor()
    {
        ModelGroup group = this.sectionGroup();

        if (group == null || sameTransform(this.anchor, this.anchorApplied))
        {
            return;
        }

        boolean gesture = this.transform.isEditing();

        if (!gesture)
        {
            this.anchor.scale.set(1F, 1F, 1F);
        }

        boolean typed = this.rowEdit && this.typedEdit;
        Vector3f degrees = degreesOf(this.anchor, group.initial.rotate);
        Vector3f step = new Vector3f(this.anchor.translate).sub(this.anchorApplied.translate);
        Vector3f turned = new Vector3f(this.anchor.rotate).sub(this.anchorApplied.rotate);
        boolean euler = this.anchor.rotationMode == Transform.RotationMode.EULER && this.anchorApplied.rotationMode == Transform.RotationMode.EULER;
        boolean scaled = !this.anchor.scale.equals(this.anchorApplied.scale);

        this.anchorApplied.copy(this.anchor);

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
                            picked.initial.translate.setComponent(i, this.anchor.translate.get(i));
                        }
                    }
                }
            }
            else
            {
                this.distribute(step, !pivotOnly && gesture, gesture);
            }

            group.initial.translate.set(this.anchor.translate);
        }

        if (!group.initial.rotate.equals(degrees, EPSILON))
        {
            group.initial.rotate.set(degrees);
        }

        if (this.rowEdit && euler && (turned.x != 0F || turned.y != 0F || turned.z != 0F))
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

            if (this.branchScale.scale(this.anchor.scale))
            {
                this.dirty.addAll(this.branchScale.groups());
            }
        }
    }

    private static boolean sameTransform(Transform a, Transform b)
    {
        return a.translate.equals(b.translate)
            && a.scale.equals(b.scale)
            && a.rotate.equals(b.rotate)
            && a.quat.equals(b.quat)
            && a.rotationMode == b.rotationMode;
    }

    private static Vector3f degreesOf(Transform standin, Vector3f stored)
    {
        Vector3f radians = standin.rotate;

        if (standin.rotationMode == Transform.RotationMode.QUATERNION)
        {
            Vector3f reference = new Vector3f(MathUtils.toRad(stored.x), MathUtils.toRad(stored.y), MathUtils.toRad(stored.z));

            radians = Matrices.toCompatibleEulerZYXRadians(standin.quat, reference, new Vector3f());
        }

        return new Vector3f(MathUtils.toDeg(radians.x), MathUtils.toDeg(radians.y), MathUtils.toDeg(radians.z));
    }

    private void distribute(Vector3f step, boolean geometry, boolean cubes)
    {
        for (ModelNode node : geometry ? this.outermostNodes() : this.tree.getCurrent())
        {
            ModelGroup group = this.model.getGroup(node.group());

            if (group == null || (node.isCube() && !cubes))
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

    private List<ModelNode> outermostNodes()
    {
        Set<String> picked = new HashSet<>();

        for (ModelNode node : this.tree.getCurrent())
        {
            if (node.isGroup())
            {
                picked.add(node.group());
            }
        }

        List<ModelNode> outer = new ArrayList<>();

        for (ModelNode node : this.tree.getCurrent())
        {
            ModelGroup group = this.model.getGroup(node.group());

            if (group == null)
            {
                continue;
            }

            boolean carried = false;

            for (ModelGroup above = node.isGroup() ? group.parent : group; above != null && !carried; above = above.parent)
            {
                carried = picked.contains(above.id);
            }

            if (!carried)
            {
                outer.add(node);
            }
        }

        return outer;
    }

    private void centerAnchor()
    {
        ModelGroup leader = this.sectionGroup();
        List<ModelGroup> picked = this.pickedGroups();

        if (leader == null)
        {
            return;
        }

        MapType before = this.snapshot();
        int centered = 0;

        for (ModelGroup group : picked)
        {
            Vector3f min = new Vector3f();
            Vector3f max = new Vector3f();

            if (!group.getGeometryBounds(min, max))
            {
                continue;
            }

            Vector3f center = min.add(max).mul(0.5F);
            Vector3f pivot = group == leader ? this.anchor.translate : group.initial.translate;

            if (pivot.equals(center, EPSILON))
            {
                continue;
            }

            pivot.set(center);
            centered++;
        }

        if (centered == 0)
        {
            return;
        }

        leader.initial.translate.set(this.anchor.translate);
        this.anchorApplied.copy(this.anchor);

        IKey label = picked.size() > 1
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_CENTER_ANCHOR_MANY.format(picked.size())
            : UIKeys.MODEL_EDITOR_MODEL_UNDO_CENTER_ANCHOR.format(leader.id);

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), null, before, this.snapshot()));
        this.modelPanel.closeModelEdit();
    }

    private void loadCube(ModelCube cube)
    {
        this.standin.identity();

        if (cube != null)
        {
            Vector3f rotate = cube.rotate;

            this.standin.translate.set(cube.origin);
            this.standin.scale.set(cube.size);
            this.standin.rotate.set(MathUtils.toRad(rotate.x), MathUtils.toRad(rotate.y), MathUtils.toRad(rotate.z));
        }

        this.applied.copy(this.standin);
        this.syncCubeRows(cube);
    }

    private void syncCubeRows(ModelCube cube)
    {
        for (int i = 0; i < 3; i++)
        {
            this.pivotFields[i].setValue(cube == null ? 0D : cube.pivot.get(i));
        }

        this.inflate.setValue(cube == null ? 0D : cube.inflate);
    }

    private void applyCube()
    {
        ModelCube cube = this.sectionCube();

        if (cube == null)
        {
            return;
        }

        if (this.cubeEdit == null && (sameTransform(this.standin, this.applied) || this.standinMatches(cube)))
        {
            this.applied.copy(this.standin);

            return;
        }

        boolean gesture = this.cubeTransform.isEditing();

        boolean geometry = !pivotOnly || !gesture;
        ModelCubeEdit edit = this.cubeEdit();
        Vector3f step = new Vector3f(this.standin.translate).sub(this.applied.translate);

        if (this.cubeLeads() && !this.rowEdit && (step.x != 0F || step.y != 0F || step.z != 0F))
        {
            this.distribute(step, geometry, false);
        }

        ModelCubeEdit.Source source = gesture
            ? this.turnsOwnAxes() ? ModelCubeEdit.Source.GIZMO_OWN_AXES : ModelCubeEdit.Source.GIZMO
            : this.rowEdit && this.typedEdit ? ModelCubeEdit.Source.TYPED : ModelCubeEdit.Source.ROW;

        if (edit.carry(this.standin, geometry, source))
        {
            this.dirty.addAll(edit.groups());
        }

        if (!geometry)
        {
            this.syncCubeRows(cube);
        }

        this.applied.copy(this.standin);
    }

    private boolean turnsOwnAxes()
    {
        TransformGesture gesture = this.cubeTransform.getGesture();

        return gesture.getOp() == TransformOp.ROTATE && !gesture.isViewRotate() && !gesture.isSphereRotate() && gesture.space().isLocal();
    }

    private boolean standinMatches(ModelCube cube)
    {
        return cube.origin.equals(this.standin.translate, EPSILON)
            && cube.size.equals(this.standin.scale, EPSILON)
            && cube.rotate.equals(degreesOf(this.standin, cube.rotate), EPSILON);
    }

    private ModelCubeEdit cubeEdit()
    {
        if (this.cubeEdit != null)
        {
            return this.cubeEdit;
        }

        ModelNode shown = this.sectionCubeNode();
        boolean own = this.rowEdit || !this.cubeLeads();
        Set<ModelNode> picked = new HashSet<>(this.tree.getCurrent());
        Set<ModelNode> outermost = new HashSet<>(this.outermostNodes());
        ModelCubeEdit edit = new ModelCubeEdit(this.applied);

        for (ModelNode node : this.pickedCubes())
        {
            ModelGroup group = this.model.getGroup(node.group());

            edit.add(group, group.cubes.get(node.cube()), own || picked.contains(node), own || outermost.contains(node), node.equals(shown));
        }

        return this.cubeEdit = edit;
    }

    private boolean cubeLeads()
    {
        ModelNode leader = this.leaderNode();

        return leader != null && leader.isCube();
    }

    private void centerCubePivots()
    {
        if (this.sectionCube() == null)
        {
            return;
        }

        MapType before = this.snapshot();
        ModelNode first = null;
        int centered = 0;

        this.cubeEdit = null;

        for (ModelNode node : this.pickedCubes())
        {
            ModelGroup group = this.model.getGroup(node.group());

            ModelCube cube = group.cubes.get(node.cube());
            Vector3f center = new Vector3f(cube.size).mul(0.5F).add(cube.origin);

            if (cube.pivot.equals(center, EPSILON))
            {
                continue;
            }

            cube.pivot.set(center);
            this.dirty.add(group);

            if (first == null)
            {
                first = node;
            }

            centered++;
        }

        if (centered == 0)
        {
            return;
        }

        ModelGroup group = this.model.getGroup(first.group());
        IKey label = centered > 1
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_CENTER_ANCHOR_MANY.format(centered)
            : UIKeys.MODEL_EDITOR_MODEL_UNDO_CENTER_ANCHOR.format(UIModelTree.cubeLabel(group.cubes.get(first.cube()), first.cube()));

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), null, before, this.snapshot()));
        this.endEdit();
    }

    private void setCubePivot(int axis, float value)
    {
        ModelNode shown = this.sectionCubeNode();
        ModelCube cube = this.sectionCube();

        if (cube == null || cube.pivot.get(axis) == value)
        {
            return;
        }

        MapType before = this.snapshot();
        ModelCubeEdit edit = this.cubeEdit();

        if (edit.pivot(axis, value, this.rowEdit && this.typedEdit))
        {
            this.dirty.addAll(edit.groups());
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, this.cubesLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_PIVOT, edit.size()).get(), "pivot:" + shown.key(), before, this.snapshot()));
    }

    private void setInflate(float value)
    {
        ModelNode shown = this.sectionCubeNode();
        ModelCube cube = this.sectionCube();

        if (cube == null || cube.inflate == value)
        {
            return;
        }

        MapType before = this.snapshot();
        ModelCubeEdit edit = this.cubeEdit();

        if (edit.inflate(value, this.rowEdit && this.typedEdit))
        {
            this.dirty.addAll(edit.groups());
        }

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, this.cubesLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_INFLATE, edit.size()).get(), "inflate:" + shown.key(), before, this.snapshot()));
    }

    private IKey cubesLabel(IKey single, int cubes)
    {
        ModelNode shown = this.sectionCubeNode();
        ModelCube cube = this.sectionCube();

        return cubes > 1 || cube == null
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_TRANSFORM_MANY.format(cubes)
            : single.format(UIModelTree.cubeLabel(cube, shown.cube()));
    }

    private void pasteCubes(Vector3d corner, Vector3d size, Vector3d rotation)
    {
        if (this.sectionCube() == null)
        {
            return;
        }

        List<ModelNode> nodes = this.pickedCubes();
        MapType before = this.snapshot();

        this.cubeEdit = null;

        for (ModelNode node : nodes)
        {
            ModelGroup group = this.model.getGroup(node.group());
            ModelCube cube = group.cubes.get(node.cube());

            if (corner != null)
            {
                Vector3f to = new Vector3f((float) corner.x, (float) corner.y, (float) corner.z);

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

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, this.cubesLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_TRANSFORM, nodes.size()).get(), null, before, this.snapshot()));
        this.endEdit();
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

    private boolean gestureRunning()
    {
        return this.transform.isEditing() || this.cubeTransform.isEditing();
    }

    private boolean padDragging()
    {
        for (UITrackpad pad : new UITrackpad[]{this.transform.tx, this.transform.ty, this.transform.tz, this.cubeTransform.tx, this.cubeTransform.ty, this.cubeTransform.tz, this.cubeTransform.sx, this.cubeTransform.sy, this.cubeTransform.sz, this.cubeTransform.rx, this.cubeTransform.ry, this.cubeTransform.rz, this.pivotFields[0], this.pivotFields[1], this.pivotFields[2], this.inflate})
        {
            if (pad.isDragging())
            {
                return true;
            }
        }

        return this.cubeUV.dragging();
    }

    @Override
    public void render(UIContext context)
    {
        this.applyAnchor();
        this.applyCube();

        if (this.gestureRunning() || this.padDragging())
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

        super.render(context);
    }

    private void syncStandins()
    {
        ModelGroup group = this.sectionGroup();

        if (group != null && !this.anchorMatches(group))
        {
            this.loadAnchor(group);
            this.transform.setTransform(this.anchor);
        }

        ModelCube cube = this.sectionCube();

        if (cube != null && !this.standinMatches(cube))
        {
            this.loadCube(cube);
            this.cubeTransform.setTransform(this.standin);
        }
    }

    private MapType snapshot()
    {
        return this.model.toData();
    }

    private void beginEdit()
    {
        if (this.model != null)
        {
            this.before = this.snapshot();
        }
    }

    private void commitGroupEdit()
    {
        ModelGroup group = this.sectionGroup();

        if (group == null || this.before == null)
        {
            this.before = null;

            return;
        }

        int picked = this.pickedGroups().size();

        this.applyAnchor();

        boolean scaling = this.transform.isEditing() && this.transform.getGesture().getOp() == TransformOp.SCALE;
        IKey label = scaling
            ? UIKeys.MODEL_EDITOR_MODEL_UNDO_SCALE.format(group.id)
            : picked > 1
                ? UIKeys.MODEL_EDITOR_MODEL_UNDO_TRANSFORM_MANY.format(picked)
                : UIKeys.MODEL_EDITOR_MODEL_UNDO_TRANSFORM.format(group.id);

        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), (scaling ? "scale:" : "transform:") + group.id, this.before, this.snapshot()));
        this.before = null;
    }

    private void commitCubeEdit()
    {
        ModelNode shown = this.sectionCubeNode();

        if (shown == null || this.before == null)
        {
            this.before = null;

            return;
        }

        this.applyCube();
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, this.cubesLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_TRANSFORM, this.pickedCubes().size()).get(), "transform:" + shown.key(), this.before, this.snapshot()));
        this.before = null;
    }

    private void endEdit()
    {
        this.cubeEdit = null;
        this.branchScale = null;
        this.modelPanel.closeModelEdit();
        this.settle();

        ModelCube cube = this.sectionCube();

        if (cube != null)
        {
            this.loadCube(cube);
            this.cubeTransform.setTransform(this.standin);
        }

        ModelGroup group = this.sectionGroup();

        if (group != null && !this.anchorMatches(group))
        {
            this.loadAnchor(group);
            this.transform.setTransform(this.anchor);
        }
    }

    void editCube(IKey label, String key, Runnable mutation)
    {
        ModelNode leader = this.leaderNode();

        if (this.model == null || leader == null || !leader.isCube())
        {
            return;
        }

        MapType before = this.snapshot();

        mutation.run();
        this.dirty.add(this.model.getGroup(leader.group()));
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), key == null ? null : key + ":" + leader.key(), before, this.snapshot()));
    }

    void closeCubeEdit()
    {
        this.endEdit();
    }

    void setTextureSize(int width, int height)
    {
        if (this.model == null || width <= 0 || height <= 0 || (this.model.textureWidth == width && this.model.textureHeight == height))
        {
            return;
        }

        MapType before = this.snapshot();

        this.model.setTextureSize(width, height);
        this.dirty.addAll(this.model.getOrderedGroups());
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_MODEL_UNDO_TEXTURE_SIZE.format(width, height).get(), "texture_size", before, this.snapshot()));
    }

    private void edit(IKey label, Runnable mutation)
    {
        MapType before = this.snapshot();

        mutation.run();
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, label.get(), null, before, this.snapshot()));
        this.modelPanel.modelStructureChanged();
    }

    private List<ModelGroup> siblings(ModelGroup group)
    {
        return group.parent == null ? this.model.topGroups : group.parent.children;
    }

    private String uniqueName(String base, Set<String> taken)
    {
        String name = base;

        for (int i = 2; this.model.getGroup(name) != null || taken.contains(name); i++)
        {
            name = base + "_" + i;
        }

        taken.add(name);

        return name;
    }

    private void addGroup()
    {
        if (this.model == null)
        {
            return;
        }

        ModelNode first = this.leaderNode();
        ModelGroup parent = first == null ? null : this.model.getGroup(first.group());
        String name = this.uniqueName("group", new HashSet<>());

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_ADD.format(name), () -> this.addBone(name, parent, parent == null ? null : parent.initial.translate));
        this.select(name);
    }

    private ModelGroup addBone(String name, ModelGroup parent, Vector3f pivot)
    {
        ModelGroup group = new ModelGroup(name);

        if (pivot != null)
        {
            group.initial.translate.set(pivot);
        }

        (parent == null ? this.model.topGroups : parent.children).add(group);

        return group;
    }

    private void pickIKParent()
    {
        String id = this.getSelected();

        if (id == null)
        {
            return;
        }

        Set<String> inside = new HashSet<>(this.model.getAllChildrenKeys(id));
        UIBonePickerContextMenu picker = new UIBonePickerContextMenu((parent) -> this.addIKBones(id, parent));

        inside.add(id);
        picker.bones(this.model, null).none().disabled(inside::contains);
        this.getContext().replaceContextMenu(picker);
    }

    private void addIKBones(String id, String parentId)
    {
        ModelGroup group = this.model == null ? null : this.model.getGroup(id);

        if (group == null)
        {
            return;
        }

        ModelGroup parent = parentId == null || parentId.isEmpty() ? null : this.model.getGroup(parentId);
        Set<String> taken = new HashSet<>();
        String end = this.uniqueName(id + "_end", taken);
        String controller = this.uniqueName("controller_" + id, taken);
        String pole = this.uniqueName("pole_" + id, taken);
        Vector3f pivot = new Vector3f(group.initial.translate);

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_IK_BONES.format(id), () ->
        {
            this.addBone(end, group, pivot);
            this.addBone(pole, this.addBone(controller, parent, pivot), pivot);
        });
        this.selectGroups(List.of(end, controller));
    }

    private void addCube()
    {
        ModelNode leader = this.leaderNode();
        ModelGroup group = leader == null ? null : this.model.getGroup(leader.group());

        if (group == null)
        {
            return;
        }

        ModelCube cube = new ModelCube();
        float half = NEW_CUBE_SIDE / 2F;

        cube.size.set(NEW_CUBE_SIDE, NEW_CUBE_SIDE, NEW_CUBE_SIDE);
        cube.pivot.set(group.initial.translate);
        cube.origin.set(cube.pivot).sub(half, half, half);
        cube.setupBoxUV(new Vector2f(0F, 0F), false);
        cube.generateQuads(this.model.textureWidth, this.model.textureHeight);

        int at = leader.isCube() ? Math.min(leader.cube() + 1, group.cubes.size()) : group.cubes.size();

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_ADD.format(group.id), () -> group.cubes.add(at, cube));
        this.select(ModelNode.cube(group.id, at));
    }

    private void duplicateNodes()
    {
        List<ModelNode> nodes = this.outermostNodes();

        if (this.model == null || nodes.isEmpty())
        {
            return;
        }

        Set<String> taken = new HashSet<>();
        List<ModelGroup> groups = new ArrayList<>();
        List<ModelGroup> groupCopies = new ArrayList<>();
        List<ModelNode> cubes = new ArrayList<>();
        List<ModelCube> cubeCopies = new ArrayList<>();

        for (ModelNode node : nodes)
        {
            ModelGroup group = this.model.getGroup(node.group());

            if (node.isGroup())
            {
                groups.add(group);
                groupCopies.add(this.copy(group, taken));
            }
            else if (node.cube() < group.cubes.size())
            {
                cubes.add(node);
                cubeCopies.add(this.copyCube(group.cubes.get(node.cube())));
            }
        }

        int[] landed = new int[cubes.size()];

        this.edit(this.label(UIKeys.MODEL_EDITOR_MODEL_UNDO_DUPLICATE, UIKeys.MODEL_EDITOR_MODEL_UNDO_DUPLICATE_MANY, nodes), () ->
        {
            for (int i = 0; i < groups.size(); i++)
            {
                ModelGroup group = groups.get(i);
                List<ModelGroup> siblings = this.siblings(group);

                siblings.add(siblings.indexOf(group) + 1, groupCopies.get(i));
            }

            for (int i = cubes.size() - 1; i >= 0; i--)
            {
                ModelNode node = cubes.get(i);

                this.model.getGroup(node.group()).cubes.add(node.cube() + 1, cubeCopies.get(i));
            }

            for (int i = 0; i < cubes.size(); i++)
            {
                landed[i] = this.model.getGroup(cubes.get(i).group()).cubes.indexOf(cubeCopies.get(i));
            }
        });

        List<ModelNode> pick = new ArrayList<>();

        for (ModelGroup copy : groupCopies)
        {
            pick.add(ModelNode.group(copy.id));
        }

        for (int i = 0; i < cubes.size(); i++)
        {
            pick.add(ModelNode.cube(cubes.get(i).group(), landed[i]));
        }

        this.selectAll(pick);
    }

    private ModelGroup copy(ModelGroup group, Set<String> taken)
    {
        ModelGroup copy = new ModelGroup(this.uniqueName(group.id, taken));

        copy.fromData(group.toData());
        copy.generateQuads(this.model.textureWidth, this.model.textureHeight);

        for (ModelGroup child : group.children)
        {
            copy.children.add(this.copy(child, taken));
        }

        return copy;
    }

    private ModelCube copyCube(ModelCube cube)
    {
        ModelCube copy = new ModelCube();

        copy.fromData(cube.toData());
        copy.generateQuads(this.model.textureWidth, this.model.textureHeight);

        return copy;
    }

    private void askRemoveNodes()
    {
        List<ModelNode> nodes = this.outermostNodes();
        int groups = 0;

        for (ModelNode node : nodes)
        {
            groups += node.isGroup() ? 1 : 0;
        }

        if (nodes.isEmpty())
        {
            return;
        }

        if (groups == 0)
        {
            this.removeNodes(nodes);

            return;
        }

        IKey question;

        if (groups < nodes.size())
        {
            question = UIKeys.MODEL_EDITOR_MODEL_REMOVE_CONFIRM_ROWS.format(nodes.size());
        }
        else if (nodes.size() == 1)
        {
            question = UIKeys.MODEL_EDITOR_MODEL_GROUP_REMOVE_CONFIRM.format(nodes.get(0).group());
        }
        else
        {
            question = UIKeys.MODEL_EDITOR_MODEL_GROUP_REMOVE_CONFIRM_MANY.format(nodes.size());
        }

        UIOverlay.addOverlay(this.getContext(), new UIConfirmOverlayPanel(
            UIKeys.MODEL_EDITOR_MODEL_REMOVE,
            question,
            (confirm) ->
            {
                if (confirm)
                {
                    this.removeNodes(nodes);
                }
            }
        ));
    }

    private void removeNodes(List<ModelNode> nodes)
    {
        List<ModelGroup> groups = new ArrayList<>();
        List<ModelGroup> owners = new ArrayList<>();
        List<ModelCube> cubes = new ArrayList<>();
        int highest = Integer.MAX_VALUE;

        for (ModelNode node : nodes)
        {
            ModelGroup group = this.model.getGroup(node.group());
            int row = this.tree.getList().indexOf(node);

            if (row >= 0)
            {
                highest = Math.min(highest, row);
            }

            if (node.isGroup())
            {
                groups.add(group);
            }
            else if (node.cube() < group.cubes.size())
            {
                owners.add(group);
                cubes.add(group.cubes.get(node.cube()));
            }
        }

        int above = highest;

        this.tree.deselect();
        this.edit(this.label(UIKeys.MODEL_EDITOR_MODEL_UNDO_REMOVE, UIKeys.MODEL_EDITOR_MODEL_UNDO_REMOVE_MANY, nodes), () ->
        {
            for (ModelGroup group : groups)
            {
                this.siblings(group).remove(group);
            }

            for (int i = 0; i < cubes.size(); i++)
            {
                owners.get(i).cubes.remove(cubes.get(i));
            }
        });

        List<ModelNode> rows = this.tree.getList();

        if (rows.isEmpty())
        {
            this.fillSelection();
        }
        else
        {
            this.select(rows.get(Math.max(0, Math.min(above - 1, rows.size() - 1))));
        }
    }

    private IKey label(IKey one, IKey many, List<ModelNode> nodes)
    {
        return nodes.size() == 1 ? one.format(this.nodeLabel(nodes.get(0))) : many.format(nodes.size());
    }

    private String nodeLabel(ModelNode node)
    {
        ModelGroup group = this.model == null ? null : this.model.getGroup(node.group());
        ModelCube cube = node.isCube() && group != null && node.cube() < group.cubes.size() ? group.cubes.get(node.cube()) : null;

        return cube == null ? node.group() : UIModelTree.cubeLabel(cube, node.cube());
    }

    private void rename(String to)
    {
        ModelNode leader = this.leaderNode();

        if (leader != null && leader.isCube() && this.single())
        {
            this.renameCube(leader, to.trim());
        }
        else
        {
            this.renameGroup(to);
        }
    }

    private void renameGroup(String to)
    {
        ModelGroup group = this.picked();
        String from = group == null ? null : group.id;

        to = to.trim();

        if (from == null || to.isEmpty() || to.equals(from) || this.model.getGroup(to) != null)
        {
            this.name.setText(from == null ? "" : from);

            return;
        }

        MapType modelBefore = this.snapshot();
        MapType configBefore = this.modelPanel.getData().toData().asMap();

        this.modelPanel.renameBone(from, to);
        this.modelPanel.pushModelEdit(new ModelEditUndo(this.modelPanel, UIKeys.MODEL_EDITOR_MODEL_UNDO_RENAME.format(from, to).get(), null, modelBefore, this.snapshot(), configBefore, this.modelPanel.getData().toData().asMap(), from, to));
        this.modelPanel.modelStructureChanged();
        this.select(to);
    }

    private void renameCube(ModelNode node, String to)
    {
        ModelCube cube = this.leadCube();

        if (cube == null || to.equals(cube.name))
        {
            this.name.setText(cube == null ? "" : cube.name);

            return;
        }

        String from = UIModelTree.cubeLabel(cube, node.cube());
        String named = to.isEmpty() ? UIKeys.MODEL_EDITOR_MODEL_CUBE_LABEL.format(node.cube() + 1).get() : to;

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_CUBE_RENAME.format(from, named), () -> cube.name = to);
    }

    private void moveNode(ModelNode dragged, ModelNode before)
    {
        if (dragged.isGroup())
        {
            this.moveGroup(dragged.group(), before);
        }
        else
        {
            this.moveCube(dragged, before);
        }
    }

    private void dropNode(ModelNode dragged, String parentId)
    {
        if (dragged.isGroup())
        {
            this.reparentGroup(dragged.group(), parentId);
        }
        else if (this.model != null)
        {
            this.moveCubeInto(dragged, this.model.getGroup(parentId), -1);
        }
    }

    private void moveCube(ModelNode dragged, ModelNode before)
    {
        ModelGroup target = before == null || this.model == null ? null : this.model.getGroup(before.group());

        if (target == null)
        {
            return;
        }

        if (before.isCube())
        {
            this.moveCubeInto(dragged, target, before.cube());
        }
        else
        {
            this.moveCubeInto(dragged, target.parent, -1);
        }
    }

    private void moveCubeInto(ModelNode dragged, ModelGroup to, int index)
    {
        ModelGroup from = this.model == null ? null : this.model.getGroup(dragged.group());

        if (from == null || to == null || dragged.cube() >= from.cubes.size())
        {
            return;
        }

        ModelCube cube = from.cubes.get(dragged.cube());
        int[] landed = new int[1];

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_MOVE.format(this.nodeLabel(dragged)), () ->
        {
            from.cubes.remove(dragged.cube());

            int at = index < 0 ? to.cubes.size() : index - (to == from && dragged.cube() < index ? 1 : 0);

            to.cubes.add(Math.max(0, Math.min(at, to.cubes.size())), cube);
            landed[0] = to.cubes.indexOf(cube);
        });
        this.select(ModelNode.cube(to.id, landed[0]));
    }

    private void moveGroup(String id, ModelNode before)
    {
        ModelGroup group = this.model == null ? null : this.model.getGroup(id);
        ModelGroup target = before == null || this.model == null ? null : this.model.getGroup(before.group());

        if (group == null || (before != null && target == null) || (target != null && inside(target, group)))
        {
            return;
        }

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_MOVE.format(id), () ->
        {
            this.siblings(group).remove(group);

            if (target == null)
            {
                this.model.topGroups.add(group);
            }
            else if (before.isCube())
            {
                target.children.add(0, group);
            }
            else
            {
                List<ModelGroup> destination = target.parent == null ? this.model.topGroups : target.parent.children;

                destination.add(destination.indexOf(target), group);
            }
        });
        this.select(id);
    }

    private static boolean inside(ModelGroup group, ModelGroup ancestor)
    {
        for (ModelGroup parent = group; parent != null; parent = parent.parent)
        {
            if (parent == ancestor)
            {
                return true;
            }
        }

        return false;
    }

    private void reparentGroup(String id, String parentId)
    {
        ModelGroup group = this.model == null ? null : this.model.getGroup(id);
        ModelGroup parent = this.model == null ? null : this.model.getGroup(parentId);

        if (group == null || parent == null || group == parent)
        {
            return;
        }

        this.edit(UIKeys.MODEL_EDITOR_MODEL_UNDO_MOVE.format(id), () ->
        {
            this.siblings(group).remove(group);
            parent.children.add(group);
        });
        this.select(id);
    }

    private static Vector3d copiedVector(ListType list, int offset)
    {
        Vector3d vector = new Vector3d();

        for (int i = 0; i < 3; i++)
        {
            if (list.get(offset + i).isNumeric())
            {
                vector.setComponent(i, list.get(offset + i).asNumeric().doubleValue());
            }
        }

        return vector;
    }

    private class UICubeTransform extends UIPropTransform
    {
        @Override
        public void pasteAll(ListType list)
        {
            UIModelGeometryEditor.this.pasteCubes(copiedVector(list, 0), copiedVector(list, 3), copiedVector(list, 6));
        }

        @Override
        public void pasteTranslation(Vector3d translation)
        {
            UIModelGeometryEditor.this.pasteCubes(translation, null, null);
        }

        @Override
        public void pasteScale(Vector3d scale)
        {
            UIModelGeometryEditor.this.pasteCubes(null, scale, null);
        }

        @Override
        public void pasteRotation(Vector3d rotation)
        {
            UIModelGeometryEditor.this.pasteCubes(null, null, rotation);
        }

        @Override
        protected void reset()
        {
            UIModelGeometryEditor.this.pasteCubes(new Vector3d(), new Vector3d(1D, 1D, 1D), new Vector3d());
        }
    }
}
