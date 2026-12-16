package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import java.util.Optional;
import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;

/** P06 exception: state of the open tab's link, at most 12 bytes, sent only when it changes. */
public record ConnectionDiagnosticsPayload(int menu, int container, int state, int flags) {
    private static final String PROTOCOL = "1";
    private static SimpleChannel channel;

    /** A channel of its own, so the Remote Terminal protocol stays untouched; the message only travels to the client. */
    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(new ResourceLocation(SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID,
                "connection_diagnostics"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
        channel.registerMessage(0, ConnectionDiagnosticsPayload.class, ConnectionDiagnosticsPayload::encode,
                ConnectionDiagnosticsPayload::decode, ConnectionDiagnosticsPayload::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(ServerPlayer player, ConnectionDiagnosticsPayload payload) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    public static void encode(ConnectionDiagnosticsPayload payload, FriendlyByteBuf buffer) {
        buffer.writeVarInt(payload.menu);
        buffer.writeVarInt(payload.container);
        buffer.writeByte(payload.state);
        buffer.writeByte(payload.flags);
    }

    public static ConnectionDiagnosticsPayload decode(FriendlyByteBuf buffer) {
        return new ConnectionDiagnosticsPayload(buffer.readVarInt(), buffer.readVarInt(),
                buffer.readUnsignedByte(), buffer.readUnsignedByte());
    }

    private static void handle(ConnectionDiagnosticsPayload payload, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ConnectionDiagnosticsClientHandler.handle(payload)));
        context.get().setPacketHandled(true);
    }
}
