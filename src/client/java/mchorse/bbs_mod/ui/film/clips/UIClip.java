package mchorse.bbs_mod.ui.film.clips;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.DamageActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.ChatActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import mchorse.bbs_mod.actions.types.item.ReleaseUseItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseBlockItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClientClip;
import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.clips.fx.RainClip;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClientClip;
import mchorse.bbs_mod.camera.clips.modifiers.AngleClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.DragClip;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.clips.modifiers.MathClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.camera.clips.modifiers.TranslateClip;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.clips.overwrite.ProCameraClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.IValueNotifier;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.actions.UIAttackActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIBreakBlockActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIChatActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UICommandActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIDamageActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIInteractBlockActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIItemDropActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIPlaceBlockActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIReleaseUseItemActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UISwipeActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIUseBlockItemActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIUseItemActionClip;
import mchorse.bbs_mod.ui.film.clips.widgets.UIEnvelope;
import mchorse.bbs_mod.ui.film.clips.widgets.UIPlacement;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.details.UIDetailsTabs;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.utils.ScrollMemory;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.TimeUtilsClient;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.undo.IUndo;

public abstract class UIClip <T extends Clip> extends UIElement
{
    private static final Map<Class, IUIClipFactory> FACTORIES = new HashMap<>();
    private static final ScrollMemory<Class> SCROLLS = new ScrollMemory<>();

    public T clip;
    public IUIClipsDelegate editor;

    public UIToggle enabled;
    public UITextbox title;
    public UITrackpad layer;
    public UITrackpad tick;
    public UITrackpad duration;

    public UIEnvelope envelope;

    public UIScrollView panels;

    private static final int TABS_HEIGHT = 19;
    private static int clipTab;

    private final List<IUIElement> timing = new ArrayList<>();

    private final List<Runnable> fillers = new ArrayList<>();

