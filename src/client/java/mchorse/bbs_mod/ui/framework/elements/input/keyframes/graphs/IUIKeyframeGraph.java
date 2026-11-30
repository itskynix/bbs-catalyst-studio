package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.List;

public interface IUIKeyframeGraph
{
    public static final int TOP_MARGIN = TimelineRulerRenderer.RULER_BLOCK_HEIGHT;

    public void resetView();

    public default int getLeftInset()
    {
        return 0;
    }

    public default void updateZoom()
    {}

    public default void stopZoom()
    {}

    public UIKeyframes getKeyframes();

    public default Float getAutoKeyframeTick()
    {
        UIKeyframes keyframes = this.getKeyframes();

        return keyframes == null ? null : keyframes.getAutoKeyframeTick();
    }

    public default <T> Keyframe<T> getEditTarget(Keyframe<T> keyframe)
    {
        Float tick = this.getAutoKeyframeTick();
        UIKeyframeSheet sheet = tick == null ? null : this.getSheet(keyframe);

        if (sheet == null)
        {
            return keyframe;
        }

        Keyframe<T> target = sheet.ensureKeyframe(tick);

        return target == null ? keyframe : target;
    }

    public UIKeyframeSheet getLastSheet();

    public List<UIKeyframeSheet> getSheets();

    public default void clearSelection()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.clear();
        }

        this.pickKeyframe(null);
    }

    public default void selectAll()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.all();
        }

        this.pickSelected();
    }

    public default void selectAfter(float tick, int direction)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.after(tick, direction);
        }

        this.pickSelected();
    }

    public void selectByX(int mouseX);

    public void selectInArea(Area area);

    public default Keyframe getSelected()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            Keyframe first = sheet.selection.getFirst();

            if (first != null)
            {
                return first;
            }
        }

        return null;
    }

    public default UIKeyframeSheet getSheet(Keyframe keyframe)
    {
        if (keyframe == null)
        {
            return null;
        }

        KeyframeChannel channel = (KeyframeChannel) keyframe.getParent();

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.channel == channel)
            {
                return sheet;
            }
        }

        return null;
    }

    public default UIKeyframeSheet getSheet(String id)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.id.equals(id))
            {
                return sheet;
            }
        }

        return null;
    }

    public UIKeyframeSheet getSheet(int mouseY);

    public default UIKeyframeSheet getFirstTrackSheet()
    {
        List<UIKeyframeSheet> sheets = this.getSheets();

        return sheets.isEmpty() ? null : sheets.get(0);
    }

    public boolean addKeyframe(int mouseX, int mouseY);

    public boolean addKeyframeAt(float tick, int mouseY);

    public default Keyframe addKeyframe(UIKeyframeSheet sheet, float tick, Object value)
    {
        KeyframeSegment segment = sheet.channel.find(tick);
        Keyframe extra = null;
        BaseValueBasic property = sheet.property;

        if (value == null)
        {
            if (segment != null)
            {
                value = segment.createInterpolated();
                extra = segment.a;
            }
            else if (sheet.seed != null)
            {
                value = sheet.seed.get();
            }
            else if (property != null)
            {
                value = sheet.channel.getFactory().copy(property.get());
            }
            else
            {
                value = sheet.channel.getFactory().createEmpty();
            }
        }

        sheet.channel.preNotify(IValueListener.FLAG_UNMERGEABLE);

        int index = sheet.channel.insert(tick, value);
        Keyframe keyframe = sheet.channel.get(index);

        if (extra != null)
        {
            keyframe.copyOverExtra(extra);
        }

        this.clearSelection();
        this.pickKeyframe(keyframe);
        sheet.selection.add(index);

        return keyframe;
    }

    public default Keyframe addKeyframeManually(UIKeyframeSheet sheet, float tick, Object value)
    {
        boolean inherits = value == null && !sheet.channel.isEmpty();
        Keyframe keyframe = this.addKeyframe(sheet, tick, value);

        if (keyframe != null && !inherits)
        {
            keyframe.getInterpolation().setInterp(BBSSettings.getDefaultKeyframeInterpolation());
        }

        return keyframe;
    }

    public default void removeKeyframe(Keyframe keyframe)
    {
        UIKeyframeSheet sheet = this.getSheet(keyframe);

        sheet.remove(keyframe);
        sheet.channel.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.clearSelection();
        this.pickKeyframe(null);
    }

    public default void removeSelected()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.removeSelected();
        }

        this.pickKeyframe(null);
    }

    public Pair<Keyframe, KeyframeType> findKeyframe(int mouseX, int mouseY);

    public default void pickSelected()
    {
        this.pickKeyframe(this.getSelected());
    }

    public default void onCallback(Keyframe keyframe)
    {}

    public default void pickKeyframe(Keyframe keyframe)
    {
        this.getKeyframes().pickKeyframe(keyframe);
    }

    public void selectKeyframe(Keyframe keyframe);

    public default void setTick(float tick, boolean dirty)
    {
        Keyframe selected = this.getSelected();

        if (selected == null)
        {
            return;
        }

        float diff = tick - selected.getTick();

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setTickBy(diff, dirty);
        }
    }

    public default void moveSelectedBy(float diff, boolean dirty)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setTickBy(diff, dirty);
        }
    }

    public default void setDuration(float duration)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setDuration(duration);
        }
    }

    public default void setMotionShift(float shift, boolean dirty)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                if (keyframe.supportsMotionShift()) keyframe.setMotionShift(shift, dirty);
            }
        }
        this.getKeyframes().triggerChange();
    }

    public default void setInterpolation(Interpolation interpolation)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setInterpolation(interpolation);
        }
    }

    public default void setValue(Object value, boolean unmergeable)
    {
        this.setValue(value, unmergeable, false);
    }

    public default void setValue(Object value, boolean unmergeable, boolean fromEditor)
    {
        Keyframe selected = this.getSelected();

        if (selected == null)
        {
            return;
        }

        IKeyframeFactory factory = selected.getFactory();

        this.applyValue(factory, value, selected, unmergeable, fromEditor);
    }

    public default void applyValue(IKeyframeFactory factory, Object value, Keyframe primary, boolean unmergeable, boolean fromEditor)
    {
        Float tick = fromEditor ? this.getAutoKeyframeTick() : null;

        Object before = factory.copy((tick == null ? primary : this.getEditTarget(primary)).getValue());

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.channel.getFactory() != factory)
            {
                continue;
            }

            if (tick == null)
            {
                sheet.setValue(value, before, unmergeable);
            }
            else if (!sheet.selection.getSelected().isEmpty())
            {
                Keyframe target = sheet.ensureKeyframe(tick);

                if (target != null)
                {
                    sheet.setValueOn(target, value, before, unmergeable);
                }
            }
        }
    }

    public void resize();

    public boolean mouseClicked(UIContext context);

    public void mouseReleased(UIContext context);

    public void mouseScrolled(UIContext context);

    public void handleMouse(UIContext context, int lastX, int lastY);

    public void dragKeyframes(UIContext context, Pair<Keyframe, KeyframeType> type, int originalX, int originalY, float originalT, Object originalV);

    public void render(UIContext context);

    public void postRender(UIContext context);

    public default void renderTopmostKeyframes(UIContext context)
    {}

    public void saveState(MapType extra);

    public void restoreState(MapType extra);
}
