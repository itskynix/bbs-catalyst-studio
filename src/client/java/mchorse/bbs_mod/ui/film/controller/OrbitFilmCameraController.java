package mchorse.bbs_mod.ui.film.controller;

import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.FormFrameCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.camera.OrbitViewportController;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.interps.Lerps;

public class OrbitFilmCameraController extends OrbitViewportController
{
    private final UIFilmController controller;

    private boolean attached = true;
    private Replay anchorReplay;

    public OrbitFilmCameraController(UIFilmController controller)
    {
        super();

        this.controller = controller;
    }

    @Override
    protected UIContext getContext()
    {
        return this.controller.getContext();
    }

    @Override
    protected Area getViewport()
    {
        return this.controller.panel.preview.getViewport();
    }

    @Override
    protected Camera getViewportCamera()
    {
        return this.controller.panel.getCamera();
    }

    @Override
    protected float getSpeed()
    {
        return this.controller.panel.dashboard.orbit.getSpeed();
    }

    @Override
    protected boolean canMove()
    {
        return !this.controller.panel.isFlying() && !BBSSettings.editorOrbitMovementRequiresFlight.get();
    }

    @Override
    protected boolean canZoom()
    {
        return !this.controller.panel.isFlying();
    }

    @Override
    protected boolean canStart(UIContext context)
    {
        return !this.controller.panel.isFlying() && super.canStart(context);
    }

    @Override
    protected Vector3f getSubjectPivot(float transition)
    {
        Vector3d target = this.getOrbitTarget(transition);

        return target == null ? null : new Vector3f((float) target.x, (float) target.y, (float) target.z);
    }

    @Override
    protected boolean hasSubject()
    {
        return this.controller.panel.getData() != null && !this.controller.panel.getData().replays.getList().isEmpty();
    }

    public void teleportPivotToReplay()
    {
        this.teleportPivotToSubject();
    }

    public boolean isAttached()
    {
        return this.attached;
    }

    public void toggleAttachment()
    {
        this.attached = !this.attached;

        this.updateAnchor(this.getCurrentTransition());
    }

    @Override
    protected void updateAnchor(float transition)
    {
        Replay target = null;
        IEntity entity = null;

        if (this.attached)
        {
            target = this.controller.panel.replayEditor.getReplay();
            entity = target == null ? null : this.resolveEntity(target);

            if (entity == null)
            {
                target = this.anchorReplay;
                entity = target == null ? null : this.resolveEntity(target);
            }

            if (entity == null)
            {
                target = null;
            }
        }

        if (target != this.anchorReplay)
        {
            this.rebase(target, entity, transition);
        }
        else if (entity != null)
        {
            this.writeAnchor(entity, transition);
        }
    }

    private void rebase(Replay replay, IEntity entity, float transition)
    {
        this.rebaseAnchor(() ->
        {
            this.anchorReplay = replay;

            if (entity == null)
            {
                this.anchorPosition.set(0D, 0D, 0D);
                this.anchorYaw = 0F;
            }
            else
            {
                this.writeAnchor(entity, transition);
            }
        });
    }

    private void writeAnchor(IEntity entity, float transition)
    {
        Matrix4f matrix = FilmMatrices.getMatrixForRenderWithRotation(entity, 0D, 0D, 0D, transition);
        FormRenderer renderer = FormUtilsClient.getRenderer(entity.getForm());

        if (renderer != null)
        {
            matrix.mul(renderer.createTransform().createMatrix());
        }

        Vector3f translation = matrix.getTranslation(new Vector3f());
        Matrix4f axes = MatrixStackUtils.stripScale(matrix);

        this.anchorPosition.set(translation.x, translation.y, translation.z);
        this.anchorYaw = (float) Math.atan2(-axes.m02(), axes.m00());
    }

    private IEntity resolveEntity(Replay replay)
    {
        return this.controller.getEntities().get(replay.getId());
    }

    @Override
    public void reset()
    {
        super.reset();

        this.anchorReplay = null;
    }

    private Vector3d getOrbitTarget(float transition)
    {
        IEntity entity = this.controller.getCurrentEntity();

        if (entity == null)
        {
            return null;
        }

        Form form = entity.getForm();
        double x = Lerps.lerp(entity.getPrevX(), entity.getX(), transition);
        double y = Lerps.lerp(entity.getPrevY(), entity.getY(), transition);
        double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition);

        if (form != null)
        {
            FormFrameCache frame = new FormFrameCache();
            MatrixCache map = FormFrameCache.collect(frame, form, entity, transition);
            Vector3f center = this.getPoseCenter(map);

            if (center != null)
            {
                Anchor v = form.anchor.get();
                Matrix4f defaultMatrix = FilmMatrices.getMatrixForRenderWithRotation(entity, x, y, z, transition);
                Pair<Matrix4f, Float> totalMatrix = FilmMatrices.getTotalMatrix(this.controller.getEntities(), v, defaultMatrix, x, y, z, transition, 0, false, frame);

                if (totalMatrix.a != null)
                {
                    defaultMatrix = totalMatrix.a;
                }

                defaultMatrix.transformPosition(center);

                x += center.x;
                y += center.y;
                z += center.z;
            }
        }

        return new Vector3d(x, y, z);
    }

    private Vector3f getPoseCenter(MatrixCache map)
    {
        Vector3f min = null;
        Vector3f max = null;

        for (Map.Entry<String, MatrixCacheEntry> entry : map.entrySet())
        {
            Matrix4f matrix = entry.getValue().matrix();

            if (matrix == null || entry.getKey().isEmpty())
            {
                continue;
            }

            Vector3f point = matrix.getTranslation(new Vector3f());

            if (min == null)
            {
                min = new Vector3f(point);
                max = new Vector3f(point);
            }
            else
            {
                min.min(point);
                max.max(point);
            }
        }

        if (min == null)
        {
            Matrix4f root = map.get("").matrix();

            return root == null ? null : root.getTranslation(new Vector3f());
        }

        return min.add(max).mul(0.5F);
    }
}
