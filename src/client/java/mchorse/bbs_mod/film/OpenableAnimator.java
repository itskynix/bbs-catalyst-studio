package mchorse.bbs_mod.film;

import mchorse.bbs_mod.utils.ClientCompat;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

public final class OpenableAnimator
{
    private static final float PIXELS_FULL = 260F;

    private static final int SETTLE_TICKS = 6;

    private static final HandHold HOLD = new HandHold();

    private static Drag drag;
    private static Drag held;
    private static float grip;

    record Target(mchorse.bbs_mod.film.Film film, IntSupplier tick, Runnable rebuild, java.util.function.Function<String, IEntity> entity) {}

    private static class Drag
    {
        Target target;
        Replay replay;
        float start;
        float openness;
        float threshold;
        boolean hold;
        int settle = -1;
        float from;
        float goal;
        float sign = 1F;
    }

    private OpenableAnimator()
    {}

    public static void register()
    {
        MCEntity.holdSource = (entity) -> entity == MinecraftClient.getInstance().player ? HOLD : null;

        ClientTickEvents.END_CLIENT_TICK.register((mc) ->
        {
            tick();
            hold();
        });
    }

    private static void hold()
    {
        boolean gripping = drag != null && drag.settle < 0;
        float before = grip;

        if (gripping)
        {
            held = drag;
        }

        grip = gripping ? Math.min(1F, grip + 1F / HandHold.REACH_TICKS) : Math.max(0F, grip - 1F / HandHold.RELEASE_TICKS);
        HOLD.recorded = gripping ? drag.replay.getId() : "";

        IEntity door = held == null || before <= 0F && grip <= 0F ? null : held.target.entity().apply(held.replay.getId());

        HOLD.live = door != null;

        if (door == null)
        {
            held = null;
            grip = 0F;
            HOLD.clear();

            return;
        }

        HOLD.set(door, HandHold.ease(before), HandHold.ease(grip));
    }

    private static Form settingsForm(MinecraftClient mc)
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

        if (drag != null)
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
            Drag again = regrab(mc, existing, settings);

            if (again != null)
            {
                drag = again;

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

        BlockForm form = OpenableModel.kindOf(baseState) == OpenableModel.Kind.CHEST ? new BlockForm() : new DoorForm();

        form.blockState.set(baseState.contains(Properties.OPEN) ? baseState.with(Properties.OPEN, false) : baseState);
        form.openAngle.set(angle);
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
        next.threshold = adopted.replay().form.get() instanceof DoorForm door ? door.openThreshold.get() : settings.openableThreshold.get();
        next.hold = adopted.replay().form.get() instanceof DoorForm door ? door.holdOpen.get() : settings.holdOpenAngle.get();

        key(next, 0, next.start);
        key(next, target.tick().getAsInt(), next.start);

        ClientNetwork.sendOpenableTakeover(adopted.taken());
        target.rebuild().run();

        return next;
    }

    private static Drag regrab(MinecraftClient mc, Target target, Form settings)
    {
        net.minecraft.util.math.Vec3d eye = mc.player.getCameraPosVec(1F);
        double reach = ClientCompat.getReach(mc);
        net.minecraft.util.math.Vec3d end = eye.add(mc.player.getRotationVec(1F).multiply(reach));
        double blockDistance = mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK ? mc.crosshairTarget.getPos().squaredDistanceTo(eye) : Double.MAX_VALUE;
        Replay best = null;
        BlockForm bestForm = null;
        double bestDistance = blockDistance + 1.0E-3D;

        for (Replay replay : target.film().replays.getList())
        {
            if (!(replay.form.get() instanceof BlockForm form) || OpenableModel.kindOf(form.blockState.get()) == null || !replay.enabled.get())
            {
                continue;
            }

            IEntity entity = target.entity().apply(replay.getId());
            double x = entity != null ? entity.getX() : replay.keyframes.x.interpolateDouble(0);
            double y = entity != null ? entity.getY() : replay.keyframes.y.interpolateDouble(0);
            double z = entity != null ? entity.getZ() : replay.keyframes.z.interpolateDouble(0);
            net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(x - 0.5D, y, z - 0.5D, x + 0.5D, y + 1D, z + 0.5D);
            BlockPos partner = form.openablePair.get() ? OpenableModel.partnerOffset(form.blockState.get()) : null;

            if (partner != null)
            {
                box = box.union(box.offset(partner.getX(), partner.getY(), partner.getZ()));
            }

            java.util.Optional<net.minecraft.util.math.Vec3d> hit = box.raycast(eye, end);

            if (hit.isPresent() && hit.get().squaredDistanceTo(eye) < bestDistance)
            {
                best = replay;
                bestForm = entity != null && entity.getForm() instanceof BlockForm shown ? shown : form;
                bestDistance = hit.get().squaredDistanceTo(eye);
            }
        }

        if (best == null)
        {
            return null;
        }

        Drag next = new Drag();

        next.target = target;
        next.replay = best;
        next.sign = bestForm.openness.get() < 0F ? -1F : 1F;
        next.start = Math.abs(bestForm.openness.get());
        next.openness = next.start;
        next.threshold = bestForm instanceof DoorForm door ? door.openThreshold.get() : settings.openableThreshold.get();
        next.hold = bestForm instanceof DoorForm door ? door.holdOpen.get() : settings.holdOpenAngle.get();

        key(next, target.tick().getAsInt(), next.start);

        return next;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void key(Drag drag, int tick, float openness)
    {
        Form form = drag.replay.form.get();

        if (form == null)
        {
            return;
        }

        KeyframeChannel channel = drag.replay.properties.getOrCreate(form, "openness");

        if (channel == null)
        {
            return;
        }

        int index = channel.insert(tick, openness * drag.sign);
        Keyframe keyframe = channel.get(index);

        if (keyframe != null)
        {
            keyframe.getInterpolation().setInterp(mchorse.bbs_mod.utils.interps.Interpolations.LINEAR);
        }

        IEntity entity = drag.target.entity().apply(drag.replay.getId());

        if (entity != null && entity.getForm() instanceof BlockForm shown)
        {
            shown.openness.set(openness * drag.sign);
        }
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

            IEntity entity = current.target.entity().apply(current.replay.getId());

            if (entity != null && entity.getForm() instanceof BlockForm shown)
            {
                shown.openness.set(current.openness * current.sign);
            }
        }

        return true;
    }

    private static void tick()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Drag current = drag;

        if (current == null)
        {
            return;
        }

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
        }
    }

    public static boolean isDragging()
    {
        return drag != null;
    }
}
