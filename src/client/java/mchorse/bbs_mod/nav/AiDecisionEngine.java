package mchorse.bbs_mod.nav;

import java.util.ArrayList;
import java.util.List;

final class AiDecisionEngine
{
    static final float RUN_FACTOR = 1.8F;

    private static final double HOP_HEIGHT = 0.45D;
    private static final int HOP_TICKS = 12;

    private AiDecisionEngine()
    {}

    static float speedFactor(AiSimulation.Agent agent)
    {
        return agent.bb.running ? RUN_FACTOR : 1F;
    }

    static void tick(AiSimulation.Agent agent)
    {
        AiBlackboard bb = agent.bb;
        boolean standing = bb.activeAction == AiBlackboard.Action.IDLE_LOOK || bb.activeAction == AiBlackboard.Action.HESITATE_TURN_BACK;

        if (bb.decisionCooldown > 0)
        {
            bb.decisionCooldown -= 1;
        }

        if (bb.running && agent.moving)
        {
            bb.stamina = Math.max(0F, bb.stamina - 0.0035F);
            bb.runTimer -= 1;

            if (bb.stamina < 0.2F || bb.runTimer <= 0)
            {
                bb.running = false;
            }
        }
        else
        {
            bb.stamina = Math.min(1F, bb.stamina + (standing ? 0.006F : 0.0025F));
        }

        if (standing)
        {
            bb.actionTimer = Math.max(0, bb.actionTimer - 1);

            if (bb.activeAction == AiBlackboard.Action.IDLE_LOOK && --bb.lookRetarget <= 0)
            {
                float side = bb.lookYawOffset > 0F ? -1F : 1F;

                bb.lookYawOffset = side * (20F + agent.random.nextFloat() * 50F);
                bb.lookPitchOffset = (agent.random.nextFloat() * 2F - 1F) * 12F;
                bb.lookRetarget = 25 + agent.random.nextInt(30);
            }
        }

        if (bb.jumpTicks > 0)
        {
            double t = 1D - bb.jumpTicks / (double) HOP_TICKS;

            agent.hop = 4D * HOP_HEIGHT * t * (1D - t);
            bb.jumpTicks -= 1;

            if (bb.jumpTicks == 0)
            {
                agent.hop = 0D;
            }
        }

        bb.activeAction = bb.jumpTicks > 0 ? AiBlackboard.Action.JUMP : (standing ? bb.activeAction : (bb.running ? AiBlackboard.Action.RUN : AiBlackboard.Action.WALK));
    }

    static void reached(AiSimulation.Agent agent, NavGrid.Node node)
    {
        AiBlackboard bb = agent.bb;

        if (bb.jumpTicks == 0 && node.y - agent.y >= 0.4D && agent.random.nextFloat() < 0.5F)
        {
            bb.jumpTicks = HOP_TICKS;
        }
    }

    static boolean arrive(AiSimulation.Agent agent, NavGrid grid, NavGrid.Node node)
    {
        AiBlackboard bb = agent.bb;

        bb.previousNode = bb.currentNode == node ? bb.previousNode : bb.currentNode;
        bb.currentNode = node;

        List<NavGrid.Node> open = neighbors(grid, node, null);
        List<NavGrid.Node> ahead = neighbors(grid, node, bb.previousNode);

        boolean junction = open.size() >= 3 && open.size() <= 5;

        if (bb.decisionCooldown == 0 && bb.stepsTakenInDirection >= 2 && bb.previousNode != null && agent.random.nextFloat() < 0.07F)
        {
            bb.reverse = true;
            pause(agent, AiBlackboard.Action.HESITATE_TURN_BACK, 8 + agent.random.nextInt(7));
            bb.lookYawOffset = (agent.random.nextBoolean() ? 1F : -1F) * (25F + agent.random.nextFloat() * 15F);
            bb.lookPitchOffset = 0F;
            bb.decisionCooldown = 120;

            return false;
        }

        if (bb.decisionCooldown == 0 && agent.random.nextFloat() < (junction ? 0.35F : 0.05F))
        {
            float min = Math.min(agent.settings.aiIdleMin.get(), agent.settings.aiIdleMax.get());
            float max = Math.max(agent.settings.aiIdleMin.get(), agent.settings.aiIdleMax.get());
            float seconds = max <= 0F ? 1.5F + agent.random.nextFloat() * 2.5F : min + agent.random.nextFloat() * (max - min);

            pause(agent, AiBlackboard.Action.IDLE_LOOK, Math.max(10, Math.round(seconds * 20F)));
            bb.decisionCooldown = 60;

            return false;
        }

        if (ahead.isEmpty())
        {
            bb.reverse = bb.previousNode != null;
            pause(agent, AiBlackboard.Action.IDLE_LOOK, 20 + agent.random.nextInt(30));

            return false;
        }

        if (!bb.running && bb.stamina > 0.7F && agent.random.nextFloat() < 0.2F)
        {
            bb.running = true;
            bb.runTimer = 60 + agent.random.nextInt(80);
        }

        if (bb.running && bb.jumpTicks == 0 && agent.random.nextFloat() < 0.08F)
        {
            bb.jumpTicks = HOP_TICKS;
        }

        NavGrid.Node next = pick(agent, node, ahead);

        go(agent, node, next);

        return true;
    }

