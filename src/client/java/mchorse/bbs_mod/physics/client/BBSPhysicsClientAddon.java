package mchorse.bbs_mod.physics.client;

import mchorse.bbs_mod.api.client.events.RegisterFilmToolsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterReplayActionsEvent;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.physics.client.clips.PhysicsFilmTool;
import mchorse.bbs_mod.physics.client.collision.UICollisionFormPanel;
import mchorse.bbs_mod.physics.client.forms.UIPhysicsFormPanel;
import mchorse.bbs_mod.physics.client.scene.FilmBake;

import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.client.events.RegisterClientSettingsEvent;
import mchorse.bbs_mod.api.client.events.RegisterKeybindsEvent;
import mchorse.bbs_mod.api.client.events.RegisterDashboardPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterClipPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormRenderersEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormSectionsEvent;
import mchorse.bbs_mod.api.client.events.RegisterPreviewOverlaysEvent;
import mchorse.bbs_mod.api.client.events.RegisterTrackStylesEvent;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;
import mchorse.bbs_mod.physics.actions.ImpulseActionClip;
import mchorse.bbs_mod.physics.actions.TearActionClip;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.client.clips.UIImpulseActionClip;
import mchorse.bbs_mod.physics.client.clips.UITearActionClip;
import mchorse.bbs_mod.physics.client.forms.BalloonFormRenderer;
import mchorse.bbs_mod.physics.client.forms.ChainFormRenderer;
import mchorse.bbs_mod.physics.client.forms.ClothFormRenderer;
import mchorse.bbs_mod.physics.client.forms.PhysicsFormSection;
import mchorse.bbs_mod.physics.client.forms.PhysicsKeys;
import mchorse.bbs_mod.physics.client.forms.UIBalloonFormPanel;
import mchorse.bbs_mod.physics.client.forms.UIChainFormPanel;
import mchorse.bbs_mod.physics.client.forms.UIClothFormPanel;
import mchorse.bbs_mod.physics.client.forms.UISoftForm;
import mchorse.bbs_mod.physics.client.scene.SceneStatusOverlay;
import mchorse.bbs_mod.physics.cloth.ClothForm;
import mchorse.bbs_mod.physics.forms.BodyKnob;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.ragdoll.RagdollKnob;
import mchorse.bbs_mod.physics.chain.ChainKnob;

import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.physics.client.scene.FilmScenes;

public class BBSPhysicsClientAddon implements BBSAddonMod
{
    @Subscribe
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void onRegisterFormPanels(RegisterFormPanelsEvent event)
    {
        event.register(editor ->
        {
            if (editor instanceof UISoftForm) return;
            UIForm raw = editor;
            raw.registerPanel(new UICollisionFormPanel(raw), PhysicsKeys.COLLISION_TITLE, Icons.PHYSICS_COLLISION);
            raw.registerPanel(new UIPhysicsFormPanel(raw), PhysicsKeys.PHYSICS_TITLE, Icons.PHYSICS);
        });
    }

    @Subscribe
    public void onRegisterReplayActions(RegisterReplayActionsEvent event)
    {
        event.register(mchorse.bbs_mod.physics.client.ragdoll.DeathSetup::section);
    }

    @Subscribe
    public void onRegisterFilmTools(RegisterFilmToolsEvent event)
    {
        event.register(PhysicsFilmTool::new);
    }

