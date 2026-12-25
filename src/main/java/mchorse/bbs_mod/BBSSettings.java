package mchorse.bbs_mod;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueLinkList;
import mchorse.bbs_mod.settings.values.core.ValueRecentData;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.ui.ValueColors;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.settings.values.ui.ValueIKDebug;
import mchorse.bbs_mod.settings.values.ui.ValueKeyframeStyle;
import mchorse.bbs_mod.settings.values.ui.ValueLanguage;
import mchorse.bbs_mod.settings.values.ui.ValueMotionPath;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.settings.values.ui.ValuePhysicsDebug;
import mchorse.bbs_mod.settings.values.ui.ValueOrder;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;
import mchorse.bbs_mod.settings.values.ui.ValueTrackStyles;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.colors.Oklab;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.KeyframeStyle;

public class BBSSettings {

	public static final String DEFAULT_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -vf %FILTERS% -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p %NAME%.mp4";
	public static final String DEFAULT_AUDIO_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -i %AUDIO_TRACK% -vf %FILTERS% -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p -c:a aac -b:a 128k -shortest %NAME%.mp4";
	public static final String DEFAULT_MUX_FFMPEG_ARGUMENTS = "-y -i %VIDEO% -i %AUDIO_TRACK% -map 0:v:0 -map 1:a:0 -c:v copy -c:a aac -b:a 192k -shortest %NAME%.mp4";

	public static ValueColors favoriteColors;
	public static ValueColors recentColors;
	public static ValueStringKeys disabledSheets;
	public static ValueTrackStyles trackStyles;
	public static ValueStringKeys disabledMorphFormCategories;
	public static ValueInt listSortMode;
	public static ValueInt detailsTabStyle;
	public static ValueInt timelineTabStyle;
	public static ValueBoolean cineBarBridge;
	public static ValueFloat detailsSplit;
	public static ValueBoolean detailsBoneNames;
	public static ValueBoolean settingsSidebarAlphabetical;
	public static ValueLanguage language;
	public static ValueInt primaryColor;
	public static ValueInt stencilHighlightColor;
	public static ValueBoolean enableTrackpadIncrements;
	public static ValueBoolean enableTrackpadScrolling;
	public static ValueFloat userIntefaceScale;
	public static ValueBoolean responsiveScale;
	public static ValueBoolean popupAnimations;
	public static ValueInt popupAnimationDuration;
	public static ValueInt popupAnimationCurve;
	public static ValueInt popupAnimationDirection;
	public static ValueBoolean pixelArtSmoothing;
	public static ValueInt taskbarSide;
	public static ValueFloat fov;
	public static ValueBoolean colorPickerHsvTab;
	public static ValueBoolean forceQwerty;
	public static ValueBoolean freezeModels;
	public static ValueBoolean listModelPreview;
	public static ValueBoolean morphingFocusSearch;
	public static ValueInt formCellSize;
	public static ValueInt textureCellSize;
	public static ValueString textureSort;
	public static ValueString audioEditorOutput;
	public static ValueString audioEditorInput;
	public static ValueFloat audioEditorVolume;
	public static ValueLinkList texturePins;
	public static ValueRecentData recentData;
	public static ValueFloat axesScale;
	public static ValueFloat axesThickness;
	public static ValueBoolean gizmoKeepScreenSize;
	public static ValueFloat gizmoPlaneSize;
	public static ValueInt rotate3dSphereMode;
	public static ValueBoolean hideInactiveHandles;
	public static ValueBoolean gizmoShowTranslate;
	public static ValueBoolean gizmoShowScale;
	public static ValueBoolean gizmoShowRotate;
	public static ValueBoolean gizmoShowViewRotate;
	public static ValueBoolean gizmoShowSphere;
	public static ValueFloat snapTranslate;
	public static ValueFloat snapRotate;
	public static ValueFloat snapScale;
	public static ValueInt gizmoHoverTolerance;
	public static ValueFloat gizmoOpacity;
	public static ValueBoolean uniformScale;
	public static ValueBoolean clickSound;
	public static ValueBoolean gizmos;
	public static ValueInt transformSpace;
	public static ValueBoolean poseMirrorEdit;
	public static ValueBoolean poseAlternateInvert;
	public static ValueBoolean poseShowDisabledBones;
	public static ValueOrder translateHotkeyOrder;
	public static ValueOrder scaleHotkeyOrder;
	public static ValueOrder rotateHotkeyOrder;
	public static ValueFloat trackballSensitivity;

	public static ValueBoolean enableCursorRendering;
	public static ValueBoolean enableMouseButtonRendering;
	public static ValueBoolean enableKeystrokeRendering;
	public static ValueInt keystrokeOffset;
	public static ValueInt keystrokeMode;

	public static ValueBoolean onboardingWelcomeSeen;
	public static ValueStringKeys onboardingToursDone;

	public static ValueLink backgroundImage;
	public static ValueInt backgroundColor;

	public static ValueBoolean chromaSkyEnabled;
	public static ValueInt chromaSkyColor;
	public static ValueBoolean chromaSkyTerrain;
	public static ValueFloat chromaSkyBillboard;

	public static ValueInt scrollbarWidth;
	public static ValueFloat scrollingSensitivity;
	public static ValueFloat scrollingSensitivityHorizontal;
	public static ValueBoolean scrollingSmoothness;
	public static ValueFloat scrollingSmoothnessIntensity;
	public static ValueBoolean scrollingDisableSmoothnessInEditors;

	public static ValueBoolean multiskinMultiThreaded;

	public static ValueString videoEncoderPath;
	public static ValueBoolean videoEncoderLog;
	public static ValueInt videoWidth;
	public static ValueInt videoHeight;
	public static ValueInt videoFrameRate;
	public static ValueBoolean videoLimitFrameRate;
	public static ValueString videoExportPath;
	public static ValueString videoExportFilenameFormat;
	public static ValueBoolean videoExportAudio;
	public static ValueBoolean videoExportMinecraftSounds;
	public static ValueBoolean videoExportSplitAudioTracks;
	public static ValueBoolean videoMuteAudioWhileRender;
	public static ValueInt videoMotionBlur;
	public static ValueInt videoHeldFrames;
	public static ValueFloat videoDelay;
	public static ValueInt videoCancelHold;
	public static ValueBoolean videoOpenFolderAfterExport;
	public static ValueBoolean videoPlaySoundAfterExport;
	public static ValueString videoArguments;
	public static ValueString videoArgumentsAudio;
	public static ValueString videoArgumentsMux;

