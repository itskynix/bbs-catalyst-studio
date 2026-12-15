package mchorse.bbs_mod.ui.framework.elements.overlay;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.resizers.Flex;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector2i;

import java.util.HashMap;
import java.util.Map;

public class UIOverlay extends UIElement
{
    private static final Map<String, Vector2i> offsets = new HashMap<>();

    private static final Map<String, Vector2i> sizes = new HashMap<>();

    private static final int MAX_WIDTH = 420;
    private static final int MAX_HEIGHT = 340;

    private Integer background;

    private final long animationStart = System.nanoTime();
    private long closeStart;
    private boolean closing;
    private boolean instant;

    public static UIOverlay addOverlay(UIContext context, UIOverlayPanel panel)
    {
        UIOverlay overlay = new UIOverlay();
        int width = panel.getPreferredWidth();

        panel.relative(overlay).xy(0.5F, 0.5F).wh(0.5F, 0.5F).anchor(0.5F).bounds(overlay, 0);

        if (width > 0)
        {
            panel.w(width);
        }
        else
        {
            panel.getFlex().w.max = MAX_WIDTH;
        }

        panel.getFlex().h.max = MAX_HEIGHT;
        panel.sizeless();

        setupPanel(context, overlay, panel);

        return overlay;
    }

    public static UIOverlay addOverlay(UIContext context, UIOverlayPanel panel, float w, float h)
    {
        UIOverlay overlay = new UIOverlay();

        panel.relative(overlay).xy(0.5F, 0.5F).wh(w, h).anchor(0.5F).bounds(overlay, 0);
        setupPanel(context, overlay, panel);

        return overlay;
    }

    public static UIOverlay addOverlay(UIContext context, UIOverlayPanel panel, int w, int h)
    {
        UIOverlay overlay = new UIOverlay();

        panel.relative(overlay).xy(0.5F, 0.5F).wh(w, h).anchor(0.5F).bounds(overlay, 0);
        setupPanel(context, overlay, panel);

        return overlay;
    }

    public static UIOverlay addOverlay(UIContext context, UIOverlayPanel panel, int w, float h)
    {
        UIOverlay overlay = new UIOverlay();

        panel.relative(overlay).xy(0.5F, 0.5F).w(w).h(h).anchor(0.5F).bounds(overlay, 0);
        setupPanel(context, overlay, panel);

        return overlay;
    }

    public static UIOverlay addOverlayLeft(UIContext context, UIOverlayPanel panel, int w)
    {
        return addOverlayLeft(context, panel, w, 10);
    }

    public static UIOverlay addOverlayLeft(UIContext context, UIOverlayPanel panel, int w, int padding)
    {
        UIOverlay overlay = new UIOverlay();

        panel.relative(overlay).x(padding).y(padding).w(w).h(1F, -padding * 2).anchor(0F, 0F).bounds(overlay, 0);
        setupPanel(context, overlay, panel);

        return overlay;
    }

    public static UIOverlay addOverlayRight(UIContext context, UIOverlayPanel panel, int w)
    {
        return addOverlayRight(context, panel, w, 10);
    }

    public static UIOverlay addOverlayRight(UIContext context, UIOverlayPanel panel, int w, int padding)
    {
        UIOverlay overlay = new UIOverlay();

        panel.relative(overlay).x(1F, -padding).y(padding).w(w).h(1F, -padding * 2).anchor(1F, 0F).bounds(overlay, 0);
        setupPanel(context, overlay, panel);

        return overlay;
    }

    public static void setupPanel(UIContext context, UIOverlay overlay, UIOverlayPanel panel)
    {
        if (panel.getParent() instanceof UIOverlay old && old.closing)
        {
            old.finishClosing();
        }

        if (panel.hasParent())
        {
            return;
        }

        panel.setEnabled(true);

        Flex flex = panel.getFlex();
        Vector2i offset = offsets.get(panel.getMemoryKey());

        panel.setInitialOffset(flex.x.offset, flex.y.offset);
        panel.setupResize();

        if (offset != null)
        {
            flex.x.offset = offset.x;
            flex.y.offset = offset.y;
        }

        overlay.full(context.menu.overlay);
        context.menu.overlay.add(overlay);
        overlay.add(panel);
        context.menu.overlay.resize();
        panel.rememberDefaultSize();

        Vector2i size = sizes.get(panel.getMemoryKey());

        if (size != null && panel.isResizable())
        {
            flex.w.max = flex.h.max = 0;
            flex.w.set(0F, Math.max(size.x, panel.getMinWidth()));
            flex.h.set(0F, Math.max(size.y, panel.getMinHeight()));
            context.menu.overlay.resize();
        }
    }

