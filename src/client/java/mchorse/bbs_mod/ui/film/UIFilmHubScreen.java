package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.ui.dashboard.panels.landing.UIScopeToggle;
import mchorse.bbs_mod.ui.dashboard.panels.landing.StudioSidebar;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.film.tutorials.TutorialFilms;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueRecentData;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.landing.LandingBackdrop;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UILandingScreen;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UIRecentDataList;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIHubCreateButton;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.ui.utils.resizers.layout.GridResizer;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class UIFilmHubScreen extends UILandingScreen
{
    private static final int CLASSIC_ROW = 20;
    private static final Map<String, Texture> THUMBNAILS = new HashMap<>();
    private static final Set<String> FAILED_THUMBNAILS = new HashSet<>();

    private final UIFilmPanel filmPanel;
    private final LandingBackdrop backdrop = new LandingBackdrop();
    private final UIElement card;
    private final UIElement searchContainer;
    private UIHubCreateButton createBtn;
    private StudioSidebar sidebar;
    private UIScopeToggle scope;
    private final UITextbox searchBox;
    private final UIElement projectsPanel;
    private final UILabel recentTitle;
    private final UIScrollView cardsScroll;
    private final GridResizer cardsGrid;

    private Set<String> known;
    private String searchQuery = "";

    private final UIElement tutorialsPanel;
    private final UIScrollView tutorialsList;
    private final UIIcon openFolderBtn;
    private final UIIcon refreshBtn;
    private final UILabel tutorialsTitle;

    public UIFilmHubScreen(UIFilmPanel filmPanel)
    {
        super(filmPanel);

        this.filmPanel = filmPanel;
        this.removeAll();

        this.add(new UIRenderable(this::renderBackdrop));

        this.card = new UIElement();
        this.card.relative(this).wh(1F, 1F);

        this.sidebar = new StudioSidebar(UIFilmPanel.class);
        this.sidebar.relative(this.card).w(180).h(1F);

        this.searchContainer = new UIElement();
        this.searchContainer.relative(this.card).x(14).y(134).w(132).h(22);

        this.searchBox = new UITextbox(this::onSearchChanged).placeholder(UIKeys.FILM_HUB_SEARCH);
        this.searchBox.background(false);
        this.searchBox.relative(this.searchContainer).x(24).y(0).w(1F, -30).h(1F);

        this.createBtn = new UIHubCreateButton(UIKeys.FILM_HUB_CREATE_FILM, (b) -> this.filmPanel.addNewData(this.getContext()));
        this.createBtn.relative(this.card).x(14).y(104).w(132).h(24);

        this.searchContainer.add(new UIRenderable((context) ->
        {
            Area a = this.searchContainer.area;
            int bg = 0xd010141e;
            int border = this.searchBox.isFocused() ? (Colors.A100 | BBSSettings.primaryColor.get()) : 0x38ffffff;

            if (ClassicTheme.on())
            {
                ClassicTheme.textbox(context.batcher, a, this.searchBox.isFocused());

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.textbox(context.batcher, a, this.searchBox.isFocused());
            }
            else
            {
                context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 6, Colors.A50, 0);
            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);
            }
            context.batcher.icon(Icons.SEARCH, 0x80ffffff, a.x + 6, a.my(), 0F, 0.5F);
        }));

        this.searchContainer.add(this.searchBox);

        this.projectsPanel = new UIElement()
        {
            @Override
            protected boolean subMouseScrolled(UIContext context)
            {
                if (this.area.isInside(context) && context.mouseWheel != 0)
                {
                    double speed = cardsScroll.scroll.scrollSpeed * BBSSettings.scrollingSensitivity.get();
                    cardsScroll.scroll.scrollBy((int) (-Math.copySign(speed, context.mouseWheel)));
                    return true;
                }

                return false;
            }
        };
        this.projectsPanel.relative(this.card).x(184).y(10).w(1F, -196).h(1F, -20);
        this.recentTitle = UI.label(UIKeys.FILM_HUB_RECENT_PROJECTS).color(Colors.setA(Colors.WHITE, 0.65F));
        this.recentTitle.labelAnchor(0, 0.5F);
        this.recentTitle.relative(this.projectsPanel).xy(128, 4).w(1F, -184).h(16);

        this.openFolderBtn = new UIIcon(Icons.FOLDER, (b) -> UIUtils.openFolder(BBSMod.getFilms().getFolder()));
        this.openFolderBtn.tooltip(UIKeys.HUB_OPEN_FOLDER);
        this.openFolderBtn.relative(this.projectsPanel).x(1F, -44).y(4).wh(18, 18);

        this.refreshBtn = new UIIcon(Icons.REFRESH, (b) -> this.refresh());
        this.refreshBtn.tooltip(UIKeys.HUB_REFRESH);
        this.refreshBtn.relative(this.projectsPanel).x(1F, -22).y(4).wh(18, 18);

        this.cardsScroll = new UIScrollView();
        this.cardsScroll.relative(this.projectsPanel).x(6).y(24).w(1F, -12).h(1F, -30);
        this.cardsScroll.scroll.scrollSpeed = 24;
        this.cardsScroll.scroll.scrollItemSize = 1;
        this.cardsGrid = this.cardsScroll.grid(8);
        this.cardsGrid.padding(4);
        this.cardsGrid.center();
        this.cardsGrid.scroll();
        this.cardsGrid.width(136).height(108);

        this.scope = new UIScopeToggle(this::refresh);
        this.scope.relative(this.projectsPanel).xy(8, 4).wh(112, 16);

        this.projectsPanel.add(this.scope, this.recentTitle, this.openFolderBtn, this.refreshBtn, this.cardsScroll);
        this.projectsPanel.add(new UIRenderable(this::renderEmptyHint));

        this.tutorialsPanel = new UIElement();
        this.tutorialsPanel.relative(this.card).x(10).y(164).w(140).h(1F, -172);
        this.tutorialsTitle = UI.label(UIKeys.FILM_TUTORIALS_TITLE).color(Colors.setA(Colors.WHITE, 0.65F));

        this.tutorialsTitle.labelAnchor(0, 0.5F);
        this.tutorialsTitle.tooltip(UIKeys.FILM_TUTORIALS_HINT);
        this.tutorialsTitle.relative(this.tutorialsPanel).xy(10, 5).w(1F, -20).h(16);

        this.tutorialsList = new UIScrollView();
        this.tutorialsList.relative(this.tutorialsPanel).x(4).y(24).w(1F, -8).h(1F, -28);
        this.tutorialsList.column(3).vertical().stretch().scroll().padding(2);

        for (TutorialFilms.Tutorial tutorial : TutorialFilms.all())
        {
            this.tutorialsList.add(new UITutorialRow(this, tutorial));
        }

        this.tutorialsPanel.add(this.tutorialsTitle, this.tutorialsList);

        this.card.add(this.sidebar, this.searchContainer, this.createBtn, this.tutorialsPanel, this.projectsPanel);
        this.add(this.card);

        this.refresh();
    }

    @Override
    public UIElement getCard()
    {
        return this.card;
    }

    private void onSearchChanged(String query)
    {
        this.searchQuery = query == null ? "" : query.trim();
        this.refresh();
    }

    @Override
    public void setVisible(boolean visible)
    {
        boolean wasVisible = this.isVisible();
        super.setVisible(visible);

        if (visible && !wasVisible)
        {
            this.refresh();
            this.filmPanel.requestNames();
        }
    }

    @Override
    public void fillNames(Collection<String> names)
    {
        this.known = new HashSet<>(names);
        this.refresh();
    }

    public void refresh()
    {
        FAILED_THUMBNAILS.clear();
        this.cardsScroll.removeAll();

        List<ValueRecentData.Entry> recentList = BBSSettings.recentData.get("films");
        Map<String, Long> recentTimes = new HashMap<>();

        for (ValueRecentData.Entry entry : recentList)
        {
            recentTimes.put(entry.id, entry.time);
        }

        this.recentTitle.label = this.searchQuery.isEmpty() ? IKey.EMPTY : UIKeys.HUB_SEARCHING.format(this.searchQuery);

        Set<String> candidates = new LinkedHashSet<>();

        if (this.searchQuery.isEmpty())
        {
            if (this.scope.isRecent(!recentList.isEmpty()) || this.known == null)
            {
                for (ValueRecentData.Entry entry : recentList)
                {
                    if (this.known == null || this.known.contains(entry.id))
                    {
                        candidates.add(entry.id);
                    }
                }
            }
            else
            {
                this.known.stream().sorted(String.CASE_INSENSITIVE_ORDER).forEach(candidates::add);
            }
        }
        else
        {
            String q = this.searchQuery.toLowerCase();

            for (ValueRecentData.Entry entry : recentList)
            {
                if (entry.id.toLowerCase().contains(q))
                {
                    candidates.add(entry.id);
                }
            }

            if (this.known != null)
            {
                for (String id : this.known)
                {
                    if (id.toLowerCase().contains(q))
                    {
                        candidates.add(id);
                    }
                }
            }
        }

        for (String filmId : candidates)
        {
            long time = recentTimes.getOrDefault(filmId, 0L);
            this.cardsScroll.add(new UIFilmCard(this, filmId, time));
        }

        this.updateGridCentering();
        this.cardsScroll.resize();
        this.updateGridCentering();
        this.cardsScroll.scroll.clamp();
    }

    private void updateGridCentering()
    {
        boolean classic = ClassicTheme.on();
        int cardW = classic ? Math.max(40, this.cardsScroll.area.w - 8) : 136;
        int cardH = classic ? CLASSIC_ROW : 108;
        int gap = classic ? 0 : 8;

        this.cardsGrid.margin = gap;
        this.cardsGrid.width(cardW).height(cardH);

        int scrollW = Math.max(cardW, this.cardsScroll.area.w);
        int cols = Math.max(1, (scrollW + gap) / (cardW + gap));
        int totalW = cols * cardW + (cols - 1) * gap;
        int padX = Math.max(4, (scrollW - totalW) / 2);

        this.cardsGrid.padding(padX, 4);

        int count = this.cardsScroll.getChildren().size();
        int rows = count == 0 ? 0 : (count + cols - 1) / cols;
        int totalH = rows == 0 ? 0 : rows * cardH + (rows - 1) * gap + 8;

        this.cardsScroll.scroll.scrollItemSize = 1;
        this.cardsScroll.scroll.setSize(totalH);
        this.cardsScroll.scroll.clamp();
    }

    private void renderBackdrop(UIContext context)
    {
        if (!ClassicTheme.on())
        {
            this.backdrop.render(context, this.area);

            return;
        }

        Area a = this.area;
        FontRenderer font = context.batcher.getFont();
        String title = UICentralHubScreen.nameOf(UIFilmPanel.class).get();

        context.batcher.box(a.x, a.y, a.ex(), a.ey(), ClassicTheme.BODY);
        ClassicTheme.header(context.batcher, a, CLASSIC_ROW);
        context.batcher.text(title, a.x + 6, a.y + (CLASSIC_ROW - font.getHeight()) / 2, Colors.WHITE, true);
    }

    private void layoutClassic()
    {
        this.sidebar.setVisible(false);
        this.recentTitle.setVisible(false);

        this.searchContainer.relative(this.card).x(4).y(24).w(1F, -428).h(CLASSIC_ROW);
        this.searchBox.relative(this.searchContainer).x(4).y(0).w(1F, -8).h(1F);
        this.createBtn.relative(this.card).x(1F, -304).y(24).w(300).h(CLASSIC_ROW);
        this.projectsPanel.relative(this.card).x(4).y(24).w(1F, -312).h(1F, -28);
        this.scope.relative(this.projectsPanel).x(1F, -112).y(0).wh(112, CLASSIC_ROW);
        this.cardsScroll.relative(this.projectsPanel).x(0).y(24).w(1F).h(1F, -24);
        this.openFolderBtn.relative(this.card).x(1F, -44).y(0).wh(CLASSIC_ROW, CLASSIC_ROW);
        this.refreshBtn.relative(this.card).x(1F, -22).y(0).wh(CLASSIC_ROW, CLASSIC_ROW);
        this.tutorialsPanel.relative(this.card).x(1F, -304).y(52).w(300).h(1F, -56);
        this.tutorialsTitle.relative(this.tutorialsPanel).xy(6, 0).w(1F, -6).h(CLASSIC_ROW);
        this.tutorialsList.relative(this.tutorialsPanel).x(0).y(22).w(1F).h(1F, -22);
    }

    private void layoutModern(int side, int inner)
    {
        this.sidebar.setVisible(true);
        this.recentTitle.setVisible(true);

        this.sidebar.w(side);
        this.searchContainer.relative(this.card).x(14).y(134).w(inner).h(22);
        this.searchBox.relative(this.searchContainer).x(24).y(0).w(1F, -30).h(1F);
        this.createBtn.relative(this.card).x(14).y(104).w(inner).h(24);
        this.projectsPanel.relative(this.card).x(side + 4).y(10).w(1F, -(side + 16)).h(1F, -20);
        this.scope.relative(this.projectsPanel).xy(8, 4).wh(112, 16);
        this.cardsScroll.relative(this.projectsPanel).x(6).y(24).w(1F, -12).h(1F, -30);
        this.openFolderBtn.relative(this.projectsPanel).x(1F, -44).y(4).wh(18, 18);
        this.refreshBtn.relative(this.projectsPanel).x(1F, -22).y(4).wh(18, 18);
        this.tutorialsPanel.relative(this.card).x(10).y(164).w(inner + 4).h(1F, -172);
        this.tutorialsTitle.relative(this.tutorialsPanel).xy(10, 5).w(1F, -20).h(16);
        this.tutorialsList.relative(this.tutorialsPanel).x(4).y(24).w(1F, -8).h(1F, -28);
    }

    @Override
    public void resize()
    {
        int side = StudioSidebar.widthFor(this.area.w);
        int inner = side - StudioSidebar.SLANT - 24;

        if (ClassicTheme.on())
        {
            this.layoutClassic();
        }
        else
        {
            this.layoutModern(side, inner);
        }

        super.resize();

        this.updateGridCentering();
        this.cardsScroll.resize();
        this.cardsScroll.scroll.clamp();
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.getKeyCode() == GLFW.GLFW_KEY_ENTER && context.getKeyAction() == KeyAction.PRESSED)
        {
            if (!this.cardsScroll.getChildren().isEmpty())
            {
                IUIElement first = this.cardsScroll.getChildren().get(0);

                if (first instanceof UIFilmCard card)
                {
                    UIUtils.playClick();
                    this.filmPanel.pickData(card.filmId);
                    return true;
                }
            }
        }

        return super.subKeyPressed(context);
    }

    private void renderEmptyHint(UIContext context)
    {
        if (!this.cardsScroll.getChildren().isEmpty())
        {
            return;
        }

        Area a = this.cardsScroll.area;
        FontRenderer font = context.batcher.getFont();
        boolean searching = !this.searchQuery.isEmpty();
        String text = searching
            ? UIKeys.FILM_HUB_NO_SEARCH_RESULTS.format(this.searchQuery).get()
            : UIKeys.FILM_HUB_EMPTY_RECENT.get();

        int iconY = a.my() - 16;
        context.batcher.icon(searching ? Icons.SEARCH : Icons.FILM, Colors.setA(Colors.WHITE, 0.35F), a.mx(), iconY, 0.5F, 0.5F);

        int textY = iconY + 14;
        List<String> lines = font.wrap(text, Math.max(120, a.w - 30));
        int lineH = font.getHeight() + 2;

        for (String line : lines)
        {
            context.batcher.text(line, a.mx() - font.getWidth(line) / 2, textY, Colors.setA(Colors.WHITE, 0.45F), false);
            textY += lineH;
        }
    }

    public static Texture getThumbnail(String filmId)
    {
        if (filmId == null || filmId.isEmpty() || FAILED_THUMBNAILS.contains(filmId))
        {
            return null;
        }

        Texture existing = THUMBNAILS.get(filmId);

        if (existing != null)
        {
            return existing;
        }

        File folder = BBSMod.getFilms() != null ? BBSMod.getFilms().getFolder() : null;

        if (folder == null)
        {
            return null;
        }

        File screenshots = new File(MinecraftClient.getInstance().runDirectory, "screenshots");
        File[] candidates = new File[] {
            new File(folder, "thumbnails/" + filmId + ".png"),
            new File(folder, filmId + ".png"),
            new File(folder, ".thumbnails/" + filmId + ".png"),
            new File(folder, filmId + "/thumbnail.png"),
            new File(screenshots, filmId + ".png")
        };

        File found = null;

        for (File c : candidates)
        {
            if (c.exists() && c.isFile() && c.length() > 0)
            {
                found = c;
                break;
            }
        }

        if (found == null)
        {
            FAILED_THUMBNAILS.add(filmId);
            return null;
        }

        try (InputStream in = new FileInputStream(found))
        {
            Link link = new Link("film_thumb", filmId.replace('/', '_') + "_" + found.getName());
            Texture tex = BBSModClient.getTextures().createTexture(link);

            tex.bind();
            tex.uploadTexture(Pixels.fromPNGStream(in));
            THUMBNAILS.put(filmId, tex);

            return tex;
        }
        catch (Exception e)
        {
            FAILED_THUMBNAILS.add(filmId);
            return null;
        }
    }

    public static void invalidateThumbnail(String filmId)
    {
        if (filmId == null)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null)
        {
            return;
        }

        if (mc.isOnThread())
        {
            Texture tex = THUMBNAILS.remove(filmId);

            if (tex != null)
            {
                tex.delete();
            }

            FAILED_THUMBNAILS.remove(filmId);
        }
        else
        {
            mc.execute(() -> invalidateThumbnail(filmId));
        }
    }

    public static class UITutorialRow extends UIClickable<UITutorialRow>
    {
        private final TutorialFilms.Tutorial tutorial;

        public UITutorialRow(UIFilmHubScreen hub, TutorialFilms.Tutorial tutorial)
        {
            super((r) ->
            {
                UIUtils.playClick();
                hub.filmPanel.openTutorial(tutorial.id());
            });

            this.tutorial = tutorial;
            this.h(34);
            this.tooltip(tutorial.description(), 220, mchorse.bbs_mod.utils.Direction.RIGHT);
        }

        @Override
        protected UITutorialRow get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            int primary = BBSSettings.primaryColor.get();
            FontRenderer font = context.batcher.getFont();

            if (ClassicTheme.on())
            {
                Area top = new Area(a.x, a.y, a.w, CLASSIC_ROW);
                String title = font.limitToWidth(this.tutorial.title().get(), a.w - 30);

                ClassicTheme.button(context.batcher, top, false, this.hover);
                context.batcher.icon(this.tutorial.icon(), Colors.WHITE, a.x + 2, top.my(), 0F, 0.5F);
                context.batcher.text(title, a.x + 22, top.my(font.getHeight()), Colors.WHITE, true);
                context.batcher.text(font.limitToWidth(this.tutorial.description().get(), a.w - 8), a.x + 4, a.y + CLASSIC_ROW + 3, 0xffaaaaaa, false);

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.card(context.batcher, a, this.hover);
            }
            else
            {
                context.batcher.box(a.x, a.y, a.ex(), a.ey(), this.hover ? 0xe01a2232 : 0xc010141d);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), this.hover ? (Colors.A100 | primary) : 0x2affffff);
            }
            context.batcher.icon(this.tutorial.icon(), this.hover ? (Colors.A100 | primary) : Colors.setA(Colors.WHITE, 0.7F), a.x + 12, a.my(), 0.5F, 0.5F);

            int textX = a.x + 24;
            int textW = a.w - 30;

            context.batcher.text(font.limitToWidth(this.tutorial.title().get(), textW), textX, a.y + 6, this.hover ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.9F), false);
            context.batcher.text(font.limitToWidth(this.tutorial.description().get(), textW), textX, a.y + 8 + font.getHeight(), Colors.setA(Colors.WHITE, 0.45F), false);
        }
    }

    public static class UIFilmCard extends UIClickable<UIFilmCard>
    {
        private final UIFilmHubScreen hub;
        public final String filmId;
        private final String displayName;
        private final long recentTime;

        public UIFilmCard(UIFilmHubScreen hub, String filmId, long recentTime)
        {
            super((c) ->
            {
                UIUtils.playClick();
                hub.filmPanel.pickData(filmId);
            });

            this.hub = hub;
            this.filmId = filmId;
            this.recentTime = recentTime;

            DataPath path = new DataPath(filmId);
            this.displayName = path.getLast();

            String ago = recentTime > 0 ? UIRecentDataList.ago(recentTime) : "";
            String tooltipStr = filmId + (ago.isEmpty() ? "" : " (" + ago + ")");
            this.tooltip(IKey.raw(tooltipStr));

            this.context((menu) ->
            {
                menu.action(Icons.FILM, UIKeys.PANELS_LANDING_OPEN, () -> hub.filmPanel.pickData(filmId));
                menu.action(Icons.MORE, UIKeys.PANELS_LANDING_SHOW_IN_MANAGER, () -> hub.filmPanel.showInList(filmId));
                menu.action(Icons.FILE, UIKeys.FILM_PACK_REPORT, () -> hub.filmPanel.openFilmPackReport(filmId));
                menu.action(Icons.REMOVE, UIKeys.PANELS_LANDING_FORGET, () ->
                {
                    BBSSettings.recentData.forget("films", filmId);
                    hub.refresh();
                });
            });
        }

        @Override
        protected UIFilmCard get()
        {
            return this;
        }

        private void renderClassicRow(UIContext context, Area a, boolean hovered)
        {
            FontRenderer font = context.batcher.getFont();
            int thumbH = a.h - 2;
            int thumbW = thumbH * 16 / 9;
            int py = a.y + 1;
            int px = a.x + 4;

            ClassicTheme.row(context.batcher, a.x, a.y, a.w, a.h, false, hovered, false);
            context.batcher.box(px, py, px + thumbW, py + thumbH, 0xff111111);

            Texture thumb = getThumbnail(this.filmId);

            if (thumb != null)
            {
                context.batcher.texturedBox(thumb, Colors.WHITE, px, py, thumbW, thumbH, 0, 0, thumb.width, thumb.height, thumb.width, thumb.height);
            }
            else
            {
                context.batcher.icon(Icons.FILM, 0xff666666, px + thumbW / 2, py + thumbH / 2, 0.5F, 0.5F);
            }

            String ago = this.recentTime > 0 ? UIRecentDataList.ago(this.recentTime) : "";
            int agoW = font.getWidth(ago);
            int textX = px + thumbW + 6;
            String name = font.limitToWidth(this.displayName, a.w - (textX - a.x) - agoW - 16);

            context.batcher.text(name, textX, a.my(font.getHeight()), hovered ? 0xffffffa0 : Colors.WHITE, true);

            if (!ago.isEmpty())
            {
                context.batcher.text(ago, a.ex() - agoW - 12, a.my(font.getHeight()), 0xff888888, false);
            }
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            boolean hovered = this.hover;
            int primary = BBSSettings.primaryColor.get();

            if (ClassicTheme.on())
            {
                this.renderClassicRow(context, a, hovered);

                return;
            }

            int bg = hovered ? 0xe01a2232 : 0xc010141d;
            int border = hovered ? (Colors.A100 | primary) : 0x2affffff;

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.card(context.batcher, a, hovered);
            }
            else
            {
                if (hovered)
            {
                context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 8, Colors.setA(primary, 0.35F), 0);
            }
            else
            {
                context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 4, Colors.A50, 0);
            }

            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);
            }

            int pad = 5;
            int px = a.x + pad;
            int py = a.y + pad;
            int pw = a.w - pad * 2;
            int ph = Math.max(30, (pw * 9) / 16);

            context.batcher.box(px, py, px + pw, py + ph, 0xf0080a10);
            context.batcher.outline(px, py, px + pw, py + ph, hovered ? 0x40ffffff : 0x18ffffff);

            Texture thumb = getThumbnail(this.filmId);

            if (thumb != null)
            {
                context.batcher.texturedBox(thumb, Colors.WHITE, px, py, pw, ph, 0, 0, thumb.width, thumb.height, thumb.width, thumb.height);
            }
            else
            {
                int iconColor = hovered ? (Colors.A100 | primary) : Colors.setA(Colors.WHITE, 0.45F);
                context.batcher.icon(Icons.FILM, iconColor, px + pw / 2, py + ph / 2, 0.5F, 0.5F);
            }

            FontRenderer font = context.batcher.getFont();
            String trimmed = font.limitToWidth(this.displayName, a.w - 12);
            int nameX = a.x + pad;
            int nameY = py + ph + 3;
            int nameColor = hovered ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.9F);
            context.batcher.text(trimmed, nameX, nameY, nameColor, false);

            String ago = this.recentTime > 0 ? UIRecentDataList.ago(this.recentTime) : "—";
            String trimmedMeta = font.limitToWidth(ago, a.w - 12);
            int metaY = nameY + font.getHeight() + 1;
            context.batcher.text(trimmedMeta, nameX, metaY, Colors.setA(Colors.WHITE, 0.5F), false);
        }
    }
}
