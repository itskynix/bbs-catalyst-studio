package mchorse.bbs_mod.data.migration;

import mchorse.bbs_mod.data.types.MapType;

public interface IDataMigration
{
    int getVersion();

    void migrate(MapType data);
}
