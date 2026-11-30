package mchorse.bbs_mod.ui.dashboard.panels.bar;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.IUITabs;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;

public class UIPanelTopBar extends UIElement
{
    public static final int HEIGHT = UIDataTabs.TABS_HEIGHT_PX;

    public final UIPanelActionBar actions;

    private UIDataTabs tabs;

    public UIPanelTopBar()
    {
        this.actions = new UIPanelActionBar();
        this.actions.relative(this).x(1F).h(HEIGHT).anchorX(1F);

        this.add(new UIRenderable(this::renderBackground), this.actions);
    }

    public UIDataTabs enableTabs(IUITabs host)
    {
        if (this.tabs == null)
        {
            this.tabs = new UIDataTabs(host);
            this.tabs.relative(this).h(HEIGHT);

            this.addBefore(this.actions, this.tabs);
        }

        return this.tabs;
    }

    @Override
    protected void afterResizeApplied()
    {
        int width = this.actions.getContentWidth();

        this.actions.w(width);

        if (this.tabs != null)
        {
            this.tabs.w(1F, -width);
        }

        super.afterResizeApplied();
    }

    private void renderBackground(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
    }
}
