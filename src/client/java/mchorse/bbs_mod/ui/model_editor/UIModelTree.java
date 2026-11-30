package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.items.FoldState;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class UIModelTree extends UIList<ModelNode>
{
    public static final int ROW = 16;

    public static final int INDENT = 8;

    private record Meta(int depth, int lines, boolean last, boolean parent, String label)
    {}

    private final Map<ModelNode, Meta> metas = new HashMap<>();

    private final FoldState<String> folds = new FoldState<>(true);

    private Model model;

    private final Set<String> pickedGroups = new HashSet<>();

    private BiConsumer<ModelNode, ModelNode> onReorder;
    private BiConsumer<ModelNode, String> onDrop;

    public UIModelTree(Consumer<List<ModelNode>> callback)
    {
        super(callback, Objects::equals);

        this.scroll.scrollItemSize = ROW;
        this.background();
        this.sorting();
        this.multi();
        this.folds.onChange(this::refill);
    }

    public UIModelTree onReorder(BiConsumer<ModelNode, ModelNode> callback)
    {
        this.onReorder = callback;

        return this;
    }

    public UIModelTree onDrop(BiConsumer<ModelNode, String> callback)
    {
        this.onDrop = callback;

        return this;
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
            boolean parent = !group.cubes.isEmpty() || !group.children.isEmpty();
            ModelNode node = ModelNode.group(group.id);

            this.metas.put(node, new Meta(depth, lines, last, parent, group.id));
            this.list.add(node);

            if (!parent || !this.folds.isExpanded(group.id))
            {
                continue;
            }

            int childLines = childGuideLines(lines, depth, last);
            int cubes = group.cubes.size();

            for (int c = 0; c < cubes; c++)
            {
                ModelNode cube = ModelNode.cube(group.id, c);
                boolean lastCube = c == cubes - 1 && group.children.isEmpty();

                this.metas.put(cube, new Meta(depth + 1, childLines, lastCube, false, cubeLabel(group.cubes.get(c), c)));
                this.list.add(cube);
            }

            this.emit(group.children, depth + 1, childLines);
        }
    }

    public static String cubeLabel(ModelCube cube, int index)
    {
        return cube.name.isEmpty() ? UIKeys.MODEL_EDITOR_MODEL_CUBE_LABEL.format(index + 1).get() : cube.name;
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

    private void refill()
    {
        List<ModelNode> picked = new ArrayList<>(this.getCurrent());

        this.fill(this.model);
        this.setCurrent(picked);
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

    private static boolean isInside(ModelGroup group, String ancestor)
    {
        for (ModelGroup parent = group.parent; parent != null; parent = parent.parent)
        {
            if (parent.id.equals(ancestor))
            {
                return true;
            }
        }

        return false;
    }

    @Override
    protected int indent(ModelNode node)
    {
        Meta meta = this.isFiltering() ? null : this.metas.get(node);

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
        Meta meta = this.isFiltering() ? null : this.metas.get(node);

        return meta == null || !meta.parent ? null : this.folds.isExpanded(node.group());
    }

    @Override
    protected void toggle(ModelNode node)
    {
        if (this.branch(node) != null)
        {
            this.folds.toggle(node.group());
        }
    }

    private ModelNode dragged()
    {
        List<ModelNode> items = this.drag.getItems();

        return items.isEmpty() ? null : items.get(0);
    }

    @Override
    protected List<ModelNode> dragPayload(ModelNode item)
    {
        return super.dragPayload(item) == null ? null : Collections.singletonList(item);
    }

    @Override
    protected boolean acceptsDrop(ModelNode row)
    {
        ModelNode dragged = this.dragged();
        ModelGroup target = row.isGroup() && this.model != null ? this.model.getGroup(row.group()) : null;

        if (dragged == null || target == null)
        {
            return false;
        }

        return dragged.isCube() || (!dragged.group().equals(row.group()) && !isInside(target, dragged.group()));
    }

    @Override
    protected void reorder(List<ModelNode> items, int insertion)
    {
        ModelNode dragged = items.isEmpty() ? null : items.get(0);

        if (dragged == null || this.onReorder == null)
        {
            return;
        }

        List<ModelNode> rows = this.visible();
        ModelNode before = insertion >= 0 && insertion < rows.size() ? rows.get(insertion) : null;

        if (dragged.equals(before))
        {
            return;
        }

        this.onReorder.accept(dragged, before);
    }

    @Override
    protected void onDrop(Object target, List<ModelNode> items)
    {
        if (target instanceof ModelNode node && node.isGroup() && !items.isEmpty() && this.onDrop != null)
        {
            this.onDrop.accept(items.get(0), node.group());
        }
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

    @Override
    protected String elementToString(UIContext context, int i, ModelNode node)
    {
        Meta meta = this.metas.get(node);
        String label = meta == null ? node.group() : meta.label;

        return node.isCube() ? node.group() + "/" + label : label;
    }

    @Override
    protected void renderElementPart(UIContext context, ModelNode node, int i, int x, int y, boolean hover, boolean selected)
    {
        FontRenderer font = context.batcher.getFont();
        Meta meta = this.isFiltering() ? null : this.metas.get(node);
        int h = this.rowHeight();
        int contentX = x + this.rowContentX(node);
        int iconX = contentX + ARROW_SLOT;
        int textX = iconRowTextX(contentX);
        boolean lit = hover || selected || this.isCarried(node);

        if (meta != null)
        {
            this.renderTreeGuides(context, x, y, meta.depth, meta.lines, meta.last, iconX);
        }

        this.renderArrow(context, node, x, y, lit);
        context.batcher.icon(node.isCube() ? Icons.BLOCK : Icons.FOLDER, RowStyle.iconColor(lit), iconX, y + (h - 16) / 2);

        String label = meta == null ? this.elementToString(context, i, node) : meta.label;

        label = font.limitToWidth(label, this.area.ex() - 4 - textX);
        context.batcher.textShadow(label, textX, y + (h - font.getHeight()) / 2, RowStyle.textColor(lit));
    }
}