    public static void setup()
    {
        mchorse.bbs_mod.ui.recap.UIRecapToolClips.setup();
        register(mchorse.bbs_mod.camera.clips.misc.StopMotionClip.class, UIStopMotionClip::new);
        register(IdleClip.class, UIIdleClip::new);
        register(DollyClip.class, UIDollyClip::new);
        register(PathClip.class, UIPathClip::new);
        register(KeyframeClip.class, UIKeyframeClip::new);
        register(ProCameraClip.class, UIProCameraClip::new);
        register(TranslateClip.class, UITranslateClip::new);
        register(AngleClip.class, UIAngleClip::new);
        register(DragClip.class, UIDragClip::new);
        register(ShakeClip.class, UIShakeClip::new);
        register(MathClip.class, UIMathClip::new);
        register(LookClip.class, UILookClip::new);
        register(TrackerClientClip.class, UITrackerClip::new);
        register(mchorse.bbs_mod.camera.clips.misc.ThirdPersonClientClip.class, UIThirdPersonClip::new);
        register(mchorse.bbs_mod.camera.clips.misc.ActorEyeClientClip.class, UIActorEyeClip::new);
        register(OrbitClip.class, UIOrbitClip::new);
        register(RemapperClip.class, UIRemapperClip::new);
        register(AudioClientClip.class, UIAudioClip::new);
        register(VideoClientClip.class, UIVideoClip::new);
        register(DialogueClip.class, UIDialogueClip::new);
        register(SubtitleClip.class, UISubtitleClip::new);
        register(ImageClip.class, UIImageClip::new);
        register(CurveClientClip.class, UICurveClip::new);
        register(DollyZoomClip.class, UIDollyZoomClip::new);
        register(mchorse.bbs_mod.camera.clips.modifiers.FovPunchClip.class, UIFovPunchClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.MotionBlurClip.class, UIFxClips.UIMotionBlurClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.ColorGradeClip.class, UIFxClips.UIColorGradeClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.CinematicEffectsClip.class, UICinematicEffectsClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.VignetteClip.class, UIFxClips.UIVignetteClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.LetterboxClip.class, UIFxClips.UILetterboxClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.GrainClip.class, UIFxClips.UIGrainClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.EyeClip.class, UIFxClips.UIEyeClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.LensDistortionClip.class, UIFxClips.UILensDistortionClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.ScreenShakeClip.class, UIFxClips.UIScreenShakeClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.WorldWobbleClip.class, UIFxClips.UIWorldWobbleClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.WorldBendClip.class, UIFxClips.UIWorldBendClip::new);
        register(RainClip.class, UIFxClips.UIRainClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.DebrisClip.class, UIFxClips.UIDebrisClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.ScreenShaderGraphClip.class, UIScreenShaderGraphClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.CompoundFxClip.class, UICompoundFxClip::new);
        register(mchorse.bbs_mod.camera.clips.fx.TransformFxClip.class, UIFxClips.UITransformFxClip::new);

        register(mchorse.bbs_mod.film.pov.PovGuiClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovGuiClip::new);
        register(mchorse.bbs_mod.film.pov.PovShakeClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovShakeClip::new);
        register(mchorse.bbs_mod.film.pov.PovParticleClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovParticleClip::new);
        register(mchorse.bbs_mod.film.pov.PovBossBarClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovBossBarClip::new);
        register(mchorse.bbs_mod.film.pov.PovStatusEffectsClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovStatusEffectsClip::new);
        register(mchorse.bbs_mod.film.pov.PovToastClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovToastClip::new);
        register(mchorse.bbs_mod.film.pov.PovChatClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovChatClip::new);
        register(mchorse.bbs_mod.film.pov.PovTitleClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovTitleClip::new);
        register(mchorse.bbs_mod.film.pov.PovScoreboardClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovScoreboardClip::new);
        register(mchorse.bbs_mod.film.pov.PovScreenEffectsClip.class, mchorse.bbs_mod.ui.film.clips.pov.UIPovScreenEffectsClip::new);

        register(ChatActionClip.class, UIChatActionClip::new);
        register(CommandActionClip.class, UICommandActionClip::new);
        register(PlaceBlockActionClip.class, UIPlaceBlockActionClip::new);
        register(InteractBlockActionClip.class, UIInteractBlockActionClip::new);
        register(BreakBlockActionClip.class, UIBreakBlockActionClip::new);
        register(UseItemActionClip.class, UIUseItemActionClip::new);
        register(UseBlockItemActionClip.class, UIUseBlockItemActionClip::new);
        register(ReleaseUseItemActionClip.class, UIReleaseUseItemActionClip::new);
        register(AttackActionClip.class, UIAttackActionClip::new);
        register(DamageActionClip.class, UIDamageActionClip::new);
        register(ItemDropActionClip.class, UIItemDropActionClip::new);
        register(SwipeActionClip.class, UISwipeActionClip::new);
    }

    public static <T extends Clip> void register(Class<T> clazz, IUIClipFactory<T> factory)
    {
        FACTORIES.put(clazz, factory);
    }

    public static void saveScroll(UIClip editor)
    {
        if (editor != null)
        {
            SCROLLS.save(editor.clip.getClass(), editor.panels);
        }
    }

    public void restoreScroll()
    {
        SCROLLS.restore(this.clip.getClass(), this.panels);
    }

    public static UIClip createPanel(Clip clip, IUIClipsDelegate delegate)
    {
        IUIClipFactory factory = FACTORIES.get(clip.getClass());

        return factory == null ? null : factory.create(clip, delegate);
    }

