package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.recap.RecapOption;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.recap.RecapTime;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

import java.util.List;

public class UIRecapViewport extends UIElement
{
    private static final int ROW = 24;
    private static final int BUTTON = 22;
    private static final int GAP = 3;

    private final UIRecapEditor editor;
    private final UIRecapButton previous;
    private final UIRecapButton play;
    private final UIRecapButton next;
    private final UIRecapButton add;
    private final UIRecapButton remove;
    private final UIRecapButton flight;

    private int frameX;
    private int frameY;
    private int frameW;
    private int frameH;

    public UIRecapViewport(UIRecapEditor editor)
    {
        this.editor = editor;

        this.previous = new UIRecapButton(() -> Icons.FRAME_PREV, UIRecapKeys.key("editor.previous_marker"), () -> editor.jump(false));
        this.play = new UIRecapButton(() -> editor.isPlaying() ? Icons.PAUSE : Icons.PLAY, UIRecapKeys.key("editor.play"), editor::togglePlayback).primary(() -> true);
        this.next = new UIRecapButton(() -> Icons.FRAME_NEXT, UIRecapKeys.key("editor.next_marker"), () -> editor.jump(true));
        this.add = new UIRecapButton(() -> Icons.RECAP_MARKER_ADD, UIRecapKeys.key("editor.add_marker"), editor::addMarker);
        this.remove = new UIRecapButton(() -> Icons.RECAP_MARKER_REMOVE, UIRecapKeys.key("editor.remove_marker"), editor::removeMarker);

        this.flight = new UIRecapButton(() -> Icons.RECAP_FLIGHT, UIKeys.CAMERA_EDITOR_KEYS_MODES_FLIGHT, editor::toggleFlight).primary(editor::isFlying);

        this.add(this.previous, this.play, this.next, this.add, this.remove, this.flight);
    }

    @Override
    protected void afterResizeApplied()
    {
        int width = Math.max(10, this.area.w - 16);
        int height = Math.max(10, this.area.h - ROW - 16);

        this.frameW = Math.min(width, height * 16 / 9);
        this.frameH = this.frameW * 9 / 16;
        this.frameX = this.area.x + (this.area.w - this.frameW) / 2;
        this.frameY = this.area.y + 8 + (height - this.frameH) / 2;

        int row = this.frameY + this.frameH + (ROW - BUTTON + 4) / 2;
        int group = BUTTON * 6 + GAP * 5 + 16;
        int x = this.frameX + (this.frameW - group) / 2;

        this.place(this.previous, x, row);
        this.place(this.play, x += BUTTON + GAP, row);
        this.place(this.next, x += BUTTON + GAP, row);
        this.place(this.add, x += BUTTON + GAP + 8, row);
        this.place(this.remove, x += BUTTON + GAP, row);
        this.place(this.flight, x + BUTTON + GAP + 8, row);

        double scale = MinecraftClient.getInstance().getWindow().getScaleFactor();

        this.editor.setSceneSize((int) Math.round(this.frameW * scale), (int) Math.round(this.frameH * scale));
    }

    private void place(UIElement element, int x, int y)
    {
        element.relative(this).x(x - this.area.x).y(y - this.area.y).w(BUTTON).h(BUTTON - 4);
    }

    private void hover(UIContext context)
    {
        String over = null;

        if (this.editor.isSceneShown() && !this.editor.isFlying() && !this.editor.isExporting() && context.contextMenu == null
            && context.mouseX >= this.frameX && context.mouseX < this.frameX + this.frameW
            && context.mouseY >= this.frameY && context.mouseY < this.frameY + this.frameH)
        {
            float x = (context.mouseX - this.frameX) / (float) this.frameW * 2F - 1F;
            float y = 1F - (context.mouseY - this.frameY) / (float) this.frameH * 2F;

            over = mchorse.bbs_mod.recap.RecapScene.pickEntity(x, y, this.frameW / (float) this.frameH);
        }

        mchorse.bbs_mod.recap.RecapDress.setHovered(over);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 1 && this.editor.getRecord() != null && this.editor.isSceneShown() && !this.editor.isFlying() && !this.editor.isExporting()
            && this.frameW > 20 && context.mouseX >= this.frameX && context.mouseX < this.frameX + this.frameW
            && context.mouseY >= this.frameY && context.mouseY < this.frameY + this.frameH)
        {
            float x = (context.mouseX - this.frameX) / (float) this.frameW * 2F - 1F;
            float y = 1F - (context.mouseY - this.frameY) / (float) this.frameH * 2F;

            this.editor.openEntityMenu(mchorse.bbs_mod.recap.RecapScene.pickEntity(x, y, this.frameW / (float) this.frameH));

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        RecapRecord record = this.editor.getRecord();

        if (record != null && this.frameW > 20)
        {
            this.renderStage(context, record);
        }

        super.render(context);
    }

