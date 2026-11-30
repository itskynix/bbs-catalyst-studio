package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Intersectionf;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

public final class ModelCubeFrames
{
    private ModelCubeFrames()
    {}

    public static Matrix4f groupFrame(MatrixCacheEntry entry, ModelGroup group)
    {
        Vector3f pivot = group.initial.translate;

        return new Matrix4f(entry.matrix())
            .rotateY(MathUtils.PI)
            .translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);
    }

    public static Matrix4f cubeFrame(Matrix4f groupFrame, ModelCube cube)
    {
        Vector3f pivot = cube.pivot;
        Vector3f rotate = cube.rotate;
        Matrix4f frame = new Matrix4f(groupFrame).translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);

        if (rotate.x != 0 || rotate.y != 0 || rotate.z != 0)
        {
            frame.rotateZ(MathUtils.toRad(rotate.z)).rotateY(MathUtils.toRad(rotate.y)).rotateX(MathUtils.toRad(rotate.x));
        }

        return frame.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);
    }

    public static Matrix4f cubeGizmoFrame(Matrix4f groupFrame, ModelCube cube, boolean ownFrame)
    {
        Vector3f pivot = cube.pivot;
        Vector3f rotate = cube.rotate;
        Matrix4f frame = new Matrix4f(groupFrame).translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);

        if (ownFrame && (rotate.x != 0 || rotate.y != 0 || rotate.z != 0))
        {
            frame.rotateZ(MathUtils.toRad(rotate.z)).rotateY(MathUtils.toRad(rotate.y)).rotateX(MathUtils.toRad(rotate.x));
        }

        return frame.rotateY(MathUtils.PI);
    }

    public static Vector3f boxMin(ModelCube cube, Vector3f out)
    {
        return out.set(cube.origin).sub(cube.inflate, cube.inflate, cube.inflate).div(16F);
    }

    public static Vector3f boxMax(ModelCube cube, Vector3f out)
    {
        return out.set(cube.origin).add(cube.size).add(cube.inflate, cube.inflate, cube.inflate).div(16F);
    }

    public static int pick(MatrixCacheEntry entry, ModelGroup group, Vector3f origin, Vector3f direction)
    {
        Matrix4f frame = groupFrame(entry, group);
        Vector3f localOrigin = new Vector3f();
        Vector3f localDirection = new Vector3f();
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();
        Vector2f hit = new Vector2f();
        int picked = -1;
        float nearest = Float.MAX_VALUE;

        for (int i = 0; i < group.cubes.size(); i++)
        {
            ModelCube cube = group.cubes.get(i);
            Matrix4f inverse = cubeFrame(frame, cube).invert();

            inverse.transformPosition(origin, localOrigin);
            inverse.transformDirection(direction, localDirection);

            if (!Intersectionf.intersectRayAab(localOrigin, localDirection, boxMin(cube, min), boxMax(cube, max), hit) || hit.y < 0F)
            {
                continue;
            }

            float distance = Math.max(hit.x, 0F);

            if (distance < nearest)
            {
                nearest = distance;
                picked = i;
            }
        }

        return picked;
    }
}
