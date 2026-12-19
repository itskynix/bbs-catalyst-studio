package mchorse.bbs_mod.ui.film.clips.renderer;

import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Envelope;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector2f;

public class UIClipRenderer <T extends Clip> implements IUIClipRenderer<T>
{
    private static final Color ENVELOPE_COLOR = new Color(0, 0, 0, 0.25F);

    private static Vector2f vector = new Vector2f();
    private static Vector2f previous = new Vector2f();

    @Override
    public void renderClip(UIContext context, UIClips clips, T clip, Area area, boolean selected, boolean current)
    {
        int y = area.y;
        int h = area.h;

        int left = area.x;
        int right = area.ex();

        ClipFactoryData data = clips.getFactory().getData(clip);
        int color = Colors.A100 | (clip instanceof DialogueClip cue ? cue.accent.get() : data.color);
        boolean isEnabled = clip.enabled.get();

        if (current && !MinecraftTheme.on() && !ClassicTheme.on())
        {
            int shadow = (isEnabled ? data.color : Colors.mulRGB(data.color, 0.4F)) & Colors.RGB;

            context.batcher.dropShadow(left + 2, y + 2, right - 2, y + h - 2, 8, Colors.A75 | shadow, shadow);
        }

        if (isEnabled)
        {
            this.renderBackground(context, color, clip, area, selected, current);
        }
        else
        {
            int dimmedBg = 0xee222226;
            int dimmedStripe = Colors.A50 | Colors.mulRGB(color, 0.35F);
            context.batcher.box(left, y, right, y + h, dimmedBg);
            context.batcher.iconArea(Icons.DISABLED, dimmedStripe, left, y, (right - left), h);
        }

        int outlineColor = selected ? Colors.WHITE : (isEnabled ? Colors.A50 : (Colors.A25 | 0x444444));
        if (ClassicTheme.on())
        {
            context.batcher.outline(left, y, right, y + h, selected || current ? Colors.WHITE : Colors.A100);
        }
        else if (MinecraftTheme.on())
        {
            MinecraftTheme.clip(context.batcher, left, y, right, y + h, selected || current);
        }
        else
        {
            context.batcher.outline(left, y, right, y + h, outlineColor);
        }

        if (right - left > 10 && clip.envelope.enabled.get())
        {
            this.renderEnvelope(context, clip.envelope, clip.duration.get(), left + 1, y + 1, right - 1, y + h - 1);
        }

        FontRenderer font = context.batcher.getFont();
        boolean hasIcon = right - left >= 20;
        int labelX = left + (hasIcon ? 20 : 5);
        String label = font.limitToWidth(clips.getClipDisplayName(clip), right - 2 - labelX);

        boolean alignTop = h >= 28;
        int labelY = alignTop ? y + 3 : y + (h - font.getHeight()) / 2;
        float iconAnchorY = alignTop ? 0F : 0.5F;
        int iconY = alignTop ? y + 3 : y + h / 2;

        int textColor = isEnabled ? Colors.WHITE : (Colors.A75 | 0x888888);
        int iconColor = isEnabled ? Colors.WHITE : (Colors.A50 | 0x777777);

        if (hasIcon)
        {
            context.batcher.icon(data.icon, iconColor, left + 2, iconY, 0F, iconAnchorY);
        }

        if (!label.isEmpty())
        {
            context.batcher.textShadow(label, labelX, labelY, textColor);
        }
    }

    protected void renderBackground(UIContext context, int color, T clip, Area area, boolean selected, boolean current)
    {
        context.batcher.box(area.x, area.y, area.ex(), area.ey(), color);
    }

    private void renderEnvelope(UIContext context, Envelope envelope, int duration, int x1, int y1, int x2, int y2)
    {
        BufferBuilder builder;
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        if (envelope.keyframes.get())
        {
            if (!envelope.channel.isEmpty())
            {
                this.renderEnvelopesKeyframes(builder, matrix, envelope.channel, duration, x1, y1, x2, y2);
            }
        }
        else
        {
            this.renderSimpleEnvelope(builder, matrix, envelope, duration, x1, y1, x2, y2);
        }

        Bufs.draw(builder);
    }