	public static ValueFloat editorCameraSpeed;
	public static ValueFloat editorCameraAngleSpeed;
	public static ValueInt duration;
	public static ValueBoolean editorLoop;
	public static ValueBoolean autoKeyframe;
	public static ValueBoolean anchorKeepTransform;
	public static ValueInt editorJump;
	public static ValueInt editorGuidesColor;
	public static ValueBoolean editorRuleOfThirds;
	public static ValueBoolean editorGoldenRatio;
	public static ValueBoolean editorCenterLines;
	public static ValueBoolean editorCrosshair;
	public static ValueInt editorCinematicAspectRatio;
	public static ValueBoolean editorSeconds;
	public static ValueBoolean editorTimelineGrid;
	public static ValueInt editorPeriodicSave;
	public static ValueBoolean editorHorizontalFlight;
	public static ValueBoolean editorOrbitMovementRequiresFlight;
	public static ValueBoolean editorOrbitCenterMarker;
	public static ValueBoolean editorOrbitGizmo;
	public static ValueFloat editorOrbitGizmoScale;
	public static ValueBoolean editorOrbitAxisOrtho;
	public static ValueMotionPath editorMotionPath;
	public static ValueBoolean editorOrbitTeleportOnSwitch;
	public static ValueFloat editorCameraSmoothness;
	public static ValueInt editorCameraMode;
	public static ValueBoolean editorPlayerFollowsCamera;
	public static ValueBoolean editorChunksFollowCamera;
	public static ValueEditorLayout editorLayoutSettings;
	public static ValueOnionSkin editorOnionSkin;
	public static ValueIKDebug ikDebug;
	public static ValuePhysicsDebug physicsDebug;
	public static ValueBoolean profilerOverlay;
	public static ValueBoolean framePoseCache;
	public static ValueBoolean frustumCulling;
	public static ValueBoolean replayLod;
	public static ValueInt replayLodLimit;
	public static ValueDouble replayLodFocus;
	public static ValueBoolean editorSnapToMarkers;
	public static ValueBoolean editorSnapToFilmMarkers;
	public static ValueBoolean editorClipPreview;
	public static ValueBoolean editorRewind;
	public static ValueBoolean editorStopPlaybackOnScrub;
	public static ValueBoolean editorSnapToTicks;
	public static ValueBoolean editorRestartOnSeek;
	public static ValueBoolean editorHorizontalClipEditor;
	public static ValueBoolean editorMinutesBackup;
	public static ValueInt editorBackupDays;
	public static ValueBoolean editorResizablePanels;
	public static ValueInt editorTrackWidth;
	public static ValueKeyframeStyle keyframeDefaultStyle;
	public static ValueString keyframeDefaultInterpolation;
	public static ValueBoolean keyframePreview;
	public static ValueInt editorPreviewSizeMode;
	public static ValueInt editorPreviewCustomWidth;
	public static ValueInt editorPreviewCustomHeight;
	public static ValueFloat editorPreviewResolutionScale;
	public static ValueBoolean editorClipAutoName;
	public static ValueBoolean replayFeatureStack;
	public static ValueBoolean editorPreviewIconsAutoHide;
	public static ValueBoolean editorPreviewSelectionHud;
	public static ValueBoolean editorKeepFrameOnExit;

	public static ValueFloat recordingCountdown;
	public static ValueBoolean recordingSwipeDamage;
	public static ValueBoolean recordingOverlays;
	public static ValueInt recordingPoseOverlays;
	public static ValueInt recordingTransformOverlays;
	public static ValueBoolean recordingCameraPreview;
	public static ValueBoolean recordingTeleport;
	public static ValueBoolean recordingHands;
	public static ValueBoolean povElbows;
	public static ValueBoolean recordingClimb;
	public static ValueBoolean recordingMicrophone;
	public static ValueBoolean recordingMicrophoneRemember;
	public static ValueBoolean autoSaccadicMask;
	public static ValueFloat saccadicAngleThreshold;
	public static ValueInt saccadicCooldown;
	public static ValueBoolean recapInstant;
	public static ValueInt recapInstantSeconds;
	public static ValueBoolean recapBaseline;
	public static ValueBoolean recapKeepRunning;
	public static ValueBoolean recapAutoMarkers;
	public static ValueBoolean recapSmart;
	public static ValueInt recapSmartBefore;
	public static ValueInt recapSmartAfter;
	public static ValueBoolean recapCreativeMoments;
	public static ValueBoolean recapPauseBar;
	public static ValueBoolean recapPauseBarFolded;
	public static ValueBoolean danceFaceCamera;
	public static ValueBoolean danceWalk;
	public static ValueBoolean danceAdvancedDepth;
	public static ValueBoolean danceDepthMap;
	public static ValueBoolean danceContacts;
	public static ValueBoolean danceSimplify;
	public static ValueBoolean danceCamera;
	public static ValueBoolean danceSound;
	public static ValueBoolean danceOnlyNew;
	public static ValueBoolean danceLegGuess;
	public static ValueString viewportBackdrop;
	public static ValueBoolean danceModels;

	public static ValueBoolean renderAllModelBlocks;
	public static ValueBoolean clickModelBlocks;

	public static ValueString entitySelectorsPropertyWhitelist;

	public static ValueBoolean damageControl;

	public static ValueInt secondaryColor;
	public static ValueFloat overlayBackgroundOpacity;
	public static ValueBoolean interfaceShadows;
	public static ValueBoolean interfaceHighlights;
	public static ValueBoolean interfaceGlow;
	public static ValueInt uiTheme;
	public static ValueInt hubBackdrop;
	public static ValueBoolean classicBorders;
	public static ValueBoolean classicCheckboxes;
	private static ValueInt legacyUiTheme;
	private static ValueInt legacyUiThemeV2;
	public static ValueBoolean studioMusicEnabled;
	public static ValueFloat studioMusicVolume;
	public static ValueFloat welcomeMusicVolume;

