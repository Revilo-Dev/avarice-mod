package com.revilodev.avarice.client.render;

import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

final class RampageIconTest {
    @Test void clientRegistrationAcceptsTheRendererBounds() {
        assertDoesNotThrow(() -> RampageIcon.register(new RegisterRenderStateModifiersEvent()));
    }
}
