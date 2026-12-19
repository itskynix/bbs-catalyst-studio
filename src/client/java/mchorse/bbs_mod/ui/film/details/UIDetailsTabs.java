package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.tooltips.ITooltip;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

public class UIDetailsTabs extends UIElement
{
    private static final int ICON_ONLY = 0;
    private static final int ICON_AND_TITLE = 1;
    private static final int TITLE_ONLY = 2;

    private static final int SLANT = 7;
    private static final int ICON = 16;
    private static final int SCROLL_STEP = 24;

    private final List<IKey> titles = new ArrayList<>();
    private final List<Icon> icons = new ArrayList<>();
    private final IntConsumer callback;

    private ValueInt styleValue;
    private int fixedStyle = -1;
    private int current;
    private float scroll;
    private int target;
    private int hovered = -1;
    private boolean reveal;
    private boolean snap;

    public UIDetailsTabs(IntConsumer callback)
    {
        this.callback = callback;

        this.context(this::fillMenu);
    }

    public UIDetailsTabs style(int style)
    {
        this.fixedStyle = style;

        return this;
    }

    public UIDetailsTabs style(ValueInt style)
    {
        this.styleValue = style;

        return this;
    }

    private int style()
    {
        if (this.fixedStyle >= 0)
        {
            return this.fixedStyle;
        }

        return (this.styleValue == null ? BBSSettings.detailsTabStyle : this.styleValue).get();
    }

    public void setCurrent(int index)
    {
        int clamped = Math.max(0, Math.min(index, this.titles.size() - 1));

        if (clamped != this.current)
        {
            this.current = clamped;
            this.reveal = true;
        }
    }

    public int preferredWidth(FontRenderer font)
    {
        int style = this.style();
        int total = 0;

        for (int i = 0; i < this.titles.size(); i++)
        {
            int width = SLANT * 2;

            if (style != TITLE_ONLY)
            {
                width += ICON;
            }

            if (style != ICON_ONLY)
            {
                width += font.getWidth(this.titles.get(i).get()) + (style == ICON_AND_TITLE ? 3 : 0);
            }

            total += width;
        }

        return total;
    }

    public void addTab(IKey title, Icon icon)
    {
        this.titles.add(title);
        this.icons.add(icon);
    }

    public void clear()
    {
        this.titles.clear();
        this.icons.clear();
        this.current = 0;
        this.scroll = 0F;
        this.target = 0;
        this.snap = true;
        this.hovered = -1;
        this.tooltip((ITooltip) null);
    }

    public int getCurrent()
    {
        return this.current;
    }

    public void select(int index)
    {
        this.current = Math.max(0, Math.min(index, this.titles.size() - 1));
        this.reveal = true;
        this.callback.accept(this.current);
    }

    private void fillMenu(ContextMenuManager menu)
    {
        if (this.fixedStyle >= 0)
        {
            return;
        }

        this.addStyle(menu, ICON_ONLY, Icons.IMAGE, "icon_only");
        this.addStyle(menu, ICON_AND_TITLE, Icons.PROPERTIES, "both");
        this.addStyle(menu, TITLE_ONLY, Icons.FONT, "title_only");
    }

    private void addStyle(ContextMenuManager menu, int style, Icon icon, String key)
    {
        menu.action(icon, L10n.lang("bbs.ui.film.character.tabs." + key), this.style() == style, () ->
        {
            (this.styleValue == null ? BBSSettings.detailsTabStyle : this.styleValue).set(style);

            this.reveal = true;
        });
    }

    private int[] layout()
    {
        FontRenderer font = this.getContext().batcher.getFont();
        int count = this.titles.size();
        int style = this.style();
        int[] widths = new int[count];
        int total = 0;
        int widest = 0;

        for (int i = 0; i < count; i++)
        {
            int width = SLANT * 2;

            if (style != TITLE_ONLY)
            {
                width += ICON;
            }

            if (style != ICON_ONLY)
            {
                width += font.getWidth(this.titles.get(i).get()) + (style == ICON_AND_TITLE ? 3 : 0);
            }

            widths[i] = width;
            total += width;
            widest = Math.max(widest, width);
        }

        int[] edges = new int[count + 1];
        boolean equal = widest * count <= this.area.w;
        int extra = Math.max(0, this.area.w - total);

        for (int i = 0; i < count; i++)
        {
            if (equal)
            {
                edges[i + 1] = this.area.w * (i + 1) / count;
            }
            else
            {
                edges[i + 1] = edges[i] + widths[i] + extra * (i + 1) / count - extra * i / count;
            }
        }

        return edges;
    }

    private int slant(int row)
    {
        return Math.round(SLANT * row / (float) (this.area.h - 1));
    }

    private boolean isThemed()
    {
        return NostalgiaTheme.on() || MinecraftTheme.on() || ClassicTheme.on();
    }

    private int getTabAt(int mouseX, int mouseY, int[] edges)
    {
        int count = this.titles.size();
        int x = mouseX - this.area.x + Math.round(this.scroll);
        int shift = this.isThemed() ? 0 : SLANT - this.slant(mouseY - this.area.y);

        for (int i = 0; i < count - 1; i++)
        {
            if (x < edges[i + 1] - shift)
            {
                return i;
            }
        }

        return count - 1;
    }

