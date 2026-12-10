package mchorse.bbs_mod.network;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.io.ByteArrayOutputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public abstract class PacketCrusher
{
    public static final int BUFFER_SIZE = 30_000;

    public static final int MAX_TOTAL_CHUNKS = 4_000;
    public static final int MAX_ASSEMBLED_SIZE = 32 * 1024 * 1024;
    public static final int MAX_OPEN_TRANSFERS = 8;

    private Map<Integer, Transfer> chunks = new LinkedHashMap<>();
    private int counter;

    private static class Transfer
    {
        public final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        public final int total;
        public int next;

        public Transfer(int total)
        {
            this.total = total;
        }
    }

    public void reset()
    {
        this.chunks.clear();
        this.counter = 0;
    }

    public void receive(PacketByteBuf buf, IBufferReceiver receiver)
    {
        int id = buf.readInt();
        int index = buf.readInt();
        int total = buf.readInt();
        int size = buf.readInt();

        if (total <= 0 || total > MAX_TOTAL_CHUNKS || size < 0 || size > BUFFER_SIZE || index < 0 || index >= total || size > buf.readableBytes())
        {
            this.chunks.remove(id);

            return;
        }

        if ((long) total * (long) BUFFER_SIZE > MAX_ASSEMBLED_SIZE + BUFFER_SIZE)
        {
            this.chunks.remove(id);

            return;
        }

        Transfer transfer = this.chunks.get(id);

        if (transfer == null)
        {
            if (index != 0)
            {
                return;
            }

            while (this.chunks.size() >= MAX_OPEN_TRANSFERS)
            {
                Iterator<Integer> oldest = this.chunks.keySet().iterator();

                oldest.next();
                oldest.remove();
            }

            transfer = new Transfer(total);

            this.chunks.put(id, transfer);
        }

        if (transfer.total != total || transfer.next != index)
        {
            this.chunks.remove(id);

            return;
        }

        byte[] bytes = new byte[size];

        buf.readBytes(bytes);
        transfer.bytes.writeBytes(bytes);

        transfer.next += 1;

        if (transfer.bytes.size() > MAX_ASSEMBLED_SIZE)
        {
            this.chunks.remove(id);

            return;
        }

        if (index == total - 1)
        {
            byte[] finalBytes = transfer.bytes.toByteArray();

            this.chunks.remove(id);

            if (finalBytes.length == 1 && finalBytes[0] == 69)
            {
                finalBytes = null;
            }

            receiver.receiveBuffer(finalBytes, buf);
        }
    }

    public void send(PlayerEntity entity, Identifier identifier, BaseType baseType, Consumer<PacketByteBuf> consumer)
    {
        this.send(Collections.singleton(entity), identifier, baseType, consumer);
    }

    public void send(PlayerEntity entity, Identifier identifier, byte[] bytes, Consumer<PacketByteBuf> consumer)
    {
        this.send(Collections.singleton(entity), identifier, bytes, consumer);
    }

    public void send(Collection<PlayerEntity> entities, Identifier identifier, BaseType baseType, Consumer<PacketByteBuf> consumer)
    {
        this.send(entities, identifier, DataStorageUtils.writeToBytes(baseType), consumer);
    }

    public void send(Collection<PlayerEntity> entities, Identifier identifier, byte[] bytes, Consumer<PacketByteBuf> consumer)
    {
        if (bytes.length == 0)
        {
            bytes = new byte[]{69};
        }

        int total = Math.max((int) Math.ceil(bytes.length / (float) BUFFER_SIZE), 1);
        int counter = this.counter;

        for (int index = 0; index < total; index++)
        {
            int offset = index * BUFFER_SIZE;

            PacketByteBuf buf = PacketByteBufs.create();
            int size = Math.min(BUFFER_SIZE, bytes.length - offset);

            buf.writeInt(counter);
            buf.writeInt(index);
            buf.writeInt(total);
            buf.writeInt(size);
            buf.writeBytes(bytes, offset, size);

            if (consumer != null && index == total - 1)
            {
                consumer.accept(buf);
            }

            for (PlayerEntity playerEntity : entities)
            {
                this.sendBuffer(playerEntity, identifier, buf);
            }
        }

        this.counter += 1;
    }

    protected abstract void sendBuffer(PlayerEntity entity, Identifier identifier, PacketByteBuf buf);
}
