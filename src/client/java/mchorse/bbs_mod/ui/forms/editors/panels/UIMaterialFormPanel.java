package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormMaterial;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.ui.utils.values.UIValues;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class UIMaterialFormPanel extends UIFormPanel
{
    private static final int MAX_VISIBLE_LEVELS = 8;

    private static final String WHOLE_FORM = new String("whole_form");

    public UILevelList materialList;

    public UIColor color;
    public UIColor overlay;
    public UISliderTrackpad lighting;

    public UIButton pickTexture;

    public UICirculate layer;
    public UICirculate culling;
    public UIToggle materialVisible;
    public UIToggle shaderShadow;
    public UIToggle renderLast;

    public UISliderTrackpad smoothness;
    public UISliderTrackpad metallic;
    public UISliderTrackpad sss;
    public UISliderTrackpad pixelEmission;
    public UISliderTrackpad relief;

    private UISection colorSection;
    private UISection textureSection;
    private UISection renderSection;
    private UISection pbrSection;

    private UIElement colorRow;
    private UIElement overlayRow;
    private UIElement lightingRow;
    private UIElement layerRow;
    private UIElement cullingRow;

    private String material;

    public UIMaterialFormPanel(UIForm editor)
    {
        super(editor);

        this.materialList = new UILevelList((l) -> this.pickMaterial(l.isEmpty() || l.get(0) == WHOLE_FORM ? null : l.get(0)));
        this.materialList.background();

        this.color = new UIColor((c) -> this.applyColor(new Color().set(c))).withAlpha();
        this.overlay = new UIColor((c) -> this.applyOverlay(new Color().set(c))).withAlpha();
        this.overlay.tooltip(UIKeys.FORMS_EDITORS_MATERIAL_OVERLAY_TOOLTIP);
        this.lighting = new UISliderTrackpad((v) -> this.applyLighting(v.floatValue()));
        this.lighting.limit(0D, 1D);
        this.lighting.tooltip(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING_TOOLTIP);

        this.pickTexture = new UIButton(UIKeys.FORMS_EDITOR_MODEL_PICK_TEXTURE, (b) -> this.openTexturePicker());

        this.layer = new UICirculate((b) -> this.form.renderLayer.set(b.getValue()));
        this.layer.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_LAYER_AUTO);
        this.layer.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_LAYER_SOLID);
        this.layer.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_LAYER_CUTOUT);
        this.layer.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_LAYER_TRANSLUCENT);
        this.layer.tooltip(UIKeys.FORMS_EDITORS_MATERIAL_LAYER_TOOLTIP);
        UIValues.resettable(this.layer, () -> this.form.renderLayer, () -> this.layer.setValue(this.form.renderLayer.get()));

        this.culling = new UICirculate((b) -> this.materialValue().culling.set(b.getValue()));
        this.culling.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_CULLING_MODEL);
        this.culling.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_CULLING_ON);
        this.culling.addLabel(UIKeys.FORMS_EDITORS_MATERIAL_CULLING_OFF);

        this.materialVisible = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_VISIBLE, true,
            (toggle) -> this.materialValue().visible.set(toggle.getValue()));

        this.shaderShadow = UIValues.toggle(UIKeys.FORMS_EDITORS_GENERAL_SHADER_SHADOW, () -> this.form.shaderShadow);
        this.renderLast = UIValues.toggle(UIKeys.FORMS_EDITORS_MATERIAL_RENDER_LAST, () -> this.form.renderLast);
        this.renderLast.tooltip(UIKeys.FORMS_EDITORS_MATERIAL_RENDER_LAST_TOOLTIP);

        this.smoothness = this.pbrSlider((v) -> this.materialValue().smoothness.set(v));
        this.metallic = this.pbrSlider((v) -> this.materialValue().metallic.set(v));
        this.sss = this.pbrSlider((v) -> this.materialValue().sss.set(v));
        this.pixelEmission = this.pbrSlider((v) -> this.materialValue().pixelEmission.set(v));
        this.relief = this.pbrSlider((v) -> this.materialValue().relief.set(v));

        this.colorSection = this.section(UIKeys.FORMS_EDITORS_MATERIAL_SECTION_COLOR, "material.color", true);
        this.colorRow = UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_COLOR, this.color);
        this.overlayRow = UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_OVERLAY, this.overlay);
        this.lightingRow = UI.labelRow(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING, this.lighting);

        this.textureSection = this.section(UIKeys.FORMS_EDITORS_MATERIAL_SECTION_TEXTURE, "material.texture", true);
        this.textureSection.fields.add(this.pickTexture);

        this.renderSection = this.section(UIKeys.FORMS_EDITORS_MATERIAL_SECTION_RENDER, "material.render", false);
        this.layerRow = UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_LAYER, this.layer);
        this.cullingRow = UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_CULLING, this.culling);

        this.pbrSection = this.section(UIKeys.FORMS_EDITORS_MATERIAL_SECTION_PBR, "material.pbr", false);
        this.pbrSection.tooltip(UIKeys.FORMS_EDITORS_MATERIAL_SECTION_PBR_TOOLTIP);
        this.pbrSection.fields.add(
            UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_SMOOTHNESS, this.smoothness),
            UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_METALLIC, this.metallic),
            UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_SSS, this.sss),
            UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_PIXEL_EMISSION, this.pixelEmission),
            UI.labelRow(UIKeys.FORMS_EDITORS_MATERIAL_RELIEF, this.relief)
        );
    }

    private UISliderTrackpad pbrSlider(Consumer<Float> callback)
    {
        UISliderTrackpad slider = new UISliderTrackpad((v) -> callback.accept(v.floatValue()));

        slider.limit(0D, 1D);

        return slider;
    }

    private ModelForm modelForm()
    {
        return this.form instanceof ModelForm modelForm ? modelForm : null;
    }

    private List<String> materials()
    {
        ModelForm modelForm = this.modelForm();
        ModelInstance model = modelForm == null ? null : ModelFormRenderer.getModel(modelForm);

        return model == null ? Collections.emptyList() : model.materials;
    }

    private boolean hasMaterials()
    {
        return this.materials().size() > 1;
    }

    private FormMaterial materialValue()
    {
        ModelForm modelForm = this.modelForm();

        return modelForm.materials.getOrCreate(this.material == null ? "" : this.material);
    }

    private ValueColor formColor()
    {
        return this.form != null && this.form.get("color") instanceof ValueColor color ? color : null;
    }

    private void applyColor(Color c)
    {
        if (this.material != null)
        {
            this.materialValue().color.set(c);
        }
        else
        {
            ValueColor color = this.formColor();

            if (color != null)
            {
                color.set(c);
            }
        }
    }

    private void applyOverlay(Color c)
    {
        if (this.material != null)
        {
            this.materialValue().overlayColor.set(c);
        }
        else
        {
            this.form.overlayColor.set(c);
        }
    }

    private void applyLighting(float value)
    {
        if (this.material != null)
        {
            this.materialValue().lighting.set(value);
        }
        else
        {
            this.form.lighting.set(value);
        }
    }

    private void fillLevels()
    {
        List<String> levels = new ArrayList<>();

        levels.add(WHOLE_FORM);

        for (String material : this.materials())
        {
            if (material != null && !material.isEmpty())
            {
                levels.add(material);
            }
        }

        this.materialList.setList(levels);
        this.materialList.setIndex(this.material == null ? 0 : Math.max(levels.indexOf(this.material), 0));
        this.materialList.h(UIStringList.DEFAULT_HEIGHT * Math.min(levels.size(), MAX_VISIBLE_LEVELS));
    }

    private void pickMaterial(String material)
    {
        this.material = material;
        this.fill();
    }

    private void openTexturePicker()
    {
        if (this.material == null)
        {
            return;
        }

        ModelForm modelForm = this.modelForm();
        ModelInstance model = ModelFormRenderer.getModel(modelForm);
        String material = this.material;
        Link link = modelForm.materialTextures.getLink(material);

        if (link == null && model != null)
        {
            Link fallback = modelForm.texture.get() != null ? modelForm.texture.get() : model.getTexture();

            link = model.getMaterialTexture(material, fallback);
        }

        UITexturePicker picker = UITexturePicker.open(this.getContext(), link, (l) -> modelForm.materialTextures.setLink(material, l));

        if (picker != null && modelForm.model.get() != null && !modelForm.model.get().isEmpty())
        {
            picker.withModelPreview(modelForm.model.get());
        }
    }

    private void fill()
    {
        boolean materialLevel = this.material != null;
        ModelForm modelForm = this.modelForm();

        this.fillLevels();

        if (materialLevel)
        {
            FormMaterial value = modelForm.materials.getMaterial(this.material);

            this.color.setColor(value == null ? 0xffffffff : value.color.get().getARGBColor());
            this.overlay.setColor(value == null ? 0x00ffffff : value.overlayColor.get().getARGBColor());
            this.lighting.setValue(value == null ? 1F : value.lighting.get());
            this.culling.setValue(value == null ? FormMaterial.CULLING_MODEL : value.culling.get());
            this.materialVisible.setValue(value == null || value.visible.get());
        }
        else
        {
            ValueColor color = this.formColor();

            this.color.setColor(color == null ? 0xffffffff : color.get().getARGBColor());
            this.overlay.setColor(this.form.overlayColor.get().getARGBColor());
            this.lighting.setValue(this.form.lighting.get());
            this.layer.setValue(this.form.renderLayer.get());
        }

        FormMaterial pbr = modelForm == null ? null : modelForm.materials.getMaterial(materialLevel ? this.material : "");

        this.smoothness.setValue(pbr == null ? 0F : pbr.smoothness.get());
        this.metallic.setValue(pbr == null ? 0F : pbr.metallic.get());
        this.sss.setValue(pbr == null ? 0F : pbr.sss.get());
        this.pixelEmission.setValue(pbr == null ? 0F : pbr.pixelEmission.get());
        this.relief.setValue(pbr == null ? 0F : pbr.relief.get());

        this.materialList.removeFromParent();
        this.materialVisible.removeFromParent();
        this.colorSection.removeFromParent();
        this.textureSection.removeFromParent();
        this.renderSection.removeFromParent();
        this.pbrSection.removeFromParent();
        this.colorRow.removeFromParent();
        this.layerRow.removeFromParent();
        this.cullingRow.removeFromParent();
        this.shaderShadow.removeFromParent();
        this.renderLast.removeFromParent();

        this.colorSection.fields.removeAll();
        this.renderSection.fields.removeAll();

        if (materialLevel || this.formColor() != null)
        {
            this.colorSection.fields.add(this.colorRow);
        }

        this.colorSection.fields.add(this.overlayRow, this.lightingRow);

        if (materialLevel)
        {
            this.renderSection.fields.add(this.cullingRow);
        }
        else
        {
            this.renderSection.fields.add(this.layerRow, this.shaderShadow, this.renderLast);
        }

        if (this.hasMaterials())
        {
            this.options.add(this.materialList);
        }

        if (materialLevel)
        {
            this.options.add(this.materialVisible);
        }

        this.options.add(this.colorSection);

        if (materialLevel)
        {
            this.options.add(this.textureSection);
        }

        this.options.add(this.renderSection);

        if (modelForm != null)
        {
            this.options.add(this.pbrSection);
        }

        this.options.resize();
    }

    @Override
    public void startEdit(Form form)
    {
        super.startEdit(form);

        this.material = null;
        this.fill();
    }

    public static class UILevelList extends UIList<String>
    {
        public UILevelList(Consumer<List<String>> callback)
        {
            super(callback);

            this.scroll.scrollItemSize = UIStringList.DEFAULT_HEIGHT;
        }

        @Override
        protected String elementToString(UIContext context, int i, String element)
        {
            return element == WHOLE_FORM ? UIKeys.FORMS_EDITORS_MATERIAL_WHOLE_FORM.get() : element;
        }
    }
}
