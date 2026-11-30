package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelData;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class ModelBranchScale
{
    private record CubeStart(ModelCube cube, Vector3f origin, Vector3f size, Vector3f pivot, float inflate)
    {}

    private record PivotStart(ModelGroup group, Vector3f initial, Vector3f current)
    {}

    private final Vector3f center;

    private final List<ModelGroup> groups = new ArrayList<>();
    private final List<CubeStart> cubes = new ArrayList<>();
    private final List<PivotStart> pivots = new ArrayList<>();

    private final List<Vector3f> vertices = new ArrayList<>();
    private final List<Vector3f> vertexStarts = new ArrayList<>();
    private final List<Vector3f> normals = new ArrayList<>();
    private final List<Vector3f> normalStarts = new ArrayList<>();

    public ModelBranchScale(ModelGroup group)
    {
        this.center = new Vector3f(group.initial.translate);
        this.take(group, true);
    }

    private void take(ModelGroup group, boolean root)
    {
        this.groups.add(group);

        if (!root)
        {
            this.pivots.add(new PivotStart(group, new Vector3f(group.initial.translate), new Vector3f(group.current.translate)));
        }

        for (ModelCube cube : group.cubes)
        {
            this.cubes.add(new CubeStart(cube, new Vector3f(cube.origin), new Vector3f(cube.size), new Vector3f(cube.pivot), cube.inflate));
        }

        for (ModelMesh mesh : group.meshes)
        {
            this.take(mesh.baseData);

            for (ModelData shapeKey : mesh.data.values())
            {
                this.take(shapeKey);
            }
        }

        for (ModelGroup child : group.children)
        {
            this.take(child, false);
        }
    }

    private void take(ModelData data)
    {
        for (Vector3f vertex : data.vertices)
        {
            this.vertices.add(vertex);
            this.vertexStarts.add(new Vector3f(vertex));
        }

        for (Vector3f normal : data.normals)
        {
            this.normals.add(normal);
            this.normalStarts.add(new Vector3f(normal));
        }
    }

    public List<ModelGroup> groups()
    {
        return this.groups;
    }

    public boolean scale(Vector3f factor)
    {
        boolean changed = false;
        boolean uniform = factor.x == factor.y && factor.y == factor.z;

        for (CubeStart start : this.cubes)
        {
            changed |= set(start.cube.origin, this.about(start.origin, factor));
            changed |= set(start.cube.size, scaled(start.size, factor));
            changed |= set(start.cube.pivot, this.about(start.pivot, factor));

            float inflate = uniform && factor.x != 1F ? start.inflate * Math.abs(factor.x) : start.inflate;

            if (start.cube.inflate != inflate)
            {
                start.cube.inflate = inflate;
                changed = true;
            }
        }

        for (PivotStart start : this.pivots)
        {
            changed |= set(start.group.initial.translate, this.about(start.initial, factor));
            changed |= set(start.group.current.translate, this.about(start.current, factor));
        }

        for (int i = 0; i < this.vertices.size(); i++)
        {
            changed |= set(this.vertices.get(i), this.about(this.vertexStarts.get(i), factor));
        }

        boolean lean = !(uniform && factor.x > 0F) && factor.x != 0F && factor.y != 0F && factor.z != 0F;

        for (int i = 0; i < this.normals.size(); i++)
        {
            Vector3f start = this.normalStarts.get(i);
            Vector3f normal = lean ? new Vector3f(start).div(factor) : start;

            if (lean && normal.lengthSquared() > 0F)
            {
                normal.normalize();
            }

            changed |= set(this.normals.get(i), normal);
        }

        return changed;
    }

    private Vector3f about(Vector3f start, Vector3f factor)
    {
        Vector3f point = new Vector3f(start);

        for (int i = 0; i < 3; i++)
        {
            float f = factor.get(i);

            if (f != 1F)
            {
                float center = this.center.get(i);

                point.setComponent(i, center + (start.get(i) - center) * f);
            }
        }

        return point;
    }

    private static Vector3f scaled(Vector3f start, Vector3f factor)
    {
        Vector3f size = new Vector3f(start);

        for (int i = 0; i < 3; i++)
        {
            float f = factor.get(i);

            if (f != 1F)
            {
                size.setComponent(i, start.get(i) * f);
            }
        }

        return size;
    }

    private static boolean set(Vector3f target, Vector3f value)
    {
        if (target.equals(value))
        {
            return false;
        }

        target.set(value);

        return true;
    }
}
