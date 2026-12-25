package mchorse.bbs_mod;

import mchorse.bbs_mod.client.WorldRain;
import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.api.client.editor.TrackCategories;
import mchorse.bbs_mod.api.client.events.RegisterTrackCategoriesEvent;

import mchorse.bbs_mod.api.client.events.RegisterFilmToolsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterReplayActionsEvent;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import mchorse.bbs_mod.audio.MinecraftSoundCapture;
import mchorse.bbs_mod.audio.SoundManager;
import mchorse.bbs_mod.blocks.ModelBlock;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.CameraMount;
import mchorse.bbs_mod.camera.clips.fx.ScreenShaderGraphClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerFrame;
import mchorse.bbs_mod.camera.clips.misc.CurveClientClip;
import mchorse.bbs_mod.utils.iris.ShaderCurves;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClientClip;
import mchorse.bbs_mod.fonts.FontManager;
import mchorse.bbs_mod.video.VideoManager;
import mchorse.bbs_mod.camera.WorldFreeCam;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.LivePlayerItemUse;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import mchorse.bbs_mod.client.renderer.ThirdPersonItemUse;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.client.renderer.entity.GunProjectileEntityRenderer;
import mchorse.bbs_mod.client.renderer.item.GunItemRenderer;
import mchorse.bbs_mod.client.renderer.item.ModelBlockItemRenderer;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.client.events.BBSClientReadyEvent;
import mchorse.bbs_mod.api.client.events.RegisterClientSettingsEvent;
import mchorse.bbs_mod.api.client.events.RegisterClipPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterClipRenderersEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormSectionsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFrameOverlaysEvent;
import mchorse.bbs_mod.ui.film.FrameOverlays;
import mchorse.bbs_mod.api.client.events.RegisterImportersEvent;
import mchorse.bbs_mod.api.client.events.RegisterKeybindsEvent;
import mchorse.bbs_mod.api.client.events.RegisterModelLoadersEvent;
import mchorse.bbs_mod.api.client.events.RegisterPreviewOverlaysEvent;
import mchorse.bbs_mod.api.client.events.RegisterTrackStylesEvent;
import mchorse.bbs_mod.film.replays.LodEngine;
import mchorse.bbs_mod.film.replays.tracks.TrackStyle;
import mchorse.bbs_mod.importers.Importers;
import mchorse.bbs_mod.ui.film.clips.renderer.UIClipRenderers;
import mchorse.bbs_mod.api.client.events.RegisterFormEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormRenderersEvent;
import mchorse.bbs_mod.api.client.events.RegisterKeyframeEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterValueWidgetsEvent;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.particles.vanilla.VanillaParticlePreview;
import mchorse.bbs_mod.settings.ui.UIValueMap;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframeFactory;
import mchorse.bbs_mod.api.client.events.RegisterL10nEvent;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.MicrophoneTake;
import mchorse.bbs_mod.film.replays.MultiTakeSession;
import mchorse.bbs_mod.film.replays.UIRadialReplayScreen;
import mchorse.bbs_mod.film.replays.MultiTrackReplaySession;
import net.minecraft.client.gui.screen.Screen;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.structure.BakedStructure;
import mchorse.bbs_mod.forms.structure.StructureSelection;
import mchorse.bbs_mod.forms.structure.StructureWand;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.FramebufferManager;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.items.GunZoom;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.particles.ParticleManager;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.URLError;
import mchorse.bbs_mod.resources.packs.URLRepository;
import mchorse.bbs_mod.resources.packs.URLSourcePack;
import mchorse.bbs_mod.resources.packs.URLTextureErrorCallback;
import mchorse.bbs_mod.selectors.EntitySelectors;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.DashboardWarmup;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.audio.UIMicrophoneOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.ui.utils.keys.KeybindSettings;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.VideoRecorder;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.util.Identifier;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import mchorse.bbs_mod.cubic.jem.VanillaRigs;
import mchorse.bbs_mod.utils.resources.CemSourcePack;
import mchorse.bbs_mod.utils.resources.MinecraftSourcePack;
import mchorse.bbs_mod.utils.resources.PlayerSkinSourcePack;
import mchorse.bbs_mod.utils.resources.PlayerSkins;
import mchorse.bbs_mod.film.EmoteSession;
import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.InvalidateRenderStateCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.impl.client.rendering.BlockEntityRendererRegistryImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.Collections;
import java.util.List;

public class BBSModClient implements ClientModInitializer
{
    private static TextureManager textures;
    private static FramebufferManager framebuffers;
    private static SoundManager sounds;
    private static VideoManager videos;
    private static FontManager fonts;
    private static L10n l10n;