    private void clampScroll(int[] edges)
    {
        this.target = Math.max(0, Math.min(this.target, edges[edges.length - 1] - this.area.w));
    }

    private void moveScroll()
    {
        float smoothing = BBSSettings.getScrollSmoothingIntensity();

        if (smoothing > 0F && !this.snap)
        {
            float delta = MinecraftClient.getInstance()./*$ gfd*/getRenderTickCounter().getLastFrameDuration()/**/;

            this.scroll = Lerps.lerp(this.scroll, this.target, Math.min(1F, delta / (2.5F * smoothing)));
        }
        else
        {
            this.scroll = this.target;
        }

        this.snap = false;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.area.isInside(context))
        {
            this.select(this.getTabAt(context.mouseX, context.mouseY, this.layout()));

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context))
        {
            int[] edges = this.layout();

            if (edges[edges.length - 1] > this.area.w)
            {
                this.target -= (int) Math.signum(context.mouseWheel) * SCROLL_STEP;
                this.clampScroll(edges);

                return true;
            }
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public void render(UIContext context)
    {
        int[] edges = this.layout();
        int count = this.titles.size();

        if (this.reveal)
        {
            this.target = Math.max(Math.min(this.target, edges[this.current]), edges[this.current + 1] - this.area.w);
            this.reveal = false;
        }

        this.clampScroll(edges);
        this.moveScroll();
        this.updateTooltip(context, edges);

        context.batcher.clip(this.area, context);

        for (int i = 0; i < count; i++)
        {
            int left = this.area.x - Math.round(this.scroll);

            this.renderTab(context, i, left + edges[i], left + edges[i + 1]);
        }

        context.batcher.unclip(context);
        context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), Colors.A100 | BBSSettings.primaryColor.get());

        super.render(context);
    }

    private void updateTooltip(UIContext context, int[] edges)
    {
        int index = -1;

        if (this.style() == ICON_ONLY && this.area.isInside(context))
        {
            index = this.getTabAt(context.mouseX, context.mouseY, edges);
        }

        if (index != this.hovered)
        {
            this.hovered = index;

            if (index < 0)
            {
                this.tooltip((ITooltip) null);
            }
            else
            {
                this.tooltip(this.titles.get(index));
            }
        }
    }

    private void renderTab(UIContext context, int index, int x1, int x2)
    {
        FontRenderer font = context.batcher.getFont();
        boolean first = index == 0;
        boolean last = index == this.titles.size() - 1;
        boolean active = index == this.current;
        int style = this.style();
        boolean themed = this.isThemed();
        int start = first || themed ? x1 : x1 - SLANT / 2;
        int end = last || themed ? x2 : x2 - SLANT / 2;

        this.renderTabBackground(context, x1, x2, first, last, active);
        String title = style == ICON_ONLY ? "" : this.titles.get(index).get();
        int iconWidth = style == TITLE_ONLY ? 0 : ICON;
        int gap = style == ICON_AND_TITLE ? 3 : 0;
        int titleWidth = style == ICON_ONLY ? 0 : font.getWidth(title);
        int x = start + (end - start - iconWidth - gap - titleWidth) / 2;
        int ink = active ? Colors.WHITE : Colors.LIGHTEST_GRAY;

        if (themed)
        {
            Batcher2D.keepWhite++;
        }

        if (style != TITLE_ONLY)
        {
            context.batcher.icon(this.icons.get(index), ink, x, this.area.y + (this.area.h - 1 - ICON) / 2);
        }

        if (style != ICON_ONLY)
        {
            context.batcher.textShadow(title, x + iconWidth + gap, this.area.y + (this.area.h - font.getHeight()) / 2F, ink);
        }

        if (themed)
        {
            Batcher2D.keepWhite--;
        }
    }

    private void renderTabBackground(UIContext context, int x1, int x2, boolean first, boolean last, boolean active)
    {
        if (this.isThemed())
        {
            Area tab = new Area(x1 + 1, this.area.y, x2 - x1 - 1, this.area.h - 1);
            boolean hover = this.area.isInside(context) && tab.isInside(context);

            if (ClassicTheme.on())
            {
                ClassicTheme.tab(context.batcher, tab, active, hover);
            }
            else if (NostalgiaTheme.on())
            {
                NostalgiaTheme.tab(context.batcher, tab, active, hover);
            }
            else
            {
                MinecraftTheme.tab(context.batcher, tab, active, hover);
            }

            return;
        }

        int color = Colors.setA(BBSSettings.primaryColor.get(), active ? 0.85F : 0.18F);

        for (int row = 0; row < this.area.h - 1; row++)
        {
            int shift = SLANT - this.slant(row);
            int left = first ? x1 : x1 - shift + 1;
            int right = last ? x2 : x2 - shift;

            context.batcher.box(left, this.area.y + row, right, this.area.y + row + 1, color);
        }
    }
}
