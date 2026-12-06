package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 2D shelf bin-packer for cubic Box UVs that packs either a single cube into
 * free UV space or the entire model without overlaps, expanding texture power-of-2
 * dimensions when needed.
 */
public final class AutoUVPacker
{
    private static final int MIN_SIZE = 16;
    private static final int MAX_SIZE = 1024;

    private AutoUVPacker()
    {}

    public static void packModel(Model model, int padding)
    {
        if (model == null)
        {
            return;
        }

        List<ModelCube> cubes = new ArrayList<>();

        for (ModelGroup group : model.getOrderedGroups())
        {
            cubes.addAll(group.cubes);
        }

        if (cubes.isEmpty())
        {
            return;
        }

        cubes.sort(Comparator.comparingInt((ModelCube c) -> boxHeight(c)).reversed()
            .thenComparing(Comparator.comparingInt((ModelCube c) -> boxWidth(c)).reversed()));

        int width = nextPow2(Math.max(MIN_SIZE, model.textureWidth));
        int height = nextPow2(Math.max(MIN_SIZE, model.textureHeight));
        List<Placement> placements = null;

        while (width <= MAX_SIZE && height <= MAX_SIZE)
        {
            placements = tryPack(cubes, width, height, Math.max(0, padding));

            if (placements != null)
            {
                break;
            }

            if (width <= height)
            {
                width *= 2;
            }
            else
            {
                height *= 2;
            }
        }

        if (placements == null)
        {
            width = MAX_SIZE;
            height = MAX_SIZE;
            placements = packFallback(cubes, width, Math.max(0, padding));
        }

        model.textureWidth = width;
        model.textureHeight = height;

        for (Placement placement : placements)
        {
            placement.cube.setupBoxUV(new Vector2f(placement.u, placement.v), false);
        }

        model.regenerateQuads();
    }

    public static void packCube(Model model, ModelCube target, int padding)
    {
        if (model == null || target == null)
        {
            return;
        }

        int w = boxWidth(target);
        int h = boxHeight(target);
        int pad = Math.max(0, padding);
        List<Rect> occupied = collectOccupied(model, target);
        int texW = Math.max(MIN_SIZE, model.textureWidth);
        int texH = Math.max(MIN_SIZE, model.textureHeight);
        Vector2f spot = findSpot(occupied, w, h, texW, texH, pad);

        while (spot == null && (texW < MAX_SIZE || texH < MAX_SIZE))
        {
            if (texW <= texH && texW < MAX_SIZE)
            {
                texW = nextPow2(texW + 1);
            }
            else if (texH < MAX_SIZE)
            {
                texH = nextPow2(texH + 1);
            }
            else
            {
                break;
            }

            spot = findSpot(occupied, w, h, texW, texH, pad);
        }

        if (spot == null)
        {
            spot = new Vector2f(0F, 0F);
        }

        model.textureWidth = texW;
        model.textureHeight = texH;
        target.setupBoxUV(spot, false);
        model.regenerateQuads();
    }

    public static int boxWidth(ModelCube cube)
    {
        int w = Math.max(1, (int) Math.ceil(cube.size.x));
        int d = Math.max(1, (int) Math.ceil(cube.size.z));

        return 2 * (w + d);
    }

    public static int boxHeight(ModelCube cube)
    {
        int h = Math.max(1, (int) Math.ceil(cube.size.y));
        int d = Math.max(1, (int) Math.ceil(cube.size.z));

        return d + h;
    }

    private static List<Placement> tryPack(List<ModelCube> cubes, int width, int height, int padding)
    {
        List<Placement> placements = new ArrayList<>(cubes.size());
        int x = 0;
        int y = 0;
        int shelfHeight = 0;

        for (ModelCube cube : cubes)
        {
            int cw = boxWidth(cube);
            int ch = boxHeight(cube);

            if (cw > width)
            {
                return null;
            }

            if (x > 0 && x + cw > width)
            {
                x = 0;
                y += shelfHeight + padding;
                shelfHeight = 0;
            }

            if (y + ch > height)
            {
                return null;
            }

            placements.add(new Placement(cube, x, y));
            x += cw + padding;
            shelfHeight = Math.max(shelfHeight, ch);
        }

        return placements;
    }

    private static List<Placement> packFallback(List<ModelCube> cubes, int width, int padding)
    {
        List<Placement> placements = new ArrayList<>(cubes.size());
        int x = 0;
        int y = 0;
        int shelfHeight = 0;

        for (ModelCube cube : cubes)
        {
            int cw = boxWidth(cube);
            int ch = boxHeight(cube);

            if (x > 0 && x + cw > width)
            {
                x = 0;
                y += shelfHeight + padding;
                shelfHeight = 0;
            }

            placements.add(new Placement(cube, x, y));
            x += cw + padding;
            shelfHeight = Math.max(shelfHeight, ch);
        }

        return placements;
    }

    private static List<Rect> collectOccupied(Model model, ModelCube exclude)
    {
        List<Rect> rects = new ArrayList<>();

        for (ModelGroup group : model.getOrderedGroups())
        {
            for (ModelCube cube : group.cubes)
            {
                if (cube == exclude)
                {
                    continue;
                }

                for (CubeFace face : CubeFace.values())
                {
                    ModelUV uv = cube.getUV(face);

                    if (uv == null)
                    {
                        continue;
                    }

                    int x1 = (int) Math.floor(Math.min(uv.sx(), uv.ex()));
                    int y1 = (int) Math.floor(Math.min(uv.sy(), uv.ey()));
                    int x2 = (int) Math.ceil(Math.max(uv.sx(), uv.ex()));
                    int y2 = (int) Math.ceil(Math.max(uv.sy(), uv.ey()));

                    if (x2 > x1 && y2 > y1)
                    {
                        rects.add(new Rect(x1, y1, x2 - x1, y2 - y1));
                    }
                }
            }
        }

        return rects;
    }

    private static Vector2f findSpot(List<Rect> occupied, int w, int h, int maxW, int maxH, int pad)
    {
        for (int y = 0; y + h <= maxH; y++)
        {
            for (int x = 0; x + w <= maxW; x++)
            {
                Rect candidate = new Rect(x - pad, y - pad, w + pad * 2, h + pad * 2);

                if (!overlapsAny(candidate, occupied))
                {
                    return new Vector2f(x, y);
                }
            }
        }

        return null;
    }

    private static boolean overlapsAny(Rect candidate, List<Rect> occupied)
    {
        for (Rect r : occupied)
        {
            if (candidate.x < r.x + r.w && candidate.x + candidate.w > r.x
                && candidate.y < r.y + r.h && candidate.y + candidate.h > r.y)
            {
                return true;
            }
        }

        return false;
    }

    private static int nextPow2(int value)
    {
        int pow = MIN_SIZE;

        while (pow < value && pow < MAX_SIZE)
        {
            pow *= 2;
        }

        return pow;
    }

    private record Placement(ModelCube cube, int u, int v)
    {}

    private record Rect(int x, int y, int w, int h)
    {}
}
