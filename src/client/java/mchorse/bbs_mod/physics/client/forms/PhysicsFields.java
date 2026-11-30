package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.utils.UIConstants;
import java.util.HashMap;
import java.util.Map;
import mchorse.bbs_mod.ui.forms.editors.utils.UICropOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.physics.forms.ITexturedForm;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class PhysicsFields
{
    private static final Map<String, Boolean> FOLDS = new HashMap<>();

    public static UISection section(IKey title, String id, UIElement... fields)
    {
        UISection section = new UISection(title).remember(FOLDS, id, true);

        section.fields.column(UIConstants.MARGIN).vertical().stretch();
        section.fields.add(fields);

        return section;
    }

    public static UISection boneSection(String id, UIElement... fields)
    {
        UISection section = section(PhysicsKeys.SECTION_BONES, id, fields);

        section.fields.expand();
        section.expand(section.isExpanded());
        section.onToggle((value) -> value.expand(value.isExpanded()));

        return section;
    }

    private PhysicsFields()
    {}

    public static UITrackpad authority(Consumer<Float> edit)
    {
        UITrackpad trackpad = new UITrackpad((value) -> edit.accept(value.floatValue()));

        trackpad.limit(0D, 1D).increment(0.1D);
        trackpad.tooltip(PhysicsKeys.AUTHORITY_TOOLTIP);

        return trackpad;
    }

    public static final class Texture
    {
        public final UIButton pick;
        public final UIColor color;
        public final UIToggle linear;
        public final UIToggle mipmap;
        public final UIToggle shading;
        public final UIButton openCrop;

        public Texture(Supplier<ITexturedForm> form, Supplier<UIContext> context)
        {
            this.pick = new UIButton(UIKeys.FORMS_EDITORS_BILLBOARD_PICK_TEXTURE, (b) ->
            {
                UITexturePicker.open(context.get(), form.get().getTexture().get(), (l) -> form.get().getTexture().set(l));
            });
            this.color = new UIColor((value) -> form.get().getColor().set(Color.rgba(value))).direction(Direction.LEFT).withAlpha();
            this.linear = new UIToggle(UIKeys.TEXTURES_LINEAR, false, (b) -> form.get().getLinear().set(b.getValue()));
            this.mipmap = new UIToggle(UIKeys.TEXTURES_MIPMAP, false, (b) -> form.get().getMipmap().set(b.getValue()));
            this.shading = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_SHADING, false, (b) -> form.get().getShading().set(b.getValue()));
            this.openCrop = new UIButton(UIKeys.FORMS_EDITORS_BILLBOARD_EDIT_CROP, (b) ->
            {
                UIOverlay.addOverlay(context.get(), new UICropOverlayPanel(form.get().getTexture().get(), form.get().getCrop().get()));
            });
        }

        public void addTo(UIElement options)
        {
            options.add(this.pick, this.color, this.linear, this.mipmap, this.shading, this.openCrop);
        }

        public void sync(ITexturedForm form)
        {
            this.color.setColor(form.getColor().get().getARGBColor());
            this.linear.setValue(form.getLinear().get());
            this.mipmap.setValue(form.getMipmap().get());
            this.shading.setValue(form.getShading().get());
        }
    }
}
