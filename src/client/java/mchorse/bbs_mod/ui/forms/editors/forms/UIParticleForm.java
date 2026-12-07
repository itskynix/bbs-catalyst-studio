package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.emitter.ParticleEmitter;
import mchorse.bbs_mod.particles.vfx.data.VfxParameter;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

public class UIParticleForm extends UIForm<ParticleForm>
{
    private final UILabel vfxParamsLabel;

    public UIParticleForm()
    {
        super();

        UIElement button = new UIButton(UIKeys.FORMS_EDITORS_BILLBOARD_PICK_TEXTURE, (b) ->
        {
            Link texture = this.form.texture.get();
            ParticleFormRenderer renderer = (ParticleFormRenderer) FormUtilsClient.getRenderer(this.form);
            ParticleEmitter emitter = renderer.getEmitter();

            if (emitter != null && texture == null)
            {
                texture = emitter.scheme.texture;
            }
            else if (renderer.getVfxRunner() != null && texture == null && !renderer.getVfxRunner().system.emitters.isEmpty())
            {
                texture = renderer.getVfxRunner().system.emitters.get(0).texture;
            }

            UITexturePicker.open(this.getContext(), texture, (l) -> this.form.texture.set(l));
        }).marginBottom(UIConstants.SECTION_GAP);

        this.vfxParamsLabel = UI.label(IKey.EMPTY, 16).color(0xFF2BC8D6, false);

        this.registerDefaultPanels();

        this.defaultPanel = this.panels.get(this.panels.size() - 1);
        this.defaultPanel.options.prepend(this.vfxParamsLabel);
        this.defaultPanel.options.prepend(button);

        this.defaultPanel.keys().register(Keys.FORMS_PICK_TEXTURE, button::clickItself);
    }

    @Override
    public void startEdit(ParticleForm form, Class<?> preferredPanel)
    {
        super.startEdit(form, preferredPanel);

        StringBuilder sb = new StringBuilder();
        ParticleScheme scheme = form != null && form.effect.get() != null ? BBSModClient.getParticles().load(form.effect.get()) : null;

        if (scheme != null && scheme.isVfx() && !scheme.vfxSystem.parameters.isEmpty())
        {
            sb.append("VFX: ");

            for (int i = 0; i < scheme.vfxSystem.parameters.size(); i++)
            {
                VfxParameter p = scheme.vfxSystem.parameters.get(i);

                if (i > 0) sb.append(", ");
                sb.append("user").append(p.slot).append("=").append(p.name);
            }
        }

        this.vfxParamsLabel.label = IKey.constant(sb.toString());
        this.vfxParamsLabel.setVisible(sb.length() > 0);
    }
}