    @Subscribe
    public void onRegisterTrackStyles(RegisterTrackStylesEvent event)
    {
        event.register(PhysicsForms.AUTHORITY_KEY, Icons.PHYSICS, 0x62c980);
        event.registerLabel(PhysicsForms.AUTHORITY_KEY, PhysicsKeys.AUTHORITY);

        for (BodyKnob knob : BodyKnob.values())
        {
            event.register(knob.id, Icons.BLOCK, 0xe5a45b);
            event.registerLabel(knob.id, switch (knob)
            {
                case MASS -> PhysicsKeys.MASS;
                case FRICTION -> PhysicsKeys.FRICTION;
                case RESTITUTION -> PhysicsKeys.RESTITUTION;
                case LINEAR_DAMPING -> PhysicsKeys.BODY_LINEAR_DAMPING;
                case ANGULAR_DAMPING -> PhysicsKeys.BODY_ANGULAR_DAMPING;
                case GRAVITY -> PhysicsKeys.BODY_GRAVITY;
            });
        }

        for (RagdollKnob knob : RagdollKnob.values())
        {
            event.register(knob.id, Icons.POSE, 0xb28be0);
            event.registerLabel(knob.id, switch (knob)
            {
                case MASS -> PhysicsKeys.RAGDOLL_MASS;
                case DAMPING -> PhysicsKeys.RAGDOLL_DAMPING;
                case FRICTION -> PhysicsKeys.RAGDOLL_FRICTION;
                case GRAVITY -> PhysicsKeys.BODY_GRAVITY;
                case MUSCLES -> PhysicsKeys.RAGDOLL_MUSCLES;
                case MUSCLE_DAMPING -> PhysicsKeys.RAGDOLL_DAMPING;
            });
        }

        for (mchorse.bbs_mod.physics.ragdoll.ActiveKnob knob : mchorse.bbs_mod.physics.ragdoll.ActiveKnob.values())
        {
            event.register(knob.id, Icons.LIMB, 0xe0a84a);
            event.registerLabel(knob.id, PhysicsKeys.activeLabel(knob));
        }

        for (ChainKnob knob : ChainKnob.values())
        {
            event.register(knob.id, Icons.CURVES, 0x58bec9);
            event.registerLabel(knob.id, switch (knob)
            {
                case STIFFNESS -> PhysicsKeys.CHAIN_STIFFNESS_LABEL;
                case DAMPING -> PhysicsKeys.CHAIN_DAMPING_LABEL;
                case GRAVITY -> PhysicsKeys.BODY_GRAVITY;
                case MASS -> PhysicsKeys.CHAIN_MASS;
                case FALLOFF -> PhysicsKeys.CHAIN_FALLOFF_LABEL;
                case BEND -> PhysicsKeys.CHAIN_BEND_LABEL;
            });
        }
    }

    @Subscribe
    public void onRegisterClientSettings(RegisterClientSettingsEvent event)
    {
        event.register(Icons.PHYSICS, BBSPhysics.MOD_ID, BBSPhysicsSettings::register);
    }

    @Subscribe
    public void onRegisterKeybinds(RegisterKeybindsEvent event)
    {
        event.register(PhysicsKeybinds.class);
        event.registerCategoryIcon("bbs_physics", Icons.PHYSICS);
    }

    @Subscribe
    public void onRegisterDashboard(RegisterDashboardPanelsEvent event)
    {
        PhysicsKeybinds.migrateCalculationShortcut();
        event.dashboard.overlay.keys().register(PhysicsKeybinds.TOGGLE_DEBUG, () ->
        {
            BBSPhysicsSettings.debug.toggle();
        }).strict().active(() -> BBSPhysicsSettings.debug != null);
        event.dashboard.overlay.keys().register(PhysicsKeybinds.CALCULATE, () ->
        {
            if (event.dashboard.getPanels().panel instanceof UIFilmPanel panel)
                FilmScenes.requestCalculation(panel.getController().editorController);
        }).strict().active(() -> event.dashboard.getPanels().panel instanceof UIFilmPanel
            && BBSPhysicsSettings.enabled != null && BBSPhysicsSettings.enabled.get());
    }

    @Subscribe
    public void onRegisterFormRenderers(RegisterFormRenderersEvent event)
    {
        event.register(ClothForm.class, ClothFormRenderer::new);
        event.register(BalloonForm.class, BalloonFormRenderer::new);
        event.register(ChainForm.class, ChainFormRenderer::new);
    }

    @Subscribe
    public void onRegisterFormEditors(RegisterFormEditorsEvent event)
    {
        event.register(ClothForm.class, () -> new UISoftForm<>(UIClothFormPanel::new, PhysicsKeys.CLOTH_TITLE, Icons.CLOTH));
        event.register(BalloonForm.class, () -> new UISoftForm<>(UIBalloonFormPanel::new, PhysicsKeys.BALLOON_TITLE, Icons.BALLOON));
        event.register(ChainForm.class, () -> new UISoftForm<>(UIChainFormPanel::new, PhysicsKeys.CHAIN_TITLE, Icons.ROPE_CHAIN));
    }

    @Subscribe
    public void onRegisterFormSections(RegisterFormSectionsEvent event)
    {
        event.register(PhysicsFormSection::new);
    }

    @Subscribe
    public void onRegisterPreviewOverlays(RegisterPreviewOverlaysEvent event)
    {
        event.register(SceneStatusOverlay::new);
    }

    @Subscribe
    public void onRegisterClipPanels(RegisterClipPanelsEvent event)
    {
        event.register(ImpulseActionClip.class, UIImpulseActionClip::new);
        event.register(mchorse.bbs_mod.physics.actions.DeathActionClip.class, mchorse.bbs_mod.physics.client.clips.UIDeathActionClip::new);
        event.register(TearActionClip.class, UITearActionClip::new);
    }
}
