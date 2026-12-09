package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;

/**
 * The only S2C message of the Remote Terminal (P06 exception): the transient listing of one open session, as a full
 * list followed by incremental changes. Entries already known by the client travel without their item stack.
 * Interactions keep the native Sophisticated container channel. Pages are also bounded by size, because vanilla
 * drops custom payloads over 1 MiB and item NBT is unbounded in practice.
 */
public record RemoteTerminalSyncPayload(int menu, int container, long session, boolean full, int status,
        int flags, List<Entry> entries, long[] removed) {
    public static final int MAX_ENTRIES = 128;
    public static final int MAX_REMOVED = 4096;
    public static final int MAX_PAGE_BYTES = 512 * 1024;
    public static final int MAX_ENTRY_BYTES = 900 * 1024;
    public static final int FLAG_EXTRACT = 1;
    public static final int FLAG_INSERT = 2;
    public static final int FLAG_DISABLED = 4;
    private static final String PROTOCOL = "1";
    private static SimpleChannel channel;

    /** Registers the channel during mod construction; the message only ever travels server to client. */
    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(new ResourceLocation(SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID,
                "remote_terminal_sync"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
        channel.registerMessage(0, RemoteTerminalSyncPayload.class, RemoteTerminalSyncPayload::encode,
                RemoteTerminalSyncPayload::decode, RemoteTerminalSyncPayload::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(ServerPlayer player, RemoteTerminalSyncPayload payload) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    /** Encoded size of one entry, used to keep every page well below the packet limit. */
    public static int encodedSize(Entry entry) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            writeEntry(buffer, entry);
            return buffer.readableBytes();
        } finally {
            buffer.release();
        }
    }

    private static void writeEntry(FriendlyByteBuf buffer, Entry entry) {
        buffer.writeVarLong(entry.serial());
        buffer.writeVarLong(entry.amount());
        buffer.writeItem(entry.stack());
    }

    public static void encode(RemoteTerminalSyncPayload value, FriendlyByteBuf buffer) {
        buffer.writeVarInt(value.menu());
        buffer.writeVarInt(value.container());
        buffer.writeLong(value.session());
        buffer.writeBoolean(value.full());
        buffer.writeVarInt(value.status());
        buffer.writeVarInt(value.flags());
        buffer.writeVarInt(value.entries().size());
        for (Entry entry : value.entries()) writeEntry(buffer, entry);
        buffer.writeVarInt(value.removed().length);
        for (long serial : value.removed()) buffer.writeVarLong(serial);
    }

    public static RemoteTerminalSyncPayload decode(FriendlyByteBuf buffer) {
        int menu = buffer.readVarInt();
        int container = buffer.readVarInt();
        long session = buffer.readLong();
        boolean full = buffer.readBoolean();
        int status = buffer.readVarInt();
        int flags = buffer.readVarInt();
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_ENTRIES) throw new IllegalArgumentException("Invalid terminal page");
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long serial = buffer.readVarLong();
            long amount = buffer.readVarLong();
            entries.add(new Entry(serial, amount, buffer.readItem()));
        }
        int removedCount = buffer.readVarInt();
        if (removedCount < 0 || removedCount > MAX_REMOVED) throw new IllegalArgumentException("Invalid terminal removal");
        long[] removed = new long[removedCount];
        for (int i = 0; i < removedCount; i++) removed[i] = buffer.readVarLong();
        return new RemoteTerminalSyncPayload(menu, container, session, full, status, flags, List.copyOf(entries), removed);
    }

    private void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RemoteTerminalClientHandler.handle(this)));
        context.get().setPacketHandled(true);
    }

    /** {@code stack} is empty when the client already knows the serial and only the amount changed. */
    public record Entry(long serial, long amount, ItemStack stack) {
    }
}
