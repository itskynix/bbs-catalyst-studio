package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.camera.clips.fx.PostEffect;
import mchorse.bbs_mod.camera.clips.fx.PostEffectStack;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.shadergraph.ShaderGraphCompiler;
import mchorse.bbs_mod.shadergraph.ShaderNodes;
import mchorse.bbs_mod.triggers.FlowGraph;
import mchorse.bbs_mod.triggers.FlowNode;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import mchorse.bbs_mod.utils.colors.Color;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class PostProcessForm extends Form
{
    public static final Icon ICON = Icons.POST_PROCESS_VOLUME;

    public static final int SLOTS = 8;

    public static Supplier<String> displayNameSupplier = () -> "Post-Process Volume";

    public static BiFunction<String, Integer, String> trackNameSupplier = (effect, param) -> effect + (param < 0 ? " intensity" : " p" + (param + 1));

    public static UnaryOperator<String> graphTrackNameSupplier = (name) -> name;

    public final ValueFloat width = new ValueFloat("width", 10F, 0.5F, 512F);
    public final ValueFloat length = new ValueFloat("length", 10F, 0.5F, 512F);
    public final ValueFloat height = new ValueFloat("height", 10F, 0.5F, 512F);
    public final ValueFloat blendRadius = new ValueFloat("blend_radius", 2F, 0F, 64F);
    public final ValueBoolean unbound = new ValueBoolean("unbound", false);
    public final ValueBoolean insideOnly = new ValueBoolean("inside_only", false);
    public final ValueInt priority = new ValueInt("priority", 0, -1000, 1000);
    public final ValueFloat intensity = new ValueFloat("intensity", 1F, 0F, 1F);
    public final ValueBoolean showGuides = new ValueBoolean("show_guides", true);

    public final PostEffectStack stack = new PostEffectStack("effect_stack");

    public final SlotValue[] slotIntensity = new SlotValue[SLOTS];
    public final SlotValue[][] slotParams = new SlotValue[SLOTS][PostEffectStack.PARAMS];

    private final Map<String, GraphParameter> graphParameters = new HashMap<>();
    private final FlowGraph[] syncedGraphs = new FlowGraph[SLOTS];

    public PostProcessForm()
    {
        super();

        this.add(this.width);
        this.add(this.length);
        this.add(this.height);
        this.add(this.blendRadius);
        this.add(this.unbound);
        this.add(this.insideOnly);
        this.add(this.priority);
        this.add(this.intensity);
        this.add(this.showGuides);
        this.add(this.stack);

        for (int s = 0; s < SLOTS; s++)
        {
            this.slotIntensity[s] = new SlotValue(this, "fx" + s + "_intensity", s, -1, 1F);
            this.add(this.slotIntensity[s]);

            for (int p = 0; p < PostEffectStack.PARAMS; p++)
            {
                this.slotParams[s][p] = new SlotValue(this, "fx" + s + "_p" + (p + 1), s, p, 0F);
                this.add(this.slotParams[s][p]);
            }
        }
    }

    public PostEffectStack.Layer layerInSlot(int slot)
    {
        for (PostEffectStack.Layer layer : this.stack.getAllTyped())
        {
            if (layer.slot.get() == slot)
            {
                return layer;
            }
        }

        return null;
    }

    private int freeSlot()
    {

        for (int s = 0; s < SLOTS; s++)
        {
            if (this.layerInSlot(s) == null)
            {
                return s;
            }
        }

        return -1;
    }

    public PostEffectStack.Layer addGraph()
    {
        int free = this.freeSlot();

        if (free < 0)
        {
            return null;
        }

        this.slotIntensity[free].set(1F);

        PostEffectStack.Layer layer = this.stack.addGraph();

        layer.slot.set(free);

        return layer;
    }

    public PostEffectStack.Layer addEffect(PostEffect effect)
    {
        int free = this.freeSlot();

        if (free < 0)
        {
            return null;
        }

        this.slotIntensity[free].set(1F);

        for (int p = 0; p < PostEffectStack.PARAMS; p++)
        {
            this.slotParams[free][p].set(p < effect.params.length ? effect.params[p].value() : 0F);
        }

        PostEffectStack.Layer layer = this.stack.add(effect);

        layer.slot.set(free);

        return layer;
    }

    private static String graphParameterId(int slot, int node)
    {
        return "fx" + slot + "_g" + node;
    }

    private void syncGraphs()
    {
        if (this.syncedGraphs == null)
        {
            return;
        }

        for (int slot = 0; slot < SLOTS; slot++)
        {
            PostEffectStack.Layer layer = this.layerInSlot(slot);
            FlowGraph graph = layer == null || !layer.isGraph() ? null : layer.graph.get();

            if (graph != this.syncedGraphs[slot])
            {
                this.syncedGraphs[slot] = graph;
                this.syncGraph(slot, graph);
            }
        }
    }

    private void syncGraph(int slot, FlowGraph graph)
    {
        Iterator<GraphParameter> it = this.graphParameters.values().iterator();

        while (it.hasNext())
        {
            GraphParameter parameter = it.next();
            FlowNode node = graph == null || parameter.slot != slot ? null : graph.get(parameter.node);

            if (parameter.slot == slot && (node == null || !node.type.equals(parameter.type)))
            {
                this.remove(parameter.value);
                it.remove();
            }
        }

        if (graph == null)
        {
            return;
        }

        for (FlowNode node : graph.nodes)
        {
            boolean color = node.type.equals(ShaderNodes.COLOR_PARAM);

            if (!color && !node.type.equals(ShaderNodes.PARAM))
            {
                continue;
            }

            String id = graphParameterId(slot, node.id);
            GraphParameter parameter = this.graphParameters.get(id);

            if (parameter == null)
            {
                parameter = new GraphParameter(slot, node.id, node.type, color ? new ValueColor(id, Color.white()) : new ValueFloat(id, 0F));

                this.graphParameters.put(id, parameter);
                this.add(parameter.value);
            }

            parameter.name = node.param("name");

            if (parameter.value instanceof ValueColor value)
            {
                float[] rgb = ShaderGraphCompiler.color(node.param("default"));

                value.fromData(new ValueColor(id, new Color(rgb[0], rgb[1], rgb[2], 1F)).toData());
            }
            else if (parameter.value instanceof ValueFloat value)
            {
                value.fromData(new ValueFloat(id, ShaderGraphCompiler.number(node.param("default"))).toData());
            }
        }
    }

    public float[] graphValue(int slot, int node, float[] fallback)
    {
        this.syncGraphs();

        GraphParameter parameter = this.graphParameters.get(graphParameterId(slot, node));

        if (parameter != null && parameter.value.get() instanceof Color color)
        {
            return new float[] {color.r, color.g, color.b};
        }

        return parameter != null && parameter.value.get() instanceof Number number ? new float[] {number.floatValue()} : fallback;
    }

    @Override
    public List<BaseValue> getAll()
    {
        this.syncGraphs();

        return super.getAll();
    }

    @Override
    public BaseValue get(String key)
    {
        this.syncGraphs();

        return super.get(key);
    }

    @Override
    public BaseValueBasic getBasic(String key)
    {
        this.syncGraphs();

        return super.getBasic(key);
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        return super.canPersist(value) && !this.graphParameters.containsKey(value.getId());
    }

    public String effectTrackName(String id)
    {
        this.syncGraphs();

        GraphParameter parameter = this.graphParameters.get(id);

        if (parameter != null)
        {
            return graphTrackNameSupplier.apply(parameter.name.isEmpty() ? "p" + parameter.node : parameter.name);
        }

        BaseValueSlot slot = this.parseSlot(id);
        PostEffectStack.Layer layer = slot == null ? null : this.layerInSlot(slot.slot);

        return layer == null ? null : trackNameSupplier.apply(layer.effect.get(), slot.param);
    }

    @Override
    public String getTrackName(String property)
    {
        String leaf = property.substring(property.lastIndexOf('/') + 1);
        String name = this.effectTrackName(leaf);

        if (name != null)
        {
            String owner = this.getTrackLabel();

            return owner.isEmpty() ? name : owner + "/" + name;
        }

        return super.getTrackName(property);
    }

    private record BaseValueSlot(int slot, int param) {}

    private BaseValueSlot parseSlot(String id)
    {
        if (!id.startsWith("fx") || id.indexOf('_') < 3)
        {
            return null;
        }

        try
        {
            int slot = Integer.parseInt(id.substring(2, id.indexOf('_')));
            String rest = id.substring(id.indexOf('_') + 1);

            if (rest.equals("intensity"))
            {
                return new BaseValueSlot(slot, -1);
            }

            if (rest.startsWith("p"))
            {
                return new BaseValueSlot(slot, Integer.parseInt(rest.substring(1)) - 1);
            }
        }
        catch (NumberFormatException e)
        {}

        return null;
    }

    @Override
    public String getDefaultDisplayName()
    {
        return displayNameSupplier.get();
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }

    private static class GraphParameter
    {
        private final int slot;
        private final int node;
        private final String type;
        private final BaseKeyframeFactoryValue<?> value;
        private String name = "";

        private GraphParameter(int slot, int node, String type, BaseKeyframeFactoryValue<?> value)
        {
            this.slot = slot;
            this.node = node;
            this.type = type;
            this.value = value;
        }
    }

    public static class SlotValue extends ValueFloat
    {
        private final PostProcessForm form;
        public final int slot;
        public final int param;

        public SlotValue(PostProcessForm form, String id, int slot, int param, float value)
        {
            super(id, value);

            this.form = form;
            this.slot = slot;
            this.param = param;
        }

        @Override
        public boolean isVisible()
        {
            if (!super.isVisible())
            {
                return false;
            }

            PostEffectStack.Layer layer = this.form.layerInSlot(this.slot);

            if (layer == null)
            {
                return false;
            }

            if (this.param < 0)
            {
                return true;
            }

            PostEffect effect = PostEffect.get(layer.effect.get());

            return effect != null && this.param < effect.params.length;
        }
    }
}
