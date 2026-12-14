package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.camera.clips.fx.PostEffect;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.film.details.UIDetailsTabs;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIFileDialogs;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeLoop;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.io.IOException;
import java.nio.file.Path;

public class UICineBar extends UIOverlayPanel
{
    private static final int BAR_HEIGHT = 176;
    private static final int TOP_HEIGHT = 24;
    private static final int LEFT_WIDTH = 200;
    private static final int RIGHT_WIDTH = 160;

    private static boolean EXPANDED;
    private static int PAGE;

    private static final int MAX_FRAMES = 1200;
    private static final int MAX_HISTORY = 8;
    private static final List<String> HISTORY = new ArrayList<>();

    public final UITextarea<TextLine> prompt;
    private UIButton scanEnvironmentButton;
    private UIButton copyEnvironmentButton;
    private UIButton importStyleButton;
    private UIButton pasteStyleButton;
    private UIButton deleteStyleButton;
    private UIButton copyStylePromptButton;
    private UIButton copyGuideButton;
    private UIButton importMorphButton;
    private UIButton importModelButton;
    private UIButton clearAllButton;
    private UIButton setInButton;
    private UIButton setOutButton;
    private UIButton generateButton;
    private UIButton randomButton;
    private UIButton randomModeButton;
    private UIButton copyButton;
    private UIButton validateButton;
    private UIButton formatButton;
    private UIButton undoButton;
    private UIButton redoButton;
    private UIButton pasteButton;
    private UIButton clearButton;
    private UIButton copySceneButton;
    private UIButton mirrorButton;
    private UIButton reverseButton;
    private UIButton learnRefButton;
    private UIButton saveCharacterButton;
    private UIButton insertCharacterButton;
    private UIButton spawnCharacterButton;
    private UIButton deleteCharacterButton;
    private UIButton bridgeButton;
    private final UILabel chipsLabel;
    private final UIIcon expandButton;
    private final UIDetailsTabs tabs;
    private final UIScrollView[] pages;
    private final UIScrollView options;
    public final UITrackpad length;
    public final UIStringList history;
    public final UIStringList easing;
    public final UIStringList poseTrackSelector;
    public final UIStringList categories;
    public final UIStringList bonesList;
    public final UIStringList styleSamplesList;
    public final UIToggle loop;
    public final UIToggle keepOpen;
    private UILabel status;
    private final UILabel styleSummary;
    public final UIToggle clearRange;
    public final UIToggle useRange;
    public final UITrackpad rangeIn;
    public final UITrackpad rangeOut;

    private static boolean CLEAR_RANGE = true;
    private static boolean USE_RANGE = false;
    private static int RANGE_IN = 0;
    private static int RANGE_OUT = 0;

    private static final java.util.Set<String> LAST_APPLIED = new java.util.HashSet<>();

    public static java.util.Set<String> lastApplied()
    {
        return java.util.Collections.unmodifiableSet(LAST_APPLIED);
    }

    public static void syncRange(int in, int out)
    {
        RANGE_IN = Math.min(in, out);
        RANGE_OUT = Math.max(in, out);
        USE_RANGE = true;
    }

    private Replay replay;
    private final Film film;

    private String segmentScript;

    private static final java.util.regex.Pattern ACTOR_DIRECTIVE = java.util.regex.Pattern.compile("^@\\s*(?:actor|char)(?:\\s+(.*))?$", java.util.regex.Pattern.CASE_INSENSITIVE);

    private static final java.util.regex.Pattern POSTFX_CALL = java.util.regex.Pattern.compile("^postfx\\s*\\(\\s*(?:\"([^\"]*)\"|'([^']*)'|([^,)]*))", java.util.regex.Pattern.CASE_INSENSITIVE);
    private UIStringList particlesList;

    private UITextbox characterName;
    private UIStringList charactersList;
    private final CineStyleLibrary styleLibrary;
    private List<CineStyleLibrary.StyleSample> styleSamples = List.of();

    private UITextbox learnTag;

    private boolean randomHardMode = false;
    private String environmentSummary = "";
    private String poseTrack = "pose";
    private final float startTick;
    private final Runnable applied;
    private final List<String> undoHistory = new ArrayList<>();
    private final List<String> redoHistory = new ArrayList<>();
    private boolean changingText;
    private String previousText = "walk";

    public UICineBar(Replay replay, Film film, float startTick, Runnable applied)
    {
        super(L10n.lang("bbs.ui.cinebar.title"));

        this.replay = replay;
        this.film = film;
        this.startTick = startTick;
        this.applied = applied;

        this.prompt = new UITextarea<>((text) ->
        {
            if (!this.changingText)
            {
                this.undoHistory.add(this.previousText);
                this.previousText = text;
                this.redoHistory.clear();
                if (this.status != null) this.status.label = IKey.constant("Edited: " + text.split("\\R", -1).length + " line(s); validate to preview.");
            }
        })
        {
            @Override
            public boolean subKeyPressed(mchorse.bbs_mod.ui.framework.UIContext context)
            {
                if (Window.isCtrlPressed() && (context.isPressed(GLFW.GLFW_KEY_ENTER) || context.isPressed(GLFW.GLFW_KEY_KP_ENTER)))
                {
                    if (UICineBar.this.generate())
                    {
                        UICineBar.this.applied.run();
                        if (!UICineBar.this.keepOpen.getValue()) UICineBar.this.close();
                    }

                    return true;
                }

                return super.subKeyPressed(context);
            }
        };
        this.prompt.background().wrap();
        this.prompt.setText("walk");
        this.status = UI.label(IKey.constant("Ready for validation."));

        this.length = new UITrackpad();
        this.length.integer().limit(1, MAX_FRAMES, true);
        this.length.setValue(20D);

        this.easing = new UIStringList((selection) -> {});
        this.easing.h(UIStringList.DEFAULT_HEIGHT * 3);
        this.easing.background();
        this.easing.add(new ArrayList<>(Interpolations.MAP.keySet()));
        this.easing.setIndex(new ArrayList<>(Interpolations.MAP.keySet()).indexOf(Interpolations.SINE_INOUT.getKey()));

        this.poseTrackSelector = new UIStringList((selection) ->
        {
            if (!selection.isEmpty())
            {
                this.poseTrack = selection.get(0);
                if (this.status != null) this.status.label = IKey.constant("Animation track: " + this.poseTrack);
            }
        });
        this.poseTrackSelector.h(UIStringList.DEFAULT_HEIGHT);
        this.poseTrackSelector.background();
        this.poseTrackSelector.add(List.of("pose", "pose_overlay"));
        this.poseTrackSelector.setIndex(0);
        this.poseTrack = "pose";

        this.loop = new UIToggle(L10n.lang("bbs.ui.cinebar.loop"), false, (button) -> {});
        this.keepOpen = new UIToggle(L10n.lang("bbs.ui.cinebar.keep_open"), false, (button) -> {});
        this.categories = new UIStringList((selection) ->
        {
            if (!selection.isEmpty())
            {
                List<String> templates = CinePresets.templates(selection.get(0));
                if (!templates.isEmpty()) this.appendText(templates.get(0));
            }
        });
        this.categories.h(UIStringList.DEFAULT_HEIGHT * 2);
        this.categories.background();
        this.categories.add(CinePresets.categories());
        this.categories.setIndex(0);
        this.bonesList = new UIStringList((selection) ->
        {
            if (!selection.isEmpty())
            {
                String bone = selection.get(0).replace("\\", "\\\\").replace("\"", "\\\"");
                this.appendText("animate(\"" + bone + "\", 0, 0, 0)");
            }
        });
        this.bonesList.h(UIStringList.DEFAULT_HEIGHT * 2);
        this.bonesList.background();
        Form boneForm = replay == null ? null : replay.form.get();
        if (boneForm != null) this.bonesList.add(FormUtilsClient.getBones(boneForm));
        this.history = new UIStringList((selection) ->
        {
            if (!selection.isEmpty())
            {
                this.prompt.setText(selection.get(0));
            }
        });
        this.history.h(UIStringList.DEFAULT_HEIGHT * 3);
        this.history.background();
        this.history.add(HISTORY);

        this.styleLibrary = CineStyleLibrary.createDefault();
        this.styleSamplesList = new UIStringList((selection) -> this.updateStyleSummary());
        this.styleSamplesList.h(UIStringList.DEFAULT_HEIGHT * 3);
        this.styleSamplesList.background();
        this.styleSummary = UI.label(IKey.constant("Style library is empty."));
        this.refreshStyleLibrary();

        this.scanEnvironmentButton = new UIButton(L10n.lang("bbs.ui.cinebar.scan"), (button) -> this.scanEnvironment());
        this.copyEnvironmentButton = new UIButton(L10n.lang("bbs.ui.cinebar.copy_environment"), (button) ->
        {
            if (this.environmentSummary.isBlank())
            {
                this.scanEnvironment();
            }
            if (!this.environmentSummary.isBlank())
            {
                Window.setClipboard(this.environmentSummary);
                this.status.label = IKey.constant("Environment summary copied.");
            }
        });
        this.importStyleButton = new UIButton(L10n.lang("bbs.ui.cinebar.style_file"), (button) ->
            UIFileDialogs.pickFile(
                IKey.constant("Import animation style reference"),
                this.styleLibrary.getDirectory().toFile(),
                new String[] {"*.txt", "*.json"},
                IKey.constant("BBS animation references (*.txt, *.json)"),
                (file) -> this.importStyleFile(file.toPath())
            )
        );
        this.pasteStyleButton = new UIButton(L10n.lang("bbs.ui.cinebar.style_paste"), (button) -> this.addStyleFromClipboard());
        this.deleteStyleButton = new UIButton(L10n.lang("bbs.ui.cinebar.delete"), (button) -> this.deleteSelectedStyle());
        this.copyStylePromptButton = new UIButton(L10n.lang("bbs.ui.cinebar.style_prompt"), (button) -> this.copyStylePrompt());
        this.copyGuideButton = new UIButton(L10n.lang("bbs.ui.cinebar.copy_guide"), (button) ->
        {
            Window.setClipboard(CineGuide.build(this.replay));
            this.status.label = IKey.constant("CineBar guide copied: commands, " + CineParticleLibrary.presets().size() + " presets, " + CineParticleLibrary.vanillaIds().size() + " vanilla particles.");
        });
        this.importMorphButton = new UIButton(L10n.lang("bbs.ui.cinebar.import_motion"), (button) -> this.askImportMotion(Window.getClipboard()));
        this.importModelButton = new UIButton(L10n.lang("bbs.ui.cinebar.import_model"), (button) -> this.askImportMorph(Window.getClipboard()));
        this.clearAllButton = new UIButton(L10n.lang("bbs.ui.cinebar.clear_all"), (button) -> this.askClearAll());
        this.clearAllButton.color(0xC03030);
        this.particlesList = new UIStringList((selection) ->
        {
            if (!selection.isEmpty())
            {
                String effect = selection.get(0).split(" ")[0];
                this.appendText("particle(\"" + effect + "\", \"right_arm_end\", duration=40)");
            }
        });
        this.particlesList.h(UIStringList.DEFAULT_HEIGHT * 3);
        this.particlesList.background();
        for (CineParticleLibrary.Preset preset : CineParticleLibrary.presets()) this.particlesList.add(preset.id() + "  - " + preset.description());
        for (String effect : CineParticleLibrary.userEffects()) this.particlesList.add(effect + "  - user file");
        for (String effect : CineParticleLibrary.vanillaIds()) this.particlesList.add(effect + "  - vanilla");

        this.clearRange = new UIToggle(L10n.lang("bbs.ui.cinebar.clear_range"), CLEAR_RANGE, (button) -> CLEAR_RANGE = button.getValue());
        this.useRange = new UIToggle(L10n.lang("bbs.ui.cinebar.use_range"), USE_RANGE, (button) -> USE_RANGE = button.getValue());

        this.rangeIn = new UITrackpad((value) -> RANGE_IN = value.intValue());
        this.rangeIn.integer().limit(0, Integer.MAX_VALUE, true);
        this.rangeIn.setValue(RANGE_IN);

        this.rangeOut = new UITrackpad((value) -> RANGE_OUT = value.intValue());
        this.rangeOut.integer().limit(0, Integer.MAX_VALUE, true);
        this.rangeOut.setValue(RANGE_OUT);

        this.setInButton = new UIButton(L10n.lang("bbs.ui.cinebar.set_in"), (button) ->
        {
            RANGE_IN = (int) this.startTick;
            this.rangeIn.setValue(RANGE_IN);
        });
        this.setOutButton = new UIButton(L10n.lang("bbs.ui.cinebar.set_out"), (button) ->
        {
            RANGE_OUT = (int) this.startTick;
            this.rangeOut.setValue(RANGE_OUT);
        });

        this.generateButton = new UIButton(L10n.lang("bbs.ui.cinebar.apply"), (button) ->
        {
            if (this.generate())
            {
                this.applied.run();
                if (!this.keepOpen.getValue()) this.close();
            }
        });
        this.generateButton.color(0x2B8A4E, 0x34A05B);

        this.randomButton = new UIButton(L10n.lang("bbs.ui.cinebar.random"), (button) -> this.randomizePrompt());
        this.randomButton.color(0x9E3B3B, 0xB54747);

        this.randomModeButton = new UIButton(L10n.lang("bbs.ui.cinebar.random_light"), null);
        this.randomModeButton.callback = (button) ->
        {
            this.randomHardMode = !this.randomHardMode;
            button.label = L10n.lang(this.randomHardMode ? "bbs.ui.cinebar.random_hard" : "bbs.ui.cinebar.random_light");
            button.color(this.randomHardMode ? 0x5E4A8C : 0x8A6A2E, this.randomHardMode ? 0x6E58A3 : 0xA07B36);
            this.status.label = IKey.constant("Random mode: " + (this.randomHardMode
                ? "HARD (style only, generated from scratch)"
                : "LIGHT (learns from your references)"));
        };
        this.randomModeButton.color(0x8A6A2E, 0xA07B36);
        this.randomModeButton.tooltip(L10n.lang("bbs.ui.cinebar.random_tooltip"));

        this.copyButton = new UIButton(L10n.lang("bbs.ui.cinebar.copy_animation"), (button) -> this.copyAnimation());
        this.copyButton.color(0x2F6690, 0x3A79A8);

        this.validateButton = new UIButton(L10n.lang("bbs.ui.cinebar.validate"), (button) -> this.validateInput());
        this.formatButton = new UIButton(L10n.lang("bbs.ui.cinebar.format"), (button) -> this.setPrompt(CinePresets.format(this.prompt.getText())));
        this.formatButton.tooltip(L10n.lang("bbs.ui.cinebar.format_tooltip"));
        this.undoButton = new UIButton(L10n.lang("bbs.ui.cinebar.undo"), (button) -> this.undo());
        this.redoButton = new UIButton(L10n.lang("bbs.ui.cinebar.redo"), (button) -> this.redo());
        this.pasteButton = new UIButton(L10n.lang("bbs.ui.cinebar.paste"), (button) -> this.appendText(Window.getClipboard()));
        this.clearButton = new UIButton(L10n.lang("bbs.ui.cinebar.clear"), (button) -> this.setPrompt(""));
        this.copySceneButton = new UIButton(L10n.lang("bbs.ui.cinebar.copy_scene"), (button) -> this.copyFullScene());
        this.mirrorButton = new UIButton(L10n.lang("bbs.ui.cinebar.mirror"), (button) -> this.applyTransform(true));
        this.mirrorButton.tooltip(L10n.lang("bbs.ui.cinebar.mirror_tooltip"));
        this.reverseButton = new UIButton(L10n.lang("bbs.ui.cinebar.reverse"), (button) -> this.applyTransform(false));
        this.reverseButton.tooltip(L10n.lang("bbs.ui.cinebar.reverse_tooltip"));

        for (UIButton secondary : List.of(this.validateButton, this.formatButton, this.undoButton, this.redoButton, this.pasteButton, this.clearButton, this.copySceneButton, this.mirrorButton, this.reverseButton))
        {
            secondary.color(0x262930, 0x323640);
        }

        this.learnTag = new UITextbox(32, (text) -> {});
        this.learnTag.placeholder(L10n.lang("bbs.ui.cinebar.tag_placeholder"));
        this.learnRefButton = new UIButton(L10n.lang("bbs.ui.cinebar.learn"), (button) -> this.learnReference());
        this.learnRefButton.color(0x2F6690, 0x3A79A8);
        this.learnRefButton.tooltip(L10n.lang("bbs.ui.cinebar.learn_tooltip"));

        this.characterName = new UITextbox(32, (text) -> {});
        this.charactersList = new UIStringList((selection) ->
        {
            if (!selection.isEmpty()) this.characterName.setText(selection.get(0));
        });
        this.charactersList.h(UIStringList.DEFAULT_HEIGHT * 3);
        this.charactersList.background();
        this.refreshCharacters();

        this.saveCharacterButton = new UIButton(L10n.lang("bbs.ui.cinebar.character_save"), (button) -> this.saveCharacter());
        this.insertCharacterButton = new UIButton(L10n.lang("bbs.ui.cinebar.character_insert"), (button) ->
        {
            String name = this.selectedCharacter();
            if (name != null) this.appendText("Char-" + name);
        });
        this.spawnCharacterButton = new UIButton(L10n.lang("bbs.ui.cinebar.character_spawn"), (button) ->
        {
            String name = this.selectedCharacter();
            if (name != null) this.appendText("spawnActor(\"" + name + "\", \"" + CineCharacterRegistry.SPEC_PREFIX + name + "\")");
        });
        this.deleteCharacterButton = new UIButton(L10n.lang("bbs.ui.cinebar.character_delete"), (button) -> this.askDeleteCharacter());

        this.icon(Icons.CONSOLE);
        this.title.labelAnchor(0F, 0.5F).x(28).w(60);
        this.chipsLabel = UI.label(IKey.constant((replay == null ? "-" : replay.getName()) + "   •   tick " + (int) startTick), 20, Colors.LIGHTEST_GRAY);
        this.chipsLabel.labelAnchor(0F, 0.5F);
        this.status.labelAnchor(0F, 0.5F);
        this.bridgeButton = new UIButton(IKey.EMPTY, (button) -> this.toggleBridge());
        this.bridgeButton.tooltip(L10n.lang("bbs.ui.cinebar.bridge_tooltip"));
        this.refreshBridgeButton();
        this.expandButton = new UIIcon(() -> EXPANDED ? Icons.MINIMIZE : Icons.MAXIMIZE, (button) -> this.setExpanded(!EXPANDED));
        this.expandButton.tooltip(L10n.lang("bbs.ui.cinebar.expand_tooltip"));

        this.tabs = new UIDetailsTabs(this::showPage);
        this.tabs.addTab(L10n.lang("bbs.ui.cinebar.tab.commands"), Icons.CONSOLE);
        this.tabs.addTab(L10n.lang("bbs.ui.cinebar.tab.character"), Icons.PLAYER);
        this.tabs.addTab(L10n.lang("bbs.ui.cinebar.tab.style"), Icons.BRUSH);
        this.tabs.addTab(L10n.lang("bbs.ui.cinebar.tab.scene"), Icons.SCENE);
        this.tabs.addTab(L10n.lang("bbs.ui.cinebar.tab.other"), Icons.MORE);

        this.pages = new UIScrollView[] {
            UI.scrollView(5, 6,
                new UIText(L10n.lang("bbs.ui.cinebar.help.intro")),
                UI.label(L10n.lang("bbs.ui.cinebar.templates")),
                this.categories,
                UI.label(L10n.lang("bbs.ui.cinebar.track")),
                this.poseTrackSelector,
                UI.label(L10n.lang("bbs.ui.cinebar.help.title")),
                new UIText(IKey.constant("animate(\"Bone\", rx, ry, rz), animatePos(...), animateScale(...)")),
                new UIText(IKey.constant("sit, stand, idle, walk, wave, crouch")),
                new UIText(IKey.constant("walkForward(blocks, duration, easing), walkTo(x, z, duration), pos(x, y, z), turnTo(yaw), goToBlock(keyword)")),
                new UIText(IKey.constant("camera, camMove, camOrbit, camFov, camDolly, camShot, camPath")),
                new UIText(IKey.constant("particle(\"fire\", \"right_arm_end\", duration=40), particleBurst, particleStop")),
                new UIText(IKey.constant("item, give, equip, hideItem")),
                new UIText(IKey.constant("#units=deg|rad, #mode=absolute|relative, @tick <N> [easing]"))
            ),
            UI.scrollView(5, 6,
                new UIText(L10n.lang("bbs.ui.cinebar.character_hint")),
                this.characterName,
                this.charactersList,
                UI.row(this.saveCharacterButton, this.deleteCharacterButton),
                UI.row(this.insertCharacterButton, this.spawnCharacterButton)
            ),
            UI.scrollView(5, 6,
                this.styleSamplesList,
                this.styleSummary,
                UI.row(this.importStyleButton, this.pasteStyleButton, this.deleteStyleButton),
                UI.row(this.learnTag, this.learnRefButton),
                this.copyStylePromptButton
            ),
            UI.scrollView(5, 6,
                UI.row(this.scanEnvironmentButton, this.copyEnvironmentButton),
                UI.label(L10n.lang("bbs.ui.cinebar.particles")),
                this.particlesList,
                UI.label(L10n.lang("bbs.ui.cinebar.bones")),
                this.bonesList
            ),
            UI.scrollView(5, 6,
                UI.label(L10n.lang("bbs.ui.cinebar.history")),
                this.history,
                this.importMorphButton,
                this.importModelButton,
                this.clearAllButton
            )
        };

        this.options = UI.scrollView(5, 6,
            UI.label(L10n.lang("bbs.ui.cinebar.frames")),
            this.length,
            UI.label(L10n.lang("bbs.ui.cinebar.easing")),
            this.easing,
            this.loop,
            this.keepOpen,
            this.clearRange,
            UI.row(this.formatButton, this.mirrorButton),
            UI.row(this.reverseButton, this.clearButton),
            UI.row(this.randomButton, this.randomModeButton),
            UI.label(L10n.lang("bbs.ui.cinebar.copy_section")),
            UI.row(this.rangeIn, this.setInButton),
            UI.row(this.rangeOut, this.setOutButton),
            this.useRange,
            this.copyButton,
            this.copySceneButton
        );

        this.add(this.chipsLabel, this.bridgeButton, this.copyGuideButton, this.expandButton);
        this.add(this.prompt, this.status, this.pasteButton, this.validateButton, this.undoButton, this.redoButton, this.generateButton);
        this.add(this.tabs, this.options);

        for (UIScrollView page : this.pages)
        {
            this.add(page);
        }

        this.eventPropagataion(EventPropagation.BLOCK_INSIDE);
    }

