package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.api.client.events.TimelineEvents;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.camera.clips.converters.IClipConverter;
import mchorse.bbs_mod.camera.clips.fx.CompoundFxClip;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.markers.FilmMarker;
import mchorse.bbs_mod.film.markers.FilmMarkers;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.network.PresenceClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.film.clips.renderer.IUIClipRenderer;
import mchorse.bbs_mod.ui.film.clips.renderer.UIClipRenderers;
import mchorse.bbs_mod.ui.film.markers.UIMarkerOverlayPanel;
import mchorse.bbs_mod.ui.film.markers.UIMarkersController;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.UITimelineCanvas;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.framework.elements.windows.GlassChrome;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.framework.elements.events.UIRemovedEvent;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.utils.context.UIChoiceMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.factory.IFactory;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.settings.values.IValueListener;
import org.joml.Vector3i;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.UUID;

public class UIClips extends UITimelineCanvas
{
    public static final IKey KEYS_CATEGORY = UIKeys.CAMERA_EDITOR_KEYS_CLIPS_TITLE;

    private static final int MARGIN = 10;
    private static final int LAYER_HEIGHT_MIN = 12;
    private static final int LAYER_HEIGHT_MAX = 48;
    private static final int SNAP_DISTANCE = 10;

    private static final Area CLIP_AREA = new Area();

    private IUIClipsDelegate delegate;
    private Clips clips;
    private IFactory<Clip, ClipFactoryData> factory;

    public Scroll vertical = new Scroll(new Area());

    private static final long CLIP_DOUBLE_CLICK_MS = 300;

    private Clip lastClickedClip;
    private long lastClipClickTime;

    private boolean canGrab;
    private boolean grabbing;
    private boolean scrubbing;
    private int grabMode;

    private final UIMarkersController markers = new UIMarkersController(this::getFilmMarkers);

    public int loopMin = 0;
    public int loopMax = 0;
    private int selectingLoop = -1;

    private List<Integer> selection = new ArrayList<>();

    private UIIcon embeddedClose;
    private UIElement embedded;

    private Vector3i addPreview;
    private int layers;
    private boolean centerScrollOnRender;

    private UIClipRenderers renderers = new UIClipRenderers();

    private List<Clip> grabbedClips = Collections.emptyList();
    private List<Clip> otherClips = Collections.emptyList();
    private Set<Integer> snappingPoints = new TreeSet<>();
    private List<Vector3i> grabbedData = new ArrayList<>();

    private UICopyPasteController copyPasteController;

    private static final int ROW_CLASSIC = 0xff181818;

    private int layerHeight = 20;
    private Supplier<String> presenceArea;

