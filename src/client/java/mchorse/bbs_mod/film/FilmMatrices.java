package mchorse.bbs_mod.film;

import mchorse.bbs_mod.api.client.events.FormPoseEvents;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;

import java.util.Map;
import java.util.Objects;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.utils.FormFrameCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

public class FilmMatrices
{
    public static Anchor getAnchor(IEntity entity)
    {
        mchorse.bbs_mod.forms.forms.Form form = entity == null ? null : entity.getForm();

        return form == null ? null : form.anchor.get();
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(Map<String, IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i)
    {
        return getTotalMatrix(entities, value, defaultMatrix, cx, cy, cz, transition, i, false);
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(Map<String, IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i, boolean fullMatrix)
    {
        return getTotalMatrix(entities, value, defaultMatrix, cx, cy, cz, transition, i, fullMatrix, null);
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(Map<String, IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i, boolean fullMatrix, FormFrameCache frame)
    {
        value = FormPoseEvents.ANCHOR.invoker().resolve(value);

        if (i > 5)
        {
            return new Pair<>(defaultMatrix, 1F);
        }

        boolean same = value.previous == null || Objects.equals(value, value.previous);
        boolean only = value.previous != null && (value.x == 0F || value.x == 1F);
        Pair<Matrix4f, Float> result = new Pair<>(null, 1F);

        if (same || only)
        {
            Anchor anchor = same || value.x == 1F ? value : value.previous;
            Matrix4f matrix = getEntityMatrix(entities, cx, cy, cz, anchor, defaultMatrix, transition, i, fullMatrix, frame);

            result.b = matrix == defaultMatrix ? 1F : 0F;
            matrix = applyAnchorTransform(matrix, anchor);

            if (matrix != defaultMatrix)
            {
                result.a = matrix;
            }
        }
        else
        {
            Matrix4f matrix = getEntityMatrix(entities, cx, cy, cz, value, defaultMatrix, transition, i, fullMatrix, frame);
            Matrix4f lastMatrix = getEntityMatrix(entities, cx, cy, cz, value.previous, defaultMatrix, transition, i, fullMatrix, frame);

            result.b = MathUtils.clamp(Lerps.lerp(lastMatrix == defaultMatrix ? 1F : 0F, matrix == defaultMatrix ? 1F : 0F, value.x), 0F, 1F);

            matrix = applyAnchorTransform(matrix, value);
            lastMatrix = applyAnchorTransform(lastMatrix, value.previous);

            result.a = Matrices.lerp(lastMatrix, matrix, value.x);
        }

        return result;
    }

    private static Matrix4f applyAnchorTransform(Matrix4f matrix, Anchor anchor)
    {
        if (matrix == null || anchor == null || anchor.transform.isDefault())
        {
            return matrix;
        }

        return new Matrix4f(matrix).mul(anchor.transform.createMatrix());
    }

    public static Matrix4f getEntityMatrix(Map<String, IEntity> entities, double cameraX, double cameraY, double cameraZ, Anchor anchor, Matrix4f defaultMatrix, float transition, int i)
    {
        return getEntityMatrix(entities, cameraX, cameraY, cameraZ, anchor, defaultMatrix, transition, i, false);
    }

    public static Matrix4f getEntityMatrix(Map<String, IEntity> entities, double cameraX, double cameraY, double cameraZ, Anchor anchor, Matrix4f defaultMatrix, float transition, int i, boolean fullMatrix)
    {
        return getEntityMatrix(entities, cameraX, cameraY, cameraZ, anchor, defaultMatrix, transition, i, fullMatrix, null);
    }

    public static Matrix4f getEntityMatrix(Map<String, IEntity> entities, double cameraX, double cameraY, double cameraZ, Anchor anchor, Matrix4f defaultMatrix, float transition, int i, boolean fullMatrix, FormFrameCache frame)
    {
        IEntity entity = entities.get(anchor.replay);

        if (entity != null)
        {
            Matrix4f basic = getMatrixForRenderWithRotation(entity, cameraX, cameraY, cameraZ, transition);

            Form form = entity.getForm();

            if (form != null)
            {
                Pair<Matrix4f, Float> totalMatrix = getTotalMatrix(entities, form.anchor.get(), basic, cameraX, cameraY, cameraZ, transition, i + 1, fullMatrix, frame);

                if (totalMatrix.a != null)
                {
                    basic = totalMatrix.a;
                }

                MatrixCache map = FormFrameCache.collect(frame, form, entity, transition);
                Matrix4f matrix = map.get(anchor.attachment).matrix();

                if (matrix != null)
                {
                    basic.mul(matrix);

                    if (!fullMatrix)
                    {
                        basic = anchor.filterMatrix(basic, defaultMatrix);
                    }
                }

            }

            return basic;
        }

        return defaultMatrix;
    }

    public static Matrix3f getReplayWorldAxes(IEntity entity, float tickDelta)
    {
        Matrix3f axes = new Matrix3f();

        if (entity == null)
        {
            return axes;
        }

        float bodyYaw = Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), tickDelta);

        return axes.rotateY(MathUtils.toRad(-bodyYaw));
    }

    public static Matrix4f getMatrixForRenderWithRotation(IEntity entity, double cameraX, double cameraY, double cameraZ, float tickDelta)
    {
        double x = Lerps.lerp(entity.getPrevX(), entity.getX(), tickDelta) - cameraX;
        double y = Lerps.lerp(entity.getPrevY(), entity.getY(), tickDelta) - cameraY;
        double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), tickDelta) - cameraZ;

