package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.recap.RecapDress;
import mchorse.bbs_mod.recap.RecapLook;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.recap.RecapScene;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.entity.Entity;

import java.util.List;

/**
 * The card of one recorded entity, opened with the right button on it in the viewport: who it is,
 * the studio's camera and ears on it, how it shows in the picture and in a video, a player's
 * appearance, and what of its gear and body is drawn. Changes show at once; they are one step of
 * the history when the card closes.
 */
public class UIRecapEntityMenu extends UIContextMenu
{
    private static final int WIDTH = 220;
    private static final int MAX_HEIGHT = 340;

    /** The outline colours offered, none first. */
    private static final int[] OUTLINES = {-1, 0xffffff, 0xffe14d, 0xff9a2e, 0xff4d4d, 0xd96bff, 0x4d8bff, 0x4dfff0, 0x6bff5a};
    private static final String[] OUTLINE_KEYS = {"none", "white", "yellow", "orange", "red", "purple", "blue", "aqua", "green"};
    private static final String[] GEAR_KEYS = {"main_hand", "off_hand", "feet", "legs", "chest", "head"};

    private final UIRecapEditor editor;
    private final String id;
    private final RecapLook look;
    private final UIScrollView rows;
    private boolean finished;

    /**
     * @param entity an entity drawn as this one is, for its kind and the parts of its model, or null
     */
    public UIRecapEntityMenu(UIRecapEditor editor, String id, String accountId, boolean player, Entity entity)
    {
        super();

        this.editor = editor;
        this.id = id;
        mchorse.bbs_mod.recap.RecapDress.setSelected(id);

        RecapRecord record = editor.getRecord();
        RecapLook kept = record.looks.get(id);

        this.look = kept == null ? new RecapLook() : kept;
        record.looks.put(id, this.look);

        this.rows = new UIScrollView();
        this.rows.relative(this).w(1F).h(1F);
        this.rows.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(6);
        this.add(this.rows);

        this.identity(accountId);
        this.camera();
        this.picture();

        if (player)
        {
            this.appearance();
            this.layers();
        }

        if (entity != null)
        {
            this.gear(entity);
            this.body(RecapDress.parts(entity));
        }
    }

    private static IKey key(String id)
    {
        return UIRecapKeys.key("entity." + id);
    }

    private void identity(String accountId)
    {
        UILabel label = new UILabel(IKey.constant(accountId));

        label.color(Colors.LIGHTER_GRAY);
        label.h(10);

        UIButton copy = new UIButton(key("copy_id"), (b) -> MinecraftClient.getInstance().keyboard.setClipboard(accountId));

        this.rows.add(label, copy);
    }

    private void camera()
    {
        UIButton frame = new UIButton(key("frame"), (b) ->
        {
            RecapScene.peekAt(this.id);
            this.removeFromParent();
        });
        UIButton follow = new UIButton(key(this.id.equals(RecapScene.watched()) ? "unfollow" : "follow"), (b) ->
        {
            RecapScene.watch(this.id.equals(RecapScene.watched()) ? null : this.id);
            this.removeFromParent();
        });
        UIToggle hear = new UIToggle(key("hear"), this.id.equals(this.editor.getRecord().listener), (t) ->
        {
            this.editor.getRecord().listener = t.getValue() ? this.id : "";
        });

        frame.tooltip(key("frame_tooltip"));
        follow.tooltip(key("follow_tooltip"));
        hear.tooltip(key("hear_tooltip"));
        this.rows.add(frame, follow, hear);
    }

    private void picture()
    {
        UITextbox name = new UITextbox(100, (text) -> this.look.name = text);

        name.setText(this.look.name);
        name.placeholder(key("name"));
        name.h(UIConstants.CONTROL_HEIGHT);

        UIToggle tag = new UIToggle(key("name_shown"), this.look.nameShown, (t) -> this.look.nameShown = t.getValue());
        UIToggle video = new UIToggle(key("hidden_in_video"), this.look.hiddenInVideo, (t) -> this.look.hiddenInVideo = t.getValue());
        UICirculate outline = new UICirculate((b) -> this.look.outline = OUTLINES[b.getValue()]);

        for (int i = 0; i < OUTLINES.length; i++)
        {
            outline.addLabel(key("outline").format(key("colour." + OUTLINE_KEYS[i]).get()));

            if (OUTLINES[i] == this.look.outline)
            {
                outline.setValue(i);
            }
        }

        this.rows.add(name, tag, outline, video);
    }

