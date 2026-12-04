package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.utils.VertexUtils;
import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.chain.ChainState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Supplier;

public class ChainFormRenderer extends FormRenderer<ChainForm>
{
    private static final Link ROPE = new Link(BBSPhysics.ASSETS, "textures/chain.png");

    private final Vector3f position = new Vector3f();
    private final Quaternionf rotation = new Quaternionf();
    private final Matrix4f segment = new Matrix4f();

    private Vector3f[] seams = new Vector3f[0];

    private Quaternionf[] turns = new Quaternionf[0];

    private final Vector3f end = new Vector3f();
    private final Vector3f direction = new Vector3f();
    private final Vector3f down = new Vector3f();
    private final Quaternionf aim = new Quaternionf();

    public ChainFormRenderer(ChainForm form)
    {
        super(form);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        MatrixStack stack = context.batcher.getContext().getMatrices();

        stack.push();

        Matrix4f uiMatrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);

        this.applyTransforms(uiMatrix, context.getTransition());
        MatrixStackUtils.multiply(stack, uiMatrix);
        stack.translate(0F, 1F, 0F);
        stack.scale(1.5F, 1.5F, 1.5F);

        stack.translate(0F, this.form.length.get() / 2F, 0F);

        this.renderChain(null, stack, OverlayTexture.DEFAULT_UV, LightmapTextureManager.MAX_LIGHT_COORDINATE, 0F);

