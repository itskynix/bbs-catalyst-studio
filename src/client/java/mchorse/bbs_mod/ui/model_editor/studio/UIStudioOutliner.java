package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.items.FoldState;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.ModelNode;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * UE5 / Blender inspired hierarchy outliner for bones and cubes with
 * inline visibility/lock toggles, skeleton-only filter, and drag-and-drop reparenting.
 */
public class UIStudioOutliner extends UIElement
{
    public static final int TITLE_BAR_H = 18;
    public static final int ROW_HEIGHT = 18;
    public static final int INDENT = 12;

    private static final int BONE_COLOR = 0xFF66D9EF;
    private static final int CUBE_COLOR = 0xFFFFB86C;
    private static final int ACTION_SLOT = 16;

    private final Host host;
    private final UITextbox search;
    private final UIIcon bonesOnlyButton;
    private final OutlinerList list;

    private final Set<String> lockedKeys = new HashSet<>();

    private boolean bonesOnly;

    public interface Host
    {
        void onSelectionChanged(List<ModelNode> selection);

        void onAddBone(ModelNode contextNode);

        void onAddCube(ModelNode contextNode);

        void onDuplicate();

        void onMirrorX();

        void onCenterPivot();

        void onFocusRename();

        void onDelete();

        void onReparent(ModelNode dragged, String targetGroupId, int insertIndex);

        void onVisibilityChanged(ModelGroup group);
    }

