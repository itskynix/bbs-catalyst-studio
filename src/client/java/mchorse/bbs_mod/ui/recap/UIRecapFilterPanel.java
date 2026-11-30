package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.recap.RecapData;
import mchorse.bbs_mod.recap.RecapEntities;
import mchorse.bbs_mod.recap.RecapOption;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The visibility filter: what of a recap is shown, a page for each of the kinds of entities, the
 * kinds of particles, the scene's layers and the writing on the screen, with a search over the
 * page and switching all of what it lists at once. The kinds the recording holds come first.
 */
public class UIRecapFilterPanel extends UIOverlayPanel
{
    private enum Page
    {
        ENTITIES("entities"), PARTICLES("particles"), SCENE("scene"), SCREEN("screen");

        private final String id;

        Page(String id)
        {
            this.id = id;
        }
    }

    /** One switch of a page. */
    private record Entry(IKey label, boolean recorded, boolean shown, Consumer<Boolean> set)
    {}

    private final UIRecapEditor editor;
    private final UITextbox search;
    private final UIScrollView rows;
    private Page page = Page.ENTITIES;

    public UIRecapFilterPanel(UIRecapEditor editor)
    {
        super(UIRecapKeys.key("filter.title"));

        this.editor = editor;

        List<UIElement> tabs = new ArrayList<>();

        for (Page page : Page.values())
        {
            UIButton tab = new UIButton(UIRecapKeys.key("filter.page." + page.id), (b) ->
            {
                this.page = page;
                this.fill();
            });

            tabs.add(tab);
        }

        UIElement bar = UI.row(2, 0, UIConstants.CONTROL_HEIGHT, tabs.toArray(new UIElement[0]));

        this.search = new UITextbox(100, (text) -> this.fill());
        this.search.placeholder(UIRecapKeys.key("filter.search"));

        UIButton all = new UIButton(UIRecapKeys.key("filter.all"), (b) -> this.setAll(true));
        UIButton none = new UIButton(UIRecapKeys.key("filter.none"), (b) -> this.setAll(false));
        UIElement both = UI.row(2, 0, UIConstants.CONTROL_HEIGHT, all, none);

        this.rows = new UIScrollView();
        this.rows.column(2).vertical().stretch().scroll().padding(4);

        bar.relative(this.content).x(6).y(4).w(1F, -12).h(UIConstants.CONTROL_HEIGHT);
        this.search.relative(this.content).x(6).y(8 + UIConstants.CONTROL_HEIGHT).w(1F, -12).h(UIConstants.CONTROL_HEIGHT);
        both.relative(this.content).x(6).y(12 + UIConstants.CONTROL_HEIGHT * 2).w(1F, -12).h(UIConstants.CONTROL_HEIGHT);
        this.rows.relative(this.content).x(2).y(16 + UIConstants.CONTROL_HEIGHT * 3).w(1F, -4).h(1F, -(18 + UIConstants.CONTROL_HEIGHT * 3));

        this.content.add(bar, this.search, both, this.rows);
        this.fill();
    }

    private boolean matches(String id, IKey label)
    {
        String query = this.search.getText().trim().toLowerCase(Locale.ROOT);

        return query.isEmpty() || id.toLowerCase(Locale.ROOT).contains(query) || label.get().toLowerCase(Locale.ROOT).contains(query);
    }

    /** The page's switches that the search lets through. */
    private List<Entry> entries()
    {
        List<Entry> entries = new ArrayList<>();
        RecapRecord record = this.editor.getRecord();

        if (record == null)
        {
            return entries;
        }

        if (this.page == Page.SCENE || this.page == Page.SCREEN)
        {
            RecapOption.Group group = this.page == Page.SCENE ? RecapOption.Group.SCENE : RecapOption.Group.HUD;

            for (RecapOption option : RecapOption.values())
            {
                IKey label = UIRecapKeys.key("view." + option.id);

                if (option.group == group && this.matches(option.id, label))
                {
                    entries.add(new Entry(label, true, record.isOn(option), (on) -> record.setOn(option, on)));
                }
            }

            return entries;
        }

        boolean particles = this.page == Page.PARTICLES;
        RecapData data = this.editor.getData();
        Set<String> recorded = new LinkedHashSet<>();

        if (particles && data.particles != null)
        {
            recorded.addAll(data.particles.recordedIds());
        }
        else if (!particles)
        {
            /* The one who recorded is always there */
            recorded.add("minecraft:player");

            if (data.entities != null)
            {
                for (RecapEntities.Track track : data.entities.getTracks())
                {
                    recorded.add(track.player ? "minecraft:player" : track.type);
                }
            }
        }

        Set<String> all = new LinkedHashSet<>(recorded);

        for (Identifier id : particles ? Registries.PARTICLE_TYPE.getIds() : Registries.ENTITY_TYPE.getIds())
        {
            all.add(id.toString());
        }

        Set<String> hidden = particles ? record.hiddenParticles : record.hiddenTypes;

        for (String id : all)
        {
            IKey label = this.label(id, particles);

            if (this.matches(id, label))
            {
                entries.add(new Entry(label, recorded.contains(id), !hidden.contains(id), (on) ->
                {
                    if (on)
                    {
                        hidden.remove(id);
                    }
                    else
                    {
                        hidden.add(id);
                    }
                }));
            }
        }

        return entries;
    }

    /** An entity's name in the game's language; a particle has none, so its id says what it is. */
    private IKey label(String id, boolean particle)
    {
        Identifier identifier = Identifier.tryParse(id);

        if (!particle && identifier != null && Registries.ENTITY_TYPE.containsId(identifier))
        {
            EntityType<?> type = Registries.ENTITY_TYPE.get(identifier);

            return IKey.constant(type.getName().getString());
        }

        return IKey.constant(id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id);
    }

    private void fill()
    {
        this.rows.removeAll();

        boolean ids = this.page == Page.ENTITIES || this.page == Page.PARTICLES;

        for (Entry entry : this.entries())
        {
            UIToggle toggle = new UIToggle(entry.label(), entry.shown(), (t) ->
            {
                entry.set().accept(t.getValue());
                this.changed();
            });

            /* What the recording never held stays dim */
            if (ids && !entry.recorded())
            {
                toggle.color(Colors.GRAY);
            }

            this.rows.add(toggle);
        }

        this.rows.scroll.setScroll(0);
        this.rows.resize();
    }

    private void setAll(boolean on)
    {
        for (Entry entry : this.entries())
        {
            entry.set().accept(on);
        }

        this.changed();
        this.fill();
    }

    private void changed()
    {
        this.editor.visibilityChanged();
    }
}
