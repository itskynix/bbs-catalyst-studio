package mchorse.bbs_mod.ui.framework.notifications;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop.BackdropCanvas;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.windows.FrutigerAero;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.UITheme;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.Collections;
import java.util.List;

public class NotificationIsland
{
    private static final float DROP = 8F;
    private static final float TOP = 6F;
    private static final float DRIP_TIME = 0.32F;
    private static final float RISE_TIME = 0.22F;
    private static final float FEATHER = 0.75F;
    private static final int CORNER_SEGMENTS = 8;
    private static final int NECK_SEGMENTS = 14;
    private static final int RING_SEGMENTS = 28;

    private static final int PAD = 7;
    private static final int ICON = 14;
    private static final int GAP = 6;
    private static final int RING = 11;
    private static final int LINE_GAP = 3;
    private static final int MAX_TEXT = 240;

    private static final int SUCCESS = 0x4fd16a;
    private static final int ERROR = 0xff5a5a;
    private static final int INFO = 0x4c9dff;

    private enum Phase
    {
        HIDDEN, DRIP, OPEN, SHRINK, RISE
    }

    private final BackdropCanvas canvas = new BackdropCanvas();
    private final Spring width = new Spring();
    private final Spring height = new Spring();

    private final float[] px = new float[CORNER_SEGMENTS * 4 + 4];
    private final float[] py = new float[CORNER_SEGMENTS * 4 + 4];
    private final float[] nx = new float[CORNER_SEGMENTS * 4 + 4];
    private final float[] ny = new float[CORNER_SEGMENTS * 4 + 4];

    private Phase phase = Phase.HIDDEN;
    private float time;
    private long last;
    private float content;

    private Notification shown;
    private String text;
    private int textLimit;
    private List<String> lines = Collections.emptyList();
    private int textWidth;
    private float targetW;
    private float targetH;

    public void render(UIContext context, Notification head)
    {
        long now = System.nanoTime();
        float dt = this.last == 0L ? 0F : Math.min(0.05F, (now - this.last) / 1_000_000_000F);

        this.last = now;

        if (this.phase == Phase.HIDDEN && head == null)
        {
            this.shown = null;
            this.last = 0L;

            return;
        }

        FontRenderer font = context.batcher.getFont();

        this.advance(dt, head, font, context.menu.width);

        if (this.phase == Phase.HIDDEN)
        {
            return;
        }

        Look look = Look.current();
        float cx = context.menu.width / 2F;
        int accent = this.accent();

        this.canvas.begin(context, false);

        if (this.phase == Phase.DRIP)
        {
            float t = this.time / DRIP_TIME;

            this.drip(cx, look, t, dripCurve(t));
        }
        else if (this.phase == Phase.RISE)
        {
            float t = 1F - this.time / RISE_TIME;

            this.drip(cx, look, t, t * t);
        }
        else
        {
            this.island(cx, look, accent);
        }

        if (this.content > 0.02F)
        {
            this.icons(cx, look, accent, now);
        }

        this.canvas.end();

        if (this.content > 0.04F)
        {
            this.text(context, cx, look, font);
        }
    }


    private void advance(float dt, Notification head, FontRenderer font, int screenW)
    {
        switch (this.phase)
        {
            case HIDDEN ->
            {
                this.show(head, font, screenW);
                this.width.set(DROP * 2F);
                this.height.set(DROP * 2F);
                this.content = 0F;
                this.phase = Phase.DRIP;
                this.time = 0F;
            }
            case DRIP ->
            {
                this.time += dt;

                if (this.time >= DRIP_TIME)
                {
                    this.phase = head == null ? Phase.SHRINK : Phase.OPEN;
                }
            }
            case OPEN ->
            {
                if (head == null)
                {
                    this.phase = Phase.SHRINK;

                    break;
                }

                if (head != this.shown)
                {
                    this.content = Math.max(0F, this.content - dt * 12F);

                    if (this.content > 0F)
                    {
                        this.width.step(dt);
                        this.height.step(dt);

                        break;
                    }

                    this.show(head, font, screenW);
                }
                else
                {
                    this.layout(font, screenW);
                }

                this.width.target = this.targetW;
                this.height.target = this.targetH;
                this.width.step(dt);
                this.height.step(dt);

                if (Math.abs(this.width.x - this.targetW) < this.targetW * 0.2F && Math.abs(this.height.x - this.targetH) < 4F)
                {
                    this.content = Math.min(1F, this.content + dt * 7F);
                }
            }
            case SHRINK ->
            {
                if (head != null)
                {
                    this.phase = Phase.OPEN;

                    break;
                }

                this.content = Math.max(0F, this.content - dt * 10F);

                if (this.content <= 0F)
                {
                    this.width.target = DROP * 2F;
                    this.height.target = DROP * 2F;
                }

                this.width.step(dt);
                this.height.step(dt);

                if (this.content <= 0F && this.width.x <= DROP * 2F + 1F && this.height.x <= DROP * 2F + 1F)
                {
                    this.phase = Phase.RISE;
                    this.time = 0F;
                }
            }
            case RISE ->
            {
                this.time += dt;

                if (this.time >= RISE_TIME)
                {
                    this.phase = Phase.HIDDEN;
                    this.shown = null;
                }
            }
        }
    }