    public UIStudioOutliner(Host host)
    {
        this.host = host;

        UIElement titleBar = new UIElement();
        titleBar.relative(this).x(0).y(0).w(1F).h(TITLE_BAR_H);
        titleBar.add(new UIRenderable((context) ->
        {
            context.batcher.box(titleBar.area.x, titleBar.area.y, titleBar.area.ex(), titleBar.area.ey(), BBSSettings.chromeSurface());
            context.batcher.box(titleBar.area.x, titleBar.area.ey() - 1, titleBar.area.ex(), titleBar.area.ey(), Colors.setA(Colors.WHITE, 0.1F));
        }));

        UILabel title = UI.label(UIKeys.MODEL_EDITOR_STUDIO_HEADER_OUTLINER, TITLE_BAR_H, Colors.setA(Colors.WHITE, 0.85F)).labelAnchor(0F, 0.5F);
        title.relative(titleBar).x(6).y(0).w(1F, -12).h(TITLE_BAR_H);
        titleBar.add(title);

        this.list = new OutlinerList((selection) ->
        {
            if (this.host != null)
            {
                this.host.onSelectionChanged(selection);
            }
        });
        this.list.relative(this).x(0).y(TITLE_BAR_H + UIConstants.CONTROL_HEIGHT + 4).w(1F).h(1F, -(TITLE_BAR_H + UIConstants.CONTROL_HEIGHT + 4));
        this.list.context(this::fillContextMenu);

        this.search = new UITextbox(100, (str) -> this.list.filter(str));
        this.search.textbox.setPlaceholder(UIKeys.GENERAL_SEARCH);

        this.bonesOnlyButton = new UIIcon(Icons.POSE, (b) ->
        {
            this.bonesOnly = !this.bonesOnly;
            this.refillPreservingSelection();
        });
        this.bonesOnlyButton.highlight(() -> this.bonesOnly, Direction.BOTTOM);
        this.bonesOnlyButton.tooltip(UIKeys.MODEL_EDITOR_STUDIO_OUTLINER_BONES_ONLY);

        UIIcon expandAll = new UIIcon(Icons.EXPAND_ALL, (b) -> this.setAllExpanded(true));
        expandAll.tooltip(UIKeys.MODEL_EDITOR_KEYS_EXPAND_ALL);

        UIIcon collapseAll = new UIIcon(Icons.COLLAPSE_ALL, (b) -> this.setAllExpanded(false));
        collapseAll.tooltip(UIKeys.MODEL_EDITOR_KEYS_COLLAPSE_ALL);

        UIElement header = UI.row(2, 2, UIConstants.CONTROL_HEIGHT,
            this.search,
            this.bonesOnlyButton.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT),
            expandAll.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT),
            collapseAll.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT)
        );
        header.relative(this).x(0).y(TITLE_BAR_H).w(1F).h(UIConstants.CONTROL_HEIGHT + 4);

        this.add(titleBar, header, this.list);
    }

    public UIList<ModelNode> getList()
    {
        return this.list;
    }

    public void fill(Model model)
    {
        this.list.fill(model);
    }

    public void clearFilter()
    {
        this.search.setText("");
        this.list.filter("");
    }

    public List<ModelNode> getSelected()
    {
        return this.list.getCurrent();
    }

    public ModelNode getSelectedFirst()
    {
        return this.list.getCurrentFirst();
    }

    public void setSelected(ModelNode node)
    {
        if (node == null)
        {
            this.list.deselect();

            return;
        }

        this.list.reveal(node);
        this.list.setCurrent(node);
    }

    public void setSelected(List<ModelNode> nodes)
    {
        if (nodes == null || nodes.isEmpty())
        {
            this.list.deselect();

            return;
        }

        this.list.reveal(nodes.get(0));
        this.list.setCurrent(nodes);
    }

    public void toggleSelected(ModelNode node)
    {
        if (node == null)
        {
            return;
        }

        int index = this.list.getList().indexOf(node);

        if (index >= 0)
        {
            this.list.reveal(node);
            this.list.toggleIndex(index);
        }
    }

    public void setAllExpanded(boolean expanded)
    {
        this.list.setAllExpanded(expanded);
    }

    public boolean isLocked(ModelNode node)
    {
        if (node == null)
        {
            return false;
        }

        if (this.lockedKeys.contains(node.key()))
        {
            return true;
        }

        return node.isCube() && this.lockedKeys.contains(ModelNode.group(node.group()).key());
    }

    public boolean isBoneLocked(String bone)
    {
        return bone != null && this.lockedKeys.contains(ModelNode.group(bone).key());
    }

    private void toggleLock(ModelNode node)
    {
        String key = node.key();

        if (!this.lockedKeys.remove(key))
        {
            this.lockedKeys.add(key);
        }
    }

    private void refillPreservingSelection()
    {
        List<ModelNode> current = new ArrayList<>(this.list.getCurrent());

        this.list.fill(this.list.model);
        this.list.setCurrent(current);
    }

    private void fillContextMenu(ContextMenuManager menu)
    {
        if (this.host == null || this.list.model == null)
        {
            return;
        }

        ModelNode atCursor = this.list.atCursor(this.getContext());

        if (atCursor != null && !this.list.getCurrent().contains(atCursor))
        {
            this.list.setCurrent(atCursor);
            this.host.onSelectionChanged(this.list.getCurrent());
        }

        menu.action(Icons.POSE, UIKeys.MODEL_EDITOR_MODEL_GROUP_ADD, () -> this.host.onAddBone(atCursor));
        menu.action(Icons.BLOCK, UIKeys.MODEL_EDITOR_MODEL_CUBE_ADD, () -> this.host.onAddCube(atCursor));

        if (!this.list.getCurrent().isEmpty())
        {
            menu.action(Icons.DUPE, UIKeys.MODEL_EDITOR_MODEL_DUPLICATE, this.host::onDuplicate);
            menu.action(Icons.FLIP_HORIZONTAL, UIKeys.MODEL_EDITOR_STUDIO_MIRROR_X, this.host::onMirrorX);
            menu.action(Icons.SPHERE, UIKeys.MODEL_EDITOR_STUDIO_CENTER_PIVOT, this.host::onCenterPivot);

            if (this.list.getCurrent().size() == 1)
            {
                menu.action(Icons.EDIT, UIKeys.MODEL_EDITOR_MODEL_GROUP_RENAME, this.host::onFocusRename);
            }

            if (atCursor != null && atCursor.isGroup())
            {
                ModelGroup group = this.list.model.getGroup(atCursor.group());

                if (group != null)
                {
                    menu.action(group.visible ? Icons.INVISIBLE : Icons.VISIBLE, UIKeys.MODEL_EDITOR_BONE_VISIBLE, () ->
                    {
                        group.visible = !group.visible;
                        this.host.onVisibilityChanged(group);
                    });
                }
            }

            menu.action(Icons.REMOVE, UIKeys.MODEL_EDITOR_MODEL_REMOVE, this.host::onDelete);
        }
    }

    public static String formatCubeLabel(ModelCube cube, int index)
    {
        return cube.name.isEmpty() ? UIKeys.MODEL_EDITOR_MODEL_CUBE_LABEL.format(index + 1).get() : cube.name;
    }

    private record RowMeta(int depth, int lines, boolean last, boolean hasChildren, String label, int childCount)
    {}

    private class OutlinerList extends UIList<ModelNode>
    {
        private final Map<ModelNode, RowMeta> metas = new HashMap<>();
        private final FoldState<String> folds = new FoldState<>(true);
        private final Set<String> pickedGroups = new HashSet<>();

        private Model model;

        public OutlinerList(Consumer<List<ModelNode>> callback)
        {
            super(callback, Objects::equals);

            this.scroll.scrollItemSize = ROW_HEIGHT;
            this.background();
            this.sorting();
            this.multi();
            this.folds.onChange(this::refill);
        }

        public void fill(Model model)
        {
            this.model = model;
            this.clear();
            this.metas.clear();

            if (model != null)
            {
                this.emit(model.topGroups, 0, 0);
            }

            this.update();
        }

        private void emit(List<ModelGroup> groups, int depth, int lines)
        {
            for (int i = 0; i < groups.size(); i++)
            {
                ModelGroup group = groups.get(i);
                boolean last = i == groups.size() - 1;
                boolean showCubes = !UIStudioOutliner.this.bonesOnly;
                int cubeCount = showCubes ? group.cubes.size() : 0;
                boolean hasChildren = cubeCount > 0 || !group.children.isEmpty();
                int totalCount = group.cubes.size() + group.children.size();
                ModelNode node = ModelNode.group(group.id);

                this.metas.put(node, new RowMeta(depth, lines, last, hasChildren, group.id, totalCount));
                this.list.add(node);

                if (!hasChildren || !this.folds.isExpanded(group.id))
                {
                    continue;
                }

                int childLines = childGuideLines(lines, depth, last);

                for (int c = 0; c < cubeCount; c++)
                {
                    ModelNode cubeNode = ModelNode.cube(group.id, c);
                    boolean lastCube = c == cubeCount - 1 && group.children.isEmpty();

                    this.metas.put(cubeNode, new RowMeta(depth + 1, childLines, lastCube, false, formatCubeLabel(group.cubes.get(c), c), 0));
                    this.list.add(cubeNode);
                }

                this.emit(group.children, depth + 1, childLines);
            }
        }

        private void refill()
        {
            List<ModelNode> picked = new ArrayList<>(this.getCurrent());

            this.fill(this.model);
            this.setCurrent(picked);
        }

        public void setAllExpanded(boolean expanded)
        {
            if (expanded)
            {
                this.folds.expandAll(this.model == null ? List.of() : this.model.getAllGroupKeys());
            }
            else
            {
                this.folds.collapseAll();
            }
        }

        public void reveal(ModelNode node)
        {
            ModelGroup group = this.model == null ? null : this.model.getGroup(node.group());

            if (group == null)
            {
                return;
            }

            List<String> above = new ArrayList<>();

            for (ModelGroup parent = node.isCube() ? group : group.parent; parent != null; parent = parent.parent)
            {
                above.add(parent.id);
            }

            this.folds.expandAll(above);

            int index = this.list.indexOf(node);

            if (index >= 0)
            {
                this.scrollIntoView(index);
            }
        }

        public ModelNode atCursor(UIContext context)
        {
            int index = this.getIndexAtCursor(context);

            return this.exists(index) ? this.list.get(index) : null;
        }

        private int actionsRightEdge()
        {
            return this.area.ex() - (this.scroll.scrollSize > this.area.h ? 8 : 2);
        }

        @Override
        protected boolean pressItem(int index, UIContext context)
        {
            ModelNode node = this.visible().get(index);
            int rightEdge = this.actionsRightEdge();
            int lockX = rightEdge - ACTION_SLOT;
            int eyeX = lockX - ACTION_SLOT;

            if (context.mouseX >= lockX && context.mouseX < rightEdge)
            {
                UIStudioOutliner.this.toggleLock(node);

                return true;
            }

            if (node.isGroup() && context.mouseX >= eyeX && context.mouseX < lockX && this.model != null)
            {
                ModelGroup group = this.model.getGroup(node.group());

                if (group != null)
                {
                    group.visible = !group.visible;

                    if (UIStudioOutliner.this.host != null)
                    {
                        UIStudioOutliner.this.host.onVisibilityChanged(group);
                    }

                    return true;
                }
            }

            return super.pressItem(index, context);
        }

        @Override
        protected int indent(ModelNode node)
        {
            RowMeta meta = this.isFiltering() ? null : this.metas.get(node);

            return meta == null ? 0 : meta.depth * INDENT;
        }

        @Override
        protected int indentStep()
        {
            return INDENT;
        }

        @Override
        protected Boolean branch(ModelNode node)
        {
            RowMeta meta = this.isFiltering() ? null : this.metas.get(node);

            return meta == null || !meta.hasChildren ? null : this.folds.isExpanded(node.group());
        }

        @Override
        protected void toggle(ModelNode node)
        {
            if (this.branch(node) != null)
            {
                this.folds.toggle(node.group());
            }
        }

        @Override
        protected List<ModelNode> dragPayload(ModelNode item)
        {
            return super.dragPayload(item) == null ? null : Collections.singletonList(item);
        }

        @Override
        protected boolean acceptsDrop(ModelNode row)
        {
            List<ModelNode> items = this.drag.getItems();
            ModelNode dragged = items.isEmpty() ? null : items.get(0);
            ModelGroup target = row.isGroup() && this.model != null ? this.model.getGroup(row.group()) : null;

            if (dragged == null || target == null)
            {
                return false;
            }

            if (dragged.isCube())
            {
                return true;
            }

            ModelGroup source = this.model.getGroup(dragged.group());

            return source != null && source != target && !ModelOps.isDescendant(target, source);
        }

        @Override
        protected void reorder(List<ModelNode> items, int insertion)
        {
            ModelNode dragged = items.isEmpty() ? null : items.get(0);

            if (dragged == null || this.model == null || UIStudioOutliner.this.host == null)
            {
                return;
            }

            List<ModelNode> rows = this.visible();
            ModelNode before = insertion >= 0 && insertion < rows.size() ? rows.get(insertion) : null;

            if (dragged.equals(before))
            {
                return;
            }

            if (dragged.isGroup())
            {
                ModelGroup targetGroup = before == null ? null : this.model.getGroup(before.group());

                if (before == null)
                {
                    UIStudioOutliner.this.host.onReparent(dragged, null, this.model.topGroups.size());
                }
                else if (before.isCube() && targetGroup != null)
                {
                    UIStudioOutliner.this.host.onReparent(dragged, targetGroup.id, 0);
                }
                else if (targetGroup != null)
                {
                    String parentId = targetGroup.parent == null ? null : targetGroup.parent.id;
                    List<ModelGroup> siblings = ModelOps.siblingsOf(this.model, targetGroup);

                    UIStudioOutliner.this.host.onReparent(dragged, parentId, siblings.indexOf(targetGroup));
                }
            }
            else if (before != null)
            {
                ModelGroup targetGroup = this.model.getGroup(before.group());

                if (before.isCube() && targetGroup != null)
                {
                    UIStudioOutliner.this.host.onReparent(dragged, targetGroup.id, before.cube());
                }
                else if (targetGroup != null && targetGroup.parent != null)
                {
                    UIStudioOutliner.this.host.onReparent(dragged, targetGroup.parent.id, -1);
                }
            }
        }

        @Override
        protected void onDrop(Object target, List<ModelNode> items)
        {
            if (target instanceof ModelNode node && node.isGroup() && !items.isEmpty() && UIStudioOutliner.this.host != null)
            {
                UIStudioOutliner.this.host.onReparent(items.get(0), node.group(), -1);
            }
        }

        @Override
        public void renderList(UIContext context)
        {
            this.pickedGroups.clear();

            for (ModelNode node : this.getCurrent())
            {
                if (node.isGroup())
                {
                    this.pickedGroups.add(node.group());
                }
            }

            super.renderList(context);
        }

        @Override
        public void renderListElement(UIContext context, ModelNode node, int i, int x, int y, boolean hover, boolean selected)
        {
            if (!selected && this.isCarried(node))
            {
                RowStyle.carried(context.batcher, x, y, this.area.w, this.scroll.scrollItemSize);
            }

            super.renderListElement(context, node, i, x, y, hover, selected);
        }

        private boolean isCarried(ModelNode node)
        {
            ModelGroup group = this.pickedGroups.isEmpty() || this.model == null ? null : this.model.getGroup(node.group());

            for (ModelGroup above = group == null ? null : node.isCube() ? group : group.parent; above != null; above = above.parent)
            {
                if (this.pickedGroups.contains(above.id))
                {
                    return true;
                }
            }

            return false;
        }

        private boolean isNodeHidden(ModelNode node)
        {
            if (this.model == null)
            {
                return false;
            }

            for (ModelGroup g = this.model.getGroup(node.group()); g != null; g = g.parent)
            {
                if (!g.visible)
                {
                    return true;
                }
            }

            return false;
        }

        @Override
        protected String elementToString(UIContext context, int i, ModelNode node)
        {
            RowMeta meta = this.metas.get(node);
            String label = meta == null ? node.group() : meta.label;

            return node.isCube() ? node.group() + "/" + label : label;
        }

        @Override
        protected void renderElementPart(UIContext context, ModelNode node, int i, int x, int y, boolean hover, boolean selected)
        {
            FontRenderer font = context.batcher.getFont();
            RowMeta meta = this.isFiltering() ? null : this.metas.get(node);
            int h = this.rowHeight();
            int contentX = x + this.rowContentX(node);
            int iconX = contentX + ARROW_SLOT;
            int textX = iconRowTextX(contentX);
            boolean lit = hover || selected || this.isCarried(node);
            boolean hidden = this.isNodeHidden(node);
            boolean locked = UIStudioOutliner.this.isLocked(node);

            if (meta != null)
            {
                this.renderTreeGuides(context, x, y, meta.depth, meta.lines, meta.last, iconX);
            }

            this.renderArrow(context, node, x, y, lit);

            Icon typeIcon = node.isCube() ? Icons.BLOCK : Icons.POSE;
            int iconColor = hidden ? Colors.setA(Colors.WHITE, 0.35F) : (node.isCube() ? CUBE_COLOR : BONE_COLOR);

            context.batcher.icon(typeIcon, lit ? Colors.WHITE : iconColor, iconX, y + (h - 16) / 2);

            int rightEdge = this.actionsRightEdge();
            int reservedRight = ACTION_SLOT * (node.isGroup() ? 2 : 1) + 4;
            int maxTextX = Math.max(textX, rightEdge - reservedRight);
            String label = meta == null ? this.elementToString(context, i, node) : meta.label;

            if (node.isGroup() && meta != null && !this.folds.isExpanded(node.group()) && meta.childCount > 0)
            {
                label = label + " (" + meta.childCount + ")";
            }

            label = font.limitToWidth(label, maxTextX - textX);

            int textColor = hidden ? Colors.setA(Colors.WHITE, 0.4F) : RowStyle.textColor(lit);

            context.batcher.textShadow(label, textX, y + (h - font.getHeight()) / 2, textColor);

            int lockX = rightEdge - ACTION_SLOT;
            int eyeX = lockX - ACTION_SLOT;
            int iconY = y + (h - 16) / 2;

            if (node.isGroup() && this.model != null)
            {
                ModelGroup group = this.model.getGroup(node.group());

                if (group != null && (hover || !group.visible))
                {
                    Icon eye = group.visible ? Icons.VISIBLE : Icons.INVISIBLE;
                    int eyeColor = group.visible ? Colors.setA(Colors.WHITE, 0.75F) : 0xFFFF6E6E;

                    context.batcher.icon(eye, eyeColor, eyeX, iconY);
                }
            }

            if (hover || locked)
            {
                Icon lock = locked ? Icons.LOCKED : Icons.UNLOCKED;
                int lockColor = locked ? 0xFFFFC857 : Colors.setA(Colors.WHITE, 0.5F);

                context.batcher.icon(lock, lockColor, lockX, iconY);
            }
        }
    }
}
