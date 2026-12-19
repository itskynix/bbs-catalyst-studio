package mchorse.bbs_mod.blocks.entities;

import mchorse.bbs_mod.blocks.ModelBlockSound;
import mchorse.bbs_mod.blocks.collision.ModelCollision;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import org.joml.Vector3f;

public class ModelBody implements IMapSerializable
{
    private static final float SHAPE_LIMIT = 1F;

    private static final float MIN_SIZE = 0.01F;

    public enum HitboxMode
    {
        CUBE("cube"),
        FORM("form"),
        MANUAL("manual"),
        MODEL("model");

        public final String id;

        HitboxMode(String id)
        {
            this.id = id;
        }

        public static HitboxMode byId(String id)
        {
            for (HitboxMode mode : values())
            {
                if (mode.id.equals(id))
                {
                    return mode;
                }
            }

            return CUBE;
        }
    }

    private HitboxMode hitboxMode = HitboxMode.CUBE;
    private final Vector3f hitboxMin = new Vector3f(0F, 0F, 0F);
    private final Vector3f hitboxMax = new Vector3f(1F, 1F, 1F);
    private boolean solid;
    private boolean cameraCollision;
    private int lightLevel;
    private ModelBlockSound sound = ModelBlockSound.STONE;

    private float hardness;

    private final ModelCollision collision = new ModelCollision();

    public ModelCollision getCollision()
    {
        return this.collision;
    }

    public HitboxMode getHitboxMode()
    {
        return this.hitboxMode;
    }

    public void setHitboxMode(HitboxMode mode)
    {
        this.hitboxMode = mode == null ? HitboxMode.CUBE : mode;
    }

    public Vector3f getHitboxMin()
    {
        return this.hitboxMin;
    }

    public Vector3f getHitboxMax()
    {
        return this.hitboxMax;
    }

    public boolean isSolid()
    {
        return this.solid;
    }

    public void setSolid(boolean solid)
    {
        this.solid = solid;
    }

    public boolean isCameraCollision()
    {
        return this.cameraCollision;
    }

    public void setCameraCollision(boolean cameraCollision)
    {
        this.cameraCollision = cameraCollision;
    }

    public int getLightLevel()
    {
        return this.lightLevel;
    }

    public void setLightLevel(int lightLevel)
    {
        this.lightLevel = MathHelper.clamp(lightLevel, 0, 15);
    }

    public ModelBlockSound getSound()
    {
        return this.sound;
    }

    public void setSound(ModelBlockSound sound)
    {
        this.sound = sound == null ? ModelBlockSound.STONE : sound;
    }

    public float getHardness()
    {
        return this.hardness;
    }

    public void setHardness(float hardness)
    {
        this.hardness = Math.max(hardness, 0F);
    }

    public VoxelShape buildShape(Form form, Transform transform)
    {
        if (this.hitboxMode == HitboxMode.FORM && form != null)
        {
            float halfW = form.hitboxWidth.get() / 2F;
            float height = form.hitboxHeight.get();
            Vector3f t = transform.translate;
            Vector3f s = transform.scale;

            return buildBox(
                0.5F + t.x - halfW * Math.abs(s.x), t.y, 0.5F + t.z - halfW * Math.abs(s.z),
                0.5F + t.x + halfW * Math.abs(s.x), t.y + height * Math.abs(s.y), 0.5F + t.z + halfW * Math.abs(s.z)
            );
        }
        else if (this.hitboxMode == HitboxMode.MANUAL)
        {
            return buildBox(
                this.hitboxMin.x, this.hitboxMin.y, this.hitboxMin.z,
                this.hitboxMax.x, this.hitboxMax.y, this.hitboxMax.z
            );
        }

        return VoxelShapes.fullCube();
    }

    private static VoxelShape buildBox(float x1, float y1, float z1, float x2, float y2, float z2)
    {
        float[] x = orderAndClamp(x1, x2);
        float[] y = orderAndClamp(y1, y2);
        float[] z = orderAndClamp(z1, z2);

        return VoxelShapes.cuboidUnchecked(x[0], y[0], z[0], x[1], y[1], z[1]);
    }

    private static float[] orderAndClamp(float a, float b)
    {
        float min = MathHelper.clamp(Math.min(a, b), -SHAPE_LIMIT, 1F + SHAPE_LIMIT);
        float max = MathHelper.clamp(Math.max(a, b), -SHAPE_LIMIT, 1F + SHAPE_LIMIT);

        if (max - min < MIN_SIZE)
        {
            max = min + MIN_SIZE;
        }

        return new float[] {min, max};
    }

    @Override
    public void fromData(MapType data)
    {
        this.hitboxMode = HitboxMode.byId(data.getString("hitbox"));
        this.hitboxMin.set(DataStorageUtils.vector3fFromData(data.getList("min"), new Vector3f(0F, 0F, 0F)));
        this.hitboxMax.set(DataStorageUtils.vector3fFromData(data.getList("max"), new Vector3f(1F, 1F, 1F)));
        this.solid = data.getBool("solid");
        this.cameraCollision = data.getBool("camera");
        this.setLightLevel(data.getInt("light"));
        this.sound = ModelBlockSound.byId(data.getString("sound"));
        this.setHardness(data.getFloat("hardness"));
        this.collision.fromData(data.getMap("collision"));
    }

    @Override
    public void toData(MapType data)
    {
        data.putString("hitbox", this.hitboxMode.id);
        data.put("min", DataStorageUtils.vector3fToData(this.hitboxMin));
        data.put("max", DataStorageUtils.vector3fToData(this.hitboxMax));
        data.putBool("solid", this.solid);
        data.putBool("camera", this.cameraCollision);
        data.putInt("light", this.lightLevel);
        data.putString("sound", this.sound.id);
        data.putFloat("hardness", this.hardness);

        if (!this.collision.isEmpty())
        {
            data.put("collision", this.collision.toData());
        }
    }
}
