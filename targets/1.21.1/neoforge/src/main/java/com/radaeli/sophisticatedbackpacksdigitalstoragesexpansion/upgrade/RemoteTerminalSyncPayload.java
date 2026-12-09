package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;

/**
 * The only S2C message of the Remote Terminal (P06 exception): the transient listing of one open session, as a full
 * list followed by incremental changes. Entries already known by the client travel without their item stack.
 * Interactions keep the native Sophisticated container channel.
 */
public record RemoteTerminalSyncPayload(int menu, int container, long session, boolean full, int status,
        int flags, List<Entry> entries, long[] removed) implements CustomPacketPayload {
    public static final int MAX_ENTRIES = 128;
    public static final int MAX_REMOVED = 4096;
    /** A page is closed once its encoded entries reach this size, well below the 1 MiB custom payload limit. */
    public static final int MAX_PAGE_BYTES = 512 * 1024;
    /** One entry larger than this cannot travel at all (a 1 MiB packet must also carry the page header). */
    public static final int MAX_ENTRY_BYTES = 900 * 1024;
    public static final int FLAG_EXTRACT = 1;
    public static final int FLAG_INSERT = 2;
    public static final int FLAG_DISABLED = 4;
    public static final Type<RemoteTerminalSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID, "remote_terminal_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RemoteTerminalSyncPayload> CODEC = StreamCodec.of(
            RemoteTerminalSyncPayload::encode, RemoteTerminalSyncPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, RemoteTerminalSyncPayload value) {
        buffer.writeVarInt(value.menu());
        buffer.writeVarInt(value.container());
        buffer.writeLong(value.session());
        buffer.writeBoolean(value.full());
        buffer.writeVarInt(value.status());
        buffer.writeVarInt(value.flags());
        buffer.writeVarInt(value.entries().size());
        for (Entry entry : value.entries()) {
            buffer.writeVarLong(entry.serial());
            buffer.writeVarLong(entry.amount());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, entry.stack());
        }
        buffer.writeVarInt(value.removed().length);
        for (long serial : value.removed()) buffer.writeVarLong(serial);
    }

    private static RemoteTerminalSyncPayload decode(RegistryFriendlyByteBuf buffer) {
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
            entries.add(new Entry(serial, amount, ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)));
        }
        int removedCount = buffer.readVarInt();
        if (removedCount < 0 || removedCount > MAX_REMOVED) throw new IllegalArgumentException("Invalid terminal removal");
        long[] removed = new long[removedCount];
        for (int i = 0; i < removedCount; i++) removed[i] = buffer.readVarLong();
        return new RemoteTerminalSyncPayload(menu, container, session, full, status, flags, List.copyOf(entries), removed);
    }

    /** Encoded size of one entry, so the server can fill pages by bytes and not only by count. */
    public static int encodedSize(net.minecraft.core.RegistryAccess access, Entry entry) {
        var buffer = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), access,
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try {
            buffer.writeVarLong(entry.serial());
            buffer.writeVarLong(entry.amount());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, entry.stack());
            return buffer.writerIndex();
        } finally {
            buffer.release();
        }
    }

    @Override
    public Type<RemoteTerminalSyncPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof StorageContainerMenuBase<?> menu
                    && menu.containerId == payload.menu()
                    && menu.getUpgradeContainers().get(payload.container()) instanceof RemoteTerminalUpgradeContainer container) {
                container.receiveSync(payload);
            }
        }));
    }

    /** {@code stack} is empty when the client already knows the serial and only the amount changed. */
    public record Entry(long serial, long amount, ItemStack stack) {
    }
}
