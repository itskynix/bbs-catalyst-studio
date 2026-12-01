package mchorse.bbs_mod.physics;

import mchorse.bbs_mod.api.FormPropertyAliases;

import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.BBSApi;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.events.RegisterActionClipsEvent;
import mchorse.bbs_mod.api.events.RegisterFormsEvent;
import mchorse.bbs_mod.api.events.RegisterSourcePacksEvent;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.physics.actions.ImpulseActionClip;
import mchorse.bbs_mod.physics.actions.TearActionClip;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.cloth.ClothForm;
import net.fabricmc.loader.api.FabricLoader;

public class BBSPhysicsAddon implements BBSAddonMod
{
    public static final int API_VERSION = 2;

    public BBSPhysicsAddon()
    {
        BBSApi.requireVersion(BBSPhysics.MOD_ID, API_VERSION);
        FormPropertyAliases.register("bbs_physics_authority", "bbs_physics:authority");
        FormPropertyAliases.register("bbs_physics_body", "bbs_physics:body");
        FormPropertyAliases.register("bbs_physics_body_angular_damping", "bbs_physics:body_angular_damping");
        FormPropertyAliases.register("bbs_physics_body_friction", "bbs_physics:body_friction");
        FormPropertyAliases.register("bbs_physics_body_gravity", "bbs_physics:body_gravity");
        FormPropertyAliases.register("bbs_physics_body_linear_damping", "bbs_physics:body_linear_damping");
        FormPropertyAliases.register("bbs_physics_body_mass", "bbs_physics:body_mass");
        FormPropertyAliases.register("bbs_physics_body_restitution", "bbs_physics:body_restitution");
        FormPropertyAliases.register("bbs_physics_chain", "bbs_physics:chain");
        FormPropertyAliases.register("bbs_physics_chain_bend", "bbs_physics:chain_bend");
        FormPropertyAliases.register("bbs_physics_chain_damping", "bbs_physics:chain_damping");
        FormPropertyAliases.register("bbs_physics_chain_falloff", "bbs_physics:chain_falloff");
        FormPropertyAliases.register("bbs_physics_chain_gravity", "bbs_physics:chain_gravity");
        FormPropertyAliases.register("bbs_physics_chain_mass", "bbs_physics:chain_mass");
        FormPropertyAliases.register("bbs_physics_chain_stiffness", "bbs_physics:chain_stiffness");
        FormPropertyAliases.register("bbs_physics_collision", "bbs_physics:collision");
        FormPropertyAliases.register("bbs_physics_destruction", "bbs_physics:destruction");
        FormPropertyAliases.register("bbs_physics_ragdoll", "bbs_physics:ragdoll");
        FormPropertyAliases.register("bbs_physics_ragdoll_damping", "bbs_physics:ragdoll_damping");
        FormPropertyAliases.register("bbs_physics_ragdoll_friction", "bbs_physics:ragdoll_friction");
        FormPropertyAliases.register("bbs_physics_ragdoll_gravity", "bbs_physics:ragdoll_gravity");
        FormPropertyAliases.register("bbs_physics_ragdoll_mass", "bbs_physics:ragdoll_mass");
        FormPropertyAliases.register("bbs_physics_ragdoll_muscle_damping", "bbs_physics:ragdoll_muscle_damping");
        FormPropertyAliases.register("bbs_physics_ragdoll_muscles", "bbs_physics:ragdoll_muscles");


        BBSPhysics.LOGGER.info("Attached to BBS {}.", version("bbs"));
    }

    @Subscribe
    public void onRegisterSourcePacks(RegisterSourcePacksEvent event)
    {
        event.registerAddon(BBSPhysics.ASSETS, BBSPhysicsAddon.class);
    }

    @Subscribe
    public void onRegisterForms(RegisterFormsEvent event)
    {
        event.forms.register(new Link(BBSPhysics.MOD_ID, "cloth"), ClothForm.class, null);
        event.forms.register(new Link(BBSPhysics.MOD_ID, "balloon"), BalloonForm.class, null);
        event.forms.register(new Link(BBSPhysics.MOD_ID, "chain"), ChainForm.class, null);
    }

    @Subscribe
    public void onRegisterActionClips(RegisterActionClipsEvent event)
    {
        event.factory
            .register(new Link(BBSPhysics.MOD_ID, "death"), mchorse.bbs_mod.physics.actions.DeathActionClip.class, new ClipFactoryData(Icons.CLIP_DEATH, 0xb28be0))
            .register(new Link(BBSPhysics.MOD_ID, "impulse"), ImpulseActionClip.class, new ClipFactoryData(Icons.CLIP_IMPULSE, 0xff9500))
            .register(new Link(BBSPhysics.MOD_ID, "tear"), TearActionClip.class, new ClipFactoryData(Icons.CLIP_TEAR, 0xff4444));
    }

    private static String version(String modId)
    {
        return FabricLoader.getInstance()
            .getModContainer(modId)
            .map((container) -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("(unknown)");
    }
}