    private void appearance()
    {
        UITextbox owner = new UITextbox(36, (text) -> this.look.skinOwner = RecapDress.parse(text) == null ? "" : text.trim());

        owner.setText(this.look.skinOwner);
        owner.placeholder(key("skin_owner"));
        owner.tooltip(key("skin_owner_tooltip"));
        owner.h(UIConstants.CONTROL_HEIGHT);

        UIButton file = new UIButton(key("skin_file"), (b) -> this.pickPicture(false));
        UIButton capeFile = new UIButton(key("cape_file"), (b) -> this.pickPicture(true));
        UICirculate model = new UICirculate((b) -> this.look.skinModel = b.getValue());
        UIButton reset = new UIButton(key("skin_reset"), (b) ->
        {
            this.look.skinOwner = "";
            this.look.skinFile = "";
            this.look.capeFile = "";
            this.look.skinModel = 0;
            owner.setText("");
            model.setValue(0);
        });
        UIToggle cape = new UIToggle(key("no_cape"), this.look.noCape, (t) -> this.look.noCape = t.getValue());

        model.addLabel(key("model.auto"));
        model.addLabel(key("model.wide"));
        model.addLabel(key("model.slim"));
        model.setValue(this.look.skinModel);
        model.tooltip(key("model_tooltip"));

        this.rows.add(owner, file, model, capeFile, reset, cape);
    }

    /**
     * The skin or the cape picked in the studio's own texture manager; the card makes way for it.
     * Every pick shows at once, and the picture is copied beside the recaps.
     */
    private void pickPicture(boolean cape)
    {
        UIContext context = this.getContext();
        RecapRecord record = this.editor.getRecord();
        RecapLook current = this.look;
        Link shown = RecapDress.linkOf(cape ? current.capeFile : current.skinFile);

        this.removeFromParent();
        UITexturePicker.open(context, shown, (picked) ->
        {
            if (picked == null || this.editor.getRecord() != record)
            {
                return;
            }

            String name = cape ? RecapDress.importCape(picked) : RecapDress.importSkin(picked);

            if (name == null)
            {
                context.notifyError(key(cape ? "cape_file_failed" : "skin_file_failed"));

                return;
            }

            RecapLook look = record.looks.computeIfAbsent(this.id, (k) -> new RecapLook());

            if (cape)
            {
                look.capeFile = name;
                look.noCape = false;
            }
            else
            {
                look.skinFile = name;
            }

            this.editor.commitTimeline();
        });
    }

    /** The skin's layers one by one, and which hand is the main one. */
    private void layers()
    {
        UISection section = new UISection(key("layers"));

        for (PlayerModelPart part : PlayerModelPart.values())
        {
            int bit = part.getBitFlag();

            section.fields.add(new UIToggle(key("layer." + part.getName()), (this.look.hiddenLayers & bit) == 0, (t) ->
            {
                this.look.hiddenLayers = t.getValue() ? this.look.hiddenLayers & ~bit : this.look.hiddenLayers | bit;
            }));
        }

        UICirculate arm = new UICirculate((b) -> this.look.mainArm = b.getValue());

        arm.addLabel(key("arm.recorded"));
        arm.addLabel(key("arm.left"));
        arm.addLabel(key("arm.right"));
        arm.setValue(this.look.mainArm);
        section.fields.add(arm);
        section.setExpanded(false);
        this.rows.add(section);
    }

    private void gear(Entity entity)
    {
        if (!(entity instanceof net.minecraft.entity.LivingEntity))
        {
            return;
        }

        UISection section = new UISection(key("gear"));

        for (int i = 0; i < GEAR_KEYS.length; i++)
        {
            int slot = i;

            section.fields.add(new UIToggle(key("slot." + GEAR_KEYS[i]), !this.look.hidesGear(slot), (t) -> this.look.setGearHidden(slot, !t.getValue())));
        }

        section.setExpanded(false);
        this.rows.add(section);
    }

    private void body(List<String> parts)
    {
        if (parts.isEmpty())
        {
            return;
        }

        UISection section = new UISection(key("body"));

        for (String part : parts)
        {
            section.fields.add(new UIToggle(IKey.constant(part), !this.look.hiddenParts.contains(part), (t) ->
            {
                if (t.getValue())
                {
                    this.look.hiddenParts.remove(part);
                }
                else
                {
                    this.look.hiddenParts.add(part);
                }
            }));
        }

        section.setExpanded(false);
        this.rows.add(section);
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        int height = Math.min(MAX_HEIGHT, context.menu.height - 10);

        this.set(context.mouseX(), context.mouseY(), WIDTH, height).bounds(context.menu.overlay, 5);
    }

    /** Closing is when the changes become a step of the history and go to the recap's file. */
    @Override
    public void removeFromParent()
    {
        super.removeFromParent();

        mchorse.bbs_mod.recap.RecapDress.setSelected(null);

        if (!this.finished && this.editor.getRecord() != null)
        {
            this.finished = true;

            RecapRecord record = this.editor.getRecord();

            if (record.looks.get(this.id) == this.look && this.look.isPlain())
            {
                record.looks.remove(this.id);
            }

            this.editor.commitTimeline();
        }
    }
}
