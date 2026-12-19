package mchorse.bbs_mod.ui.framework.elements.layout;

import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.framework.elements.overlay.OverlayAnimation;
import mchorse.bbs_mod.ui.framework.elements.overlay.SlideState;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.elements.utils.UITabStrip;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import org.joml.Vector2i;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import mchorse.bbs_mod.ui.utils.UIUtils;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

public class UIDockLayout extends UIElement
{
    public static final int TAB_HEADER_HEIGHT_PX = 18;
    private static final int DRAG_STRIP_HEIGHT_PX = 20;
    private static final int SPLITTER_HANDLE_PX = 14;
    private static final int SPLITTER_HANDLE_LINE_PX = 1;
    private static final int SPLITTER_LINK_HITBOX_PADDING_PX = 8;
    private static final int DROP_ZONE_CENTER = -1;
    private static final int DROP_EDITOR_EDGE_PX = 16;
    private static final int DROP_PANEL_EDGE_PX = 48;
    private static final float DROP_PANEL_EDGE_MAX = 0.25F;
    private static final float DROP_ROOT_RATIO = 0.25F;
    private static final int DROP_OUTLINE_PX = 2;
    private static final float DROP_HIGHLIGHT_RATIO = 0.2F;
    private static final int DOCK_STACK_TABS_HEIGHT_PX = 20;
    private static final int MIN_PANEL_SIZE_PX = 80;
    private static final int DRAG_START_THRESHOLD_PX = 4;
    private static final long SPRING_LOAD_DELAY_MS = 500;
    private static final int LAYOUT_UNDO_CAP = 32;
    private static final long SPLITTER_DOUBLE_CLICK_MS = 300;
    private static final int PANEL_GAP_PX = 4;
    private static final float PANEL_EDGE_EPS = 0.001F;
    private static final float SPLITTER_HANDLE_THICKNESS_NORM = 0.02F;
    private static final int[] NO_GUTTER = new int[4];

    private final Map<String, UIDockSlot> slotById = new LinkedHashMap<>();

    private final Map<String, SlideState> slides = new HashMap<>();
    private final Map<String, Integer> slideSides = new HashMap<>();

    private static final int SLIDE_EDGE = 8;
    private final Map<String, Icon> iconById = new HashMap<>();
    private final Map<String, IKey> labelById = new HashMap<>();
    private final List<UIDraggable> splitterHandles = new ArrayList<>();
    private final List<SplitterHandleInfo> splitterHandleInfos = new ArrayList<>();
    private final List<UIDockStackTabs> dockStackTabs = new ArrayList<>();
    private final Map<String, DockStackInfo> dockStackByPanelId = new HashMap<>();
    private final List<Integer> draggedSplitterIndices = new ArrayList<>();
    private final List<LayoutSnapshot> layoutUndo = new ArrayList<>();
    private EditorLayoutNode splitterDragUndoRoot;
    private int lastSplitterClickIndex = -1;
    private long lastSplitterClickTime;

    private final UIRenderable canvas = new UIRenderable(this::renderCanvas);
    private final UIRenderable dropHighlight = new UIRenderable(this::renderDropZoneHighlight);

    private boolean layoutLocked = true;
    private String draggingPanelId;
    private String dropTargetPanelId;
    private boolean dropTargetIsRoot;
    private int dropTargetZone = DROP_ZONE_CENTER;
    private UIDockStackTabs dropTargetTabStrip;
    private int dropTargetTabIndex = -1;
    private String maximizedPanelId;
    private String tabPressPanelId;
    private int tabPressX;
    private int tabPressY;
    private boolean dragFromTab;
    private boolean panelDragCancelled;
    private String springTabPanelId;
    private long springTabSince;
    private String pendingSpringPanelId;

    private ILayoutSource source;
    private String framelessPanelId;
    private Supplier<Boolean> gate = () -> true;
    private Runnable onChanged = () -> {};
    private Runnable onLayoutSettled = () -> {};
    private final Set<String> corePanels = new HashSet<>();
    private Consumer<String> closeHandler;
    private Consumer<String> drawerHandler;
    private UnaryOperator<EditorLayoutNode> ensureFn = UnaryOperator.identity();

    public UIDockLayout core(String... panelIds)
    {
        for (String id : panelIds)
        {
            this.corePanels.add(id);
        }

        return this;
    }

    public UIDockLayout core(Collection<String> panelIds)
    {
        this.corePanels.addAll(panelIds);

        return this;
    }

    public boolean isCorePanel(String panelId)
    {
        return this.corePanels.contains(panelId);
    }

    public UIDockLayout closeHandler(Consumer<String> closeHandler)
    {
        this.closeHandler = closeHandler;

        return this;
    }

    public UIDockLayout drawerHandler(Consumer<String> drawerHandler)
    {
        this.drawerHandler = drawerHandler;

        return this;
    }

    public void closePanel(String panelId)
    {
        if (this.closeHandler != null)
        {
            this.closeHandler.accept(panelId);
        }
        else
        {
            this.hidePanel(panelId);
        }
    }

    public void dockAsDrawer(String panelId)
    {
        if (this.drawerHandler != null)
        {
            this.drawerHandler.accept(panelId);
        }
    }

    public UIDockSlot getSlot(String panelId)
    {
        return this.slotById.get(panelId);
    }

    public UIDockLayout source(ILayoutSource source)
    {
        this.source = source;

        return this;
    }

    public UIDockLayout locked(boolean locked)
    {
        this.layoutLocked = locked;

        return this;
    }

    public UIDockLayout frameless(String panelId)
    {
        this.framelessPanelId = panelId;

        return this;
    }

    public UIDockLayout gate(Supplier<Boolean> gate)
    {
        this.gate = gate;

        return this;
    }

    public UIDockLayout onChanged(Runnable onChanged)
    {
        this.onChanged = onChanged;

        return this;
    }

    public UIDockLayout onLayoutSettled(Runnable onLayoutSettled)
    {
        this.onLayoutSettled = onLayoutSettled;

        return this;
    }

    public UIDockLayout ensure(UnaryOperator<EditorLayoutNode> ensureFn)
    {
        this.ensureFn = ensureFn;

        return this;
    }

    public UIDockLayout addPanel(String id, UIElement panel, Icon icon, IKey label)
    {
        this.iconById.put(id, icon == null ? Icons.FILE : icon);
        this.labelById.put(id, label == null ? IKey.EMPTY : label);
        this.slotById.put(id, new UIDockSlot(this, id, panel));

        return this;
    }

    public void mount()
    {
        this.add(this.canvas);

        for (UIDockSlot slot : this.slotById.values())
        {
            this.add(slot);
        }

        this.add(this.dropHighlight);
        this.setupFlex(false);
    }

    public static int dragStripHeightPx()
    {
        return DRAG_STRIP_HEIGHT_PX;
    }

    public UIElement getPanel(String id)
    {
        UIDockSlot slot = this.slotById.get(id);

        return slot == null ? null : slot.panel;
    }

    public boolean isLocked()
    {
        return this.layoutLocked;
    }

    public boolean isPanelActive(String panelId)
    {
        DockStackInfo stack = this.dockStackByPanelId.get(panelId);

        return stack != null && panelId.equals(stack.activePanelId);
    }

    public boolean isAnySplitterDragging()
    {
        for (UIDraggable handle : this.splitterHandles)
        {
            if (handle.isDragging())
            {
                return true;
            }
        }

        return false;
    }

    public void refreshVisibility()
    {
        this.updateTabVisibility();
    }

    private Icon getDockPanelIcon(String panelId)
    {
        return this.iconById.getOrDefault(panelId, Icons.FILE);
    }

    public IKey getPanelLabel(String panelId)
    {
        return this.labelById.getOrDefault(panelId, IKey.EMPTY);
    }

    private EditorLayoutNode layoutRoot()
    {
        return this.source.getRoot();
    }

    private void setLayoutRoot(EditorLayoutNode root)
    {
        this.source.setRoot(root);
    }

    public void refresh()
    {
        this.layoutUndo.clear();
        this.maximizedPanelId = null;
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.setupFlex(true);
    }

