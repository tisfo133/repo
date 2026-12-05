package elevator;

import common.ElevatorConfigDto;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ElevatorConfigDtoTest {

    @Test
    void shouldStoreAllConfigurationValues() {

        ElevatorConfigDto config = new ElevatorConfigDto(
                0,
                10,
                2500,
                1500
        );

        assertEquals(0, config.minFloor());
        assertEquals(10, config.maxFloor());
        assertEquals(2500, config.floorTravelTimeMs());
        assertEquals(1500, config.doorOperationTimeMs());
    }

    @Test
    void shouldSupportDifferentConfigurationValues() {

        ElevatorConfigDto config = new ElevatorConfigDto(
                -2,
                20,
                3000,
                2000
        );

        assertEquals(-2, config.minFloor());
        assertEquals(20, config.maxFloor());
        assertEquals(3000, config.floorTravelTimeMs());
        assertEquals(2000, config.doorOperationTimeMs());
    }
}
