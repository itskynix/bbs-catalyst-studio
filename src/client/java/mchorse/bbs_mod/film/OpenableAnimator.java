package mchorse.bbs_mod.film;

import mchorse.bbs_mod.utils.ClientCompat;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.util.Window;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

public final class OpenableAnimator
{
    private static final float PIXELS_FULL = 260F;

    private static final int SETTLE_TICKS = 6;
    private static final float GAP_DECAY = 0.6F;
    private static final float OPEN_ENOUGH = 0.45F;
    private static final double SCREEN_REACH = 88D;
    private static final float FULLY_OPEN = 0.95F;
    private static final int TAP = 6;

    private static final HandHold HOLD = new HandHold();

    private static Drag drag;
    private static Rummage rummage;
    private static int rummaged;
    private static BlockPos container;
    private static boolean screened;
    private static Held held;
    private static float grip;
    private static float time;

    record Target(mchorse.bbs_mod.film.Film film, IntSupplier tick, Runnable rebuild, Function<String, IEntity> entity) {}

    private record Held(String right, String left, Function<String, IEntity> entity)
    {
        private String tokens()
        {
            return HandHold.join(this.right, this.left);
        }
    }

    private record Rummage(Target target, Replay replay)
    {}

    record Grab(Replay replay, BlockForm form, Vec3d corner)
    {}

    private static class Drag
    {
        Target target;
        Replay replay;
        Replay twin;
        boolean twinRight;
        boolean single;
        float twinSign = 1F;
        float gap;
        float start;
        float openness;
        float threshold;
        boolean hold;
        int settle = -1;
        float from;
        float goal;
        float sign = 1F;

        private void look()
        {
            if (this.start < FULLY_OPEN && this.openness >= FULLY_OPEN)
            {
                ContainerSession.open(this.target, this.replay);
            }
        }

        private void settle(Form form, Form settings)
        {
            if (form instanceof DoorForm door)
            {
                this.threshold = door.openThreshold.get();
                this.hold = door.holdOpen.get();
            }
            else if (form instanceof OpenableForm openable)
            {
                this.threshold = openable.openThreshold.get();
                this.hold = openable.holdOpen.get();
            }
            else
            {
                this.threshold = settings.openableThreshold.get();
                this.hold = settings.holdOpenAngle.get();
            }
        }
    }

    private OpenableAnimator()
    {}

    public static void register()
    {
        MCEntity.holdSource = (entity) -> entity == MinecraftClient.getInstance().player ? HOLD : null;

        ClientTickEvents.END_CLIENT_TICK.register((mc) ->
        {
            tick();
            ContainerSession.tick(mc);
            PressSession.tick(mc);
            PushSession.tick(mc);
            hold();
            OpenableSounds.tick(mc);
        });
    }

    static HandHold liveHold()
    {
        return HOLD;
    }

    private static void hold()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Held wanted = wanted(mc);
        boolean gripping = wanted != null && (held == null || grip <= 0F || held.tokens().equals(wanted.tokens()));
        float before = grip;

        if (gripping)
        {
            held = wanted;
        }

        grip = gripping ? Math.min(1F, grip + 1F / HandHold.REACH_TICKS) : Math.max(0F, grip - 1F / HandHold.RELEASE_TICKS);
        HOLD.recorded = gripping && (!PressSession.isActive() || grip >= 1F) ? held.tokens() : "";
        HOLD.setStrain(HOLD.getStrain(1F), PushSession.isActive() ? PushSession.getStrain() : HOLD.getStrain(1F));

        if (held == null || before <= 0F && grip <= 0F)
        {
            held = null;
            grip = 0F;
            time = 0F;
            HOLD.live = false;
            HOLD.clear();

            return;
        }

        HOLD.live = true;
        set(HOLD.right, held.right, before);
        set(HOLD.left, held.left, before);

        boolean stirs = gripping && mc.currentScreen != null;
        Window window = mc.getWindow();
        double scaleX = window.getScaledWidth() / (double) Math.max(window.getWidth(), 1);
        double scaleY = window.getScaledHeight() / (double) Math.max(window.getHeight(), 1);

