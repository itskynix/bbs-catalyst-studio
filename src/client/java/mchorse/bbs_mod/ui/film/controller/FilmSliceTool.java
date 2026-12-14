package mchorse.bbs_mod.ui.film.controller;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.api.client.editor.FilmEditorTool;
import mchorse.bbs_mod.api.client.events.FilmGizmoEvents;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.film.FilmTarget;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormMasking;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UISlicePoseKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.pose.SlicePose;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class FilmSliceTool extends FilmEditorTool
{
    public static final String TARGET_PREFIX = "bbs:slice/";

    private static boolean registered;
    private static FilmSliceTool shown;

    private final UIFilmController controller;

    private UISlicePoseKeyframeFactory factory;
    private IEntity entity;
    private String path = "";

    public FilmSliceTool(UIFilmController controller)
    {
        this.controller = controller;

        if (!registered)
        {
            registered = true;

            FilmGizmoEvents.DRAW.register(FilmSliceTool::draw);
        }
    }

    private boolean find()
    {
        UIReplaysEditor replays = this.controller.panel.replayEditor;

        if (replays == null || replays.keyframeEditor == null || !this.controller.panel.isReplayEditorSelected()
            || !(replays.keyframeEditor.editor instanceof UISlicePoseKeyframeFactory factory))
        {
            return false;
        }

        UIKeyframeSheet sheet = replays.keyframeEditor.getSheet(factory.getKeyframe());
        Form owner = sheet == null ? null : sheet.descriptor != null ? sheet.descriptor.owner() : sheet.property == null ? null : FormUtils.getForm(sheet.property);
        IEntity entity = this.controller.getCurrentEntity();

        if (owner == null || entity == null || entity.getForm() == null)
        {
            return false;
        }

        String path = FormUtils.getPath(owner);

        this.factory = factory;
        this.entity = entity;
        this.path = path == null ? "" : path;

        return this.liveForm() != null;
    }

    private Form liveForm()
    {
        Form root = this.entity == null ? null : this.entity.getForm();

        return root == null || this.path.isEmpty() ? root : FormUtils.getForm(root, this.path);
    }

    @Override
    public FilmTarget target(FilmTarget original)
    {
        if (!this.find())
        {
            if (shown == this)
            {
                shown = null;
            }

            this.factory = null;
            this.entity = null;

            return null;
        }

        shown = this;

        return new FilmTarget(FilmTarget.Kind.ROOT, TARGET_PREFIX + this.path, this.factory.transform.getSpace());
    }

    @Override
    public Boolean startGizmo(UIContext context, int stencilIndex)
    {
        if (!this.find() || this.controller.panel.isFlying())
        {
            return null;
        }

        GizmoDrag drag = this.createDrag(this.controller.panel.getRunner().getTransition(context.getTransition()));

        if (drag == null)
        {
            return false;
        }

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, this.factory.transform, drag);
    }

    public static GizmoDrag hotkeyDrag(float transition)
    {
        FilmSliceTool tool = shown;

        return tool == null || !tool.find() ? null : tool.createDrag(tool.controller.panel.getRunner().getTransition(transition));
    }

    private GizmoDrag createDrag(float transition)
    {
        Camera camera = this.controller.panel.getCamera();
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, this.controller.panel.preview.getViewport());

        if (drag == null)
        {
            return null;
        }

        Replay replay = this.controller.panel.replayEditor.getReplay();
        Matrix4f frame = FilmMatrices.getBoneCompositeMatrix(this.controller.getEntities(), this.entity, replay,
            camera.position.x, camera.position.y, camera.position.z, transition, this.path, true);
        Transform transform = this.factory.transform.getTransform();

        drag.setGlobalAxes(FilmMatrices.getReplayWorldAxes(this.entity, transition));

        if (frame != null && transform != null)
        {
            Matrix4f local = new Matrix4f(frame).translate(transform.translate).rotate(transform.createRotation());

            drag.setFrameAxes(local, frame);
            drag.setJacobian(frame.get3x3(new Matrix3f()));
            drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform, () -> new Matrix4f(frame).translate(transform.translate).rotate(transform.createRotation())));
        }

        return drag;
    }

    @Override
    public void stopTool()
    {
        shown = null;
    }

    private static boolean draw(FilmControllerContext context, StencilMap stencil, MatrixStack stack)
    {
        String target = context.gizmoTarget.bone();

        if (target == null || !target.startsWith(TARGET_PREFIX))
        {
            return false;
        }

        FilmSliceTool tool = shown;

        if (tool == null || context.entity != tool.entity || context.camera == null)
        {
            return true;
        }

        Form form = tool.liveForm();
        Vec3d camera = context.camera.getPos();
        Matrix4f frame = form == null ? null : FilmMatrices.getBoneCompositeMatrix(context.entities, context.entity, context.replay,
            camera.x, camera.y, camera.z, context.transition, tool.path, true);

        if (frame == null)
        {
            return true;
        }

        SlicePose pose = form.slicePose.get();
        TransformSpace space = context.gizmoTarget.space();

        stack.push();

        try
        {
            if (stencil == null)
            {
                float distance = frame.getTranslation(new Vector3f()).length();

                stack.push();
                MatrixStackUtils.multiply(stack, frame);
                FormMasking.renderSliceGuide(stack, form, 0.012F * Math.max(0.5F, distance));
                stack.pop();
            }

            Matrix4f gizmo = MatrixStackUtils.stripScale(new Matrix4f(frame).translate(pose.translate));

            if (space.placesOnOwnFrame())
            {
                gizmo.rotate(pose.createRotation());
            }

            MatrixStackUtils.multiply(stack, gizmo);
            Gizmo.INSTANCE.reorientForSpace(stack, space, context.gizmoView, FilmMatrices.getReplayWorldAxes(context.entity, context.transition));

            if (stencil == null)
            {
                Gizmo.INSTANCE.captureVisual(stack);
            }
            else
            {
                Gizmo.INSTANCE.renderStencil(stack);
            }
        }
        finally
        {
            stack.pop();
            RenderSystem.enableDepthTest();
        }

        return true;
    }
}
