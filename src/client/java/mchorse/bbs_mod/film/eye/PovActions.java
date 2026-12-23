package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.utils.ClientCompat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.pov.PovBossBarClip;
import mchorse.bbs_mod.film.pov.PovChatClip;
import mchorse.bbs_mod.film.pov.PovClip;
import mchorse.bbs_mod.film.pov.PovGuiClip;
import mchorse.bbs_mod.film.pov.PovParticleClip;
import mchorse.bbs_mod.film.pov.PovScoreboardClip;
import mchorse.bbs_mod.film.pov.PovScreenEffectsClip;
import mchorse.bbs_mod.film.pov.PovShakeClip;
import mchorse.bbs_mod.film.pov.PovStatusEffectsClip;
import mchorse.bbs_mod.film.pov.PovTitleClip;
import mchorse.bbs_mod.film.pov.PovToastClip;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.mixin.client.PovOverlayInvoker;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.Sprite;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

public final class PovActions
{
    private static final Identifier VIGNETTE = Ids.of("minecraft", "textures/misc/vignette.png");
    private static final Identifier PUMPKIN = Ids.of("minecraft", "textures/misc/pumpkinblur.png");
    private static final Identifier FREEZE = Ids.of("minecraft", "textures/misc/powder_snow_outline.png");

    private static final Identifier UNDERWATER = Ids.of("minecraft", "textures/misc/underwater.png");
    private static final Identifier SPYGLASS = Ids.of("minecraft", "textures/misc/spyglass_scope.png");

    private static final int CHAT_WIDTH = 320;
    private static final float CHAT_FADE = 20F;
    private static final float TITLE_FADE_IN = 10F;
    private static final float TITLE_FADE_OUT = 20F;
    private static final float DARKNESS_FADE = 22F;
    private static final int MIN_TEXT_ALPHA = 10;

    private static final float TOTEM_TICKS = 40F;
    private static final float TOAST_SLIDE = 10F;

    private static final Map<Object, Integer> PUFFS = new WeakHashMap<>();
    private static final Random RANDOM = new Random();

    private PovActions()
    {}

    public record Active(PovClip clip, float tick, float factor)
    {}

    public static List<Active> active(Replay replay, float tick)
    {
        List<Active> list = new ArrayList<>();

        if (replay == null)
        {
            return list;
        }

        for (Clip clip : replay.pov.actions.getClips((int) tick))
        {
            if (clip instanceof PovClip pov && pov.enabled.get())
            {
                float rel = tick - pov.tick.get();

                list.add(new Active(pov, rel, pov.envelope.factorEnabled(pov.duration.get(), rel)));
            }
        }

        return list;
    }

