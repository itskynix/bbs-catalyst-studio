package mchorse.bbs_mod.ui.forms.editors.utils;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormMasking;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormMask;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.forms.ILatticeForm;
import mchorse.bbs_mod.forms.renderers.LatticeGuide;
import mchorse.bbs_mod.forms.renderers.VehicleCameraGuide;
import mchorse.bbs_mod.forms.renderers.VehicleSeats;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMaskFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UILatticeFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIVehicleIkFormPanel;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

import java.util.function.Supplier;

public class UIPickableFormRenderer extends UIFormRenderer implements GizmoViewport
{
    public UIFormEditor formEditor;

    private boolean update;

    private StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private StencilMap stencilMap = new StencilMap();

    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    private IEntity target;
    private Supplier<Boolean> renderForm;

    public UIPickableFormRenderer(UIFormEditor formEditor)
    {
        this.formEditor = formEditor;
    }

    public void updatable()
    {
        this.update = true;
    }

    public StencilFormFramebuffer getStencil()
    {
        return this.stencil;
    }

    public void setRenderForm(Supplier<Boolean> renderForm)
    {
        this.renderForm = renderForm;
    }

    public IEntity getTargetEntity()
    {
        return this.target == null ? this.entity : this.target;
    }

    public void setTarget(IEntity target)
    {
        this.target = target;
    }

    private void ensureFramebuffer()
    {
        this.stencil.setup(Link.bbs("stencil_form"));
        this.stencil.resizeGUI(this.area.w, this.area.h);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.ensureFramebuffer();
    }

    private boolean isEditingMask()
    {
        Form edited = this.formEditor.form;

        return edited != null && edited.mask.isActive()
            && this.formEditor.editor != null && this.formEditor.editor.view instanceof UIMaskFormPanel;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.isEditingMask() && MaskEditing.mouseClicked(context, this.formEditor.form.mask))
        {
            return true;
        }

        if (this.formEditor.editor != null && this.formEditor.editor.view instanceof UILatticeFormPanel lattice && lattice.pickPoint(context))
        {
            return true;
        }

        if (this.formEditor.clickViewport(context, this.stencil))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (MaskEditing.isDragging())
        {
            MaskEditing.mouseReleased();

            return true;
        }

        if (this.gizmo.mouseReleased(context))
        {
            return true;
        }

