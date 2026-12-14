package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValueNumber;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.resizers.layout.RowResizer;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIKeyedFields
{
    private final UIFilmPanel filmPanel;
    private final Form working;
    private final String path;

    public UIKeyedFields(UIFilmPanel filmPanel, Form working, String path)
    {
        this.filmPanel = filmPanel;
        this.working = working;
        this.path = path;
    }

    public void attach(UIElement element)
    {
        if (element instanceof UISection section)
        {
            this.attach(section.fields);

            return;
        }

        List<UITrackpad> trackpads = new ArrayList<>();
        List<UIElement> children = new ArrayList<>();

        for (IUIElement child : element.getChildren())
        {
            if (child instanceof UITrackpad trackpad)
            {
                trackpads.add(trackpad);
            }
            else if (child instanceof UIElement other)
            {
                children.add(other);
            }
        }

        if (trackpads.size() == 1 || !(element.getFlex().post instanceof RowResizer))
        {
            for (UITrackpad trackpad : trackpads)
            {
                this.wrap(element, trackpad);
            }
        }

        for (UIElement child : children)
        {
            this.attach(child);
        }
    }

    private void wrap(UIElement parent, UITrackpad trackpad)
    {
        if (trackpad.source == null)
        {
            return;
        }

        BaseValueNumber<?> value = trackpad.source.get();

        if (value == null || value.getParent() != this.working || !value.isVisible())
        {
            return;
        }

        int width = trackpad.getFlex().w.offset;
        String id = value.getId();

        trackpad.source = null;
        TrackId track = TrackId.property(this.path, id);
        Consumer<Double> base = trackpad.callback;

        trackpad.callback = (v) ->
        {
            KeyframeChannel<?> channel = this.channel(track);

            if (channel == null || channel.isEmpty())
            {
                base.accept(v);
            }
            else
            {
                this.insert(channel, this.tick(), value, v);
            }
        };

        trackpad.valueBinding(() ->
        {
            KeyframeChannel<?> channel = this.channel(track);
            Object current = channel == null || channel.isEmpty() ? value.get() : channel.interpolate(this.tick());

            if (current instanceof Number number && number.doubleValue() != trackpad.getValue() && !trackpad.isDragging())
            {
                trackpad.setValue(number.doubleValue());
            }
        });

        UIElement row = new UIElement();
        UIKeyNavigator navigator = new UIKeyNavigator(this.filmPanel, () -> this.existing(track))
        {
            @Override
            protected List<KeyframeChannel<?>> writable()
            {
                Replay replay = UIKeyedFields.this.filmPanel.replayEditor.getReplay();
                KeyframeChannel<?> channel = replay == null ? null : replay.properties.getOrCreate(replay.form.get(), track);

                return channel == null ? List.of() : List.of(channel);
            }

            @Override
            protected void insert(KeyframeChannel<?> channel, float tick)
            {
                Object current = channel.isEmpty() ? value.get() : channel.interpolate(tick);

                UIKeyedFields.this.insert(channel, tick, value, ((Number) current).doubleValue());
                UIKeyedFields.this.filmPanel.replayEditor.updateChannelsList();
            }

            @Override
            public void render(UIContext context)
            {
                if (trackpad.isVisible())
                {
                    super.render(context);
                }
            }
        };

        parent.addAfter(trackpad, row);
        trackpad.removeFromParent();
        trackpad.relative(row).w(1F, -UIKeyNavigator.WIDTH - 2).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(trackpad, navigator);

        if (width > 0)
        {
            row.w(width + UIKeyNavigator.WIDTH / 2);
        }
    }

    private float tick()
    {
        return this.filmPanel.replayEditor.getReplay().getTime(this.filmPanel.getReplayCursor(0F));
    }

    private KeyframeChannel<?> channel(TrackId track)
    {
        Replay replay = this.filmPanel.replayEditor.getReplay();

        return replay == null ? null : replay.properties.get(track);
    }

    private List<KeyframeChannel<?>> existing(TrackId track)
    {
        KeyframeChannel<?> channel = this.channel(track);

        return channel == null ? List.of() : List.of(channel);
    }

    @SuppressWarnings("unchecked")
    private void insert(KeyframeChannel<?> channel, float tick, BaseValueNumber<?> value, double number)
    {
        Object type = value.get();
        Object converted = number;

        if (type instanceof Float)
        {
            converted = (float) number;
        }
        else if (type instanceof Integer)
        {
            converted = (int) Math.round(number);
        }

        ((KeyframeChannel<Object>) channel).insert(tick, converted);
    }
}
