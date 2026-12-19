package mchorse.bbs_mod.ui.dashboard.panels.catalyst;

import java.util.ArrayList;
import java.util.Comparator;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UIScopeToggle;
import mchorse.bbs_mod.ui.dashboard.panels.landing.StudioSidebar;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.catalyst.CatalystProject;
import mchorse.bbs_mod.catalyst.CatalystProjectManager;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UICatalystPanel;
import mchorse.bbs_mod.ui.dashboard.panels.landing.LandingBackdrop;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UIRecentDataList;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIHubCreateButton;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.dashboard.panels.landing.ClassicHub;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.ui.utils.resizers.layout.GridResizer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class UICatalystHubScreen extends UIElement
{
    private static final Map<String, Texture> THUMBNAILS = new HashMap<>();
    private static final Set<String> FAILED_THUMBNAILS = new HashSet<>();

    public final UICatalystPanel panel;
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
    private UIIcon openFolderBtn;
    private UIIcon refreshBtn;

    private String searchQuery = "";

    public UICatalystHubScreen(UICatalystPanel panel)
    {
        super();

        this.panel = panel;

        this.add(new UIRenderable((context) ->
        {
            if (ClassicTheme.on())
            {
                ClassicHub.backdrop(context, this.area, UICatalystPanel.class);
            }
            else
            {
                this.backdrop.render(context, this.area);
            }
        }));

        this.card = new UIElement();
        this.card.relative(this).wh(1F, 1F);

        this.sidebar = new StudioSidebar(UICatalystPanel.class);
        this.sidebar.relative(this.card).w(180).h(1F);

        this.searchContainer = new UIElement();
        this.searchContainer.relative(this.card).x(14).y(134).w(132).h(22);

        this.searchBox = new UITextbox(this::onSearchChanged).placeholder(UIKeys.CATALYST_HUB_SEARCH);
        this.searchBox.background(false);
        this.searchBox.relative(this.searchContainer).x(24).y(0).w(1F, -30).h(1F);

        this.createBtn = new UIHubCreateButton(UIKeys.HUB_CREATE_PROJECT, (b) -> this.openNewProjectDialog());
        this.createBtn.relative(this.card).x(14).y(104).w(132).h(24);

        this.searchContainer.add(new UIRenderable((context) ->
        {
            Area a = this.searchContainer.area;

            if (ClassicTheme.on())
            {
                ClassicTheme.textbox(context.batcher, a, this.searchBox.isFocused());

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.textbox(context.batcher, a, this.searchBox.isFocused());
                context.batcher.icon(Icons.SEARCH, Colors.WHITE, a.x + 6, a.my(), 0F, 0.5F);

                return;
            }

            int bg = 0xd010141e;
            int border = this.searchBox.isFocused() ? (Colors.A100 | BBSSettings.primaryColor.get()) : 0x38ffffff;

            context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 6, Colors.A50, 0);
            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);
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
        this.recentTitle = UI.label(UIKeys.CATALYST_HUB_RECENT_PROJECTS).color(Colors.setA(Colors.WHITE, 0.65F));
        this.recentTitle.labelAnchor(0, 0.5F);
        this.recentTitle.relative(this.projectsPanel).xy(128, 4).w(1F, -184).h(16);

        this.openFolderBtn = new UIIcon(Icons.FOLDER, (b) -> UIUtils.openFolder(CatalystProjectManager.getProjectsFolder()));
        this.openFolderBtn.tooltip(UIKeys.CATALYST_HUB_OPEN_FOLDER);
        this.openFolderBtn.relative(this.projectsPanel).x(1F, -44).y(4).wh(18, 18);

        this.refreshBtn = new UIIcon(Icons.REFRESH, (b) -> this.refresh());
        this.refreshBtn.tooltip(UIKeys.CATALYST_HUB_REFRESH);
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

        this.card.add(this.sidebar, this.searchContainer, this.createBtn, this.projectsPanel);
        this.add(this.card);

        this.refresh();
    }

    public UIElement getCard()
    {
        return this.card;
    }

    private void onSearchChanged(String query)
    {
        this.searchQuery = query == null ? "" : query.trim();
        this.refresh();
    }

    public void openNewProjectDialog()
    {
        UIOverlay.addOverlay(this.getContext(), new UICatalystNewProjectDialog(this.panel), 420, 340);
    }

    public void refresh()
    {
        FAILED_THUMBNAILS.clear();
        this.cardsScroll.removeAll();

        List<CatalystProject> projects = CatalystProjectManager.loadAllProjects();

        this.recentTitle.label = this.searchQuery.isEmpty() ? IKey.EMPTY : UIKeys.HUB_SEARCHING.format(this.searchQuery);

        String q = this.searchQuery.toLowerCase(Locale.ROOT);

        List<CatalystProject> shown = new ArrayList<>(projects);

        if (q.isEmpty() && this.scope.isRecent(!shown.isEmpty()))
        {
            shown.sort(Comparator.comparingLong((CatalystProject value) -> value.lastModified).reversed());
            shown = shown.subList(0, Math.min(8, shown.size()));
        }
        else
        {
            shown.sort(Comparator.comparing((CatalystProject value) -> value.name, String.CASE_INSENSITIVE_ORDER));
        }

        for (CatalystProject project : shown)
        {
            if (q.isEmpty() || project.name.toLowerCase(Locale.ROOT).contains(q))
            {
                this.cardsScroll.add(new UICatalystCard(this, project));
            }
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
        int cardH = classic ? ClassicHub.ROW : 108;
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

    public void deleteProject(CatalystProject project)
    {
        if (project == null)
        {
            return;
        }

        if (this.panel.activeProject == project)
        {
            this.panel.setActiveProject(null);
        }

        CatalystProjectManager.deleteProject(project);
        invalidateThumbnail(project.name);
        this.refresh();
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
        this.recentTitle.relative(this.projectsPanel).xy(128, 4).w(1F, -184).h(16);
        this.scope.relative(this.projectsPanel).xy(8, 4).wh(112, 16);
        this.cardsScroll.relative(this.projectsPanel).x(6).y(24).w(1F, -12).h(1F, -30);
        this.openFolderBtn.relative(this.projectsPanel).x(1F, -44).y(4).wh(18, 18);
        this.refreshBtn.relative(this.projectsPanel).x(1F, -22).y(4).wh(18, 18);
    }

    @Override
    public void resize()
    {
        int side = StudioSidebar.widthFor(this.area.w);
        int inner = side - StudioSidebar.SLANT - 24;

        if (ClassicTheme.on())
        {
            ClassicHub.layout(this.card, this.sidebar, this.recentTitle, this.searchContainer, this.searchBox, this.createBtn, this.projectsPanel, this.scope, this.cardsScroll, this.openFolderBtn, this.refreshBtn);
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

                if (first instanceof UICatalystCard card)
                {
                    UIUtils.playClick();
                    this.panel.setActiveProject(card.project);
                    this.panel.setTab(UICatalystPanel.CatalystTab.EDITOR);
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
            ? UIKeys.CATALYST_HUB_NO_SEARCH_RESULTS.format(this.searchQuery).get()
            : UIKeys.CATALYST_HUB_EMPTY_RECENT.get();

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

    public static Texture getThumbnail(String projectName)
    {
        if (projectName == null || projectName.isEmpty() || FAILED_THUMBNAILS.contains(projectName))
        {
            return null;
        }

        Texture existing = THUMBNAILS.get(projectName);

        if (existing != null)
        {
            return existing;
        }

        File folder = CatalystProjectManager.getProjectsFolder();

        if (folder == null)
        {
            return null;
        }

        File screenshots = new File(MinecraftClient.getInstance().runDirectory, "screenshots");
        File[] candidates = new File[] {
            new File(folder, "thumbnails/" + projectName + ".png"),
            new File(folder, projectName + ".png"),
            new File(folder, ".thumbnails/" + projectName + ".png"),
            new File(screenshots, projectName + ".png")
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
            FAILED_THUMBNAILS.add(projectName);
            return null;
        }

        try (InputStream in = new FileInputStream(found))
        {
            Link link = new Link("catalyst_thumb", projectName.replace('/', '_') + "_" + found.getName());
            Texture tex = BBSModClient.getTextures().createTexture(link);

            tex.bind();
            tex.uploadTexture(Pixels.fromPNGStream(in));
            THUMBNAILS.put(projectName, tex);

            return tex;
        }
        catch (Exception e)
        {
            FAILED_THUMBNAILS.add(projectName);
            return null;
        }
    }

    public static void invalidateThumbnail(String projectName)
    {
        if (projectName == null)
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
            Texture tex = THUMBNAILS.remove(projectName);

            if (tex != null)
            {
                tex.delete();
            }

            FAILED_THUMBNAILS.remove(projectName);
        }
        else
        {
            mc.execute(() -> invalidateThumbnail(projectName));
        }
    }

    public static class UICatalystCard extends UIClickable<UICatalystCard>
    {
        private final UICatalystHubScreen hub;
        public final CatalystProject project;

        public UICatalystCard(UICatalystHubScreen hub, CatalystProject project)
        {
            super((c) ->
            {
                UIUtils.playClick();
                hub.panel.setActiveProject(project);
                hub.panel.setTab(UICatalystPanel.CatalystTab.EDITOR);
            });

            this.hub = hub;
            this.project = project;

            String durStr = String.format(Locale.ROOT, "%.1fs (%df @ %d FPS)", project.durationSeconds, project.duration, project.fps);
            String resStr = project.width + "×" + project.height;
            String ago = project.lastModified > 0 ? UIRecentDataList.ago(project.lastModified) : "";
            String tooltipStr = project.name + "\n" + durStr + " • " + resStr + (ago.isEmpty() ? "" : " • " + ago);
            this.tooltip(IKey.raw(tooltipStr));

            this.context((menu) ->
            {
                menu.action(Icons.PLAY, UIKeys.PANELS_LANDING_OPEN, () ->
                {
                    hub.panel.setActiveProject(project);
                    hub.panel.setTab(UICatalystPanel.CatalystTab.EDITOR);
                });
                menu.action(Icons.FOLDER, UIKeys.CATALYST_HUB_SHOW_IN_EXPLORER, () ->
                {
                    UIUtils.openFolder(CatalystProjectManager.getProjectsFolder());
                });
                menu.action(Icons.REMOVE, UIKeys.CATALYST_PROJECTS_DELETE, () ->
                {
                    UIOverlay.addOverlay(hub.getContext(), new UIConfirmOverlayPanel(
                        UIKeys.CATALYST_PROJECTS_DELETE,
                        UIKeys.CATALYST_PROJECTS_DELETE_CONFIRM,
                        (confirmed) ->
                        {
                            if (confirmed)
                            {
                                hub.deleteProject(project);
                            }
                        }
                    ));
                });
            });
        }

        @Override
        protected UICatalystCard get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            boolean hovered = this.hover;
            int primary = BBSSettings.primaryColor.get();

            if (ClassicTheme.on())
            {
                String meta = String.format(Locale.ROOT, "%.1fs \u2022 %d FPS", this.project.durationSeconds, this.project.fps);
                ClassicHub.row(context, a, hovered, UICatalystHubScreen.getThumbnail(this.project.name), Icons.FILM, this.project.name, meta);

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.card(context.batcher, a, hovered);
            }
            else
            {
                int bg = hovered ? 0xe01a2232 : 0xc010141d;
                int border = hovered ? (Colors.A100 | primary) : 0x2affffff;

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

            context.batcher.box(px, py, px + pw, py + ph, NostalgiaTheme.on() ? 0xffdfe6ef : 0xf0080a10);
            context.batcher.outline(px, py, px + pw, py + ph, NostalgiaTheme.on() ? NostalgiaTheme.FIELD_LINE : (hovered ? 0x40ffffff : 0x18ffffff));

            Texture thumb = UICatalystHubScreen.getThumbnail(this.project.name);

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
            String trimmed = font.limitToWidth(this.project.name, a.w - 12);
            int nameX = a.x + pad;
            int nameY = py + ph + 3;
            int nameColor = hovered ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.9F);
            context.batcher.text(trimmed, nameX, nameY, nameColor, false);

            String meta = String.format(Locale.ROOT, "%.1fs • %d FPS", this.project.durationSeconds, this.project.fps);
            String trimmedMeta = font.limitToWidth(meta, a.w - 12);
            int metaY = nameY + font.getHeight() + 1;
            context.batcher.text(trimmedMeta, nameX, metaY, Colors.setA(Colors.WHITE, 0.5F), false);
        }
    }
}
