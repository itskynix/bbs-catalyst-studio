package mchorse.bbs_mod.ui.model_blocks.camera;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.camera.OrbitViewportController;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3f;

public class OrbitModelBlockCameraController extends OrbitViewportController
{
    private final UIModelBlockPanel panel;

    public OrbitModelBlockCameraController(UIModelBlockPanel panel)
    {
        super();

        this.panel = panel;
    }

    @Override
    protected UIContext getContext()
    {
        return this.panel.getContext();
    }

    @Override
    protected Area getViewport()
    {
        return this.panel.getGizmoArea();
    }

    @Override
    protected Camera getViewportCamera()
    {
        return BBSModClient.getCameraController().camera;
    }

    @Override
    protected float getSpeed()
    {
        return this.panel.dashboard.orbit.getSpeed();
    }

    @Override
    protected void syncRayMatrices(Camera camera)
    {
        Area viewport = this.getViewport();

        camera.fov = BBSSettings.getFov();
        camera.updatePerspectiveProjection(viewport.w, viewport.h);
        camera.updateView();
    }

    @Override
    public void setup(Camera camera, float transition)
    {
        super.setup(camera, transition);

        camera.fov = BBSSettings.getFov();
    }

    @Override
    protected boolean hasSubject()
    {
        return this.panel.getModelBlock() != null;
    }

    @Override
    protected Vector3f getSubjectPivot(float transition)
    {
        ModelBlockEntity block = this.panel.getModelBlock();

        if (block == null)
        {
            return null;
        }

        BlockPos pos = block.getPos();
        ModelProperties properties = block.getProperties();
        Transform transform = properties.getTransform();
        Form form = properties.getForm();
        float height = form == null ? 1F : form.hitboxHeight.get() * Math.abs(transform.scale.y);

        return new Vector3f(
            pos.getX() + 0.5F + transform.translate.x,
            pos.getY() + transform.translate.y + height / 2F,
            pos.getZ() + 0.5F + transform.translate.z
        );
    }
}
