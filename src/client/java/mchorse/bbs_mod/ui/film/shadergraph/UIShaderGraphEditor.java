package mchorse.bbs_mod.ui.film.shadergraph;

import mchorse.bbs_mod.client.ShaderGraphPrograms;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.shadergraph.ShaderGraphCode;
import mchorse.bbs_mod.shadergraph.ShaderGraphCompiler;
import mchorse.bbs_mod.shadergraph.ShaderGraphPresets;
import mchorse.bbs_mod.shadergraph.ShaderNodes;
import mchorse.bbs_mod.shadergraph.ValueShaderGraph;
import mchorse.bbs_mod.triggers.FlowGraph;
import mchorse.bbs_mod.triggers.FlowNode;
import mchorse.bbs_mod.triggers.FlowNodeType;
import mchorse.bbs_mod.triggers.FlowValues;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.triggers.FlowTheme;
import mchorse.bbs_mod.ui.triggers.UIFlowGraph;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIShaderGraphEditor extends UIElement
{
    private static final int BAR = 20;
    private static final int SIDE = 180;

    private final Supplier<ValueShaderGraph> source;
    private final int problemX;
    private final Runnable onChange;

    private final UIFlowGraph board = new UIFlowGraph();
    private final UIScrollView details = UI.scrollView(4, 6);

    private FlowGraph graph;
    private FlowGraph applied;

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.shader_graph." + id);
    }

    private static IKey flowKey(String id)
    {
        return L10n.lang("bbs.ui.trigger_box." + id);
    }

    public UIShaderGraphEditor(Supplier<ValueShaderGraph> source, Runnable onChange, Runnable openKeyframes)
    {
        this.source = source;
        this.onChange = onChange;

        UIButton presets = new UIButton(key("presets"), (b) -> this.openPresets());
        int x = openKeyframes == null ? 2 : 24;

        presets.relative(this).xy(x, 1).wh(80, BAR - 2);

        this.board.search.shaders();
        this.board.callbacks(this::fillDetails, this::changed);
        this.board.relative(this).y(BAR).w(1F, -SIDE).h(1F, -BAR);
        this.details.relative(this).x(1F, -SIDE).y(BAR).w(SIDE).h(1F, -BAR);

        this.add(this.board, this.details, presets);

        if (openKeyframes != null)
        {
            UIButton keyframes = new UIButton(key("keyframes"), (b) -> openKeyframes.run());

            keyframes.relative(this).xy(x + 82, 1).wh(100, BAR - 2);
            this.add(keyframes);
        }

        this.problemX = openKeyframes == null ? 90 : 214;
        this.sync();
    }

    public void sync()
    {
        FlowGraph current = this.source.get().get();

        if (this.applied != current)
        {
            int selected = this.board.selected == null ? 0 : this.board.selected.id;

            this.applied = current;
            this.graph = current.copy();
            this.board.setGraph(this.graph);

            FlowNode node = this.graph.get(selected);

            if (node != null)
            {
                this.board.select(node);
            }
        }
    }

    public void openPresets()
    {
        this.getContext().replaceContextMenu((menu) ->
        {
            for (String id : ShaderGraphPresets.IDS)
            {
                menu.action(Icons.SHADER_GRAPH, key("preset." + id), () -> this.applyPreset(id));
            }
        });
    }

    private void applyPreset(String id)
    {
        this.graph = ShaderGraphPresets.create(id, this.graph.nextId, (name) -> key("name." + name).get());
        this.board.setGraph(this.graph);
        this.changed();
    }

    private void changed()
    {
        FlowGraph copy = this.graph.copy();

        BaseValue.edit(this.source.get(), (value) -> value.set(copy));

        this.applied = copy;
        this.onChange.run();

        if (this.board.selected != null)
        {
            this.fillDetails(this.board.selected);
        }
    }

    private void set(FlowNode node, String id, String value)
    {
        node.params.put(id, value);

        FlowGraph copy = this.graph.copy();

        BaseValue.edit(this.source.get(), (v) -> v.set(copy));

        this.applied = copy;
        this.onChange.run();
    }

    private void fillDetails(FlowNode node)
    {
        this.details.removeAll();

        FlowNodeType type = node == null ? null : node.getType();

        if (type == null)
        {
            this.details.add(new UIText(key("hint")).color(FlowTheme.dim(), false));
        }
        else
        {
            this.details.add(UI.label(IKey.constant(this.board.title(node))).color(type.kind.color));
            this.details.add(new UIText(flowKey("node_desc." + type.id)).color(FlowTheme.dim(), false));

            for (FlowNodeType.Param param : type.params)
            {
                this.details.add(this.row(flowKey("param." + param.id()).get(), FlowTheme.text(), this.paramField(node, param.id()), null));
            }

            for (FlowNodeType.DataPin pin : type.dataInputs)
            {
                this.addInput(node, pin);
            }

            UIButton remove = new UIButton(flowKey("delete_node"), (b) -> this.board.deletePicked());

            remove.color(Colors.NEGATIVE);
            remove.marginTop(8);
            this.details.add(remove);
        }

        if (this.details.hasParent() && this.getContext() != null)
        {
            this.details.resize();
        }
    }

    private UIElement row(String name, int color, UIElement field, UIElement side)
    {
        UIElement row = new UIElement();
        UILabel label = UI.label(IKey.constant(name)).color(color);

        row.h(20);
        label.relative(row).w(56).h(20);
        label.labelAnchor(0F, 0.5F);
        field.relative(row).x(58).w(1F, side == null ? -58 : -80).h(20);
        row.add(label, field);

        if (side != null)
        {
            side.relative(row).x(1F, -20).wh(20, 20);
            row.add(side);
        }

        return row;
    }

    private UIElement paramField(FlowNode node, String id)
    {
        if (id.equals("name"))
        {
            UITextbox name = new UITextbox(100, (text) -> this.set(node, id, text));

            name.setText(node.param(id));

            return name;
        }

        return node.type.equals(ShaderNodes.COLOR_PARAM) ? this.color(node.param(id), (v) -> this.set(node, id, v)) : this.number(node.param(id), (v) -> this.set(node, id, v));
    }

    private void addInput(FlowNode node, FlowNodeType.DataPin pin)
    {
        String id = pin.id();
        String name = flowKey("pin." + id).get();
        String value = node.param(id);
        int color = FlowTheme.typeColor(this.graph.inputType(node, id));

        if (this.graph.dataInto(node.id, id) != null)
        {
            this.details.add(this.row(name, color, this.note(flowKey("input_wired")), null));
        }
        else if (value.equals(ShaderNodes.SCREEN_UV))
        {
            this.details.add(this.row(name, color, this.note(key("screen_uv")), null));
        }
        else if (pin.type().equals(ShaderNodes.VEC2))
        {
            float[] pair = ShaderGraphCompiler.pair(value);
            UIElement x = this.number(String.valueOf(pair[0]), (v) ->
            {
                pair[0] = ShaderGraphCompiler.number(v);
                this.set(node, id, pair[0] + " " + pair[1]);
            });
            UIElement y = this.number(String.valueOf(pair[1]), (v) ->
            {
                pair[1] = ShaderGraphCompiler.number(v);
                this.set(node, id, pair[0] + " " + pair[1]);
            });

            this.details.add(this.row(name, color, UI.row(2, x, y), null));
        }
        else
        {
            UIIcon track = new UIIcon(Icons.KEY, (b) -> this.promote(node, pin));
            UIElement field;

            track.tooltip(key("make_track"));

            if (value.equals(ShaderNodes.SCENE))
            {
                field = this.note(key("scene"));
            }
            else
            {
                field = pin.type().equals(ShaderNodes.COLOR) ? this.color(value, (v) -> this.set(node, id, v)) : this.number(value, (v) -> this.set(node, id, v));
            }

            this.details.add(this.row(name, color, field, track));
        }
    }

    private void promote(FlowNode node, FlowNodeType.DataPin pin)
    {
        boolean color = pin.type().equals(ShaderNodes.COLOR);
        String value = node.param(pin.id());
        FlowNode parameter = this.graph.add(color ? ShaderNodes.COLOR_PARAM : ShaderNodes.PARAM, node.x - UIFlowGraph.NODE_W - 40, node.y + 24 * node.dataInputs().indexOf(pin.id()));

        parameter.params.put("name", flowKey("pin." + pin.id()).get());
        parameter.params.put("default", value.equals(ShaderNodes.SCENE) ? "#ffffff" : value);

        this.graph.linkData(parameter.id, color ? "color" : "value", node.id, pin.id());
        this.changed();
    }

    private UIElement note(IKey text)
    {
        UILabel label = UI.label(text).color(FlowTheme.dim());

        label.labelAnchor(0F, 0.5F);

        return label;
    }

    private UITrackpad number(String value, Consumer<String> setter)
    {
        UITrackpad trackpad = new UITrackpad((v) -> setter.accept(FlowValues.format(v)));

        trackpad.setValue(ShaderGraphCompiler.number(value));

        return trackpad;
    }

    private UIColor color(String value, Consumer<String> setter)
    {
        UIColor color = new UIColor((c) -> setter.accept(String.format(Locale.ROOT, "#%06x", c & 0xffffff)));

        color.setColor(ShaderGraphCompiler.rgb(value));

        return color;
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.y + BAR, FlowTheme.chrome());
        context.batcher.box(this.area.ex() - SIDE, this.area.y + BAR, this.area.ex(), this.area.ey(), FlowTheme.panel());

        super.render(context);

        context.batcher.box(this.area.ex() - SIDE, this.area.y + BAR, this.area.ex() - SIDE + 1, this.area.ey(), FlowTheme.border());

        ShaderGraphCode code = this.source.get().getCode();
        String problem = code.problem() == null ? null : key("problem." + code.problem()).get();

        if (problem == null && ShaderGraphPrograms.getError(code) != null)
        {
            problem = key("problem.compile").get();
        }

        if (problem != null)
        {
            context.batcher.textShadow(problem, this.area.x + this.problemX, this.area.y + 6, 0xffff7070);
        }
    }
}
