package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UICatalystPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.motion.UIMMotionPanel;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureManagerPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.recap.UIRecapPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.utility.audio.UIAudioEditorPanel;
import mchorse.bbs_mod.ui.utils.BrandLogo;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class UICentralHubScreen extends UIElement
{
    private static final int STUDIOS = 4;
    private static final int STAGE_MAX_W = 600;
    private static final int STAGE_MAX_H = 220;
    private static final int STAGE_MIN_H = 120;
    private static final int HEADER_H = 92;
    private static final int GAP = 4;
    private static final int PILL_W = 108;
    private static final int PILL_H = 22;
    private static final int PILL_GAP = 8;
    private static final float GROWTH = 0.55F;
    private static final float SLANT = 0.1F;
    private static final int MARK_SIZE = 156;
    private static final int MARK_STRIP = 2;

    private static final int[] PILL_CORNER = {6, 4, 2, 1, 1};

    private static final int SURFACE = 0xf0111822;
    private static final int SURFACE_HOVER = 0xf0162230;
    private static final int BORDER = 0xff2a3140;

    private static final int DIMMED = Colors.setA(Colors.WHITE, 0.7F);
    private static final int MUTED = Colors.setA(Colors.WHITE, 0.5F);

    private record Card(IKey name, IKey description, Icon icon, Class<? extends UIDashboardPanel> panel, List<Badge> badges)
    {}

    private record Badge(IKey label, int color)
    {}

    private static final Badge NEW = new Badge(UIKeys.CENTRAL_HUB_BADGE_NEW, 0);
    private static final Badge BETA = new Badge(IKey.constant("BETA"), 0xffd98a1f);
    private static final Badge ALPHA = new Badge(IKey.constant("ALPHA"), 0xffd23f52);

    private static final List<Card> CARDS = List.of(
        new Card(UIKeys.CENTRAL_HUB_CARD_FILMS_TITLE, UIKeys.CENTRAL_HUB_CARD_FILMS_DESC, Icons.FILM, UIFilmPanel.class, List.of()),
        new Card(UIKeys.CENTRAL_HUB_CARD_CATALYST_TITLE, UIKeys.CENTRAL_HUB_CARD_CATALYST_DESC, Icons.CATALYST_STUDIO, UICatalystPanel.class, List.of(NEW)),
        new Card(UIKeys.CENTRAL_HUB_CARD_MMOTION_TITLE, UIKeys.CENTRAL_HUB_CARD_MMOTION_DESC, Icons.MMOTION_STUDIO, UIMMotionPanel.class, List.of(NEW, BETA)),
        new Card(UIKeys.CENTRAL_HUB_CARD_RECAP_TITLE, UIKeys.CENTRAL_HUB_CARD_RECAP_DESC, Icons.RECAP_STUDIO, UIRecapPanel.class, List.of(NEW, ALPHA)),
        new Card(UIKeys.CENTRAL_HUB_CARD_PARTICLES_TITLE, UIKeys.CENTRAL_HUB_CARD_PARTICLES_DESC, Icons.PARTICLE, UIParticleSchemePanel.class, List.of()),
        new Card(UIKeys.CENTRAL_HUB_CARD_MODELS_TITLE, UIKeys.CENTRAL_HUB_CARD_MODELS_DESC, Icons.POSE, UIModelEditorPanel.class, List.of()),
        new Card(UIKeys.CENTRAL_HUB_CARD_AUDIO_TITLE, UIKeys.CENTRAL_HUB_CARD_AUDIO_DESC, Icons.SOUND, UIAudioEditorPanel.class, List.of()),
        new Card(UIKeys.CENTRAL_HUB_CARD_TEXTURE_TITLE, UIKeys.CENTRAL_HUB_CARD_TEXTURE_DESC, Icons.MATERIAL, UITextureManagerPanel.class, List.of())
    );

    public static List<Class<? extends UIDashboardPanel>> workspaces()
    {
        List<Class<? extends UIDashboardPanel>> out = new ArrayList<>();

        for (Card card : CARDS)
        {
            out.add(card.panel());
        }

        return out;
    }

    private static int inset(int[] corner, int row)
    {
        return row >= 0 && row < corner.length ? corner[row] : 0;
    }

    private static int shift(int[] rect, int row)
    {
        if (MinecraftTheme.on())
        {
            return 0;
        }

        return Math.round(rect[4] * (rect[3] - 1 - row) / (float) (rect[3] - 1));
    }

    private static boolean contains(int[] rect, int mouseX, int mouseY)
    {
        if (mouseY < rect[1] || mouseY >= rect[1] + rect[3])
        {
            return false;
        }

        int left = rect[0] + (rect[4] == 0 ? 0 : shift(rect, mouseY - rect[1]));

        return mouseX >= left && mouseX < left + rect[2];
    }

    private static int mix(int from, int to, float factor)
    {
        int result = 0;

        for (int bits = 0; bits < 32; bits += 8)
        {
            int a = from >>> bits & 0xff;
            int b = to >>> bits & 0xff;

            result |= Math.round(a + (b - a) * factor) << bits;
        }

        return result;
    }

    private static Card cardOf(Class<? extends UIDashboardPanel> panel)
    {
        for (Card card : CARDS)
        {
            if (card.panel() == panel)
            {
                return card;
            }
        }

        return null;
    }

    public static boolean requiresWorld(Class<? extends UIDashboardPanel> panel)
    {
        return panel == UIFilmPanel.class
            || panel == mchorse.bbs_mod.ui.morphing.UIMorphingPanel.class
            || panel == mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel.class;
    }

    public static boolean isDisabled(Class<? extends UIDashboardPanel> panel)
    {
        return panel == UIMMotionPanel.class;
    }

    public static boolean isLocked(Class<? extends UIDashboardPanel> panel)
    {
        return isDisabled(panel) || requiresWorld(panel) && MinecraftClient.getInstance().world == null;
    }

    public static IKey lockReason(Class<? extends UIDashboardPanel> panel)
    {
        return L10n.lang(isDisabled(panel) ? "bbs.hub.locked.disabled" : "bbs.hub.locked.world_required");
    }

    public static boolean isWorkspace(Class<? extends UIDashboardPanel> panel)
    {
        return cardOf(panel) != null;
    }

    public static IKey nameOf(Class<? extends UIDashboardPanel> panel)
    {
        Card card = cardOf(panel);

        return card == null ? IKey.constant(panel.getSimpleName()) : card.name();
    }

    public static IKey descriptionOf(Class<? extends UIDashboardPanel> panel)
    {
        Card card = cardOf(panel);

        return card == null ? IKey.EMPTY : card.description();
    }

    public static Icon iconOf(Class<? extends UIDashboardPanel> panel)
    {
        Card card = cardOf(panel);

        return card == null ? Icons.FOLDER : card.icon();
    }

    private final LandingBackdrop backdrop = new LandingBackdrop();
    private final Consumer<Class<? extends UIDashboardPanel>> picker;

    private final List<int[]> rects = new ArrayList<>();
    private final float[] grow = new float[STUDIOS];
    private long lastFrame;

    private HubChangelog changelog;
    private final int[] creditsRect = new int[4];
    private Class<? extends UIDashboardPanel> lockedHover;
    private boolean changelogChecked;

    public UICentralHubScreen(Consumer<Class<? extends UIDashboardPanel>> picker)
    {
        this.picker = picker;
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.changelog != null)
        {
            this.changelog.mouseScrolled(context);

            return true;
        }

        return false;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.changelog != null)
        {
            this.changelog.mouseClicked(context);

            return true;
        }

        if (context.mouseButton == 0 && context.mouseX >= this.creditsRect[0] && context.mouseX < this.creditsRect[2] && context.mouseY >= this.creditsRect[1] && context.mouseY < this.creditsRect[3])
        {
            UICinematicCredits.open(context);

            return true;
        }

        if (context.mouseButton != 0 || !this.area.isInside(context))
        {
            return false;
        }

        for (int i = 0; i < this.rects.size(); i++)
        {
            if (contains(this.rects.get(i), context.mouseX, context.mouseY))
            {
                if (isLocked(CARDS.get(i).panel()))
                {
                    context.notifyError(lockReason(CARDS.get(i).panel()));

                    return true;
                }

                this.picker.accept(CARDS.get(i).panel());

                return true;
            }
        }

        return true;
    }

    private void renderClassicList(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        Area a = this.area;
        int row = 22;
        int y = a.y + 24;

        context.batcher.box(a.x, a.y, a.ex(), a.ey(), ClassicTheme.BODY);
        ClassicTheme.header(context.batcher, a, 20);
        context.batcher.text(UIKeys.CENTRAL_HUB_TITLE.get(), a.x + 6, a.y + (20 - font.getHeight()) / 2, Colors.WHITE, true);

        this.rects.clear();

        for (int i = 0; i < 4; i++)
        {
            this.creditsRect[i] = 0;
        }

        for (int i = 0; i < CARDS.size(); i++)
        {
            Card card = CARDS.get(i);
            int[] rect = {a.x + 4, y, a.w - 8, row - 2, 0};
            boolean locked = isLocked(card.panel());
            boolean hover = contains(rect, context.mouseX, context.mouseY);

            this.rects.add(rect);

            ClassicTheme.row(context.batcher, rect[0], rect[1], rect[2], rect[3], false, hover, false);
            context.batcher.icon(card.icon(), locked ? 0x66ffffff : Colors.WHITE, rect[0] + 4, rect[1] + rect[3] / 2, 0F, 0.5F);

            String name = card.name().get();
            int nameX = rect[0] + 26;
            int nameW = font.getWidth(name);

            context.batcher.text(name, nameX, rect[1] + (rect[3] - font.getHeight()) / 2 + 1, hover ? 0xffffffa0 : (locked ? 0xff777777 : Colors.WHITE), true);

            String description = font.limitToWidth(card.description().get(), Math.max(0, rect[2] - 26 - nameW - 24));

            context.batcher.text(description, nameX + nameW + 12, rect[1] + (rect[3] - font.getHeight()) / 2 + 1, 0xff888888, false);

            if (hover && locked)
            {
                this.lockedHover = card.panel();
            }

            y += row;
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (ClassicTheme.on())
        {
            this.renderClassicList(context);
        }
        else
        {
            this.backdrop.render(context, this.area);

            int primary = Colors.A100 | BBSSettings.primaryColor.get();
            int cx = this.area.mx();

            int stageW = Math.min(STAGE_MAX_W, this.area.w - 60);
            int stageH = Math.max(STAGE_MIN_H, Math.min(STAGE_MAX_H, this.area.h - HEADER_H - PILL_H - 54));
            int spare = this.area.h - HEADER_H - stageH - PILL_H - 40;
            int top = this.area.y + Math.max(0, spare / 3);

            this.renderHeader(context, cx, top + 8);
            this.rects.clear();
            this.layoutStage(cx, top + HEADER_H, stageW, stageH);
            this.animate(context);

            for (int i = 0; i < STUDIOS; i++)
            {
                this.renderColumn(context, CARDS.get(i), this.rects.get(i), this.grow[i], primary);
            }

            this.renderTools(context, cx, top + HEADER_H + stageH + 14, stageW, primary);

            String credits = mchorse.bbs_mod.l10n.L10n.lang("bbs.credits.link").get();
            int creditsW = context.batcher.getFont().getWidth(credits);
            int creditsX = this.area.mx() - creditsW / 2;
            int creditsY = this.area.ey() - 16;
            boolean creditsHover = context.mouseX >= creditsX - 4 && context.mouseX < creditsX + creditsW + 4 && context.mouseY >= creditsY - 3 && context.mouseY < creditsY + 12;

            context.batcher.text(credits, creditsX, creditsY, creditsHover ? Colors.WHITE : MUTED, false);
            this.creditsRect[0] = creditsX - 4;
            this.creditsRect[1] = creditsY - 3;
            this.creditsRect[2] = creditsX + creditsW + 4;
            this.creditsRect[3] = creditsY + 12;
        }

        if (this.lockedHover != null)
        {
            IKey reason = lockReason(this.lockedHover);

            this.lockedHover = null;

            FontRenderer lockFont = context.batcher.getFont();
            List<String> lines = lockFont.wrap(reason.get(), 220);
            int tw = 0;

            for (String line : lines)
            {
                tw = Math.max(tw, lockFont.getWidth(line));
            }

            int th = lines.size() * (lockFont.getHeight() + 2) + 6;
            int tx = Math.min(context.mouseX + 10, this.area.ex() - tw - 12);
            int ty = Math.min(context.mouseY + 12, this.area.ey() - th - 2);

            context.batcher.box(tx, ty, tx + tw + 10, ty + th, 0xF0101420);
            context.batcher.outline(tx, ty, tx + tw + 10, ty + th, Colors.setA(Colors.WHITE, 0.25F));

            for (int i = 0; i < lines.size(); i++)
            {
                context.batcher.text(lines.get(i), tx + 5, ty + 4 + i * (lockFont.getHeight() + 2), Colors.WHITE, false);
            }
        }

        if (!this.changelogChecked)
        {
            this.changelogChecked = true;

            if (HubChangelog.shouldShow())
            {
                this.changelog = new HubChangelog();
            }
        }

        if (this.changelog != null)
        {
            this.changelog.render(context, this.area);

            if (this.changelog.isGone())
            {
                this.changelog = null;
            }
        }
    }

    private void renderHeader(UIContext context, int cx, int y)
    {
        FontRenderer font = context.batcher.getFont();
        String subtitle = UIKeys.CENTRAL_HUB_TITLE.get().toUpperCase(Locale.ROOT);
        int spacing = 3;
        int width = -spacing;

        BrandLogo.render(context, cx - 16, y, 32);
        this.scaledText(context, "BBS CS", cx, y + 38, 2F, Colors.WHITE);

        for (int i = 0; i < subtitle.length(); i++)
        {
            width += font.getWidth(String.valueOf(subtitle.charAt(i))) + spacing;
        }

        int x = cx - width / 2;

        for (int i = 0; i < subtitle.length(); i++)
        {
            String letter = String.valueOf(subtitle.charAt(i));

            context.batcher.text(letter, x, y + 60, MUTED, false);

            x += font.getWidth(letter) + spacing;
        }
    }

    private void layoutStage(int cx, int y, int stageW, int stageH)
    {
        int slant = Math.round(stageH * SLANT);
        float total = 0F;

        for (float value : this.grow)
        {
            total += 1F + GROWTH * value;
        }

        float unit = (stageW - GAP * (STUDIOS - 1)) / total;
        float x = cx - (stageW + slant) / 2F;

        for (int i = 0; i < STUDIOS; i++)
        {
            float width = unit * (1F + GROWTH * this.grow[i]);

            this.rects.add(new int[] {Math.round(x), y, Math.round(x + width) - Math.round(x), stageH, slant});

            x += width + GAP;
        }
    }

    private void animate(UIContext context)
    {
        long now = System.nanoTime();
        float delta = Math.min(0.1F, (now - this.lastFrame) / 1_000_000_000F);
        float factor = 1F - (float) Math.exp(-delta * 14F);
        boolean active = this.changelog == null && this.area.isInside(context);

        this.lastFrame = now;

        for (int i = 0; i < STUDIOS; i++)
        {
            float target = active && contains(this.rects.get(i), context.mouseX, context.mouseY) ? 1F : 0F;

            this.grow[i] += (target - this.grow[i]) * factor;
        }
    }

    private void renderColumn(UIContext context, Card card, int[] rect, float grow, int primary)
    {
        int x = rect[0];
        int y = rect[1];
        int w = rect[2];
        int h = rect[3];
        int surface = mix(SURFACE, SURFACE_HOVER, grow);
        int glow = mix(surface, Colors.setA(primary, 1F), 0.24F * grow);
        int border = mix(BORDER, primary, grow);
        boolean xp = NostalgiaTheme.on();
        if (xp)
        {
            surface = mix(0xfff7f5ee, 0xffffffff, grow);
            glow = mix(surface, 0xfffbe9c4, grow);
            border = mix(NostalgiaTheme.FIELD_LINE, 0xffe5a02a, grow);
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.dirt(context.batcher, x, y, x + w, y + h, 0.24F + 0.18F * grow);
            MinecraftTheme.frame(context.batcher, x, y, x + w, y + h, grow > 0.5F);
        }

        for (int row = 0; !MinecraftTheme.on() && row < h; row++)
        {
            int left = x + shift(rect, row);
            boolean edge = row == 0 || row == h - 1;
            float depth = Math.max(0F, (row / (float) h - 0.3F) / 0.7F);

            context.batcher.box(left, y + row, left + w, y + row + 1, edge ? border : mix(surface, glow, depth));
            context.batcher.box(left, y + row, left + 1, y + row + 1, border);
            context.batcher.box(left + w - 1, y + row, left + w, y + row + 1, border);

            for (int ring = 1; !xp && grow > 0.05F && ring <= 5; ring++)
            {
                int halo = Colors.setA(primary, 0.3F * grow * (1F - ring / 6F));

                context.batcher.box(left - ring, y + row, left - ring + 1, y + row + 1, halo);
                context.batcher.box(left + w + ring - 1, y + row, left + w + ring, y + row + 1, halo);
            }
        }

        this.renderWatermark(context, card.icon(), rect, grow);
        this.renderColumnText(context, card, rect, grow);
        renderBadges(context, card.panel(), x + (MinecraftTheme.on() ? 0 : rect[4]) + w - 6 - badgesWidth(context, card), y + 6, primary);

        if (isLocked(card.panel()))
        {
            for (int row = 1; row < h - 1; row++)
            {
                int left = x + shift(rect, row);

                context.batcher.box(left + 1, y + row, left + w - 1, y + row + 1, xp ? 0x70a8a8a8 : 0x80000000);
            }

            context.batcher.icon(Icons.LOCKED, Colors.WHITE, x + shift(rect, h / 2) + w / 2, y + h / 2, 0.5F, 0.5F);

            if (contains(rect, context.mouseX, context.mouseY))
            {
                this.lockedHover = card.panel();
            }
        }
    }

    private void renderWatermark(UIContext context, Icon icon, int[] rect, float grow)
    {
        Texture texture = BBSModClient.getTextures().getTexture(icon.texture);
        int iconX = rect[0] + rect[4] / 2 - 30;
        int iconY = rect[1] - 14;
        int end = Math.min(rect[1] + rect[3] - 1, iconY + MARK_SIZE);
        float scale = icon.w / (float) MARK_SIZE;

        for (int y = rect[1] + 1; y < end; y += MARK_STRIP)
        {
            int left = rect[0] + shift(rect, y - rect[1]);
            int from = Math.max(left + 1, iconX);
            int to = Math.min(left + rect[2] - 1, iconX + MARK_SIZE);
            float fade = Math.min(1F, (iconY + MARK_SIZE - y) / (MARK_SIZE * 0.6F));
            float alpha = (0.17F + 0.23F * grow) * fade;

            if (to > from && alpha > 0.01F)
            {
                context.batcher.texturedBox(texture, Colors.setA(NostalgiaTheme.on() ? 0x7f9db9 : Colors.WHITE, alpha), from, y, to - from, MARK_STRIP,
                    icon.x + (from - iconX) * scale, icon.y + (y - iconY) * scale,
                    icon.x + (to - iconX) * scale, icon.y + (y + MARK_STRIP - iconY) * scale,
                    icon.textureW, icon.textureH);
            }
        }
    }

    private void renderColumnText(UIContext context, Card card, int[] rect, float grow)
    {
        FontRenderer font = context.batcher.getFont();
        String name = "§l" + card.name().get();
        int w = rect[2];
        int nameY = rect[1] + rect[3] - 24 - Math.round(32F * grow);
        int center = rect[0] + shift(rect, nameY - rect[1]) + w / 2;

        context.batcher.text(name, center - font.getWidth(name) / 2, nameY, Colors.WHITE, false);

        if (grow < 0.15F)
        {
            return;
        }

        List<String> lines = font.wrap(card.description().get(), w - 16);
        int color = Colors.setA(Colors.WHITE, 0.8F * grow);

        for (int i = 0; i < Math.min(3, lines.size()); i++)
        {
            int lineY = nameY + 15 + i * (font.getHeight() + 2);

            if (lineY + font.getHeight() < rect[1] + rect[3])
            {
                int lineCenter = rect[0] + shift(rect, lineY - rect[1]) + w / 2;

                context.batcher.text(lines.get(i), lineCenter - font.getWidth(lines.get(i)) / 2, lineY, color, false);
            }
        }
    }

    private static int badgesWidth(UIContext context, Card card)
    {
        FontRenderer font = context.batcher.getFont();
        int width = -3;

        for (Badge badge : card.badges())
        {
            width += font.getWidth(badge.label().get()) + 9;
        }

        return width;
    }

    public static void renderBadges(UIContext context, Class<? extends UIDashboardPanel> panel, int x, int y, int primary)
    {
        FontRenderer font = context.batcher.getFont();
        Card card = cardOf(panel);

        if (card == null)
        {
            return;
        }

        for (Badge badge : card.badges())
        {
            String label = badge.label().get();
            int width = font.getWidth(label) + 6;

            context.batcher.box(x, y, x + width, y + font.getHeight() + 3, badge.color() == 0 ? primary : badge.color());
            context.batcher.text(label, x + 3, y + 2, Colors.WHITE, false);

            x += width + 3;
        }
    }

    private void renderTools(UIContext context, int cx, int y, int stageW, int primary)
    {
        int count = CARDS.size() - STUDIOS;
        int width = Math.min(PILL_W, (stageW - PILL_GAP * (count - 1)) / count);
        int x = cx - (width * count + PILL_GAP * (count - 1)) / 2;

        for (int i = 0; i < count; i++)
        {
            int[] rect = new int[] {x + i * (width + PILL_GAP), y, width, PILL_H, 0};

            this.rects.add(rect);
            this.renderPill(context, CARDS.get(STUDIOS + i), rect, primary);
        }
    }

    private void renderPill(UIContext context, Card card, int[] rect, int primary)
    {
        FontRenderer font = context.batcher.getFont();
        boolean hover = this.area.isInside(context) && contains(rect, context.mouseX, context.mouseY);
        int x = rect[0];
        int y = rect[1];
        int ex = x + rect[2];
        int border = hover ? primary : BORDER;

        if (MinecraftTheme.on())
        {
            MinecraftTheme.button(context.batcher, new mchorse.bbs_mod.ui.utils.Area(x, y, rect[2], PILL_H), false, hover);
        }

        for (int row = 0; !MinecraftTheme.on() && row < PILL_H; row++)
        {
            int mirrored = PILL_H - 1 - row;
            int side = Math.max(inset(PILL_CORNER, row), inset(PILL_CORNER, mirrored));
            int before = Math.max(inset(PILL_CORNER, row - 1), inset(PILL_CORNER, mirrored - 1));
            int step = Math.max(1, before - side);
            boolean edge = row == 0 || mirrored == 0;

            context.batcher.box(x + side, y + row, ex - side, y + row + 1, edge ? border : hover ? SURFACE_HOVER : SURFACE);

            if (!edge)
            {
                context.batcher.box(x + side, y + row, x + side + step, y + row + 1, border);
                context.batcher.box(ex - side - step, y + row, ex - side, y + row + 1, border);
            }
        }

        String name = card.name().get();
        int content = 16 + 5 + font.getWidth(name);
        int start = x + (rect[2] - content) / 2;

        context.batcher.icon(card.icon(), Colors.WHITE, start, y + 3);
        context.batcher.text(name, start + 21, y + (PILL_H - font.getHeight()) / 2 + 1, hover ? Colors.WHITE : DIMMED, false);
    }

    private void scaledText(UIContext context, String text, int cx, int y, float scale, int color)
    {
        MatrixStack stack = context.batcher.getContext().getMatrices();
        int width = context.batcher.getFont().getWidth(text);

        stack.push();
        stack.translate(cx - width * scale / 2F, y, 0F);
        stack.scale(scale, scale, 1F);

        context.batcher.text(text, 0, 0, color, true);

        stack.pop();
    }
}
