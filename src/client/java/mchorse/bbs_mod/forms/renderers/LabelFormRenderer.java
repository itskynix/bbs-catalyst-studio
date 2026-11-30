package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.fonts.FontManager;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.utils.LabelColorSpans;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.forms.renderers.utils.TextDepthMesh;
import mchorse.bbs_mod.forms.renderers.utils.TextFx;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.OverlayBlend;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import mchorse.bbs_mod.forms.renderers.utils.SliceClipVertexConsumer;
import mchorse.bbs_mod.forms.FormMasking;
import java.util.function.Function;
import org.joml.Vector4f;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

public class LabelFormRenderer extends FormRenderer<LabelForm>
{
    public static void fillQuad(VertexConsumer builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, float r, float g, float b, float a)
    {
        Matrix4f matrix4f = stack.peek().getPositionMatrix();

        builder.vertex(matrix4f, x1, y1, z1).color(r, g, b, a).texture(0F, 0F)/*$ nx*/.next()/**/;
        builder.vertex(matrix4f, x2, y2, z2).color(r, g, b, a).texture(0F, 0F)/*$ nx*/.next()/**/;
        builder.vertex(matrix4f, x3, y3, z3).color(r, g, b, a).texture(0F, 0F)/*$ nx*/.next()/**/;
        builder.vertex(matrix4f, x1, y1, z1).color(r, g, b, a).texture(0F, 0F)/*$ nx*/.next()/**/;
        builder.vertex(matrix4f, x3, y3, z3).color(r, g, b, a).texture(0F, 0F)/*$ nx*/.next()/**/;
        builder.vertex(matrix4f, x4, y4, z4).color(r, g, b, a).texture(0F, 0F)/*$ nx*/.next()/**/;
    }

    private static final float LAYER_STEP = 0.2F;
    private static final int LAYERS_MAX = 64;

    private static final float FRONT_BIAS = 0.02F;

    private Vector4f slicePlane;

    private static final int FX_HEIGHT = 40;
    private static final int FX_MAX_DETAIL = 8;

    private static final int VANILLA_SIZE = 9;

    public LabelFormRenderer(LabelForm form)
    {
        super(form);
    }

    private FontRenderer getFont(float scale)
    {
        FontRenderer font = BBSModClient.getFonts().get(this.form.font.get(), this.form.fontSize.get(), scale);

        return font == null ? Batcher2D.getDefaultTextRenderer() : font;
    }

