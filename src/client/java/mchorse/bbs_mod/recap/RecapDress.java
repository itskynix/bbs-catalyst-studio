package mchorse.bbs_mod.recap;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRig;
import mchorse.bbs_mod.forms.renderers.mob.MobRigs;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The recorded entities dressed as their {@link RecapLook} says, around the one draw of each: what
 * is hidden taken off for the draw and put back, the skin, the outline and the name tag. It also
 * keeps where each was drawn in the last frame, which is what a click in the viewport hits.
 */
public final class RecapDress
{
    private static final EquipmentSlot[] GEAR = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private static final Map<String, Box> DRAWN = new LinkedHashMap<>();

    /* Read by the mixins while one entity is drawn */
    private static AbstractClientPlayerEntity skinned;
    private static SkinTextures skin;
    private static Entity unlabelled;

    /* The entity under the pointer and the one whose card is open, outlined in the editor */
    private static final int HOVER_OUTLINE = 0xffffff;
    private static String hovered;
    private static String selected;

    private static final Map<String, CompletableFuture<SkinTextures>> OWNERS = new HashMap<>();
    private static final Map<String, Identifier> FILES = new HashMap<>();
    /* The kept skin pictures drawn for slim arms */
    private static final java.util.Set<String> SLIM = new java.util.HashSet<>();

    private RecapDress()
    {}

    /* What was drawn */

    public static void beginFrame()
    {
        DRAWN.clear();
    }

    public static void drawn(String id, Box box)
    {
        DRAWN.put(id, box);
    }

    /** The nearest entity of the last frame the segment {@code from} to {@code to} passes through, or null. */
    public static String pick(Vec3d from, Vec3d to)
    {
        String found = null;
        double nearest = Double.MAX_VALUE;

        for (Map.Entry<String, Box> entry : DRAWN.entrySet())
        {
            /* A little room around the small ones, an item on the ground or an arrow */
            Box box = entry.getValue().expand(0.1D);
            double distance = box.contains(from) ? 0D : box.raycast(from, to).map(from::squaredDistanceTo).orElse(Double.MAX_VALUE);

            if (distance < nearest)
            {
                nearest = distance;
                found = entry.getKey();
            }
        }

        return found;
    }

    /* The draw */

    /** Whether a video being made leaves this one out. */
    public static boolean leavesOut(RecapLook look)
    {
        return look != null && look.hiddenInVideo && BBSModClient.getVideoRecorder().isRecording();
    }

    public static void setHovered(String id)
    {
        hovered = id;
    }

    public static void setSelected(String id)
    {
        selected = id;
    }

    /**
     * The outline an entity is drawn with, or -1: in the editor the one its card is open of, in the
     * accent colour, then the one under the pointer, then its own; in a video its own alone.
     */
    private static int outlineOf(String id, RecapLook look)
    {
        if (id != null && !BBSModClient.getVideoRecorder().isRecording())
        {
            if (id.equals(selected))
            {
                return mchorse.bbs_mod.BBSSettings.primaryColor.get() & 0xffffff;
            }

            if (id.equals(hovered))
            {
                return HOVER_OUTLINE;
            }
        }

        return look == null ? -1 : look.outline;
    }

