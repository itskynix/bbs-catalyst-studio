package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import mchorse.bbs_mod.physics.collision.CollisionThickness;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class CollisionPixels
{
    private static final float SHEET = CollisionShapes.PLATE_THICKNESS;

    private static final float[] SHEET_OUTWARD = {1F, 1F, -1F};

    private static final int MAX_SAMPLES = 8;

    private CollisionPixels()
    {}

    public static List<CollisionShapes.SubShape> of(Model model, String bone, Vector3f scale, TextureAlpha alpha, CollisionThickness thickness, float plate)
    {
        return of(model.getGroup(bone), scale, alpha, thickness, plate);
    }

    public static List<CollisionShapes.SubShape> of(ModelGroup group, Vector3f scale, TextureAlpha alpha, CollisionThickness thickness, float plate)
    {
        if (group == null || group.cubes.isEmpty())
        {
            return Collections.emptyList();
        }

        List<CollisionShapes.SubShape> shapes = new ArrayList<>();
        Vector3f pivot = group.initial.translate;

        for (ModelCube cube : group.cubes)
        {
            platesOfCube(cube, pivot, scale, alpha, thickness == null ? CollisionThickness.OUTWARD : thickness, plate / CollisionShapes.PIXELS * 0.5F, shapes);
        }

        return shapes;
    }

    public static boolean isSheet(Model model, String bone)
    {
        ModelGroup group = model.getGroup(bone);

        if (group == null || group.cubes.isEmpty())
        {
            return false;
        }

        for (ModelCube cube : group.cubes)
        {
            float grow = 2F * cube.inflate;
            float thinnest = Math.min(Math.abs(cube.size.x) + grow, Math.min(Math.abs(cube.size.y) + grow, Math.abs(cube.size.z) + grow));

            if (thinnest > 1F)
            {
                return false;
            }
        }

        return true;
    }

    private record Mask(int cols, int rows, boolean[] cells)
    {
        Mask union(Mask other)
        {
            if (other == null || other.cols != this.cols || other.rows != this.rows)
            {
                return this;
            }

            boolean[] cells = this.cells.clone();

            for (int i = 0; i < cells.length; i++)
            {
                cells[i] |= other.cells[i];
            }

            return new Mask(this.cols, this.rows, cells);
        }
    }

    private static void platesOfCube(ModelCube cube, Vector3f bonePivot, Vector3f scale, TextureAlpha alpha, CollisionThickness thickness, float half, List<CollisionShapes.SubShape> out)
    {
        if (cube.quads.isEmpty())
        {
            out.add(CollisionShapes.ofCube(cube, bonePivot, scale));

            return;
        }

        float grow = cube.inflate;
        float[] a = {
            (cube.origin.x - grow) / CollisionShapes.PIXELS,
            (cube.origin.y - grow) / CollisionShapes.PIXELS,
            (cube.origin.z - grow) / CollisionShapes.PIXELS};
        float[] b = {
            (cube.origin.x + cube.size.x + grow) / CollisionShapes.PIXELS,
            (cube.origin.y + cube.size.y + grow) / CollisionShapes.PIXELS,
            (cube.origin.z + cube.size.z + grow) / CollisionShapes.PIXELS};
        float[] min = new float[3];
        float[] max = new float[3];

        for (int i = 0; i < 3; i++)
        {
            min[i] = Math.min(a[i], b[i]);
            max[i] = Math.max(a[i], b[i]);
        }

        Mask[] masks = new Mask[6];

        for (ModelQuad quad : cube.quads)
        {
            int axis = normalAxis(quad);

            if (axis < 0)
            {
                continue;
            }

            int side = axis * 2 + (quad.normal.get(axis) > 0F ? 1 : 0);

            masks[side] = maskOf(quad, axis, min, max, alpha);
        }

        for (int axis = 0; axis < 3; axis++)
        {
            Mask near = masks[axis * 2];
            Mask far = masks[axis * 2 + 1];

            float off = thickness == CollisionThickness.CENTERED ? 0F : 1F;

            if (max[axis] - min[axis] < SHEET)
            {
                Mask sheet = near == null ? far : near.union(far);
                float side = thickness == CollisionThickness.INWARD ? -SHEET_OUTWARD[axis] : SHEET_OUTWARD[axis];
                float at = (min[axis] + max[axis]) * 0.5F + side * off * half;

                emit(sheet, axis, at, -side * off, half, min, max, cube, bonePivot, scale, out);
            }
            else
            {
                float side = thickness == CollisionThickness.INWARD ? -1F : 1F;

                emit(near, axis, min[axis] - side * off * half, side * off, half, min, max, cube, bonePivot, scale, out);
                emit(far, axis, max[axis] + side * off * half, -side * off, half, min, max, cube, bonePivot, scale, out);
            }
        }
    }

    private static int normalAxis(ModelQuad quad)
    {
        Vector3f n = quad.normal;

        if (Math.abs(n.x) > 0.5F) return 0;
        if (Math.abs(n.y) > 0.5F) return 1;
        if (Math.abs(n.z) > 0.5F) return 2;

        return -1;
    }

    private static Mask maskOf(ModelQuad quad, int axis, float[] min, float[] max, TextureAlpha alpha)
    {
        int u = axis == 0 ? 1 : 0;
        int v = axis == 2 ? 1 : 2;
        float extentU = max[u] - min[u];
        float extentV = max[v] - min[v];

        if (extentU < SHEET || extentV < SHEET)
        {
            return null;
        }

        int cols = Math.max(1, Math.round(extentU * CollisionShapes.PIXELS));
        int rows = Math.max(1, Math.round(extentV * CollisionShapes.PIXELS));
        boolean[] cells = new boolean[cols * rows];

        if (alpha == null)
        {
            Arrays.fill(cells, true);

            return new Mask(cols, rows, cells);
        }

        Vector2f uv00 = cornerUv(quad, u, v, min[u], min[v]);
        Vector2f uv10 = cornerUv(quad, u, v, max[u], min[v]);
        Vector2f uv01 = cornerUv(quad, u, v, min[u], max[v]);

        if (uv00 == null || uv10 == null || uv01 == null)
        {
            Arrays.fill(cells, true);

            return new Mask(cols, rows, cells);
        }

        float duX = uv10.x - uv00.x;
        float duY = uv10.y - uv00.y;
        float dvX = uv01.x - uv00.x;
        float dvY = uv01.y - uv00.y;

        float texelsU = (float) Math.hypot(duX * alpha.width, duY * alpha.height) / cols;
        float texelsV = (float) Math.hypot(dvX * alpha.width, dvY * alpha.height) / rows;
        int samplesU = Math.min(MAX_SAMPLES, Math.max(1, (int) Math.ceil(texelsU)));
        int samplesV = Math.min(MAX_SAMPLES, Math.max(1, (int) Math.ceil(texelsV)));
        int total = samplesU * samplesV;

        for (int j = 0; j < rows; j++)
        {
            for (int i = 0; i < cols; i++)
            {
                int painted = 0;

                for (int sj = 0; sj < samplesV; sj++)
                {
                    float t = (j + (sj + 0.5F) / samplesV) / rows;

                    for (int si = 0; si < samplesU; si++)
                    {
                        float s = (i + (si + 0.5F) / samplesU) / cols;
                        float tu = uv00.x + s * duX + t * dvX;
                        float tv = uv00.y + s * duY + t * dvY;

                        if (alpha.isPainted((int) Math.floor(tu * alpha.width), (int) Math.floor(tv * alpha.height)))
                        {
                            painted++;
                        }
                    }
                }

                cells[i + j * cols] = painted * 2 >= total;
            }
        }

        return new Mask(cols, rows, cells);
    }

    private static Vector2f cornerUv(ModelQuad quad, int u, int v, float cu, float cv)
    {
        ModelVertex best = null;
        float bestDistance = Float.MAX_VALUE;

        for (ModelVertex vertex : quad.vertices)
        {
            float du = vertex.vertex.get(u) - cu;
            float dv = vertex.vertex.get(v) - cv;
            float distance = du * du + dv * dv;

            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = vertex;
            }
        }

        return best == null ? null : best.uv;
    }

    private static void emit(Mask mask, int axis, float at, float surface, float halfThickness, float[] min, float[] max, ModelCube cube, Vector3f bonePivot, Vector3f scale, List<CollisionShapes.SubShape> out)
    {
        if (mask == null)
        {
            return;
        }

        int u = axis == 0 ? 1 : 0;
        int v = axis == 2 ? 1 : 2;
        int cols = mask.cols;
        int rows = mask.rows;
        boolean[] cells = mask.cells;
        boolean[] claimed = new boolean[cells.length];
        float stepU = (max[u] - min[u]) / cols;
        float stepV = (max[v] - min[v]) / rows;

        for (int j = 0; j < rows; j++)
        {
            for (int i = 0; i < cols; i++)
            {
                if (!cells[i + j * cols] || claimed[i + j * cols])
                {
                    continue;
                }

                int width = 1;

                while (i + width < cols && cells[i + width + j * cols] && !claimed[i + width + j * cols])
                {
                    width++;
                }

                int height = 1;

                rows:
                while (j + height < rows)
                {
                    for (int k = 0; k < width; k++)
                    {
                        int index = i + k + (j + height) * cols;

                        if (!cells[index] || claimed[index])
                        {
                            break rows;
                        }
                    }

                    height++;
                }

                for (int jj = 0; jj < height; jj++)
                {
                    for (int ii = 0; ii < width; ii++)
                    {
                        claimed[i + ii + (j + jj) * cols] = true;
                    }
                }

                float[] center = new float[3];
                float[] half = new float[3];

                center[u] = min[u] + (i + width * 0.5F) * stepU;
                center[v] = min[v] + (j + height * 0.5F) * stepV;
                center[axis] = at;
                half[u] = width * stepU * 0.5F;
                half[v] = height * stepV * 0.5F;
                half[axis] = halfThickness;

                out.add(plate(center, half, axis, surface, cube, bonePivot, scale));
            }
        }
    }

    private static CollisionShapes.SubShape plate(float[] center, float[] half, int axis, float surface, ModelCube cube, Vector3f bonePivot, Vector3f scale)
    {
        Vector3f halves = new Vector3f(
            Math.max(half[0] * scale.x, CollisionShapes.PLATE_MIN_HALF),
            Math.max(half[1] * scale.y, CollisionShapes.PLATE_MIN_HALF),
            Math.max(half[2] * scale.z, CollisionShapes.PLATE_MIN_HALF));
        Vector3f offset = new Vector3f(center[0], center[1], center[2]);
        Quaternionf rotation = new Quaternionf();

        CollisionShapes.intoBoneFrame(offset, rotation, cube, bonePivot, scale);

        float local = axis == 1 ? surface : -surface;

        return new CollisionShapes.SubShape(CollisionKind.BOX, halves, offset, rotation, local);
    }
}