    private void show(Notification notification, FontRenderer font, int screenW)
    {
        this.shown = notification;
        this.text = null;
        this.layout(font, screenW);
    }

    private void layout(FontRenderer font, int screenW)
    {
        String message = this.shown.message.get();
        int limit = Math.max(60, Math.min(MAX_TEXT, screenW - 80));

        if (message.equals(this.text) && limit == this.textLimit)
        {
            return;
        }

        this.text = message;
        this.textLimit = limit;
        this.lines = font.wrap(message, limit);
        this.textWidth = 0;

        for (String line : this.lines)
        {
            this.textWidth = Math.max(this.textWidth, font.getWidth(line));
        }

        int lineH = font.getHeight() + LINE_GAP;

        this.targetW = Math.max(70, PAD + ICON + GAP + this.textWidth + GAP + 2 + RING + PAD);
        this.targetH = Math.max(22, this.lines.size() * lineH - LINE_GAP + 13);
    }

    private int accent()
    {
        if (this.shown == null)
        {
            return INFO;
        }

        return switch (this.shown.kind)
        {
            case Notification.KIND_SUCCESS -> SUCCESS;
            case Notification.KIND_ERROR -> ERROR;
            case Notification.KIND_INFO -> INFO;
            default -> this.shown.background & Colors.RGB;
        };
    }


    private void drip(float cx, Look look, float p, float fall)
    {
        p = Math.max(0F, Math.min(1F, p));

        float radius = DROP * lerp(0.5F, 1F, smooth(0F, 0.5F, p));
        float cy = lerp(-radius * 0.4F, TOP + DROP, fall);
        float base = DROP * 1.7F * (1F - smooth(0.55F, 1F, p));
        float pinch = radius * 0.85F * (1F - smooth(0.2F, 0.75F, p));

        if (cy > 0F && base > 0.2F)
        {
            this.neck(cx, cy, base, pinch, radius, look.fill);
        }

        this.rounded(cx - radius, cy - radius, cx + radius, cy + radius, radius);
        this.fillShape(cx, cy, look.fill);
    }

    private void island(float cx, Look look, int accent)
    {
        float w = Math.max(DROP * 2F, this.width.x);
        float h = Math.max(DROP * 2F, this.height.x);
        float open = Math.max(0F, Math.min(1F, (w - DROP * 2F) / Math.max(1F, this.targetW - DROP * 2F)));
        float r = Math.min(Math.min(w, h) / 2F, lerp(h / 2F, look.radius, open));
        float x1 = cx - w / 2F;
        float y1 = TOP;

        this.rounded(x1, y1, x1 + w, y1 + h, r);

        if (look.glow > 0F)
        {
            this.band(accent, look.glow * open, 0F, 7F, 0F);
        }

        this.fillShape(cx, y1 + h / 2F, look.fill);

        if (look.rim != 0)
        {
            this.band(look.rim, Colors.getA(look.rim), -1F, 0F, Colors.getA(look.rim));
        }
        else
        {
            this.band(accent, 0.38F * open, -1F, 0F, 0.38F * open);
        }
    }

