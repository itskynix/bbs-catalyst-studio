package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIDanceVideo extends UIElement
{
    private static final int[][] BONES = {
        {5, 6}, {5, 7}, {7, 9}, {6, 8}, {8, 10}, {11, 12},
        {11, 13}, {13, 15}, {12, 14}, {14, 16}
    };
    private static final int[][] CHILDREN = {
        {1, 2, 3, 4}, {}, {}, {}, {}, {7, 9}, {8, 10}, {9}, {10},
        {}, {}, {13, 15}, {14, 16}, {15}, {16}, {}, {}
    };
    private static final int WHOLE = -1;

    private final UIDancePanel panel;

    private float left;
    private float top;
    private float wide = 1F;
    private float tall = 1F;

    private DancePin drag;
    private int dragSlot;
    private int dragJoint;
    private float lastX;
    private float lastY;
    private boolean dragged;

    public UIDanceVideo(UIDancePanel panel)
    {
        this.panel = panel;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context) || context.mouseButton != 0 || this.panel.isWorking())
        {
            return false;
        }

        if (!this.panel.isManual() || !this.panel.showBones())
        {
            int hit = this.personAt(context);

            if (hit >= 0)
            {
                this.panel.assign(hit);

                return true;
            }

            this.panel.togglePlay();

            return true;
        }

        float nearest = 8F;
        int slot = -1;
        int joint = 0;

        for (int i = 0; i < this.panel.getDancerCount(); i++)
        {
            DancePin figure = this.panel.figure(i);

            if (figure == null)
            {
                continue;
            }

            float bonus = i == this.panel.getSelected() ? 2F : 0F;
            int low = handle(figure);
            float hips = this.distance(context, (figure.x[low] + figure.x[low + 1]) / 2F, (figure.y[low] + figure.y[low + 1]) / 2F) - bonus;

            if (hips < nearest)
            {
                nearest = hips;
                slot = i;
                joint = WHOLE;
            }

            for (int candidate : DancePin.JOINTS)
            {
                if (candidate >= 11 && figure.hidden[candidate])
                {
                    continue;
                }

                float away = this.distance(context, figure.x[candidate], figure.y[candidate]) - bonus;

                if (away < nearest)
                {
                    nearest = away;
                    slot = i;
                    joint = candidate;
                }
            }
        }

        if (slot >= 0)
        {
            this.panel.pause();
            this.panel.select(slot);
            this.panel.depthEditor.select(joint);
            this.drag = this.panel.figure(slot);
            this.dragSlot = slot;
            this.dragJoint = joint;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;
            this.dragged = false;
        }

        return true;
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.drag != null)
        {
            if (this.dragged)
            {
                this.panel.edited(this.dragSlot, this.dragJoint == WHOLE);
            }

            this.drag = null;
        }

        return false;
    }

    private int personAt(UIContext context)
    {
        float[][] boxes = this.panel.peopleVisible() ? this.panel.peopleNow() : null;

        if (boxes == null)
        {
            return -1;
        }

        float scaleX = this.wide / this.panel.imageWidth();
        float scaleY = this.tall / this.panel.imageHeight();
        int hit = -1;
        float smallest = Float.MAX_VALUE;

        for (int i = 0; i < boxes.length; i++)
        {
            float[] box = boxes[i];

            if (box == null)
            {
                continue;
            }

            float x1 = this.left + box[0] * scaleX;
            float y1 = this.top + box[1] * scaleY;
            float x2 = this.left + box[2] * scaleX;
            float y2 = this.top + box[3] * scaleY;

            if (context.mouseX >= x1 && context.mouseX <= x2 && context.mouseY >= y1 && context.mouseY <= y2)
            {
                float area = (x2 - x1) * (y2 - y1);

                if (area < smallest)
                {
                    smallest = area;
                    hit = i;
                }
            }
        }

        return hit;
    }

    private void renderPeople(UIContext context)
    {
        float[][] boxes = this.panel.peopleNow();

        if (boxes == null)
        {
            return;
        }

        float scaleX = this.wide / this.panel.imageWidth();
        float scaleY = this.tall / this.panel.imageHeight();
        int hover = this.personAt(context);

        for (int i = 0; i < boxes.length; i++)
        {
            float[] box = boxes[i];

            if (box == null)
            {
                continue;
            }

            int owner = this.panel.owner(i);
            int color = owner >= 0 ? this.panel.color(owner) : 0xFFC8D2DC;
            int border = owner == this.panel.getSelected() && owner >= 0 ? 3 : hover == i ? 3 : 2;
            float x1 = this.left + box[0] * scaleX;
            float y1 = this.top + box[1] * scaleY;
            float x2 = this.left + box[2] * scaleX;
            float y2 = this.top + box[3] * scaleY;
            String label = (i + 1) + (owner >= 0 ? " " + this.panel.name(owner) : "");
            int width = context.batcher.getFont().getWidth(label);

            if (owner >= 0 || hover == i)
            {
                context.batcher.box(x1, y1, x2, y2, (color & 0xFFFFFF) | (hover == i ? 0x40000000 : 0x22000000));
            }

            context.batcher.outline(x1, y1, x2, y2, color, border);
            context.batcher.box(x1, y1 - 12F, x1 + width + 6F, y1, (color & 0xFFFFFF) | 0xE0000000);
            context.batcher.text(label, x1 + 3F, y1 - 10F, 0xFF05080C, false);
        }
    }

    private float distance(UIContext context, float x, float y)
    {
        return (float) Math.hypot(this.left + x * this.wide - context.mouseX, this.top + y * this.tall - context.mouseY);
    }

    private void move(UIContext context)
    {
        float dx = (context.mouseX - this.lastX) / this.wide;
        float dy = (context.mouseY - this.lastY) / this.tall;

        if (dx == 0F && dy == 0F)
        {
            return;
        }

        if (this.dragJoint == WHOLE)
        {
            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                this.drag.x[joint] += dx;
                this.drag.y[joint] += dy;
            }
        }
        else
        {
            this.shift(this.dragJoint, dx, dy);

            for (int child : CHILDREN[this.dragJoint])
            {
                this.shift(child, dx, dy);
            }
        }

        this.panel.keep(this.dragSlot, this.drag);
        this.lastX = context.mouseX;
        this.lastY = context.mouseY;
        this.dragged = true;
    }

    private void shift(int joint, float dx, float dy)
    {
        this.drag.x[joint] += dx;
        this.drag.y[joint] += dy;
        this.drag.touched[joint] = true;
        this.drag.hidden[joint] = false;
    }

    private static int handle(DancePin figure)
    {
        return figure.hidden[11] || figure.hidden[12] ? 5 : 11;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.drag != null)
        {
            this.move(context);
        }

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xFF000000);

        Texture texture = this.panel.picture();
        float ratio = texture == null ? 16F / 9F : texture.width / (float) texture.height;

        this.wide = this.area.w;
        this.tall = this.wide / ratio;

        if (this.tall > this.area.h)
        {
            this.tall = this.area.h;
            this.wide = this.tall * ratio;
        }

        this.left = this.area.x + (this.area.w - this.wide) / 2F;
        this.top = this.area.y + (this.area.h - this.tall) / 2F;

        context.batcher.clip(this.area, context);

        if (texture != null)
        {
            context.batcher.texturedBox(texture, Colors.WHITE, this.left, this.top, this.wide, this.tall, 0, 0, texture.width, texture.height);

            if (this.panel.peopleVisible())
            {
                this.renderPeople(context);
            }

            if (this.panel.showBones())
            {
                this.renderFigures(context);
            }
        }
        else
        {
            String text = L10n.lang("bbs.ui.video_dance.no_picture").get();

            context.batcher.textShadow(text, this.area.mx() - context.batcher.getFont().getWidth(text) / 2F, this.area.my() - 4);
        }

        context.batcher.unclip(context);
        super.render(context);
    }

    private void renderFigures(UIContext context)
    {
        boolean manual = this.panel.isManual();
        int count = this.panel.getDancerCount();
        DancePin[] figures = new DancePin[count];
        DanceDraw draw = DanceDraw.begin(context);

        for (int i = 0; i < count; i++)
        {
            DancePin figure = this.panel.figure(i);

            figures[i] = figure;

            if (figure == null)
            {
                continue;
            }

            int color = this.panel.color(i);
            float width = i == this.panel.getSelected() ? 2.2F : 1.5F;
            float neckX = (figure.x[5] + figure.x[6]) / 2F;
            float neckY = (figure.y[5] + figure.y[6]) / 2F;
            float hipX = (figure.x[11] + figure.x[12]) / 2F;
            float hipY = (figure.y[11] + figure.y[12]) / 2F;

            for (int[] bone : BONES)
            {
                if (figure.hidden[bone[0]] || figure.hidden[bone[1]])
                {
                    continue;
                }

                this.bone(draw, figure.x[bone[0]], figure.y[bone[0]], figure.x[bone[1]], figure.y[bone[1]], width, color);
            }

            this.bone(draw, figure.x[0], figure.y[0], neckX, neckY, width, color);

            if (handle(figure) == 11)
            {
                this.bone(draw, neckX, neckY, hipX, hipY, width, color);
            }

            draw.arc(this.left + figure.x[0] * this.wide, this.top + figure.y[0] * this.tall, 3.5F, 5.5F, 0F, 360F, color, color);

            if (!manual)
            {
                continue;
            }

            for (int joint : DancePin.JOINTS)
            {
                if (joint == 0 || joint >= 11 && figure.hidden[joint])
                {
                    continue;
                }

                float x = this.left + figure.x[joint] * this.wide;
                float y = this.top + figure.y[joint] * this.tall;

                if (this.panel.getSelected() == i && this.panel.depthEditor.selected(joint))
                {
                    draw.arc(x, y, 4F, 5.5F, 0F, 360F, 0xFFD09AFF, 0xFFD09AFF);
                }

                if (figure.hidden[joint])
                {
                    draw.circle(x, y, 2.4F, color & 0x66FFFFFF);

                    continue;
                }

                draw.circle(x, y, 3F, color);
                draw.circle(x, y, 1.8F, figure.touched[joint] ? 0xFFFFB02E : Colors.WHITE);
            }

            float x = this.left + (handle(figure) == 11 ? hipX : neckX) * this.wide;
            float y = this.top + (handle(figure) == 11 ? hipY : neckY) * this.tall;

            draw.line(x - 4F, y, x + 4F, y, 8F, color);
        }

        draw.end();

        for (int i = 0; i < count; i++)
        {
            if (figures[i] == null)
            {
                continue;
            }

            String name = this.panel.name(i);
            int width = context.batcher.getFont().getWidth(name);
            float x = this.left + figures[i].x[0] * this.wide - width / 2F;
            float y = this.top + figures[i].y[0] * this.tall - 20F;

            context.batcher.box(x - 3F, y - 2F, x + width + 3F, y + 10F, 0xE0080D14);
            context.batcher.box(x - 3F, y + 10F, x + width + 3F, y + 11F, this.panel.color(i));
            context.batcher.textShadow(name, x, y);
        }
    }

    private void bone(DanceDraw draw, float x1, float y1, float x2, float y2, float width, int color)
    {
        float ax = this.left + x1 * this.wide;
        float ay = this.top + y1 * this.tall;
        float bx = this.left + x2 * this.wide;
        float by = this.top + y2 * this.tall;

        draw.line(ax, ay, bx, by, width + 1.4F, 0x99000000);
        draw.line(ax, ay, bx, by, width, color);
    }
}
