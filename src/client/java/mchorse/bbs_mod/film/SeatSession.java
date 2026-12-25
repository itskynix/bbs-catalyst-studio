package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.WorldFreeCam;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.RestChannel;
import mchorse.bbs_mod.forms.entities.RestPose;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.MathUtils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector2d;
import org.joml.Vector3f;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SeatSession
{
    public static KeyBinding key;

    private static final int HOLD_TICKS = 6;
    private static final int SIT_TICKS = 18;
    private static final int LIE_TICKS = 28;
    private static final int STAND_TICKS = 14;
    private static final int STYLE_TICKS = 14;
    private static final float TICKS_PER_BLOCK = 5F;
    private static final float DELAY = 0.3F;
    private static final float NECK = 60F;
    private static final float TURN_PULL = 0.35F;
    private static final float TURN_EASE = 0.5F;
    private static final float LEGS_EASE = 0.2F;
    private static final float SAME_YAW = 5F;
    private static final double LEGS_REACH = 0.434D;
    private static final float LYING_PITCH = -75F;
    private static final double HEIGHT_STEP = 0.0625D;
    private static final double MAX_HEIGHT = 1D;
    private static final double EXIT = 0.9D;
    private static final double NEAR_START = 1.8D;
    private static final double TELEPORT = 8D;
    private static final double STANDING_HIPS = 0.703125D;

    private static final String HEIGHTS_FILE = "rest_heights.json";
    private static final Style[] SIT_STYLES =
    {
        new Style("bbs.rest.style.normal", "", 0F, 0F, 5F),
        new Style("bbs.rest.style.forward", "", 1F, 0F, 5F),
        new Style("bbs.rest.style.back", "", -1F, 0F, 5F),
        new Style("bbs.rest.style.crossed", "", 0F, -1F, 5F),
        style(Emote.LEG_OVER, -0.25F, 0F, 5F),
        style(Emote.KNEES_HUGGED, 0.5F, 0F, 15F),
        style(Emote.ELBOWS_ON_KNEES, 0.8F, 0F, 38F),
        style(Emote.ONE_KNEE, 0.1F, 0F, 5F),
        style(Emote.ARMS_SPREAD, -0.75F, 0F, 0F)
    };
    private static final Style[] LIE_STYLES =
    {
        style(Emote.HAND_ON_CHEST, 0F, 0F, LYING_PITCH),
        new Style("bbs.rest.style.on_back", "", 0F, 0F, LYING_PITCH),
        new Style("bbs.rest.style.right_side", "", 0F, 1F, 0F),
        new Style("bbs.rest.style.left_side", "", 0F, -1F, 0F),
        style(Emote.HANDS_BEHIND_HEAD, 0F, 0F, LYING_PITCH),
        style(Emote.FACE_DOWN, 0F, 2F, 0F),
        style(Emote.FETAL, 0F, 1F, 0F),
        style(Emote.STARFISH, 0F, 0F, LYING_PITCH)
    };

    private static final RestPose pose = new RestPose();

    private static SeatSession session;
    private static volatile UUID resting;
    private static Map<String, Double> heights;

    private static int held;
    private static boolean headTurned;
    private static float headYaw;
    private static float headPitch;

    private final ClientPlayerEntity player;
    private final World world;
    private final SeatFinder.Spot spot;
    private final Vec3d start;

    private Move move;
    private Vec3d position;
    private float bodyYaw;
    private float sitYaw;
    private float turnSpeed;
    private float legs;
    private double height;
    private int sitStyle;
    private int lieStyle;
    private boolean lying;
    private boolean leaving;
    private boolean lieNext;
    private boolean released;
    private boolean heightChanged;

    private static Style style(Emote emote, float lean, float bend, float pitch)
    {
        return new Style("bbs.emote." + emote.id, emote.id, lean, bend, pitch);
    }

    public static void init()
    {
        pose.live = true;
        MCEntity.restSource = (entity) -> session != null && entity == session.player ? pose : null;

        WorldRenderEvents.START.register((context) -> frame());
        ClientTickEvents.START_CLIENT_TICK.register((mc) ->
        {
            if (session != null && mc.player == session.player)
            {
                mc.player.setVelocity(Vec3d.ZERO);
            }
        });
    }

    public static boolean isActive()
    {
        return session != null;
    }

    public static boolean isResting(Entity entity)
    {
        UUID uuid = resting;

        return uuid != null && entity != null && uuid.equals(entity.getUuid());
    }

    public static boolean isSitting(Entity entity)
    {
        return session != null && entity == session.player && pose.get(RestChannel.SITTING) > 0.5F && pose.get(RestChannel.LYING) < 0.5F;
    }

    public static boolean holdsBody(Entity entity)
    {
        SeatSession current = session;

        return current != null && entity == current.player;
    }

    public static float getViewRoll(float tickDelta)
    {
        SeatSession current = session;
        MinecraftClient mc = MinecraftClient.getInstance();

        return current != null && mc.getCameraEntity() == current.player && seesThroughEyes(mc) ? pose.getViewRoll(tickDelta) : 0F;
    }

    public static Vector2d turnLook(double x, double y)
    {
        double roll = Math.toRadians(getViewRoll(1F));
        double cos = Math.cos(roll);
        double sin = Math.sin(roll);

        return new Vector2d(x * cos - y * sin, x * sin + y * cos);
    }

    private static boolean seesThroughEyes(MinecraftClient mc)
    {
        if (WorldFreeCam.isActive())
        {
            return false;
        }

        if (BBSModClient.getCameraController().getCurrent() == null)
        {
            return mc.options.getPerspective().isFirstPerson();
        }

        return UIScreen.getCurrentMenu() instanceof UIDashboard dashboard
            && dashboard.getPanels().panel instanceof UIFilmPanel panel
            && panel.getController().isControlling()
            && panel.getController().getPovMode() == UIFilmController.CAMERA_MODE_FIRST_PERSON;
    }

    public static float getHeadYaw(Entity entity, float yaw)
    {
        return holdsBody(entity) && headTurned ? headYaw : yaw;
    }

    public static float getHeadPitch(Entity entity, float pitch)
    {
        return holdsBody(entity) && headTurned ? headPitch : pitch;
    }

    private static void turnHead(ClientPlayerEntity player, float lying, float side, float tickDelta)
    {
        headTurned = lying > 0F;

        if (!headTurned)
        {
            return;
        }

        float yaw = MathHelper.wrapDegrees(MathHelper.lerpAngleDegrees(tickDelta, player.prevHeadYaw, player.getHeadYaw()) - bodyYaw(player, tickDelta));
        float pitch = MathHelper.lerp(tickDelta, player.prevPitch, player.getPitch());
        Vector3f front = new Vector3f(0F, 0F, -1F);
        Vector3f look = new Quaternionf().rotateY(-MathUtils.toRad(yaw)).rotateX(-MathUtils.toRad(pitch)).transform(new Vector3f(front));

        RestPose.bodyRotation(lying, side).invert().transform(look);
        RestPose.headTurn(front, look, RestPose.stiffness(lying, side)).transform(front);

        headYaw = MathHelper.lerp(lying, yaw, MathUtils.toDeg((float) Math.atan2(front.x, -front.z)));
        headPitch = MathHelper.lerp(lying, pitch, -MathUtils.toDeg((float) Math.asin(MathUtils.clamp(front.y, -1F, 1F))));
    }

    public static float getEyeHeight(Entity entity)
    {
        SeatSession current = session;

        return current != null && entity == current.player ? pose.getEyes(1F, 0F).y : -1F;
    }

    public static Vec3d getCameraOffset(Entity entity, boolean thirdPerson, float tickDelta)
    {
        SeatSession current = session;

        if (current == null || thirdPerson || entity != current.player)
        {
            return null;
        }

        Vector3f eyes = pose.getEyes(tickDelta, bodyYaw(current.player, tickDelta));

        return new Vec3d(eyes.x, 0D, eyes.z);
    }

    public static void transformBody(Entity entity, MatrixStack matrices, float tickDelta)
    {
        SeatSession current = session;

        if (current == null || entity != current.player)
        {
            return;
        }

        if (!pose.isActive())
        {
            headTurned = false;

            return;
        }

        float sitting = pose.get(RestChannel.SITTING, tickDelta);
        float lying = pose.get(RestChannel.LYING, tickDelta);
        float side = pose.get(RestChannel.SIDE, tickDelta);
        turnHead(current.player, lying, side, tickDelta);

        float facing = MathUtils.PI - MathUtils.toRad(bodyYaw(current.player, tickDelta));

        matrices.translate(0D, RestPose.hipHeight((float) STANDING_HIPS, RestPose.weight(sitting, lying), lying, side), 0D);
        matrices.multiply(RestPose.bodyRotation(lying, side).rotateLocalY(facing).rotateY(-facing));
        matrices.translate(0D, -STANDING_HIPS, 0D);
    }

    public static boolean onScroll(double vertical)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (vertical == 0D || !canUseKeys(mc))
        {
            return false;
        }

        if (EmoteMenu.isOpen())
        {
            EmoteMenu.scroll(-(int) Math.signum(vertical));

            return true;
        }

        if (session != null && !session.leaving && WorldFreeCam.down(mc.options.sneakKey))
        {
            session.raise(Math.signum(vertical) * HEIGHT_STEP);

            return true;
        }

        return false;
    }

    public static void tick(MinecraftClient mc)
    {
        ClientPlayerEntity player = mc.player;

        while (key != null && key.wasPressed())
        {}

        if (session != null && (player != session.player || mc.world != session.world || player.isDead() || VehicleRide.isActive()
            || player.getPos().distanceTo(session.position) > TELEPORT))
        {
            stop();
        }

        if (player == null || mc.world == null)
        {
            held = 0;
            EmoteMenu.close();

            return;
        }

        updateKey(mc, player);

        if (session != null)
        {
            session.update(mc);
        }
    }

    private static void updateKey(MinecraftClient mc, ClientPlayerEntity player)
    {
        boolean down = key != null && canUseKeys(mc) && WorldFreeCam.down(key);

        if (down)
        {
            held += 1;

            if (held == HOLD_TICKS && !player.isSpectator() && !player.isDead() && !WorldFreeCam.isActive() && (session == null || !session.leaving))
            {
                EmoteMenu.open(sections());
            }

            return;
        }

        if (held > 0 && canUseKeys(mc))
        {
            if (EmoteMenu.isOpen())
            {
                choose(mc, player);
            }
            else if (held < HOLD_TICKS)
            {
                tap(mc, player);
            }
        }

        held = 0;
        EmoteMenu.close();
    }

    private static List<EmoteMenu.Section> sections()
    {
        boolean lying = session != null && (session.lying || session.lieNext);

        return List.of(
            gestures(EmoteMenu.Kind.GESTURE, "bbs.emote.menu.gestures"),
            gestures(EmoteMenu.Kind.TALK, "bbs.emote.menu.talk"),
            new EmoteMenu.Section(EmoteMenu.Kind.LIE, "bbs.emote.menu.lie", Arrays.stream(LIE_STYLES).map(Style::title).toList(), lying ? session.lieStyle : -1),
            new EmoteMenu.Section(EmoteMenu.Kind.SIT, "bbs.emote.menu.sit", Arrays.stream(SIT_STYLES).map(Style::title).toList(), session == null || lying ? -1 : session.sitStyle),
            gestures(EmoteMenu.Kind.FEELING, "bbs.emote.menu.feelings")
        );
    }

    private static EmoteMenu.Section gestures(EmoteMenu.Kind kind, String title)
    {
        List<Emote> emotes = Emote.menu(kind.group);

        return new EmoteMenu.Section(kind, title, emotes.stream().map((emote) -> "bbs.emote." + emote.id).toList(), emotes.indexOf(Emote.get(EmoteSession.getGesture())));
    }

    private static void choose(MinecraftClient mc, ClientPlayerEntity player)
    {
        EmoteMenu.Choice choice = EmoteMenu.choice();

        if (choice == null)
        {
            return;
        }

        int item = choice.item();

        if (choice.section().group != null)
        {
            if (item < 0)
            {
                EmoteSession.play("");
            }
            else
            {
                EmoteSession.toggle(Emote.menu(choice.section().group).get(item));
            }
        }
        else if (choice.section() == EmoteMenu.Kind.SIT)
        {
            if (session == null)
            {
                begin(mc, player, Math.max(item, 0));
            }
            else
            {
                session.sit(Math.max(item, 0));
            }
        }
        else
        {
            if (session == null)
            {
                begin(mc, player, 0);
            }

            if (session != null)
            {
                session.lie(Math.max(item, 0));
            }
        }
    }

    private static void tap(MinecraftClient mc, ClientPlayerEntity player)
    {
        if (session == null)
        {
            begin(mc, player, 0);
        }
        else if (!session.leaving)
        {
            session.toggle();
        }
    }

    private static void begin(MinecraftClient mc, ClientPlayerEntity player, int style)
    {
        if (!canRest(player))
        {
            return;
        }

        SeatFinder.Spot spot = SeatFinder.find(mc, player);

        if (spot == null)
        {
            message("bbs.rest.no_place");

            return;
        }

        pose.copy(new RestPose());
        player.getAbilities().flying = false;
        session = new SeatSession(player, spot, style);
        resting = player.getUuid();

        message(spot.lie == null ? "bbs.rest.seated" : "bbs.rest.seated_lie", key.getBoundKeyLocalizedText().getString());
    }

    private static boolean canRest(ClientPlayerEntity player)
    {
        return !player.isSpectator() && !player.isDead() && !player.hasVehicle() && !player.isFallFlying() && !VehicleRide.isActive() && !ClimbSession.isActive() && !WorldFreeCam.isActive();
    }

    private static boolean canUseKeys(MinecraftClient mc)
    {
        if (mc.currentScreen == null)
        {
            return true;
        }

        return UIScreen.getCurrentMenu() instanceof UIDashboard dashboard
            && dashboard.getPanels().panel instanceof UIFilmPanel panel
            && panel.getController().canControl();
    }

    private static void stop()
    {
        SeatSession current = session;

        if (current == null)
        {
            return;
        }

        session = null;
        resting = null;
        EmoteSession.style("");
        current.player.setNoGravity(false);
        pose.copy(new RestPose());

        if (current.heightChanged)
        {
            getHeights().put(current.spot.id, current.height);
            writeHeights();
        }
    }

    private static void frame()
    {
        SeatSession current = session;
        MinecraftClient mc = MinecraftClient.getInstance();

        if (current == null || mc.player != current.player || mc.isPaused())
        {
            return;
        }

        if (current.move != null)
        {
            current.move.turn(current.player, mc./*$ gtd*/getTickDelta()/**/);
        }
    }

    private static void turnView(ClientPlayerEntity player, float yaw, float pitch)
    {
        player.setYaw(player.getYaw() + yaw);
        player.prevYaw += yaw;
        player.setHeadYaw(player.getHeadYaw() + yaw);
        player.prevHeadYaw += yaw;

        float before = player.getPitch();

        player.setPitch(MathUtils.clamp(before + pitch, -90F, 90F));
        player.prevPitch += player.getPitch() - before;
    }

    private static float bodyYaw(ClientPlayerEntity player, float tickDelta)
    {
        return MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
    }

    private static Map<String, Double> getHeights()
    {
        if (heights != null)
        {
            return heights;
        }

        heights = new HashMap<>();

        File file = BBSMod.getSettingsPath(HEIGHTS_FILE);

        if (!file.exists())
        {
            return heights;
        }

        try
        {
            BaseType data = DataToString.read(file);

            if (data instanceof MapType map)
            {
                for (String id : map.keys())
                {
                    heights.put(id, map.getDouble(id));
                }
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return heights;
    }

    private static void writeHeights()
    {
        MapType map = new MapType();

        for (Map.Entry<String, Double> entry : getHeights().entrySet())
        {
            map.putDouble(entry.getKey(), entry.getValue());
        }

        DataToString.writeSilently(BBSMod.getSettingsPath(HEIGHTS_FILE), map, true);
    }

    private static void message(String key, Object... args)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.inGameHud != null)
        {
            mc.inGameHud.setOverlayMessage(Text.literal(L10n.lang(key).format(args).get()), false);
        }
    }

    public static void renderHud(Batcher2D batcher)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!mc.options.hudHidden && mc.currentScreen == null)
        {
            EmoteMenu.render(batcher, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
        }
    }

    private SeatSession(ClientPlayerEntity player, SeatFinder.Spot spot, int style)
    {
        this.player = player;
        this.world = player.getWorld();
        this.spot = spot;
        this.start = player.getPos();
        this.position = this.start;
        this.bodyYaw = player.bodyYaw;
        this.sitYaw = spot.sitYaw;
        this.legs = spot.legs;
        this.sitStyle = style;
        this.height = spot.id.isEmpty() ? 0D : getHeights().getOrDefault(spot.id, 0D);

        double distance = Math.hypot(spot.sit.x - this.start.x, spot.sit.z - this.start.z);

        pose.set(RestChannel.LEAN, this.lean());
        pose.set(RestChannel.LEGS, this.legs());
        pose.snap();
        this.go(this.seat(), spot.sitYaw, this.values(1F, 0F), SIT_TICKS + Math.round((float) distance * TICKS_PER_BLOCK), Kind.ENTER);
        this.move.view(player, spot.sitYaw, SIT_STYLES[style].pitch);
        EmoteSession.style(SIT_STYLES[style].emote);
    }

    private void sit(int style)
    {
        this.sitStyle = style;
        this.lieNext = false;

        if (this.lying)
        {
            this.toggle();
        }
        else
        {
            this.restyle();
        }
    }

    private void lie(int style)
    {
        if (this.spot.lie == null)
        {
            message("bbs.rest.no_lie");

            return;
        }

        this.lieStyle = style;

        if (this.lying)
        {
            this.restyle();
        }
        else if (this.move != null && this.move.kind == Kind.ENTER)
        {
            this.lieNext = true;
        }
        else
        {
            this.toggle();
        }
    }

    private Vec3d seat()
    {
        return this.spot.sit.add(0D, this.height, 0D);
    }

    private float lean()
    {
        return SIT_STYLES[this.sitStyle].lean;
    }

    private float legs()
    {
        return SIT_STYLES[this.sitStyle].bend < 0F ? -1F : this.legs;
    }

    private float lieYaw()
    {
        return this.spot.id.isEmpty() ? this.sitYaw : this.spot.lieYaw;
    }

    private void turnBody()
    {
        float turn = MathHelper.wrapDegrees(this.player.getYaw() - this.bodyYaw);
        float over = turn - MathUtils.clamp(turn, -NECK, NECK);

        this.turnSpeed = MathHelper.lerp(TURN_EASE, this.turnSpeed, over * TURN_PULL);

        if (Math.abs(this.turnSpeed) < 0.01F)
        {
            this.turnSpeed = 0F;
        }

        this.bodyYaw += this.turnSpeed;
        this.sitYaw = this.bodyYaw;
        this.legs = MathHelper.lerp(LEGS_EASE, this.legs, this.legRoom());

        pose.set(RestChannel.LEGS, this.legs());
    }

    private float legRoom()
    {
        if (this.spot.id.isEmpty() || Math.abs(MathHelper.wrapDegrees(this.sitYaw - this.spot.sitYaw)) < SAME_YAW)
        {
            return this.spot.legs;
        }

        double angle = Math.toRadians(this.sitYaw);

        return SeatFinder.isOpen(this.world, this.spot.sit.add(-Math.sin(angle) * LEGS_REACH, 0D, Math.cos(angle) * LEGS_REACH)) ? 0F : 1F;
    }

    private float[] values(float sitting, float lying)
    {
        float[] values = new float[RestChannel.values().length];

        values[RestChannel.SITTING.ordinal()] = sitting;
        values[RestChannel.LEAN.ordinal()] = this.lean();
        values[RestChannel.LEGS.ordinal()] = this.legs();
        values[RestChannel.LYING.ordinal()] = lying;
        values[RestChannel.SIDE.ordinal()] = this.side();

        return values;
    }

    private void go(Vec3d position, float yaw, float[] values, int ticks, Kind kind)
    {
        this.turnSpeed = 0F;
        this.move = new Move(this.position, position, this.bodyYaw, yaw, values, ticks, kind);
    }

    private void toggle()
    {
        if (this.lying)
        {
            this.lying = false;
            EmoteSession.style(SIT_STYLES[this.sitStyle].emote);
            this.go(this.seat(), this.sitYaw, this.values(1F, 0F), LIE_TICKS, Kind.CHANGE);
            this.move.view(this.player, this.sitYaw, SIT_STYLES[this.sitStyle].pitch);
        }
        else if (this.spot.lie != null)
        {
            this.lying = true;
            EmoteSession.style(LIE_STYLES[this.lieStyle].emote);
            this.go(this.spot.lie.add(0D, this.height, 0D), this.lieYaw(), this.values(1F, 1F), LIE_TICKS, Kind.CHANGE);
            this.viewLying();
        }
        else
        {
            this.leave();
        }
    }

    private float side()
    {
        return LIE_STYLES[this.lieStyle].bend;
    }

    private void viewLying()
    {
        this.move.view(this.player, this.lieYaw() + 90F * MathUtils.clamp(this.side(), -1F, 1F), LIE_STYLES[this.lieStyle].pitch);
    }

    private void restyle()
    {
        Vec3d target = this.lying ? this.spot.lie.add(0D, this.height, 0D) : this.seat();

        EmoteSession.style(this.lying ? LIE_STYLES[this.lieStyle].emote : SIT_STYLES[this.sitStyle].emote);
        this.go(target, this.lying ? this.lieYaw() : this.sitYaw, this.values(1F, this.lying ? 1F : 0F), STYLE_TICKS, Kind.CHANGE);

        if (this.lying)
        {
            this.viewLying();
        }
        else if (!SIT_STYLES[this.sitStyle].emote.isEmpty())
        {
            this.move.view(this.player, this.player.getYaw(), SIT_STYLES[this.sitStyle].pitch);
        }
    }

    private void raise(double step)
    {
        double next = MathUtils.clamp(this.height + step, -MAX_HEIGHT, MAX_HEIGHT);
        double change = next - this.height;

        this.height = next;
        this.heightChanged = !this.spot.id.isEmpty();
        this.position = this.position.add(0D, change, 0D);

        if (this.move != null)
        {
            this.move.raise(change);
        }
    }

    private void leave()
    {
        Vec3d exit = this.findExit();
        float yaw = this.lying ? this.sitYaw : this.bodyYaw;

        this.leaving = true;
        EmoteSession.style("");
        this.go(exit, yaw, this.values(0F, 0F), this.lying ? LIE_TICKS : STAND_TICKS, Kind.LEAVE);

        if (this.lying)
        {
            this.move.view(this.player, yaw, 0F);
        }

        this.lying = false;
    }

    private Vec3d findExit()
    {
        Vec3d seat = this.seat();
        double angle = Math.toRadians(this.spot.sitYaw);
        Vec3d front = new Vec3d(-Math.sin(angle), 0D, Math.cos(angle)).multiply(EXIT);
        Vec3d side = new Vec3d(-front.z, 0D, front.x);
        boolean onTop = this.spot.legs > 0F;

        if (this.spot.id.isEmpty())
        {
            return this.start;
        }

        List<Vec3d> places = onTop
            ? List.of(seat.add(side), seat.subtract(side), seat.add(front))
            : List.of(seat.add(front), seat.add(side), seat.subtract(side));

        if (!onTop)
        {
            Vec3d out = this.stand(places.get(0), seat);

            if (out != null)
            {
                return out;
            }
        }

        if (this.start.distanceTo(seat) < NEAR_START && this.fits(this.start))
        {
            return this.start;
        }

        for (Vec3d place : places)
        {
            Vec3d out = this.stand(place, seat);

            if (out != null)
            {
                return out;
            }
        }

        return seat.add(0D, 0.05D, 0D);
    }

    private Vec3d stand(Vec3d place, Vec3d seat)
    {
        Vec3d from = new Vec3d(place.x, seat.y + 0.6D, place.z);
        Vec3d to = new Vec3d(place.x, seat.y - 2D, place.z);
        BlockHitResult hit = this.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this.player));

        if (hit.getType() == HitResult.Type.MISS || hit.isInsideBlock())
        {
            return null;
        }

        Vec3d floor = new Vec3d(place.x, hit.getPos().y, place.z);

        return this.fits(floor) ? floor : null;
    }

    private boolean fits(Vec3d floor)
    {
        Box box = new Box(floor.x - 0.28D, floor.y + 0.02D, floor.z - 0.28D, floor.x + 0.28D, floor.y + 1.78D, floor.z + 0.28D);

        return !this.world.getBlockCollisions(this.player, box).iterator().hasNext();
    }

    private void update(MinecraftClient mc)
    {
        if (!this.leaving && this.wantsUp(mc))
        {
            this.leave();
        }

        pose.snap();

        if (this.move != null)
        {
            this.move.tick += 1;
            this.position = this.move.position();
            this.bodyYaw = this.move.yaw();
            this.move.apply();

            if (this.move.isDone())
            {
                this.move.turnTo(this.player, 1F);
                this.move = null;

                if (this.lieNext)
                {
                    this.lieNext = false;
                    this.toggle();
                }
            }
        }
        else if (!this.lying && !this.leaving)
        {
            this.turnBody();
        }

        this.player.setPosition(this.position.x, this.position.y, this.position.z);
        this.player.setVelocity(Vec3d.ZERO);
        this.player.setNoGravity(true);
        this.player.setOnGround(true);
        this.player.fallDistance = 0F;
        this.player.setBodyYaw(this.bodyYaw);

        if (this.leaving && this.move == null)
        {
            stop();
        }
    }

    private boolean wantsUp(MinecraftClient mc)
    {
        if (!canUseKeys(mc))
        {
            this.released = false;

            return false;
        }

        GameOptions options = mc.options;
        boolean pressed = WorldFreeCam.down(options.forwardKey) || WorldFreeCam.down(options.backKey) || WorldFreeCam.down(options.leftKey)
            || WorldFreeCam.down(options.rightKey) || WorldFreeCam.down(options.jumpKey);

        if (!pressed)
        {
            this.released = true;
        }

        return pressed && this.released;
    }

    private record Style(String title, String emote, float lean, float bend, float pitch)
    {}

    private enum Kind
    {
        ENTER, CHANGE, LEAVE
    }

    private static class Move
    {
        private final Vec3d from;
        private final float fromYaw;
        private final float toYaw;
        private final float[] values;
        private final float[] before;
        private final int ticks;
        private final Kind kind;

        private Vec3d to;
        private float viewYaw;
        private float viewPitch;
        private float viewed;
        private int tick;

        private Move(Vec3d from, Vec3d to, float fromYaw, float toYaw, float[] values, int ticks, Kind kind)
        {
            this.from = from;
            this.to = to;
            this.fromYaw = fromYaw;
            this.toYaw = toYaw;
            this.values = values;
            this.ticks = ticks;
            this.kind = kind;
            this.before = new float[values.length];

            for (RestChannel channel : RestChannel.values())
            {
                this.before[channel.ordinal()] = pose.get(channel);
            }
        }

        private static float ease(float x)
        {
            float t = MathUtils.clamp(x, 0F, 1F);

            return t * t * (3F - 2F * t);
        }

        private float early(float progress)
        {
            return this.kind == Kind.CHANGE ? ease(progress) : ease(progress / (1F - DELAY));
        }

        private float late(float progress)
        {
            return this.kind == Kind.CHANGE ? ease(progress) : ease((progress - DELAY) / (1F - DELAY));
        }

        private float progress()
        {
            return this.tick / (float) this.ticks;
        }

        private void view(ClientPlayerEntity player, float yaw, float pitch)
        {
            this.viewYaw = MathHelper.wrapDegrees(yaw - player.getYaw());
            this.viewPitch = pitch - player.getPitch();
        }

        private void turn(ClientPlayerEntity player, float tickDelta)
        {
            this.turnTo(player, this.early((this.tick + tickDelta) / this.ticks));
        }

        private void turnTo(ClientPlayerEntity player, float eased)
        {
            float step = eased - this.viewed;

            if (step > 0F && (this.viewYaw != 0F || this.viewPitch != 0F))
            {
                turnView(player, this.viewYaw * step, this.viewPitch * step);
            }

            this.viewed = Math.max(this.viewed, eased);
        }

        private void raise(double change)
        {
            this.to = this.to.add(0D, change, 0D);
        }

        private Vec3d position()
        {
            float progress = this.progress();
            float flat = this.kind == Kind.LEAVE ? this.late(progress) : this.early(progress);
            float rise = this.late(progress);

            return new Vec3d(
                MathHelper.lerp(flat, this.from.x, this.to.x),
                MathHelper.lerp(rise, this.from.y, this.to.y),
                MathHelper.lerp(flat, this.from.z, this.to.z)
            );
        }

        private float yaw()
        {
            return this.fromYaw + MathHelper.wrapDegrees(this.toYaw - this.fromYaw) * this.early(this.progress());
        }

        private void apply()
        {
            float progress = this.progress();
            float amount = this.kind == Kind.LEAVE ? this.early(progress) : this.late(progress);

            for (RestChannel channel : RestChannel.values())
            {
                int i = channel.ordinal();

                pose.set(channel, MathHelper.lerp(amount, this.before[i], this.values[i]));
            }
        }

        private boolean isDone()
        {
            return this.tick >= this.ticks;
        }
    }
}