    private void icons(float cx, Look look, int accent, long now)
    {
        float w = this.width.x;
        float h = this.height.x;
        float x1 = cx - w / 2F;
        float cy = TOP + h / 2F;
        float a = this.content;
        float ix = x1 + PAD + ICON / 2F;
        float ir = ICON / 2F;

        this.rounded(ix - ir, cy - ir, ix + ir, cy + ir, ir);
        this.fillShape(ix, cy, BackdropCanvas.argb(accent, a));

        int glyph = BackdropCanvas.argb(look.glyph, a);
        int kind = this.shown == null ? Notification.KIND_INFO : this.shown.kind;

        if (kind == Notification.KIND_SUCCESS)
        {
            this.canvas.line(ix - 3.4F, cy + 0.2F, ix - 0.9F, cy + 2.7F, 1.7F, glyph);
            this.canvas.line(ix - 1.5F, cy + 2.7F, ix + 3.5F, cy - 2.6F, 1.7F, glyph);
        }
        else if (kind == Notification.KIND_ERROR)
        {
            this.canvas.line(ix - 2.6F, cy - 2.6F, ix + 2.6F, cy + 2.6F, 1.7F, glyph);
            this.canvas.line(ix + 2.6F, cy - 2.6F, ix - 2.6F, cy + 2.6F, 1.7F, glyph);
        }
        else
        {
            this.canvas.rect(ix - 0.85F, cy - 3.6F, ix + 0.85F, cy - 1.9F, glyph);
            this.canvas.rect(ix - 0.85F, cy - 0.7F, ix + 0.85F, cy + 3.6F, glyph);
        }

        if (this.shown != null)
        {
            float rx = x1 + w - PAD - RING / 2F;

            this.arc(rx, cy, 4.5F, 1.5F, 1F, BackdropCanvas.argb(look.ink, 0.16F * a));
            this.arc(rx, cy, 4.5F, 1.5F, this.shown.remaining(now), BackdropCanvas.argb(accent, a));
        }
    }

    private void text(UIContext context, float cx, Look look, FontRenderer font)
    {
        int alpha = Math.round(this.content * 255F);

        if (alpha < 10 || this.lines.isEmpty())
        {
            return;
        }

        int color = this.shown != null && (this.shown.color & Colors.RGB) != (Colors.WHITE & Colors.RGB) ? this.shown.color : look.ink;
        int lineH = font.getHeight() + LINE_GAP;
        int x = Math.round(cx - this.width.x / 2F + PAD + ICON + GAP);
        int y = Math.round(TOP + this.height.x / 2F - (this.lines.size() * lineH - LINE_GAP) / 2F);

        color = (alpha << 24) | (color & Colors.RGB);

        for (String line : this.lines)
        {
            context.batcher.text(line, x, y, color, look.shadow);

            y += lineH;
        }
    }


    private int points;

    private void rounded(float x1, float y1, float x2, float y2, float r)
    {
        r = Math.max(0F, Math.min(r, Math.min(x2 - x1, y2 - y1) / 2F));

        float[] cxs = {x1 + r, x2 - r, x2 - r, x1 + r};
        float[] cys = {y1 + r, y1 + r, y2 - r, y2 - r};
        int n = 0;

        for (int corner = 0; corner < 4; corner++)
        {
            double start = Math.PI + corner * Math.PI / 2D;

            for (int i = 0; i <= CORNER_SEGMENTS; i++)
            {
                double angle = start + i / (double) CORNER_SEGMENTS * Math.PI / 2D;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);

                if (n >= this.px.length)
                {
                    break;
                }

                this.px[n] = cxs[corner] + cos * r;
                this.py[n] = cys[corner] + sin * r;
                this.nx[n] = cos;
                this.ny[n] = sin;
                n++;
            }
        }