    public static boolean has(UIContext context)
    {
        for (UIOverlayPanel panel : context.menu.getRoot().getChildren(UIOverlayPanel.class))
        {
            if (panel.isModal() && (!(panel.getParent() instanceof UIOverlay overlay) || !overlay.closing))
            {
                return true;
            }
        }

        return false;
    }

    public UIOverlay()
    {
        this.eventPropagataion(EventPropagation.BLOCK).markContainer();
    }

    public UIOverlay background(int background)
    {
        this.background = background;

        return this;
    }

    public UIOverlay noBackground()
    {
        return this.background(0);
    }

    public UIOverlay instant()
    {
        this.instant = true;

        return this;
    }

    public void closeItself()
    {
        if (this.closing)
        {
            return;
        }

        UIUtils.playClick();

        boolean animated = OverlayAnimation.isEnabled() && this.hasParent() && !this.instant;

        if (animated)
        {
            this.closing = true;
            this.closeStart = System.nanoTime();
        }
        else
        {
            this.removeFromParent();
        }

        for (UIOverlayPanel element : this.getChildren(UIOverlayPanel.class))
        {
            if (animated)
            {
                element.setEnabled(false);
            }
            else
            {
                element.removeFromParent();
            }

            element.onClose();

            Vector2i offset = new Vector2i(element.getFlex().x.offset, element.getFlex().y.offset);

            offsets.put(element.getMemoryKey(), offset);

            if (element.wasResized())
            {
                Vector2i size = new Vector2i(element.getFlex().w.offset, element.getFlex().h.offset);

                sizes.put(element.getMemoryKey(), size);
            }
        }
    }

    private void finishClosing()
    {
        this.removeFromParent();

        for (UIOverlayPanel element : this.getChildren(UIOverlayPanel.class))
        {
            element.removeFromParent();
            element.setEnabled(true);
        }
    }

    private UIOverlayPanel getPanel()
    {
        java.util.List<UIOverlayPanel> panels = this.getChildren(UIOverlayPanel.class);

        return panels.isEmpty() ? null : panels.get(0);
    }

    @Override
    protected boolean cantPropagate(EventPropagation propagation, UIContext context)
    {
        UIOverlayPanel panel = this.getPanel();

        if (panel == null || this.closing || panel.isModal())
        {
            return super.cantPropagate(propagation, context);
        }

        return panel.area.isInside(context);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.closing)
        {
            return true;
        }

        UIOverlayPanel panel = this.getPanel();

        if (panel == null || !panel.isModal())
        {
            return super.subMouseClicked(context);
        }

        this.bringToFront();
        panel.flash();
        mchorse.bbs_mod.ui.utils.UIUtils.playCriticalError();

        return true;
    }

    public void bringToFront()
    {
        UIElement parent = this.getParent();

        if (parent == null)
        {
            return;
        }

        java.util.List<IUIElement> siblings = parent.getChildren();

        if (!siblings.isEmpty() && siblings.get(siblings.size() - 1) != this && siblings.remove(this))
        {
            siblings.add(this);
        }
    }

    @Override
    public void render(UIContext context)
    {
        int background = this.background == null ? 0 : this.background;
        boolean animated = OverlayAnimation.isEnabled() && !this.instant;
        double progress = 1D;

        if (animated)
        {
            long now = System.nanoTime();
            long duration = OverlayAnimation.duration();
            long elapsed = this.closing ? now - this.closeStart : now - this.animationStart;

            if (this.closing && elapsed >= duration)
            {
                this.finishClosing();

                return;
            }

            progress = OverlayAnimation.progress(elapsed / (double) duration, this.closing);
        }
        else if (this.closing)
        {
            this.finishClosing();

            return;
        }

        float alpha = (float) Math.min(Math.max(progress, 0D), 1D);

        if (alpha < 1F)
        {
            background = Colors.setA(background, Colors.getA(background) * alpha);
        }

        if (Colors.getA(background) > 0F)
        {
            this.area.render(context.batcher, background);
        }

        if (!animated || (progress >= 1D && !this.closing))
        {
            super.render(context);

            return;
        }

        UIOverlayPanel panel = this.getChildren(UIOverlayPanel.class).isEmpty() ? null : this.getChildren(UIOverlayPanel.class).get(0);
        float scale = (float) OverlayAnimation.scale(progress);
        MatrixStack stack = context.batcher.getContext().getMatrices();
        float px = panel == null ? this.area.mx() : panel.area.mx();
        float py = panel == null ? this.area.my() : panel.area.my();

        context.batcher.flush();
        stack.push();
        stack.translate(px, py, 0F);
        stack.scale(scale, scale, 1F);
        stack.translate(-px, -py, 0F);
        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);

        try
        {
            super.render(context);
            context.batcher.flush();
        }
        finally
        {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            stack.pop();
        }
    }
}