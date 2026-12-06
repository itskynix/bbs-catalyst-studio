package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.ui.model_editor.ModelCubeFrames;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Quad;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Raycasts a 3D mouse ray in form-local space against visible model cubes
 * and computes the exact texture pixel coordinates on the hit face.
 */
public final class ModelUVRaycaster
{
    private static final float EPSILON = 1E-6F;

    public record Hit(ModelGroup group, int cubeIndex, CubeFace face, int pixelX, int pixelY, float distance)
    {}

    private ModelUVRaycaster()
    {}

    public static Hit raycast(Model model, MatrixCache bones, Vector3f rayOrigin, Vector3f rayDir, int texWidth, int texHeight)
    {
        if (model == null || bones == null || texWidth <= 0 || texHeight <= 0)
        {
            return null;
        }

        Hit best = null;
        Vector3f localOrigin = new Vector3f();
        Vector3f localDir = new Vector3f();
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();
        Vector3f hitPos = new Vector3f();

        for (ModelGroup group : model.getOrderedGroups())
        {
            if (!isGroupTreeVisible(group))
            {
                continue;
            }

            MatrixCacheEntry entry = bones.has(group.id) ? bones.get(group.id) : null;

            if (entry == null)
            {
                continue;
            }

            Matrix4f groupFrame = ModelCubeFrames.groupFrame(entry, group);

            for (int i = 0; i < group.cubes.size(); i++)
            {
                ModelCube cube = group.cubes.get(i);
                Matrix4f inv = ModelCubeFrames.cubeFrame(groupFrame, cube).invert();

                inv.transformPosition(rayOrigin, localOrigin);
                inv.transformDirection(rayDir, localDir);

                ModelCubeFrames.boxMin(cube, min);
                ModelCubeFrames.boxMax(cube, max);

                SlabResult slab = intersectSlab(localOrigin, localDir, min, max);

                if (slab == null)
                {
                    continue;
                }

                if (best != null && slab.t >= best.distance)
                {
                    continue;
                }

                ModelUV uv = cube.getUV(slab.face);

                if (uv == null)
                {
                    continue;
                }

                hitPos.set(localOrigin).fma(slab.t, localDir);

                float[] faceUV = computeFaceUV(slab.face, hitPos, min, max);
                float u = MathUtils.clamp(faceUV[0], 1E-4F, 1F - 1E-4F);
                float v = MathUtils.clamp(faceUV[1], 1E-4F, 1F - 1E-4F);
                Quad quad = uv.createQuad();

                float topX = quad.p1.x + (quad.p2.x - quad.p1.x) * u;
                float topY = quad.p1.y + (quad.p2.y - quad.p1.y) * u;
                float botX = quad.p4.x + (quad.p3.x - quad.p4.x) * u;
                float botY = quad.p4.y + (quad.p3.y - quad.p4.y) * u;

                float pxFloat = topX + (botX - topX) * v;
                float pyFloat = topY + (botY - topY) * v;

                int pixelX = MathUtils.clamp((int) Math.floor(pxFloat), 0, texWidth - 1);
                int pixelY = MathUtils.clamp((int) Math.floor(pyFloat), 0, texHeight - 1);

                best = new Hit(group, i, slab.face, pixelX, pixelY, slab.t);
            }
        }

        return best;
    }

    private static boolean isGroupTreeVisible(ModelGroup group)
    {
        for (ModelGroup current = group; current != null; current = current.parent)
        {
            if (!current.isVisible())
            {
                return false;
            }
        }

        return true;
    }

    private static SlabResult intersectSlab(Vector3f origin, Vector3f dir, Vector3f min, Vector3f max)
    {
        float tMin = 0F;
        float tMax = Float.POSITIVE_INFINITY;
        CubeFace enterFace = CubeFace.FRONT;

        /* X slab: minX -> LEFT, maxX -> RIGHT */
        if (Math.abs(dir.x) < EPSILON)
        {
            if (origin.x < min.x || origin.x > max.x)
            {
                return null;
            }
        }
        else
        {
            float inv = 1F / dir.x;
            float t1 = (min.x - origin.x) * inv;
            float t2 = (max.x - origin.x) * inv;
            CubeFace nearFace = CubeFace.LEFT;

            if (t1 > t2)
            {
                float tmp = t1;

                t1 = t2;
                t2 = tmp;
                nearFace = CubeFace.RIGHT;
            }

            if (t1 > tMin)
            {
                tMin = t1;
                enterFace = nearFace;
            }

            tMax = Math.min(tMax, t2);

            if (tMin > tMax)
            {
                return null;
            }
        }

        /* Y slab: minY -> BOTTOM, maxY -> TOP */
        if (Math.abs(dir.y) < EPSILON)
        {
            if (origin.y < min.y || origin.y > max.y)
            {
                return null;
            }
        }
        else
        {
            float inv = 1F / dir.y;
            float t1 = (min.y - origin.y) * inv;
            float t2 = (max.y - origin.y) * inv;
            CubeFace nearFace = CubeFace.BOTTOM;

            if (t1 > t2)
            {
                float tmp = t1;

                t1 = t2;
                t2 = tmp;
                nearFace = CubeFace.TOP;
            }

            if (t1 > tMin)
            {
                tMin = t1;
                enterFace = nearFace;
            }

            tMax = Math.min(tMax, t2);

            if (tMin > tMax)
            {
                return null;
            }
        }

        /* Z slab: minZ -> FRONT, maxZ -> BACK */
        if (Math.abs(dir.z) < EPSILON)
        {
            if (origin.z < min.z || origin.z > max.z)
            {
                return null;
            }
        }
        else
        {
            float inv = 1F / dir.z;
            float t1 = (min.z - origin.z) * inv;
            float t2 = (max.z - origin.z) * inv;
            CubeFace nearFace = CubeFace.FRONT;

            if (t1 > t2)
            {
                float tmp = t1;

                t1 = t2;
                t2 = tmp;
                nearFace = CubeFace.BACK;
            }

            if (t1 > tMin)
            {
                tMin = t1;
                enterFace = nearFace;
            }

            tMax = Math.min(tMax, t2);

            if (tMin > tMax)
            {
                return null;
            }
        }

        return tMax < 0F ? null : new SlabResult(tMin, enterFace);
    }

    private static float[] computeFaceUV(CubeFace face, Vector3f hit, Vector3f min, Vector3f max)
    {
        float dx = Math.max(EPSILON, max.x - min.x);
        float dy = Math.max(EPSILON, max.y - min.y);
        float dz = Math.max(EPSILON, max.z - min.z);
        float nx = (hit.x - min.x) / dx;
        float ny = (hit.y - min.y) / dy;
        float nz = (hit.z - min.z) / dz;

        return switch (face)
        {
            case FRONT -> new float[] {1F - nx, 1F - ny};
            case BACK -> new float[] {nx, 1F - ny};
            case RIGHT -> new float[] {1F - nz, 1F - ny};
            case LEFT -> new float[] {nz, 1F - ny};
            case TOP -> new float[] {nx, nz};
            case BOTTOM -> new float[] {nx, 1F - nz};
        };
    }

    private record SlabResult(float t, CubeFace face)
    {}
}
