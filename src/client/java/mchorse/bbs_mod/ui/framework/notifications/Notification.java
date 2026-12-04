package mchorse.bbs_mod.ui.framework.notifications;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;

public class Notification
{
    public static final int TOTAL_LENGTH = 80;

    public static final int KIND_CUSTOM = 0;
    public static final int KIND_INFO = 1;
    public static final int KIND_SUCCESS = 2;
    public static final int KIND_ERROR = 3;

    public IKey message;
    public int background;
    public int color;
    public final int kind;

    public int tick;

    public int age;

    long lastUpdate = System.nanoTime();

    public Notification(IKey message, int background, int color)
    {
        this.message = message;
        this.background = background | Colors.A100;
        this.color = color| Colors.A100;
        this.kind = kindOf(background);

        this.tick = TOTAL_LENGTH;
    }

    private static int kindOf(int background)
    {
        int rgb = background & Colors.RGB;

        if (rgb == (Colors.RED & Colors.RGB))
        {
            return KIND_ERROR;
        }

        if (rgb == (Colors.mulRGB(Colors.GREEN, 0.75F) & Colors.RGB))
        {
            return KIND_SUCCESS;
        }

        if (rgb == (Colors.BLUE & Colors.RGB))
        {
            return KIND_INFO;
        }

        return KIND_CUSTOM;
    }

    public boolean isExpired()
    {
        return this.tick <= 0;
    }

    public float getFactor(float transition)
    {
        float envelope = Lerps.envelope(this.tick - transition, 0F, 20F, 70F, 80F);

        return Interpolations.QUAD_INOUT.interpolate(0F, 1F, envelope);
    }

    public float remaining(long now)
    {
        float partial = Math.min(1F, (now - this.lastUpdate) / 50_000_000F);

        return Math.max(0F, Math.min(1F, (this.tick - partial) / TOTAL_LENGTH));
    }

    public void update()
    {
        this.tick -= 1;
        this.age += 1;
        this.lastUpdate = System.nanoTime();
    }
}