        Matrix4f matrix = new Matrix4f();

        float bodyYaw = Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), tickDelta);

        matrix.translate((float) x, (float) y, (float) z);
        matrix.rotateY(MathUtils.toRad(-bodyYaw));

        return matrix;
    }

    public static Matrix4f getGizmoBoneCompositeMatrix(
        Map<String, IEntity> entities,
        IEntity entity,
        Replay replay,
        double cameraX,
        double cameraY,
        double cameraZ,
        float transition,
        String bonePath,
        boolean useBoneMatrix
    )
    {
        Matrix4f matrix = getBoneCompositeMatrix(entities, entity, replay, cameraX, cameraY, cameraZ, transition, bonePath, useBoneMatrix);

        return matrix == null ? null : MatrixStackUtils.stripScale(matrix);
    }

    public static Vector3f getGizmoBoneEvaluatedRotation(IEntity entity, float transition, String bonePath)
    {
        if (entity == null || entity.getForm() == null || bonePath == null)
        {
            return null;
        }

        String mapKey = boneMapKey(bonePath);

        MatrixCache map = FormUtilsClient.getRenderer(FormUtils.getRoot(entity.getForm())).collectMatrices(entity, transition);

        return map.get(mapKey).evaluatedRotation();
    }

    public static Matrix4f getBoneCompositeMatrix(
        Map<String, IEntity> entities,
        IEntity entity,
        Replay replay,
        double cameraX,
        double cameraY,
        double cameraZ,
        float transition,
        String bonePath,
        boolean useBoneMatrix
    ) {
        if (entity == null || entity.getForm() == null || bonePath == null)
        {
            return null;
        }

        Form form = entity.getForm();
        boolean relative = replay != null && replay.relative.get();
        Vector3d origin = replayOrigin(replay, relative, cameraX, cameraY, cameraZ);

        double cx = origin.x;
        double cy = origin.y;
        double cz = origin.z;

        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);
        Matrix4f target;

        FormFrameCache frame = new FormFrameCache();

        if (!relative)
        {
            Pair<Matrix4f, Float> pair = getTotalMatrix(entities, form.anchor.get(), defaultMatrix, cx, cy, cz, transition, 0, false, frame);

            target = pair.a != null ? pair.a : defaultMatrix;
        }
        else
        {
            target = defaultMatrix;
        }

        String mapKey = boneMapKey(bonePath);

        Form root = FormUtils.getRoot(form);
        MatrixCache map = FormFrameCache.collect(frame, root, entity, transition);
        MatrixCacheEntry entry = map.get(mapKey);
        Matrix4f bone = useBoneMatrix ? entry.matrix() : entry.origin();

        if (bone == null)
        {
            return null;
        }

        return new Matrix4f(target).mul(bone);
    }

    public static Matrix4f getGizmoAnchorCompositeMatrix(
        Map<String, IEntity> entities,
        IEntity entity,
        Replay replay,
        double cameraX,
        double cameraY,
        double cameraZ,
        float transition
    ) {
        Matrix4f full = entity == null || entity.getForm() == null
            ? null
            : getAnchorMatrix(entities, entity, replay, cameraX, cameraY, cameraZ, transition, entity.getForm().anchor.get());

        return full == null ? null : MatrixStackUtils.stripScale(full);
    }

    public static Matrix4f getAnchorMatrix(
        Map<String, IEntity> entities,
        IEntity entity,
        Replay replay,
        double cameraX,
        double cameraY,
        double cameraZ,
        float transition,
        Anchor anchor
    ) {
        if (entity == null || entity.getForm() == null || anchor == null)
        {
            return null;
        }

        boolean relative = replay != null && replay.relative.get();
        Vector3d origin = replayOrigin(replay, relative, cameraX, cameraY, cameraZ);

        double cx = origin.x;
        double cy = origin.y;
        double cz = origin.z;

        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);

        if (relative)
        {
            return defaultMatrix;
        }

        Pair<Matrix4f, Float> pair = getTotalMatrix(entities, anchor, defaultMatrix, cx, cy, cz, transition, 0);

        return pair.a != null ? pair.a : defaultMatrix;
    }

    static String boneMapKey(String bonePath)
    {
        TrackId track = TrackId.parse(bonePath);

        return track != null && track.is(TrackKind.BONE) ? track.subjectPath() : bonePath;
    }

    private static Vector3d replayOrigin(Replay replay, boolean relative, double cameraX, double cameraY, double cameraZ)
    {
        if (!relative || replay == null)
        {
            return new Vector3d(cameraX, cameraY, cameraZ);
        }

        return replay.getRelativeOrigin();
    }
}