        this.points = n;
    }

    private void fillShape(float cx, float cy, int color)
    {
        int clear = color & Colors.RGB;

        for (int i = 0; i < this.points; i++)
        {
            int j = (i + 1) % this.points;

            this.canvas.tri(cx, cy, color, this.px[i], this.py[i], color, this.px[j], this.py[j], color);
            this.canvas.quad(
                this.px[i], this.py[i], color,
                this.px[j], this.py[j], color,
                this.px[j] + this.nx[j] * FEATHER, this.py[j] + this.ny[j] * FEATHER, clear,
                this.px[i] + this.nx[i] * FEATHER, this.py[i] + this.ny[i] * FEATHER, clear
            );
        }
    }

    private void band(int rgb, float alpha, float inner, float outer, float outerAlpha)
    {
        if (alpha <= 0.004F && outerAlpha <= 0.004F)
        {
            return;
        }

        int in = BackdropCanvas.argb(rgb, alpha);
        int out = BackdropCanvas.argb(rgb, outerAlpha);

        for (int i = 0; i < this.points; i++)
        {
            int j = (i + 1) % this.points;

            this.canvas.quad(
                this.px[i] + this.nx[i] * inner, this.py[i] + this.ny[i] * inner, in,
                this.px[j] + this.nx[j] * inner, this.py[j] + this.ny[j] * inner, in,
                this.px[j] + this.nx[j] * outer, this.py[j] + this.ny[j] * outer, out,
                this.px[i] + this.nx[i] * outer, this.py[i] + this.ny[i] * outer, out
            );
        }
    }

    private void neck(float cx, float cy, float base, float pinch, float radius, int color)
    {
        int clear = color & Colors.RGB;
        float prevY = 0F;
        float prevW = base;

        for (int i = 1; i <= NECK_SEGMENTS; i++)
        {
            float s = i / (float) NECK_SEGMENTS;
            float y = cy * s;
            float w = (1F - s) * (1F - s) * base + 2F * s * (1F - s) * pinch + s * s * radius;

            this.canvas.quad(cx - prevW, prevY, color, cx + prevW, prevY, color, cx + w, y, color, cx - w, y, color);
            this.canvas.quad(cx + prevW, prevY, color, cx + prevW + FEATHER, prevY, clear, cx + w + FEATHER, y, clear, cx + w, y, color);
            this.canvas.quad(cx - prevW - FEATHER, prevY, clear, cx - prevW, prevY, color, cx - w, y, color, cx - w - FEATHER, y, clear);

            prevY = y;
            prevW = w;
        }
    }

    private void arc(float cx, float cy, float radius, float thickness, float fraction, int color)
    {
        int segments = (int) Math.ceil(RING_SEGMENTS * fraction);

        if (segments <= 0)
        {
            return;
        }

        float inner = radius - thickness / 2F;
        float outer = radius + thickness / 2F;
        double step = Math.PI * 2D * fraction / segments;

        for (int i = 0; i < segments; i++)
        {
            double a1 = -Math.PI / 2D + i * step;
            double a2 = a1 + step;
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            float c2 = (float) Math.cos(a2);
            float s2 = (float) Math.sin(a2);

            this.canvas.quad(
                cx + c1 * inner, cy + s1 * inner, color,
                cx + c2 * inner, cy + s2 * inner, color,
                cx + c2 * outer, cy + s2 * outer, color,
                cx + c1 * outer, cy + s1 * outer, color
            );
        }
    }


    private static float lerp(float a, float b, float t)
    {
        return a + (b - a) * t;
    }

    private static float smooth(float from, float to, float x)
    {
        float t = Math.max(0F, Math.min(1F, (x - from) / (to - from)));

        return t * t * (3F - 2F * t);
    }

    private static float dripCurve(float t)
    {
        t = Math.max(0F, Math.min(1F, t));

        float c1 = 1.4F;
        float c3 = c1 + 1F;
        float u = t - 1F;

        return 1F + c3 * u * u * u + c1 * u * u;
    }

    private static class Spring
    {
        private static final float STIFFNESS = 320F;
        private static final float DAMPING = 2F * (float) Math.sqrt(STIFFNESS) * 0.68F;
        private static final float STEP = 1F / 240F;

        public float x;
        public float v;
        public float target;

        public void set(float value)
        {
            this.x = this.target = value;
            this.v = 0F;
        }

        public void step(float dt)
        {
            int steps = Math.max(1, (int) Math.ceil(dt / STEP));
            float h = dt / steps;

            for (int i = 0; i < steps; i++)
            {
                float a = STIFFNESS * (this.target - this.x) - DAMPING * this.v;

                this.v += a * h;
                this.x += this.v * h;
            }
        }
    }

    private static class Look
    {
        public int fill;
        public int rim;
        public int ink;
        public int glyph;
        public float radius;
        public float glow;
        public boolean shadow;

        private static final Look LOOK = new Look();

        public static Look current()
        {
            Look look = LOOK;

            look.rim = 0;
            look.ink = 0xffffff;
            look.glyph = 0x0b0b0d;
            look.radius = 14F;
            look.glow = 0.26F;
            look.shadow = false;

            if (MinecraftTheme.on())
            {
                look.fill = 0xff100010;
                look.rim = 0xff3a10a8;
                look.radius = 0F;
                look.glow = 0F;
                look.shadow = true;
            }
            else if (BBSSettings.frutigerAero())
            {
                look.fill = 0xfff4faff;
                look.rim = Colors.setA(FrutigerAero.RIM, 0.55F);
                look.ink = FrutigerAero.INK;
                look.glyph = 0xffffff;
                look.glow = 0.2F;
            }
            else if (BBSSettings.lightSurfaces())
            {
                look.fill = 0xfff5f6f8;
                look.ink = 0x16181d;
                look.glyph = 0xffffff;
                look.glow = 0.16F;
            }
            else if (UITheme.classic())
            {
                look.fill = 0xff181818;
                look.rim = 0xff333333;
                look.radius = 3F;
                look.glow = 0.14F;
            }
            else if (UITheme.flat())
            {
                look.fill = 0xff151922;
                look.rim = 0xff2a3140;
            }
            else
            {
                look.fill = 0xff0a0a0c;
            }

            return look;
        }
    }
}