    public static boolean hasEffect(List<Active> actives, String id)
    {
        for (Active active : actives)
        {
            if (active.clip instanceof PovStatusEffectsClip status)
            {
                for (PovStatusEffectsClip.Effect effect : status.effects.getAllTyped())
                {
                    if (effect.effect.get().equals(id) && PovClip.value(effect.alpha, active.tick, 1D) > 0D)
                    {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    static float freezing(PovScreenEffectsClip.Effect effect, Active active)
    {
        return (float) PovClip.value(effect.opacity.isEmpty() ? effect.progress : effect.opacity, active.tick, 1D) * active.factor;
    }

    public record Fog(float blindness, float darkness)
    {
        public float brightness()
        {
            float light = 1F - Math.max(this.blindness, this.darkness);

            return light * light;
        }

        public float[] range(float distance, boolean sky)
        {
            if (this.blindness > 0F)
            {
                float end = distance + (5F - distance) * this.blindness;

                return sky ? new float[] {0F, end * 0.8F} : new float[] {end * 0.25F, end};
            }

            float end = distance + (15F - distance) * this.darkness;

            return new float[] {sky ? 0F : end * 0.75F, end};
        }
    }

    public static Fog fog()
    {
        ActorEyeState.Report report = ActorEyeState.current();

        if (report == null || report.replay() == null || !report.firstPerson() || !report.clip().outScreenEffects.get())
        {
            return null;
        }

        float blindness = 0F;
        float darkness = 0F;

        for (Active active : active(report.replay(), report.tick()))
        {
            if (!(active.clip instanceof PovStatusEffectsClip status))
            {
                continue;
            }

            for (PovStatusEffectsClip.Effect effect : status.effects.getAllTyped())
            {
                String id = effect.effect.get();
                boolean blind = id.equals("minecraft:blindness");

                if (!blind && !id.equals("minecraft:darkness") || PovClip.value(effect.alpha, active.tick, 1D) <= 0D)
                {
                    continue;
                }

                float duration = (float) Math.max(0D, PovClip.value(effect.duration, active.tick, 1200D));

                if (blind)
                {
                    blindness = Math.max(blindness, Math.min(1F, duration / 20F) * active.factor);
                }
                else
                {
                    KeyframeSegment<Double> shown = effect.alpha.isEmpty() ? null : effect.alpha.find(active.tick);
                    float since = shown == null || shown.a == null ? active.tick : active.tick - Math.max(0F, shown.a.getTick());
                    float fade = Math.max(0F, Math.min(1F, Math.min(since, duration) / DARKNESS_FADE));

                    darkness = Math.max(darkness, fade * active.factor);
                }
            }
        }

        return blindness > 0F || darkness > 0F ? new Fog(blindness, darkness) : null;
    }

    public static boolean nightVision()
    {
        ActorEyeState.Report report = ActorEyeState.beforeCamera();

        return report != null && report.replay() != null && report.firstPerson() && report.clip().outScreenEffects.get()
            && hasEffect(active(report.replay(), report.tick()), "minecraft:night_vision");
    }

    public static final float HURT_TICKS = 10F;
    public static final float HURT_ROLL = 14F;

    public static float hurtRoll(float hurt, float max)
    {
        if (hurt <= 0F)
        {
            return 0F;
        }

        float f = Math.min(hurt / Math.max(max, 1F), 1F);

        return -HURT_ROLL * (float) Math.sin(f * f * f * f * Math.PI);
    }

    public static float[] viewTilt(Replay replay, float tick, boolean shakes, boolean effects)
    {
        float[] tilt = {0F, 0F, 0F, 1F};

        for (Active active : active(replay, tick))
        {
            if (shakes && active.clip instanceof PovShakeClip shake)
            {
                float max = (float) Math.max(1D, PovClip.value(shake.maxHurtTime, active.tick, HURT_TICKS));
                float hurt = (float) PovClip.value(shake.hurtTime, active.tick, Math.max(0D, max - active.tick));
                float death = (float) PovClip.value(shake.deathTime, active.tick, 0D);
                float intensity = (float) PovClip.value(shake.intensity, active.tick, 1D) * active.factor;
                double yaw = Math.toRadians(PovClip.value(shake.damageTiltYaw, active.tick, 0D));

                if (hurt > 0F)
                {
                    float roll = hurtRoll(hurt, max) * intensity;

                    tilt[1] += roll * (float) Math.cos(yaw);
                    tilt[0] += roll * (float) Math.sin(yaw);

                    float amplitude = (float) PovClip.value(shake.shakeAmplitude, active.tick, 3D) * intensity;
                    float frequency = (float) PovClip.value(shake.shakeFrequency, active.tick, 12D);
                    float fade = Math.min(hurt / max, 1F);
                    double phase = active.tick / 20D * frequency * Math.PI * 2D;

                    tilt[0] += amplitude * fade * (float) Math.sin(phase);
                    tilt[1] += amplitude * fade * 0.6F * (float) Math.sin(phase * 1.37D + 1.1D);
                }

                if (death > 0F)
                {
                    tilt[1] += (40F - 8000F / (Math.min(death, 20F) + 200F)) * intensity;
                }
            }
            else if (effects && active.clip instanceof PovScreenEffectsClip screen)
            {
                for (PovScreenEffectsClip.Effect effect : screen.effects.getAllTyped())
                {
                    if (effect.type.get().equals("freeze"))
                    {
                        float progress = (float) Math.max(0D, Math.min(1D, PovClip.value(effect.progress, active.tick, 1D))) * active.factor;

                        tilt[3] *= 1F - progress * 0.15F;
                    }
                }
            }
        }

        return tilt;
    }

    public static void applyNausea(MatrixStack matrices)
    {
        ActorEyeState.Report report = ActorEyeState.beforeCamera();

        if (report != null && report.replay() != null && report.clip().outScreenEffects.get())
        {
            applyNausea(matrices, report.replay(), report.tick());
        }
    }

    public static void applyNausea(MatrixStack matrices, Replay replay, float tick)
    {
        float strength = 0F;
        float speed = 7F;

        for (Active active : active(replay, tick))
        {
            if (active.clip instanceof PovScreenEffectsClip screen)
            {
                for (PovScreenEffectsClip.Effect effect : screen.effects.getAllTyped())
                {
                    if (effect.type.get().equals("nausea"))
                    {
                        strength = Math.max(strength, (float) PovClip.value(effect.strength, active.tick, 1D) * active.factor);
                        speed = (float) PovClip.value(effect.speed, active.tick, 7D);
                    }
                }
            }
        }

        if (strength <= 0F)
        {
            return;
        }

        float g = 5F / (strength * strength + 5F) - strength * 0.04F;

        g *= g;

        RotationAxis axis = RotationAxis.of(new Vector3f(0F, (float) Math.sqrt(2D) / 2F, (float) Math.sqrt(2D) / 2F));
        float angle = tick * speed;

        matrices.multiply(axis.rotationDegrees(angle));
        matrices.scale(1F / Math.max(g, 0.0001F), 1F, 1F);
        matrices.multiply(axis.rotationDegrees(-angle));
    }

    public static void renderHeldSpyglass(DrawContext context, List<Active> actives, Replay replay, IEntity entity, float tick, int w, int h)
    {
        for (Active active : actives)
        {
            if (active.clip instanceof PovScreenEffectsClip screen)
            {
                for (PovScreenEffectsClip.Effect effect : screen.effects.getAllTyped())
                {
                    if (effect.type.get().equals("spyglass"))
                    {
                        return;
                    }
                }
            }
        }

        float elapsed = PovHands.spyglassTicks(replay, entity, tick);

        if (elapsed >= 0F)
        {
            spyglass(context, 1F, spyglassProgress(elapsed), w, h);
        }
    }

    private static float spyglassProgress(float elapsed)
    {
        return 1F - (float) Math.exp(-0.5D * Math.max(0F, elapsed));
    }

    private static void spyglass(DrawContext context, float opacity, float progress, int w, int h)
    {
        int alpha = (int) (Math.max(0F, Math.min(1F, opacity)) * 255F);

        if (alpha <= 0)
        {
            return;
        }

        int size = (int) Math.floor(Math.min(w, h) * (0.5F + 0.625F * Math.max(0F, progress)));
        int x = (w - size) / 2;
        int y = (h - size) / 2;
        int color = alpha << 24;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1F, 1F, 1F, alpha / 255F);
        context.drawTexture(SPYGLASS, x, y, -90, 0F, 0F, size, size, size, size);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        context.fill(RenderLayer.getGuiOverlay(), 0, y + size, w, h, -90, color);
        context.fill(RenderLayer.getGuiOverlay(), 0, 0, w, y, -90, color);
        context.fill(RenderLayer.getGuiOverlay(), 0, y, x, y + size, -90, color);
        context.fill(RenderLayer.getGuiOverlay(), x + size, y, w, y + size, -90, color);
        context.draw();
    }

    private static void underwater(DrawContext context, float opacity, int w, int h)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (opacity <= 0F || mc.world == null)
        {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();
        float light = LightmapTextureManager.getBrightness(mc.world.getDimension(), mc.world.getLightLevel(BlockPos.ofFloored(camera.getPos())));
        int tile = Math.max(1, Math.round(h / 1.4F));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(light, light, light, 0.1F * Math.min(1F, opacity));
        context.drawTexture(UNDERWATER, 0, 0, -90, camera.getYaw() / 64F * tile, camera.getPitch() / 64F * tile, w, h, tile, tile);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static void fire(DrawContext context, float opacity, int w, int h)
    {
        if (opacity <= 0F)
        {
            return;
        }

        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorter sorting = RenderSystem.getVertexSorting();

        context.draw();
        RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective((float) Math.toRadians(70D), w / (float) h, 0.05F, 100F), VertexSorter.BY_DISTANCE);
        RenderSystem.setShaderColor(1F, 1F, 1F, Math.min(1F, opacity));

        try
        {
            PovOverlayInvoker.bbs$renderFireOverlay(MinecraftClient.getInstance(), new MatrixStack());
        }
        finally
        {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void block(DrawContext context, BlockState state, float shade, float opacity, int x, int y, int w, int h)
    {
        if (opacity <= 0F)
        {
            return;
        }

        Sprite sprite = MinecraftClient.getInstance().getBlockRenderManager().getModels().getModelParticleSprite(state);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        context.drawSprite(x, y, -90, w, h, sprite, shade, shade, shade, Math.min(1F, opacity));
        RenderSystem.enableBlend();
    }

    private static float portalAlpha(float strength)
    {
        if (strength <= 0F || strength >= 1F)
        {
            return Math.max(0F, Math.min(1F, strength));
        }

        return strength * strength * strength * strength * 0.8F + 0.2F;
    }

    public static void settleBlend(DrawContext context)
    {
        context.drawTexture(VIGNETTE, 0, 0, -90, 0F, 0F, 0, 0, 256, 256);
    }

    public static void renderScreenEffects(DrawContext context, List<Active> actives, int w, int h)
    {
        for (Active active : actives)
        {
            if (!(active.clip instanceof PovScreenEffectsClip clip))
            {
                continue;
            }

            for (PovScreenEffectsClip.Effect effect : clip.effects.getAllTyped())
            {
                float opacity = (float) PovClip.value(effect.opacity, active.tick, 1D) * active.factor;

                switch (effect.type.get())
                {
                    case "vignette" ->
                    {
                        Color color = PovClip.keyed(effect.color, active.tick, null);
                        float r = color == null ? 0F : color.r;
                        float g = color == null ? 0F : color.g;
                        float b = color == null ? 0F : color.b;

                        settleBlend(context);
                        RenderSystem.enableBlend();
                        RenderSystem.blendFuncSeparate(GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO);
                        RenderSystem.setShaderColor((1F - r) * opacity, (1F - g) * opacity, (1F - b) * opacity, 1F);
                        context.drawTexture(VIGNETTE, 0, 0, -90, 0F, 0F, w, h, w, h);
                        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
                        RenderSystem.defaultBlendFunc();
                    }
                    case "pumpkin" -> overlay(context, PUMPKIN, opacity, w, h);
                    case "freeze" -> overlay(context, FREEZE, freezing(effect, active), w, h);
                    case "spyglass" -> spyglass(context, opacity, (float) PovClip.value(effect.progress, active.tick, spyglassProgress(active.tick)), w, h);
                    case "underwater" -> underwater(context, opacity, w, h);
                    case "fire" -> fire(context, opacity, w, h);
                    case "portal" -> block(context, Blocks.NETHER_PORTAL.getDefaultState(), 1F, portalAlpha(opacity), 0, 0, w, h);
                    case "in_wall" ->
                    {
                        ItemStack stack = effect.item.get();
                        Block wall = stack != null && stack.getItem() instanceof BlockItem item ? item.getBlock() : Blocks.STONE;
                        int size = Math.max(w, (int) Math.ceil(h / 0.35F));

                        block(context, wall.getDefaultState(), 0.1F, opacity, (w - size) / 2, (h - size) / 2, size, size);
                    }
                    default -> {}
                }
            }
        }
    }

    private static void overlay(DrawContext context, Identifier texture, float opacity, int w, int h)
    {
        if (opacity <= 0F)
        {
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1F, 1F, 1F, Math.min(opacity, 1F));
        context.drawTexture(texture, 0, 0, -90, 0F, 0F, w, h, w, h);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    public static void renderOverHud(DrawContext context, Batcher2D batcher, List<Active> actives, Replay replay, float tick, int w, int h, boolean hud, boolean effects, int mouseX, int mouseY)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        int bars = 0;
        int toasts = 0;

        if (hud)
        {
            for (Active active : actives)
            {
                if (active.clip instanceof PovBossBarClip bar)
                {
                    renderBossBar(context, batcher, mc, bar, active, w, 12 + bars * 19);
                    bars += 1;
                }
                else if (active.clip instanceof PovStatusEffectsClip status)
                {
                    renderStatusEffects(context, batcher, mc, status, active, w);
                }
                else if (active.clip instanceof PovChatClip chat)
                {
                    renderChat(context, mc, chat, active, tick, w, h);
                }
                else if (active.clip instanceof PovTitleClip title)
                {
                    renderTitle(context, mc, title, active, w, h);
                }
                else if (active.clip instanceof PovScoreboardClip board)
                {
                    renderScoreboard(context, mc, board, active, w, h);
                }
            }
        }

        for (Active active : actives)
        {
            if (active.clip instanceof PovGuiClip gui)
            {
                context.draw();
                PovGuiRenderer.render(context, batcher, gui, active.tick, active.factor, replay, tick, w, h, mouseX, mouseY);
            }
        }

        context.draw();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);

        for (Active active : actives)
        {
            if (active.clip instanceof PovToastClip toast)
            {
                renderToast(context, batcher, mc, toast, active, w, toasts * 32);
                toasts += 1;
            }
            else if (effects && active.clip instanceof PovScreenEffectsClip screen)
            {
                for (PovScreenEffectsClip.Effect effect : screen.effects.getAllTyped())
                {
                    if (effect.type.get().equals("totem"))
                    {
                        renderTotem(context, effect, active, w, h);
                    }
                }
            }
        }
    }

    private static void renderBossBar(DrawContext context, Batcher2D batcher, MinecraftClient mc, PovBossBarClip bar, Active active, int w, int y)
    {
        String preset = bar.preset.get();
        int color = PovClip.keyed(bar.color, active.tick, switch (preset) { case "wither" -> 5; case "raid" -> 2; default -> 0; });
        int style = PovClip.keyed(bar.style, active.tick, preset.equals("raid") ? 2 : 0);
        float health = (float) Math.max(0D, Math.min(1D, PovClip.value(bar.health, active.tick, 1D)));
        String colorName = PovBossBarClip.COLORS.get(Math.floorMod(color, PovBossBarClip.COLORS.size()));
        String styleName = PovBossBarClip.STYLES.get(Math.floorMod(style, PovBossBarClip.STYLES.size()));
        int x = w / 2 - 91;
        int fill = (int) (health * 183F);

        RenderSystem.setShaderColor(1F, 1F, 1F, active.factor);
        batcher.drawGuiTexture(Ids.of("minecraft", "boss_bar/" + colorName + "_background"), x, y, 182, 5);

        if (style > 0)
        {
            batcher.drawGuiTexture(Ids.of("minecraft", "boss_bar/" + styleName + "_background"), x, y, 182, 5);
        }

        if (fill > 0)
        {
            batcher.drawGuiTexture(Ids.of("minecraft", "boss_bar/" + colorName + "_progress"), 182, 5, 0, 0, x, y, fill, 5);

            if (style > 0)
            {
                batcher.drawGuiTexture(Ids.of("minecraft", "boss_bar/" + styleName + "_progress"), 182, 5, 0, 0, x, y, fill, 5);
            }
        }

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        String name = PovClip.keyed(bar.name, active.tick, "");
        Text text = !name.isEmpty() ? Text.literal(name) : switch (preset)
        {
            case "ender_dragon" -> Text.translatable("entity.minecraft.ender_dragon");
            case "wither" -> Text.translatable("entity.minecraft.wither");
            case "raid" -> Text.translatable("event.minecraft.raid");
            default -> Text.literal("Boss");
        };

        context.drawTextWithShadow(mc.textRenderer, text, (w - mc.textRenderer.getWidth(text)) / 2, y - 9, 0xFFFFFF);
    }

    private static void renderStatusEffects(DrawContext context, Batcher2D batcher, MinecraftClient mc, PovStatusEffectsClip clip, Active active, int w)
    {
        int good = 0;
        int bad = 0;

        for (PovStatusEffectsClip.Effect entry : clip.effects.getAllTyped())
        {
            Identifier id = Identifier.tryParse(entry.effect.get());
            StatusEffect effect = id == null ? null : Registries.STATUS_EFFECT.get(id);

            float alpha = (float) PovClip.value(entry.alpha, active.tick, 1D) * active.factor;

            if (effect == null || alpha <= 0F)
            {
                continue;
            }

            boolean beneficial = effect.isBeneficial();
            int x;
            int y;

            if (beneficial)
            {
                good += 1;
                x = w - 25 * good;
                y = 1;
            }
            else
            {
                bad += 1;
                x = w - 25 * bad;
                y = 27;
            }

            float duration = (float) PovClip.value(entry.duration, active.tick, 1200D);

            if (!entry.ambient.get() && duration <= 200F)
            {
                float left = 10F - (int) (duration / 20F);

                alpha *= Math.max(0F, Math.min(0.5F, duration / 100F))
                    + (float) Math.cos(duration * Math.PI / 5F) * Math.max(0F, Math.min(0.25F, left / 40F));
            }

            RenderSystem.setShaderColor(1F, 1F, 1F, active.factor);
            batcher.drawGuiTexture(Ids.of("minecraft", entry.ambient.get() ? "hud/effect_background_ambient" : "hud/effect_background"), x, y, 24, 24);

            Sprite sprite = ClientCompat.effectSprite(mc, effect);

            RenderSystem.setShaderColor(1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha)));
            context.drawSprite(x + 3, y + 3, 0, 18, 18, sprite);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }
    }

    private static void renderTitle(DrawContext context, MinecraftClient mc, PovTitleClip clip, Active active, int w, int h)
    {
        TextRenderer font = mc.textRenderer;
        MatrixStack matrices = context.getMatrices();
        float left = clip.duration.get() - active.tick;
        String title = PovClip.keyed(clip.titleText, active.tick, "");
        String subtitle = PovClip.keyed(clip.subtitleText, active.tick, "");
        String bar = PovClip.keyed(clip.actionBar, active.tick, "");
        int titleAlpha = alpha(PovClip.value(clip.titleOpacity, active.tick, Math.min(active.tick / TITLE_FADE_IN, left / TITLE_FADE_OUT)) * active.factor);
        int barAlpha = alpha(PovClip.value(clip.actionOpacity, active.tick, left / TITLE_FADE_OUT) * active.factor);

        if (!bar.isEmpty() && barAlpha >= MIN_TEXT_ALPHA)
        {
            int color = PovClip.flag(clip.actionRainbow, active.tick, false) ? MathHelper.hsvToRgb(Math.floorMod((int) left, 50) / 50F, 0.7F, 0.6F) & 0xFFFFFF : 0xFFFFFF;

            context.drawTextWithShadow(font, bar, (w - font.getWidth(bar)) / 2, h - 72, color | barAlpha << 24);
        }

        if (titleAlpha < MIN_TEXT_ALPHA)
        {
            return;
        }

        matrices.push();
        matrices.translate(w / 2F, h / 2F, 0F);
        RenderSystem.enableBlend();

        if (!title.isEmpty())
        {
            matrices.push();
            matrices.scale(4F, 4F, 4F);
            context.drawTextWithShadow(font, title, -font.getWidth(title) / 2, -10, 0xFFFFFF | titleAlpha << 24);
            matrices.pop();
        }

        if (!subtitle.isEmpty())
        {
            matrices.push();
            matrices.scale(2F, 2F, 2F);
            context.drawTextWithShadow(font, subtitle, -font.getWidth(subtitle) / 2, 5, 0xFFFFFF | titleAlpha << 24);
            matrices.pop();
        }

        matrices.pop();
    }

    private static int alpha(double opacity)
    {
        return (int) (Math.max(0D, Math.min(1D, opacity)) * 255D);
    }

    private static void renderScoreboard(DrawContext context, MinecraftClient mc, PovScoreboardClip clip, Active active, int w, int h)
    {
        TextRenderer font = mc.textRenderer;
        String title = PovClip.keyed(clip.boardTitle, active.tick, "");
        String text = PovClip.keyed(clip.boardLines, active.tick, "");
        float opacity = (float) PovClip.value(clip.opacity, active.tick, 1D) * active.factor;
        int alpha = alpha(opacity);

        if (title.isEmpty() && text.isEmpty() || alpha < MIN_TEXT_ALPHA)
        {
            return;
        }

        String[] lines = text.isEmpty() ? new String[0] : text.split("\n", -1);
        String[] names = new String[lines.length];
        String[] scores = new String[lines.length];
        int gap = font.getWidth(": ");
        int width = font.getWidth(title);

        for (int i = 0; i < lines.length; i++)
        {
            int split = lines[i].lastIndexOf(PovScoreboardClip.SCORE);

            names[i] = split < 0 ? lines[i] : lines[i].substring(0, split).stripTrailing();
            scores[i] = split < 0 ? "" : lines[i].substring(split + 1).strip();

            int score = font.getWidth(scores[i]);

            width = Math.max(width, font.getWidth(names[i]) + (score > 0 ? gap + score : 0));
        }

        int height = lines.length * 9;
        int bottom = h / 2 + height / 3;
        int top = bottom - height;
        int x = w - width - 3;
        int right = w - 1;
        int body = (int) (mc.options.getTextBackgroundOpacity(0.3F) * opacity * 255F) << 24;
        int head = (int) (mc.options.getTextBackgroundOpacity(0.4F) * opacity * 255F) << 24;
        int color = 0xFFFFFF | alpha << 24;

        context.fill(x - 2, top - 10, right, top - 1, head);
        context.fill(x - 2, top - 1, right, bottom, body);
        context.drawText(font, title, x + width / 2 - font.getWidth(title) / 2, top - 9, color, false);

        for (int i = 0; i < lines.length; i++)
        {
            context.drawText(font, names[i], x, top + i * 9, color, false);

            if (!scores[i].isEmpty())
            {
                context.drawText(font, scores[i], right - font.getWidth(scores[i]), top + i * 9, color, false);
            }
        }
    }

    private static int lineCount(String text)
    {
        return text.isEmpty() ? 0 : text.split("\n").length;
    }

    private static float[] expiring(PovChatClip chat, float tick)
    {
        KeyframeSegment<String> segment = chat.executed.isEmpty() ? null : chat.executed.find(tick);

        if (segment == null || segment.a == null || segment.b == null || segment.a == segment.b)
        {
            return new float[] {0F, 1F};
        }

        String now = segment.a.getValue();
        String next = segment.b.getValue();
        float left = segment.b.getTick() - tick;

        if (left < 0F || left >= CHAT_FADE || now.equals(next) || !next.isEmpty() && !now.endsWith("\n" + next))
        {
            return new float[] {0F, 1F};
        }

        float fade = left / CHAT_FADE;

        return new float[] {lineCount(now) - lineCount(next), fade * fade};
    }

    private static void renderChat(DrawContext context, MinecraftClient mc, PovChatClip chat, Active active, float tick, int w, int h)
    {
        TextRenderer font = mc.textRenderer;
        String executed = PovClip.keyed(chat.executed, active.tick, "");
        int scroll = (int) PovClip.value(chat.scroll, active.tick, 0D);
        int alpha = (int) (0x80 * active.factor);

        if (!executed.isEmpty())
        {
            String[] lines = executed.split("\n");
            boolean open = PovClip.flag(chat.background, active.tick, !chat.chatText.isEmpty());
            float[] expiring = open ? new float[] {0F, 1F} : expiring(chat, active.tick);
            int y = h - 40;

            for (int i = Math.min(lines.length - 1, lines.length - 1 - scroll); i >= 0 && y > 0; i--)
            {
                float fade = i < expiring[0] ? expiring[1] : 1F;
                int textAlpha = alpha(fade * active.factor);
                List<OrderedText> wrapped = font.wrapLines(Text.literal(lines[i]), CHAT_WIDTH);

                for (int j = wrapped.size() - 1; j >= 0 && y > 0; j--, y -= 9)
                {
                    context.fill(0, y - 1, CHAT_WIDTH + 8, y + 8, (int) (alpha * fade) << 24);

                    if (textAlpha >= MIN_TEXT_ALPHA)
                    {
                        context.drawTextWithShadow(font, wrapped.get(j), 4, y, 0xFFFFFF | textAlpha << 24);
                    }
                }
            }
        }

        String text = PovClip.keyed(chat.chatText, active.tick, "");
        boolean bar = PovClip.flag(chat.background, active.tick, !chat.chatText.isEmpty());

        if (!bar && text.isEmpty())
        {
            return;
        }

        int typed = (int) Math.max(0D, Math.min(text.length(), PovClip.value(chat.typed, active.tick, text.length())));
        String shown = text.substring(0, typed);
        int cursor = Math.max(0, Math.min(shown.length(), PovClip.keyed(chat.cursor, active.tick, shown.length())));

        if (bar)
        {
            context.fill(2, h - 14, w - 2, h - 2, alpha << 24);
        }

        context.drawTextWithShadow(font, shown, 4, h - 12, 0xE0E0E0);

        if (chat.suggestions.get() && shown.startsWith("/"))
        {
            List<String> names = commandNames(shown.substring(1));

            if (!names.isEmpty() && !shown.contains(" "))
            {
                int x = 4 + font.getWidth("/");
                int width = 0;

                for (String name : names)
                {
                    width = Math.max(width, font.getWidth(name));
                }

                int top = h - 14 - names.size() * 12;

                context.fill(x - 1, top, x + width + 1, h - 14, 0xD0000000);

                for (int i = 0; i < names.size(); i++)
                {
                    context.drawTextWithShadow(font, names.get(i), x, top + 2 + i * 12, i == 0 ? 0xFFFF00 : 0xAAAAAA);
                }

                String first = names.get(0);

                if (first.length() > shown.length() - 1)
                {
                    context.drawTextWithShadow(font, first.substring(shown.length() - 1), 4 + font.getWidth(shown), h - 12, 0x808080);
                }
            }
        }

        if (((int) (tick / 6F)) % 2 == 0)
        {
            int x = 4 + font.getWidth(shown.substring(0, cursor));

            if (cursor >= shown.length())
            {
                context.drawTextWithShadow(font, "_", x, h - 12, 0xE0E0E0);
            }
            else
            {
                context.fill(x, h - 13, x + 1, h - 3, 0xFFD0D0D0);
            }
        }
    }

    private static List<String> commandNames(String prefix)
    {
        List<String> names = new ArrayList<>();
        ClientPlayNetworkHandler network = MinecraftClient.getInstance().getNetworkHandler();

        if (network == null)
        {
            return names;
        }

        network.getCommandDispatcher().getRoot().getChildren().forEach((node) ->
        {
            if (node.getName().startsWith(prefix))
            {
                names.add(node.getName());
            }
        });

        names.sort(String::compareTo);

        return names.size() > 10 ? names.subList(0, 10) : names;
    }

    private static void renderToast(DrawContext context, Batcher2D batcher, MinecraftClient mc, PovToastClip toast, Active active, int w, int y)
    {
        float duration = toast.duration.get();
        float slide = toast.slide.isEmpty()
            ? Math.min(Math.min(active.tick / TOAST_SLIDE, 1F), Math.min((duration - active.tick) / TOAST_SLIDE, 1F))
            : (float) PovClip.value(toast.slide, active.tick, 1D);

        slide = Math.max(0F, Math.min(1F, slide));
        slide = 1F - (1F - slide) * (1F - slide);

        if (slide <= 0F)
        {
            return;
        }

        int preset = toast.preset.get();
        int x = w - (int) (160 * slide);
        TextRenderer font = mc.textRenderer;

        batcher.drawGuiTexture(Ids.of("minecraft", preset == PovToastClip.NOTICE ? "toast/system" : "toast/advancement"), x, y, 160, 32);

        Text title = !toast.titleText.get().isEmpty() ? Text.literal(toast.titleText.get()) : switch (preset)
        {
            case PovToastClip.GOAL -> Text.translatable("advancements.toast.goal");
            case PovToastClip.CHALLENGE -> Text.translatable("advancements.toast.challenge");
            case PovToastClip.NOTICE -> Text.literal(mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.film.replays.pov.toast_notice").get());
            default -> Text.translatable("advancements.toast.task");
        };
        int titleColor = preset == PovToastClip.CHALLENGE ? 0xFF88FF : 0xFFFF00;
        Link link = toast.texture.get();
        ItemStack item = toast.item.get();
        boolean icon = link != null || (item != null && !item.isEmpty());
        int textX = icon || preset != PovToastClip.NOTICE ? x + 30 : x + 18;

        context.drawText(font, title, textX, y + 7, titleColor, false);

        List<OrderedText> lines = font.wrapLines(Text.literal(toast.description.get()), 160 - (textX - x) - 6);

        if (!lines.isEmpty())
        {
            context.drawText(font, lines.get(0), textX, y + 18, 0xFFFFFF, false);
        }

        if (link != null)
        {
            Texture texture = BBSModClient.getTextures().getTexture(link);

            context.draw();
            batcher.fullTexturedBox(texture, x + 8, y + 8, 16, 16);
        }
        else if (item != null && !item.isEmpty())
        {
            context.drawItem(item, x + 8, y + 8);
        }
    }

    private static void renderTotem(DrawContext context, PovScreenEffectsClip.Effect effect, Active active, int w, int h)
    {
        float p = (float) PovClip.value(effect.progress, active.tick, active.tick / TOTEM_TICKS);

        if (p <= 0F || p >= 1F || active.factor <= 0F)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        ItemStack stack = effect.item.get();

        if (stack == null || stack.isEmpty())
        {
            stack = new ItemStack(Items.TOTEM_OF_UNDYING);
        }

        float g = p * p;
        float c = p * g;
        float curve = 10.25F * c * g - 24.95F * g * g + 25.5F * c - 13.8F * g + 4F * p;
        float k = curve * (float) Math.PI;
        float size = (50F + 175F * (float) Math.sin(k)) * active.factor;
        MatrixStack matrices = context.getMatrices();

        context.draw();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        matrices.push();
        matrices.translate(w / 2F, h / 2F, 100F);
        matrices.scale(size, -size, size);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(900F * Math.abs((float) Math.sin(k))));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6F * (float) Math.cos(p * 8F)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(6F * (float) Math.cos(p * 8F)));
        mc.getItemRenderer().renderItem(stack, ModelTransformationMode.FIXED, 0xF000F0, OverlayTexture.DEFAULT_UV, matrices, context.getVertexConsumers(), mc.world, 0);
        context.draw();
        matrices.pop();
        RenderSystem.enableCull();
    }

    public static void spawnParticles(List<Active> actives, boolean actions, boolean effects)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null || mc.particleManager == null)
        {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();

        for (Active active : actives)
        {
            if (actions && active.clip instanceof PovParticleClip clip)
            {
                int interval = clip.interval.get();
                int emission = interval > 0 ? (int) (active.tick / interval) : 0;

                if (once(clip, emission))
                {
                    Identifier id = Identifier.tryParse(clip.particle.get());
                    Object type = id == null ? null : Registries.PARTICLE_TYPE.get(id);

                    if (type instanceof ParticleEffect particle)
                    {
                        burst(mc, camera, particle, clip.count.get(), (float) clip.offset.get().x, (float) clip.offset.get().y, (float) clip.offset.get().z, clip.spread.get(), clip.speed.get());
                    }
                }
            }
            else if (effects && active.clip instanceof PovScreenEffectsClip screen)
            {
                for (PovScreenEffectsClip.Effect effect : screen.effects.getAllTyped())
                {
                    int emission = (int) active.tick;

                    if (effect.type.get().equals("totem") && PovClip.flag(effect.particles, active.tick, true) && emission < 30 && once(effect, emission))
                    {
                        burst(mc, camera, ParticleTypes.TOTEM_OF_UNDYING, 16, 0F, 0F, 0.8F, 0.1F, 0.9F);
                    }
                }
            }
        }
    }

    private static boolean once(Object key, int emission)
    {
        Integer last = PUFFS.get(key);

        if (last != null && last >= emission)
        {
            if (last > emission)
            {
                PUFFS.put(key, emission);
            }

            return false;
        }

        PUFFS.put(key, emission);

        return true;
    }

    private static void burst(MinecraftClient mc, Camera camera, ParticleEffect particle, int count, float ox, float oy, float oz, float spread, float speed)
    {
        Vector3f forward = camera.getHorizontalPlane();
        Vector3f up = camera.getVerticalPlane();
        Vector3f right = new Vector3f(forward).cross(up);
        double x = camera.getPos().x + right.x * ox + up.x * oy + forward.x * oz;
        double y = camera.getPos().y + right.y * ox + up.y * oy + forward.y * oz;
        double z = camera.getPos().z + right.z * ox + up.z * oy + forward.z * oz;

        for (int i = 0; i < count; i++)
        {
            double px = x + (RANDOM.nextDouble() - 0.5D) * spread;
            double py = y + (RANDOM.nextDouble() - 0.5D) * spread;
            double pz = z + (RANDOM.nextDouble() - 0.5D) * spread;

            mc.particleManager.addParticle(particle, px, py, pz, (RANDOM.nextDouble() - 0.5D) * speed, (RANDOM.nextDouble() - 0.5D) * speed, (RANDOM.nextDouble() - 0.5D) * speed);
        }
    }
}
