package mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;

public class HorizonBackdrop implements BackdropStyle
{
    private static final float HORIZON = 0.6F;
    private static final float CURSOR_SHIFT = 0.12F;

    private static final int RAYS = 24;
    private static final float RAY_SPREAD = 360F;
    private static final int ROWS = 16;
    private static final float ROW_DEPTH = 260F;
    private static final float ROLL_SPEED = 0.35F;

    private static final float FILM_TOP = 22F;
    private static final float FILM_HEIGHT = 18F;
    private static final float FILM_HOLE = 10F;
    private static final float FILM_PITCH = 64F;
    private static final float FILM_SPEED = 30F;

    private static final int STARS = 40;

    @Override
    public void render(UIContext context, BackdropCanvas canvas, BackdropFrame frame)
    {
        float w = frame.width;
        float h = frame.height;
        float t = frame.time;
        float hy = h * HORIZON;
        float vx = w / 2F - (frame.cursorX - w / 2F) * CURSOR_SHIFT * frame.presence;
        int accent = frame.accent;

        canvas.begin(context, false);
        canvas.rect(0, 0, w, hy, Colors.A100 | Colors.mulRGB(frame.base, 0.45F), Colors.A100 | Colors.lerp(frame.base, Colors.WHITE, 0.04F));
        canvas.rect(0, hy, w, h, Colors.A100 | Colors.mulRGB(frame.base, 0.4F));

        for (int s = 0; s < STARS; s++)
        {
            float twinkle = 0.3F + 0.7F * Math.abs((float) Math.sin(t * (0.5F + BackdropCanvas.hash(s, 3)) + s));
            float x = BackdropCanvas.hash(s, 1) * w;
            float y = BackdropCanvas.hash(s, 2) * hy;

            canvas.rect(x, y, x + 1F, y + 1F, BackdropCanvas.argb(0xFFFFFF, twinkle * 0.35F));
        }

        canvas.end();

        canvas.begin(context, true);
        canvas.glow(vx, hy, 520F, 94F, accent, 0.45F);
        canvas.glow(vx, hy, 160F, 160F, canvas.turnHue(accent, 30F), 0.25F);

        for (int i = -RAYS; i <= RAYS; i++)
        {
            float alpha = 0.22F * (1F - Math.abs(i) / (float) (RAYS + 2));

            canvas.line(vx + i * 4F, hy, vx + i * RAY_SPREAD, h + 200F, 1F, BackdropCanvas.argb(accent, alpha));
        }

        float roll = BackdropCanvas.wrap(t * ROLL_SPEED, 1F);

        for (int k = 0; k < ROWS; k++)
        {
            float y = hy + ROW_DEPTH / (k + 1F - roll);

            if (y > h || y < hy)
            {
                continue;
            }

            float alpha = Math.min(0.35F, 0.05F + (y - hy) / (h - hy) * 0.35F);

            canvas.rect(0, y, w, y + 1F, BackdropCanvas.argb(accent, alpha));
        }

        canvas.rect(0, hy, w, hy + 1F, BackdropCanvas.argb(accent, 0.7F));
        canvas.end();

        canvas.begin(context, false);
        int shade = Colors.mulRGB(frame.base, 0.4F);

        canvas.rect(0, hy + 1F, w, hy + 61F, BackdropCanvas.argb(shade, 0.7F), BackdropCanvas.argb(shade, 0F));
        canvas.rect(0, FILM_TOP, w, FILM_TOP + FILM_HEIGHT, BackdropCanvas.argb(0xFFFFFF, 0.05F));

        float shift = BackdropCanvas.wrap(t * FILM_SPEED, FILM_PITCH);
        float holeY = FILM_TOP + (FILM_HEIGHT - FILM_HOLE) / 2F;

        for (int f = -1; f < w / FILM_PITCH + 1; f++)
        {
            float x = f * FILM_PITCH + shift + 6F;

            canvas.rect(x, holeY, x + FILM_HOLE, holeY + FILM_HOLE, BackdropCanvas.argb(0x000000, 0.55F));
        }

        canvas.end();
    }
}
