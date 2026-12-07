package mchorse.bbs_mod.ui.model_editor;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.utils.UIFormRenderer;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.model_editor.paint.ModelUVRaycaster;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.bones.UIBonePicker;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIModelEditorRenderer extends UIFormRenderer implements GizmoViewport, UIBonePicker.Viewport
{
    private static final float FIRST_PERSON_NEAR = 0.05F;

    public static final int HOVER_COLOR = Colors.setA(Colors.WHITE, 0.6F);

    private static final float OUTLINE_THICKNESS = 1 / 256F;

    @FunctionalInterface
    public interface Pick
    {
        boolean pick(String bone, int cube);
    }

    public interface PaintHandler
    {
        boolean onPaintPress(int pixelX, int pixelY, boolean altEyedropper);

        boolean onPaintDrag(int pixelX, int pixelY, boolean altEyedropper);

        void onPaintRelease();
    }

    public record Outline(ModelNode node, int color)
    {}

    private final StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private final StencilMap stencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    private MatrixCache bones;

    private float transition;

    private Supplier<ModelSlotTarget> target = () -> null;
    private Pick onPick;

    private Supplier<List<Outline>> outlines = List::of;

    private Supplier<String> selectedBone = () -> null;

    private PaintHandler paintHandler;

    private boolean cubePicking;

    private boolean showSkeleton;
    private boolean texelGrid;

    private boolean paintMode;

    private boolean painting3D;

    private ModelNode hovered;

    private int stencilBase;

    private Consumer<String> bonePicking;

    private String highlighted;

    private int proceduralPreview = -1;

    public void setProceduralPreview(int preview)
    {
        if (this.proceduralPreview == preview) return;
        this.proceduralPreview = preview;
        this.entity.setHeadYaw(0F);
        this.entity.setPitch(0F);
        this.entity.setSwimming(false);
        this.entity.setLeaningPitch(0F);
        this.entity.getLimbAnimator().setSpeed(0F);
        for (int i = 0; i < 7; i++) this.entity.update();
    }

    private boolean firstPerson;
    private boolean firstPersonShown;

    private float orbitFov;
    private float orbitNear;

    private static final Map<EquipmentSlot, Item> EQUIPMENT = Map.of(
        EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD,
        EquipmentSlot.OFFHAND, Items.NETHERITE_SWORD,
        EquipmentSlot.HEAD, Items.TURTLE_HELMET,
        EquipmentSlot.CHEST, Items.GOLDEN_CHESTPLATE,
        EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS,
        EquipmentSlot.FEET, Items.NETHERITE_BOOTS
    );

    public void setEquipment(boolean armor, boolean items)
    {
        for (Map.Entry<EquipmentSlot, Item> entry : EQUIPMENT.entrySet())
        {
            //? if >=1.21
            /*boolean worn = entry.getKey().getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? armor : items;*/
            //? if <1.21
            boolean worn = entry.getKey().getType() == EquipmentSlot.Type.ARMOR ? armor : items;

            this.entity.setEquipmentStack(entry.getKey(), worn ? new ItemStack(entry.getValue()) : ItemStack.EMPTY);
        }
    }

    public UIModelEditorRenderer target(Supplier<ModelSlotTarget> target)
    {
        this.target = target;

        return this;
    }

    public UIModelEditorRenderer onPick(Pick callback)
    {
        this.onPick = callback;

        return this;
    }

    public UIModelEditorRenderer outlines(Supplier<List<Outline>> outlines)
    {
        this.outlines = outlines;

        return this;
    }

    public UIModelEditorRenderer selectedBone(Supplier<String> selectedBone)
    {
        this.selectedBone = selectedBone;

        return this;
    }

    public UIModelEditorRenderer paintHandler(PaintHandler handler)
    {
        this.paintHandler = handler;

        return this;
    }

    public void setCubePicking(boolean cubePicking)
    {
        this.cubePicking = cubePicking;
        this.hovered = null;
    }

    public void setAnimationPreview(Animation animation, float tick)
    {
        if (FormUtilsClient.getRenderer(this.form) instanceof ModelFormRenderer renderer)
        {
            renderer.setPreviewAnimation(animation, tick);
        }
    }

    public void clearAnimationPreview()
    {
        if (FormUtilsClient.getRenderer(this.form) instanceof ModelFormRenderer renderer)
        {
            renderer.clearPreviewAnimation();
        }
    }

    public void setTexelGrid(boolean texelGrid)
    {
        this.texelGrid = texelGrid;
    }

    public void setShowSkeleton(boolean showSkeleton)
    {
        this.showSkeleton = showSkeleton;
    }

    public void setPaintMode(boolean paintMode)
    {
        this.paintMode = paintMode;

        if (!paintMode)
        {
            this.painting3D = false;
        }
    }

    public void highlight(String bone)
    {
        if (bone != null && !bone.isEmpty())
        {
            this.highlighted = bone;
        }
    }

    public boolean isFirstPerson()
    {
        return this.firstPerson;
    }

    public void setFirstPerson(boolean firstPerson)
    {
        if (this.firstPerson == firstPerson)
        {
            return;
        }

        this.firstPerson = firstPerson;

        if (firstPerson)
        {
            this.orbitFov = this.camera.fov;
            this.orbitNear = this.camera.near;
        }
        else
        {
            this.camera.fov = this.orbitFov;
            this.camera.near = this.orbitNear;
        }

        this.gizmo.stop();
        this.stencil.clearPicking();
    }

    @Override
    public void startPicking(Consumer<String> callback)
    {
        this.stopPicking();
        this.bonePicking = callback;
    }

    @Override
    public void stopPicking()
    {
        Consumer<String> callback = this.bonePicking;

        this.bonePicking = null;

        if (callback != null)
        {
            callback.accept(null);
        }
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
        ModelSlotTarget target = this.shownTarget();

        if (target == null)
        {
            return false;
        }

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, target.editor(), this.buildGizmoDrag(target));
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        if (this.onPick != null && form == this.form && bone != null && !bone.isEmpty())
        {
            this.pickAt(context, bone);
        }
    }

    private boolean pickAt(UIContext context, String bone)
    {
        int cube = -1;
        Model model = this.cubePicking ? this.cubicModel() : null;
        ModelGroup group = model == null ? null : this.hoveredGroup(model);

        if (group != null)
        {
            bone = group.id;
            cube = Window.isShiftPressed() ? -1 : this.pickCube(context, group);
        }

        return this.onPick.pick(bone, cube);
    }

    private Model cubicModel()
    {
        FormRenderer renderer = FormUtilsClient.getRenderer(this.form);

        if (renderer instanceof ModelFormRenderer model && model.getModel() != null && model.getModel().model instanceof Model cubic)
        {
            return cubic;
        }

        return null;
    }

    private ModelGroup hoveredGroup(Model model)
    {
        Pair<Form, String> pair = this.stencil.hasPicked() ? this.stencil.getPicked() : null;

        if (pair == null || pair.a != this.form)
        {
            return null;
        }

        int index = this.stencil.getIndex() - this.stencilBase;
        List<ModelGroup> groups = model.getOrderedGroups();

        return index >= 0 && index < groups.size() ? groups.get(index) : null;
    }

    private int pickCube(UIContext context, ModelGroup group)
    {
        MatrixCacheEntry entry = this.boneEntry(group.id);

        if (entry == null)
        {
            return -1;
        }

        Vector3f offset = new Vector3f();
        Vector3f direction = CameraUtils.getMouseRay(this.camera.projection, this.camera.view, context.mouseX, context.mouseY, this.area.x, this.area.y, this.area.w, this.area.h, offset);
        Vector3d position = new Vector3d(this.camera.position).add(offset);
        Matrix4f toForm = this.toSceneMatrix(new Matrix4f()).invert();
        Vector3f origin = toForm.transformPosition(new Vector3f((float) position.x, (float) position.y, (float) position.z));

        toForm.transformDirection(direction);

        return ModelCubeFrames.pick(entry, group, origin, direction);
    }

    private ModelUVRaycaster.Hit raycastPaint(UIContext context)
    {
        Model model = this.cubicModel();

        if (model == null || this.bones == null)
        {
            return null;
        }

        Vector3f offset = new Vector3f();
        Vector3f direction = CameraUtils.getMouseRay(this.camera.projection, this.camera.view, context.mouseX, context.mouseY, this.area.x, this.area.y, this.area.w, this.area.h, offset);
        Vector3d position = new Vector3d(this.camera.position).add(offset);
        Matrix4f toForm = this.toSceneMatrix(new Matrix4f()).invert();
        Vector3f origin = toForm.transformPosition(new Vector3f((float) position.x, (float) position.y, (float) position.z));

        toForm.transformDirection(direction);

        return ModelUVRaycaster.raycast(model, this.bones, origin, direction, model.textureWidth, model.textureHeight);
    }

    private ModelNode hoveredNode(UIContext context)
    {
        Model model = this.cubePicking && this.area.isInside(context) ? this.cubicModel() : null;
        ModelGroup group = model == null ? null : this.hoveredGroup(model);

        if (group == null)
        {
            return null;
        }

        if (Window.isShiftPressed())
        {
            return ModelNode.group(group.id);
        }

        int cube = this.pickCube(context, group);

        return cube < 0 ? null : ModelNode.cube(group.id, cube);
    }

    private void renderOutlines(UIContext context)
    {
        List<Outline> outlines = this.outlines.get();

        if (outlines.isEmpty() && this.hovered == null)
        {
            return;
        }

        Model model = this.cubicModel();

        if (model == null || this.bones == null)
        {
            return;
        }

        MatrixStack stack = context.render.batcher.getContext().getMatrices();

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        for (Outline outline : outlines)
        {
            this.renderOutline(stack, model, outline.node(), outline.color());
        }

        if (this.hovered != null && this.hovered.isGroup())
        {
            this.renderSubtreeOutline(stack, model, model.getGroup(this.hovered.group()), HOVER_COLOR);
        }
        else if (this.hovered != null)
        {
            this.renderOutline(stack, model, this.hovered, HOVER_COLOR);
        }

        RenderSystem.depthMask(true);
    }

    private void renderSkeletonOverlay(UIContext context)
    {
        if (!this.showSkeleton || this.firstPerson || this.bones == null)
        {
            return;
        }

        Model model = this.cubicModel();

        if (model == null)
        {
            return;
        }

        MatrixStack stack = context.render.batcher.getContext().getMatrices();
        String activeBone = this.selectedBone.get();
        Vector3f childPos = new Vector3f();
        Vector3f parentPos = new Vector3f();

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (ModelGroup group : model.getOrderedGroups())
        {
            if (!group.visible)
            {
                continue;
            }

            MatrixCacheEntry entry = this.boneEntry(group.id);

            if (entry == null)
            {
                continue;
            }

            entry.matrix().getTranslation(childPos);

            boolean isSelected = group.id.equals(activeBone);
            float r = isSelected ? 1F : 0.35F;
            float g = isSelected ? 0.72F : 0.85F;
            float b = isSelected ? 0.2F : 0.98F;
            float jointRadius = isSelected ? 0.03F : 0.02F;

            if (group.parent != null)
            {
                MatrixCacheEntry parentEntry = this.boneEntry(group.parent.id);

                if (parentEntry != null)
                {
                    parentEntry.matrix().getTranslation(parentPos);
                    Draw.fillBoxAlong(builder, stack, parentPos.x, parentPos.y, parentPos.z, childPos.x, childPos.y, childPos.z, 0.012F, r, g, b, 0.75F);
                }
            }

            stack.push();
            stack.translate(childPos.x, childPos.y, childPos.z);
            Draw.sphere(builder, stack, jointRadius, 6, 8, r, g, b, 0.92F);
            stack.pop();
        }

        Bufs.draw(builder);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    private void renderTexelGrid(UIContext context)
    {
        if (!this.texelGrid || this.firstPerson || this.bones == null)
        {
            return;
        }

        Model model = this.cubicModel();

        if (model == null)
        {
            return;
        }

        MatrixStack stack = context.render.batcher.getContext().getMatrices();
        float t = 0.0005F;
        float step = 1F / 16F;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.depthMask(false);

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (ModelGroup group : model.getOrderedGroups())
        {
            MatrixCacheEntry entry = this.boneEntry(group.id);

            if (!group.visible || entry == null)
            {
                continue;
            }

            for (ModelCube cube : group.cubes)
            {
                Vector3f min = ModelCubeFrames.boxMin(cube, new Vector3f());
                Vector3f max = ModelCubeFrames.boxMax(cube, new Vector3f());

                stack.push();
                MatrixStackUtils.multiply(stack, ModelCubeFrames.cubeFrame(ModelCubeFrames.groupFrame(entry, group), cube));

                for (int face = 0; face < 2; face++)
                {
                    float fx = face == 0 ? min.x : max.x;
                    float fy = face == 0 ? min.y : max.y;
                    float fz = face == 0 ? min.z : max.z;

                    for (float z = min.z + step; z < max.z - 0.0001F; z += step)
                    {
                        Draw.fillBox(builder, stack, fx - t, min.y, z - t, fx + t, max.y, z + t, 1F, 1F, 1F, 0.35F);
                    }

                    for (float y = min.y + step; y < max.y - 0.0001F; y += step)
                    {
                        Draw.fillBox(builder, stack, fx - t, y - t, min.z, fx + t, y + t, max.z, 1F, 1F, 1F, 0.35F);
                        Draw.fillBox(builder, stack, min.x, y - t, fz - t, max.x, y + t, fz + t, 1F, 1F, 1F, 0.35F);
                    }

                    for (float x = min.x + step; x < max.x - 0.0001F; x += step)
                    {
                        Draw.fillBox(builder, stack, x - t, fy - t, min.z, x + t, fy + t, max.z, 1F, 1F, 1F, 0.35F);
                        Draw.fillBox(builder, stack, x - t, min.y, fz - t, x + t, max.y, fz + t, 1F, 1F, 1F, 0.35F);
                    }
                }

                stack.pop();
            }
        }

        Bufs.draw(builder);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private void renderSubtreeOutline(MatrixStack stack, Model model, ModelGroup group, int color)
    {
        if (group == null)
        {
            return;
        }

        for (int i = 0; i < group.cubes.size(); i++)
        {
            this.renderOutline(stack, model, ModelNode.cube(group.id, i), color);
        }

        for (ModelGroup child : group.children)
        {
            this.renderSubtreeOutline(stack, model, child, color);
        }
    }

    private void renderOutline(MatrixStack stack, Model model, ModelNode node, int color)
    {
        ModelGroup group = model.getGroup(node.group());
        MatrixCacheEntry entry = group == null ? null : this.boneEntry(group.id);

        if (entry == null || node.cube() < 0 || node.cube() >= group.cubes.size())
        {
            return;
        }

        ModelCube cube = group.cubes.get(node.cube());
        Vector3f min = ModelCubeFrames.boxMin(cube, new Vector3f());
        Vector3f max = ModelCubeFrames.boxMax(cube, new Vector3f());

        stack.push();
        MatrixStackUtils.multiply(stack, ModelCubeFrames.cubeFrame(ModelCubeFrames.groupFrame(entry, group), cube));
        Draw.renderBox(stack, min.x, min.y, min.z, max.x - min.x, max.y - min.y, max.z - min.z, Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color), OUTLINE_THICKNESS);
        stack.pop();
    }

    private ModelSlotTarget shownTarget()
    {
        ModelSlotTarget target = this.target.get();

        if (target == null || target.kind().firstPerson != this.firstPerson || target.editor().getTransform() == null)
        {
            return null;
        }

        return this.boneMatrix(target) == null ? null : target;
    }

    private Matrix4f boneMatrix(ModelSlotTarget target)
    {
        MatrixCacheEntry entry = this.boneEntry(target.bone());

        return entry == null ? null : entry.matrix();
    }

    private MatrixCacheEntry boneEntry(String bone)
    {
        return this.bones != null && this.bones.has(bone) ? this.bones.get(bone) : null;
    }

    private MatrixCacheEntry sampleBone(String bone)
    {
        FormRenderer renderer = FormUtilsClient.getRenderer(this.form);

        if (renderer instanceof ModelFormRenderer model && model.getModel() != null)
        {
            model.getModel().clearChannels();
        }

        MatrixCache bones = renderer == null ? null : renderer.collectMatrices(this.entity, this.transition);

        return bones != null && bones.has(bone) ? bones.get(bone) : null;
    }

    private void captureBones(UIContext context)
    {
        FormRenderer renderer = FormUtilsClient.getRenderer(this.form);

        this.transition = context.getTransition();

        if (renderer instanceof ModelFormRenderer model)
        {
            model.setKeepPose(true);
        }

        try
        {
            this.bones = renderer == null ? null : renderer.collectMatrices(this.entity, this.transition);
        }
        finally
        {
            if (renderer instanceof ModelFormRenderer model)
            {
                model.setKeepPose(false);
            }
        }
    }

    private void captureFirstPersonBones(ModelFormRenderer renderer)
    {
        ModelInstance instance = renderer.getModel();

        if (!this.firstPersonShown || instance == null)
        {
            this.bones = null;

            return;
        }

        MatrixCache bones = new MatrixCache();

        instance.captureMatrices(bones);
        this.bones = bones;
    }

    private Matrix4f parentFrame(ModelSlotTarget target)
    {
        Matrix4f frame = new Matrix4f();

        switch (target.kind())
        {
            case FIRST_PERSON_MAIN, FIRST_PERSON_OFF ->
            {
                MatrixStack stack = new MatrixStack();

                ModelFormRenderer.applyFirstPersonArm(stack, !target.kind().offHand);
                stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                frame.set(stack.peek().getPositionMatrix());
            }
            case ITEM_MAIN, ITEM_OFF ->
            {
                Matrix4f bone = this.boneMatrix(target);

                if (bone != null)
                {
                    frame.set(bone).rotateX(MathUtils.PI / 2F).rotateY(MathUtils.PI).translate(0F, 0.125F, 0F);
                }
            }
            case ARMOR ->
            {
                Matrix4f bone = this.boneMatrix(target);

                if (bone != null)
                {
                    frame.set(bone);
                }
            }
            case POSE, ANCHOR ->
            {
                MatrixCacheEntry entry = this.boneEntry(target.bone());

                if (entry != null)
                {
                    frame.set(entry.origin());
                }
            }
        }

        return frame;
    }

    private static Gizmo.HandleMask maskOf(ModelSlotTarget target)
    {
        return target.mask() == null ? Gizmo.HandleMask.ALL : target.mask();
    }

    private Matrix4f origin(ModelSlotTarget target, TransformSpace space, boolean fresh)
    {
        if (target.kind() == ModelSlotKind.POSE || target.kind() == ModelSlotKind.ANCHOR)
        {
            if (fresh && target.apply() != null)
            {
                target.apply().run();
            }

            MatrixCacheEntry entry = fresh ? this.sampleBone(target.bone()) : this.boneEntry(target.bone());

            if (entry == null)
            {
                return new Matrix4f();
            }

            return new Matrix4f(space.placesOnOwnFrame() ? entry.matrix() : entry.origin());
        }

        if (target.kind() == ModelSlotKind.CUBE)
        {
            if (fresh && target.apply() != null)
            {
                target.apply().run();
            }

            Model model = this.cubicModel();
            ModelGroup group = model == null ? null : model.getGroup(target.bone());
            MatrixCacheEntry entry = fresh ? this.sampleBone(target.bone()) : this.boneEntry(target.bone());

            if (entry == null || group == null || target.cube() < 0 || target.cube() >= group.cubes.size())
            {
                return new Matrix4f();
            }

            return ModelCubeFrames.cubeGizmoFrame(ModelCubeFrames.groupFrame(entry, group), group.cubes.get(target.cube()), space.placesOnOwnFrame());
        }

        Transform transform = target.editor().getTransform();
        Matrix4f origin = this.parentFrame(target);

        if (space.placesOnOwnFrame())
        {
            transform.setupMatrix(origin);
        }
        else
        {
            origin.translate(transform.translate);
        }

        if (target.kind().firstPerson)
        {
            Matrix4f bone = this.boneMatrix(target);

            if (bone != null)
            {
                Matrix4f full = this.parentFrame(target);

                transform.setupMatrix(full);
                full.mul(bone);
                origin.setTranslation(full.getTranslation(new Vector3f()));
            }
        }

        return origin;
    }

    public GizmoDrag buildGizmoDrag(ModelSlotTarget target)
    {
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(this.camera, this.area);

        if (drag == null)
        {
            return null;
        }

        Transform transform = target.editor().getTransform();

        drag.setGlobalAxes(this.getSceneAxes());
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(transform, () -> this.toSceneMatrix(this.origin(target, TransformSpace.LOCAL, true)).getTranslation(new Vector3f())));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform, () -> MatrixStackUtils.stripScale(this.toSceneMatrix(this.origin(target, TransformSpace.LOCAL, true)))));
        drag.setAdditiveRotationBase(this.poseRotationBase(target));
        drag.setFrameAxes(
            this.toSceneMatrix(this.origin(target, TransformSpace.LOCAL, true)),
            this.toSceneMatrix(this.origin(target, TransformSpace.PARENT, true))
        );

        return drag;
    }

    private Vector3f poseRotationBase(ModelSlotTarget target)
    {
        if (target.kind() != ModelSlotKind.POSE || !(target.editor().getTransform() instanceof PoseTransform pose))
        {
            return null;
        }

        if (pose.rotationMode == Transform.RotationMode.QUATERNION || pose.fix != 0F)
        {
            return null;
        }

        MatrixCacheEntry entry = this.sampleBone(target.bone());

        return entry == null || entry.evaluatedRotation() == null ? null : new Vector3f(entry.evaluatedRotation()).sub(pose.rotate);
    }

    private void placeGizmo(MatrixStack stack, ModelSlotTarget target)
    {
        TransformSpace space = target.editor().getSpace();

        MatrixStackUtils.multiply(stack, MatrixStackUtils.stripScale(this.origin(target, space, false)));
        Gizmo.INSTANCE.reorientForSpace(stack, space, this.camera.view, this.getSceneAxes());
    }

    private void ensureFramebuffer()
    {
        this.stencil.setup(Link.bbs("stencil_model_editor"));
        this.stencil.resizeGUI(this.area.w, this.area.h);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.ensureFramebuffer();
    }

    @Override
    protected void setupViewport(UIContext context)
    {
        if (this.firstPerson)
        {
            this.camera.setFov(MinecraftClient.getInstance().options.getFov().getValue());
            this.camera.near = FIRST_PERSON_NEAR;
            this.camera.position.set(0, 0, 0);
            this.camera.rotation.set(0, 0, 0);
        }

        super.setupViewport(context);
    }

    @Override
    protected void renderGrid(UIContext context)
    {
        if (!this.firstPerson)
        {
            super.renderGrid(context);
        }
    }

    @Override
    protected void update()
    {
        super.update();

        this.entity.setWorld(MinecraftClient.getInstance().world);
        this.entity.getLimbAnimator().setSpeed(0F);
        this.entity.update();
        if (this.proceduralPreview >= 0)
        {
            float age = this.entity.getAge();
            float speed = this.proceduralPreview == 1 || this.proceduralPreview == 4 ? 1F : 0F;
            this.entity.getLimbAnimator().setSpeed(speed);
            this.entity.getLimbAnimator().updateLimbs(speed, 1F);
            this.entity.setHeadYaw(this.proceduralPreview == 2 ? (float) Math.sin(age * 0.05F) * 60F : 0F);
            this.entity.setPitch(this.proceduralPreview == 2 ? (float) Math.sin(age * 0.08F) * 30F : 0F);
            this.entity.setSwimming(this.proceduralPreview == 4);
            this.entity.setLeaningPitch(this.proceduralPreview == 4 ? 1F : 0F);
            if (this.proceduralPreview == 3 && (int) age % 24 == 0) this.entity.swingArm();
        }

        if (this.form != null)
        {
            this.form.update(this.entity);
        }
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        FormRenderingContext formContext = new FormRenderingContext()
            .set(FormRenderType.PREVIEW, this.entity, context.batcher.getContext().getMatrices(), LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, context.getTransition())
            .camera(this.camera)
            .modelRenderer(context.getTick());

        if (this.firstPerson)
        {
            this.renderFirstPerson(context);
        }
        else
        {
            FormTranslucentQueue.begin();
            FormUtilsClient.render(this.form, formContext);
            FormTranslucentQueue.flush();
            this.captureBones(context);
        }

        this.hovered = this.hoveredNode(context);
        this.renderOutlines(context);
        this.renderSkeletonOverlay(context);
        this.renderTexelGrid(context);

        Gizmo.INSTANCE.setViewportHeight(this.area.h);

        ModelSlotTarget shown = this.shownTarget();

        if (shown != null)
        {
            this.renderAxes(context, shown);
        }

        boolean inside = this.area.isInside(context);

        if (inside || (this.highlighted != null && !this.firstPerson))
        {
            GlStateManager._disableScissorTest();

            this.stencilMap.setup();
            this.stencilBase = this.stencilMap.objectIndex;
            this.stencil.apply();

            if (!this.firstPerson)
            {
                FormUtilsClient.render(this.form, formContext.stencilMap(this.stencilMap));
            }

            if (shown != null && !UIBaseMenu.isHideGizmoHeld())
            {
                MatrixStack stack = context.render.batcher.getContext().getMatrices();

                stack.push();
                this.placeGizmo(stack, shown);
                Gizmo.INSTANCE.renderStencil(stack, maskOf(shown));
                stack.pop();
            }

            if (inside)
            {
                this.stencil.pickGUI(context, this.area, BBSSettings.gizmoHoverTolerance.get(), Gizmo.STENCIL_MAX);
            }
            else
            {
                this.stencil.clearIndex();
            }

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

    private void renderFirstPerson(UIContext context)
    {
        this.firstPersonShown = false;
        this.bones = null;

        if (!(FormUtilsClient.getRenderer(this.form) instanceof ModelFormRenderer renderer))
        {
            return;
        }

        ModelSlotTarget target = this.target.get();
        boolean mainHand = target == null || !target.kind().firstPerson || !target.kind().offHand;
        MatrixStack stack = context.batcher.getContext().getMatrices();

        renderer.ensureAnimator(context.getTransition());

        stack.push();
        ModelFormRenderer.applyFirstPersonArm(stack, mainHand);
        this.firstPersonShown = renderer.renderFirstPersonHand(stack, LightmapTextureManager.pack(15, 15), mainHand ? Hand.MAIN_HAND : Hand.OFF_HAND);
        stack.pop();

        this.captureFirstPersonBones(renderer);
    }

    private void renderAxes(UIContext context, ModelSlotTarget target)
    {
        MatrixStack stack = context.render.batcher.getContext().getMatrices();

        stack.push();
        this.placeGizmo(stack, target);

        if (UIBaseMenu.shouldRenderAxes())
        {
            RenderSystem.disableDepthTest();
            Gizmo.INSTANCE.render(stack, maskOf(target));
            RenderSystem.enableDepthTest();
        }

        stack.pop();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.paintMode && this.painting3D && this.paintHandler != null && this.area.isInside(context))
        {
            ModelUVRaycaster.Hit hit = this.raycastPaint(context);

            if (hit != null)
            {
                this.paintHandler.onPaintDrag(hit.pixelX(), hit.pixelY(), Window.isAltPressed());
            }
        }

        super.render(context);

        this.gizmo.renderSphereHighlight(context);
        this.gizmo.renderReadout(context);

        if (this.firstPerson)
        {
            this.renderFirstPersonOverlay(context);
        }

        int index = this.stencil.hasPicked() ? this.stencil.getIndex() : this.highlighted == null ? 0 : this.stencil.indexOf(this.form, this.highlighted);

        this.highlighted = null;

        if (index > 0)
        {
            this.stencil.renderPreview(context, this.area, index);
        }

        if (this.stencil.hasPicked())
        {
            Pair<Form, String> pair = this.stencil.getPicked();

            if (pair != null && pair.a != null && !pair.b.isEmpty())
            {
                context.batcher.textCard(pair.b, context.mouseX + 12, context.mouseY + 8);
            }
        }
        else if (this.bonePicking != null && this.area.isInside(context))
        {
            context.batcher.textCard(UIKeys.BONE_PICKER_CLICK_BONE.get(), context.mouseX + 12, context.mouseY + 8);
        }
    }

    private void renderFirstPersonOverlay(UIContext context)
    {
        int cx = this.area.mx();
        int cy = this.area.my();
        int color = Colors.setA(Colors.WHITE, 0.6F);

        context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.setA(Colors.WHITE, 0.2F));
        context.batcher.box(cx - 5, cy, cx + 5, cy + 1, color);
        context.batcher.box(cx, cy - 5, cx + 1, cy + 5, color);

        if (!this.firstPersonShown)
        {
            FontRenderer font = context.batcher.getFont();
            String label = UIKeys.MODEL_EDITOR_FIRST_PERSON_NO_SLOT.get();

            context.batcher.textCard(label, cx - font.getWidth(label) / 2, cy + 12, Colors.WHITE, Colors.A50);
        }
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return super.subMouseClicked(context);
        }

        if (this.paintMode && context.mouseButton == 0 && this.paintHandler != null)
        {
            ModelUVRaycaster.Hit hit = this.raycastPaint(context);

            if (hit != null)
            {
                this.painting3D = true;
                this.paintHandler.onPaintPress(hit.pixelX(), hit.pixelY(), Window.isAltPressed());

                return true;
            }
        }

        if (this.bonePicking != null)
        {
            if (context.mouseButton == 1)
            {
                this.stopPicking();

                return true;
            }

            if (context.mouseButton == 0)
            {
                Consumer<String> callback = this.bonePicking;
                Pair<Form, String> pair = this.stencil.hasPicked() ? this.stencil.getPicked() : null;

                this.bonePicking = null;
                callback.accept(pair != null && pair.a == this.form ? pair.b : null);

                return true;
            }
        }

        if (this.gizmo.mouseClicked(context))
        {
            return true;
        }

        if (context.mouseButton == 0 && this.stencil.hasPicked() && this.onPick != null)
        {
            Pair<Form, String> pair = this.stencil.getPicked();

            if (pair != null && pair.a == this.form && !pair.b.isEmpty() && this.pickAt(context, pair.b))
            {
                return true;
            }
        }

        if (this.firstPerson)
        {
            return context.mouseButton == 0 || context.mouseButton == 2;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.firstPerson && this.area.isInside(context))
        {
            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.painting3D)
        {
            this.painting3D = false;

            if (this.paintHandler != null)
            {
                this.paintHandler.onPaintRelease();
            }

            return true;
        }

        if (this.gizmo.mouseReleased(context))
        {
            return true;
        }

        return super.subMouseReleased(context);
    }
}