    private boolean renderWorld(UIContext context, int x, int y, int w, int h)
    {
        if (!this.editor.isSceneShown() || MinecraftClient.getInstance().world == null || !BBSRendering.isCustomSize())
        {
            return false;
        }

        Framebuffer fb = BBSRendering.getFramebuffer();
        mchorse.bbs_mod.graphics.texture.Texture texture = BBSRendering.getTexture();
        int id;
        int texW;
        int texH;

        if (fb != null && fb.getColorAttachment() > 0 && fb.textureWidth > 0 && fb.textureHeight > 0)
        {
            id = fb.getColorAttachment();
            texW = fb.textureWidth;
            texH = fb.textureHeight;
        }
        else if (texture != null && texture.id > 0 && texture.width > 0 && texture.height > 0)
        {
            id = texture.id;
            texW = texture.width;
            texH = texture.height;
        }
        else
        {
            return false;
        }

        context.batcher.opaqueTexturedBox(id, Colors.WHITE, x, y, w, h, 0, texH, texW, 0, texW, texH);

        return true;
    }

    private void renderMessage(UIContext context, FontRenderer font, String text, int x, int y, int w, int h)
    {
        List<String> lines = font.wrap(text, Math.max(40, w - 30));
        int ty = y + h / 2 - lines.size() * (font.getHeight() + 3) / 2;

        for (String line : lines)
        {
            context.batcher.text(line, x + (w - font.getWidth(line)) / 2, ty, 0x9fffffff, false);
            ty += font.getHeight() + 3;
        }
    }

    private void renderChip(UIContext context, FontRenderer font, String text, int x, int y, int w)
    {
        String limited = font.limitToWidth(text, Math.max(30, w - 16));
        int tw = font.getWidth(limited);

        context.batcher.box(x + 4, y + 4, x + 12 + tw, y + 16, 0x90000000);
        context.batcher.text(limited, x + 8, y + 6, 0xd0ffffff, false);
    }

    private void renderStage(UIContext context, RecapRecord record)
    {
        FontRenderer font = context.batcher.getFont();
        int x = this.frameX;
        int y = this.frameY;
        int w = this.frameW;
        int h = this.frameH;

        RecapStyle.well(context.batcher, x - 1, y - 1, x + w + 1, y + h + 1);
        context.batcher.box(x, y, x + w, y + h, 0xff000000);

        boolean drawn = this.renderWorld(context, x, y, w, h);

        this.hover(context);
        this.editor.markPickedKey();

        if (!drawn)
        {
            this.renderMessage(context, font, UIRecapKeys.text("editor.no_world"), x, y, w, h);
        }

        if (record.isOn(RecapOption.THIRDS_GUIDE))
        {
            for (int i = 1; i <= 2; i++)
            {
                context.batcher.box(x + w * i / 3, y, x + w * i / 3 + 1, y + h, 0x60ffffff);
                context.batcher.box(x, y + h * i / 3, x + w, y + h * i / 3 + 1, 0x60ffffff);
            }
        }

        String watched = mchorse.bbs_mod.recap.RecapScene.watched();

        if (mchorse.bbs_mod.recap.RecapScene.hasOwnView())
        {
            this.renderChip(context, font, UIRecapKeys.text(watched == null ? "entity.peeking" : "entity.following"), x, y, w);
        }

        int rowY = y + h + (ROW - 8) / 2 + 2;
        String cursor = RecapTime.formatWithTicks(this.editor.getCursor());
        String length = RecapTime.formatWithTicks(this.editor.getLength());

        context.batcher.text(cursor, x, rowY, RecapStyle.text(), false);
        context.batcher.text(length, x + w - font.getWidth(length), rowY, RecapStyle.dim(), false);
    }
}
