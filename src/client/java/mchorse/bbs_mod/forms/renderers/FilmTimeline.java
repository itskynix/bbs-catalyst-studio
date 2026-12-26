package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Map;

final class FilmTimeline
{
    private FilmTimeline()
    {}

    static int getTick(IEntity entity, Form root)
    {
        BaseFilmController controller = find(entity, root);

        if (controller != null)
        {
            return controller.getTick();
        }

        return entity == null ? 0 : entity.getAge();
    }

    static BaseFilmController find(IEntity entity, Form root)
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

        if (dashboard != null && dashboard.getPanels() != null)
        {
            UIFilmPanel panel = dashboard.getPanels().getPanel(UIFilmPanel.class);

            if (panel != null && panel.getController() != null && belongs(panel.getController().editorController, entity, root))
            {
                return panel.getController().editorController;
            }
        }

        if (BBSModClient.getFilms() == null)
        {
            return null;
        }

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            if (belongs(controller, entity, root))
            {
                return controller;
            }
        }

        return null;
    }

    static boolean belongs(BaseFilmController controller, IEntity entity, Form root)
    {
        if (controller == null)
        {
            return false;
        }

        for (IEntity owned : controller.getEntities().values())
        {
            if (owned != null && (owned == entity || owned.getForm() == root))
            {
                return true;
            }
        }

        Map<String, Integer> actors = controller.getActors();
        MinecraftClient client = MinecraftClient.getInstance();

        if (actors == null || client.world == null)
        {
            return false;
        }

        for (Integer id : actors.values())
        {
            Entity actor = id == null ? null : client.world.getEntityById(id);

            if (actor instanceof ActorEntity body && body.getForm() == root)
            {
                return true;
            }

            if (actor instanceof PlayerEntity player)
            {
                Morph morph = Morph.getMorph(player);

                if (morph != null && morph.getForm() == root)
                {
                    return true;
                }
            }
        }

        return false;
    }
}
