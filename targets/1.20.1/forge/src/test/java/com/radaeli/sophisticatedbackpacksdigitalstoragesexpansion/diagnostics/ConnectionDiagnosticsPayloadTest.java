package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionDiagnosticsPayloadTest {
    @Test
    void codecKeepsEveryFieldWithinTwelveBytes() {
        var payload = new ConnectionDiagnosticsPayload(Integer.MAX_VALUE, Integer.MAX_VALUE,
                ConnectionHealthState.UNREACHABLE.id(), 15);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        ConnectionDiagnosticsPayload.encode(payload, buffer);
        assertTrue(buffer.readableBytes() <= 12, "payload is " + buffer.readableBytes() + " bytes");
        assertEquals(payload, ConnectionDiagnosticsPayload.decode(buffer));
        assertEquals(0, buffer.readableBytes());
    }
}