    public UIClip(T clip, IUIClipsDelegate editor)
    {
        this.clip = clip;
        this.editor = editor;

        this.enabled = this.toggle(UIKeys.CAMERA_PANELS_ENABLED, clip.enabled);
        this.title = this.textbox(1000, this.clip.title);
        this.title.tooltip(UIKeys.CAMERA_PANELS_TITLE_TOOLTIP);
        this.layer = this.bind(new UITrackpad((v) -> this.editor.editMultiple(this.clip.layer, v.intValue())), () -> this.layer.setValue(this.clip.layer.get()));
        this.layer.limit(0, Integer.MAX_VALUE, true).tooltip(UIKeys.CAMERA_PANELS_LAYER);
        this.tick = new UITrackpad((v) -> this.editor.editMultiple(this.clip.tick, (int) TimeUtils.fromTime(v)));
        this.tick.limit(0, Integer.MAX_VALUE, true).tooltip(UIKeys.CAMERA_PANELS_TICK);
        this.duration = new UITrackpad((v) ->
        {
            this.editor.editMultiple(this.clip.duration, (int) TimeUtils.fromTime(v));
            this.updateDuration((int) TimeUtils.fromTime(v));
        });
        this.duration.limit(1, Integer.MAX_VALUE, true).tooltip(UIKeys.CAMERA_PANELS_DURATION);
        this.envelope = new UIEnvelope(this);
        this.envelope.channel.setUndoId("envelope_keyframes");

        boolean horizontal = BBSSettings.isHorizontalClipEditorEffective();

        this.panels = new UIScrollView(horizontal ? ScrollDirection.HORIZONTAL : ScrollDirection.VERTICAL);
        this.panels.scroll.cancelScrolling();

        if (horizontal)
        {
            this.panels.full(this).column(UIConstants.MARGIN).scroll().width(140).padding(UIConstants.SCROLL_PADDING);
        }
        else
        {
            this.panels.full(this).column(UIConstants.MARGIN).scroll().vertical().stretch().padding(UIConstants.SCROLL_PADDING);
        }

        this.registerUI();
        this.registerPanels();

        this.add(this.panels);

        if (!horizontal && editor instanceof UIClipsPanel)
        {
            this.addTabs();
        }
    }

    private void addTabs()
    {
        if (this.timing.isEmpty() || this.panels.getChildren().size() <= this.timing.size())
        {
            return;
        }

        UIScrollView page = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);

        for (IUIElement element : this.timing)
        {
            if (element instanceof UIElement child)
            {
                child.removeFromParent();
                page.add(child);
            }
        }

        UIDetailsTabs tabs = new UIDetailsTabs((index) ->
        {
            clipTab = index;

            this.panels.setVisible(index == 0);
            page.setVisible(index == 1);
        });

        tabs.addTab(L10n.lang("bbs.ui.film.character.clip"), Icons.PROPERTIES);
        tabs.addTab(L10n.lang("bbs.ui.film.character.timing"), Icons.TIME);

