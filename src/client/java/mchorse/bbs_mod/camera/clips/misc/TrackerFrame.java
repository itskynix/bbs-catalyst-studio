package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.utils.MatrixUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.interps.Lerps;
import org.joml.Matrix3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Map;

public class TrackerFrame
{
    private static final MatrixUtils.RotationOrder ORDER = MatrixUtils.RotationOrder.YXZ;

    private static final int REFINEMENTS = 8;
    private static final int BACKOFFS = 6;
    private static final double DERIVATIVE = 0.05D;
    private static final double TOLERANCE = 1E-5D;

    private final Vector3d origin = new Vector3d();

    private final Vector3f bone = new Vector3f();

    private final Matrix3d rotation = new Matrix3d();

    private final Matrix3d rotationOnly = new Matrix3d();

    private final Vector3d positionDelta = new Vector3d();

    private final Matrix3d angleDelta = new Matrix3d();

    public static TrackerFrame resolve(Map<String, IEntity> entities, IEntity entity, String group, double cx, double cy, double cz, float transition)
    {
        Form form = entity == null ? null : entity.getForm();

        if (form == null)
        {
            return null;
        }

        MatrixCache map = FormUtilsClient.getRenderer(form).collectMatrices(entity, transition);

        if (!map.has(group))
        {
            group = findLoose(map, group);

            if (group == null)
            {
                return null;
            }
        }

        Matrix4f formTransform = FilmMatrices.getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);
        Pair<Matrix4f, Float> totalMatrix = FilmMatrices.getTotalMatrix(entities, form.anchor.get(), formTransform, cx, cy, cz, transition, 0);

        if (totalMatrix.a != null)
        {
            formTransform = totalMatrix.a;
        }

        formTransform.mul(map.get(group).matrix());