    private int getLineHeight(FontRenderer font)
    {
        int lineHeight = this.form.lineHeight.get();

        return lineHeight > 0 ? lineHeight : font.getLineHeight();
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        int color = this.form.color.get().getARGBColor();
        String text = StringUtils.processColoredText(this.form.text.get());
        FontRenderer font = this.getFont((float) MinecraftClient.getInstance().getWindow().getScaleFactor());
        FontRenderer previous = context.batcher.setFont(font);

        try
        {
            List<String> wrap = font.wrap(text, x2 - x1 - 4);
            List<Integer> colors = this.visibleColors();
            int[] cursor = {0};

            int th = font.getHeight();
            int lineHeight = th + 4;
            int h = th + (wrap.size() - 1) * lineHeight;
            int y = (y2 + y1) / 2 - h / 2;

            for (String s : wrap)
            {
                for (Run run : this.runs(font.getRenderer(), s, colors, cursor))
                {
                    context.batcher.textShadow(run.text, x1 + 2 + run.offset, y, run.rgb == null ? color : (color & 0xff000000) | run.rgb);
                }

                y += lineHeight;
            }
        }
        finally
        {
            context.batcher.setFont(previous);
        }
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        context.stack.push();

        if (this.form.billboard.get())
        {
            Matrix4f modelMatrix = context.stack.peek().getPositionMatrix();
            Vector3f scale = Vectors.TEMP_3F;

            modelMatrix.getScale(scale);

            modelMatrix.m00(1).m01(0).m02(0);
            modelMatrix.m10(0).m11(1).m12(0);
            modelMatrix.m20(0).m21(0).m22(1);

            modelMatrix.scale(scale);

            context.stack.peek().getNormalMatrix().identity();
        }

        FontRenderer font = this.getFont(FontManager.MAX_DETAIL);
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        float scale = 1F / 16F;
        int light = context.light;
        boolean occlusion = this.form.depthOcclusion.get();

        MatrixStackUtils.scaleStack(context.stack, scale, -scale, scale);

        if (font == Batcher2D.getDefaultTextRenderer())
        {
            float size = this.form.fontSize.get() / (float) VANILLA_SIZE;

            if (size > 0F && size != 1F)
            {
                MatrixStackUtils.scaleStack(context.stack, size, size, size);
            }
        }

        Vector4f eyePlane = context.isPicking() ? null : FormMasking.getSlicePlane();
        Function<VertexConsumer, VertexConsumer> previousSubstitute = consumers.getSubstitute();

        this.slicePlane = eyePlane == null ? null : new Matrix4f(RenderSystem.getModelViewMatrix()).transpose().transform(eyePlane);

        if (this.slicePlane != null)
        {
            Vector4f plane = this.slicePlane;

            consumers.setSubstitute((buffer) -> new SliceClipVertexConsumer(previousSubstitute == null ? buffer : previousSubstitute.apply(buffer), plane, 4));
        }

        RenderSystem.disableCull();

        if (context.isPicking())
        {
            CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
            {
                this.setupTarget(context, BBSShaders.getPickerModelsProgram());
                RenderSystem.setShader(BBSShaders::getPickerModelsProgram);
            });

            light = 0;
        }

        boolean grouped = !context.isPicking() && FormTranslucentQueue.isActive();

        if (!context.isPicking() && !grouped)
        {
            if (occlusion)
            {
                RenderSystem.enablePolygonOffset();
                RenderSystem.polygonOffset(-1F, -2F);
            }
            else
            {
                CustomVertexConsumerProvider.hijackVertexFormat((layer) -> RenderSystem.disableDepthTest());
                RenderSystem.disableDepthTest();
            }
        }

        if (grouped)
        {
            Vector3f origin = context.stack.peek().getPositionMatrix().getTranslation(new Vector3f());

            FormTranslucentQueue.beginGroup(new Matrix4f(RenderSystem.getModelViewMatrix()).transformPosition(origin), false);
            FormTranslucentQueue.configureGroup(!occlusion, occlusion);
        }

        if (this.isAdvanced())
        {
            this.renderAdvanced(context, consumers, font, light);
        }
        else
        {
            this.renderLimitedString(context, consumers, font, light);
        }

        if (grouped)
        {
            FormTranslucentQueue.endGroup();
        }

        CustomVertexConsumerProvider.clearRunnables();

        if (this.slicePlane != null)
        {
            consumers.setSubstitute(previousSubstitute);
            this.slicePlane = null;
        }

        RenderSystem.enableDepthTest();
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();

