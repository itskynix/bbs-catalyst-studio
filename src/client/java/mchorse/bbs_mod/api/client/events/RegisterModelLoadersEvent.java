package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.cubic.model.loaders.IModelLoader;

import java.util.function.Supplier;

public class RegisterModelLoadersEvent
{
    public void register(Supplier<IModelLoader> loader)
    {
        ModelManager.registerLoader(loader);
    }
}
