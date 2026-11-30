package mchorse.bbs_mod.nav;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

public final class ModelBlockAi
{
    private static final Map<ModelBlockEntity, Live> LIVE = new WeakHashMap<>();

    private static final class Live
    {
        AiSimulation.Agent agent;
        double prevX;
        double prevY;
        double prevZ;
        float prevYaw;
        float prevHead;
        float prevPitch;
    }

    public record Shown(double dx, double dy, double dz, float bodyYaw, float prevBodyYaw, float headYaw, float prevHeadYaw, float pitch, float prevPitch, float delta) {}

    private ModelBlockAi()
    {}

    public static void reset()
    {
        LIVE.clear();
    }

    public static void register()
    {
        ModelBlockEntity.CLIENT_AI = ModelBlockAi::tick;
    }

    private static Film film()
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        return panel == null ? null : panel.getData();
    }

    private static void tick(ModelBlockEntity block, IEntity entity)
    {
        Form form = block.getProperties().getForm();

        if (form == null || !form.hasAi.get())
        {
            LIVE.remove(block);

            return;
        }

        NavGrid grid = AiSimulation.sceneGrid(film());

        if (grid == null)
        {
            LIVE.remove(block);

            return;
        }

        if (grid.getNodes().isEmpty())
        {
            return;
        }

        Live live = LIVE.get(block);

        if (live == null)
        {
            NavGrid.Node node = grid.nearest(entity.getX(), entity.getY(), entity.getZ());

            if (node == null)
            {
                return;
            }

            AiSimulation.Agent agent = new AiSimulation.Agent();

            agent.id = block.getPos().toShortString();
            agent.settings = form;
            agent.random = new Random(block.getPos().asLong() * 31L + form.aiSeed.get() * 7919L);
            agent.x = node.centerX();
            agent.y = node.y;
            agent.z = node.centerZ();
            agent.idle = 1 + agent.random.nextInt(4);

            live = new Live();
            live.agent = agent;
            live.prevX = agent.x;
            live.prevY = agent.y;
            live.prevZ = agent.z;
            LIVE.put(block, live);
        }

        AiSimulation.Agent agent = live.agent;

        agent.settings = form;
        live.prevX = agent.x;
        live.prevY = agent.y;
        live.prevZ = agent.z;
        live.prevYaw = agent.yaw;
        live.prevHead = agent.head;
        live.prevPitch = agent.pitch;

        List<AiSimulation.Agent> agents = new ArrayList<>();

        for (Live other : LIVE.values())
        {
            agents.add(other.agent);
        }

        AiSimulation.step(agent, agents, grid);

        entity.setPrevX(live.prevX);
        entity.setPrevY(live.prevY);
        entity.setPrevZ(live.prevZ);
        entity.setPosition(agent.x, agent.y, agent.z);
    }

    public static Shown shown(ModelBlockEntity block, float delta)
    {
        Live live = LIVE.get(block);

        if (live == null)
        {
            return null;
        }

        AiSimulation.Agent agent = live.agent;
        Transform transform = block.getProperties().getTransform();
        double anchorX = block.getPos().getX() + 0.5D + transform.translate.x;
        double anchorY = block.getPos().getY() + transform.translate.y;
        double anchorZ = block.getPos().getZ() + 0.5D + transform.translate.z;
        double x = live.prevX + (agent.x - live.prevX) * delta;
        double y = live.prevY + (agent.y - live.prevY) * delta;
        double z = live.prevZ + (agent.z - live.prevZ) * delta;

        return new Shown(x - anchorX, y - anchorY, z - anchorZ, agent.yaw, near(live.prevYaw, agent.yaw), agent.head, near(live.prevHead, agent.head), agent.pitch, live.prevPitch, delta);
    }

    private static float near(float previous, float current)
    {
        while (previous - current > 180F)
        {
            previous -= 360F;
        }

        while (previous - current < -180F)
        {
            previous += 360F;
        }

        return previous;
    }
}
