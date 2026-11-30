package mchorse.bbs_mod.ui.dashboard.textures.frames;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.PixelMacro;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureAnimation;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureLayer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.items.UIItemGrid;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.GridLayout;
import mchorse.bbs_mod.ui.utils.cells.CellPainter;
import mchorse.bbs_mod.ui.utils.cells.CellState;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class UIFrameStrip extends UIItemGrid<TextureAnimation.Frame>
{
    public static final int MIN_CELL = 24;

    private static final int PADDING = 3;
    private static final List<TextureAnimation.Frame> NONE = Collections.emptyList();

    private final UIFramesPanel panel;

    private int contextIndex = -1;

    public UIFrameStrip(UIFramesPanel panel)
    {
        super(null, new GridLayout(0, 4, 3, 4, 4, 1F));

        this.panel = panel;

        this.horizontal();
        this.multi();
        this.sorting();
        this.scroll.cancelScrolling();
        this.context(this::buildContextMenu);
    }

    @Override
    protected List<TextureAnimation.Frame> visible()
    {
        TextureAnimation animation = this.panel.animation();

        return animation == null ? NONE : animation.frames;
    }

    public void scrollTo(int index)
    {
        this.scrollIntoView(index);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.setCellSize(Math.max(MIN_CELL, this.area.h - this.layout.getHeader() - 8));
    }

    @Override
    protected boolean onDelete(List<TextureAnimation.Frame> items)
    {
        this.panel.remove(items);

        return true;
    }

    @Override
    protected void reorder(List<TextureAnimation.Frame> items, int insertion)
    {
        if (this.drag.isCopy())
        {
            this.panel.copyTo(items, insertion);
        }
        else
        {
            this.panel.move(items, insertion);
        }
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (Window.isCtrlPressed() && context.mouseWheel != 0 && this.area.isInside(context))
        {
            this.panel.step(context.mouseWheel > 0 ? -1 : 1);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    protected void applySelectionOnClick(TextureAnimation.Frame item, int index)
    {
        super.applySelectionOnClick(item, index);

        if (!Window.isCtrlPressed() && !Window.isShiftPressed())
        {
            this.panel.show(index);
        }
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        int before = this.cursor;
        boolean handled = super.subKeyPressed(context);

        if (handled && this.cursor != before && this.cursor >= 0 && this.cursor < this.visible().size())
        {
            this.panel.show(this.cursor);
        }

        return handled;
    }

    private List<TextureAnimation.Frame> group(TextureAnimation.Frame item)
    {
        return this.selection.contains(item) ? new ArrayList<>(this.selection.getItems()) : Collections.singletonList(item);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 1 && this.area.isInside(context))
        {
            this.contextIndex = this.indexAt(this.contentX(context), this.contentY(context));
        }

        return super.subMouseClicked(context);
    }

    private void buildContextMenu(ContextMenuManager menu)
    {
        List<TextureAnimation.Frame> visible = this.visible();
        int index = this.contextIndex;
        TextureAnimation.Frame frame = index >= 0 && index < visible.size() ? visible.get(index) : null;

        if (this.panel.animation() == null)
        {
            return;
        }

        if (frame == null)
        {
            menu.icon(MenuVerb.ADD, () -> this.panel.insert(visible.size())).label(UIKeys.TEXTURES_FRAMES_ADD);

            return;
        }

        List<TextureAnimation.Frame> group = this.group(frame);
        int run = group.size() > 1 ? group.size() : visible.size();

        menu.action(Icons.ADD, UIKeys.TEXTURES_FRAMES_INSERT_BEFORE, () -> this.panel.insert(index));
        menu.action(Icons.ADD, UIKeys.TEXTURES_FRAMES_INSERT_AFTER, () -> this.panel.insert(index + 1));
        menu.action(Icons.DUPE, UIKeys.TEXTURES_FRAMES_DUPLICATE, () -> this.panel.duplicate(group));
        if (group.size() > 1)
        {
            menu.action(Icons.REVERSE, UIKeys.TEXTURES_FRAMES_REVERSE, () -> this.panel.reverse(group));
        }

        if (run >= 3)
        {
            menu.action(Icons.REFRESH, UIKeys.TEXTURES_FRAMES_PING_PONG, () -> this.panel.pingPong(group));
        }

        menu.action(Icons.ERASER, UIKeys.TEXTURES_FRAMES_CLEAR, () -> this.panel.macro(PixelMacro.CLEAR, group));
        menu.action(Icons.FLIP_HORIZONTAL, UIKeys.TEXTURES_MACROS_FLIP_H, () -> this.panel.macro(PixelMacro.FLIP_HORIZONTAL, group));
        menu.action(Icons.FLIP_VERTICAL, UIKeys.TEXTURES_MACROS_FLIP_V, () -> this.panel.macro(PixelMacro.FLIP_VERTICAL, group));
        menu.action(Icons.TIME, UIKeys.TEXTURES_FRAMES_TIME, () -> this.panel.askTime(group));
        menu.icon(MenuVerb.REMOVE, () -> this.panel.remove(group)).label(UIKeys.GENERAL_REMOVE).enabled(visible.size() > group.size());
    }

    @Override
    protected void renderCell(UIContext context, TextureAnimation.Frame item, int x, int y, int w, int h, CellState state)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        Document document = this.panel.document();
        TextureAnimation animation = this.panel.animation();
        int position = this.visible().indexOf(item);

        state.selected = position == this.panel.shown();

        batcher.clip(x, y, w, h, context);


        CellPainter.marks(context, x, y, w, h, state);

        if (document != null && animation != null)
        {
            int fw = Math.max(1, document.frameWidth());
            int fh = Math.max(1, document.frameHeight());
            int pw = w - PADDING * 2;
            int ph = h - PADDING * 2;
            float scale = Math.min(pw / (float) fw, ph / (float) fh);
            int dw = Math.max(1, Math.round(fw * scale));
            int dh = Math.max(1, Math.round(fh * scale));
            int dx = x + PADDING + (pw - dw) / 2;
            int dy = y + PADDING + (ph - dh) / 2;

            batcher.iconArea(Icons.CHECKBOARD, this.panel.checkerboardColor(), dx, dy, dw, dh);

            if (item.index < 0 || item.index >= document.imageCount())
            {
                batcher.text("?", x + (w - font.getWidth("?")) / 2, y + (h - font.getHeight()) / 2, Colors.GRAY);
            }
            else
            {
                renderImage(context, document, item.index, dx, dy, dw, dh);
            }

            CellPainter.dim(context, x, y, w, h, state);

            batcher.textShadow(String.valueOf(position + 1), x + 3, y + 3, Colors.LIGHTEST_GRAY);

            if (item.time > 0 && item.time != animation.frametime)
            {
                String time = "×" + item.time;

                batcher.textShadow(time, x + w - 3 - font.getWidth(time), y + h - 3 - font.getHeight(), Colors.LIGHTEST_GRAY);
            }

            if (this.isShared(item))
            {
                batcher.icon(Icons.LINK, Colors.LIGHTER_GRAY, x + 2, y + h - 18);
            }
        }

        CellPainter.bar(context, x, y, w, h, state);

        batcher.unclip(context);
    }

    private boolean isShared(TextureAnimation.Frame item)
    {
        for (TextureAnimation.Frame frame : this.visible())
        {
            if (frame != item && frame.index == item.index)
            {
                return true;
            }
        }

        return false;
    }

    public static void renderImage(UIContext context, Document document, int image, float x, float y, float w, float h)
    {
        int fw = Math.max(1, document.frameWidth());
        int fh = Math.max(1, document.frameHeight());
        int ix = 0;
        int iy = image * fh;
        float sx = w / fw;
        float sy = h / fh;

        for (TextureLayer layer : document.layers)
        {
            if (!layer.visible)
            {
                continue;
            }

            int x1 = Math.max(ix, layer.offsetX);
            int y1 = Math.max(iy, layer.offsetY);
            int x2 = Math.min(ix + fw, layer.offsetX + layer.width());
            int y2 = Math.min(iy + fh, layer.offsetY + layer.height());

            if (x2 <= x1 || y2 <= y1)
            {
                continue;
            }

            layer.draw(context.batcher, Colors.setA(Colors.WHITE, layer.opacity),
                x + (x1 - ix) * sx, y + (y1 - iy) * sy, (x2 - x1) * sx, (y2 - y1) * sy,
                x1 - layer.offsetX, y1 - layer.offsetY, x2 - layer.offsetX, y2 - layer.offsetY);
        }
    }
}
