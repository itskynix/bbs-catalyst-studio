package mchorse.bbs_mod.cubic.model;

import java.util.concurrent.LinkedBlockingDeque;

public class ModelLoader
{
    private final ModelManager manager;
    private final LinkedBlockingDeque<String> queue = new LinkedBlockingDeque<>();

    private Thread thread;

    public ModelLoader(ModelManager manager)
    {
        this.manager = manager;
    }

    public synchronized void add(String key)
    {
        if (this.thread == null)
        {
            this.thread = new Thread(this::work, "BBS model loader");
            this.thread.setDaemon(true);
            this.thread.start();
        }

        this.queue.offerFirst(key);
    }

    private void work()
    {
        while (true)
        {
            String model;

            try
            {
                model = this.queue.takeFirst();
            }
            catch (InterruptedException e)
            {
                return;
            }

            try
            {
                this.manager.loadModel(model);
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        }
    }
}
