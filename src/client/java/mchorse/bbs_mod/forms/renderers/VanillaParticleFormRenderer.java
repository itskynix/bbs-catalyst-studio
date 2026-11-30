package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.utils.InverseViewRotation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.brigadier.StringReader;
//? if >=1.21
/*import net.minecraft.command.argument.ParticleEffectArgumentType;*/
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;
import mchorse.bbs_mod.particles.vanilla.VanillaParticlePreview;
import mchorse.bbs_mod.particles.vanilla.VanillaParticleScene;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

public class VanillaParticleFormRenderer extends FormRenderer<VanillaParticleForm> implements ITickable
{
    private static final int RENDER_GRACE_TICKS = 4;

    private static final int MAX_CATCHUP = 10;

    private Vector3d pos = new Vector3d();
    private Vector3f vel = new Vector3f();
    private Matrix3f rot = new Matrix3f();
    private int tick;

    private VanillaParticleScene scene;
    private int previewTicks;
    private int worldRenderTicks;
    private long lastPreviewTick = Long.MIN_VALUE;

    public VanillaParticleFormRenderer(VanillaParticleForm form)
    {
        super(form);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        int size = Math.min(x2 - x1, y2 - y1) - 4;
        float x = (x1 + x2 - size) / 2F;
        float y = (y1 + y2 - size) / 2F;

        VanillaParticlePreview.render(context, this.form.settings.get().particle, x, y, size, Colors.WHITE);
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        super.render3D(context);

        Matrix4f matrix = new Matrix4f(InverseViewRotation.get());

        matrix.mul(context.stack.peek().getPositionMatrix());

        Vector3d translation = new Vector3d(matrix.getTranslation(Vectors.TEMP_3F));

        if (context.modelRenderer)
        {
            translation.add(context.camera.position);
        }
        else
        {
            Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();

            translation.add(camera.getPos().x, camera.getPos().y, camera.getPos().z);

            this.worldRenderTicks = RENDER_GRACE_TICKS;
        }

        this.pos.set(translation);
        this.vel.set(0F, 0F, 1F);
        this.rot.set(matrix).transform(this.vel);

        if (context.modelRenderer && !context.isPicking())
        {
            this.previewTicks = RENDER_GRACE_TICKS;

            this.updatePreview(context.modelRendererTick);
            this.getScene().render(context.camera, context.getTransition());
        }
    }

    private VanillaParticleScene getScene()
    {
        if (this.scene == null)
        {
            this.scene = new VanillaParticleScene();
        }

        return this.scene;
    }

    private void updatePreview(long tick)
    {
        VanillaParticleScene scene = this.getScene();

        if (this.lastPreviewTick == Long.MIN_VALUE)
        {
            this.lastPreviewTick = tick;
        }

        long elapsed = tick - this.lastPreviewTick;

        this.lastPreviewTick = tick;

        if (elapsed > MAX_CATCHUP)
        {
            scene.clear();

            elapsed = 1;
        }

        for (long i = 0; i < elapsed; i++)
        {
            scene.tick();
            this.emitTick(scene::spawn);
        }
    }

    @Override
    public void tick(IEntity entity)
    {
        if (this.previewTicks > 0)
        {
            this.previewTicks -= 1;

            return;
        }

        if (this.scene != null)
        {
            this.scene = null;
            this.lastPreviewTick = Long.MIN_VALUE;
        }

        World world = entity.getWorld();

        if (world == null)
        {
            return;
        }

        if (this.worldRenderTicks > 0)
        {
            this.worldRenderTicks -= 1;
        }
        else
        {
            this.updateFromEntity(entity);
        }

        this.emitTick((effect, x, y, z, velocityX, velocityY, velocityZ) ->
            world.addParticle(effect, true, x, y, z, velocityX, velocityY, velocityZ));
    }

