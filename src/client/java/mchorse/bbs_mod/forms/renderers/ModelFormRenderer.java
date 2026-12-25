package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.api.client.events.FormPoseEvents;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.renderer.ItemPredicateDonor;
import mchorse.bbs_mod.client.renderer.ThirdPersonItemUse;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.render.LatticeBake;
import mchorse.bbs_mod.cubic.render.LatticeDeform;
import mchorse.bbs_mod.cubic.animation.ActionPlayback;
import mchorse.bbs_mod.cubic.animation.Animator;
import mchorse.bbs_mod.cubic.animation.EmotePoser;
import mchorse.bbs_mod.cubic.animation.ArmBend;
import mchorse.bbs_mod.cubic.animation.ClimbPoser;
import mchorse.bbs_mod.cubic.animation.HandPoser;
import mchorse.bbs_mod.cubic.animation.IAnimator;
import mchorse.bbs_mod.cubic.animation.ItemUseAnimator;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.cubic.animation.ProceduralAnimator;
import mchorse.bbs_mod.cubic.animation.RestPoser;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.ik.ModelIKDebug;
import mchorse.bbs_mod.cubic.ik.GroundDetector;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.cubic.jem.CemAnimator;
import mchorse.bbs_mod.cubic.jem.CemVanillaStage;
import mchorse.bbs_mod.cubic.constraints.ModelConstraintsRuntime;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsDebug;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsRuntime;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.render.vanilla.CapeRenderer;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.film.HandleFinder;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.RestPose;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.forms.renderers.utils.FormFx;
import mchorse.bbs_mod.forms.renderers.utils.FormPbr;
import mchorse.bbs_mod.forms.renderers.utils.FramebufferDebug;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;
import mchorse.bbs_mod.math.Operation;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

public class ModelFormRenderer extends FormRenderer<ModelForm> implements ITickable
{
    private static final float PLAYER_SCALE = 0.9375F;
    private static final float EYES = 1.62F / PLAYER_SCALE;

    private static Matrix4f uiMatrix = new Matrix4f();

    public ModelForm getForm()
    {
        return this.form;
    }

    private MatrixCache bones = new MatrixCache();

    private ActionsConfig lastConfigs;
    private int lastActionResetToken;
    private IAnimator animator;
    private ModelInstance lastModel;
    private Animation previewAnimation;
    private float previewTick;
    private boolean renderingArm;

    private boolean dissolving;

    private IEntity entity = new StubEntity();

    private boolean rest;
    private boolean keepPose;

    @Override
    protected void applyTransforms(MatrixStack stack, boolean origin, float transition)
    {
        super.applyTransforms(stack, origin, transition);

        ModelInstance model = this.getModel();

        if (model != null)
        {
            Vector3f scale = model.getScale();

            stack.scale(scale.x, scale.y, scale.z);
        }
    }

    @Override
    protected void applyTransforms(Matrix4f matrix, float transition)
    {
        super.applyTransforms(matrix, transition);

        ModelInstance model = this.getModel();

        if (model != null)
        {
            Vector3f scale = model.getScale();

            matrix.scale(scale.x, scale.y, scale.z);
        }
    }

    public static Matrix4f getUIMatrix(UIContext context, int x1, int y1, int x2, int y2)
    {
        float scale = (y2 - y1) / 2.5F;
        int x = x1 + (x2 - x1) / 2;
        float y = y1 + (y2 - y1) * 0.85F;
        float angle = MathUtils.toRad(context.mouseX - (x1 + x2) / 2) + MathUtils.PI;

        if (BBSSettings.freezeModels.get())
        {
            angle = -MathUtils.PI + MathUtils.PI / 8;
        }

        uiMatrix.identity();
        uiMatrix.translate(x, y, 40);
        uiMatrix.scale(scale, -scale, scale);
        uiMatrix.rotateX(MathUtils.PI / 8);
        uiMatrix.rotateY(angle);

        return uiMatrix;
    }

    public static ModelInstance getModel(ModelForm form)
    {
        if (form.damaged.get() && form.damagedModel.get() != null && !form.damagedModel.get().isEmpty())
        {
            ModelInstance wrecked = BBSModClient.getModels().getModel(form.damagedModel.get());

            if (wrecked != null)
            {
                return wrecked;
            }
        }

        return BBSModClient.getModels().getModel(form.model.get());
    }

    public ModelFormRenderer(ModelForm form)
    {
        super(form);
    }

    public IAnimator getAnimator()
    {
        return this.animator;
    }

    public ModelInstance getModel()
    {
        return getModel(this.form);
    }

    @Override
    public IBoneHierarchy getBoneHierarchy()
    {
        ModelInstance model = this.getModel();

        return model == null ? null : model.model;
    }

    public Pose getPose()
    {
        this.form.syncOverlayTracks();
        BBSProfiler.count(BBSProfiler.Section.POSE_COPY);

        Pose pose = this.form.pose.get().copy();
        Pose overlay = this.form.poseOverlay.get();

        this.applyPose(pose, overlay);

        for (ValuePose newPose : this.form.additionalOverlays)
        {
            this.applyPose(pose, newPose.get());
        }

        if (Float.isFinite(this.form.gazeX) && Float.isFinite(this.form.gazeY))
        {
            pose.getOrCreate("pupil_l").translate.add(this.form.gazeX, this.form.gazeY, 0F);
            pose.getOrCreate("pupil_r").translate.add(this.form.gazeX, this.form.gazeY, 0F);
        }

        return pose;
    }

    private void applyPose(Pose targetPose, Pose pose)
    {
        for (Map.Entry<String, PoseTransform> entry : pose.transforms.entrySet())
        {
            PoseTransform poseTransform = targetPose.getOrCreate(entry.getKey());
            PoseTransform value = entry.getValue();
            poseTransform.visible &= value.visible;

            if (!Operation.equals(value.fix, 0))
            {
                poseTransform.translate.lerp(value.translate, value.fix);
                poseTransform.scale.lerp(value.scale, value.fix);
                poseTransform.lerpRotation(value, value.fix);
            }
            else
            {
                poseTransform.translate.add(value.translate);
                poseTransform.scale.add(value.scale).sub(1, 1, 1);
                poseTransform.addRotation(value);
            }
        }
    }

