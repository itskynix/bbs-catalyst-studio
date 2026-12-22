package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValueChannels;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.shadergraph.ShaderGraphCode;
import mchorse.bbs_mod.shadergraph.ShaderGraphFrame;
import mchorse.bbs_mod.shadergraph.ShaderNodes;
import mchorse.bbs_mod.shadergraph.ValueShaderGraph;
import mchorse.bbs_mod.triggers.FlowNode;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public class ScreenShaderGraphClip extends FxClip
{
    public static final int MODE_GRAPH = 0;
    public static final int MODE_PACKS = 1;

    public static final String PACK = "shader_pack";

    public static BiConsumer<String, Double> optionConsumer = (id, value) -> {};

    public final ValueInt mode = new ValueInt("mode", MODE_GRAPH, MODE_GRAPH, MODE_PACKS);
    public final ValueInt timeOffset = new ValueInt("time_offset", 0);
    public final ValueShaderGraph graph = new ValueShaderGraph("graph");
    public final ValueChannels parameters = new ValueChannels("parameters");
    public final KeyframeChannel<String> pack = new KeyframeChannel<>(PACK, KeyframeFactories.STRING);
    public final ValueChannels options = new ValueChannels("options");

    public final Channel intensity = this.channel("graph_intensity", 1D);

    public static Map<String, String> getPacks(ClipContext context)
    {
        return context.clipData.get("shader_pack_data", HashMap::new);
    }

    public static String parameterId(FlowNode node)
    {
        return "p" + node.id;
    }

    public ScreenShaderGraphClip()
    {
        super();

        this.add(this.mode);
        this.add(this.timeOffset);
        this.add(this.graph);
        this.add(this.parameters);
        this.add(this.pack);
        this.add(this.options);
    }

    public KeyframeChannel<?> parameterChannel(FlowNode node)
    {
        String id = parameterId(node);

        if (this.parameters.get(id) instanceof KeyframeChannel<?> channel)
        {
            return channel;
        }

        KeyframeChannel<?> channel = node.type.equals(ShaderNodes.COLOR_PARAM)
            ? new KeyframeChannel<>(id, KeyframeFactories.COLOR)
            : new KeyframeChannel<>(id, KeyframeFactories.DOUBLE);

        this.parameters.add(channel);

        return channel;
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        if (this.mode.get() == MODE_PACKS)
        {
            this.applyPacks(context, context.relativeTick + context.transition);
        }
        else
        {
            super.applyClip(context, position);
        }
    }

    private void applyPacks(ClipContext context, float tick)
    {
        if (!this.pack.isEmpty())
        {
            getPacks(context).put(PACK, this.pack.interpolate(tick));
        }

        Map<String, Double> values = CurveClip.getValues(context);

        for (KeyframeChannel<Double> channel : this.options.getChannels())
        {
            if (!channel.isEmpty())
            {
                double value = channel.interpolate(tick);

                values.put(channel.getId(), value);
                optionConsumer.accept(channel.getId(), value);
            }
        }

        Map<String, Integer> colors = CurveClip.getColorValues(context);

        for (KeyframeChannel<Color> channel : this.options.getColorChannels())
        {
            Color color = channel.isEmpty() ? null : channel.interpolate(tick, null);

            if (color != null)
            {
                colors.put(channel.getId(), color.getARGBColor());
            }
        }
    }

    @Override
    protected void collect(float t, float factor, List<FxOverlay> out)
    {
        ShaderGraphCode code = this.graph.getCode();
        float amount = (float) this.intensity.get(t) * factor;

        if (code.source() == null || amount <= 0F)
        {
            return;
        }

        float[][] values = new float[code.parameters().size()][];

        for (int i = 0; i < values.length; i++)
        {
            values[i] = this.value(code.parameters().get(i), t);
        }

        FxOverlay overlay = new FxOverlay(FxOverlay.SHADER_GRAPH);

        overlay.graph = new ShaderGraphFrame(code, values, (t + this.timeOffset.get()) / 20F, amount);
        out.add(overlay);
    }

    private float[] value(ShaderGraphCode.Parameter parameter, float tick)
    {
        if (this.parameters.get("p" + parameter.node()) instanceof KeyframeChannel<?> channel && !channel.isEmpty())
        {
            Object value = channel.interpolate(tick);

            if (parameter.color() && value instanceof Color color)
            {
                return new float[] {color.r, color.g, color.b};
            }

            if (!parameter.color() && value instanceof Number number)
            {
                return new float[] {number.floatValue()};
            }
        }

        return parameter.fallback();
    }

    @Override
    protected Clip create()
    {
        return new ScreenShaderGraphClip();
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        this.timeOffset.set(this.timeOffset.get() + offset);
        this.pack.moveX(-offset);

        for (KeyframeChannel<?> channel : this.parameters.getAllKeyframeChannels())
        {
            channel.moveX(-offset);
        }

        for (KeyframeChannel<?> channel : this.options.getAllKeyframeChannels())
        {
            channel.moveX(-offset);
        }
    }
}
