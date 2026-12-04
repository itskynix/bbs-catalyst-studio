package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.utils.ClientCompat;
import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.structures.UIStructureSaveMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.InputRenderer;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;

import java.util.ArrayList;
import java.util.List;

public class StructureWand
{
    public static final int COLOR_A = 0x4fb4ff;
    public static final int COLOR_B = 0xffb04a;

    private static final float FACE_HOVER = 0.28F;
    private static final float CORNER_FILL = 0.3F;
    private static final float GHOST = 0.35F;

    private static final int STEP = 1;

    private static final Color COLOR = new Color();

    private static final String[] TOOLTIP = {
        "item.bbs.structure_wand.tooltip.corners",
        "item.bbs.structure_wand.tooltip.faces",
        "item.bbs.structure_wand.tooltip.save"
    };

    private static final int ROW = 20;

    private static final int COLUMN_GAP = 18;

    private static String lastName = "";

    private static String pendingRecent;

    private static Direction face;

    private static BlockPos pick;

    public static void register()
    {
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> isHolding(player, hand) ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> isHolding(player, hand) ? ActionResult.FAIL : ActionResult.PASS);

        //? if >=1.21
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) ->
        //? if <1.21
        /*ItemTooltipCallback.EVENT.register((stack, context, lines) ->*/
        {
            if (stack.isOf(BBSMod.STRUCTURE_WAND_ITEM))
            {
                for (String line : TOOLTIP)
                {
                    lines.add(Text.translatable(line).formatted(Formatting.GRAY));
                }
            }
        });
    }

    public static boolean onAttack()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!isActive(mc))
        {
            return false;
        }

        if (Window.isAltPressed())
        {
            StructureSelection.clear();
        }
        else
        {
            StructureSelection.setA(pick(mc));
        }

        mc.player.swingHand(getHand(mc.player));

        return true;
    }

    public static boolean onUse()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!isActive(mc))
        {
            return false;
        }

        if (Window.isAltPressed())
        {
            if (StructureSelection.isReady())
            {
                openSave();
            }
        }
        else
        {
            StructureSelection.setB(pick(mc));
            mc.player.swingHand(getHand(mc.player));
        }

        return true;
    }

    public static boolean onScroll(double vertical)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!isActive(mc) || face == null || vertical == 0 || !StructureSelection.isReady())
        {
            return false;
        }

        int amount = vertical > 0 ? -STEP : STEP;

        if (Window.isAltPressed())
        {
            StructureSelection.move(face, amount);
        }
        else
        {
            StructureSelection.push(face, amount);
        }

        return true;
    }

    private static boolean isActive(MinecraftClient mc)
    {
        return mc.player != null && mc.currentScreen == null && isHolding(mc.player);
    }

    private static BlockPos pick(MinecraftClient mc)
    {
        HitResult hit = mc.crosshairTarget;

        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
        {
            return blockHit.getBlockPos();
        }

        float tickDelta = mc./*$ gtd*/getRenderTickCounter().getTickDelta(true)/**/;
        Vec3d eye = mc.player.getCameraPosVec(tickDelta);
        Vec3d look = mc.player.getRotationVec(tickDelta);
        double reach = mc.interactionManager == null ? 4.5 : ClientCompat.getReach(mc);

        return BlockPos.ofFloored(eye.add(look.multiply(reach)));
    }

    private static boolean isHolding(PlayerEntity player, Hand hand)
    {
        return player.getStackInHand(hand).isOf(BBSMod.STRUCTURE_WAND_ITEM);
    }

    private static boolean isHolding(PlayerEntity player)
    {
        return isHolding(player, Hand.MAIN_HAND) || isHolding(player, Hand.OFF_HAND);
    }

    public static boolean isHolding()
    {
        PlayerEntity player = MinecraftClient.getInstance().player;

        return player != null && isHolding(player);
    }

    private static Hand getHand(PlayerEntity player)
    {
        return isHolding(player, Hand.MAIN_HAND) ? Hand.MAIN_HAND : Hand.OFF_HAND;
    }

    private static void openSave()
    {
        UIScreen.open(new UIStructureSaveMenu(lastName, StructureWand::save));
    }

    public static void save(String name, boolean toRecent)
    {
        if (name.isEmpty() || !StructureSelection.isReady())
        {
            return;
        }

        lastName = name;
        pendingRecent = toRecent ? name : null;

        ClientNetwork.sendSaveStructure(name, StructureSelection.getMin(), StructureSelection.getMax());
    }

    public static void onSaved(boolean ok, String name)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        StructureManager.invalidate();

        if (mc.player != null)
        {
            mc.player.sendMessage(Text.literal((ok ? UIKeys.STRUCTURE_WAND_SAVED : UIKeys.STRUCTURE_WAND_SAVE_FAILED).format(name).get()), true);
        }

        if (ok && name.equals(pendingRecent))
        {
            addRecentForm(name);
        }

        pendingRecent = null;
    }

    private static void addRecentForm(String path)
    {
        StructureForm form = new StructureForm();

        form.structure.set(StructureManager.assetId(path));

        BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).addForm(form);
    }

    public static void renderWorld(WorldRenderContext context)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null || !isHolding(mc.player))
        {
            face = null;
            pick = null;

            return;
        }

        float tickDelta = context./*$ wtd*/tickCounter().getTickDelta(true)/**/;
        Vec3d camera = context.camera().getPos();
        Box box = StructureSelection.getBox();

        pick = pick(mc);
        face = box == null ? null : findFace(mc.player.getCameraPosVec(tickDelta), mc.player.getRotationVec(tickDelta), box);

        MatrixStack stack = context.matrixStack();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();

        if (box != null)
        {
            renderBox(stack, camera, box);
        }

        BlockPos a = StructureSelection.getA();
        BlockPos b = StructureSelection.getB();

        if (a != null)
        {
            renderCorner(stack, camera, a, COLOR_A);
        }

        if (b != null)
        {
            renderCorner(stack, camera, b, COLOR_B);
        }

        if (!pick.equals(a) && !pick.equals(b))
        {
            renderGhost(stack, camera, pick);
        }

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static Direction findFace(Vec3d origin, Vec3d direction, Box box)
    {
        double tNear = Double.NEGATIVE_INFINITY;
        double tFar = Double.POSITIVE_INFINITY;
        Direction near = null;
        Direction far = null;

        for (Direction.Axis axis : Direction.Axis.values())
        {
            double o = origin.getComponentAlongAxis(axis);
            double d = direction.getComponentAlongAxis(axis);
            double lo = box.getMin(axis);
            double hi = box.getMax(axis);

            if (Math.abs(d) < 1E-9)
            {
                if (o < lo || o > hi)
                {
                    return null;
                }

                continue;
            }

            double tLo = (lo - o) / d;
            double tHi = (hi - o) / d;
            Direction loFace = Direction.from(axis, Direction.AxisDirection.NEGATIVE);
            Direction hiFace = Direction.from(axis, Direction.AxisDirection.POSITIVE);
            double tEnter = Math.min(tLo, tHi);
            double tExit = Math.max(tLo, tHi);

            if (tEnter > tNear)
            {
                tNear = tEnter;
                near = tLo < tHi ? loFace : hiFace;
            }

            if (tExit < tFar)
            {
                tFar = tExit;
                far = tLo < tHi ? hiFace : loFace;
            }
        }

        if (tNear > tFar || tFar < 0)
        {
            return null;
        }

        return tNear > 0 ? near : far;
    }

    private static void renderBox(MatrixStack stack, Vec3d camera, Box box)
    {
        float w = (float) (box.maxX - box.minX);
        float h = (float) (box.maxY - box.minY);
        float d = (float) (box.maxZ - box.minZ);

        COLOR.set(BBSSettings.primaryColor.get());

        stack.push();
        stack.translate(box.minX - camera.x, box.minY - camera.y, box.minZ - camera.z);

        if (face != null)
        {
            BufferBuilder builder;

            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            fillFace(builder, stack, face, w, h, d, COLOR.r, COLOR.g, COLOR.b, FACE_HOVER);
            Bufs.draw(builder);
        }

        Draw.renderBox(stack, 0, 0, 0, w, h, d, COLOR.r, COLOR.g, COLOR.b, 1F);

        if (face != null)
        {
            boolean positive = face.getDirection() == Direction.AxisDirection.POSITIVE;
            Direction.Axis axis = face.getAxis();
            float x = axis == Direction.Axis.X && positive ? w : 0;
            float y = axis == Direction.Axis.Y && positive ? h : 0;
            float z = axis == Direction.Axis.Z && positive ? d : 0;

            Draw.renderBox(stack, x, y, z, axis == Direction.Axis.X ? 0 : w, axis == Direction.Axis.Y ? 0 : h, axis == Direction.Axis.Z ? 0 : d, 1F, 1F, 1F, 0.9F);
        }

        stack.pop();
    }

    private static void fillFace(BufferBuilder builder, MatrixStack stack, Direction side, float w, float h, float d, float r, float g, float b, float a)
    {
        switch (side)
        {
            case WEST -> Draw.fillQuad(builder, stack, 0, 0, 0, 0, 0, d, 0, h, d, 0, h, 0, r, g, b, a);
            case EAST -> Draw.fillQuad(builder, stack, w, 0, 0, w, 0, d, w, h, d, w, h, 0, r, g, b, a);
            case DOWN -> Draw.fillQuad(builder, stack, 0, 0, 0, w, 0, 0, w, 0, d, 0, 0, d, r, g, b, a);
            case UP -> Draw.fillQuad(builder, stack, 0, h, 0, w, h, 0, w, h, d, 0, h, d, r, g, b, a);
            case NORTH -> Draw.fillQuad(builder, stack, 0, 0, 0, w, 0, 0, w, h, 0, 0, h, 0, r, g, b, a);
            case SOUTH -> Draw.fillQuad(builder, stack, 0, 0, d, w, 0, d, w, h, d, 0, h, d, r, g, b, a);
        }
    }

    private static void renderCorner(MatrixStack stack, Vec3d camera, BlockPos pos, int color)
    {
        float r = Colors.getR(color);
        float g = Colors.getG(color);
        float b = Colors.getB(color);

        stack.push();
        stack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);

        BufferBuilder builder;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Draw.fillBox(builder, stack, 0, 0, 0, 1, 1, 1, r, g, b, CORNER_FILL);
        Bufs.draw(builder);

        Draw.renderBox(stack, 0, 0, 0, 1, 1, 1, r, g, b, 1F);

        stack.pop();
    }

    private static void renderGhost(MatrixStack stack, Vec3d camera, BlockPos pos)
    {
        stack.push();
        stack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        Draw.renderBox(stack, 0, 0, 0, 1, 1, 1, 1F, 1F, 1F, GHOST);
        stack.pop();
    }

    public enum Glyph
    {
        LMB, RMB, WHEEL, ALT, SHIFT
    }

    public record Hint(String label, int color, Glyph... glyphs)
    {
        private static final int JOIN = 9;
        private static final int AFTER = 5;

        public int width(FontRenderer font)
        {
            int width = 0;

            for (int i = 0; i < this.glyphs.length; i++)
            {
                width += glyphWidth(font, this.glyphs[i]) + (i > 0 ? JOIN : 0);
            }

            return width + AFTER + font.getWidth(this.label);
        }

        public void render(Batcher2D batcher, int x, int y)
        {
            FontRenderer font = batcher.getFont();

            for (int i = 0; i < this.glyphs.length; i++)
            {
                if (i > 0)
                {
                    batcher.textShadow("+", x + 2, y + (ROW - font.getHeight()) / 2F, Colors.LIGHTER_GRAY);
                    x += JOIN;
                }

                x += renderGlyph(batcher, this.glyphs[i], x, y);
            }

            batcher.textShadow(this.label, x + AFTER, y + (ROW - font.getHeight()) / 2F, this.color);
        }

        private static int glyphWidth(FontRenderer font, Glyph glyph)
        {
            return glyph == Glyph.ALT || glyph == Glyph.SHIFT ? 16 + font.getWidth(keyName(glyph)) : InputRenderer.MOUSE_WIDTH;
        }

        private static String keyName(Glyph glyph)
        {
            return glyph == Glyph.SHIFT ? "Shift" : "Alt";
        }

        private static int renderGlyph(Batcher2D batcher, Glyph glyph, int x, int y)
        {
            if (glyph == Glyph.ALT || glyph == Glyph.SHIFT)
            {
                int width = glyphWidth(batcher.getFont(), glyph);

                batcher.icon(Icons.KEY_CAP_LEFT, x, y);
                batcher.iconArea(Icons.KEY_CAP_REPEATABLE, x + 4, y, width - 8, ROW);
                batcher.icon(Icons.KEY_CAP_RIGHT, x + width, y, 1F, 0F);
                batcher.text(keyName(glyph), x + 8, y + 5, Colors.A100);

                return width;
            }

            InputRenderer.renderMouseButtons(batcher, x, y + (ROW - InputRenderer.MOUSE_HEIGHT) / 2, 0, glyph == Glyph.LMB, glyph == Glyph.RMB, glyph == Glyph.WHEEL, false);

            return InputRenderer.MOUSE_WIDTH;
        }
    }

    public static void renderHud(Batcher2D batcher)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null || mc.currentScreen != null || mc.options.hudHidden || !isHolding(mc.player))
        {
            return;
        }

        FontRenderer font = batcher.getFont();
        boolean ready = StructureSelection.isReady();
        List<Hint> plain = new ArrayList<>();
        List<Hint> alt = new ArrayList<>();

        plain.add(new Hint(UIKeys.STRUCTURE_WAND_CORNER_A.get(), COLOR_A, Glyph.LMB));
        plain.add(new Hint(UIKeys.STRUCTURE_WAND_CORNER_B.get(), COLOR_B, Glyph.RMB));

        if (ready)
        {
            alt.add(new Hint(UIKeys.STRUCTURE_WAND_CLEAR.get(), Colors.WHITE, Glyph.ALT, Glyph.LMB));
            alt.add(new Hint(UIKeys.STRUCTURE_WAND_SAVE.get(), Colors.WHITE, Glyph.ALT, Glyph.RMB));

            if (face != null)
            {
                plain.add(new Hint(UIKeys.STRUCTURE_WAND_PUSH.get(), Colors.WHITE, Glyph.WHEEL));
                alt.add(new Hint(UIKeys.STRUCTURE_WAND_MOVE.get(), Colors.WHITE, Glyph.ALT, Glyph.WHEEL));
            }
        }

        int leftWidth = columnWidth(font, plain);
        int rightWidth = columnWidth(font, alt);
        int total = leftWidth + (rightWidth == 0 ? 0 : COLUMN_GAP + rightWidth);
        int rows = Math.max(plain.size(), alt.size());

        int width = mc.getWindow().getScaledWidth();
        int height = mc.getWindow().getScaledHeight();

        int y = height - 54 - rows * ROW;
        int x = (width - total) / 2;

        renderStatus(batcher, font, ready, width, y - 13);

        for (int i = 0; i < rows; i++)
        {
            if (i < plain.size())
            {
                plain.get(i).render(batcher, x, y + i * ROW);
            }

            if (i < alt.size())
            {
                alt.get(i).render(batcher, x + leftWidth + COLUMN_GAP, y + i * ROW);
            }
        }
    }

    public static void renderHints(Batcher2D batcher, List<Hint> plain, List<Hint> modified, String status, int statusColor)
    {
        renderHints(batcher, plain, modified, status, statusColor, null);
    }

    public static void renderHints(Batcher2D batcher, List<Hint> plain, List<Hint> modified, String status, int statusColor, String notice)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        FontRenderer font = batcher.getFont();
        int leftWidth = columnWidth(font, plain);
        int rightWidth = columnWidth(font, modified);
        int total = leftWidth + (rightWidth == 0 ? 0 : COLUMN_GAP + rightWidth);
        int rows = Math.max(plain.size(), modified.size());
        int width = mc.getWindow().getScaledWidth();
        int height = mc.getWindow().getScaledHeight();
        int y = height - 54 - rows * ROW;
        int x = (width - total) / 2;

        if (status != null && !status.isEmpty())
        {
            batcher.textShadow(status, (width - font.getWidth(status)) / 2F, y - 13, statusColor);
        }

        if (notice != null && !notice.isEmpty())
        {
            batcher.textShadow(notice, (width - font.getWidth(notice)) / 2F, y - 26, 0xffffe066);
        }

        for (int i = 0; i < rows; i++)
        {
            if (i < plain.size())
            {
                plain.get(i).render(batcher, x, y + i * ROW);
            }

            if (i < modified.size())
            {
                modified.get(i).render(batcher, x + leftWidth + COLUMN_GAP, y + i * ROW);
            }
        }
    }

    private static int columnWidth(FontRenderer font, List<Hint> hints)
    {
        int width = 0;

        for (Hint hint : hints)
        {
            width = Math.max(width, hint.width(font));
        }

        return width;
    }

    private static void renderStatus(Batcher2D batcher, FontRenderer font, boolean ready, int width, int y)
    {
        String status;
        int statusColor = Colors.WHITE;
        String detail = null;

        if (ready)
        {
            Vec3i size = StructureSelection.getSize();

            status = size.getX() + " × " + size.getY() + " × " + size.getZ();
            detail = UIKeys.STRUCTURE_WAND_BLOCKS.format(String.valueOf(StructureSelection.getVolume())).get();
        }
        else if (!StructureSelection.isEmpty())
        {
            BlockPos corner = StructureSelection.getA() != null ? StructureSelection.getA() : StructureSelection.getB();

            status = (StructureSelection.getA() != null ? "A" : "B") + "  " + corner.getX() + "  " + corner.getY() + "  " + corner.getZ();
            statusColor = StructureSelection.getA() != null ? COLOR_A : COLOR_B;
        }
        else
        {
            return;
        }

        String line = detail == null ? status : status + "   ·   " + detail;
        int lineX = (width - font.getWidth(line)) / 2;

        batcher.textShadow(status, lineX, y, statusColor);

        if (detail != null)
        {
            batcher.textShadow("   ·   " + detail, lineX + font.getWidth(status), y, Colors.LIGHTER_GRAY);
        }
    }

}