    public void toggleLock()
    {
        this.layoutLocked = !this.layoutLocked;
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.setupFlex(true);
    }

    public void resetLayout()
    {
        this.pushLayoutUndo(this.layoutRoot());
        this.maximizedPanelId = null;
        this.source.setHiddenPanels(new HashSet<>());
        this.setLayoutRoot(this.source.getDefault());
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.setupFlex(true);
    }

    public EditorLayoutNode getLayoutRoot()
    {
        return this.ensureLayoutPanels(this.layoutRoot());
    }

    public void applyLayoutRoot(EditorLayoutNode root)
    {
        if (root != null)
        {
            this.pushLayoutUndo(this.layoutRoot());
            this.maximizedPanelId = null;
            this.setLayoutRoot(root);
            this.setupFlex(true);
        }
    }

    public boolean undoLayout()
    {
        if (this.layoutUndo.isEmpty())
        {
            return false;
        }

        LayoutSnapshot snapshot = this.layoutUndo.remove(this.layoutUndo.size() - 1);

        this.maximizedPanelId = null;
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.source.setHiddenPanels(snapshot.hidden);
        this.setLayoutRoot(snapshot.root);
        this.setupFlex(true);

        return true;
    }

    public boolean toggleMaximizeUnderCursor()
    {
        UIContext context = this.getContext();

        if (context == null || !this.gate.get())
        {
            return false;
        }

        if (this.maximizedPanelId != null)
        {
            this.toggleMaximizePanel(this.maximizedPanelId);

            return true;
        }

        for (Map.Entry<String, UIDockSlot> entry : this.slotById.entrySet())
        {
            UIDockSlot slot = entry.getValue();

            if (slot.isVisible() && slot.area.isInside(context.mouseX, context.mouseY))
            {
                this.toggleMaximizePanel(entry.getKey());

                return true;
            }
        }

        return false;
    }

    private void toggleMaximizePanel(String panelId)
    {
        this.maximizedPanelId = panelId.equals(this.maximizedPanelId) ? null : panelId;
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.setupFlex(true);
    }

    private void pushLayoutUndo(EditorLayoutNode root)
    {
        this.layoutUndo.add(new LayoutSnapshot(root, this.source.getHiddenPanels()));

        while (this.layoutUndo.size() > LAYOUT_UNDO_CAP)
        {
            this.layoutUndo.remove(0);
        }
    }

    public boolean cycleDockStackTab(int offset)
    {
        if (offset == 0)
        {
            return false;
        }

        DockStackInfo stack = this.resolveDockStackForKeyboardCycle();

        if (stack == null || !stack.isStacked() || stack.panelIds.isEmpty())
        {
            return false;
        }

        int currentIndex = stack.panelIds.indexOf(stack.activePanelId);

        if (currentIndex < 0)
        {
            currentIndex = 0;
        }

        int size = stack.panelIds.size();
        int nextIndex = (currentIndex + offset) % size;

        if (nextIndex < 0)
        {
            nextIndex += size;
        }

        this.activateDockStackTab(stack.getAnchorPanelId(), stack.panelIds.get(nextIndex));

        return true;
    }

    private DockStackInfo resolveDockStackForKeyboardCycle()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return null;
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            if (!tabs.isVisible() || !tabs.area.isInside(context.mouseX, context.mouseY))
            {
                continue;
            }

            DockStackInfo hoveredStack = this.dockStackByPanelId.get(tabs.anchorPanelId);

