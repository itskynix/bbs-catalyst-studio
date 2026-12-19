package mchorse.bbs_mod.ui.model_blocks;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.ModelBlockSound;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelBody;
import mchorse.bbs_mod.blocks.entities.ModelEquipment;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.forms.renderers.ModelCollisionBaker;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIUndoKeys;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.forms.UINestedEdit;
import mchorse.bbs_mod.ui.forms.UIToggleEditorEvent;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.onboarding.TourAnchors;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.events.UIRemovedEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.framework.elements.utils.UISplitter;
import mchorse.bbs_mod.ui.model_blocks.camera.ImmersiveModelBlockCameraController;
import mchorse.bbs_mod.ui.model_blocks.camera.OrbitModelBlockCameraController;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.AABB;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.lwjgl.glfw.GLFW;
import java.util.Set;

public class UIModelBlockPanel extends UIDashboardPanel implements GizmoViewport
{
    private boolean toggleRendering;

    public boolean isRenderingToggled()
    {
        return this.toggleRendering;
    }

    public boolean isImmersiveEditing()
    {
        return this.cameraController != null && !this.toggleRendering;
    }

    private static final EquipmentSlot[] EQUIPMENT_SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
        EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private static final Map<String, Boolean> sectionFolds = new HashMap<>();

    public UIScrollView scrollView;
    public UISplitter draggable;

    private UIElement classicList;
    private UISplitter classicListSplitter;
    private boolean classicListApplied;
    public UIElement editor;
    public UIModelBlockEntityList modelBlocks;
    public UISearchList<ModelBlockEntity> modelBlocksSearch;
    public UINestedEdit pickEdit;
    public UIToggle enabled;
    public UIToggle shadow;
    public UIToggle global;
    public UIToggle lookAt;
    public UIPropTransform transform;

    public UISection bodySection;
    public UISection animationSection;
    public UISection equipmentSection;
    public UIButton animationClip;
    public UICirculate animationMode;
    public UITrackpad animationSpeed;
    public UIToggle redstoneTrigger;
    public UICirculate hitboxMode;
    public UIElement hitboxManual;
    public UITrackpad hitboxMinX;
    public UITrackpad hitboxMinY;
    public UITrackpad hitboxMinZ;
    public UITrackpad hitboxMaxX;
    public UITrackpad hitboxMaxY;
    public UITrackpad hitboxMaxZ;
    public UIToggle solid;
    public UIToggle cameraCollision;
    public UITrackpad hardness;
    public UITrackpad lightLevel;
    public UICirculate sound;
    public Map<EquipmentSlot, UIItemStack> equipmentSlots = new EnumMap<>(EquipmentSlot.class);