        stack.pop();
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        this.renderChain(context, context.stack, context.overlay, context.light, context.getTransition());
    }

    private void renderChain(FormRenderingContext context, MatrixStack stack, int overlay, int light, float transition)
    {
        int segments = this.form.segments.get();
        float segmentLength = this.form.getSegmentLength();

        ChainState state = this.form.state;
        boolean simulated = state != null && state.isKnown() && state.getSegments() == segments;

        Form link = context == null ? null : this.form.link.get();

        this.fillSeams(segments, segmentLength, transition, simulated ? state : null);

        for (int i = 0; i < segments; i++)
        {
            this.direction.set(this.seams[i + 1]).sub(this.seams[i]);

            float span = this.direction.length();

            if (span < 1.0e-5F)
            {
                continue;
            }

            this.direction.div(span);

            this.down.set(0F, -1F, 0F);
            this.turns[i].transform(this.down);
            this.aim.rotationTo(this.down, this.direction).mul(this.turns[i]);

            this.segment.identity()
                .translate(this.seams[i])
                .rotate(this.aim)
                .scale(1F, span / segmentLength, 1F);

            stack.push();
            MatrixStackUtils.multiply(stack, this.segment);

            if (link != null)
            {
                FormUtilsClient.render(link, context);
            }
            else
            {
                this.renderBand(context, stack, overlay, light, segmentLength);
            }

            stack.pop();
        }
    }

    private void fillSeams(int segments, float segmentLength, float transition, ChainState state)
    {
        if (this.seams.length != segments + 1)
        {
            this.seams = new Vector3f[segments + 1];
            this.turns = new Quaternionf[segments];

            for (int i = 0; i <= segments; i++)
            {
                this.seams[i] = new Vector3f();

                if (i < segments)
                {
                    this.turns[i] = new Quaternionf();
                }
            }
        }

        if (state == null)
        {
            for (int i = 0; i <= segments; i++)
            {
                this.seams[i].set(0F, -i * segmentLength, 0F);

                if (i < segments)
                {
                    this.turns[i].identity();
                }
            }

            return;
        }

        for (int i = 0; i < segments; i++)
        {
            state.getPosition(i, transition, this.position);
            state.getRotation(i, transition, this.rotation);

            this.turns[i].set(this.rotation);

            this.down.set(0F, segmentLength / 2F, 0F);
            this.rotation.transform(this.down);

            this.end.set(this.position).sub(this.down);
            this.position.add(this.down);

            if (i == 0)
            {
                this.seams[0].set(this.position);
            }
            else
            {
                this.seams[i].add(this.position).mul(0.5F);
            }

            this.seams[i + 1].set(this.end);
        }
    }

    private void renderBand(FormRenderingContext context, MatrixStack stack, int overlay, int light, float segmentLength)
    {
        float width = Math.max(this.form.radius.get(), 0.03F);

        Texture texture = BBSModClient.getTextures().getTexture(ROPE);

        Supplier<ShaderProgram> shader = context == null
            ? GameRenderer::getRenderTypeEntityTranslucentProgram
            : this.getShader(context, GameRenderer::getRenderTypeEntityTranslucentProgram, BBSShaders::getPickerBillboardProgram);

        GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

        gameRenderer.getLightmapTextureManager().enable();
        gameRenderer.getOverlayTexture().setupOverlayColor();

        ShaderProgram finalShader = shader.get();

        BBSModClient.getTextures().bindTexture(texture);
        RenderSystem.setShader(() -> finalShader);

        texture.bind();

        BufferBuilder builder;
        Matrix4f matrix = stack.peek().getPositionMatrix();
        Matrix3f normal = stack.peek().getNormalMatrix();

        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);

        this.strip(builder, matrix, normal, overlay, light, width, segmentLength, true);
        this.strip(builder, matrix, normal, overlay, light, width, segmentLength, false);

        RenderSystem.defaultBlendFunc();
        RenderSystem.enableBlend();

        Bufs.draw(builder);

        gameRenderer.getLightmapTextureManager().disable();
        gameRenderer.getOverlayTexture().teardownOverlayColor();
    }

    private void strip(BufferBuilder builder, Matrix4f matrix, Matrix3f normal, int overlay, int light, float width, float length, boolean acrossX)
    {
        float x1 = acrossX ? -width : 0F;
        float z1 = acrossX ? 0F : -width;
        float x2 = acrossX ? width : 0F;
        float z2 = acrossX ? 0F : width;

        float nx = acrossX ? 0F : 1F;
        float nz = acrossX ? 1F : 0F;

        this.corner(builder, matrix, normal, x1, -length, z1, 0F, 1F, overlay, light, nx, nz);
        this.corner(builder, matrix, normal, x2, -length, z2, 1F, 1F, overlay, light, nx, nz);
        this.corner(builder, matrix, normal, x1, 0F, z1, 0F, 0F, overlay, light, nx, nz);

        this.corner(builder, matrix, normal, x2, -length, z2, 1F, 1F, overlay, light, nx, nz);
        this.corner(builder, matrix, normal, x2, 0F, z2, 1F, 0F, overlay, light, nx, nz);
        this.corner(builder, matrix, normal, x1, 0F, z1, 0F, 0F, overlay, light, nx, nz);

        this.corner(builder, matrix, normal, x1, 0F, z1, 0F, 0F, overlay, light, -nx, -nz);
        this.corner(builder, matrix, normal, x2, -length, z2, 1F, 1F, overlay, light, -nx, -nz);
        this.corner(builder, matrix, normal, x1, -length, z1, 0F, 1F, overlay, light, -nx, -nz);

        this.corner(builder, matrix, normal, x1, 0F, z1, 0F, 0F, overlay, light, -nx, -nz);
        this.corner(builder, matrix, normal, x2, 0F, z2, 1F, 0F, overlay, light, -nx, -nz);
        this.corner(builder, matrix, normal, x2, -length, z2, 1F, 1F, overlay, light, -nx, -nz);
    }

    private void corner(BufferBuilder builder, Matrix4f matrix, Matrix3f normal, float x, float y, float z, float u, float v, int overlay, int light, float nx, float nz)
    {
        VertexUtils.normal(builder.vertex(matrix, x, y, z)
            .color(1F, 1F, 1F, 1F)
            .texture(u, v)
            .overlay(overlay)
            .light(light), normal, nx, 0F, nz)/*$ nx*/.next()/**/;
    }
}
