package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen;
import mchorse.bbs_mod.ui.dashboard.panels.motion.UIMMotionPanel;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureManagerPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.recap.UIRecapPanel;
import mchorse.bbs_mod.ui.utility.audio.UIAudioEditorPanel;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class ClassicTargets
{
    public record Target(Class<? extends UIDashboardPanel> panel, Icon icon, IKey name)
    {
        public IKey tooltip(int index)
        {
            return () -> this.name.get() + "  [Num " + index + "]";
        }
    }

    private static final List<Target> TARGETS = List.of(
        new Target(UIFilmPanel.class, Icons.FILM, UICentralHubScreen.nameOf(UIFilmPanel.class)),
        new Target(UICatalystPanel.class, Icons.CATALYST_STUDIO, UICentralHubScreen.nameOf(UICatalystPanel.class)),
        new Target(UIMMotionPanel.class, Icons.MMOTION_STUDIO, UICentralHubScreen.nameOf(UIMMotionPanel.class)),
        new Target(UIRecapPanel.class, Icons.RECAP_STUDIO, UICentralHubScreen.nameOf(UIRecapPanel.class)),
        new Target(UIModelBlockPanel.class, Icons.BLOCK, UIKeys.MODEL_BLOCKS_TITLE),
        new Target(UIModelEditorPanel.class, Icons.POSE, UICentralHubScreen.nameOf(UIModelEditorPanel.class)),
        new Target(UIParticleSchemePanel.class, Icons.PARTICLE, UICentralHubScreen.nameOf(UIParticleSchemePanel.class)),
        new Target(UITextureManagerPanel.class, Icons.MATERIAL, UICentralHubScreen.nameOf(UITextureManagerPanel.class)),
        new Target(UIAudioEditorPanel.class, Icons.SOUND, UICentralHubScreen.nameOf(UIAudioEditorPanel.class)),
        new Target(UIMorphingPanel.class, Icons.MORPH, UIKeys.MORPHING_TITLE)
    );

    public static final KeyCombo[] KEYS = new KeyCombo[TARGETS.size()];

    static
    {
        for (int i = 0; i < KEYS.length; i++)
        {
            KEYS[i] = new KeyCombo("classic_panel_" + i, TARGETS.get(i).name(), GLFW.GLFW_KEY_KP_0 + i).categoryKey("dashboard");
        }
    }

    public static List<Target> list()
    {
        return TARGETS;
    }
}
