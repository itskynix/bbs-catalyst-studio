package mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;

public class AuroraBackdrop implements BackdropStyle
{
    private static final float[][] RIBBONS = {
        {0.34F, 0F, 1.0F, 70F},
        {0.48F, 50F, 0.8F, 55F},
        {0.62F, -40F, 0.6F, 45F},
    };

    private static final float STEP = 4F;
    private static final float CURSOR_REACH = 140F;
    private static final float CURSOR_LIFT = 30F;
    private static final int STARS = 110;

    private float[] baseline = new float[0];
    private float[] heights = new float[0];
    private float[] brightness = new float[0];

    @Override
    public void render(UIContext context, BackdropCanvas canvas, BackdropFrame frame)
    {
        float w = frame.width;
        float h = frame.height;
        float t = frame.time;

        canvas.begin(context, false);
        canvas.rect(0, 0, w, h, Colors.A100 | Colors.mulRGB(frame.base, 0.42F), Colors.A100 | Colors.mulRGB(frame.base, 0.88F));

        for (int s = 0; s < STARS; s++)
        {
            float twinkle = 0.3F + 0.7F * Math.abs((float) Math.sin(t * (0.4F + BackdropCanvas.hash(s, 3)) + s));
            float x = BackdropCanvas.hash(s, 1) * w;
            float y = BackdropCanvas.hash(s, 2) * h;

            canvas.rect(x, y, x + 1F, y + 1F, BackdropCanvas.argb(0xFFFFFF, twinkle * 0.5F));
        }

        canvas.end();

        int columns = (int) Math.ceil(w / STEP) + 1;

        if (this.baseline.length < columns)
        {
            this.baseline = new float[columns];
            this.heights = new float[columns];
            this.brightness = new float[columns];
        }

        canvas.begin(context, true);

        for (int r = 0; r < RIBBONS.length; r++)
        {
            this.renderRibbon(canvas, frame, r, columns);
        }

        canvas.end();

        canvas.begin(context, false);
        int floor = Colors.mulRGB(frame.base, 0.4F);

        canvas.rect(0, h * 0.8F, w, h, BackdropCanvas.argb(floor, 0F), BackdropCanvas.argb(floor, 0.85F));
        canvas.end();
    }

    private void renderRibbon(BackdropCanvas canvas, BackdropFrame frame, int r, int columns)
    {
        float[] ribbon = RIBBONS[r];
        float w = frame.width;
        float t = frame.time;
        int color = canvas.turnHue(frame.accent, ribbon[1]);
        int highlight = canvas.turnHue(frame.accent, ribbon[1] + 25F);

        for (int i = 0; i < columns; i++)
        {
            float x = i * STEP;
            float u = x / w;
            float wave = (float) (Math.sin(u * 5.1F + t * 0.21F * ribbon[2] + r) * 34F + Math.sin(u * 11.7F - t * 0.37F + r * 2) * 14F + Math.sin(u * 23F + t * 0.9F) * 4F);
            float reach = (x - frame.cursorX) / CURSOR_REACH;
            float lift = (float) Math.exp(-reach * reach) * CURSOR_LIFT * frame.presence;

            this.baseline[i] = ribbon[0] * frame.height + wave - lift;
            this.heights[i] = ribbon[3] + 40F * (0.5F + 0.5F * (float) Math.sin(u * 7F + t * 0.5F + r));
            this.brightness[i] = 0.5F + 0.5F * (float) Math.sin(u * 17F + t * 0.7F + r * 3);
        }

        for (int i = 0; i < columns - 1; i++)
        {
            float x1 = i * STEP;
            float x2 = x1 + STEP;

            this.band(canvas, x1, x2, i, 0F, 0.7F, highlight, 0F, 0F, color, 0.10F, 0.03F);
            this.band(canvas, x1, x2, i, 0.7F, 0.95F, color, 0.10F, 0.03F, highlight, 0.22F, 0.05F);
            this.band(canvas, x1, x2, i, 0.95F, 1F, highlight, 0.22F, 0.05F, highlight, 0F, 0F);
        }
    }

    private void band(BackdropCanvas canvas, float x1, float x2, int i, float from, float to, int fromColor, float fromScale, float fromBase, int toColor, float toScale, float toBase)
    {
        float top1 = this.stop(i, from);
        float top2 = this.stop(i + 1, from);
        float bottom1 = this.stop(i, to);
        float bottom2 = this.stop(i + 1, to);

        int a1 = BackdropCanvas.argb(fromColor, fromScale * this.brightness[i] + fromBase);
        int a2 = BackdropCanvas.argb(fromColor, fromScale * this.brightness[i + 1] + fromBase);
        int b1 = BackdropCanvas.argb(toColor, toScale * this.brightness[i] + toBase);
        int b2 = BackdropCanvas.argb(toColor, toScale * this.brightness[i + 1] + toBase);

        canvas.quad(x1, top1, a1, x2, top2, a2, x2, bottom2, b2, x1, bottom1, b1);
    }

    private float stop(int i, float position)
    {
        float top = this.baseline[i] - this.heights[i];
        float bottom = this.baseline[i] + 10F;

        return top + (bottom - top) * position;
    }
}
