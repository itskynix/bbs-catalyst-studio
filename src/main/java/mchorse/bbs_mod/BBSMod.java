package mchorse.bbs_mod;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.actions.ActionHandler;
import mchorse.bbs_mod.actions.ActionManager;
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
import mchorse.bbs_mod.blocks.ModelBlock;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.converters.DollyToKeyframeConverter;
import mchorse.bbs_mod.camera.clips.converters.DollyToPathConverter;
import mchorse.bbs_mod.camera.clips.converters.IdleConverter;
import mchorse.bbs_mod.camera.clips.converters.IdleToDollyConverter;
import mchorse.bbs_mod.camera.clips.converters.IdleToKeyframeConverter;
import mchorse.bbs_mod.camera.clips.converters.IdleToPathConverter;
import mchorse.bbs_mod.camera.clips.converters.PathToDollyConverter;
import mchorse.bbs_mod.camera.clips.converters.PathToKeyframeConverter;
import mchorse.bbs_mod.camera.clips.fx.CinematicEffectsClip;
import mchorse.bbs_mod.camera.clips.fx.ColorGradeClip;
import mchorse.bbs_mod.camera.clips.fx.CompoundFxClip;
import mchorse.bbs_mod.camera.clips.fx.DebrisClip;
import mchorse.bbs_mod.camera.clips.fx.EyeClip;
import mchorse.bbs_mod.camera.clips.fx.GrainClip;
import mchorse.bbs_mod.camera.clips.fx.LensDistortionClip;
import mchorse.bbs_mod.camera.clips.fx.LetterboxClip;
import mchorse.bbs_mod.camera.clips.fx.ScreenShakeClip;
import mchorse.bbs_mod.camera.clips.fx.MotionBlurClip;
import mchorse.bbs_mod.camera.clips.fx.ScreenShaderGraphClip;
import mchorse.bbs_mod.camera.clips.fx.VignetteClip;
import mchorse.bbs_mod.camera.clips.fx.RainClip;
import mchorse.bbs_mod.camera.clips.fx.WorldBendClip;
import mchorse.bbs_mod.camera.clips.fx.WorldWobbleClip;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClip;
import mchorse.bbs_mod.camera.clips.modifiers.AngleClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.FovPunchClip;
import mchorse.bbs_mod.camera.clips.modifiers.DragClip;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.clips.modifiers.MathClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.clips.modifiers.TranslateClip;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.clips.overwrite.ProCameraClip;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.EventBus;
import mchorse.bbs_mod.api.events.BBSReadyEvent;
import mchorse.bbs_mod.api.events.RegisterActionClipsEvent;
import mchorse.bbs_mod.api.events.RegisterCameraClipsEvent;
import mchorse.bbs_mod.api.events.RegisterFormModifiersEvent;
import mchorse.bbs_mod.api.events.RegisterFormsEvent;
import mchorse.bbs_mod.api.events.RegisterKeyframeFactoriesEvent;
import mchorse.bbs_mod.api.events.RegisterSettingsEvent;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.api.events.RegisterSourcePacksEvent;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.forms.FormArchitect;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.AudioForm;
import mchorse.bbs_mod.forms.forms.PortalForm;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DecalForm;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.forms.HeightFogForm;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.items.GunItem;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ChunkFocus;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.ISourcePack;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.DynamicSourcePack;
import mchorse.bbs_mod.resources.packs.ExternalAssetsSourcePack;
import mchorse.bbs_mod.resources.packs.InternalAssetsSourcePack;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.SettingsManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipFactory;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.factory.MapFactory;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.FabricBlockSettings;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class BBSMod implements ModInitializer
{
    public static final String MOD_ID = "bbs";
    public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("bbs_mod");

    private static volatile net.minecraft.server.MinecraftServer registryServer;

    public static final EventBus events = new EventBus();

    private static ActionManager actions;

    private static File gameFolder;
    private static File assetsFolder;
    private static File settingsFolder;

    private static AssetProvider provider;
    private static DynamicSourcePack dynamicSourcePack;
    private static ExternalAssetsSourcePack originalSourcePack;

    private static SettingsManager settings;
    private static FormArchitect forms;

    private static FilmManager films;

    private static List<Runnable> runnables = new ArrayList<>();

    private static MapFactory<Clip, ClipFactoryData> factoryCameraClips;
    private static MapFactory<Clip, ClipFactoryData> factoryActionClips;
    private static MapFactory<Clip, ClipFactoryData> factoryPovActionClips;

    public static final EntityType<ActorEntity> ACTOR_ENTITY = Registry.register(
        Registries.ENTITY_TYPE,
        Ids.of(MOD_ID, "actor"),
        FabricEntityTypeBuilder.create(SpawnGroup.CREATURE, ActorEntity::new)
            .dimensions(EntityDimensions.fixed(0.6F, 1.8F))
            .trackRangeBlocks(256)
            .trackedUpdateRate(1)
            .build());

    public static final EntityType<GunProjectileEntity> GUN_PROJECTILE_ENTITY = Registry.register(
        Registries.ENTITY_TYPE,
        Ids.of(MOD_ID, "gun_projectile"),
        FabricEntityTypeBuilder.create(SpawnGroup.CREATURE, GunProjectileEntity::new)
            .dimensions(EntityDimensions.fixed(0.25F, 0.25F))
            .trackRangeChunks(24)
            .trackedUpdateRate(1)
            .build());

    public static final Block MODEL_BLOCK = new ModelBlock(FabricBlockSettings.create()
        .noBlockBreakParticles()
        .dropsNothing()
        .noCollision()
        .nonOpaque()
        .notSolid()
        .strength(0F)
        .dynamicBounds()
        .luminance((state) -> state.get(ModelBlock.LIGHT_LEVEL)));
    public static final Block CHROMA_RED_BLOCK = createChromaBlock();
    public static final Block CHROMA_GREEN_BLOCK = createChromaBlock();
    public static final Block CHROMA_BLUE_BLOCK = createChromaBlock();
    public static final Block CHROMA_CYAN_BLOCK = createChromaBlock();
    public static final Block CHROMA_MAGENTA_BLOCK = createChromaBlock();
    public static final Block CHROMA_YELLOW_BLOCK = createChromaBlock();
    public static final Block CHROMA_BLACK_BLOCK = createChromaBlock();
    public static final Block CHROMA_WHITE_BLOCK = createChromaBlock();

    public static final Block TRIGGER_BOX_BLOCK = new mchorse.bbs_mod.blocks.TriggerBoxBlock(FabricBlockSettings.create()
        .noBlockBreakParticles()
        .noCollision()
        .nonOpaque()
        .notSolid()
        .strength(-1F, 3600000F)
        .dropsNothing());

    public static final BlockItem MODEL_BLOCK_ITEM = new BlockItem(MODEL_BLOCK, new Item.Settings());
    public static final BlockItem TRIGGER_BOX_ITEM = new BlockItem(TRIGGER_BOX_BLOCK, new Item.Settings());
    public static final GunItem GUN_ITEM = new GunItem(new Item.Settings().maxCount(1));
    public static final Item STRUCTURE_WAND_ITEM = new Item(new Item.Settings().maxCount(1));
    public static final Item NAVIGATION_WAND_ITEM = new Item(new Item.Settings().maxCount(1));
    public static final mchorse.bbs_mod.items.PhysicsToolItem PHYSICS_GUN_ITEM = new mchorse.bbs_mod.items.PhysicsToolItem(mchorse.bbs_mod.items.PhysicsToolItem.Kind.PHYSICS, new Item.Settings().maxCount(1));
    public static final mchorse.bbs_mod.items.PhysicsToolItem GRAVITY_GUN_ITEM = new mchorse.bbs_mod.items.PhysicsToolItem(mchorse.bbs_mod.items.PhysicsToolItem.Kind.GRAVITY, new Item.Settings().maxCount(1));
    public static final BlockItem CHROMA_RED_BLOCK_ITEM = new BlockItem(CHROMA_RED_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_GREEN_BLOCK_ITEM = new BlockItem(CHROMA_GREEN_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_BLUE_BLOCK_ITEM = new BlockItem(CHROMA_BLUE_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_CYAN_BLOCK_ITEM = new BlockItem(CHROMA_CYAN_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_MAGENTA_BLOCK_ITEM = new BlockItem(CHROMA_MAGENTA_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_YELLOW_BLOCK_ITEM = new BlockItem(CHROMA_YELLOW_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_BLACK_BLOCK_ITEM = new BlockItem(CHROMA_BLACK_BLOCK, new Item.Settings());
    public static final BlockItem CHROMA_WHITE_BLOCK_ITEM = new BlockItem(CHROMA_WHITE_BLOCK, new Item.Settings());

    public static final GameRules.Key<GameRules.BooleanRule> BBS_EDITING_RULE = GameRuleRegistry.register("bbsEditing", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(false));

    public static final BlockEntityType<ModelBlockEntity> MODEL_BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Ids.of(MOD_ID, "model_block_entity"),
        FabricBlockEntityTypeBuilder.create(ModelBlockEntity::new, MODEL_BLOCK).build()
    );
    public static final BlockEntityType<mchorse.bbs_mod.blocks.entities.TriggerBoxBlockEntity> TRIGGER_BOX_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE,
        Ids.of(MOD_ID, "trigger_box"),
        FabricBlockEntityTypeBuilder.create(mchorse.bbs_mod.blocks.entities.TriggerBoxBlockEntity::new, TRIGGER_BOX_BLOCK).build()
    );

    public static final ItemGroup ITEM_GROUP = FabricItemGroup.builder()
        .icon(() -> createModelBlockStack(Link.assets("textures/icon.png")))
        .displayName(Text.translatable("itemGroup.bbs.main"))
        .entries((context, entries) ->
        {
            entries.add(createModelBlockStack(Link.assets("textures/model_block.png")));
            entries.add(CHROMA_RED_BLOCK_ITEM);
            entries.add(CHROMA_GREEN_BLOCK_ITEM);
            entries.add(CHROMA_BLUE_BLOCK_ITEM);
            entries.add(CHROMA_CYAN_BLOCK_ITEM);
            entries.add(CHROMA_MAGENTA_BLOCK_ITEM);
            entries.add(CHROMA_YELLOW_BLOCK_ITEM);
            entries.add(CHROMA_BLACK_BLOCK_ITEM);
            entries.add(CHROMA_WHITE_BLOCK_ITEM);
            entries.add(new ItemStack(GUN_ITEM));
            entries.add(new ItemStack(STRUCTURE_WAND_ITEM));
            entries.add(new ItemStack(NAVIGATION_WAND_ITEM));
            entries.add(new ItemStack(TRIGGER_BOX_ITEM));
            entries.add(new ItemStack(PHYSICS_GUN_ITEM));
            entries.add(new ItemStack(GRAVITY_GUN_ITEM));
        })
        .build();

    public static final SoundEvent CLICK = registerSound("click");

    private static SoundEvent registerSound(String path)
    {
        Identifier id = Ids.of(MOD_ID, path);

        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    private static File worldFolder;

    private static Block createChromaBlock()
    {
        return new Block(FabricBlockSettings.create()
            .noBlockBreakParticles()
            .dropsNothing()
            .requiresTool()
            .strength(-1F, 3600000F));
    }

    private static ItemStack createModelBlockStack(Link texture)
    {
        ItemStack stack = new ItemStack(MODEL_BLOCK_ITEM);
        ModelBlockEntity entity = new ModelBlockEntity(BlockPos.ORIGIN, MODEL_BLOCK.getDefaultState());
        BillboardForm form = new BillboardForm();
        ModelProperties properties = entity.getProperties();

        form.transform.get().translate.set(0F, 0.5F, 0F);
        form.texture.set(texture);
        properties.setForm(form);
        properties.getTransformFirstPerson().translate.set(0F, 0F, -0.25F);

        VersionCompat.setBlockEntityData(stack, VersionCompat.createNbtWithId(entity));

        return stack;
    }

    public static File getGameFolder()
    {
        return gameFolder;
    }

    public static File getGamePath(String path)
    {
        return new File(gameFolder, path);
    }

    public static File getAssetsFolder()
    {
        ISourcePack sourcePack = getDynamicSourcePack().getSourcePack();

        if (sourcePack instanceof ExternalAssetsSourcePack pack)
        {
            return pack.getFolder();
        }

        return assetsFolder;
    }

    public static File getAudioFolder()
    {
        return getAssetsPath("audio");
    }

    public static File getAssetsPath(String path)
    {
        return new File(getAssetsFolder(), path);
    }

    public static File getAudioCacheFolder()
    {
        return getSettingsPath("audio_cache");
    }

    public static File getSettingsFolder()
    {
        return settingsFolder;
    }

    public static File getSettingsPath(String path)
    {
        return new File(settingsFolder, path);
    }

    public static File getExportFolder()
    {
        return getGamePath("export");
    }

    public static ActionManager getActions()
    {
        return actions;
    }

    public static AssetProvider getProvider()
    {
        return provider;
    }

    public static DynamicSourcePack getDynamicSourcePack()
    {
        return dynamicSourcePack;
    }

    public static ExternalAssetsSourcePack getOriginalSourcePack()
    {
        return originalSourcePack;
    }

    public static SettingsManager getSettings()
    {
        return settings;
    }

    public static FormArchitect getForms()
    {
        return forms;
    }

    public static FilmManager getFilms()
    {
        return films;
    }

    public static MapFactory<Clip, ClipFactoryData> getFactoryCameraClips()
    {
        return factoryCameraClips;
    }

    public static MapFactory<Clip, ClipFactoryData> getFactoryActionClips()
    {
        return factoryActionClips;
    }

    public static MapFactory<Clip, ClipFactoryData> getFactoryPovActionClips()
    {
        return factoryPovActionClips;
    }

    @Override
    public void onInitialize()
    {
        gameFolder = FabricLoader.getInstance().getGameDir().toFile();
        assetsFolder = new File(gameFolder, "config/bbs/assets");
        settingsFolder = new File(gameFolder, "config/bbs/settings");

        assetsFolder.mkdirs();

        FabricLoader.getInstance()
            .getEntrypointContainers("bbs-addon", BBSAddonMod.class)
            .forEach((container) ->
            {
                events.register(container.getEntrypoint());
            });
        events.register(new qualet.irlite.IrlightsAddon());

        if (mchorse.bbs_mod.physics.BBSPhysics.integrated())
        {
            events.register(new mchorse.bbs_mod.physics.BBSPhysicsAddon());
            mchorse.bbs_mod.physics.ragdoll.DeathCapture.init();
        }

        actions = new ActionManager();

        originalSourcePack = new ExternalAssetsSourcePack(Link.ASSETS, assetsFolder).providesFiles();
        dynamicSourcePack = new DynamicSourcePack(originalSourcePack);
        provider = new AssetProvider();
        provider.register(dynamicSourcePack);
        provider.register(new InternalAssetsSourcePack());

        events.post(new RegisterSourcePacksEvent(provider));

        KeyframeFactories.setup();

        events.post(new RegisterKeyframeFactoriesEvent());

        settings = new SettingsManager();
        forms = new FormArchitect();
        forms
            .register(Link.bbs("billboard"), BillboardForm.class, null)
            .register(Link.bbs("video"), VideoForm.class, null)
            .register(Link.bbs("label"), LabelForm.class, null)
            .register(Link.bbs("model"), ModelForm.class, null)
            .register(Link.bbs("particle"), ParticleForm.class, null)
            .register(Link.bbs("extruded"), ExtrudedForm.class, null)
            .register(Link.bbs("block"), BlockForm.class, null)
            .register(Link.bbs("door"), mchorse.bbs_mod.forms.forms.DoorForm.class, null)
            .register(Link.bbs("openable"), OpenableForm.class, null)
            .register(Link.bbs("item"), ItemForm.class, null)
            .register(Link.bbs("anchor"), AnchorForm.class, null)
            .register(Link.bbs("portal"), PortalForm.class, null)
            .register(Link.bbs("mob"), MobForm.class, null)
            .register(Link.bbs("vanilla_particles"), VanillaParticleForm.class, null)
            .register(Link.bbs("trail"), TrailForm.class, null)
            .register(Link.bbs("framebuffer"), FramebufferForm.class, null)
            .register(Link.bbs("structure"), StructureForm.class, null)
            .register(Link.bbs("audio"), AudioForm.class, null)
            .register(qualet.irlite.forms.PointLightForm.FORM_ID, qualet.irlite.forms.PointLightForm.class, null)
            .register(qualet.irlite.forms.SpotlightForm.FORM_ID, qualet.irlite.forms.SpotlightForm.class, null)
            .register(Link.bbs("decal"), DecalForm.class, null)
            .register(Link.bbs("decay"), mchorse.bbs_mod.forms.forms.DecayForm.class, null)
            .register(Link.bbs("height_fog"), HeightFogForm.class, null)
            .register(Link.bbs("post_process_volume"), mchorse.bbs_mod.forms.forms.PostProcessForm.class, null)
            .register(Link.bbs("physics_field"), mchorse.bbs_mod.forms.forms.PhysicsFieldForm.class, null)
            .register(Link.bbs("fake_space"), mchorse.bbs_mod.forms.forms.FakeSpaceForm.class, null)
            .register(Link.bbs("navigation_volume"), mchorse.bbs_mod.forms.forms.NavigationVolumeForm.class, null);

        events.post(new RegisterFormsEvent(forms));
        events.post(new RegisterFormModifiersEvent());

        films = new FilmManager(() -> new File(worldFolder, "bbs/films"));

        factoryCameraClips = new ClipFactory()
            .register(Link.bbs("idle"), IdleClip.class, new ClipFactoryData(Icons.CLIP_IDLE, 0x159e64)
                .withConverter(Link.bbs("dolly"), new IdleToDollyConverter())
                .withConverter(Link.bbs("path"), new IdleToPathConverter())
                .withConverter(Link.bbs("keyframe"), new IdleToKeyframeConverter()))
            .register(Link.bbs("dolly"), DollyClip.class, new ClipFactoryData(Icons.CLIP_DOLLY, 0xffa500)
                .withConverter(Link.bbs("idle"), IdleConverter.CONVERTER)
                .withConverter(Link.bbs("path"), new DollyToPathConverter())
                .withConverter(Link.bbs("keyframe"), new DollyToKeyframeConverter()))
            .register(Link.bbs("path"), PathClip.class, new ClipFactoryData(Icons.CLIP_PATH, 0x6820ad)
                .withConverter(Link.bbs("idle"), IdleConverter.CONVERTER)
                .withConverter(Link.bbs("dolly"), new PathToDollyConverter())
                .withConverter(Link.bbs("keyframe"), new PathToKeyframeConverter()))
            .register(Link.bbs("keyframe"), KeyframeClip.class, new ClipFactoryData(Icons.CLIP_KEYFRAME, 0xde2e9f)
                .withConverter(Link.bbs("idle"), IdleConverter.CONVERTER))
            .register(Link.bbs("pro_camera"), ProCameraClip.class, new ClipFactoryData(Icons.CLIP_PRO_CAMERA, 0xe056fd)
                .withConverter(Link.bbs("idle"), IdleConverter.CONVERTER))
            .register(Link.bbs("translate"), TranslateClip.class, new ClipFactoryData(Icons.CLIP_TRANSLATE, 0x4ba03e))
            .register(Link.bbs("angle"), AngleClip.class, new ClipFactoryData(Icons.CLIP_ANGLE, 0xd77a0a))
            .register(Link.bbs("drag"), DragClip.class, new ClipFactoryData(Icons.CLIP_DRAG, 0x4baff7))
            .register(Link.bbs("shake"), ShakeClip.class, new ClipFactoryData(Icons.CLIP_SHAKE, 0x159e64))
            .register(Link.bbs("math"), MathClip.class, new ClipFactoryData(Icons.CLIP_MATH, 0x6820ad))
            .register(Link.bbs("look"), LookClip.class, new ClipFactoryData(Icons.CLIP_LOOK, 0x197fff))
            .register(Link.bbs("orbit"), OrbitClip.class, new ClipFactoryData(Icons.CLIP_ORBIT, 0xd82253))
            .register(Link.bbs("remapper"), RemapperClip.class, new ClipFactoryData(Icons.TIME, 0x222222))
            .register(Link.bbs("speed"), mchorse.bbs_mod.camera.clips.misc.SpeedClip.class, new ClipFactoryData(Icons.RECAP_SPEED, 0x3fa7d6))
            .register(Link.bbs("stop_motion"), mchorse.bbs_mod.camera.clips.misc.StopMotionClip.class, new ClipFactoryData(Icons.INTERP_STEP, 0xd9822b))
            .register(Link.bbs("audio"), AudioClip.class, new ClipFactoryData(Icons.SOUND, 0xffc825))
            .register(Link.bbs("dialogue"), DialogueClip.class, new ClipFactoryData(Icons.CLIP_CHAT, 0x278e9b))
            .register(Link.bbs("subtitle"), SubtitleClip.class, new ClipFactoryData(Icons.CLIP_SUBTITLE, 0x888899))
            .register(Link.bbs("image"), ImageClip.class, new ClipFactoryData(Icons.PICTURE, 0x2d4fd2))
            .register(Link.bbs("video"), VideoClip.class, new ClipFactoryData(Icons.VIDEO_CAMERA, 0xd21f3c))
            .register(Link.bbs("curve"), CurveClip.class, new ClipFactoryData(Icons.CLIP_CURVE, 0xff1493))
            .register(Link.bbs("tracker"), TrackerClip.class, new ClipFactoryData(Icons.CLIP_TRACKER, 0xffffff))
            .register(Link.bbs("third_person"), mchorse.bbs_mod.camera.clips.modifiers.ThirdPersonClip.class, new ClipFactoryData(Icons.CLIP_THIRD_PERSON, 0x2eb67d))
            .register(Link.bbs("actor_eye"), mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip.class, new ClipFactoryData(Icons.CLIP_ACTOR_EYE, 0x2fa8a0))
            .register(Link.bbs("dolly_zoom"), DollyZoomClip.class, new ClipFactoryData(Icons.CLIP_DOLLY_ZOOM, 0x7d56c9))
            .register(Link.bbs("fov_punch"), FovPunchClip.class, new ClipFactoryData(Icons.CLIP_FOV_PUNCH, 0xe0457b))
            .register(Link.bbs("color_grade"), ColorGradeClip.class, new ClipFactoryData(Icons.CLIP_COLOR_GRADE, 0xe8542a))
            .register(Link.bbs("cinematic_effects"), CinematicEffectsClip.class, new ClipFactoryData(Icons.CLIP_CINEMATIC_EFFECTS, 0xf5a623))
            .register(Link.bbs("vignette"), VignetteClip.class, new ClipFactoryData(Icons.CLIP_VIGNETTE, 0x15213d))
            .register(Link.bbs("letterbox"), LetterboxClip.class, new ClipFactoryData(Icons.CLIP_LETTERBOX, 0x2b2b2e))
            .register(Link.bbs("grain"), GrainClip.class, new ClipFactoryData(Icons.CLIP_GRAIN, 0xb8ad98))
            .register(Link.bbs("eye"), EyeClip.class, new ClipFactoryData(Icons.CLIP_EYE, 0x0f1a3a))
            .register(Link.bbs("motion_blur"), MotionBlurClip.class, new ClipFactoryData(Icons.CLIP_MOTION_BLUR, 0x3a7bd5))
            .register(Link.bbs("lens_distortion"), LensDistortionClip.class, new ClipFactoryData(Icons.CLIP_LENS_DISTORTION, 0x2f8f83))
            .register(Link.bbs("screen_shake"), ScreenShakeClip.class, new ClipFactoryData(Icons.CLIP_SCREEN_SHAKE, 0xc2562f))
            .register(Link.bbs("world_wobble"), WorldWobbleClip.class, new ClipFactoryData(Icons.CLIP_WORLD_WOBBLE, 0x6a4fb5))
            .register(Link.bbs("world_bend"), WorldBendClip.class, new ClipFactoryData(Icons.CLIP_WORLD_WOBBLE, 0x4f7ab5))
            .register(Link.bbs("rain"), RainClip.class, new ClipFactoryData(Icons.DROP, 0x3f7fb8))
            .register(Link.bbs("debris"), DebrisClip.class, new ClipFactoryData(Icons.CLIP_DEBRIS, 0xd9822b))
            .register(Link.bbs("screen_shader_graph"), ScreenShaderGraphClip.class, new ClipFactoryData(Icons.CLIP_SCREEN_SHADER_GRAPH, 0x7a3fb0))
            .register(Link.bbs("compound_fx"), CompoundFxClip.class, new ClipFactoryData(Icons.CLIP_COMPOUND_FX, 0x9b59b6))
            .register(Link.bbs("transform"), mchorse.bbs_mod.camera.clips.fx.TransformFxClip.class, new ClipFactoryData(Icons.CLIP_TRANSFORM, 0x3d7fd0));

        events.post(new RegisterCameraClipsEvent(factoryCameraClips));

        factoryActionClips = new ClipFactory()
            .register(Link.bbs("chat"), ChatActionClip.class, new ClipFactoryData(Icons.CLIP_CHAT, Colors.YELLOW))
            .register(Link.bbs("command"), CommandActionClip.class, new ClipFactoryData(Icons.CLIP_COMMAND, Colors.ACTIVE))
            .register(Link.bbs("place_block"), PlaceBlockActionClip.class, new ClipFactoryData(Icons.BLOCK, Colors.INACTIVE))
            .register(Link.bbs("interact_block"), InteractBlockActionClip.class, new ClipFactoryData(Icons.CLIP_INTERACT_BLOCK, Colors.MAGENTA))
            .register(Link.bbs("break_block"), BreakBlockActionClip.class, new ClipFactoryData(Icons.CLIP_BREAK_BLOCK, Colors.GREEN))
            .register(Link.bbs("use_item"), UseItemActionClip.class, new ClipFactoryData(Icons.CLIP_USE_ITEM, Colors.BLUE))
            .register(Link.bbs("use_block_item"), UseBlockItemActionClip.class, new ClipFactoryData(Icons.CLIP_USE_BLOCK_ITEM, Colors.CYAN))
            .register(Link.bbs("release_use_item"), ReleaseUseItemActionClip.class, new ClipFactoryData(Icons.CLIP_RELEASE_USE_ITEM, 0x9457ff))
            .register(Link.bbs("drop_item"), ItemDropActionClip.class, new ClipFactoryData(Icons.CLIP_DROP_ITEM, Colors.DEEP_PINK))
            .register(Link.bbs("attack"), AttackActionClip.class, new ClipFactoryData(Icons.CLIP_ATTACK, Colors.RED))
            .register(Link.bbs("damage"), DamageActionClip.class, new ClipFactoryData(Icons.CLIP_DAMAGE, Colors.CURSOR))
            .register(Link.bbs("swipe"), SwipeActionClip.class, new ClipFactoryData(Icons.CLIP_SWIPE, Colors.ORANGE));

        events.post(new RegisterActionClipsEvent(factoryActionClips));

        factoryPovActionClips = new ClipFactory()
            .register(Link.bbs("pov_gui"), mchorse.bbs_mod.film.pov.PovGuiClip.class, new ClipFactoryData(Icons.CLIP_POV_GUI, 0x3d8eff))
            .register(Link.bbs("pov_camera_shake"), mchorse.bbs_mod.film.pov.PovShakeClip.class, new ClipFactoryData(Icons.CLIP_POV_CAMERA_SHAKE, 0xc2562f))
            .register(Link.bbs("pov_particle"), mchorse.bbs_mod.film.pov.PovParticleClip.class, new ClipFactoryData(Icons.CLIP_POV_PARTICLE, 0x9b59b6))
            .register(Link.bbs("pov_boss_bar"), mchorse.bbs_mod.film.pov.PovBossBarClip.class, new ClipFactoryData(Icons.CLIP_POV_BOSS_BAR, 0xd63384))
            .register(Link.bbs("pov_status_effects"), mchorse.bbs_mod.film.pov.PovStatusEffectsClip.class, new ClipFactoryData(Icons.CLIP_POV_STATUS_EFFECTS, 0x2fa84f))
            .register(Link.bbs("pov_toast"), mchorse.bbs_mod.film.pov.PovToastClip.class, new ClipFactoryData(Icons.CLIP_POV_TOAST, 0xe0b020))
            .register(Link.bbs("pov_chat"), mchorse.bbs_mod.film.pov.PovChatClip.class, new ClipFactoryData(Icons.CLIP_POV_CHAT, 0xcccccc))
            .register(Link.bbs("pov_title"), mchorse.bbs_mod.film.pov.PovTitleClip.class, new ClipFactoryData(Icons.CLIP_SUBTITLE, 0xe8833a))
            .register(Link.bbs("pov_scoreboard"), mchorse.bbs_mod.film.pov.PovScoreboardClip.class, new ClipFactoryData(Icons.CLIP_CHAT, 0x3aa6a0))
            .register(Link.bbs("pov_screen_effects"), mchorse.bbs_mod.film.pov.PovScreenEffectsClip.class, new ClipFactoryData(Icons.CLIP_POV_SCREEN_EFFECTS, 0x6a4fb5));

        setupConfig(Icons.SETTINGS, "bbs", new File(settingsFolder, "bbs.json"), BBSSettings::register);
        setupConfig(Icons.POSE, "mtr", new File(settingsFolder, "mtr.json"), mchorse.bbs.compat.mtr.MtrConfig::register);

        events.post(new RegisterSettingsEvent());

        ServerNetwork.setup();
        mchorse.bbs_mod.network.TriggerBoxNetwork.setup();

        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) ->
        {
            if (!world.isClient() && hand == net.minecraft.util.Hand.MAIN_HAND)
            {
                mchorse.bbs_mod.blocks.entities.TriggerBoxBlockEntity.onWorldEvent(world, player, hit.getBlockPos(), mchorse.bbs_mod.triggers.FlowNodeTypes.ON_PLAYER_INTERACT);
            }

            return net.minecraft.util.ActionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) ->
        {
            mchorse.bbs_mod.blocks.entities.TriggerBoxBlockEntity.onWorldEvent(world, player, pos, mchorse.bbs_mod.triggers.FlowNodeTypes.ON_BLOCK_BREAK);
        });

        CommandRegistrationCallback.EVENT.register(BBSCommands::register);

        registerEvents();

        FabricDefaultAttributeRegistry.register(ACTOR_ENTITY, ActorEntity.createActorAttributes());

        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "model"), MODEL_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "trigger_box"), TRIGGER_BOX_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_red"), CHROMA_RED_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_green"), CHROMA_GREEN_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_blue"), CHROMA_BLUE_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_cyan"), CHROMA_CYAN_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_magenta"), CHROMA_MAGENTA_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_yellow"), CHROMA_YELLOW_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_black"), CHROMA_BLACK_BLOCK);
        Registry.register(Registries.BLOCK, Ids.of(MOD_ID, "chroma_white"), CHROMA_WHITE_BLOCK);

        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "model"), MODEL_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "trigger_box"), TRIGGER_BOX_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "gun"), GUN_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "structure_wand"), STRUCTURE_WAND_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "navigation_wand"), NAVIGATION_WAND_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "physics_gun"), PHYSICS_GUN_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "gravity_gun"), GRAVITY_GUN_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_red"), CHROMA_RED_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_green"), CHROMA_GREEN_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_blue"), CHROMA_BLUE_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_cyan"), CHROMA_CYAN_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_magenta"), CHROMA_MAGENTA_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_yellow"), CHROMA_YELLOW_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_black"), CHROMA_BLACK_BLOCK_ITEM);
        Registry.register(Registries.ITEM, Ids.of(MOD_ID, "chroma_white"), CHROMA_WHITE_BLOCK_ITEM);

        Registry.register(Registries.ITEM_GROUP, Ids.of(MOD_ID, "main"), ITEM_GROUP);

        events.post(new BBSReadyEvent());
    }

    private void registerEvents()
    {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) ->
        {
            if (entity instanceof ServerPlayerEntity player)
            {
                Morph morph = Morph.getMorph(player);

                ServerNetwork.sendMorphToTracked(player, morph.getForm());
            }
        });

        ServerLifecycleEvents.SERVER_STARTED.register((event) -> worldFolder = event.getSavePath(WorldSavePath.ROOT).toFile());
        //? if >=1.21 {
        /*ServerLifecycleEvents.SERVER_STARTED.register((started) -> registryServer = started);
        ServerLifecycleEvents.SERVER_STOPPED.register((stopped) -> registryServer = null);
        mchorse.bbs_mod.utils.VersionCompat.addLiveLookup(() ->
        {
            net.minecraft.server.MinecraftServer server = registryServer;

            return server != null && server.isOnThread() ? server.getRegistryManager() : null;
        });
        *///?}
        ServerPlayConnectionEvents.JOIN.register((a, b, c) ->
        {
            mchorse.bbs_mod.network.EditSessions.start(a.getPlayer());
            ServerNetwork.sendHandshake(c, b);

            if (mchorse.bbs_mod.network.EditSessions.isShared(c))
            {
                ServerNetwork.sendLocks(a.getPlayer());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
        {
            actions.stopFor(handler.getPlayer());
            ServerNetwork.forgetPlayer(handler.getPlayer().getUuid());
            ChunkFocus.forget(handler.getPlayer().getUuid());
            mchorse.bbs_mod.network.Presence.left(server, handler.getPlayer());
            mchorse.bbs_mod.network.EditSessions.end(handler.getPlayer().getUuid());
            mchorse.bbs_mod.network.FilmSync.hub().releasePlayer(handler.getPlayer().getUuid());
            ServerNetwork.broadcastLocks(server);
        });

        ActionHandler.registerHandlers(actions);

        ServerTickEvents.START_SERVER_TICK.register((server) ->
        {
            actions.tick();
        });

        ServerTickEvents.END_SERVER_TICK.register((server) ->
        {
            for (Runnable runnable : runnables)
            {
                runnable.run();
            }

            runnables.clear();
            ChunkFocus.tick(server);
        });

        ServerLifecycleEvents.SERVER_STOPPED.register((server) ->
        {
            actions.reset();
            ServerNetwork.reset();
            ChunkFocus.reset();
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) ->
        {
            runnables.add(() ->
            {
                if (trackedEntity instanceof ServerPlayerEntity playerTwo)
                {
                    Morph morph = Morph.getMorph(trackedEntity);

                    if (morph != null)
                    {
                        ServerNetwork.sendMorph(player, playerTwo.getId(), morph.getForm());
                    }
                }
            });
        });
    }

    public static Settings setupConfig(Icon icon, String id, File destination, Consumer<SettingsBuilder> registerer)
    {
        SettingsBuilder builder = new SettingsBuilder(icon, id, destination);
        Settings settings = builder.getConfig();

        registerer.accept(builder);

        BBSMod.settings.modules.put(settings.getId(), settings);
        BBSMod.settings.load(settings, settings.file);

        return settings;
    }
}
