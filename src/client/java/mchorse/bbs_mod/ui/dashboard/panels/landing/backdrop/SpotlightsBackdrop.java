package mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;

public class SpotlightsBackdrop implements BackdropStyle
{
    private static final float[][] BEAMS = {
        {0.18F, 0.26F, 17F, -20F},
        {0.50F, 0.20F, 23F, 30F},
        {0.82F, 0.26F, 19F, 40F},
    };

    private static final float ORIGIN_Y = -30F;
    private static final float SWEEP = 0.28F;
    private static final float CURSOR_LEAN = 0.35F;
    private static final float NOZZLE = 6F;

    private static final int DUST = 140;
    private static final int DUST_COLOR = 0xFFF0E1;

    private final float[] angles = new float[BEAMS.length];
    private final float[] originX = new float[BEAMS.length];

    @Override
    public void render(UIContext context, BackdropCanvas canvas, BackdropFrame frame)
    {
        float w = frame.width;
        float h = frame.height;
        float t = frame.time;

        canvas.begin(context, false);
        canvas.rect(0, 0, w, h, Colors.A100 | Colors.mulRGB(frame.base, 0.5F), Colors.A100 | Colors.mulRGB(frame.base, 0.92F));
        canvas.end();

        canvas.begin(context, true);

        for (int i = 0; i < BEAMS.length; i++)
        {
            float[] beam = BEAMS[i];
            float ox = beam[0] * w;
            float sweep = (float) Math.sin(t / beam[2] * Math.PI * 2 + i * 2) * SWEEP;
            float rest = (0.5F - beam[0]) * 0.9F + sweep;
            float aim = (float) Math.atan2(frame.cursorX - ox, frame.cursorY - ORIGIN_Y);
            float angle = rest + (aim - rest) * CURSOR_LEAN * frame.presence;

            this.angles[i] = angle;
            this.originX[i] = ox;
            this.renderBeam(canvas, frame, ox, angle, beam[1] / 2F, canvas.turnHue(frame.accent, beam[3]));
        }

        this.renderDust(canvas, frame);
        canvas.end();

        canvas.begin(context, false);
        int fog = Colors.mulRGB(frame.base, 0.45F);

        canvas.rect(0, h * 0.7F, w, h, BackdropCanvas.argb(fog, 0F), BackdropCanvas.argb(fog, 0.6F));
        canvas.end();
    }

    private void renderBeam(BackdropCanvas canvas, BackdropFrame frame, float ox, float angle, float half, int color)
    {
        float h = frame.height;
        float length = h * 1.25F;
        float dx = (float) Math.sin(angle);
        float dy = (float) Math.cos(angle);
        float px = dy;
        float py = -dx;
        float wide = length * (float) Math.tan(half);
        float split = 0.6F;

        float mx = ox + dx * length * split;
        float my = ORIGIN_Y + dy * length * split;
        float mw = NOZZLE + (wide - NOZZLE) * split;
        float tx = ox + dx * length;
        float ty = ORIGIN_Y + dy * length;

        int c0 = BackdropCanvas.argb(color, 0.30F);
        int c1 = BackdropCanvas.argb(color, 0.08F);
        int c2 = BackdropCanvas.argb(color, 0F);

        canvas.quad(ox - px * NOZZLE, ORIGIN_Y - py * NOZZLE, c0, ox + px * NOZZLE, ORIGIN_Y + py * NOZZLE, c0, mx + px * mw, my + py * mw, c1, mx - px * mw, my - py * mw, c1);
        canvas.quad(mx - px * mw, my - py * mw, c1, mx + px * mw, my + py * mw, c1, tx + px * wide, ty + py * wide, c2, tx - px * wide, ty - py * wide, c2);

        float floorX = ox + dx * (h + 30F) / Math.max(dy, 0.3F);

        canvas.glow(floorX, h - 14F, 150F, 33F, color, 0.22F);
        canvas.glow(ox, 0F, 60F, 60F, color, 0.5F);
    }

    private void renderDust(BackdropCanvas canvas, BackdropFrame frame)
    {
        float w = frame.width;
        float h = frame.height;
        float t = frame.time;

        for (int s = 0; s < DUST; s++)
        {
            float x = BackdropCanvas.wrap(BackdropCanvas.hash(s, 1) * w + (float) Math.sin(t * 0.2F + s) * 20F + t * (2F + 4F * BackdropCanvas.hash(s, 2)), w);
            float y = BackdropCanvas.wrap(BackdropCanvas.hash(s, 3) * h + t * (3F + 5F * BackdropCanvas.hash(s, 4)), h);
            float lit = 0.04F;

            for (int i = 0; i < BEAMS.length; i++)
            {
                float half = BEAMS[i][1] / 2F;
                float off = Math.abs((float) Math.atan2(x - this.originX[i], y - ORIGIN_Y) - this.angles[i]);

                if (off < half)
                {
                    lit = Math.max(lit, (1F - off / half) * 0.8F);
                }
            }

            float alpha = lit * (0.5F + 0.5F * (float) Math.sin(t * 2F + s));
            float size = BackdropCanvas.hash(s, 5) < 0.25F ? 2F : 1F;

            if (alpha > 0.01F)
            {
                canvas.rect(x, y, x + size, y + size, BackdropCanvas.argb(DUST_COLOR, alpha));
            }
        }
    }
}
