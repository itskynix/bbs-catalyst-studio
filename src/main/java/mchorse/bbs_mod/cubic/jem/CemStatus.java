package mchorse.bbs_mod.cubic.jem;

import mchorse.bbs_mod.forms.forms.ModelForm;

public class CemStatus
{
    public boolean sitting;
    public boolean tamed;
    public boolean aggressive;
    public boolean onShoulder;
    public boolean burning;
    public boolean inLava;
    public boolean climbing;
    public boolean crawling;

    public float health = 1F;

    public void read(ModelForm form)
    {
        this.sitting = form.cemSitting.get();
        this.tamed = form.cemTamed.get();
        this.aggressive = form.cemAggressive.get();
        this.onShoulder = form.cemOnShoulder.get();
        this.burning = form.cemBurning.get();
        this.inLava = form.cemInLava.get();
        this.climbing = form.cemClimbing.get();
        this.crawling = form.cemCrawling.get();
        this.health = form.cemHealth.get();
    }
}