            if (hoveredStack != null && hoveredStack.isStacked())
            {
                return hoveredStack;
            }
        }

        for (Map.Entry<String, UIDockSlot> entry : this.slotById.entrySet())
        {
            UIDockSlot slot = entry.getValue();

            if (!slot.isVisible() || !slot.area.isInside(context.mouseX, context.mouseY))
            {
                continue;
            }

            DockStackInfo stack = this.dockStackByPanelId.get(entry.getKey());

            if (stack != null && stack.isStacked())
            {
                return stack;
            }
        }

        return null;
    }

    private void activateDockStackTab(String stackPanelId, String panelId)
    {
        if (stackPanelId == null || panelId == null)
        {
            return;
        }

        EditorLayoutNode root = this.layoutRoot();
        EditorLayoutNode next = EditorLayoutNode.copyWithStackActivePanel(root, stackPanelId, panelId);

        if (next != root)
        {
            this.setLayoutRoot(next);
            this.setupFlex(true);
        }
    }

    private EditorLayoutNode ensureLayoutPanels(EditorLayoutNode root)
    {
        EditorLayoutNode out = this.ensureRegisteredPanels(this.ensureFn.apply(this.pruneUnknownPanels(root)));

        this.reconcileHiddenPanels(out);

        return out;
    }

    private void reconcileHiddenPanels(EditorLayoutNode root)
    {
        Set<String> hidden = this.source.getHiddenPanels();

        if (hidden.isEmpty())
        {
            return;
        }

        HashSet<String> present = new HashSet<>();

        EditorLayoutNode.collectPanelIds(root, present);

        if (hidden.removeAll(present))
        {
            this.source.setHiddenPanels(hidden);
        }
    }

    private EditorLayoutNode pruneUnknownPanels(EditorLayoutNode root)
    {
        HashSet<String> ids = new HashSet<>();

        EditorLayoutNode.collectPanelIds(root, ids);

        EditorLayoutNode out = root;

        for (String id : ids)
        {
            if (!this.slotById.containsKey(id))
            {
                out = EditorLayoutNode.copyWithRemovedPanel(out, id);
            }
        }

        return out;
    }

    private EditorLayoutNode ensureRegisteredPanels(EditorLayoutNode root)
    {
        HashSet<String> ids = new HashSet<>();
        EditorLayoutNode.collectPanelIds(root, ids);

        Set<String> hidden = this.source.getHiddenPanels();
        EditorLayoutNode out = root;

        for (String id : this.slotById.keySet())
        {
            if (!ids.contains(id) && !hidden.contains(id))
            {
                out = EditorLayoutNode.copyWithInsertSplitAtRoot(out, id, EditorLayoutNode.EDGE_RIGHT, DROP_ROOT_RATIO);
            }
        }

        return out;
    }

    public void setupFlex(boolean resize)
    {
        EditorLayoutNode originalRoot = this.layoutRoot();
        EditorLayoutNode root = this.ensureLayoutPanels(originalRoot);

        if (root != originalRoot)
        {
            this.setLayoutRoot(root);
        }

        LayoutPass pass = this.computeLayoutPass(this.effectiveLayoutTree(root));
        boolean reuseHandles = resize && pass.handles.size() == this.splitterHandles.size();

        this.splitterHandleInfos.clear();
        this.splitterHandleInfos.addAll(pass.handles);

        if (!reuseHandles)
        {
            this.clearSplitterDragState();

            for (UIDraggable handle : this.splitterHandles)
            {
                handle.removeFromParent();
            }

            this.splitterHandles.clear();

            for (int i = 0; i < pass.handles.size(); i++)
            {
                UIDraggable handle = this.createSplitterHandle(i);

                this.splitterHandles.add(handle);
                this.addBefore(this.dropHighlight, handle);
            }
        }

        this.applyPanelBoundsFromStacks(pass.slots);

        if (!reuseHandles || !this.updateDockStackTabsBoundsOnly(pass.slots))
        {
            this.rebuildDockStackTabs(pass.slots);
        }

        this.syncSplitterHandleBounds();
        this.updateTabVisibility();

        if (resize)
        {
            this.resize();

            if (this.draggedSplitterIndices.isEmpty())
            {
                this.onLayoutSettled.run();
            }
        }
    }

    private LayoutPass computeLayoutPass(EditorLayoutNode root)
    {
        LayoutPass pass = new LayoutPass();

        this.collectLayout(root, 0F, 0F, 1F, 1F, pass);

        float[] frameless = null;

        if (this.framelessPanelId != null)
        {
            for (DockStackInfo slot : pass.slots)
            {
                if (slot.panelIds.contains(this.framelessPanelId))
                {
                    frameless = new float[] {slot.x, slot.y, slot.w, slot.h};

                    break;
                }
            }
        }

        for (DockStackInfo slot : pass.slots)
        {
            slot.gutter = this.panelGutter(slot, frameless);
        }

        return pass;
    }

    private void collectLayout(EditorLayoutNode node, float x, float y, float w, float h, LayoutPass out)
    {
        if (node instanceof EditorLayoutNode.PanelNode)
        {
            String panelId = ((EditorLayoutNode.PanelNode) node).getPanelId();
            List<String> ids = new ArrayList<>();

            ids.add(panelId);
            out.slots.add(new DockStackInfo(ids, panelId, x, y, w, h));

            return;
        }

        if (node instanceof EditorLayoutNode.StackNode)
        {
            EditorLayoutNode.StackNode stack = (EditorLayoutNode.StackNode) node;

            out.slots.add(new DockStackInfo(new ArrayList<>(stack.getPanelIds()), stack.getActivePanelId(), x, y, w, h));

            return;
        }

        if (!(node instanceof EditorLayoutNode.SplitterNode))
        {
            return;
        }

        EditorLayoutNode.SplitterNode splitter = (EditorLayoutNode.SplitterNode) node;
        float half = SPLITTER_HANDLE_THICKNESS_NORM * 0.5F;

        if (splitter.isHorizontal())
        {
            float h1 = h * splitter.getRatio();

            out.handles.add(new SplitterHandleInfo(splitter, x, y + h1 - half, w, SPLITTER_HANDLE_THICKNESS_NORM, x, y, w, h, true));
            this.collectLayout(splitter.getFirst(), x, y, w, h1, out);
            this.collectLayout(splitter.getSecond(), x, y + h1, w, h - h1, out);
        }
        else
        {
            float w1 = w * splitter.getRatio();

            out.handles.add(new SplitterHandleInfo(splitter, x + w1 - half, y, SPLITTER_HANDLE_THICKNESS_NORM, h, x, y, w, h, false));
            this.collectLayout(splitter.getFirst(), x, y, w1, h, out);
            this.collectLayout(splitter.getSecond(), x + w1, y, w - w1, h, out);
        }
    }

    private void updateTabVisibility()
    {
        boolean show = this.gate.get();

        for (Map.Entry<String, UIDockSlot> entry : this.slotById.entrySet())
        {
            String panelId = entry.getKey();
            UIDockSlot slot = entry.getValue();
            boolean active = this.isPanelActive(panelId);

            DockStackInfo stackInfo = this.dockStackByPanelId.get(panelId);
            boolean isStacked = stackInfo != null && stackInfo.isStacked();
            boolean showHeader = slot.isFramed() && !this.isCorePanel(panelId) && !isStacked;

            boolean leaving = !active && this.isSlidingOut(panelId);

            slot.setVisible(show && (active || leaving));
            slot.setEnabled(!leaving);
            slot.dragHandle.setVisible(show && active && showHeader);
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.setVisible(show);
        }

        this.onChanged.run();
    }

    private void applySplitterHandleBounds(UIDraggable handle, SplitterHandleInfo info)
    {
        int half = SPLITTER_HANDLE_PX / 2;

        handle.referenceAxis(!info.horizontal, info.horizontal);

        if (info.horizontal)
        {
            handle.relative(this).x(info.hx).y(info.hy + info.hh * 0.5F, -half).w(info.hw).h(SPLITTER_HANDLE_PX);
        }
        else
        {
            handle.relative(this).x(info.hx + info.hw * 0.5F, -half).y(info.hy).w(SPLITTER_HANDLE_PX).h(info.hh);
        }
    }

    private void syncSplitterHandleBounds()
    {
        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            this.applySplitterHandleBounds(this.splitterHandles.get(i), this.splitterHandleInfos.get(i));
        }
    }

    private UIDraggable createSplitterHandle(int index)
    {
        UIDraggable handle = new UIDraggable((context) -> this.applySplitterDrag(context.mouseX, context.mouseY))
        {
            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                if (context.mouseButton == 0 && this.area.isInside(context)
                    && BBSSettings.editorResizablePanels.get()
                    && UIDockLayout.this.consumeSplitterDoubleClick(index))
                {
                    return true;
                }

                UIDockLayout.this.beginSplitterDrag(index, context.mouseX, context.mouseY);
                boolean handled = super.subMouseClicked(context);

                if (!handled)
                {
                    UIDockLayout.this.clearSplitterDragState();
                }

                return handled;
            }
        };

        handle.enabled(() -> BBSSettings.editorResizablePanels.get());

        handle.dragEnd(() ->
        {
            if (this.splitterDragUndoRoot != null && this.splitterDragUndoRoot != this.layoutRoot())
            {
                this.pushLayoutUndo(this.splitterDragUndoRoot);
            }

            this.clearSplitterDragState();
            this.onLayoutSettled.run();
        });
        handle.reference(() -> this.getSplitterHandleReferencePosition(index));
        handle.rendering((context) -> this.renderSplitter(context, index));

        return handle;
    }

    private boolean consumeSplitterDoubleClick(int index)
    {
        long now = System.currentTimeMillis();
        boolean paired = index == this.lastSplitterClickIndex && now - this.lastSplitterClickTime <= SPLITTER_DOUBLE_CLICK_MS;

        this.lastSplitterClickIndex = paired ? -1 : index;
        this.lastSplitterClickTime = now;

        if (!paired || index < 0 || index >= this.splitterHandleInfos.size())
        {
            return false;
        }

        Map<EditorLayoutNode.SplitterNode, Float> ratios = new HashMap<>();

        ratios.put(this.splitterHandleInfos.get(index).node, EditorLayoutNode.SPLIT_RATIO);

        EditorLayoutNode root = this.layoutRoot();
        EditorLayoutNode next = EditorLayoutNode.copyWithSplitterRatios(root, ratios);

        if (next != root)
        {
            this.pushLayoutUndo(root);
            this.setLayoutRoot(next);
            this.setupFlex(true);
        }

        return true;
    }

    private void beginSplitterDrag(int index, int mouseX, int mouseY)
    {
        if (!BBSSettings.editorResizablePanels.get() || index < 0 || index >= this.splitterHandleInfos.size())
        {
            this.clearSplitterDragState();
            return;
        }

        this.splitterDragUndoRoot = this.layoutRoot();
        this.draggedSplitterIndices.clear();
        this.draggedSplitterIndices.add(index);
        boolean horizontal = this.splitterHandleInfos.get(index).horizontal;

        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            if (i == index || this.splitterHandleInfos.get(i).horizontal == horizontal)
            {
                continue;
            }

            UIDraggable handle = this.splitterHandles.get(i);

            if (this.isInsideSplitterIntersectionHitbox(handle, mouseX, mouseY))
            {
                this.draggedSplitterIndices.add(i);
            }
        }
    }

    private boolean isInsideSplitterIntersectionHitbox(UIDraggable handle, int mouseX, int mouseY)
    {
        int padding = SPLITTER_LINK_HITBOX_PADDING_PX;

        return mouseX >= handle.area.x - padding
            && mouseX < handle.area.ex() + padding
            && mouseY >= handle.area.y - padding
            && mouseY < handle.area.ey() + padding;
    }

    private void clearSplitterDragState()
    {
        this.draggedSplitterIndices.clear();
        this.splitterDragUndoRoot = null;
    }

    private void applySplitterDrag(int mouseX, int mouseY)
    {
        if (this.draggedSplitterIndices.isEmpty())
        {
            return;
        }

        Map<EditorLayoutNode.SplitterNode, Float> ratios = new HashMap<>();

        for (int draggedIndex : this.draggedSplitterIndices)
        {
            if (draggedIndex < 0 || draggedIndex >= this.splitterHandleInfos.size())
            {
                continue;
            }

            SplitterHandleInfo info = this.splitterHandleInfos.get(draggedIndex);

            ratios.put(info.node, this.getSplitterRatioFromMouse(info, mouseX, mouseY));
        }

        EditorLayoutNode root = this.layoutRoot();
        EditorLayoutNode next = EditorLayoutNode.copyWithSplitterRatios(root, ratios);

        if (next != root)
        {
            this.setLayoutRoot(next);
            this.setupFlex(true);
        }
    }

    private float getSplitterRatioFromMouse(SplitterHandleInfo info, int mouseX, int mouseY)
    {
        int ex = this.area.x;
        int ey = this.area.y;
        int ew = Math.max(1, this.area.w);
        int eh = Math.max(1, this.area.h);
        float ratio = info.horizontal
            ? (mouseY - (ey + info.py * eh)) / (info.ph * eh)
            : (mouseX - (ex + info.px * ew)) / (info.pw * ew);
        float lo = EditorLayoutNode.MIN_RATIO;
        float hi = EditorLayoutNode.MAX_RATIO;
        float lengthPx = info.horizontal ? info.ph * eh : info.pw * ew;
        float need = lengthPx > 0 ? MIN_PANEL_SIZE_PX / lengthPx : 1F;

        if (need <= 0.5F)
        {
            lo = Math.max(lo, need);
            hi = Math.min(hi, 1F - need);
        }

        return MathUtils.clamp(ratio, lo, hi);
    }

    private Vector2i getSplitterHandleReferencePosition(int index)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return new Vector2i(this.area.x, this.area.y);
        }

        SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        float r = info.node.getRatio();
        int ex = this.area.x;
        int ey = this.area.y;
        int ew = Math.max(1, this.area.w);
        int eh = Math.max(1, this.area.h);
        int hx = ex + (int) ((info.px + (info.horizontal ? info.pw * 0.5F : r * info.pw)) * ew);
        int hy = ey + (int) ((info.py + (info.horizontal ? r * info.ph : info.ph * 0.5F)) * eh);

        return new Vector2i(hx, hy);
    }

    private void renderSplitter(UIContext context, int index)
    {
        if (index < 0 || index >= this.splitterHandles.size() || index >= this.splitterHandleInfos.size())
        {
            return;
        }

        UIDraggable splitter = this.splitterHandles.get(index);
        SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        int lineColor = BBSSettings.primaryColor(Colors.A100);

        if ((splitter.isDragging() || splitter.area.isInside(context)) && BBSSettings.editorResizablePanels.get())
        {
            context.requestCursor(this.getSplitterCursor(index, context.mouseX, context.mouseY));
        }

        if (!splitter.isDragging() && !this.draggedSplitterIndices.contains(index))
        {
            return;
        }

        if (info.horizontal)
        {
            int cy = splitter.area.y + splitter.area.h / 2;
            int half = SPLITTER_HANDLE_LINE_PX / 2;
            context.batcher.box(splitter.area.x, cy - half, splitter.area.ex(), cy - half + SPLITTER_HANDLE_LINE_PX, lineColor);
        }
        else
        {
            int cx = splitter.area.x + splitter.area.w / 2;
            int half = SPLITTER_HANDLE_LINE_PX / 2;
            context.batcher.box(cx - half, splitter.area.y, cx - half + SPLITTER_HANDLE_LINE_PX, splitter.area.ey(), lineColor);
        }
    }

    private int getSplitterCursor(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return GLFW.GLFW_ARROW_CURSOR;
        }

        SplitterHandleInfo info = this.splitterHandleInfos.get(index);

        return this.isInsideSplitterIntersection(index, mouseX, mouseY)
            ? GLFW.GLFW_CROSSHAIR_CURSOR
            : info.horizontal
            ? GLFW.GLFW_VRESIZE_CURSOR
            : GLFW.GLFW_HRESIZE_CURSOR;
    }

    private boolean isInsideSplitterIntersection(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return false;
        }

        boolean horizontal = this.splitterHandleInfos.get(index).horizontal;

        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            if (i == index || this.splitterHandleInfos.get(i).horizontal == horizontal)
            {
                continue;
            }

            if (this.isInsideSplitterIntersectionHitbox(this.splitterHandles.get(i), mouseX, mouseY))
            {
                return true;
            }
        }

        return false;
    }

    private int[] panelGutter(DockStackInfo info, float[] frameless)
    {
        int half = PANEL_GAP_PX / 2;
        float x = info.x, y = info.y, w = info.w, h = info.h;

        boolean left = x <= PANEL_EDGE_EPS;
        boolean top = y <= PANEL_EDGE_EPS;
        boolean right = x + w >= 1F - PANEL_EDGE_EPS;
        boolean bottom = y + h >= 1F - PANEL_EDGE_EPS;

        if (frameless != null)
        {
            float vx = frameless[0], vy = frameless[1], vw = frameless[2], vh = frameless[3];
            boolean spanY = y < vy + vh - PANEL_EDGE_EPS && y + h > vy + PANEL_EDGE_EPS;
            boolean spanX = x < vx + vw - PANEL_EDGE_EPS && x + w > vx + PANEL_EDGE_EPS;

            left |= spanY && Math.abs(x - (vx + vw)) <= PANEL_EDGE_EPS;
            right |= spanY && Math.abs((x + w) - vx) <= PANEL_EDGE_EPS;
            top |= spanX && Math.abs(y - (vy + vh)) <= PANEL_EDGE_EPS;
            bottom |= spanX && Math.abs((y + h) - vy) <= PANEL_EDGE_EPS;
        }

        return new int[] {
            left ? PANEL_GAP_PX : half,
            top ? PANEL_GAP_PX : half,
            right ? PANEL_GAP_PX : half,
            bottom ? PANEL_GAP_PX : half
        };
    }

    private void applyPanelBoundsFromStacks(List<DockStackInfo> stackInfos)
    {
        this.dockStackByPanelId.clear();

        for (DockStackInfo info : stackInfos)
        {
            int topOffset = info.isStacked() ? DOCK_STACK_TABS_HEIGHT_PX : 0;

            for (String panelId : info.panelIds)
            {
                UIDockSlot slot = this.slotById.get(panelId);

                if (slot == null)
                {
                    continue;
                }

                int[] g = this.isFrameless(panelId) ? NO_GUTTER : info.gutter;

                slot.relative(this)
                    .x(info.x, g[0])
                    .y(info.y, topOffset + g[1])
                    .w(info.w, -g[0] - g[2])
                    .h(info.h, -topOffset - g[1] - g[3]);

                boolean showHeader = slot.isFramed() && !this.isCorePanel(panelId) && !info.isStacked();
                slot.dragHandle.setVisible(showHeader);
                slot.setContentInset(showHeader ? TAB_HEADER_HEIGHT_PX : 0);

                this.dockStackByPanelId.put(panelId, info);
            }
        }
    }

    private void rebuildDockStackTabs(List<DockStackInfo> stackInfos)
    {
        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.removeFromParent();
        }

        this.dockStackTabs.clear();

        for (DockStackInfo info : stackInfos)
        {
            if (!info.isStacked())
            {
                continue;
            }

            UIDockStackTabs tabs = new UIDockStackTabs(this);
            int[] g = info.gutter;

            tabs.configure(info);

            tabs.relative(this).x(info.x, g[0]).y(info.y, g[1]).w(info.w, -g[0] - g[2]).h(DOCK_STACK_TABS_HEIGHT_PX);
            this.dockStackTabs.add(tabs);
            this.add(tabs);
        }
    }

    private boolean updateDockStackTabsBoundsOnly(List<DockStackInfo> stackInfos)
    {
        List<DockStackInfo> stackedInfos = new ArrayList<>();

        for (DockStackInfo info : stackInfos)
        {
            if (info.isStacked())
            {
                stackedInfos.add(info);
            }
        }

        if (stackedInfos.size() != this.dockStackTabs.size())
        {
            return false;
        }

        for (int i = 0; i < stackedInfos.size(); i++)
        {
            if (!this.dockStackTabs.get(i).matches(stackedInfos.get(i)))
            {
                return false;
            }
        }

        for (int i = 0; i < stackedInfos.size(); i++)
        {
            UIDockStackTabs tabs = this.dockStackTabs.get(i);
            DockStackInfo info = stackedInfos.get(i);
            int[] g = info.gutter;

            tabs.configure(info);

            tabs.relative(this).x(info.x, g[0]).y(info.y, g[1]).w(info.w, -g[0] - g[2]).h(DOCK_STACK_TABS_HEIGHT_PX);
        }

        return true;
    }

    private void clearPanelDragState()
    {
        this.draggingPanelId = null;
        this.tabPressPanelId = null;
        this.dragFromTab = false;
        this.panelDragCancelled = false;
        this.clearSpringLoad();
        this.clearDropTarget();
    }

    private void clearDropTarget()
    {
        this.dropTargetPanelId = null;
        this.dropTargetIsRoot = false;
        this.dropTargetZone = DROP_ZONE_CENTER;
        this.dropTargetTabStrip = null;
        this.dropTargetTabIndex = -1;
    }

    private boolean hasDropTarget()
    {
        return this.dropTargetIsRoot || this.dropTargetPanelId != null;
    }

    private void applyPanelDropResult(String dragId, String targetId, int zone)
    {
        EditorLayoutNode root = this.layoutRoot();
        EditorLayoutNode newRoot;

        if (targetId == null)
        {
            newRoot = EditorLayoutNode.copyWithInsertSplitAtRoot(root, dragId, zone, DROP_ROOT_RATIO);
        }
        else if (zone == DROP_ZONE_CENTER && Window.isShiftPressed())
        {
            newRoot = EditorLayoutNode.copyWithSwappedPanels(root, dragId, targetId);
        }
        else if (zone == DROP_ZONE_CENTER)
        {
            newRoot = EditorLayoutNode.copyWithInsertStackAt(root, targetId, dragId);
        }
        else
        {
            newRoot = EditorLayoutNode.copyWithInsertSplitAt(root, targetId, dragId, zone);
        }

        if (newRoot != null && newRoot != root)
        {
            this.pushLayoutUndo(root);
            this.setLayoutRoot(newRoot);
            this.setupFlex(true);
        }
    }

    private UIDockHeader createPanelDragHandle(String panelId)
    {
        return new UIDockHeader(this, panelId);
    }

    private void updateDropTarget(int mouseX, int mouseY)
    {
        this.clearDropTarget();

        if (this.maximizedPanelId != null)
        {
            this.clearSpringLoad();

            return;
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            if (!tabs.isVisible() || !tabs.area.isInside(mouseX, mouseY))
            {
                continue;
            }

            int index = tabs.getTabIndex(mouseX, mouseY);

            if (index >= 0)
            {
                String targetPanelId = tabs.panelIds.get(index);

                this.dropTargetPanelId = targetPanelId;
                this.dropTargetTabStrip = tabs;
                this.dropTargetTabIndex = index;
                this.updateSpringLoad(targetPanelId);

                return;
            }

            break;
        }

        this.clearSpringLoad();

        int editorEdge = nearestEdge(this.area, mouseX, mouseY, DROP_EDITOR_EDGE_PX, DROP_EDITOR_EDGE_PX);

        if (editorEdge != DROP_ZONE_CENTER)
        {
            this.dropTargetIsRoot = true;
            this.dropTargetZone = editorEdge;

            return;
        }

        for (Map.Entry<String, UIDockSlot> e : this.slotById.entrySet())
        {
            UIDockSlot slot = e.getValue();

            if (slot.isVisible() && slot.area.isInside(mouseX, mouseY))
            {
                int zone = this.computeDropZone(slot.area, mouseX, mouseY);

                if (this.isCorePanel(e.getKey()) && zone == DROP_ZONE_CENTER)
                {
                    break;
                }

                this.dropTargetPanelId = this.resolveEdgeDropTarget(e.getKey(), zone);
                this.dropTargetZone = zone;

                break;
            }
        }
    }

    private String resolveEdgeDropTarget(String panelId, int zone)
    {
        if (zone == DROP_ZONE_CENTER || !panelId.equals(this.draggingPanelId))
        {
            return panelId;
        }

        DockStackInfo stack = this.dockStackByPanelId.get(panelId);

        if (stack == null || !stack.isStacked())
        {
            return panelId;
        }

        for (String id : stack.panelIds)
        {
            if (!id.equals(this.draggingPanelId))
            {
                return id;
            }
        }

        return panelId;
    }

    private void updateSpringLoad(String tabPanelId)
    {
        if (tabPanelId.equals(this.draggingPanelId))
        {
            this.clearSpringLoad();

            return;
        }

        long now = System.currentTimeMillis();

        if (!tabPanelId.equals(this.springTabPanelId))
        {
            this.springTabPanelId = tabPanelId;
            this.springTabSince = now;

            return;
        }

        if (now - this.springTabSince >= SPRING_LOAD_DELAY_MS)
        {
            this.pendingSpringPanelId = tabPanelId;
            this.clearSpringLoad();
        }
    }

    private void clearSpringLoad()
    {
        this.springTabPanelId = null;
        this.springTabSince = 0L;
        this.pendingSpringPanelId = null;
    }

    private void finishPanelDrag()
    {
        boolean ontoItself = this.draggingPanelId != null && this.draggingPanelId.equals(this.dropTargetPanelId);

        if (!this.panelDragCancelled && this.draggingPanelId != null && this.hasDropTarget() && !ontoItself)
        {
            this.applyPanelDropResult(this.draggingPanelId, this.dropTargetPanelId, this.dropTargetZone);
        }

        this.clearPanelDragState();
    }

    private void cancelPanelDrag()
    {
        this.draggingPanelId = null;
        this.tabPressPanelId = null;
        this.dragFromTab = false;
        this.panelDragCancelled = true;
        this.clearSpringLoad();
        this.clearDropTarget();
    }

    private void onTabPressed(String panelId, int mouseX, int mouseY)
    {
        if (this.isCorePanel(panelId))
        {
            return;
        }

        this.tabPressPanelId = panelId;
        this.tabPressX = mouseX;
        this.tabPressY = mouseY;
        this.panelDragCancelled = false;
    }

    private void onTabsReleased()
    {
        String pressed = this.tabPressPanelId;

        if (pressed == null)
        {
            if (this.draggingPanelId == null)
            {
                this.panelDragCancelled = false;
            }

            return;
        }

        if (this.dragFromTab && this.draggingPanelId != null)
        {
            this.finishPanelDrag();

            return;
        }

        boolean cancelled = this.panelDragCancelled;

        this.tabPressPanelId = null;
        this.panelDragCancelled = false;

        if (!cancelled)
        {
            this.activateDockStackTab(pressed, pressed);
        }
    }

    private void updateTabDrag(UIContext context)
    {
        if (this.tabPressPanelId == null || this.panelDragCancelled)
        {
            return;
        }

        if (!Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_LEFT))
        {
            this.onTabsReleased();

            return;
        }

        if (this.draggingPanelId == null)
        {
            if (this.layoutLocked)
            {
                return;
            }

            int moved = Math.abs(context.mouseX - this.tabPressX) + Math.abs(context.mouseY - this.tabPressY);

            if (moved < DRAG_START_THRESHOLD_PX)
            {
                return;
            }

            this.draggingPanelId = this.tabPressPanelId;
            this.dragFromTab = true;
        }

        if (this.dragFromTab)
        {
            context.requestCursor(GLFW.GLFW_HAND_CURSOR);
            this.updateDropTarget(context.mouseX, context.mouseY);
        }
    }

    public boolean canHidePanel(String panelId)
    {
        if (this.isCorePanel(panelId))
        {
            return false;
        }

        HashSet<String> present = new HashSet<>();

        EditorLayoutNode.collectPanelIds(this.layoutRoot(), present);

        return present.contains(panelId) && present.size() > 1;
    }

    public boolean isPanelHidden(String panelId)
    {
        return this.source != null && this.source.getHiddenPanels().contains(panelId);
    }

    public void hidePanel(String panelId)
    {
        if (!this.canHidePanel(panelId))
        {
            return;
        }

        this.slideOut(panelId);

        EditorLayoutNode root = this.layoutRoot();

        this.pushLayoutUndo(root);

        Set<String> hidden = this.source.getHiddenPanels();

        hidden.add(panelId);
        this.source.setHiddenPanels(hidden);

        if (panelId.equals(this.maximizedPanelId))
        {
            this.maximizedPanelId = null;
        }

        this.setLayoutRoot(EditorLayoutNode.copyWithRemovedPanel(root, panelId));
        this.setupFlex(true);
    }

    public void showPanel(String panelId)
    {
        Set<String> hidden = this.source.getHiddenPanels();

        if (!hidden.remove(panelId))
        {
            return;
        }

        this.pushLayoutUndo(this.layoutRoot());
        this.source.setHiddenPanels(hidden);
        this.setupFlex(true);
        this.slideIn(panelId);
    }

    public void togglePanel(String panelId)
    {
        if (this.isPanelHidden(panelId))
        {
            this.showPanel(panelId);
        }
        else
        {
            this.hidePanel(panelId);
        }
    }

    public void hidePanels(Collection<String> panelIds)
    {
        EditorLayoutNode root = this.layoutRoot();
        this.pushLayoutUndo(root);

        Set<String> hidden = this.source.getHiddenPanels();
        EditorLayoutNode newRoot = root;

        for (String panelId : panelIds)
        {
            this.slideOut(panelId);
            hidden.add(panelId);

            if (panelId.equals(this.maximizedPanelId))
            {
                this.maximizedPanelId = null;
            }

            newRoot = EditorLayoutNode.copyWithRemovedPanel(newRoot, panelId);
        }

        this.source.setHiddenPanels(hidden);
        this.setLayoutRoot(newRoot);
        this.setupFlex(true);
    }

    public void showPanels(Collection<String> panelIds)
    {
        Set<String> hidden = this.source.getHiddenPanels();
        boolean changed = false;

        for (String panelId : panelIds)
        {
            if (hidden.remove(panelId))
            {
                changed = true;
            }
        }

        if (!changed)
        {
            return;
        }

        this.pushLayoutUndo(this.layoutRoot());
        this.source.setHiddenPanels(hidden);
        this.setupFlex(true);

        for (String panelId : panelIds)
        {
            this.slideIn(panelId);
        }
    }

    private int edgeOf(UIDockSlot slot)
    {
        boolean left = slot.area.x - this.area.x <= SLIDE_EDGE;
        boolean right = this.area.ex() - slot.area.ex() <= SLIDE_EDGE;

        return left == right ? 0 : (left ? -1 : 1);
    }

    private void slideOut(String panelId)
    {
        UIDockSlot slot = this.slotById.get(panelId);

        if (slot == null || !this.isPanelActive(panelId) || !OverlayAnimation.isEnabled())
        {
            return;
        }

        SlideState state = this.slides.get(panelId);

        if (state != null)
        {
            state.setTarget(0D);

            return;
        }

        int side = this.edgeOf(slot);

        if (side != 0)
        {
            this.slides.put(panelId, SlideState.closing());
            this.slideSides.put(panelId, side);
        }
    }

    private void slideIn(String panelId)
    {
        UIDockSlot slot = this.slotById.get(panelId);

        if (slot == null || !this.isPanelActive(panelId) || !OverlayAnimation.isEnabled())
        {
            this.slides.remove(panelId);

            return;
        }

        slot.setEnabled(true);

        SlideState state = this.slides.get(panelId);

        if (state != null)
        {
            state.setTarget(1D);

            return;
        }

        int side = this.edgeOf(slot);

        if (side != 0)
        {
            this.slides.put(panelId, SlideState.opening());
            this.slideSides.put(panelId, side);
        }
    }

    private boolean isSlidingOut(String panelId)
    {
        SlideState state = this.slides.get(panelId);

        return state != null && state.isClosing();
    }

    private void updateSlides()
    {
        if (this.slides.isEmpty())
        {
            return;
        }

        java.util.Iterator<Map.Entry<String, SlideState>> iterator = this.slides.entrySet().iterator();

        while (iterator.hasNext())
        {
            Map.Entry<String, SlideState> entry = iterator.next();
            String panelId = entry.getKey();
            SlideState state = entry.getValue();

            if (!state.update())
            {
                continue;
            }

            iterator.remove();
            this.slideSides.remove(panelId);

            UIDockSlot slot = this.slotById.get(panelId);

            if (slot != null)
            {
                slot.setEnabled(true);

                if (state.isClosing() && !this.isPanelActive(panelId))
                {
                    slot.setVisible(false);
                }
            }
        }
    }

    public float slideShift(UIDockSlot slot)
    {
        SlideState state = this.slides.get(slot.getPanelId());
        Integer side = this.slideSides.get(slot.getPanelId());

        if (state == null || side == null)
        {
            return 0F;
        }

        float distance = side < 0 ? slot.area.ex() - this.area.x : this.area.ex() - slot.area.x;

        return (float) ((1D - state.shown()) * distance * side);
    }

    public void fillHiddenPanelsMenu(ContextMenuManager menu)
    {
        Set<String> hidden = this.source.getHiddenPanels();

        for (String id : this.slotById.keySet())
        {
            if (hidden.contains(id))
            {
                menu.action(Icons.VISIBLE, UIKeys.DOCK_SHOW.format(this.getPanelLabel(id).get()), () -> this.showPanel(id));
            }
        }
    }

    public void fillSlotContextMenu(ContextMenuManager menu, String panelId)
    {
        if (!this.gate.get())
        {
            return;
        }

        if (this.canHidePanel(panelId))
        {
            menu.action(Icons.CLOSE, UIKeys.DOCK_CLOSE_PANEL, () -> this.closePanel(panelId));
        }

        if (!this.isCorePanel(panelId))
        {
            menu.action(Icons.COLLAPSE_ALL, UIKeys.DOCK_DOCK_AS_DRAWER, () -> this.dockAsDrawer(panelId));
        }

        if (!this.layoutLocked)
        {
            boolean maximized = panelId.equals(this.maximizedPanelId);

            menu.action(maximized ? Icons.MINIMIZE : Icons.MAXIMIZE, maximized ? UIKeys.DOCK_RESTORE : UIKeys.DOCK_MAXIMIZE, () -> this.toggleMaximizePanel(panelId));
            this.fillHiddenPanelsMenu(menu);
        }
    }

    private EditorLayoutNode effectiveLayoutTree(EditorLayoutNode root)
    {
        if (this.maximizedPanelId != null
            && (!this.slotById.containsKey(this.maximizedPanelId) || this.source.getHiddenPanels().contains(this.maximizedPanelId)))
        {
            this.maximizedPanelId = null;
        }

        return this.maximizedPanelId == null ? root : new EditorLayoutNode.PanelNode(this.maximizedPanelId);
    }

    private boolean isSwapDrop()
    {
        return !this.dropTargetIsRoot
            && this.dropTargetPanelId != null
            && this.draggingPanelId != null
            && !this.draggingPanelId.equals(this.dropTargetPanelId)
            && Window.isShiftPressed();
    }

    private void renderPanelDragHandle(UIContext context, UIDraggable handle)
    {
        boolean active = handle.area.isInside(context) || handle.isDragging();
        int color = active ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.6F);
        context.batcher.icon(Icons.ALL_DIRECTIONS, color, handle.area.mx(), handle.area.my(), 0.5F, 0.5F);
    }

    private int computeDropZone(Area area, int mouseX, int mouseY)
    {
        return nearestEdge(area, mouseX, mouseY, panelEdgeBand(area.w), panelEdgeBand(area.h));
    }

    private static int panelEdgeBand(int size)
    {
        return Math.min(DROP_PANEL_EDGE_PX, (int) (size * DROP_PANEL_EDGE_MAX));
    }

    private static int nearestEdge(Area area, int mouseX, int mouseY, int bandX, int bandY)
    {
        int left = mouseX - area.x;
        int right = area.ex() - 1 - mouseX;
        int top = mouseY - area.y;
        int bottom = area.ey() - 1 - mouseY;

        if (left < 0 || right < 0 || top < 0 || bottom < 0)
        {
            return DROP_ZONE_CENTER;
        }

        int zone = DROP_ZONE_CENTER;
        int best = Integer.MAX_VALUE;

        if (left < bandX && left < best)
        {
            best = left;
            zone = EditorLayoutNode.EDGE_LEFT;
        }

        if (right < bandX && right < best)
        {
            best = right;
            zone = EditorLayoutNode.EDGE_RIGHT;
        }

        if (top < bandY && top < best)
        {
            best = top;
            zone = EditorLayoutNode.EDGE_TOP;
        }

        if (bottom < bandY && bottom < best)
        {
            zone = EditorLayoutNode.EDGE_BOTTOM;
        }

        return zone;
    }

    private boolean isFrameless(String panelId)
    {
        return this.framelessPanelId != null && this.framelessPanelId.equals(panelId);
    }

    private void renderCanvas(UIContext context)
    {
        this.area.render(context.batcher, BBSSettings.baseSurface());
    }

    @Override
    public void render(UIContext context)
    {
        if (this.pendingSpringPanelId != null)
        {
            String panelId = this.pendingSpringPanelId;

            this.pendingSpringPanelId = null;
            this.activateDockStackTab(panelId, panelId);
        }

        this.updateTabDrag(context);
        this.updateSlides();

        super.render(context);

        this.renderDragOverlay(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.getKeyCode() == GLFW.GLFW_KEY_ESCAPE && (this.draggingPanelId != null || this.tabPressPanelId != null))
        {
            this.cancelPanelDrag();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (context.mouseButton == 0 && (this.tabPressPanelId != null || this.draggingPanelId != null))
        {
            this.onTabsReleased();
        }

        return super.subMouseReleased(context);
    }

    private void renderDragOverlay(UIContext context)
    {
        if (this.draggingPanelId == null || this.panelDragCancelled || this.maximizedPanelId != null)
        {
            return;
        }

        if (this.dropTargetTabStrip != null && this.dropTargetTabStrip.isVisible() && this.dropTargetTabIndex >= 0)
        {
            this.dropTargetTabStrip.renderInsertionCaret(context, this.dropTargetTabIndex);
        }

        String label = this.getPanelLabel(this.draggingPanelId).get();
        Icon icon = this.getDockPanelIcon(this.draggingPanelId);
        int textW = label.isEmpty() ? 0 : context.batcher.getFont().getWidth(label);
        int cardW = (icon != null ? 18 : 0) + textW + 16;
        int cardH = 20;
        int cardX = context.mouseX + 12;
        int cardY = context.mouseY + 12;

        context.batcher.box(cardX + 2, cardY + 2, cardX + cardW + 2, cardY + cardH + 2, 0x55000000);
        context.batcher.box(cardX, cardY, cardX + cardW, cardY + cardH, 0xD01E1E1E);
        context.batcher.outline(cardX, cardY, cardX + cardW, cardY + cardH, 0x55FFFFFF);

        int curX = cardX + 6;
        if (icon != null)
        {
            context.batcher.icon(icon, Colors.WHITE, curX, cardY + 2, 16, 16);
            curX += 18;
        }

        if (!label.isEmpty())
        {
            context.batcher.text(label, curX, cardY + 6, Colors.WHITE);
        }
    }

    private void renderDropZoneHighlight(UIContext context)
    {
        if (this.layoutLocked || this.draggingPanelId == null || !this.hasDropTarget())
        {
            return;
        }

        Area a = this.area;

        if (!this.dropTargetIsRoot)
        {
            UIDockSlot target = this.slotById.get(this.dropTargetPanelId);

            if (target == null)
            {
                return;
            }

            a = target.area;
        }

        if (this.dropTargetZone != DROP_ZONE_CENTER)
        {
            this.renderDropEdge(context, a, this.dropTargetZone);

            return;
        }

        this.renderDropGlow(context, a);

        if (this.isSwapDrop())
        {
            UIDockSlot dragged = this.slotById.get(this.draggingPanelId);

            if (dragged != null && dragged.isVisible())
            {
                this.renderDropGlow(context, dragged.area);
            }

            context.batcher.icon(Icons.EXCHANGE, Colors.WHITE, a.mx(), a.my(), 0.5F, 0.5F);
        }
    }

    private void renderDropEdge(UIContext context, Area a, int zone)
    {
        int strong = BBSSettings.primaryColor(Colors.A50);
        int fade = BBSSettings.primaryColor(0);
        int line = BBSSettings.primaryColor(Colors.A100);
        int w = (int) (a.w * DROP_HIGHLIGHT_RATIO);
        int h = (int) (a.h * DROP_HIGHLIGHT_RATIO);

        switch (zone)
        {
            case EditorLayoutNode.EDGE_LEFT:
                context.batcher.gradientHBox(a.x, a.y, a.x + w, a.ey(), strong, fade);
                context.batcher.box(a.x, a.y, a.x + DROP_OUTLINE_PX, a.ey(), line);
                break;
            case EditorLayoutNode.EDGE_RIGHT:
                context.batcher.gradientHBox(a.ex() - w, a.y, a.ex(), a.ey(), fade, strong);
                context.batcher.box(a.ex() - DROP_OUTLINE_PX, a.y, a.ex(), a.ey(), line);
                break;
            case EditorLayoutNode.EDGE_TOP:
                context.batcher.gradientVBox(a.x, a.y, a.ex(), a.y + h, strong, fade);
                context.batcher.box(a.x, a.y, a.ex(), a.y + DROP_OUTLINE_PX, line);
                break;
            case EditorLayoutNode.EDGE_BOTTOM:
                context.batcher.gradientVBox(a.x, a.ey() - h, a.ex(), a.ey(), fade, strong);
                context.batcher.box(a.x, a.ey() - DROP_OUTLINE_PX, a.ex(), a.ey(), line);
                break;
            default:
                this.renderDropGlow(context, a);
                break;
        }
    }

    private void renderDropGlow(UIContext context, Area a)
    {
        int strong = BBSSettings.primaryColor(Colors.A50);
        int fade = BBSSettings.primaryColor(0);
        int rim = BBSSettings.primaryColor(Colors.A100);
        int dx = Math.max(1, Math.min((int) (a.w * DROP_HIGHLIGHT_RATIO), a.w / 2));
        int dy = Math.max(1, Math.min((int) (a.h * DROP_HIGHLIGHT_RATIO), a.h / 2));

        context.batcher.gradientVBox(a.x, a.y, a.ex(), a.y + dy, strong, fade);
        context.batcher.gradientVBox(a.x, a.ey() - dy, a.ex(), a.ey(), fade, strong);
        context.batcher.gradientHBox(a.x, a.y, a.x + dx, a.ey(), strong, fade);
        context.batcher.gradientHBox(a.ex() - dx, a.y, a.ex(), a.ey(), fade, strong);

        context.batcher.box(a.x, a.y, a.ex(), a.y + DROP_OUTLINE_PX, rim);
        context.batcher.box(a.x, a.ey() - DROP_OUTLINE_PX, a.ex(), a.ey(), rim);
        context.batcher.box(a.x, a.y, a.x + DROP_OUTLINE_PX, a.ey(), rim);
        context.batcher.box(a.ex() - DROP_OUTLINE_PX, a.y, a.ex(), a.ey(), rim);
    }

    public static class UIDockHeader extends UIElement
    {
        private final UIDockLayout layout;
        private final String panelId;

        public UIDockHeader(UIDockLayout layout, String panelId)
        {
            this.layout = layout;
            this.panelId = panelId;
            this.h(TAB_HEADER_HEIGHT_PX);
        }

        public boolean isCloseHovered(UIContext context)
        {
            if (this.layout.isCorePanel(this.panelId))
            {
                return false;
            }

            int btnW = 16;
            int btnH = 16;
            int btnX = this.area.ex() - btnW - 1;
            int btnY = this.area.y + 1;

            return context.mouseX >= btnX && context.mouseX < btnX + btnW &&
                   context.mouseY >= btnY && context.mouseY < btnY + btnH;
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (!this.area.isInside(context))
            {
                return false;
            }

            if (context.mouseButton == 0)
            {
                if (this.isCloseHovered(context))
                {
                    UIUtils.playClick();
                    this.layout.closePanel(this.panelId);
                    return true;
                }

                if (!this.layout.isLocked() && !this.layout.isCorePanel(this.panelId))
                {
                    this.layout.onTabPressed(this.panelId, context.mouseX, context.mouseY);
                    return true;
                }

                return true;
            }
            else if (context.mouseButton == 1)
            {
                context.replaceContextMenu((menu) -> this.layout.fillSlotContextMenu(menu, this.panelId), context.mouseX, context.mouseY);
                return true;
            }

            return false;
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            if (context.mouseButton == 0 && (this.layout.tabPressPanelId != null || this.layout.draggingPanelId != null))
            {
                this.layout.onTabsReleased();
            }

            return super.subMouseReleased(context);
        }

        @Override
        public void render(UIContext context)
        {
            if (!this.isVisible())
            {
                return;
            }

            Area a = this.area;

            context.batcher.box(a.x, a.y, a.ex(), a.ey(), 0xDD1E1E1E);
            context.batcher.box(a.x, a.ey() - 1, a.ex(), a.ey(), 0x22FFFFFF);

            Icon icon = this.layout.getDockPanelIcon(this.panelId);
            IKey label = this.layout.getPanelLabel(this.panelId);

            SlantedShapes.header(context, a, icon, label == null ? "" : label.get(), a.h);

            if (!this.layout.isCorePanel(this.panelId))
            {
                int btnW = 16;
                int btnH = 16;
                int btnX = a.ex() - btnW - 1;
                int btnY = a.y + 1;
                boolean hovered = this.isCloseHovered(context);

                if (hovered)
                {
                    context.batcher.box(btnX, btnY, btnX + btnW, btnY + btnH, 0x66E81123);
                    context.batcher.icon(Icons.CLOSE, Colors.WHITE, btnX + 8, btnY + 8, 0.5F, 0.5F);
                    context.requestCursor(GLFW.GLFW_HAND_CURSOR);
                }
                else
                {
                    context.batcher.icon(Icons.CLOSE, 0x88FFFFFF, btnX + 8, btnY + 8, 0.5F, 0.5F);
                }
            }

            if (!this.layout.isLocked() && !this.layout.isCorePanel(this.panelId))
            {
                if (a.isInside(context) && !this.isCloseHovered(context))
                {
                    context.requestCursor(GLFW.GLFW_HAND_CURSOR);
                }
            }
        }
    }

    public static class UIDockSlot extends UIElement
    {
        private final UIDockLayout layout;
        private final String panelId;
        private final UIElement panel;
        public final UIDockHeader dragHandle;

        public UIDockSlot(UIDockLayout layout, String panelId, UIElement panel)
        {
            this.layout = layout;
            this.panelId = panelId;
            this.panel = panel;
            this.dragHandle = layout.createPanelDragHandle(panelId);

            panel.relative(this).x(0F).y(0F).w(1F).h(1F);
            this.dragHandle.relative(this).x(0F).y(0).w(1F).h(TAB_HEADER_HEIGHT_PX);

            this.add(panel, this.dragHandle);
        }

        public String getPanelId()
        {
            return this.panelId;
        }

        public UIElement getPanel()
        {
            return this.panel;
        }

        public void setContentInset(int inset)
        {
            this.panel.y(0F, inset).h(1F, -inset);
        }

        public boolean isFramed()
        {
            return !this.layout.isFrameless(this.panelId);
        }

        @Override
        public void render(UIContext context)
        {
            int shift = Math.round(this.layout.slideShift(this));

            if (shift == 0)
            {
                this.renderSlot(context);

                return;
            }

            context.shiftX(-shift);

            try
            {
                this.renderSlot(context);
            }
            finally
            {
                context.shiftX(shift);
            }
        }

        private void renderSlot(UIContext context)
        {
            if (this.isFramed())
            {
                this.area.render(context.batcher, BBSSettings.deepSurface());
            }

            super.render(context);

            if (this.isFramed() && mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme.on())
            {
                mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme.frame(context.batcher, this.area.x, this.area.y, this.area.ex(), this.area.ey(), false);
            }
            else if (this.isFramed() && !mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme.on() && BBSSettings.interfaceShadows.get())
            {
                int fade = Colors.setA(Colors.A100, 0F);
                Area a = this.area;

                context.batcher.gradientVBox(a.x, a.y, a.ex(), a.y + 4, Colors.A25, fade);
                context.batcher.gradientVBox(a.x, a.ey() - 4, a.ex(), a.ey(), fade, Colors.A25);
                context.batcher.gradientHBox(a.x, a.y, a.x + 4, a.ey(), Colors.A25, fade);
                context.batcher.gradientHBox(a.ex() - 4, a.y, a.ex(), a.ey(), fade, Colors.A25);
            }
        }
    }

    private static class LayoutSnapshot
    {
        public final EditorLayoutNode root;
        public final Set<String> hidden;

        public LayoutSnapshot(EditorLayoutNode root, Set<String> hidden)
        {
            this.root = root;
            this.hidden = hidden;
        }
    }

    private static class LayoutPass
    {
        public final List<DockStackInfo> slots = new ArrayList<>();
        public final List<SplitterHandleInfo> handles = new ArrayList<>();
    }

    private static class SplitterHandleInfo
    {
        public final EditorLayoutNode.SplitterNode node;
        public final float hx, hy, hw, hh;
        public final float px, py, pw, ph;
        public final boolean horizontal;

        public SplitterHandleInfo(EditorLayoutNode.SplitterNode node, float hx, float hy, float hw, float hh, float px, float py, float pw, float ph, boolean horizontal)
        {
            this.node = node;
            this.hx = hx;
            this.hy = hy;
            this.hw = hw;
            this.hh = hh;
            this.px = px;
            this.py = py;
            this.pw = pw;
            this.ph = ph;
            this.horizontal = horizontal;
        }
    }

    private static class DockStackInfo
    {
        public final List<String> panelIds;
        public final String activePanelId;
        public final float x;
        public final float y;
        public final float w;
        public final float h;
        public int[] gutter = NO_GUTTER;

        public DockStackInfo(List<String> panelIds, String activePanelId, float x, float y, float w, float h)
        {
            this.panelIds = panelIds;
            this.activePanelId = activePanelId;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public boolean isStacked()
        {
            return this.panelIds.size() > 1;
        }

        public String getAnchorPanelId()
        {
            return this.panelIds.isEmpty() ? "" : this.panelIds.get(0);
        }
    }

    private static class UIDockStackTabs extends UITabStrip
    {
        private final UIDockLayout layout;
        private String anchorPanelId = "";
        private final List<String> panelIds = new ArrayList<>();
        private String activePanelId;

        public UIDockStackTabs(UIDockLayout layout)
        {
            super(ScrollDirection.HORIZONTAL);

            this.layout = layout;

            this.fixed();
            this.background(BBSSettings::chromeSurface);
            this.activeEdge(Direction.BOTTOM);
            this.active(() -> this.panelIds.indexOf(this.activePanelId));
            this.hoverLabels((index) -> this.layout.getPanelLabel(this.panelIds.get(index)));
        }

        public void configure(DockStackInfo info)
        {
            this.anchorPanelId = info.getAnchorPanelId();
            this.activePanelId = info.activePanelId;

            if (!this.panelIds.equals(info.panelIds))
            {
                this.panelIds.clear();
                this.panelIds.addAll(info.panelIds);
                this.removeAll();

                for (String panelId : this.panelIds)
                {
                    UIIcon tab = new UIIcon(this.layout.getDockPanelIcon(panelId), null);

                    tab.hoverColor(Colors.WHITE).wh(DOCK_STACK_TABS_HEIGHT_PX, DOCK_STACK_TABS_HEIGHT_PX);
                    this.addTab(tab);
                }
            }

            this.setVisible(info.isStacked());
        }

        public boolean matches(DockStackInfo info)
        {
            return this.anchorPanelId.equals(info.getAnchorPanelId()) && this.panelIds.equals(info.panelIds);
        }

        @Override
        protected boolean pressTab(int index, UIContext context)
        {
            this.layout.onTabPressed(this.panelIds.get(index), context.mouseX, context.mouseY);

            return true;
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            this.layout.onTabsReleased();

            return super.subMouseReleased(context);
        }

        @Override
        protected boolean canShowHoverCard()
        {
            return this.layout.draggingPanelId == null && this.layout.tabPressPanelId == null;
        }

        @Override
        public void render(UIContext context)
        {
            if (this.area.isInside(context))
            {
                context.requestCursor(GLFW.GLFW_HAND_CURSOR);
            }

            super.render(context);
        }
    }
}
