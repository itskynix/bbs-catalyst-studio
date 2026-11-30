package mchorse.bbs_mod.forms;

import com.google.common.collect.ImmutableSet;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gl.framebuffer.GlFramebuffer;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.targets.RenderTarget;
import net.irisshaders.iris.targets.RenderTargets;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

final class IrisPortalTerrain
{
    private static final Map<WorldRenderingPipeline, Map<String, GlFramebuffer>> framebuffers = new WeakHashMap<>();

    private static Field renderTargetsField;
    private static Field depthVersionField;
    private static boolean versionFailed;
    private static boolean failed;

    private IrisPortalTerrain()
    {}

    static int retarget()
    {
        if (failed)
        {
            return 0;
        }

        try
        {
            WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();

            if (!(pipeline instanceof IrisRenderingPipeline iris) || iris.isBeforeTranslucent)
            {
                return 0;
            }

            RenderTargets targets = renderTargets(iris);

            if (targets == null)
            {
                return 0;
            }

            int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int[] drawBuffers = colorBuffersOf(targets);

            if (bound == 0 || drawBuffers == null || drawBuffers.length == 0)
            {
                return 0;
            }

            StringBuilder key = new StringBuilder().append(bound);

            for (int buffer : drawBuffers)
            {
                RenderTarget target = targets.get(buffer);

                key.append(':').append(buffer).append('/').append(target.getMainTexture()).append('/').append(target.getAltTexture());
            }

            Map<String, GlFramebuffer> known = framebuffers.computeIfAbsent(pipeline, (p) -> new HashMap<>());
            GlFramebuffer framebuffer = known.get(key.toString());

            if (framebuffer == null)
            {
                ImmutableSet<Integer> flipped = iris.getFlippedAfterTranslucent();

                framebuffer = targets.createGbufferFramebuffer(flipped, drawBuffers);
                known.put(key.toString(), framebuffer);
            }

            framebuffer.bind();

            return framebuffer.getId();
        }
        catch (Throwable e)
        {
            failed = true;

            System.err.println("[BBS] Pointing portal terrain at the shader pack's buffers failed, and is left out from now on: " + e);
            e.printStackTrace();

            return 0;
        }
        finally
        {
            GL11.glGetError();
        }
    }

    private static int[] colorBuffersOf(RenderTargets targets)
    {
        int max = GL11.glGetInteger(GL20.GL_MAX_DRAW_BUFFERS);
        int[] found = new int[max];
        int count = 0;

        for (int i = 0; i < max; i++)
        {
            int attachment = GL11.glGetInteger(GL20.GL_DRAW_BUFFER0 + i);

            if (attachment == GL11.GL_NONE)
            {
                break;
            }

            int texture = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, attachment, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
            int buffer = bufferOf(targets, texture);

            if (buffer < 0)
            {
                return null;
            }

            found[count++] = buffer;
        }

        int[] result = new int[count];

        System.arraycopy(found, 0, result, 0, count);

        return result;
    }

    private static int bufferOf(RenderTargets targets, int texture)
    {
        if (texture <= 0)
        {
            return -1;
        }

        for (int i = 0; i < targets.getRenderTargetCount(); i++)
        {
            RenderTarget target = targets.get(i);

            if (target != null && (target.getMainTexture() == texture || target.getAltTexture() == texture))
            {
                return i;
            }
        }

        return -1;
    }

    static void depthRebuilt(net.minecraft.client.gl.Framebuffer framebuffer)
    {
        if (versionFailed || framebuffer == null)
        {
            return;
        }

        try
        {
            if (depthVersionField == null)
            {
                depthVersionField = findField(framebuffer.getClass(), "iris$depthBufferVersion");
                depthVersionField.setAccessible(true);
            }

            depthVersionField.setInt(framebuffer, depthVersionField.getInt(framebuffer) + 1);
        }
        catch (Throwable e)
        {
            versionFailed = true;

            System.err.println("[BBS] Telling Iris about the portal stencil failed; reload the shader pack (F3+R) if portals spill out of their windows: " + e);
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException
    {
        for (Class<?> c = type; c != null; c = c.getSuperclass())
        {
            try
            {
                return c.getDeclaredField(name);
            }
            catch (NoSuchFieldException e)
            {}
        }

        for (Class<?> c = type; c != null; c = c.getSuperclass())
        {
            for (Field field : c.getDeclaredFields())
            {
                if (field.getType() == int.class && field.getName().contains("depthBufferVersion"))
                {
                    return field;
                }
            }
        }

        throw new NoSuchFieldException(name);
    }

    private static RenderTargets renderTargets(IrisRenderingPipeline pipeline) throws ReflectiveOperationException
    {
        if (renderTargetsField == null)
        {
            renderTargetsField = IrisRenderingPipeline.class.getDeclaredField("renderTargets");
            renderTargetsField.setAccessible(true);
        }

        return (RenderTargets) renderTargetsField.get(pipeline);
    }
}
