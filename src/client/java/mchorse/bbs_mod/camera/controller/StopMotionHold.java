package mchorse.bbs_mod.camera.controller;

import mchorse.bbs_mod.BBSModClient;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

public final class StopMotionHold
{
    private static int texture = -1;
    private static int fbo = -1;
    private static int width;
    private static int height;
    private static float key = Float.NaN;

    private StopMotionHold()
    {}

    public static void apply(Framebuffer target)
    {
        float current = currentKey();

        if (target == null || Float.isNaN(current))
        {
            key = Float.NaN;

            return;
        }

        int w = target.textureWidth;
        int h = target.textureHeight;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        try
        {
            if (scissor)
            {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }

            ensure(w, h);

            if (current != key)
            {
                blit(target.fbo, fbo, w, h);
                key = current;
            }
            else
            {
                blit(fbo, target.fbo, w, h);
            }
        }
        finally
        {
            if (scissor)
            {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }

            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
        }
    }

    private static float currentKey()
    {
        if (!(BBSModClient.getCameraController().getCurrent() instanceof CameraWorkCameraController controller))
        {
            return Float.NaN;
        }

        boolean live = controller.getContext().playing || BBSModClient.getVideoRecorder().isRecording();

        return live ? controller.stopMotionKey() : Float.NaN;
    }

    private static void blit(int from, int to, int w, int h)
    {
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
    }

    private static void ensure(int w, int h)
    {
        if (fbo > 0 && texture > 0 && width == w && height == h)
        {
            return;
        }

        release();

        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);

        fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);

        width = w;
        height = h;
        key = Float.NaN;
    }

    private static void release()
    {
        if (fbo > 0)
        {
            GL30.glDeleteFramebuffers(fbo);
        }

        if (texture > 0)
        {
            GL11.glDeleteTextures(texture);
        }

        fbo = -1;
        texture = -1;
        key = Float.NaN;
    }
}
