package mchorse.bbs_mod.ui.film.replays;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.ReplayLookAt;
import mchorse.bbs_mod.film.replays.PovBodyParts;
import mchorse.bbs_mod.film.replays.PovRig;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayPov;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.nav.AiDriver;
import mchorse.bbs_mod.ui.film.clips.pov.UIPovEntryList;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.film.replays.pov.UIPovBodyPartList;
import mchorse.bbs_mod.ui.film.replays.pov.UIPovModelEditor;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.UINestedEdit;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.function.Consumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class UIReplayPropertiesPanel extends UIElement
{
    private static final List<BiFunction<UIFilmPanel, Supplier<Replay>, UIElement>> ACTIONS = new ArrayList<>();

    public static void registerAction(BiFunction<UIFilmPanel, Supplier<Replay>, UIElement> factory)
    {
        ACTIONS.add(Objects.requireNonNull(factory));
    }

    private final UIFilmPanel filmPanel;

    public UIElement properties;
    public UINestedEdit pickEdit;
    public UIToggle enabled;
    public UITextbox label;
    public UITextbox nameTag;
    public UIToggle shadow;
    public UITrackpad shadowSize;
    public UIToggle shadowFollow;
    public UITrackpad shadowOffsetX;
    public UITrackpad shadowOffsetY;
    public UITrackpad shadowOffsetZ;
    public UITrackpad looping;
    public UIToggle actor;
    public UIToggle actorPickup;
    public UIToggle saccadicMovement;
    public UIToggle rainShelter;
    public UIToggle fp;
    public UIToggle relative;
    public UITrackpad relativeOffsetX;
    public UITrackpad relativeOffsetY;
    public UITrackpad relativeOffsetZ;
    public UIToggle axesPreview;
    public UIButton bakeAi;
    public UIButton pickAxesPreviewBone;
    public UICirculate lookAtMode;
    public UIButton lookAtTarget;
    public UICirculate lookAtStyle;
    public UITrackpad lookAtSmooth;
    public UIToggle lookAtBody;
    public UIElement lookAtNatural;
    public UITrackpad lookAtX;
    public UITrackpad lookAtY;
    public UITrackpad lookAtZ;
    public UIElement lookAtPoint;

    public UIToggle crowdGlance;
    public UIButton crowdGlanceTarget;
    public UIButton aiFollowTarget;
    public UITrackpad aiFollowDistance;
    public UITrackpad crowdGlanceRadius;
    public UITrackpad crowdGlanceDuration;
    public UITrackpad crowdGlanceNeck;
    public UITrackpad crowdGlanceBlend;
    public UITrackpad crowdGlanceCooldown;

    public UISection povSection;
    public UINestedEdit povHand;
    public UIButton povHandReset;
    public UIToggle povHardcoreLook;
    public UIToggle povCameraShake;
    public UIPovBodyPartList povParts;
    public UINestedEdit povPartForm;
    public UIButton povPartBone;
    public UIToggle povPartEnabled;
    public UIPropTransform povPartTransform;
    private UIElement povPartFields;
    private UIElement povPartsHeader;

    private final List<UIElement> extensions = new ArrayList<>();
    private final List<UIElement> formSections = new ArrayList<>();
    private final List<Feature> features = new ArrayList<>();
    private final Map<Replay, Set<String>> added = new WeakHashMap<>();
    private UIPovEntryList<Feature> featureList;
    private UIElement featureHeader;
    private UIElement featureEmpty;
    private UISection featureSettings;
    private boolean stackLayout;

    private boolean shownPov = true;

    private int shownLookAtMode = -1;
    private int shownLookAtStyle = -1;

    private UIReplayList list;

    private Replay replay;

    private <T extends UIElement> T bound(T element, Consumer<Replay> read)
    {
        element.valueBinding(() ->
        {
            if (this.replay != null)
            {
                read.accept(this.replay);
            }
        });

        return element;
    }

    public UIReplayPropertiesPanel(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.pickEdit = new UINestedEdit((editing) ->
        {
            if (this.list == null)
            {
                return;
            }

            Replay r = this.list.getSelectedReplayFirst();

            if (r != null)
            {
                this.list.openFormEditor(r.form, editing, this.pickEdit::setForm);
            }
        });
        this.pickEdit.pick.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PICK_FORM);
        this.pickEdit.edit.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_EDIT_FORM);
        this.enabled = this.bound(new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) ->
        {
            this.edit((replay) -> replay.enabled.set(b.getValue()));
            filmPanel.getController().createEntities();
        }), (r) -> this.enabled.setValue(r.enabled.get()));
        this.label = this.bound(new UITextbox(1000, (s) -> this.edit((replay) -> replay.label.set(s))), (r) -> this.label.setText(r.label.get()));
        this.label.textbox.setPlaceholder(UIKeys.FILM_REPLAY_LABEL);
        this.nameTag = this.bound(new UITextbox(1000, (s) -> this.edit((replay) -> replay.nameTag.set(s))), (r) -> this.nameTag.setText(r.nameTag.get()));
        this.nameTag.textbox.setPlaceholder(UIKeys.FILM_REPLAY_NAME_TAG);
        this.shadow = this.bound(new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) -> this.edit((replay) -> replay.shadow.set(b.getValue()))), (r) -> this.shadow.setValue(r.shadow.get()));
        this.shadowSize = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.shadowSize.set(v.floatValue()))), (r) -> this.shadowSize.setValue(r.shadowSize.get()));
        this.shadowSize.tooltip(UIKeys.FILM_REPLAY_SHADOW_SIZE);
        this.shadowFollow = this.bound(new UIToggle(UIKeys.FILM_REPLAY_SHADOW_FOLLOW, (b) -> this.edit((replay) -> replay.shadowFollow.set(b.getValue()))), (r) -> this.shadowFollow.setValue(r.shadowFollow.get()));
        this.shadowFollow.tooltip(UIKeys.FILM_REPLAY_SHADOW_FOLLOW_TOOLTIP);
        this.shadowOffsetX = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.shadowOffset, (value) -> value.get().x = v))), (r) -> this.shadowOffsetX.setValue(r.shadowOffset.get().x));
        this.shadowOffsetX.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        this.shadowOffsetY = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.shadowOffset, (value) -> value.get().y = v))), (r) -> this.shadowOffsetY.setValue(r.shadowOffset.get().y));
        this.shadowOffsetY.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        this.shadowOffsetZ = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.shadowOffset, (value) -> value.get().z = v))), (r) -> this.shadowOffsetZ.setValue(r.shadowOffset.get().z));
        this.shadowOffsetZ.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        this.looping = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.looping.set(v.intValue()))), (r) -> this.looping.setValue(r.looping.get()));
        this.looping.limit(0).integer().tooltip(UIKeys.FILM_REPLAY_LOOPING_TOOLTIP);
        this.actor = this.bound(new UIToggle(UIKeys.FILM_REPLAY_ACTOR, (b) -> this.edit((replay) -> replay.actor.set(b.getValue()))), (r) -> this.actor.setValue(r.actor.get()));
        this.actor.tooltip(UIKeys.FILM_REPLAY_ACTOR_TOOLTIP);
        this.actorPickup = this.bound(new UIToggle(UIKeys.FILM_REPLAY_ACTOR_PICKUP, (b) -> this.edit((replay) -> replay.actorPickup.set(b.getValue()))), (r) -> this.actorPickup.setValue(r.actorPickup.get()));
        this.actorPickup.tooltip(UIKeys.FILM_REPLAY_ACTOR_PICKUP_TOOLTIP);

        this.saccadicMovement = this.bound(new UIToggle(UIKeys.FILM_REPLAY_SACCADIC, (b) -> this.edit((replay) -> replay.saccadicMovement.set(b.getValue()))), (r) -> this.saccadicMovement.setValue(r.saccadicMovement.get()));
        this.saccadicMovement.tooltip(UIKeys.FILM_REPLAY_SACCADIC_TOOLTIP);
        this.rainShelter = this.bound(new UIToggle(UIKeys.FILM_REPLAY_RAIN_SHELTER, (b) -> this.edit((replay) -> replay.rainShelter.set(b.getValue()))), (r) -> this.rainShelter.setValue(r.rainShelter.get()));
        this.rainShelter.tooltip(UIKeys.FILM_REPLAY_RAIN_SHELTER_TOOLTIP);
        this.bakeAi = new UIButton(UIKeys.FILM_REPLAY_BAKE_AI, (b) -> this.bakeAi());
        this.bakeAi.tooltip(UIKeys.FILM_REPLAY_BAKE_AI_TOOLTIP);
        this.fp = new UIToggle(UIKeys.FILM_REPLAY_FP, (b) ->
        {
            if (filmPanel.getData() != null)
            {
                for (Replay replay : filmPanel.getData().replays.getList())
                {
                    if (replay.fp.get())
                    {
                        replay.fp.set(false);
                    }
                }
            }

            Replay first = this.list == null ? null : this.list.getSelectedReplayFirst();

            if (first != null)
            {
                first.fp.set(b.getValue());
            }
        });
        this.bound(this.fp, (r) -> this.fp.setValue(r.fp.get()));
        this.relative = this.bound(new UIToggle(UIKeys.CAMERA_PANELS_RELATIVE, (b) -> this.edit((replay) -> replay.relative.set(b.getValue()))), (r) -> this.relative.setValue(r.relative.get()));
        this.relative.tooltip(UIKeys.FILM_REPLAY_RELATIVE_TOOLTIP);
        this.relativeOffsetX = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.relativeOffset, (value) -> value.get().x = v))), (r) -> this.relativeOffsetX.setValue(r.relativeOffset.get().x));
        this.relativeOffsetY = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.relativeOffset, (value) -> value.get().y = v))), (r) -> this.relativeOffsetY.setValue(r.relativeOffset.get().y));
        this.relativeOffsetZ = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.relativeOffset, (value) -> value.get().z = v))), (r) -> this.relativeOffsetZ.setValue(r.relativeOffset.get().z));
        this.axesPreview = this.bound(new UIToggle(UIKeys.FILM_REPLAY_AXES_PREVIEW, (b) -> this.edit((replay) -> replay.axesPreview.set(b.getValue()))), (r) -> this.axesPreview.setValue(r.axesPreview.get()));
        this.pickAxesPreviewBone = new UIButton(UIKeys.FILM_REPLAY_PICK_AXES_PREVIEW, (b) ->
        {
            Replay replay = filmPanel.replayEditor.getReplay();

            if (replay != null && filmPanel.getData() != null)
            {
                UIAnchorKeyframeFactory.displayAttachments(filmPanel, replay.getId(), replay.axesPreviewBone.get(), (s) ->
                {
                    this.edit((r) -> r.axesPreviewBone.set(s));
                });
            }
        });

        this.lookAtMode = this.bound(new UICirculate((b) -> this.edit((replay) ->
        {
            if (replay.lookAtMode.get() == ReplayLookAt.OFF)
            {
                replay.lookAtStyle.set(ReplayLookAt.NATURAL);
            }

            replay.lookAtMode.set(b.getValue());
        })), (r) ->
        {
            this.lookAtMode.setValue(r.lookAtMode.get());
            this.showLookAtFields(r.lookAtMode.get(), r.lookAtStyle.get());
        });
        this.lookAtMode.tooltip(UIKeys.FILM_REPLAY_LOOK_AT_NOTE);
        this.lookAtMode.addLabel(UIKeys.FILM_REPLAY_LOOK_AT_OFF);
        this.lookAtMode.addLabel(UIKeys.FILM_REPLAY_LOOK_AT_REPLAY);
        this.lookAtMode.addLabel(UIKeys.FILM_REPLAY_LOOK_AT_CAMERA);
        this.lookAtMode.addLabel(UIKeys.FILM_REPLAY_LOOK_AT_POINT);
        this.lookAtTarget = this.bound(new UIButton(IKey.EMPTY, (b) -> this.openLookAtTargetMenu()), (r) -> this.lookAtTarget.label = this.lookAtTargetLabel(r));
        this.lookAtTarget.tooltip(UIKeys.FILM_REPLAY_LOOK_AT_TARGET);
        this.lookAtStyle = this.bound(new UICirculate((b) -> this.edit((replay) -> replay.lookAtStyle.set(b.getValue()))), (r) ->
        {
            this.lookAtStyle.setValue(r.lookAtStyle.get());
            this.showLookAtFields(r.lookAtMode.get(), r.lookAtStyle.get());
        });
        this.lookAtStyle.addLabel(UIKeys.FILM_REPLAY_LOOK_AT_CLASSIC);
        this.lookAtStyle.addLabel(UIKeys.FILM_REPLAY_LOOK_AT_NATURAL);
        this.lookAtSmooth = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.lookAtSmooth.set(v.intValue()))), (r) -> this.lookAtSmooth.setValue(r.lookAtSmooth.get()));
        this.lookAtSmooth.limit(2, 40).integer().tooltip(UIKeys.FILM_REPLAY_LOOK_AT_SMOOTH_TOOLTIP);
        this.lookAtBody = this.bound(new UIToggle(UIKeys.FILM_REPLAY_LOOK_AT_BODY, (b) -> this.edit((replay) -> replay.lookAtBody.set(b.getValue()))), (r) -> this.lookAtBody.setValue(r.lookAtBody.get()));
        this.lookAtX = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.lookAtPoint, (value) -> value.get().x = v))), (r) -> this.lookAtX.setValue(r.lookAtPoint.get().x));
        this.lookAtY = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.lookAtPoint, (value) -> value.get().y = v))), (r) -> this.lookAtY.setValue(r.lookAtPoint.get().y));
        this.lookAtZ = this.bound(new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.lookAtPoint, (value) -> value.get().z = v))), (r) -> this.lookAtZ.setValue(r.lookAtPoint.get().z));
        this.lookAtX.tooltip(UIKeys.FILM_REPLAY_LOOK_AT_POINT);
        this.lookAtY.tooltip(UIKeys.FILM_REPLAY_LOOK_AT_POINT);
        this.lookAtZ.tooltip(UIKeys.FILM_REPLAY_LOOK_AT_POINT);
        this.lookAtPoint = UI.row(this.lookAtX, this.lookAtY, this.lookAtZ);

        for (UITrackpad trackpad : new UITrackpad[] {this.lookAtX, this.lookAtY, this.lookAtZ})
        {
            trackpad.context((menu) -> menu.action(Icons.BLOCK, UIKeys.FILM_REPLAY_LOOK_AT_FROM_LOOK, this::pasteLookAtFromLook));
        }

        this.lookAtNatural = UI.column(this.labelled(UIKeys.FILM_REPLAY_LOOK_AT_SMOOTH, this.lookAtSmooth), this.lookAtBody);
        this.createCrowdGlanceFields();
        this.createFollowFields();
        this.createPovSection();
        this.createFeatures();

        for (BiFunction<UIFilmPanel, Supplier<Replay>, UIElement> factory : ACTIONS)
        {
            UIElement action = factory.apply(this.filmPanel, () -> this.replay);

            if (action != null)
            {
                this.extensions.add(action);
            }
        }

        this.buildLayout();
        this.showLookAtFields(ReplayLookAt.OFF, ReplayLookAt.CLASSIC);
        this.setReplay(null);
    }

    private UIElement[] detach(UIElement... elements)
    {
        for (UIElement element : elements)
        {
            element.removeFromParent();
        }

        return elements;
    }

    private UIElement row(UIElement... elements)
    {
        return UI.row(this.detach(elements));
    }

    private void buildLayout()
    {
        this.stackLayout = BBSSettings.replayFeatureStack.get();

        if (this.properties != null)
        {
            this.properties.removeFromParent();
        }

        this.properties = this.stackLayout ? this.buildStackLayout() : this.buildClassicLayout();
        this.properties.add(this.detach(this.formSections.toArray(new UIElement[0])));
        this.properties.add(this.detach(this.extensions.toArray(new UIElement[0])));
        this.properties.relative(this).x(0).y(0).w(1F).h(1F);
        this.properties.setVisible(this.replay != null);
        this.add(this.properties);

        if (this.hasParent())
        {
            this.resize();
        }
    }

    public void setFormSections(List<UIElement> sections)
    {
        this.detach(this.formSections.toArray(new UIElement[0]));
        this.formSections.clear();
        this.formSections.addAll(sections);
        this.buildLayout();
    }

    private UIElement buildClassicLayout()
    {
        this.povSection.fields.add(this.detach(this.povHand, this.povHandReset, this.povHardcoreLook, this.povCameraShake, this.povPartsHeader, this.povParts, this.povPartFields));

        UISection lookAtSection = new UISection(UIKeys.FILM_REPLAY_LOOK_AT);

        lookAtSection.fields.add(this.detach(
            this.lookAtMode, this.lookAtTarget, this.lookAtPoint, this.lookAtStyle, this.lookAtNatural
        ));

        UISection crowdGlanceSection = new UISection(UIKeys.FILM_REPLAY_CROWD_GLANCE);

        crowdGlanceSection.fields.add(this.detach(this.crowdGlance, this.crowdGlanceTarget));
        crowdGlanceSection.fields.add(
            this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_RADIUS, this.crowdGlanceRadius),
            this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_DURATION, this.crowdGlanceDuration),
            this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_NECK, this.crowdGlanceNeck),
            this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_BLEND, this.crowdGlanceBlend),
            this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_COOLDOWN, this.crowdGlanceCooldown)
        );

        UISection followSection = new UISection(UIKeys.FILM_REPLAY_AI_FOLLOW_SECTION);

        followSection.fields.add(
            this.labelled(UIKeys.FILM_REPLAY_AI_FOLLOW_TARGET, this.aiFollowTarget),
            this.labelled(UIKeys.FILM_REPLAY_AI_FOLLOW_DISTANCE, this.aiFollowDistance)
        );

        UISection shadowSection = new UISection(UIKeys.FILM_REPLAY_SHADOW);

        UIElement shadowOffset = this.row(this.shadowOffsetX, this.shadowOffsetY, this.shadowOffsetZ);

        shadowSection.fields.add(this.detach(
            this.shadow, this.shadowSize,
            this.shadowFollow
        ));
        shadowSection.fields.add(shadowOffset);

        UISection other = new UISection(UIKeys.FILM_REPLAY_SECTION_OTHER);
        UIElement relativeOffset = this.row(this.relativeOffsetX, this.relativeOffsetY, this.relativeOffsetZ);

        other.fields.add(this.detach(
            this.looping, this.actor, this.actorPickup, this.fp,
            this.relative
        ));
        other.fields.add(relativeOffset);
        other.fields.add(this.detach(
            this.axesPreview, this.pickAxesPreviewBone,
            this.bakeAi, this.saccadicMovement, this.rainShelter
        ));

        lookAtSection.setExpanded(false);
        crowdGlanceSection.setExpanded(false);
        followSection.setExpanded(false);
        shadowSection.setExpanded(false);
        other.setExpanded(false);

        return UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, this.detach(
            this.enabled, this.label, this.nameTag,
            this.povSection,
            lookAtSection,
            crowdGlanceSection,
            followSection,
            shadowSection,
            other
        ));
    }

    private UIElement buildStackLayout()
    {
        for (Feature feature : this.features)
        {
            feature.column = UI.column(this.detach(feature.fields.get()));
        }

        UISection general = new UISection(UIKeys.FILM_REPLAY_GENERAL);
        UISection extra = new UISection(UIKeys.FILM_REPLAY_EXTRA);

        general.fields.add(this.detach(this.enabled, this.label, this.nameTag, this.fp));
        this.povSection.fields.add(this.detach(this.povHand, this.povHandReset, this.povHardcoreLook, this.povCameraShake, this.povPartsHeader, this.povParts, this.povPartFields));
        extra.fields.add(this.detach(this.featureHeader, this.featureList, this.featureEmpty));
        this.featureList.setList(new ArrayList<>());
        this.pickFeature(null);

        return UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, this.detach(general, this.povSection, extra, this.featureSettings));
    }

    private void createFeatures()
    {
        this.features.add(new Feature("look_at", UIKeys.FILM_REPLAY_LOOK_AT, Icons.VISIBLE, null,
            (r) -> List.of(r.lookAtMode, r.lookAtTarget, r.lookAtPoint, r.lookAtStyle, r.lookAtSmooth, r.lookAtBody),
            () -> new UIElement[] {this.lookAtMode, this.lookAtTarget, this.lookAtPoint, this.lookAtStyle, this.lookAtNatural}));
        this.features.add(new Feature("crowd_glance", UIKeys.FILM_REPLAY_CROWD_GLANCE, Icons.USER, null,
            (r) -> List.of(r.crowdGlance.enabled, r.crowdGlance.target, r.crowdGlance.radius, r.crowdGlance.duration, r.crowdGlance.maxNeckAngle, r.crowdGlance.blendTicks, r.crowdGlance.cooldownTicks),
            () -> new UIElement[] {
                this.crowdGlance, this.crowdGlanceTarget,
                this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_RADIUS, this.crowdGlanceRadius),
                this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_DURATION, this.crowdGlanceDuration),
                this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_NECK, this.crowdGlanceNeck),
                this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_BLEND, this.crowdGlanceBlend),
                this.labelled(UIKeys.FILM_REPLAY_CROWD_GLANCE_COOLDOWN, this.crowdGlanceCooldown)
            }));
        this.features.add(new Feature("follow", UIKeys.FILM_REPLAY_AI_FOLLOW_SECTION, Icons.SHIFT_TO, null,
            (r) -> List.of(r.aiFollowTarget, r.aiFollowDistance),
            () -> new UIElement[] {
                this.labelled(UIKeys.FILM_REPLAY_AI_FOLLOW_TARGET, this.aiFollowTarget),
                this.labelled(UIKeys.FILM_REPLAY_AI_FOLLOW_DISTANCE, this.aiFollowDistance),
                this.bakeAi
            }));
        this.features.add(new Feature("shadow", UIKeys.FILM_REPLAY_SHADOW, Icons.LIGHT, null,
            (r) -> List.of(r.shadow, r.shadowSize, r.shadowFollow, r.shadowOffset),
            () -> new UIElement[] {this.shadow, this.shadowSize, this.shadowFollow, this.row(this.shadowOffsetX, this.shadowOffsetY, this.shadowOffsetZ)}));
        this.features.add(new Feature("looping", UIKeys.FILM_REPLAY_FEATURE_LOOPING, Icons.REFRESH, null,
            (r) -> List.of(r.looping),
            () -> new UIElement[] {this.looping}));
        this.features.add(new Feature("actor", UIKeys.FILM_REPLAY_ACTOR, Icons.PLAYER, null,
            (r) -> List.of(r.actor, r.actorPickup),
            () -> new UIElement[] {this.actor, this.actorPickup}));
        this.features.add(new Feature("relative", UIKeys.FILM_REPLAY_FEATURE_RELATIVE, Icons.LINK, null,
            (r) -> List.of(r.relative, r.relativeOffset),
            () -> new UIElement[] {this.relative, this.row(this.relativeOffsetX, this.relativeOffsetY, this.relativeOffsetZ)}));
        this.features.add(new Feature("axes_preview", UIKeys.FILM_REPLAY_AXES_PREVIEW, Icons.ALL_DIRECTIONS, null,
            (r) -> List.of(r.axesPreview, r.axesPreviewBone),
            () -> new UIElement[] {this.axesPreview, this.pickAxesPreviewBone}));
        this.features.add(new Feature("saccadic", UIKeys.FILM_REPLAY_SACCADIC, Icons.CURSOR, null,
            (r) -> List.of(r.saccadicMovement),
            () -> new UIElement[] {this.saccadicMovement}));
        this.features.add(new Feature("rain_shelter", UIKeys.FILM_REPLAY_RAIN_SHELTER, Icons.DROP, null,
            (r) -> List.of(r.rainShelter),
            () -> new UIElement[] {this.rainShelter}));

        this.featureList = new UIPovEntryList<>((feature) -> feature.name.get(), (l) -> this.pickFeature(l.isEmpty() ? null : l.get(0)));
        this.featureList.background();
        this.featureList.h(16 * 5);
        this.featureList.context((menu) -> menu.action(Icons.ADD, UIKeys.FILM_REPLAY_FEATURE_ADD, this::openFeatureMenu));

        UIIcon add = new UIIcon(Icons.ADD, (b) -> this.openFeatureMenu());
        UIIcon remove = new UIIcon(Icons.REMOVE, (b) -> this.removeFeature());

        add.tooltip(UIKeys.FILM_REPLAY_FEATURE_ADD);
        remove.tooltip(UIKeys.FILM_REPLAY_FEATURE_REMOVE);

        this.featureHeader = UI.row(add, remove);
        this.featureEmpty = UI.label(UIKeys.FILM_REPLAY_FEATURE_EMPTY).color(0x88ffffff);
        this.featureSettings = new UISection(IKey.EMPTY);
    }

    private boolean isShown(Replay replay, Feature feature)
    {
        if (feature.available != null && !feature.available.test(replay))
        {
            return false;
        }

        for (BaseValue value : feature.values.apply(replay))
        {
            if (!value.isDefault())
            {
                return true;
            }
        }

        Set<String> ids = this.added.get(replay);

        return ids != null && ids.contains(feature.id);
    }

    private void refreshFeatures()
    {
        List<Feature> shown = new ArrayList<>();

        if (this.replay != null)
        {
            for (Feature feature : this.features)
            {
                if (this.isShown(this.replay, feature))
                {
                    shown.add(feature);
                }
            }
        }

        this.featureEmpty.setVisible(shown.isEmpty());

        if (shown.equals(this.featureList.getList()))
        {
            return;
        }

        Feature current = this.featureList.getCurrentFirst();

        this.featureList.setList(shown);

        if (current != null && shown.contains(current))
        {
            this.featureList.setCurrentScroll(current);
        }
        else
        {
            this.featureList.deselect();
            this.pickFeature(null);
        }

        this.resizeProperties();
    }

    private void pickFeature(Feature feature)
    {
        this.featureSettings.fields.removeAll();
        this.featureSettings.setVisible(feature != null);

        if (feature != null)
        {
            this.featureSettings.title(feature.name);
            this.featureSettings.fields.add(feature.column);
        }

        this.resizeProperties();
    }

    private void openFeatureMenu()
    {
        Replay replay = this.replay;

        if (replay == null)
        {
            return;
        }

        List<Feature> missing = new ArrayList<>();

        for (Feature feature : this.features)
        {
            if ((feature.available == null || feature.available.test(replay)) && !this.isShown(replay, feature))
            {
                missing.add(feature);
            }
        }

        if (missing.isEmpty())
        {
            this.getContext().notifyInfo(UIKeys.FILM_REPLAY_FEATURE_ALL);

            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Feature feature : missing)
            {
                menu.action(feature.icon, feature.name, () -> this.addFeature(feature));
            }
        });
    }

    private void addFeature(Feature feature)
    {
        this.edit((replay) -> this.added.computeIfAbsent(replay, (key) -> new HashSet<>()).add(feature.id));
        this.refreshFeatures();
        this.featureList.setCurrentScroll(feature);
        this.pickFeature(feature);
    }

    private void removeFeature()
    {
        Feature feature = this.featureList.getCurrentFirst();

        if (feature == null)
        {
            return;
        }

        this.edit((replay) ->
        {
            for (BaseValue value : feature.values.apply(replay))
            {
                value.reset();
            }

            Set<String> ids = this.added.get(replay);

            if (ids != null)
            {
                ids.remove(feature.id);
            }
        });
        this.refreshFeatures();
    }

    private void resizeProperties()
    {
        if (this.properties != null && this.properties.hasParent())
        {
            this.properties.resize();
        }
    }

    private void createCrowdGlanceFields()
    {
        this.crowdGlance = this.bound(new UIToggle(UIKeys.FILM_REPLAY_CROWD_GLANCE_ENABLED, (b) -> this.edit((replay) -> replay.crowdGlance.enabled.set(b.getValue()))), (r) -> this.crowdGlance.setValue(r.crowdGlance.enabled.get()));
        this.crowdGlance.tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_ENABLED_TOOLTIP);

        this.crowdGlanceTarget = this.bound(new UIButton(IKey.EMPTY, (b) -> this.openCrowdGlanceTargetMenu()), (r) -> this.crowdGlanceTarget.label = this.replayLabel(r.crowdGlance.target.get()));
        this.crowdGlanceTarget.tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_TARGET_TOOLTIP);

        this.crowdGlanceRadius = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.crowdGlance.radius.set(v.floatValue()))), (r) -> this.crowdGlanceRadius.setValue(r.crowdGlance.radius.get()));
        this.crowdGlanceRadius.limit(0, 1000, false).tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_RADIUS_TOOLTIP);

        this.crowdGlanceDuration = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.crowdGlance.duration.set(v.intValue()))), (r) -> this.crowdGlanceDuration.setValue(r.crowdGlance.duration.get()));
        this.crowdGlanceDuration.limit(1, 72000, true).tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_DURATION_TOOLTIP);

        this.crowdGlanceNeck = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.crowdGlance.maxNeckAngle.set(v.floatValue()))), (r) -> this.crowdGlanceNeck.setValue(r.crowdGlance.maxNeckAngle.get()));
        this.crowdGlanceNeck.limit(0, 180, false).tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_NECK_TOOLTIP);

        this.crowdGlanceBlend = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.crowdGlance.blendTicks.set(v.intValue()))), (r) -> this.crowdGlanceBlend.setValue(r.crowdGlance.blendTicks.get()));
        this.crowdGlanceBlend.limit(1, 200, true).tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_BLEND_TOOLTIP);

        this.crowdGlanceCooldown = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.crowdGlance.cooldownTicks.set(v.intValue()))), (r) -> this.crowdGlanceCooldown.setValue(r.crowdGlance.cooldownTicks.get()));
        this.crowdGlanceCooldown.limit(0, 72000, true).tooltip(UIKeys.FILM_REPLAY_CROWD_GLANCE_COOLDOWN_TOOLTIP);
    }

    private void bakeAi()
    {
        if (this.replay == null || this.filmPanel.getData() == null)
        {
            return;
        }

        int[] baked = {0};

        this.edit((replay) -> baked[0] = Math.max(baked[0], AiDriver.bake(replay, this.filmPanel.getData())));

        if (baked[0] > 0)
        {
            this.getContext().notifyInfo(UIKeys.FILM_REPLAY_BAKE_AI_DONE);
        }
        else
        {
            this.getContext().notifyError(UIKeys.FILM_REPLAY_BAKE_AI_NONE);
        }
    }

    private UIElement labelled(IKey label, UIElement field)
    {
        field.removeFromParent();

        return UI.row(UI.label(label, 20).labelAnchor(0F, 0.5F), field);
    }

    private void createPovSection()
    {
        this.povHand = new UINestedEdit((editing) ->
        {
            if (this.replay == null)
            {
                return;
            }

            if (editing)
            {
                UIOverlay.addOverlay(this.getContext(), new UIPovModelEditor(this.filmPanel, this.replay), 0.9F, 0.9F).instant();
            }
            else
            {
                Replay replay = this.replay;

                UIFormPalette.open(this.getParentContainer(), false, PovHandsForm.of(replay), (f) ->
                {
                    replay.pov.handForm.set(FormUtils.copy(f));
                    this.povHand.setForm(PovHandsForm.of(replay));
                });
            }
        });
        this.povHand.pick.tooltip(UIKeys.FILM_REPLAY_POV_HAND_PICK);
        this.povHand.edit.tooltip(UIKeys.FILM_REPLAY_POV_HAND_EDIT);

        this.povHandReset = new UIButton(UIKeys.FILM_REPLAY_POV_HAND_RESET, (b) ->
        {
            if (this.replay != null)
            {
                this.replay.pov.handForm.set(null);
                this.povHand.setForm(PovHandsForm.of(this.replay));
            }
        });
        this.povHandReset.tooltip(UIKeys.FILM_REPLAY_POV_HAND_RESET);

        this.povHardcoreLook = this.bound(new UIToggle(UIKeys.FILM_REPLAY_POV_HARDCORE_LOOK, (b) -> this.edit((replay) -> replay.pov.hardcoreLook.set(b.getValue()))), (r) -> this.povHardcoreLook.setValue(r.pov.hardcoreLook.get()));
        this.povHardcoreLook.tooltip(UIKeys.FILM_REPLAY_POV_HARDCORE_LOOK_TOOLTIP);
        this.povCameraShake = this.bound(new UIToggle(UIKeys.FILM_REPLAY_POV_CAMERA_SHAKE, (b) -> this.edit((replay) -> replay.pov.cameraShake.set(b.getValue()))), (r) -> this.povCameraShake.setValue(r.pov.cameraShake.get()));
        this.povCameraShake.tooltip(UIKeys.FILM_REPLAY_POV_CAMERA_SHAKE_TOOLTIP);

        this.povParts = new UIPovBodyPartList((l) -> this.fillPovPart(l.isEmpty() ? null : l.get(0)));
        this.povParts.background();
        this.povParts.h(16 * 4);

        UIIcon add = new UIIcon(Icons.ADD, (b) ->
        {
            if (this.replay != null)
            {
                PovBodyParts.Part part = this.replay.pov.bodyParts.add(null, PovRig.endOf(true));

                this.povParts.setList(this.replay.pov.bodyParts.getAllTyped());
                this.povParts.setCurrentScroll(part);
                this.fillPovPart(part);
            }
        });
        add.tooltip(UIKeys.FILM_REPLAY_POV_BODY_PARTS_ADD);

        UIIcon remove = new UIIcon(Icons.REMOVE, (b) ->
        {
            PovBodyParts.Part part = this.povParts.getCurrentFirst();

            if (this.replay != null && part != null)
            {
                this.replay.pov.bodyParts.remove(part);
                this.povParts.setList(this.replay.pov.bodyParts.getAllTyped());
                this.fillPovPart(null);
            }
        });
        remove.tooltip(UIKeys.FILM_REPLAY_POV_BODY_PARTS_REMOVE);

        this.povPartForm = new UINestedEdit((editing) ->
        {
            PovBodyParts.Part part = this.povParts.getCurrentFirst();

            if (part != null)
            {
                UIFormPalette.open(this.getParentContainer(), editing, part.form.get(), (f) ->
                {
                    part.form.set(FormUtils.copy(f));
                    this.povPartForm.setForm(part.form.get());
                });
            }
        });

        this.povPartBone = new UIButton(UIKeys.FILM_REPLAY_POV_BODY_PARTS_BONE, (b) ->
        {
            PovBodyParts.Part part = this.povParts.getCurrentFirst();

            if (part == null)
            {
                return;
            }

            this.getContext().replaceContextMenu((menu) ->
            {
                for (String bone : PovRig.BONES)
                {
                    menu.action(PovRig.isArm(bone) ? Icons.LIMB : Icons.POINTER, IKey.constant(bone), bone.equals(part.bone.get()), () ->
                    {
                        part.bone.set(bone);
                        this.povPartBone.label = IKey.constant(bone);
                    });
                }
            });
        });
        this.povPartBone.tooltip(UIKeys.FILM_REPLAY_POV_BODY_PARTS_BONE);

        this.povPartEnabled = new UIToggle(UIKeys.FILM_REPLAY_POV_BODY_PARTS_ENABLED, (b) ->
        {
            PovBodyParts.Part part = this.povParts.getCurrentFirst();

            if (part != null)
            {
                part.enabled.set(b.getValue());
            }
        });

        this.povPartTransform = new UIPropTransform().callbacks(() ->
        {
            PovBodyParts.Part part = this.povParts.getCurrentFirst();

            return part == null ? null : part.transform;
        });

        this.povPartFields = UI.column(this.povPartForm, this.povPartBone, this.povPartEnabled, this.povPartTransform);

        UIElement partsHeader = new UIElement();
        UIElement partsLabel = UI.label(UIKeys.FILM_REPLAY_POV_BODY_PARTS).labelAnchor(0F, 0.5F);

        partsHeader.h(20);
        partsLabel.relative(partsHeader).w(1F, -40).h(1F);
        add.relative(partsHeader).x(1F, -40).wh(20, 20);
        remove.relative(partsHeader).x(1F, -20).wh(20, 20);
        partsHeader.add(partsLabel, add, remove);

        this.povPartsHeader = partsHeader;
        this.povSection = new UISection(UIKeys.FILM_REPLAY_POV_SECTION);
        this.povSection.setExpanded(false);
        this.bound(this.povSection, this::showPovSection);
    }

    private void fillPovPart(PovBodyParts.Part part)
    {
        this.povPartFields.setVisible(part != null);

        if (part != null)
        {
            this.povPartForm.setForm(part.form.get());
            this.povPartBone.label = IKey.constant(part.bone.get());
            this.povPartEnabled.setValue(part.enabled.get());
            this.povPartTransform.setTransform(part.transform.get());
        }

        if (this.properties != null && this.properties.hasParent())
        {
            this.properties.resize();
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (this.stackLayout != BBSSettings.replayFeatureStack.get())
        {
            this.buildLayout();
        }

        if (this.replay != null)
        {
            this.showPovSection(this.replay);
        }

        if (this.stackLayout)
        {
            this.refreshFeatures();
        }

        super.render(context);
    }

    private void showPovSection(Replay replay)
    {
        boolean shown = ReplayPov.supports(replay);

        if (shown == this.shownPov)
        {
            return;
        }

        this.shownPov = shown;
        this.povSection.setVisible(shown);

        if (this.properties != null && this.properties.hasParent())
        {
            this.properties.resize();
        }
    }

    private void showLookAtFields(int mode, int style)
    {
        if (mode == this.shownLookAtMode && style == this.shownLookAtStyle)
        {
            return;
        }

        this.shownLookAtMode = mode;
        this.shownLookAtStyle = style;
        this.lookAtStyle.setVisible(mode != ReplayLookAt.OFF);
        this.lookAtNatural.setVisible(mode != ReplayLookAt.OFF && style == ReplayLookAt.NATURAL);
        this.lookAtTarget.setVisible(mode == ReplayLookAt.REPLAY);
        this.lookAtPoint.setVisible(mode == ReplayLookAt.POINT);

        if (this.properties != null && this.properties.hasParent())
        {
            this.properties.resize();
        }
    }

    private void pasteLookAtFromLook()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        HitResult result = mc == null ? null : mc.crosshairTarget;
        Vec3d point = null;

        if (result instanceof BlockHitResult bhr && result.getType() == HitResult.Type.BLOCK)
        {
            BlockPos pos = bhr.getBlockPos();

            point = new Vec3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        }
        else if (result instanceof EntityHitResult ehr && result.getType() == HitResult.Type.ENTITY)
        {
            Entity entity = ehr.getEntity();

            point = entity.getEyePos();
        }

        if (point == null)
        {
            return;
        }

        Vec3d paste = point;

        this.edit((replay) -> BaseValue.edit(replay.lookAtPoint, (value) ->
        {
            value.get().x = paste.x;
            value.get().y = paste.y;
            value.get().z = paste.z;
        }));
    }

    private IKey lookAtTargetLabel(Replay replay)
    {
        return this.replayLabel(replay.lookAtTarget.get());
    }

    private IKey replayLabel(String id)
    {
        Film film = this.filmPanel.getData();

        if (film != null)
        {
            for (Replay other : film.replays.getList())
            {
                if (other.getId().equals(id))
                {
                    return IKey.constant(other.getName());
                }
            }
        }

        return IKey.constant("-");
    }

    private void openLookAtTargetMenu()
    {
        Film film = this.filmPanel.getData();

        if (film == null || this.replay == null)
        {
            return;
        }

        this.getContext().replaceContextMenu((manager) ->
        {
            manager.autoKeys();

            for (Replay other : film.replays.getList())
            {
                if (other == this.replay)
                {
                    continue;
                }

                manager.action(Icons.FILM, IKey.constant(other.getName()), () -> this.edit((replay) -> replay.lookAtTarget.set(other.getId())));
            }
        });
    }

    private void createFollowFields()
    {
        this.aiFollowTarget = this.bound(new UIButton(IKey.EMPTY, (b) -> this.openFollowTargetMenu()), (r) -> this.aiFollowTarget.label = this.followLabel(r.aiFollowTarget.get()));
        this.aiFollowTarget.tooltip(UIKeys.FILM_REPLAY_AI_FOLLOW_TARGET_TOOLTIP);

        this.aiFollowDistance = this.bound(new UITrackpad((v) -> this.edit((replay) -> replay.aiFollowDistance.set(v.floatValue()))), (r) -> this.aiFollowDistance.setValue(r.aiFollowDistance.get()));
        this.aiFollowDistance.limit(0, 16, false).tooltip(UIKeys.FILM_REPLAY_AI_FOLLOW_DISTANCE_TOOLTIP);
    }

    private IKey followLabel(String target)
    {
        if (target == null || target.isEmpty())
        {
            return UIKeys.FILM_REPLAY_AI_FOLLOW_NONE;
        }

        if (target.equals("camera"))
        {
            return UIKeys.FILM_REPLAY_AI_FOLLOW_CAMERA;
        }

        return this.replayLabel(target);
    }

    private void openFollowTargetMenu()
    {
        Film film = this.filmPanel.getData();

        if (film == null || this.replay == null || this.list == null)
        {
            return;
        }

        List<Replay> picked = this.list.getSelectedReplays();

        this.getContext().replaceContextMenu((manager) ->
        {
            manager.autoKeys();

            manager.action(Icons.CLOSE, UIKeys.FILM_REPLAY_AI_FOLLOW_NONE, () -> this.edit((replay) -> replay.aiFollowTarget.set("")));
            manager.action(Icons.CAMERA, UIKeys.FILM_REPLAY_AI_FOLLOW_CAMERA, () -> this.edit((replay) -> replay.aiFollowTarget.set("camera")));

            for (Replay other : film.replays.getList())
            {
                boolean among = false;

                for (Replay one : picked)
                {
                    among |= one == other;
                }

                if (among && picked.size() == 1)
                {
                    continue;
                }

                manager.action(Icons.FILM, IKey.constant(other.getName()), () -> this.edit((replay) ->
                {
                    if (replay != other)
                    {
                        replay.aiFollowTarget.set(other.getId());
                    }
                }));
            }
        });
    }

    private void openCrowdGlanceTargetMenu()
    {
        Film film = this.filmPanel.getData();

        if (film == null || this.replay == null || this.list == null)
        {
            return;
        }

        List<Replay> picked = this.list.getSelectedReplays();

        this.getContext().replaceContextMenu((manager) ->
        {
            manager.autoKeys();

            for (Replay other : film.replays.getList())
            {
                if (picked.size() == 1 && picked.get(0) == other)
                {
                    continue;
                }

                manager.action(Icons.FILM, IKey.constant(other.getName()), () -> this.edit((replay) -> replay.crowdGlance.target.set(other.getId())));
            }
        });
    }

    public void attachReplayList(UIReplayList list)
    {
        this.list = list;
    }

    public Consumer<Form> getFormConsumer()
    {
        return this.pickEdit::setForm;
    }

    private void edit(Consumer<Replay> consumer)
    {
        if (consumer != null && this.list != null)
        {
            for (Replay replay : this.list.getSelectedReplays())
            {
                consumer.accept(replay);
            }
        }
    }

    public void setReplay(Replay replay)
    {
        this.replay = replay;
        this.properties.setVisible(replay != null);

        if (replay != null)
        {
            this.pickEdit.setForm(replay.form.get());
            this.povHand.setForm(PovHandsForm.of(replay));
            this.povParts.setList(replay.pov.bodyParts.getAllTyped());
            this.povParts.deselect();
        }

        this.fillPovPart(null);
        this.showPovSection(replay);

        if (this.stackLayout)
        {
            this.refreshFeatures();
        }
    }

    private static final class Feature
    {
        private final String id;
        private final IKey name;
        private final Icon icon;
        private final Predicate<Replay> available;
        private final Function<Replay, List<BaseValue>> values;
        private final Supplier<UIElement[]> fields;
        private UIElement column;

        private Feature(String id, IKey name, Icon icon, Predicate<Replay> available, Function<Replay, List<BaseValue>> values, Supplier<UIElement[]> fields)
        {
            this.id = id;
            this.name = name;
            this.icon = icon;
            this.available = available;
            this.values = values;
            this.fields = fields;
        }
    }

    private static final class PovHandsForm
    {
        static Form of(Replay replay)
        {
            Form hand = replay.pov.handForm.get();

            return hand != null ? hand : replay.form.get();
        }
    }
}