    /**
     * Draws {@code entity} through {@code draw} dressed as {@code look} says, and its outline; one left
     * out of videos is drawn see through in the editor. The consumers {@code draw} is given are the
     * ones to draw into. {@code id} is the entity's in the studio, or null for a draw that is no whole
     * entity, as the arm before the eyes.
     */
    public static void draw(String id, Entity entity, RecapLook look, VertexConsumerProvider consumers, Consumer<VertexConsumerProvider> draw)
    {
        int outline = outlineOf(id, look);

        if ((look == null || look.isPlain()) && outline < 0)
        {
            draw.accept(consumers);

            return;
        }

        if (look == null)
        {
            look = new RecapLook();
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        ItemStack[] taken = entity instanceof LivingEntity living ? takeOff(living, look.hiddenGear) : null;
        MobRenderContext parts = null;
        PlayerEntity layered = entity instanceof PlayerEntity player && (look.hiddenLayers != 0 || look.mainArm != 0) ? player : null;
        byte layers = 0;
        Arm arm = null;

        try
        {
            if (layered != null)
            {
                /* Lent for the draw: the layers worn and the main hand */
                layers = layered.getDataTracker().get(PlayerUtils.ProtectedAccess.getModelParts());
                arm = layered.getMainArm();
                layered.getDataTracker().set(PlayerUtils.ProtectedAccess.getModelParts(), (byte) (layers & ~look.hiddenLayers));

                if (look.mainArm != 0)
                {
                    layered.setMainArm(look.mainArm == 1 ? Arm.LEFT : Arm.RIGHT);
                }
            }

            if (!look.hiddenParts.isEmpty())
            {
                parts = hideParts(entity, look);
            }

            if (entity instanceof AbstractClientPlayerEntity player)
            {
                SkinTextures dressed = skinOf(player, look);

                if (dressed != null)
                {
                    skin = dressed;
                    skinned = player;
                }
            }

            if (!look.name.isEmpty() || look.nameShown)
            {
                unlabelled = entity;
            }

            boolean seeThrough = id != null && look.hiddenInVideo && !BBSModClient.getVideoRecorder().isRecording() && RecapOverlays.isSupported();

            if (seeThrough)
            {
                RecapOverlays.seeThrough(draw);
            }
            else
            {
                draw.accept(consumers);
            }

            if (outline >= 0 && RecapOverlays.isSupported())
            {
                /* The silhouette alone: a shadow would be outlined with it */
                EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();

                dispatcher.setRenderShadows(false);

                try
                {
                    RecapOverlays.outline(outline, draw);
                }
                finally
                {
                    dispatcher.setRenderShadows(mc.options.getEntityShadows().getValue());
                }
            }
        }
        finally
        {
            skinned = null;
            skin = null;
            unlabelled = null;

            if (parts != null)
            {
                parts.pop();
            }

            if (layered != null && arm != null)
            {
                layered.getDataTracker().set(PlayerUtils.ProtectedAccess.getModelParts(), layers);
                layered.setMainArm(arm);
            }

            if (taken != null)
            {
                putOn((LivingEntity) entity, taken);
            }
        }
    }

    /** Takes the hidden items off, giving back what was there, null at the slots left alone. */
    private static ItemStack[] takeOff(LivingEntity living, int hidden)
    {
        if (hidden == 0)
        {
            return null;
        }

        ItemStack[] taken = new ItemStack[GEAR.length];

        for (int i = 0; i < GEAR.length; i++)
        {
            if ((hidden & 1 << i) != 0)
            {
                taken[i] = living.getEquippedStack(GEAR[i]);
                set(living, GEAR[i], ItemStack.EMPTY);
            }
        }

        return taken;
    }

    private static void putOn(LivingEntity living, ItemStack[] taken)
    {
        for (int i = 0; i < GEAR.length; i++)
        {
            if (taken[i] != null)
            {
                set(living, GEAR[i], taken[i]);
            }
        }
    }

    /** Sets a slot without the game's equipping of it: no sound, nothing told. */
    private static void set(LivingEntity living, EquipmentSlot slot, ItemStack stack)
    {
        if (living instanceof PlayerEntity player)
        {
            switch (slot)
            {
                case MAINHAND -> player.getInventory().main.set(player.getInventory().selectedSlot, stack);
                case OFFHAND -> player.getInventory().offHand.set(0, stack);
                default -> player.getInventory().armor.set(slot.getEntitySlotId(), stack);
            }
        }
        else
        {
            living.equipStack(slot, stack);
        }
    }

    /** The names of the parts of the model an entity is drawn with; empty for one without a model of parts. */
    public static List<String> parts(Entity entity)
    {
        MobRig rig = entity == null ? null : rig(entity);

        return rig == null ? List.of() : rig.getGroupKeysInHierarchyOrder();
    }

    private static MobRig rig(Entity entity)
    {
        EntityRenderer<?> renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity);

        return renderer instanceof LivingEntityRenderer<?, ?> living ? MobRigs.of(living.getModel()) : null;
    }

