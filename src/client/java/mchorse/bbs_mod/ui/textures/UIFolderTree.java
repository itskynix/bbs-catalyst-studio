package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.items.FoldState;
import mchorse.bbs_mod.ui.framework.elements.input.items.ItemDrag;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UIFolderTree extends UIList<UIFolderTree.Node>
{
    public static final int ROW = 16;
    public static final int INDENT = 10;

    public enum Kind
    {
        FOLDER, PIN, HEADER
    }

    public record Node(Link link, int depth, boolean branch, boolean expanded, Kind kind)
    {
        public static Node folder(Link link, int depth, boolean branch, boolean expanded)
        {
            return new Node(link, depth, branch, expanded, Kind.FOLDER);
        }

        public static Node pin(Link link)
        {
            return new Node(link, 1, false, false, Kind.PIN);
        }

        public static Node pinsHeader(boolean expanded)
        {
            return new Node(new Link("", ""), 0, true, expanded, Kind.HEADER);
        }

        public boolean pin()
        {
            return this.kind == Kind.PIN;
        }

        public boolean header()
        {
            return this.kind == Kind.HEADER;
        }

        public boolean folder()
        {
            return this.link.path.isEmpty() || this.link.path.endsWith("/");
        }
    }

    private final IFolderTreeHost browser;

    private final FoldState<Link> folds = new FoldState<>();

    private final Map<Link, Boolean> branches = new HashMap<>();

    private boolean pinsExpanded = true;

    private Node contextNode;

    public UIFolderTree(IFolderTreeHost browser)
    {
        super(null);

        this.browser = browser;
        this.scroll.scrollItemSize = ROW;
        this.scroll.scrollSpeed = ROW * 2;
        this.cancelScrollEdge();
        this.context(this::buildContextMenu);
    }

    public void refresh()
    {
        this.branches.clear();
        this.rebuild();
    }

    public void reveal(Link path)
    {
        if (path != null && !path.source.isEmpty())
        {
            List<Link> above = new ArrayList<>();
            Link folder = TextureEntry.folderLink(path);

            while (!folder.path.isEmpty())
            {
                folder = TextureEntry.folderLink(folder.parent());
                above.add(folder);
            }

            above.add(new Link(path.source, ""));
            this.folds.expandAll(above);
        }

        this.rebuild();
    }

    private void rebuild()
    {
        this.clear();

        List<Link> pinned = TexturePins.getPins();

        if (!pinned.isEmpty())
        {
            this.add(Node.pinsHeader(this.pinsExpanded));

            if (this.pinsExpanded)
            {
                for (Link pin : pinned)
                {
                    this.add(Node.pin(pin));
                }
            }
        }

        List<String> sources = new ArrayList<>(BBSMod.getProvider().getSourceKeys());

        sources.sort((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (String source : sources)
        {
            this.addBranch(new Link(source, ""), 0);
        }

        this.update();
    }

    private void addBranch(Link folder, int depth)
    {
        boolean branch = this.isBranch(folder);
        boolean open = branch && this.folds.isExpanded(folder);

        this.add(Node.folder(folder, depth, branch, open));

        if (!open)
        {
            return;
        }

        List<Link> children = new ArrayList<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(folder, false))
        {
            if (link.path.endsWith("/"))
            {
                children.add(link);
            }
        }

        children.sort((a, b) -> NaturalOrderComparator.compare(true, a.path, b.path));

        for (Link child : children)
        {
            this.addBranch(child, depth + 1);
        }
    }

    private boolean isBranch(Link folder)
    {
        return this.branches.computeIfAbsent(folder, (f) ->
        {
            for (Link link : BBSMod.getProvider().getLinksFromPath(f, false))
            {
                if (link.path.endsWith("/"))
                {
                    return true;
                }
            }

            return false;
        });
    }

    @Override
    protected int indent(Node node)
    {
        return node.depth() * INDENT;
    }

    @Override
    protected Boolean branch(Node node)
    {
        return node.branch() ? node.expanded() : null;
    }

    @Override
    protected void toggle(Node node)
    {
        if (node.header())
        {
            this.pinsExpanded = !this.pinsExpanded;
        }
        else
        {
            this.folds.toggle(node.link());
        }

        this.rebuild();
    }

    private void openPin(Node node)
    {
        if (node.folder())
        {
            this.browser.navigate(node.link());
        }
        else
        {
            this.browser.openPinned(node.link());
        }
    }

    private String nameOf(Node node)
    {
        return node.link().path.isEmpty() ? node.link().source : StringUtils.fileName(node.link().path).replace("/", "");
    }

    private boolean isMissing(Node node)
    {
        File file = TextureFiles.file(node.link());

        return file != null && !file.exists();
    }

    @Override
    protected boolean sortElements()
    {
        return false;
    }

    private void buildContextMenu(ContextMenuManager menu)
    {
        Node node = this.contextNode;

        if (node == null || !TexturePins.canPin(node.link()))
        {
            return;
        }

        Link link = node.link();

        if (node.pin())
        {
            menu.action(Icons.MOVE_UP, UIKeys.TEXTURES_BROWSER_PIN_UP, () -> this.shiftPin(link, -1));
            menu.action(Icons.MOVE_DOWN, UIKeys.TEXTURES_BROWSER_PIN_DOWN, () -> this.shiftPin(link, 1));
            menu.action(Icons.BOOKMARK, UIKeys.TEXTURES_BROWSER_UNPIN, () -> this.togglePin(link));
        }
        else
        {
            menu.action(Icons.BOOKMARK, TexturePins.isPinned(link) ? UIKeys.TEXTURES_BROWSER_UNPIN : UIKeys.TEXTURES_BROWSER_PIN, () -> this.togglePin(link));
        }
    }

    private void togglePin(Link link)
    {
        TexturePins.toggle(link);
        this.rebuild();
    }

    private void shiftPin(Link link, int delta)
    {
        TexturePins.shift(link, delta);
        this.rebuild();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 1 && this.area.isInside(context))
        {
            int index = this.scroll.getIndex(context.mouseX, context.mouseY);

            this.contextNode = this.exists(index) ? this.getList().get(index) : null;

            return false;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean pressItem(int index, UIContext context)
    {
        Node node = this.getList().get(index);

        if (node.header())
        {
            this.toggle(node);

            return true;
        }

        if (node.pin())
        {
            this.openPin(node);

            return true;
        }

        if (this.pressArrow(index, context))
        {
            return true;
        }

        boolean expanded = node.branch() && node.expanded();

        this.cursor = index;
        this.browser.navigate(node.link());

        if (node.branch())
        {
            this.folds.set(node.link(), !expanded);
            this.rebuild();
        }

        return true;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.browser.release();

        return false;
    }

    @Override
    public void renderListElement(UIContext context, Node node, int i, int x, int y, boolean hover, boolean selected)
    {
        int h = this.rowHeight();

        if (node.header())
        {
            RowStyle.row(context.batcher, x, y, this.area.w, h, 0, false, hover, false);

            this.renderHeader(context, node, x, y, hover);
        }
        else
        {
            ItemDrag<TextureEntry> drag = this.browser.getDrag();
            boolean current = this.isCurrent(node);
            boolean target = false;

            if (hover && node.folder() && drag != null && drag.isActive() && drag.getItems().stream().noneMatch((entry) -> entry.link().equals(node.link())))
            {
                drag.setTarget(node.link());
                target = true;
            }

            RowStyle.row(context.batcher, x, y, this.area.w, h, 0, false, hover, current);

            if (target)
            {
                RowStyle.dropTarget(context.batcher, x, y, this.area.w, h);
            }

            this.renderElementPart(context, node, i, x, y, hover, selected);
        }
    }

    private boolean isCurrent(Node node)
    {
        return node.folder() ? this.browser.isCurrentFolder(node.link()) : this.browser.isCurrentTexture(node.link());
    }

    @Override
    protected void renderElementPart(UIContext context, Node node, int i, int x, int y, boolean hover, boolean selected)
    {
        FontRenderer font = context.batcher.getFont();
        int ix = x + this.rowContentX(node);
        int h = this.rowHeight();
        int my = y + h / 2;
        boolean missing = node.pin() && this.isMissing(node);
        boolean lit = hover || this.isCurrent(node);
        int color = missing ? RowStyle.textColor(lit, Colors.GRAY) : RowStyle.textColor(lit);
        int iconColor = missing ? color : RowStyle.iconColor(lit);

        int nameColor = !node.pin() && TextureFiles.isReadOnly(node.link())
            ? Colors.mulA(color, TextureCellRenderer.READ_ONLY_ALPHA)
            : color;

        int iconX = ix + ARROW_SLOT;
        int textX = iconRowTextX(ix);

        this.renderArrow(context, node, x, y, lit);

        if (node.folder())
        {
            context.batcher.icon(Icons.FOLDER, iconColor, iconX, my - 8);
        }
        else if (missing)
        {
            context.batcher.icon(Icons.IMAGE, color, iconX, my - 8);
        }
        else
        {
            this.renderThumbnail(context, node.link(), iconX, my - 8, iconColor);
        }

        String name = font.limitToWidth(this.nameOf(node), this.area.ex() - 4 - textX);

        context.batcher.textShadow(name, textX, y + (h - font.getHeight()) / 2 + 1, nameColor);
    }

    private void renderHeader(UIContext context, Node node, int x, int y, boolean hover)
    {
        FontRenderer font = context.batcher.getFont();
        int ix = x + this.rowContentX(node);
        int h = this.rowHeight();
        int my = y + h / 2;
        int color = RowStyle.textColor(hover);
        int iconColor = RowStyle.iconColor(hover);

        int textX = iconRowTextX(ix);

        this.renderArrow(context, node, x, y, hover);
        context.batcher.icon(Icons.BOOKMARK, iconColor, ix + ARROW_SLOT, my - 8);

        String title = font.limitToWidth(UIKeys.TEXTURES_BROWSER_PINNED.get(), this.area.ex() - 4 - textX);

        context.batcher.textShadow(title, textX, y + (h - font.getHeight()) / 2 + 1, color);
    }

    private void renderThumbnail(UIContext context, Link link, int x, int y, int color)
    {
        Texture texture = BBSModClient.getTextures().getTexture(link);

        if (texture == null || texture == BBSModClient.getTextures().getError())
        {
            context.batcher.icon(Icons.IMAGE, color, x, y);

            return;
        }

        int tw = Math.max(1, texture.width);
        int th = Math.max(1, texture.height);
        float scale = Math.min(16F / tw, 16F / th);
        int w = Math.max(1, Math.round(tw * scale));
        int h = Math.max(1, Math.round(th * scale));

        context.batcher.iconArea(Icons.CHECKBOARD, x + (16 - w) / 2, y + (16 - h) / 2, w, h);
        context.batcher.fullTexturedBox(texture, x + (16 - w) / 2, y + (16 - h) / 2, w, h);
    }
}