        tabs.relative(this).w(1F).h(TABS_HEIGHT);
        this.panels.relative(this).y(TABS_HEIGHT).w(1F).h(1F, -TABS_HEIGHT);
        page.relative(this).y(TABS_HEIGHT).w(1F).h(1F, -TABS_HEIGHT);
        this.add(tabs, page);
        tabs.select(clipTab);
    }

    protected void registerUI()
    {}

    protected void registerPanels()
    {
        this.panels.add(UI.row(this.title, this.enabled.label(IKey.EMPTY).w(26)));
        this.panels.add(UI.row(this.layer, this.tick, this.duration));

        this.addEnvelopes();
        this.timing.addAll(this.panels.getChildren());
    }

    protected void addEnvelopes()
    {
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ENVELOPES_TITLE, this.envelope));
    }

    protected UISection section(IKey title, UIElement... fields)
    {
        UISection section = new UISection(title);

        section.fields.add(fields);

        return section;
    }

    protected <T extends UIElement> T bind(T element, Runnable filler)
    {
        element.valueBinding(filler);

        return element;
    }

    protected <T> T bindOnDemand(T element, Runnable filler)
    {
        this.fillers.add(filler);

        return element;
    }

    protected UIToggle toggle(IKey label, ValueBoolean value)
    {
        UIToggle toggle = new UIToggle(label, (b) -> this.editor.editMultiple(value, (v) -> v.set(b.getValue())));

        return this.bind(toggle, () -> toggle.setValue(value.get()));
    }

    protected UITrackpad trackpad(ValueInt value)
    {
        UITrackpad trackpad = new UITrackpad((v) -> this.editor.editMultiple(value, (i) -> i.set(v.intValue())));

        trackpad.integer();

        return this.bind(trackpad, () -> trackpad.setValue(value.get()));
    }

    protected UITrackpad trackpad(ValueFloat value)
    {
        UITrackpad trackpad = new UITrackpad((v) -> this.editor.editMultiple(value, (f) -> f.set(v.floatValue())));

        return this.bind(trackpad, () -> trackpad.setValue(value.get()));
    }

    protected UITrackpad trackpad(ValueDouble value)
    {
        UITrackpad trackpad = new UITrackpad((v) -> this.editor.editMultiple(value, (d) -> d.set(v)));

        return this.bind(trackpad, () -> trackpad.setValue(value.get()));
    }

    protected UITextbox textbox(int maxLength, ValueString value)
    {
        UITextbox textbox = new UITextbox(maxLength, (t) -> this.editor.editMultiple(value, (v) -> v.set(t)));

        return this.bind(textbox, () -> textbox.setText(value.get()));
    }

    protected UIColor color(ValueInt value)
    {
        UIColor color = new UIColor((c) -> this.editor.editMultiple(value, (v) -> v.set(c)));

        return this.bind(color, () -> color.setColor(value.get()));
    }

    protected UIItemStack itemStack(ValueItemStack value)
    {
        UIItemStack itemStack = new UIItemStack((stack) -> this.editor.editMultiple(value, (v) -> v.set(stack)));

        return this.bindOnDemand(itemStack, () -> itemStack.setStack(value.get()));
    }

    protected UIPlacement placement(ValuePlacement value, Placement defaultPlacement)
    {
        UIPlacement placement = new UIPlacement(defaultPlacement, (p) -> this.editor.editMultiple(value, (v) -> v.set(p.copy())));

        return this.bindOnDemand(placement, () -> placement.setPlacement(value.get()));
    }

    protected UIPropTransform transform(ValueTransform value)
    {
        UIPropTransform transform = new UIPropTransform();

        transform.callbacks(
            () -> this.editor.editMultiple(value, IValueNotifier::preNotify),
            () -> this.editor.editMultiple(value, (t) ->
            {
                t.set(transform.getTransform().copy());
                t.postNotify();
            })
        );

        return this.bind(transform, () -> transform.setTransform(value.get()));
    }

    public void handleUndo(IUndo<ValueGroup> undo, boolean redo)
    {
        this.fillData();
    }

    protected void updateDuration(int duration)
    {}

    public void editClip(Position position)
    {
        this.fillData();
    }

    public boolean openSubEditor()
    {
        return false;
    }

    protected boolean openSubEditor(UIButton button)
    {
        if (button == null || this.editor == null)
        {
            return false;
        }

        button.clickItself();

        return true;
    }

    public void fillData()
    {
        TimeUtilsClient.configure(this.tick, 0);
        TimeUtilsClient.configure(this.duration, 1);

        this.title.placeholder(IKey.constant(this.editor.getClipDisplayName(this.clip)));
        this.tick.setValue(TimeUtils.toTime(this.clip.tick.get()));
        this.duration.setValue(TimeUtils.toTime(this.clip.duration.get()));
        this.envelope.fillData();

        for (Runnable filler : this.fillers)
        {
            filler.run();
        }
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        if (data.getString("embed").equals("envelope"))
        {
            this.editor.embedView(this.envelope.channel);
            this.envelope.channel.view.editSheet(this.envelope.channel.view.getGraph().getSheets().get(0));
            this.envelope.channel.view.resetView();
        }
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        if (this.envelope.channel.hasParent())
        {
            data.putString("embed", "envelope");
        }
    }

    public static interface IUIClipFactory <T extends Clip>
    {
        public UIClip create(T clip, IUIClipsDelegate delegate);
    }
}