        return new TrackerFrame(cx, cy, cz, formTransform);
    }

    public static boolean mount(Map<String, IEntity> entities, String actor, String bone, float transition, Vector3d origin, Matrix3d rotation)
    {
        IEntity entity = entities.get(actor);

        if (entity == null)
        {
            return false;
        }

        double x = Lerps.lerp(entity.getPrevX(), entity.getX(), transition);
        double y = Lerps.lerp(entity.getPrevY(), entity.getY(), transition);
        double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition);
        TrackerFrame frame = resolve(entities, entity, bone, x, y, z, transition);

        if (frame == null)
        {
            return false;
        }

        origin.set(frame.bone).add(frame.origin);
        rotation.set(frame.rotationOnly);

        return true;
    }

    private static String findLoose(MatrixCache map, String group)
    {
        if (group == null || group.isEmpty())
        {
            return null;
        }

        String wanted = loose(group);

        for (String key : map.keySet())
        {
            if (loose(key).equals(wanted))
            {
                return key;
            }
        }

        return null;
    }

    private static String loose(String id)
    {
        return id.toLowerCase(java.util.Locale.ROOT).replace("_", "").replace(" ", "").replace("-", "");
    }

    private TrackerFrame(double cx, double cy, double cz, Matrix4f boneTransform)
    {
        this.origin.set(cx, cy, cz);
        boneTransform.getTranslation(this.bone);

        this.rotation.set(new Matrix3d(boneTransform));
        this.rotationOnly.set(this.rotation);

        normalize(this.rotationOnly);
        this.angleDelta.identity();
    }

    public TrackerFrame relative(Position current, Position first)
    {
        this.positionDelta.set(
            current.point.x - first.point.x,
            current.point.y - first.point.y,
            current.point.z - first.point.z
        );
        this.rotation.transform(this.positionDelta);

        this.angleDelta.set(ORDER.getRotationMatrix(
            Math.toRadians(current.angle.yaw - first.angle.yaw),
            Math.toRadians(current.angle.pitch - first.angle.pitch),
            Math.toRadians(current.angle.roll - first.angle.roll)
        ));

        return this;
    }

    public Vector3d track(Point offset)
    {
        Vector3d point = new Vector3d(offset.x, offset.y, offset.z);

        this.rotation.transform(point);

        return point.add(this.bone.x, this.bone.y, this.bone.z);
    }

    public Vector3d position(Point offset)
    {
        return this.track(offset).add(this.origin).add(this.positionDelta);
    }

    public Angle angles(Point angle)
    {
        Matrix3d matrix = new Matrix3d(this.rotation)
            .mul(ORDER.getRotationMatrix(Math.toRadians(angle.y), Math.toRadians(angle.x), Math.toRadians(angle.z)))
            .mul(this.angleDelta);
        Vector3d euler = ORDER.getEulerAngles(matrix);

        return angle((float) (Math.toDegrees(-euler.y) - 180D), (float) Math.toDegrees(euler.x), (float) Math.toDegrees(euler.z));
    }

    public Angle lookAtAngles(Point offset, Point angle)
    {
        Vector3d track = this.track(offset);
        Angle lookAt = Angle.angle(track.x, track.y, track.z);

        return angle(lookAt.yaw + (float) angle.y, lookAt.pitch + (float) angle.x, lookAt.roll + (float) angle.z);
    }

    public Point solveOffset(double x, double y, double z)
    {
        Matrix3d inverse = new Matrix3d(this.rotation);

        if (Math.abs(inverse.determinant()) < 1E-8D)
        {
            return null;
        }

        Vector3d point = new Vector3d(x, y, z)
            .sub(this.origin)
            .sub(this.positionDelta)
            .sub(this.bone.x, this.bone.y, this.bone.z);

        inverse.invert().transform(point);

        return new Point(point.x, point.y, point.z);
    }

    public Point solveAngles(float yaw, float pitch, float roll)
    {
        Matrix3d target = orientation(yaw, pitch, roll);
        Matrix3d matrix = new Matrix3d(this.rotationOnly).transpose()
            .mul(target)
            .mul(new Matrix3d(this.angleDelta).transpose());
        Vector3d euler = ORDER.getEulerAngles(matrix);
        Vector3d angle = new Vector3d(Math.toDegrees(euler.x), Math.toDegrees(euler.y), Math.toDegrees(euler.z));

        this.refineAngles(angle, target);

        return new Point(angle.x, angle.y, angle.z);
    }

    private void refineAngles(Vector3d angle, Matrix3d target)
    {
        Vector3d residual = this.residual(angle, target);
        Vector3d shifted = new Vector3d();

        for (int i = 0; i < REFINEMENTS && residual.length() > TOLERANCE; i++)
        {
            Matrix3d jacobian = new Matrix3d();

            for (int c = 0; c < 3; c++)
            {
                shifted.set(angle).setComponent(c, angle.get(c) + DERIVATIVE);
                jacobian.setColumn(c, this.residual(shifted, target).sub(residual).div(DERIVATIVE));
            }

            if (Math.abs(jacobian.determinant()) < 1E-6D)
            {
                return;
            }

            Vector3d step = jacobian.invert().transform(new Vector3d(residual).negate());
            boolean improved = false;

            for (int k = 0; k < BACKOFFS; k++)
            {
                Vector3d candidate = new Vector3d(angle).add(step);
                Vector3d error = this.residual(candidate, target);

                if (error.length() < residual.length())
                {
                    angle.set(candidate);
                    residual = error;
                    improved = true;

                    break;
                }

                step.mul(0.5D);
            }

            if (!improved)
            {
                return;
            }
        }
    }

    private Vector3d residual(Vector3d angle, Matrix3d target)
    {
        Angle produced = this.angles(new Point(angle.x, angle.y, angle.z));
        Matrix3d delta = orientation(produced.yaw, produced.pitch, produced.roll).transpose().mul(target);
        double cos = Math.max(-1D, Math.min(1D, (delta.m00 + delta.m11 + delta.m22 - 1D) / 2D));
        double turn = Math.acos(cos);
        double sin = Math.sin(turn);
        Vector3d axis = new Vector3d(delta.m12 - delta.m21, delta.m20 - delta.m02, delta.m01 - delta.m10);

        return axis.mul(Math.toDegrees(sin < 1E-9D ? 0.5D : turn / (2D * sin)));
    }

    public Point solveLookAtAngles(Point offset, float yaw, float pitch, float roll)
    {
        Vector3d track = this.track(offset);
        Angle lookAt = Angle.angle(track.x, track.y, track.z);

        return new Point(wrap(pitch - lookAt.pitch), wrap(yaw - lookAt.yaw), wrap(roll - lookAt.roll));
    }

    private static Matrix3d orientation(float yaw, float pitch, float roll)
    {
        return ORDER.getRotationMatrix(-Math.toRadians(yaw + 180D), Math.toRadians(pitch), Math.toRadians(roll));
    }

    private static Angle angle(float yaw, float pitch, float roll)
    {
        Angle angle = new Angle(yaw, pitch);

        angle.roll = roll;

        return angle;
    }

    private static void normalize(Matrix3d matrix)
    {
        Vector3d column = new Vector3d();

        for (int i = 0; i < 3; i++)
        {
            matrix.getColumn(i, column);

            double length = column.length();

            if (length < 1E-8D)
            {
                matrix.identity();

                return;
            }

            matrix.setColumn(i, column.div(length));
        }
    }

    private static double wrap(double degrees)
    {
        return degrees - 360D * Math.round(degrees / 360D);
    }
}
