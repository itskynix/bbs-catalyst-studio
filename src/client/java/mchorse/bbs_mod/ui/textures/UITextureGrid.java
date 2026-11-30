package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.items.UIItemGrid;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.GridLayout;
import mchorse.bbs_mod.ui.utils.ScrollZoomAnchor;
import mchorse.bbs_mod.ui.utils.cells.CellState;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class UITextureGrid extends UIItemGrid<TextureEntry>
{
    public static final int ZOOM_STEP = 8;
    public static final int MIN_CELL = 40;
    public static final int MAX_CELL = 200;

    private final UITextureBrowser browser;

    private Link pendingFolder;

    private TextureEntry marqueeEntry;

    public UITextureGrid(UITextureBrowser browser)
    {
        super(null, (a, b) -> a.link().equals(b.link()), new GridLayout(0, 6, 3, 6, 6, 1F));

        this.browser = browser;

        this.multi();
        this.scroll.cancelScrolling();
        this.setCellSize(BBSSettings.textureCellSize.get());
    }

    public void scrollTo(int index)
    {
        this.scrollIntoView(index);
    }

    @Override
    protected List<TextureEntry> visible()
    {
        return this.browser.getEntries();
    }

    @Override
    protected String caption(TextureEntry item)
    {
        return item.caption();
    }

    @Override
    protected boolean showsCaption(UIContext context, TextureEntry item, int cellWidth)
    {
        return TextureCellRenderer.showsWholeName(context, item, cellWidth);
    }

    @Override
    protected boolean onOpen(TextureEntry item)
    {
        if (item.folder())
        {
            this.browser.navigate(item.link());
        }
        else
        {
            this.browser.picker.selectCurrent(item.link());
        }

        return true;
    }

    @Override
    protected boolean onDelete(List<TextureEntry> items)
    {
        this.browser.deleteEntries(items);

        return true;
    }

    @Override
    protected Object dropTargetAt(int x, int y)
    {
        int index = this.indexAt(x, y);
        TextureEntry entry = index == -1 ? null : this.visible().get(index);

        if (entry != null && entry.folder() && !this.drag.isDragging(entry))
        {
            return entry.link();
        }

        return this.browser.isSearching() ? null : this.browser.getPath();
    }

    @Override
    protected void reportDropTarget(int x, int y)
    {
        Object target = this.dropTargetAt(x, y);

        if (target != null)
        {
            this.drag.setTarget(target);
        }
    }

    @Override
    protected void onDrop(Object target, List<TextureEntry> items)
    {
        this.browser.drop((Link) target, items);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 1 && this.area.isInside(context))
        {
            int index = this.indexAt(this.contentX(context), this.contentY(context));

            this.browser.setContextEntry(index == -1 ? null : this.visible().get(index));
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (Window.isCtrlPressed() && context.mouseWheel != 0 && this.area.isInside(context))
        {
            this.zoom(context, context.mouseWheel > 0 ? ZOOM_STEP : -ZOOM_STEP);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    private void zoom(UIContext context, int delta)
    {
        int old = this.getCellSize();
        int size = MathUtils.clamp(old + delta, MIN_CELL, MAX_CELL);

        if (size == old)
        {
            return;
        }

        ScrollZoomAnchor.keep(this.scroll, context.mouseY - this.area.y, (y) ->
        {
            int row = this.layout.getRowAt(y);

            return row < 0 ? null : Integer.valueOf(row);
        }, (row) -> new ScrollZoomAnchor.Placement(this.layout.getRowY(row), this.layout.getCellHeight()), () ->
        {
            BBSSettings.textureCellSize.set(size);
            this.setCellSize(size);
        });
    }

    @Override
    protected boolean pressItem(int index, UIContext context)
    {
        if (Window.isShiftPressed())
        {
            this.marqueeEntry = this.visible().get(index);

            return this.pressEmpty(context);
        }

        return super.pressItem(index, context);
    }

    @Override
    protected void applySelectionOnClick(TextureEntry item, int index)
    {
        super.applySelectionOnClick(item, index);

        if (Window.isCtrlPressed() || Window.isShiftPressed())
        {
            return;
        }

        if (item.folder())
        {
            this.pendingFolder = item.link();
        }
        else
        {
            this.browser.picker.onFileClicked(item.link());
        }
    }

    @Override
    protected List<TextureEntry> dragPayload(TextureEntry item)
    {
        return this.selection.contains(item) ? new ArrayList<>(this.selection.getItems()) : Collections.singletonList(item);
    }

    @Override
    protected void release()
    {
        Link folder = this.pendingFolder;
        TextureEntry shifted = this.marqueeEntry;
        boolean dragged = this.drag.isActive();
        boolean clicked = this.marquee.isPressed() && !this.marquee.isActive();

        this.pendingFolder = null;
        this.marqueeEntry = null;

        super.release();

        if (shifted != null && clicked)
        {
            this.selection.range(shifted, this.scope(), this.visible());
            this.fireCallback();
        }

        if (folder != null && !dragged)
        {
            this.browser.navigate(folder);
        }
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        int before = this.cursor;
        boolean handled = super.subKeyPressed(context);

        if (handled && this.cursor != before && this.cursor >= 0 && this.cursor < this.visible().size())
        {
            this.browser.show(this.visible().get(this.cursor));
        }

        return handled;
    }

    @Override
    protected void renderCell(UIContext context, TextureEntry item, int x, int y, int w, int h, CellState state)
    {
        state.selected = item.link().equals(this.browser.getCurrent()) || (item.folder() && this.browser.isCurrentFolder(item.link()));
        state.dropTarget = item.folder() && this.drag.isTarget(item.link());

        TextureCellRenderer.render(context, item, x, y, w, h, state);
    }

    @Override
    protected void renderContent(UIContext context)
    {
        super.renderContent(context);

        if (this.visible().isEmpty())
        {
            FontRenderer font = context.batcher.getFont();
            String label = (this.browser.isSearching() ? UIKeys.TEXTURES_BROWSER_NO_RESULTS : UIKeys.TEXTURE_NO_DATA).get();

            context.batcher.text(label, this.area.mx(font.getWidth(label)), this.area.my() - 4, Colors.GRAY);
        }
    }

    @Override
    protected void renderDragGhost(UIContext context)
    {}
}
