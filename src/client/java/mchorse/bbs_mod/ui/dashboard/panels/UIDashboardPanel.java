package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.ArrayList;
import java.util.List;

public class UIDashboardPanel extends UIElement
{
    public final UIDashboard dashboard;

    private final List<Runnable> opening = new ArrayList<>();
    private final List<Runnable> closing = new ArrayList<>();
    private final List<Runnable> appearing = new ArrayList<>();
    private final List<Runnable> disappearing = new ArrayList<>();

    public UIDashboardPanel(UIDashboard dashboard)
    {
        super();

        this.dashboard = dashboard;
        this.markContainer();
    }

    public boolean needsBackground()
    {
        return true;
    }

    public boolean canToggleVisibility()
    {
        return true;
    }

    public boolean canPause()
    {
        return true;
    }

    public boolean canRefresh()
    {
        return true;
    }

    protected void onOpen(Runnable step)
    {
        this.opening.add(step);
    }

    protected void onClose(Runnable step)
    {
        this.closing.add(step);
    }

    protected void onAppear(Runnable step)
    {
        this.appearing.add(step);
    }

    protected void onDisappear(Runnable step)
    {
        this.disappearing.add(step);
    }

    public final void open()
    {
        this.run(this.opening, false);
    }

    public final void close()
    {
        this.run(this.closing, true);
    }

    public final void appear()
    {
        this.run(this.appearing, false);
    }

    public final void disappear()
    {
        this.run(this.disappearing, true);
    }

    private void run(List<Runnable> steps, boolean childFirst)
    {
        if (childFirst)
        {
            for (int i = steps.size() - 1; i >= 0; i--)
            {
                steps.get(i).run();
            }
        }
        else
        {
            for (Runnable step : steps)
            {
                step.run();
            }
        }
    }

    public void update()
    {}

    public void startRenderFrame(float tickDelta)
    {}

    public void renderInWorld(WorldRenderContext context)
    {}

    public void renderPanelBackground(UIContext context)
    {}
}
