package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;

/**
 * Starter Minecraft skin templates (64x64 Steve, 64x64 Alex slim, 128x128 HD, and Blank 64x64).
 */
public enum SkinTemplates
{
    STEVE_64(64, UIKeys.MODEL_EDITOR_PAINT_TEMPLATE_STEVE),
    ALEX_64(64, UIKeys.MODEL_EDITOR_PAINT_TEMPLATE_ALEX),
    HD_128(128, UIKeys.MODEL_EDITOR_PAINT_TEMPLATE_HD),
    BLANK_64(64, UIKeys.MODEL_EDITOR_PAINT_TEMPLATE_BLANK);

    public final int size;
    public final IKey label;

    SkinTemplates(int size, IKey label)
    {
        this.size = size;
        this.label = label;
    }

    public int[] generate()
    {
        int[] out = new int[this.size * this.size];

        if (this == BLANK_64)
        {
            return out;
        }

        int scale = this.size / 64;
        boolean slim = this == ALEX_64;

        /* Head (8x8x8 at 0,0) */
        fillBox64(out, this.size, scale, 0, 0, 8, 8, 8, 0xFFF2C8A0, 0xFFE3B389);
        /* Hair cap on head top/back/sides */
        fillRect(out, this.size, scale, 8, 0, 8, 8, 0xFF3E2918);
        fillRect(out, this.size, scale, 24, 8, 8, 8, 0xFF3E2918);
        fillRect(out, this.size, scale, 8, 8, 8, 2, 0xFF3E2918);
        /* Eyes */
        fillRect(out, this.size, scale, 9, 11, 2, 1, 0xFFFFFFFF);
        fillRect(out, this.size, scale, 10, 11, 1, 1, 0xFF2B6CB0);
        fillRect(out, this.size, scale, 13, 11, 2, 1, 0xFFFFFFFF);
        fillRect(out, this.size, scale, 13, 11, 1, 1, 0xFF2B6CB0);

        /* Torso (8x12x4 at 16,16) */
        fillBox64(out, this.size, scale, 16, 16, 8, 12, 4, 0xFF3B82A6, 0xFF2E6B8A);

        /* Right Leg (4x12x4 at 0,16) & Left Leg (4x12x4 at 16,48) */
        fillBox64(out, this.size, scale, 0, 16, 4, 12, 4, 0xFF3A497A, 0xFF2B3761);
        fillBox64(out, this.size, scale, 16, 48, 4, 12, 4, 0xFF3A497A, 0xFF2B3761);

        /* Right Arm (4 or 3 wide at 40,16) & Left Arm (4 or 3 wide at 32,48) */
        int armW = slim ? 3 : 4;

        fillBox64(out, this.size, scale, 40, 16, armW, 12, 4, 0xFFF2C8A0, 0xFFE3B389);
        fillBox64(out, this.size, scale, 32, 48, armW, 12, 4, 0xFFF2C8A0, 0xFFE3B389);
        /* Sleeves on upper arm */
        fillBox64(out, this.size, scale, 40, 16, armW, 4, 4, 0xFF3B82A6, 0xFF2E6B8A);
        fillBox64(out, this.size, scale, 32, 48, armW, 4, 4, 0xFF3B82A6, 0xFF2E6B8A);

        return out;
    }

    private static void fillBox64(int[] out, int texSize, int scale, int u, int v, int w, int h, int d, int primary, int shade)
    {
        /* Top & bottom */
        fillRect(out, texSize, scale, u + d, v, w, d, shade);
        fillRect(out, texSize, scale, u + d + w, v, w, d, shade);
        /* Right, front, left, back */
        fillRect(out, texSize, scale, u, v + d, d, h, shade);
        fillRect(out, texSize, scale, u + d, v + d, w, h, primary);
        fillRect(out, texSize, scale, u + d + w, v + d, d, h, shade);
        fillRect(out, texSize, scale, u + d + w + d, v + d, w, h, shade);
    }

    private static void fillRect(int[] out, int texSize, int scale, int x, int y, int w, int h, int argb)
    {
        int sx = x * scale;
        int sy = y * scale;
        int ex = Math.min(texSize, (x + w) * scale);
        int ey = Math.min(texSize, (y + h) * scale);

        for (int py = Math.max(0, sy); py < ey; py++)
        {
            for (int px = Math.max(0, sx); px < ex; px++)
            {
                out[px + py * texSize] = argb;
            }
        }
    }
}