    public void open(UIContext context)
    {
        UIOverlay overlay = new UIOverlay();

        overlay.background(EXPANDED ? Colors.A50 : 0);
        this.applyLayout(overlay);
        UIOverlay.setupPanel(context, overlay, this);
    }

    public boolean isOpen()
    {
        return this.hasParent() && this.isEnabled();
    }

    @Override
    public void close()
    {
        if (this.getContext() != null)
        {
            this.getContext().unfocus();
        }

        super.close();
    }

    @Override
    public boolean isModal()
    {
        return EXPANDED;
    }

    @Override
    public String getMemoryKey()
    {
        return EXPANDED ? "UICineBarFull" : "UICineBar";
    }

    @Override
    public int getMinWidth()
    {
        return EXPANDED ? 520 : 440;
    }

    @Override
    public int getMinHeight()
    {
        return EXPANDED ? 240 : 150;
    }

    public Replay getReplay()
    {
        return this.replay;
    }

    public void setExpanded(boolean expanded)
    {
        if (this.getParent() instanceof UIOverlay overlay)
        {
            UIContext context = this.getContext();

            context.unfocus();
            overlay.instant().closeItself();

            EXPANDED = expanded;

            this.open(context);
        }
    }

    private void showPage(int index)
    {
        for (int i = 0; i < this.pages.length; i++)
        {
            this.pages[i].setVisible(EXPANDED && i == index);
        }

        PAGE = index;
    }

    private void applyLayout(UIOverlay overlay)
    {
        this.resetFlex();
        this.forgetResize();

        if (EXPANDED)
        {
            this.relative(overlay).xy(0.5F, 0.5F).wh(0.9F, 0.9F).anchor(0.5F).bounds(overlay, 0);
        }
        else
        {
            this.relative(overlay).x(0.5F).y(1F, -30).w(0.7F).h(BAR_HEIGHT).anchor(0.5F, 1F).bounds(overlay, 0);
        }

        int left = EXPANDED ? LEFT_WIDTH : 0;
        int right = EXPANDED ? RIGHT_WIDTH : 0;

        this.chipsLabel.relative(this).x(92).y(2).w(1F, -336).h(20);
        this.expandButton.relative(this).x(1F, -52).y(2).wh(20, 20);
        this.copyGuideButton.relative(this).x(1F, -162).y(4).wh(106, 16);
        this.bridgeButton.relative(this).x(1F, -234).y(4).wh(68, 16);

        this.prompt.relative(this).x(left + 6).y(28).w(1F, -left - right - 12).h(1F, -28 - 46);
        this.status.relative(this).x(left + 6).y(1F, -43).w(1F, -left - right - 12).h(14);
        this.pasteButton.relative(this).x(left + 6).y(1F, -26).wh(64, 20);
        this.validateButton.relative(this).x(left + 74).y(1F, -26).wh(64, 20);
        this.undoButton.relative(this).x(left + 142).y(1F, -26).wh(54, 20);
        this.redoButton.relative(this).x(left + 200).y(1F, -26).wh(54, 20);
        this.generateButton.relative(this).x(1F, -right - 106).y(1F, -26).wh(100, 20);

        this.tabs.relative(this).x(1).y(TOP_HEIGHT).w(LEFT_WIDTH - 1).h(20);
        this.options.relative(this).x(1F, -RIGHT_WIDTH).y(TOP_HEIGHT).w(RIGHT_WIDTH - 1).h(1F, -TOP_HEIGHT - 2);

        for (UIScrollView page : this.pages)
        {
            page.relative(this).x(1).y(TOP_HEIGHT + 20).w(LEFT_WIDTH - 1).h(1F, -TOP_HEIGHT - 22);
        }

        this.tabs.setVisible(EXPANDED);
        this.options.setVisible(EXPANDED);
        this.tabs.select(PAGE);
    }

    private void toggleBridge()
    {
        boolean enabled = !BBSSettings.cineBarBridge.get();

        BBSSettings.cineBarBridge.set(enabled);

        if (enabled)
        {
            CineBridgeServer.start();
        }
        else
        {
            CineBridgeServer.stop();
        }

        this.refreshBridgeButton();
    }

    private void refreshBridgeButton()
    {
        boolean enabled = BBSSettings.cineBarBridge.get();

        this.bridgeButton.label = L10n.lang(enabled ? "bbs.ui.cinebar.bridge_on" : "bbs.ui.cinebar.bridge_off");
        this.bridgeButton.color(enabled ? 0x2B8A4E : 0x262930, enabled ? 0x34A05B : 0x323640);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (!context.isFocused() && context.isPressed(Keys.CLOSE))
        {
            this.close();

            return true;
        }

        return false;
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        if (EXPANDED)
        {
            context.batcher.box(this.area.x + LEFT_WIDTH, this.area.y + TOP_HEIGHT, this.area.x + LEFT_WIDTH + 1, this.area.ey(), 0x22FFFFFF);
            context.batcher.box(this.area.ex() - RIGHT_WIDTH - 1, this.area.y + TOP_HEIGHT, this.area.ex() - RIGHT_WIDTH, this.area.ey(), 0x22FFFFFF);
        }
    }

    private static final String IMPORT_RISKS = String.join("\n",
        "Secili karakterin formu (gorunusu) bu morph ile DEGISTIRILECEK.",
        " - Mevcut poz keyframe'leri yeni modelin kemik adlarina uymayabilir.",
        " - Model/skin dosyalari kodun icinde yoktur; eksikse once kopyala (uyarilara bak).",
        " - Geri almak icin hemen Ctrl+Z; kesin olmasi icin once filmi kaydet.");

    private void askImportMorph(String text)
    {
        if (this.replay == null)
        {
            this.reportError(IKey.constant("Once bir karakter sec."));
            return;
        }

        if (!CineBlockbusterImporter.looksLikeMorph(text))
        {
            this.reportError(IKey.constant("Panoda Blockbuster/Metamorph morph kodu yok ({...Name:\"...\"...} bekleniyor)."));
            return;
        }

        CineBlockbusterImporter.Result result;

        try
        {
            result = CineBlockbusterImporter.convert(text);
        }
        catch (RuntimeException e)
        {
            this.reportError(IKey.constant(e.getMessage()));
            return;
        }

        StringBuilder message = new StringBuilder(result.summary());

        if (!result.warnings().isEmpty())
        {
            message.append("\n\nUYARILAR:");
            for (String warning : result.warnings()) message.append("\n - ").append(warning);
        }

        message.append("\n\n").append(IMPORT_RISKS).append("\n\nOnayliyor musun?");

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(
            IKey.constant("Blockbuster morph'u ice aktar: " + this.replay.getName() + "?"),
            IKey.constant(message.toString()),
            (confirmed) ->
            {
                if (confirmed) this.applyImportedForm(result.form(), result.summary());
                else this.status.label = IKey.constant("Ice aktarma iptal edildi, hicbir sey degismedi.");
            }
        );

        UIOverlay.addOverlay(this.getContext(), confirm, 440, 360);
    }

    private String applyImportedForm(mchorse.bbs_mod.forms.forms.Form form, String summary)
    {
        mchorse.bbs_mod.settings.values.base.BaseValue.edit(this.replay, (v) -> this.replay.form.set(form));

        LAST_APPLIED.clear();
        this.status.label = IKey.constant("Ice aktarildi. " + summary.replace('\n', ' '));
        this.reportSuccess(IKey.constant("Blockbuster morph ice aktarildi."));
        this.applied.run();

        return "Imported. " + summary;
    }

    private static final String MOTION_RISKS = String.join("\n",
        "Karakterin gorunusu DEGISMEZ; sadece hareket eklenir.",
        " - Oynatma cubugundaki tick'ten itibaren 'pose_overlay' ve 'transform_overlay' izlerine keyframe yazilir;",
        "   bu araliktaki eski overlay keyframe'leri silinir (ana poz izine dokunulmaz).",
        " - Geri almak icin hemen Ctrl+Z.");

    private void askImportMotion(String text)
    {
        if (this.replay == null)
        {
            this.reportError(IKey.constant("Once bir karakter sec."));
            return;
        }

        if (!CineBlockbusterImporter.looksLikeMorph(text))
        {
            this.reportError(IKey.constant("Panoda Blockbuster/Metamorph morph kodu yok ({...Name:\"...\"...} bekleniyor)."));
            return;
        }

        CineBlockbusterImporter.Motion motion;

        try
        {
            motion = CineBlockbusterImporter.motion(text);
        }
        catch (RuntimeException e)
        {
            this.reportError(IKey.constant(e.getMessage()));
            return;
        }

        StringBuilder message = new StringBuilder(motion.summary());

        message.append("\n - Hedef: '").append(this.replay.getName()).append("', tick ").append((int) this.startTick)
            .append(" - ").append((int) this.startTick + motion.duration());

        if (!motion.warnings().isEmpty())
        {
            message.append("\n\nUYARILAR:");
            for (String warning : motion.warnings()) message.append("\n - ").append(warning);
        }

        message.append("\n\n").append(MOTION_RISKS).append("\n\nOnayliyor musun?");

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(
            IKey.constant("Blockbuster animasyonunu aktar (model degismez)?"),
            IKey.constant(message.toString()),
            (confirmed) ->
            {
                if (confirmed) this.applyImportedMotion(motion);
                else this.status.label = IKey.constant("Ice aktarma iptal edildi, hicbir sey degismedi.");
            }
        );

        UIOverlay.addOverlay(this.getContext(), confirm, 440, 360);
    }

