package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.cells.CellPainter;
import mchorse.bbs_mod.ui.utils.cells.CellState;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

public class TextureCellRenderer
{
    public static final int NAME_THRESHOLD = 80;

    public static final float READ_ONLY_ALPHA = 0.4F;

    private static final int PADDING = 3;

    public static boolean hasName(TextureEntry entry, int w)
    {
        return entry.folder() || w >= NAME_THRESHOLD;
    }

    public static boolean showsWholeName(UIContext context, TextureEntry entry, int w)
    {
        return hasName(entry, w) && CellPainter.captionFits(context, entry.caption(), w);
    }

    public static void render(UIContext context, TextureEntry entry, int x, int y, int w, int h, CellState state)
    {
        context.batcher.clip(x, y, w, h, context);


        float alpha = isReadOnly(entry) ? READ_ONLY_ALPHA : 1F;

        CellPainter.marks(context, x, y, w, h, state);

        if (entry.folder())
        {
            renderFolder(context, entry, x, y, w, h, state);
        }
        else
        {
            renderTexture(context, entry, x, y, w, h, state);
        }

        CellPainter.dim(context, x, y, w, h, state);

        if (entry.folder() || hasName(entry, w))
        {
            CellPainter.caption(context, entry.caption(), x, y, w, h, state.hover || state.selected, alpha);
        }

        renderMarks(context, entry, x, y);

        CellPainter.bar(context, x, y, w, h, state);

        context.batcher.unclip(context);
    }

    private static void renderMarks(UIContext context, TextureEntry entry, int x, int y)
    {
        if (TexturePins.isPinned(entry.link()))
        {
            context.batcher.icon(Icons.BOOKMARK, Colors.LIGHTER_GRAY, x + 2, y + 2);
        }
    }

    public static boolean isReadOnly(TextureEntry entry)
    {
        return entry.folder() ? TextureFiles.isReadOnly(entry.link()) : !TextureFiles.canModify(entry.link());
    }

    private static void renderFolder(UIContext context, TextureEntry entry, int x, int y, int w, int h, CellState state)
    {
        int room = h - CellPainter.CAPTION_HEIGHT;
        int size = Math.max(16, Math.min(w / 2, room - 8));
        int cy = y + room / 2;

        context.batcher.scaledIcon(Icons.FOLDER, state.hover ? Colors.LIGHTEST_GRAY : Colors.WHITE, x + (w - size) / 2, cy - size / 2, size);
    }

    private static void renderTexture(UIContext context, TextureEntry entry, int x, int y, int w, int h, CellState state)
    {
        Batcher2D batcher = context.batcher;
        Texture texture = BBSModClient.getTextures().getTexture(entry.link());
        int px = x + PADDING;
        int py = y + PADDING;
        int pw = w - PADDING * 2;
        int ph = h - PADDING * 2 - (hasName(entry, w) ? CellPainter.CAPTION_HEIGHT - PADDING : 0);

        if (texture == null || texture == BBSModClient.getTextures().getError())
        {
            batcher.icon(Icons.IMAGE, Colors.GRAY, x + w / 2, py + ph / 2, 0.5F, 0.5F);
        }
        else
        {
            int tw = Math.max(1, texture.width);
            int th = Math.max(1, texture.height);
            float scale = Math.min(pw / (float) tw, ph / (float) th);
            int fw = Math.max(1, Math.round(tw * scale));
            int fh = Math.max(1, Math.round(th * scale));
            int fx = px + (pw - fw) / 2;
            int fy = py + (ph - fh) / 2;

            batcher.iconArea(Icons.CHECKBOARD, fx, fy, fw, fh);
            batcher.fullTexturedBox(texture, fx, fy, fw, fh);
        }

    }
}