        context.stack.pop();
    }

    private void renderString(FormRenderingContext context, CustomVertexConsumerProvider consumers, FontRenderer font, int light)
    {
        TextRenderer renderer = font.getRenderer();
        String content = StringUtils.processColoredText(this.form.text.get());
        float transition = context.getTransition();
        int w = renderer.getWidth(content) - 1;
        int h = font.getHeight();
        int x = (int) (-w * this.form.anchorX.get());
        int y = (int) (-h * this.form.anchorY.get());

        Color shadowColor = this.form.shadowColor.get().copy();
        Color color = new Color().set(context.color, true);

        FormColorBlend.blend(color, this.form.color.get());
        OverlayBlend.apply(color, this.form.overlayColor.get());
        shadowColor.mul(context.color);

        if (shadowColor.a > 0)
        {
            context.stack.push();
            context.stack.translate(0F, 0F, -0.1F);
            renderer.draw(
                content,
                x + this.form.shadowX.get(),
                y + this.form.shadowY.get(),
                shadowColor.getARGBColor(), false,
                context.stack.peek().getPositionMatrix(),
                consumers,
                TextRenderer.TextLayerType.NORMAL,
                0,
                light
            );
            context.stack.pop();
        }

        renderer.draw(
            content,
            x,
            y,
            color.getARGBColor(), false,
            context.stack.peek().getPositionMatrix(),
            consumers,
            TextRenderer.TextLayerType.NORMAL,
            0,
            light
        );

        RenderSystem.enableDepthTest();

        consumers.draw();

        this.renderShadow(context, x, y, w, h);
    }

    private void renderLimitedString(FormRenderingContext context, CustomVertexConsumerProvider consumers, FontRenderer font, int light)
    {
        TextRenderer renderer = font.getRenderer();
        int lineHeight = this.getLineHeight(font);
        float transition = context.getTransition();
        int w = 0;
        int h = font.getHeight();
        String content = StringUtils.processColoredText(this.form.text.get());
        List<String> lines = this.layoutLines(renderer, content);
        List<Integer> colors = this.visibleColors();

        if (lines.size() <= 1 && colors.isEmpty())
        {
            this.renderString(context, consumers, font, light);

            return;
        }

        for (String line : lines)
        {
            w = Math.max(renderer.getWidth(line) - 1, w);
            h += lineHeight;
        }

        h -= lineHeight;

        int x = (int) (-w * this.form.anchorX.get());
        int y = (int) (-h * this.form.anchorY.get());
        int y2 = y;

        Color shadowColor = this.form.shadowColor.get().copy();

        shadowColor.mul(context.color);

        if (shadowColor.a > 0)
        {
            context.stack.push();
            context.stack.translate(0F, 0F, -0.1F);

            for (String line : lines)
            {
                int x2 = x + (this.form.anchorLines.get() ? (int) ((w - renderer.getWidth(line)) * this.form.anchorX.get()) : 0);

                renderer.draw(
                    line,
                    x2 + this.form.shadowX.get(),
                    y2 + this.form.shadowY.get(),
                    shadowColor.getARGBColor(), false,
                    context.stack.peek().getPositionMatrix(),
                    consumers,
                    TextRenderer.TextLayerType.NORMAL,
                    0,
                    light
                );

                y2 += lineHeight;
            }

            context.stack.pop();

            y2 = y;
        }

        int[] cursor = {0};

        for (String line : lines)
        {
            int x2 = x + (this.form.anchorLines.get() ? (int) ((w - renderer.getWidth(line)) * this.form.anchorX.get()) : 0);

            for (Run run : this.runs(renderer, line, colors, cursor))
            {
                renderer.draw(
                    run.text,
                    x2 + run.offset,
                    y2,
                    this.fillColor(context, run.rgb).getARGBColor(), false,
                    context.stack.peek().getPositionMatrix(),
                    consumers,
                    TextRenderer.TextLayerType.NORMAL,
                    0,
                    light
                );
            }

            y2 += lineHeight;
        }

        consumers.draw();

        RenderSystem.enableDepthTest();

        this.renderShadow(context, x, y, w, h);
    }

    private List<String> layoutLines(TextRenderer renderer, String content)
    {
        List<String> lines = new ArrayList<>();

        if (this.form.max.get() > 10)
        {
            for (String line : FontRenderer.wrap(renderer, content, this.form.max.get()))
            {
                lines.add(line.trim());
            }

            return lines;
        }

        StringBuilder active = new StringBuilder();
        StringBuilder line = new StringBuilder();

        for (int i = 0; i < content.length(); i++)
        {
            char c = content.charAt(i);

            if (c == '\n')
            {
                lines.add(line.toString());
                line = new StringBuilder(active);

                continue;
            }

            if (c == '\u00A7' && i + 1 < content.length())
            {
                follow(active, content.charAt(i + 1));
                line.append(c).append(content.charAt(++i));

                continue;
            }

            line.append(c);
        }

        lines.add(line.toString());

        return lines;
    }

    private static void follow(StringBuilder active, char code)
    {
        if (code == 'r' || code == 'R')
        {
            active.setLength(0);
        }
        else
        {
            active.append('\u00A7').append(code);
        }
    }

    private List<Integer> visibleColors()
    {
        List<LabelColorSpans.Span> spans = LabelColorSpans.parse(this.form.colorSpans.get());

        return spans.isEmpty() ? Collections.emptyList() : LabelColorSpans.visible(this.form.text.get(), spans);
    }

    private record Run(String text, float offset, Integer rgb) {}

    private List<Run> runs(TextRenderer renderer, String line, List<Integer> colors, int[] cursor)
    {
        if (colors.isEmpty())
        {
            return List.of(new Run(line, 0F, null));
        }

        List<Run> runs = new ArrayList<>();
        StringBuilder active = new StringBuilder();
        StringBuilder text = new StringBuilder();
        Integer rgb = null;
        float offset = 0F;

        for (int i = 0; i < line.length(); i++)
        {
            char c = line.charAt(i);

            if (c == '\u00A7' && i + 1 < line.length())
            {
                follow(active, line.charAt(i + 1));
                text.append(c).append(line.charAt(++i));

                continue;
            }

            if (!Character.isWhitespace(c))
            {
                Integer color = cursor[0] < colors.size() ? colors.get(cursor[0]) : null;

                cursor[0]++;

                if (!java.util.Objects.equals(color, rgb))
                {
                    if (!text.isEmpty())
                    {
                        runs.add(new Run(text.toString(), offset, rgb));
                        text = new StringBuilder(active);
                        offset = renderer.getWidth(line.substring(0, i));
                    }

                    rgb = color;
                }
            }

            text.append(c);
        }

        runs.add(new Run(text.toString(), offset, rgb));

        return runs;
    }

    private Color fillColor(FormRenderingContext context, Integer rgb)
    {
        Color color = new Color().set(context.color, true);
        Color source = this.form.color.get();

        if (rgb != null)
        {
            source = new Color((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, source.a);
        }

        FormColorBlend.blend(color, source);
        OverlayBlend.apply(color, this.form.overlayColor.get());

        return color;
    }

    private static class Glyph
    {
        final String text;
        final float x;
        final float width;
        final int line;
        final int reveal;
        final float lineCenter;
        final float lineWidth;
        Integer rgb;

        Glyph(String text, float x, float width, int line, int reveal, float lineCenter, float lineWidth)
        {
            this.text = text;
            this.x = x;
            this.width = width;
            this.line = line;
            this.reveal = reveal;
            this.lineCenter = lineCenter;
            this.lineWidth = lineWidth;
        }
    }

    private boolean isAdvanced()
    {
        boolean revealing = this.form.animationMode.get() != LabelForm.ANIMATION_NONE && this.form.revealProgress.get() != 1F;

        return revealing
            || this.form.extrude.get() > 0F
            || this.form.arc.get() != 0F
            || this.form.outlineWidth.get() > 0F
            || this.form.fillOpacity.get() < 1F
            || this.form.dissolveProgress.get() > 0F
            || this.form.shatterProgress.get() > 0F;
    }

    private static int withAlpha(Color color, float alpha)
    {
        return new Color(color.r, color.g, color.b, Math.max(0F, Math.min(1F, color.a * alpha))).getARGBColor();
    }

    private void renderAdvanced(FormRenderingContext context, CustomVertexConsumerProvider consumers, FontRenderer font, int light)
    {
        TextRenderer renderer = font.getRenderer();
        int mode = this.form.animationMode.get();
        float arc = this.form.arc.get();
        int lineHeight = this.getLineHeight(font);
        boolean occlusion = this.form.depthOcclusion.get();
        int fontHeight = font.getHeight();
        String content = StringUtils.processColoredText(this.form.text.get());
        List<String> lines = this.layoutLines(renderer, content);
        List<Integer> colors = this.visibleColors();

        if (lines.isEmpty())
        {
            lines.add(content);
        }

        int w = 0;

        for (String line : lines)
        {
            w = Math.max(renderer.getWidth(line) - 1, w);
        }

        int h = fontHeight + (lines.size() - 1) * lineHeight;
        int x = (int) (-w * this.form.anchorX.get());
        int y = (int) (-h * this.form.anchorY.get());

        boolean perCharacter = arc != 0F || mode != LabelForm.ANIMATION_NONE || !colors.isEmpty();
        List<Glyph> glyphs = new ArrayList<>();
        int characters = 0;
        int words = 0;

        for (int li = 0; li < lines.size(); li++)
        {
            String line = lines.get(li);
            float lineWidth = renderer.getWidth(line);
            float lineX = x + (this.form.anchorLines.get() ? (w - lineWidth) * this.form.anchorX.get() : 0F);
            float lineCenter = lineX + lineWidth / 2F;

            if (!perCharacter)
            {
                glyphs.add(new Glyph(line, lineX, lineWidth, li, 0, lineCenter, lineWidth));

                continue;
            }

            StringBuilder active = new StringBuilder();
            boolean inWord = false;

            for (int i = 0; i < line.length(); i++)
            {
                char c = line.charAt(i);

                if (c == '§' && i + 1 < line.length())
                {
                    char code = line.charAt(i + 1);

                    if (code == 'r' || code == 'R')
                    {
                        active.setLength(0);
                    }
                    else
                    {
                        active.append(c).append(code);
                    }

                    i++;

                    continue;
                }

                if (Character.isWhitespace(c))
                {
                    inWord = false;

                    continue;
                }

                if (!inWord)
                {
                    inWord = true;
                    words++;
                }

                characters++;

                String piece = active.toString() + c;
                int reveal = mode == LabelForm.ANIMATION_CHARACTER ? characters - 1 : (mode == LabelForm.ANIMATION_WORD ? words - 1 : (mode == LabelForm.ANIMATION_LINE ? li : 0));

                Glyph glyph = new Glyph(piece, lineX + renderer.getWidth(line.substring(0, i)), renderer.getWidth(piece), li, reveal, lineCenter, lineWidth);

                glyph.rgb = characters - 1 < colors.size() ? colors.get(characters - 1) : null;
                glyphs.add(glyph);
            }
        }

        int units = mode == LabelForm.ANIMATION_CHARACTER ? characters : (mode == LabelForm.ANIMATION_WORD ? words : (mode == LabelForm.ANIMATION_LINE ? lines.size() : 1));
        float progress = this.form.revealProgress.get();
        float stagger = this.form.stagger.get();
        float window = Math.max(1F - stagger, 0.01F);

        Color fill = new Color().set(context.color, true);

        FormColorBlend.blend(fill, this.form.color.get());
        OverlayBlend.apply(fill, this.form.overlayColor.get());

        Color side = new Color(fill.r * 0.6F, fill.g * 0.6F, fill.b * 0.6F, fill.a);
        Color outline = this.form.outlineColor.get().copy();

        outline.a = 1F;
        Color shadow = this.form.shadowColor.get().copy();

        outline.mul(context.color);
        shadow.mul(context.color);

        float fillOpacity = this.form.fillOpacity.get();
        float outlineOpacity = this.form.outlineOpacity.get();
        float outlineWidth = this.form.outlineWidth.get();
        float depth = this.form.extrude.get() * fontHeight * 0.25F;
        int layers = depth > 0F ? Math.max(1, Math.min(LAYERS_MAX, (int) Math.ceil(depth / LAYER_STEP))) : 0;
        int ring = outlineWidth <= 0F || outline.a * outlineOpacity <= 0F ? 0 : (outlineWidth <= 1.5F ? 8 : 16);
        float back = -0.3F - depth;

        Matrix4f base = context.stack.peek().getPositionMatrix();
        Matrix4f matrix = new Matrix4f();

        boolean solid = this.form.extrudeMode.get() == LabelForm.EXTRUDE_DEPTH && depth > 0F && !context.isPicking();
        Map<String, TextDepthMesh> meshes = new HashMap<>();
        boolean smooth = this.form.font.get() != null;

        if (solid)
        {
            for (Glyph glyph : glyphs)
            {
                String key = this.form.font.get() + "|" + this.form.fontSize.get() + "|" + glyph.text;
                TextDepthMesh mesh = meshes.containsKey(glyph.text) ? meshes.get(glyph.text) : TextDepthMesh.get(key, renderer, glyph.text, glyph.width, fontHeight, smooth);

                if (mesh == null)
                {
                    solid = false;

                    break;
                }

                meshes.put(glyph.text, mesh);
            }
        }

        float shatterProgress = this.form.shatterProgress.get();
        float dissolveProgress = this.form.dissolveProgress.get();
        boolean shattering = shatterProgress > 0F;
        boolean dissolving = !shattering && dissolveProgress > 0F;
        Map<String, TextDepthMesh> fxMeshes = new HashMap<>();
        int fxDetail = smooth ? Math.max(1, Math.min(FX_MAX_DETAIL, (int) Math.ceil(FX_HEIGHT / (float) Math.max(fontHeight, 1)))) : 1;

        if ((shattering || dissolving) && !context.isPicking())
        {
            for (Glyph glyph : glyphs)
            {
                String key = this.form.font.get() + "|" + this.form.fontSize.get() + "|fx" + fxDetail + "|" + glyph.text;
                TextDepthMesh mesh = fxMeshes.containsKey(glyph.text) ? fxMeshes.get(glyph.text) : TextDepthMesh.get(key, renderer, glyph.text, glyph.width, fontHeight, fxDetail);

                if (mesh == null)
                {
                    fxMeshes.clear();

                    break;
                }

                fxMeshes.put(glyph.text, mesh);
            }
        }

        boolean fx = !fxMeshes.isEmpty();
        float fade = fx ? 1F - Math.max(0F, Math.min(1F, shattering ? shatterProgress : dissolveProgress)) : 1F;
        float thickness = depth > 0F ? depth : fontHeight * 0.15F;
        Matrix4f scratch = new Matrix4f();
        int glyphIndex = 0;

        if (fx)
        {
            solid = false;
            layers = 0;
        }

        Bufs.Owned bodyOwner = solid || fx ? new Bufs.Owned(4096, VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR) : null;
        BufferBuilder body = bodyOwner == null ? null : bodyOwner.builder();
        VertexConsumer bodyOut = body == null || this.slicePlane == null ? body : new SliceClipVertexConsumer(body, this.slicePlane, 3);
        float brightness = 0.2F + 0.8F * Math.max(LightmapTextureManager.getBlockLightCoordinates(light), LightmapTextureManager.getSkyLightCoordinates(light)) / 15F;

        for (Glyph glyph : glyphs)
        {
            Color glyphFill = glyph.rgb == null ? fill : this.fillColor(context, glyph.rgb);
            Color glyphSide = glyph.rgb == null ? side : new Color(glyphFill.r * 0.6F, glyphFill.g * 0.6F, glyphFill.b * 0.6F, glyphFill.a);
            float u = 1F;
            float opacity = 1F;

            if (mode != LabelForm.ANIMATION_NONE)
            {
                float start = units > 1 ? stagger * glyph.reveal / (float) units : 0F;

                float local = (progress - start) / window;

                if (!(local > 0F))
                {
                    continue;
                }

                float spring = this.form.revealOvershoot.get();

                if (spring > 0F)
                {
                    float t = Math.min(1F, local);
                    float s = spring * 1.70158F;
                    float k = t - 1F;

                    u = t >= 1F ? 1F : 1F + (s + 1F) * k * k * k + s * k * k;
                    opacity = t;
                }
                else
                {
                    u = Math.min(1F, local) + Math.max(0F, progress - 1F);
                    opacity = Math.min(1F, local);
                }
            }

            float gy = y + glyph.line * lineHeight + (1F - u) * this.form.revealOffset.get();
            float drawX;
            float drawY;

            matrix.set(base);

            if (arc != 0F)
            {
                float radius = glyph.lineWidth / (float) Math.toRadians(arc);
                float theta = (glyph.x + glyph.width / 2F - glyph.lineCenter) / radius;
                float cy = gy + fontHeight / 2F;

                matrix.translate(glyph.lineCenter + radius * (float) Math.sin(theta), cy + radius - radius * (float) Math.cos(theta), 0F);
                matrix.rotateZ(theta);

                drawX = -glyph.width / 2F;
                drawY = -fontHeight / 2F;
            }
            else
            {
                drawX = glyph.x;
                drawY = gy;
            }

            List<Runnable> parts = new ArrayList<>();
            float px = drawX;
            float py = drawY;
            float po = opacity * fade;
            float fo = opacity;
            Matrix4f placed = new Matrix4f(matrix);

            glyphIndex++;

            if (fx)
            {
                float alpha = glyphFill.a * fillOpacity * opacity;

                if (alpha >= 1F / 255F)
                {
                    TextDepthMesh mesh = fxMeshes.get(glyph.text);

                    if (shattering)
                    {
                        TextFx.shatter(bodyOut, mesh, matrix, drawX, drawY, thickness, glyphFill, alpha, brightness, shatterProgress, this.form.shatterSpread.get(), glyphIndex, scratch);
                    }
                    else
                    {
                        float lineStart = glyph.lineCenter - glyph.lineWidth / 2F;

                        TextFx.dissolve(
                            bodyOut, mesh, matrix, drawX, drawY, depth, glyphFill, alpha, brightness,
                            this.form.dissolveMode.get(), dissolveProgress, this.form.dissolveEdge.get(), this.form.dissolveBurnColor.get(), 2.7F / Math.max(fontHeight, 1),
                            glyph.x, y + glyph.line * lineHeight, (glyph.x - lineStart) / Math.max(glyph.lineWidth, 1F), glyph.lineWidth
                        );
                    }
                }
            }
            else if (solid)
            {
                float alpha = glyphFill.a * fillOpacity * opacity;

                if (alpha >= 1F / 255F)
                {
                    this.emitBody(bodyOut, meshes.get(glyph.text), matrix, drawX, drawY, depth, glyphFill, alpha, brightness, occlusion ? -1 : 0);

                    if (!occlusion)
                    {
                        this.emitBody(bodyOut, meshes.get(glyph.text), matrix, drawX, drawY, depth, glyphFill, alpha, brightness, 1);
                        this.emitBody(bodyOut, meshes.get(glyph.text), matrix, drawX, drawY, depth, glyphFill, alpha, brightness, 2);
                    }
                }
            }
            else if (fillOpacity * glyphFill.a > 0F)
            {
                parts.add(() -> this.drawGlyph(renderer, consumers, placed, glyph.text, px, py, 0F, withAlpha(glyphFill, fillOpacity * fo), light));
            }

            for (int k = 0; k < ring; k++)
            {
                double angle = Math.PI * 2D * k / ring;
                float rx = px + (float) Math.cos(angle) * outlineWidth;
                float ry = py + (float) Math.sin(angle) * outlineWidth;
                float rz = -0.05F - k * 0.01F;

                parts.add(() -> this.drawGlyph(renderer, consumers, placed, glyph.text, rx, ry, rz, withAlpha(outline, outlineOpacity * po), light));
            }

            for (int j = 1; j <= (solid ? 0 : layers); j++)
            {
                float lz = -0.3F - depth * j / layers;

                parts.add(() -> this.drawGlyph(renderer, consumers, placed, glyph.text, px, py, lz, withAlpha(glyphSide, po), light));
            }

            if (shadow.a > 0F)
            {
                parts.add(() -> this.drawGlyph(
                    renderer, consumers, placed, glyph.text,
                    px + this.form.shadowX.get(), py + this.form.shadowY.get(),
                    back - 0.1F, withAlpha(shadow, po), light
                ));
            }

            if (!occlusion)
            {
                Collections.reverse(parts);
            }

            for (Runnable part : parts)
            {
                part.run();
            }
        }

        consumers.draw();

        RenderSystem.enableDepthTest();

        if (body != null)
        {
            this.flush(body);
            bodyOwner.close();
        }

        this.renderShadow(context, x, y, w, h, back - 0.2F);
    }

    private void emitBody(VertexConsumer builder, TextDepthMesh mesh, Matrix4f matrix, float dx, float dy, float depth, Color color, float alpha, float brightness, int pass)
    {
        int[] order = {0, 1, 2, 0, 2, 3};

        for (int i = 0; i < mesh.count; i++)
        {
            int o = i * TextDepthMesh.STRIDE;

            if (pass >= 0)
            {
                float z = mesh.faces[o + 2];
                boolean flat = z == mesh.faces[o + 5] && z == mesh.faces[o + 8] && z == mesh.faces[o + 11];
                int kind = !flat ? 1 : (z == 0F ? 2 : 0);

                if (kind != pass)
                {
                    continue;
                }
            }

            float shade = mesh.faces[o + 15] * brightness;
            float r = mesh.faces[o + 12] * color.r * shade;
            float g = mesh.faces[o + 13] * color.g * shade;
            float b = mesh.faces[o + 14] * color.b * shade;

            for (int corner : order)
            {
                int c = o + corner * 3;

                float z = mesh.faces[c + 2] == 0F ? FRONT_BIAS : mesh.faces[c + 2] * depth;

                builder.vertex(matrix, dx + mesh.faces[c], dy + mesh.faces[c + 1], z).color(r, g, b, alpha)/*$ nx*/.next()/**/;
            }
        }
    }

    private void drawGlyph(TextRenderer renderer, CustomVertexConsumerProvider consumers, Matrix4f matrix, String text, float x, float y, float z, int color, int light)
    {
        if ((color >>> 24) < 4)
        {
            return;
        }

        Matrix4f layer = new Matrix4f(matrix).translate(0F, 0F, z);

        renderer.draw(text, x, y, color, false, layer, consumers, TextRenderer.TextLayerType.NORMAL, 0, light);
    }

    private void renderShadow(FormRenderingContext context, int x, int y, int w, int h)
    {
        this.renderShadow(context, x, y, w, h, -0.2F);
    }

    private void renderShadow(FormRenderingContext context, int x, int y, int w, int h, float z)
    {
        float offset = this.form.offset.get();
        Color color = this.form.background.get().copy();

        color.mul(context.color);

        if (color.a <= 0)
        {
            return;
        }

        context.stack.push();
        context.stack.translate(0, 0, z);

        BufferBuilder builder;

        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats./*$ pct*/POSITION_COLOR_TEXTURE/**/);

        fillQuad(
            this.slicePlane == null ? builder : new SliceClipVertexConsumer(builder, this.slicePlane, 3), context.stack,
            x + w + offset, y - offset, 0,
            x - offset, y - offset, 0,
            x - offset, y + h + offset, 0,
            x + w + offset, y + h + offset, 0,
            color.r, color.g, color.b, color.a
        );

        this.flush(builder);

        context.stack.pop();
    }

    private void flush(BufferBuilder builder)
    {
        RenderSystem.enableBlend();

        if (this.form.depthOcclusion.get())
        {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
        }
        else
        {
            RenderSystem.disableDepthTest();
        }

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        RenderSystem.disableCull();

        if (FormTranslucentQueue.isGroupOpen())
        {
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);

            buffer.bind();
            Bufs.upload(buffer, builder);
            VertexBuffer.unbind();

            FormTranslucentQueue.add(new FormTranslucentQueue.VertexBufferCommand(
                buffer, GameRenderer::getPositionColorProgram, null,
                new Matrix4f(RenderSystem.getModelViewMatrix()),
                null, new Vector3f(FormTranslucentQueue.getSortOrigin()), null, false, RenderSystem::disableCull, null
            ));
        }
        else
        {
            Bufs.draw(builder);
        }
    }
}