    private static ModelManager models;
    private static FormCategories formCategories;
    private static ScreenshotRecorder screenshotRecorder;
    private static VideoRecorder videoRecorder;
    private static final MinecraftSoundCapture minecraftSoundCapture = new MinecraftSoundCapture();
    private static EntitySelectors selectors;

    private static ParticleManager particles;

    private static KeyBinding keyDashboard;
    private static KeyBinding keyFreeCam;
    private static KeyBinding keyItemEditor;
    private static KeyBinding keyPlayFilm;
    private static KeyBinding keyPauseFilm;
    private static KeyBinding keyRecordReplay;
    private static KeyBinding keyRecapRecord;
    private static KeyBinding keyRecapMarker;
    private static KeyBinding keyRecapInstant;
    private static KeyBinding keyReplayNextTrack;
    private static KeyBinding keyReplayPrevTrack;
    private static KeyBinding keyReplayRadial;
    private static KeyBinding keyOpenReplays;
    private static KeyBinding keyOpenMorphing;
    private static KeyBinding keyNavPreview;
    private static KeyBinding keyDemorph;
    private static KeyBinding keyTeleport;
    private static KeyBinding keyZoom;

    private static UIDashboard dashboard;

    private static CameraController cameraController = new CameraController();
    private static ModelBlockItemRenderer modelBlockItemRenderer = new ModelBlockItemRenderer();
    private static GunItemRenderer gunItemRenderer = new GunItemRenderer();
    private static Films films;
    private static GunZoom gunZoom;


    private static float originalFramebufferScale;
    private static boolean customGUIScale;

    private static CemSourcePack cemSourcePack;

    private static MinecraftSourcePack minecraftSourcePack;

    public static CemSourcePack getCemSourcePack()
    {
        return cemSourcePack;
    }

    private static void reloadFromResourcePacks()
    {
        VanillaParticlePreview.clearCache();

        if (cemSourcePack == null)
        {
            return;
        }

        minecraftSourcePack.setupPaths();
        cemSourcePack.reindex();
        VanillaRigs.clear();

        getModels().forgetFolder(CemSourcePack.NAME + "/");
        getFormCategories().setup();
    }

    public static TextureManager getTextures()
    {
        return textures;
    }

    public static FramebufferManager getFramebuffers()
    {
        return framebuffers;
    }

    public static SoundManager getSounds()
    {
        return sounds;
    }

    public static VideoManager getVideos()
    {
        return videos;
    }

    public static FontManager getFonts()
    {
        return fonts;
    }

    public static L10n getL10n()
    {
        return l10n;
    }

    public static ModelManager getModels()
    {
        return models;
    }

    public static FormCategories getFormCategories()
    {
        return formCategories;
    }

    public static ScreenshotRecorder getScreenshotRecorder()
    {
        return screenshotRecorder;
    }

    public static VideoRecorder getVideoRecorder()
    {
        return videoRecorder;
    }

    public static MinecraftSoundCapture getMinecraftSoundCapture()
    {
        return minecraftSoundCapture;
    }

    public static EntitySelectors getSelectors()
    {
        return selectors;
    }

    public static ParticleManager getParticles()
    {
        return particles;
    }

    public static CameraController getCameraController()
    {
        return cameraController;
    }

    public static Films getFilms()
    {
        return films;
    }

    public static GunZoom getGunZoom()
    {
        return gunZoom;
    }

    public static KeyBinding getKeyZoom()
    {
        return keyZoom;
    }

    public static KeyBinding getKeyRecapRecord()
    {
        return keyRecapRecord;
    }

    public static KeyBinding getKeyRecapMarker()
    {
        return keyRecapMarker;
    }

    public static KeyBinding getKeyRecapInstant()
    {
        return keyRecapInstant;
    }

    public static UIDashboard getDashboardIfCreated()
    {
        if (dashboard != null)
        {
            dashboard.finishBuilding();
        }

        return dashboard;
    }

    public static UIDashboard getDashboard()
    {
        UIDashboard dashboard = getUnfinishedDashboard();

        dashboard.finishBuilding();

        return dashboard;
    }

    public static UIDashboard getUnfinishedDashboard()
    {
        if (dashboard == null)
        {
            dashboard = new UIDashboard();
        }

        return dashboard;
    }

    public static void setCustomGUIScale(boolean enabled)
    {
        customGUIScale = enabled;
    }

    public static float getCustomGUIScale()
    {
        return customGUIScale ? BBSSettings.userIntefaceScale.get() : 0F;
    }

    public static float getGUIScale()
    {
        return (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    public static float getOriginalFramebufferScale()
    {
        return Math.max(originalFramebufferScale, 1);
    }

    public static ModelProperties getItemStackProperties(ItemStack stack)
    {
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);

        if (item != null)
        {
            return item.entity.getProperties();
        }

        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (gunItem != null)
        {
            return gunItem.properties;
        }

        return null;
    }

    public static void onEndKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo info)
    {
        if (action != GLFW.GLFW_PRESS)
        {
            return;
        }

        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player == null || MinecraftClient.getInstance().currentScreen != null)
        {
            return;
        }

