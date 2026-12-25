package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.cubic.render.LatticeDeform;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.film.ContainerItems;
import mchorse.bbs_mod.film.OpenableModel;
import mchorse.bbs_mod.film.OpenableShape;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.forms.renderers.utils.FluidVertexConsumer;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.forms.renderers.utils.FormFx;
import mchorse.bbs_mod.forms.renderers.utils.FormOverlay;
import mchorse.bbs_mod.forms.renderers.utils.ShatterField;
import mchorse.bbs_mod.forms.renderers.utils.SingleBlockRenderView;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.OverlayBlend;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Function;

public class BlockFormRenderer extends FormRenderer<BlockForm>
{
    public static final RenderLayer OVERLAY_TRANSLUCENT_LAYER = RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE, false);

    public static final Color color = new Color();

    private final SingleBlockRenderView fluidView = new SingleBlockRenderView();

    private BlockEntity blockEntity;

    private float transition;
    private float openPrev;
    private float openNow;
    private long openTick = Long.MIN_VALUE;

    public float shownOpenness(float transition)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        float value = this.form.openness.get();
        long tick = mc.world == null ? 0L : mc.world.getTime();

        if (this.openTick == Long.MIN_VALUE || Math.abs(tick - this.openTick) > 1L)
        {
            this.openPrev = this.openNow = value;
        }
        else if (tick != this.openTick)
        {
            this.openPrev = this.openNow;
            this.openNow = value;
        }
        else
        {
            this.openNow = value;
        }

        this.openTick = tick;

        return this.openPrev + (this.openNow - this.openPrev) * Math.max(0F, Math.min(1F, transition));
    }

    private BlockState blockEntityState;

    public BlockFormRenderer(BlockForm form)
    {
        super(form);
    }

    private static VertexConsumerProvider overlayProvider(VertexConsumerProvider consumers)
    {
        return (layer) -> consumers.getBuffer(
            layer == TexturedRenderLayers.getEntityTranslucentCull() || layer == TexturedRenderLayers.getItemEntityTranslucentCull()
                ? OVERLAY_TRANSLUCENT_LAYER
                : layer
        );
    }

    private static void setupOverlay(RenderLayer layer, Color overlay)
    {
        if (layer == OVERLAY_TRANSLUCENT_LAYER)
        {
            RenderSystem.enableCull();
        }

        FormOverlay.bind(overlay);
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        context.batcher.getContext().draw();

        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        MatrixStack matrices = context.batcher.getContext().getMatrices();

        Matrix4f uiMatrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);

        matrices.push();
        MatrixStackUtils.multiply(matrices, uiMatrix);
        matrices.scale(this.form.uiScale.get(), this.form.uiScale.get(), this.form.uiScale.get());
        matrices.translate(-0.5F, 0F, -0.5F);

        matrices.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
        matrices.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

        Color set = Color.white();
        FormColorBlend.blend(set, this.form.color.get());

        Color overlay = this.form.overlayColor.get();
        boolean overlayActive = OverlayBlend.isActive(overlay);
        int previousOverlayTexture = 0;

        if (overlayActive)
        {
            previousOverlayTexture = FormOverlay.bind(overlay);

            CustomVertexConsumerProvider.hijackVertexFormat((layer) -> setupOverlay(layer, overlay));
        }

        consumers.setSubstitute(BBSRendering.getColorConsumer(set));
        consumers.setUI(true);
        this.renderBlock(matrices, overlayActive ? overlayProvider(consumers) : consumers, LightmapTextureManager.MAX_BLOCK_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, false);
        consumers.draw();
        consumers.setUI(false);
        consumers.setSubstitute(null);

        if (overlayActive)
        {
            CustomVertexConsumerProvider.clearRunnables();
            FormOverlay.unbind(previousOverlayTexture);
        }

        matrices.pop();
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        this.transition = context.getTransition();

        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        int light = context.light;

        context.stack.push();
        Matrix4f frame = new Matrix4f(context.stack.peek().getPositionMatrix());

        if (context.world != null)
        {
            context.world.push();
        }
        context.stack.translate(-0.5F, 0F, -0.5F);
        if (context.world != null)
        {
            context.world.translate(-0.5F, 0F, -0.5F);
        }

        Color overlay = this.form.overlayColor.get();
        boolean overlayActive = !context.isPicking() && OverlayBlend.isActive(overlay);
        int previousOverlayTexture = overlayActive ? FormOverlay.bind(overlay) : 0;

        if (context.isPicking())
        {
            CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
            {
                this.setupTarget(context, BBSShaders.getPickerModelsProgram());
                RenderSystem.setShader(BBSShaders::getPickerModelsProgram);
            });

            light = 0;
        }
        else
        {
            CustomVertexConsumerProvider.hijackVertexFormat((l) ->
            {
                RenderSystem.enableBlend();

                if (overlayActive)
                {
                    setupOverlay(l, overlay);
                }
            });
        }

        color.set(context.color);
        FormColorBlend.blend(color, this.form.color.get());

        FormFxValues fx = this.form.fx;
        boolean dissolve = !context.isPicking() && fx.isDissolving() && FormFx.supportsDissolve()
            && FormFx.beginDissolve(fx, new Matrix4f(context.stack.peek().getPositionMatrix()).invert(), 0F, 1F);
        Function<VertexConsumer, VertexConsumer> substitute = BBSRendering.getColorConsumer(color);

        if (dissolve)
        {
            CustomVertexConsumerProvider.hijackVertexFormat(FormFx.withDissolve(overlayActive ? (l) -> setupOverlay(l, overlay) : null));
        }

        if (!context.isPicking() && fx.isShattering())
        {
            substitute = FormFx.shatter(substitute, new ShatterField(fx, context.stack.peek().getPositionMatrix(), ShatterField.CELL, false));
        }

        LatticeDeform bend = context.isPicking() ? null : LatticeDeform.forPlain(this.form);

        if (bend != null)
        {
            substitute = FormFx.lattice(substitute, frame, bend);
        }

        if (!context.isPicking() && !dissolve)
        {
            Vector3f origin = context.stack.peek().getPositionMatrix().getTranslation(new Vector3f());

            FormTranslucentQueue.setSortOrigin(new Matrix4f(RenderSystem.getModelViewMatrix()).transformPosition(origin));
        }

        consumers.setSubstitute(substitute);
        consumers.setOverlay(overlayActive ? overlay : null);

        try
        {
            this.renderBlock(context.stack, overlayActive ? overlayProvider(consumers) : consumers, light, context.overlay, context.isPicking());
            consumers.draw();
        }
        finally
        {
            if (dissolve)
            {
                FormFx.endDissolve();
            }
        }

        consumers.setSubstitute(null);
        consumers.setOverlay(null);
        FormTranslucentQueue.setSortOrigin(null);

        CustomVertexConsumerProvider.clearRunnables();

        if (overlayActive)
        {
            FormOverlay.unbind(previousOverlayTexture);
        }

        context.stack.pop();
        if (context.world != null)
        {
            context.world.pop();
        }

        RenderSystem.enableDepthTest();
    }

    private void renderBlock(MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay, boolean picking)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockState state = this.form.blockState.get();
        BlockRenderType type = state.getRenderType();
        FluidState fluidState = state.getFluidState();

        if (!fluidState.isEmpty())
        {
            RenderLayer layer = RenderLayers.getEntityBlockLayer(fluidState.getBlockState(), false);
            FluidVertexConsumer consumer = new FluidVertexConsumer(consumers.getBuffer(layer), matrices.peek(), overlay);

            mc.getBlockRenderManager().renderFluid(BlockPos.ORIGIN, this.fluidView.set(state, light), consumer, state, fluidState);
        }

        float openness = this.shownOpenness(this.transition);

        if (!picking && OpenableModel.kindOf(state) != null
            && OpenableModel.render(state, openness, this.form.openAngle.get(), OpenableShape.sideOf(this.form), this.form.openablePair.get(), this.form instanceof OpenableForm, matrices, consumers, light, overlay))
        {
            if (this.form instanceof OpenableForm openable)
            {
                ContainerItems.render(openable, openness, matrices, consumers, light, overlay);
            }

            return;
        }

        if (type != BlockRenderType.INVISIBLE)
        {
            mc.getBlockRenderManager().renderBlockAsEntity(state, matrices, consumers, light, overlay);
        }

        if (picking)
        {
            return;
        }

        if (type != BlockRenderType.ENTITYBLOCK_ANIMATED && this.renderBlockEntity(mc, state, matrices, consumers, light, overlay))
        {
            return;
        }

        if (type == BlockRenderType.INVISIBLE && fluidState.isEmpty())
        {
            ItemStack stack = new ItemStack(state.getBlock());

            if (!stack.isEmpty())
            {
                matrices.push();
                matrices.translate(0.5F, 0.5F, 0.5F);
                mc.getItemRenderer().renderItem(stack, ModelTransformationMode.NONE, light, overlay, matrices, consumers, mc.world, 0);
                matrices.pop();
            }
        }
    }

    private boolean renderBlockEntity(MinecraftClient mc, BlockState state, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay)
    {
        if (!(state.getBlock() instanceof BlockEntityProvider provider))
        {
            return false;
        }

        if (this.blockEntity == null || this.blockEntityState != state)
        {
            this.blockEntity = provider.createBlockEntity(BlockPos.ORIGIN, state);
            this.blockEntityState = state;
        }

        if (this.blockEntity == null)
        {
            return false;
        }

        if (this.blockEntity.getWorld() != mc.world)
        {
            this.blockEntity.setWorld(mc.world);
        }

        return mc.getBlockEntityRenderDispatcher().renderEntity(this.blockEntity, matrices, consumers, light, overlay);
    }
}
