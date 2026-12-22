package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueList;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.shadergraph.ValueShaderGraph;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.ArrayList;
import java.util.List;

public class PostEffectStack extends ValueList<PostEffectStack.Layer>
{
    public static final int PARAMS = 4;

    public static final String GRAPH = "shader_graph";

    public PostEffectStack(String id)
    {
        super(id);
    }

    public Layer add(PostEffect effect)
    {
        Layer layer = new Layer("");

        layer.setup(effect);

        return this.append(layer);
    }

    public Layer addGraph()
    {
        Layer layer = new Layer("");

        layer.effect.set(GRAPH);

        return this.append(layer);
    }

    private Layer append(Layer layer)
    {
        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.add(layer);
        this.sync();
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);

        return layer;
    }

    public void remove(Layer layer)
    {
        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.list.remove(layer);
        this.sync();
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    public void move(Layer layer, int direction)
    {
        int index = this.list.indexOf(layer);
        int target = index + direction;

        if (index < 0 || target < 0 || target >= this.list.size())
        {
            return;
        }

        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.list.remove(index);
        this.list.add(target, layer);
        this.sync();
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    @Override
    protected Layer create(String id)
    {
        return new Layer(id);
    }

    public void collect(float t, float factor, List<FxOverlay> out)
    {
        for (Layer layer : this.list)
        {
            if (!layer.enabled.get())
            {
                continue;
            }

            PostEffect effect = PostEffect.get(layer.effect.get());

            if (effect == null)
            {
                continue;
            }

            double intensity = Math.max(0D, Math.min(1D, layer.value(-1, t))) * factor;

            if (intensity <= 0.001D)
            {
                continue;
            }

            FxOverlay overlay = new FxOverlay(FxOverlay.LIBRARY);

            overlay.set(0, effect.mode).set(1, intensity);

            for (int i = 0; i < PARAMS; i++)
            {
                overlay.set(2 + i, i < effect.params.length ? layer.value(i, t) : 0D);
            }

            overlay.rgb(6, effect.hasColor() ? layer.color.get() : 0xffffff);
            overlay.set(9, t / 20D);
            overlay.set(10, effect.depth ? 1D : 0D);

            out.add(overlay);
        }
    }

    public void moveX(float offset)
    {
        for (Layer layer : this.list)
        {
            for (KeyframeChannel<Double> channel : layer.channels())
            {
                channel.moveX(offset);
            }
        }
    }

    public static class Layer extends ValueGroup
    {
        public final ValueString effect = new ValueString("effect", "");
        public final ValueBoolean enabled = new ValueBoolean("enabled", true);
        public final ValueInt color = new ValueInt("color", 0xffffff);
        public final ValueInt slot = new ValueInt("slot", -1);

        public final ValueShaderGraph graph = new ValueShaderGraph("graph");

        public final ValueFloat intensity = new ValueFloat("intensity_value", 1F, 0F, 1F);
        public final ValueFloat[] values = new ValueFloat[PARAMS];

        public final KeyframeChannel<Double> intensityChannel = new KeyframeChannel<>("intensity", KeyframeFactories.DOUBLE);
        public final KeyframeChannel<Double>[] paramChannels;

        @SuppressWarnings("unchecked")
        public Layer(String id)
        {
            super(id);

            this.add(this.effect);
            this.add(this.enabled);
            this.add(this.color);
            this.add(this.slot);
            this.add(this.graph);
            this.add(this.intensity);
            this.add(this.intensityChannel);

            this.paramChannels = new KeyframeChannel[PARAMS];

            for (int i = 0; i < PARAMS; i++)
            {
                this.values[i] = new ValueFloat("p" + (i + 1) + "_value", 0F);
                this.paramChannels[i] = new KeyframeChannel<>("p" + (i + 1), KeyframeFactories.DOUBLE);

                this.add(this.values[i]);
                this.add(this.paramChannels[i]);
            }
        }

        public boolean isGraph()
        {
            return this.effect.get().equals(GRAPH);
        }

        @Override
        protected boolean canPersist(BaseValue value)
        {
            return value != this.graph || this.isGraph();
        }

        public void setup(PostEffect effect)
        {
            this.effect.set(effect.id);
            this.color.set(effect.hasColor() ? effect.color : 0xffffff);

            for (int i = 0; i < PARAMS; i++)
            {
                this.values[i].set(i < effect.params.length ? effect.params[i].value() : 0F);
            }
        }

        public KeyframeChannel<Double> channel(int index)
        {
            return index < 0 ? this.intensityChannel : this.paramChannels[index];
        }

        public double value(int index, float tick)
        {
            KeyframeChannel<Double> channel = this.channel(index);

            if (!channel.isEmpty())
            {
                return channel.interpolate(tick);
            }

            return index < 0 ? this.intensity.get() : this.values[index].get();
        }

        public List<KeyframeChannel<Double>> channels()
        {
            List<KeyframeChannel<Double>> list = new ArrayList<>();

            list.add(this.intensityChannel);

            for (KeyframeChannel<Double> channel : this.paramChannels)
            {
                list.add(channel);
            }

            return list;
        }
    }
}
