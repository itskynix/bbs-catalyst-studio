package mchorse.bbs_mod.cubic.data.model;

import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class ModelGroup implements IMapSerializable, RigBone
{
    public String id;
    public Model owner;
    public ModelGroup parent;
    public List<ModelGroup> children = new ArrayList<>();
    public List<ModelCube> cubes = new ArrayList<>();
    public List<ModelMesh> meshes = new ArrayList<>();
    public boolean visible = true;
    public boolean poseVisible = true;
    public int index = -1;

    public float lighting = 0F;
    public Color color = new Color().set(1F, 1F, 1F);
    public Color overlay = new Color(1F, 1F, 1F, 0F);
    public Transform initial = new Transform();
    public Transform current = new Transform();

    public Quaternionf orient;

    public Vector3f offset;

    private Quaternionf channelOrient;
    private Vector3f channelOffset;
    private boolean channelOrientSet;
    private boolean channelOffsetSet;

    public ModelGroup(String id)
    {
        this.id = id;
    }

    public void snapshotChannels()
    {
        this.channelOrientSet = this.orient != null;

        if (this.channelOrientSet)
        {
            if (this.channelOrient == null)
            {
                this.channelOrient = new Quaternionf();
            }

            this.channelOrient.set(this.orient);
        }

        this.channelOffsetSet = this.offset != null;

        if (this.channelOffsetSet)
        {
            if (this.channelOffset == null)
            {
                this.channelOffset = new Vector3f();
            }

            this.channelOffset.set(this.offset);
        }
    }

    public void restoreChannels()
    {
        this.orient = this.channelOrientSet ? new Quaternionf(this.channelOrient) : null;
        this.offset = this.channelOffsetSet ? new Vector3f(this.channelOffset) : null;
    }

    public void reset()
    {
        this.poseVisible = true;
        this.lighting = 0F;
        this.color.set(1F, 1F, 1F);
        this.overlay.set(1F, 1F, 1F, 0F);
        this.current.copy(this.initial);
        this.orient = null;
        this.offset = null;
    }

    public void generateQuads(int textureWidth, int textureHeight)
    {
        for (ModelCube cube : this.cubes)
        {
            cube.generateQuads(textureWidth, textureHeight);
        }
    }

    public boolean isVisible()
    {
        return this.visible && this.poseVisible;
    }

    public boolean getGeometryBounds(Vector3f min, Vector3f max)
    {
        Vector3f a = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f b = new Vector3f(Float.NEGATIVE_INFINITY);
        boolean any = this.collectOwnBounds(a, b);

        if (!any)
        {
            for (ModelGroup child : this.children)
            {
                any |= child.collectBranchBounds(a, b);
            }
        }

        if (any)
        {
            min.set(a);
            max.set(b);
        }

        return any;
    }

    private boolean collectBranchBounds(Vector3f min, Vector3f max)
    {
        boolean any = this.collectOwnBounds(min, max);

        for (ModelGroup child : this.children)
        {
            any |= child.collectBranchBounds(min, max);
        }

        return any;
    }

    private boolean collectOwnBounds(Vector3f min, Vector3f max)
    {
        Vector3f point = new Vector3f();
        boolean any = false;

        for (ModelCube cube : this.cubes)
        {
            Quaternionf rotation = boxRotation(cube.rotate);

            for (int i = 0; i < 8; i++)
            {
                point.set(
                    (i & 1) == 0 ? cube.origin.x - cube.inflate : cube.origin.x + cube.size.x + cube.inflate,
                    (i & 2) == 0 ? cube.origin.y - cube.inflate : cube.origin.y + cube.size.y + cube.inflate,
                    (i & 4) == 0 ? cube.origin.z - cube.inflate : cube.origin.z + cube.size.z + cube.inflate
                );

                extendBounds(min, max, point, rotation, cube.pivot);
            }

            any = true;
        }

        for (ModelMesh mesh : this.meshes)
        {
            Quaternionf rotation = boxRotation(mesh.rotate);

            for (Vector3f vertex : mesh.baseData.vertices)
            {
                point.set(vertex).mul(16F);
                extendBounds(min, max, point, rotation, mesh.origin);

                any = true;
            }
        }

        return any;
    }

    private static Quaternionf boxRotation(Vector3f rotate)
    {
        return rotate.x == 0F && rotate.y == 0F && rotate.z == 0F
            ? null
            : Matrices.toLocalRotationZYXDegrees(rotate);
    }

    private static void extendBounds(Vector3f min, Vector3f max, Vector3f point, Quaternionf rotation, Vector3f pivot)
    {
        if (rotation != null)
        {
            rotation.transform(point.sub(pivot)).add(pivot);
        }

        min.min(point);
        max.max(point);
    }

    @Override

    public Quaternionf evaluatedRotation()
    {
        if (this.orient != null)
        {
            return new Quaternionf(this.orient);
        }

        if (this.current.rotationMode == Transform.RotationMode.QUATERNION)
        {
            return new Quaternionf(this.current.quat);
        }

        return Matrices.toLocalRotationZYXDegrees(this.current.rotate);
    }

    @Override
    public String getBoneName()
    {
        return this.id;
    }

    @Override
    public RigBone getParentBone()
    {
        return this.parent;
    }

    @Override
    public Transform getBoneTransform()
    {
        return this.current;
    }

    @Override
    public Vector3f getRestTranslation()
    {
        return this.initial.translate;
    }

    @Override
    public boolean isRotationInDegrees()
    {
        return true;
    }

    @Override
    public Quaternionf getOrient()
    {
        return this.orient;
    }

    @Override
    public void setOrient(Quaternionf orient)
    {
        this.orient = orient;
    }

    @Override
    public Vector3f getOffset()
    {
        return this.offset;
    }

    @Override
    public void setOffset(Vector3f offset)
    {
        this.offset = offset;
    }

    @Override
    public void composeOrient(Quaternionf delta)
    {
        if (this.orient == null)
        {
            this.orient = Matrices.toLocalRotationZYXDegrees(this.current.rotate);
        }
        else
        {
            this.orient.mul(delta);
        }
    }

    @Override
    public void fromData(MapType data)
    {
        if (data.has("origin")) this.initial.translate.set(DataStorageUtils.vector3fFromData(data.getList("origin")));
        if (data.has("rotate")) this.initial.rotate.set(DataStorageUtils.vector3fFromData(data.getList("rotate")));

        if (data.has("cubes"))
        {
            for (BaseType element : data.getList("cubes"))
            {
                ModelCube cube = new ModelCube();

                cube.fromData((MapType) element);

                this.cubes.add(cube);
            }

        }

        if (data.has("meshes"))
        {
            for (BaseType element : data.getList("meshes"))
            {
                ModelMesh mesh = new ModelMesh();

                mesh.fromData((MapType) element);

                this.meshes.add(mesh);
            }
        }
    }

    @Override
    public void toData(MapType data)
    {
        data.put("origin", DataStorageUtils.vector3fToData(this.initial.translate));
        data.put("rotate", DataStorageUtils.vector3fToData(this.initial.rotate));

        if (!this.cubes.isEmpty())
        {
            ListType list = new ListType();

            for (ModelCube cube : this.cubes)
            {
                MapType cubeData = new MapType(false);

                cube.toData(cubeData);
                list.add(cubeData);
            }

            data.put("cubes", list);
        }

        if (!this.meshes.isEmpty())
        {
            ListType list = new ListType();

            for (ModelMesh mesh : this.meshes)
            {
                list.add(mesh.toData());
            }

            data.put("meshes", list);
        }
    }
}
