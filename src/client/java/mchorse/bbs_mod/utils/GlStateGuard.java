package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.GameRenderer;

import java.nio.ByteBuffer;

public class GlStateGuard
{
    private final int[] viewport = new int[4];
    private final int[] scissorBox = new int[4];
    private final byte[] colorMask = new byte[4];
    private boolean scissor;
    private boolean depthTest;
    private boolean depthMask;
    private boolean blend;
    private boolean cull;
    private int depthFunc;
    private int framebuffer;
    private int activeTexture;

    public static GlStateGuard capture()
    {
        GlStateGuard guard = new GlStateGuard();

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, guard.viewport);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, guard.scissorBox);

        guard.scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        guard.depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        guard.depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        guard.blend = GL11.glIsEnabled(GL11.GL_BLEND);
        guard.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        guard.depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        guard.framebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        guard.activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            ByteBuffer mask = stack.malloc(4);

            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);

            for (int i = 0; i < 4; i++)
            {
                guard.colorMask[i] = mask.get(i);
            }
        }

        return guard;
    }

    public void restore()
    {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.framebuffer);
        RenderSystem.viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
        GL11.glViewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);

        if (this.scissor)
        {
            RenderSystem.enableScissor(this.scissorBox[0], this.scissorBox[1], this.scissorBox[2], this.scissorBox[3]);
        }
        else
        {
            RenderSystem.disableScissor();
        }

        RenderSystem.colorMask(this.colorMask[0] != 0, this.colorMask[1] != 0, this.colorMask[2] != 0, this.colorMask[3] != 0);
        RenderSystem.depthMask(this.depthMask);
        RenderSystem.depthFunc(this.depthFunc);

        if (this.depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        if (this.blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        if (this.cull) RenderSystem.enableCull(); else RenderSystem.disableCull();

        ShaderProgram any = GameRenderer.getPositionColorProgram();

        if (any != null)
        {
            any.unbind();
        }
        else
        {
            GlStateManager._glUseProgram(0);
        }

        VertexBuffer.unbind();
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        RenderSystem.activeTexture(this.activeTexture);
    }
}
