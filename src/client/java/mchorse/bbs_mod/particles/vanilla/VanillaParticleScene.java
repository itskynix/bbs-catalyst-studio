package mchorse.bbs_mod.particles.vanilla;

import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.ModelViewStack;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.mixin.client.CameraInvoker;
import mchorse.bbs_mod.mixin.client.ParticleManagerInvoker;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class VanillaParticleScene
{
    private static final ParticleTextureSheet[] SHEETS = {
        ParticleTextureSheet.TERRAIN_SHEET,
        ParticleTextureSheet.PARTICLE_SHEET_OPAQUE,
        ParticleTextureSheet.PARTICLE_SHEET_LIT,
        ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT
    };

    private static final int ORIGIN_HEIGHT = 32;

    private static final int MAX_PARTICLES = 4096;

    private static boolean rendering;

    private final List<Particle> particles = new ArrayList<>();
    private final Camera camera = new Camera();
    private final Vector3d origin = new Vector3d();

    public static boolean isRendering()
    {
        return rendering;
    }

    public void clear()
    {
        this.particles.clear();
    }

    public void spawn(ParticleEffect effect, double x, double y, double z, double velocityX, double velocityY, double velocityZ)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;

        if (world == null || this.particles.size() >= MAX_PARTICLES)
        {
            return;
        }

        if (this.particles.isEmpty())
        {
            this.updateOrigin(mc, world);
        }

        Particle particle = ((ParticleManagerInvoker) mc.particleManager).bbs$createParticle(effect,
            this.origin.x + x, this.origin.y + y, this.origin.z + z,
            velocityX, velocityY, velocityZ
        );

        if (particle != null)
        {
            this.particles.add(particle);
        }
    }

    private void updateOrigin(MinecraftClient mc, ClientWorld world)
    {
        Entity anchor = mc.getCameraEntity();
        double x = anchor == null ? 0D : anchor.getX();
        double z = anchor == null ? 0D : anchor.getZ();

        this.origin.set(x, world.getTopY() + ORIGIN_HEIGHT, z);
    }

    public void tick()
    {
        Iterator<Particle> it = this.particles.iterator();

        while (it.hasNext())
        {
            Particle particle = it.next();

            try
            {
                particle.tick();
            }
            catch (Exception e)
            {
                particle.markDead();
            }

            if (!particle.isAlive())
            {
                it.remove();
            }
        }
    }

    public void render(mchorse.bbs_mod.camera.Camera previewCamera, float transition)
    {
        if (this.particles.isEmpty())
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        CameraInvoker standIn = (CameraInvoker) this.camera;

        standIn.bbs$setPos(
            this.origin.x + previewCamera.position.x,
            this.origin.y + previewCamera.position.y,
            this.origin.z + previewCamera.position.z
        );
        standIn.bbs$setRotation(MathUtils.toDeg(previewCamera.rotation.y), -MathUtils.toDeg(previewCamera.rotation.x));

        Matrix4f previousModelView = new Matrix4f(RenderSystem.getModelViewMatrix());

        applyModelView(previewCamera.view);

        LightmapTextureManager lightmap = mc.gameRenderer.getLightmapTextureManager();

        lightmap.enable();

        float[] color = RenderSystem.getShaderColor();
        float previousR = color[0];
        float previousG = color[1];
        float previousB = color[2];
        float previousA = color[3];

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        rendering = true;

        try
        {
            this.renderSheets(transition);
        }
        finally
        {
            rendering = false;

            RenderSystem.setShaderColor(previousR, previousG, previousB, previousA);

            lightmap.disable();

            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();

            applyModelView(previousModelView);
        }
    }

    private static void applyModelView(Matrix4f matrix)
    {

        ModelViewStack.push();
        ModelViewStack.loadIdentity();
        ModelViewStack.multiply(matrix);
        RenderSystem.applyModelViewMatrix();
        ModelViewStack.pop();
    }

    private void renderSheets(float transition)
    {

        boolean culling = GlStateManager.CULL.capState.state;

        RenderSystem.disableCull();

        for (ParticleTextureSheet sheet : SHEETS)
        {
            if (!this.hasSheet(sheet))
            {
                continue;
            }

            RenderSystem.setShader(GameRenderer::getParticleProgram);
            RenderSystem.setShaderTexture(0, sheet == ParticleTextureSheet.TERRAIN_SHEET
                ? SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE
                : SpriteAtlasTexture.PARTICLE_ATLAS_TEXTURE);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);

            BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);

            for (Particle particle : this.particles)
            {
                if (particle.getType() != sheet)
                {
                    continue;
                }

                try
                {
                    particle.buildGeometry(builder, this.camera, transition);
                }
                catch (Exception e)
                {
                    particle.markDead();
                }
            }

            var built = builder.endNullable();

            if (built != null)
            {
                BufferRenderer.drawWithGlobalProgram(built);
            }
        }

        if (culling)
        {
            RenderSystem.enableCull();
        }
    }

    private boolean hasSheet(ParticleTextureSheet sheet)
    {
        for (Particle particle : this.particles)
        {
            if (particle.getType() == sheet)
            {
                return true;
            }
        }

        return false;
    }
}
