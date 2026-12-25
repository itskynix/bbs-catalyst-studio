package mchorse.bbs_mod.camera.clips;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.util.math.MathHelper;
import mchorse.bbs_mod.utils.MatrixUtils;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.Map;

public class CameraMount
{
    public static final int ROTATION_FULL = 0;
    public static final int ROTATION_YAW = 1;
    public static final int ROTATION_NONE = 2;

    public static ICameraMountSource source = (entities, actor, bone, transition, origin, rotation) -> false;

    private static final MatrixUtils.RotationOrder ORDER = MatrixUtils.RotationOrder.YXZ;

    private final Vector3d origin = new Vector3d();
    private final Matrix3d rotation = new Matrix3d();

    public static CameraMount resolve(Map<String, IEntity> entities, String actor, String bone, int mode, float transition)
    {
        if (entities == null || actor.isEmpty())
        {
            return null;
        }

        CameraMount mount = new CameraMount();

        if (!source.resolve(entities, actor, bone, transition, mount.origin, mount.rotation))
        {
            return null;
        }

        if (mode == ROTATION_NONE)
        {
            mount.rotation.identity();
        }
        else if (mode == ROTATION_YAW)
        {
            mount.rotation.rotationY(Math.atan2(mount.rotation.m20, mount.rotation.m22));
        }

        return mount;
    }

    private static Matrix3d orientation(Angle angle)
    {
        return ORDER.getRotationMatrix(-Math.toRadians(angle.yaw + 180D), Math.toRadians(angle.pitch), Math.toRadians(angle.roll));
    }

    private static void setAngle(Angle angle, Matrix3d matrix)
    {
        Vector3d euler = ORDER.getEulerAngles(matrix);
        float yaw = (float) (Math.toDegrees(-euler.y) - 180D);

        angle.yaw = angle.yaw + MathHelper.wrapDegrees(yaw - angle.yaw);
        angle.pitch = (float) Math.toDegrees(euler.x);
        angle.roll = (float) Math.toDegrees(euler.z);
    }

    private static void setPoint(Point point, Vector3d vector)
    {
        point.set(vector.x, vector.y, vector.z);
    }

    public Vector3d point(Point local)
    {
        return this.rotation.transform(new Vector3d(local.x, local.y, local.z)).add(this.origin);
    }

    public void toWorld(Position position)
    {
        setPoint(position.point, this.point(position.point));
        setAngle(position.angle, new Matrix3d(this.rotation).mul(orientation(position.angle)));
    }

    public void toLocal(Position position)
    {
        Matrix3d inverse = new Matrix3d(this.rotation).transpose();
        Vector3d point = new Vector3d(position.point.x, position.point.y, position.point.z).sub(this.origin);

        setPoint(position.point, inverse.transform(point));
        setAngle(position.angle, inverse.mul(orientation(position.angle)));
    }

    public Angle lookFrom(Point eye, Point offset)
    {
        Vector3d target = this.point(offset);

        return Angle.angle(target.x - eye.x, target.y - eye.y, target.z - eye.z);
    }
}
