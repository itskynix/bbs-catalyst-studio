package mchorse.bbs_mod.ui.particles.sections;

import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.components.motion.MotionComponents;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcons;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public abstract class UIParticleSchemeMotionAxisSection extends UIParticleSchemeSection
{
    public UIIcons mode;
    public UILabel modeLabel;

    protected UIParticleSchemeMotionAxisSection sibling;

    public UIParticleSchemeMotionAxisSection(UIParticleSchemePanel parent)
    {
        super(parent);

        this.mode = new UIIcons((b) -> this.changeMode(this.mode.getValue() == 1));
        this.mode.add(Icons.ALL_DIRECTIONS, UIKeys.SNOWSTORM_MOTION_DYNAMIC);
        this.mode.add(Icons.GRAPH, UIKeys.SNOWSTORM_MOTION_PARAMETRIC);
        this.modeLabel = UI.label(UIKeys.SNOWSTORM_MODE, 20).labelAnchor(0, 0.5F);

        this.fields.add(UI.row(5, 0, 20, this.modeLabel, this.mode));
    }

    public void link(UIParticleSchemeMotionAxisSection sibling)
    {
        this.sibling = sibling;
    }

    private void changeMode(boolean parametric)
    {
        this.applyMode(parametric);
        this.refresh();

        if (this.sibling != null)
        {
            this.sibling.refresh();
        }

        this.dirty();

        this.editor.restartEmitter();
    }

    private void refresh()
    {
        if (this.scheme != null)
        {
            this.setScheme(this.scheme);
        }
    }

    @Override
    public void setScheme(ParticleScheme scheme)
    {
        super.setScheme(scheme);

        MotionComponents.setModes(scheme, MotionComponents.isPositionParametric(scheme), MotionComponents.isRotationParametric(scheme));

        this.mode.setValue(this.isParametric() ? 1 : 0);
        this.fillFields();
        this.resizeParent();
    }

    protected abstract boolean isParametric();

    protected abstract void applyMode(boolean parametric);

    protected abstract void fillFields();
}