    private void updateFromEntity(IEntity entity)
    {
        Matrix4f matrix = new Matrix4f().rotateY(MathUtils.toRad(-entity.getBodyYaw()));

        matrix.mul(this.createTransform().createMatrix());

        Vector3f translation = matrix.getTranslation(new Vector3f());

        this.pos.set(entity.getX() + translation.x, entity.getY() + translation.y, entity.getZ() + translation.z);
        this.rot.set(matrix);
        this.vel.set(0F, 0F, 1F);
        this.rot.transform(this.vel);
    }

    private void emitTick(ParticleSink sink)
    {
        if (this.form.paused.get())
        {
            return;
        }

        if (this.tick <= 0)
        {
            this.emit(sink);

            this.tick = this.form.frequency.get();
        }

        this.tick -= 1;
    }

    private void emit(ParticleSink sink)
    {
        Matrix3f m = Matrices.TEMP_3F;
        Vector3f v = Vectors.TEMP_3F;
        Vector3f temp3f = new Vector3f();

        ParticleEffect effect = this.getEffect();
        float velocity = this.form.velocity.get();
        int count = this.form.count.get();

        for (int i = 0; i < count; i++)
        {
            float velocityX = this.vel.x * velocity;
            float velocityY = this.vel.y * velocity;
            float velocityZ = this.vel.z * velocity;
            float sh = MathUtils.toRad(this.form.scatteringYaw.get()) * (float) (Math.random() - 0.5D);
            float sv = MathUtils.toRad(this.form.scatteringPitch.get()) * (float) (Math.random() - 0.5D);

            m.identity()
                .rotateY(sh)
                .rotateX(sv)
                .transform(v.set(velocityX, velocityY, velocityZ));

            temp3f.set(
                (Math.random() * 2F - 1F) * this.form.offsetX.get(),
                (Math.random() * 2F - 1F) * this.form.offsetY.get(),
                (Math.random() * 2F - 1F) * this.form.offsetZ.get()
            );

            if (this.form.local.get())
            {
                this.rot.transform(temp3f);
            }

            double x = this.pos.x + temp3f.x;
            double y = this.pos.y + temp3f.y;
            double z = this.pos.z + temp3f.z;

            sink.spawn(effect, x, y, z, v.x, v.y, v.z);
        }
    }

    //? if >=1.21 {
    /*private static String legacyArguments(String id, String arguments)
    {
        if (arguments.isEmpty() || arguments.startsWith("{"))
        {
            return arguments;
        }

        String[] parts = arguments.split("\s+");

        try
        {
            switch (id)
            {
                case "minecraft:dust":
                    return "{color:[" + parts[0] + "f," + parts[1] + "f," + parts[2] + "f],scale:" + parts[3] + "f}";
                case "minecraft:dust_color_transition":
                    return "{from_color:[" + parts[0] + "f," + parts[1] + "f," + parts[2] + "f],scale:" + parts[3] + "f,to_color:[" + parts[4] + "f," + parts[5] + "f," + parts[6] + "f]}";
                case "minecraft:block":
                case "minecraft:block_marker":
                case "minecraft:falling_dust":
                    return "{block_state:\"" + arguments + "\"}";
                case "minecraft:item":
                    return "{item:\"" + parts[0] + "\"}";
                default:
                    return "";
            }
        }
        catch (RuntimeException e)
        {
            return "";
        }
    }
    *///?}

    private ParticleEffect getEffect()
    {
        ParticleSettings settings = this.form.settings.get();
        ParticleType type = Registries.PARTICLE_TYPE.get(settings.particle);

        try
        {
            if (type != null)
            {
                //? if >=1.21 {
                /*String id = Registries.PARTICLE_TYPE.getId(type).toString();

                return ParticleEffectArgumentType.readParameters(new StringReader(id + legacyArguments(id, settings.arguments.trim())), VersionCompat.lookup(MinecraftClient.getInstance().world));
                *///?} else {
                return type.getParametersFactory().read(type, new StringReader(" " + settings.arguments));
                //?}
            }
        }
        catch (Exception e)
        {}

        return ParticleTypes.FLAME;
    }

    private interface ParticleSink
    {
        public void spawn(ParticleEffect effect, double x, double y, double z, double velocityX, double velocityY, double velocityZ);
    }
}