    public UIClips(IUIClipsDelegate delegate, IFactory<Clip, ClipFactoryData> factory)
    {
        super();

        this.vertical.smoothScrolling(() -> !BBSSettings.scrollingDisableSmoothnessInEditors.get());
        this.vertical.wheelScrollStep(this::getLayerHeight);

        this.copyPasteController = new UICopyPasteController(PresetManager.CLIPS, "_CopyClips")
            .supplier(this::copyClips)
            .consumer(this::pasteClips)
            .canCopy(() -> this.delegate.getClip() != null)
            .labels(UIKeys.CAMERA_TIMELINE_CONTEXT_COPY, UIKeys.CAMERA_TIMELINE_CONTEXT_PASTE);

        this.delegate = delegate;
        this.factory = factory;

        this.embeddedClose = new UIIcon(Icons.CLOSE, (b) -> this.embedView(null));
        this.embeddedClose.relative(this);

        this.context((menu) ->
        {
            UIContext context = this.getContext();
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;

            Clip clipUnderMouse = this.getClipUnder(context, mouseX, mouseY);
            if (clipUnderMouse != null)
            {
                if (!this.selection.contains(this.clips.getIndex(clipUnderMouse)))
                {
                    this.setSelected(clipUnderMouse);
                    this.delegate.pickClip(clipUnderMouse);
                }
            }

            boolean hasSelected = this.delegate.getClip() != null;

            this.copyPasteController.install(menu, context, mouseX, mouseY);

            if (this.addMarkerOptions(menu, mouseX, mouseY))
            {
                return;
            }

            if (this.fromLayerY(mouseY) < 0)
            {
                return;
            }

            menu.icon(MenuVerb.ADD, () -> this.showAdds(mouseX, mouseY)).label(UIKeys.CAMERA_TIMELINE_CONTEXT_ADD);
            menu.icon(MenuVerb.REMOVE, this::removeSelected).label(UIKeys.CAMERA_TIMELINE_CONTEXT_REMOVE_CLIPS).enabled(hasSelected);

            if (hasSelected)
            {
                this.addConverters(menu, context);
                menu.action(Icons.CUT, UIKeys.CAMERA_TIMELINE_CONTEXT_CUT, this::cut);
                menu.action(Icons.MOVE_TO, UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT, this::shiftToCursor);
                menu.action(Icons.SHIFT_TO, UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT_DURATION, this::shiftDurationToCursor);

                List<Clip> selectedClips = this.getClipsFromSelection();

                if (selectedClips.size() > 1)
                {
                    menu.action(Icons.LINK, L10n.lang("bbs.ui.camera.timeline.context.link"), () -> this.linkSelected(true));
                }

                if (selectedClips.stream().anyMatch((c) -> !c.link.get().isEmpty()))
                {
                    menu.action(Icons.CLOSE, L10n.lang("bbs.ui.camera.timeline.context.unlink"), () -> this.linkSelected(false));
                }

                if (selectedClips.isEmpty() && this.delegate.getClip() != null)
                {
                    selectedClips = Collections.singletonList(this.delegate.getClip());
                }

                boolean allFx = !selectedClips.isEmpty() && selectedClips.stream().allMatch((c) -> c instanceof FxClip);

                if (allFx && (selectedClips.size() > 1 || !(selectedClips.get(0) instanceof CompoundFxClip)))
                {
                    menu.action(Icons.SPARKLES, UIKeys.CAMERA_TIMELINE_CONTEXT_CONVERT_COMPOUND, this::convertToCompound);
                }

                if (selectedClips.size() == 1 && selectedClips.get(0) instanceof CompoundFxClip single)
                {
                    menu.action(Icons.EDIT, UIKeys.CAMERA_TIMELINE_CONTEXT_ENTER_COMPOUND, () -> this.enterCompound(single));
                }

                boolean hasCompound = selectedClips.stream().anyMatch((c) -> c instanceof CompoundFxClip);

                if (hasCompound)
                {
                    menu.action(Icons.EXPAND_ALL, UIKeys.CAMERA_TIMELINE_CONTEXT_DECOMPOSE_COMPOUND, this::decomposeCompound);
                }
            }

            menu.action(Icons.EXCHANGE, UIKeys.CAMERA_TIMELINE_CONTEXT_REORGANIZE, () -> this.clips.sortLayers());
        });

        Supplier<Boolean> canUseKeybinds = () -> this.delegate.canUseKeybinds() && !this.hasEmbeddedView();
        Supplier<Boolean> canUseKeybindsSelected = () -> this.delegate.getClip() != null && canUseKeybinds.get();

        this.keys().register(Keys.KEYFRAMES_MAXIMIZE, this::resetView).category(KEYS_CATEGORY);
        this.keys().register(Keys.DESELECT, () -> this.pickClip(null)).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.ADD_ON_TOP, this::showAddsOnTop).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.ADD_AT_CURSOR, this::showAddsAtCursor).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.ADD_AT_TICK, this::showAddsAtTick).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.COPY, () ->
        {
            if (this.copyPasteController.copy()) UIUtils.playClick();
        }).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.PASTE, () ->
        {
            UIContext context = this.getContext();

            if (this.copyPasteController.paste(context.mouseX, context.mouseY)) UIUtils.playClick();
        }).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.PRESETS, () ->
        {
            UIContext context = this.getContext();

            if (this.copyPasteController.canPreviewPresets())
            {
                this.copyPasteController.openPresets(context, context.mouseX, context.mouseY);
                UIUtils.playClick();
            }
        }).inside().category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_CUT, this::cut).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_RIPPLE_HEAD, this::rippleTrimHead).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_RIPPLE_TAIL, this::rippleTrimTail).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.TIMELINE_MARK_IN, this::setInPoint).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.TIMELINE_MARK_OUT, this::setOutPoint).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.TIMELINE_MARK_CLIP, this::markClip).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.TIMELINE_CLEAR_IN_OUT, this::clearInOut).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.PREV_EDIT_POINT, this::jumpToPreviousEditPoint).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.NEXT_EDIT_POINT, this::jumpToNextEditPoint).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SHIFT, this::shiftToCursor).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_DURATION, this::shiftDurationToCursor).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.DELETE, this::removeSelected).label(UIKeys.CAMERA_TIMELINE_CONTEXT_REMOVE_CLIPS).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_ENABLE, this::toggleEnabled).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_ALL, this::selectAll).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_TRACK, this::selectTrack).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_TRACK_BEFORE, this::selectTrackBefore).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_TRACK_AFTER, this::selectTrackAfter).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_AFTER, this::selectAfter).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_BEFORE, this::selectBefore).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_LAYER_UP, () -> this.moveSelectedBy(0, 1)).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.CLIP_LAYER_DOWN, () -> this.moveSelectedBy(0, -1)).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.FADE_IN, () ->
        {
            Clip clip = this.delegate.getClip();
            int tick = Math.max(0, this.cursorTick() - clip.tick.get());

            clip.envelope.fadeIn.set((float) tick);
            this.delegate.fillData();
        }).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.FADE_OUT, () ->
        {
            Clip clip = this.delegate.getClip();
            int tick = Math.max(0, clip.tick.get() + clip.duration.get() - this.cursorTick());

            clip.envelope.fadeOut.set((float) tick);
            this.delegate.fillData();
        }).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
    }

    public IFactory<Clip, ClipFactoryData> getFactory()
    {
        return this.factory;
    }

    public String getClipDisplayName(Clip clip)
    {
        if (clip instanceof DialogueClip cue)
        {
            String speaker = cue.speaker.get().strip();
            String line = cue.line.get().replace('\n', ' ').strip();

            if (!speaker.isEmpty() || !line.isEmpty())
            {
                return speaker.isEmpty() ? line : line.isEmpty() ? speaker : speaker + " · " + line;
            }
        }

        if (!clip.title.get().isEmpty()) return clip.title.get();
        if (!BBSSettings.editorClipAutoName.get()) return "";
        return this.renderers.get(clip).getDefaultLabel(this, clip);
    }

    private void showAdds(int mouseX, int mouseY)
    {
        UIContext context = this.getContext();

        context.replaceContextMenu((add) ->
        {
            add.action(Icons.CURSOR, UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_CURSOR, () -> this.showAddsAtCursor(context, mouseX, mouseY));
            add.action(Icons.SHIFT_TO, UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_TICK, () -> this.showAddsAtTick(context, mouseX, mouseY));

            if (this.delegate.getClip() != null)
            {
                add.action(Icons.UPLOAD, UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_ON_TOP, this::showAddsOnTop);
            }

            if (this.factory.getKeys().contains(Link.bbs("keyframe")) && this.delegate.pickActors())
            {
                add.action(Icons.EDITOR, UIKeys.CAMERA_TIMELINE_CONTEXT_FROM_PLAYER_RECORDING, () -> this.fromReplay(mouseX, mouseY));
            }
        });
    }

    private void showAddsAtCursor()
    {
        UIContext context = this.getContext();

        this.showAddsAtCursor(context, context.mouseX, context.mouseY);
    }

    private void showAddsAtCursor(UIContext context, int mouseX, int mouseY)
    {
        this.showAddClips(context, this.checkSize(this.fromGraphTick(mouseX), this.fromLayerY(mouseY), BBSSettings.getDefaultDuration()));
    }

    private void showAddsAtTick()
    {
        UIContext context = this.getContext();

        this.showAddsAtTick(context, context.mouseX, context.mouseY);
    }

    private void showAddsAtTick(UIContext context, int mouseX, int mouseY)
    {
        this.showAddClips(context, this.checkSize(this.cursorTick(), this.fromLayerY(mouseY), BBSSettings.getDefaultDuration()));
    }

    public void openAddMenu()
    {
        if (this.clips == null)
        {
            return;
        }

        int duration = BBSSettings.getDefaultDuration();
        int tick = this.cursorTick();
        Vector3i best = null;

        for (int layer = 0; layer < 128; layer++)
        {
            Vector3i candidate = this.checkSize(tick, layer, duration);

            if (candidate != null && candidate.z == duration && candidate.x == tick)
            {
                best = candidate;

                break;
            }
        }

        this.showAddClips(this.getContext(), best == null ? this.checkSize(tick, 0, duration) : best);
    }

    private void showAddsOnTop()
    {
        Clip clip = this.delegate.getClip();
        UIContext context = this.getContext();

        this.showAddClips(context, this.checkSize(clip.tick.get(), clip.layer.get() + 1, clip.duration.get()));
    }

    private Vector3i checkSize(int tick, int layer, int duration)
    {
        for (Clip clip : this.clips.get())
        {
            if (clip.layer.get() == layer)
            {
                int l1 = clip.tick.get();
                int r1 = l1 + clip.duration.get();
                int l2 = tick;
                int r2 = l2 + duration;

                if (MathUtils.isInside(l1, r1, l2, r2))
                {
                    if (l1 < r2 && r2 <= r1)
                    {
                        int diff = r2 - l1;

                        duration -= diff;
                    }
                    else if (l2 < r1 && r1 <= r2)
                    {
                        int diff = r1 - l2;

                        tick = r1;
                        duration -= diff;
                    }
                }
            }
        }

        if (duration <= 0)
        {
            return null;
        }

        return new Vector3i(tick, layer, duration);
    }

    private void showAddClips(UIContext context, Vector3i preview)
    {
        if (preview == null)
        {
            this.addPreview = null;

            this.getContext().notifyError(UIKeys.CAMERA_TIMELINE_CANT_FIT_NOTIFICATION);

            return;
        }

        if (this.isNested())
        {
            List<Link> effects = UIClipTypeMenu.effectTypes(this.factory);

            context.replaceContextMenu((add) ->
            {
                UIChoiceMenu.of(effects)
                    .icon((type) -> this.factory.getData(type).icon)
                    .label((type) -> UIKeys.C_CLIP.get(type))
                    .color((type) -> this.factory.getData(type).color)
                    .build(add, UIKeys.CAMERA_TIMELINE_KEYS_CLIPS, (type) -> this.addClip(type, preview.x, preview.y, preview.z));

                add.onClose((m) -> this.addPreview = null);
            });

            this.addPreview = preview;

            return;
        }

        if (UIClipTypeMenu.applies(this.factory))
        {
            UIClipTypeMenu menu = new UIClipTypeMenu(this.factory, (type) -> this.addClip(type, preview.x, preview.y, preview.z));

            menu.getEvents().register(UIRemovedEvent.class, (e) -> this.addPreview = null);
            context.replaceContextMenu(menu);
            this.addPreview = preview;

            return;
        }

        context.replaceContextMenu((add) ->
        {
            UIChoiceMenu.of(this.factory.getKeys())
                .icon((type) -> this.factory.getData(type).icon)
                .label((type) -> UIKeys.C_CLIP.get(type))
                .color((type) -> this.factory.getData(type).color)
                .build(add, UIKeys.CAMERA_TIMELINE_KEYS_CLIPS, (type) -> this.addClip(type, preview.x, preview.y, preview.z));

            add.onClose((m) -> this.addPreview = null);
        });

        this.addPreview = preview;
    }

    private void addClip(Link type, int tick, int layer, int duration)
    {
        Clip clip = this.factory.create(type);

        if (clip instanceof CameraClip)
        {
            ((CameraClip) clip).fromCamera(this.delegate.getCamera());
        }

        this.delegate.clipCreated(clip);
        this.addClip(clip, tick, layer, duration);
    }

    private void addClip(Clip clip, int tick, int layer, int duration)
    {
        clip.layer.set(layer);
        clip.tick.set(tick);
        clip.duration.set(duration);

        this.clips.addClip(clip);
        this.pickClip(clip);
    }

    private MapType copyClips()
    {
        MapType data = new MapType();
        ListType clips = new ListType();

        data.put("clips", clips);

        for (Clip clip : this.getClipsFromSelection())
        {
            clips.add(this.factory.toData(clip));
        }

        return data;
    }

    private void pasteClips(MapType data, int mouseX, int mouseY)
    {
        this.pasteClips(data, this.fromGraphTick(mouseX));
    }

    private void pasteClips(MapType data, int tick)
    {
        this.clearSelection();

        ListType clipsList = data.getList("clips");
        List<Clip> newClips = new ArrayList<>();
        int min = Integer.MAX_VALUE;

        try
        {
            for (BaseType type : clipsList)
            {
                MapType typeMap = type.asMap();
                Clip clip = this.factory.fromData(typeMap);

                min = Math.min(min, clip.tick.get());

                newClips.add(clip);
            }

            relink(newClips);

            for (Clip clip : newClips)
            {
                clip.tick.set(tick + (clip.tick.get() - min));
                clip.layer.set(this.clips.findFreeLayer(clip));
                this.clips.addClip(clip);
                this.addSelected(clip);
            }

            this.pickLastSelectedClip();
        }
        catch (Exception e)
        {
            e.printStackTrace();

            this.getContext().notifyError(UIKeys.CAMERA_TIMELINE_INCOMPATIBLE_PASTE);
        }
    }

    private List<Clip> getClipsUnderPlayhead(int cursor)
    {
        List<Clip> toProcess = new ArrayList<>();

        if (this.isSelecting())
        {
            for (Clip clip : this.getClipsFromSelection())
            {
                if (clip.isInside(cursor))
                {
                    toProcess.add(clip);
                }
            }
        }
        else
        {
            for (Clip clip : this.clips.get())
            {
                if (clip.isInside(cursor))
                {
                    toProcess.add(clip);
                }
            }
        }

        return toProcess;
    }

    private void cut()
    {
        int offset = this.cursorTick();
        List<Clip> toCut = this.getClipsUnderPlayhead(offset);

        if (toCut.isEmpty())
        {
            return;
        }

        this.clips.preNotify();

        for (Clip clip : toCut)
        {
            Clip copy = clip.breakDown(offset - clip.tick.get());

            if (copy != null)
            {
                clip.duration.set(clip.duration.get() - copy.duration.get());
                copy.tick.set(copy.tick.get() + clip.duration.get());
                this.clips.addClip(copy);
            }
        }

        this.clips.postNotify();

        this.clearSelection();
        this.delegate.pickClip(null);
    }

    private void rippleShiftLayer(int layer, int fromTick, int delta, Clip anchorClip)
    {
        if (delta <= 0)
        {
            return;
        }

        List<Clip> downstream = new ArrayList<>();
        for (Clip c : this.clips.get())
        {
            if (c != anchorClip && c.layer.get() == layer && c.tick.get() >= fromTick)
            {
                downstream.add(c);
            }
        }

        if (downstream.isEmpty())
        {
            return;
        }

        downstream.sort(Comparator.comparingInt((Clip c) -> c.tick.get()));

        int prevEnd = 0;
        if (anchorClip != null && anchorClip.layer.get() == layer)
        {
            prevEnd = anchorClip.tick.get() + anchorClip.duration.get();
        }
        else
        {
            for (Clip c : this.clips.get())
            {
                if (c.layer.get() == layer && !downstream.contains(c))
                {
                    int end = c.tick.get() + c.duration.get();
                    if (end <= downstream.get(0).tick.get())
                    {
                        prevEnd = Math.max(prevEnd, end);
                    }
                }
            }
        }

        for (Clip c : downstream)
        {
            int targetTick = c.tick.get() - delta;
            int newTick = Math.max(prevEnd, targetTick);
            c.tick.set(newTick);
            prevEnd = newTick + c.duration.get();
        }
    }

    public void rippleTrimHead()
    {
        int cursor = this.cursorTick();
        List<Clip> toTrim = this.getClipsUnderPlayhead(cursor);

        List<Clip> validClips = new ArrayList<>();
        for (Clip clip : toTrim)
        {
            int start = clip.tick.get();
            int end = start + clip.duration.get();

            if (cursor > start && cursor < end)
            {
                validClips.add(clip);
            }
        }

        if (validClips.isEmpty())
        {
            return;
        }

        int minStart = Integer.MAX_VALUE;
        for (Clip clip : validClips)
        {
            minStart = Math.min(minStart, clip.tick.get());
        }

        this.clips.preNotify();

        for (Clip clip : validClips)
        {
            int start = clip.tick.get();
            int oldDuration = clip.duration.get();
            int oldEnd = start + oldDuration;
            int delta = cursor - start;

            clip.duration.set(oldDuration - delta);
            clip.offsetKeyframes(-delta);

            this.rippleShiftLayer(clip.layer.get(), oldEnd, delta, clip);
        }

        if (minStart != Integer.MAX_VALUE)
        {
            this.putCursor(minStart);
        }

        this.clips.postNotify();

        if (this.delegate.getClip() != null)
        {
            this.delegate.fillData();
        }
    }

    public void rippleTrimTail()
    {
        int cursor = this.cursorTick();
        List<Clip> toTrim = this.getClipsUnderPlayhead(cursor);

        List<Clip> validClips = new ArrayList<>();
        for (Clip clip : toTrim)
        {
            int start = clip.tick.get();
            int end = start + clip.duration.get();

            if (cursor > start && cursor < end)
            {
                validClips.add(clip);
            }
        }

        if (validClips.isEmpty())
        {
            return;
        }

        this.clips.preNotify();

        for (Clip clip : validClips)
        {
            int start = clip.tick.get();
            int oldDuration = clip.duration.get();
            int oldEnd = start + oldDuration;
            int delta = oldEnd - cursor;

            clip.duration.set(cursor - start);

            this.rippleShiftLayer(clip.layer.get(), oldEnd, delta, clip);
        }

        this.clips.postNotify();

        if (this.delegate.getClip() != null)
        {
            this.delegate.fillData();
        }
    }

    private void addConverters(ContextMenuManager menu, UIContext context)
    {
        Clip clip = this.delegate.getClip();
        if (clip == null)
        {
            return;
        }

        ClipFactoryData data = this.factory.getData(clip);
        if (data == null || data.converters == null)
        {
            return;
        }

        Collection<Link> converters = data.converters.keySet();

        if (converters == null || converters.isEmpty())
        {
            return;
        }

        menu.action(Icons.REFRESH, UIKeys.CAMERA_TIMELINE_CONTEXT_CONVERT, () ->
        {
            context.replaceContextMenu((add) ->
            {
                for (Link type : converters)
                {
                    IKey label = UIKeys.CAMERA_TIMELINE_CONTEXT_CONVERT_TO.format(UIKeys.C_CLIP.get(type));

                    add.action(Icons.REFRESH, label, this.factory.getData(type).color, () -> this.convertTo(type));
                }
            });
        });
    }

    private void convertTo(Link type)
    {
        List<Clip> clipsFromSelection = this.getClipsFromSelection();

        if (clipsFromSelection.isEmpty())
        {
            return;
        }

        for (Clip clip : clipsFromSelection)
        {
            if (clip.getClass() != clipsFromSelection.get(0).getClass())
            {
                return;
            }
        }

        ClipFactoryData data = this.factory.getData(clipsFromSelection.get(clipsFromSelection.size() - 1));
        IClipConverter converter = data.converters.get(type);
        List<Clip> newClips = new ArrayList<>();

        for (Clip clip : clipsFromSelection)
        {
            Clip converted = converter.convert(clip);

            if (converted == null)
            {
                continue;
            }

            this.clips.remove(clip);
            this.clips.addClip(converted);
            newClips.add(converted);
        }

        if (newClips.isEmpty())
        {
            return;
        }

        this.clearSelection();

        for (Clip newClip : newClips)
        {
            this.addSelected(newClip);
        }

        this.pickLastSelectedClip();
    }

    private void fromReplay(int mouseX, int mouseY)
    {
        Film film = this.delegate.getFilm();

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Replay replay : film.replays.getList())
            {
                Form form = replay.form.get();

                menu.action(Icons.EDITOR, IKey.constant(form == null ? "-" : form.getFormIdOrName()), () ->
                {
                    KeyframeClip clip = new KeyframeClip();

                    clip.fov.insert(0, 50D);

                    clip.x.copyKeyframes(replay.keyframes.x);
                    clip.y.copyKeyframes(replay.keyframes.y);
                    clip.z.copyKeyframes(replay.keyframes.z);

                    clip.yaw.copyKeyframes(replay.keyframes.yaw);
                    clip.pitch.copyKeyframes(replay.keyframes.pitch);

                    for (Keyframe<Double> keyframe : clip.yaw.getKeyframes())
                    {
                        keyframe.setValue(180D + keyframe.getValue());
                    }

                    double size = Math.max(
                        clip.x.getLength(),
                        Math.max(
                            clip.y.getLength(),
                            Math.max(
                                clip.z.getLength(),
                                Math.max(clip.yaw.getLength(), clip.pitch.getLength())
                            )
                        )
                    );

                    this.addClip(clip, this.fromGraphTick(mouseX), this.fromLayerY(mouseY), (int) size);
                });
            }
        });
    }

    private void shiftToCursor()
    {
        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty())
        {
            return;
        }

        int min = Integer.MAX_VALUE;

        for (Clip clip : clips)
        {
            min = Math.min(min, clip.tick.get());
        }

        int diff = this.cursorTick() - min;

        for (Clip clip : clips)
        {
            clip.tick.set(clip.tick.get() + diff);
        }

        this.delegate.fillData();
    }

    private void shiftDurationToCursor()
    {
        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty())
        {
            return;
        }

        for (Clip clip : clips)
        {
            int offset = clip.tick.get();

            if (this.cursorTick() > offset)
            {
                clip.duration.set(this.cursorTick() - offset);
            }
            else if (this.cursorTick() < offset + clip.duration.get())
            {
                clip.tick.set(this.cursorTick());
                clip.duration.set(clip.duration.get() + offset - this.cursorTick());
            }
        }

        this.delegate.fillData();
    }

    private void removeSelected()
    {
        List<Clip> selectedClips = this.getClipsFromSelection();

        if (selectedClips.isEmpty())
        {
            return;
        }

        for (Clip clip : selectedClips)
        {
            this.clips.remove(clip);
        }

        this.pickClip(null);
    }

    public void toggleEnabled()
    {
        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty() && this.delegate.getClip() != null)
        {
            clips = Collections.singletonList(this.delegate.getClip());
        }

        if (clips.isEmpty())
        {
            int cursor = (int) Math.floor(this.cursorTick());
            List<Clip> underPlayhead = this.getClipsUnderPlayhead(cursor);
            if (!underPlayhead.isEmpty())
            {
                clips = underPlayhead;
            }
        }

        if (clips.isEmpty())
        {
            return;
        }

        this.clips.preNotify();

        for (Clip clip : clips)
        {
            boolean newState = !clip.enabled.get();
            clip.enabled.set(newState);

            if (!newState)
            {
                mchorse.bbs_mod.BBSModClient.getSounds().stopOwned(clip);
            }
        }

        this.clips.postNotify();
        this.delegate.fillData();
    }

    private void selectBefore()
    {
        int cursor = this.cursorTick();

        this.selectWhere((clip) -> clip.tick.get() < cursor);
    }

    private void selectWhere(Predicate<Clip> test)
    {
        int i = 0;

        this.clearSelection();

        for (Clip clip : this.clips.get())
        {
            if (test.test(clip))
            {
                this.selection.add(i);
            }

            i += 1;
        }

        this.delegate.pickClip(this.selection.isEmpty() ? null : this.clips.get(this.selection.get(0)));
    }

    private int layerUnderMouse()
    {
        Clip clip = this.delegate.getClip();
        int layer = this.fromLayerY(this.getContext().mouseY);

        return layer < 0 && clip != null ? clip.layer.get() : layer;
    }

    private void selectAll()
    {
        this.clearSelection();

        for (Clip clip : this.clips.get())
        {
            this.addSelected(clip);
        }

        this.pickLastSelectedClip();
    }

    private void selectTrack()
    {
        int layer = this.layerUnderMouse();

        if (layer < 0)
        {
            return;
        }

        this.clearSelection();

        for (Clip c : this.clips.get())
        {
            if (c.layer.get() == layer)
            {
                this.addSelected(c);
            }
        }

        this.pickLastSelectedClip();
    }

    private void selectTrackBefore()
    {
        int layer = this.layerUnderMouse();

        if (layer < 0)
        {
            return;
        }

        int cursor = this.cursorTick();

        this.selectWhere((c) -> c.layer.get() == layer && c.tick.get() < cursor);
    }

    private void selectTrackAfter()
    {
        int layer = this.layerUnderMouse();

        if (layer < 0)
        {
            return;
        }

        int cursor = this.cursorTick();

        this.selectWhere((c) -> c.layer.get() == layer && c.tick.get() + c.duration.get() > cursor);
    }

    private void selectAfter()
    {
        int cursor = this.cursorTick();

        this.selectWhere((clip) -> clip.tick.get() + clip.duration.get() > cursor);
    }

    private boolean isSelecting()
    {
        return !this.selection.isEmpty();
    }

    public List<Integer> getSelection()
    {
        return Collections.unmodifiableList(this.selection);
    }

    public List<Clip> getClipsFromSelection()
    {
        List<Clip> clips = new ArrayList<>();

        for (int index : this.selection)
        {
            Clip clip = this.clips.get(index);

            if (clip != null)
            {
                clips.add(clip);
            }
        }

        return clips;
    }

    public Clip getLastSelectedClip()
    {
        if (!this.isSelecting())
        {
            return null;
        }

        return this.clips.get(this.selection.get(this.selection.size() - 1));
    }

    public void setSelection(List<Integer> selection)
    {
        this.clearSelection();
        this.selection.addAll(selection);
    }

    public void clearSelection()
    {
        this.selection.clear();
    }

    public void pickClip(Clip clip)
    {
        this.setSelected(clip);
        this.delegate.pickClip(clip);
    }

    private void pickLastSelectedClip()
    {
        this.delegate.pickClip(this.getLastSelectedClip());
    }

    public void setSelected(Clip clip)
    {
        this.clearSelection();
        this.addSelected(clip);
    }

    public void addSelected(Clip clip)
    {
        int index = this.clips.getIndex(clip);

        if (index >= 0)
        {
            this.selection.remove((Integer) index);
            this.selection.add(index);
        }
    }

    private void addLinked(Clip clip)
    {
        String link = clip.link.get();

        if (link.isEmpty())
        {
            return;
        }

        for (Clip other : this.clips.get())
        {
            if (other != clip && link.equals(other.link.get()))
            {
                this.addSelected(other);
            }
        }

        this.addSelected(clip);
    }

    public static void relink(List<Clip> clips)
    {
        Map<String, String> fresh = new HashMap<>();

        for (Clip clip : clips)
        {
            String link = clip.link.get();

            if (!link.isEmpty())
            {
                clip.link.set(fresh.computeIfAbsent(link, k -> UUID.randomUUID().toString()));
            }
        }
    }

    private void linkSelected(boolean link)
    {
        List<Clip> selected = this.getClipsFromSelection();
        String id = link ? UUID.randomUUID().toString() : "";

        this.clips.preNotify(IValueListener.FLAG_UNMERGEABLE);

        for (Clip clip : selected)
        {
            clip.link.set(id);
        }

        this.clips.postNotify(IValueListener.FLAG_UNMERGEABLE);
        UIUtils.playClick();
    }

    public boolean hasSelected(int clip)
    {
        return this.selection.contains(clip);
    }

    public Clips getClips()
    {
        return this.clips;
    }

    public void setClips(Clips clips)
    {
        this.clips = clips;
        this.nestOwners.clear();
        this.nestParents.clear();
        this.nestOffset = 0;
        this.addPreview = null;

        this.centerScrollOnRender = true;
        this.clearSelection();
        this.embedView(null);

        this.resetView();
    }

    private final List<CompoundFxClip> nestOwners = new ArrayList<>();
    private final List<Clips> nestParents = new ArrayList<>();
    private int nestOffset;

    private int cursorTick()
    {
        return this.delegate.getCursor() - this.nestOffset;
    }

    private void putCursor(float tick)
    {
        this.delegate.setCursor(tick + this.nestOffset);
    }

    public boolean isNested()
    {
        return !this.nestOwners.isEmpty();
    }

    public void enterCompound(CompoundFxClip compound)
    {
        if (compound == null || this.clips == null)
        {
            return;
        }

        this.nestOwners.add(compound);
        this.nestParents.add(this.clips);
        this.nestOffset += compound.tick.get();
        this.showNested(compound.children);
        UIUtils.playClick();
    }

    public void exitToDepth(int depth)
    {
        if (depth < 0 || depth >= this.nestOwners.size())
        {
            return;
        }

        CompoundFxClip last = null;
        Clips target = this.clips;

        while (this.nestOwners.size() > depth)
        {
            int index = this.nestOwners.size() - 1;

            last = this.nestOwners.remove(index);
            target = this.nestParents.remove(index);
            this.nestOffset -= last.tick.get();
        }

        this.showNested(target);

        if (last != null && target.getIndex(last) >= 0)
        {
            this.setSelected(last);
            this.delegate.pickClip(last);
        }

        UIUtils.playClick();
    }

    private void showNested(Clips clips)
    {
        this.clips = clips;
        this.addPreview = null;
        this.centerScrollOnRender = true;

        this.clearSelection();
        this.delegate.pickClip(null);
        this.embedView(null);
        this.resetView();
    }

    private int getBreadcrumbY()
    {
        return TimelineRulerRenderer.getRulerBottom(this.area) + 2;
    }

    private List<String> getCrumbs()
    {
        List<String> crumbs = new ArrayList<>();

        crumbs.add(UIKeys.CAMERA_TIMELINE_NEST_ROOT.get());

        for (CompoundFxClip owner : this.nestOwners)
        {
            String title = owner.title.get();

            crumbs.add(title == null || title.isEmpty() ? UIKeys.CAMERA_TIMELINE_NEST_COMPOUND.get() : title);
        }

        return crumbs;
    }

    private void renderBreadcrumb(UIContext context)
    {
        if (!this.isNested())
        {
            return;
        }

        int x = this.area.x + 6;
        int y = this.getBreadcrumbY();
        List<String> crumbs = this.getCrumbs();
        int sep = context.batcher.getFont().getWidth(" > ");
        int total = 8;

        for (String crumb : crumbs)
        {
            total += context.batcher.getFont().getWidth(crumb) + sep;
        }

        context.batcher.box(x - 4, y, x - 4 + total - sep, y + 16, 0xb3000000);

        for (int i = 0; i < crumbs.size(); i++)
        {
            int w = context.batcher.getFont().getWidth(crumbs.get(i));
            boolean last = i == crumbs.size() - 1;
            boolean hover = !last && context.mouseX >= x && context.mouseX < x + w && context.mouseY >= y && context.mouseY < y + 16;

            context.batcher.text(crumbs.get(i), x, y + 4, last ? Colors.WHITE : (hover ? 0xff0088ff : Colors.LIGHTER_GRAY));
            x += w;

            if (!last)
            {
                context.batcher.text(" > ", x, y + 4, Colors.LIGHTER_GRAY);
                x += sep;
            }
        }
    }

    private boolean clickBreadcrumb(UIContext context, int mouseX, int mouseY)
    {
        if (!this.isNested() || mouseY < this.getBreadcrumbY() || mouseY >= this.getBreadcrumbY() + 16)
        {
            return false;
        }

        List<String> crumbs = this.getCrumbs();
        int sep = context.batcher.getFont().getWidth(" > ");
        int x = this.area.x + 6;

        for (int i = 0; i < crumbs.size() - 1; i++)
        {
            int w = context.batcher.getFont().getWidth(crumbs.get(i));

            if (mouseX >= x && mouseX < x + w)
            {
                this.exitToDepth(i);

                return true;
            }

            x += w + sep;
        }

        return false;
    }

    private void centerScroll()
    {
        if (this.clips == null)
        {
            return;
        }

        List<Clip> list = this.clips.get();

        if (list.isEmpty())
        {
            this.vertical.scrollToEnd();
            this.vertical.updateTarget();

            return;
        }

        int minLayer = Integer.MAX_VALUE;
        int maxLayer = 0;

        for (Clip clip : list)
        {
            int layer = clip.layer.get();

            minLayer = Math.min(minLayer, layer);
            maxLayer = Math.max(maxLayer, layer);
        }

        double scroll = this.vertical.scrollSize - (this.vertical.area.h + this.getLayerHeight() * (minLayer + maxLayer + 1)) / 2.0;

        this.vertical.setScroll(scroll);
        this.vertical.updateTarget();
    }

    private void resetView()
    {
        this.xAxis.anchor(0F);

        if (clips != null)
        {
            int duration = this.delegate.getTimelineDuration(clips);

            if (duration > 0)
            {
                this.xAxis.view(0, duration);
            }
            else
            {
                this.xAxis.set(0, 1);
            }
        }
    }

    private boolean isInRuler(int mouseY)
    {
        return mouseY >= this.area.y && mouseY < TimelineRulerRenderer.getRulerBottom(this.area);
    }

    public int fromLayerY(int mouseY)
    {
        int bottom = this.area.ey() - MARGIN;

        if (mouseY > bottom)
        {
            return -1;
        }

        mouseY -= this.getScroll();

        return (bottom - mouseY) / this.getLayerHeight();
    }

    public int toLayerY(int layer)
    {
        int h = this.getLayerHeight();

        return this.area.ey() - MARGIN - (layer + 1) * h + this.getScroll();
    }

    private int getScroll()
    {
        if (this.vertical.scrollSize < this.vertical.area.h)
        {
            return 0;
        }

        return this.vertical.scrollSize - this.vertical.area.h - (int) this.vertical.getScroll();
    }

    private int getLayerHeight()
    {
        return this.layerHeight;
    }

    public void updateLayers()
    {
        this.layers = 20;

        for (Clip clip : this.clips.get())
        {
            this.layers = Math.max(this.layers, clip.layer.get() + 1);
        }
    }

    public int fromGraphTick(int mouseX)
    {
        return (int) Math.round(this.fromGraphX(mouseX));
    }

    public void setLoopMin()
    {
        this.loopMin = this.cursorTick();
    }

    public void setLoopMax()
    {
        this.loopMax = this.cursorTick();
    }

    public void setInPoint()
    {
        this.setInPoint((int) Math.floor(this.cursorTick()));
    }

    public void setInPoint(int tick)
    {
        this.loopMin = Math.max(0, tick);
        if (this.loopMax <= this.loopMin)
        {
            this.loopMax = Math.max(this.loopMin, this.clips.calculateDuration());
        }
        this.getContext().notifyInfo(mchorse.bbs_mod.l10n.keys.IKey.raw("In Point: " + this.loopMin));
    }

    public void setOutPoint()
    {
        this.setOutPoint((int) Math.floor(this.cursorTick()));
    }

    public void setOutPoint(int tick)
    {
        this.loopMax = Math.max(0, tick);
        if (this.loopMin > this.loopMax)
        {
            this.loopMin = 0;
        }
        this.getContext().notifyInfo(mchorse.bbs_mod.l10n.keys.IKey.raw("Out Point: " + this.loopMax));
    }

    public void clearInOut()
    {
        this.loopMin = this.loopMax = 0;
        this.getContext().notifyInfo(mchorse.bbs_mod.l10n.keys.IKey.raw("Cleared In and Out points"));
    }

    public boolean hasInOut()
    {
        return this.loopMin != this.loopMax;
    }

    public int getInPoint()
    {
        return Math.min(this.loopMin, this.loopMax);
    }

    public int getOutPoint()
    {
        return Math.max(this.loopMin, this.loopMax);
    }

    public void markClip()
    {
        List<Clip> targetClips = this.getClipsFromSelection();

        if (targetClips.isEmpty() && this.delegate.getClip() != null)
        {
            targetClips = Collections.singletonList(this.delegate.getClip());
        }

        if (targetClips.isEmpty())
        {
            int cursor = (int) Math.floor(this.cursorTick());
            List<Clip> underPlayhead = this.getClipsUnderPlayhead(cursor);
            if (!underPlayhead.isEmpty())
            {
                targetClips = underPlayhead;
            }
        }

        if (targetClips.isEmpty())
        {
            return;
        }

        int minStart = Integer.MAX_VALUE;
        int maxEnd = Integer.MIN_VALUE;

        for (Clip clip : targetClips)
        {
            int start = clip.tick.get();
            int end = start + clip.duration.get();

            minStart = Math.min(minStart, start);
            maxEnd = Math.max(maxEnd, end);
        }

        if (minStart != Integer.MAX_VALUE && maxEnd != Integer.MIN_VALUE && minStart < maxEnd)
        {
            this.loopMin = minStart;
            this.loopMax = maxEnd;
            this.getContext().notifyInfo(mchorse.bbs_mod.l10n.keys.IKey.raw("Mark Clip: [" + this.loopMin + " - " + this.loopMax + "]"));
        }
    }

    public void jumpToPreviousEditPoint()
    {
        int current = (int) Math.round(this.cursorTick());
        if (this.delegate instanceof UIFilmPanel filmPanel)
        {
            this.putCursor(filmPanel.findPreviousEditPoint(current));
        }
        else if (this.clips != null)
        {
            this.putCursor(this.clips.findPreviousTick(current));
        }
    }

    public void jumpToNextEditPoint()
    {
        int current = (int) Math.round(this.cursorTick());
        if (this.delegate instanceof UIFilmPanel filmPanel)
        {
            this.putCursor(filmPanel.findNextEditPoint(current));
        }
        else if (this.clips != null)
        {
            this.putCursor(this.clips.findNextTick(current));
        }
    }

    private void verifyLoopMinMax()
    {
        int min = this.loopMin;
        int max = this.loopMax;

        this.loopMin = Math.min(min, max);
        this.loopMax = Math.max(min, max);
    }

    private FilmMarkers getFilmMarkers()
    {
        Film film = this.delegate == null ? null : this.delegate.getFilm();

        return film == null ? null : film.markers;
    }

    private FilmMarker getMarkerAt(int mouseX, int mouseY)
    {
        return this.markers.getMarkerAt(this.area, this.xAxis, mouseX, mouseY, 0);
    }

    private boolean addMarkerOptions(ContextMenuManager menu, int mouseX, int mouseY)
    {
        FilmMarkers markers = this.getFilmMarkers();

        if (markers == null || this.hasEmbeddedView() || !this.markers.isInRuler(this.area, mouseX, mouseY))
        {
            return false;
        }

        FilmMarker marker = this.getMarkerAt(mouseX, mouseY);

        if (marker == null)
        {
            int tick = Math.max(0, this.fromGraphTick(mouseX));

            menu.action(Icons.ADD, UIKeys.FILM_MARKERS_ADD, () -> this.editMarker(markers.addMarker(tick)));
        }
        else
        {
            menu.action(Icons.EDIT, UIKeys.FILM_MARKERS_EDIT, () -> this.editMarker(marker));
            menu.action(Icons.REMOVE, UIKeys.FILM_MARKERS_REMOVE, () -> markers.remove(marker));
        }

        return true;
    }

    private void commitMarkerDrag()
    {
        FilmMarker marker = this.markers.getDragged();

        if (marker == null)
        {
            return;
        }

        int tick = this.markers.getDragTick();

        this.markers.stopDrag();

        if (tick != marker.tick.get())
        {
            this.delegate.markLastUndoNoMerging();
            marker.tick.set(tick);
        }
    }

    public void editMarker(FilmMarker marker)
    {
        FilmMarkers markers = this.getFilmMarkers();

        if (markers != null && marker != null)
        {
            UIOverlay.addOverlay(this.getContext(), new UIMarkerOverlayPanel(markers, marker), 220, 190);
        }
    }

    public boolean hasEmbeddedView()
    {
        return this.embedded != null;
    }

    public void embedView(UIElement element)
    {
        this.embeddedClose.removeFromParent();

        if (this.embedded != null)
        {
            this.embedded.removeFromParent();
        }

        this.embedded = element;

        if (this.embedded != null)
        {
            this.embedded.resetFlex().full(this);

            this.prepend(this.embedded);
            this.add(this.embeddedClose);
            this.resize();
        }
    }

    @Override
    protected void afterResizeApplied()
    {
        super.afterResizeApplied();

        this.vertical.area.copy(this.area);
        this.vertical.area.h -= MARGIN;
    }

    public void updateScrollSize()
    {
        this.updateLayers();

        this.vertical.scrollSize = this.clips == null ? 0 : this.layers * this.getLayerHeight();
        this.vertical.clamp();
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context)) this.xAxis.stopZoom();
        if (this.vertical.mouseClicked(context))
        {
            return true;
        }

        if (this.area.isInside(context) && !this.hasEmbeddedView())
        {
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            boolean ctrl = Window.isCtrlPressed();
            boolean shift = Window.isShiftPressed();
            boolean alt = Window.isAltPressed();

            if (context.mouseButton == 0 && this.clickBreadcrumb(context, mouseX, mouseY))
            {
                return true;
            }

            if (context.mouseButton == 0 && this.handleLeftClick(context, mouseX, mouseY, ctrl, shift, alt))
            {
                return true;
            }
            else if (context.mouseButton == 1 && this.handleRightClick(mouseX, mouseY, ctrl, shift, alt))
            {
                return true;
            }
            else if (context.mouseButton == 2 && this.handleMiddleClick(mouseX, mouseY, ctrl, shift, alt))
            {
                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    private Clip getClipUnder(UIContext context, int mouseX, int mouseY)
    {
        if (this.clips == null)
        {
            return null;
        }

        int h = this.getLayerHeight();
        Area tempArea = new Area();
        List<Clip> clipList = this.clips.get();

        for (int i = clipList.size() - 1; i >= 0; i--)
        {
            Clip c = clipList.get(i);
            int handle = this.getClipHandle(c, context, h);
            if (handle == 1 || handle == 2)
            {
                return c;
            }
        }

        for (int i = clipList.size() - 1; i >= 0; i--)
        {
            Clip c = clipList.get(i);
            this.getClipArea(c, tempArea, h);
            if (tempArea.isInside(context))
            {
                return c;
            }
        }

        int tick = (int) Math.floor(this.xAxis.from(mouseX));
        int layerIndex = this.fromLayerY(mouseY);
        return this.clips.getClipAt(tick, layerIndex);
    }

    private boolean isClipDoubleClick(Clip clip, boolean modified)
    {
        long now = System.currentTimeMillis();
        boolean doubled = !modified && clip == this.lastClickedClip && now - this.lastClipClickTime <= CLIP_DOUBLE_CLICK_MS;

        this.lastClickedClip = doubled || modified ? null : clip;
        this.lastClipClickTime = now;

        return doubled;
    }

    private boolean handleLeftClick(UIContext context, int mouseX, int mouseY, boolean ctrl, boolean shift, boolean alt)
    {
        if (!this.hasEmbeddedView() && !this.isInRuler(mouseY))
        {
            Clip original = this.delegate.getClip();
            Clip clip = this.getClipUnder(context, mouseX, mouseY);

            if (clip != null)
            {
                int handle = this.getClipHandle(clip, context, this.getLayerHeight());
                this.grabMode = handle;
                this.canGrab = false;
                this.grabbing = true;

                if (this.grabMode != 0)
                {
                    this.setSelected(clip);
                    this.delegate.pickClip(clip);

                    this.grabbedClips = Collections.singletonList(clip);
                    this.otherClips = new ArrayList<>(this.clips.get());
                    this.otherClips.remove(clip);

                    this.grabbedData.clear();
                    this.grabbedData.add(new Vector3i(clip.tick.get(), clip.layer.get(), clip.duration.get()));
                }
                else
                {
                    if (shift)
                    {
                        this.addSelected(clip);

                        Clip last = this.getLastSelectedClip();

                        if (last != original)
                        {
                            this.delegate.pickClip(last);
                        }
                    }
                    else
                    {
                        this.setSelected(clip);
                        this.delegate.pickClip(clip);
                    }

                    if (!alt)
                    {
                        this.addLinked(clip);
                    }

                    if (this.isClipDoubleClick(clip, ctrl || shift || alt))
                    {
                        if (clip instanceof CompoundFxClip compound)
                        {
                            this.grabbing = false;
                            this.grabbedClips = Collections.emptyList();
                            this.otherClips = Collections.emptyList();
                            this.enterCompound(compound);

                            return true;
                        }

                        if (this.delegate.openClipEditor(clip))
                        {
                            this.grabbing = false;
                            this.grabbedClips = Collections.emptyList();
                            this.otherClips = Collections.emptyList();

                            return true;
                        }
                    }

                    this.grabbedClips = this.getClipsFromSelection();
                    this.otherClips = new ArrayList<>(this.clips.get());
                    this.otherClips.removeIf(this.grabbedClips::contains);

                    this.grabbedData.clear();
                    for (Clip selectedClip : this.getClipsFromSelection())
                    {
                        this.grabbedData.add(new Vector3i(selectedClip.tick.get(), selectedClip.layer.get(), selectedClip.duration.get()));
                    }
                }

                this.snappingPoints.clear();
                this.snappingPoints.add(this.cursorTick());

                if (BBSSettings.editorSnapToMarkers.get())
                {
                    int mult = this.xAxis.getMult() * 2;
                    int start = (int) this.xAxis.getMinValue();
                    int end = (int) this.xAxis.getMaxValue();
                    int max = Integer.MAX_VALUE;

                    start -= start % mult;
                    end -= end % mult;

                    start = MathUtils.clamp(start, 0, max);
                    end = MathUtils.clamp(end, mult, max);

                    for (int j = start; j <= end; j += mult)
                    {
                        this.snappingPoints.add(j);
                    }
                }
                else
                {
                    this.snappingPoints.add(0);
                }

                for (Clip otherClip : this.otherClips)
                {
                    this.snappingPoints.add(otherClip.tick.get());
                    this.snappingPoints.add(otherClip.tick.get() + otherClip.duration.get());
                }

                FilmMarkers filmMarkers = this.getFilmMarkers();

                if (filmMarkers != null && BBSSettings.editorSnapToFilmMarkers.get())
                {
                    for (FilmMarker marker : filmMarkers.getList())
                    {
                        this.snappingPoints.add(marker.tick.get());
                    }
                }

                this.setMouse(mouseX, mouseY);

                return true;
            }
        }

        if (!this.hasEmbeddedView() && !this.isInRuler(mouseY))
        {
            if (!shift)
            {
                this.clearSelection();
                this.delegate.pickClip(null);
            }

            this.marquee.press(mouseX, mouseY);
            this.setMouse(mouseX, mouseY);
            return true;
        }

        FilmMarker marker = this.hasEmbeddedView() ? null : this.getMarkerAt(mouseX, mouseY);

        if (marker != null)
        {
            this.markers.beginDrag(marker);
            this.delegate.stopPlaybackOnScrub();
            this.delegate.setCursor(marker.tick.get());
            this.setMouse(mouseX, mouseY);

            return true;
        }

        this.scrubbing = true;
        this.delegate.stopPlaybackOnScrub();
        this.putCursor(Math.max(0F, this.fromGraphCursor(mouseX)));

        return true;
    }

    private boolean handleRightClick(int mouseX, int mouseY, boolean ctrl, boolean shift, boolean alt)
    {
        return false;
    }

    private boolean handleMiddleClick(int mouseX, int mouseY, boolean ctrl, boolean shift, boolean alt)
    {
        this.navigating = true;
        this.setMouse(mouseX, mouseY);

        return true;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && !this.navigating && !this.hasEmbeddedView())
        {
            if (context.mouseWheelHorizontal != 0D)
            {
                this.panTime(context.mouseWheelHorizontal);
            }
            else if (Window.isAltPressed() && context.mouseWheel != 0D)
            {
                if (this.isSelecting())
                {
                    this.moveSelectedBy((int) Math.copySign(1, context.mouseWheel), 0);
                }
                else
                {
                    int step = (int) Math.copySign(2, context.mouseWheel);
                    this.layerHeight = MathUtils.clamp(this.layerHeight - step, LAYER_HEIGHT_MIN, LAYER_HEIGHT_MAX);
                }
            }
            else if (Window.isShiftPressed() && !Window.isCtrlPressed())
            {
                this.vertical.mouseScroll(context);
            }
            else if (context.mouseWheel != 0D)
            {
                this.zoomTimeAt(context, context.mouseWheel);
            }

            return true;
        }

        return super.subMouseScrolled(context);
    }

    private void moveSelectedBy(int dx, int dy)
    {
        List<Clip> selected = this.getClipsFromSelection();

        if (selected.isEmpty())
        {
            return;
        }

        List<Vector3i> data = new ArrayList<>(selected.size());

        for (Clip clip : selected)
        {
            data.add(new Vector3i(clip.tick.get(), clip.layer.get(), clip.duration.get()));
        }

        List<Clip> others = new ArrayList<>(this.clips.get());

        others.removeIf(selected::contains);

        int[] adjusted = this.resolveCollisions(others, data, dx, dy);

        if (adjusted[0] == 0 && adjusted[1] == 0)
        {
            return;
        }

        for (int i = 0; i < selected.size(); i++)
        {
            Vector3i clipData = data.get(i);

            this.setClipData(selected.get(i), clipData.x() + adjusted[0], clipData.y() + adjusted[1], clipData.z());
        }

        this.delegate.fillData();
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.hasEmbeddedView())
        {
            return super.subMouseReleased(context);
        }

        this.vertical.mouseReleased(context);

        this.commitMarkerDrag();

        if (this.scrubbing)
        {
            this.putCursor(Math.max(0F, this.fromGraphCursor(context.mouseX)));
        }

        if (this.marquee.isActive())
        {
            this.pickLastSelectedClip();
        }

        if (this.grabbing && this.canGrab && this.grabMode == 0 && this.dropConflict)
        {
            this.revertGrab();
        }

        this.dropConflict = false;
        this.edgeRejected = false;
        this.grabMode = 0;
        this.grabbing = false;
        this.marquee.reset();
        this.scrubbing = false;
        this.navigating = false;
        this.selectingLoop = -1;

        this.grabbedClips = Collections.emptyList();
        this.otherClips = Collections.emptyList();
        this.snappingPoints.clear();
        this.grabbedData.clear();

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        this.xAxis.stopZoom();
        if (this.embedded != null && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.embedView(null);
            UIUtils.playClick();

            return true;
        }

        if (this.delegate.canUseKeybinds() && !this.hasEmbeddedView() && !context.isFocused())
        {
            if (context.isPressed(GLFW.GLFW_KEY_UP) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.jumpToPreviousEditPoint();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_DOWN) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.jumpToNextEditPoint();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_D) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.toggleEnabled();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_X) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.markClip();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_I) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.setInPoint((int) Math.floor(this.cursorTick()));
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_O) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.setOutPoint((int) Math.floor(this.cursorTick()));
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_X) && Window.isAltPressed() && !Window.isCtrlPressed() && !Window.isShiftPressed())
            {
                this.clearInOut();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_C) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.cut();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_Q) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.rippleTrimHead();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_E) && !Window.isCtrlPressed() && !Window.isAltPressed() && !Window.isShiftPressed())
            {
                this.rippleTrimTail();
                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.grabbing || this.scrubbing || this.navigating || this.marquee.isPressed()
            || this.selectingLoop >= 0 || this.markers.isDragging() || this.hasEmbeddedView())
        {
            this.xAxis.stopZoom();
        }
        else
        {
            this.xAxis.updateZoom();
        }

        this.updateScrollSize();

        if (this.centerScrollOnRender)
        {
            this.centerScrollOnRender = false;
            this.centerScroll();
        }

        if (this.clips != null && !this.hasEmbeddedView())
        {
            BBSProfiler.begin(BBSProfiler.Timer.UI_TIMELINE);
            this.vertical.drag(context);
            this.handleInput(context.mouseX, context.mouseY);
            this.handleScrolling(context.mouseX, context.mouseY);
            this.renderCameraWork(context);
            BBSProfiler.end(BBSProfiler.Timer.UI_TIMELINE);
        }

        super.render(context);
        this.renderPresence(context);

        if (this.delegate != null)
        {
            TimelineEvents.OVERLAY.invoker().render(this.delegate.getFilm(), context, this.area,
                tick -> this.toGraphX((float) tick));
        }
    }

    public void presenceArea(Supplier<String> area)
    {
        this.presenceArea = area;
    }

    private void renderPresence(UIContext context)
    {
        String area = this.presenceArea == null ? null : this.presenceArea.get();

        if (area == null || area.isEmpty() || this.delegate == null || this.delegate.getFilm() == null || !StudioLocks.isShared())
        {
            return;
        }

        String film = this.delegate.getFilm().getId();

        if (this.area.isInside(context) && !this.hasEmbeddedView())
        {
            PresenceClient.hover(area, (float) this.fromGraphX(context.mouseX), (float) Math.max(0, this.fromLayerY(context.mouseY)));
        }

        List<PresenceClient.Peer> cursors = PresenceClient.cursors(film, area);

        if (cursors.isEmpty())
        {
            return;
        }

        context.batcher.clip(this.area, context);

        for (PresenceClient.Peer peer : cursors)
        {
            PresenceUi.cursor(context, peer, this.toGraphX(peer.tick), this.toLayerY((int) peer.row) + this.getLayerHeight() / 2);
        }

        context.batcher.unclip(context);
    }

    private void handleInput(int mouseX, int mouseY)
    {
        if (this.markers.isDragging())
        {
            this.markers.dragTo(this.fromGraphTick(mouseX));
        }
        else if (this.scrubbing)
        {
            this.putCursor(Math.max(0F, this.fromGraphCursor(mouseX)));
        }
        else if (this.selectingLoop == 0)
        {
            this.loopMin = MathUtils.clamp(this.fromGraphTick(mouseX), 0, this.loopMax);
        }
        else if (this.selectingLoop == 1)
        {
            this.loopMax = MathUtils.clamp(this.fromGraphTick(mouseX), this.loopMin, Integer.MAX_VALUE);
        }
        else if (this.marquee.isPressed())
        {
            if (this.marquee.update(mouseX, mouseY))
            {
                this.captureSelection(this.marquee.getArea());
            }
        }
        else if (this.grabbing)
        {
            if (this.canGrab)
            {
                this.dragClips(mouseX, mouseY);

                this.lastX = mouseX;
                this.lastY = mouseY;
            }
            else if (Math.abs(mouseX - this.initialX) > 1 || Math.abs(mouseY - this.initialY) > 1 || Window.isAltPressed())
            {
                this.canGrab = true;
            }
        }
    }

    private void dragClips(int mouseX, int mouseY)
    {
        this.clips.preNotify(IValueListener.FLAG_BATCH | IValueListener.FLAG_UNMERGEABLE);
        this.dragClipsBatched(mouseX, mouseY);
        this.clips.postNotify(IValueListener.FLAG_BATCH | IValueListener.FLAG_UNMERGEABLE);
    }

    private void dragClipsBatched(int mouseX, int mouseY)
    {
        List<Clip> others = this.otherClips;
        int dx = this.fromGraphTick(mouseX) - this.fromGraphTick(this.initialX);
        int dy = this.fromLayerY(mouseY) - this.fromLayerY(this.initialY);

        if (this.grabMode != 0 && Window.isShiftPressed())
        {
            this.dragEnvelope(this.grabMode == 1, mouseX);
        }
        else if (this.grabMode == 0) this.moveClips(others, dx, dy);
        else if (this.grabMode == 1) this.dragLeftEdge(others, dx, dy);
        else if (this.grabMode == 2) this.dragRightEdge(others, dx, dy);

        this.delegate.fillData();
    }

    private void dragEnvelope(boolean left, int mouseX)
    {
        Clip clip = this.grabbedClips.get(this.grabbedClips.size() - 1);
        Vector3i data = this.grabbedData.get(this.grabbedData.size() - 1);
        int tick = data.x();
        int duration = data.z();
        int mouse = this.fromGraphTick(mouseX);

        this.setClipData(clip, tick, data.y(), duration);
        clip.envelope.enabled.set(true);

        if (left)
        {
            clip.envelope.fadeIn.set((float) MathUtils.clamp(mouse - tick, 0, duration));
        }
        else
        {
            clip.envelope.fadeOut.set((float) MathUtils.clamp(tick + duration - mouse, 0, duration));
        }
    }

    private void moveClips(List<Clip> others, int dx, int dy)
    {
        dx += this.snapMove(others, dx, dy);

        this.noteConflict(others, dx, dy);

        int[] adjusted = this.resolveCollisions(others, this.grabbedData, dx, dy);

        for (int i = 0; i < this.grabbedClips.size(); i++)
        {
            Vector3i v = this.grabbedData.get(i);

            this.setClipData(this.grabbedClips.get(i), v.x() + adjusted[0], v.y() + adjusted[1], v.z());
        }
    }

    private int snapMove(List<Clip> others, int dx, int dy)
    {
        if (Window.isAltPressed())
        {
            return 0;
        }

        int edge = this.grabbedEdge() + dx;
        int edgeX = this.toGraphX(edge);
        int best = SNAP_DISTANCE + 1;
        int delta = 0;

        for (int point : this.snappingPoints)
        {
            int pixels = Math.abs(edgeX - this.toGraphX(point));

            if (pixels < best && !this.collisionExists(others, this.grabbedData, dx + point - edge, dy))
            {
                best = pixels;
                delta = point - edge;
            }
        }

        return delta;
    }

    private int grabbedEdge()
    {
        int best = Integer.MAX_VALUE;
        int edge = 0;

        for (Vector3i v : this.grabbedData)
        {
            for (int candidate : new int[] {v.x(), v.x() + v.z()})
            {
                int pixels = Math.abs(this.toGraphX(candidate) - this.initialX);

                if (pixels < best)
                {
                    best = pixels;
                    edge = candidate;
                }
            }
        }

        return edge;
    }

    private void dragLeftEdge(List<Clip> others, int dx, int dy)
    {
        Vector3i data = grabbedData.get(grabbedData.size() - 1);
        Clip clip = grabbedClips.get(grabbedClips.size() - 1);
        int tick = data.x();
        int right = tick + data.z();
        int minLeft = others.stream()
            .filter((o) -> this.sameLayer(o, clip) && !this.overlapCompatible(o, clip) && o.tick.get() + o.duration.get() <= tick)
            .mapToInt((o) -> o.tick.get() + o.duration.get())
            .max()
            .orElse(0);

        int rawTick = this.snapEdge(tick + dx);
        int newTick = MathUtils.clamp(rawTick, minLeft, right - 1);

        this.noteEdge(others, clip, true, minLeft, rawTick < minLeft);

        this.setClipData(clip, newTick, data.y(), right - newTick);
    }

    private void dragRightEdge(List<Clip> others, int dx, int dy)
    {
        Vector3i data = grabbedData.get(grabbedData.size() - 1);
        Clip clip = grabbedClips.get(grabbedClips.size() - 1);
        int tick = data.x();
        int maxRight = others.stream()
            .filter((o) -> this.sameLayer(o, clip) && !this.overlapCompatible(o, clip) && o.tick.get() >= tick + data.z())
            .mapToInt((o) -> o.tick.get())
            .min()
            .orElse(Integer.MAX_VALUE);

        int rawEnd = this.snapEdge(tick + data.z() + dx);
        int newEnd = MathUtils.clamp(rawEnd, tick + 1, maxRight);

        this.noteEdge(others, clip, false, maxRight, rawEnd > maxRight);

        this.setClipData(clip, tick, data.y(), newEnd - tick);
    }

    private int snapEdge(int tick)
    {
        if (Window.isAltPressed())
        {
            return tick;
        }

        int best = SNAP_DISTANCE + 1;
        int tickX = this.toGraphX(tick);
        int snapped = tick;

        for (int point : this.snappingPoints)
        {
            int pixels = Math.abs(tickX - this.toGraphX(point));

            if (pixels < best)
            {
                best = pixels;
                snapped = point;
            }
        }

        return snapped;
    }

    private int[] resolveCollisions(List<Clip> others, List<Vector3i> data, int dx, int dy)
    {
        for (Vector3i v : data)
        {
            if (v.x() + dx < 0) dx = -v.x();
            if (v.y() + dy < 0) dy = -v.y();
        }

        int dir = 0;

        while ((dx != 0 || dy != 0) && this.collisionExists(others, data, dx, dy))
        {
            if (dir % 2 == 0 && dx != 0) dx -= Integer.signum(dx);
            if (dir % 2 == 1 && dy != 0) dy -= Integer.signum(dy);

            dir += 1;
        }

        return new int[]{dx, dy};
    }

    private boolean collisionExists(List<Clip> others, List<Vector3i> data, int dx, int dy)
    {
        for (int i = 0; i < data.size(); i++)
        {
            Vector3i v = data.get(i);

            int newTick = v.x() + dx;
            int newLayer = v.y() + dy;
            int newDuration = newTick + v.z();

            if (newTick < 0 || newLayer < 0)
            {
                return true;
            }

            for (Clip other : others)
            {
                if (!this.overlapAllowed(i, other) && other.layer.get() == newLayer && MathUtils.isInside(newTick, newDuration, other.tick.get(), other.tick.get() + other.duration.get()))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean overlapCompatible(Clip a, Clip b)
    {
        return Clip.canOverlap(a, b);
    }

    private final Map<Clip, Long> flashes = new HashMap<>();
    private boolean dropConflict;
    private boolean edgeRejected;

    private void flashClip(Clip clip)
    {
        this.flashes.put(clip, System.nanoTime());
    }

    private float flashIntensity(Clip clip)
    {
        Long start = this.flashes.get(clip);

        if (start == null)
        {
            return 0F;
        }

        long elapsed = System.nanoTime() - start;

        if (elapsed >= 780_000_000L)
        {
            this.flashes.remove(clip);

            return 0F;
        }

        double phase = (elapsed % 260_000_000L) / 260_000_000D;

        return (float) (0.5D - 0.5D * Math.cos(phase * Math.PI * 2D));
    }

    private List<Clip> findConflicts(List<Clip> others, int dx, int dy)
    {
        List<Clip> hit = new ArrayList<>();

        for (int i = 0; i < this.grabbedData.size(); i++)
        {
            Vector3i v = this.grabbedData.get(i);
            int newTick = v.x() + dx;
            int newLayer = v.y() + dy;

            for (Clip other : others)
            {
                if (!this.overlapAllowed(i, other) && other.layer.get() == newLayer && MathUtils.isInside(newTick, newTick + v.z(), other.tick.get(), other.tick.get() + other.duration.get()) && !hit.contains(other))
                {
                    hit.add(other);
                }
            }
        }

        return hit;
    }

    private void noteConflict(List<Clip> others, int dx, int dy)
    {
        for (Vector3i v : this.grabbedData)
        {
            if (v.x() + dx < 0) dx = -v.x();
            if (v.y() + dy < 0) dy = -v.y();
        }

        List<Clip> hit = this.findConflicts(others, dx, dy);
        boolean was = this.dropConflict;

        this.dropConflict = !hit.isEmpty();

        if (this.dropConflict && !was)
        {
            for (Clip clip : hit)
            {
                this.flashClip(clip);
            }

            for (Clip clip : this.grabbedClips)
            {
                this.flashClip(clip);
            }

            UIUtils.playCriticalError();
        }
    }

    private void noteEdge(List<Clip> others, Clip clip, boolean left, int limit, boolean exceeded)
    {
        if (!exceeded)
        {
            this.edgeRejected = false;

            return;
        }

        if (this.edgeRejected)
        {
            return;
        }

        this.edgeRejected = true;

        for (Clip other : others)
        {
            if (this.sameLayer(other, clip) && !this.overlapCompatible(other, clip) && (left ? other.tick.get() + other.duration.get() == limit : other.tick.get() == limit))
            {
                this.flashClip(other);
            }
        }

        this.flashClip(clip);
        UIUtils.playCriticalError();
    }

    private void revertGrab()
    {
        if (this.grabbedClips.size() != this.grabbedData.size())
        {
            return;
        }

        for (int i = 0; i < this.grabbedClips.size(); i++)
        {
            Vector3i v = this.grabbedData.get(i);

            this.setClipData(this.grabbedClips.get(i), v.x(), v.y(), v.z());
            this.flashClip(this.grabbedClips.get(i));
        }

        this.delegate.fillData();
        UIUtils.playCriticalError();
    }

    private boolean overlapAllowed(int index, Clip other)
    {
        return index < this.grabbedClips.size() && this.overlapCompatible(this.grabbedClips.get(index), other);
    }

    private void renderCrossfades(UIContext context, int h)
    {
        List<Clip> clips = this.clips.get();

        for (Clip a : clips)
        {
            if (a.overlapKind() == Clip.OverlapKind.NONE || !a.enabled.get())
            {
                continue;
            }

            for (Clip b : clips)
            {
                if (a == b || !this.overlapCompatible(a, b) || !b.enabled.get() || !this.sameLayer(a, b))
                {
                    continue;
                }

                int start = b.tick.get();
                int end = a.tick.get() + a.duration.get();

                if (a.tick.get() >= start || end >= b.tick.get() + b.duration.get() || end <= start)
                {
                    continue;
                }

                int x1 = this.toGraphX(start);
                int x2 = this.toGraphX(end);

                if (x2 - x1 < 3 || x2 < this.area.x || x1 > this.area.ex())
                {
                    continue;
                }

                int top = this.toLayerY(a.layer.get()) + 2;
                int height = h - 4;

                context.batcher.box(x1, top, x2, top + height, 0x44000000);

                int steps = Math.min(x2 - x1, 120);

                for (int i = 0; i < steps; i++)
                {
                    float p = (i + 0.5F) / steps;
                    float x = x1 + (x2 - x1) * (i / (float) steps);
                    float w = Math.max(1F, (x2 - x1) / (float) steps);
                    float smooth = p * p * (3F - 2F * p);
                    boolean audio = a.overlapKind() == Clip.OverlapKind.AUDIO;
                    float fadeOut = audio ? (float) Math.cos(p * Math.PI / 2D) : 1F - smooth;
                    float fadeIn = audio ? (float) Math.sin(p * Math.PI / 2D) : smooth;
                    float yOut = top + height * (1F - fadeOut);
                    float yIn = top + height * (1F - fadeIn);

                    if (a.overlapKind() != Clip.OverlapKind.CAMERA)
                    {
                        context.batcher.box(x, yOut, x + w, yOut + 2F, 0xddffffff);
                    }


                    context.batcher.box(x, yIn, x + w, yIn + 2F, 0xddffffff);
                }

                context.batcher.outline(x1, top, x2, top + height, 0x88ffffff);
            }
        }
    }

    private boolean sameLayer(Clip a, Clip b)
    {
        return a.layer.get().equals(b.layer.get());
    }

    private void setClipData(Clip clip, int newTick, int newLayer, int newDuration)
    {
        if (clip.tick.get() != newTick && clip.duration.get() != newDuration)
        {
            clip.shiftLeft(newTick);
        }

        clip.tick.set(newTick);
        clip.duration.set(newDuration);
        clip.layer.set(newLayer);
    }

    private void captureSelection(Area area)
    {
        this.clearSelection();

        for (Clip clip : this.clips.get())
        {
            Area clipArea = new Area();

            int x = this.toGraphX(clip.tick.get());
            int y = this.toLayerY(clip.layer.get());

            clipArea.set(x, y, this.toGraphX(clip.tick.get() + clip.duration.get()) - x, this.getLayerHeight());

            if (area.intersects(clipArea))
            {
                this.addSelected(clip);
            }
        }
    }

    private void handleScrolling(int mouseX, int mouseY)
    {
        if (this.navigating)
        {
            this.dragTimeBy(mouseX - this.lastX);
            this.vertical.scrollBy(this.lastY - mouseY);
            this.vertical.clamp();

            this.lastX = mouseX;
            this.lastY = mouseY;

            this.xAxis.calculateMultiplier();
        }
    }

    private void renderCameraWork(UIContext context)
    {
        Batcher2D batcher = context.batcher;
        Area area = this.area;
        int h = this.getLayerHeight();
        int leftEdge = this.toGraphX(0);
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);

        boolean classic = ClassicTheme.on();

        area.render(batcher, classic ? ClassicTheme.BAR : BBSSettings.deepSurface());
        batcher.clipBox(this.vertical.area.x, rulerBottom, this.vertical.area.ex(), this.vertical.area.ey(), context);

        batcher.beginBatch();

        try
        {
            for (int i = 0; i < this.layers; i++)
            {
                int ly = this.toLayerY(i);

                if (i % 2 != 0)
                {
                    batcher.box(leftEdge, ly, this.area.ex(), ly + h, classic ? ROW_CLASSIC : BBSSettings.baseSurface());
                }
            }
        }
        finally
        {
            batcher.endBatch();
        }

        this.renderOutOfRange(batcher, leftEdge);

        batcher.unclip(context);
        batcher.clip(this.area, context);

        this.renderTickMarkers(context, area.y, area.h);

        batcher.unclip(context);
        batcher.clipBox(this.vertical.area.x, rulerBottom, this.vertical.area.ex(), this.vertical.area.ey(), context);

        if (BBSSettings.editorTimelineGrid.get())
        {
            TimelineRulerRenderer.renderGrid(
                context,
                area,
                rulerBottom,
                (int) this.xAxis.getMinValue(),
                this.delegate.getTimelineDuration(this.clips),
                this::toGraphX,
                TimeUtils::formatTime
            );
        }

        List<Clip> clips = this.clips.get();

        for (int i = 0, c = clips.size(); i < c; i++)
        {
            Clip clip = clips.get(i);
            IUIClipRenderer renderer = this.renderers.get(clip);

            Area clipArea = this.getClipArea(clip, CLIP_AREA, h);

            if (clipArea.ex() < area.x - 20 || clipArea.x > area.ex() + 20)
            {
                continue;
            }

            boolean selected = this.hasSelected(i);

            if (!this.hasEmbeddedView())
            {
                clipArea.y += 1;
                clipArea.h -= 2;
            }

            renderer.renderClip(context, this, clip, clipArea, selected, this.delegate.getClip() == clip);

            float flash = this.flashIntensity(clip);

            if (flash > 0F)
            {
                context.batcher.outline(clipArea.x, clipArea.y, clipArea.ex(), clipArea.ey(), Colors.setA(GlassChrome.FLASH, flash), 2);
            }

            if (!selected && !this.grabbing && !this.marquee.isPressed() && clipArea.isInside(context))
            {
                context.batcher.outline(clipArea.x, clipArea.y, clipArea.ex(), clipArea.ey(), Colors.WHITE);
            }

            int clipHandle = this.getClipHandle(clip, context, h);
            int color = this.grabMode != 0 ? Colors.WHITE : Colors.A50;

            if (clipHandle == 1 || (selected && this.grabMode == 1))
            {
                context.batcher.icon(Icons.CLIP_HANLDE_LEFT, color, clipArea.x, clipArea.y + 10, 0F, 0.5F);
            }
            else if (clipHandle == 2 || (selected && this.grabMode == 2))
            {
                context.batcher.icon(Icons.CLIP_HANLDE_RIGHT, color, clipArea.ex(), clipArea.y + 10, 1F, 0.5F);
            }
        }

        this.renderCrossfades(context, h);
        this.renderAddPreview(context, h);
        this.renderLoopingRegion(context, area.y);

        batcher.unclip(context);
        batcher.clip(this.area, context);

        this.markers.render(context, this.area, this.xAxis, 0);

        float cursor = this.delegate.getTimelineCursor(context.getTransition()) - this.nestOffset;
        String label = this.delegate.formatCursorLabel(cursor, this.delegate.getTimelineDuration(this.clips));

        renderCursor(context, label, area, this.toGraphX(cursor));
        this.renderSelection(context);
        this.renderBreadcrumb(context);

        batcher.unclip(context);
        batcher.clip(this.vertical.area, context);

        this.vertical.renderScrollbar(batcher);

        batcher.unclip(context);
    }

    private Area getClipArea(Clip clip, Area area, int h)
    {
        int tick = clip.tick.get();
        int x = this.toGraphX(tick);
        int y = this.toLayerY(clip.layer.get());
        int w = this.toGraphX(tick + clip.duration.get()) - x;

        area.set(x, y, w, h);

        return area;
    }

    private int getClipHandle(Clip clip, UIContext context, int h)
    {
        Area clipArea = this.getClipArea(clip, CLIP_AREA, h);
        int separation = Math.min(clipArea.w / 2, 5);

        if (clipArea.isInside(context))
        {
            if (Window.isCtrlPressed())
            {
                return 0;
            }

            if (context.mouseX - clipArea.x < separation)
            {
                return 1;
            }
            else if (context.mouseX - clipArea.ex() >= -separation)
            {
                return 2;
            }

            return 0;
        }

        return -1;
    }

    private void renderAddPreview(UIContext context, int h)
    {
        if (this.addPreview == null)
        {
            return;
        }

        int x = this.toGraphX(this.addPreview.x);
        int y = this.toLayerY(this.addPreview.y);
        int d = this.toGraphX(this.addPreview.x + this.addPreview.z);

        context.batcher.outline(x, y, d, y + h, Colors.WHITE);
    }

    private void renderOutOfRange(Batcher2D batcher, int leftEdge)
    {
        int color = BBSSettings.sunkenSurface();

        if (leftEdge > this.area.x)
        {
            batcher.box(this.area.x, this.area.y, Math.min(leftEdge, this.area.ex()), this.area.ey(), color);
        }

        int duration = this.delegate.getTimelineDuration(this.clips);

        if (duration <= 0)
        {
            return;
        }

        int rightEdge = this.toGraphX(duration);

        if (rightEdge < this.area.ex())
        {
            batcher.box(Math.max(rightEdge, this.area.x), this.area.y, this.area.ex(), this.area.ey(), color);
        }
    }

    private void renderTickMarkers(UIContext context, int y, int h)
    {
        int start = (int) this.xAxis.getMinValue();
        int duration = this.delegate.getTimelineDuration(this.clips);

        TimelineRulerRenderer.render(
            context,
            this.area,
            start,
            duration,
            this::toGraphX,
            TimeUtils::formatTime,
            (c) -> this.renderRulerInOut(c)
        );
    }

    private void renderRulerInOut(UIContext context)
    {
        if (this.loopMin == this.loopMax)
        {
            return;
        }

        int min = Math.min(this.loopMin, this.loopMax);
        int max = Math.max(this.loopMin, this.loopMax);

        int minX = this.toGraphX(min);
        int maxX = this.toGraphX(max);
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(this.area);

        if (maxX >= this.area.x && minX <= this.area.ex())
        {
            int clampedMinX = MathUtils.clamp(minX, this.area.x, this.area.ex());
            int clampedMaxX = MathUtils.clamp(maxX, this.area.x, this.area.ex());

            context.batcher.box(clampedMinX, this.area.y, clampedMaxX, rulerBottom, 0x442288ff);

            if (minX >= this.area.x && minX <= this.area.ex())
            {
                context.batcher.box(minX, this.area.y, minX + 2, rulerBottom, 0xff00d4ff);
                context.batcher.box(minX, this.area.y, minX + 6, this.area.y + 3, 0xff00d4ff);
                context.batcher.box(minX, rulerBottom - 3, minX + 6, rulerBottom, 0xff00d4ff);
            }

            if (maxX >= this.area.x && maxX <= this.area.ex())
            {
                context.batcher.box(maxX - 2, this.area.y, maxX, rulerBottom, 0xff00d4ff);
                context.batcher.box(maxX - 6, this.area.y, maxX, this.area.y + 3, 0xff00d4ff);
                context.batcher.box(maxX - 6, rulerBottom - 3, maxX, rulerBottom, 0xff00d4ff);
            }
        }
    }

    private void renderSelection(UIContext context)
    {
        this.marquee.render(context, 0, 0);
    }

    private void renderLoopingRegion(UIContext context, int y)
    {
        if (this.loopMin == this.loopMax)
        {
            return;
        }

        int min = Math.min(this.loopMin, this.loopMax);
        int max = Math.max(this.loopMin, this.loopMax);

        int minX = this.toGraphX(min);
        int maxX = this.toGraphX(max);

        if (maxX >= this.area.x + 1 && minX < this.area.ex() - 1)
        {
            minX = MathUtils.clamp(minX, this.area.x + 1, this.area.ex() - 1);
            maxX = MathUtils.clamp(maxX, this.area.x + 1, this.area.ex() - 1);

            float alpha = BBSSettings.editorLoop.get() ? 1 : 0.4F;
            int color = Colors.mulRGB(0xff88ffff, alpha);

            context.batcher.gradientVBox(minX, y, maxX, this.area.ey(), Colors.mulRGB(0x0000ffff, alpha), Colors.mulRGB(0xaa0088ff, alpha));
            context.batcher.box(minX, y, minX + 1, this.area.ey(), color);
            context.batcher.box(maxX - 1, y, maxX, this.area.ey(), color);
        }
    }

    public void convertToCompound()
    {
        List<Clip> selected = this.getClipsFromSelection();

        if (selected.isEmpty())
        {
            Clip current = this.delegate.getClip();

            if (current != null)
            {
                selected = Collections.singletonList(current);
            }
        }

        if (selected.isEmpty() || !selected.stream().allMatch((c) -> c instanceof FxClip))
        {
            return;
        }

        int minTick = Integer.MAX_VALUE;
        int maxEndTick = Integer.MIN_VALUE;
        int minLayer = Integer.MAX_VALUE;

        for (Clip clip : selected)
        {
            minTick = Math.min(minTick, clip.tick.get());
            maxEndTick = Math.max(maxEndTick, clip.tick.get() + clip.duration.get());
            minLayer = Math.min(minLayer, clip.layer.get());
        }

        int duration = Math.max(1, maxEndTick - minTick);

        CompoundFxClip compound = new CompoundFxClip();

        compound.tick.set(minTick);
        compound.duration.set(duration);
        compound.layer.set(minLayer);

        for (Clip clip : selected)
        {
            Clip copy = clip.copy();

            copy.tick.set(clip.tick.get() - minTick);
            copy.layer.set(Math.max(0, clip.layer.get() - minLayer));
            compound.children.addClip(copy);
        }

        compound.children.sortLayers();

        this.clips.preNotify();

        for (Clip clip : selected)
        {
            this.clips.remove(clip);
        }

        this.clips.addClip(compound);
        this.clips.sortLayers();
        this.clips.sync();
        this.clips.postNotify();

        this.clearSelection();
        this.setSelected(compound);
        this.delegate.pickClip(compound);
        UIUtils.playClick();
    }

    public void decomposeCompound(CompoundFxClip compound)
    {
        if (this.clips == null || this.clips.getIndex(compound) < 0)
        {
            return;
        }

        this.setSelected(compound);
        this.decomposeCompound();
    }

    public void decomposeCompound()
    {
        List<Clip> selected = this.getClipsFromSelection();

        if (selected.isEmpty())
        {
            Clip current = this.delegate.getClip();

            if (current != null)
            {
                selected = Collections.singletonList(current);
            }
        }

        List<CompoundFxClip> compounds = new ArrayList<>();

        for (Clip clip : selected)
        {
            if (clip instanceof CompoundFxClip compound)
            {
                compounds.add(compound);
            }
        }

        if (compounds.isEmpty())
        {
            return;
        }

        this.clips.preNotify();

        List<Clip> newlyAdded = new ArrayList<>();

        for (CompoundFxClip compound : compounds)
        {
            int baseTick = compound.tick.get();
            int baseLayer = compound.layer.get();

            for (Clip child : compound.children.get())
            {
                Clip copy = child.copy();

                copy.tick.set(baseTick + child.tick.get());
                copy.layer.set(baseLayer + child.layer.get());

                this.clips.addClip(copy);
                newlyAdded.add(copy);
            }

            this.clips.remove(compound);
        }

        this.clips.sortLayers();
        this.clips.sync();
        this.clips.postNotify();

        this.clearSelection();

        for (Clip clip : newlyAdded)
        {
            this.addSelected(clip);
        }

        if (newlyAdded.isEmpty())
        {
            this.delegate.pickClip(null);
        }
        else
        {
            this.delegate.pickClip(newlyAdded.get(newlyAdded.size() - 1));
        }

        UIUtils.playClick();
    }
}