	public static ValueBoolean shaderCurvesEnabled;
	public static ValueBoolean translucencyQueue;

	public static ValueBoolean audioWaveformVisibleInPreview;
	public static ValueBoolean audioWaveformVisibleInKeyframes;
	public static ValueInt audioWaveformDensity;
	public static ValueFloat audioWaveformWidth;
	public static ValueInt audioWaveformHeight;
	public static ValueBoolean audioWaveformFilename;
	public static ValueBoolean audioWaveformTime;
	public static ValueBoolean audioWaveformPreviewCombined;
	public static ValueBoolean audioVoiceGpu;

	public static ValueString cdnUrl;
	public static ValueString cdnToken;

	private static final int DEFAULT_PRIMARY_COLOR = 0xff3242;
	private static final float DEFAULT_OVERLAY_BACKGROUND_OPACITY = 0.5F;

	private static final int DEFAULT_SECONDARY_COLOR = 0x171b22;
	private static final float SURFACE_STEP = 0.022F;
	private static final float DIVIDER_STEP = 0.054F;

	private static final int SURFACE_SUNKEN = 0;
	private static final int SURFACE_DEEP = 1;
	private static final int SURFACE_CHROME = 2;
	private static final int SURFACE_BASE = 3;
	private static final int SURFACE_RAISED = 4;
	private static final int SURFACE_DIVIDER = 5;

	private static final float[] SURFACE_OFFSETS = {-SURFACE_STEP * 3F, -SURFACE_STEP * 2F, -SURFACE_STEP, 0F, SURFACE_STEP, DIVIDER_STEP};

	private static final float LIGHT_SURFACE_LIGHTNESS = 0.5F;

	private static final Oklab SURFACE_OKLAB = new Oklab();
	private static final int[] SURFACES = new int[SURFACE_OFFSETS.length];

	private static int surfaceSource = -1;
	private static boolean lightSurfaces;

	public static int primaryColor()
	{
		return primaryColor(Colors.A50);
	}

	public static int primaryColor(int alpha)
	{
		return withAlpha(primaryColor.get(), alpha);
	}

	private static int withAlpha(int color, int alpha)
	{
		return (color & Colors.RGB) | alpha;
	}

	private static void buildSurfaces()
	{
		int color = secondaryColor == null ? DEFAULT_SECONDARY_COLOR : secondaryColor.get() & Colors.RGB;

		if (uiTheme() == THEME_MINECRAFT)
		{
			color = MINECRAFT_SURFACE;
		}
		else if (uiTheme() == THEME_NOSTALGIA)
		{
			color = NOSTALGIA_SURFACE;
		}
		else if (uiTheme() == THEME_CLASSIC)
		{
			color = CLASSIC_SURFACE;
		}

		if (color == surfaceSource)
		{
			return;
		}

		SURFACE_OKLAB.set(color);

		for (int i = 0; i < SURFACES.length; i++)
		{
			SURFACES[i] = SURFACE_OKLAB.toRGB(SURFACE_OKLAB.l + SURFACE_OFFSETS[i]);
		}

		lightSurfaces = SURFACE_OKLAB.l > LIGHT_SURFACE_LIGHTNESS;
		surfaceSource = color;
	}

	private static int surface(int level)
	{
		buildSurfaces();

		return SURFACES[level];
	}

	public static boolean lightSurfaces()
	{
		buildSurfaces();

		return lightSurfaces;
	}

	public static int chromeSurface()
	{
		return surface(SURFACE_CHROME);
	}

	public static int baseSurface()
	{
		return surface(SURFACE_BASE);
	}

	public static int raisedSurface()
	{
		return surface(SURFACE_RAISED);
	}

	public static int deepSurface()
	{
		return surface(SURFACE_DEEP);
	}

	public static int sunkenSurface()
	{
		return surface(SURFACE_SUNKEN);
	}

	public static int dividerColor()
	{
		return surface(SURFACE_DIVIDER);
	}

	public static int color(int color, int alpha)
	{
		return withAlpha(color, alpha);
	}

	public static int accentOverlay(int alpha)
	{
		return primaryColor(alpha);
	}

	public static boolean lightInputs = false;

	public static int inputSurface()
	{
		return lightInputs ? raisedSurface() : deepSurface();
	}

	public static int panelShadowOpaqueColor()
	{
		return Colors.A25 | primaryColor.get();
	}

	public static int panelShadowTransparentColor()
	{
		return Colors.setA(primaryColor.get(), 0F);
	}

	public static int overlayBackground()
	{
		float opacity = overlayBackgroundOpacity == null ? DEFAULT_OVERLAY_BACKGROUND_OPACITY : overlayBackgroundOpacity.get();

		return Colors.a(MathUtils.clamp(opacity, 0F, 1F));
	}

	public static boolean hasInterfaceGlow()
	{
		return interfaceGlow == null || interfaceGlow.get();
	}

	public static final int THEME_MODERN = 0;
	public static final int THEME_FLAT = 1;
	public static final int THEME_MINECRAFT = 2;
	public static final int THEME_NOSTALGIA = 3;
	public static final int THEME_CLASSIC = 4;

	private static final int[] THEME_FROM_V2 = {THEME_MODERN, THEME_MODERN, THEME_FLAT, THEME_MINECRAFT, THEME_NOSTALGIA};

	private static final int MINECRAFT_SURFACE = 0x262629;
	private static final int NOSTALGIA_SURFACE = 0xeceae0;
	private static final int CLASSIC_SURFACE = 0x171717;

	public static final int BACKDROP_SPOTLIGHTS = 0;
	public static final int BACKDROP_AURORA = 1;
	public static final int BACKDROP_HORIZON = 2;

	public static int hubBackdrop()
	{
		return hubBackdrop == null ? BACKDROP_SPOTLIGHTS : hubBackdrop.get();
	}

	public static int uiTheme()
	{
		if (uiTheme == null)
		{
			return THEME_MODERN;
		}

		migrateUiTheme();

		return uiTheme.get();
	}

