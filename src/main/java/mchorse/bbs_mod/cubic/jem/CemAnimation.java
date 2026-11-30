package mchorse.bbs_mod.cubic.jem;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.math.IExpression;
import mchorse.bbs_mod.math.Variable;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CemAnimation
{
    private static final float Y_OFFSET = 24F;

    private static final int SPAWN_SETTLED = 100;

    private static final int WARM_UP_TICKS = 40;

    private static final int WARM_UP_STEP = 2;

    private static final int TOP = 0;
    private static final int SUB1 = 1;
    private static final int SUBN = 2;

    public final CemParser parser;

    public String jem = "";

    private final List<Statement> statements = new ArrayList<>();
    private final List<Binding> bindings = new ArrayList<>();

    private final Map<ModelGroup, Binding> byGroup = new HashMap<>();
    private List<ModelGroup> roots = Collections.emptyList();

    private final List<Variable> entityVariables = new ArrayList<>();

    private final Set<ModelGroup> parts = new HashSet<>();

    private final Set<ModelGroup> parentRelative = new HashSet<>();

    private final Set<ModelGroup> shells = new HashSet<>();

    public CemAnimation()
    {
        this.parser = new CemParser();

        this.parser.setValue("health", IEntity.FULL_HEALTH);
        this.parser.setValue("max_health", IEntity.FULL_HEALTH);
    }

    public void markPart(ModelGroup group)
    {
        this.parts.add(group);
    }

    public void markParentRelative(ModelGroup group)
    {
        this.parentRelative.add(group);
    }

    public void markShell(ModelGroup group)
    {
        this.shells.add(group);
    }

    public boolean isEmpty()
    {
        return this.statements.isEmpty();
    }

    public boolean mentions(String bone)
    {
        String prefix = bone + ".";

        for (Statement statement : this.statements)
        {
            if (statement.target.getName().startsWith(prefix))
            {
                return true;
            }
        }

        return false;
    }

    public void addStatement(String target, String expression)
    {
        this.statements.add(new Statement(this.parser.getOrCreateVariable(target), this.parser.parseExpression(expression)));
    }

    public void setup(Model model)
    {
        this.bindings.clear();
        this.byGroup.clear();
        this.roots = model.topGroups;

        for (ModelGroup group : model.getAllGroups())
        {
            Binding binding = new Binding(group, kind(group));

            this.bindings.add(binding);
            this.byGroup.put(group, binding);
        }

        this.entityVariables.clear();

        for (Variable variable : this.parser.variables.values())
        {
            if (isEntityVariable(variable.getName()))
            {
                this.entityVariables.add(variable);
            }
        }

        this.entityVariables.sort(Comparator.comparing(Variable::getName));
    }

    private static boolean isEntityVariable(String name)
    {
        return name.startsWith("var.") || name.startsWith("varb.");
    }

    private int kind(ModelGroup group)
    {
        if (this.parts.contains(group))
        {
            return this.parentRelative.contains(group) ? SUBN : TOP;
        }

        return this.parts.contains(group.parent) ? SUB1 : SUBN;
    }

    public CemState createState()
    {
        return new CemState(new CemVariables());
    }

    public void apply(CemState state, IEntity target, float transition)
    {
        this.apply(state, target, transition, target == null, null);
    }

    public void apply(CemState state, IEntity target, float transition, boolean inGui, CemStatus status)
    {
        this.apply(state, target, transition, inGui, status, null);
    }

    public void apply(CemState state, IEntity target, float transition, boolean inGui, CemStatus status, CemVanillaSeed seed)
    {
        if (this.statements.isEmpty())
        {
            return;
        }

        double frameTime = state.advance(target == null ? Double.NaN : target.getAge() + transition);

        state.load(this.entityVariables);

        if (!state.warmed)
        {
            state.warmed = true;

            if (target != null && target.isStandIn())
            {
                for (int ticksAgo = WARM_UP_TICKS; ticksAgo > 0; ticksAgo -= WARM_UP_STEP)
                {
                    this.evaluate(state, target, transition, inGui, status, seed, WARM_UP_STEP / 20D, -ticksAgo);
                }
            }
        }

        this.evaluate(state, target, transition, inGui, status, seed, frameTime, 0);

        state.store(this.entityVariables);
    }

    private void evaluate(CemState state, IEntity target, float transition, boolean inGui, CemStatus status, CemVanillaSeed seed, double frameTime, int ticksAgo)
    {
        this.parser.setValue("frame_time", frameTime);

        this.parser.setValue("frame_counter", state.frameCounter + ticksAgo);

        this.parser.setValue("is_in_gui", inGui ? 1 : 0);

        if (target != null)
        {
            this.setParameters(target, transition, status, ticksAgo);
        }

        for (Binding binding : this.bindings)
        {
            binding.reset(seed);
        }

        for (Statement statement : this.statements)
        {
            statement.target.set(statement.expression.get().doubleValue());
        }

        for (Binding binding : this.bindings)
        {
            binding.writeback();
        }

        for (ModelGroup root : this.roots)
        {
            this.show(root, true);
        }
    }

    private void show(ModelGroup group, boolean parentShown)
    {
        Binding binding = this.byGroup.get(group);
        boolean shown = parentShown && (binding == null || binding.visible.doubleValue() != 0);

        group.visible = shown && (binding == null || binding.visibleBoxes.doubleValue() != 0);

        for (ModelGroup child : group.children)
        {
            this.show(child, shown);
        }
    }

    private void setParameters(IEntity target, float transition, CemStatus status, int ticksAgo)
    {
        float headYaw = Lerps.lerp(target.getPrevHeadYaw(), target.getHeadYaw(), transition);
        float bodyYaw = Lerps.lerp(target.getPrevBodyYaw(), target.getBodyYaw(), transition);
        float pitch = Lerps.lerp(target.getPrevPitch(), target.getPitch(), transition);
        float yaw = Lerps.lerp(target.getPrevYaw(), target.getYaw(), transition);
        double age = target.getAge() + transition + ticksAgo + (target.isStandIn() ? SPAWN_SETTLED : 0);

        boolean child = target.isChild() || CemNames.baby(this.jem);

        this.parser.setValue("limb_swing", target.getLimbPos(transition) * (child ? 3F : 1F));
        this.parser.setValue("limb_speed", target.getLimbSpeed(transition));
        this.parser.setValue("age", age);
        this.parser.setValue("time", age);
        this.parser.setValue("head_yaw", headYaw - bodyYaw);
        this.parser.setValue("head_pitch", pitch);
        this.parser.setValue("swing_progress", target.getHandSwingProgress(transition));

        double x = Lerps.lerp(target.getPrevX(), target.getX(), transition);
        double y = Lerps.lerp(target.getPrevY(), target.getY(), transition);
        double z = Lerps.lerp(target.getPrevZ(), target.getZ(), transition);

        this.parser.setValue("pos_x", x);
        this.parser.setValue("pos_y", y);
        this.parser.setValue("pos_z", z);

        this.parser.setValue("rot_x", Math.toRadians(pitch));
        this.parser.setValue("rot_y", Math.toRadians(yaw));

        int hurtTime = target.getHurtTimer();
        int deathTime = target.getDeathTime();

        this.parser.setValue("id", target.getId());
        this.parser.setValue("hurt_time", hurtTime);
        this.parser.setValue("is_hurt", hurtTime > 0 ? 1 : 0);
        this.parser.setValue("death_time", deathTime);
        this.parser.setValue("is_alive", deathTime == 0 ? 1 : 0);

        this.parser.setValue("is_sneaking", target.isSneaking() ? 1 : 0);
        this.parser.setValue("is_sprinting", target.isSprinting() ? 1 : 0);
        this.parser.setValue("is_on_ground", target.isOnGround() ? 1 : 0);
        this.parser.setValue("is_in_water", target.isTouchingWater() ? 1 : 0);
        this.parser.setValue("is_swimming", target.isSwimming() ? 1 : 0);
        this.parser.setValue("is_gliding", target.isFallFlying() ? 1 : 0);
        this.parser.setValue("is_riding", target.isRiding() ? 1 : 0);
        this.parser.setValue("is_ridden", target.isRidden() ? 1 : 0);
        this.parser.setValue("is_child", child ? 1 : 0);

        this.parser.setValue("health", target.getHealth() * (status == null ? 1F : status.health));
        this.parser.setValue("max_health", target.getMaxHealth());
        this.parser.setValue("is_burning", flag(target.isBurning(), status != null && status.burning));
        this.parser.setValue("is_in_lava", flag(target.isInLava(), status != null && status.inLava));
        this.parser.setValue("is_climbing", flag(target.isClimbing(), status != null && status.climbing));
        this.parser.setValue("is_crawling", flag(target.isCrawling(), status != null && status.crawling));
        this.parser.setValue("is_sitting", flag(target.isSitting(), status != null && status.sitting));
        this.parser.setValue("is_tamed", flag(target.isTamed(), status != null && status.tamed));
        this.parser.setValue("is_aggressive", flag(target.isAggressive(), status != null && status.aggressive));
        this.parser.setValue("is_on_shoulder", flag(target.isOnShoulder(), status != null && status.onShoulder));

        this.setHands(target);

        this.parser.setValue("rule_index", 0);

        World world = target.getWorld();
        PlayerEntity player = world == null ? null : world.getClosestPlayer(x, y, z, -1D, false);

        if (player != null)
        {
            Vec3d position = player.getLerpedPos(transition);

            this.parser.setValue("player_pos_x", position.x);
            this.parser.setValue("player_pos_y", position.y);
            this.parser.setValue("player_pos_z", position.z);
            this.parser.setValue("player_rot_x", Math.toRadians(player.getPitch(transition)));
            this.parser.setValue("player_rot_y", Math.toRadians(player.getYaw(transition)));
        }
        else
        {
            this.parser.setValue("player_pos_x", x);
            this.parser.setValue("player_pos_y", y);
            this.parser.setValue("player_pos_z", z);
            this.parser.setValue("player_rot_x", Math.toRadians(pitch));
            this.parser.setValue("player_rot_y", Math.toRadians(yaw));
        }
    }

    private void setHands(IEntity target)
    {
        boolean right = target.isRightHanded();
        boolean swingingMain = target.isSwinging() && !target.isSwingingOffHand();
        boolean swingingOff = target.isSwinging() && target.isSwingingOffHand();

        this.parser.setValue("is_right_handed", right ? 1 : 0);
        this.parser.setValue("is_using_item", target.isUsingItem() ? 1 : 0);
        this.parser.setValue("is_blocking", target.isBlocking() ? 1 : 0);
        this.parser.setValue("is_swinging_right_arm", arm(right, swingingMain, swingingOff));
        this.parser.setValue("is_swinging_left_arm", arm(!right, swingingMain, swingingOff));

        boolean main = held(target, EquipmentSlot.MAINHAND);
        boolean off = held(target, EquipmentSlot.OFFHAND);

        this.parser.setValue("is_holding_item_right", arm(right, main, off));
        this.parser.setValue("is_holding_item_left", arm(!right, main, off));

        this.parser.setValue("move_forward", target.getForwardSpeed());
        this.parser.setValue("move_strafing", target.getSidewaysSpeed());
    }

    private static int arm(boolean isMainArm, boolean mainHand, boolean offHand)
    {
        return (isMainArm ? mainHand : offHand) ? 1 : 0;
    }

    private static boolean held(IEntity target, EquipmentSlot slot)
    {
        ItemStack stack = target.getEquipmentStack(slot);

        return stack != null && !stack.isEmpty();
    }

    private static int flag(boolean entity, boolean form)
    {
        return entity || form ? 1 : 0;
    }

    private record Statement(Variable target, IExpression expression)
    {}

    private class Binding
    {
        private final ModelGroup group;
        private final int kind;

        private final boolean empty;

        private final Variable tx, ty, tz;
        private final Variable rx, ry, rz;
        private final Variable sx, sy, sz;
        private final Variable visible, visibleBoxes;

        public Binding(ModelGroup group, int kind)
        {
            this.group = group;
            this.kind = kind;
            this.empty = CemAnimation.this.shells.contains(group);

            CemParser p = CemAnimation.this.parser;
            String id = group.id;

            this.tx = p.getOrCreateVariable(id + ".tx");
            this.ty = p.getOrCreateVariable(id + ".ty");
            this.tz = p.getOrCreateVariable(id + ".tz");
            this.rx = p.getOrCreateVariable(id + ".rx");
            this.ry = p.getOrCreateVariable(id + ".ry");
            this.rz = p.getOrCreateVariable(id + ".rz");
            this.sx = p.getOrCreateVariable(id + ".sx");
            this.sy = p.getOrCreateVariable(id + ".sy");
            this.sz = p.getOrCreateVariable(id + ".sz");
            this.visible = p.getOrCreateVariable(id + ".visible");
            this.visibleBoxes = p.getOrCreateVariable(id + ".visible_boxes");
        }

        public void reset(CemVanillaSeed seed)
        {
            CemVanillaSeed.Part part = seed == null ? null : seed.get(this.group.id);

            if (part != null)
            {
                this.seed(part);

                return;
            }

            Transform current = this.group.current;

            this.resetPosition();

            this.rx.set(-Math.toRadians(current.rotate.x));
            this.ry.set(-Math.toRadians(current.rotate.y));
            this.rz.set(Math.toRadians(current.rotate.z));

            this.sx.set(current.scale.x);
            this.sy.set(current.scale.y);
            this.sz.set(current.scale.z);

            this.visible.set(1);
            this.visibleBoxes.set(1);
        }

        private void seed(CemVanillaSeed.Part part)
        {
            boolean local = this.kind == SUBN;

            this.tx.set(local ? part.tx : part.ax);
            this.ty.set(local ? part.ty : part.ay);
            this.tz.set(local ? part.tz : part.az);

            this.rx.set(part.rx);
            this.ry.set(part.ry);
            this.rz.set(part.rz);

            this.sx.set(part.sx);
            this.sy.set(part.sy);
            this.sz.set(part.sz);

            this.visible.set(part.visible ? 1 : 0);
            this.visibleBoxes.set(1);
        }

        private void resetPosition()
        {
            Vector3f translate = this.group.current.translate;
            Vector3f pivot = this.group.initial.translate;

            float x = 2F * pivot.x - translate.x;

            switch (this.kind)
            {
                case SUB1 ->
                {
                    this.tx.set(-x);
                    this.ty.set(-translate.y);
                    this.tz.set(translate.z);
                }
                case SUBN ->
                {
                    Vector3f parent = this.group.parent.initial.translate;

                    this.tx.set(parent.x - x);
                    this.ty.set(parent.y - translate.y);
                    this.tz.set(translate.z - parent.z);
                }
                default ->
                {
                    this.tx.set(-x);
                    this.ty.set(Y_OFFSET - translate.y);
                    this.tz.set(translate.z);
                }
            }
        }

        public void writeback()
        {
            Transform current = this.group.current;
            Vector3f pivot = this.group.initial.translate;
            float x, y, z;

            switch (this.kind)
            {
                case SUB1 ->
                {
                    x = safe(-this.tx.doubleValue());
                    y = safe(-this.ty.doubleValue());
                    z = safe(this.tz.doubleValue());
                }
                case SUBN ->
                {
                    Vector3f parent = this.group.parent.initial.translate;

                    x = safe(parent.x - this.tx.doubleValue());
                    y = safe(parent.y - this.ty.doubleValue());
                    z = safe(parent.z + this.tz.doubleValue());
                }
                default ->
                {
                    x = safe(-this.tx.doubleValue());
                    y = safe(Y_OFFSET - this.ty.doubleValue());
                    z = safe(this.tz.doubleValue());
                }
            }

            current.translate.set(2F * pivot.x - x, y, z);

            current.rotate.set(
                safe(-Math.toDegrees(this.rx.doubleValue())),
                safe(-Math.toDegrees(this.ry.doubleValue())),
                safe(Math.toDegrees(this.rz.doubleValue()))
            );

            current.scale.set(
                safeScale(this.sx.doubleValue()),
                safeScale(this.sy.doubleValue()),
                safeScale(this.sz.doubleValue())
            );
        }

        private float safe(double value)
        {
            return Double.isFinite(value) ? (float) value : 0F;
        }

        private float safeScale(double value)
        {
            return Double.isFinite(value) ? (float) value : 1F;
        }
    }
}
