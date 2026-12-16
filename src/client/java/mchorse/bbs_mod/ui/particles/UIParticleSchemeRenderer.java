package mchorse.bbs_mod.ui.particles;

import mchorse.bbs_mod.utils.InverseViewRotation;
import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.components.expiration.ParticleComponentKillPlane;
import mchorse.bbs_mod.particles.emitter.ParticleEmitter;
import mchorse.bbs_mod.particles.vfx.render.VfxRenderer;
import mchorse.bbs_mod.particles.vfx.runtime.VfxRunner;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class UIParticleSchemeRenderer extends UIModelRenderer
{
    public ParticleEmitter emitter;
    public VfxRunner vfxRunner;
    public boolean vfxPaused;
    public float vfxSpeed = 1F;
    public boolean showGround = true;
    public boolean showAxes = false;
    public boolean solidBackdrop = false;

    private static NativeImageBackedTexture whiteLightmapTexture;

    private Vector3f vector = new Vector3f(0, 0, 0);

    private static int getWhiteLightmapTextureId()
    {
        if (whiteLightmapTexture == null)
        {
            whiteLightmapTexture = new NativeImageBackedTexture(16, 16, false);

            NativeImage image = whiteLightmapTexture.getImage();

            for (int y = 0; y < 16; y++)
            {
                for (int x = 0; x < 16; x++)
                {
                    image.setColor(x, y, -1);
                }
            }

            whiteLightmapTexture.upload();
        }

        return whiteLightmapTexture.getGlId();
    }

    public UIParticleSchemeRenderer()
    {
        super();

        this.emitter = new ParticleEmitter();
    }

    public void setScheme(ParticleScheme scheme)
    {
        if (scheme != null && scheme.isVfx())
        {
            this.emitter = new ParticleEmitter();
            this.vfxRunner = new VfxRunner();
            this.vfxRunner.previewGroundCollision = this.showGround;
            this.vfxRunner.setSystem(scheme.vfxSystem, scheme.vfxSystem.seed);
        }
        else
        {
            this.vfxRunner = null;
            this.emitter = new ParticleEmitter();
            this.emitter.setScheme(scheme);
        }
    }

    public void restartVfx()
    {
        if (this.vfxRunner != null)
        {
            this.vfxRunner.previewGroundCollision = this.showGround;
            this.vfxRunner.restart();
        }
        else if (this.emitter != null && this.emitter.scheme != null)
        {
            this.setScheme(this.emitter.scheme);
        }
    }

    public void stepOnceVfx()
    {
        if (this.vfxRunner != null)
        {
            this.vfxRunner.previewGroundCollision = this.showGround;
            this.vfxRunner.stepOnce();
        }
    }

    @Override
    protected boolean usesBackdrop()
    {
        return !this.solidBackdrop && this.vfxRunner == null;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.solidBackdrop || this.vfxRunner != null)
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());
            context.batcher.gradientVBox(
                this.area.x, this.area.y, this.area.ex(), this.area.ey(),
                Colors.setA(Colors.WHITE, 0.03F),
                Colors.setA(0, 0.22F)
            );
        }

        super.render(context);

        if (this.vfxRunner != null && this.vfxRunner.system != null)
        {
            String label = this.vfxRunner.getTotalParticleCount() + " / " + this.vfxRunner.system.maxParticles + " P · " + String.format("%.2fs", this.vfxRunner.systemAge);

            context.batcher.textShadow(label, this.area.ex() - 6 - context.batcher.getFont().getWidth(label), this.area.ey() - 14);
        }
        else if (this.emitter != null && this.emitter.scheme != null)
        {
            String label = this.emitter.particles.size() + "P - " + this.emitter.age + "A";

            context.batcher.textShadow(label, this.area.ex() - 4 - context.batcher.getFont().getWidth(label), this.area.ey() - 12);
        }
    }

    @Override
    protected void update()
    {
        super.update();

        if (this.vfxRunner != null)
        {
            this.vfxRunner.worldPos.set(0D, 0D, 0D);
            this.vfxRunner.worldRotation.identity();
            this.vfxRunner.previewGroundCollision = this.showGround;
            this.vfxRunner.paused = this.vfxPaused;
            this.vfxRunner.step((1.0F / 20.0F) * Math.max(0.05F, this.vfxSpeed));
        }
        else if (this.emitter != null)
        {
            this.emitter.rotation.identity();
            this.emitter.update();
        }
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.vfxRunner != null && this.vfxRunner.system != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();

            stack.push();
            stack.loadIdentity();
            stack.multiplyPositionMatrix(new Matrix4f(InverseViewRotation.get()).invert());

            if (this.showAxes)
            {
                Draw.coolerAxes(stack, 0.75F, 0.012F);
            }

            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            RenderSystem.setShaderTexture(2, getWhiteLightmapTextureId());

            VfxRenderer.render(this.vfxRunner, this.camera, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, GameRenderer::getParticleProgram, stack, OverlayTexture.DEFAULT_UV, context.getTransition(), true);

            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
            stack.pop();

            return;
        }

        if (this.emitter == null || this.emitter.scheme == null)
        {
            return;
        }

        this.emitter.setupCameraProperties(this.camera);
        this.emitter.rotation.identity();

        MatrixStack stack = context.batcher.getContext().getMatrices();

        stack.push();
        stack.loadIdentity();
        stack.multiplyPositionMatrix(new Matrix4f(InverseViewRotation.get()).invert());

        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        RenderSystem.setShaderTexture(2, getWhiteLightmapTextureId());

        this.emitter.render(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, GameRenderer::getParticleProgram, stack, OverlayTexture.DEFAULT_UV, context.getTransition(), true);
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();

        stack.pop();

        ParticleComponentKillPlane plane = this.emitter.scheme.get(ParticleComponentKillPlane.class);

        if (plane.a != 0 || plane.b != 0 || plane.c != 0)
        {
            this.renderPlane(context, plane.a, plane.b, plane.c, plane.d);
        }
    }

    private void renderPlane(UIContext context, float a, float b, float c, float d)
    {
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();
        BufferBuilder builder;
        final float alpha = 0.5F;

        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        this.calculate(0, 0, a, b, c, d);
        builder.vertex(matrix, this.vector.x, this.vector.y, this.vector.z).color(0, 1, 0, alpha)/*$ nx*/.next()/**/;
        this.calculate(0, 1, a, b, c, d);
        builder.vertex(matrix, this.vector.x, this.vector.y, this.vector.z).color(0, 1, 0, alpha)/*$ nx*/.next()/**/;
        this.calculate(1, 0, a, b, c, d);
        builder.vertex(matrix, this.vector.x, this.vector.y, this.vector.z).color(0, 1, 0, alpha)/*$ nx*/.next()/**/;

        this.calculate(1, 0, a, b, c, d);
        builder.vertex(matrix, this.vector.x, this.vector.y, this.vector.z).color(0, 1, 0, alpha)/*$ nx*/.next()/**/;
        this.calculate(0, 1, a, b, c, d);
        builder.vertex(matrix, this.vector.x, this.vector.y, this.vector.z).color(0, 1, 0, alpha)/*$ nx*/.next()/**/;
        this.calculate(1, 1, a, b, c, d);
        builder.vertex(matrix, this.vector.x, this.vector.y, this.vector.z).color(0, 1, 0, alpha)/*$ nx*/.next()/**/;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableCull();
        Bufs.draw(builder);
        RenderSystem.enableCull();
    }

    private void calculate(float i, float j, float a, float b, float c, float d)
    {
        final float radius = 5;

        if (b != 0)
        {
            this.vector.x = -radius + radius * 2 * i;
            this.vector.z = -radius + radius * 2 * j;
            this.vector.y = (a * this.vector.x + c * this.vector.z + d) / -b;
        }
        else if (a != 0)
        {
            this.vector.y = -radius + radius * 2 * i;
            this.vector.z = -radius + radius * 2 * j;
            this.vector.x = (b * this.vector.y + c * this.vector.z + d) / -a;
        }
        else if (c != 0)
        {
            this.vector.x = -radius + radius * 2 * i;
            this.vector.y = -radius + radius * 2 * j;
            this.vector.z = (b * this.vector.y + a * this.vector.x + d) / -c;
        }
    }

    @Override
    protected void renderGrid(UIContext context)
    {
        super.renderGrid(context);

        if (UIBaseMenu.shouldRenderAxes())
        {
            Draw.coolerAxes(context.batcher.getContext().getMatrices(), 1F, 0.005F);
        }
    }
}