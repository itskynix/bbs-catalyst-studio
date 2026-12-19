package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.camera.clips.overwrite.ProCameraClip;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.clips.UIProCameraClip;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.elements.utils.UITimelinePanel;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.factory.IFactory;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class UIClipsPanel extends UITimelinePanel implements IUIClipsDelegate
{
    private static final int GUTTER_WIDTH = 52;
    private static final int CLASSIC_GUTTER_WIDTH = 80;

    public UIClips clips;
    public UIFilmPanel filmPanel;

    private final UIElement addClip;
    private int gutterWidth = GUTTER_WIDTH;

    private UIClip panel;
    private boolean hasClips;

    public UIClipsPanel(UIFilmPanel panel, IFactory<Clip, ClipFactoryData> factory)
    {
        this.filmPanel = panel;
        this.clips = new UIClips(this, factory);

        this.clips.relative(this).x(GUTTER_WIDTH).w(1F, -GUTTER_WIDTH).h(1F);

        this.addClip = new UIElement()
        {
            @Override
            public void resize()
            {}

            @Override
            public void render(UIContext context)
            {
                if (!this.isVisible())
                {
                    return;
                }

                FontRenderer font = context.batcher.getFont();
                String label = UIKeys.FILM_TIMELINE_ADD_CLIP.get();

                ClassicTheme.button(context.batcher, this.area, true, this.area.isInside(context));
                context.batcher.text(label, this.area.mx() - font.getWidth(label) / 2, this.area.my() - font.getHeight() / 2 + 1, Colors.WHITE);
            }

            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                if (this.isVisible() && context.mouseButton == 0 && this.area.isInside(context))
                {
                    UIClipsPanel.this.clips.openAddMenu();

                    return true;
                }

                return false;
            }
        };
        this.addClip.noCulling();
        this.addClip.setVisible(false);

        this.add(new UIRenderable(this::renderFrame), this.clips, this.addClip);
    }

    private void syncGutter()
    {
        int wanted = ClassicTheme.on() ? CLASSIC_GUTTER_WIDTH : GUTTER_WIDTH;

        if (wanted != this.gutterWidth)
        {
            this.gutterWidth = wanted;
            this.clips.relative(this).x(wanted).w(1F, -wanted).h(1F);
            this.resize();
        }

        boolean button = ClassicTheme.on() && this.clips.isVisible() && this.clips.getClips() != null && !this.clips.hasEmbeddedView();

        this.addClip.setVisible(button);

        if (button)
        {
            this.addClip.area.set(this.clips.area.x - wanted, this.clips.area.y, wanted, TimelineRulerRenderer.RULER_BLOCK_HEIGHT);
        }
    }

    private void renderFrame(UIContext context)
    {
        this.syncGutter();

        if (!this.clips.isVisible())
        {
            return;
        }

        Area timeline = this.clips.area;
        FontRenderer font = context.batcher.getFont();
        int gutter = timeline.x - this.gutterWidth;
        boolean classic = ClassicTheme.on();

        context.batcher.box(gutter, timeline.y, timeline.x, timeline.ey(), classic ? ClassicTheme.BAR : BBSSettings.deepSurface());

        if (this.clips.getClips() == null)
        {
            return;
        }

        if (this.clips.hasEmbeddedView())
        {
            return;
        }

        int top = TimelineRulerRenderer.getRulerBottom(timeline);
        int height = this.clips.toLayerY(0) - this.clips.toLayerY(1);
        String key = "bbs.ui.film.timeline.layer";

        context.batcher.clip(gutter, top, this.gutterWidth, timeline.ey() - top, context);

        for (int layer = 0; height > 0; layer++)
        {
            int y = this.clips.toLayerY(layer);

            if (y + height <= top)
            {
                break;
            }

            if (y < timeline.ey())
            {
                String label = L10n.lang(key).format(layer + 1).get();

                if (layer % 2 != 0)
                {
                    context.batcher.box(gutter, y, timeline.x, y + height, classic ? 0xff181818 : BBSSettings.baseSurface());
                }

                context.batcher.box(gutter, y + height - 1, timeline.x, y + height, Colors.setA(Colors.WHITE, 0.06F));
                context.batcher.text(label, gutter + 5, y + (height - font.getHeight()) / 2 + 1, classic ? Colors.WHITE : Colors.LIGHTEST_GRAY);
            }
        }

        context.batcher.unclip(context);
    }

    @Override
    protected UIElement getPropertiesPanel()
    {
        return this.panel;
    }

    @Override
    protected UIElement getTimeline()
    {
        return this.clips;
    }

    public UIClipsPanel target(UIElement target)
    {
        this.setTarget(target);
        this.setEmptyState(this::getEmptyLabel);

        return this;
    }

    private IKey getEmptyLabel()
    {
        if (!this.hasClips)
        {
            return null;
        }

        Clips clips = this.clips.getClips();

        return clips == null || clips.get().isEmpty()
            ? UIKeys.CAMERA_TIMELINE_EMPTY_ADD
            : UIKeys.CAMERA_TIMELINE_EMPTY_PICK;
    }

    public void setClips(Clips clips)
    {
        this.hasClips = clips != null;
        this.clips.setClips(clips);
        this.clips.setVisible(this.hasClips && this.timelineVisible);
    }

    @Override
    public void setTimelineVisible(boolean visible)
    {
        this.timelineVisible = visible;
        this.clips.setVisible(this.hasClips && visible);
    }

    public void editClip(Position position)
    {
        if (this.panel != null)
        {
            Map<Clip, Position> snapshots = this.filmPanel.getRunner().getContext().getSnapshots();
            Position newPosition = new Position();
            Position snapshot = snapshots.get(this.panel.clip);

            newPosition.copy(position);

            if (snapshot != null)
            {
                Clip top = this.panel.clip;

                for (Clip clip : snapshots.keySet())
                {
                    if (clip.layer.get() > top.layer.get())
                    {
                        top = clip;
                    }
                }

                Position topPosition = snapshots.get(top);

                if (topPosition != null)
                {
                    newPosition.point.x -= topPosition.point.x - snapshot.point.x;
                    newPosition.point.y -= topPosition.point.y - snapshot.point.y;
                    newPosition.point.z -= topPosition.point.z - snapshot.point.z;

                    newPosition.angle.yaw -= topPosition.angle.yaw - snapshot.angle.yaw;
                    newPosition.angle.pitch-= topPosition.angle.pitch - snapshot.angle.pitch;
                    newPosition.angle.roll -= topPosition.angle.roll - snapshot.angle.roll;
                    newPosition.angle.fov -= topPosition.angle.fov - snapshot.angle.fov;
                }
            }

            this.panel.editClip(newPosition);
        }
    }

    @Override
    public UIClips getClipsTimeline()
    {
        return this.clips;
    }

    @Override
    public Film getFilm()
    {
        return this.filmPanel.getData();
    }

    @Override
    public Camera getCamera()
    {
        return this.filmPanel.getCamera();
    }

    @Override
    public Clip getClip()
    {
        return this.panel == null ? null : this.panel.clip;
    }

    @Override
    public String getClipDisplayName(Clip clip)
    {
        return clip != null ? this.clips.getClipDisplayName(clip) : "";
    }

    @Override
    public void pickClip(Clip clip)
    {
        UIClip.saveScroll(this.panel);

        if (this.panel != null)
        {
            if (this.panel.clip == clip)
            {
                if (!this.panel.hasParent())
                {
                    this.attachPropertiesPanel(this.panel, 160);
                }
                this.resize();
                this.resizeTarget();
                this.panel.setVisible(this.propertiesVisible);
                this.panel.fillData();

                return;
            }
            else
            {
                this.panel.removeFromParent();
            }
        }

        if (clip == null)
        {
            this.panel = null;

            this.clips.w(1F, -GUTTER_WIDTH);
            this.clips.clearSelection();
            this.resize();

            return;
        }

        try
        {
            this.clips.embedView(null);

            if (clip instanceof ProCameraClip proCameraClip)
            {
                this.panel = new UIProCameraClip(proCameraClip, this);
            }
            else
            {
                this.panel = UIClip.createPanel(clip, this);
            }

            if (this.panel != null)
            {
                this.panel.setUndoId("clip_panel");

                this.attachPropertiesPanel(this.panel, 160);
                this.resize();
                this.resizeTarget();
                this.panel.fillData();
                this.panel.setVisible(this.propertiesVisible);
                this.panel.restoreScroll();
            }

            if (this.filmPanel.isFlying())
            {
                this.setCursor(clip.tick.get());
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        this.clips.w(1F, (this.target == null ? -160 : 0) - GUTTER_WIDTH);
        this.resize();
        this.resizeTarget();

        this.filmPanel.pickClip(clip, this);
    }

    @Override
    public boolean openClipEditor(Clip clip)
    {
        return clip != null && this.panel != null && this.panel.clip == clip && this.panel.openSubEditor();
    }

    private void resizeTarget()
    {
        if (this.target != null)
        {
            this.target.resize();
        }
    }

    @Override
    public void setFlight(boolean flight)
    {
        this.filmPanel.setFlight(flight);
    }

    @Override
    public boolean isFlying()
    {
        return this.filmPanel.isFlying();
    }

    @Override
    public int getCursor()
    {
        return this.filmPanel.getCursor();
    }

    @Override
    public void setCursor(int tick)
    {
        this.filmPanel.setCursor(tick);
    }

    @Override
    public float getCursor(float transition)
    {
        return this.filmPanel.getCursor(transition);
    }

    @Override
    public void setCursor(float tick)
    {
        this.filmPanel.setCursor(tick);
    }

    @Override
    public boolean isRunning()
    {
        return this.filmPanel.isRunning();
    }

    @Override
    public void togglePlayback()
    {
        this.filmPanel.togglePlayback();
    }

    @Override
    public boolean canUseKeybinds()
    {
        return this.filmPanel.canUseKeybinds();
    }

    @Override
    public void fillData()
    {
        if (this.panel != null)
        {
            this.panel.fillData();
        }
    }

    @Override
    public void embedView(UIElement element)
    {
        UIContext context = this.getContext();

        if (context != null)
        {
            context.closeContextMenu();
        }

        this.clips.embedView(element);
    }

    @Override
    public void markLastUndoNoMerging()
    {
        this.filmPanel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
    }

    @Override
    public <T extends BaseValue> void editMultiple(T property, Consumer<T> consumer)
    {
        DataPath path = property.getRelativePath(this.getClip());

        if (path == null)
        {
            consumer.accept(property);

            return;
        }

        for (Clip clip : this.clips.getClipsFromSelection())
        {
            BaseValue value = clip.findRecursively(path);

            if (value != null && value.getClass() == property.getClass())
            {
                consumer.accept((T) value);
            }
        }
    }

    @Override
    public void editMultiple(ValueInt property, int value)
    {
        int difference = value - property.get();
        List<Clip> clips = this.clips.getClipsFromSelection();

        for (Clip clip : clips)
        {
            ValueInt clipValue = (ValueInt) clip.get(property.getId());
            int newValue = clipValue.get() + difference;

            if (newValue < clipValue.getMin() || newValue > clipValue.getMax())
            {
                return;
            }
        }

        for (Clip clip : clips)
        {
            ValueInt clipValue = (ValueInt) clip.get(property.getId());

            clipValue.set(clipValue.get() + difference);
        }
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        if (this.clips.getClips() == null)
        {
            return;
        }

        List<Integer> selection = DataStorageUtils.intListFromData(data.getList("selection"));

        this.clips.getXAxis().view(data.getDouble("x_min"), data.getDouble("x_max"));
        this.clips.vertical.setScroll(data.getDouble("scroll"));
        this.clips.vertical.updateTarget();

        this.clips.setSelection(selection);
        this.pickClip(selection.isEmpty() ? null : CollectionUtils.getSafe(this.clips.getClips().get(), selection.get(selection.size() - 1)));
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.put("selection", DataStorageUtils.intListToData(this.clips.getSelection()));
        data.putDouble("x_min", this.clips.getXAxis().getMinValue());
        data.putDouble("x_max", this.clips.getXAxis().getMaxValue());
        data.putDouble("scroll", this.clips.vertical.getScroll());
    }
}
