package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionDiagnosticsPayloadTest {
    @Test
    void codecKeepsEveryFieldWithinTwelveBytes() {
        var payload = new ConnectionDiagnosticsPayload(Integer.MAX_VALUE, Integer.MAX_VALUE,
                ConnectionHealthState.UNREACHABLE.id(), 15);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        ConnectionDiagnosticsPayload.CODEC.encode(buffer, payload);
        assertTrue(buffer.readableBytes() <= 12, "payload is " + buffer.readableBytes() + " bytes");
        assertEquals(payload, ConnectionDiagnosticsPayload.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes());
    }
}
