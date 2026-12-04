package mchorse.bbs_mod.forms.renderers.mob;

import net.minecraft.client.render.VertexConsumer;

public class MobPickerVertexConsumer implements VertexConsumer
{
    private final VertexConsumer consumer;

    public MobPickerVertexConsumer(VertexConsumer consumer)
    {
        this.consumer = consumer;
    }

    //? if >=1.21 {
    @Override
    public VertexConsumer vertex(float x, float y, float z)
    {
        return this.consumer.vertex(x, y, z);
    }
    //?} else {
    /*@Override
    public VertexConsumer vertex(double x, double y, double z)
    {
        return this.consumer.vertex(x, y, z);
    }
    *///?}

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        return this.consumer.color(red, green, blue, alpha);
    }

    @Override
    public VertexConsumer texture(float u, float v)
    {
        return this.consumer.texture(u, v);
    }

    @Override
    public VertexConsumer overlay(int u, int v)
    {
        return this.consumer.overlay(u, v);
    }

    @Override
    public VertexConsumer light(int u, int v)
    {
        return this.consumer.light(u, v);
    }

    @Override
    public VertexConsumer normal(float x, float y, float z)
    {
        return this.consumer.normal(x, y, z);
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