    public void resetAnimator()
    {
        this.animator = null;
        this.lastModel = null;
    }

    public void setKeepPose(boolean keepPose)
    {
        this.keepPose = keepPose;
    }

    public void setRest(boolean rest)
    {
        this.rest = rest;
    }

    public void setPreviewAnimation(Animation previewAnimation, float previewTick)
    {
        this.previewAnimation = previewAnimation;
        this.previewTick = previewTick;
    }

    public void clearPreviewAnimation()
    {
        this.previewAnimation = null;
        this.previewTick = 0F;
    }

    /**
     * Pose the model the way it would be drawn for the given entity, so its geometry can be read.
     */
    void poseForBake(IEntity entity, ModelInstance model)
    {
        this.ensureAnimator(0F);

        if (this.animator != null)
        {
            this.evaluateChannels(entity, model, 0F);
            model.clearChannels();
        }
    }

    private void evaluateChannels(IEntity entity, ModelInstance model, float transition)
    {
        if (this.rest)
        {
            model.model.resetPose();
            model.clearChannels();

            return;
        }

        if (this.previewAnimation != null && model.model != null)
        {
            model.model.resetPose();
            model.model.apply(entity, this.previewAnimation, this.previewTick, 1F, 0F, false);
            model.model.postApply(entity, this.previewAnimation, this.previewTick, 0F);
            model.clearChannels();

            return;
        }

        boolean cacheable = this.form != null && model.model != null && RenderFrame.isEnabled();

        if (cacheable && model.matchesChannels(this.form, entity, transition, RenderFrame.getEpoch(), this.form.getPoseVersion()))
        {
            BBSProfiler.count(BBSProfiler.Section.CHANNELS_SKIPPED);

            model.model.restoreChannels();

            return;
        }

        BBSProfiler.count(BBSProfiler.Section.EVALUATE_CHANNELS);

        model.model.resetPose();

        if (this.animator instanceof CemAnimator cem)
        {
            cem.status.read(this.form);
        }

        this.animator.applyActions(entity, model, transition);
        RestPoser.apply(model.model, model.getProceduralBones(), entity, transition);

        if (this.form.getParentForm() == null)
        {
            EmotePoser.apply(model.model, model.getProceduralBones(), entity, transition);
        }

        this.applyHold(entity, model, transition);
        this.applyClimb(entity, model, transition);

        model.model.applyPose(model.getDefaultPose());
        model.model.applyPose(this.getPose());

        this.vehicle.apply(model.model, this.form, entity, transition);

        if (entity != null && entity.isRiding() && !(this.animator instanceof ProceduralAnimator))
        {
            VehicleIkState.seatLegs(model.model);
        }

        if (cacheable)
        {
            model.model.snapshotChannels();
            model.stampChannels(this.form, entity, transition, RenderFrame.getEpoch(), this.form.getPoseVersion());
        }
        else
        {
            model.clearChannels();
        }
    }

    private void applyHold(IEntity entity, ModelInstance model, float transition)
    {
        HandHold hold = entity == null || this.form.getParentForm() != null ? null : entity.getHold();
        float right = hold == null ? 0F : hold.right.getWeight(transition);
        float left = hold == null ? 0F : hold.left.getWeight(transition);

        if (right <= 0F && left <= 0F || ItemUsePose.get(entity, true) != null)
        {
            return;
        }

        Vector3d rightHandle = HandleFinder.find(entity, transition, true);
        Vector3d leftHandle = HandleFinder.find(entity, transition, false);

        if (rightHandle == null && leftHandle == null)
        {
            return;
        }

        RestPose rest = entity.getRest();
        Matrix4f base = this.worldToModel(entity, model, transition);
        Vector3d position = HandleFinder.position(entity, transition);

        if (hold.isPush())
        {
            HandPoser.push(model.model, model.getProceduralBones(),
                toModel(base, rightHandle, position), rightHandle == null ? 0F : right,
                toModel(base, leftHandle, position), leftHandle == null ? 0F : left, hold.getStrain(transition));

            return;
        }

        HandPoser.apply(model.model, model.getProceduralBones(),
            toModel(base, rightHandle, position), rightHandle == null ? 0F : right,
            toModel(base, leftHandle, position), leftHandle == null ? 0F : left,
            rest == null || !rest.isActive(), hold.right.isInside() || hold.left.isInside());
    }