    private void renderEnvelopesKeyframes(BufferBuilder builder, Matrix4f matrix, KeyframeChannel<Double> channel, int duration, int x1, int y1, int x2, int y2)
    {
        Keyframe<Double> prevKeyframe = null;
        int c = ENVELOPE_COLOR.getARGBColor();

        for (Keyframe<Double> keyframe : channel.getKeyframes())
        {
            if (prevKeyframe != null)
            {
                Vector2f point = this.calculateEnvelopePoint(vector, (int) keyframe.getTick(), keyframe.getValue().floatValue(), duration, x1, y1, x2, y2);
                Vector2f prevPoint = this.calculateEnvelopePoint(previous, (int) prevKeyframe.getTick(), prevKeyframe.getValue().floatValue(), duration, x1, y1, x2, y2);

                builder.vertex(matrix, prevPoint.x, y2, 0F).color(c)/*$ nx*/.next()/**/;
                builder.vertex(matrix, point.x, point.y, 0F).color(c)/*$ nx*/.next()/**/;
                builder.vertex(matrix, prevPoint.x, prevPoint.y, 0F).color(c)/*$ nx*/.next()/**/;

                builder.vertex(matrix, point.x, y2, 0F).color(c)/*$ nx*/.next()/**/;
                builder.vertex(matrix, point.x, point.y, 0F).color(c)/*$ nx*/.next()/**/;
                builder.vertex(matrix, prevPoint.x, y2, 0F).color(c)/*$ nx*/.next()/**/;
            }

            prevKeyframe = keyframe;
        }

        if (prevKeyframe != null && prevKeyframe.getTick() < duration)
        {
            Vector2f point = this.calculateEnvelopePoint(vector, (int) prevKeyframe.getTick(), prevKeyframe.getValue().floatValue(), duration, x1, y1, x2, y2);

            builder.vertex(matrix, point.x, y2, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, x2, point.y, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, point.x, point.y, 0F).color(c)/*$ nx*/.next()/**/;

            builder.vertex(matrix, x2, y2, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, x2, point.y, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, point.x, y2, 0F).color(c)/*$ nx*/.next()/**/;
        }
    }

    protected void renderSimpleEnvelope(BufferBuilder builder, Matrix4f matrix, Envelope envelope, int duration, int x1, int y1, int x2, int y2)
    {
        int width = x2 - x1;
        int height = y2 - y1;

        if (width <= 0)
        {
            return;
        }

        int c = ENVELOPE_COLOR.getARGBColor();
        int steps = Math.min(width, 200);

        float prevX = x1;
        float prevY = y1 + height * (1 - MathUtils.clamp(envelope.factor(duration, 0), 0F, 1F));

        for (int i = 1; i <= steps; i++)
        {
            float f = i / (float) steps;
            float x = x1 + width * f;
            float y = y1 + height * (1 - MathUtils.clamp(envelope.factor(duration, duration * f), 0F, 1F));

            builder.vertex(matrix, prevX, prevY, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, prevX, y2, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, x, y2, 0F).color(c)/*$ nx*/.next()/**/;

            builder.vertex(matrix, prevX, prevY, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, x, y2, 0F).color(c)/*$ nx*/.next()/**/;
            builder.vertex(matrix, x, y, 0F).color(c)/*$ nx*/.next()/**/;

            prevX = x;
            prevY = y;
        }
    }

    protected Vector2f calculateEnvelopePoint(Vector2f vector, int tick, float value, int duration, int x1, int y1, int x2, int y2)
    {
        int width = x2 - x1;
        int height = y2 - y1;

        vector.x = MathUtils.clamp((tick / (float) duration) * width + x1, x1, x2);
        vector.y = (1 - MathUtils.clamp(value, 0, 1)) * height + y1;

        return vector;
    }

    @Override
    public String getDefaultLabel(UIClips clips, T clip)
    {
        Link type = clips.getFactory().getType(clip);
        return UIKeys.C_CLIP.get(type).get();
    }
}
