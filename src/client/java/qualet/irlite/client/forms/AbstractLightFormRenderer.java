package qualet.irlite.client.forms;

import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import qualet.irlite.IrliteConfig;
import qualet.irlite.client.light.LightCollector;
import org.qualet.irl.light.iris.IrisShadersState;
import org.qualet.irl.light.shadow.ShadowBakeState;

public abstract class AbstractLightFormRenderer<T extends Form> extends FormRenderer<T>
{
    public AbstractLightFormRenderer(T form)
    {
        super(form);
    }

    protected abstract Color lightColor();

    protected abstract Icon icon();

    protected abstract void renderGuide(FormRenderingContext context, Color color, boolean world);

    protected abstract void registerLight(FormRenderingContext context);

    @Override
    protected void render3D(FormRenderingContext context)
    {
        boolean editorPreview = context.type == FormRenderType.PREVIEW || context.modelRenderer || context.ui;

        if (ShadowBakeState.isBaking())
        {
            return;
        }

        if (context.type == FormRenderType.ITEM_INVENTORY && !context.isPicking())
        {
            this.renderItemIcon(context);

            return;
        }

        if (!context.isPicking() && !context.ui && !BBSRendering.isIrisShadowPass()
            && (context.type == FormRenderType.MODEL_BLOCK || context.type == FormRenderType.ENTITY))
        {
            boolean boneAttached = this.form.getParent() instanceof BodyPart part
                && !part.bone.get().isEmpty();

            if (IrisShadersState.isIrisLoaded() && !IrisShadersState.shadersDisabled()
                && (boneAttached || !LightCollector.isHandledByScanner(context)))
            {
                this.registerLight(context);
            }

            if (IrliteConfig.showGuides() || SpotGuideDrag.isFilmSelected(this.form))
            {
                this.renderGuide(context, this.tintedColor(context), true);
            }

            return;
        }

        if (editorPreview && !context.isPicking())
        {
            this.renderGuide(context, this.tintedColor(context), false);

            return;
        }

        if (!context.isPicking())
        {
            return;
        }

        boolean entityPick = context.type == FormRenderType.ENTITY;

        boolean filmPick = entityPick && context.stencilMap.increment && SpotGuideDrag.isReplayEditorActive();

        if (filmPick)
        {
            SpotGuideDrag.markFilmSelected(this.form);
        }

        if (filmPick || (context.modelRenderer && context.stencilMap.increment))
        {
            this.renderStencilHandles(context);
        }

        this.renderPickBox(context);
    }

    protected void renderStencilHandles(FormRenderingContext context)
    {}

    private void renderItemIcon(FormRenderingContext context)
    {
        Icon icon = this.icon();

        if (icon == null || icon.texture == null)
        {
            return;
        }

        Color c = this.lightColor();

        float u1 = icon.x / (float) icon.textureW;
        float v1 = icon.y / (float) icon.textureH;
        float u2 = (icon.x + icon.w) / (float) icon.textureW;
        float v2 = (icon.y + icon.h) / (float) icon.textureH;

        float x1 = -0.45F, x2 = 0.45F;
        float y1 = 0.1F, y2 = 0.9F;
        float z = 0F;

        context.stack.push();

        Matrix4f formMatrix = new Matrix4f(this.createTransform().createMatrix());
        context.stack.peek().getPositionMatrix().mul(formMatrix.invert());

        Matrix4f matrix = context.stack.peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        BBSModClient.getTextures().bindTexture(icon.texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);

        BufferBuilder builder;
        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        builder.vertex(matrix, x1, y1, z).texture(u1, v2).color(c.r, c.g, c.b, 1F)/*$ nx*/.next()/**/;
        builder.vertex(matrix, x2, y1, z).texture(u2, v2).color(c.r, c.g, c.b, 1F)/*$ nx*/.next()/**/;
        builder.vertex(matrix, x2, y2, z).texture(u2, v1).color(c.r, c.g, c.b, 1F)/*$ nx*/.next()/**/;
        builder.vertex(matrix, x1, y1, z).texture(u1, v2).color(c.r, c.g, c.b, 1F)/*$ nx*/.next()/**/;
        builder.vertex(matrix, x2, y2, z).texture(u2, v1).color(c.r, c.g, c.b, 1F)/*$ nx*/.next()/**/;
        builder.vertex(matrix, x1, y2, z).texture(u1, v1).color(c.r, c.g, c.b, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);

        RenderSystem.enableCull();

        context.stack.pop();
    }

    private Color tintedColor(FormRenderingContext context)
    {
        Color c = this.lightColor().copy();
        c.mul(context.color);

        return c;
    }

    private void renderPickBox(FormRenderingContext context)
    {
        Color c = this.tintedColor(context);

        context.stack.push();
        context.stack.translate(-0.25, 0, -0.25);

        CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
        {
            this.setupTarget(context, BBSShaders.getPickerModelsProgram());
            RenderSystem.setShader(BBSShaders::getPickerModelsProgram);
        });

        Draw.renderBox(context.stack, 0, 0, 0, 0.5, 0.5, 0.5, c.r, c.g, c.b);

        CustomVertexConsumerProvider.clearRunnables();
        RenderSystem.enableDepthTest();

        context.stack.pop();
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        int tint = this.lightColor().getARGBColor();
        int cw = x2 - x1;
        int ch = y2 - y1;
        int pad = 6;
        int size = Math.min(cw, ch) - pad * 2;

        if (size < 12)
        {
            size = Math.min(cw, ch);
        }

        float ix = x1 + (cw - size) / 2F;
        float iy = y1 + (ch - size) / 2F;

        context.batcher.box(ix, iy, ix + size, iy + size, Colors.A50 | 0x1a1a1e);

        Icon icon = this.icon();
        Texture atlas = BBSModClient.getTextures().getTexture(icon.texture);
        context.batcher.texturedBox(
            atlas, tint, ix, iy, size, size,
            icon.x, icon.y, icon.x + icon.w, icon.y + icon.h,
            icon.textureW, icon.textureH
        );
    }
}
