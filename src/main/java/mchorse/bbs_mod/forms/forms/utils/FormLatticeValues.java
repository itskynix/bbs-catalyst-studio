package mchorse.bbs_mod.forms.forms.utils;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ValueLattice;

public class FormLatticeValues
{
    public final ValueLattice.Points points = new ValueLattice.Points("lattice_points");
    public final ValueLattice.Bulge bulge = new ValueLattice.Bulge("lattice_bulge");
    public final ValueLattice.Center center = new ValueLattice.Center("lattice_center");
    public final ValueLattice lattice = new ValueLattice("lattice", this.points, this.bulge, this.center);

    public FormLatticeValues(Form form)
    {
        this.lattice.invisible();
        form.add(this.lattice);
        form.add(this.points);
        form.add(this.bulge);
        form.add(this.center);
    }
}
