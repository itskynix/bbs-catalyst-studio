package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.utils.InverseViewRotation;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.emitter.ParticleEmitter;
import mchorse.bbs_mod.particles.vfx.render.VfxRenderer;
import mchorse.bbs_mod.particles.vfx.runtime.VfxModelSampler;
import mchorse.bbs_mod.particles.vfx.runtime.VfxRunner;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.function.Supplier;

public class ParticleFormRenderer extends FormRenderer<ParticleForm> implements ITickable
{
    public static long lastUpdate = 0L;

    private ParticleEmitter emitter;
    private VfxRunner vfxRunner;
    private boolean checked;
    private boolean restart;
    private boolean lastFilmPaused;
    private long lastParticleUpdate = lastUpdate;
    private int lastSeed;

    public ParticleFormRenderer(ParticleForm form)
    {
        super(form);
    }

    public ParticleEmitter getEmitter()
    {
        return this.emitter;
    }

    public VfxRunner getVfxRunner()
    {
        return this.vfxRunner;
    }

    private boolean isFilmPaused()
    {
        if (!this.form.filmSync.get())
        {
            return false;
        }

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel film && film.getData() != null)
        {
            return !film.isRunning();
        }

        return false;
    }

    public void ensureEmitter(World world, float transition)
    {
        if (this.lastParticleUpdate < lastUpdate)
        {
            this.lastParticleUpdate = lastUpdate;
            this.checked = false;
        }

        if (!this.checked)
        {
            ParticleScheme scheme = BBSModClient.getParticles().load(this.form.effect.get());

            if (scheme != null)
            {
                if (scheme.isVfx())
                {
                    this.vfxRunner = new VfxRunner();
                    this.vfxRunner.world = world;
                    this.lastSeed = this.form.seed.get();
                    this.vfxRunner.setSystem(scheme.vfxSystem, this.lastSeed, this.form.startOffset.get());
                    this.emitter = null;
                }
                else
                {
                    this.emitter = new ParticleEmitter();
                    this.emitter.setScheme(scheme);
                    this.emitter.setWorld(world);
                    this.vfxRunner = null;
                }
            }

            this.checked = true;
        }

        if (this.vfxRunner != null && !BBSRendering.isIrisShadowPass())
        {
            boolean filmPaused = this.isFilmPaused();

            this.vfxRunner.paused = filmPaused;
            this.vfxRunner.spawnPaused = this.form.paused.get();
            this.vfxRunner.world = world;

            if (this.lastSeed != this.form.seed.get())
            {
                this.lastSeed = this.form.seed.get();
                this.vfxRunner.activeSeed = this.lastSeed;
                this.vfxRunner.restart(this.form.startOffset.get());
            }

            if (this.lastFilmPaused && !filmPaused && this.vfxRunner.systemAge > 0F && !this.restart)
            {
                this.restart = true;
            }

            this.lastFilmPaused = filmPaused;
        }
        else if (this.emitter != null && !BBSRendering.isIrisShadowPass())
        {
            boolean lastPaused = this.emitter.paused;

            this.emitter.paused = this.form.paused.get();

            if (lastPaused != this.emitter.paused && !this.emitter.paused && this.emitter.age > 0 && !this.restart)
            {
                this.restart = true;
            }
        }
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.ensureEmitter(MinecraftClient.getInstance().world, context.getTransition());

        if (this.vfxRunner != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();
            int scale = (y2 - y1) / 2;

            stack.push();
            stack.translate((x2 + x1) / 2, (y2 + y1) / 2, 40);
            MatrixStackUtils.scaleStack(stack, scale, scale, scale);

            this.vfxRunner.textureOverride = this.form.texture.get();
            this.vfxRunner.worldPos.set(0D, 0D, 0D);
            this.vfxRunner.worldRotation.identity();
            VfxRenderer.renderUI(this.vfxRunner, stack, context.getTransition());

            stack.pop();

            return;
        }

        ParticleEmitter emitter = this.emitter;

        if (emitter != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();
            int scale = (y2 - y1) / 2;

            stack.push();
            stack.translate((x2 + x1) / 2, (y2 + y1) / 2, 40);
            MatrixStackUtils.scaleStack(stack, scale, scale, scale);

            this.updateTexture(context.getTransition());
            emitter.lastGlobal.set(new Vector3f(0, 0, 0));
            emitter.rotation.identity();
            emitter.renderUI(stack, context.getTransition());

            stack.pop();
        }
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        this.ensureEmitter(MinecraftClient.getInstance().world, context.transition);

        if (this.vfxRunner != null)
        {
            this.vfxRunner.userParams[0] = this.form.user1.get();
            this.vfxRunner.userParams[1] = this.form.user2.get();
            this.vfxRunner.userParams[2] = this.form.user3.get();
            this.vfxRunner.userParams[3] = this.form.user4.get();
            this.vfxRunner.userParams[4] = this.form.user5.get();
            this.vfxRunner.userParams[5] = this.form.user6.get();
            this.vfxRunner.textureOverride = this.form.texture.get();
            this.vfxRunner.parentModel = VfxModelSampler.findParentModel(this.form);

            Matrix3f viewInverse = InverseViewRotation.forStack();
            Matrix4f matrix = new Matrix4f(viewInverse);

            matrix.mul(InverseViewRotation.stackView().mul(context.stack.peek().getPositionMatrix()));

            Vector3d translation = new Vector3d(matrix.getTranslation(Vectors.TEMP_3F));
            translation.add(context.camera.position.x, context.camera.position.y, context.camera.position.z);

            GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

            gameRenderer.getLightmapTextureManager().enable();
            gameRenderer.getOverlayTexture().setupOverlayColor();

            context.stack.push();
            context.stack.loadIdentity();
            context.stack.multiplyPositionMatrix(InverseViewRotation.stackView().invert().mul(new Matrix4f(viewInverse).invert()));

            this.vfxRunner.worldPos.set(translation);
            this.vfxRunner.worldRotation.set(matrix);

            if (!BBSRendering.isIrisShadowPass())
            {
                boolean shadersEnabled = BBSRendering.isIrisShadersEnabled();

                VertexFormat format = shadersEnabled ? VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL : VertexFormats.POSITION_TEXTURE_COLOR_LIGHT;
                Supplier<ShaderProgram> shader = shadersEnabled
                    ? this.getShader(context, GameRenderer::getRenderTypeEntityTranslucentProgram, BBSShaders::getPickerBillboardProgram)
                    : this.getShader(context, GameRenderer::getParticleProgram, BBSShaders::getPickerParticlesProgram);

                VfxRenderer.render(this.vfxRunner, context.camera, format, shader, context.stack, context.overlay, context.getTransition(), !context.isPicking());
            }

            context.stack.pop();

            gameRenderer.getLightmapTextureManager().disable();
            gameRenderer.getOverlayTexture().teardownOverlayColor();

            return;
        }

        ParticleEmitter emitter = this.emitter;

        if (emitter != null)
        {
            emitter.setUserVariables(
                this.form.user1.get(),
                this.form.user2.get(),
                this.form.user3.get(),
                this.form.user4.get(),
                this.form.user5.get(),
                this.form.user6.get()
            );

            this.updateTexture(context.getTransition());

            Matrix3f viewInverse = InverseViewRotation.forStack();
            Matrix4f matrix = new Matrix4f(viewInverse);

            matrix.mul(InverseViewRotation.stackView().mul(context.stack.peek().getPositionMatrix()));

            Vector3d translation = new Vector3d(matrix.getTranslation(Vectors.TEMP_3F));
            translation.add(context.camera.position.x, context.camera.position.y, context.camera.position.z);

            GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

            gameRenderer.getLightmapTextureManager().enable();
            gameRenderer.getOverlayTexture().setupOverlayColor();

            context.stack.push();
            context.stack.loadIdentity();
            context.stack.multiplyPositionMatrix(InverseViewRotation.stackView().invert().mul(new Matrix4f(viewInverse).invert()));

            emitter.lastGlobal.set(translation);
            emitter.rotation.set(matrix);

            if (!BBSRendering.isIrisShadowPass())
            {
                boolean shadersEnabled = BBSRendering.isIrisShadersEnabled();

                VertexFormat format = shadersEnabled ? VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL : VertexFormats.POSITION_TEXTURE_COLOR_LIGHT;
                Supplier<ShaderProgram> shader = shadersEnabled
                    ? this.getShader(context, GameRenderer::getRenderTypeEntityTranslucentProgram, BBSShaders::getPickerBillboardProgram)
                    : this.getShader(context, GameRenderer::getParticleProgram, BBSShaders::getPickerParticlesProgram);

                emitter.setupCameraProperties(context.camera);
                emitter.render(format, shader, context.stack, context.overlay, context.getTransition(), !context.isPicking());
            }

            context.stack.pop();

            gameRenderer.getLightmapTextureManager().disable();
            gameRenderer.getOverlayTexture().teardownOverlayColor();
        }
    }

    private void updateTexture(float transition)
    {
        if (this.emitter != null)
        {
            this.emitter.texture = this.form.texture.get();
        }
    }

    @Override
    public void tick(IEntity entity)
    {
        this.ensureEmitter(entity.getWorld(), 0F);

        if (this.vfxRunner != null)
        {
            this.vfxRunner.parentModel = VfxModelSampler.findParentModel(this.form);

            if (this.restart)
            {
                this.vfxRunner.restart(this.form.startOffset.get());
                this.restart = false;
            }

            float dt = (1.0F / 20.0F) * Math.max(0F, this.form.speed.get());

            this.vfxRunner.step(dt);

            return;
        }

        if (this.emitter != null)
        {
            if (this.restart)
            {
                this.emitter.stop();
                this.emitter.start();

                this.restart = false;
            }

            this.emitter.update();
        }
    }
}