	private static void migrateUiTheme()
	{
		int previous = -1;

		if (legacyUiTheme != null && legacyUiTheme.get() >= 0)
		{
			int old = legacyUiTheme.get();

			legacyUiTheme.set(-1);
			previous = old <= 1 ? 0 : old - 1;
		}

		if (legacyUiThemeV2 != null && legacyUiThemeV2.get() >= 0)
		{
			previous = legacyUiThemeV2.get();
			legacyUiThemeV2.set(-1);
		}

		if (previous >= 0)
		{
			uiTheme.set(THEME_FROM_V2[Math.min(previous, THEME_FROM_V2.length - 1)]);
		}
	}

	public static int getDefaultDuration()
	{
		return duration == null ? 100 : duration.get();
	}

	public static float getScrollSmoothingIntensity()
	{
		return scrollingSmoothness.get() ? scrollingSmoothnessIntensity.get() : 0F;
	}

	public static float getFov()
	{
		return BBSSettings.fov == null ? MathUtils.toRad(70) : MathUtils.toRad(BBSSettings.fov.get());
	}

	public static float getScreenSizeScale(float distance)
	{
		return getScreenSizeScale(distance, getFov());
	}

	public static float getScreenSizeScale(float distance, float fov)
	{
		float tanFov = (float) Math.tan(fov / 2.0);
		float scale = (distance / 5F) * (tanFov / 0.4663F);

		return Math.max(scale, 0.0001F);
	}

	public static boolean isHorizontalClipEditorEffective()
	{
		return editorHorizontalClipEditor.get();
	}

	public static KeyframeStyle getDefaultKeyframeStyle()
	{
		return keyframeDefaultStyle == null ? new KeyframeStyle() : keyframeDefaultStyle.get().copy();
	}

	public static IInterp getDefaultKeyframeInterpolation()
	{
		if (keyframeDefaultInterpolation == null)
		{
			return Interpolations.LINEAR;
		}

		IInterp interp = Interpolations.MAP.get(keyframeDefaultInterpolation.get());

		return interp == null ? Interpolations.LINEAR : interp;
	}

	public static boolean migrateLegacySettings(MapType root)
	{
		boolean migrated = false;

		migrated |= migrateLegacyCategory(root, "appearance", "personalization", "primary_color", "track_width", "keyframe_default_shape");

		migrated |= migrateLegacyCategory(root, "editor", "camera",
			"speed", "angle_speed", "horizontal_flight", "camera_smoothness", "player_follows_camera",
			"orbit_movement_requires_flight", "orbit_center_marker", "orbit_gizmo", "orbit_gizmo_scale",
			"orbit_axis_ortho", "orbit_teleport_on_switch", "camera_mode");
		migrated |= migrateLegacyCategory(root, "editor", "viewport",
			"guides_color", "rule_of_thirds", "center_lines", "crosshair", "preview_size_mode",
			"preview_custom_width", "preview_custom_height", "preview_resolution_scale", "clip_preview",
			"onion_skin", "motion_path", "ik_debug", "physics_debug");
		migrated |= migrateLegacyCategory(root, "editor", "timeline",
			"duration", "jump", "loop", "seconds", "timeline_grid", "keyframe_default_interpolation",
			"snap_to_markers", "rewind", "horizontal_clip_editor");
		migrated |= migrateLegacyCategory(root, "editor", "workspace",
			"layout", "resizable_panels", "periodic_save", "minutes_backup", "keep_frame_on_exit");
		migrated |= migrateLegacyCategory(root, "debug", "viewport", "ik_debug", "physics_debug");

		migrated |= migrateLegacyValue(root, "personalization", "overlay_gradient_border", "personalization", "interface_glow");

		migrated |= migrateLegacyCategory(root, "personalization", "timeline", "track_width", "keyframe_default_shape");
		migrated |= migrateLegacyCategory(root, "appearance", "workspace", "clip_auto_name");

		migrated |= migrateLegacyCategory(root, "appearance", "performance", "list_model_preview", "freeze_models");
		migrated |= migrateLegacyCategory(root, "viewport", "performance", "profiler_overlay", "frame_pose_cache");
		migrated |= migrateLegacyCategory(root, "misc", "performance", "translucency_queue", "multiskin_multithreaded");

		migrated |= migrateLegacyCategory(root, "export", "video",
			"export_path", "filename_format", "open_folder_after_export", "play_sound_after_export",
			"audio", "minecraft_sounds", "mute_audio_while_render");
		migrated |= migrateLegacyCategory(root, "encoder", "video",
			"encoder_path", "log", "arguments", "arguments_audio", "arguments_mux");

		migrated |= migrateLegacyValue(root, "transformation", "axes_keep_screen_size", "transformation", "gizmo_keep_screen_size");
		migrated |= migrateLegacyValue(root, "transformation", "rotate_3d_sphere", "transformation", "gizmo_show_sphere");
		migrated |= migrateLegacyFlipped(root, "transformation", "rotate_hide_rings", "transformation", "gizmo_show_rotate");

		migrated |= migrateLegacyValue(root, "dc", "enabled", "misc", "damage_control");
		migrated |= migrateLegacyValue(root, "shader_curves", "enabled", "misc", "shader_curves");
		migrated |= migrateLegacyValue(root, "multiskin", "multithreaded", "misc", "multiskin_multithreaded");
		migrated |= migrateLegacyValue(root, "entity_selectors", "whitelist", "misc", "entity_selectors_whitelist");
		migrated |= migrateLegacyValue(root, "recording", "pose_transform_overlays", "recording", "pose_overlays");
		migrated |= migrateLegacyValue(root, "recording", "pose_transform_overlays", "recording", "transform_overlays");

		MapType appearance = root.getMap("appearance");

		if (!appearance.getBool("replay_sections_filter_migrated"))
		{
			HashSet<String> revealed = new HashSet<>(ReplayKeyframes.CURATED_CHANNELS);
			revealed.addAll(Arrays.asList("leaning", "roll", "fall"));
			revealed.removeAll(Arrays.asList("yaw", "vX", "vY", "vZ"));
			appearance.getList("disabled_sheets").elements.removeIf(value -> value.isString() && revealed.contains(value.asString()));
			appearance.putBool("replay_sections_filter_migrated", true);
			root.put("appearance", appearance);
			migrated = true;
		}

		return migrated;
	}

