package mchorse.bbs_mod.forms.renderers.utils;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class FluidVertexConsumer implements VertexConsumer
{
    private final VertexConsumer consumer;
    private final Matrix4f position;
    private final Matrix3f normal;
    private final int overlay;

    private final Vector3f temporary = new Vector3f();

    public FluidVertexConsumer(VertexConsumer consumer, MatrixStack.Entry entry, int overlay)
    {
        this.consumer = consumer;
        this.position = entry.getPositionMatrix();
        this.normal = entry.getNormalMatrix();
        this.overlay = overlay;
    }

    //? if >=1.21 {
    @Override
    public VertexConsumer vertex(float x, float y, float z)
    {
        this.position.transformPosition((float) x, (float) y, (float) z, this.temporary);
        this.consumer.vertex(this.temporary.x, this.temporary.y, this.temporary.z);

        return this;
    }
    //?} else {
    /*@Override
    public VertexConsumer vertex(double x, double y, double z)
    {
        this.position.transformPosition((float) x, (float) y, (float) z, this.temporary);
        this.consumer.vertex(this.temporary.x, this.temporary.y, this.temporary.z);

        return this;
    }
    *///?}

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        this.consumer.color(red, green, blue, alpha);

        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v)
    {
        this.consumer.texture(u, v);
        this.consumer.overlay(this.overlay & 0xFFFF, this.overlay >> 16 & 0xFFFF);

        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v)
    {
        return this;
    }

    @Override
    public VertexConsumer light(int u, int v)
    {
        this.consumer.light(u, v);

        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z)
    {
        this.normal.transform(x, y, z, this.temporary);
        this.consumer.normal(this.temporary.x, this.temporary.y, this.temporary.z);

        return this;
    }

    //? if <1.21 {
    /*@Override
    public void next()
    {
        this.consumer.next();
    }

    @Override
    public void fixedColor(int red, int green, int blue, int alpha)
    {
        this.consumer.fixedColor(red, green, blue, alpha);
    }

    @Override
    public void unfixColor()
    {
        this.consumer.unfixColor();
    }
    *///?}
}
