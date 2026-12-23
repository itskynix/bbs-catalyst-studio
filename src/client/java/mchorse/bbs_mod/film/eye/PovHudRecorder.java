package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.film.pov.PovBossBarClip;
import mchorse.bbs_mod.film.pov.PovChatClip;
import mchorse.bbs_mod.film.pov.PovClip;
import mchorse.bbs_mod.film.pov.PovScoreboardClip;
import mchorse.bbs_mod.film.pov.PovScreenEffectsClip;
import mchorse.bbs_mod.film.pov.PovTitleClip;
import mchorse.bbs_mod.mixin.client.PovChatScreenAccessor;
import mchorse.bbs_mod.mixin.client.PovOverlayInvoker;
import mchorse.bbs_mod.mixin.client.RecapBossBarAccessor;
import mchorse.bbs_mod.mixin.client.RecapChatAccessor;
import mchorse.bbs_mod.mixin.client.RecapInGameHudAccessor;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.SleepingChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.border.WorldBorder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class PovHudRecorder
{
    private static final int CHAT_TICKS = 200;
    private static final int CHAT_LINES = 10;
    private static final int CHAT_LINES_OPEN = 20;
    private static final int BOARD_LINES = 15;
    private static final int BOARD_INTERVAL = 4;
    private static final float ACTION_FADE = 20F;

    private record Overlay(PovScreenEffectsClip clip, PovScreenEffectsClip.Effect effect)
    {}

    private final PovRecorder recorder;
    private final boolean messages;

    private final Map<String, Overlay> overlays = new HashMap<>();
    private final Map<UUID, PovBossBarClip> bossBars = new HashMap<>();

    private PovChatClip chat;
    private ChatHudLine newest;
    private int shown = -1;

    private PovTitleClip title;
    private PovScoreboardClip board;

    PovHudRecorder(PovRecorder recorder, boolean messages)
    {
        this.recorder = recorder;
        this.messages = messages;
    }

    void record(int tick, ClientPlayerEntity player, MinecraftClient mc)
    {
        this.recordOverlays(tick, player, mc);

        if (this.messages && mc.inGameHud != null)
        {
            this.recordChat(tick, mc);
            this.recordTitle(tick, mc.inGameHud);
            this.recordBossBars(tick, mc.inGameHud);

            if (tick % BOARD_INTERVAL == 0)
            {
                this.recordScoreboard(tick, player);
            }
        }
    }

    void finish(int tick)
    {
        for (String type : new ArrayList<>(this.overlays.keySet()))
        {
            this.closeOverlay(type, tick);
        }

        for (PovBossBarClip bar : this.bossBars.values())
        {
            end(bar, tick);
        }

        this.bossBars.clear();
        this.chat = end(this.chat, tick);
        this.title = end(this.title, tick);
        this.board = end(this.board, tick);
    }

    private <T extends PovClip> T begin(T clip, int tick)
    {
        clip.tick.set(tick);
        this.recorder.clips.add(clip);

        return clip;
    }

    private static <T extends PovClip> T end(T clip, int tick)
    {
        if (clip != null)
        {
            clip.duration.set(Math.max(1, tick - clip.tick.get()));

            for (KeyframeChannel<?> channel : clip.getChannels())
            {
                channel.simplify();
            }
        }

        return null;
    }

    private void closeOverlay(String type, int tick)
    {
        Overlay overlay = this.overlays.remove(type);

        if (overlay != null)
        {
            end(overlay.clip, tick);

            for (KeyframeChannel<?> channel : PovClip.channelsOf(overlay.effect))
            {
                channel.simplify();
            }
        }
    }

    private Overlay overlay(String type, int tick, boolean active)
    {
        if (!active)
        {
            this.closeOverlay(type, tick);

            return null;
        }

        return this.overlays.computeIfAbsent(type, (key) ->
        {
            PovScreenEffectsClip clip = this.begin(new PovScreenEffectsClip(), tick);

            return new Overlay(clip, clip.effects.add(key));
        });
    }

    private void insert(Overlay overlay, KeyframeChannel<Double> channel, int tick, double value)
    {
        channel.insert(tick - overlay.clip.tick.get(), value);
    }

    private void recordOverlays(int tick, ClientPlayerEntity player, MinecraftClient mc)
    {
        boolean first = mc.options.getPerspective().isFirstPerson();
        boolean spectator = player.isSpectator();

        this.recordVignette(tick, player, mc);

        float frozen = player.getFreezingScale();
        Overlay freeze = this.overlay("freeze", tick, frozen > 0F);

        if (freeze != null)
        {
            this.insert(freeze, freeze.effect.opacity, tick, frozen);
            this.recorder.key(freeze.effect.progress, 0, 0D);
        }

        boolean spyglass = player.isUsingSpyglass();
        boolean pumpkin = player.getInventory().getArmorStack(3).isOf(Blocks.CARVED_PUMPKIN.asItem());

        this.overlay("pumpkin", tick, first && !spyglass && pumpkin);
        this.overlay("spyglass", tick, first && spyglass);
        this.overlay("fire", tick, first && !spectator && player.isOnFire());
        this.overlay("underwater", tick, first && !spectator && player.isSubmergedIn(FluidTags.WATER));

        BlockState state = first && !player.noClip ? PovOverlayInvoker.bbs$getInWallBlockState(player) : null;
        Overlay wall = this.overlay("in_wall", tick, state != null);

        if (wall != null && (wall.effect.item.get() == null || wall.effect.item.get().isEmpty()))
        {
            wall.effect.item.set(new ItemStack(state.getBlock()));
        }

        float nausea = player.nauseaIntensity;
        boolean poisoned = player.hasStatusEffect(StatusEffects.NAUSEA);
        double distortion = mc.options.getDistortionEffectScale().getValue();
        Overlay wobble = this.overlay("nausea", tick, nausea > 0F && distortion > 0D);

        if (wobble != null)
        {
            this.insert(wobble, wobble.effect.strength, tick, nausea * distortion * distortion);
            this.recorder.key(wobble.effect.speed, tick - wobble.clip.tick.get(), poisoned ? 7D : 20D);
        }

        Overlay portal = this.overlay("portal", tick, nausea > 0F && !poisoned);

        if (portal != null)
        {
            this.insert(portal, portal.effect.opacity, tick, nausea);
        }
    }

    private void recordVignette(int tick, ClientPlayerEntity player, MinecraftClient mc)
    {
        Overlay vignette = this.overlay("vignette", tick, MinecraftClient.isFancyGraphicsOrBetter() && mc.inGameHud != null && mc.world != null);

        if (vignette == null)
        {
            return;
        }

        WorldBorder border = mc.world.getWorldBorder();
        double distance = border.getDistanceInsideBorder(player);
        double moving = Math.min(border.getShrinkingSpeed() * border.getWarningTime() * 1000D, Math.abs(border.getSizeLerpTarget() - border.getSize()));
        double limit = Math.max(border.getWarningBlocks(), moving);
        double danger = distance < limit ? Math.max(0D, Math.min(1D, 1D - distance / limit)) : 0D;
        double opacity = danger > 0D ? danger : Math.max(0D, Math.min(1D, mc.inGameHud.vignetteDarkness));

        this.insert(vignette, vignette.effect.opacity, tick, Math.round(opacity * 100D) / 100D);
        this.recorder.key(vignette.effect.color, tick - vignette.clip.tick.get(), new Color(danger > 0D ? 1F : 0F, 0F, 0F, 1F));
    }

    private void recordChat(int tick, MinecraftClient mc)
    {
        TextFieldWidget field = !(mc.currentScreen instanceof SleepingChatScreen) && mc.currentScreen instanceof PovChatScreenAccessor screen ? screen.bbs$getChatField() : null;
        List<ChatHudLine> lines = ((RecapChatAccessor) mc.inGameHud.getChatHud()).bbs$getMessages();
        int limit = Math.min(lines.size(), field == null ? CHAT_LINES : CHAT_LINES_OPEN);
        int now = mc.inGameHud.getTicks();
        int count = 0;

        while (count < limit && (field != null || now - lines.get(count).creationTick() < CHAT_TICKS))
        {
            count += 1;
        }

        if (count == 0 && field == null)
        {
            this.chat = end(this.chat, tick);
            this.shown = -1;
            this.newest = null;

            return;
        }

        if (this.chat == null)
        {
            this.chat = this.begin(new PovChatClip(), tick);
        }

        int rel = tick - this.chat.tick.get();
        ChatHudLine head = count == 0 ? null : lines.get(0);

        if (count != this.shown || head != this.newest)
        {
            StringBuilder text = new StringBuilder();

            for (int i = count - 1; i >= 0; i--)
            {
                if (text.length() > 0)
                {
                    text.append('\n');
                }

                text.append(formatted(lines.get(i).content()).replace('\n', ' '));
            }

            this.recorder.key(this.chat.executed, rel, text.toString());
            this.shown = count;
            this.newest = head;
        }

        this.recorder.key(this.chat.background, rel, field != null);
        this.recorder.key(this.chat.chatText, rel, field == null ? "" : field.getText());
        this.recorder.key(this.chat.cursor, rel, field == null ? 0 : field.getCursor());
    }

    private void recordTitle(int tick, InGameHud hud)
    {
        RecapInGameHudAccessor access = (RecapInGameHudAccessor) hud;
        Text text = access.bbs$getTitle();
        Text bar = access.bbs$getOverlayMessage();
        int remain = text == null ? 0 : access.bbs$getTitleRemainTicks();
        int barRemain = bar == null ? 0 : access.bbs$getOverlayRemaining();

        if (remain <= 0 && barRemain <= 0)
        {
            this.title = end(this.title, tick);

            return;
        }

        if (this.title == null)
        {
            this.title = this.begin(new PovTitleClip(), tick);
        }

        PovTitleClip clip = this.title;
        int rel = tick - clip.tick.get();
        Text subtitle = access.bbs$getSubtitle();

        this.recorder.key(clip.titleText, rel, remain <= 0 ? "" : formatted(text));
        this.recorder.key(clip.subtitleText, rel, remain <= 0 || subtitle == null ? "" : formatted(subtitle));
        this.recorder.key(clip.actionBar, rel, barRemain <= 0 ? "" : formatted(bar));
        this.recorder.key(clip.actionRainbow, rel, barRemain > 0 && access.bbs$isOverlayTinted());

        clip.titleOpacity.insert(rel, titleOpacity(remain, access.bbs$getTitleFadeInTicks(), access.bbs$getTitleStayTicks(), access.bbs$getTitleFadeOutTicks()));
        clip.actionOpacity.insert(rel, (double) Math.max(0F, Math.min(1F, barRemain / ACTION_FADE)));
    }

    static double titleOpacity(int remain, int in, int stay, int out)
    {
        if (remain <= 0)
        {
            return 0D;
        }

        if (remain > out + stay)
        {
            return Math.max(0D, Math.min(1D, (in + stay + out - remain) / (double) Math.max(1, in)));
        }

        return remain <= out ? Math.min(1D, remain / (double) Math.max(1, out)) : 1D;
    }

    private void recordBossBars(int tick, InGameHud hud)
    {
        Map<UUID, ClientBossBar> bars = ((RecapBossBarAccessor) hud.getBossBarHud()).bbs$getBossBars();

        for (UUID id : new ArrayList<>(this.bossBars.keySet()))
        {
            if (!bars.containsKey(id))
            {
                end(this.bossBars.remove(id), tick);
            }
        }

        for (Map.Entry<UUID, ClientBossBar> entry : bars.entrySet())
        {
            ClientBossBar bar = entry.getValue();
            PovBossBarClip clip = this.bossBars.computeIfAbsent(entry.getKey(), (id) -> this.begin(new PovBossBarClip(), tick));
            int rel = tick - clip.tick.get();

            this.recorder.key(clip.name, rel, formatted(bar.getName()));
            this.recorder.key(clip.health, rel, (double) bar.getPercent());
            this.recorder.key(clip.color, rel, bar.getColor().ordinal());
            this.recorder.key(clip.style, rel, bar.getStyle().ordinal());
        }
    }

    private void recordScoreboard(int tick, ClientPlayerEntity player)
    {
        Scoreboard scoreboard = player.getWorld().getScoreboard();
        ScoreboardObjective objective = null;
        Team team = scoreboard.getScoreHolderTeam(player.getNameForScoreboard());

        if (team != null)
        {
            ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(team.getColor());

            objective = slot == null ? null : scoreboard.getObjectiveForSlot(slot);
        }

        if (objective == null)
        {
            objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        }

        if (objective == null)
        {
            this.board = end(this.board, tick);

            return;
        }

        if (this.board == null)
        {
            this.board = this.begin(new PovScoreboardClip(), tick);
        }

        NumberFormat format = objective.getNumberFormatOr(StyledNumberFormat.RED);
        List<ScoreboardEntry> entries = new ArrayList<>(scoreboard.getScoreboardEntries(objective));
        StringBuilder lines = new StringBuilder();

        entries.removeIf(ScoreboardEntry::hidden);
        entries.sort(Comparator.comparing(ScoreboardEntry::value).reversed().thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER));

        for (int i = 0; i < entries.size() && i < BOARD_LINES; i++)
        {
            ScoreboardEntry entry = entries.get(i);

            if (i > 0)
            {
                lines.append('\n');
            }

            lines.append(formatted(Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()), entry.name())))
                .append(' ').append(PovScoreboardClip.SCORE).append(' ')
                .append(formatted(entry.formatted(format)));
        }

        int rel = tick - this.board.tick.get();

        this.recorder.key(this.board.boardTitle, rel, formatted(objective.getDisplayName()));
        this.recorder.key(this.board.boardLines, rel, lines.toString());
    }

    static String formatted(Text text)
    {
        StringBuilder builder = new StringBuilder();
        String[] last = {""};

        text.visit((style, part) ->
        {
            String codes = codes(style);

            if (!codes.equals(last[0]))
            {
                builder.append(Formatting.RESET).append(codes);
                last[0] = codes;
            }

            builder.append(part);

            return Optional.empty();
        }, Style.EMPTY);

        return builder.toString();
    }

    private static String codes(Style style)
    {
        StringBuilder codes = new StringBuilder();

        if (style.getColor() != null)
        {
            Formatting color = nearest(style.getColor().getRgb());

            if (color != Formatting.WHITE)
            {
                codes.append(color);
            }
        }

        if (style.isObfuscated()) codes.append(Formatting.OBFUSCATED);
        if (style.isBold()) codes.append(Formatting.BOLD);
        if (style.isStrikethrough()) codes.append(Formatting.STRIKETHROUGH);
        if (style.isUnderlined()) codes.append(Formatting.UNDERLINE);
        if (style.isItalic()) codes.append(Formatting.ITALIC);

        return codes.toString();
    }

    static Formatting nearest(int rgb)
    {
        Formatting best = Formatting.WHITE;
        long distance = Long.MAX_VALUE;

        for (Formatting formatting : Formatting.values())
        {
            Integer color = formatting.getColorValue();

            if (color == null)
            {
                continue;
            }

            long r = (color >> 16 & 0xFF) - (rgb >> 16 & 0xFF);
            long g = (color >> 8 & 0xFF) - (rgb >> 8 & 0xFF);
            long b = (color & 0xFF) - (rgb & 0xFF);
            long d = r * r + g * g + b * b;

            if (d < distance)
            {
                distance = d;
                best = formatting;
            }
        }

        return best;
    }
}