        Morph morph = Morph.getMorph(player);

        if (morph != null && morph.getForm() != null && morph.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MORPH);
            form.playState(state);
        }))
            return;

        ModelProperties main = getItemStackProperties(player.getStackInHand(Hand.MAIN_HAND));
        ModelProperties offhand = getItemStackProperties(player.getStackInHand(Hand.OFF_HAND));

        if (main != null && main.getForm() != null && main.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM);
            form.playState(state);
        }))
            return;

        if (offhand != null && offhand.getForm() != null && offhand.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_OFF_HAND_ITEM);
            form.playState(state);
        }))
            return;

        for (Form form : BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).getForms())
        {
            if (form.hotkey.get() == key)
            {
                ClientNetwork.sendPlayerForm(form);

                return;
            }
        }

        for (UserFormCategory category : BBSModClient.getFormCategories().getUserForms().categories)
        {
            for (Form form : category.getForms())
            {
                if (form.hotkey.get() == key)
                {
                    ClientNetwork.sendPlayerForm(form);

                    return;
                }
            }
        }
    }

    @Override
    public void onInitializeClient()
    {
        mchorse.bbs_mod.film.world.WorldTimeline.setChangeBridge(new mchorse.bbs_mod.film.WorldChangePlayer());

        mchorse.bbs_mod.film.replays.ReplayPov.modelSupport = (id) ->
        {
            mchorse.bbs_mod.cubic.ModelInstance instance = getModels() == null ? null : getModels().getModel(id);

            return instance != null && instance.hasFirstPersonArms();
        };

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener()
        {
            @Override
            public Identifier getFabricId()
            {
                return Ids.of(BBSMod.MOD_ID, "resource_pack_models");
            }

            @Override
            public void reload(ResourceManager manager)
            {
                reloadFromResourcePacks();
            }
        });

        FabricLoader.getInstance()
            .getEntrypointContainers("bbs-client-addon", BBSAddonMod.class)
            .forEach((container) ->
            {
                BBSMod.events.register(container.getEntrypoint());
            });
        BBSMod.events.register(new qualet.irlite.client.IrlightsClientAddon());
        new qualet.irlite.client.IrliteClient().onInitializeClient();

        if (mchorse.bbs_mod.physics.BBSPhysics.integrated())
        {
            BBSMod.events.register(new mchorse.bbs_mod.physics.client.BBSPhysicsClientAddon());
        }

        AssetProvider provider = BBSMod.getProvider();

        textures = new TextureManager(provider);
        framebuffers = new FramebufferManager();
        sounds = new SoundManager(provider);
        videos = new VideoManager();
        fonts = new FontManager();
        l10n = new L10n();
        l10n.register((lang) -> Collections.singletonList(Link.assets("strings/" + lang + ".json")));

        BBSMod.events.post(new RegisterL10nEvent(l10n));

        l10n.reload();

        File parentFile = BBSMod.getSettingsFolder().getParentFile();

        particles = new ParticleManager(() -> new File(BBSMod.getAssetsFolder(), "particles"));

        BBSMod.events.post(new RegisterModelLoadersEvent());
        BBSMod.events.post(new RegisterFormSectionsEvent());

        models = new ModelManager(provider);
        formCategories = new FormCategories();
        screenshotRecorder = new ScreenshotRecorder(new File(parentFile, "screenshots"));
        videoRecorder = new VideoRecorder();
        selectors = new EntitySelectors();
        selectors.read();
        films = new Films();
        LodEngine.register();

        BBSResources.init();

        ModelBlock.editingCheck = () ->
        {
            if (UIScreen.getCurrentMenu() instanceof UIDashboard)
            {
                return true;
            }

            MinecraftClient mc = MinecraftClient.getInstance();

            return mc.player != null && mc.player.getMainHandStack().isOf(BBSMod.MODEL_BLOCK_ITEM);
        };

        URLRepository repository = new URLRepository(new File(parentFile, "url_cache"));

        provider.register(new URLSourcePack("http", repository));
        provider.register(new URLSourcePack("https", repository));

        PlayerSkins.init(new File(parentFile, "skin_cache"));

        provider.register(new PlayerSkinSourcePack());

        BBSMod.events.post(new RegisterTrackCategoriesEvent());
        TrackCategories.finishRegistration();

        KeybindSettings.registerClasses();

        BBSMod.events.post(new RegisterKeybindsEvent());

        BBSMod.setupConfig(Icons.KEY_CAP, "keybinds", new File(BBSMod.getSettingsFolder(), "keybinds.json"), KeybindSettings::register);

        BBSMod.events.post(new RegisterClientSettingsEvent());

        BBSSettings.language.postCallback((v, f) -> reloadLanguage(getLanguageKey()));
        BBSSettings.userIntefaceScale.postCallback((v, f) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (mc.currentScreen instanceof UIScreen)
            {
                mc.onResolutionChanged();
            }
        });
        BBSSettings.responsiveScale.postCallback((v, f) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (mc.currentScreen instanceof UIScreen)
            {
                mc.onResolutionChanged();
            }
        });
        BBSSettings.editorSeconds.postCallback((v, f) ->
        {
            if (dashboard != null && dashboard.getPanels().panel instanceof UIFilmPanel panel)
            {
                panel.fillData();
            }
        });

        BBSSettings.taskbarSide.postCallback((v, f) ->
        {
            if (dashboard != null)
            {
                dashboard.getPanels().setSide(UIDashboardPanels.getSettingsSide());
            }
        });

        BBSSettings.taskbarSide.modes(UIDashboardPanels.getSideLabels());

        BBSSettings.hubBackdrop.modes(
            UIKeys.HUB_BACKDROP_SPOTLIGHTS,
            UIKeys.HUB_BACKDROP_AURORA,
            UIKeys.HUB_BACKDROP_HORIZON
        );

        BBSSettings.keystrokeMode.modes(
            UIKeys.ENGINE_KEYSTROKES_POSITION_AUTO,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_LEFT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_LEFT
        );

        BBSSettings.rotate3dSphereMode.modes(
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_TRACKBALL,
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_ARCBALL
        );

        BBSSettings.translateHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_SCREEN,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        BBSSettings.scaleHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_ALL,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        BBSSettings.rotateHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_VIEW,
                UIKeys.TRANSFORMS_TARGET_SPHERE,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, 0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        UIKeys.C_KEYBIND_CATGORIES.load(KeyCombo.getCategoryKeys());
        UIKeys.C_KEYBIND_CATGORIES_TOOLTIP.load(KeyCombo.getCategoryKeys());

        BBSMod.getFactoryCameraClips()
            .register(Link.bbs("audio"), AudioClientClip.class, new ClipFactoryData(Icons.SOUND, 0xffc825))
            .register(Link.bbs("video"), VideoClientClip.class, new ClipFactoryData(Icons.VIDEO_CAMERA, 0xd21f3c))
            .register(Link.bbs("tracker"), TrackerClientClip.class, new ClipFactoryData(Icons.CLIP_TRACKER, 0x4cedfc))
            .register(Link.bbs("third_person"), mchorse.bbs_mod.camera.clips.misc.ThirdPersonClientClip.class, new ClipFactoryData(Icons.CLIP_THIRD_PERSON, 0x2eb67d))
            .register(Link.bbs("actor_eye"), mchorse.bbs_mod.camera.clips.misc.ActorEyeClientClip.class, new ClipFactoryData(Icons.CLIP_ACTOR_EYE, 0x2fa8a0))
            .register(Link.bbs("curve"), CurveClientClip.class, new ClipFactoryData(Icons.CLIP_CURVE, 0xff1493));

        ScreenShaderGraphClip.optionConsumer = ShaderCurves::setValue;
        CameraMount.source = TrackerFrame::mount;

        FormUtilsClient.setup();
        BBSMod.events.post(new RegisterFormRenderersEvent());

        UIFormEditor.setup();
        BBSMod.events.post(new RegisterFormEditorsEvent());
        BBSMod.events.post(new RegisterFormPanelsEvent());
        BBSMod.events.post(new RegisterReplayActionsEvent());

        UIClip.setup();
        BBSMod.events.post(new RegisterClipPanelsEvent());

        UIKeyframeFactory.setup();
        BBSMod.events.post(new RegisterKeyframeEditorsEvent());

        UIValueMap.setup();
        BBSMod.events.post(new RegisterValueWidgetsEvent());

        UIClipRenderers.setup();
        BBSMod.events.post(new RegisterClipRenderersEvent());

        TrackStyle.setup();
        BBSMod.events.post(new RegisterTrackStylesEvent());

        Importers.setup();
        BBSMod.events.post(new RegisterImportersEvent());

        FrameOverlays.setup();
        BBSMod.events.post(new RegisterFrameOverlaysEvent());

        BBSMod.events.post(new RegisterPreviewOverlaysEvent());
        BBSMod.events.post(new RegisterFilmToolsEvent());


        keyDashboard = this.createKey("dashboard", GLFW.GLFW_KEY_RIGHT_SHIFT);
        keyFreeCam = this.createKey("free_cam", GLFW.GLFW_KEY_F7);
        keyItemEditor = this.createKey("item_editor", GLFW.GLFW_KEY_HOME);
        keyPlayFilm = this.createKey("play_film", GLFW.GLFW_KEY_RIGHT_CONTROL);
        keyPauseFilm = this.createKey("pause_film", GLFW.GLFW_KEY_BACKSLASH);
        keyRecordReplay = this.createKey("record_replay", GLFW.GLFW_KEY_RIGHT_ALT);
        keyReplayNextTrack = this.createKey("replay_next_track", GLFW.GLFW_KEY_RIGHT);
        keyReplayPrevTrack = this.createKey("replay_prev_track", GLFW.GLFW_KEY_LEFT);
        keyReplayRadial = this.createKey("replay_radial", GLFW.GLFW_KEY_R);
        keyOpenReplays = this.createKey("open_replays", GLFW.GLFW_KEY_0);
        keyRecapRecord = this.createKey("recap_record", GLFW.GLFW_KEY_F6);
        keyRecapMarker = this.createKey("recap_marker", GLFW.GLFW_KEY_F8);
        keyRecapInstant = this.createKey("recap_instant", GLFW.GLFW_KEY_F10);
        keyOpenMorphing = this.createKey("open_morphing", GLFW.GLFW_KEY_B);
        keyNavPreview = this.createKey("navmesh_preview", GLFW.GLFW_KEY_P);
        keyDemorph = this.createKey("demorph", GLFW.GLFW_KEY_PERIOD);
        keyTeleport = this.createKey("teleport", GLFW.GLFW_KEY_Y);
        VehicleRide.doorKey = this.createKey("vehicle_door", GLFW.GLFW_KEY_G);
        VehicleRide.init();
        SeatSession.key = this.createKey("rest", GLFW.GLFW_KEY_V);
        SeatSession.init();
        ClimbSession.init();
        EmoteSession.init();
        mchorse.bbs_mod.film.ActorSounds.init();
        keyZoom = this.createKeyMouse("zoom", 2);

        StructureWand.register();
        mchorse.bbs_mod.nav.NavigationWandController.register();
        mchorse.bbs_mod.physics.InWorldPhysicsTool.register();
        mchorse.bbs_mod.film.OpenableAnimator.register();
        mchorse.bbs_mod.film.OpenableAuto.register();
        mchorse.bbs_mod.film.LocomotionSmoother.register();
        mchorse.bbs_mod.nav.ModelBlockAi.register();

        if (mchorse.bbs_mod.physics.BBSPhysics.integrated())
        {
            new mchorse.bbs_mod.physics.client.BBSPhysicsClient().onInitializeClient();
        }

        WorldRenderEvents.START.register((context) ->
        {
            mchorse.bbs_mod.utils.InverseViewRotation.setOverride(null);
            mchorse.bbs_mod.graphics.lights.LightManager.beginFrame();
        });

        WorldRenderEvents.AFTER_SETUP.register(mchorse.bbs_mod.forms.renderers.FakeSpaceFormRenderer::renderWorld);

        WorldRenderEvents.BEFORE_ENTITIES.register((context) -> BBSRendering.beginEntityPass());

        WorldRenderEvents.AFTER_ENTITIES.register((context) ->
        {
            StructureWand.renderWorld(context);
            mchorse.bbs_mod.nav.NavigationWandRenderer.renderWorld(context);
            mchorse.bbs_mod.physics.InWorldPhysicsTool.renderWorld(context);

            if (!BBSRendering.isIrisShadersEnabled())
            {
                BBSRendering.renderCoolStuff(context);
            }

            BBSRendering.endEntityPass();

            if (BBSRendering.isChromaSky())
            {
                float d = BBSSettings.chromaSkyBillboard.get();

                if (d > 0)
                {
                    MatrixStack stack = context.matrixStack();
                    Integer fromCurve = BBSRendering.getChromaSkyColorArgb();
                    Color color = Colors.COLOR.set(BBSRendering.getChromaArgb());

                    stack.push();

                    MatrixStack.Entry peek = stack.peek();

                    peek.getPositionMatrix().identity();
                    peek.getNormalMatrix().identity();
                    stack.translate(0F, 0F, -d);

                    RenderSystem.enableDepthTest();
                    BufferBuilder builder;

                    builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

                    float fov = MinecraftClient.getInstance().options.getFov().getValue();
                    float dd = d * (float) Math.pow(fov / 40F, 2F);

                    Draw.fillQuad(builder, stack,
                        -dd, -dd, 0,
                        dd, -dd, 0,
                        dd, dd, 0,
                        -dd, dd, 0,
                        color.r, color.g, color.b, 1F
                    );

                    RenderSystem.setShader(GameRenderer::getPositionColorProgram);

                    Bufs.draw(builder);
                    RenderSystem.disableDepthTest();

                    stack.pop();
                }
            }
        });

        ItemUsePose.setSource(ThirdPersonItemUse::get);

        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hit) -> mchorse.bbs_mod.film.eye.PovBlockOutline.allowVanilla());
        WorldRenderEvents.AFTER_TRANSLUCENT.register(mchorse.bbs_mod.film.eye.PovBlockOutline::render);

        WorldRenderEvents.LAST.register((context) ->
        {
            FormPortals.flush();

            mchorse.bbs_mod.recap.RecapOverlays.composite();

            mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer.captureView(context.projectionMatrix(), mchorse.bbs_mod.utils.WorldViewCompat.view(context));
            BBSRendering.captureWobbleDepth();

            if (!BBSRendering.isIrisShadersEnabled())
            {
                WorldRain.renderWetness(BBSRendering.findOverlay(FxOverlay.RAIN));
            }

            mchorse.bbs_mod.forms.renderers.AudioFormRenderer.flushRipples();

            if (videoRecorder.isRecording() && BBSRendering.canRender)
            {
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(true);
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glDepthMask(true);
            }
        });

        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
        {
            if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen && client.currentScreen == screen && BBSSettings.recapPauseBar.get()
                && !net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).isEmpty())
            {
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(new mchorse.bbs_mod.recap.RecapPauseBar(width, height));
            }
        });

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_LOAD.register(mchorse.bbs_mod.recap.RecapWorldOverlay::onChunkLoad);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_UNLOAD.register(mchorse.bbs_mod.recap.RecapWorldOverlay::onChunkUnload);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
        {
            mchorse.bbs_mod.recap.RecapScene.reset();
            mchorse.bbs_mod.recap.RecapRecorder.onJoin();
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
        {
            client.execute(() ->
            {
                mchorse.bbs_mod.recap.RecapScene.reset();
                mchorse.bbs_mod.recap.RecapRecorder.onLeave();
            });
            dashboard = null;
            DashboardWarmup.reset();
            client.execute(() -> videos.delete());

            StructureSelection.clear();

            minecraftSoundCapture.end();

            mchorse.bbs_mod.forms.renderers.AudioFormRenderer.stopAll();
            if (sounds != null)
            {
                sounds.deleteSounds();
            }

            MicrophoneTake.cancelAll();
            films = new Films();

            ClientNetwork.resetHandshake();
            films.reset();
            WorldFreeCam.reset();
            cameraController.reset();
        });

        ClientTickEvents.START_CLIENT_TICK.register((client) ->
        {
            LivePlayerItemUse.endFrame();
            ClientNetwork.tickHello();

            videos.update();
            sounds.update();
            fonts.update();

            BBSRendering.startTick();

            getFormCategories().getUserForms().flush();
        });

        ClientTickEvents.END_WORLD_TICK.register((client) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (!mc.isPaused())
            {
                films.updateEndWorld();
            }

            BBSResources.tick();
        });

        ClientTickEvents.END_CLIENT_TICK.register((client) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            mchorse.bbs_mod.camera.clips.misc.ThirdPersonFade.tick();

            if (mc.currentScreen instanceof UIScreen screen)
            {
                screen.update();
            }

            cameraController.update();
            FormPortals.tick(mc);

            if (!mc.isPaused())
            {
                VehicleRide.tick(mc);
                SeatSession.tick(mc);
                ClimbSession.tick(mc);
                EmoteSession.tick(mc);
                films.update();
                modelBlockItemRenderer.update();
                gunItemRenderer.update();
            }

            if (!mc.isPaused() || mc.currentScreen instanceof UIScreen)
            {
                textures.update();
            }

            DashboardWarmup.tick(mc);

            while (keyDashboard.wasPressed()) UIScreen.open(getDashboard());
            while (keyFreeCam.wasPressed()) WorldFreeCam.toggle();
            while (keyItemEditor.wasPressed()) this.keyOpenModelBlockEditor(mc);
            while (keyPlayFilm.wasPressed()) this.keyPlayFilm();
            while (keyPauseFilm.wasPressed()) this.keyPauseFilm();
            while (keyRecordReplay.wasPressed()) this.keyRecordReplay();
            while (keyReplayNextTrack.wasPressed())
            {
                if (MultiTrackReplaySession.isActive())
                {
                    MultiTrackReplaySession.nextTrack();
                }
                else
                {
                    MultiTakeSession.step(1);
                }
            }
            while (keyReplayPrevTrack.wasPressed())
            {
                if (MultiTrackReplaySession.isActive())
                {
                    MultiTrackReplaySession.previousTrack();
                }
                else
                {
                    MultiTakeSession.step(-1);
                }
            }
            while (keyReplayRadial.wasPressed()) this.keyReplayRadial(mc);
            while (keyNavPreview.wasPressed()) mchorse.bbs_mod.nav.NavPreview.toggle();
            while (keyOpenReplays.wasPressed()) this.keyOpenReplays();
            while (keyRecapRecord.wasPressed()) mchorse.bbs_mod.recap.RecapRecorder.toggleWithMessage();
            while (keyRecapMarker.wasPressed()) mchorse.bbs_mod.recap.RecapRecorder.markerWithMessage();
            while (keyRecapInstant.wasPressed()) mchorse.bbs_mod.recap.RecapRecorder.saveInstantWithMessage();

            mchorse.bbs_mod.recap.RecapWorldOverlay.tick(mc);
            mchorse.bbs_mod.recap.RecapRecorder.tick(mc);
            mchorse.bbs_mod.recap.RecapWorlds.tick(mc);
            while (keyOpenMorphing.wasPressed())
            {
                UIDashboard dashboard = getDashboard();

                UIScreen.open(dashboard);
                dashboard.setPanel(dashboard.getPanel(UIMorphingPanel.class));
            }
            while (keyDemorph.wasPressed()) ClientNetwork.sendPlayerForm(null);
            while (keyTeleport.wasPressed()) this.keyTeleport();

            if (mc.player != null)
            {
                boolean zoom = keyZoom.isPressed();
                ItemStack stack = mc.player.getMainHandStack();

                if (gunZoom == null && zoom && stack.getItem() == BBSMod.GUN_ITEM)
                {
                    GunProperties properties = GunProperties.get(stack);

                    ClientNetwork.sendZoom(true);
                    gunZoom = new GunZoom(properties.fovTarget, properties.fovInterp, properties.fovDuration);
                }
            }
        });

        InvalidateRenderStateCallback.EVENT.register(BakedStructure::invalidateAll);

        mchorse.bbs_mod.dev.DevTelemetryHud.init();
        mchorse.bbs_mod.dev.DevTools.init();
        mchorse.bbs_mod.dev.DevConflictWarning.register();

        HudRenderCallback.EVENT.register((drawContext, tickCounter) ->
        {
            //? if >=1.21
            /*float tickDelta = tickCounter.getTickDelta(true);*/
            //? if <1.21
            float tickDelta = tickCounter;

            BBSRendering.renderHud(drawContext, tickDelta);

            if (gunZoom != null)
            {
                gunZoom.update(keyZoom.isPressed(), MinecraftClient.getInstance()./*$ gfd*/getLastFrameDuration()/**/);

                if (gunZoom.canBeRemoved())
                {
                    ClientNetwork.sendZoom(false);
                    gunZoom = null;
                }
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register((e) -> BBSResources.stopWatchdog());
        ClientLifecycleEvents.CLIENT_STOPPING.register((e) -> mchorse.bbs_mod.cinebar.CineBridgeServer.stop());

        ClientLifecycleEvents.CLIENT_STOPPING.register((e) ->
        {
            try
            {
                mchorse.bbs_mod.recap.RecapRecorder.onClientStopping();
            }
            catch (Throwable error)
            {
                BBSMod.LOGGER.error("The running recap could not be kept on closing", error);
            }

            mchorse.bbs_mod.recap.RecapWriter.shutdown();
        });
        //? if >=1.21 {
        /*mchorse.bbs_mod.utils.VersionCompat.addLiveLookup(() ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            return mc != null && mc.isOnThread() && mc.world != null ? mc.world.getRegistryManager() : null;
        });
        *///?}

        ClientLifecycleEvents.CLIENT_STARTED.register((e) ->
        {
            BBSRendering.setupFramebuffer();
            mchorse.bbs_mod.cinebar.CineBridgeServer.start();

            minecraftSourcePack = new MinecraftSourcePack();

            provider.register(minecraftSourcePack);

            cemSourcePack = new CemSourcePack();

            provider.register(cemSourcePack);

            Window window = MinecraftClient.getInstance().getWindow();

            originalFramebufferScale = window.getFramebufferWidth() / window.getWidth();
        });

        URLTextureErrorCallback.EVENT.register((url, error) ->
        {
            UIBaseMenu menu = UIScreen.getCurrentMenu();

            if (menu != null)
            {
                url = url.substring(0, MathUtils.clamp(url.length(), 0, 40));

                if (error == URLError.FFMPEG)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_FFMPEG.format(url));
                }
                else if (error == URLError.HTTP_ERROR)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_HTTP.format(url));
                }
            }
        });

        BBSRendering.setup();

        ClientNetwork.setup();

        EntityRendererRegistry.register(BBSMod.ACTOR_ENTITY, ActorEntityRenderer::new);
        EntityRendererRegistry.register(BBSMod.GUN_PROJECTILE_ENTITY, GunProjectileEntityRenderer::new);

        BlockEntityRendererRegistryImpl.register(BBSMod.MODEL_BLOCK_ENTITY, ModelBlockEntityRenderer::new);
        mchorse.bbs_mod.client.TriggerBoxClient.setup();

        BuiltinItemRendererRegistry.INSTANCE.register(BBSMod.MODEL_BLOCK_ITEM, modelBlockItemRenderer);
        BuiltinItemRendererRegistry.INSTANCE.register(BBSMod.GUN_ITEM, gunItemRenderer);

        BBSMod.getAudioFolder().mkdirs();
        BBSMod.getAssetsPath("textures").mkdirs();

        for (String path : List.of("alex", "alex_simple", "steve", "steve_simple"))
        {
            BBSMod.getAssetsPath("models/emoticons/" + path + "/").mkdirs();
        }

        for (String path : List.of("alex", "alex_bends", "eyes", "eyes_1px", "steve", "steve_bends"))
        {
            BBSMod.getAssetsPath("models/player/" + path + "/").mkdirs();
        }

        BBSMod.events.post(new BBSClientReadyEvent());
    }

    private KeyBinding createKey(String id, int key)
    {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key." + BBSMod.MOD_ID + "." + id,
            InputUtil.Type.KEYSYM,
            key,
            "category." + BBSMod.MOD_ID + ".main"
        ));
    }

    private KeyBinding createKeyMouse(String id, int button)
    {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key." + BBSMod.MOD_ID + "." + id,
            InputUtil.Type.MOUSE,
            button,
            "category." + BBSMod.MOD_ID + ".main"
        ));
    }

    private void keyOpenModelBlockEditor(MinecraftClient mc)
    {
        ItemStack stack = mc.player.getEquippedStack(EquipmentSlot.MAINHAND);
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);
        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (item != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(item.entity.getProperties()));
        }
        else if (gunItem != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(gunItem.properties));
        }
    }

    private void keyPlayFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        if (getFilms().getRecorder() != null || MultiTrackReplaySession.isActive())
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel != null && panel.isRecording())
        {
            return;
        }

        if (panel != null && panel.getData() != null)
        {
            Films.playFilm(panel.getData().getId(), false);
        }
    }


    private void keyPauseFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.pauseFilm(panel.getData().getId());
        }
    }

    private void keyRecordReplay()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null && panel.getData() != null)
        {
            Recorder recorder = getFilms().getRecorder();

            if (recorder != null)
            {
                recorder = BBSModClient.getFilms().stopRecording();

                panel.stopPlayback();
                if (panel.getData() != null)
                {
                    Films.stopFilm(panel.getData().getId());
                }

                if (recorder == null || recorder.hasNotStarted() || panel.getData() == null)
                {
                    return;
                }

                panel.applyRecordedKeyframes(recorder, panel.getData());
            }
            else
            {
                Film film = panel.getData();
                int index = film.replays.getList().indexOf(panel.replayEditor.getReplay());

                if (Screen.hasShiftDown())
                {
                    UIMicrophoneOverlayPanel.askInWorld((microphone) ->
                    {
                        MultiTrackReplaySession.start(film, 0);
                        getFilms().attachMicrophone(microphone);
                    });
                }
                else if (index >= 0)
                {
                    UIMicrophoneOverlayPanel.askInWorld((microphone) ->
                    {
                        getFilms().startRecording(film, index, 0);
                        getFilms().attachMicrophone(microphone);
                    });
                }
            }
        }
    }

    private void keyReplayRadial(MinecraftClient mc)
    {
        if (mc.currentScreen != null || getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);

        if (panel == null || panel.getData() == null || panel.getData().replays.getList().size() < 2 || MultiTrackReplaySession.isActive())
        {
            return;
        }

        mc.setScreen(new UIRadialReplayScreen(panel.getData(), keyReplayRadial, MultiTakeSession.currentIndex(panel, panel.getData(), getFilms().getRecorder())));
    }

    private void keyOpenReplays()
    {
        UIDashboard dashboard = getDashboard();

        UIScreen.open(dashboard);

        if (dashboard.getPanels().panel instanceof UIFilmPanel panel && panel.getData() != null)
        {
            panel.showPanel(panel.replayEditor);
        }
        else
        {
            dashboard.setPanel(dashboard.getPanel(UIFilmPanel.class));
        }
    }

    private void keyTeleport()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null)
        {
            panel.replayEditor.teleport();
        }
    }

    public static String getLanguageKey()
    {
        return getLanguageKey(BBSSettings.language.get());
    }

    public static String getLanguageKey(String key)
    {
        if (key.isEmpty())
        {
            key = MinecraftClient.getInstance().options.language;
        }

        return key;
    }

    public static void reloadLanguage(String language)
    {
        l10n.reload(language, BBSMod.getProvider());
    }
}
