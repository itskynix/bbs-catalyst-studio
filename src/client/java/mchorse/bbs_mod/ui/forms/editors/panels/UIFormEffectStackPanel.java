package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.effects.FormDriver;
import mchorse.bbs_mod.forms.effects.FormEffect;
import mchorse.bbs_mod.forms.effects.FormEffectTypes;
import mchorse.bbs_mod.forms.effects.FormEffects;
import mchorse.bbs_mod.forms.effects.GlintEffect;
import mchorse.bbs_mod.forms.effects.GlowEffect;
import mchorse.bbs_mod.forms.effects.ShakeEffect;
import mchorse.bbs_mod.forms.effects.TextureTransitionEffect;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIFormFxSections;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValueNumber;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.values.UIValues;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public class UIFormEffectStackPanel <T extends Form> extends UIFormPanel<T>
{
    private final UIButton add;
    private final UIElement list;

    private final UIElement fxHolder;
    private UIFormFxSections fx;

    private String signature = "";

    public static IKey key(String name)
    {
        return L10n.lang("bbs.ui.forms.editors.fx_stack." + name);
    }

    private static UITrackpad number(Supplier<? extends BaseValueNumber<?>> value, double min, double max, double step, boolean integer)
    {
        UITrackpad trackpad = UIValues.trackpad(value);

        trackpad.limit(min, max).values(step, step / 5D, step * 2D);

        if (integer)
        {
            trackpad.integer();
        }

        return trackpad;
    }

    public UIFormEffectStackPanel(UIForm editor)
    {
        super(editor);

        this.add = new UIButton(key("add"), (b) -> this.openMenu());
        this.add.tooltip(key("add_tooltip"));
        this.list = UI.column(UIConstants.MARGIN);
        this.list.valueBinding(this::refresh);

        this.fxHolder = UI.column(UIConstants.MARGIN);

        this.options.add(this.fxHolder, this.add, this.list);
    }

    public void attachFx(Function<T, FormFxValues> values)
    {
        this.fx = new UIFormFxSections(() -> this.form == null ? null : values.apply(this.form));
        this.fx.dissolve.setExpanded(true);
        this.fx.shatter.setExpanded(true);
        this.fxHolder.add(this.fx.dissolve, this.fx.shatter);
    }

    @Override
    public void finishEdit()
    {
        super.finishEdit();

        if (this.fx != null)
        {
            this.fx.finishEdit();
        }
    }

    @Override
    public void startEdit(T form)
    {
        super.startEdit(form);

        if (this.fx != null)
        {
            this.fx.fillBones(form);
        }

        this.signature = "";
        this.refresh();
    }

    private void refresh()
    {
        if (this.form == null)
        {
            return;
        }

        String current = this.describe();

        if (!current.equals(this.signature))
        {
            this.signature = current;
            this.rebuild();
        }
    }

    private String describe()
    {
        StringBuilder builder = new StringBuilder();

        for (FormEffect effect : this.form.effects.getAllTyped())
        {
            builder.append(effect.getId()).append(':').append(effect.getType()).append(';');
        }

        return builder.toString();
    }

    private void rebuild()
    {
        this.list.removeAll();

        FormEffects effects = this.form.effects;

        if (effects.isEmpty())
        {
            this.list.add(UI.label(key("empty")));
        }

        List<FormEffect> all = effects.getAllTyped();

        for (int i = 0; i < all.size(); i++)
        {
            this.list.add(this.createSection(all.get(i), i, all.size()));
        }

        this.options.resize();
    }

    private void openMenu()
    {
        List<String> groups = FormEffectTypes.groups();

        if (groups.size() == 1)
        {
            this.openGroup(groups.get(0));

            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            for (String group : groups)
            {
                menu.action(Icons.ADD, key("group." + group), () -> this.openGroup(group));
            }
        });
    }

    private void openGroup(String group)
    {
        this.getContext().replaceContextMenu((menu) ->
        {
            for (FormEffectTypes.Entry entry : FormEffectTypes.all())
            {
                if (entry.group.equals(group))
                {
                    menu.action(Icons.ADD, key("type." + entry.type), () -> this.addEffect(entry.type));
                }
            }
        });
    }

    private void addEffect(String type)
    {
        this.form.effects.addEffect(type);
        this.refresh();
    }

    private UISection createSection(FormEffect effect, int index, int count)
    {
        UISection section = section(key("type." + effect.getType()), "fx_stack." + effect.getId(), true);

        UIIcon up = new UIIcon(Icons.MOVE_UP, (b) ->
        {
            this.form.effects.moveEffect(effect, index - 1);
            this.refresh();
        });
        UIIcon down = new UIIcon(Icons.MOVE_DOWN, (b) ->
        {
            this.form.effects.moveEffect(effect, index + 1);
            this.refresh();
        });
        UIIcon remove = new UIIcon(Icons.REMOVE, (b) ->
        {
            this.form.effects.removeEffect(effect);
            this.refresh();
        });

        up.setEnabled(index > 0);
        down.setEnabled(index < count - 1);
        up.tooltip(key("move_up"));
        down.tooltip(key("move_down"));
        remove.tooltip(key("remove"));

        section.fields.add(
            UI.row(UIValues.toggle(key("enabled"), () -> effect.enabled), up, down, remove),
            UI.label(key("power")), number(() -> effect.power, 0, 1, 0.05, false)
        );

        if (effect instanceof ShakeEffect shake)
        {
            section.fields.add(
                UI.label(key("shake.speed")), number(() -> shake.speed, 0.1, 60, 0.5, false),
                UI.label(key("shake.movement")), number(() -> shake.movement, 0, 4, 0.01, false),
                UI.label(key("shake.turning")), number(() -> shake.turning, 0, 90, 0.5, false),
                UI.label(key("shake.seed")), number(() -> shake.seed, 0, 9999, 1, true)
            );
        }

        if (effect instanceof TextureTransitionEffect transition)
        {
            this.addTransition(section, transition);
        }

        if (effect instanceof GlintEffect glint)
        {
            this.addGlint(section, glint);
        }

        if (effect instanceof GlowEffect glow)
        {
            section.fields.add(
                UI.labelRow(key("glow.color"), UIValues.color(() -> glow.color)),
                UI.label(key("glow.intensity")), number(() -> glow.intensity, 0, 4, 0.05, false),
                UI.label(key("glow.radius")), number(() -> glow.radius, 0, 128, 1, false),
                UI.label(key("glow.mix")), number(() -> glow.mix, 0, 1, 0.05, false)
            );
        }

        section.fields.add(this.createDriver(effect.driver));

        return section;
    }

    private void addGlint(UISection section, GlintEffect glint)
    {
        UIButton pick = new UIButton(key("glint.pick"), (b) ->
        {
            UITexturePicker.open(this.getContext(), glint.texture.get(), (l) -> glint.texture.set(l));
        });

        pick.tooltip(key("glint.pick_tooltip"));
        UIValues.resettable(pick, () -> glint.texture, null);

        section.fields.add(
            pick,
            UI.labelRow(key("glint.color"), UIValues.color(() -> glint.color)),
            UI.label(key("glint.strength")), number(() -> glint.strength, 0, 2, 0.05, false),
            UI.label(key("glint.speed")), number(() -> glint.speed, -8, 8, 0.1, false),
            UI.label(key("glint.scale")), number(() -> glint.scale, 0.1, 8, 0.1, false),
            UI.label(key("glint.angle")), number(() -> glint.angle, -180, 180, 1, false),
            UI.label(key("glint.phase")), number(() -> glint.phase, 0, 1, 0.05, false),
            UIValues.toggle(key("glint.rainbow"), () -> glint.rainbow),
            UI.label(key("glint.cycle")), number(() -> glint.cycle, 0, 8, 0.1, false),
            UIValues.toggle(key("glint.film_time"), () -> glint.filmTime)
        );
    }

    private void addTransition(UISection section, TextureTransitionEffect transition)
    {
        UIButton pick = new UIButton(key("transition.pick"), (b) ->
        {
            UITexturePicker.open(this.getContext(), transition.target.get(), (l) -> transition.target.set(l));
        });

        pick.tooltip(key("transition.pick_tooltip"));
        UIValues.resettable(pick, () -> transition.target, null);

        UICirculate mode = new UICirculate((b) -> transition.mode.set(b.getValue()));

        mode.addLabel(key("transition.mode.pixels"));
        mode.addLabel(key("transition.mode.blend"));
        mode.addLabel(key("transition.mode.linear"));
        mode.valueBinding(() ->
        {
            if (mode.getValue() != transition.mode.get())
            {
                mode.setValue(transition.mode.get());
            }
        });

        UICirculate direction = new UICirculate((b) -> transition.direction.set(b.getValue()));

        direction.addLabel(key("transition.direction.up"));
        direction.addLabel(key("transition.direction.down"));
        direction.addLabel(key("transition.direction.left"));
        direction.addLabel(key("transition.direction.right"));
        direction.tooltip(key("transition.direction_tooltip"));
        direction.valueBinding(() ->
        {
            if (direction.getValue() != transition.direction.get())
            {
                direction.setValue(transition.direction.get());
            }
        });

        section.fields.add(
            pick,
            UI.label(key("transition.progress")), number(() -> transition.progress, 0, 1, 0.01, false),
            UI.labelRow(key("transition.mode"), mode),
            UI.labelRow(key("transition.direction"), direction),
            UI.label(key("transition.block")), number(() -> transition.blockSize, 1, 32, 1, true),
            UI.label(key("transition.edge")), number(() -> transition.edge, 0, 1, 0.01, false),
            UI.labelRow(key("transition.edge_color"), UIValues.color(() -> transition.edgeColor)),
            UI.label(key("transition.seed")), number(() -> transition.seed, 0, 9999, 1, true)
        );
    }

    private UISection createDriver(FormDriver driver)
    {
        UISection section = new UISection(key("driver.title"));

        UICirculate source = new UICirculate((b) -> driver.source.set(b.getValue()));

        source.addLabel(key("driver.source.none"));
        source.addLabel(key("driver.source.speed"));
        source.addLabel(key("driver.source.distance"));
        source.tooltip(key("driver.source_tooltip"));
        source.valueBinding(() ->
        {
            if (source.getValue() != driver.source.get())
            {
                source.setValue(driver.source.get());
            }
        });

        section.fields.add(
            UI.labelRow(key("driver.source"), source),
            UI.label(key("driver.range")), number(() -> driver.range, 0.1, 256, 0.5, false),
            UI.label(key("driver.gain")), number(() -> driver.gain, 0, 16, 0.05, false),
            UI.label(key("driver.bias")), number(() -> driver.bias, -1, 1, 0.05, false),
            UIValues.toggle(key("driver.invert"), () -> driver.invert)
        );
        section.setExpanded(false);

        return section;
    }
}
