package mchorse.bbs_mod.forms;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.FormMask;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.ui.forms.editors.utils.MaskEditing;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.pose.BoneMask;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import mchorse.bbs_mod.client.BBSShaders;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

public class FormMasking
{
    private static final long STENCIL_WAIT_MS = 400L;

    private static long waitingSince;

    private static boolean reported;

    public static final int NESTED_BIT = 0x80;

    private static class StencilState
    {
        int func;
        int ref;
        int valueMask;
        int writeMask;
        int fail;
        int depthFail;
        int depthPass;

        static StencilState capture()
        {
            StencilState state = new StencilState();

            state.func = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
            state.ref = GL11.glGetInteger(GL11.GL_STENCIL_REF);
            state.valueMask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK) & 0xFF;
            state.writeMask = GL11.glGetInteger(GL11.GL_STENCIL_WRITEMASK) & 0xFF;
            state.fail = GL11.glGetInteger(GL11.GL_STENCIL_FAIL);
            state.depthFail = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_FAIL);
            state.depthPass = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_PASS);

            return state;
        }

        void restore()
        {
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            GL11.glStencilFunc(this.func, this.ref, this.valueMask);
            GL11.glStencilOp(this.fail, this.depthFail, this.depthPass);
            GL11.glStencilMask(this.writeMask);
        }
    }

    public static void render(FormRenderingContext context, Form form, Runnable draw)
    {
        FormMask mask = form.mask;

        if (form.isSlicing() && !context.isPicking())
        {
            slice(context, form, draw);

            return;
        }

        if (!mask.isActive() || context.isPicking())
        {
            draw.run();

            return;
        }

        if (!FormPortals.ensureStencil(false))
        {
            long now = System.currentTimeMillis();

            if (waitingSince == 0L)
            {
                waitingSince = now;
            }

            FormPortals.requestStencil();

            if (now - waitingSince > STENCIL_WAIT_MS)
            {
                if (!reported)
                {
                    reported = true;

                    System.err.println("[BBS] Form mask: the framebuffer being drawn into (" + GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING) + ") has no stencil buffer; the form is drawn without its mask.");
                }

                draw.run();
            }

            return;
        }

        waitingSince = 0L;
        reported = false;

        Matrix4f matrix = context.stack.peek().getPositionMatrix();
        List<Vector3f> outline = mask.outline();
        List<int[]> triangles = triangulate(mask.localOutline());
        boolean invert = mask.invert.get();
        boolean wasEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        boolean wasCulling = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean wasDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean wasDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int wasDepthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean wasQueued = FormTranslucentQueue.suspend();

        StencilState outer = wasEnabled ? StencilState.capture() : null;
        int bit = wasEnabled ? NESTED_BIT : 0xFF;
        int cutRef = wasEnabled ? NESTED_BIT : 1;

        try
        {
            GL11.glStencilMask(0xFF);

            if (!wasEnabled)
            {
                GL11.glClearStencil(0);
                GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
            }

            GL11.glEnable(GL11.GL_STENCIL_TEST);

            RenderSystem.colorMask(false, false, false, false);
            RenderSystem.depthMask(false);
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            GL11.glStencilMask(bit);
            GL11.glStencilFunc(GL11.GL_ALWAYS, cutRef, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);

            fill(matrix, outline, triangles);

            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(wasDepthMask);

            if (wasDepthTest)
            {
                RenderSystem.enableDepthTest();
            }

            if (wasCulling)
            {
                RenderSystem.enableCull();
            }

            RenderSystem.depthFunc(GL11.GL_LEQUAL);

            GL11.glStencilMask(0x00);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);

            if (outer == null)
            {
                GL11.glStencilFunc(invert ? GL11.GL_NOTEQUAL : GL11.GL_EQUAL, 1, 0xFF);
            }
            else if (outer.func == GL11.GL_EQUAL)
            {
                int outerMask = outer.valueMask & ~NESTED_BIT;
                int outerRef = outer.ref & outerMask;

                GL11.glStencilFunc(GL11.GL_EQUAL, outerRef | (invert ? 0 : NESTED_BIT), outerMask | NESTED_BIT);
            }
            else
            {
                GL11.glStencilFunc(GL11.GL_EQUAL, invert ? 0 : NESTED_BIT, NESTED_BIT);
            }

            draw.run();
        }
        finally
        {
            FormTranslucentQueue.restore(wasQueued);

            RenderSystem.depthFunc(wasDepthFunc);

            GL11.glStencilMask(0xFF);

            if (!wasEnabled)
            {
                GL11.glClearStencil(0);
                GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
                GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
                GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
            }
            else
            {
                GL11.glStencilMask(NESTED_BIT);
                GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
                GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
                RenderSystem.colorMask(false, false, false, false);
                RenderSystem.depthMask(false);
                RenderSystem.disableDepthTest();
                RenderSystem.disableCull();

                fill(matrix, outline, triangles);
            }

            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(wasDepthMask);

            if (wasDepthTest)
            {
                RenderSystem.enableDepthTest();
            }

            if (wasCulling)
            {
                RenderSystem.enableCull();
            }

            if (outer != null)
            {
                outer.restore();
            }
            else
            {
                GL11.glStencilMask(0x00);
            }
        }
    }

    private static Vector4f currentSlice;
    private static Vector4f boneSlice;
    private static Form boneSliceOwner;
    private static BoneMask boneSliceMask;

    public static Vector4f slicePlane(Form form)
    {
        Vector3f normal = sliceRotation(form).transform(new Vector3f(0F, 1F, 0F));
        Vector4f plane = new Vector4f(normal, -normal.dot(sliceCenter(form)));

        return form.slicePose.get().invert ? plane.mul(-1F) : plane;
    }

    public static Matrix3f sliceRotation(Form form)
    {
        return form.slicePose.get().createRotationMatrix();
    }

    public static Vector3f sliceCenter(Form form)
    {
        return new Vector3f(form.slicePose.get().translate);
    }

    public static Vector4f getSlicePlane()
    {
        return currentSlice == null ? null : new Vector4f(currentSlice);
    }

    public static boolean isSliceActive()
    {
        return currentSlice != null;
    }

    public static Vector4f getBoneSlicePlane(Object form)
    {
        return boneSlice != null && form != null && form == boneSliceOwner ? new Vector4f(boneSlice) : null;
    }

    public static BoneMask getBoneSliceMask()
    {
        return boneSliceMask;
    }

    public static void applyGroupSlice(ShaderProgram shader, Object form, String bone)
    {
        if (boneSlice == null || shader == null || shader != BBSShaders.getModel())
        {
            return;
        }

        boolean picked = form == boneSliceOwner && boneSliceMask.affects(bone);

        setSliceUniform(shader.getUniform("SlicePlane"), picked ? boneSlice : currentSlice);
    }

    public static void endGroupSlice(ShaderProgram shader)
    {
        if (boneSlice == null || shader == null || shader != BBSShaders.getModel())
        {
            return;
        }

        setSliceUniform(shader.getUniform("SlicePlane"), currentSlice);
    }

    private static void setSliceUniform(GlUniform uniform, Vector4f plane)
    {
        if (uniform == null)
        {
            return;
        }

        if (plane == null)
        {
            uniform.set(0F, 0F, 0F, 1F);
        }
        else
        {
            uniform.set(plane.x, plane.y, plane.z, plane.w);
        }
    }

    private static void slice(FormRenderingContext context, Form form, Runnable draw)
    {
        ShaderProgram program = BBSShaders.getModel();
        GlUniform uniform = program == null ? null : program.getUniform("SlicePlane");

        if (uniform == null)
        {
            draw.run();

            return;
        }

        Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(context.stack.peek().getPositionMatrix());
        Vector4f plane = new Matrix4f(matrix).invert().transpose().transform(slicePlane(form));
        BoneMask mask = form.slicePose.get().bones;
        Vector4f previous = currentSlice;
        Vector4f previousBone = boneSlice;
        Form previousOwner = boneSliceOwner;
        BoneMask previousMask = boneSliceMask;

        boolean wasQueued = FormTranslucentQueue.suspend();

        if (mask.enabled)
        {
            boneSlice = plane;
            boneSliceOwner = form;
            boneSliceMask = mask.copy();
        }
        else
        {
            currentSlice = plane;
            boneSlice = null;
            boneSliceOwner = null;
            boneSliceMask = null;
        }

        setSliceUniform(uniform, currentSlice);

        try
        {
            draw.run();
        }
        finally
        {
            FormTranslucentQueue.restore(wasQueued);

            currentSlice = previous;
            boneSlice = previousBone;
            boneSliceOwner = previousOwner;
            boneSliceMask = previousMask;

            setSliceUniform(uniform, previous);
        }
    }

    public static void renderSliceGuide(MatrixStack stack, Form form, float handleSize)
    {
        Matrix3f rotation = sliceRotation(form);
        Vector3f normal = rotation.transform(new Vector3f(0F, 1F, 0F));
        Vector3f center = sliceCenter(form);
        Vector3f[] corners = new Vector3f[4];
        float line = handleSize * 0.4F;
        Matrix4f matrix = stack.peek().getPositionMatrix();

        for (int i = 0; i < 4; i++)
        {
            corners[i] = rotation.transform(new Vector3f(i == 1 || i == 2 ? 1F : -1F, 0F, i >= 2 ? 1F : -1F)).add(center);
        }

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (int i = 0; i < 4; i++)
        {
            segment(builder, matrix, corners[i], corners[(i + 1) % 4], line, 1F, 0.35F, 0.6F);
        }

        Vector3f kept = new Vector3f(normal).mul(form.slicePose.get().invert ? -0.5F : 0.5F).add(center);

        segment(builder, matrix, center, kept, line * 0.6F, 1F, 0.85F, 0.1F);

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        Bufs.draw(builder);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    public static void renderGuide(MatrixStack stack, FormMask mask, float handleSize)
    {
        List<Vector3f> outline = mask.outline();
        List<MaskEditing.Handle> handles = MaskEditing.handles(mask);
        float line = handleSize * 0.4F;
        Matrix4f matrix = stack.peek().getPositionMatrix();
        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        if (outline.isEmpty())
        {
            for (int i = 1; i < handles.size(); i++)
            {
                Vector3f a = handles.get(i - 1).position;
                Vector3f b = handles.get(i).position;

                segment(builder, matrix, a, b, line, 0.15F, 0.85F, 1F);
            }
        }

        for (int i = 0; i < outline.size(); i++)
        {
            Vector3f a = outline.get(i);
            Vector3f b = outline.get((i + 1) % outline.size());

            segment(builder, matrix, a, b, line, 0.15F, 0.85F, 1F);
        }

        for (MaskEditing.Handle handle : handles)
        {
            Vector3f p = handle.position;
            float size = handleSize;
            float g = 0.85F;
            float b = 0.1F;

            if (handle.link != null)
            {
                segment(builder, matrix, handle.link, p, line * 0.6F, 0.8F, 0.8F, 0.8F);
            }

            if (MaskEditing.isLit(handle))
            {
                size *= 1.5F;
                g = 0.4F;
            }

            Draw.fillBox(builder, stack, p.x - size, p.y - size, p.z - size, p.x + size, p.y + size, p.z + size, 1F, g, b, 1F);
        }

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        Bufs.draw(builder);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private static void segment(BufferBuilder builder, Matrix4f matrix, Vector3f a, Vector3f b, float half, float r, float g, float blue)
    {
        Vector3f direction = b.sub(a, new Vector3f());

        if (direction.lengthSquared() < 1.0E-12F)
        {
            return;
        }

        direction.normalize();

        Vector3f reference = Math.abs(direction.y) < 0.9F ? new Vector3f(0F, 1F, 0F) : new Vector3f(1F, 0F, 0F);
        Vector3f u = direction.cross(reference, new Vector3f()).normalize(half);
        Vector3f v = direction.cross(u, new Vector3f()).normalize(half);
        Vector3f[] corners = new Vector3f[8];

        for (int i = 0; i < 8; i++)
        {
            Vector3f end = (i & 4) == 0 ? a : b;
            float su = (i & 1) == 0 ? -1F : 1F;
            float sv = (i & 2) == 0 ? -1F : 1F;

            corners[i] = new Vector3f(end).fma(su, u).fma(sv, v);
        }

        int[][] quads = {{0, 1, 5, 4}, {1, 3, 7, 5}, {3, 2, 6, 7}, {2, 0, 4, 6}};

        for (int[] quad : quads)
        {
            int[] order = {0, 1, 2, 0, 2, 3};

            for (int index : order)
            {
                Vector3f c = corners[quad[index]];

                builder.vertex(matrix, c.x, c.y, c.z).color(r, g, blue, 1F)/*$ nx*/.next()/**/;
            }
        }
    }

    private static void fill(Matrix4f matrix, List<Vector3f> outline, List<int[]> triangles)
    {
        if (outline.size() < 3)
        {
            return;
        }

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (int[] triangle : triangles)
        {
            for (int index : triangle)
            {
                Vector3f p = outline.get(index);

                builder.vertex(matrix, p.x, p.y, p.z).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
            }
        }

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        Bufs.draw(builder);
    }

    private static List<int[]> triangulate(List<Vector3f> points)
    {
        List<int[]> triangles = new ArrayList<>();
        List<Integer> rest = new ArrayList<>();
        float area = 0F;

        for (int i = 0; i < points.size(); i++)
        {
            Vector3f a = points.get(i);
            Vector3f b = points.get((i + 1) % points.size());

            area += a.x * b.y - b.x * a.y;
            rest.add(i);
        }

        float winding = area >= 0F ? 1F : -1F;

        while (rest.size() > 3)
        {
            boolean clipped = false;

            for (int i = 0; i < rest.size(); i++)
            {
                int prev = rest.get((i + rest.size() - 1) % rest.size());
                int current = rest.get(i);
                int next = rest.get((i + 1) % rest.size());

                if (!isEar(points, rest, prev, current, next, winding))
                {
                    continue;
                }

                triangles.add(new int[] {prev, current, next});
                rest.remove(i);

                clipped = true;

                break;
            }

            if (!clipped)
            {
                break;
            }
        }

        for (int i = 1; i + 1 < rest.size(); i++)
        {
            triangles.add(new int[] {rest.get(0), rest.get(i), rest.get(i + 1)});
        }

        return triangles;
    }

    private static boolean isEar(List<Vector3f> points, List<Integer> rest, int prev, int current, int next, float winding)
    {
        Vector3f a = points.get(prev);
        Vector3f b = points.get(current);
        Vector3f c = points.get(next);

        if (cross(a, b, c) * winding <= 0F)
        {
            return false;
        }

        for (int index : rest)
        {
            if (index == prev || index == current || index == next)
            {
                continue;
            }

            Vector3f p = points.get(index);

            if (cross(a, b, p) * winding >= 0F && cross(b, c, p) * winding >= 0F && cross(c, a, p) * winding >= 0F)
            {
                return false;
            }
        }

        return true;
    }

    private static float cross(Vector3f a, Vector3f b, Vector3f c)
    {
        return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
    }
}
