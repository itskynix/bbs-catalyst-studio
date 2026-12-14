package mchorse.bbs_mod.ui.film.details;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.api.client.editor.FilmEditorTool;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.cubic.render.LatticeDeform;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormMasking;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ILatticeForm;
import mchorse.bbs_mod.forms.forms.ValueLattice;
import mchorse.bbs_mod.forms.forms.utils.FormMask;
import mchorse.bbs_mod.forms.renderers.LatticeGuide;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.ui.forms.editors.panels.UILatticeFormPanel;
import mchorse.bbs_mod.ui.forms.editors.utils.MaskEditing;
import mchorse.bbs_mod.ui.film.controller.FilmLatticeTool;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.SlicePose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class FilmDetailsGuideTool extends FilmEditorTool
{
    private static final int NONE = -1;
    private static final int POINT = 0;
    private static final int CENTER = 1;
    private static final int SPHERE = 2;
    private static final int SLICE = 3;
    private static final float PICK_RADIUS = 9F;

    private static FilmDetailsGuideTool shown;

    private final UIFilmController controller;

    private UILatticeFormPanel<?> lattice;
    private boolean masking;
    private IEntity entity;
    private String path = "";

    private final Matrix4f view = new Matrix4f();
    private boolean viewReady;

    private int dragging = NONE;
    private boolean draggingMask;
    private int point;
    private float depth;
    private final Vector3f start = new Vector3f();
    private final Vector3f startShift = new Vector3f();
    private float[] startValue;
    private SlicePose startSlice;

    public FilmDetailsGuideTool(UIFilmController controller)
    {
        this.controller = controller;
    }

    public static Matrix4f screen(Matrix4f projection, Matrix4f model)
    {
        Matrix4f matrix = new Matrix4f(projection);

        //? if >=1.21 {
        /*matrix.mul(RenderSystem.getModelViewMatrix());
        *///?}

        return matrix.mul(model);
    }

    public static void renderGuide(IEntity entity, Form root, MatrixStack stack, float transition)
    {
        FilmDetailsGuideTool tool = shown;

        if (tool == null || tool.entity != entity || BBSRendering.isIrisShadowPass() || FormPortals.isPassActive()
            || BBSModClient.getVideoRecorder().isRecording() || !(MinecraftClient.getInstance().currentScreen instanceof UIScreen))
        {
            return;
        }

        tool.render(root, stack, transition);
    }

    private void render(Form root, MatrixStack stack, float transition)
    {
        Form form = this.path.isEmpty() ? root : FormUtils.getForm(root, this.path);

        if (form == null)
        {
            return;
        }

        MatrixCache cache = FormUtilsClient.getRenderer(root).collectMatrices(this.entity, transition);
        Matrix4f frame = cache.get(this.path) == null ? null : cache.get(this.path).matrix();

        stack.push();

        if (frame != null)
        {
            MatrixStackUtils.multiply(stack, frame);
        }

        Matrix4f model = stack.peek().getPositionMatrix();

        this.view.set(screen(this.controller.panel.lastProjection, model));
        this.viewReady = true;

        float handle = this.handleSize(model);

        if (this.masking)
        {
            MaskEditing.setView(this.view, this.viewport());

            if (form.isSlicing())
            {
                Vector3f center = FormMasking.sliceCenter(form);

                FormMasking.renderSliceGuide(stack, form, handle);
                RenderSystem.disableDepthTest();
                Draw.renderBox(stack, center.x - handle, center.y - handle, center.z - handle, handle * 2F, handle * 2F, handle * 2F, 1F, 0.85F, 0.1F);
                RenderSystem.enableDepthTest();
            }
            else if (form.mask.type.get() != FormMask.NONE)
            {
                FormMasking.renderGuide(stack, form.mask, handle);
            }
        }

        if (this.lattice != null && form instanceof ILatticeForm latticed
            && (latticed.getLattice().enabled.get() || latticed.getLattice().bulgeEnabled.get()))
        {
            LatticeGuide.render(stack, latticed, this.lattice.getSelected(), this.lattice.getGizmoMode() == UILatticeFormPanel.GIZMO_CENTER);
        }

        stack.pop();
    }

    private float handleSize(Matrix4f model)
    {
        Matrix4f eye = new Matrix4f();

        //? if >=1.21 {
        /*eye.set(RenderSystem.getModelViewMatrix());
        *///?}

        Vector3f position = eye.mul(model).getTranslation(new Vector3f());

        return 0.012F * Math.max(0.5F, position.length());
    }

    private boolean find()
    {
        UICharacterDetails details = this.controller.panel.characterDetails;

        if (details == null || !details.canBeSeen() || this.controller.isControlling())
        {
            return false;
        }

        UILatticeFormPanel<?> lattice = FilmLatticeTool.isShowing() ? null : details.getLatticeGuide();
        boolean masking = details.isMaskGuideOpen();
        IEntity entity = this.controller.getCurrentEntity();

        if ((lattice == null && !masking) || entity == null || entity.getForm() == null)
        {
            return false;
        }

        this.lattice = lattice;
        this.masking = masking;
        this.entity = entity;
        this.path = details.getPath();

        return this.getForm() != null;
    }

    private Form getForm()
    {
        Form root = this.entity == null ? null : this.entity.getForm();

        return root == null || this.path.isEmpty() ? root : FormUtils.getForm(root, this.path);
    }

    @Override
    public void updateTool(UIContext context)
    {
        shown = null;

        if (!this.find())
        {
            this.stopTool();

            this.entity = null;
            this.viewReady = false;

            return;
        }

        shown = this;

        Form form = this.getForm();

        if (this.masking && this.dragging == NONE && !form.isSlicing() && form.mask.type.get() != FormMask.NONE)
        {
            this.editMask(form, () -> MaskEditing.update(context, form.mask));
        }

        if (this.dragging != NONE)
        {
            this.drag(context.mouseX, context.mouseY);
        }
    }

    private Area viewport()
    {
        return this.controller.panel.preview.getViewport();
    }

    private Vector4f project(Vector3f point)
    {
        Vector4f clip = this.view.transform(new Vector4f(point.x, point.y, point.z, 1F));

        if (clip.w <= 0F)
        {
            return null;
        }

        Area area = this.viewport();

        clip.div(clip.w);

        return new Vector4f(area.x + (clip.x * 0.5F + 0.5F) * area.w, area.y + (1F - (clip.y * 0.5F + 0.5F)) * area.h, clip.z, 1F);
    }

    private float distance(UIContext context, Vector4f screen)
    {
        float dx = screen.x - context.mouseX;
        float dy = screen.y - context.mouseY;

        return dx * dx + dy * dy;
    }

    @Override
    public boolean click(UIContext context)
    {
        if (shown != this || !this.viewReady || !this.viewport().isInside(context))
        {
            return false;
        }

        Form form = this.getForm();

        if (form == null)
        {
            return false;
        }

        if (this.masking && !form.isSlicing() && form.mask.isActive())
        {
            boolean[] handled = {false};

            this.editMask(form, () -> handled[0] = MaskEditing.mouseClicked(context, form.mask));

            if (handled[0])
            {
                this.draggingMask = MaskEditing.isDragging();
                this.controller.panel.characterDetails.holdCommit(this.draggingMask);

                return true;
            }
        }

        if (context.mouseButton != 0)
        {
            return false;
        }

        if (this.masking && form.isSlicing() && this.grab(context, FormMasking.sliceCenter(form)))
        {
            this.dragging = SLICE;
            this.startSlice = form.slicePose.get().copy();
            this.controller.panel.characterDetails.holdCommit(true);

            return true;
        }

        return this.lattice != null && form instanceof ILatticeForm latticed && this.clickLattice(context, latticed);
    }

    private boolean grab(UIContext context, Vector3f position)
    {
        Vector4f screen = position == null ? null : this.project(position);

        if (screen == null || this.distance(context, screen) > PICK_RADIUS * PICK_RADIUS)
        {
            return false;
        }

        this.depth = screen.z;
        this.start.set(position);

        return true;
    }

    private boolean clickLattice(UIContext context, ILatticeForm form)
    {
        ValueLattice lattice = form.getLattice();
        int mode = this.lattice.getGizmoMode();

        if (mode == UILatticeFormPanel.GIZMO_SPHERE)
        {
            float[] sphere = lattice.bulge.get();

            if (!lattice.bulgeEnabled.get() || !this.grab(context, new Vector3f(sphere[0], sphere[1], sphere[2])))
            {
                return false;
            }

            this.dragging = SPHERE;
            this.startValue = sphere.clone();
        }
        else if (mode == UILatticeFormPanel.GIZMO_CENTER)
        {
            Vector3f[] box = LatticeDeform.box(form);

            if (!lattice.enabled.get() || box == null || !this.grab(context, new Vector3f(box[0]).add(box[1]).mul(0.5F)))
            {
                return false;
            }

            float[] center = lattice.center.get();

            this.dragging = CENTER;
            this.startValue = center != null && center.length >= 3 ? center.clone() : new float[3];
            this.startShift.set(lattice.shiftX.get(), lattice.shiftY.get(), lattice.shiftZ.get());
        }
        else
        {
            Vector3f[] points = lattice.enabled.get() ? LatticeGuide.points(form) : null;
            int best = NONE;
            float distance = PICK_RADIUS * PICK_RADIUS;

            for (int i = 0; points != null && i < points.length; i++)
            {
                Vector4f screen = this.project(points[i]);

                if (screen != null && this.distance(context, screen) <= distance)
                {
                    distance = this.distance(context, screen);
                    best = i;
                }
            }

            if (best == NONE || !this.grab(context, points[best]))
            {
                return false;
            }

            this.lattice.select(best);
            this.dragging = POINT;
            this.point = best;
            this.startValue = lattice.points.get().clone();
        }

        this.controller.panel.characterDetails.holdCommit(true);

        return true;
    }

    @Override
    public boolean release(UIContext context)
    {
        if (this.dragging == NONE && !this.draggingMask)
        {
            return false;
        }

        this.stopTool();

        return true;
    }

    @Override
    public void stopTool()
    {
        if (this.draggingMask)
        {
            MaskEditing.mouseReleased();
        }

        if (this.dragging != NONE || this.draggingMask)
        {
            this.dragging = NONE;
            this.draggingMask = false;
            this.controller.panel.characterDetails.holdCommit(false);
        }
    }

    private boolean isKeyed(String property)
    {
        Replay replay = this.controller.panel.replayEditor.getReplay();
        KeyframeChannel<?> channel = replay == null ? null : replay.properties.get(TrackId.property(this.path, property));

        return channel != null && !channel.isEmpty();
    }

    @SuppressWarnings("unchecked")
    private <T> void key(String property, T value)
    {
        Replay replay = this.controller.panel.replayEditor.getReplay();
        KeyframeChannel<T> channel = (KeyframeChannel<T>) replay.properties.get(TrackId.property(this.path, property));

        channel.insert(replay.getTick(this.controller.panel.getCursor()), value);
    }

    private void drag(int mouseX, int mouseY)
    {
        Area area = this.viewport();
        Form form = this.getForm();
        Form working = this.controller.panel.characterDetails.getWorkingForm();

        if (form == null || working == null || area.w <= 0 || area.h <= 0)
        {
            return;
        }

        float nx = (mouseX - area.x) / (float) area.w * 2F - 1F;
        float ny = 1F - (mouseY - area.y) / (float) area.h * 2F;
        Vector4f world = new Matrix4f(this.view).invert().transform(new Vector4f(nx, ny, this.depth, 1F));

        if (world.w == 0F)
        {
            return;
        }

        world.div(world.w);

        Vector3f delta = new Vector3f(world.x, world.y, world.z).sub(this.start);

        if (this.dragging == SLICE)
        {
            SlicePose pose = this.startSlice.copy();

            pose.translate.add(delta);
            form.slicePose.set(pose);

            if (this.isKeyed("slice_pose"))
            {
                this.key("slice_pose", pose.copy());
            }
            else
            {
                working.slicePose.set(pose.copy());
            }

            return;
        }

        if (!(form instanceof ILatticeForm live) || !(working instanceof ILatticeForm base))
        {
            return;
        }

        float[] value = this.startValue.clone();

        if (this.dragging == CENTER && !this.isKeyed("lattice_center"))
        {
            Vector3f shift = new Vector3f(this.startShift).add(delta);

            for (ValueLattice lattice : new ValueLattice[] {live.getLattice(), base.getLattice()})
            {
                lattice.shiftX.set(shift.x);
                lattice.shiftY.set(shift.y);
                lattice.shiftZ.set(shift.z);
            }

            return;
        }

        int slot = this.dragging == POINT ? live.getLattice().slot(this.point) * 3 : 0;

        value[slot] += delta.x;
        value[slot + 1] += delta.y;
        value[slot + 2] += delta.z;

        if (this.dragging == POINT)
        {
            live.getLattice().points.set(value.clone());

            if (this.isKeyed("lattice_points"))
            {
                this.key("lattice_points", value);
            }
            else
            {
                base.getLattice().points.set(value);
            }
        }
        else if (this.dragging == SPHERE)
        {
            live.getLattice().bulge.set(value.clone());

            if (this.isKeyed("lattice_bulge"))
            {
                this.key("lattice_bulge", value);
            }
            else
            {
                base.getLattice().bulge.set(value);
            }
        }
        else
        {
            live.getLattice().center.set(value.clone());
            this.key("lattice_center", value);
        }
    }

    private void editMask(Form form, Runnable edit)
    {
        Form working = this.controller.panel.characterDetails.getWorkingForm();

        if (working == null)
        {
            return;
        }

        FormMask mask = form.mask;
        float offsetX = mask.offsetX.get();
        float offsetY = mask.offsetY.get();
        float offsetZ = mask.offsetZ.get();
        float width = mask.width.get();
        float height = mask.height.get();
        float radius = mask.radius.get();
        float rotation = form.maskRotationZ.get();
        String points = mask.points.get();

        edit.run();

        if (offsetX != mask.offsetX.get() || offsetY != mask.offsetY.get() || offsetZ != mask.offsetZ.get())
        {
            working.mask.offsetX.set(mask.offsetX.get());
            working.mask.offsetY.set(mask.offsetY.get());
            working.mask.offsetZ.set(mask.offsetZ.get());
        }

        if (width != mask.width.get() || height != mask.height.get())
        {
            working.mask.width.set(mask.width.get());
            working.mask.height.set(mask.height.get());
        }

        if (radius != mask.radius.get())
        {
            working.mask.radius.set(mask.radius.get());
        }

        if (!points.equals(mask.points.get()))
        {
            working.mask.points.set(mask.points.get());
        }

        if (rotation != form.maskRotationZ.get())
        {
            if (this.isKeyed("mask_rotation_z"))
            {
                this.key("mask_rotation_z", form.maskRotationZ.get());
            }
            else
            {
                working.maskRotationZ.set(form.maskRotationZ.get());
            }
        }
    }
}
