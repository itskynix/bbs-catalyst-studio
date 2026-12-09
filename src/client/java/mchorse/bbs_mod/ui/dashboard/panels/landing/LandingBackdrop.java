package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.AuroraBackdrop;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.BackdropCanvas;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.BackdropFrame;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.BackdropStyle;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.HorizonBackdrop;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.SpotlightsBackdrop;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;

public class LandingBackdrop
{
    private static final float FOLLOW_RATE = 4F;

    private final BackdropStyle[] styles = {
        new SpotlightsBackdrop(),
        new AuroraBackdrop(),
        new HorizonBackdrop(),
    };

    private final BackdropCanvas canvas = new BackdropCanvas();
    private final BackdropFrame frame = new BackdropFrame();

    private float cursorX = -1F;
    private float cursorY;
    private float presence;
    private float lastTime;

    public void render(UIContext context, Area area)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.backdrop(context.batcher, area.x, area.y, area.ex(), area.ey());

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.dirt(context.batcher, area.x, area.y, area.ex(), area.ey(), 0.25F);

            return;
        }

        if (area.w <= 0 || area.h <= 0)
        {
            return;
        }

        float time = context.getTickTransition() / 20F;
        float scale = area.h / BackdropFrame.HEIGHT;

        this.followCursor(context, area, time);

        this.frame.width = area.w / scale;
        this.frame.time = time;
        this.frame.accent = BBSSettings.primaryColor.get() & Colors.RGB;
        this.frame.base = BBSSettings.baseSurface() & Colors.RGB;
        this.frame.cursorX = (this.cursorX - area.x) / scale;
        this.frame.cursorY = (this.cursorY - area.y) / scale;
        this.frame.presence = this.presence;

        int index = Math.max(0, Math.min(this.styles.length - 1, BBSSettings.hubBackdrop()));
        MatrixStack stack = context.batcher.getContext().getMatrices();

        context.batcher.clip(area, context);
        stack.push();
        stack.translate(area.x, area.y, 0F);
        stack.scale(scale, scale, 1F);

        try
        {
            this.styles[index].render(context, this.canvas, this.frame);
        }
        finally
        {
            this.canvas.end();
            stack.pop();
            context.batcher.unclip(context);
        }
    }

    private void followCursor(UIContext context, Area area, float time)
    {
        float delta = Math.max(0F, Math.min(0.1F, time - this.lastTime));
        float ease = 1F - (float) Math.exp(-delta * FOLLOW_RATE);
        boolean inside = area.isInside(context.mouseX, context.mouseY);

        this.lastTime = time;

        if (this.cursorX < 0F)
        {
            this.cursorX = area.mx();
            this.cursorY = area.my();
        }

        if (inside)
        {
            this.cursorX += (context.mouseX - this.cursorX) * ease;
            this.cursorY += (context.mouseY - this.cursorY) * ease;
        }

        this.presence += ((inside ? 1F : 0F) - this.presence) * ease;
    }
}
