package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class UIReplayExtras
{
    private static final int LABEL_WIDTH = 62;
    private static final Map<String, Boolean> FOLDS = new HashMap<>();

    private final UIFilmPanel filmPanel;

    public final UISection anchor;
    public final UISection equipment;
    public final UISection input;

    public UIReplayExtras(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
        this.anchor = this.createSection("anchor");
        this.equipment = this.createSection("equipment");
        this.input = this.createSection("input");

        this.fillAnchor();
        this.fillEquipment();
        this.fillInput();
    }

    private UISection createSection(String id)
    {
        return new UISection(L10n.lang("bbs.ui.film.character." + id)).remember(FOLDS, id, false);
    }

    private Replay replay()
    {
        return this.filmPanel.replayEditor.getReplay();
    }

    private float tick()
    {
        return this.replay().getTime(this.filmPanel.getReplayCursor(0F));
    }

    private static TrackId anchorTrack()
    {
        return TrackId.property("", "anchor");
    }

    @SuppressWarnings("unchecked")
    private KeyframeChannel<Anchor> anchorChannel()
    {
        return this.replay() == null ? null : (KeyframeChannel<Anchor>) this.replay().properties.get(anchorTrack());
    }

    private Anchor readAnchor()
    {
        Replay replay = this.replay();
        KeyframeChannel<Anchor> channel = this.anchorChannel();
        Anchor anchor = channel == null || channel.isEmpty() ? null : channel.interpolate(this.tick());

        if (anchor != null)
        {
            return anchor;
        }

        Form form = replay == null ? null : replay.form.get();

        return form == null ? new Anchor() : form.anchor.get();
    }

    @SuppressWarnings("unchecked")
    private void changeAnchor(Consumer<Anchor> change)
    {
        Replay replay = this.replay();

        if (replay == null || replay.form.get() == null)
        {
            return;
        }

        Anchor anchor = this.readAnchor().copy();

        change.accept(anchor);

        KeyframeChannel<Anchor> channel = (KeyframeChannel<Anchor>) replay.properties.getOrCreate(replay.form.get(), anchorTrack());

        if (channel != null)
        {
            channel.insert(this.tick(), anchor);
            this.filmPanel.replayEditor.updateChannelsList();
        }
    }

    private void fillAnchor()
    {
        UIButton actor = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ACTOR, (b) ->
        {
            UIAnchorKeyframeFactory.displayActors(this.filmPanel.getContext(), this.filmPanel.getController().getEntities(),
                this.readAnchor().replay, (id) -> this.changeAnchor((anchor) -> anchor.replay = id));
        });
        UIButton attachment = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) ->
        {
            UIAnchorKeyframeFactory.displayAttachments(this.filmPanel, this.readAnchor().replay, this.readAnchor().attachment,
                (name) -> this.changeAnchor((anchor) -> anchor.attachment = name));
        });

        actor.valueBinding(() ->
        {
            Replay target = this.findReplay(this.readAnchor().replay);

            actor.label = target == null ? UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ACTOR : IKey.raw(target.getName());
        });
        attachment.valueBinding(() ->
        {
            String name = this.readAnchor().attachment;

            attachment.label = name.isEmpty() ? UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT : IKey.raw(name);
        });

        UIElement row = new UIElement();
        UIKeyNavigator navigator = this.navigator(() -> anchorTrack(), () -> this.changeAnchor((anchor) -> {}));

        actor.relative(row).w(1F, -UIKeyNavigator.WIDTH - 2).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(actor, navigator);

        this.anchor.fields.add(
            row,
            attachment,
            this.inherit(UIKeys.INHERIT_POSITION, (anchor) -> anchor.inheritPosition, (anchor, v) -> anchor.inheritPosition = v),
            this.inherit(UIKeys.INHERIT_ROTATION, (anchor) -> anchor.inheritRotation, (anchor, v) -> anchor.inheritRotation = v),
            this.inherit(UIKeys.INHERIT_SCALE, (anchor) -> anchor.inheritScale, (anchor, v) -> anchor.inheritScale = v)
        );
    }

    private Replay findReplay(String id)
    {
        if (this.filmPanel.getData() == null)
        {
            return null;
        }

        for (Replay replay : this.filmPanel.getData().replays.getList())
        {
            if (replay.getId().equals(id))
            {
                return replay;
            }
        }

        return null;
    }

    private UIKeyNavigator navigator(Supplier<TrackId> track, Runnable create)
    {
        return new UIKeyNavigator(this.filmPanel, () ->
        {
            KeyframeChannel<?> channel = this.replay() == null ? null : this.replay().properties.get(track.get());

            return channel == null ? List.of() : List.of(channel);
        })
        {
            @Override
            protected void toggleKeyframe()
            {
                KeyframeChannel<?> channel = UIReplayExtras.this.replay().properties.get(track.get());

                if (channel == null || !this.isKeyed(UIReplayExtras.this.tick()))
                {
                    create.run();
                }
                else
                {
                    super.toggleKeyframe();
                }
            }
        };
    }

    private UIToggle inherit(IKey label, Function<Anchor, Boolean> getter, InheritSetter setter)
    {
        UIToggle toggle = new UIToggle(label, (b) -> this.changeAnchor((anchor) -> setter.set(anchor, b.getValue())));

        toggle.valueBinding(() -> toggle.setValue(getter.apply(this.readAnchor())));
        toggle.h(16);

        return toggle;
    }

    private void fillEquipment()
    {
        UITrackpad slot = new UITrackpad((v) ->
        {
            if (this.replay() != null)
            {
                this.replay().keyframes.selectedSlot.insert(this.tick(), v.intValue() - 1);
            }
        });

        slot.integer().limit(1, ReplayKeyframes.HOTBAR_SIZE);
        slot.valueBinding(() ->
        {
            if (this.replay() != null && !slot.isDragging())
            {
                slot.setValue(this.selectedSlot() + 1);
            }
        });

        this.equipment.fields.add(
            this.line("slot", slot, () -> this.channel((keyframes) -> keyframes.selectedSlot)),
            this.item("main_hand", (keyframes) -> keyframes.hotbar.get(this.selectedSlot())),
            this.item("off_hand", (keyframes) -> keyframes.offHand),
            this.item("head", (keyframes) -> keyframes.armorHead),
            this.item("chest", (keyframes) -> keyframes.armorChest),
            this.item("legs", (keyframes) -> keyframes.armorLegs),
            this.item("feet", (keyframes) -> keyframes.armorFeet)
        );
    }

    private int selectedSlot()
    {
        return MathUtils.clamp(this.replay().keyframes.selectedSlot.interpolate(this.tick()), 0, ReplayKeyframes.HOTBAR_SIZE - 1);
    }

    private List<KeyframeChannel<?>> channel(Function<ReplayKeyframes, KeyframeChannel<?>> getter)
    {
        return this.replay() == null ? List.of() : List.of(getter.apply(this.replay().keyframes));
    }

    private UIElement item(String id, Function<ReplayKeyframes, KeyframeChannel<ItemStack>> getter)
    {
        UIItemStack field = new UIItemStack((stack) ->
        {
            if (this.replay() != null)
            {
                getter.apply(this.replay().keyframes).insert(this.tick(), stack.copy());
            }
        });
        ItemStack[] shown = {ItemStack.EMPTY};

        field.valueBinding(() ->
        {
            if (this.replay() == null)
            {
                return;
            }

            ItemStack stack = getter.apply(this.replay().keyframes).interpolate(this.tick(), ItemStack.EMPTY);

            if (stack != shown[0])
            {
                shown[0] = stack;
                field.setStack(stack);
            }
        });

        return this.line(id, field, () -> this.channel((keyframes) -> getter.apply(keyframes)));
    }

    private UIElement line(String id, UIElement field, Supplier<List<KeyframeChannel<?>>> channels)
    {
        UIElement row = new UIElement();
        UIElement name = UI.label(L10n.lang("bbs.ui.film.character." + id), 20).labelAnchor(0F, 0.5F);
        UIKeyNavigator navigator = new UIKeyNavigator(this.filmPanel, channels);

        name.relative(row).w(LABEL_WIDTH).h(20);
        field.relative(row).x(LABEL_WIDTH).w(1F, -LABEL_WIDTH - UIKeyNavigator.WIDTH - 2).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(name, field, navigator);

        return row;
    }

    private void fillInput()
    {
        this.input.fields.add(
            this.number("stick_lx", (keyframes) -> keyframes.stickLeftX),
            this.number("stick_ly", (keyframes) -> keyframes.stickLeftY),
            this.number("stick_rx", (keyframes) -> keyframes.stickRightX),
            this.number("stick_ry", (keyframes) -> keyframes.stickRightY),
            this.number("trigger_l", (keyframes) -> keyframes.triggerLeft),
            this.number("trigger_r", (keyframes) -> keyframes.triggerRight),
            this.number("extra1_x", (keyframes) -> keyframes.extra1X),
            this.number("extra1_y", (keyframes) -> keyframes.extra1Y),
            this.number("extra2_x", (keyframes) -> keyframes.extra2X),
            this.number("extra2_y", (keyframes) -> keyframes.extra2Y)
        );
    }

    private UIElement number(String id, Function<ReplayKeyframes, KeyframeChannel<Double>> getter)
    {
        UITrackpad trackpad = new UITrackpad((v) ->
        {
            if (this.replay() != null)
            {
                getter.apply(this.replay().keyframes).insert(this.tick(), v);
            }
        });

        trackpad.valueBinding(() ->
        {
            if (this.replay() != null && !trackpad.isDragging())
            {
                trackpad.setValue(getter.apply(this.replay().keyframes).interpolate(this.tick()));
            }
        });

        return this.line(id, trackpad, () -> this.channel((keyframes) -> getter.apply(keyframes)));
    }

    private interface InheritSetter
    {
        public void set(Anchor anchor, boolean value);
    }
}
