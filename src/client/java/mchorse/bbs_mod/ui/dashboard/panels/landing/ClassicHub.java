package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIHubCreateButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

public final class ClassicHub
{
    public static final int ROW = 20;

    private static final int CREATE_W = 160;
    private static final int SCOPE_W = 112;

    private ClassicHub()
    {}

    public static void backdrop(UIContext context, Area a, Class<? extends UIDashboardPanel> panel)
    {
        FontRenderer font = context.batcher.getFont();
        String title = UICentralHubScreen.nameOf(panel).get();

        context.batcher.box(a.x, a.y, a.ex(), a.ey(), ClassicTheme.BODY);
        ClassicTheme.header(context.batcher, a, ROW);
        context.batcher.text(title, a.x + 6, a.y + (ROW - font.getHeight()) / 2, Colors.WHITE, true);
    }

    public static void layout(UIElement card, UIElement sidebar, UILabel recentTitle, UIElement searchContainer, UITextbox searchBox, UIHubCreateButton createBtn, UIElement projectsPanel, UIElement scope, UIScrollView cardsScroll, UIIcon openFolder, UIIcon refresh)
    {
        sidebar.setVisible(false);
        recentTitle.setVisible(false);

        searchContainer.relative(card).x(4).y(24).w(1F, -(CREATE_W + SCOPE_W + 20)).h(ROW);
        searchBox.relative(searchContainer).x(4).y(0).w(1F, -8).h(1F);
        createBtn.relative(card).x(1F, -(CREATE_W + 4)).y(24).w(CREATE_W).h(ROW);
        projectsPanel.relative(card).x(4).y(24).w(1F, -(CREATE_W + 16)).h(1F, -28);
        scope.relative(projectsPanel).x(1F, -SCOPE_W).y(0).wh(SCOPE_W, ROW);
        cardsScroll.relative(projectsPanel).x(0).y(24).w(1F).h(1F, -24);
        openFolder.relative(card).x(1F, -44).y(0).wh(ROW, ROW);
        refresh.relative(card).x(1F, -22).y(0).wh(ROW, ROW);
    }

    public static void card(Batcher2D b, Area a, boolean hovered)
    {
        b.box(a.x, a.y, a.ex(), a.ey(), ClassicTheme.BLACK);
        b.outline(a.x, a.y, a.ex(), a.ey(), hovered ? ClassicTheme.accent() : ClassicTheme.LINE);
    }

    public static void row(UIContext context, Area a, boolean hovered, Texture thumb, Icon fallback, String name, String meta)
    {
        FontRenderer font = context.batcher.getFont();
        int thumbH = a.h - 2;
        int thumbW = thumbH * 16 / 9;
        int py = a.y + 1;
        int px = a.x + 4;

        ClassicTheme.row(context.batcher, a.x, a.y, a.w, a.h, false, hovered, false);
        context.batcher.box(px, py, px + thumbW, py + thumbH, 0xff111111);

        if (thumb != null)
        {
            context.batcher.texturedBox(thumb, Colors.WHITE, px, py, thumbW, thumbH, 0, 0, thumb.width, thumb.height, thumb.width, thumb.height);
        }
        else if (fallback != null)
        {
            context.batcher.icon(fallback, 0xff666666, px + thumbW / 2, py + thumbH / 2, 0.5F, 0.5F);
        }

        int metaW = font.getWidth(meta);
        int textX = px + thumbW + 6;
        String label = font.limitToWidth(name, a.w - (textX - a.x) - metaW - 16);

        context.batcher.text(label, textX, a.my(font.getHeight()), hovered ? 0xffffffa0 : Colors.WHITE, true);

        if (!meta.isEmpty())
        {
            context.batcher.text(meta, a.ex() - metaW - 12, a.my(font.getHeight()), 0xff888888, false);
        }
    }
}
