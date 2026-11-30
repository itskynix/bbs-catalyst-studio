package mchorse.bbs_mod.ui.onboarding;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureManagerPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.utility.audio.UIAudioEditorPanel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Onboarding
{
    private static final Map<Class<?>, TourChapter> SHOWN = new HashMap<>();

    private static final Map<Class<?>, TourChapter> OPENED = new HashMap<>();

    private static UITour active;

    static
    {
        SHOWN.put(UIMorphingPanel.class, Tours.MORPHING);
        SHOWN.put(UIModelBlockPanel.class, Tours.MODEL_BLOCKS);
        SHOWN.put(UITextureManagerPanel.class, Tours.TEXTURES);

        OPENED.put(UIFilmPanel.class, Tours.FILM);
        OPENED.put(UIModelEditorPanel.class, Tours.MODEL_EDITOR);
        OPENED.put(UIParticleSchemePanel.class, Tours.PARTICLES);
        OPENED.put(UIAudioEditorPanel.class, Tours.AUDIO);
    }

    public static void dashboardOpened(UIDashboard dashboard)
    {
        start(dashboard.context, Tours.DASHBOARD);
    }

    public static void panelShown(UIDashboardPanel panel)
    {
        TourChapter chapter = panel == null ? null : SHOWN.get(panel.getClass());
        UIContext context = panel == null ? null : panel.getContext();

        if (active != null && !active.isFinished() && active.chapter.priority() == 0 && active.chapter != chapter)
        {
            abandon();
        }

        if (chapter != null && context != null)
        {
            start(context, chapter);
        }
    }

    public static void dataOpened(UIDashboardPanel panel)
    {
        TourChapter chapter = OPENED.get(panel.getClass());
        UIContext context = panel.getContext();

        if (chapter != null && context != null)
        {
            start(context, chapter);
        }
    }

    public static void resetTours(UIContext context)
    {
        BBSSettings.onboardingToursDone.set(new HashSet<>());
        abandon();
        start(context, Tours.DASHBOARD);
    }

    private static boolean isDone(TourChapter chapter)
    {
        return BBSSettings.onboardingToursDone.get().contains(chapter.id());
    }

    private static void markDone(TourChapter chapter)
    {
        Set<String> done = new HashSet<>(BBSSettings.onboardingToursDone.get());

        done.add(chapter.id());
        BBSSettings.onboardingToursDone.set(done);
    }

    private static void start(UIContext context, TourChapter chapter)
    {
        if (isDone(chapter) || UIOverlay.has(context))
        {
            return;
        }

        if (active != null && !active.isFinished())
        {
            if (active.chapter == chapter || chapter.priority() <= active.chapter.priority())
            {
                return;
            }

            abandon();
        }

        UIElement overlay = context.menu.overlay;

        active = new UITour(chapter, () -> finished(context, chapter));
        active.full(overlay);

        overlay.prepend(active);
        overlay.resize();
    }

    private static void finished(UIContext context, TourChapter chapter)
    {
        markDone(chapter);
        active = null;

        if (!(context.menu instanceof UIDashboard dashboard))
        {
            return;
        }

        UIDashboardPanel panel = dashboard.getPanels().panel;

        panelShown(panel);

        if (panel instanceof UIDataDashboardPanel<?> data && data.getData() != null)
        {
            dataOpened(panel);
        }
    }

    private static void abandon()
    {
        if (active != null)
        {
            active.abandon();
            active = null;
        }
    }
}
