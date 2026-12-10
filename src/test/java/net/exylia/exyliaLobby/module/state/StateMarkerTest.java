package net.exylia.exyliaLobby.module.state;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StateMarkerTest {

    @Test
    void readsOldAndFullMarkers() {
        assertArrayEquals(new String[]{"SURVIVAL", "false", "false"}, StateModule.marker("SURVIVAL;false;false"));
        assertArrayEquals(new String[]{"-", "true", "false", "30", "0.5", "1395", "7.5", "12", "3.0"},
                StateModule.marker("-;true;false;30;0.5;1395;7.5;12;3.0"));
    }

    @Test
    void refusesBrokenMarkers() {
        assertNull(StateModule.marker(null));
        assertNull(StateModule.marker("SURVIVAL;false"));
        assertNull(StateModule.marker("NOPE;false;false"));
    }
}
