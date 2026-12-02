package elevator;

import common.Direction;
import common.ElevatorConfigDto;
import common.ElevatorEventDto;

/**
 * Outbound REST client contract for communication between the elevator
 * controller and the physical hardware or simulator (motor, doors, display).
 */
public interface HardwareBridgeClient {

  /**
   * Commands the motor to move in the given direction ({@code POST /api/hardware/motor/move}).
   *
   * @param direction movement direction ({@code UP}, {@code DOWN}, {@code IDLE})
   */
  void move(Direction direction);

  /**
   * Commands the motor to stop ({@code POST /api/hardware/motor/stop}).
   */
  void stop();

  /**
   * Commands the cabin doors to open ({@code POST /api/hardware/doors/open}).
   */
  void openDoors();

  /**
   * Commands the cabin doors to close ({@code POST /api/hardware/doors/close}).
   */
  void closeDoors();

  /**
   * Updates the floor indicator display ({@code PUT /api/hardware/display}).
   *
   * @param currentFloor current floor of the elevator
   * @param direction current direction displayed to passengers
   */
  void updateDisplay(int currentFloor, Direction direction);

  /**
   * Sends an elevator operational event ({@code POST /api/hardware/event}).
   *
   * @param event the event DTO to transmit
   * @return {@code true} if the hardware endpoint accepted the event (HTTP 2xx)
   */
  boolean sendElevatorEvent(ElevatorEventDto event);

  /**
   * Sends elevator operating parameters ({@code POST /api/hardware/config}).
   *
   * @param config the configuration DTO to transmit
   * @return {@code true} if the hardware endpoint accepted the configuration (HTTP 2xx)
   */
  boolean sendConfiguration(ElevatorConfigDto config);
}