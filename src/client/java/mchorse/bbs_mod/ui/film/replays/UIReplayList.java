package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayActions;
import mchorse.bbs_mod.film.replays.Replays;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.IExpression;
import mchorse.bbs_mod.math.MathBuilder;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.forms.structure.StructureCut;
import mchorse.bbs_mod.forms.structure.StructureManager;
import mchorse.bbs_mod.forms.structure.StructureSelection;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEntityList;
import mchorse.bbs_mod.ui.textures.TextureFiles;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.categories.Category;
import mchorse.bbs_mod.utils.categories.CategoryPath;
import mchorse.bbs_mod.utils.categories.CategoryTree;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.network.StudioLocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import mchorse.bbs_mod.film.sync.FilmSections;
import mchorse.bbs_mod.network.PresenceClient;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.ui.film.PresenceUi;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

public class UIReplayList extends UIList<ReplayListEntry>
{
    private static String LAST_OFFSET = "0";

    public UIFilmPanel panel;
    private final Consumer<Form> formConsumer;

    private final UICopyPasteController presetController;

    private static final int INDENT = 10;

    private static final int PREVIEW = 40;

    private static final int EYE_SLOT = 16;

    private String contextFolderPath;

    private String pressedFolder;

    public UIReplayList(Consumer<List<Replay>> callback, Consumer<Form> formConsumer, UIFilmPanel panel)
    {
        super((entries) -> callback.accept(replaysFromEntries(entries)), (a, b) ->
            a.kind == b.kind && (a.isReplay() ? a.replay == b.replay : a.folderPath.equals(b.folderPath)));

        this.formConsumer = formConsumer;
        this.panel = panel;

        this.presetController = new UICopyPasteController(PresetManager.REPLAYS, "_CopyReplay")
            .supplier(() -> this.hasReplaySelection() ? this.replaysToData() : null)
            .consumer((data, mouseX, mouseY) -> this.pasteReplay(data))
            .canCopy(this::hasReplaySelection)
            .canPaste(() -> this.panel != null && this.panel.getData() != null)
            .labels(UIKeys.SCENE_REPLAYS_CONTEXT_COPY, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE);

        this.multi().sorting();
        this.emptyState(UIKeys.SCENE_REPLAYS_EMPTY, BBSSettings::deepSurface);
        this.context((menu) ->
        {
            Film film = this.panel.getData();
            UIContext context = this.getContext();

            this.presetController.install(menu, context, context.mouseX, context.mouseY);

            menu.icon(MenuVerb.ADD, this::addReplay).label(UIKeys.SCENE_REPLAYS_CONTEXT_ADD);
            menu.icon(MenuVerb.REMOVE, this::removeReplay).label(UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE).enabled(this.hasReplaySelection());
            menu.action(Icons.ALL_DIRECTIONS, UIKeys.SCENE_REPLAYS_SELECT_ALL, this::selectAllReplays);
            menu.action(Icons.REFRESH, UIKeys.SCENE_REPLAYS_RESET_ACTORS, this::resetReplayActors);

            String folder = this.contextFolderPath == null ? "" : this.contextFolderPath;

            if (film != null)
            {
                menu.action(Icons.FOLDER, UIKeys.SCENE_REPLAYS_CONTEXT_ADD_CATEGORY, () -> this.openAddCategoryOverlay(folder));
            }

            if (film != null && this.contextFolderPath != null)
            {
                boolean enabled = this.isCategoryEnabled(folder);

                menu.action(Icons.EDIT, UIKeys.SCENE_REPLAYS_CONTEXT_EDIT_CATEGORY, () -> this.openCategoryEditMenu(folder));
                menu.action(enabled ? Icons.INVISIBLE : Icons.VISIBLE, enabled ? UIKeys.SCENE_REPLAYS_CONTEXT_DISABLE_CATEGORY : UIKeys.SCENE_REPLAYS_CONTEXT_ENABLE_CATEGORY, () -> this.setCategoryEnabled(folder, !enabled));
                menu.action(Icons.TRASH, UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE_CATEGORY, () -> this.removeReplayCategory(folder));
            }

            if (film != null && StructureSelection.isReady())
            {
                menu.action(Icons.BLOCK, UIKeys.STRUCTURE_CUT_TITLE, this::cutSelectionIntoReplay);
            }

            if (film != null)
            {
                int duration = film.camera.calculateDuration();

                if (duration > 0)
                {
                    menu.action(Icons.PLAY, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_CAMERA, () -> this.fromCamera(duration));
                }
            }

            menu.action(Icons.BLOCK, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK, this::fromModelBlock);

            if (film != null)
            {
                menu.action(Icons.DOWNLOAD, UIKeys.SCENE_REPLAYS_CONTEXT_IMPORT, this::openImportReplays);
            }

            if (this.hasReplaySelection())
            {
                boolean shift = Window.isShiftPressed();
                MapType data = Window.getClipboardMap("_CopyKeyframes");

                if (film != null)
                {
                    menu.action(Icons.SHIFT_TO, UIKeys.SCENE_REPLAYS_CONTEXT_MOVE_TO_CATEGORY, this::openMoveToCategoryContextMenu);
                }

                menu.action(Icons.ALL_DIRECTIONS, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS, this::processReplays);

                List<Replay> selected = this.getSelectedReplays();

                if (selected.size() == 1 && film != null && UIReplayTransitionPanel.isAvailable(this.panel))
                {
                    Replay source = selected.get(0);

                    if (ReplayTransition.supports(source))
                    {
                        menu.action(Icons.SHIFT_TO, UIKeys.FILM_TRANSITION_CREATE,
                            () -> this.panel.replayEditor.openTransition(source, this::showNewReplay));
                    }
                }

                menu.action(Icons.CROWD_GLANCE, UIKeys.SCENE_REPLAYS_CONTEXT_TOGGLE_CROWD_GLANCE, this::toggleCrowdGlance);
                menu.action(Icons.INTERACTIVE_OPENABLES, UIKeys.SCENE_REPLAYS_CONTEXT_OPEN_DOORS, this::openDoorsOnPath);
                menu.action(Icons.TIME, UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME, this::offsetTimeReplays);
                menu.action(Icons.MATERIAL, UIKeys.SCENE_REPLAYS_SELECT_SAME_MODEL, this::selectSameModel);
                menu.action(Icons.DUPE, UIKeys.SCENE_REPLAYS_DUPLICATE_TOTAL, this::openDuplicateTotalOverlay);

                if (this.getSelectedReplays().size() > 1)
                {
                    menu.action(Icons.MATERIAL, UIKeys.SCENE_REPLAYS_CONTEXT_RANDOM_TEXTURES, this::openRandomTexturesOverlay);
                }

                if (data != null)
                {
                    menu.action(Icons.PASTE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES, () -> this.pasteToReplays(data));
                }

                menu.action(Icons.DUPE, UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, () ->
                {
                    if (Window.isShiftPressed() || shift)
                    {
                        this.dupeReplay();
                    }
                    else
                    {
                        UINumberOverlayPanel numberPanel = new UINumberOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, UIKeys.SCENE_REPLAYS_CONTEXT_DUPE_DESCRIPTION, (n) ->
                        {
                            for (int i = 0; i < n; i++)
                            {
                                this.dupeReplay();
                            }
                        });

                        numberPanel.value.limit(1).integer();
                        numberPanel.value.setValue(1D);

                        UIOverlay.addOverlay(this.getContext(), numberPanel);
                    }
                });
            }
        });