    private final StencilFormFramebuffer gizmoStencil = new StencilFormFramebuffer();
    private final StencilMap gizmoStencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);
    private final mchorse.bbs_mod.camera.Camera gizmoCamera = new mchorse.bbs_mod.camera.Camera();
    private final Matrix4f gizmoProjection = new Matrix4f();

    private ModelBlockEntity modelBlock;
    private ModelBlockEntity hovered;
    private Vector3f mouseDirection = new Vector3f();

    private Set<ModelBlockEntity> toSave = new HashSet<>();

    private final Map<ModelBlockEntity, ModelBlockHistory> histories = new HashMap<>();
    private static final KeyCombo REDO_SHIFT = new KeyCombo("model_block_redo_shift", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_REDO, GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_LEFT_SHIFT);
    private UIIcon undoButton;
    private UIIcon redoButton;
    private UIElement historyRow;

    private ImmersiveModelBlockCameraController cameraController;

    public final OrbitModelBlockCameraController orbit = new OrbitModelBlockCameraController(this);
    private UIElement keyDude;

    public UIModelBlockPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.keyDude = new UIElement().noCulling();
        this.keyDude.keys().register(Keys.MODEL_BLOCKS_MOVE_TO, () ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();
            Camera camera = mc.gameRenderer.getCamera();
            BlockHitResult blockHitResult = RayTracing.rayTrace(mc.world, camera.getPos(), RayTracing.fromVector3f(this.mouseDirection), 512F);

            if (blockHitResult.getType() != HitResult.Type.MISS)
            {
                Vec3d hit = blockHitResult.getPos();
                BlockPos pos = this.modelBlock.getPos();

                this.modelBlock.getProperties().getTransform().translate.set(hit.x - pos.getX() - 0.5F, hit.y - pos.getY(), hit.z - pos.getZ() - 0.5F);
                this.fillData();
            }
        }).active(() -> this.modelBlock != null);

        this.modelBlocks = new UIModelBlockEntityList((l) -> this.fill(l.get(0), false));
        this.modelBlocks.context((menu) ->
        {
            if (this.modelBlock != null) menu.action(UIKeys.MODEL_BLOCKS_KEYS_TELEPORT, this::teleport);
        });
        this.modelBlocks.background();

        this.modelBlocksSearch = new UISearchList<>(this.modelBlocks);
        this.modelBlocksSearch.label(UIKeys.GENERAL_SEARCH);
        this.modelBlocksSearch.h(20 + UIModelBlockEntityList.ROW * 4).expand();

        TourAnchors.register("model_blocks.list", () -> this.modelBlocksSearch);
        TourAnchors.register("model_blocks.form", () -> this.pickEdit);
        TourAnchors.register("model_blocks.transform", () -> this.transform);

        this.pickEdit = new UINestedEdit((editing) ->
        {
            UIFormPalette palette = UIFormPalette.open(this, editing, this.modelBlock.getProperties().getForm(), (f) ->
            {
                this.pickEdit.setForm(f);

                if (this.modelBlock != null)
                {
                    this.modelBlock.getProperties().setForm(f);
                }
            });

            palette.immersive();
            palette.title(UIKeys.MORPH_STUDIO_PICKER_MODEL_BLOCK);
            palette.editor.keys().register(Keys.MODEL_BLOCKS_TOGGLE_RENDERING, () -> this.toggleRendering = !this.toggleRendering);
            palette.editor.renderer.full(dashboard.getRoot());
            palette.editor.renderer.setTarget(this.modelBlock.getEntity());
            palette.editor.renderer.setRenderForm(() -> !this.toggleRendering);
            palette.getEvents().register(UIToggleEditorEvent.class, (e) ->
            {
                if (e.editing)
                {
                    this.addCameraController(palette);
                }
                else
                {
                    this.removeCameraController();
                }
            });
            palette.getEvents().register(UIRemovedEvent.class, (e) ->
            {
                this.scrollView.setVisible(true);
                this.draggable.setVisible(true);
            });

            palette.resize();

            if (editing)
            {
                this.addCameraController(palette);
            }

            this.scrollView.setVisible(false);
            this.draggable.setVisible(false);
        });
        this.pickEdit.keybinds();

        this.enabled = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) -> this.modelBlock.getProperties().setEnabled(b.getValue()));
        this.shadow = new UIToggle(UIKeys.MODEL_BLOCKS_SHADOW, (b) -> this.modelBlock.getProperties().setShadow(b.getValue()));
        this.global = new UIToggle(UIKeys.MODEL_BLOCKS_GLOBAL, (b) ->
        {
            this.modelBlock.getProperties().setGlobal(b.getValue());
            MinecraftClient.getInstance().worldRenderer.reload();
        });
        this.lookAt = new UIToggle(UIKeys.CAMERA_PANELS_LOOK_AT, (b) -> this.modelBlock.getProperties().setLookAt(b.getValue()));

        this.transform = new UIPropTransform();
        this.transform.enableHotkeys();
        this.transform.hotkeyDrag(this::buildGizmoDrag);

        this.hitboxMode = new UICirculate((b) ->
        {
            this.getBody().setHitboxMode(ModelBody.HitboxMode.values()[b.getValue()]);
            this.updateHitboxManualVisibility();

            if (this.getBody().getHitboxMode() == ModelBody.HitboxMode.MODEL)
            {
                this.getBody().setSolid(true);
                this.solid.setValue(true);
                this.getBody().getCollision().clear();
                this.save(this.modelBlock);
                MinecraftClient.getInstance().worldRenderer.reload();
            }
        });
        this.hitboxMode.addLabel(UIKeys.MODEL_BLOCKS_BODY_HITBOX_CUBE);
        this.hitboxMode.addLabel(UIKeys.MODEL_BLOCKS_BODY_HITBOX_FORM);
        this.hitboxMode.addLabel(UIKeys.MODEL_BLOCKS_BODY_HITBOX_MANUAL);
        this.hitboxMode.addLabel(UIKeys.MODEL_BLOCKS_BODY_HITBOX_MODEL);
        this.hitboxMode.tooltip(UIKeys.MODEL_BLOCKS_BODY_HITBOX_TOOLTIP);

        this.hitboxMinX = new UITrackpad((v) -> this.getBody().getHitboxMin().x = v.floatValue());
        this.hitboxMinY = new UITrackpad((v) -> this.getBody().getHitboxMin().y = v.floatValue());
        this.hitboxMinZ = new UITrackpad((v) -> this.getBody().getHitboxMin().z = v.floatValue());
        this.hitboxMaxX = new UITrackpad((v) -> this.getBody().getHitboxMax().x = v.floatValue());
        this.hitboxMaxY = new UITrackpad((v) -> this.getBody().getHitboxMax().y = v.floatValue());
        this.hitboxMaxZ = new UITrackpad((v) -> this.getBody().getHitboxMax().z = v.floatValue());

        this.hitboxManual = UI.column(
            UI.label(UIKeys.MODEL_BLOCKS_BODY_HITBOX_MIN),
            UI.row(this.hitboxMinX, this.hitboxMinY, this.hitboxMinZ),
            UI.label(UIKeys.MODEL_BLOCKS_BODY_HITBOX_MAX),
            UI.row(this.hitboxMaxX, this.hitboxMaxY, this.hitboxMaxZ)
        );
        this.hitboxManual.setVisible(false);

        this.solid = new UIToggle(UIKeys.MODEL_BLOCKS_BODY_SOLID, (b) -> this.getBody().setSolid(b.getValue()));
        this.cameraCollision = new UIToggle(UIKeys.MODEL_BLOCKS_BODY_CAMERA, (b) -> this.getBody().setCameraCollision(b.getValue()));

        this.hardness = new UITrackpad((v) ->
        {
            this.getBody().setHardness(v.floatValue());
            this.save(this.modelBlock);
        });
        this.hardness.limit(0).tooltip(UIKeys.MODEL_BLOCKS_BODY_HARDNESS_TOOLTIP);

        this.lightLevel = new UITrackpad((v) ->
        {
            this.getBody().setLightLevel(v.intValue());
            this.save(this.modelBlock);
        });
        this.lightLevel.limit(0, 15, true);

        this.sound = new UICirculate((b) ->
        {
            this.getBody().setSound(ModelBlockSound.values()[b.getValue()]);
            this.save(this.modelBlock);
        });
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_STONE);
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_WOOD);
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_METAL);
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_GLASS);
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_WOOL);
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_GRASS);
        this.sound.addLabel(UIKeys.MODEL_BLOCKS_BODY_SOUND_NONE);

        this.bodySection = new UISection(UIKeys.MODEL_BLOCKS_BODY).remember(sectionFolds, "body", false);

        this.bodySection.fields.add(
            this.hitboxMode,
            this.hitboxManual,
            this.solid,
            this.cameraCollision,
            UI.labelRow(UIKeys.MODEL_BLOCKS_BODY_HARDNESS, this.hardness),
            UI.labelRow(UIKeys.MODEL_BLOCKS_BODY_LIGHT, this.lightLevel),
            this.sound
        );

        IKey clipLabel = () ->
        {
            String name = this.modelBlock != null ? this.modelBlock.getProperties().getAnimationName() : "";

            return name.isEmpty() ? UIKeys.MODEL_BLOCKS_ANIMATION_NONE.get() : name;
        };

        this.animationClip = new UIButton(clipLabel, (b) -> this.openAnimationPicker());

        this.animationMode = new UICirculate((b) ->
        {
            this.modelBlock.getProperties().setAnimationMode(ActionConfig.PlaybackMode.values()[b.getValue()]);
            this.save(this.modelBlock);
        });
        this.animationMode.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_LOOP);
        this.animationMode.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_ONE_SHOT);
        this.animationMode.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_HOLD);
        this.animationMode.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_PING_PONG);

        this.animationSpeed = new UITrackpad((v) ->
        {
            this.modelBlock.getProperties().setAnimationSpeed(v.floatValue());
            this.save(this.modelBlock);
        });
        this.animationSpeed.limit(-10D, 10D);
        this.animationSpeed.values(0.05D, 0.01D, 0.1D);

        this.redstoneTrigger = new UIToggle(UIKeys.MODEL_BLOCKS_ANIMATION_REDSTONE, (b) ->
        {
            this.modelBlock.getProperties().setRedstoneTrigger(b.getValue());
            this.save(this.modelBlock);
        });

        this.animationSection = new UISection(UIKeys.MODEL_BLOCKS_ANIMATION_TITLE).remember(sectionFolds, "animation", false);
        this.animationSection.fields.add(
            UI.label(UIKeys.MODEL_BLOCKS_ANIMATION_CLIP),
            this.animationClip,
            UI.label(UIKeys.MODEL_BLOCKS_ANIMATION_MODE),
            this.animationMode,
            UI.labelRow(UIKeys.MODEL_BLOCKS_ANIMATION_SPEED, this.animationSpeed),
            this.redstoneTrigger
        );

        IKey[] slotTooltips = {
            UIKeys.MODEL_BLOCKS_EQUIPMENT_HEAD, UIKeys.MODEL_BLOCKS_EQUIPMENT_CHEST,
            UIKeys.MODEL_BLOCKS_EQUIPMENT_LEGS, UIKeys.MODEL_BLOCKS_EQUIPMENT_FEET,
            UIKeys.MODEL_BLOCKS_EQUIPMENT_MAINHAND, UIKeys.MODEL_BLOCKS_EQUIPMENT_OFFHAND
        };
        Icon[] slotIcons = {
            Icons.ARMOR_HELMET, Icons.ARMOR_CHESTPLATE,
            Icons.ARMOR_LEGGINGS, Icons.ARMOR_BOOTS,
            Icons.HOTBAR, Icons.LIMB
        };

        for (int i = 0; i < EQUIPMENT_SLOTS.length; i++)
        {
            EquipmentSlot slot = EQUIPMENT_SLOTS[i];
            UIItemStack stackUI = new UIItemStack((stack) -> this.getEquipment().set(slot, stack));

            stackUI.placeholder(slotIcons[i]).tooltip(slotTooltips[i]);
            this.equipmentSlots.put(slot, stackUI);
        }

        this.equipmentSection = new UISection(UIKeys.MODEL_BLOCKS_EQUIPMENT).remember(sectionFolds, "equipment", false);

        this.equipmentSection.fields.add(
            UI.row(this.equipmentSlots.get(EquipmentSlot.HEAD), this.equipmentSlots.get(EquipmentSlot.CHEST)),
            UI.row(this.equipmentSlots.get(EquipmentSlot.LEGS), this.equipmentSlots.get(EquipmentSlot.FEET)),
            UI.row(this.equipmentSlots.get(EquipmentSlot.MAINHAND), this.equipmentSlots.get(EquipmentSlot.OFFHAND))
        );

        this.undoButton = new UIIcon(Icons.UNDO, (b) -> this.undo());
        this.undoButton.tooltip(UIKeys.MODEL_BLOCKS_UNDO);
        this.redoButton = new UIIcon(Icons.REDO, (b) -> this.redo());
        this.redoButton.tooltip(UIKeys.MODEL_BLOCKS_REDO);
        this.historyRow = UI.row(this.undoButton, this.redoButton);
        this.historyRow.h(20);

        this.editor = UI.column(this.historyRow, this.pickEdit, this.enabled, this.shadow, this.global, this.lookAt, this.transform);

        this.scrollView = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, this.modelBlocksSearch, this.editor, this.animationSection, this.bodySection, this.equipmentSection);
        this.scrollView.scroll.cancelScrolling();

        this.draggable = UISplitter.fraction("model_blocks.options", 0.2F, 0F, 0.5F);
        this.draggable.measure(this).fromEnd().onChange(() ->
        {
            this.scrollView.w(this.draggable.getValue()).resize();
            this.draggable.resize();
        });

        this.scrollView.relative(this).x(1F).anchorX(1F).w(this.draggable.getValue()).minW(120).h(1F);
        this.draggable.relative(this.scrollView).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.fill(null, false);

        this.keys().register(Keys.MODEL_BLOCKS_TELEPORT, this::teleport);
        this.keys().register(Keys.MODEL_BLOCKS_TELEPORT_ORBIT, () ->
        {
            this.orbit.teleportPivotToSubject();
            UIUtils.playClick();
        }).strict().active(() -> this.modelBlock != null);

        this.classicList = new UIElement();
        this.classicListSplitter = UISplitter.fraction("model_blocks.list", 0.12F, 0.06F, 0.4F);
        this.classicListSplitter.measure(this).onChange(() ->
        {
            this.classicList.w(this.classicListSplitter.getValue()).resize();
            this.classicListSplitter.resize();
        });
        this.classicList.relative(this).x(0).y(0).w(this.classicListSplitter.getValue()).minW(140).h(1F);
        this.classicListSplitter.relative(this.classicList).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.classicList.add(new mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable((context) ->
        {
            context.batcher.box(this.classicList.area.x, this.classicList.area.y, this.classicList.area.ex(), this.classicList.area.ey(), 0xd0000000);
        }));
        this.classicList.setVisible(false);

        this.add(this.scrollView, this.draggable, this.classicList, this.classicListSplitter);

        UIUndoKeys undoKeys = new UIUndoKeys(this::undo, this::redo);

        undoKeys.keys().register(REDO_SHIFT, this::redo);
        this.add(undoKeys.full(this));

        this.onOpen(this::refreshBlocks);
        this.onAppear(this::enterEditing);
        this.onDisappear(this::leaveEditing);
        this.onClose(this::saveTouchedBlocks);
    }

    private void refreshBlocks()
    {
        this.updateList();

        if (this.modelBlock != null && this.modelBlock.isRemoved())
        {
            this.fill(null, true);
        }
    }

    private void enterEditing()
    {
        this.getContext().menu.main.add(this.keyDude);

        this.orbit.enabled = true;
        BBSModClient.getCameraController().add(this.orbit);

        if (this.cameraController != null)
        {
            BBSModClient.getCameraController().add(this.cameraController);
        }
    }

    private void leaveEditing()
    {
        this.keyDude.removeFromParent();
        this.gizmo.stop();

        this.orbit.enabled = false;
        BBSModClient.getCameraController().remove(this.orbit);

        if (this.cameraController != null)
        {
            BBSModClient.getCameraController().remove(this.cameraController);
        }
    }

    private void saveTouchedBlocks()
    {
        this.removeCameraController();

        for (ModelBlockEntity entity : this.toSave)
        {
            this.save(entity);
        }

        this.toSave.clear();
        this.histories.clear();
    }

    private boolean canUseHistory()
    {
        return this.modelBlock != null && this.canOrbit();
    }

    private ModelBlockHistory history()
    {
        return this.histories.computeIfAbsent(this.modelBlock, (b) -> new ModelBlockHistory(b.getProperties()));
    }

    private void undo()
    {
        boolean global = this.canUseHistory() && this.modelBlock.getProperties().isGlobal();

        if (this.canUseHistory() && this.history().undo(this.modelBlock.getProperties()))
        {
            this.restored(UIKeys.MODEL_BLOCKS_UNDONE, global);
        }
    }

    private void redo()
    {
        boolean global = this.canUseHistory() && this.modelBlock.getProperties().isGlobal();

        if (this.canUseHistory() && this.history().redo(this.modelBlock.getProperties()))
        {
            this.restored(UIKeys.MODEL_BLOCKS_REDONE, global);
        }
    }

    private void restored(IKey notice, boolean wasGlobal)
    {
        this.gizmo.stop();
        this.fillData();
        this.save(this.modelBlock);
        this.toSave.add(this.modelBlock);
        if (wasGlobal != this.modelBlock.getProperties().isGlobal())
        {
            MinecraftClient.getInstance().worldRenderer.reload();
        }

        this.updateHistoryButtons();
        UIUtils.playClick();
        this.getContext().notifyInfo(notice);
    }

    private void updateHistoryButtons()
    {
        boolean usable = this.canUseHistory();

        this.undoButton.setEnabled(usable && this.history().canUndo());
        this.redoButton.setEnabled(usable && this.history().canRedo());
    }

    @Override
    public void update()
    {
        super.update();

        if (this.canUseHistory())
        {
            boolean busy = Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_LEFT)
                || Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                || this.transform.isUserEditing();

            this.history().poll(this.modelBlock.getProperties(), busy);
        }

        this.updateHistoryButtons();
    }

    private void teleport()
    {
        if (this.modelBlock != null)
        {
            BlockPos pos = this.modelBlock.getPos();

            PlayerUtils.teleport(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            UIUtils.playClick();
        }
    }

    public ModelBlockEntity getModelBlock()
    {
        return this.modelBlock;
    }

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.gizmoStencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.gizmoProjection;
    }

    @Override
    public Area getGizmoArea()
    {
        UIContext context = this.getContext();

        return context != null ? context.menu.viewport : this.area;
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        if (this.modelBlock == null)
        {
            return false;
        }

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, this.transform, this.buildGizmoDrag());
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
    }

    private GizmoDrag buildGizmoDrag()
    {
        if (this.modelBlock == null)
        {
            return null;
        }

        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(this.gizmoCamera, this.getGizmoArea());
        Transform transform = this.modelBlock.getProperties().getTransform();

        if (drag != null && transform != null)
        {
            BlockPos pos = this.modelBlock.getPos();

            drag.setJacobian(GizmoDrag.computeTranslateJacobian(
                transform,
                () -> new Vector3f(
                    pos.getX() + 0.5F + transform.translate.x,
                    pos.getY() + transform.translate.y,
                    pos.getZ() + 0.5F + transform.translate.z
                )
            ));
            drag.setRotateAxes(GizmoDrag.computeRotateAxes(
                transform,
                () -> MatrixStackUtils.stripScale(transform.createMatrix())
            ));
            drag.setFrameAxes(new Matrix4f().set(transform.createRotationMatrix()), new Matrix4f());
        }

        return drag;
    }

    public boolean isShowingGizmo(ModelBlockEntity entity)
    {
        return this.modelBlock == entity && this.canShowGizmo();
    }

    private boolean canShowGizmo()
    {
        return this.modelBlock != null
            && BBSSettings.gizmos.get()
            && !UIBaseMenu.isHideGizmoHeld()
            && this.getChildren(UIFormPalette.class).isEmpty();
    }

    private void renderGizmo(WorldRenderContext context, Vec3d cameraPos)
    {
        if (!this.canShowGizmo())
        {
            return;
        }

        MatrixStack stack = context.matrixStack();

        this.gizmoProjection.set(RenderSystem.getProjectionMatrix());
        this.gizmoCamera.projection.set(this.gizmoProjection);
        this.gizmoCamera.view.set(stack.peek().getPositionMatrix());
        this.gizmoCamera.position.set(cameraPos.x, cameraPos.y, cameraPos.z);

        stack.push();
        this.applyGizmoOrigin(stack, cameraPos);
        TransformSpace space = this.transform.getSpace();

        Gizmo.INSTANCE.reorientForSpace(stack, space == TransformSpace.PARENT ? TransformSpace.GLOBAL : space, this.gizmoCamera.view, null);
        Gizmo.INSTANCE.captureVisual(stack);
        stack.pop();
    }

    private void applyGizmoOrigin(MatrixStack stack, Vec3d cameraPos)
    {
        BlockPos pos = this.modelBlock.getPos();
        Transform transform = this.modelBlock.getProperties().getTransform();

        stack.translate(
            pos.getX() + 0.5D + transform.translate.x - cameraPos.x,
            pos.getY() + transform.translate.y - cameraPos.y,
            pos.getZ() + 0.5D + transform.translate.z - cameraPos.z
        );

        if (this.transform.getSpace().placesOnOwnFrame())
        {
            MatrixStackUtils.multiply(stack, new Matrix4f().set(transform.createRotationMatrix()));
        }
    }

    private void renderGizmoStencilInterface(UIContext context)
    {
        if (!this.canShowGizmo())
        {
            this.gizmoStencil.clearPicking();

            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        this.gizmoStencil.setup(Link.bbs("stencil_model_block"));

        int w = mc.getWindow().getWidth();
        int h = mc.getWindow().getHeight();
        Texture texture = this.gizmoStencil.getFramebuffer().getMainTexture();

        if (texture.width != w || texture.height != h)
        {
            this.gizmoStencil.resize(w, h);
        }

        this.gizmoStencilMap.setup();

        context.batcher.flush();
        this.gizmoStencil.apply();

        Gizmo.INSTANCE.renderStencilInterface(context, this.gizmoProjection, this.getGizmoArea());

        this.gizmoStencil.pick((int) mc.mouse.getX(), (int) (h - mc.mouse.getY()), Math.round(BBSSettings.gizmoHoverTolerance.get() * BBSModClient.getGUIScale()), Gizmo.STENCIL_MAX);
        this.gizmoStencil.unbind(this.gizmoStencilMap);

        mchorse.bbs_mod.utils.GuiState.restoreMainTarget();
    }

    private void addCameraController(UIFormPalette palette)
    {
        if (this.cameraController == null)
        {
            this.cameraController = new ImmersiveModelBlockCameraController(palette.editor.renderer, this.modelBlock);

            BBSModClient.getCameraController().add(this.cameraController);

            Transform transform = this.modelBlock.getProperties().getTransform().copy();

            transform.translate.set(0F, 0F, 0F);
            palette.editor.renderer.setTransform(transform.createMatrix());
        }
    }

    private void removeCameraController()
    {
        if (this.cameraController != null)
        {
            BBSModClient.getCameraController().remove(this.cameraController);

            this.cameraController = null;
        }
    }

    @Override
    public boolean needsBackground()
    {
        return false;
    }

    @Override
    public boolean canPause()
    {
        return false;
    }

    private void updateList()
    {
        this.modelBlocks.setBlocks(BBSRendering.capturedModelBlocks);

        this.modelBlocks.filter(this.modelBlocksSearch.search.getText());

        this.fill(this.modelBlock, true);
    }

    public void fill(ModelBlockEntity modelBlock, boolean select)
    {
        if (modelBlock != null)
        {
            this.toSave.add(modelBlock);
        }

        boolean switched = modelBlock != null && modelBlock != this.modelBlock;

        if (this.modelBlock != null && this.modelBlock != modelBlock && !this.modelBlock.isRemoved() && this.histories.containsKey(this.modelBlock))
        {
            this.histories.get(this.modelBlock).commit(this.modelBlock.getProperties());
        }

        this.modelBlock = modelBlock;

        if (switched)
        {
            this.orbit.teleportPivotToSubject();
        }

        if (modelBlock != null)
        {
            this.history();
            this.fillData();
        }

        this.updateHistoryButtons();

        this.setEditorVisible(modelBlock != null);

        if (select)
        {
            this.modelBlocks.setCurrentScroll(modelBlock);
        }
    }

    private void setEditorVisible(boolean visible)
    {
        if (this.editor.isVisible() == visible)
        {
            return;
        }

        this.editor.setVisible(visible);
        this.animationSection.setVisible(visible);
        this.bodySection.setVisible(visible);
        this.equipmentSection.setVisible(visible);
        this.scrollView.resize();
    }

    private void openAnimationPicker()
    {
        if (this.modelBlock == null)
        {
            return;
        }

        List<String> names = new ArrayList<>();
        Form form = this.modelBlock.getProperties().getForm();

        if (form instanceof ModelForm modelForm)
        {
            ModelInstance model = ModelFormRenderer.getModel(modelForm);

            if (model != null && model.animations != null)
            {
                for (Animation anim : model.animations.getAll())
                {
                    names.add(anim.id);
                }
            }
        }

        names.sort(String::compareToIgnoreCase);

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.NONE, UIKeys.MODEL_BLOCKS_ANIMATION_NONE, () ->
            {
                this.modelBlock.getProperties().setAnimationName("");
                this.save(this.modelBlock);
            });

            for (String name : names)
            {
                menu.action(Icons.PLAY, IKey.raw(name), () ->
                {
                    this.modelBlock.getProperties().setAnimationName(name);
                    this.save(this.modelBlock);
                });
            }
        });
    }

    private ModelBody getBody()
    {
        return this.modelBlock.getProperties().getBody();
    }

    private ModelEquipment getEquipment()
    {
        return this.modelBlock.getProperties().getEquipment();
    }

    private void updateHitboxManualVisibility()
    {
        boolean manual = this.getBody().getHitboxMode() == ModelBody.HitboxMode.MANUAL;

        if (this.hitboxManual.isVisible() != manual)
        {
            this.hitboxManual.setVisible(manual);
            this.scrollView.resize();
        }
    }

    private void fillData()
    {
        ModelProperties properties = this.modelBlock.getProperties();

        this.pickEdit.setForm(properties.getForm());
        this.transform.setTransform(properties.getTransform());
        this.enabled.setValue(properties.isEnabled());
        this.shadow.setValue(properties.isShadow());
        this.global.setValue(properties.isGlobal());
        this.lookAt.setValue(properties.isLookAt());

        this.animationMode.setValue(properties.getAnimationMode().ordinal());
        this.animationSpeed.setValue(properties.getAnimationSpeed());
        this.redstoneTrigger.setValue(properties.isRedstoneTrigger());

        ModelBody body = properties.getBody();

        this.hitboxMode.setValue(body.getHitboxMode().ordinal());
        this.hitboxMinX.setValue(body.getHitboxMin().x);
        this.hitboxMinY.setValue(body.getHitboxMin().y);
        this.hitboxMinZ.setValue(body.getHitboxMin().z);
        this.hitboxMaxX.setValue(body.getHitboxMax().x);
        this.hitboxMaxY.setValue(body.getHitboxMax().y);
        this.hitboxMaxZ.setValue(body.getHitboxMax().z);
        this.solid.setValue(body.isSolid());
        this.cameraCollision.setValue(body.isCameraCollision());
        this.hardness.setValue(body.getHardness());
        this.lightLevel.setValue(body.getLightLevel());
        this.sound.setValue(body.getSound().ordinal());
        this.updateHitboxManualVisibility();

        ModelEquipment equipment = properties.getEquipment();

        for (EquipmentSlot slot : EQUIPMENT_SLOTS)
        {
            this.equipmentSlots.get(slot).setStack(equipment.get(slot));
        }
    }

    private void save(ModelBlockEntity modelBlock)
    {
        if (modelBlock != null)
        {
            this.bakeCollision(modelBlock);

            ClientNetwork.sendModelBlockForm(modelBlock.getPos(), modelBlock);
        }
    }

    private void bakeCollision(ModelBlockEntity modelBlock)
    {
        ModelCollisionBaker.Outcome outcome = ModelCollisionBaker.bake(modelBlock);
        UIContext context = this.getContext();

        if (context == null)
        {
            return;
        }

        if (outcome == ModelCollisionBaker.Outcome.BAKED)
        {
            context.notifyInfo(UIKeys.MODEL_BLOCKS_BODY_COLLISION_BAKED);
        }
        else if (outcome == ModelCollisionBaker.Outcome.FAILED)
        {
            context.notifyError(UIKeys.MODEL_BLOCKS_BODY_COLLISION_FAILED);
        }
    }

    private boolean canOrbit()
    {
        return this.getChildren(UIFormPalette.class).isEmpty();
    }

    private void startOrbit(UIContext context)
    {
        if (this.canOrbit() && this.area.isInside(context))
        {
            this.orbit.start(context);
        }
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (super.subMouseClicked(context))
        {
            return true;
        }

        if (this.canShowGizmo() && this.gizmo.mouseClickedHandle(context))
        {
            return true;
        }

        boolean sphereHovered = this.canShowGizmo() && this.gizmo.isSphereHovered();

        if (this.hovered != null && context.mouseButton == 0 && BBSSettings.clickModelBlocks.get() && !sphereHovered)
        {
            this.fill(this.hovered, true);

            this.startOrbit(context);

            return false;
        }

        if (this.canShowGizmo() && this.gizmo.mouseClickedSphere(context))
        {
            return true;
        }

        this.startOrbit(context);

        return false;
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.canOrbit() && this.area.isInside(context) && this.orbit.zoom(context.mouseWheel))
        {
            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        boolean consumed = this.canShowGizmo() && this.gizmo.mouseReleased(context);

        this.gizmo.stop();
        this.orbit.stop();

        return super.subMouseReleased(context) || consumed;
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.canOrbit() && this.orbit.keyPressed(context, this.area))
        {
            return true;
        }

        return super.subKeyPressed(context);
    }

    private void syncClassicList()
    {
        boolean classic = ClassicTheme.on();

        if (classic != this.classicListApplied)
        {
            this.classicListApplied = classic;

            if (classic)
            {
                this.scrollView.remove(this.modelBlocksSearch);
                this.classicList.add(this.modelBlocksSearch);
                this.modelBlocksSearch.relative(this.classicList).x(4).y(4).w(1F, -8).h(1F, -8);
            }
            else
            {
                this.classicList.remove(this.modelBlocksSearch);
                this.modelBlocksSearch.getFlex().relative = null;
                this.modelBlocksSearch.x(0).y(0).w(0).h(20 + UIModelBlockEntityList.ROW * 4);
                this.scrollView.addBefore(this.editor, this.modelBlocksSearch);
            }

            this.scrollView.resize();
            this.classicList.resize();
        }

        this.classicList.setVisible(classic && this.scrollView.isVisible());
        this.classicListSplitter.setVisible(classic && this.scrollView.isVisible());
    }

    @Override
    public void render(UIContext context)
    {
        this.syncClassicList();

        if (this.canOrbit())
        {
            this.orbit.handleOrbiting(context);
            this.orbit.update(context);
        }

        this.renderGizmoStencilInterface(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderGizmo(context);
            this.gizmo.update(context);
        }

        String label = UIKeys.FILM_CONTROLLER_SPEED.format(this.dashboard.orbit.speed.getValue()).get();
        FontRenderer font = context.batcher.getFont();
        int w = font.getWidth(label);
        int x = (this.scrollView.isVisible() ? this.scrollView.area.x : this.area.ex()) - w - 5;
        int y = this.area.ey() - font.getHeight() - 5;

        context.batcher.textCard(label, x, y, Colors.WHITE, Colors.A50);

        if (this.scrollView.isVisible())
        {
            this.scrollView.area.render(context.batcher, ClassicTheme.on() ? 0xd0000000 : BBSSettings.deepSurface());
        }

        BBSSettings.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = false;
        }

        this.renderGizmoHover(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderSphereHighlight(context);
            this.gizmo.renderReadout(context);
        }
    }

    private void renderGizmoHover(UIContext context)
    {
        if (!this.canShowGizmo() || !this.gizmoStencil.hasPicked())
        {
            return;
        }

        Texture texture = this.gizmoStencil.getFramebuffer().getMainTexture();
        int w = texture.width;
        int h = texture.height;

        ShaderProgram previewProgram = BBSShaders.getPickerPreviewProgram();
        GlUniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(this.gizmoStencil.getIndex());
        }

        GlUniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();

            highlight.set(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.texturedBox(BBSShaders::getPickerPreviewProgram, texture.id, Colors.WHITE, 0, 0, context.menu.width, context.menu.height, 0, h, w, 0, w, h);
    }

    @Override
    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        Camera camera = context.camera();
        Vec3d pos = camera.getPos();

        MinecraftClient mc = MinecraftClient.getInstance();
        double x = mc.mouse.getX();
        double y = mc.mouse.getY();

        this.mouseDirection.set(CameraUtils.getMouseDirection(
            RenderSystem.getProjectionMatrix(),
            mchorse.bbs_mod.utils.WorldViewCompat.view(context),
            (int) x, (int) y, 0, 0, mc.getWindow().getWidth(), mc.getWindow().getHeight()
        ));
        this.hovered = this.getClosestObject(new Vector3d(pos.x, pos.y, pos.z), this.mouseDirection);

        RenderSystem.enableDepthTest();

        for (ModelBlockEntity entity : this.modelBlocks.getList())
        {
            BlockPos blockPos = entity.getPos();

            if (!this.isEditing(entity))
            {
                context.matrixStack().push();
                context.matrixStack().translate(blockPos.getX() - pos.x, blockPos.getY() - pos.y, blockPos.getZ() - pos.z);

                Box box = entity.getShape().getBoundingBox();

                if (this.hovered == entity || entity == this.modelBlock)
                {
                    Draw.renderBox(context.matrixStack(), box.minX, box.minY, box.minZ, box.maxX - box.minX, box.maxY - box.minY, box.maxZ - box.minZ, 0, 0.5F, 1F);
                }
                else
                {
                    Draw.renderBox(context.matrixStack(), box.minX, box.minY, box.minZ, box.maxX - box.minX, box.maxY - box.minY, box.maxZ - box.minZ);
                }

                context.matrixStack().pop();
            }
        }

        RenderSystem.disableDepthTest();

        this.renderGizmo(context, pos);
    }

    private ModelBlockEntity getClosestObject(Vector3d finalPosition, Vector3f mouseDirection)
    {
        ModelBlockEntity closest = null;

        for (ModelBlockEntity object : this.modelBlocks.getList())
        {
            AABB aabb = this.getHitbox(object);

            if (aabb.intersectsRay(finalPosition, mouseDirection))
            {
                if (closest == null)
                {
                    closest = object;
                }
                else
                {
                    AABB aabb2 = this.getHitbox(closest);

                    if (finalPosition.distanceSquared(aabb.x, aabb.y, aabb.z) < finalPosition.distanceSquared(aabb2.x, aabb2.y, aabb2.z))
                    {
                        closest = object;
                    }
                }
            }
        }
        return closest;
    }

    private AABB getHitbox(ModelBlockEntity closest)
    {
        BlockPos pos = closest.getPos();
        Box box = closest.getShape().getBoundingBox();

        return new AABB(
            pos.getX() + box.minX, pos.getY() + box.minY, pos.getZ() + box.minZ,
            box.maxX - box.minX, box.maxY - box.minY, box.maxZ - box.minZ
        );
    }

    public boolean isEditing(ModelBlockEntity entity)
    {
        if (this.modelBlock == entity)
        {
            List<UIFormPalette> children = this.getChildren(UIFormPalette.class);

            if (!children.isEmpty())
            {
                return children.get(0).editor.isEditing();
            }
        }

        return false;
    }
}
