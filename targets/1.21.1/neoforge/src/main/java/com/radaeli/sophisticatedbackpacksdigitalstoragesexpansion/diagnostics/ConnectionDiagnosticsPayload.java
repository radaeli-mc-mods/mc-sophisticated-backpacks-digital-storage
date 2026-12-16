package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;

/** P06 exception: state of the open tab's link, at most 12 bytes, sent only when it changes. */
public record ConnectionDiagnosticsPayload(int menu, int container, int state, int flags) implements CustomPacketPayload {
    public static final Type<ConnectionDiagnosticsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID, "connection_diagnostics"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConnectionDiagnosticsPayload> CODEC =
            StreamCodec.of(ConnectionDiagnosticsPayload::encode, ConnectionDiagnosticsPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, ConnectionDiagnosticsPayload payload) {
        buffer.writeVarInt(payload.menu);
        buffer.writeVarInt(payload.container);
        buffer.writeByte(payload.state);
        buffer.writeByte(payload.flags);
    }

    private static ConnectionDiagnosticsPayload decode(RegistryFriendlyByteBuf buffer) {
        return new ConnectionDiagnosticsPayload(buffer.readVarInt(), buffer.readVarInt(),
                buffer.readUnsignedByte(), buffer.readUnsignedByte());
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (payload, context) -> context.enqueueWork(() -> payload.apply(context.player())));
    }

    /** Ignored unless it addresses the menu the player still has open. */
    private void apply(Player player) {
        if (player.containerMenu instanceof StorageContainerMenuBase<?> open && open.containerId == menu
                && open.getUpgradeContainers().get(container) instanceof ConnectionDiagnosticsSource source) {
            source.receiveDiagnostics(ConnectionHealthState.fromId(state), flags);
        }
    }

    @Override
    public Type<ConnectionDiagnosticsPayload> type() {
        return TYPE;
    }
}
