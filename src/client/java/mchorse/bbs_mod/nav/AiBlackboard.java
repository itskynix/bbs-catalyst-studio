package mchorse.bbs_mod.nav;

public final class AiBlackboard
{
    public enum Action
    {
        WALK,
        RUN,
        IDLE_LOOK,
        HESITATE_TURN_BACK,
        JUMP
    }

    public NavGrid.Node currentGoalNode;

    public NavGrid.Node previousNode;

    public NavGrid.Node currentNode;

    public Action activeAction = Action.WALK;

    public int actionTimer;

    public float stamina = 1F;

    public float lookYawOffset;
    public float lookPitchOffset;

    public int decisionCooldown;

    public int stepsTakenInDirection;

    double directionX;
    double directionZ;

    boolean running;
    int runTimer;

    int jumpTicks;

    int lookRetarget;

    boolean reverse;
}