        this.keys().register(Keys.DELETE, this::removeReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.COPY, this::copyReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_COPY)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.PASTE, () ->
        {
            MapType data = Window.getClipboardMap("_CopyReplay");
            if (data != null)
            {
                this.pasteReplay(data);
            }
        }).inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE)
            .active(() -> this.panel != null && this.panel.getData() != null)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.REPLAYS_DUPE, this::dupeReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.REPLAYS_SELECT_ALL, this::selectAllReplays)
            .inside()
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.FORMS_EDIT, () ->
        {
            Replay r = this.getSelectedReplayFirst();
            if (r != null)
            {
                this.openFormEditor(r.form, true, null);
            }
        }).inside()
            .category(UIKeys.FILM_REPLAY_TITLE);
    }

    @Override
    protected boolean clearsOnEmpty()
    {
        return true;
    }

    @Override
    public void selectAll()
    {
        this.selectAllReplays();
    }

    public void selectAllReplays()
    {
        if (!this.multi)
        {
            return;
        }

        ReplayActions.selectAll(this);
    }

    @Override
    public UIContextMenu createContextMenu(UIContext context)
    {
        this.contextFolderPath = null;

        int idx = this.getIndexAtCursor(context);

        if (this.exists(idx))
        {
            ReplayListEntry e = this.list.get(idx);

            if (e.isFolder() && !e.folderPath.isEmpty())
            {
                this.contextFolderPath = e.folderPath;
            }
        }

        try
        {
            return super.createContextMenu(context);
        }
        finally
        {
            this.contextFolderPath = null;
        }
    }

    private void removeReplayCategory(String path)
    {
        Film film = this.panel.getData();

        if (film == null || path.isEmpty())
        {
            return;
        }

        String parent = CategoryPath.parent(path);

        for (Replay replay : film.replays.getList())
        {
            String category = Replay.normalizeCategory(replay.category.get());

            if (CategoryPath.isInside(category, path))
            {
                replay.category.set(CategoryPath.reparent(category, path, parent));
            }
        }

        film.replayCategories.removeRecord(path);
        film.replayCategories.renameSubtree(path, parent);

        this.refreshReplayList();
        this.updateFilmEditor();
    }

    private static List<Replay> replaysFromEntries(List<ReplayListEntry> entries)
    {
        List<Replay> out = new ArrayList<>();

        for (ReplayListEntry e : entries)
        {
            if (e.isReplay())
            {
                out.add(e.replay);
            }
        }

        return out;
    }

    public void scrollToReplay(Replay replay)
    {
        if (replay == null)
        {
            return;
        }

        this.expandTo(Replay.normalizeCategory(replay.category.get()));
        this.refreshReplayList();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay() && e.replay == replay)
            {
                this.pick(i);
                this.scroll.setScroll(i * this.scroll.scrollItemSize);

                return;
            }
        }
    }

    public List<Replay> getSelectedReplays()
    {
        return replaysFromEntries(this.selection.getItems());
    }

    public Replay getSelectedReplayFirst()
    {
        List<Replay> replays = this.getSelectedReplays();

        return replays.isEmpty() ? null : replays.get(0);
    }

    public boolean hasReplaySelection()
    {
        return this.getSelectedReplayFirst() != null;
    }

    private List<Replay> getSelectedReplaysInViewOrder()
    {
        List<Replay> out = new ArrayList<>();

        for (ReplayListEntry e : this.list)
        {
            if (e.isReplay() && this.selection.contains(e))
            {
                out.add(e.replay);
            }
        }

        return out;
    }

    public void refreshReplayList()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            this.clear();

            return;
        }

        List<Replay> all = film.replays.getList();
        List<ReplayListEntry> entries = new ArrayList<>();

        this.addFolderRows(entries, film, all, CategoryTree.byParent(this.collectCategoryPaths(film)), "", 0, 0, 0);

        List<ReplayListEntry> keep = new ArrayList<>();

        for (ReplayListEntry picked : this.selection.getItems())
        {
            int index = this.selection.indexOf(entries, picked);

            if (index != -1)
            {
                keep.add(entries.get(index));
            }
        }

        this.setList(entries);
        this.selection.setAll(keep);
    }

    private void addFolderRows(List<ReplayListEntry> entries, Film film, List<Replay> all, Map<String, List<String>> children, String parent, int depth, int lines, int color)
    {
        List<String> folders = children.getOrDefault(parent, Collections.emptyList());
        List<Replay> replays = this.replaysIn(all, parent);

        for (int i = 0; i < folders.size(); i++)
        {
            String path = folders.get(i);
            boolean last = i == folders.size() - 1 && replays.isEmpty();
            Category category = film.replayCategories.getByPath(path);
            int stripe = category == null || category.color.get() == 0 ? color : category.color.get();

            entries.add(ReplayListEntry.folder(path, depth, lines, last, this.countReplays(path), stripe));

            if (film.replayCategories.isExpanded(path))
            {
                this.addFolderRows(entries, film, all, children, path, depth + 1, childGuideLines(lines, depth, last), stripe);
            }
        }

        for (int i = 0; i < replays.size(); i++)
        {
            entries.add(ReplayListEntry.replay(replays.get(i), depth, lines, i == replays.size() - 1, color));
        }
    }

    private List<Replay> replaysIn(List<Replay> all, String path)
    {
        List<Replay> replays = new ArrayList<>();

        for (Replay replay : all)
        {
            if (path.equals(Replay.normalizeCategory(replay.category.get())))
            {
                replays.add(replay);
            }
        }

        return replays;
    }

    public void resetReplayActors()
    {
        ReplayActions.resetReplays(this, this.panel);
    }

    public void selectSameModel()
    {
        Film film = this.panel.getData();

        if (film != null)
        {
            ReplayActions.selectSameModel(this, film);
        }
    }

    public void openDuplicateTotalOverlay()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        UINumberOverlayPanel numberPanel = new UINumberOverlayPanel(
            UIKeys.SCENE_REPLAYS_DUPLICATE_TOTAL,
            UIKeys.SCENE_REPLAYS_DUPLICATE_TOTAL_DESCRIPTION,
            (n) ->
            {
                List<Replay> selected = new ArrayList<>(this.getSelectedReplays());
                Replay last = ReplayActions.duplicateToTotal(film, selected, (int) (double) n);

                this.refreshReplayList();

                if (last != null)
                {
                    this.scrollToReplay(last);
                }
            });

        numberPanel.value.limit(1).integer();
        numberPanel.value.setValue(1D);

        UIOverlay.addOverlay(this.getContext(), numberPanel);
    }

    public List<String> collectCategoryPaths(Film film)
    {
        List<String> used = new ArrayList<>();

        for (Replay replay : film.replays.getList())
        {
            used.add(replay.category.get());
        }

        return CategoryTree.paths(film.replayCategories, used);
    }

    public void expandTo(String path)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        for (String walk = path; !walk.isEmpty(); walk = CategoryPath.parent(walk))
        {
            film.replayCategories.setExpanded(walk, true);
        }
    }

    private void expandSubtree(String path)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        this.expandTo(path);

        for (String other : this.collectCategoryPaths(film))
        {
            if (CategoryPath.isInside(other, path))
            {
                film.replayCategories.setExpanded(other, true);
            }
        }
    }

    private void selectCategory(String path)
    {
        this.expandSubtree(path);
        this.refreshReplayList();

        List<ReplayListEntry> picked = new ArrayList<>();

        for (ReplayListEntry entry : this.list)
        {
            if (entry.isReplay() && CategoryPath.isInside(Replay.normalizeCategory(entry.replay.category.get()), path))
            {
                picked.add(entry);
            }
        }

        this.selection.setAll(picked);
    }

    private int countReplays(String path)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return 0;
        }

        int count = 0;

        for (Replay replay : film.replays.getList())
        {
            if (CategoryPath.isInside(Replay.normalizeCategory(replay.category.get()), path))
            {
                count += 1;
            }
        }

        return count;
    }

    private boolean isCategoryEnabled(String path)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return false;
        }

        for (Replay replay : film.replays.getList())
        {
            if (replay.enabled.get() && CategoryPath.isInside(Replay.normalizeCategory(replay.category.get()), path))
            {
                return true;
            }
        }

        return false;
    }

    private void setCategoryEnabled(String path, boolean enabled)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        for (Replay replay : film.replays.getList())
        {
            if (CategoryPath.isInside(Replay.normalizeCategory(replay.category.get()), path))
            {
                replay.enabled.set(enabled);
            }
        }

        this.updateFilmEditor();
    }

    private void assignReplayCategoryValue(Replay replay, String rawCategory)
    {
        String path = Replay.normalizeCategory(rawCategory);
        Film film = this.panel.getData();

        replay.category.set(path);

        if (!path.isEmpty() && film != null)
        {
            film.replayCategories.ensure(path);
            this.expandTo(path);
        }
    }

    private void openAddCategoryOverlay(String parent)
    {
        this.openCategoryNameOverlay(UIKeys.SCENE_REPLAYS_ADD_CATEGORY_TITLE, UIKeys.SCENE_REPLAYS_ADD_CATEGORY_DESCRIPTION, "", (name) ->
        {
            Film film = this.panel.getData();
            String path = CategoryPath.join(parent, name);

            if (film == null || path.isEmpty())
            {
                return;
            }

            film.replayCategories.ensure(path);
            this.expandTo(path);
            this.refreshReplayList();
            this.updateFilmEditor();
        });
    }

    private void openCategoryEditMenu(String path)
    {
        Film film = this.panel.getData();
        UIContext context = this.getContext();

        if (film == null || context == null)
        {
            return;
        }

        Category category = film.replayCategories.getByPath(path);

        context.replaceContextMenu(new UIReplayCategoryContextMenu(this, path, category == null ? 0 : category.color.get()));
    }

    String applyCategoryEdit(String path, String name, int color)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return path;
        }

        String renamed = CategoryPath.join(CategoryPath.parent(path), name);

        if (renamed.isEmpty() || this.collectCategoryPaths(film).contains(renamed))
        {
            renamed = path;
        }

        if (!renamed.equals(path))
        {
            for (Replay replay : film.replays.getList())
            {
                String category = Replay.normalizeCategory(replay.category.get());

                if (CategoryPath.isInside(category, path))
                {
                    replay.category.set(CategoryPath.reparent(category, path, renamed));
                }
            }

            film.replayCategories.renameSubtree(path, renamed);
        }

        film.replayCategories.ensure(renamed).color.set(color);
        this.expandTo(renamed);
        this.refreshReplayList();
        this.updateFilmEditor();

        return renamed;
    }

    private void openCategoryNameOverlay(IKey title, IKey description, String initial, Consumer<String> consumer)
    {
        UITextbox box = new UITextbox(1000, (text) -> {});

        box.setText(initial);
        box.placeholder(UIKeys.SCENE_REPLAYS_ADD_CATEGORY_PLACEHOLDER);

        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(title, description, (ok) ->
        {
            if (ok)
            {
                consumer.accept(box.getText());
            }
        });

        box.relative(panel.confirm).y(-1F, -5).w(1F).h(20);
        panel.confirm.w(1F, -10);
        panel.content.add(box);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void openMoveToCategoryContextMenu()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());

        if (selected.isEmpty())
        {
            return;
        }

        UIContext context = this.getContext();

        if (context == null)
        {
            return;
        }

        context.replaceContextMenu((add) ->
        {
            add.action(Icons.ARROW_DOWN, UIKeys.SCENE_REPLAYS_CATEGORY_NONE, () -> this.applyReplayCategory(selected, ""));
            add.action(Icons.ADD, UIKeys.SCENE_REPLAYS_CATEGORY_NEW, () -> this.openCategoryNameOverlay(
                UIKeys.SCENE_REPLAYS_ADD_CATEGORY_TITLE,
                UIKeys.SCENE_REPLAYS_ADD_CATEGORY_DESCRIPTION,
                "",
                (name) -> this.applyReplayCategory(selected, name)));

            for (String path : this.collectCategoryPaths(film))
            {
                add.action(Icons.FOLDER, IKey.raw(path), () -> this.applyReplayCategory(selected, path));
            }
        });
    }

    private void applyReplayCategory(List<Replay> selected, String rawCategory)
    {
        for (Replay replay : selected)
        {
            this.assignReplayCategoryValue(replay, rawCategory);
        }

        this.refreshReplayList();
        this.fireSelectionCallback();
        this.updateFilmEditor();
    }

    private void fireSelectionCallback()
    {
        if (this.callback != null && !this.selection.isEmpty())
        {
            this.callback.accept(this.getCurrent());
        }
    }

    @Override
    public boolean isSelected()
    {
        return this.hasReplaySelection();
    }

    @Override
    protected boolean sortElements()
    {
        return false;
    }

    @Override
    protected int indent(ReplayListEntry element)
    {
        return element.depth * INDENT;
    }

    @Override
    protected int indentStep()
    {
        return INDENT;
    }

    @Override
    protected Boolean branch(ReplayListEntry element)
    {
        Film film = this.panel.getData();

        if (!element.isFolder() || film == null)
        {
            return null;
        }

        return film.replayCategories.isExpanded(element.folderPath);
    }

    @Override
    protected void toggle(ReplayListEntry element)
    {
        Film film = this.panel.getData();

        if (!element.isFolder() || film == null)
        {
            return;
        }

        film.replayCategories.setExpanded(element.folderPath, !film.replayCategories.isExpanded(element.folderPath));
        this.refreshReplayList();
    }

    private boolean pressFolder(ReplayListEntry entry, int index, UIContext context)
    {
        this.pressedFolder = null;

        if (this.hitsArrow(entry, this.contentX(context)))
        {
            this.toggle(entry);
        }
        else if (Window.isCtrlPressed())
        {
            this.selectCategory(entry.folderPath);
        }
        else
        {
            this.pressedFolder = entry.folderPath;

            this.startDragging(entry, context);
        }

        this.cursor = index;

        this.fireSelectionCallback();
        this.update();

        return true;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        String pressed = this.pressedFolder;

        this.pressedFolder = null;

        if (pressed != null && !this.drag.isActive() && this.area.isInside(context))
        {
            int index = this.indexAt(this.contentX(context), this.contentY(context));
            List<ReplayListEntry> visible = this.visible();

            if (index >= 0 && index < visible.size())
            {
                ReplayListEntry entry = visible.get(index);

                if (entry.isFolder() && entry.folderPath.equals(pressed))
                {
                    this.toggle(entry);
                    this.update();
                }
            }
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean pressItem(int index, UIContext context)
    {
        ReplayListEntry entry = this.visible().get(index);

        if (!entry.isFolder() && context.mouseButton == 0 && this.isOverEye(context.mouseX))
        {
            entry.replay.enabled.set(!entry.replay.enabled.get());
            this.updateFilmEditor();
            UIUtils.playClick();

            return true;
        }

        return entry.isFolder() ? this.pressFolder(entry, index, context) : super.pressItem(index, context);
    }

    private void startDragging(ReplayListEntry entry, UIContext context)
    {
        List<ReplayListEntry> payload = this.dragPayload(entry);

        if (payload != null && !payload.isEmpty())
        {
            this.drag.start(payload, context.mouseX, context.mouseY);
        }
    }

    @Override
    protected List<ReplayListEntry> dragPayload(ReplayListEntry item)
    {
        if (item.isFolder())
        {
            return this.sorting && !this.isFiltering() && !item.folderPath.isEmpty()
                ? Collections.singletonList(item)
                : null;
        }

        return super.dragPayload(item);
    }

    @Override
    protected boolean acceptsDrop(ReplayListEntry element)
    {
        if (!element.isFolder())
        {
            return false;
        }

        List<ReplayListEntry> dragged = this.drag.getItems();

        return dragged.isEmpty()
            || !dragged.get(0).isFolder()
            || !CategoryPath.isInside(element.folderPath, dragged.get(0).folderPath);
    }

    @Override
    protected int dropInset(ReplayListEntry element)
    {
        return ROW_PADDING + this.indent(element);
    }

    @Override
    protected void onDrop(Object target, List<ReplayListEntry> items)
    {
        ReplayListEntry dragged = items.isEmpty() ? null : items.get(0);

        if (!(target instanceof ReplayListEntry folder) || !folder.isFolder() || dragged == null)
        {
            return;
        }

        if (dragged.isFolder())
        {
            this.moveCategory(dragged.folderPath, folder.folderPath, "");
        }
        else
        {
            this.applyReplayCategory(this.draggedReplays(items), folder.folderPath);
        }
    }

    @Override
    protected void reorder(List<ReplayListEntry> items, int insertion)
    {
        ReplayListEntry dragged = items.isEmpty() ? null : items.get(0);

        if (dragged == null)
        {
            return;
        }

        if (dragged.isFolder())
        {
            this.moveCategoryToSlot(dragged.folderPath, insertion);

            return;
        }

        List<Replay> moving = this.draggedReplays(items);
        int slot = insertion;

        for (Replay replay : moving)
        {
            this.moveReplayToSlot(replay, slot);

            int row = this.rowOfReplay(replay);

            slot = row == -1 ? slot : row + 1;
        }

        this.selectReplays(moving);
    }

    private List<Replay> draggedReplays(List<ReplayListEntry> items)
    {
        return replaysFromEntries(this.inViewOrder(items));
    }

    private int rowOfReplay(Replay replay)
    {
        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry entry = this.list.get(i);

            if (entry.isReplay() && entry.replay == replay)
            {
                return i;
            }
        }

        return -1;
    }

    private void selectReplays(List<Replay> replays)
    {
        List<ReplayListEntry> picked = new ArrayList<>();

        for (ReplayListEntry entry : this.list)
        {
            if (entry.isReplay() && CollectionUtils.getIndex(replays, entry.replay) != -1)
            {
                picked.add(entry);
            }
        }

        this.selection.setAll(picked);
        this.fireSelectionCallback();
    }

    private void moveCategoryToSlot(String path, int insertion)
    {
        String parent = "";
        String before = "";

        if (insertion >= 0 && insertion < this.list.size())
        {
            ReplayListEntry at = this.list.get(insertion);

            if (at.isFolder())
            {
                if (at.folderPath.equals(path))
                {
                    return;
                }

                parent = CategoryPath.parent(at.folderPath);
                before = at.folderPath;
            }
            else
            {
                parent = Replay.normalizeCategory(at.replay.category.get());
            }
        }

        this.moveCategory(path, parent, before);
    }

    private void moveCategory(String path, String parent, String before)
    {
        Film film = this.panel.getData();

        if (film == null || path.isEmpty() || CategoryPath.isInside(parent, path))
        {
            return;
        }

        String moved = CategoryPath.join(parent, CategoryPath.name(path));

        if (!moved.equals(path))
        {
            if (this.collectCategoryPaths(film).contains(moved))
            {
                return;
            }

            for (Replay replay : film.replays.getList())
            {
                String category = Replay.normalizeCategory(replay.category.get());

                if (CategoryPath.isInside(category, path))
                {
                    replay.category.set(CategoryPath.reparent(category, path, moved));
                }
            }

            film.replayCategories.renameSubtree(path, moved);
        }

        film.replayCategories.moveBefore(moved, before.equals(path) ? "" : before);
        this.expandTo(moved);
        this.refreshReplayList();
        this.updateFilmEditor();
    }

    private String slotCategory(int insertion)
    {
        if (insertion >= this.list.size())
        {
            return "";
        }

        ReplayListEntry at = this.list.get(insertion);

        if (at.isReplay())
        {
            return Replay.normalizeCategory(at.replay.category.get());
        }

        ReplayListEntry above = insertion > 0 ? this.list.get(insertion - 1) : null;

        if (above == null)
        {
            return "";
        }

        return above.isReplay()
            ? Replay.normalizeCategory(above.replay.category.get())
            : above.folderPath;
    }

    private void moveReplayToSlot(Replay moved, int insertion)
    {
        Film data = this.panel.getData();

        if (data == null)
        {
            return;
        }

        String category = this.slotCategory(insertion);
        Replay above = this.neighbourInCategory(insertion - 1, -1, category, moved);
        Replay below = this.neighbourInCategory(insertion, 1, category, moved);

        Replays replays = data.replays;

        data.preNotify(IValueListener.FLAG_UNMERGEABLE);

        this.assignReplayCategoryValue(moved, category);
        replays.remove(moved);

        List<Replay> all = replays.getList();
        int target = all.size();

        if (above != null)
        {
            target = all.indexOf(above) + 1;
        }
        else if (below != null)
        {
            target = all.indexOf(below);
        }

        replays.add(MathUtils.clamp(target, 0, all.size()), moved);

        data.postNotify(IValueListener.FLAG_UNMERGEABLE);

        this.refreshReplayList();
        this.updateFilmEditor();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay() && e.replay == moved)
            {
                this.pick(i);

                break;
            }
        }
    }

    private Replay neighbourInCategory(int from, int step, String category, Replay skip)
    {
        for (int i = from; i >= 0 && i < this.list.size(); i += step)
        {
            ReplayListEntry entry = this.list.get(i);

            if (entry.isReplay() && entry.replay != skip
                && Replay.normalizeCategory(entry.replay.category.get()).equals(category))
            {
                return entry.replay;
            }
        }

        return null;
    }

    private void pasteToReplays(MapType data)
    {
        List<Replay> selectedReplays = this.getSelectedReplays();

        if (data == null)
        {
            return;
        }

        Map<String, UIKeyframes.PastedKeyframes> parsedKeyframes = UIKeyframes.parseKeyframes(data);

        if (parsedKeyframes.isEmpty())
        {
            return;
        }

        UINumberOverlayPanel offsetPanel = new UINumberOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES_DESCRIPTION, (n) ->
        {
            UIContext context = this.getContext();
            float tick = this.panel.getReplayCursor(context == null ? 0F : context.getTransition());

            for (Replay replay : selectedReplays)
            {
                int randomOffset = (int) (n.intValue() * Math.random());

                for (Map.Entry<String, UIKeyframes.PastedKeyframes> entry : parsedKeyframes.entrySet())
                {
                    String id = entry.getKey();
                    UIKeyframes.PastedKeyframes pastedKeyframes = entry.getValue();
                    KeyframeChannel channel = (KeyframeChannel) replay.keyframes.get(id);

                    if (channel == null || channel.getFactory() != pastedKeyframes.factory)
                    {
                        channel = replay.properties.getOrCreate(replay.form.get(), id);
                    }

                    if (channel == null)
                    {
                        continue;
                    }

                    float min = Integer.MAX_VALUE;

                    for (Keyframe kf : pastedKeyframes.keyframes)
                    {
                        min = Math.min(kf.getTick(), min);
                    }

                    for (Keyframe kf : pastedKeyframes.keyframes)
                    {
                        float finalTick = tick + (kf.getTick() - min) + randomOffset;
                        int idx = channel.insert(finalTick, kf.getValue());
                        Keyframe inserted = channel.get(idx);

                        inserted.copy(kf);
                        inserted.setTick(finalTick);
                    }

                    channel.sort();
                }
            }
        });

        UIOverlay.addOverlay(this.getContext(), offsetPanel);
    }

    private void openRandomTexturesOverlay()
    {
        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());

        if (selected.size() < 2)
        {
            return;
        }

        UIFolderOverlayPanel panel = new UIFolderOverlayPanel(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_TITLE, UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_DESCRIPTION, (folder) ->
        {
            this.applyRandomTextures(folder, selected, this.getContext());
        }).confirmLabel(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_APPLY);

        UIOverlay.addOverlay(this.getContext(), panel, 320, 0.8F);
    }

    private void applyRandomTextures(Link folder, List<Replay> replays, UIContext context)
    {
        if (folder == null || folder.source.isEmpty())
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        List<Link> textures = this.collectTextures(folder);

        if (textures.isEmpty())
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        int applied = 0;
        Random random = new Random();

        for (Replay replay : replays)
        {
            Form form = replay.form.get();

            if (form == null)
            {
                continue;
            }

            Form copy = FormUtils.copy(form);
            BaseValue property = FormUtils.getProperty(copy, "texture");

            if (property instanceof ValueLink valueLink)
            {
                valueLink.set(textures.get(random.nextInt(textures.size())));
                replay.form.set(copy);
                applied += 1;
            }
        }

        if (applied == 0)
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        this.updateFilmEditor();
    }

    private List<Link> collectTextures(Link folder)
    {
        List<Link> textures = new ArrayList<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(folder, false))
        {
            if (!link.path.endsWith("/") && TextureFiles.isTexture(link))
            {
                textures.add(link);
            }
        }

        return textures;
    }

    private void processReplays()
    {
        Replay first = this.getSelectedReplayFirst();

        if (first == null)
        {
            return;
        }

        UIOverlay.addOverlay(this.getContext(), new UIProcessReplaysPanel(this.panel, this.getSelectedReplaysInViewOrder()), 500, 520);
    }

    private void offsetTimeReplays()
    {
        Replay first = this.getSelectedReplayFirst();

        if (first == null)
        {
            return;
        }

        UITextbox tick = new UITextbox((t) -> LAST_OFFSET = t);
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_DESCRIPTION, (b) ->
        {
            if (b)
            {
                MathBuilder builder = new MathBuilder();
                int min = Integer.MAX_VALUE;

                builder.register("i");
                builder.register("o");

                IExpression parse = null;

                try
                {
                    parse = builder.parse(tick.getText());
                }
                catch (Exception e)
                {}

                Film film = this.panel.getData();
                List<Replay> selected = this.getSelectedReplaysInViewOrder();

                List<Replay> all = film.replays.getList();

                for (Replay replay : selected)
                {
                    int index = CollectionUtils.getIndex(all, replay);

                    if (index >= 0)
                    {
                        min = Math.min(min, index);
                    }
                }

                if (min == Integer.MAX_VALUE)
                {
                    return;
                }

                for (Replay replay : selected)
                {
                    int index = CollectionUtils.getIndex(all, replay);

                    if (index < 0)
                    {
                        continue;
                    }

                    builder.variables.get("i").set(index);
                    builder.variables.get("o").set(index - min);

                    float tickv = parse == null ? 0F : (float) parse.doubleValue();

                    BaseValue.edit(replay, (r) -> r.shift(tickv));
                }
            }
        });

        tick.setText(LAST_OFFSET);
        tick.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_EXPRESSION_TOOLTIP);
        tick.relative(panel.confirm).y(-1F, -5).w(1F).h(20);

        panel.confirm.w(1F, -10);
        panel.content.add(tick);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    public void copyReplay()
    {
        Window.setClipboard(this.replaysToData(), "_CopyReplay");
    }

    private MapType replaysToData()
    {
        MapType replays = new MapType();
        ListType replayList = new ListType();

        replays.put("replays", replayList);

        for (Replay replay : this.getSelectedReplays())
        {
            replayList.add(replay.toData());
        }

        return replays;
    }

    public void openReplayPresets()
    {
        UIContext context = this.getContext();

        if (context != null)
        {
            this.presetController.openPresets(context, context.mouseX, context.mouseY);
        }
    }

    public void pasteReplay(MapType data)
    {
        Film film = this.panel.getData();
        ListType replays = data.getList("replays");
        Replay last = null;

        for (BaseType replayType : replays)
        {
            Replay replay = film.replays.addReplay();

            BaseValue.edit(replay, (r) -> r.fromData(replayType));
            this.assignReplayCategoryValue(replay, replay.category.get());

            last = replay;
        }

        if (last != null)
        {
            this.showNewReplay(last);
        }
    }

    private void openImportReplays()
    {
        Film film = this.panel.getData();

        if (film != null)
        {
            UIOverlay.addOverlay(this.getContext(), new UIImportReplaysPanel(film, this::importReplays), 460, 320);
        }
    }

    private void importReplays(Film source, List<Integer> indices, boolean tracks, boolean actions)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        List<Replay> sourceReplays = source.replays.getList();
        Replay last = null;

        for (int index : indices)
        {
            if (index < 0 || index >= sourceReplays.size())
            {
                continue;
            }

            MapType data = sourceReplays.get(index).toData().asMap();

            if (!tracks)
            {
                data.remove("keyframes");
                data.remove("properties");
                data.remove("pov");
            }

            if (!actions)
            {
                data.remove("actions");
            }

            data.remove("look_at_target");
            data.remove("ai_follow_target");

            Replay replay = film.replays.addReplay();

            BaseValue.edit(replay, (r) -> r.fromData(data));
            this.assignReplayCategoryValue(replay, replay.category.get());

            last = replay;
        }

        if (last != null)
        {
            this.showNewReplay(last);
        }
    }

    public void openFormEditor(ValueForm form, boolean editing, Consumer<Form> consumer)
    {
        UIElement target = this.panel;

        if (this.getRoot() != null)
        {
            target = this.getParentContainer();
        }

        UIFormPalette palette = UIFormPalette.open(target, editing, form.get(), (f) ->
        {
            for (Replay replay : this.getSelectedReplays())
            {
                replay.form.set(FormUtils.copy(f));
            }

            this.updateFilmEditor();

            if (consumer != null)
            {
                consumer.accept(f);
            }
            else if (this.formConsumer != null)
            {
                this.formConsumer.accept(f);
            }
        });

        palette.title(UIKeys.MORPH_STUDIO_PICKER_CHARACTER);
        palette.updatable();
    }

    public void addReplay()
    {
        World world = MinecraftClient.getInstance().world;
        Camera camera = this.panel.getCamera();

        BlockHitResult blockHitResult = RayTracing.rayTrace(world, camera, 64F);
        Vec3d p = blockHitResult.getPos();
        Vector3d position = new Vector3d(p.x, p.y, p.z);

        if (blockHitResult.getType() == HitResult.Type.MISS)
        {
            position.set(camera.getLookDirection()).mul(5F).add(camera.position);
        }

        this.addReplay(position, camera.rotation.x, camera.rotation.y + MathUtils.PI);
    }

    private void fromCamera(int duration)
    {
        Replay replay = ReplayFactory.fromCamera(this.panel.getData(), duration);

        this.showNewReplay(replay);
        this.openFormEditor(replay.form, false, null);
    }

    private void fromModelBlock()
    {
        UIModelBlockEntityList list = new UIModelBlockEntityList(null);
        UISearchList<ModelBlockEntity> search = new UISearchList<>(list);
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK_DESCRIPTION, (b) ->
        {
            ModelBlockEntity modelBlock = b ? list.getCurrentFirst() : null;

            if (modelBlock != null)
            {
                this.fromModelBlock(modelBlock);
            }
        });

        list.setBlocks(BBSRendering.capturedModelBlocks);
        list.background();

        search.label(UIKeys.GENERAL_SEARCH);
        search.relative(panel.confirm).y(-5).w(1F).h(UIModelBlockEntityList.ROW * 7 + 20).anchor(0F, 1F);

        panel.confirm.w(1F, -10);
        panel.content.add(search);

        UIOverlay.addOverlay(this.getContext(), panel, 240, 300);
    }

    private void fromModelBlock(ModelBlockEntity modelBlock)
    {
        this.showNewReplay(ReplayFactory.fromModelBlock(this.panel.getData(), modelBlock));
    }

    private void cutSelectionIntoReplay()
    {
        Film film = this.panel.getData();

        if (film == null || !StructureSelection.isReady())
        {
            return;
        }

        String path = StructureCut.nextPath(film.getId());
        String id = StructureManager.assetId(path);
        BlockPos min = StructureSelection.getMin();
        BlockPos max = StructureSelection.getMax();
        Vec3i size = StructureSelection.getSize();
        IKey message = UIKeys.STRUCTURE_CUT_CONFIRM.format(String.valueOf(StructureSelection.getVolume()), id);

        UIOverlay.addOverlay(this.getContext(), new UIConfirmOverlayPanel(UIKeys.STRUCTURE_CUT_TITLE, message, (confirmed) ->
        {
            if (confirmed)
            {
                StructureCut.request(path, min, max, (ok) ->
                {
                    if (ok)
                    {
                        this.addStructureReplay(id, min, size);
                    }
                });
            }
        }), 300, 140);
    }

    private void addStructureReplay(String id, BlockPos min, Vec3i size)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        this.showNewReplay(ReplayFactory.fromStructure(film, id, min, size));
    }

    public void addReplay(Vector3d position, float pitch, float yaw)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        Replay replay = ReplayFactory.atPosition(film, position, pitch, yaw);

        this.showNewReplay(replay);
        this.openFormEditor(replay.form, false, null);
    }

    private void showNewReplay(Replay replay)
    {
        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();
    }

    private void updateFilmEditor()
    {
        this.panel.getController().createEntities();
        this.panel.replayEditor.updateChannelsList();
    }

    private void openDoorsOnPath()
    {
        UIContext context = this.getContext();
        int opened = mchorse.bbs_mod.film.OpenableAuto.openAlongPaths(this.panel, this.getSelectedReplays());

        if (opened > 0)
        {
            context.notifySuccess(UIKeys.SCENE_REPLAYS_OPEN_DOORS_DONE.format(opened));
        }
        else
        {
            context.notifyInfo(UIKeys.SCENE_REPLAYS_OPEN_DOORS_NONE);
        }
    }

    private void toggleCrowdGlance()
    {
        List<Replay> picked = this.getSelectedReplays();
        boolean on = picked.stream().anyMatch((replay) -> !replay.crowdGlance.enabled.get());

        for (Replay replay : picked)
        {
            replay.crowdGlance.enabled.set(on);
        }
    }

    public void dupeReplay()
    {
        if (!this.hasReplaySelection())
        {
            return;
        }

        Replay last = null;

        for (Replay replay : this.getSelectedReplays())
        {
            Film film = this.panel.getData();
            Replay newReplay = film.replays.addReplay();

            newReplay.copy(replay);

            last = newReplay;
        }

        if (last != null)
        {
            this.showNewReplay(last);
        }
    }

    public void removeReplay()
    {
        if (!this.hasReplaySelection())
        {
            return;
        }

        Film film = this.panel.getData();
        List<Replay> removing = new ArrayList<>(this.getSelectedReplays());
        Replay focus = removing.get(0);
        int globalFocus = film.replays.getList().indexOf(focus);

        for (Replay replay : removing)
        {
            film.replays.remove(replay);
        }

        List<Replay> remaining = film.replays.getList();

        this.refreshReplayList();
        this.update();

        if (remaining.isEmpty())
        {
            this.panel.replayEditor.setReplay(null);
        }
        else
        {
            int idx = MathUtils.clamp(globalFocus, 0, remaining.size() - 1);
            Replay next = remaining.get(idx);

            this.panel.replayEditor.setReplay(next);
            this.scrollToReplay(next);
        }

        this.updateFilmEditor();
    }

    @Override
    protected String elementToString(UIContext context, int i, ReplayListEntry element)
    {
        if (element.isFolder())
        {
            return element.folderName();
        }

        int w = this.area.w - 20 - EYE_SLOT - this.indent(element);

        return context.batcher.getFont().limitToWidth(element.replay.getName(), w);
    }

    @Override
    protected int rowColor(ReplayListEntry element)
    {
        return element.color;
    }

    @Override
    protected void renderElementPart(UIContext context, ReplayListEntry element, int i, int x, int y, boolean hover, boolean selected)
    {
        int rowHeight = this.scroll.scrollItemSize;
        int textY = y + (rowHeight - context.batcher.getFont().getHeight()) / 2;

        if (element.isFolder())
        {
            int iconX = x + this.rowContentX(element) + ARROW_SLOT;
            int textX = x + iconRowTextX(this.rowContentX(element));

            this.renderTreeGuides(context, x, y, element.depth, element.lines, element.last, iconX);
            this.renderArrow(context, element, x, y, hover || selected);
            context.batcher.icon(Icons.FOLDER, RowStyle.iconColor(hover || selected), iconX, y + (rowHeight - 16) / 2);
            context.batcher.textShadow(this.elementToString(context, i, element), textX, textY, RowStyle.textColor(hover || selected));

            String count = String.valueOf(element.count);

            context.batcher.textShadow(count, this.area.ex() - ROW_PADDING - context.batcher.getFont().getWidth(count), textY, Colors.GRAY);

            return;
        }

        Replay replay = element.replay;

        this.renderTreeGuides(context, x, y, element.depth, element.lines, element.last, x + this.rowContentX(element));

        if (replay.enabled.get())
        {
            super.renderElementPart(context, element, i, x, y, hover, selected);
        }
        else
        {
            context.batcher.textShadow(this.elementToString(context, i, element), x + this.rowContentX(element), textY, RowStyle.textColor(hover || selected, Colors.GRAY));
        }

        Form form = replay.form.get();

        if (form != null)
        {
            int formX = this.area.x + this.area.w - 30;
            int my = y + rowHeight / 2;
            int formY = my - PREVIEW / 2;

            if (BBSSettings.listModelPreview.get())
            {
                context.batcher.clip(formX, y, PREVIEW, rowHeight, context);

                FormUtilsClient.renderUI(form, context, formX, formY, formX + PREVIEW, formY + PREVIEW);

                context.batcher.unclip(context);
            }

            if (replay.fp.get())
            {
                context.batcher.outlinedIcon(Icons.ARROW_UP, formX, my, 0.5F, 0.5F);
            }
        }

        this.renderEye(context, replay, y, rowHeight, hover);
        this.renderRecordingBadge(context, replay, y, rowHeight);
    }

    private int eyeX()
    {
        return this.area.x + this.area.w - 30 - EYE_SLOT - 2;
    }

    private void renderEye(UIContext context, Replay replay, int y, int rowHeight, boolean hover)
    {
        boolean visible = replay.enabled.get();
        int x = this.eyeX();
        int iconY = y + (rowHeight - 16) / 2;
        boolean over = context.mouseX >= x && context.mouseX < x + EYE_SLOT && context.mouseY >= y && context.mouseY < y + rowHeight;
        int color = over ? Colors.WHITE : (visible ? RowStyle.iconColor(hover) : Colors.setA(Colors.GRAY, 0.6F));

        context.batcher.icon(visible ? Icons.VISIBLE : Icons.INVISIBLE, color, x, iconY);
    }

    private boolean isOverEye(int mouseX)
    {
        int x = this.eyeX();

        return mouseX >= x && mouseX < x + EYE_SLOT;
    }

    private void renderRecordingBadge(UIContext context, Replay replay, int y, int rowHeight)
    {
        Film film = this.panel == null ? null : this.panel.getData();

        if (film == null)
        {
            return;
        }

        int server = FilmSyncClient.toServer(film, film.replays.getList().indexOf(replay));
        StudioLocks.Entry recording = server < 0 ? null : StudioLocks.recordingOf(film.getId(), server);

        if (StudioLocks.isShared())
        {
            List<PresenceClient.Peer> peers = PresenceClient.in(film.getId(), FilmSections.REPLAY + replay.getId());

            if (!peers.isEmpty())
            {
                int shift = recording == null ? 0 : 70;

                PresenceUi.heads(context, peers, this.eyeX() - 4 - shift, y + rowHeight / 2);
            }
        }

        if (recording == null)
        {
            return;
        }

        String rec = "\u25CF REC";
        int head = 10;
        int textW = context.batcher.getFont().getWidth(rec);
        int right = this.eyeX() - 4;
        int headX = right - head;
        int textX = headX - 4 - textW;
        int my = y + rowHeight / 2;

        context.batcher.box(textX - 3, my - 7, right + 2, my + 7, 0xCC000000);
        context.batcher.textShadow(rec, textX, my - context.batcher.getFont().getHeight() / 2, 0xFFFF3B3B);

        PlayerListEntry entry = MinecraftClient.getInstance().getNetworkHandler() == null ? null : MinecraftClient.getInstance().getNetworkHandler().getPlayerListEntry(recording.player);
        SkinTextures skin = entry != null ? entry.getSkinTextures() : DefaultSkinHelper.getSkinTextures(recording.player);

        context.batcher.flush();
        PlayerSkinDrawer.draw(context.batcher.getContext(), skin, headX, my - head / 2, head);
    }
}