    @SuppressWarnings("unchecked")
    private String applyImportedMotion(CineBlockbusterImporter.Motion motion)
    {
        Form form = this.replay.form.get();

        if (form == null)
        {
            throw new IllegalStateException("Karakterin formu yok.");
        }

        List<String> bones = new ArrayList<>(FormUtilsClient.getBones(form));
        String path = FormUtils.getPath(form);
        float start = this.startTick;
        float end = start + motion.duration();
        List<String> missing = new ArrayList<>();
        boolean[] usedScale = {false};
        int[] written = {0};

        for (CineBlockbusterImporter.MotionKey key : motion.keys())
        {
            if (key.scale()[0] != 1F || key.scale()[1] != 1F || key.scale()[2] != 1F) usedScale[0] = true;
        }

        BaseValue.edit(this.replay.properties, (properties) ->
        {
            KeyframeChannel<Pose> poses = (KeyframeChannel<Pose>) properties.getOrCreate(form, TrackId.property(path, "pose_overlay"));

            if (poses == null) poses = (KeyframeChannel<Pose>) properties.getOrCreate(form, TrackId.property(path, "pose"));

            KeyframeChannel<Transform> transforms = usedScale[0]
                ? (KeyframeChannel<Transform>) properties.getOrCreate(form, TrackId.property(path, "transform_overlay"))
                : null;

            if (poses != null) clearKeyframes(poses, start, end);
            if (transforms != null) clearRange(transforms, start, end);

            for (CineBlockbusterImporter.MotionKey key : motion.keys())
            {
                if (poses != null)
                {
                    Pose pose = new Pose();

                    for (Map.Entry<String, PoseTransform> entry : key.pose().transforms.entrySet())
                    {
                        String bone = resolveBone(entry.getKey(), bones);

                        if (bone == null)
                        {
                            if (!missing.contains(entry.getKey())) missing.add(entry.getKey());
                            continue;
                        }

                        PoseTransform target = pose.getOrCreate(bone);

                        target.copy(entry.getValue());
                    }

                    insertPose(poses, start + key.tick(), pose, CineEasingSpec.of(key.interp()));
                    written[0]++;
                }

                if (transforms != null)
                {
                    Transform transform = new Transform();

                    transform.scale.set(key.scale()[0], key.scale()[1], key.scale()[2]);

                    int index = transforms.insert(start + key.tick(), transform);

                    if (index >= 0) transforms.get(index).getInterpolation().setInterp(key.interp());
                    written[0]++;
                }
            }
        });

        LAST_APPLIED.clear();

        String summary = "Animasyon aktarildi: " + written[0] + " keyframe, tick " + (int) start + "-" + (int) end
            + (missing.isEmpty() ? "" : " | karakterde olmayan kemikler atlandi: " + String.join(", ", missing));

        this.status.label = IKey.constant(summary);
        this.reportSuccess(IKey.constant("Blockbuster animasyonu karaktere eklendi (model degismedi)."));
        this.applied.run();

        return summary;
    }

    private static void clearRange(KeyframeChannel<?> channel, float from, float to)
    {
        for (int i = channel.getKeyframes().size() - 1; i >= 0; i--)
        {
            float tick = channel.getKeyframes().get(i).getTick();

            if (tick >= from - 0.0001F && tick <= to + 0.0001F) channel.remove(i);
        }
    }

    public String importMotion(String text, boolean confirm)
    {
        CineBlockbusterImporter.Motion motion = CineBlockbusterImporter.motion(text);
        StringBuilder out = new StringBuilder(motion.summary());

        for (String warning : motion.warnings()) out.append("\nUYARI: ").append(warning);

        if (!confirm)
        {
            return "NOT APPLIED. Show this to the user and call again with confirm=true only after they agree.\n" + out + "\n\n" + MOTION_RISKS;
        }

        return this.applyImportedMotion(motion) + "\n" + out;
    }

    public String importMorph(String text, boolean confirm)
    {
        CineBlockbusterImporter.Result result = CineBlockbusterImporter.convert(text);
        StringBuilder out = new StringBuilder(result.summary());

        for (String warning : result.warnings()) out.append("\nUYARI: ").append(warning);

        if (!confirm)
        {
            return "NOT APPLIED. Show this to the user and call again with confirm=true only after they agree.\n" + out + "\n\n" + IMPORT_RISKS;
        }

        return this.applyImportedForm(result.form(), out.toString());
    }

    private void askClearAll()
    {
        if (this.replay == null)
        {
            this.reportError(IKey.constant("Once bir karakter sec."));
            return;
        }

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(
            IKey.constant("Her seyi temizle: " + this.replay.getName() + "?"),
            IKey.constant(CineClearAll.RISKS + "\n\nOnayliyor musun?"),
            (confirmed) ->
            {
                if (!confirmed)
                {
                    this.status.label = IKey.constant("Temizleme iptal edildi, hicbir sey silinmedi.");
                    return;
                }

                this.clearAllConfirmed();
            }
        );

        UIOverlay.addOverlay(this.getContext(), confirm, 420, 340);
    }

    public String clearAllConfirmed()
    {
        String summary = CineClearAll.clear(this.replay, this.film);

        LAST_APPLIED.clear();
        this.status.label = IKey.constant(summary);
        this.reportSuccess(IKey.constant(summary));
        this.applied.run();

        return summary;
    }

    private final List<String> messages = new ArrayList<>();
    private boolean failed;

    private void reportError(IKey message)
    {
        this.failed = true;
        this.messages.add("ERROR: " + message.get());
        if (this.getContext() != null) this.getContext().notifyError(message);
    }

    private void reportSuccess(IKey message)
    {
        this.messages.add(message.get());
        if (this.getContext() != null) this.getContext().notifySuccess(message);
    }

    private void reportInfo(IKey message)
    {
        this.messages.add(message.get());
        if (this.getContext() != null) this.getContext().notifyInfo(message);
    }

    public String runScript(String script, boolean apply)
    {
        this.messages.clear();
        this.failed = false;
        this.setPrompt(script);

        if (apply)
        {
            if (this.generate())
            {
                this.applied.run();
            }
        }
        else
        {
            this.validateInput();
        }

        String status = this.status == null || this.status.label == null ? "" : this.status.label.get();
        StringBuilder out = new StringBuilder(this.failed ? "ERROR\n" : "OK\n");

        for (String message : this.messages) out.append(message).append('\n');
        if (!status.isEmpty()) out.append("Status: ").append(status).append('\n');

        this.close();

        return out.toString().trim();
    }

    private void refreshStyleLibrary()
    {
        try
        {
            this.styleSamples = this.styleLibrary.listSamples();
            this.styleSamplesList.clear();
            this.styleSamplesList.add(this.styleSamples.stream().map(CineStyleLibrary.StyleSample::name).toList());
            this.updateStyleSummary();
        }
        catch (IOException exception)
        {
            this.styleSummary.label = IKey.constant("Could not read style library: " + exception.getMessage());
            if (this.status != null) this.status.label = IKey.constant("Style library error: " + exception.getMessage());
        }
    }

    private void updateStyleSummary()
    {
        List<CineStyleLibrary.StyleSample> selected = this.selectedStyleSamples();
        List<CineStyleLibrary.StyleSample> samples = selected.isEmpty() ? this.styleSamples : selected;
        if (samples.isEmpty())
        {
            this.styleSummary.label = IKey.constant("Style library is empty. Add a .txt or .json reference.");
            return;
        }

        CineStyleAnalyzer.StyleProfile profile = CineStyleAnalyzer.analyze(samples);
        String bones = profile.boneUseCounts().entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .limit(4)
            .map(Map.Entry::getKey)
            .reduce((a, b) -> a + ", " + b)
            .orElse("-");
        String easingNames = profile.easingCounts().keySet().stream().limit(4).reduce((a, b) -> a + ", " + b).orElse("-");
        String spacing = profile.averageKeyframeInterval() < 0D
            ? "n/a"
            : String.format(Locale.ROOT, "%.1f ticks", profile.averageKeyframeInterval());
        int keyframeCameraCount = profile.keyframeCameraCounts().values().stream().mapToInt(Integer::intValue).sum();
        int orbitCameraCount = profile.orbitCameraCounts().values().stream().mapToInt(Integer::intValue).sum();
        this.styleSummary.label = IKey.constant(
            "Analyzed " + profile.sampleCount() + " reference(s); bones: " + bones + "; easing: " + easingNames
                + "; camera keyframe/orbit: " + keyframeCameraCount + "/" + orbitCameraCount + "; avg interval: " + spacing
        );
    }

    private List<CineStyleLibrary.StyleSample> selectedStyleSamples()
    {
        List<String> names = this.styleSamplesList.selection.getItems();
        if (names.isEmpty()) return List.of();

        return this.styleSamples.stream().filter(sample -> names.contains(sample.name())).toList();
    }

    private void importStyleFile(Path path)
    {
        try
        {
            Path source = path.toAbsolutePath().normalize();
            Path destination = this.styleLibrary.getDirectory().resolve(path.getFileName()).toAbsolutePath().normalize();
            if (source.equals(destination))
            {
                this.refreshStyleLibrary();
                this.status.label = IKey.constant("Style reference is already in the library: " + path.getFileName());
                return;
            }
            this.styleLibrary.importFile(path, path.getFileName().toString());
            this.refreshStyleLibrary();
            this.status.label = IKey.constant("Imported style reference: " + path.getFileName());
        }
        catch (IOException exception)
        {
            this.status.label = IKey.constant("Could not import style reference: " + exception.getMessage());
        }
    }

