package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.renderers.EmptyStateRenderer;

import java.util.function.Supplier;

public abstract class UITimelinePanel extends UIElement
{
    protected UIElement target;

    protected boolean timelineVisible = true;
    protected boolean propertiesVisible = true;

    private Supplier<IKey> emptyLabel;

    private UIRenderable emptyState;

    private UIElement emptyStateHost;

    protected abstract UIElement getPropertiesPanel();

    public UIElement getCurrentPropertiesPanel()
    {
        return this.getPropertiesPanel();
    }

    public void setTarget(UIElement target)
    {
        this.target = target;

        this.updateEmptyState();
    }

    public void setEmptyState(Supplier<IKey> label)
    {
        this.emptyLabel = label;

        this.updateEmptyState();
    }

    private void updateEmptyState()
    {
        if (this.emptyStateHost != null && this.emptyStateHost != this.target)
        {
            this.emptyStateHost.remove(this.emptyState);
            this.emptyStateHost = null;
        }

        if (this.emptyLabel == null || this.target == null || this.emptyStateHost == this.target)
        {
            return;
        }

        if (this.emptyState == null)
        {
            this.emptyState = new UIRenderable(this::renderEmptyState);
        }

        this.target.add(this.emptyState);
        this.emptyStateHost = this.target;
    }

    private void renderEmptyState(UIContext context)
    {
        if (!this.propertiesVisible || this.getPropertiesPanel() != null || this.emptyStateHost == null)
        {
            return;
        }

        for (IUIElement child : this.emptyStateHost.getChildren())
        {
            if (child instanceof IDetailsCover cover && cover.isCovering())
            {
                return;
            }
        }

        IKey label = this.emptyLabel.get();

        if (label != null)
        {
            Area area = this.emptyStateHost.area;
            int size = Math.min(area.w, area.h) * 2 / 3;

            context.batcher.clip(area, context);
            SlantedShapes.watermark(context, Icons.FILM, area.x - size / 5, area.my() - size / 2, size, 0.08F);
            context.batcher.unclip(context);
            EmptyStateRenderer.renderHint(context, area, label);
        }
    }

    protected abstract UIElement getTimeline();

    @Override
    public void removeFromParent()
    {
        super.removeFromParent();

        UIElement panel = this.getPropertiesPanel();

        if (panel != null)
        {
            panel.removeFromParent();
        }

        if (this.emptyStateHost != null)
        {
            this.emptyStateHost.remove(this.emptyState);
            this.emptyStateHost = null;
        }
    }

    public void setTimelineVisible(boolean visible)
    {
        this.timelineVisible = visible;

        this.getTimeline().setVisible(visible);
    }

    public void setPropertiesVisible(boolean visible)
    {
        this.propertiesVisible = visible;

        UIElement panel = this.getPropertiesPanel();

        if (panel != null)
        {
            panel.setVisible(visible);
        }
    }

    protected void attachPropertiesPanel(UIElement panel, int width)
    {
        if (this.target == null)
        {
            panel.relative(this).x(1F, -width).w(width).h(1F);
        }
        else
        {
            panel.relative(this.target).x(0).y(0).w(1F).h(1F);
        }

        (this.target == null ? this : this.target).add(panel);
    }
}