	private static boolean migrateLegacyCategory(MapType root, String oldCategory, String newCategory, String... keys)
	{
		boolean migrated = false;

		for (String key : keys)
		{
			migrated |= migrateLegacyValue(root, oldCategory, key, newCategory, key);
		}

		return migrated;
	}

	private static boolean migrateLegacyFlipped(MapType root, String oldCategory, String oldKey, String newCategory, String newKey)
	{
		MapType oldMap = root.getMap(oldCategory);
		MapType newMap = root.getMap(newCategory);

		if (newMap.has(newKey) || !oldMap.has(oldKey))
		{
			return false;
		}

		newMap.putBool(newKey, !oldMap.getBool(oldKey));
		root.put(newCategory, newMap);

		return true;
	}

	private static boolean migrateLegacyValue(MapType root, String oldCategory, String oldKey, String newCategory, String newKey)
	{
		MapType oldMap = root.getMap(oldCategory);
		MapType newMap = root.getMap(newCategory);

		if (newMap.has(newKey) || !oldMap.has(oldKey))
		{
			return false;
		}

		newMap.put(newKey, oldMap.get(oldKey).copy());
		root.put(newCategory, newMap);

		return true;
	}

	public static void register(SettingsBuilder builder)
	{
		HashSet<String> defaultFilters = new HashSet<>(Arrays.asList("yaw", "vX", "vY", "vZ"));

		builder.category("appearance", Icons.LAYOUT);
		builder.register(language = new ValueLanguage("language"));
		enableTrackpadIncrements = builder.getBoolean("trackpad_increments", false);
		enableTrackpadScrolling = builder.getBoolean("trackpad_scrolling", false);
		userIntefaceScale = builder.getFloat("ui_scale", 2F, 0F, 4F).slider(0.25D);
		responsiveScale = builder.getBoolean("responsive_scale", true);
		pixelArtSmoothing = builder.getBoolean("pixel_art_smoothing", true);
		popupAnimations = builder.getBoolean("popup_animations", true);
		popupAnimationDuration = builder.getInt("popup_animation_duration", 200, 50, 1000).slider(10D);
		popupAnimationCurve = builder.getInt("popup_animation_curve", 1, 0, 3).modes(
			IKey.raw("Linear"),
			IKey.raw("Ease Out"),
			IKey.raw("Ease In-Out"),
			IKey.raw("Back Out (Pop)")
		);
		popupAnimationDirection = builder.getInt("popup_animation_direction", 0, 0, 1).modes(
			IKey.raw("Zoom-in (Pop-out)"),
			IKey.raw("Zoom-out (Pop-in)")
		);
		taskbarSide = builder.getInt("taskbar_side", 0);
		fov = builder.getFloat("fov", 70, 0, 180);
		colorPickerHsvTab = builder.getBoolean("hsv_color_picker", true);
		forceQwerty = builder.getBoolean("force_qwerty", false);
		morphingFocusSearch = builder.getBoolean("morphing_focus_search", false);
		formCellSize = builder.getInt("form_cell_size", 60, 40, 140).slider();
		textureCellSize = builder.getInt("texture_cell_size", 80, 40, 200).slider();
		textureSort = builder.getString("texture_sort", "name");
		audioEditorOutput = builder.getString("audio_editor_output", "");
		audioEditorInput = builder.getString("audio_editor_input", "");
		audioEditorVolume = builder.getFloat("audio_editor_volume", -1F, -1F, 1F);
		audioEditorOutput.invisible();
		audioEditorInput.invisible();
		audioEditorVolume.invisible();
		texturePins = new ValueLinkList("texture_pins", List.of(Link.assets("textures/")));
		texturePins.invisible();
		builder.register(texturePins);
		recentData = new ValueRecentData("recent_data");
		recentData.invisible();
		builder.register(recentData);
		formCellSize.invisible();
		textureCellSize.invisible();
		textureSort.invisible();
		colorPickerHsvTab.invisible();
		uniformScale = builder.getBoolean("uniform_scale", false);
		clickSound = builder.getBoolean("click_sound", false);
		favoriteColors = new ValueColors("favorite_colors");
		recentColors = new ValueColors("recent_colors").limit(33);
		disabledSheets = new ValueStringKeys("disabled_sheets", defaultFilters);
		builder.register(favoriteColors);
		builder.register(recentColors);
		builder.register(disabledSheets);
		builder.getBoolean("replay_sections_filter_migrated", true).invisible();
		trackStyles = new ValueTrackStyles("track_styles");
		builder.register(trackStyles);
		disabledMorphFormCategories = new ValueStringKeys("disabled_morph_form_categories");
		builder.register(disabledMorphFormCategories);
		listSortMode = builder.getInt("list_sort", 0, 0, 3);
		listSortMode.invisible();
		detailsTabStyle = builder.getInt("details_tab_style", 1, 0, 2);
		detailsTabStyle.invisible();
		timelineTabStyle = builder.getInt("timeline_tab_style", 1, 0, 2);
		timelineTabStyle.invisible();
		cineBarBridge = builder.getBoolean("cinebar_bridge", false);
		cineBarBridge.invisible();
		detailsSplit = builder.getFloat("details_split", 0.5F, 0.2F, 0.8F);
		detailsSplit.invisible();
		detailsBoneNames = builder.getBoolean("details_bone_names", false);
		detailsBoneNames.invisible();
		settingsSidebarAlphabetical = builder.getBoolean("settings_sidebar_alphabetical", false);
		settingsSidebarAlphabetical.invisible();

		builder.category("personalization", Icons.COLOR);
		primaryColor = builder.getInt("primary_color", DEFAULT_PRIMARY_COLOR).color();
		secondaryColor = builder.getInt("secondary_color", DEFAULT_SECONDARY_COLOR).color();
		stencilHighlightColor = builder.getInt("stencil_highlight_color", 0x2EFFFFFF).colorAlpha();
		overlayBackgroundOpacity = builder.getFloat("overlay_background_opacity", DEFAULT_OVERLAY_BACKGROUND_OPACITY, 0F, 1F).slider();
		interfaceShadows = builder.getBoolean("interface_shadows", true);
		interfaceHighlights = builder.getBoolean("interface_highlights", false);
		interfaceGlow = builder.getBoolean("interface_glow", true);
		legacyUiTheme = builder.getInt("ui_theme", -1, -1, 4);
		legacyUiTheme.invisible();
		legacyUiThemeV2 = builder.getInt("ui_theme_v2", -1, -1, 4);
		legacyUiThemeV2.invisible();
		uiTheme = builder.getInt("ui_theme_v3", THEME_MODERN, 0, 4).modes(
			IKey.raw("BBS Modern"),
			IKey.raw("BBS Flat"),
			IKey.raw("BBS Minecraft"),
			IKey.raw("BBS Nostalji"),
			IKey.raw("BBS Classic")
		);
		classicBorders = builder.getBoolean("classic_borders", false);
		classicCheckboxes = builder.getBoolean("classic_checkboxes", false);
		hubBackdrop = builder.getInt("hub_backdrop", BACKDROP_SPOTLIGHTS, 0, 2).modes(
			IKey.raw("Studio Spotlights"),
			IKey.raw("Aurora"),
			IKey.raw("Cinematic Horizon")
		);
		studioMusicEnabled = builder.getBoolean("studio_music", true);
		studioMusicVolume = builder.getFloat("studio_music_volume", 0.15F, 0F, 1F).slider();
		welcomeMusicVolume = builder.getFloat("welcome_music_volume", 0.2F, 0F, 1F).slider();

		builder.category("scrollbars", Icons.VERTICAL);
		scrollbarWidth = builder.getInt("width", 4, 2, 10).slider();
		scrollingSensitivity = builder.getFloat("sensitivity", 3F, 0F, 10F).slider();
		scrollingSensitivityHorizontal = builder.getFloat("sensitivity_horizontal", 3F, 0F, 10F).slider();
		scrollingSmoothness = builder.getBoolean("smoothness", true);
		scrollingSmoothnessIntensity = builder.getFloat("smoothness_intensity", 0.75F, 0F, 2F).slider();
		scrollingDisableSmoothnessInEditors = builder.getBoolean("disable_smoothness_in_editors", true);

		builder.category("tutorials", Icons.HELP);
		enableCursorRendering = builder.getBoolean("cursor", false);
		enableMouseButtonRendering = builder.getBoolean("mouse_buttons", false);
		enableKeystrokeRendering = builder.getBoolean("keystrokes", false);
		keystrokeOffset = builder.getInt("keystrokes_offset", 10, 0, 20).slider();
		keystrokeMode = builder.getInt("keystrokes_position", 1);
		onboardingWelcomeSeen = builder.getBoolean("welcome_seen", false);
		onboardingToursDone = new ValueStringKeys("tours_done");
		builder.register(onboardingToursDone);

		builder.category("transformation", Icons.SCALE);
		gizmos = builder.getBoolean("gizmos", true);
		axesScale = builder.getFloat("axes_scale", 2F, 0F, 10F).slider();
		axesThickness = builder.getFloat("axes_thickness", 0.35F, 0.25F, 3F).slider();
		gizmoPlaneSize = builder.getFloat("gizmo_plane_size", 2F, 0.25F, 3F).slider();
		gizmoKeepScreenSize = builder.getBoolean("gizmo_keep_screen_size", true);
		gizmoShowTranslate = builder.getBoolean("gizmo_show_translate", true);
		gizmoShowScale = builder.getBoolean("gizmo_show_scale", true);
		gizmoShowRotate = builder.getBoolean("gizmo_show_rotate", true);
		gizmoShowViewRotate = builder.getBoolean("gizmo_show_view_rotate", true);
		gizmoShowSphere = builder.getBoolean("gizmo_show_sphere", true);
		rotate3dSphereMode = builder.getInt("rotate_3d_sphere_mode", 0);
		hideInactiveHandles = builder.getBoolean("hide_inactive_handles", true);
		snapTranslate = builder.getFloat("snap_translate", 1F, 0.001F, 100F);
		snapRotate = builder.getFloat("snap_rotate", 5F, 0.001F, 90F);
		snapScale = builder.getFloat("snap_scale", 0.1F, 0.001F, 10F);
		gizmoHoverTolerance = builder.getInt("gizmo_hover_tolerance", 4, 0, 40).slider();
		gizmoOpacity = builder.getFloat("gizmo_opacity", 1F, 0.05F, 1F).slider();
		transformSpace = builder.getInt("transform_space", 3);
		transformSpace.invisible();
		poseMirrorEdit = builder.getBoolean("pose_mirror_edit", false);
		poseMirrorEdit.invisible();
		poseAlternateInvert = builder.getBoolean("pose_alternate_invert", false);
		poseAlternateInvert.invisible();
		poseShowDisabledBones = builder.getBoolean("pose_show_disabled_bones", false);
		translateHotkeyOrder = new ValueOrder("translate_hotkey_order", "screen", "x", "y", "z");
		builder.register(translateHotkeyOrder);
		scaleHotkeyOrder = new ValueOrder("scale_hotkey_order", "all", "x", "y", "z");
		builder.register(scaleHotkeyOrder);
		rotateHotkeyOrder = new ValueOrder("rotate_hotkey_order", "view", "sphere", "x", "y", "z");
		builder.register(rotateHotkeyOrder);
		trackballSensitivity = builder.getFloat("trackball_sensitivity", 1F, 0.05F, 2F).slider();

		builder.category("camera", Icons.CAMERA);
		editorCameraSpeed = builder.getFloat("speed", 1F, 0.1F, 100F);
		editorCameraAngleSpeed = builder.getFloat("angle_speed", 1F, 0.1F, 100F);
		editorHorizontalFlight = builder.getBoolean("horizontal_flight", false);
		editorCameraSmoothness = builder.getFloat("camera_smoothness", 0.1F, 0F, 0.95F).slider();
		editorPlayerFollowsCamera = builder.getBoolean("player_follows_camera", false);
		editorChunksFollowCamera = builder.getBoolean("chunks_follow_camera", true);
		editorOrbitMovementRequiresFlight = builder.getBoolean("orbit_movement_requires_flight", true);
		editorOrbitCenterMarker = builder.getBoolean("orbit_center_marker", false);
		editorOrbitGizmo = builder.getBoolean("orbit_gizmo", true);
		editorOrbitGizmoScale = builder.getFloat("orbit_gizmo_scale", 0.75F, 0.5F, 2F).slider();
		editorOrbitAxisOrtho = builder.getBoolean("orbit_axis_ortho", true);
		editorOrbitTeleportOnSwitch = builder.getBoolean("orbit_teleport_on_switch", true);
		editorCameraMode = builder.getInt("camera_mode", 0, 0, 5);
		editorCameraMode.invisible();

		builder.category("viewport", Icons.FRUSTUM);
		editorGuidesColor = builder.getInt("guides_color", 0x7fffffff).colorAlpha();
		editorRuleOfThirds = builder.getBoolean("rule_of_thirds", false);
		editorGoldenRatio = builder.getBoolean("golden_ratio", false);
		editorCenterLines = builder.getBoolean("center_lines", false);
		editorCrosshair = builder.getBoolean("crosshair", false);
		editorCinematicAspectRatio = builder.getInt("cinematic_aspect_ratio", 0, 0, 3).modes(
			IKey.raw("Off"),
			IKey.raw("2.39:1"),
			IKey.raw("1.85:1"),
			IKey.raw("4:3")
		);
		editorPreviewSizeMode = builder.getInt("preview_size_mode", 2, 0, 2);
		editorPreviewCustomWidth = builder.getInt("preview_custom_width", 1280, 2, 16384);
		editorPreviewCustomHeight = builder.getInt("preview_custom_height", 720, 2, 16384);
		editorPreviewResolutionScale = builder.getFloat("preview_resolution_scale", 2F, 1F, 3F).slider();
		editorClipPreview = builder.getBoolean("clip_preview", true);
		editorPreviewIconsAutoHide = builder.getBoolean("preview_icons_auto_hide", false);
		editorPreviewSelectionHud = builder.getBoolean("preview_selection_hud", true);
		viewportBackdrop = builder.getString("backdrop", "none");
		builder.register(editorOnionSkin = new ValueOnionSkin("onion_skin"));
		builder.register(editorMotionPath = new ValueMotionPath("motion_path"));
		builder.register(ikDebug = new ValueIKDebug("ik_debug"));
		builder.register(physicsDebug = new ValuePhysicsDebug("physics_debug"));

		builder.category("performance", Icons.PROCESSOR);
		listModelPreview = builder.getBoolean("list_model_preview", true);
		freezeModels = builder.getBoolean("freeze_models", false);
		translucencyQueue = builder.getBoolean("translucency_queue", false);
		multiskinMultiThreaded = builder.getBoolean("multiskin_multithreaded", true);
		frustumCulling = builder.getBoolean("frustum_culling", true);
		replayLod = builder.getBoolean("replay_lod", true);
		replayLodLimit = builder.getInt("replay_lod_limit", 100, 0, 2000);
		replayLodFocus = builder.getDouble("replay_lod_focus", 0D, 0D, 256D);
		profilerOverlay = builder.getBoolean("profiler_overlay", false);
		framePoseCache = builder.getBoolean("frame_pose_cache", true);
		framePoseCache.invisible();

		builder.category("background", Icons.IMAGE);
		backgroundImage = builder.getRL("image", null);
		backgroundColor = builder.getInt("color", 0xbf0c0c0c).colorAlpha();

		builder.category("chroma_sky", Icons.GLOBE);
		chromaSkyEnabled = builder.getBoolean("enabled", false);
		chromaSkyColor = builder.getInt("color", Colors.A75).color();
		chromaSkyTerrain = builder.getBoolean("terrain", true);
		chromaSkyBillboard = builder.getFloat("billboard", 0F, 0F, 256F);

		builder.category("timeline", Icons.TIME);
		duration = builder.getInt("duration", 100, 1, 1000);
		editorJump = builder.getInt("jump", 5, 1, 1000);
		editorLoop = builder.getBoolean("loop", false);
		autoKeyframe = builder.getBoolean("auto_keyframe", false);
		anchorKeepTransform = builder.getBoolean("anchor_keep_transform", false);
		editorSeconds = builder.getBoolean("seconds", false);
		editorTimelineGrid = builder.getBoolean("timeline_grid", true);
		keyframeDefaultInterpolation = builder.getString("keyframe_default_interpolation", Interpolations.LINEAR.getKey());
		builder.register(keyframeDefaultStyle = new ValueKeyframeStyle("keyframe_default_style"));
		keyframePreview = builder.getBoolean("keyframe_preview", true);
		editorTrackWidth = builder.getInt("track_width", 2, 1, 10).slider();
		editorSnapToMarkers = builder.getBoolean("snap_to_markers", false);
		editorSnapToFilmMarkers = builder.getBoolean("snap_to_film_markers", true);
		editorRewind = builder.getBoolean("rewind", true);
		editorStopPlaybackOnScrub = builder.getBoolean("stop_playback_on_scrub", false);
		editorSnapToTicks = builder.getBoolean("snap_to_ticks", true);
		editorRestartOnSeek = builder.getBoolean("restart_on_seek", false);
		editorHorizontalClipEditor = builder.getBoolean("horizontal_clip_editor", false);

		builder.category("workspace", Icons.EDITOR);
		builder.register(editorLayoutSettings = new ValueEditorLayout("layout"));
		editorResizablePanels = builder.getBoolean("resizable_panels", true);
		editorPeriodicSave = builder.getInt("periodic_save", 60, 0, 3600);
		editorMinutesBackup = builder.getBoolean("minutes_backup", true);
		editorMinutesBackup.invisible();
		editorBackupDays = builder.getInt("backup_days", 30, 1, 365);
		editorKeepFrameOnExit = builder.getBoolean("keep_frame_on_exit", false);
		editorClipAutoName = builder.getBoolean("clip_auto_name", true);
		replayFeatureStack = builder.getBoolean("feature_stack", true);

		builder.category("recording", Icons.FILM);
		recordingCountdown = builder.getFloat("countdown", 1.5F, 0F, 30F);
		recordingSwipeDamage = builder.getBoolean("swipe_damage", false);
		recordingOverlays = builder.getBoolean("overlays", true);
		recordingPoseOverlays = builder.getInt("pose_overlays", 0, 0, 42);
		recordingTransformOverlays = builder.getInt("transform_overlays", 0, 0, 42);
		recordingCameraPreview = builder.getBoolean("camera_preview", true);
		recordingTeleport = builder.getBoolean("teleport", true);
		recordingHands = builder.getBoolean("reaching_hands", true);
		povElbows = builder.getBoolean("pov_elbows", true);
		recordingClimb = builder.getBoolean("climbing", true);
		recordingMicrophone = builder.getBoolean("microphone", false);
		recordingMicrophoneRemember = builder.getBoolean("microphone_remember", false);
		autoSaccadicMask = builder.getBoolean("auto_saccadic_mask", false);
		saccadicAngleThreshold = builder.getFloat("saccadic_angle_threshold", 35F, 1F, 180F);
		saccadicCooldown = builder.getInt("saccadic_cooldown", 4, 0, 60);

		builder.category("recap", Icons.RECAP_STUDIO);
		recapPauseBar = builder.getBoolean("pause_bar", true);
		recapPauseBarFolded = builder.getBoolean("pause_bar_folded", false);
		recapPauseBarFolded.invisible();
		recapInstant = builder.getBoolean("instant", false);
		recapInstantSeconds = builder.getInt("instant_seconds", 60, 10, 600);
		recapBaseline = builder.getBoolean("baseline", true);
		recapKeepRunning = builder.getBoolean("keep_running", false);
		recapAutoMarkers = builder.getBoolean("auto_markers", true);
		recapSmart = builder.getBoolean("smart", false);
		recapSmartBefore = builder.getInt("smart_before", 15, 3, 300);
		recapSmartAfter = builder.getInt("smart_after", 8, 2, 120);
		recapCreativeMoments = builder.getBoolean("creative_moments", false);

		builder.category("video_dance", Icons.POSE);
		danceModels = builder.getBoolean("models", false);
		danceFaceCamera = builder.getBoolean("face_camera", true);
		danceWalk = builder.getBoolean("walk", true);
		danceAdvancedDepth = builder.getBoolean("advanced_depth", false);
		danceDepthMap = builder.getBoolean("depth_map", false);
		danceContacts = builder.getBoolean("contacts", true);
		danceSimplify = builder.getBoolean("simplify", true);
		danceCamera = builder.getBoolean("camera", false);
		danceSound = builder.getBoolean("sound", true);
		danceOnlyNew = builder.getBoolean("only_new", true);
		danceLegGuess = builder.getBoolean("leg_guess", true);

		builder.category("video", Icons.VIDEO_CAMERA);
		videoWidth = builder.getInt("width", 1280, 2, 8096);
		videoHeight = builder.getInt("height", 720, 2, 8096);
		videoFrameRate = builder.getInt("frame_rate", 60, 10, 1000);
		videoLimitFrameRate = builder.getBoolean("limit_frame_rate", false);
		videoExportPath = builder.getString("export_path", "");
		videoExportFilenameFormat = builder.getString("filename_format", "{datetime}");
		videoExportAudio = builder.getBoolean("audio", false);
		videoExportMinecraftSounds = builder.getBoolean("minecraft_sounds", false);
		videoExportSplitAudioTracks = builder.getBoolean("split_audio_tracks", false);
		videoMuteAudioWhileRender = builder.getBoolean("mute_audio_while_render", false);
		videoMotionBlur = builder.getInt("motion_blur", 0, 0, 6);
		videoHeldFrames = builder.getInt("held_frames", 1, 1, 1000);
		videoDelay = builder.getFloat("delay", 0.5F, 0F, 30F);
		videoCancelHold = builder.getInt("cancel_hold", 5, 1, 10);
		videoOpenFolderAfterExport = builder.getBoolean("open_folder_after_export", false);
		videoPlaySoundAfterExport = builder.getBoolean("play_sound_after_export", true);
		videoEncoderPath = builder.getString("encoder_path", "ffmpeg");
		videoEncoderLog = builder.getBoolean("log", true);
		videoArguments = builder.getString("arguments", DEFAULT_FFMPEG_ARGUMENTS);
		videoArgumentsAudio = builder.getString("arguments_audio", DEFAULT_AUDIO_FFMPEG_ARGUMENTS);
		videoArgumentsMux = builder.getString("arguments_mux", DEFAULT_MUX_FFMPEG_ARGUMENTS);
		videoWidth.invisible();
		videoHeight.invisible();
		videoFrameRate.invisible();
		videoLimitFrameRate.invisible();
		videoExportFilenameFormat.invisible();
		videoExportAudio.invisible();
		videoExportMinecraftSounds.invisible();
		videoExportSplitAudioTracks.invisible();
		videoMuteAudioWhileRender.invisible();
		videoMotionBlur.invisible();
		videoHeldFrames.invisible();

		builder.category("audio", Icons.SOUND);
		audioWaveformVisibleInPreview = builder.getBoolean("waveform_visible_preview", true);
		audioWaveformVisibleInKeyframes = builder.getBoolean("waveform_visible_keyframes", true);
		audioWaveformDensity = builder.getInt("waveform_density", 20, 10, 100).slider();
		audioWaveformWidth = builder.getFloat("waveform_width", 0.8F, 0F, 1F).slider();
		audioWaveformHeight = builder.getInt("waveform_height", 24, 10, 40).slider();
		audioWaveformFilename = builder.getBoolean("waveform_filename", false);
		audioWaveformTime = builder.getBoolean("waveform_time", false);
		audioWaveformPreviewCombined = builder.getBoolean("waveform_preview_combined", false);
		audioVoiceGpu = builder.getBoolean("voice_gpu", false);

		builder.category("model_blocks", Icons.BLOCK);
		renderAllModelBlocks = builder.getBoolean("render_all", true);
		clickModelBlocks = builder.getBoolean("click", true);

		builder.category("cdn", Icons.SERVER);
		cdnUrl = builder.getString("url", "");
		cdnToken = builder.getString("token", "");

		builder.category("misc", Icons.MORE);
		damageControl = builder.getBoolean("damage_control", true);
		shaderCurvesEnabled = builder.getBoolean("shader_curves", true);
		entitySelectorsPropertyWhitelist = builder.getString("entity_selectors_whitelist", "CustomName,Name");
	}
}
