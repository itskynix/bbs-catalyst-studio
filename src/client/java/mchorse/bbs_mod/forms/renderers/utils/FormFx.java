package mchorse.bbs_mod.forms.renderers.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.BoneMask;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.function.Consumer;
import java.util.function.Function;

public final class FormFx
{
    private static final Matrix4f TEMP = new Matrix4f();
    private static final float[] PARAMS = new float[4];

    private static Matrix4f relativeRoot;

    private static Object groupOwner;
    private static BoneMask groupMask;

    private static Object maskOwner;
    private static ModelInstance maskModel;
    private static FormFxValues maskFx;
    private static float maskMinY;
    private static float maskHeight;

    private FormFx()
    {}

    public static boolean supportsDissolve()
    {
        return BBSShaders.getModel() != null && !BBSRendering.isIrisWorldShadersEnabled();
    }

    private static boolean params(FormFxValues fx, float minY, float height)
    {
        ShaderProgram program = BBSShaders.getModel();

        if (program == null)
        {
            return false;
        }

        Color burn = fx.dissolveBurnColor.get();
        GlUniform uniform = program.getUniform("DissolveParams");

        PARAMS[0] = fx.dissolveProgress.get();
        PARAMS[1] = fx.dissolveEdge.get();
        PARAMS[2] = fx.dissolveMode.get();
        PARAMS[3] = 3F / Math.max(height, 0.01F);

        if (uniform != null)
        {
            uniform.set(PARAMS[0], PARAMS[1], PARAMS[2], PARAMS[3]);
        }

        uniform = program.getUniform("DissolveBurn");

        if (uniform != null)
        {
            uniform.set(burn.r, burn.g, burn.b, 1F);
        }

        uniform = program.getUniform("DissolveRange");

        if (uniform != null)
        {
            uniform.set(minY, height);
        }

        return true;
    }

    public static boolean beginDissolve(FormFxValues fx, Matrix4f toLocal, float minY, float height)
    {
        if (!params(fx, minY, height))
        {
            return false;
        }

        ShaderProgram program = BBSShaders.getModel();
        GlUniform matrix = program.getUniform("DissolveMat");

        relativeRoot = null;

        if (matrix != null)
        {
            matrix.set(toLocal);
        }

        GlUniform normal = program.getUniform("NormalMat");

        if (normal != null)
        {
            normal.set(new Matrix3f());
        }

        return true;
    }

    public static boolean beginDissolveVao(FormFxValues fx, Object owner, Matrix4f rootModelView, float minY, float height)
    {
        if (!params(fx, minY, height))
        {
            return false;
        }

        relativeRoot = new Matrix4f(rootModelView).invert();

        BoneMask mask = fx.dissolveBones.get();

        if (mask.enabled)
        {
            groupOwner = owner;
            groupMask = mask.copy();

            setProgress(BBSShaders.getModel(), 0F);
        }

        return true;
    }

    public static void applyGroupDissolve(ShaderProgram shader, Object form, String bone)
    {
        if (groupMask == null || relativeRoot == null || shader == null || shader != BBSShaders.getModel())
        {
            return;
        }

        setProgress(shader, form == groupOwner && groupMask.affects(bone) ? PARAMS[0] : 0F);
    }

    private static void setProgress(ShaderProgram shader, float progress)
    {
        GlUniform uniform = shader == null ? null : shader.getUniform("DissolveParams");

        if (uniform != null)
        {
            uniform.set(progress, PARAMS[1], PARAMS[2], PARAMS[3]);
        }
    }

    public static void clearDissolveMask()
    {
        maskOwner = null;
        maskModel = null;
        maskFx = null;
    }

    public static boolean beginDissolveMask(FormFxValues fx, Object owner, ModelInstance model)
    {
        if (!DissolveMask.supports(model))
        {
            return false;
        }

        float[] range = model.getHeightRange();

        maskOwner = owner;
        maskModel = model;
        maskFx = fx;
        maskMinY = range[0];
        maskHeight = range[1];

        return true;
    }

    public static Texture dissolveTexture(ModelInstance model, Texture texture, String material)
    {
        if (maskModel == null || model != maskModel)
        {
            return texture;
        }

        return DissolveMask.apply(maskOwner, maskModel, maskFx, texture, material, maskMinY, maskHeight);
    }

    public static MaskState captureDissolveMask()
    {
        return new MaskState(maskOwner, maskModel, maskFx, maskMinY, maskHeight);
    }

    public static void restoreDissolveMask(MaskState state)
    {
        maskOwner = state.owner;
        maskModel = state.model;
        maskFx = state.fx;
        maskMinY = state.minY;
        maskHeight = state.height;
    }

    public static void onVaoDraw(ShaderProgram shader, Matrix4f modelView)
    {
        if (relativeRoot == null)
        {
            return;
        }

        GlUniform matrix = shader.getUniform("DissolveMat");

        if (matrix != null)
        {
            matrix.set(TEMP.set(relativeRoot).mul(modelView));
        }
    }

    public static void endDissolve()
    {
        ShaderProgram program = BBSShaders.getModel();

        relativeRoot = null;
        groupOwner = null;
        groupMask = null;

        if (program == null)
        {
            return;
        }

        GlUniform uniform = program.getUniform("DissolveParams");

        if (uniform != null)
        {
            uniform.set(0F, 0.1F, 1F, 1F);
        }

        uniform = program.getUniform("DissolveMat");

        if (uniform != null)
        {
            uniform.set(new Matrix4f());
        }
    }

    public static void useDissolveProgram(RenderLayer layer)
    {
        if (layer.getVertexFormat() == VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL)
        {
            RenderSystem.setShader(BBSShaders::getModel);
        }
    }

    public static Consumer<RenderLayer> withDissolve(Consumer<RenderLayer> also)
    {
        return (layer) ->
        {
            RenderSystem.enableBlend();

            if (also != null)
            {
                also.accept(layer);
            }

            useDissolveProgram(layer);
        };
    }

    public static Function<VertexConsumer, VertexConsumer> lattice(Function<VertexConsumer, VertexConsumer> inner, Matrix4f forward, mchorse.bbs_mod.cubic.render.LatticeDeform deform)
    {
        Matrix4f frame = new Matrix4f(forward);

        return (buffer) -> new LatticeVertexConsumer(inner == null ? buffer : inner.apply(buffer), frame, deform);
    }

    public static Function<VertexConsumer, VertexConsumer> shatter(Function<VertexConsumer, VertexConsumer> inner, ShatterField field)
    {
        return (buffer) -> new ShatterVertexConsumer(inner == null ? buffer : inner.apply(buffer), field);
    }

    public record MaskState(Object owner, ModelInstance model, FormFxValues fx, float minY, float height)
    {}
}
