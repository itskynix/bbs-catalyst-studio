package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

public class UIDanceLock extends UIElement
{
    private final UIDancePanel panel;
    private final long born = System.nanoTime();

    public UIDanceLock(UIDancePanel panel, Runnable cancel)
    {
        this.panel = panel;

        UIButton button = new UIButton(L10n.lang("bbs.ui.video_dance.cancel"), (b) -> cancel.run());

        button.relative(this).x(1F, -232).y(1F, -28).wh(150, 20);
        this.add(button);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        return this.area.isInside(context) && !this.panel.isOverViewport(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        return this.area.isInside(context) && !this.panel.isOverViewport(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        return context.getKeyCode() != GLFW.GLFW_KEY_ESCAPE;
    }

    @Override
    public void render(UIContext context)
    {
        int side = UIDancePanel.SIDE + 4;

        context.batcher.box(this.area.x, this.area.y, this.area.x + side, this.area.ey(), 0xB004080D);
        context.batcher.box(this.area.x + side, this.area.ey() - 141, this.area.ex(), this.area.ey(), 0x9004080D);

        double time = (System.nanoTime() - this.born) / 1.0E9D;
        float x = this.area.x + side + 16F;
        float y = this.area.ey() - 18F;
        int accent = BBSSettings.primaryColor(Colors.A100);
        int pink = 0xFFFF3D81;
        double cycle = (time % 1.5D) / 1.5D;
        float sweep = (float) (40D + 200D * (0.5D - 0.5D * Math.cos(cycle * Math.PI * 2D)));
        float spin = (float) (time * 240D);
        DanceDraw draw = DanceDraw.begin(context);

        draw.arc(x, y, 8F, 10.5F, 0F, 360F, 0xFF152536, 0xFF152536);
        draw.arc(x, y, 8F, 10.5F, spin, sweep, accent, pink);
        draw.end();

        int percent = (int) (this.panel.progress() * 100F);
        float barX = x + 22F;
        float barW = Math.max(20F, this.area.ex() - 240F - barX);

        context.batcher.textShadow(this.panel.phase().get() + "  " + percent + "%", barX, y - 14F, Colors.WHITE);
        context.batcher.textShadow(L10n.lang("bbs.ui.video_dance.locked").get(), barX, y - 3F, 0xFF7F8D9D);
        context.batcher.box(barX, y + 9F, barX + barW, y + 12F, Colors.A50);
        context.batcher.box(barX, y + 9F, barX + barW * Math.min(1F, this.panel.progress()), y + 12F, accent);

        super.render(context);
    }
}
