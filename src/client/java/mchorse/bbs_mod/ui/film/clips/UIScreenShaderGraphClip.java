package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.fx.ScreenShaderGraphClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.shadergraph.ShaderNodes;
import mchorse.bbs_mod.triggers.FlowNode;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.shadergraph.UIShaderGraphEditor;
import mchorse.bbs_mod.ui.film.shadergraph.UIShaderPacks;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class UIScreenShaderGraphClip extends UIFxClip<ScreenShaderGraphClip>
{
    private UIShaderGraphEditor graph;
    private UICirculate mode;
    private UIElement graphPanel;
    private UIElement packsPanel;

    private static final UIKeyframeSheet.Section PARAMETERS = new UIKeyframeSheet.Section("shader_graph_parameters", UIShaderGraphEditor.key("parameters"), Icons.SHADER_GRAPH, 0x7a3fb0);
    private static final UIKeyframeSheet.Section PACKS = new UIKeyframeSheet.Section("shader_graph_packs", UIShaderGraphEditor.key("packs"), Icons.SHADER_ON, 0xe0663a);
    private static final UIKeyframeSheet.Section OPTIONS = new UIKeyframeSheet.Section("shader_graph_options", UIShaderGraphEditor.key("options"), Icons.CURVES, 0x3f8fd0);

    public UIScreenShaderGraphClip(ScreenShaderGraphClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    private boolean isPacks()
    {
        return this.clip.mode.get() == ScreenShaderGraphClip.MODE_PACKS;
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.graph = new UIShaderGraphEditor(() -> this.clip.graph, this::rebuildSheets, () -> this.edit.clickItself());

        this.mode = new UICirculate((b) ->
        {
            BaseValue.edit(this.clip.mode, (value) -> value.set(b.getValue()));
            this.editor.embedView(null);
            this.fillMode();
        });
        this.mode.addLabel(UIShaderGraphEditor.key("mode_graph"));
        this.mode.addLabel(UIShaderGraphEditor.key("mode_packs"));

        this.keyframes.view.context((menu) ->
        {
            if (!this.isPacks())
            {
                return;
            }

            UIKeyframeSheet sheet = this.keyframes.view.getDopeSheet().getSheet(this.getContext().mouseY);

            menu.icon(MenuVerb.ADD, this::addOption).label(UIShaderGraphEditor.key("add_option"));
            menu.icon(MenuVerb.REMOVE, () ->
            {
                this.clip.options.removeChannel(sheet.channel);
                this.rebuildSheets();
            }).label(UIKeys.CAMERA_PANELS_CURVE_REMOVE).enabled(sheet != null && sheet.channel.getParent() == this.clip.options);
        });
    }

    @Override
    protected void addFxPanels()
    {
        UIButton open = new UIButton(UIShaderGraphEditor.key("open_graph"), (b) -> this.openGraph());
        UIButton change = new UIButton(UIShaderGraphEditor.key("change_pack"), (b) -> UIShaderPacks.pick(this.getContext(), this::insertPack));
        UIButton option = new UIButton(UIShaderGraphEditor.key("add_option"), (b) -> this.addOption());

        this.graphPanel = UI.column(open, new UIText(UIShaderGraphEditor.key("mode_graph_hint")).color(0x88ffffff, false));
        this.packsPanel = UI.column(change, option, new UIText(UIShaderGraphEditor.key(BBSRendering.isIrisLoaded() ? "mode_packs_hint" : "no_iris")).color(0x88ffffff, false));

        this.panels.add(this.section(UIShaderGraphEditor.key("mode"), this.mode, this.graphPanel, this.packsPanel));
    }

    private void openGraph()
    {
        this.graph.sync();
        this.editor.embedView(this.graph);
    }

    private void addOption()
    {
        List<String> existing = new ArrayList<>();

        for (KeyframeChannel<?> channel : this.clip.options.getAllKeyframeChannels())
        {
            existing.add(channel.getId());
        }

        UICurveClip.offerCurveKeys(this.getContext(), existing, (id) ->
        {
            if (id == null || id.isEmpty())
            {
                return;
            }

            if (CurveClip.isColorChannelId(id))
            {
                this.clip.options.addChannel(id, KeyframeFactories.COLOR);
            }
            else
            {
                this.clip.options.addChannel(id);
            }

            this.rebuildSheets();
        });
    }

    private void insertPack(String pack)
    {
        int tick = Math.max(0, Math.min(this.editor.getCursor() - this.clip.tick.get(), this.clip.duration.get()));

        BaseValue.edit(this.clip.pack, (channel) ->
        {
            if (channel.isEmpty() && tick > 0)
            {
                channel.insert(0, "");
            }

            channel.insert(tick, pack);
        });

        this.rebuildSheets();
    }

    private void fillMode()
    {
        this.mode.setValue(this.clip.mode.get());
        this.graphPanel.setVisible(!this.isPacks());
        this.packsPanel.setVisible(this.isPacks());
        this.rebuildSheets();

        if (this.panels.hasParent())
        {
            this.panels.resize();
        }
    }

    private void rebuildSheets()
    {
        this.keyframes.view.removeAllSheets();

        if (this.isPacks())
        {
            this.addSheet(this.clip.pack, UIShaderGraphEditor.key("pack_track"), PACKS, 0);
            this.addOptionSheets();
        }
        else
        {
            KeyframeChannel<Double> intensity = this.clip.intensity.channel;

            this.addSheet(intensity, L10n.lang("bbs.ui.camera.fx.channel." + intensity.getId()), null, 0);
            this.addParameterSheets();
        }

        this.keyframes.view.pickKeyframe(null);
    }

    private void addOptionSheets()
    {
        Map<String, String> names = BBSRendering.getShadersLanguageMap(mchorse.bbs_mod.BBSModClient.getLanguageKey());
        int index = 1;

        for (KeyframeChannel<?> channel : this.clip.options.getAllKeyframeChannels())
        {
            String id = channel.getId();
            String plain = id.startsWith(CurveClip.SHADER_CURVES_PREFIX) ? id.substring(CurveClip.SHADER_CURVES_PREFIX.length()) : id;

            this.addSheet(channel, id.equals(plain) ? L10n.lang("bbs.ui.shader_graph.option." + id) : IKey.constant(names.getOrDefault("option." + plain, plain)), OPTIONS, index);
            index += 1;
        }
    }

    private void addParameterSheets()
    {
        int index = 1;

        for (FlowNode node : this.clip.graph.get().nodes)
        {
            if (node.type.equals(ShaderNodes.PARAM) || node.type.equals(ShaderNodes.COLOR_PARAM))
            {
                String name = node.param("name");

                this.addSheet(this.clip.parameterChannel(node), name.isEmpty() ? L10n.lang("bbs.ui.trigger_box.node." + node.type) : IKey.constant(name), PARAMETERS, index);
                index += 1;
            }
        }
    }

    private void addSheet(KeyframeChannel<?> channel, IKey title, UIKeyframeSheet.Section section, int index)
    {
        UIKeyframeSheet sheet = new UIKeyframeSheet(channel.getId(), title, UIKeyframeEditor.getChannelColor(channel, index), channel, null);

        sheet.section = section;
        this.keyframes.view.addSheet(sheet);
    }

    @Override
    protected void fillChannels(List<KeyframeChannel<?>> channels)
    {
        this.fillMode();
        this.graph.sync();
    }

    @Override
    public boolean openSubEditor()
    {
        if (this.isPacks())
        {
            return super.openSubEditor();
        }

        this.openGraph();

        return true;
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        if (data.getString("embed").equals("shader_graph"))
        {
            this.openGraph();
        }
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        if (this.graph.hasParent())
        {
            data.putString("embed", "shader_graph");
        }
    }
}
