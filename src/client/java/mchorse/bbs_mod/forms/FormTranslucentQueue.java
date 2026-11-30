package mchorse.bbs_mod.forms;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.cubic.render.vao.IModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.forms.renderers.utils.FormOverlay;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class FormTranslucentQueue
{
    public static final int PASS_SINGLE = 0;
    public static final int PASS_OPAQUE = 1;
    public static final int PASS_TRANSLUCENT = 2;

    private static final List<DrawCommand> commands = new ArrayList<>();
    private static boolean active;

    private static Vector3f sortOrigin;

    private static GroupCommand group;

    private static boolean noDepth;

    public static boolean isDepthSuppressed()
    {
        return noDepth;
    }

    public static void configureGroup(boolean onTop, boolean bias)
    {
        if (group != null)
        {
            group.onTop = onTop;
            group.bias = bias;
        }
    }

    public static void setSortOrigin(Vector3f origin)
    {
        sortOrigin = origin;
    }

    public static Vector3f getSortOrigin()
    {
        return sortOrigin;
    }

    public static boolean isGroupOpen()
    {
        return group != null;
    }

    public static void beginGroup(Vector3f cameraSpaceOrigin, boolean cull)
    {
        group = new GroupCommand(cameraSpaceOrigin, cull);
        sortOrigin = new Vector3f(cameraSpaceOrigin);
    }

    public static void endGroup()
    {
        GroupCommand finished = group;

        group = null;
        sortOrigin = null;

        if (finished != null && !finished.children.isEmpty())
        {
            add(finished);
        }
    }

    public static boolean isActive()
    {
        return active && !BBSRendering.isIrisShadowPass();
    }

    public static boolean needsSplit(ShaderProgram shader, StencilMap stencilMap, Texture texture, float alpha)
    {
        return alpha >= 1F && texture != null && texture.hasTranslucency()
            && isActive() && stencilMap == null && shader.getUniform("PassMode") != null;
    }

    public static boolean needsWholeDefer(ShaderProgram shader, StencilMap stencilMap, float alpha)
    {
        return alpha < 1F && isActive() && stencilMap == null && shader.getUniform("PassMode") != null;
    }

    public static void setPassMode(ShaderProgram shader, int mode)
    {
        GlUniform uniform = shader.getUniform("PassMode");

        if (uniform != null)
        {
            uniform.set(mode);
        }
    }

    public static void add(DrawCommand command)
    {
        if (group != null && command != group)
        {
            group.children.add(command);
        }
        else if (active)
        {
            commands.add(command);
        }
        else
        {
            command.draw();
            command.release();
        }
    }

    public static void begin()
    {
        release();

        active = BBSSettings.translucencyQueue.get();
    }

    public static boolean suspend()
    {
        boolean wasActive = active;

        active = false;

        return wasActive;
    }

    public static void restore(boolean wasActive)
    {
        active = wasActive;
    }

    public static void flush()
    {
        active = false;

        if (commands.isEmpty())
        {
            return;
        }

        if (MinecraftClient.isFabulousGraphicsOrBetter())
        {
            MinecraftClient.getInstance().getFramebuffer().beginWrite(false);
        }

        commands.sort((a, b) -> a.isOnTop() != b.isOnTop() ? Boolean.compare(a.isOnTop(), b.isOnTop()) : Float.compare(b.distanceSq, a.distanceSq));

        GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

        gameRenderer.getLightmapTextureManager().enable();
        gameRenderer.getOverlayTexture().setupOverlayColor();

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);

        for (DrawCommand command : commands)
        {
            resetBlend();

            RenderSystem.depthMask(command.depthWrite);

            if (command.cull)
            {
                RenderSystem.enableCull();
            }
            else
            {
                RenderSystem.disableCull();
            }

            try
            {
                command.draw();
            }
            catch (Exception e)
            {}
            finally
            {
                command.release();
            }
        }

        commands.clear();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();

        gameRenderer.getLightmapTextureManager().disable();
        gameRenderer.getOverlayTexture().teardownOverlayColor();
    }

    private static void resetBlend()
    {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void release()
    {
        for (DrawCommand command : commands)
        {
            command.release();
        }

        commands.clear();

        if (group != null)
        {
            group.release();
            group = null;
        }

        sortOrigin = null;
    }

    public static Vector3f quadPlaneNormal(Matrix4f modelView, Matrix4f modelMatrix)
    {
        Matrix4f full = new Matrix4f(modelView).mul(modelMatrix);

        return new Vector3f(full.m00(), full.m01(), full.m02())
            .cross(full.m10(), full.m11(), full.m12());
    }

    public static abstract class DrawCommand
    {
        public final float distanceSq;
        public final boolean cull;
        public final boolean depthWrite;

        protected DrawCommand(Vector3f cameraSpaceOrigin, boolean cull, boolean depthWrite)
        {
            this(cameraSpaceOrigin, null, cull, depthWrite);
        }

        protected DrawCommand(Vector3f cameraSpaceOrigin, Vector3f cameraSpacePlaneNormal, boolean cull, boolean depthWrite)
        {
            float sortKey = cameraSpaceOrigin.lengthSquared();

            if (cameraSpacePlaneNormal != null)
            {
                float normalLengthSq = cameraSpacePlaneNormal.lengthSquared();

                if (normalLengthSq > 1e-12F)
                {
                    float dot = cameraSpacePlaneNormal.dot(cameraSpaceOrigin);

                    sortKey = dot * dot / normalLengthSq;
                }
            }

            this.distanceSq = sortKey;
            this.cull = cull;
            this.depthWrite = depthWrite;
        }

        private Color overlayColor;

        public DrawCommand overlayColor(Color overlay)
        {
            this.overlayColor = overlay == null ? null : overlay.copy();

            return this;
        }

        protected int bindOverlay()
        {
            return this.overlayColor != null ? FormOverlay.bind(this.overlayColor) : 0;
        }

        protected void unbindOverlay(int previous)
        {
            if (this.overlayColor != null)
            {
                FormOverlay.unbind(previous);
            }
        }

        public boolean isOnTop()
        {
            return false;
        }

        public abstract void draw();

        public void release()
        {}
    }

    public static class ModelVAOCommand extends DrawCommand
    {
        private final IModelVAO vao;
        private final Supplier<ShaderProgram> shader;
        private final int passMode;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final float r, g, b, a;
        private final int light;
        private final int overlay;

        public ModelVAOCommand(IModelVAO vao, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            this(vao, BBSShaders::getModel, PASS_TRANSLUCENT, true, texture, modelView, normalMat, r, g, b, a, light, overlay, cull);
        }

        public ModelVAOCommand(IModelVAO vao, Supplier<ShaderProgram> shader, int passMode, boolean depthWrite, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            super(modelView.getTranslation(new Vector3f()), cull, depthWrite);

            this.vao = vao;
            this.shader = shader;
            this.passMode = passMode;
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
            this.light = light;
            this.overlay = overlay;
        }

        @Override
        public void draw()
        {
            ShaderProgram shader = this.shader.get();

            if (this.texture != null)
            {
                BBSModClient.getTextures().bindTexture(this.texture);
            }

            int previousOverlay = this.bindOverlay();

            setPassMode(shader, this.passMode);
            ModelVAORenderer.render(shader, this.vao, this.modelView, this.normalMat, this.r, this.g, this.b, this.a, this.light, this.overlay);
            setPassMode(shader, PASS_SINGLE);
            this.unbindOverlay(previousOverlay);
        }
    }

    public static class BOBJCommand extends DrawCommand
    {
        private final BOBJModelVAO vao;
        private final Supplier<ShaderProgram> shader;
        private final int passMode;
        private final Matrix4f[] armatureSnapshot;
        private final boolean[] visibilitySnapshot;
        private final int uploadCount;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final float r, g, b, a;
        private final int light;
        private final int overlay;

        public BOBJCommand(BOBJModelVAO vao, Matrix4f[] armatureSnapshot, int uploadCount, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            this(vao, BBSShaders::getModel, PASS_TRANSLUCENT, true, armatureSnapshot, uploadCount, texture, modelView, normalMat, r, g, b, a, light, overlay, cull);
        }

        public BOBJCommand(BOBJModelVAO vao, Supplier<ShaderProgram> shader, int passMode, boolean depthWrite, Matrix4f[] armatureSnapshot, int uploadCount, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            super(modelView.getTranslation(new Vector3f()), cull, depthWrite);

            this.vao = vao;
            this.shader = shader;
            this.passMode = passMode;
            this.armatureSnapshot = armatureSnapshot;
            this.visibilitySnapshot = vao.snapshotVisibility();
            this.uploadCount = uploadCount;
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
            this.light = light;
            this.overlay = overlay;
        }

        @Override
        public void draw()
        {
            ShaderProgram shader = this.shader.get();

            if (this.texture != null)
            {
                BBSModClient.getTextures().bindTexture(this.texture);
            }

            if (this.vao.getUploadCount() != this.uploadCount)
            {
                this.vao.updateMesh(null, this.armatureSnapshot, this.visibilitySnapshot);
            }

            int previousOverlay = this.bindOverlay();

            setPassMode(shader, this.passMode);
            this.vao.render(shader, this.modelView, this.normalMat, this.r, this.g, this.b, this.a, null, this.light, this.overlay);
            setPassMode(shader, PASS_SINGLE);
            this.unbindOverlay(previousOverlay);
        }
    }

    public static class GroupCommand extends DrawCommand
    {
        private final List<DrawCommand> children = new ArrayList<>();

        public boolean onTop;
        public boolean bias;

        @Override
        public boolean isOnTop()
        {
            return this.onTop;
        }

        public GroupCommand(Vector3f cameraSpaceOrigin, boolean cull)
        {
            super(cameraSpaceOrigin, cull, true);
        }

        @Override
        public void draw()
        {
            noDepth = this.onTop;

            try
            {
                if (this.onTop)
                {
                    RenderSystem.disableDepthTest();
                }

                for (DrawCommand child : this.children)
                {
                    resetBlend();

                    if (this.bias)
                    {
                        RenderSystem.enablePolygonOffset();
                        RenderSystem.polygonOffset(-1F, -2F);
                    }

                    child.draw();

                    if (this.onTop)
                    {
                        RenderSystem.disableDepthTest();
                    }
                }
            }
            finally
            {
                noDepth = false;

                RenderSystem.disablePolygonOffset();
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
            }
        }

        @Override
        public void release()
        {
            for (DrawCommand child : this.children)
            {
                child.release();
            }
        }
    }

    public static class RenderLayerCommand extends DrawCommand
    {
        private final net.minecraft.client.render.RenderLayer layer;
        private final VertexBuffer buffer;
        private final Matrix4f modelView;

        public RenderLayerCommand(net.minecraft.client.render.RenderLayer layer, VertexBuffer buffer, Matrix4f modelView, Vector3f cameraSpaceOrigin)
        {
            super(cameraSpaceOrigin, true, true);

            this.layer = layer;
            this.buffer = buffer;
            this.modelView = modelView;
        }

        @Override
        public void draw()
        {
            this.layer.startDrawing();

            RenderSystem.depthMask(this.depthWrite);

            if (noDepth)
            {
                RenderSystem.disableDepthTest();
            }

            int previousOverlay = this.bindOverlay();

            this.buffer.bind();
            this.buffer.draw(this.modelView, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();

            this.unbindOverlay(previousOverlay);

            this.layer.endDrawing();
        }

        @Override
        public void release()
        {
            this.buffer.close();
        }
    }

    public static class VertexBufferCommand extends DrawCommand
    {
        private final VertexBuffer buffer;
        private final boolean owned;
        private final Supplier<ShaderProgram> shader;
        private final int passMode;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final Runnable preDraw;
        private final Runnable postDraw;

        public VertexBufferCommand(VertexBuffer buffer, Supplier<ShaderProgram> shader, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, Vector3f cameraSpacePlaneNormal, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            this(buffer, shader, PASS_TRANSLUCENT, false, texture, modelView, normalMat, cameraSpaceOrigin, cameraSpacePlaneNormal, cull, preDraw, postDraw);
        }

        public VertexBufferCommand(VertexBuffer buffer, Supplier<ShaderProgram> shader, int passMode, boolean depthWrite, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, Vector3f cameraSpacePlaneNormal, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            this(buffer, true, shader, passMode, depthWrite, texture, modelView, normalMat, cameraSpaceOrigin, cameraSpacePlaneNormal, cull, preDraw, postDraw);
        }

        public VertexBufferCommand(VertexBuffer buffer, boolean owned, Supplier<ShaderProgram> shader, int passMode, boolean depthWrite, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, Vector3f cameraSpacePlaneNormal, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            super(cameraSpaceOrigin, cameraSpacePlaneNormal, cull, depthWrite);

            this.buffer = buffer;
            this.owned = owned;
            this.shader = shader;
            this.passMode = passMode;
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.preDraw = preDraw;
            this.postDraw = postDraw;
        }

        @Override
        public void draw()
        {
            ShaderProgram program = this.shader.get();

            if (this.texture != null)
            {
                BBSModClient.getTextures().bindTexture(this.texture);
            }

            if (this.preDraw != null)
            {
                this.preDraw.run();
            }

            if (this.normalMat != null)
            {
                GlUniform normalUniform = program.getUniform("NormalMat");

                if (normalUniform != null)
                {
                    normalUniform.set(this.normalMat);
                }
            }

            int previousOverlay = this.bindOverlay();

            setPassMode(program, this.passMode);

            this.buffer.bind();
            this.buffer.draw(this.modelView, RenderSystem.getProjectionMatrix(), program);
            VertexBuffer.unbind();

            setPassMode(program, PASS_SINGLE);
            this.unbindOverlay(previousOverlay);

            if (this.postDraw != null)
            {
                this.postDraw.run();
            }
        }

        @Override
        public void release()
        {
            if (this.owned)
            {
                this.buffer.close();
            }
        }
    }
}
