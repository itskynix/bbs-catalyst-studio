package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.recap.RecapScene;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipTargets;
import mchorse.bbs_mod.ui.utils.bones.UIBonePickerContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.overwrite.ProCameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.recap.RecapClips;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.clips.UIKeyframeClip;
import mchorse.bbs_mod.ui.film.clips.UIProCameraClip;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.UITimelinePanel;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.DataPath;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class UIRecapClipsPanel extends UITimelinePanel implements IUIClipsDelegate, IUIClipTargets
{
    private static final Film NO_FILM = new Film();

    private final UIRecapEditor editor;
    public final UIClips clips;

    private UIClip panel;

    public UIRecapClipsPanel(UIRecapEditor editor)
    {
        this.editor = editor;

        UIRecapToolClips.setup();

        this.clips = new UIRecapClips(this, RecapClips.factory());
        this.add(this.clips.full(this));
    }

    @Override
    protected UIElement getPropertiesPanel()
    {
        return null;
    }

    @Override
    protected UIElement getTimeline()
    {
        return this.clips;
    }

    public void setRecord(RecapRecord record)
    {
        this.pickClip(null);
        this.clips.setClips(record == null ? null : record.clips);
        this.clips.loopMin = record == null ? 0 : record.inPoint;
        this.clips.loopMax = record == null ? 0 : record.outPoint;
    }

    public void markPickedKey()
    {
        mchorse.bbs_mod.utils.keyframes.Keyframe<?> key = null;

        if (this.panel instanceof UIKeyframeClip keyed && keyed.keyframes.hasParent() && keyed.keyframes.view.getGraph() != null)
        {
            key = keyed.keyframes.view.getGraph().getSelected();
        }

        mchorse.bbs_mod.recap.RecapPathPreview.mark(key == null ? null : this.panel.clip, key == null ? 0F : key.getTick());
    }

    public void writeRange(RecapRecord record)
    {
        int length = this.editor.getLength();
        int in = Math.max(0, Math.min(length, this.clips.getInPoint()));
        int out = Math.max(0, Math.min(length, this.clips.getOutPoint()));

        record.inPoint = in < out ? in : 0;
        record.outPoint = in < out ? out : 0;
    }

    public void editClip(Position position)
    {
        if (this.panel != null)
        {
            this.panel.editClip(position);
        }
    }

    @Override
    public void clipCreated(Clip clip)
    {
        if (clip instanceof DollyClip dolly)
        {
            dolly.distance.set(4F);
        }
        else if (clip instanceof TrackerClip tracker)
        {
            tracker.selector.set(RecapClips.PLAYER);
            tracker.offset.set(new Point(0D, 1.7D, -4D));
        }
    }

    @Override
    public void showTargets(UIContext context, String current, Consumer<String> callback)
    {
        context.replaceContextMenu((menu) ->
        {
            menu.action(Icons.CLOSE, UIKeys.GENERAL_NONE, Colors.NEGATIVE, () -> callback.accept(""));

            for (Map.Entry<String, String> target : RecapScene.targets().entrySet())
            {
                String id = target.getKey();
                IKey name = IKey.constant(this.targetName(id));

                if (id.equals(current))
                {
                    menu.action(Icons.POSE, name, BBSSettings.primaryColor(0), () -> callback.accept(id));
                }
                else
                {
                    menu.action(Icons.POSE, name, () -> callback.accept(id));
                }
            }
        });
    }

    @Override
    public void showTargetBones(UIContext context, String target, String current, Consumer<String> callback)
    {
        IEntity entity = RecapScene.target(target == null || target.isEmpty() ? RecapClips.PLAYER : target);
        Form form = entity == null ? null : entity.getForm();

        if (form == null)
        {
            return;
        }

        Set<String> bones = FormUtilsClient.getRenderer(form).collectMatrices(entity, 0F).keySet();

        if (bones.isEmpty())
        {
            return;
        }

        UIBonePickerContextMenu picker = new UIBonePickerContextMenu(callback);

        picker.attachments(form, bones).set(current);
        context.replaceContextMenu(picker);
    }

    @Override
    public String targetName(String target)
    {
        String name = RecapScene.targets().get(target);

        if (RecapClips.PLAYER.equals(target))
        {
            return UIRecapKeys.text("target.player");
        }

        return name == null || name.isEmpty() ? target : name;
    }

    @Override
    public Map<String, IEntity> targetEntities()
    {
        return RecapScene.targetEntities();
    }

    @Override
    public Film getFilm()
    {
        return NO_FILM;
    }

    @Override
    public Camera getCamera()
    {
        return BBSModClient.getCameraController().camera;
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

        if (this.panel != null && this.panel.clip == clip)
        {
            this.panel.fillData();

            return;
        }

        this.panel = null;

        if (clip == null)
        {
            this.clips.clearSelection();
            this.editor.showClipPanel(null);

            return;
        }

        this.clips.embedView(null);
        this.panel = clip instanceof ProCameraClip proCamera ? new UIProCameraClip(proCamera, this) : UIClip.createPanel(clip, this);

        if (this.panel != null)
        {
            this.panel.setUndoId("recap_clip_panel");
            this.editor.showClipPanel(this.panel);
            this.panel.fillData();
            this.panel.restoreScroll();
        }
        else
        {
            this.editor.showClipPanel(null);
        }
    }

    @Override
    public int getTimelineDuration(Clips clips)
    {
        return this.editor.getLength();
    }

    @Override
    public boolean pickActors()
    {
        return false;
    }

    @Override
    public UIClips getClipsTimeline()
    {
        return this.clips;
    }

    @Override
    public String formatCursorLabel(float cursor, int duration)
    {
        return mchorse.bbs_mod.recap.RecapTime.formatWithTicks((int) cursor) + " / " + mchorse.bbs_mod.recap.RecapTime.formatWithTicks(this.editor.getLength());
    }

    @Override
    public boolean openClipEditor(Clip clip)
    {
        return clip != null && this.panel != null && this.panel.clip == clip && this.panel.openSubEditor();
    }

    @Override
    public void setFlight(boolean flight)
    {
        this.editor.setFlight(flight);
    }

    @Override
    public boolean isFlying()
    {
        return this.editor.isFlying();
    }

    @Override
    public int getCursor()
    {
        return this.editor.getCursor();
    }

    @Override
    public void setCursor(int tick)
    {
        this.editor.seek(tick);
    }

    @Override
    public boolean isRunning()
    {
        return this.editor.isPlaying();
    }

    @Override
    public void togglePlayback()
    {
        this.editor.togglePlayback();
    }

    @Override
    public boolean canUseKeybinds()
    {
        return this.editor.isVisible() && this.editor.getRecord() != null;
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
    {}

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
        List<Clip> selected = this.clips.getClipsFromSelection();

        for (Clip clip : selected)
        {
            ValueInt clipValue = (ValueInt) clip.get(property.getId());
            int next = clipValue.get() + difference;

            if (next < clipValue.getMin() || next > clipValue.getMax())
            {
                return;
            }
        }

        for (Clip clip : selected)
        {
            ValueInt clipValue = (ValueInt) clip.get(property.getId());

            clipValue.set(clipValue.get() + difference);
        }
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        boolean result = super.subMouseReleased(context);

        this.editor.commitTimeline();

        return result;
    }

    private class UIRecapClips extends UIClips
    {
        private UIRecapClips(IUIClipsDelegate delegate, mchorse.bbs_mod.utils.factory.IFactory<Clip, mchorse.bbs_mod.camera.clips.ClipFactoryData> factory)
        {
            super(delegate, factory);
        }

        @Override
        public void setInPoint(int tick)
        {
            int length = UIRecapClipsPanel.this.editor.getLength();
            int in = Math.max(0, Math.min(length, tick));
            int out = this.hasInOut() ? this.getOutPoint() : length;

            if (out <= in)
            {
                out = length;
            }

            this.mark(in < out ? in : 0, in < out ? out : 0, "range.in", in);
        }

        @Override
        public void setOutPoint(int tick)
        {
            int length = UIRecapClipsPanel.this.editor.getLength();
            int out = Math.max(0, Math.min(length, tick));
            int in = this.hasInOut() ? this.getInPoint() : 0;

            if (in >= out)
            {
                in = 0;
            }

            this.mark(out > 0 ? in : 0, out, "range.out", out);
        }

        @Override
        public void clearInOut()
        {
            this.mark(0, 0, "range.cleared", 0);
        }

        private void mark(int in, int out, String message, int at)
        {
            this.loopMin = in;
            this.loopMax = out;
            this.getContext().notifyInfo(IKey.constant(UIRecapKeys.key(message).format(mchorse.bbs_mod.recap.RecapTime.formatWithTicks(at)).get()));
            UIRecapClipsPanel.this.editor.commitTimeline();
        }

        private void renderRange(UIContext context, int top)
        {
            if (!this.hasInOut())
            {
                return;
            }

            int left = this.area.x;
            int right = this.area.ex();
            int bottom = this.area.ey();
            int in = this.toGraphX(this.getInPoint());
            int out = this.toGraphX(this.getOutPoint());
            int color = BBSSettings.primaryColor(Colors.A100);

            if (in > left)
            {
                context.batcher.box(left, top, Math.min(in, right), bottom, 0x66000000);
            }

            if (out < right)
            {
                context.batcher.box(Math.max(out, left), top, right, bottom, 0x66000000);
            }

            if (in >= left && in < right)
            {
                context.batcher.box(in, top, in + 1, bottom, color);
                context.batcher.box(in, top, in + 5, top + 2, color);
                context.batcher.box(in, bottom - 2, in + 5, bottom, color);
            }

            if (out > left && out <= right)
            {
                context.batcher.box(out - 1, top, out, bottom, color);
                context.batcher.box(out - 5, top, out, top + 2, color);
                context.batcher.box(out - 5, bottom - 2, out, bottom, color);
            }
        }
        @Override
        public void render(UIContext context)
        {
            super.render(context);

            RecapRecord record = UIRecapClipsPanel.this.editor.getRecord();
            Clips clips = this.getClips();

            if (record == null || clips == null || this.hasEmbeddedView())
            {
                return;
            }

            int bottom = TimelineRulerRenderer.getRulerBottom(this.area);
            int color = RecapStyle.marker();

            context.batcher.clip(this.area, context);
            this.renderRange(context, bottom);

            for (int marker : record.markers)
            {
                int x = this.toGraphX(marker);

                context.batcher.box(x, this.area.y, x + 1, bottom, color);
                context.batcher.box(x + 1, this.area.y, x + 6, this.area.y + 5, color);

                String named = record.markerNames.get(marker);

                if (named != null && context.mouseX >= x - 2 && context.mouseX <= x + 7 && context.mouseY >= this.area.y && context.mouseY < bottom)
                {
                    int width = context.batcher.getFont().getWidth(named) + 6;
                    int lx = Math.max(this.area.x, Math.min(x + 8, this.area.ex() - width));

                    context.batcher.box(lx, this.area.y + 6, lx + width, this.area.y + 18, 0xee000000);
                    context.batcher.text(named, lx + 3, this.area.y + 8, 0xffffffff, false);
                }
            }

            this.renderDimensions(context, record, clips, bottom);

            context.batcher.unclip(context);
        }

        private void renderDimensions(UIContext context, RecapRecord record, Clips clips, int bottom)
        {
            mchorse.bbs_mod.recap.RecapDimensions dimensions = record.dimensions;

            if (dimensions.isEmpty())
            {
                return;
            }

            String here = mchorse.bbs_mod.recap.RecapWorldOverlay.dimensionOf(net.minecraft.client.MinecraftClient.getInstance().world);

            if (!dimensions.isMixed() && dimensions.getId(0).equals(here))
            {
                return;
            }

            int length = UIRecapClipsPanel.this.editor.getLength();
            int y = bottom;
            int h = 4;
            int startX = Math.max(this.area.x, this.toGraphX(0));
            int endX = Math.min(this.area.ex(), this.toGraphX(length));
            String hovered = null;
            String run = null;
            int runX = startX;

            for (int x = startX; x < endX; x += 2)
            {
                String id = this.dimensionAt(dimensions, clips, x);

                if (id != null && id.equals(run))
                {
                    continue;
                }

                if (run != null)
                {
                    this.renderStretch(context, run, runX, x, y, h);
                }

                run = id;
                runX = x;
            }

            if (run != null)
            {
                this.renderStretch(context, run, runX, endX, y, h);
            }

            int mouseX = context.mouseX;
            int mouseY = context.mouseY;

            if (mouseX >= startX && mouseX < endX && mouseY >= y - 2 && mouseY < y + h + 2)
            {
                hovered = this.dimensionAt(dimensions, clips, mouseX);
            }

            if (hovered != null)
            {
                String label = UIRecapKeys.dimensionName(hovered);
                int w = context.batcher.getFont().getWidth(label) + 6;
                int lx = Math.min(mouseX + 6, this.area.ex() - w);

                context.batcher.box(lx, y + h + 2, lx + w, y + h + 14, 0xee000000);
                context.batcher.text(label, lx + 3, y + h + 4, RecapStyle.dimension(hovered), false);
            }
        }

        private String dimensionAt(mchorse.bbs_mod.recap.RecapDimensions dimensions, Clips clips, int x)
        {
            double tick = this.fromGraphX(x);

            if (tick < 0)
            {
                return null;
            }

            float source = RecapClips.sourceTime(clips, (float) tick);

            return dimensions.at((int) Math.floor(source));
        }

        private void renderStretch(UIContext context, String id, int x1, int x2, int y, int h)
        {
            if (x2 <= x1)
            {
                return;
            }

            int color = RecapStyle.dimension(id);

            context.batcher.box(x1, y, x2, y + h, color);
            context.batcher.box(x1, y - 3, x1 + 1, y + h, color);

            String label = UIRecapKeys.dimensionName(id);
            int width = context.batcher.getFont().getWidth(label);

            if (x2 - x1 > width + 8)
            {
                context.batcher.text(label, x1 + 3, y + h + 1, mchorse.bbs_mod.utils.colors.Colors.setA(color, 0.85F), true);
            }
        }
    }
}