    private static MobRenderContext hideParts(Entity entity, RecapLook look)
    {
        MobRig rig = rig(entity);

        if (rig == null)
        {
            return null;
        }

        Pose pose = new Pose();

        for (String part : look.hiddenParts)
        {
            pose.getOrCreate(part).visible = false;
        }

        return MobRenderContext.push(rig, pose, null);
    }

    /* The name tag */

    /**
     * A name over an entity's head, facing the camera, drawn by the studio itself: the game draws
     * none while a screen of the studio hides its interface.
     */
    public static void drawName(Entity entity, String name, double dx, double dy, double dz, MatrixStack matrices, VertexConsumerProvider consumers)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        TextRenderer font = mc.textRenderer;
        float x = -font.getWidth(name) / 2F;
        int background = (int) (mc.options.getTextBackgroundOpacity(0.25F) * 255F) << 24;

        matrices.push();
        matrices.translate(dx, dy + entity.getHeight() + 0.5D, dz);
        matrices.multiply(dispatcher.getRotation());
        matrices.scale(-0.025F, -0.025F, 0.025F);
        font.draw(name, x, 0F, 0x20ffffff, false, matrices.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.SEE_THROUGH, background, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        font.draw(name, x, 0F, 0xffffffff, false, matrices.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.NORMAL, 0, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        matrices.pop();
    }

    /* For the mixins */

    public static SkinTextures skinFor(AbstractClientPlayerEntity player)
    {
        return player == skinned ? skin : null;
    }

    public static boolean isUnlabelled(Entity entity)
    {
        return entity == unlabelled;
    }

    /* Skins */

    /** Asks for the skins a recap's looks name ahead of the first frame that draws them. */
    public static void prepare(Iterable<RecapLook> looks)
    {
        for (RecapLook look : looks)
        {
            if (!look.skinOwner.isEmpty())
            {
                ofOwner(look.skinOwner);
            }

            if (!look.skinFile.isEmpty())
            {
                ofFile(look.skinFile);
            }

            if (!look.capeFile.isEmpty())
            {
                ofFile(look.capeFile);
            }
        }
    }

    /** The textures a look gives a player, or null while it keeps its own. */
    private static SkinTextures skinOf(AbstractClientPlayerEntity player, RecapLook look)
    {
        if (!look.noCape && look.skinModel == 0 && look.skinOwner.isEmpty() && look.skinFile.isEmpty() && look.capeFile.isEmpty())
        {
            return null;
        }

        SkinTextures own = player.getSkinTextures();
        CompletableFuture<SkinTextures> owner = look.skinOwner.isEmpty() ? null : ofOwner(look.skinOwner);
        SkinTextures other = owner == null || !owner.isDone() || owner.isCompletedExceptionally() ? null : owner.getNow(null);
        SkinTextures base = other == null ? own : other;
        Identifier file = look.skinFile.isEmpty() ? null : ofFile(look.skinFile);

        Identifier cape = look.capeFile.isEmpty() ? null : ofFile(look.capeFile);

        /* With a cape of the user's own, the wings take it too: no wing picture of another's */
        return new SkinTextures(
            file == null ? base.texture() : file,
            base.textureUrl(),
            look.noCape ? null : cape != null ? cape : base.capeTexture(),
            look.noCape || cape != null ? null : base.elytraTexture(),
            modelOf(look, file, base),
            base.secure()
        );
    }

    /** The arms asked for; left to itself, a picture of the user's own says which it was drawn for. */
    private static SkinTextures.Model modelOf(RecapLook look, Identifier file, SkinTextures base)
    {
        if (look.skinModel != 0)
        {
            return look.skinModel == 2 ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE;
        }

        if (file == null)
        {
            return base.model();
        }

        return SLIM.contains(look.skinFile) ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE;
    }

    /**
     * A skin for slim arms leaves the two columns a wide right arm's back would use, at the end of
     * the arm's strip, see through.
     */
    static boolean isSlim(java.awt.image.BufferedImage image)
    {
        if (image == null || image.getWidth() != image.getHeight() || image.getWidth() < 64)
        {
            return false;
        }

        int scale = image.getWidth() / 64;

        for (int x = 54 * scale; x < 56 * scale; x++)
        {
            for (int y = 20 * scale; y < 32 * scale; y++)
            {
                if (image.getRGB(x, y) >>> 24 != 0)
                {
                    return false;
                }
            }
        }

        return true;
    }

    /** An account id as typed, with or without its dashes; null when it is none. */
    public static UUID parse(String text)
    {
        String hex = text == null ? "" : text.trim().replace("-", "");

        if (!hex.matches("[0-9a-fA-F]{32}"))
        {
            return null;
        }

        return UUID.fromString(hex.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
    }

    private static CompletableFuture<SkinTextures> ofOwner(String text)
    {
        UUID id = parse(text);

        if (id == null)
        {
            return null;
        }

        return OWNERS.computeIfAbsent(id.toString(), (key) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            return CompletableFuture.supplyAsync(() ->
            {
                ProfileResult result = mc.getSessionService().fetchProfile(id, true);

                return result == null ? new GameProfile(id, "") : result.profile();
            }, Util.getMainWorkerExecutor()).thenComposeAsync((profile) -> mc.getSkinProvider().fetchSkinTextures(profile), mc);
        });
    }

    /* Skin pictures of the user's own are kept with the recaps, under a name made of what is in them */

    private static File skinFolder()
    {
        return new File(BBSMod.getAssetsFolder(), "textures/recap_skins");
    }

    /** The kept picture as a link the texture manager can show, or null for none. */
    public static Link linkOf(String name)
    {
        return name.isEmpty() ? null : Link.assets("textures/recap_skins/" + name);
    }

    /** Copies a skin picked in the texture manager; its kept name, or null when it is no skin of the game's layout. */
    public static String importSkin(Link source)
    {
        return importPicture(source, 1);
    }

    /** As {@link #importSkin}, for a cape: twice as wide as it is tall. */
    public static String importCape(Link source)
    {
        return importPicture(source, 2);
    }

    private static String importPicture(Link source, int aspect)
    {
        try (InputStream stream = BBSMod.getProvider().getAsset(source))
        {
            byte[] bytes = stream.readAllBytes();

            try (NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes)))
            {
                if (image.getWidth() != image.getHeight() * aspect || image.getWidth() % 64 != 0)
                {
                    return null;
                }
            }

            byte[] digest = MessageDigest.getInstance("SHA-1").digest(bytes);
            StringBuilder name = new StringBuilder();

            for (int i = 0; i < 8; i++)
            {
                name.append(String.format("%02x", digest[i] & 255));
            }

            name.append(".png");
            skinFolder().mkdirs();
            Files.write(new File(skinFolder(), name.toString()).toPath(), bytes);

            return name.toString();
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("Recap could not take the picture " + source, e);

            return null;
        }
    }

    private static Identifier ofFile(String name)
    {
        if (FILES.containsKey(name))
        {
            return FILES.get(name);
        }

        Identifier id = null;

        try
        {
            byte[] bytes = Files.readAllBytes(new File(skinFolder(), name).toPath());
            NativeImageBackedTexture texture = new NativeImageBackedTexture(NativeImage.read(new ByteArrayInputStream(bytes)));

            if (isSlim(javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes))))
            {
                SLIM.add(name);
            }

            id = new Identifier("bbs", "recap_skin/" + name.replaceAll("[^a-z0-9_.]", "_"));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
        }
        catch (IOException e)
        {
            BBSMod.LOGGER.warn("Recap could not read the skin " + name, e);
        }

        /* Also when it failed: not tried again every frame */
        FILES.put(name, id);

        return id;
    }
}