    private void learnReference()
    {
        String content = this.prompt.getText();
        if (content == null || content.isBlank())
        {
            this.status.label = IKey.constant("Nothing to learn: the script is empty.");
            return;
        }

        String tag = this.learnTag.getText() == null ? "" : this.learnTag.getText().trim();
        if (tag.isEmpty())
        {
            this.status.label = IKey.constant("Enter a tag first (e.g. jump, sert zıplama).");
            return;
        }

        String safe = tag.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}_-]+", "_").replaceAll("^_+|_+$", "");
        if (safe.isEmpty()) safe = "ref";
        if (safe.length() > 40) safe = safe.substring(0, 40);

        String fileName = "learn_" + safe + "_" + System.currentTimeMillis() + ".txt";
        String body = content.stripLeading().startsWith("#tags:") ? content : "#tags: " + tag + "\n" + content;
        try
        {
            this.styleLibrary.addText(fileName, body);
            this.refreshStyleLibrary();
            this.status.label = IKey.constant("Learned reference \"" + tag + "\": " + fileName);
        }
        catch (IOException exception)
        {
            this.status.label = IKey.constant("Could not save reference: " + exception.getMessage());
        }
    }

    private void addStyleFromClipboard()
    {
        String content = Window.getClipboard();
        if (content == null || content.isBlank())
        {
            this.status.label = IKey.constant("Clipboard is empty.");
            return;
        }

        String extension = content.stripLeading().startsWith("{") || content.stripLeading().startsWith("[") ? ".json" : ".txt";
        String fileName = "clipboard_" + System.currentTimeMillis() + extension;
        try
        {
            this.styleLibrary.addText(fileName, content);
            this.refreshStyleLibrary();
            this.status.label = IKey.constant("Added clipboard reference: " + fileName);
        }
        catch (IOException exception)
        {
            this.status.label = IKey.constant("Could not save clipboard reference: " + exception.getMessage());
        }
    }

    private void deleteSelectedStyle()
    {
        List<CineStyleLibrary.StyleSample> selected = this.selectedStyleSamples();
        if (selected.isEmpty())
        {
            this.status.label = IKey.constant("Select a style reference to delete.");
            return;
        }

        try
        {
            for (CineStyleLibrary.StyleSample sample : selected) this.styleLibrary.delete(sample.name());
            this.refreshStyleLibrary();
            this.status.label = IKey.constant("Deleted " + selected.size() + " style reference(s).");
        }
        catch (IOException exception)
        {
            this.status.label = IKey.constant("Could not delete style reference: " + exception.getMessage());
        }
    }

    private void copyStylePrompt()
    {
        List<CineStyleLibrary.StyleSample> selected = this.selectedStyleSamples();
        List<CineStyleLibrary.StyleSample> samples = selected.isEmpty() ? this.styleSamples : selected;
        Window.setClipboard(CineStyleAnalyzer.buildAIPrompt(samples, this.environmentSummary) + "\n\n" + CineGuide.build(this.replay));
        this.status.label = IKey.constant("CineBar style prompt copied (" + samples.size() + " reference(s)).");
    }

    private void scanEnvironment()
    {
        if (this.replay == null)
        {
            this.status.label = IKey.constant("Select a replay before scanning the environment.");
            return;
        }

        double[] position = CineMovementEngine.position(this.replay, this.startTick);
        this.environmentSummary = CineWorldScanner.describeEnvironment(position[0], position[1], position[2], (float) position[3]);
        String shortSummary = this.environmentSummary.replaceAll("\\s+", " ");
        if (shortSummary.length() > 150) shortSummary = shortSummary.substring(0, 147) + "...";
        this.status.label = IKey.constant("Environment: " + shortSummary);
    }

    private boolean generate()
    {
        boolean segment = this.segmentScript != null;

        if (!segment)
        {
            if (CineBlockbusterImporter.looksLikeMorph(this.prompt.getText()))
            {
                this.askImportMotion(this.prompt.getText());

                return false;
            }

            if (hasActorDirective(this.prompt.getText()))
            {
                return this.generateActors(this.prompt.getText());
            }

            String natural = CinePresets.fromNaturalLanguage(this.prompt.getText());
            if (natural != null && !this.prompt.getText().contains("(") && !this.prompt.getText().contains("@"))
            {
                this.setPrompt(natural);
                return this.generate();
            }
        }

        if (this.replay == null)
        {
            this.reportError(IKey.constant("Select a replay before generating poses."));

            return false;
        }

        Form form = this.replay.form.get();
        IPosedForm posedForm = form instanceof IPosedForm value ? value : null;

        String input = segment ? this.segmentScript : this.prompt.getText();
        List<AnimationCommand> commands = new ArrayList<>();
        List<TickBlock> blocks = new ArrayList<>();
        List<PendingAction> pendingActions = new ArrayList<>();
        TickBlock currentBlock = null;
        Motion motion = null;
        boolean degrees = false;
        boolean absolute = false;
        double speed = 1D;
        double offset = 0D;
        boolean cameraRelative = true;
        boolean autoAtmosphere = true;
        Map<String, String> variables = new HashMap<>();
        int lineNumber = 0;

        try
        {
            for (String line : input.split("\\R", -1))
            {
                lineNumber++;
                String uncommented = stripComment(line).trim();

                if (uncommented.isEmpty())
                {
                    continue;
                }

                if (uncommented.startsWith("#"))
                {
                    String directive = uncommented.substring(1).replaceAll("\\s+", "").toLowerCase(Locale.ROOT);

                    if (directive.equals("units=deg") || directive.equals("units=degrees")) degrees = true;
                    else if (directive.equals("units=rad") || directive.equals("units=radians")) degrees = false;
                    else if (directive.equals("mode=absolute")) absolute = true;
                    else if (directive.equals("mode=relative")) absolute = false;
                    else if (directive.startsWith("speed="))
                    {
                        speed = directiveNumber(directive.substring(6), lineNumber);
                        if (speed <= 0D) throw new ParseException(lineNumber, "speed must be greater than zero");
                    }
                    else if (directive.startsWith("offset=")) offset = directiveNumber(directive.substring(7), lineNumber);
                    else if (directive.equals("atmosphere=off") || directive.equals("atmosfer=off")) autoAtmosphere = false;
                    else if (directive.equals("atmosphere=auto") || directive.equals("atmosfer=auto")) autoAtmosphere = true;
                    else if (directive.equals("camera=relative")) cameraRelative = true;
                    else if (directive.equals("camera=absolute") || directive.equals("camera=world")) cameraRelative = false;
                    else throw new ParseException(lineNumber, "unknown directive '" + uncommented + "' (use #units=deg|rad, #mode=absolute|relative, #camera=relative|absolute, #speed=, #offset=)");

                    continue;
                }

                if (uncommented.startsWith("@"))
                {
                    TickBlockHeader header = parseTickHeader(uncommented.substring(1).trim(), lineNumber, easingAt(this.easing.getCurrentFirst()));
                    currentBlock = new TickBlock(header.tick * (float) speed, header.easing, new ArrayList<>(), new ArrayList<>());
                    blocks.add(currentBlock);

                    if (header.inlineName != null)
                    {
                        try
                        {
                            currentBlock.actions.add(new PendingAction(CineItemCatalog.parse(header.inlineName, lineNumber), currentBlock.tick, lineNumber));
                        }
                        catch (IllegalArgumentException exception)
                        {
                            throw new ParseException(lineNumber, exception.getMessage().replaceFirst("^Line \\d+: ", ""));
                        }
                    }

                    continue;
                }

                for (String statement : splitStatements(uncommented))
                {
                    String text = statement.trim();

                    if (text.isEmpty())
                    {
                        continue;
                    }

                    EasingUpdate easingUpdate = parseEasingCommand(text, lineNumber);
                    if (easingUpdate != null)
                    {
                        if (currentBlock == null) throw new ParseException(lineNumber, "easing commands must be inside an @tick block");
                        applyEasingUpdate(currentBlock, easingUpdate, easingAt(this.easing.getCurrentFirst()));
                        continue;
                    }

                    if (text.toLowerCase(Locale.ROOT).startsWith("let "))
                    {
                        int equals = text.indexOf('=');
                        if (equals < 5) throw new ParseException(lineNumber, "expected 'let name = expression'");
                        String name = text.substring(4, equals).trim().toLowerCase(Locale.ROOT);
                        if (!name.matches("[a-z][a-z0-9_]*")) throw new ParseException(lineNumber, "invalid variable name");
                        try
                        {
                            String expression = text.substring(equals + 1).trim();
                            variables.put(name, expression);
                        }
                        catch (ParseException exception)
                        {
                            throw exception;
                        }
                        continue;
                    }

                    CineItemCatalog.Action action;
                    try
                    {
                        action = CineItemCatalog.parse(text, lineNumber);
                    }
                    catch (IllegalArgumentException exception)
                    {
                        throw new ParseException(lineNumber, exception.getMessage().replaceFirst("^Line \\d+: ", ""));
                    }
                    if (action != null)
                    {
                        PendingAction pending = new PendingAction(action, currentBlock == null ? 0F : currentBlock.tick, lineNumber);
                        if (currentBlock == null) pendingActions.add(pending);
                        else currentBlock.actions.add(pending);
                        continue;
                    }

                    AnimationCommand command;

                    if (startsWithCommand(text))
                    {
                        command = new CommandParser(text, lineNumber, variables).parse();
                    }
                    else
                    {
                        Motion promptMotion = motionFromPrompt(text);

                        if (promptMotion != null)
                        {
                            if (currentBlock != null)
                            {
                                throw new ParseException(lineNumber, "semantic poses and motions cannot be used inside @tick blocks");
                            }

                            motion = promptMotion;

                            continue;
                        }

                        command = new CommandParser(text, lineNumber, variables).parse();
                    }

                    if (currentBlock != null)
                    {
                        currentBlock.commands.add(command);
                    }
                    else
                    {
                        commands.add(command);
                    }
                }
            }

            if (!blocks.isEmpty() && (!commands.isEmpty() || motion != null || !pendingActions.isEmpty()))
            {
                throw new ParseException(1, "when @tick blocks are used, every command must be inside an @tick block");
            }
        }
        catch (ParseException exception)
        {
            this.reportError(IKey.constant("Line " + exception.line + ": " + exception.getMessage()));

            return false;
        }

        boolean hasPoseBlocks = blocks.stream().anyMatch(block -> !block.commands.isEmpty());
        boolean hasPoseCommands = !commands.isEmpty() || motion != null || hasPoseBlocks;
        if (!hasPoseBlocks && commands.isEmpty() && motion == null && pendingActions.isEmpty() && blocks.stream().allMatch(block -> block.actions.isEmpty()))
        {
            if (segment)
            {
                return true;
            }

            String translated = CinePresets.fromNaturalLanguage(input);
            if (translated != null)
            {
                this.setPrompt(translated);
                return this.generate();
            }
            this.reportError(IKey.constant("Enter a motion, pose, item, particle or camera command."));

            return false;
        }

        List<PendingAction> formReplacements = new ArrayList<>();
        for (PendingAction pending : pendingActions) if (CineItemCatalog.isFormReplaceAction(pending.action)) formReplacements.add(pending);
        for (TickBlock block : blocks) for (PendingAction pending : block.actions) if (CineItemCatalog.isFormReplaceAction(pending.action)) formReplacements.add(pending);

        for (PendingAction pending : formReplacements)
        {
            try
            {
                CineItemCatalog.apply(this.replay, this.film, pending.action, this.startTick + (float) offset + pending.tick);
            }
            catch (RuntimeException exception)
            {
                this.reportError(IKey.constant("Line " + pending.line + ": " + exception.getMessage()));
                return false;
            }
        }

        if (!formReplacements.isEmpty())
        {
            form = this.replay.form.get();
            posedForm = form instanceof IPosedForm value ? value : null;
        }

        if (hasPoseCommands && posedForm == null)
        {
            this.reportError(IKey.constant("The selected replay does not have a pose track."));
            return false;
        }

        Pose basePose = posedForm == null ? null : posedForm.getPose().get();
        Pose source = this.poseTrack.equals("pose_overlay") || basePose == null ? new Pose() : basePose.copy();
        List<String> bones = form == null ? new ArrayList<>() : new ArrayList<>(FormUtilsClient.getBones(form));

        if (bones.isEmpty())
        {
            bones.addAll(source.transforms.keySet());
        }

        if (bones.isEmpty() && form instanceof MobForm mobForm && CineMobCatalog.isHumanoid(mobForm.mobID.get()))
        {
            bones.addAll(CineMobCatalog.defaultHumanoidBones());
        }

        List<AnimationCommand> allCommands = new ArrayList<>(commands);

        for (TickBlock block : blocks)
        {
            allCommands.addAll(block.commands);
        }

        Map<AnimationCommand, String> resolvedBones = new HashMap<>();

        for (AnimationCommand command : allCommands)
        {
            String bone = resolveBone(command.bone, bones);

            if (bone == null)
            {
                this.reportError(IKey.constant(
                    "Line " + command.line + ": bone '" + command.bone + "' was not found. Available: " + abbreviate(bones)
                ));

                return false;
            }

            resolvedBones.put(command, bone);
        }

        dropShadowedCommands(commands, resolvedBones);
        for (TickBlock block : blocks) dropShadowedCommands(block.commands, resolvedBones);

        List<TickBlock> poseBlocks = blocks.stream().filter(block -> !block.commands.isEmpty()).toList();
        boolean keyframeMode = !poseBlocks.isEmpty();
        int frames = keyframeMode ? poseBlocks.size() : Math.max(1, Math.min(MAX_FRAMES, (int) this.length.getValue()));
        Pose initialPose = source;
        String formPath = form == null ? "" : FormUtils.getPath(form);
        IInterp interpolation = easingAt(this.easing.getCurrentFirst());
        Map<AnimationCommand, float[][]> valuesByCommand = new HashMap<>();

        try
        {
            if (keyframeMode)
            {
                for (TickBlock block : poseBlocks)
                {
                    for (AnimationCommand command : block.commands)
                    {
                        valuesByCommand.put(command, new float[][] {evaluate(command, block.tick / 20D * speed)});
                    }
                }
            }
            else
            {
                for (AnimationCommand command : commands)
                {
                    float[][] values = new float[frames][];

                    for (int frame = 0; frame < frames; frame++)
                    {
                        values[frame] = evaluate(command, frame / 20D * speed);
                    }

                    valuesByCommand.put(command, values);
                }
            }
        }
        catch (ParseException exception)
        {
            this.reportError(IKey.constant("Line " + exception.line + ": " + exception.getMessage()));

            return false;
        }

        int[] inserted = {0};
        final Motion finalMotion = motion;
        final boolean finalDegrees = degrees;
        final boolean finalAbsolute = absolute;
        final float finalOffset = (float) offset;
        final String finalPoseTrack = this.poseTrack;
        final Form finalForm = form;

        if (hasPoseCommands) BaseValue.edit(this.replay.properties, properties ->
        {
            @SuppressWarnings("unchecked")
            KeyframeChannel<Pose> channel = (KeyframeChannel<Pose>) properties.getOrCreate(
                finalForm,
                TrackId.property(formPath, finalPoseTrack)
            );

            if (channel == null)
            {
                return;
            }

            if (this.clearRange.getValue())
            {
                float from = this.startTick + finalOffset;
                float to = this.startTick + finalOffset + frames - 1;

                if (keyframeMode)
                {
                    from = Float.MAX_VALUE;
                    to = -Float.MAX_VALUE;

                    for (TickBlock block : poseBlocks)
                    {
                        from = Math.min(from, this.startTick + finalOffset + block.tick);
                        to = Math.max(to, this.startTick + finalOffset + block.tick);
                    }
                }

                clearKeyframes(channel, from, to);
            }

            if (keyframeMode)
            {
                Pose previous = null;

                for (TickBlock block : poseBlocks)
                {
                    Pose pose = finalAbsolute ? (previous == null ? new Pose() : previous.copy()) : initialPose.copy();

                    for (AnimationCommand command : block.commands)
                    {
                        applyCommand(pose.getOrCreate(resolvedBones.get(command)), command, valuesByCommand.get(command)[0], finalAbsolute, finalDegrees);
                    }

                    CineEasingSpec spec = block.easing == null ? CineEasingSpec.of(interpolation) : block.easing;
                    insertPose(channel, this.startTick + finalOffset + block.tick, pose, spec);
                    inserted[0]++;
                    previous = pose;
                }

                return;
            }

            for (int frame = 0; frame < frames; frame++)
            {
                float t = frames == 1 ? 0F : frame / (float) (frames - 1);
                boolean resetPose = finalMotion == Motion.SIT || finalMotion == Motion.STAND || finalMotion == Motion.IDLE || finalMotion == Motion.CROUCH || finalMotion == Motion.WAVE;
                Pose pose = resetPose ? new Pose() : initialPose.copy();

                if (finalMotion != null)
                {
                    applyMotion(pose, finalMotion, (float) (Math.PI * 2D * t), bones);
                }

                for (AnimationCommand command : commands)
                {
                    applyCommand(pose.getOrCreate(resolvedBones.get(command)), command, valuesByCommand.get(command)[frame], finalAbsolute, finalDegrees);
                }

                insertPose(channel, this.startTick + finalOffset + frame, pose, CineEasingSpec.of(interpolation));
                inserted[0]++;
            }

            if ((this.loop.getValue() || finalMotion == Motion.WAVE) && frames > 1)
            {
                float sourceEnd = this.startTick + finalOffset + frames - 1;

                channel.putLoop(new KeyframeLoop(
                    UUID.randomUUID().toString(),
                    this.startTick + finalOffset,
                    sourceEnd,
                    sourceEnd + frames - 1
                ));
            }
        });

        if (hasPoseCommands && inserted[0] == 0)
        {
            this.reportError(IKey.constant("Could not create a pose keyframe channel for this replay."));

            return false;
        }

        try
        {
            resolveActionBones(pendingActions, bones);
            for (TickBlock block : blocks) resolveActionBones(block.actions, bones);
        }
        catch (ParseException exception)
        {
            this.reportError(IKey.constant("Line " + exception.line + ": " + exception.getMessage()));
            return false;
        }

        if (autoAtmosphere) addTorchAtmosphere(pendingActions, blocks);

        List<CineItemCatalog.Action> allActions = new ArrayList<>();
        for (PendingAction action : pendingActions) allActions.add(action.action);
        for (TickBlock block : blocks) for (PendingAction action : block.actions) allActions.add(action.action);
        if (this.clearRange.getValue() && this.film != null)
        {
            float cameraFrom = Float.MAX_VALUE;
            float cameraTo = -Float.MAX_VALUE;
            for (PendingAction pending : pendingActions)
            {
                float span = cameraSpan(pending.action);
                if (span >= 0F)
                {
                    float from = this.startTick + finalOffset + pending.tick;
                    cameraFrom = Math.min(cameraFrom, from);
                    cameraTo = Math.max(cameraTo, from + span);
                }
            }
            for (TickBlock block : blocks)
            {
                for (PendingAction pending : block.actions)
                {
                    float span = cameraSpan(pending.action);
                    if (span >= 0F)
                    {
                        float from = this.startTick + finalOffset + pending.tick;
                        cameraFrom = Math.min(cameraFrom, from);
                        cameraTo = Math.max(cameraTo, from + span);
                    }
                }
            }
            if (cameraFrom != Float.MAX_VALUE)
            {
                CineItemCatalog.clearGeneratedCameraClips(this.film, cameraFrom, cameraTo);
            }
        }
        try
        {
            CineItemCatalog.prepare(this.replay, allActions);
        }
        catch (RuntimeException exception)
        {
            this.reportError(IKey.constant("Particle: " + exception.getMessage()));
            return false;
        }

        if (this.clearRange.getValue())
        {
            float scriptEnd = keyframeMode ? 0F : frames;
            List<PendingAction> everything = new ArrayList<>(pendingActions);

            for (TickBlock block : blocks)
            {
                scriptEnd = Math.max(scriptEnd, block.tick);
                everything.addAll(block.actions);
            }

            for (PendingAction pending : everything)
            {
                CineItemCatalog.Action action = pending.action;
                float span = action.kind().startsWith("world:") ? CineWorldActions.span(action) : 0F;
                String duration = action.options().get("duration");

                if (duration != null)
                {
                    try { span = Math.max(span, Float.parseFloat(duration)); } catch (NumberFormatException ignored) {}
                }

                scriptEnd = Math.max(scriptEnd, pending.tick + span);
            }

            float from = this.startTick + finalOffset;

            CineItemCatalog.clearParticles(this.replay, from, from + scriptEnd + 1F, CineItemCatalog.tags(allActions));
            CineWorldActions.clear(this.replay, from, from + scriptEnd + 1F);
        }

        List<PendingAction> ordered = new ArrayList<>(pendingActions);
        for (TickBlock block : blocks) ordered.addAll(block.actions);
        List<PendingAction> cameras = ordered.stream().filter(a -> a.action.kind().startsWith("camera:")).toList();
        ordered.removeIf(a -> a.action.kind().startsWith("camera:"));
        ordered.addAll(cameras);

        CineItemCatalog.cameraRelative = cameraRelative;

        for (PendingAction action : ordered)
        {
            if (CineItemCatalog.isFormReplaceAction(action.action)) continue;

            try
            {
                CineItemCatalog.apply(this.replay, this.film, action.action, this.startTick + finalOffset + action.tick);
            }
            catch (RuntimeException exception)
            {
                this.reportError(IKey.constant("Line " + action.line + ": " + exception.getMessage()));
                return false;
            }
        }

        if (!segment)
        {
            remember(input.trim());
            LAST_APPLIED.clear();
        }

        if (hasPoseCommands) LAST_APPLIED.add("pose");
        for (CineItemCatalog.Action action : allActions)
        {
            String kind = action.kind();

            if (kind.startsWith("particle") || kind.equals("prop")) LAST_APPLIED.add("particle");
            else if (kind.startsWith("move:") || kind.equals("item") || kind.equals("hide_item")) LAST_APPLIED.add("replay");
            else if (kind.startsWith("camera:")) LAST_APPLIED.add("camera");
            else if (kind.startsWith("world:")) LAST_APPLIED.add("world");
            else if (kind.equals("form:name") || kind.equals("form:char") || kind.equals("form:mob")) LAST_APPLIED.add("form");
            else if (kind.startsWith("cinema:")) LAST_APPLIED.add("camera");
            else if (kind.startsWith("multi:") || kind.startsWith("block:")) LAST_APPLIED.add("multi");
            else if (kind.startsWith("damage:")) LAST_APPLIED.add("replay");
        }

        long world = allActions.stream().filter(a -> a.kind().startsWith("world:")).count();
        this.status.label = IKey.constant("Applied: " + (LAST_APPLIED.isEmpty() ? "nothing" : String.join(", ", LAST_APPLIED)) + "."
            + (world > 0 ? " " + world + " world action(s) (blocks/sounds/time) run when the film PLAYS, not while scrubbing." : ""));
        if (world > 0)
        {
            this.reportInfo(IKey.constant(world + " dünya aksiyonu eklendi (blok/ses/saat). Filmi oynatınca (Play) çalışır."));
        }

        return true;
    }

    private static void addTorchAtmosphere(List<PendingAction> pendingActions, List<TickBlock> blocks)
    {
        List<PendingAction> all = new ArrayList<>(pendingActions);
        for (TickBlock block : blocks) all.addAll(block.actions);

        for (PendingAction pending : all)
        {
            String kind = pending.action.kind();

            if (kind.equals("world:time") || kind.equals("world:weather") || kind.equals("world:atmosphere")) return;
        }

        PendingAction light = null;
        String slot = null;

        for (PendingAction pending : all)
        {
            String value = pending.action.value() == null ? "" : pending.action.value().toLowerCase(Locale.ROOT);

            if (pending.action.kind().equals("item") && (value.contains("torch") || value.contains("lantern") || value.contains("fener") || value.contains("mesale") || value.contains("meşale")))
            {
                if (light == null || pending.tick < light.tick)
                {
                    light = pending;
                    slot = pending.action.target();
                }
            }
        }

        if (light == null) return;

        PendingAction putAway = null;

        for (PendingAction pending : all)
        {
            String kind = pending.action.kind();

            if (pending.tick > light.tick && (kind.equals("hide_item") || kind.equals("item")) && java.util.Objects.equals(pending.action.target(), slot)
                && (putAway == null || pending.tick < putAway.tick))
            {
                putAway = pending;
            }
        }

        insertAction(pendingActions, blocks, new PendingAction(new CineItemCatalog.Action("world:atmosphere", "night", "", new double[0]), light.tick, light.line));

        if (putAway != null)
        {
            insertAction(pendingActions, blocks, new PendingAction(new CineItemCatalog.Action("world:time", String.valueOf(CineWorldActions.worldTime()), "", new double[0]), putAway.tick, putAway.line));
        }
    }

    private static void insertAction(List<PendingAction> pendingActions, List<TickBlock> blocks, PendingAction action)
    {
        for (TickBlock block : blocks)
        {
            if (block.tick == action.tick)
            {
                block.actions.add(action);
                return;
            }
        }

        pendingActions.add(action);
    }

    private static void resolveActionBones(List<PendingAction> actions, List<String> bones)
    {
        if (bones.isEmpty()) return;

        for (int i = 0; i < actions.size(); i++)
        {
            PendingAction pending = actions.get(i);
            CineItemCatalog.Action action = pending.action;
            String kind = action.kind();
            String target = action.target() == null ? "" : action.target().trim();

            if (target.isEmpty() || target.equalsIgnoreCase("root") || target.equals("all") || target.equals("*"))
            {
                if (target.equalsIgnoreCase("root")) actions.set(i, new PendingAction(action.withTarget(""), pending.tick, pending.line));
                continue;
            }

            if (kind.equals("particle"))
            {
                String bone = resolveBone(target, bones);

                if (bone == null)
                {
                    throw new ParseException(pending.line, "particle bone '" + target + "' was not found. Available: " + abbreviate(bones));
                }

                actions.set(i, new PendingAction(action.withTarget(bone), pending.tick, pending.line));
            }
            else if (kind.equals("particle_stop") || kind.equals("particle_hide") || kind.equals("particle_show"))
            {
                if (target.contains(":") || CineParticleLibrary.preset(target.replaceFirst("^ai_", "")) != null) continue;

                String bone = resolveBone(target, bones);

                if (bone != null && !bone.equals(target))
                {
                    boolean same = target.equals(action.value());

                    actions.set(i, new PendingAction(new CineItemCatalog.Action(kind, same ? bone : action.value(), bone, action.values(), action.options()), pending.tick, pending.line));
                }
            }
        }
    }

    private static float cameraSpan(CineItemCatalog.Action action)
    {
        if (action.kind().startsWith("camera:")) return (float) action.values()[0];
        if (action.kind().startsWith("cinema:") && !action.kind().equals("cinema:marker"))
        {
            return CineCameraEngine.span(CineCameraEngine.parse(action.value()));
        }

        return -1F;
    }

    private static boolean hasActorDirective(String text)
    {
        for (String line : text.split("\\R", -1))
        {
            if (ACTOR_DIRECTIVE.matcher(stripComment(line).trim()).matches()) return true;
        }

        return false;
    }

    private static boolean isSelfActor(String name)
    {
        String lower = name.toLowerCase(Locale.ROOT);

        return lower.equals("default") || lower.equals("self") || lower.equals("me") || lower.equals("main") || lower.equals("selected");
    }

    private static String actorName(String raw)
    {
        String name = raw == null ? "" : raw.trim();

        if (name.length() >= 2 && (name.charAt(0) == '"' || name.charAt(0) == '\'') && name.charAt(name.length() - 1) == name.charAt(0))
        {
            name = name.substring(1, name.length() - 1).trim();
        }

        return name;
    }

    private boolean generateActors(String input)
    {
        String[] lines = input.split("\\R", -1);
        int[] owner = new int[lines.length];
        List<String> targets = new ArrayList<>();
        List<Integer> targetLines = new ArrayList<>();
        int current = 0;

        targets.add(null);
        targetLines.add(0);

        for (int i = 0; i < lines.length; i++)
        {
            String text = stripComment(lines[i]).trim();
            java.util.regex.Matcher matcher = ACTOR_DIRECTIVE.matcher(text);

            if (matcher.matches())
            {
                String name = actorName(matcher.group(1));

                if (name.isEmpty())
                {
                    this.reportError(IKey.constant("Line " + (i + 1) + ": expected '@actor <nickname>' (or '@actor default' for the selected character)"));
                    return false;
                }

                targets.add(isSelfActor(name) ? null : name);
                targetLines.add(i + 1);
                current = targets.size() - 1;
                owner[i] = -2;
                continue;
            }

            owner[i] = current == 0 && text.startsWith("#") ? -1 : current;
        }

        Replay selected = this.replay;
        List<String> names = new ArrayList<>();

        LAST_APPLIED.clear();

        try
        {
            for (int s = 0; s < targets.size(); s++)
            {
                StringBuilder script = new StringBuilder();
                boolean content = false;

                for (int i = 0; i < lines.length; i++)
                {
                    boolean mine = owner[i] == s;

                    if (i > 0) script.append('\n');
                    if (mine || owner[i] == -1) script.append(lines[i]);

                    String text = stripComment(lines[i]).trim();

                    if (mine && !text.isEmpty() && !text.startsWith("#")) content = true;
                }

                if (!content) continue;

                String name = targets.get(s);
                Replay target = name == null ? selected : CineMultiActorEngine.findActor(this.film, name);

                if (target == null)
                {
                    this.reportError(IKey.constant(name == null
                        ? "Select a replay for the lines before the first @actor."
                        : "Line " + targetLines.get(s) + ": actor '" + name + "' was not found. Create it first with spawnActor(\"" + name + "\") above this line, or check the name."));
                    return false;
                }

                this.replay = target;
                this.segmentScript = script.toString();

                if (!this.generate())
                {
                    return false;
                }

                names.add(target.getName());
            }
        }
        finally
        {
            this.replay = selected;
            this.segmentScript = null;
        }

        remember(input.trim());
        this.status.label = IKey.constant("Applied to " + names.size() + " character(s) [" + String.join(", ", names) + "]: "
            + (LAST_APPLIED.isEmpty() ? "nothing" : String.join(", ", LAST_APPLIED)) + ".");

        return true;
    }

    private void validateInput()
    {
        if (CineBlockbusterImporter.looksLikeMorph(this.prompt.getText()))
        {
            try
            {
                CineBlockbusterImporter.Motion motion = CineBlockbusterImporter.motion(this.prompt.getText());

                this.status.label = IKey.constant("Blockbuster kodu algilandi: " + motion.summary().replace('\n', ' ')
                    + (motion.warnings().isEmpty() ? "" : " | " + motion.warnings().size() + " uyari") + ". Apply: sadece animasyon karaktere eklenir (onay ister).");
                this.reportInfo(IKey.constant("Blockbuster kodu: Apply ile animasyon mevcut karaktere eklenir, model degismez."));
            }
            catch (RuntimeException e)
            {
                this.reportError(IKey.constant(e.getMessage()));
            }

            return;
        }

        int commands = 0;
        int lineNumber = 0;
        boolean inTickBlock = false;
        java.util.Set<String> spawned = new java.util.HashSet<>();

        try
        {
            for (String line : this.prompt.getText().split("\\R", -1))
            {
                lineNumber++;
                String text = stripComment(line).trim();
                java.util.regex.Matcher actor = ACTOR_DIRECTIVE.matcher(text);
                if (actor.matches())
                {
                    String name = actorName(actor.group(1));
                    if (name.isEmpty()) throw new ParseException(lineNumber, "expected '@actor <nickname>' (or '@actor default')");
                    if (!isSelfActor(name) && !spawned.contains(name.toLowerCase(Locale.ROOT)) && CineMultiActorEngine.findActor(this.film, name) == null)
                    {
                        throw new ParseException(lineNumber, "actor '" + name + "' is not in the film; add spawnActor(\"" + name + "\") above this line");
                    }
                    continue;
                }
                if (text.startsWith("@"))
                {
                    if (text.regionMatches(true, 0, "@tick", 0, 5))
                    {
                        TickBlockHeader header = parseTickHeader(text.substring(1).trim(), lineNumber, easingAt(this.easing.getCurrentFirst()));
                        inTickBlock = true;
                        if (header.inlineName != null)
                        {
                            CineItemCatalog.Action nameAction = CineItemCatalog.parse(header.inlineName, lineNumber);
                            if (nameAction != null && nameAction.kind().equals("form:name"))
                            {
                                spawned.add(nameAction.value().toLowerCase(Locale.ROOT));
                            }
                            commands++;
                        }
                    }
                    continue;
                }
                if (text.isEmpty() || text.startsWith("#")) continue;
                for (String statement : splitStatements(text))
                {
                    if (statement.isBlank()) continue;

                    EasingUpdate easingUpdate = parseEasingCommand(statement.trim(), lineNumber);
                    if (easingUpdate != null)
                    {
                        if (!inTickBlock) throw new ParseException(lineNumber, "easing commands must be inside an @tick block");
                        commands++;
                        continue;
                    }

                    java.util.regex.Matcher postfx = POSTFX_CALL.matcher(statement.trim());
                    if (postfx.lookingAt())
                    {
                        String effectId = postfx.group(1) != null ? postfx.group(1) : postfx.group(2) != null ? postfx.group(2) : postfx.group(3).trim();

                        if (PostEffect.get(effectId) == null && PostEffect.get(effectId.toLowerCase(Locale.ROOT)) == null)
                        {
                            throw new ParseException(lineNumber, "postfx: unknown post effect '" + effectId + "' (PostEffect has " + PostEffect.all().size() + " effects, e.g. speed_lines, glitch, toon_shading, underwater, night_vision)");
                        }
                    }

                    CineItemCatalog.Action parsed = CineItemCatalog.parse(statement, lineNumber);
                    if (parsed != null && (parsed.kind().equals("multi:spawnactor") || parsed.kind().equals("multi:actorlabel")))
                    {
                        java.util.List<String> spawnArgs = CineMultiActorEngine.parse(parsed.value()).args();
                        if (!spawnArgs.isEmpty()) spawned.add(actorName(spawnArgs.get(0)).toLowerCase(Locale.ROOT));
                    }

                    if (parsed != null && parsed.kind().equals("form:name"))
                    {
                        spawned.add(parsed.value().toLowerCase(Locale.ROOT));
                    }
                    if (parsed == null)
                    {
                        if (!startsWithCommand(statement) && motionFromPrompt(statement) == null)
                        {
                            throw new ParseException(lineNumber, "unrecognized command");
                        }
                        if (startsWithCommand(statement)) new CommandParser(statement, lineNumber, Map.of()).parse();
                    }
                    commands++;
                }
            }
            this.reportSuccess(IKey.constant("Dry run: " + commands + " command(s); no changes applied."));
            this.status.label = IKey.constant("Valid: " + commands + " command(s); no changes applied.");
        }
        catch (ParseException exception)
        {
            this.reportError(IKey.constant("Line " + exception.line + ": " + exception.getMessage()));
            this.status.label = IKey.constant("Error on line " + exception.line + ": " + exception.getMessage());
        }
        catch (IllegalArgumentException exception)
        {
            this.reportError(IKey.constant(exception.getMessage()));
            this.status.label = IKey.constant("Error: " + exception.getMessage());
        }
    }

    private static TickBlockHeader parseTickHeader(String raw, int line, IInterp defaultInterp)
    {
        List<String> parts = splitHeaderTokens(raw, line);
        String inlineName = null;

        if (parts.size() >= 3 && CineItemCatalog.isNameShorthand(parts.get(parts.size() - 1)))
        {
            inlineName = parts.remove(parts.size() - 1);
        }

        if (parts.size() < 2 || !parts.get(0).equalsIgnoreCase("tick"))
        {
            throw new ParseException(line, "expected '@tick <number> [easing] [shift=...] [v1=...]'");
        }

        float tick;

        try
        {
            tick = Float.parseFloat(parts.get(1));
        }
        catch (NumberFormatException exception)
        {
            throw new ParseException(line, "'" + parts.get(1) + "' is not a valid tick number");
        }

        if (!Float.isFinite(tick) || tick < 0F)
        {
            throw new ParseException(line, "tick must be zero or positive");
        }

        CineEasingSpec easing = null;

        if (parts.size() > 2)
        {
            String expression = String.join(" ", parts.subList(2, parts.size()));

            if (expression.matches("(?i)^(?:shift|motionshift|speed|v[1-4])\\s*=.*"))
            {
                expression = defaultInterp.getKey() + " " + expression;
            }

            try
            {
                easing = CineEasingSpec.parse(expression);
            }
            catch (IllegalArgumentException exception)
            {
                throw new ParseException(line, exception.getMessage());
            }
        }

        return new TickBlockHeader(tick, easing, inlineName);
    }

    private static List<String> splitHeaderTokens(String raw, int line)
    {
        List<String> tokens = new ArrayList<>();
        int depth = 0;
        int start = -1;

        for (int i = 0; i < raw.length(); i++)
        {
            char character = raw.charAt(i);

            if (Character.isWhitespace(character) && depth == 0)
            {
                if (start >= 0)
                {
                    tokens.add(raw.substring(start, i));
                    start = -1;
                }
                continue;
            }

            if (start < 0) start = i;
            if (character == '(') depth++;
            else if (character == ')')
            {
                depth--;
                if (depth < 0) throw new ParseException(line, "unexpected ')' in @tick header");
            }
        }

        if (start >= 0) tokens.add(raw.substring(start));
        if (depth != 0) throw new ParseException(line, "unclosed parentheses in @tick header");

        return tokens;
    }

    private static EasingUpdate parseEasingCommand(String text, int line)
    {
        int open = text.indexOf('(');
        if (open <= 0) return null;

        String name = text.substring(0, open).trim();
        boolean easing = name.equalsIgnoreCase("easing") || name.equalsIgnoreCase("interp");
        boolean shift = name.equalsIgnoreCase("shift") || name.equalsIgnoreCase("motionShift");
        if (!easing && !shift) return null;

        int close = matchingParenthesis(text, open, line);
        if (close != text.length() - 1) throw new ParseException(line, "unexpected text after " + name + "(...)");

        String argument = text.substring(open + 1, close).trim();
        try
        {
            return shift
                ? new EasingUpdate(null, CineEasingSpec.parseShift(argument))
                : new EasingUpdate(CineEasingSpec.parse(argument), null);
        }
        catch (IllegalArgumentException exception)
        {
            throw new ParseException(line, exception.getMessage());
        }
    }

    private static int matchingParenthesis(String text, int open, int line)
    {
        int depth = 0;

        for (int i = open; i < text.length(); i++)
        {
            char character = text.charAt(i);
            if (character == '(') depth++;
            else if (character == ')')
            {
                depth--;
                if (depth == 0) return i;
            }
        }

        throw new ParseException(line, "unclosed parentheses");
    }

    private static void applyEasingUpdate(TickBlock block, EasingUpdate update, IInterp defaultInterp)
    {
        CineEasingSpec current = block.easing == null ? CineEasingSpec.of(defaultInterp) : block.easing;

        if (update.motionShift != null)
        {
            block.easing = current.withMotionShift(update.motionShift);
            return;
        }

        CineEasingSpec parsed = update.spec;
        block.easing = new CineEasingSpec(
            parsed.interp(),
            parsed.v1() == null ? current.v1() : parsed.v1(),
            parsed.v2() == null ? current.v2() : parsed.v2(),
            parsed.v3() == null ? current.v3() : parsed.v3(),
            parsed.v4() == null ? current.v4() : parsed.v4(),
            parsed.motionShift() == null ? current.motionShift() : parsed.motionShift()
        );
    }

    public void setScript(String text)
    {
        String previous = this.prompt.getText();

        this.undoHistory.add(previous);
        this.redoHistory.clear();
        this.setPrompt(text == null ? "" : text);

        if (this.status != null) this.status.label = IKey.constant("Script loaded: " + this.prompt.getText().split("\\R", -1).length + " line(s); validate to preview.");
    }

    private void setPrompt(String text)
    {
        this.changingText = true;
        this.prompt.setText(text);
        this.previousText = text;
        this.changingText = false;
    }

    private void randomizePrompt()
    {
        String current = this.prompt.getText();
        List<String> bones = this.replay != null && this.replay.form.get() != null
            ? FormUtilsClient.getBones(this.replay.form.get())
            : List.of();
        CineRandomizer.Mode mode = this.randomHardMode ? CineRandomizer.Mode.HARD : CineRandomizer.Mode.LIGHT;
        CineRandomizer.Result result = CineRandomizer.randomize(current, bones, (int) this.length.getValue(), this.loop.getValue(), this.styleSamples, mode);

        this.undoHistory.add(current);
        this.redoHistory.clear();
        this.setPrompt(result.script());

        if (this.status != null)
        {
            this.status.label = IKey.constant(result.summary());
        }
    }

    private void applyTransform(boolean mirror)
    {
        String current = this.prompt.getText();
        if (current == null || current.isBlank())
        {
            this.status.label = IKey.constant("Nothing to " + (mirror ? "mirror" : "reverse") + ": the script is empty.");
            return;
        }

        CineScriptTransform.Result result = mirror ? CineScriptTransform.mirror(current) : CineScriptTransform.reverse(current);

        this.undoHistory.add(current);
        this.redoHistory.clear();
        this.setPrompt(result.script());
        this.status.label = IKey.constant(result.summary());
    }

    private void appendText(String text)
    {
        if (text == null || text.isBlank()) return;
        String current = this.prompt.getText();
        this.setPrompt(current.isBlank() ? text : current + "\n" + text);
        this.undoHistory.add(current);
        this.redoHistory.clear();
    }

    private void undo()
    {
        if (this.undoHistory.isEmpty()) return;
        this.redoHistory.add(this.prompt.getText());
        this.setPrompt(this.undoHistory.remove(this.undoHistory.size() - 1));
    }

    private void redo()
    {
        if (this.redoHistory.isEmpty()) return;
        this.undoHistory.add(this.prompt.getText());
        this.setPrompt(this.redoHistory.remove(this.redoHistory.size() - 1));
    }

    private static double directiveNumber(String value, int line)
    {
        try
        {
            double number = Double.parseDouble(value);
            if (!Double.isFinite(number)) throw new NumberFormatException();
            return number;
        }
        catch (NumberFormatException exception)
        {
            throw new ParseException(line, "directive value must be finite numeric input");
        }
    }

    private static void clearKeyframes(KeyframeChannel<Pose> channel, float from, float to)
    {
        List<Keyframe<Pose>> keyframes = channel.getKeyframes();

        for (int i = keyframes.size() - 1; i >= 0; i--)
        {
            float tick = keyframes.get(i).getTick();

            if (tick >= from - 0.0001F && tick <= to + 0.0001F)
            {
                channel.remove(i);
            }
        }
    }

    private static float[] evaluate(AnimationCommand command, double t)
    {
        float[] values = new float[command.values.length];

        for (int axis = 0; axis < values.length; axis++)
        {
            double value = command.values[axis].evaluate(t);

            if (!Double.isFinite(value) || Math.abs(value) > Float.MAX_VALUE)
            {
                throw new ParseException(command.line, "expression result is outside the supported numeric range");
            }

            values[axis] = (float) value;
        }

        return values;
    }

    private static void insertPose(KeyframeChannel<Pose> channel, float tick, Pose pose, CineEasingSpec spec)
    {
        int index = channel.insert(tick, pose);
        List<Keyframe<Pose>> keyframes = channel.getKeyframes();

        if (index >= 0 && index < keyframes.size())
        {
            spec.applyTo(keyframes.get(index));
        }
    }

    private static void applyCommand(PoseTransform transform, AnimationCommand command, float[] values, boolean absolute, boolean degrees)
    {
        if (command.kind == CommandKind.ROTATE)
        {
            transform.setModeEuler();
        }

        for (int axis = 0; axis < values.length; axis++)
        {
            float value = values[axis];

            if (command.kind == CommandKind.SCALE)
            {
                if (absolute) setAxis(transform.scale, axis, value);
                else setAxis(transform.scale, axis, getAxis(transform.scale, axis) * value);
            }
            else if (command.kind == CommandKind.POSITION || axis >= 3)
            {
                int positionAxis = command.kind == CommandKind.POSITION ? axis : axis - 3;

                if (absolute) setAxis(transform.translate, positionAxis, value);
                else addAxis(transform.translate, positionAxis, value);
            }
            else
            {
                float radians = degrees ? (float) Math.toRadians(value) : value;

                if (absolute) setAxis(transform.rotate, axis, radians);
                else addAxis(transform.rotate, axis, radians);
            }
        }
    }

    private void copyFullScene()
    {
        try
        {
            CineSceneExporter.Result result = CineSceneExporter.export(this.film, this.replay, this.useRange.getValue(), RANGE_IN, RANGE_OUT);

            Window.setClipboard(result.script());
            this.refreshCharacters();
            this.reportSuccess(IKey.constant("Full scene copied: " + result.actors() + " actor(s), " + result.cameraClips() + " camera clip(s), "
                + result.characters().size() + " form(s) saved as characters" + (result.unsupported() > 0 ? ", " + result.unsupported() + " UNSUPPORTED note(s)" : "") + "."));
        }
        catch (RuntimeException exception)
        {
            this.reportError(IKey.constant("Full scene export failed: " + exception.getMessage()));
        }
    }

    private void refreshCharacters()
    {
        if (this.charactersList == null) return;

        this.charactersList.clear();
        this.charactersList.add(CineCharacterRegistry.list());
    }

    private String selectedCharacter()
    {
        String name = this.characterName.getText().trim();

        if (name.isEmpty() && this.charactersList.getCurrentFirst() != null) name = this.charactersList.getCurrentFirst();

        if (!CineCharacterRegistry.isValidName(name))
        {
            this.reportError(IKey.constant("Character name must be 1-32 chars: letters, digits, _ and -."));
            return null;
        }

        return name;
    }

    private void saveCharacter()
    {
        String name = this.selectedCharacter();

        if (name == null) return;

        Form form = this.replay == null ? null : this.replay.form.get();

        if (form == null)
        {
            this.reportError(IKey.constant("Select a replay with a form first."));
            return;
        }

        try
        {
            boolean existed = CineCharacterRegistry.exists(name);

            CineCharacterRegistry.save(name, form);
            this.refreshCharacters();
            this.reportSuccess(IKey.constant((existed ? "Updated" : "Saved") + " character '" + name + "' (full form). Use Char-" + name + " or spawnActor(\"Nick\", \"char:" + name + "\")."));
        }
        catch (IOException | RuntimeException exception)
        {
            this.reportError(IKey.constant("Could not save character: " + exception.getMessage()));
        }
    }

    private void askDeleteCharacter()
    {
        String name = this.selectedCharacter();

        if (name == null) return;

        if (!CineCharacterRegistry.exists(name))
        {
            this.reportError(IKey.constant("Character '" + name + "' is not saved."));
            return;
        }

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(
            IKey.constant("Delete character '" + name + "'?"),
            IKey.constant("The saved form file is removed. Scripts using Char-" + name + " will stop validating."),
            (confirmed) ->
            {
                if (!confirmed) return;

                try
                {
                    CineCharacterRegistry.delete(name);
                    this.characterName.setText("");
                    this.refreshCharacters();
                    this.status.label = IKey.constant("Deleted character '" + name + "'.");
                }
                catch (IOException exception)
                {
                    this.reportError(IKey.constant("Could not delete character: " + exception.getMessage()));
                }
            }
        );

        UIOverlay.addOverlay(this.getContext(), confirm, 360, 200);
    }

    private void copyAnimation()
    {
        Form form = this.replay == null ? null : this.replay.form.get();

        if (!(form instanceof IPosedForm posedForm))
        {
            this.reportError(IKey.constant("The selected replay does not have a pose track."));

            return;
        }

        String formPath = FormUtils.getPath(form);
        List<String> bones = new ArrayList<>(FormUtilsClient.getBones(form));
        TreeMap<Float, Pose> merged = new TreeMap<>();
        Map<Float, String> easings = new HashMap<>();
        List<String> sources = new ArrayList<>();
        boolean ranged = this.useRange.getValue();
        float rangeFrom = Math.min(RANGE_IN, RANGE_OUT);
        float rangeTo = Math.max(RANGE_IN, RANGE_OUT);

        for (Map.Entry<TrackId, KeyframeChannel> entry : this.replay.properties.tracks.entrySet())
        {
            TrackId id = entry.getKey();
            KeyframeChannel<?> channel = entry.getValue();

            if (channel == null || channel.isEmpty() || !formPath.equals(id.formPath()))
            {
                continue;
            }

            boolean poseTrack = id.is(TrackKind.PROPERTY) && (id.subject().equals("pose") || id.subject().startsWith("pose_overlay"));
            boolean boneTrack = id.is(TrackKind.BONE);

            if (!poseTrack && !boneTrack)
            {
                continue;
            }

            boolean used = false;

            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                Object value = keyframe.getValue();
                float tick = keyframe.getTick();

                if (ranged && (RANGE_IN == RANGE_OUT || tick < rangeFrom - 0.0001F || tick > rangeTo + 0.0001F))
                {
                    continue;
                }
                Pose target = merged.computeIfAbsent(tick, (k) -> new Pose());

                if (poseTrack && value instanceof Pose pose)
                {
                    for (Map.Entry<String, PoseTransform> bone : pose.transforms.entrySet())
                    {
                        mergeTransform(target.getOrCreate(bone.getKey()), bone.getValue());
                    }
                }
                else if (boneTrack && value instanceof Transform transform)
                {
                    mergeTransform(target.getOrCreate(id.subject()), transform);
                }
                else
                {
                    continue;
                }

                easings.putIfAbsent(tick, keyframe.getInterpolation().getInterp().getKey());
                used = true;
            }

            if (used)
            {
                sources.add(boneTrack ? "bone:" + id.subject() : id.subject());
            }
        }

        StringBuilder out = new StringBuilder();

        out.append("// BBS CineBar Animation Export (v1)\n");
        out.append("// Bones: ").append(bones.isEmpty() ? "-" : String.join(", ", bones)).append("\n");
        out.append("// Order: ZYX (bone-local). MirrorX flips Y/Z on left/right limbs.\n");
        out.append("// Ticks are relative to the first keyframe; pasting places them at the playhead.\n");

        if (merged.isEmpty() && ranged)
        {
            Pose pose = this.sampleTracks(formPath, rangeFrom, sources);

            if (pose != null)
            {
                merged.put(rangeFrom, pose);
                easings.put(rangeFrom, "linear");
            }
        }

        if (ranged)
        {
            out.append("// Range: In ").append(format(rangeFrom)).append(" - Out ").append(format(rangeTo)).append("\n");
        }

        if (merged.isEmpty())
        {
            Pose pose = posedForm.getPose().get();

            out.append("// Source track: form pose (no keyframes found)\n");
            out.append("#units=deg\n#mode=absolute\n");
            out.append("@tick 0 linear\n");
            appendPose(out, pose == null ? new Pose() : pose, bones);
        }
        else
        {
            float first = merged.firstKey();

            out.append("// Source track: ").append(String.join(", ", sources)).append("\n");
            out.append("// Source start tick: ").append(format(first)).append("\n");
            out.append("#units=deg\n#mode=absolute\n");

            for (Map.Entry<Float, Pose> entry : merged.entrySet())
            {
                out.append("@tick ").append(format(entry.getKey() - first)).append(" ").append(easings.getOrDefault(entry.getKey(), "linear")).append("\n");
                appendPose(out, entry.getValue(), bones);
            }
        }

        appendSceneSummary(out, this.startTick);
        Window.setClipboard(out.toString());
        this.reportSuccess(IKey.constant("Copied " + Math.max(1, merged.size()) + " keyframe(s) from " + (sources.isEmpty() ? "form pose" : String.join(", ", sources)) + "."));
    }

    private void appendSceneSummary(StringBuilder out, float origin)
    {
        if (this.replay == null) return;

        for (int slot = 0; slot < this.replay.keyframes.hotbar.size(); slot++)
        {
            KeyframeChannel<net.minecraft.item.ItemStack> channel = this.replay.keyframes.hotbar.get(slot);
            for (Keyframe<net.minecraft.item.ItemStack> keyframe : channel.getKeyframes())
            {
                if (this.useRange.getValue() && (keyframe.getTick() < Math.min(RANGE_IN, RANGE_OUT) || keyframe.getTick() > Math.max(RANGE_IN, RANGE_OUT))) continue;
                appendSceneTick(out, keyframe.getTick(), origin);
                net.minecraft.item.ItemStack stack = keyframe.getValue();
                if (stack == null || stack.isEmpty()) out.append("hideItem(\"").append(slot).append("\")\n");
                else out.append("item(\"").append(net.minecraft.registry.Registries.ITEM.getId(stack.getItem())).append("\", \"").append(slot).append("\")\n");
            }
        }

        for (Keyframe<net.minecraft.item.ItemStack> keyframe : this.replay.keyframes.offHand.getKeyframes())
        {
            if (this.useRange.getValue() && (keyframe.getTick() < Math.min(RANGE_IN, RANGE_OUT) || keyframe.getTick() > Math.max(RANGE_IN, RANGE_OUT))) continue;
            appendSceneTick(out, keyframe.getTick(), origin);
            net.minecraft.item.ItemStack stack = keyframe.getValue();
            if (stack == null || stack.isEmpty()) out.append("hideItem(\"off\")\n");
            else out.append("item(\"").append(net.minecraft.registry.Registries.ITEM.getId(stack.getItem())).append("\", \"off\")\n");
        }

        if (this.film != null)
        {
            for (mchorse.bbs_mod.utils.clips.Clip clip : this.film.camera.get())
            {
                appendSceneTick(out, clip.tick.get(), origin);
                if (clip instanceof DollyClip dolly)
                {
                    out.append("camDolly(").append(clip.duration.get()).append(", ").append(format(dolly.distance.get())).append(", ")
                        .append(format(dolly.yaw.get())).append(", ").append(format(dolly.pitch.get())).append(")\n");
                }
                else if (clip instanceof OrbitClip orbit)
                {
                    out.append("camOrbit(").append(clip.duration.get()).append(", ").append(format(orbit.distance.get())).append(", ")
                        .append(format(orbit.yaw.get())).append(", ").append(format(orbit.pitch.get())).append(")\n");
                }
                else if (clip instanceof IdleClip idle)
                {
                    var position = idle.position.get();
                    out.append("camera(\"idle\", ").append(clip.duration.get()).append(", ")
                        .append(format((float) position.point.x)).append(", ").append(format((float) position.point.y)).append(", ")
                        .append(format((float) position.point.z)).append(", ").append(format(position.angle.yaw)).append(", ")
                        .append(format(position.angle.pitch)).append(")\n");
                }
                else if (clip instanceof KeyframeClip keyframe && !keyframe.fov.isEmpty())
                {
                    out.append("camFov(").append(clip.duration.get()).append(", ").append(format(keyframe.fov.interpolate(0F).floatValue())).append(")\n");
                }
            }
        }

        Form root = this.replay.form.get();
        if (root != null)
        {
            for (BodyPart part : root.parts.getAllTyped())
            {
                if (part.getForm() instanceof ParticleForm particle && particle.effect.get() != null && !particle.effect.get().isEmpty())
                {
                    out.append("// Particle on ").append(part.bone.get()).append(": ").append(particle.effect.get()).append("\n");
                }
            }
        }
    }

    private static void appendSceneTick(StringBuilder out, float tick, float origin)
    {
        out.append("@tick ").append(format(Math.max(0F, tick - origin))).append(" linear\n");
    }

    private Pose sampleTracks(String formPath, float tick, List<String> sources)
    {
        Pose result = null;

        for (Map.Entry<TrackId, KeyframeChannel> entry : this.replay.properties.tracks.entrySet())
        {
            TrackId id = entry.getKey();
            KeyframeChannel<?> channel = entry.getValue();

            if (channel == null || channel.isEmpty() || !formPath.equals(id.formPath()))
            {
                continue;
            }

            boolean poseTrack = id.is(TrackKind.PROPERTY) && (id.subject().equals("pose") || id.subject().startsWith("pose_overlay"));
            boolean boneTrack = id.is(TrackKind.BONE);
            Object value = poseTrack || boneTrack ? channel.interpolate(tick) : null;

            if (value == null)
            {
                continue;
            }

            if (result == null)
            {
                result = new Pose();
            }

            if (poseTrack && value instanceof Pose pose)
            {
                for (Map.Entry<String, PoseTransform> bone : pose.transforms.entrySet())
                {
                    mergeTransform(result.getOrCreate(bone.getKey()), bone.getValue());
                }
            }
            else if (boneTrack && value instanceof Transform transform)
            {
                mergeTransform(result.getOrCreate(id.subject()), transform);
            }
            else
            {
                continue;
            }

            sources.add((boneTrack ? "bone:" + id.subject() : id.subject()) + "@" + format(tick));
        }

        return result;
    }

    private static void mergeTransform(PoseTransform target, Transform source)
    {
        Vector3f rotate = source.getEulerRotation(new Vector3f());

        target.setModeEuler();
        target.rotate.add(rotate);
        target.translate.add(source.translate);
        target.scale.mul(source.scale);
    }

    private static void appendPose(StringBuilder out, Pose pose, List<String> bones)
    {
        if (pose == null)
        {
            return;
        }

        List<String> order = new ArrayList<>();

        for (String bone : bones)
        {
            if (pose.transforms.containsKey(bone)) order.add(bone);
        }

        List<String> rest = new ArrayList<>(pose.transforms.keySet());

        rest.removeAll(order);
        rest.sort(String::compareTo);
        order.addAll(rest);

        for (String bone : order)
        {
            PoseTransform transform = pose.transforms.get(bone);

            if (transform == null)
            {
                continue;
            }

            Vector3f rotate = transform.getEulerRotation(new Vector3f());
            String name = bone.replace("\\", "\\\\").replace("\"", "\\\"");

            if (!isNear(rotate, 0F))
            {
                out.append("animate(\"").append(name).append("\", ")
                    .append(format((float) Math.toDegrees(rotate.x))).append(", ")
                    .append(format((float) Math.toDegrees(rotate.y))).append(", ")
                    .append(format((float) Math.toDegrees(rotate.z))).append(")\n");
            }

            if (!isNear(transform.translate, 0F))
            {
                out.append("animatePos(\"").append(name).append("\", ")
                    .append(format(transform.translate.x)).append(", ")
                    .append(format(transform.translate.y)).append(", ")
                    .append(format(transform.translate.z)).append(")\n");
            }

            if (!isNear(transform.scale, 1F))
            {
                out.append("animateScale(\"").append(name).append("\", ")
                    .append(format(transform.scale.x)).append(", ")
                    .append(format(transform.scale.y)).append(", ")
                    .append(format(transform.scale.z)).append(")\n");
            }
        }
    }

    private static boolean isNear(Vector3f vector, float value)
    {
        return Math.abs(vector.x - value) < 1.0E-4F && Math.abs(vector.y - value) < 1.0E-4F && Math.abs(vector.z - value) < 1.0E-4F;
    }

    private static String format(float value)
    {
        String text = String.format(Locale.ROOT, "%.2f", value);

        return text.equals("-0.00") ? "0.00" : text;
    }

    private static void setAxis(Vector3f vector, int axis, float value)
    {
        if (axis == 0) vector.x = value;
        else if (axis == 1) vector.y = value;
        else if (axis == 2) vector.z = value;
    }

    private static float getAxis(Vector3f vector, int axis)
    {
        return axis == 0 ? vector.x : axis == 1 ? vector.y : vector.z;
    }

    private static void addAxis(org.joml.Vector3f vector, int axis, float value)
    {
        if (axis == 0) vector.x += value;
        else if (axis == 1) vector.y += value;
        else if (axis == 2) vector.z += value;
    }

    private static IInterp easingAt(String name)
    {
        IInterp interp = CineEasingSpec.resolveInterp(name);

        return interp == null ? Interpolations.SINE_INOUT : interp;
    }

    private static boolean startsWithCommand(String text)
    {
        int index = 0;

        while (index < text.length() && Character.isLetter(text.charAt(index))) index++;

        String command = text.substring(0, index);

        while (index < text.length() && Character.isWhitespace(text.charAt(index))) index++;

        return index < text.length()
            && text.charAt(index) == '('
            && (command.equalsIgnoreCase("animate") || command.equalsIgnoreCase("animatePos") || command.equalsIgnoreCase("animateScale"));
    }

    private static Motion motionFromPrompt(String text)
    {
        String[] words = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim().split("\\s+");

        for (String word : words)
        {
            if (word.equals("walk")) return Motion.WALK;
            if (word.equals("sit") || word.equals("sitting")) return Motion.SIT;
            if (word.equals("stand") || word.equals("standing")) return Motion.STAND;
            if (word.equals("idle")) return Motion.IDLE;
            if (word.equals("crouch") || word.equals("crouching") || word.equals("sneak")) return Motion.CROUCH;
            if (word.equals("run")) return Motion.RUN;
            if (word.equals("wave")) return Motion.WAVE;
            if (word.equals("jump")) return Motion.JUMP;
        }

        return null;
    }

    private static void remember(String prompt)
    {
        if (prompt.isEmpty())
        {
            return;
        }

        HISTORY.remove(prompt);
        HISTORY.add(0, prompt);

        while (HISTORY.size() > MAX_HISTORY)
        {
            HISTORY.remove(HISTORY.size() - 1);
        }
    }

    private static String stripComment(String line)
    {
        boolean quoted = false;
        char quote = 0;

        for (int i = 0; i < line.length(); i++)
        {
            char character = line.charAt(i);

            if (quoted)
            {
                if (character == '\\')
                {
                    i++;
                }
                else if (character == quote)
                {
                    quoted = false;
                }
            }
            else if (character == '"' || character == '\'')
            {
                quoted = true;
                quote = character;
            }
            else if ((character == '/' && i + 1 < line.length() && line.charAt(i + 1) == '/')
                || (character == '-' && i + 1 < line.length() && line.charAt(i + 1) == '-'))
            {
                return line.substring(0, i);
            }
        }

        return line;
    }

    private static List<String> splitStatements(String line)
    {
        List<String> statements = new ArrayList<>();
        boolean quoted = false;
        char quote = 0;
        int depth = 0;
        int start = 0;

        for (int i = 0; i < line.length(); i++)
        {
            char character = line.charAt(i);

            if (quoted)
            {
                if (character == '\\') i++;
                else if (character == quote) quoted = false;
            }
            else if (character == '"' || character == '\'')
            {
                quoted = true;
                quote = character;
            }
            else if (character == '(')
            {
                depth++;
            }
            else if (character == ')')
            {
                depth--;
            }
            else if (character == ';' && depth == 0)
            {
                statements.add(line.substring(start, i));
                start = i + 1;
            }
        }

        statements.add(line.substring(start));

        return statements;
    }

    private static String resolveBone(String requested, List<String> bones)
    {
        String raw = requested.trim();

        for (String bone : bones)
        {
            if (bone.equalsIgnoreCase(raw))
            {
                return bone;
            }
        }

        String target = canonicalBone(raw);

        if (target.isEmpty())
        {
            return null;
        }

        List<String> exact = new ArrayList<>();

        for (String bone : bones)
        {
            if (aliases(bone).contains(target))
            {
                exact.add(bone);
            }
        }

        if (!exact.isEmpty())
        {
            return exact.get(0);
        }

        String rigMatch = resolveRigSynonym(target, bones);

        if (rigMatch != null)
        {
            return rigMatch;
        }

        List<String> partial = new ArrayList<>();

        for (String bone : bones)
        {
            String canonical = canonicalBone(bone);

            if (!canonical.isEmpty() && (canonical.contains(target) || target.contains(canonical)) && Math.min(canonical.length(), target.length()) >= 3)
            {
                partial.add(bone);
            }
        }

        if (partial.size() == 1)
        {
            return partial.get(0);
        }

        int best = Integer.MAX_VALUE;
        String match = null;
        boolean ambiguous = false;

        for (String bone : bones)
        {
            int distance = editDistance(target, canonicalBone(bone));

            if (distance < best)
            {
                best = distance;
                match = bone;
                ambiguous = false;
            }
            else if (distance == best)
            {
                ambiguous = true;
            }
        }

        return !ambiguous && best <= Math.max(1, target.length() / 4) ? match : null;
    }

    private static void dropShadowedCommands(List<AnimationCommand> list, Map<AnimationCommand, String> resolvedBones)
    {
        Map<String, AnimationCommand> winners = new HashMap<>();

        for (AnimationCommand command : list)
        {
            String bone = resolvedBones.get(command);
            String key = bone + "|" + command.kind;
            AnimationCommand current = winners.get(key);

            if (current == null || (!isDirectBone(current, bone) && isDirectBone(command, bone)))
            {
                winners.put(key, command);
            }
            else if (isDirectBone(current, bone) == isDirectBone(command, bone) && current.bone.equalsIgnoreCase(command.bone))
            {
                winners.put(key, command);
            }
        }

        list.removeIf(command -> winners.get(resolvedBones.get(command) + "|" + command.kind) != command);
    }

    private static boolean isDirectBone(AnimationCommand command, String bone)
    {
        return bone.equalsIgnoreCase(command.bone.trim()) || aliases(bone).contains(canonicalBone(command.bone));
    }

    private static final String[][][] RIG_SYNONYMS = {
        {{"shoulder", "arm", "upperarm", "uparm", "clavicle"}, {"arm", "upperarm", "shoulder"}},

        {{"elbow", "forearm", "lowerarm", "hand", "wrist", "armend"}, {"armend", "forearm", "lowerarm", "hand", "arm"}},
        {{"hip", "leg", "thigh", "upleg", "upperleg"}, {"leg", "upperleg", "thigh", "hip"}},
        {{"knee", "ankle", "foot", "shin", "calf", "lowerleg", "legend"}, {"legend", "lowerleg", "shin", "foot", "leg"}},

        {{"waist", "torso", "body", "uppertorso", "lowertorso", "chest", "spine", "pelvis", "bodyend", "lowbody"}, {"lowbody", "body", "torso", "bodyend", "chest"}},
        {{"root", "rootjoint", "humanoidrootpart", "rootpart", "hips", "anchor", "anchorlow"}, {"anchor", "anchorlow", "root", "body"}},
        {{"headwear", "hat", "helmet"}, {"headwear", "hat", "head"}},
        {{"neck", "head"}, {"head", "neck"}}
    };

    private static String resolveRigSynonym(String target, List<String> bones)
    {
        String side = "";
        String part = target;

        if (target.length() > 1 && (target.charAt(0) == 'l' || target.charAt(0) == 'r'))
        {
            String rest = target.substring(1);

            for (String[][] entry : RIG_SYNONYMS)
            {
                if (List.of(entry[0]).contains(rest))
                {
                    side = target.substring(0, 1);
                    part = rest;
                    break;
                }
            }
        }

        for (String[][] entry : RIG_SYNONYMS)
        {
            if (!List.of(entry[0]).contains(part))
            {
                continue;
            }

            for (String candidate : entry[1])
            {
                for (String bone : bones)
                {
                    if (canonicalBone(bone).equals(side + candidate))
                    {
                        return bone;
                    }
                }
            }
        }

        return null;
    }

    private static List<String> aliases(String bone)
    {
        String canonical = canonicalBone(bone);
        List<String> aliases = new ArrayList<>();
        aliases.add(canonical);
        aliases.add(bone.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));

        return aliases;
    }

    private static String canonicalBone(String name)
    {
        String text = name.trim()
            .replace('\u0131', 'i').replace('\u0130', 'I')
            .replace('\u015f', 's').replace('\u015e', 'S')
            .replace('\u011f', 'g').replace('\u011e', 'G')
            .replace('\u00e7', 'c').replace('\u00c7', 'C')
            .replace('\u00f6', 'o').replace('\u00d6', 'O')
            .replace('\u00fc', 'u').replace('\u00dc', 'U');

        text = text.replaceAll("(?i)^(mixamorig[0-9]*[:_]?|armature[|:._ ]|bip0?0?1[ _]?)", "");

        String side = "";
        java.util.regex.Matcher suffix = java.util.regex.Pattern.compile("(?i)^(.*?)[ _.\\-]+(l|r|left|right|sol|sag)$").matcher(text);

        if (suffix.matches())
        {
            side = suffix.group(2).toLowerCase(Locale.ROOT);
            text = suffix.group(1);
        }

        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");

        if (side.isEmpty())
        {
            String[][] prefixes = {{"left", "l"}, {"right", "r"}, {"sol", "l"}, {"sag", "r"}};

            for (String[] prefix : prefixes)
            {
                if (normalized.startsWith(prefix[0]) && normalized.length() > prefix[0].length())
                {
                    side = prefix[1];
                    normalized = normalized.substring(prefix[0].length());
                    break;
                }
            }
        }

        if (side.isEmpty())
        {
            String[][] suffixes = {{"left", "l"}, {"right", "r"}, {"sol", "l"}, {"sag", "r"}};

            for (String[] end : suffixes)
            {
                if (normalized.endsWith(end[0]) && normalized.length() > end[0].length())
                {
                    side = end[1];
                    normalized = normalized.substring(0, normalized.length() - end[0].length());
                    break;
                }
            }
        }

        if (side.isEmpty() && normalized.matches("[lr](hip|leg|arm|shoulder|hand|foot|knee|elbow|thigh|calf|shin|forearm|upperarm|lowerarm|upperleg|lowerleg|uparm|upleg|toe|ear|eye|wing|clavicle|wrist|ankle).*"))
        {
            side = normalized.substring(0, 1);
            normalized = normalized.substring(1);
        }

        if (side.isEmpty() && normalized.matches("(hip|leg|arm|shoulder|hand|foot|knee|elbow|thigh|calf|shin|forearm|upperarm|lowerarm|upperleg|lowerleg|uparm|upleg|toe|ear|eye|wing|clavicle|wrist|ankle)[lr]"))
        {
            side = normalized.substring(normalized.length() - 1);
            normalized = normalized.substring(0, normalized.length() - 1);
        }

        side = side.startsWith("l") || side.equals("sol") ? "l" : side.isEmpty() ? "" : "r";

        String[][] turkish = {{"kalca", "hip"}, {"bacak", "leg"}, {"kol", "arm"}, {"omuz", "shoulder"}, {"el", "hand"}, {"ayak", "foot"}, {"diz", "knee"}, {"dirsek", "elbow"}, {"kafa", "head"}, {"bas", "head"}, {"govde", "body"}, {"boyun", "neck"}};

        for (String[] pair : turkish)
        {
            if (normalized.equals(pair[0]))
            {
                normalized = pair[1];
                break;
            }
        }

        return side + normalized;
    }

    private static int editDistance(String left, String right)
    {
        int[] previous = new int[right.length() + 1];

        for (int j = 0; j <= right.length(); j++) previous[j] = j;

        for (int i = 1; i <= left.length(); i++)
        {
            int[] current = new int[right.length() + 1];
            current[0] = i;

            for (int j = 1; j <= right.length(); j++)
            {
                current[j] = Math.min(
                    Math.min(current[j - 1] + 1, previous[j] + 1),
                    previous[j - 1] + (left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1)
                );
            }

            previous = current;
        }

        return previous[right.length()];
    }

    private static String abbreviate(List<String> bones)
    {
        if (bones.isEmpty())
        {
            return "(no model bones available)";
        }

        int end = Math.min(40, bones.size());
        String result = String.join(", ", bones.subList(0, end));

        return bones.size() > end ? result + ", ..." : result;
    }

    private static void applyMotion(Pose pose, Motion motion, float phase, List<String> modelBones)
    {
        List<String> bones = modelBones.isEmpty() ? defaultBones() : modelBones;

        if (motion == Motion.SIT || motion == Motion.CROUCH || motion == Motion.WAVE)
        {
            applySemanticPose(pose, motion, phase, bones);
            return;
        }
        if (motion == Motion.STAND || motion == Motion.IDLE)
        {
            return;
        }

        for (String bone : bones)
        {
            Role role = role(bone);
            PoseTransform transform = pose.getOrCreate(bone);
            float wave = (float) Math.sin(phase);
            float opposite = (float) Math.sin(phase + Math.PI);

            switch (motion)
            {
                case WALK ->
                {
                    if (role == Role.RIGHT_LEG) transform.rotate.x += 0.55F * wave;
                    if (role == Role.LEFT_LEG) transform.rotate.x += 0.55F * opposite;
                    if (role == Role.RIGHT_ARM) transform.rotate.x += 0.35F * opposite;
                    if (role == Role.LEFT_ARM) transform.rotate.x += 0.35F * wave;
                    if (role == Role.TORSO) transform.rotate.y += 0.06F * wave;
                    if (role == Role.HEAD) transform.rotate.y += 0.025F * wave;
                }
                case RUN ->
                {
                    if (role == Role.RIGHT_LEG) transform.rotate.x += 0.95F * wave;
                    if (role == Role.LEFT_LEG) transform.rotate.x += 0.95F * opposite;
                    if (role == Role.RIGHT_ARM) transform.rotate.x += 0.7F * opposite;
                    if (role == Role.LEFT_ARM) transform.rotate.x += 0.7F * wave;
                    if (role == Role.TORSO) transform.rotate.x += 0.12F;
                    if (role == Role.HEAD) transform.rotate.y += 0.04F * wave;
                }
                case WAVE ->
                {
                    if (role == Role.RIGHT_ARM) transform.rotate.z -= 0.9F + 0.25F * wave;
                    if (role == Role.TORSO) transform.rotate.y += 0.05F * wave;
                }
                case JUMP ->
                {
                    float lift = Math.max(0F, wave);

                    if (role == Role.RIGHT_ARM || role == Role.LEFT_ARM) transform.rotate.x -= 0.8F * lift;
                    if (role == Role.RIGHT_LEG || role == Role.LEFT_LEG) transform.rotate.x += 0.25F * lift;
                    if (role == Role.TORSO) transform.rotate.x -= 0.12F * lift;
                }
            }
        }
    }

    private static void applySemanticPose(Pose pose, Motion motion, float phase, List<String> bones)
    {
        float wave = 0.5F - 0.5F * (float) Math.cos(phase);
        for (String bone : bones)
        {
            PoseTransform transform = pose.getOrCreate(bone);
            transform.setModeEuler();
            Role role = role(bone);
            String canonical = canonicalBone(bone);

            if (motion == Motion.SIT)
            {
                if (canonical.equals("anchor")) transform.translate.y = -10F;
                else if (role == Role.LEFT_LEG) setEuler(transform, (float) Math.PI / 2F, (float) Math.toRadians(25), 0F);
                else if (role == Role.RIGHT_LEG) setEuler(transform, (float) Math.PI / 2F, (float) Math.toRadians(-25), 0F);
                else if (role == Role.LEFT_ARM || role == Role.RIGHT_ARM) setEuler(transform, (float) Math.toRadians(30), 0F, 0F);
            }
            else if (motion == Motion.CROUCH)
            {
                if (role == Role.HEAD) transform.translate.y = -4.2F;
                else if (role == Role.LEFT_LEG || role == Role.RIGHT_LEG) transform.translate.set(0F, -0.2F, 4F);
                else if (canonical.equals("body"))
                {
                    transform.translate.y = -3.2F;
                    setEuler(transform, -0.50000197F, 0F, 0F);
                }
                else if (role == Role.LEFT_ARM || role == Role.RIGHT_ARM)
                {
                    transform.translate.y = -3.2F;
                    setEuler(transform, -0.39999452F, 0F, 0F);
                }
            }
            else if (motion == Motion.WAVE)
            {
                if (role == Role.HEAD) transform.rotate.z = lerp(0.093765885F, 0.1597427F, wave);
                else if (canonical.equals("lowbody")) transform.rotate.z = lerp(0.08421131F, 0.1528419F, wave);
                else if (role == Role.RIGHT_ARM)
                {
                    transform.rotate.z = lerp(1.8633201F, 2.7918482F, wave);
                    transform.translate.set(0.143834F, lerp(1.0354263F, 2.0398216F, wave), 0.054687F);
                }
                else if (role == Role.LEFT_ARM)
                {
                    transform.rotate.z = lerp(-0.12970303F, -0.23205392F, wave);
                    transform.translate.y = lerp(0F, -0.8797685F, wave);
                }
            }
        }
    }

    private static void setEuler(PoseTransform transform, float x, float y, float z)
    {
        transform.setModeEuler();
        transform.rotate.set(x, y, z);
    }

    private static float lerp(float start, float end, float amount)
    {
        return start + (end - start) * amount;
    }

    private static Role role(String bone)
    {
        String name = canonicalBone(bone);

        if (name.equals("head")) return Role.HEAD;
        if (name.equals("body") || name.equals("torso") || name.equals("lowbody") || name.equals("chest") || name.equals("waist")) return Role.TORSO;
        if ((name.startsWith("r") || name.contains("right")) && (name.contains("arm") || name.contains("shoulder"))) return Role.RIGHT_ARM;
        if ((name.startsWith("l") || name.contains("left")) && (name.contains("arm") || name.contains("shoulder"))) return Role.LEFT_ARM;
        if ((name.startsWith("r") || name.contains("right")) && (name.contains("leg") || name.contains("hip"))) return Role.RIGHT_LEG;
        if ((name.startsWith("l") || name.contains("left")) && (name.contains("leg") || name.contains("hip"))) return Role.LEFT_LEG;

        return Role.OTHER;
    }

    private static List<String> defaultBones()
    {
        return List.of("anchor", "head", "body", "torso", "right_arm", "left_arm", "right_leg", "left_leg");
    }

    private enum Role
    {
        HEAD, TORSO, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, OTHER
    }

    private enum Motion
    {
        WALK, RUN, WAVE, JUMP, SIT, STAND, IDLE, CROUCH
    }

    private enum CommandKind
    {
        ROTATE, POSITION, SCALE
    }

    private record AnimationCommand(String bone, CommandKind kind, Expression[] values, int line)
    {}

    private record PendingAction(CineItemCatalog.Action action, float tick, int line)
    {}

    private record TickBlockHeader(float tick, CineEasingSpec easing, String inlineName)
    {}

    private record EasingUpdate(CineEasingSpec spec, Float motionShift)
    {}

    private static final class TickBlock
    {
        private final float tick;
        private CineEasingSpec easing;
        private final List<AnimationCommand> commands;
        private final List<PendingAction> actions;

        private TickBlock(float tick, CineEasingSpec easing, List<AnimationCommand> commands, List<PendingAction> actions)
        {
            this.tick = tick;
            this.easing = easing;
            this.commands = commands;
            this.actions = actions;
        }
    }

    @FunctionalInterface
    private interface Expression
    {
        double evaluate(double t);
    }

    private static final class CommandParser
    {
        private final String text;
        private final int line;
        private final Map<String, String> variables;
        private int index;

        private CommandParser(String text, int line, Map<String, String> variables)
        {
            this.text = text;
            this.line = line;
            this.variables = variables;
        }

        private AnimationCommand parse()
        {
            String command = identifier().toLowerCase(Locale.ROOT);
            CommandKind kind = command.equals("animatepos") ? CommandKind.POSITION : command.equals("animatescale") ? CommandKind.SCALE : CommandKind.ROTATE;
            boolean position = kind != CommandKind.ROTATE;

            if (kind == CommandKind.ROTATE && !command.equals("animate"))
            {
                throw this.error("expected animate(), animatePos() or animateScale()");
            }

            expect('(');
            String bone = quotedString();
            expect(',');
            List<Expression> values = new ArrayList<>();

            while (true)
            {
                values.add(expression());
                skipSpaces();

                if (take(')'))
                {
                    break;
                }

                expect(',');

                if (values.size() >= 6)
                {
                    throw this.error("a command accepts at most six numeric expressions");
                }
            }

            if (values.isEmpty() || position && values.size() > 3 || !position && values.size() > 3 && values.size() != 6)
            {
                throw this.error("animate() accepts 1-3 or 6 expressions; animatePos() and animateScale() accept 1-3");
            }

            skipSpaces();

            if (this.index != this.text.length())
            {
                throw this.error("unexpected text after command");
            }

            return new AnimationCommand(bone, kind, values.toArray(Expression[]::new), this.line);
        }

        private String identifier()
        {
            skipSpaces();
            int start = this.index;

            while (this.index < this.text.length()
                && (Character.isLetterOrDigit(this.text.charAt(this.index)) || this.text.charAt(this.index) == '_'))
            {
                this.index++;
            }

            if (start == this.index)
            {
                throw this.error("expected a command name");
            }

            return this.text.substring(start, this.index);
        }

        private String quotedString()
        {
            skipSpaces();

            if (this.index >= this.text.length() || (this.text.charAt(this.index) != '"' && this.text.charAt(this.index) != '\''))
            {
                throw this.error("expected a quoted bone name");
            }

            char quote = this.text.charAt(this.index++);
            StringBuilder result = new StringBuilder();

            while (this.index < this.text.length())
            {
                char character = this.text.charAt(this.index++);

                if (character == quote)
                {
                    return result.toString();
                }
                if (character == '\\' && this.index < this.text.length())
                {
                    character = this.text.charAt(this.index++);
                }

                result.append(character);
            }

            throw this.error("unterminated bone name");
        }

        private Expression expression()
        {
            skipSpaces();
            int start = this.index;
            int depth = 0;
            boolean quoted = false;
            char quote = 0;

            while (this.index < this.text.length())
            {
                char character = this.text.charAt(this.index);

                if (quoted)
                {
                    if (character == '\\') this.index++;
                    else if (character == quote) quoted = false;
                }
                else if (character == '(')
                {
                    depth++;
                }
                else if (character == ')')
                {
                    if (depth == 0) break;
                    depth--;
                }
                else if (character == ',' && depth == 0)
                {
                    break;
                }

                this.index++;
            }

            String expression = this.text.substring(start, this.index).trim();

            if (expression.isEmpty() || depth != 0 || quoted)
            {
                throw this.error("incomplete expression");
            }

            Map<String, String> definitions = Map.copyOf(this.variables);
            return t -> new ExpressionParser(expression, this.line, t, definitions).parse();
        }

        private void expect(char character)
        {
            skipSpaces();

            if (!take(character))
            {
                throw this.error("expected '" + character + "'");
            }
        }

        private boolean take(char character)
        {
            if (this.index < this.text.length() && this.text.charAt(this.index) == character)
            {
                this.index++;

                return true;
            }

            return false;
        }

        private void skipSpaces()
        {
            while (this.index < this.text.length() && Character.isWhitespace(this.text.charAt(this.index)))
            {
                this.index++;
            }
        }

        private ParseException error(String message)
        {
            return new ParseException(this.line, message);
        }
    }

    private static final class ExpressionParser
    {
        private final String text;
        private final int line;
        private final double t;
        private final Map<String, String> variables;
        private final java.util.Set<String> evaluating;
        private int index;

        private ExpressionParser(String text, int line, double t)
        {
            this(text, line, t, Map.of());
        }

        private ExpressionParser(String text, int line, double t, Map<String, String> variables)
        {
            this(text, line, t, variables, new java.util.HashSet<>());
        }

        private ExpressionParser(String text, int line, double t, Map<String, String> variables, java.util.Set<String> evaluating)
        {
            this.text = text;
            this.line = line;
            this.t = t;
            this.variables = variables;
            this.evaluating = evaluating;
        }

        private double parse()
        {
            double value = additive();
            skipSpaces();

            if (this.index != this.text.length())
            {
                throw error("invalid expression");
            }

            if (!Double.isFinite(value))
            {
                throw error("expression result must be finite");
            }

            return value;
        }

        private double additive()
        {
            double value = multiplicative();

            while (true)
            {
                skipSpaces();

                if (take('+')) value += multiplicative();
                else if (take('-')) value -= multiplicative();
                else return value;
            }
        }

        private double multiplicative()
        {
            double value = unary();

            while (true)
            {
                skipSpaces();

                if (take('*')) value *= unary();
                else if (take('/'))
                {
                    double divisor = unary();

                    if (divisor == 0D) throw error("division by zero");

                    value /= divisor;
                }
                else return value;
            }
        }

        private double unary()
        {
            skipSpaces();

            if (take('+')) return unary();
            if (take('-')) return -unary();

            if (take('('))
            {
                double value = additive();
                expect(')');

                return value;
            }

            if (this.index < this.text.length() && Character.isLetter(this.text.charAt(this.index)))
            {
                String name = identifier().toLowerCase(Locale.ROOT);

                if (name.equals("t"))
                {
                    return this.t;
                }
                if (name.equals("pi"))
                {
                    return Math.PI;
                }
                if (this.variables.containsKey(name))
                {
                    if (!this.evaluating.add(name)) throw error("cyclic variable '" + name + "'");
                    try
                    {
                        return new ExpressionParser(this.variables.get(name), this.line, this.t, this.variables, this.evaluating).parse();
                    }
                    finally
                    {
                        this.evaluating.remove(name);
                    }
                }

                expect('(');
                List<Double> arguments = new ArrayList<>();
                arguments.add(additive());
                while (take(','))
                {
                    arguments.add(additive());
                }
                expect(')');

                return switch (name)
                {
                    case "sin" -> unaryFunction(name, arguments, Math::sin);
                    case "cos" -> unaryFunction(name, arguments, Math::cos);
                    case "abs" -> unaryFunction(name, arguments, Math::abs);
                    case "deg" -> unaryFunction(name, arguments, Math::toDegrees);
                    case "rad" -> unaryFunction(name, arguments, Math::toRadians);
                    case "min" -> binaryFunction(name, arguments, Math::min);
                    case "max" -> binaryFunction(name, arguments, Math::max);
                    case "clamp" ->
                    {
                        requireArity(name, arguments, 3);
                        yield Math.max(arguments.get(1), Math.min(arguments.get(2), arguments.get(0)));
                    }
                    case "lerp" ->
                    {
                        requireArity(name, arguments, 3);
                        yield arguments.get(0) + (arguments.get(1) - arguments.get(0)) * arguments.get(2);
                    }
                    case "smoothstep" ->
                    {
                        requireArity(name, arguments, 3);
                        double edge0 = arguments.get(0);
                        double edge1 = arguments.get(1);
                        double x = Math.max(0D, Math.min(1D, (arguments.get(2) - edge0) / (edge1 - edge0)));
                        yield x * x * (3D - 2D * x);
                    }
                    default -> throw error("unsupported function '" + name + "'");
                };
            }

            return number();
        }

        private String identifier()
        {
            int start = this.index;

            while (this.index < this.text.length()
                && (Character.isLetterOrDigit(this.text.charAt(this.index)) || this.text.charAt(this.index) == '_'))
            {
                this.index++;
            }

            return this.text.substring(start, this.index);
        }

        private double number()
        {
            skipSpaces();
            int start = this.index;
            boolean digits = false;

            while (this.index < this.text.length() && Character.isDigit(this.text.charAt(this.index)))
            {
                this.index++;
                digits = true;
            }

            if (take('.'))
            {
                while (this.index < this.text.length() && Character.isDigit(this.text.charAt(this.index)))
                {
                    this.index++;
                    digits = true;
                }
            }

            if (!digits) throw error("expected a number or expression");

            if (this.index < this.text.length() && (this.text.charAt(this.index) == 'e' || this.text.charAt(this.index) == 'E'))
            {
                this.index++;
                if (this.index < this.text.length() && (this.text.charAt(this.index) == '+' || this.text.charAt(this.index) == '-')) this.index++;
                int exponentStart = this.index;
                while (this.index < this.text.length() && Character.isDigit(this.text.charAt(this.index))) this.index++;
                if (exponentStart == this.index) throw error("invalid exponent");
            }

            return Double.parseDouble(this.text.substring(start, this.index));
        }

        private void expect(char character)
        {
            skipSpaces();

            if (!take(character)) throw error("expected '" + character + "'");
        }

        private boolean take(char character)
        {
            if (this.index < this.text.length() && this.text.charAt(this.index) == character)
            {
                this.index++;
                return true;
            }

            return false;
        }

        private void skipSpaces()
        {
            while (this.index < this.text.length() && Character.isWhitespace(this.text.charAt(this.index))) this.index++;
        }

        private ParseException error(String message)
        {
            return new ParseException(this.line, message);
        }

        private double unaryFunction(String name, List<Double> arguments, java.util.function.DoubleUnaryOperator function)
        {
            requireArity(name, arguments, 1);
            return function.applyAsDouble(arguments.get(0));
        }

        private double binaryFunction(String name, List<Double> arguments, java.util.function.DoubleBinaryOperator function)
        {
            requireArity(name, arguments, 2);
            return function.applyAsDouble(arguments.get(0), arguments.get(1));
        }

        private void requireArity(String name, List<Double> arguments, int count)
        {
            if (arguments.size() != count) throw error(name + " expects " + count + " argument(s)");
        }
    }

    private static final class ParseException extends RuntimeException
    {
        private final int line;

        private ParseException(int line, String message)
        {
            super(message);
            this.line = line;
        }
    }
}