    static void choose(AiSimulation.Agent agent, NavGrid grid)
    {
        AiBlackboard bb = agent.bb;
        NavGrid.Node here = grid.nearest(agent.x, agent.y, agent.z);

        bb.activeAction = bb.running ? AiBlackboard.Action.RUN : AiBlackboard.Action.WALK;
        bb.lookYawOffset = 0F;
        bb.lookPitchOffset = 0F;

        if (here == null)
        {
            agent.idle = 20;

            return;
        }

        if (bb.currentNode == null || bb.currentNode == here)
        {
            bb.currentNode = here;
        }

        NavGrid.Node next;

        if (bb.reverse && bb.previousNode != null)
        {
            next = bb.previousNode;
            bb.reverse = false;
            bb.stepsTakenInDirection = 0;
        }
        else
        {
            bb.reverse = false;

            List<NavGrid.Node> ahead = neighbors(grid, here, bb.previousNode);

            if (ahead.isEmpty())
            {
                ahead = neighbors(grid, here, null);
            }

            if (ahead.isEmpty())
            {
                for (int attempt = 0; attempt < 6; attempt++)
                {
                    NavGrid.Node goal = grid.random(agent.random);
                    List<NavGrid.Node> path = goal == null || goal == here ? null : grid.path(here, goal);

                    if (path != null && path.size() > 1)
                    {
                        agent.path = path;
                        agent.next = 1;
                        agent.moving = true;
                        agent.wandering = false;
                        agent.goalX = goal.centerX();
                        agent.goalZ = goal.centerZ();
                        bb.currentGoalNode = goal;

                        return;
                    }
                }

                agent.idle = 40;

                return;
            }

            next = pick(agent, here, ahead);
        }

        if (next == bb.previousNode)
        {
            bb.previousNode = bb.currentNode;
        }

        go(agent, here, next);
    }

    private static void go(AiSimulation.Agent agent, NavGrid.Node from, NavGrid.Node to)
    {
        AiBlackboard bb = agent.bb;
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double length = Math.hypot(dx, dz);

        if (length > 1.0E-6D)
        {
            dx /= length;
            dz /= length;

            if (dx * bb.directionX + dz * bb.directionZ > 0.6D)
            {
                bb.stepsTakenInDirection += 1;
            }
            else
            {
                bb.stepsTakenInDirection = 1;
            }

            bb.directionX = dx;
            bb.directionZ = dz;
        }

        bb.currentGoalNode = to;

        if (agent.path == null || !agent.wandering)
        {
            agent.path = new ArrayList<>();
            agent.path.add(from);
            agent.next = 1;
        }

        agent.path.add(to);
        agent.moving = true;
        agent.wandering = true;
        agent.goalX = to.centerX();
        agent.goalZ = to.centerZ();
    }

    private static void pause(AiSimulation.Agent agent, AiBlackboard.Action action, int ticks)
    {
        AiBlackboard bb = agent.bb;

        agent.moving = false;
        agent.path = null;
        agent.wandering = false;
        agent.idle = ticks;
        bb.activeAction = action;
        bb.actionTimer = ticks;
        bb.running = false;
        bb.stepsTakenInDirection = 0;

        if (action == AiBlackboard.Action.IDLE_LOOK)
        {
            bb.lookYawOffset = (agent.random.nextBoolean() ? 1F : -1F) * (20F + agent.random.nextFloat() * 50F);
            bb.lookPitchOffset = (agent.random.nextFloat() * 2F - 1F) * 12F;
            bb.lookRetarget = 25 + agent.random.nextInt(30);
        }
    }

    private static List<NavGrid.Node> neighbors(NavGrid grid, NavGrid.Node node, NavGrid.Node without)
    {
        List<NavGrid.Node> out = new ArrayList<>();

        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                if (dx == 0 && dz == 0)
                {
                    continue;
                }

                NavGrid.Node next = grid.neighbor(node, dx, dz);

                if (next != null && next != without && !out.contains(next))
                {
                    out.add(next);
                }
            }
        }

        return out;
    }

    private static NavGrid.Node pick(AiSimulation.Agent agent, NavGrid.Node from, List<NavGrid.Node> ways)
    {
        AiBlackboard bb = agent.bb;
        double[] weights = new double[ways.size()];
        double total = 0D;

        for (int i = 0; i < ways.size(); i++)
        {
            NavGrid.Node way = ways.get(i);
            double dx = way.x - from.x;
            double dz = way.z - from.z;
            double length = Math.max(1.0E-6D, Math.hypot(dx, dz));
            double dot = bb.directionX == 0D && bb.directionZ == 0D ? 1D : (dx / length) * bb.directionX + (dz / length) * bb.directionZ;
            double weight = dot > 0.9D ? 3D : (dot > 0.5D ? 1.8D : (dot > -0.1D ? 0.9D : 0.15D));

            if (way.edge)
            {
                weight *= 0.6D;
            }

            weights[i] = weight * (0.7D + agent.random.nextDouble() * 0.6D);
            total += weights[i];
        }

        double roll = agent.random.nextDouble() * total;

        for (int i = 0; i < weights.length; i++)
        {
            roll -= weights[i];

            if (roll <= 0D)
            {
                return ways.get(i);
            }
        }

        return ways.get(ways.size() - 1);
    }
}
