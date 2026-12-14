package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.markers.SceneMarkers.Marker;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IFilmDetailsTool;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

public final class UISceneMarkers extends UIElement implements IFilmDetailsTool
{
    private static final int[] PALETTE = {0x65f9ff, 0xffd170, 0xff8589, 0xab9bff, 0x98e991};
    private final UIFilmPanel panel;
    private Film film;
    private Marker selected;
    private Replay actor;
    private boolean guides = true;
    private UIColor color;
    private boolean placing;
    private int revision;
    private UIElement selection;

    public UISceneMarkers(UIFilmPanel panel)
    {
        this.panel = panel;
        this.mouseEventPropagataion(EventPropagation.BLOCK_INSIDE);
    }

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.film.scene_marks." + id);
    }

    public boolean writable()
    {
        Film data = this.panel.getData();

        return data != null && !this.panel.isFilmReadOnly() && !this.panel.isRecording() && !this.panel.recorder.isExporting()
            && (!StudioLocks.isShared() || FilmSyncClient.isActive(data.getId()));
    }

    private boolean editable(Marker mark)
    {
        return this.film == this.panel.getData() && this.writable() && this.film.sceneMarkers.get(mark.getId()) == mark;
    }

    public boolean showsGuides()
    {
        return this.guides && !this.panel.recorder.isRecording() && !this.panel.recorder.isExporting() && !BBSModClient.getVideoRecorder().isRecording();
    }

    public Marker selectedMarker()
    {
        return this.selected;
    }

    private void closePicker()
    {
        if (this.color != null)
        {
            this.color.picker.removeFromParent();
            this.color = null;
        }
    }

    @Override
    public void closeTool()
    {
        this.close();
    }

    public void close()
    {
        this.closePicker();
        this.placing = false;
        this.selected = null;
        this.actor = null;
        this.film = null;
        this.removeFromParent();
        this.removeAll();
    }

    public void open()
    {
        Film data = this.panel.getData();
        if (data == null)
        {
            return;
        }

        this.film = data;
        this.panel.showPanel(this.panel.replayEditor);
        this.selection = this.panel.replayEditor.getSelectionPanel();
        this.panel.showDetailsTool(this);
        this.placing = false;
        this.refresh();
    }

    public void create(Vector3d point)
    {
        if (!this.writable())
        {
            return;
        }

        Film data = this.panel.getData();
        Marker mark = new Marker("");
        int index = data.sceneMarkers.getList().size();
        mark.title.set(key("name").format(index + 1).get());
        mark.color.set(PALETTE[index % PALETTE.length]);
        mark.place(point);
        BaseValue.edit(data.sceneMarkers, IValueListener.FLAG_UNMERGEABLE, list -> list.add(mark));
        this.selected = mark;
        this.guides = true;
        this.open();
    }

    public boolean moving()
    {
        return this.placing && this.hasParent() && this.canBeSeen() && this.selected != null && this.editable(this.selected);
    }

    public void place(Vector3d point)
    {
        if (this.moving())
        {
            BaseValue.edit(this.selected, IValueListener.FLAG_UNMERGEABLE, mark -> mark.place(point));
            this.placing = false;
            this.refresh();
        }
    }

    private UITrackpad coordinate(Marker mark, ValueDouble axis)
    {
        UITrackpad input = new UITrackpad(value ->
        {
            if (this.editable(mark) && Double.isFinite(value))
            {
                axis.set(value);
                this.revision = this.version();
            }
        }).increment(0.05D);

        input.setValue(axis.get());
        input.setEnabled(this.writable());
        return input;
    }

    private int version()
    {
        int value = this.writable() ? 1 : 0;
        for (Marker mark : this.film.sceneMarkers.getList())
        {
            value = value * 31 + System.identityHashCode(mark);
            value = value * 31 + mark.title.get().hashCode();
            value = value * 31 + mark.color.get();
            value = value * 31 + mark.x.get().hashCode();
            value = value * 31 + mark.y.get().hashCode();
            value = value * 31 + mark.z.get().hashCode();
        }

        return value;
    }

    private void choose(UIElement field)
    {
        field.getContext().replaceContextMenu(menu ->
        {
            int index = 0;
            for (Marker item : this.film.sceneMarkers.getList())
            {
                String title = ++index + " · " + item.title.get();
                menu.action(Icons.POINTER, IKey.raw(title), item == this.selected, () ->
                {
                    if (this.film != null && this.film.sceneMarkers.get(item.getId()) == item)
                    {
                        this.selected = item;
                        this.placing = false;
                        this.refresh();
                    }
                });
            }
        }, field.area.x, field.area.ey());
    }

    private void refresh()
    {
        this.closePicker();
        this.removeAll();
        List<Marker> marks = this.film.sceneMarkers.getList();
        if (this.selected == null || this.film.sceneMarkers.get(this.selected.getId()) != this.selected)
        {
            Marker restored = this.selected == null ? null : (Marker) this.film.sceneMarkers.get(this.selected.getId());
            this.selected = restored != null || marks.isEmpty() ? restored : marks.get(0);
            this.placing = false;
        }

        this.actor = this.panel.replayEditor.getReplay();
        this.revision = this.version();
        List<UIElement> rows = new ArrayList<>();
        UIIcon close = new UIIcon(Icons.CLOSE, (b) -> this.close());

        close.tooltip(UIKeys.GENERAL_CLOSE);
        rows.add(UI.row(UI.label(key("title")), close.w(20)).h(20));
        rows.add(new UIToggle(key("visible"), this.guides, b -> this.guides = b.getValue()));

        if (this.selected == null)
        {
            rows.add(UI.label(key("empty")));
        }
        else
        {
            Marker current = this.selected;
            int number = marks.indexOf(current) + 1;
            UIButton field = new UIButton(() -> number + " · " + current.title.get(), this::choose);
            rows.add(UI.row(field, new UIIcon(Icons.ARROW_DOWN, b -> this.choose(field)).w(20)).h(20));
            this.details(rows, current);
        }

        this.add(UI.scrollView(6, 8, rows.toArray(new UIElement[0])).full(this));
        this.resize();
    }

    private void details(List<UIElement> rows, Marker mark)
    {
        boolean write = this.writable();
        UITextbox name = new UITextbox(32, text ->
        {
            if (this.editable(mark) && !text.isBlank())
            {
                mark.title.set(text);
                this.revision = this.version();
            }
        });
        name.setText(mark.title.get());
        name.setEnabled(write);
        rows.add(UI.label(key("label")));
        rows.add(name);
        this.color = new UIColor(value ->
        {
            if (this.editable(mark) && this.selected == mark)
            {
                mark.color.set(value & Colors.RGB);
                this.revision = this.version();
            }
        });
        this.color.setColor(mark.color.get());
        this.color.setEnabled(write);
        rows.add(UI.row(UI.label(key("color")), this.color).h(20));
        rows.add(UI.label(key("position")));
        rows.add(UI.row(this.coordinate(mark, mark.x), this.coordinate(mark, mark.y), this.coordinate(mark, mark.z)).h(20));
        UIButton move = new UIButton(key(this.placing ? "cancel" : "move"), b ->
        {
            this.guides = true;
            this.placing = !this.placing;
            this.refresh();
        });
        move.setEnabled(write);
        rows.add(move);

        if (this.actor != null)
        {
            rows.add(UI.label(UIKeys.FILM_TRANSITION_SOURCE.format(this.actor.getName())));
            UIButton walk = new UIButton(UIKeys.FILM_REPLAY_WALK_HERE, b -> this.use(mark, true)).primary();
            UIButton place = new UIButton(UIKeys.FILM_REPLAY_CONTEXT_MOVE_HERE, b -> this.use(mark, false));
            walk.setEnabled(write);
            place.setEnabled(write);
            rows.add(walk);
            rows.add(place);
        }

        UIButton delete = new UIButton(key("delete"), b ->
        {
            if (this.editable(mark))
            {
                BaseValue.edit(this.film.sceneMarkers, IValueListener.FLAG_UNMERGEABLE, list -> list.getAllTyped().removeIf(item -> item == mark));
                this.refresh();
            }
        });
        delete.setEnabled(write);
        rows.add(delete);
    }

    private void use(Marker mark, boolean walk)
    {
        UIReplaysEditor editor = this.panel.replayEditor;
        if (!this.editable(mark) || !editor.canPlaceReplay(this.actor))
        {
            return;
        }

        this.placing = false;
        Vector3d point = mark.position();
        if (walk)
        {
            editor.walkReplayHere(MinecraftClient.getInstance().world, point);
        }
        else
        {
            editor.moveReplay(point.x, point.y, point.z);
        }
        this.refresh();
    }

    @Override
    public void render(UIContext context)
    {
        UIElement selection = this.panel.replayEditor.getSelectionPanel();

        if (this.panel.getData() != this.film || this.film == null || !this.panel.replayEditor.isVisible()
            || selection != null && selection != this.selection)
        {
            this.close();
            return;
        }

        if (this.actor != this.panel.replayEditor.getReplay() || this.revision != this.version())
        {
            this.refresh();
        }

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A100 | BBSSettings.deepSurface());
        super.render(context);
    }

    public void draw(UIContext context, Area area)
    {
        this.project(context, area, false);
    }

    public boolean pick(UIContext context, Area area)
    {
        return context.mouseButton == 0 && area.isInside(context) && this.project(context, area, true);
    }

    private boolean project(UIContext context, Area area, boolean picking)
    {
        Film data = this.panel.getData();
        if (!this.showsGuides() || area.w < 20 || area.h < 20 || data == null || data.sceneMarkers.getList().isEmpty() || !this.panel.replayEditor.isVisible())
        {
            return false;
        }

        Camera camera = this.panel.getCamera();
        Matrix4f view = new Matrix4f(camera.projection).mul(camera.view);
        Vector4f point = new Vector4f();
        Marker hit = null;

        for (Marker mark : data.sceneMarkers.getList())
        {
            view.transform(point.set(camera.getRelative(mark.x.get(), mark.y.get(), mark.z.get()), 1F));
            if (point.w <= 0F || Math.abs(point.z) > point.w)
            {
                continue;
            }

            int x = area.x + Math.round((point.x / point.w + 1F) * area.w / 2F);
            int y = area.y + Math.round((1F - point.y / point.w) * area.h / 2F);
            if (x < area.x || x >= area.ex() || y < area.y || y >= area.ey())
            {
                continue;
            }

            String label = context.batcher.getFont().limitToWidth(mark.title.get(), Math.min(140, area.w - 10));
            int width = context.batcher.getFont().getWidth(label) + 10;
            int left = Math.max(area.x, Math.min(area.ex() - width, x - width / 2));
            int top = Math.max(area.y, y - 42);
            int color = Colors.A100 | mark.color.get();

            if (picking)
            {
                if (Math.abs(context.mouseX - x) <= 12 && Math.abs(context.mouseY - y) <= 6
                    || context.mouseX >= left && context.mouseX < left + width && context.mouseY >= top && context.mouseY < top + 15)
                {
                    hit = mark;
                }
                continue;
            }

            int thickness = mark == this.selected ? 2 : 1;
            if (top + 15 < y)
            {
                context.batcher.box(x, top + 15, x + 1, y, color);
            }
            context.batcher.box(left, top, left + width, top + 15, Colors.A100 | BBSSettings.deepSurface());
            context.batcher.outline(left, top, left + width, top + 15, color, thickness);
            context.batcher.text(label, left + 5, top + 4, color);
        }

        if (hit != null)
        {
            this.selected = hit;
            this.open();
        }

        return hit != null;
    }
}
