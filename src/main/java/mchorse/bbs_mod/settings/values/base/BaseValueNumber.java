package mchorse.bbs_mod.settings.values.base;

import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

public abstract class BaseValueNumber <T extends Number> extends BaseKeyframeFactoryValue<T>
{
    protected T min;
    protected T max;

    protected boolean slider;
    protected double sliderStep;

    public BaseValueNumber(String id, IKeyframeFactory<T> factory, T defaultValue, T min, T max)
    {
        super(id, factory, defaultValue);

        this.min = min;
        this.max = max;
    }

    public T getMin()
    {
        return this.min;
    }

    public T getMax()
    {
        return this.max;
    }

    public boolean isSlider()
    {
        return this.slider;
    }

    public double getSliderStep()
    {
        return this.sliderStep;
    }

    public BaseValueNumber<T> slider()
    {
        this.slider = true;

        return this;
    }

    public BaseValueNumber<T> slider(double step)
    {
        this.sliderStep = step;

        return this.slider();
    }

    @Override
    public void set(T value, int flag)
    {
        if (this.min != null && this.max != null)
        {
            value = this.clamp(value);
        }

        super.set(value, flag);
    }

    protected abstract T clamp(T value);

    public abstract void setNumber(double value);
}