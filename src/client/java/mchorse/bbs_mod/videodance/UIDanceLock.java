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

        button.relative(this).x(0.5F, -40).y(0.5F, 66).wh(80, 18);
        this.add(button);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        return this.area.isInside(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        return this.area.isInside(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        return context.getKeyCode() != GLFW.GLFW_KEY_ESCAPE;
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xD004080D);

        double time = (System.nanoTime() - this.born) / 1.0E9D;
        float x = this.area.mx();
        float y = this.area.my() - 16F;
        int accent = BBSSettings.primaryColor(Colors.A100);
        int faded = accent & 0x88FFFFFF;
        int pink = 0xFFFF3D81;
        double cycle = (time % 1.5D) / 1.5D;
        float sweep = (float) (14D + 250D * (0.5D - 0.5D * Math.cos(cycle * Math.PI * 2D)));
        float spin = (float) (time * 210D + Math.floor(time / 1.5D) * 80D + cycle * cycle * 280D);
        DanceDraw draw = DanceDraw.begin(context);

        draw.arc(x, y, 30F, 34F, 0F, 360F, 0xFF152536, 0xFF152536);
        draw.arc(x, y, 30F, 34F, spin, sweep, accent, pink);
        draw.circle(x + (float) Math.cos(Math.toRadians(spin)) * 32F, y + (float) Math.sin(Math.toRadians(spin)) * 32F, 2F, accent);
        draw.circle(x + (float) Math.cos(Math.toRadians(spin + sweep)) * 32F, y + (float) Math.sin(Math.toRadians(spin + sweep)) * 32F, 2F, pink);

        for (int i = 0; i < 5; i++)
        {
            draw.arc(x, y, 24F, 25.5F, (float) (-time * 150D % 360D) + i * 72F, 42F, faded, faded);
        }

        int[] dots = {pink, accent, 0xFFFFB02E};

        for (int i = 0; i < dots.length; i++)
        {
            double angle = Math.toRadians(time * 100D + i * 120D);
            float radius = 41F + (float) Math.sin(time * 4D + i * 2D) * 2F;

            draw.circle(x + (float) Math.cos(angle) * radius, y + (float) Math.sin(angle) * radius, 2.6F - i * 0.5F, dots[i]);
        }

        draw.end();

        this.centred(context, (int) (this.panel.progress() * 100F) + "%", x, y - 4F, Colors.WHITE);
        this.centred(context, this.panel.phase().get(), x, y + 50F, Colors.WHITE);
        this.centred(context, L10n.lang("bbs.ui.video_dance.locked").get(), x, y + 62F, 0xFF7F8D9D);

        super.render(context);
    }

    private void centred(UIContext context, String text, float x, float y, int color)
    {
        context.batcher.textShadow(text, x - context.batcher.getFont().getWidth(text) / 2F, y, color);
    }
}