        return super.subMouseReleased(context);
    }

    public GizmoInteraction getGizmoInteraction()
    {
        return this.gizmo;
    }

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.stencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.camera.projection;
    }

    @Override
    public Area getGizmoArea()
    {
        return this.area;
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        return this.formEditor.startGizmo(context, stencilIndex);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        this.formEditor.pickFormFromRenderer(new Pair<>(form, bone));
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        this.formEditor.preFormRender(context, this.form);

        FormPortals.ensureStencil(true);

        FormRenderingContext formContext = new FormRenderingContext()
            .set(FormRenderType.PREVIEW, this.target == null ? this.entity : this.target, context.batcher.getContext().getMatrices(), LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, context.getTransition())
            .camera(this.camera)
            .modelRenderer(context.getTick());

        if (this.renderForm == null || this.renderForm.get())
        {
            FormTranslucentQueue.begin();
            FormUtilsClient.render(this.form, formContext);
            FormTranslucentQueue.flush();

            if (this.form.hitbox.get())
            {
                this.renderFormHitbox(context);
            }

            this.renderMaskGuide(context);
            this.renderVehicleCameraGuide(context);
            this.renderLatticeGuide(context);
        }

        Gizmo.INSTANCE.setViewportHeight(this.area.h);

        this.renderAxes(context);

        if (this.area.isInside(context))
        {
            GlStateManager._disableScissorTest();

            this.stencilMap.setup();
            this.stencil.apply();

            FormUtilsClient.render(this.form, formContext.stencilMap(this.stencilMap));

            Matrix4f matrix = this.formEditor.getOrigin(context.getTransition());
            MatrixStack stack = context.render.batcher.getContext().getMatrices();

            stack.push();

            if (matrix != null)
            {
                MatrixStackUtils.multiply(stack, MatrixStackUtils.stripScale(matrix));
            }

            Gizmo.INSTANCE.reorientForSpace(stack, this.formEditor.getGizmoSpace(), this.camera.view, this.getSceneAxes());

            if (!UIBaseMenu.isHideGizmoHeld())
            {
                Gizmo.INSTANCE.renderStencil(context.batcher.getContext().getMatrices());
            }

            stack.pop();

            this.stencil.pickGUI(context, this.area, BBSSettings.gizmoHoverTolerance.get(), Gizmo.STENCIL_MAX);
            this.stencil.unbind(this.stencilMap);

            MinecraftClient.getInstance().getFramebuffer().beginWrite(true);

            GlStateManager._enableScissorTest();
        }
        else
        {
            this.stencil.clearPicking();
        }

        this.gizmo.update(context);
    }

    private void renderAxes(UIContext context)
    {
        Matrix4f matrix = this.formEditor.getOrigin(context.getTransition());
        MatrixStack stack = context.render.batcher.getContext().getMatrices();

        stack.push();

        if (matrix != null)
        {
            MatrixStackUtils.multiply(stack, MatrixStackUtils.stripScale(matrix));
        }

        Gizmo.INSTANCE.reorientForSpace(stack, this.formEditor.getGizmoSpace(), this.camera.view, this.getSceneAxes());

        if (UIBaseMenu.shouldRenderAxes())
        {
            RenderSystem.disableDepthTest();
            Gizmo.INSTANCE.render(stack);
            RenderSystem.enableDepthTest();
        }

        stack.pop();
    }

    private void renderMaskGuide(UIContext context)
    {
        Form edited = this.formEditor.form;

        if (edited == null || this.formEditor.editor == null || (!edited.mask.isSlicing() && edited.mask.type.get() == FormMask.NONE))
        {
            return;
        }

        Matrix4f matrix = this.formEditor.editor.getBodyPartGizmoOrigin(context.getTransition(), TransformSpace.LOCAL);

        if (matrix == null || matrix == Matrices.EMPTY_4F)
        {
            return;
        }

        MatrixStack stack = context.batcher.getContext().getMatrices();

        stack.push();
        MatrixStackUtils.multiply(stack, matrix);

        double dx = this.camera.position.x - this.pos.x;
        double dy = this.camera.position.y - this.pos.y;
        double dz = this.camera.position.z - this.pos.z;
        float handle = 0.012F * (float) Math.max(0.5D, Math.sqrt(dx * dx + dy * dy + dz * dz));

        MaskEditing.setView(new Matrix4f(this.camera.projection).mul(stack.peek().getPositionMatrix()), this.area);

        if (this.isEditingMask())
        {
            MaskEditing.update(context, edited.mask);
        }

        if (edited.mask.isSlicing())
        {
            FormMasking.renderSliceGuide(stack, edited, handle);
        }
        else
        {
            FormMasking.renderGuide(stack, edited.mask, handle);
        }

        stack.pop();
    }

    private void renderLatticeGuide(UIContext context)
    {
        if (this.formEditor.editor != null && this.formEditor.editor.view instanceof UILatticeFormPanel panel
            && this.formEditor.form instanceof ILatticeForm form && (form.getLattice().enabled.get() || form.getLattice().bulgeEnabled.get()))
        {
            Matrix4f matrix = this.formEditor.editor.getBodyPartGizmoOrigin(context.getTransition(), TransformSpace.LOCAL);
            MatrixStack stack = context.batcher.getContext().getMatrices();

            stack.push();

            if (matrix != null && matrix != Matrices.EMPTY_4F)
            {
                MatrixStackUtils.multiply(stack, matrix);
            }

            panel.setView(new Matrix4f(this.camera.projection).mul(stack.peek().getPositionMatrix()), this.area);
            LatticeGuide.render(stack, form, panel.getSelected(), panel.getGizmoMode() == UILatticeFormPanel.GIZMO_CENTER);
            stack.pop();
        }
    }

    private void renderVehicleCameraGuide(UIContext context)
    {
        if (this.formEditor.editor != null && this.formEditor.editor.view instanceof UIVehicleIkFormPanel panel
            && this.formEditor.form instanceof ModelForm form && form.vehicleIk.get())
        {
            Matrix4f matrix = this.formEditor.editor.getBodyPartGizmoOrigin(context.getTransition(), TransformSpace.LOCAL);
            MatrixStack stack = context.batcher.getContext().getMatrices();

            stack.push();

            if (matrix != null && matrix != Matrices.EMPTY_4F)
            {
                MatrixStackUtils.multiply(stack, matrix);
            }

            VehicleSeats.renderGuide(stack, form, panel.getGizmoSeat());

            if (form.driverCamera.get())
            {
                VehicleCameraGuide.render(stack, form);
            }

            stack.pop();
        }
    }

    private void renderFormHitbox(UIContext context)
    {
        float hitboxW = this.form.hitboxWidth.get();
        float hitboxH = this.form.hitboxHeight.get();
        float eyeHeight = hitboxH * this.form.hitboxEyeHeight.get();

        final float thickness = 0.01F;
        Draw.renderBox(context.batcher.getContext().getMatrices(), -thickness, -thickness + eyeHeight, -thickness, thickness, thickness, 2F, 1F, 0F, 0F);

        Draw.renderBox(context.batcher.getContext().getMatrices(), -hitboxW / 2, 0, -hitboxW / 2, hitboxW, hitboxH, hitboxW);
    }

    @Override
    protected void update()
    {
        super.update();

        if (this.update && this.form != null)
        {
            this.form.update(this.entity);
        }
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        this.gizmo.renderSphereHighlight(context);
        this.gizmo.renderReadout(context);

        if (!this.stencil.hasPicked())
        {
            if (this.formEditor.isBonePicking() && this.area.isInside(context))
            {
                context.batcher.textCard(UIKeys.BONE_PICKER_CLICK_BONE.get(), context.mouseX + 12, context.mouseY + 8);
            }

            return;
        }

        Pair<Form, String> pair = this.stencil.getPicked();

        this.stencil.renderPreview(context, this.area);

        if (pair != null && pair.a != null)
        {
            String label = pair.a.getFormIdOrName();

            if (!pair.b.isEmpty())
            {
                label += " - " + pair.b;
            }

            context.batcher.textCard(label, context.mouseX + 12, context.mouseY + 8);
        }
    }

    @Override
    protected void renderGrid(UIContext context)
    {
        if (this.renderForm == null || this.renderForm.get())
        {
            super.renderGrid(context);
        }
    }
}