    private Matrix4f worldToModel(IEntity entity, ModelInstance model, float transition)
    {
        Matrix4f base = new Matrix4f().rotateY(-MathUtils.toRad(Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), transition)));

        this.applyTransforms(base, transition);

        if (!model.model.isFacingFlipped())
        {
            base.rotateY(MathUtils.PI);
        }

        return base.invert();
    }

    private void applyClimb(IEntity entity, ModelInstance model, float transition)
    {
        if (entity != null && this.form.getParentForm() == null && entity.getClimb() != null && entity.getClimb().getWeight(transition) > 0F)
        {
            ClimbPoser.apply(model.model, model.getProceduralBones(), entity, this.worldToModel(entity, model, transition), HandleFinder.position(entity, transition), transition);
        }
    }

    private static Vector3f toModel(Matrix4f base, Vector3d handle, Vector3d position)
    {
        return handle == null ? null : base.transformPosition(new Vector3d(handle).sub(position).get(new Vector3f()));
    }

    public void ensureAnimator(float transition)
    {
        ModelInstance model = this.getModel();
        ActionsConfig actionsConfig = this.form.actions.get();

        if (model == null || this.lastModel == model)
        {
            if (this.animator != null && (!Objects.equals(actionsConfig, this.lastConfigs) || this.form.actionResetToken != this.lastActionResetToken))
            {
                boolean hardReset = this.form.actionResetToken != this.lastActionResetToken;

                this.animator.setup(model, actionsConfig, !hardReset);

                if (hardReset && this.animator instanceof Animator anim && anim.idle != null)
                {
                    anim.idle.rewind();
                }

                this.lastConfigs = new ActionsConfig();
                this.lastConfigs.copy(actionsConfig);
                this.lastActionResetToken = this.form.actionResetToken;
            }

            return;
        }

        this.animator = createAnimator(model);
        this.animator.setup(model, actionsConfig, false);

        this.lastConfigs = new ActionsConfig();
        this.lastConfigs.copy(actionsConfig);
        this.lastActionResetToken = this.form.actionResetToken;
        this.lastModel = model;
    }

    private static IAnimator createAnimator(ModelInstance model)
    {
        if (model.cemAnimation != null)
        {
            if (model.config.cemAnimation.get())
            {
                return new CemAnimator(model.cemAnimation, new CemVanillaStage(model.cemAnimation.jem));
            }

            for (ModelGroup group : model.model.getAllGroups())
            {
                group.visible = true;
            }
        }

        return model.isProcedural() ? new ProceduralAnimator() : new Animator();
    }

    @Override
    public List<String> getBones()
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return Collections.emptyList();
        }

        List<String> bones = new ArrayList<>(model.model.getGroupKeysInHierarchyOrder());
        bones.removeIf((bone) -> PoseBones.isHidden(model.getDisabledBones(), bone));

        return bones;
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        context.batcher.flush();

        this.ensureAnimator(context.getTransition());

        ModelInstance model = this.getModel();

        if (this.animator != null && model != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();

            stack.push();

            Matrix4f uiMatrix = getUIMatrix(context, x1, y1, x2, y2);

            this.applyTransforms(uiMatrix, context.getTransition());

            Link link = this.form.texture.get();
            Link texture = link == null ? model.getTexture() : link;
            Color contextColor = Color.white();
            Color formColor = this.form.color.get();
            float scale = this.form.uiScale.get() * model.getUiScale();

            this.evaluateChannels(null, model, context.getTransition());

            MatrixStackUtils.multiply(stack, uiMatrix);
            stack.scale(scale, scale, scale);

            BBSModClient.getTextures().bindTexture(FormPbr.resolveAlbedo(this.form, "", texture, BBSModClient.getTextures().getTexture(texture)));
            RenderSystem.depthFunc(GL11.GL_LEQUAL);

            Supplier<ShaderProgram> mainShader = BBSRendering.isIrisWorldShadersEnabled() || !model.isVAORendered()
                ? GameRenderer::getRenderTypeEntityTranslucentCullProgram
                : BBSShaders::getModel;

            this.renderModel(this.entity, mainShader, stack, model, LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, contextColor, formColor, true, null, context.getTransition(), null);

            stack.push();
            stack.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
            stack.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

            this.renderBodyParts(new FormRenderingContext()
                .set(FormRenderType.ENTITY, this.entity, stack, LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, context.getTransition())
                .inUI());

            stack.pop();
            stack.pop();

            RenderSystem.depthFunc(GL11.GL_ALWAYS);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        }
    }

    private void renderModel(IEntity target, Supplier<ShaderProgram> program, MatrixStack stack, ModelInstance model, int light, int overlay, Color contextColor, Color formColor, boolean ui, StencilMap stencilMap, float transition, MatrixStack world)
    {
        Color finalColor = contextColor.copy();
        FormColorBlend.blend(finalColor, formColor);

        if (!model.isCulling())
        {
            RenderSystem.disableCull();
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

        gameRenderer.getLightmapTextureManager().enable();
        gameRenderer.getOverlayTexture().setupOverlayColor();

        MatrixStack newStack = new MatrixStack();

        MatrixStackUtils.multiply(newStack, stack.peek().getPositionMatrix());
        newStack.peek().getNormalMatrix().set(stack.peek().getNormalMatrix());

        if (ui)
        {
            newStack.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
            newStack.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);
        }

        Matrix4f baseTransform = ui || world == null ? null : new Matrix4f(world.peek().getPositionMatrix());

        this.applyIK(model, baseTransform, target, transition);
        this.applyPhysics(target, model, transition, baseTransform);
        this.applyConstraints(model, target, transition);

        Link defaultTexture = this.form.texture.get();

        if (defaultTexture == null)
        {
            defaultTexture = model.getTexture();
        }

        final Link resolvedDefault = defaultTexture;

        final boolean ignoreMaterials = model.materials.size() <= 1;
        final Link materialFallback = ignoreMaterials ? resolvedDefault : model.getTexture();

        FormFxValues fx = this.form == null ? null : this.form.fx;
        boolean shatter = fx != null && fx.isShattering() && stencilMap == null && !ui && !this.renderingArm;
        boolean dissolve = this.dissolving && fx != null && stencilMap == null && !ui;

        if (dissolve)
        {
            float[] range = model.getHeightRange();

            dissolve = FormFx.beginDissolveVao(fx, model.form, ModelVAORenderer.captureModelView(newStack), range[0], range[1]);
        }

        model.shatterFx = shatter ? fx : null;

        Function<String, Link> resolver = (material) ->
        {
            if (ignoreMaterials)
            {
                return resolvedDefault;
            }

            Link override = this.form.materialTextureOverrides.get(material);

            if (override != null)
            {
                return override;
            }

            Link picked = this.form.materialTextures.getLink(material);

            if (picked != null)
            {
                return picked;
            }

            return model.getMaterialTexture(material, materialFallback);
        };

        try
        {
            LatticeDeform deform = LatticeDeform.of(this.form);

            model.bakedVaos = deform != null && model.canBake() ? LatticeBake.get(this.form, model, deform) : null;
            model.lattice = model.bakedVaos == null ? deform : null;
            model.render(newStack, program, finalColor, light, overlay, stencilMap, this.form.shapeKeys.get(), resolver);
        }
        finally
        {
            model.lattice = null;
            model.bakedVaos = null;
            model.shatterFx = null;

            if (dissolve)
            {
                FormFx.endDissolve();
            }
        }

        if (stencilMap == null && !this.renderingArm && this.form != null)
        {
            ModelIKDebug.render(newStack, model.model, this.form, "");
        }

        if (stencilMap == null && !this.renderingArm && this.form != null)
        {
            ModelPhysicsDebug.render(newStack, model.model, this.form, target.getAge(), "");
        }

        gameRenderer.getLightmapTextureManager().disable();
        gameRenderer.getOverlayTexture().teardownOverlayColor();
        RenderSystem.disableBlend();

        if (!model.isCulling())
        {
            RenderSystem.enableCull();
        }

        boolean hasCape = this.form != null && this.form.hasCape.get();
        boolean hasEquipment = !model.getItemsMain().isEmpty() || !model.getItemsOff().isEmpty() || !model.getArmorSlots().isEmpty();
        boolean hasBodyParts = this.form != null && !this.form.parts.getAllTyped().isEmpty();

        if (hasBodyParts || hasCape || (stencilMap == null && hasEquipment))
        {
            this.captureMatrices(model);
        }

        if (stencilMap == null && !this.renderingArm && hasEquipment)
        {
            this.renderItems(target, model, stack, EquipmentSlot.MAINHAND, ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, model.getItemsMain(), finalColor, overlay, light);
            this.renderItems(target, model, stack, EquipmentSlot.OFFHAND, ModelTransformationMode.THIRD_PERSON_LEFT_HAND, model.getItemsOff(), finalColor, overlay, light);

            for (Map.Entry<ArmorType, ArmorSlot> entry : model.getArmorSlots().entrySet())
            {
                this.renderArmor(target, stack, entry.getKey(), entry.getValue(), finalColor, overlay, light, null);
            }
        }

        if (stencilMap == null && !this.renderingArm && hasCape)
        {
            ItemStack chest = target != null ? target.getEquipmentStack(EquipmentSlot.CHEST) : null;
            boolean hasElytra = chest != null && chest.isOf(Items.ELYTRA);

            if (!hasElytra)
            {
                this.renderCape(target, model, stack, transition, finalColor, overlay, light);
            }
        }
    }

    public ModelInstance evaluateChannels(IEntity entity, float transition)
    {
        this.ensureAnimator(transition);

        ModelInstance model = this.getModel();

        if (this.animator == null || model == null || model.model == null)
        {
            return null;
        }

        model.clearChannels();
        this.evaluateChannels(entity, model, transition);

        return model;
    }

    public void solveIK(ModelInstance model, Matrix4f entityWorld, float transition)
    {
        Matrix4f base = null;

        if (entityWorld != null)
        {
            base = new Matrix4f(entityWorld);

            this.applyTransforms(base, transition);
            base.rotateY(MathUtils.PI);
        }

        this.applyIK(model, base, null, 0F);
    }

    private void applyIK(ModelInstance model, Matrix4f baseTransform, IEntity entity, float transition)
    {
        model.form = this.form;

        GroundDetector.Context ground = baseTransform != null && entity != null ? GroundDetector.Context.of(entity.getWorld(), baseTransform, entity, transition) : null;

        boolean hasOverrides = baseTransform != null && this.form != null
            && (!this.form.ikTargetOverrides.isEmpty() || !this.form.poleTargetOverrides.isEmpty());

        if (!hasOverrides)
        {
            ModelIKRuntime.apply(model, null, null, ground);
            return;
        }

        Matrix4f inv = new Matrix4f(baseTransform).invert();
        Map<String, Vector3f> local = toModelSpace(this.form.ikTargetOverrides, inv);
        Map<String, Vector3f> poleLocal = toModelSpace(this.form.poleTargetOverrides, inv);

        if (local.isEmpty() && poleLocal.isEmpty())
        {
            ModelIKRuntime.apply(model, null, null, ground);
            return;
        }

        ModelIKRuntime.apply(model, local.isEmpty() ? null : local, poleLocal.isEmpty() ? null : poleLocal, ground);
    }

    private static Map<String, Vector3f> toModelSpace(Map<String, Vector3f> world, Matrix4f inv)
    {
        Map<String, Vector3f> local = new HashMap<>(world.size() * 2);

        for (Map.Entry<String, Vector3f> entry : world.entrySet())
        {
            String key = entry.getKey();
            Vector3f worldPos = entry.getValue();

            if (key == null || key.isEmpty() || worldPos == null)
            {
                continue;
            }

            Vector3f pos = new Vector3f(worldPos);
            inv.transformPosition(pos);
            local.put(key, pos);
        }

        return local;
    }

    private void applyPhysics(IEntity target, ModelInstance model, float transition, Matrix4f baseTransform)
    {
        FormPoseEvents.MODEL_POSE.invoker().apply(this.form, target, model, transition, baseTransform, FormPoseEvents.Pass.RENDER);
        model.lastBaseTransform = baseTransform;
        model.form = this.form;
        ModelPhysicsRuntime.apply(target, model, transition, baseTransform);
    }

    private void applyConstraints(ModelInstance model, IEntity target, float transition)
    {
        ModelConstraintsRuntime.apply(model, target, transition);
    }

    private void renderArmor(IEntity target, MatrixStack stack, ArmorType type, ArmorSlot armorSlot, Color color, int overlay, int light, mchorse.bbs_mod.utils.pose.Transform offset)
    {
        Matrix4f matrix = this.getArmorBoneMatrix(armorSlot.group, type);

        if (matrix != null)
        {
            CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

            stack.push();
            MatrixStackUtils.multiply(stack, matrix);

            if (offset != null)
            {
                MatrixStackUtils.applyTransform(stack, offset);
            }

            MatrixStackUtils.applyTransform(stack, armorSlot.transform);
            stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180F));

            RenderSystem.disableCull();

            try
            {
                CustomVertexConsumerProvider.hijackVertexFormat((l) -> RenderSystem.enableBlend());

                Vector3f armorOrigin = stack.peek().getPositionMatrix().getTranslation(new Vector3f());

                FormTranslucentQueue.setSortOrigin(new Matrix4f(RenderSystem.getModelViewMatrix()).transformPosition(armorOrigin));

                Identifier capeTexture = null;

                if (this.form != null && this.form.hasCape.get())
                {
                    capeTexture = CapeRenderer.resolveCapeTexture(this.form.capeTexture.get());
                }

                ActorEntityRenderer.armorRenderer.renderArmorSlot(stack, consumers, target, type.slot, type, light, capeTexture);
                consumers.draw();
                FormTranslucentQueue.setSortOrigin(null);

                CustomVertexConsumerProvider.clearRunnables();
            }
            finally
            {
                RenderSystem.enableCull();
            }

            stack.pop();

            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
        }
    }

    private Matrix4f getArmorBoneMatrix(String primaryGroup, ArmorType type)
    {
        if (primaryGroup != null && !primaryGroup.isEmpty())
        {
            Matrix4f matrix = this.bones.get(primaryGroup).matrix();

            if (matrix != null)
            {
                return matrix;
            }
        }

        String[] fallbacks;

        switch (type)
        {
            case HELMET -> fallbacks = new String[] {"armor_helmet", "head"};
            case CHEST -> fallbacks = new String[] {"armor_chest", "body", "torso"};
            case LEGGINGS -> fallbacks = new String[] {"armor_leggings", "body", "torso", "low_body"};
            case LEFT_ARM -> fallbacks = new String[] {"armor_left_arm", "left_arm"};
            case RIGHT_ARM -> fallbacks = new String[] {"armor_right_arm", "right_arm"};
            case LEFT_LEG -> fallbacks = new String[] {"armor_left_leg", "left_leg"};
            case RIGHT_LEG -> fallbacks = new String[] {"armor_right_leg", "right_leg"};
            case LEFT_BOOT -> fallbacks = new String[] {"armor_left_boot", "armor_left_leg", "left_leg"};
            case RIGHT_BOOT -> fallbacks = new String[] {"armor_right_boot", "armor_right_leg", "right_leg"};
            default -> fallbacks = new String[0];
        }

        for (String fallback : fallbacks)
        {
            if (fallback.equals(primaryGroup))
            {
                continue;
            }

            Matrix4f matrix = this.bones.get(fallback).matrix();

            if (matrix != null)
            {
                return matrix;
            }
        }

        return null;
    }

    private void renderCape(IEntity target, ModelInstance model, MatrixStack stack, float transition, Color color, int overlay, int light)
    {
        if (this.renderingArm)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.getPerspective().isFirstPerson())
        {
            if (target instanceof MCEntity mcEntity && mcEntity.getMcEntity() == mc.player)
            {
                return;
            }
        }

        if (ActorEntityRenderer.capeRenderer == null)
        {
            ActorEntityRenderer.capeRenderer = new CapeRenderer();
        }

        ArmorSlot chestSlot = model.getArmorSlots().get(ArmorType.CHEST);
        String group = chestSlot != null ? chestSlot.group : null;

        if (group == null)
        {
            if (this.bones.has("body")) group = "body";
            else if (this.bones.has("torso")) group = "torso";
            else if (this.bones.has("root")) group = "root";
        }

        Matrix4f matrix = group != null ? this.bones.get(group).matrix() : null;

        if (matrix != null)
        {
            CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

            stack.push();
            MatrixStackUtils.multiply(stack, matrix);
            if (chestSlot != null)
            {
                MatrixStackUtils.applyTransform(stack, chestSlot.transform);
            }
            stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180F));

            CustomVertexConsumerProvider.hijackVertexFormat((l) -> RenderSystem.enableBlend());

            Vector3f capeOrigin = stack.peek().getPositionMatrix().getTranslation(new Vector3f());
            FormTranslucentQueue.setSortOrigin(new Matrix4f(RenderSystem.getModelViewMatrix()).transformPosition(capeOrigin));

            Identifier capeTexture = CapeRenderer.resolveCapeTexture(this.form.capeTexture.get());

            ActorEntityRenderer.capeRenderer.renderCape(stack, consumers, target, transition, capeTexture, light);

            consumers.draw();
            FormTranslucentQueue.setSortOrigin(null);

            CustomVertexConsumerProvider.clearRunnables();

            stack.pop();

            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
        }
    }

    private void renderItems(IEntity target, ModelInstance model, MatrixStack stack, EquipmentSlot slot, ModelTransformationMode mode, List<ArmorSlot> items, Color color, int overlay, int light)
    {
        ItemStack itemStack = target.getEquipmentStack(slot);

        if (itemStack != null && itemStack.isEmpty())
        {
            return;
        }

        ItemUsePose.Use use = ThirdPersonItemUse.get(target, slot == EquipmentSlot.MAINHAND);
        LivingEntity holder = use == null ? liveHolder(target) : ItemPredicateDonor.get(itemStack, use);

        for (ArmorSlot armorSlot : items)
        {
            Matrix4f matrix = this.bones.get(armorSlot.group).matrix();

            if (matrix != null)
            {
                CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

                stack.push();
                MatrixStackUtils.multiply(stack, matrix);
                stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90F));
                stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180F));
                stack.translate(0F, 0.125F, 0F);
                MatrixStackUtils.applyTransform(stack, armorSlot.transform);

                CustomVertexConsumerProvider.hijackVertexFormat((l) -> RenderSystem.enableBlend());

                Vector3f itemOrigin = stack.peek().getPositionMatrix().getTranslation(new Vector3f());

                FormTranslucentQueue.setSortOrigin(new Matrix4f(RenderSystem.getModelViewMatrix()).transformPosition(itemOrigin));

                consumers.setSubstitute(BBSRendering.getColorConsumer(color));

                if (model.model instanceof BOBJModel)
                {
                    stack.push();
                    stack.scale(0F, 0F, 0F);
                    MinecraftClient.getInstance().getItemRenderer().renderItem(null, new ItemStack(Items.OAK_BUTTON), mode, mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND, stack, consumers, target.getWorld(), light, overlay, 0);
                    consumers.draw();
                    stack.pop();
                }

                MinecraftClient.getInstance().getItemRenderer().renderItem(holder, itemStack, mode, mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND, stack, consumers, target.getWorld(), light, overlay, 0);
                consumers.draw();
                consumers.setSubstitute(null);
                FormTranslucentQueue.setSortOrigin(null);

                CustomVertexConsumerProvider.clearRunnables();

                stack.pop();

                RenderSystem.enableDepthTest();
            }
        }
    }

    private static LivingEntity liveHolder(IEntity target)
    {
        return target instanceof MCEntity mc && mc.getMcEntity() instanceof LivingEntity living ? living : null;
    }

    @Override
    public boolean renderArm(MatrixStack matrices, int light, AbstractClientPlayerEntity player, Hand hand)
    {
        if (this.renderFirstPersonHand(matrices, light, hand))
        {
            return true;
        }

        return super.renderArm(matrices, light, player, hand);
    }

    public static void applyFirstPersonArm(MatrixStack stack, boolean mainHand)
    {
        float f = mainHand ? 1F : -1F;

        stack.translate(f * 0.64F, -0.6F, -0.72F);
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 45F));
        stack.translate(f * -1F, 3.6F, 3.5F);
        stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 120F));
        stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(200F));
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * -135F));
        stack.translate(f * 5.6F, 0F, 0F);
    }

    public boolean renderFirstPersonArmor(IEntity target, MatrixStack matrices, int light, Hand hand, mchorse.bbs_mod.utils.pose.Transform offset)
    {
        ModelInstance model = this.getModel();

        if (model == null || target == null)
        {
            return false;
        }

        ArmorType type = hand == Hand.MAIN_HAND ? ArmorType.RIGHT_ARM : ArmorType.LEFT_ARM;
        ArmorSlot armorSlot = model.getArmorSlots().get(type);
        ArmorSlot fpSlot = hand == Hand.MAIN_HAND ? model.getFpMain() : model.getFpOffhand();

        if (armorSlot == null || fpSlot == null)
        {
            return false;
        }

        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        MatrixStackUtils.applyTransform(matrices, fpSlot.transform);
        this.renderArmor(target, matrices, type, armorSlot, Color.white(), OverlayTexture.DEFAULT_UV, light, offset);
        matrices.pop();

        return true;
    }

    public Vector3f[] getFirstPersonArm(Hand hand)
    {
        ModelInstance model = this.getModel();
        ArmorSlot slot = model == null ? null : hand == Hand.MAIN_HAND ? model.getFpMain() : model.getFpOffhand();
        ModelGroup group = slot != null && model.getModel() instanceof Model cubic ? cubic.getGroup(slot.group) : null;
        Vector3f palm = group == null ? null : HandPoser.palm(group);

        if (palm == null)
        {
            return null;
        }

        Matrix4f matrix = this.getFirstPersonSlot(hand);

        return new Vector3f[] {matrix.transformPosition(new Vector3f(palm.x, group.getRestTranslation().y / 16F, palm.z)), matrix.transformPosition(palm)};
    }

    public Matrix4f getFirstPersonSlot(Hand hand)
    {
        ModelInstance model = this.getModel();
        MatrixStack stack = new MatrixStack();

        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        MatrixStackUtils.applyTransform(stack, (hand == Hand.MAIN_HAND ? model.getFpMain() : model.getFpOffhand()).transform);

        return stack.peek().getPositionMatrix();
    }

    public Vector3f getUsePalm(IEntity entity, ItemUsePose.Use use, Hand hand, boolean mainHand)
    {
        this.ensureAnimator(0F);

        ModelInstance model = this.getModel();
        ArmorSlot slot = model == null ? null : hand == Hand.MAIN_HAND ? model.getFpMain() : model.getFpOffhand();
        ActionPlayback playback = this.animator instanceof Animator actions ? actions.getUse(use.action(), mainHand) : null;

        if (slot == null || playback == null || !(model.getModel() instanceof Model cubic) || cubic.getGroup(slot.group) == null)
        {
            return null;
        }

        cubic.resetPose();
        cubic.apply(entity, playback.action, ItemUseAnimator.tickOf(playback, use.elapsed()), 1F, 0F, true);

        Vector3f palm = ArmBend.palm(cubic, slot.group);

        cubic.resetPose();
        model.clearChannels();

        return palm == null ? null : palm.sub(0F, EYES, 0F).mul(PLAYER_SCALE);
    }

    public ArmBend getFirstPersonBend(Hand hand)
    {
        ModelInstance model = this.getModel();
        ArmorSlot slot = model == null ? null : hand == Hand.MAIN_HAND ? model.getFpMain() : model.getFpOffhand();

        if (slot == null || !(model.getModel() instanceof Model cubic) || cubic.getGroup(slot.group) == null)
        {
            return null;
        }

        cubic.resetPose();
        model.clearChannels();

        return ArmBend.of(cubic, slot.group);
    }

    public boolean renderFirstPersonHand(MatrixStack matrices, int light, Hand hand)
    {
        return this.renderFirstPersonHand(matrices, light, hand, null);
    }

    public boolean renderFirstPersonHand(MatrixStack matrices, int light, Hand hand, ArmBend bend)
    {
        this.ensureAnimator(0F);

        ModelInstance model = this.getModel();

        if (this.animator != null && model != null)
        {
            ArmorSlot slot = hand == Hand.MAIN_HAND ? model.getFpMain() : model.getFpOffhand();

            if (slot == null)
            {
                return false;
            }

            Link link = this.form.texture.get();
            Link texture = link == null ? model.getTexture() : link;
            Color contextColor = Color.white();
            Color formColor = this.form.color.get();

            for (ModelGroup group : model.getModel().getAllGroups())
            {
                ModelGroup g = group;
                boolean visible = false;

                while (g != null)
                {
                    if (g.id.equals(slot.group))
                    {
                        visible = true;

                        break;
                    }

                    g = g.parent;
                }

                group.visible = visible;
            }

            model.model.resetPose();
            model.clearChannels();

            if (bend != null)
            {
                bend.apply();
            }

            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            MatrixStackUtils.applyTransform(matrices, slot.transform);

            BBSModClient.getTextures().bindTexture(FormPbr.resolveAlbedo(this.form, "", texture, BBSModClient.getTextures().getTexture(texture)));

            Supplier<ShaderProgram> mainShader = BBSRendering.isIrisWorldShadersEnabled() || !model.isVAORendered()
                ? GameRenderer::getRenderTypeEntityTranslucentCullProgram
                : BBSShaders::getModel;

            RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();

            this.renderingArm = true;

            ItemUsePose.setSuppressed(true);

            try
            {
                this.renderModel(this.entity, mainShader, matrices, model, light, OverlayTexture.DEFAULT_UV, contextColor, formColor, false, null, 0F, null);
            }
            finally
            {
                this.renderingArm = false;
                ItemUsePose.setSuppressed(false);
                RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            }

            for (ModelGroup group : model.getModel().getAllGroups())
            {
                group.visible = true;
            }

            matrices.pop();

            return true;
        }

        return false;
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        this.ensureAnimator(context.getTransition());

        ModelInstance model = this.getModel();

        if (this.animator != null && model != null)
        {
            Link link = this.form.texture.get();
            Link texture = link == null ? model.getTexture() : link;
            Color contextColor = new Color().set(context.color, true);
            Color formColor = this.form.color.get();

            if (context.isPicking())
            {
                contextColor.mul(formColor);
                formColor = Color.white();
            }
            this.evaluateChannels(context.entity, model, context.getTransition());

            context.stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            if (context.world != null)
            {
                context.world.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            }

            Texture textureObject = BBSModClient.getTextures().getTexture(texture);
            FormFx.MaskState outerMask = FormFx.captureDissolveMask();

            FormFx.clearDissolveMask();

            boolean maskDissolve = !context.isPicking() && context.stencilMap == null && this.form.fx.isDissolving()
                && BBSRendering.isIrisWorldShadersEnabled() && FormFx.beginDissolveMask(this.form.fx, this.form, model);

            BBSModClient.getTextures().bindTexture(FormFx.dissolveTexture(model, FormPbr.resolveAlbedo(this.form, "", texture, textureObject), null));

            boolean irisWorld = BBSRendering.isIrisShadersEnabled() && BBSRendering.isRenderingWorld();

            int renderLayer = this.form.renderLayer.get();
            boolean cutout = maskDissolve || (renderLayer == Form.LAYER_AUTO
                ? irisWorld && textureObject != null && textureObject.hasTranslucency()
                    && contextColor.a >= 1F && formColor.a >= 1F
                : renderLayer == Form.LAYER_CUTOUT && irisWorld);
            boolean noBlend = cutout || renderLayer == Form.LAYER_SOLID
                || (renderLayer == Form.LAYER_CUTOUT && !irisWorld);
            boolean dissolve = !context.isPicking() && this.form.fx.isDissolving() && FormFx.supportsDissolve()
                && !cutout && !BBSRendering.isIrisWorldShadersEnabled() && model.isVAORendered();
            boolean suspendQueue = irisWorld || renderLayer == Form.LAYER_SOLID || renderLayer == Form.LAYER_CUTOUT || dissolve;

            Supplier<ShaderProgram> mainShader = cutout
                ? GameRenderer::getRenderTypeEntityCutoutProgram
                : (BBSRendering.isIrisWorldShadersEnabled() || !model.isVAORendered())
                    ? GameRenderer::getRenderTypeEntityTranslucentCullProgram
                    : BBSShaders::getModel;
            Supplier<ShaderProgram> shader = this.getShader(context, mainShader, BBSShaders::getPickerModelsProgram);

            if (FramebufferDebug.inside())
            {
                FramebufferDebug.log("model", "shader=" + FramebufferDebug.shader(shader.get())
                    + " irisWorld=" + irisWorld + " shadingThisDraw=" + BBSRendering.isIrisWorldShadersEnabled()
                    + " vao=" + model.isVAORendered() + " cutout=" + cutout + " noBlend=" + noBlend + " suspendQueue=" + suspendQueue
                    + " picking=" + context.isPicking() + " renderLayer=" + renderLayer
                    + " texture=" + (textureObject == null ? "null" : textureObject.id + "/translucent=" + textureObject.hasTranslucency())
                    + " alpha=" + contextColor.a + "/" + formColor.a
                    + " | " + FramebufferDebug.bindings());
            }

            boolean wasActive = false;

            if (suspendQueue)
            {
                wasActive = FormTranslucentQueue.suspend();
            }

            if (noBlend)
            {
                RenderSystem.disableBlend();
            }

            try
            {
                this.dissolving = dissolve;
                this.renderModel(context.entity, shader, context.stack, model, context.light, context.overlay, contextColor, formColor, false, context.stencilMap, context.getTransition(), context.world);
            }
            finally
            {
                this.dissolving = false;

                FormFx.restoreDissolveMask(outerMask);
                RenderSystem.activeTexture(GL13.GL_TEXTURE0);

                if (FramebufferDebug.inside())
                {
                    FramebufferDebug.log("model", "after draw | " + FramebufferDebug.bindings());
                    FramebufferDebug.log("model", "after draw | " + FramebufferDebug.glState());
                    FramebufferDebug.log("model", "after draw | " + FramebufferDebug.samplers());
                }

                if (noBlend)
                {
                    RenderSystem.enableBlend();
                }

                if (suspendQueue)
                {
                    FormTranslucentQueue.restore(wasActive);
                }
            }
        }
    }

    @Override
    protected void updateStencilMap(FormRenderingContext context)
    {
        ModelInstance model = this.getModel();

        if (model == null || model.model == null || context.stencilMap == null)
        {
            return;
        }

        model.fillStencilMap(context.stencilMap, this.form);

        if (this.form != null)
        {
            ModelIKDebug.renderStencil(context.stack, model.model, this.form, context.stencilMap, this.form);
        }

        if (this.form != null)
        {
            ModelPhysicsDebug.renderStencil(context.stack, model.model, this.form, context.stencilMap, this.form);
        }
    }

    private void captureMatrices(ModelInstance model)
    {
        model.captureMatrices(this.bones);
    }

    @Override
    public void renderBodyParts(FormRenderingContext context)
    {
        context.stack.push();
        if (context.world != null)
        {
            context.world.push();
        }

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Matrix4f matrix = part.filterBoneMatrix(this.bones.get(part.bone.get()).matrix());

            context.stack.push();
            if (context.world != null)
            {
                context.world.push();
            }

            if (matrix != null)
            {
                MatrixStackUtils.multiply(context.stack, matrix);
                if (context.world != null)
                {
                    MatrixStackUtils.multiply(context.world, matrix);
                }
            }
            else
            {
                context.stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                if (context.world != null)
                {
                    context.world.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                }
            }

            this.renderBodyPart(part, context);

            context.stack.pop();
            if (context.world != null)
            {
                context.world.pop();
            }
        }

        this.bones.clear();
        context.stack.pop();
        if (context.world != null)
        {
            context.world.pop();
        }
    }

    @Override
    public void collectMatrices(IEntity entity, MatrixStack stack, MatrixCache matrices, String prefix, float transition)
    {
        FormPoseEvents.PARENT_FRAME.invoker().capture(this.form, entity, stack.peek().getPositionMatrix(), prefix, transition);

        ModelInstance model = this.getModel();
        Matrix4f mm = new Matrix4f();
        Matrix4f oo = new Matrix4f();

        stack.push();
        this.applyTransforms(stack, true, transition);
        oo.set(stack.peek().getPositionMatrix());
        stack.pop();

        stack.push();
        this.applyTransforms(stack, false, transition);
        mm.set(stack.peek().getPositionMatrix());

        matrices.put(prefix, mm, oo);

        if (this.animator != null && model != null)
        {
            if (!this.keepPose)
            {
                this.evaluateChannels(entity, model, transition);

                model.form = this.form;
                ModelIKRuntime.apply(model, null, null);
                FormPoseEvents.MODEL_POSE.invoker().apply(this.form, entity, model, transition, null, FormPoseEvents.Pass.MATRICES);
            }

            stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            this.captureMatrices(model);
        }

        for (Map.Entry<String, MatrixCacheEntry> entry : this.bones.entrySet())
        {
            Matrix4f matrix = new Matrix4f();
            Matrix4f o = new Matrix4f();

            stack.push();
            MatrixStackUtils.multiply(stack, entry.getValue().matrix());
            matrix.set(stack.peek().getPositionMatrix());
            stack.pop();

            stack.push();
            MatrixStackUtils.multiply(stack, entry.getValue().origin());
            o.set(stack.peek().getPositionMatrix());
            stack.pop();

            matrices.put(StringUtils.combinePaths(prefix, entry.getKey()), matrix, o, entry.getValue().evaluatedRotation());
        }

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form != null)
            {
                Matrix4f matrix = part.filterBoneMatrix(this.bones.get(part.bone.get()).matrix());

                stack.push();

                if (matrix != null)
                {
                    MatrixStackUtils.multiply(stack, matrix);
                }
                else
                {
                    stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                }

                MatrixStackUtils.applyTransform(stack, part.transform.get());

                FormUtilsClient.getRenderer(form).collectMatrices(part.getRenderEntity(entity), stack, matrices, StringUtils.combinePaths(prefix, part.getId()), transition);

                stack.pop();
            }
        }

        stack.pop();

        this.bones.clear();
    }

    @Override
    public Vector3f getShadowDisplacement(IEntity entity, float transition)
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return super.getShadowDisplacement(entity, transition);
        }

        String anchor = model.getAnchor();

        if (anchor == null || anchor.isEmpty())
        {
            return super.getShadowDisplacement(entity, transition);
        }

        Vector3f current = this.sampleBoneOrigin(entity, transition, anchor, false);
        Vector3f rest = this.sampleBoneOrigin(entity, transition, anchor, true);

        if (current == null || rest == null)
        {
            return super.getShadowDisplacement(entity, transition);
        }

        return current.sub(rest);
    }

    private Vector3f sampleBoneOrigin(IEntity entity, float transition, String bone, boolean rest)
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return null;
        }

        MatrixStack stack = new MatrixStack();

        stack.push();

        if (rest)
        {
            Vector3f scale = model.getScale();

            stack.scale(scale.x, scale.y, scale.z);
        }
        else
        {
            this.applyTransforms(stack, false, transition);
        }

        if (rest || this.animator == null)
        {
            model.model.resetPose();
            model.clearChannels();
        }
        else
        {
            this.evaluateChannels(entity, model, transition);
        }

        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        this.captureMatrices(model);

        Vector3f result = null;
        MatrixCacheEntry entry = this.bones.get(bone);

        if (entry != null)
        {
            stack.push();
            MatrixStackUtils.multiply(stack, entry.origin());
            result = stack.peek().getPositionMatrix().getTranslation(new Vector3f());
            stack.pop();
        }

        this.bones.clear();
        stack.pop();

        return result;
    }

    private final VehicleIkState vehicle = new VehicleIkState();

    public VehicleIkState getVehicle()
    {
        return this.vehicle;
    }

    @Override
    public void tick(IEntity entity)
    {
        this.ensureAnimator(0F);
        this.vehicle.tick(entity, this.form);

        if (this.animator != null)
        {
            this.animator.update(entity);
        }

        if (this.form != null && this.form.hasCape.get())
        {
            if (ActorEntityRenderer.capeRenderer != null)
            {
                ActorEntityRenderer.capeRenderer.tick(entity);
            }
        }
    }
}
