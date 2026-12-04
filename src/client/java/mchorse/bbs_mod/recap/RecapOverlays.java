package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.utils.ModelViewStack;
import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class RecapOverlays
{
    private static final float SEE_THROUGH = 0.35F;

    private static final Map<Integer, SimpleFramebuffer> OUTLINES = new LinkedHashMap<>();
    private static final Map<Integer, Boolean> USED = new LinkedHashMap<>();
    private static SimpleFramebuffer ghost;
    private static boolean ghostUsed;
    private static VertexConsumerProvider.Immediate immediate;

    private RecapOverlays()
    {}

    public static boolean isSupported()
    {
        return !BBSRendering.isIrisShadersEnabled();
    }

    public static void outline(int color, Consumer<VertexConsumerProvider> draw)
    {
        if (OUTLINES.size() >= 8 && !OUTLINES.containsKey(color))
        {
            OUTLINES.values().forEach(Framebuffer::delete);
            OUTLINES.clear();
            USED.clear();
        }

        SimpleFramebuffer buffer = prepare(OUTLINES.get(color), !USED.containsKey(color), false);

        OUTLINES.put(color, buffer);
        USED.put(color, true);
        into(buffer, draw);
    }

    public static void seeThrough(Consumer<VertexConsumerProvider> draw)
    {
        ghost = prepare(ghost, !ghostUsed, true);
        ghostUsed = true;
        into(ghost, draw);
    }

    private static SimpleFramebuffer prepare(SimpleFramebuffer buffer, boolean first, boolean withWorldDepth)
    {
        Framebuffer world = MinecraftClient.getInstance().getFramebuffer();
        int width = Math.max(1, world.textureWidth);
        int height = Math.max(1, world.textureHeight);

        if (buffer == null)
        {
            buffer = new SimpleFramebuffer(width, height, true, MinecraftClient.IS_SYSTEM_MAC);
            first = true;
        }
        else if (buffer.textureWidth != width || buffer.textureHeight != height)
        {
            buffer.resize(width, height, MinecraftClient.IS_SYSTEM_MAC);
            first = true;
        }

        if (first)
        {
            buffer.setClearColor(0F, 0F, 0F, 0F);
            buffer.clear(MinecraftClient.IS_SYSTEM_MAC);

            if (withWorldDepth)
            {
                buffer.copyDepthFrom(world);
            }
        }

        return buffer;
    }

    private static void into(SimpleFramebuffer buffer, Consumer<VertexConsumerProvider> draw)
    {
        if (immediate == null)
        {
            //? if >=1.21 {
            /*immediate = VertexConsumerProvider.immediate(new net.minecraft.client.util.BufferAllocator(262144));
            *///?} else {
            immediate = VertexConsumerProvider.immediate(new BufferBuilder(262144));
            //?}
        }

        try
        {
            buffer.beginWrite(true);
            draw.accept(immediate);
        }
        finally
        {
            immediate.draw();
            MinecraftClient.getInstance().getFramebuffer().beginWrite(true);
        }
    }

    public static void composite()
    {
        if (!ghostUsed && USED.isEmpty())
        {
            return;
        }

        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorter sorting = RenderSystem.getVertexSorting();
        ModelViewStack.push();
        ModelViewStack.loadIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0F, 1F, 0F, 1F, -1F, 1F), VertexSorter.BY_Z);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SrcFactor.ZERO, GlStateManager.DstFactor.ONE);
        MinecraftClient.getInstance().getFramebuffer().beginWrite(true);

        if (ghostUsed)
        {
            RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
            quad(ghost.getColorAttachment(), SEE_THROUGH);
        }

        ShaderProgram outline = BBSShaders.getRecapOutlineProgram();

        if (outline != null)
        {
            for (Integer color : USED.keySet())
            {
                if (outline.getUniform("HighlightColor") != null)
                {
                    outline.getUniform("HighlightColor").set((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
                }

                RenderSystem.setShader(() -> outline);
                quad(OUTLINES.get(color).getColorAttachment(), 1F);
            }
        }

        ghostUsed = false;
        USED.clear();

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        ModelViewStack.pop();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, sorting);
    }

    private static void quad(int texture, float alpha)
    {
        BufferBuilder builder;

        RenderSystem.setShaderTexture(0, texture);
        builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        builder.vertex(0F, 0F, 0F).texture(0F, 0F).color(1F, 1F, 1F, alpha)/*$ nx*/.next()/**/;
        builder.vertex(1F, 0F, 0F).texture(1F, 0F).color(1F, 1F, 1F, alpha)/*$ nx*/.next()/**/;
        builder.vertex(1F, 1F, 0F).texture(1F, 1F).color(1F, 1F, 1F, alpha)/*$ nx*/.next()/**/;
        builder.vertex(0F, 1F, 0F).texture(0F, 1F).color(1F, 1F, 1F, alpha)/*$ nx*/.next()/**/;
        Bufs.draw(builder);
    }
}