        HOLD.setMotion(time, time + 1F,
            stirs ? stirX(mc.mouse.getX() * scaleX - window.getScaledWidth() / 2D) : 0F,
            stirs ? stirY(mc.mouse.getY() * scaleY - window.getScaledHeight() / 2D) : 0F);
        time += 1F;
    }

    private static void set(HandHold.Grasp grasp, String target, float before)
    {
        HandHold.Grip next = new HandHold.Grip(target, target.isEmpty() ? 0F : HandHold.ease(grip));
        IEntity entity = target.isEmpty() || next.isBlock() || held.entity == null ? null : held.entity.apply(next.id());

        grasp.set(entity, next, HandHold.ease(before));
    }

    private static Held wanted(MinecraftClient mc)
    {
        if (drag != null && drag.settle < 0)
        {
            String id = drag.replay.getId();
            String twin = drag.twin == null ? drag.single ? "" : both(drag.replay) : drag.twin.getId();

            return new Held(drag.twinRight ? twin : id, drag.twinRight ? id : twin, drag.target.entity());
        }

        String pressed = PressSession.token();

        if (pressed != null)
        {
            return new Held(PressSession.isRight() ? pressed : "", PressSession.isRight() ? "" : pressed, null);
        }

        if (PushSession.isActive())
        {
            String id = HandHold.push(PushSession.heldId());

            return new Held(id, id, PushSession.heldTarget().entity());
        }

        if (ContainerSession.heldId() != null)
        {
            String id = HandHold.inside(ContainerSession.heldId());

            return new Held(id, id, ContainerSession.target().entity());
        }

        if (rummage != null)
        {
            String id = HandHold.inside(rummage.replay.getId());

            return new Held(id, id, rummage.target.entity());
        }

        BlockPos chest = container(mc);

        if (chest == null)
        {
            return null;
        }

        String id = HandHold.inside(HandHold.block(chest));

        return new Held(id, id, null);
    }

    private static String both(Replay replay)
    {
        OpenableModel.Kind kind = replay.form.get() instanceof BlockForm form ? OpenableModel.kindOf(form.blockState.get()) : null;

        return kind == OpenableModel.Kind.CHEST || kind == OpenableModel.Kind.SHULKER || kind == OpenableModel.Kind.GATE ? replay.getId() : "";
    }

    private static BlockPos container(MinecraftClient mc)
    {
        boolean open = mc.world != null && mc.currentScreen instanceof HandledScreen<?> && !(mc.currentScreen instanceof AbstractInventoryScreen<?>);

        if (open && !screened && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
        {
            container = hit.getBlockPos().toImmutable();
        }

        screened = open;

        if (!open || !BBSSettings.recordingHands.get() || container != null && !HandleFinder.isContainer(mc.world.getBlockState(container)))
        {
            container = null;
        }

        return container;
    }

    public static float stirX(double x)
    {
        return (float) Math.max(-1D, Math.min(1D, x / SCREEN_REACH));
    }

    public static float stirY(double y)
    {
        return stirX(y);
    }

    static Form settingsForm(MinecraftClient mc)
    {
        mchorse.bbs_mod.morphing.Morph morph = mc.player == null ? null : mchorse.bbs_mod.morphing.Morph.getMorph(mc.player);
        Form worn = morph == null ? null : morph.getForm();

        if (worn != null && worn.interactiveOpenables.get())
        {
            return worn;
        }

        Recorder recorder = BBSModClient.getFilms().getRecorder();

        if (recorder != null && recorder.film != null)
        {
            List<Replay> replays = recorder.film.replays.getList();
            Replay replay = recorder.exception >= 0 && recorder.exception < replays.size() ? replays.get(recorder.exception) : null;
            Form form = replay == null ? null : replay.form.get();

            if (form != null && form.interactiveOpenables.get())
            {
                return form;
            }
        }

        return null;
    }

    static Target target()
    {
        Recorder recorder = BBSModClient.getFilms().getRecorder();
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        if (recorder != null && recorder.film != null)
        {
            return new Target(recorder.film, () -> Math.max(0, recorder.tick), () ->
            {
                recorder.createEntities();
                rebuildOthers(recorder.film, recorder);
                refreshList(panel);
            }, (id) -> recorder.getEntities().get(id));
        }

        if (panel != null && panel.getData() != null && panel.isRecording())
        {
            return new Target(panel.getData(), () -> Math.max(0, panel.getCursor()), () ->
            {
                panel.getController().createEntities();
                rebuildOthers(panel.getData(), null);
                refreshList(panel);
            }, (id) -> panel.getController().getEntities().get(id));
        }

        return null;
    }

    private static void rebuildOthers(mchorse.bbs_mod.film.Film film, BaseFilmController done)
    {
        for (BaseFilmController controller : new ArrayList<>(BBSModClient.getFilms().getControllers()))
        {
            if (controller != done && controller.film == film)
            {
                controller.createEntities();
            }
        }

        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        if (done != null && panel != null && panel.getData() == film)
        {
            panel.getController().createEntities();
        }
    }

    private static void refreshList(UIFilmPanel panel)
    {
        if (panel != null && panel.replayEditor != null && panel.replayEditor.replaysList != null)
        {
            panel.replayEditor.replaysList.replays.refreshReplayList();
        }
    }

    public static boolean onUse()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (drag != null || rummage != null || ContainerSession.isActive())
        {
            return true;
        }

        if (mc.player == null || mc.world == null || mc.currentScreen != null || mc.interactionManager == null)
        {
            return false;
        }

        Form settings = settingsForm(mc);

        if (settings == null || target() == null)
        {
            return false;
        }

        Target existing = target();

        if (existing != null)
        {
            Grab grab = grab(mc, existing, (state) -> OpenableModel.kindOf(state) != null);

            if (grab != null)
            {
                if (isInside(mc, grab))
                {
                    rummage = new Rummage(existing, grab.replay);
                    rummaged = 0;
                }
                else
                {
                    drag = regrab(mc, existing, grab, settings);
                }

                return true;
            }
        }

        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
        {
            return false;
        }

        if (mc.player.shouldCancelInteraction() && (!mc.player.getMainHandStack().isEmpty() || !mc.player.getOffHandStack().isEmpty()))
        {
            return false;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);

        if (!OpenableModel.isHandOpenable(state))
        {
            return false;
        }

        Target target = target();

        if (target == null)
        {
            return false;
        }

        drag = takeOver(mc, target, pos, state, settings);

        return drag != null;
    }

    record Adopted(Replay replay, List<BlockPos> taken, boolean open) {}

    static Adopted adopt(MinecraftClient mc, mchorse.bbs_mod.film.Film film, BlockPos pos, BlockState state, float angle)
    {
        BlockPos base = pos;
        BlockState baseState = state;

        if (state.getBlock() instanceof DoorBlock && state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER)
        {
            base = pos.down();
            baseState = mc.world.getBlockState(base);

            if (!(baseState.getBlock() instanceof DoorBlock))
            {
                return null;
            }
        }

        boolean open = baseState.contains(Properties.OPEN) && baseState.get(Properties.OPEN);
        BlockPos partner = OpenableModel.partnerOffset(baseState);
        List<BlockPos> taken = new ArrayList<>();

        taken.add(base);

        if (partner != null && OpenableModel.kindOf(mc.world.getBlockState(base.add(partner))) != null)
        {
            taken.add(base.add(partner));
        }

        BlockForm form = OpenableModel.isContainer(baseState) ? new OpenableForm() : OpenableModel.kindOf(baseState) == null ? new BlockForm() : new DoorForm();

        form.blockState.set(baseState.contains(Properties.OPEN) ? baseState.with(Properties.OPEN, false) : baseState);
        form.openAngle.set(angle);
        form.collision.set(true);
        form.takenOver.set(true);

        if (form instanceof OpenableForm openable && OpenableModel.kindOf(baseState) == OpenableModel.Kind.BARREL)
        {
            openable.lidSide.set(OpenableShape.sideAwayFrom(baseState.get(Properties.FACING), base.getX() + 0.5D - mc.player.getX(), base.getZ() + 0.5D - mc.player.getZ()));
        }

        form.openablePair.set(taken.size() > 1);
        form.openness.set(open ? 1F : 0F);

        Replay replay = film.replays.addReplay();

        replay.label.set(form.getDisplayName());
        replay.form.set(form);
        replay.shadow.set(false);
        replay.enabled.set(true);
        replay.keyframes.x.insert(0, base.getX() + 0.5D);
        replay.keyframes.y.insert(0, (double) base.getY());
        replay.keyframes.z.insert(0, base.getZ() + 0.5D);

        for (BlockPos at : taken)
        {
            mc.world.setBlockState(at, Blocks.AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS);
        }

        return new Adopted(replay, taken, open);
    }

    private static Drag takeOver(MinecraftClient mc, Target target, BlockPos pos, BlockState state, Form settings)
    {
        Adopted adopted = adopt(mc, target.film(), pos, state, settings.openableAngle.get());

        if (adopted == null)
        {
            return null;
        }

        Drag next = new Drag();

        next.target = target;
        next.replay = adopted.replay();
        next.start = adopted.open() ? 1F : 0F;
        next.openness = next.start;
        next.settle(adopted.replay().form.get(), settings);

        key(next, 0, next.start);
        key(next, target.tick().getAsInt(), next.start);

        if (OpenableModel.isContainer(state))
        {
            ContainerSession.expect(adopted.taken().get(0), target, adopted.replay());
        }

        ClientNetwork.sendOpenableTakeover(adopted.taken());
        pairUp(mc, next, adopted.taken().get(0), state, settings);
        target.rebuild().run();

        return next;
    }

    static BlockPos twinOffset(BlockState state)
    {
        if (!(state.getBlock() instanceof DoorBlock))
        {
            return null;
        }

        Direction facing = state.get(DoorBlock.FACING);

        return BlockPos.ORIGIN.offset(state.get(DoorBlock.HINGE) == DoorHinge.LEFT ? facing.rotateYClockwise() : facing.rotateYCounterclockwise());
    }

    static boolean isTwin(BlockState state, BlockState other)
    {
        return state.getBlock() instanceof DoorBlock && other.getBlock() instanceof DoorBlock
            && state.get(DoorBlock.FACING) == other.get(DoorBlock.FACING)
            && state.get(DoorBlock.HINGE) != other.get(DoorBlock.HINGE);
    }

    private static boolean pairUp(MinecraftClient mc, Drag next, BlockPos pos, BlockState state, Form settings)
    {
        BlockPos offset = twinOffset(state);

        next.single = mc.player.isSneaking();

        if (offset == null || next.single)
        {
            return false;
        }

        Vector3f right = HandleFinder.right(new MCEntity(mc.player), 1F);
        BlockPos place = pos.add(offset);
        BlockState other = mc.world.getBlockState(place);
        boolean adopts = isTwin(state, other) && OpenableModel.isHandOpenable(other);

        next.twinRight = offset.getX() * right.x + offset.getZ() * right.z > 0F;

        if (!adopts)
        {
            next.twin = findTwin(next.target, place, state);

            if (next.twin != null)
            {
                IEntity entity = next.target.entity().apply(next.twin.getId());
                BlockForm form = entity != null && entity.getForm() instanceof BlockForm shown ? shown : (BlockForm) next.twin.form.get();

                next.twinSign = form.openness.get() < 0F ? -1F : 1F;
                next.gap = Math.abs(form.openness.get()) - next.start;
                key(next, next.target.tick().getAsInt(), next.start);
            }

            return false;
        }

        Adopted adopted = adopt(mc, next.target.film(), place, other, settings.openableAngle.get());

        if (adopted == null)
        {
            return false;
        }

        next.twin = adopted.replay();
        next.gap = (adopted.open() ? 1F : 0F) - next.start;
        key(next, next.twin, 0, twinOpenness(next, next.start));
        key(next, next.target.tick().getAsInt(), next.start);
        ClientNetwork.sendOpenableTakeover(adopted.taken());

        return true;
    }

    private static Replay findTwin(Target target, BlockPos place, BlockState state)
    {
        for (Replay replay : target.film().replays.getList())
        {
            if (!(replay.form.get() instanceof BlockForm form) || !replay.enabled.get() || !isTwin(state, form.blockState.get()))
            {
                continue;
            }

            Vec3d at = place(target, replay);

            if (at.squaredDistanceTo(place.getX() + 0.5D, at.y, place.getZ() + 0.5D) < 0.01D && Math.abs(at.y - place.getY()) < 0.6D)
            {
                return replay;
            }
        }

        return null;
    }

    static Vec3d place(Target target, Replay replay)
    {
        IEntity entity = target.entity().apply(replay.getId());

        return entity != null
            ? new Vec3d(entity.getX(), entity.getY(), entity.getZ())
            : new Vec3d(replay.keyframes.x.interpolateDouble(0), replay.keyframes.y.interpolateDouble(0), replay.keyframes.z.interpolateDouble(0));
    }

    private static Vec3d[] ray(MinecraftClient mc)
    {
        Vec3d eye = mc.player.getCameraPosVec(1F);

        return new Vec3d[] {eye, eye.add(mc.player.getRotationVec(1F).multiply(ClientCompat.getReach(mc)))};
    }

    static Grab grab(MinecraftClient mc, Target target, Predicate<BlockState> wanted)
    {
        Vec3d[] ray = ray(mc);
        Vec3d eye = ray[0];
        Vec3d end = ray[1];
        double blockDistance = mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK ? mc.crosshairTarget.getPos().squaredDistanceTo(eye) : Double.MAX_VALUE;
        Grab best = null;
        double bestDistance = blockDistance + 1.0E-3D;

        for (Replay replay : target.film().replays.getList())
        {
            if (!(replay.form.get() instanceof BlockForm form) || !wanted.test(form.blockState.get()) || !replay.enabled.get())
            {
                continue;
            }

            IEntity entity = target.entity().apply(replay.getId());
            Vec3d at = place(target, replay);
            Box box = new Box(at.x - 0.5D, at.y, at.z - 0.5D, at.x + 0.5D, at.y + 1D, at.z + 0.5D);
            BlockPos partner = form.openablePair.get() ? OpenableModel.partnerOffset(form.blockState.get()) : null;

            if (partner != null)
            {
                box = box.union(box.offset(partner.getX(), partner.getY(), partner.getZ()));
            }

            BlockForm visible = entity != null && entity.getForm() instanceof BlockForm shown ? shown : form;
            Vec3d corner = at.subtract(0.5D, 0D, 0.5D);
            double distance = distance(box, eye, end);

            if (isOpenContainer(visible))
            {
                distance = Math.min(distance, distance(lid(visible, corner), eye, end));
            }

            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = new Grab(replay, visible, corner);
            }
        }

        return best;
    }

    private static boolean isOpenContainer(BlockForm form)
    {
        return OpenableModel.isContainer(form.blockState.get()) && Math.abs(form.openness.get()) >= OPEN_ENOUGH;
    }

    private static Box lid(BlockForm form, Vec3d corner)
    {
        return OpenableShape.lidBox(form.blockState.get(), form.openablePair.get(), form.openness.get(), form.openAngle.get(), OpenableShape.sideOf(form)).offset(corner);
    }

    private static double distance(Box box, Vec3d eye, Vec3d end)
    {
        Optional<Vec3d> hit = box.raycast(eye, end);

        return hit.isPresent() ? hit.get().squaredDistanceTo(eye) : Double.MAX_VALUE;
    }

    private static boolean isInside(MinecraftClient mc, Grab grab)
    {
        if (!isOpenContainer(grab.form))
        {
            return false;
        }

        Vec3d[] ray = ray(mc);

        return isInside(OpenableShape.body(grab.form.blockState.get(), grab.form.openablePair.get()).offset(grab.corner), lid(grab.form, grab.corner), ray[0], ray[1]);
    }

    static boolean isInside(Box body, Box lid, Vec3d eye, Vec3d end)
    {
        return distance(body, eye, end) < distance(lid, eye, end);
    }

    private static Drag regrab(MinecraftClient mc, Target target, Grab grab, Form settings)
    {
        BlockForm form = grab.form;
        Drag next = new Drag();

        next.target = target;
        next.replay = grab.replay;
        next.sign = form.openness.get() < 0F ? -1F : 1F;
        next.start = Math.abs(form.openness.get());
        next.openness = next.start;
        next.settle(form, settings);

        key(next, target.tick().getAsInt(), next.start);

        Vec3d at = place(target, grab.replay);

        if (pairUp(mc, next, BlockPos.ofFloored(at.x, at.y + 0.01D, at.z), form.blockState.get(), settings))
        {
            target.rebuild().run();
        }

        return next;
    }

    private static float twinOpenness(Drag drag, float openness)
    {
        return Math.max(0F, Math.min(1F, openness + drag.gap)) * drag.twinSign;
    }

    private static void show(Drag drag, Replay replay, float openness)
    {
        IEntity entity = drag.target.entity().apply(replay.getId());

        if (entity != null && entity.getForm() instanceof BlockForm shown)
        {
            shown.openness.set(openness);
        }
    }

    private static void key(Drag drag, int tick, float openness)
    {
        key(drag, drag.replay, tick, openness * drag.sign);

        if (drag.twin != null)
        {
            key(drag, drag.twin, tick, twinOpenness(drag, openness));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void key(Drag drag, Replay replay, int tick, float openness)
    {
        Form form = replay.form.get();

        if (form == null)
        {
            return;
        }

        KeyframeChannel channel = replay.properties.getOrCreate(form, "openness");

        if (channel == null)
        {
            return;
        }

        int index = channel.insert(tick, openness);
        Keyframe keyframe = channel.get(index);

        if (keyframe != null)
        {
            keyframe.getInterpolation().setInterp(mchorse.bbs_mod.utils.interps.Interpolations.LINEAR);
        }

        show(drag, replay, openness);
    }

    public static boolean consumeLook(double dx, double dy)
    {
        Drag current = drag;

        if (current == null)
        {
            return false;
        }

        if (current.settle < 0)
        {
            current.openness = Math.max(0F, Math.min(1F, current.openness - (float) dy / PIXELS_FULL));

            show(current, current.replay, current.openness * current.sign);

            if (current.twin != null)
            {
                show(current, current.twin, twinOpenness(current, current.openness));
            }
        }

        return true;
    }

    private static void tick()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Drag current = drag;

        if (rummage != null && (mc.world == null || mc.player == null || mc.currentScreen != null || !mc.options.useKey.isPressed() || target() == null))
        {
            Rummage last = rummage;

            rummage = null;

            if (mc.player != null && mc.currentScreen == null && rummaged < TAP && target() != null)
            {
                ContainerSession.open(last.target, last.replay);
            }
        }

        rummaged += 1;

        if (current == null)
        {
            return;
        }

        current.gap = Math.abs(current.gap) < 0.01F ? 0F : current.gap * GAP_DECAY;

        if (mc.world == null || mc.player == null || mc.currentScreen != null && current.settle < 0)
        {
            drag = null;

            return;
        }

        int tick = current.target.tick().getAsInt();

        if (current.settle < 0)
        {
            key(current, tick, current.openness);

            if (mc.options.useKey.isPressed())
            {
                return;
            }

            current.settle = 0;
            current.from = current.openness;
            current.goal = current.hold ? current.openness : (current.openness >= current.threshold ? 1F : 0F);

            if (current.hold)
            {
                drag = null;
                current.look();

                return;
            }
        }

        current.settle += 1;

        float t = Math.min(1F, current.settle / (float) SETTLE_TICKS);
        float eased = t * t * (3F - 2F * t);

        current.openness = current.from + (current.goal - current.from) * eased;
        key(current, tick, current.openness);

        if (current.settle >= SETTLE_TICKS)
        {
            drag = null;
            current.look();
        }
    }

    public static boolean isDragging()
    {
        return drag != null;
    }
}
