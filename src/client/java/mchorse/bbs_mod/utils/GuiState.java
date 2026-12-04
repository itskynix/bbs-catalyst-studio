package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

public class GuiState
{
    private static final Matrix4f baseProjection = new Matrix4f();
    private static final Matrix4f baseModelView = new Matrix4f();
    private static boolean hasBase;

    public static void captureBase()
    {
        baseProjection.set(RenderSystem.getProjectionMatrix());
        baseModelView.set(RenderSystem.getModelViewMatrix());

        hasBase = true;
    }

    public static void restore()
    {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);

        GL11.glDisable(GL11.GL_STENCIL_TEST);
    }

    public static void restoreProjection()
    {
        Window window = MinecraftClient.getInstance().getWindow();

        RenderSystem.viewport(0, 0, window.getFramebufferWidth(), window.getFramebufferHeight());
        GL11.glViewport(0, 0, window.getFramebufferWidth(), window.getFramebufferHeight());

        if (!hasBase)
        {
            return;
        }

        RenderSystem.setProjectionMatrix(baseProjection, VertexSorter.BY_Z);

        ModelViewStack.push();
        ModelViewStack.loadIdentity();
        ModelViewStack.multiply(baseModelView);
        RenderSystem.applyModelViewMatrix();
        ModelViewStack.pop();
    }

    public static void resetMatrices(MatrixStack stack)
    {
        stack.peek().getPositionMatrix().identity();
        stack.peek().getNormalMatrix().identity();
    }

    public static void restoreInMenu()
    {
        restore();
        restoreProjection();

        RenderSystem.depthFunc(GL11.GL_ALWAYS);
    }
}
