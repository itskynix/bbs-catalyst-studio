package mchorse.bbs_mod.network;

import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PacketCrusherTest
{
    private static class Loopback extends PacketCrusher
    {
        public final List<PacketByteBuf> sent = new ArrayList<>();

        @Override
        protected void sendBuffer(PlayerEntity entity, Identifier identifier, PacketByteBuf buf)
        {
            this.sent.add(new PacketByteBuf(buf.copy()));
        }
    }

    private static PacketByteBuf chunk(int id, int index, int total, int size)
    {
        PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());

        buf.writeInt(id);
        buf.writeInt(index);
        buf.writeInt(total);
        buf.writeInt(size);
        buf.writeBytes(new byte[size]);

        return buf;
    }

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new IllegalStateException("FAILED: " + message);
        }
    }

    public static void main(String[] args)
    {
        byte[] data = new byte[PacketCrusher.BUFFER_SIZE * 3 + 123];

        for (int i = 0; i < data.length; i++)
        {
            data[i] = (byte) (i * 31);
        }

        Loopback sender = new Loopback();

        sender.send((PlayerEntity) null, null, data, null);

        Loopback receiver = new Loopback();
        byte[][] got = new byte[1][];

        for (PacketByteBuf buf : sender.sent)
        {
            receiver.receive(buf, (bytes, buffer) -> got[0] = bytes);
        }

        check(got[0] != null && Arrays.equals(got[0], data), "chunked data should arrive intact");

        int[] calls = new int[1];

        PacketCrusher gap = new Loopback();

        gap.receive(chunk(1, 0, 3, 10), (bytes, buffer) -> calls[0]++);
        gap.receive(chunk(1, 2, 3, 10), (bytes, buffer) -> calls[0]++);
        gap.receive(chunk(1, 1, 3, 10), (bytes, buffer) -> calls[0]++);

        check(calls[0] == 0, "a transfer with a skipped chunk must be dropped");

        PacketCrusher middle = new Loopback();

        middle.receive(chunk(2, 1, 2, 10), (bytes, buffer) -> calls[0]++);
        middle.receive(chunk(2, 0, 2, 10), (bytes, buffer) -> calls[0]++);

        check(calls[0] == 0, "a transfer must start at chunk zero");

        PacketCrusher flood = new Loopback();

        for (int id = 100; id < 100 + PacketCrusher.MAX_OPEN_TRANSFERS + 12; id++)
        {
            flood.receive(chunk(id, 0, 2, 10), (bytes, buffer) -> calls[0]++);
        }

        flood.receive(chunk(100, 1, 2, 10), (bytes, buffer) -> calls[0]++);

        check(calls[0] == 0, "old open transfers must be evicted past the limit");

        int last = 100 + PacketCrusher.MAX_OPEN_TRANSFERS + 11;

        flood.receive(chunk(last, 1, 2, 10), (bytes, buffer) -> calls[0]++);

        check(calls[0] == 1, "the newest transfer must still complete");

        PacketCrusher huge = new Loopback();

        huge.receive(chunk(7, 0, PacketCrusher.MAX_TOTAL_CHUNKS, 10), (bytes, buffer) -> calls[0]++);
        huge.receive(chunk(8, 0, Integer.MAX_VALUE, 10), (bytes, buffer) -> calls[0]++);

        check(calls[0] == 1, "oversized declarations must not complete");

        PacketCrusher lie = new Loopback();
        PacketByteBuf liar = chunk(9, 0, 1, 10);

        liar.setInt(12, 20000);

        lie.receive(liar, (bytes, buffer) -> calls[0]++);

        check(calls[0] == 1, "a chunk claiming more bytes than it carries must be dropped");

        System.out.println("PacketCrusherTest OK");
    }
}
