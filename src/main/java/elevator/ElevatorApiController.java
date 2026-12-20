package elevator;

import common.DoorState;
import common.Direction;
import common.ElevatorCommandDTO;
import common.ElevatorConfigDto;
import common.ElevatorEventDto;
import common.ElevatorStateDTO;
import io.javalin.Javalin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ElevatorApiController {

    private static String elevatorId = "A";

    private static int currentFloor = 0;
    private static Direction direction = Direction.IDLE;
    private static DoorState doorState = DoorState.CLOSED;

    private static final List<Integer> nextStops = new ArrayList<>();

    private static Integer activeTargetFloor = null;

    private static ElevatorConfigDto config =
            new ElevatorConfigDto(-200, 200, 2500, 1500);

    private static ScheduledExecutorService movementExecutor =
            createExecutor();

    private static ScheduledExecutorService createExecutor() {
        return Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "elevator-movement");
            thread.setDaemon(true);
            return thread;
        });
    }

    public static Javalin createApp() {
        return createApp(
                new HardwareBridgeRestClient(
                        HardwareBridgeRestClient.DEFAULT_HARDWARE_URL,
                        elevatorId),
                new EvaluationMetricsRestClient(
                        "http://localhost:7001",
                        elevatorId));
    }

    public static Javalin createApp(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient) {

        Javalin app = Javalin.create();

        app.post("/api/elevator/{id}/stop", ctx -> {

            String requestedElevatorId =
                    ctx.pathParam("id");

            if (!elevatorId.equals(requestedElevatorId)) {
                ctx.status(404)
                        .result("Το ασανσέρ δεν βρέθηκε.");
                return;
            }

            ElevatorCommandDTO command =
                    ctx.bodyAsClass(ElevatorCommandDTO.class);

            if (command.getElevatorId() != null
                    && !elevatorId.equals(command.getElevatorId())) {

                ctx.status(400)
                        .result(
                                "Το elevatorId της εντολής δεν είναι σωστό.");
                return;
            }

            int targetFloor = command.getTargetFloor();

            if (targetFloor < config.minFloor()
                    || targetFloor > config.maxFloor()) {

                ctx.status(400)
                        .result(
                                "Ο ζητούμενος όροφος είναι εκτός ορίων.");
                return;
            }

            System.out.println(
                    "Ελήφθη εντολή από το Central: Elevator "
                            + elevatorId
                            + " -> όροφος "
                            + targetFloor);

            synchronized (ElevatorApiController.class) {

                if (targetFloor == currentFloor
                        && activeTargetFloor == null) {

                    direction = Direction.IDLE;
                    hardwareClient.stop();

                    openAndCloseDoors(
                            hardwareClient,
                            evaluationClient,
                            currentFloor);

                } else {

                    if (!nextStops.contains(targetFloor)
                            && !Integer.valueOf(targetFloor)
                                    .equals(activeTargetFloor)) {

                        nextStops.add(targetFloor);
                    }

                    if (activeTargetFloor == null) {
                        startNextStop(
                                hardwareClient,
                                evaluationClient);
                    }
                }
            }

            ctx.status(200)
                    .result(
                            "Η εντολή ελήφθη από το Elevator "
                                    + elevatorId);
        });

        app.get("/api/elevator/{id}/status", ctx -> {

            String requestedElevatorId =
                    ctx.pathParam("id");

            if (!elevatorId.equals(requestedElevatorId)) {
                ctx.status(404)
                        .result("Το ασανσέρ δεν βρέθηκε.");
                return;
            }

            ElevatorStateDTO state;

            synchronized (ElevatorApiController.class) {
                state = new ElevatorStateDTO(
                        elevatorId,
                        currentFloor,
                        direction,
                        doorState,
                        new ArrayList<>(nextStops));
            }

            ctx.json(state);
        });

        return app;
    }

    private static void startNextStop(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient) {

        if (nextStops.isEmpty()) {
            activeTargetFloor = null;
            direction = Direction.IDLE;

            hardwareClient.stop();
            hardwareClient.updateDisplay(
                    currentFloor,
                    direction);
            return;
        }

        activeTargetFloor = nextStops.get(0);

        if (activeTargetFloor == currentFloor) {
            finishStop(
                    hardwareClient,
                    evaluationClient);
            return;
        }

        if (activeTargetFloor > currentFloor) {
            direction = Direction.UP;
            hardwareClient.move(Direction.UP);
        } else {
            direction = Direction.DOWN;
            hardwareClient.move(Direction.DOWN);
        }

        hardwareClient.updateDisplay(
                currentFloor,
                direction);

        sendEvent(
                hardwareClient,
                evaluationClient,
                "MOVEMENT_STARTED",
                currentFloor);

        sendTelemetry(
                evaluationClient,
                "MOVEMENT_STARTED");

        scheduleNextFloor(
                hardwareClient,
                evaluationClient);
    }

    private static void scheduleNextFloor(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient) {

        movementExecutor.schedule(
                () -> moveOneFloor(
                        hardwareClient,
                        evaluationClient),
                config.floorTravelTimeMs(),
                TimeUnit.MILLISECONDS);
    }

    private static void moveOneFloor(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient) {

        synchronized (ElevatorApiController.class) {

            if (activeTargetFloor == null) {
                return;
            }

            if (activeTargetFloor > currentFloor) {
                currentFloor++;
                direction = Direction.UP;

            } else if (activeTargetFloor < currentFloor) {
                currentFloor--;
                direction = Direction.DOWN;

            } else {
                finishStop(
                        hardwareClient,
                        evaluationClient);
                return;
            }

            hardwareClient.updateDisplay(
                    currentFloor,
                    direction);

            if (currentFloor == activeTargetFloor) {
                finishStop(
                        hardwareClient,
                        evaluationClient);
                return;
            }

            scheduleNextFloor(
                    hardwareClient,
                    evaluationClient);
        }
    }

    private static void finishStop(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient) {

        int reachedFloor = currentFloor;

        hardwareClient.stop();

        direction = Direction.IDLE;

        if (!nextStops.isEmpty()
                && nextStops.get(0) == reachedFloor) {

            nextStops.remove(0);
        }

        activeTargetFloor = null;

        hardwareClient.updateDisplay(
                currentFloor,
                direction);

        sendEvent(
                hardwareClient,
                evaluationClient,
                "FLOOR_REACHED",
                reachedFloor);

        sendTelemetry(
                evaluationClient,
                "FLOOR_REACHED");

        openAndCloseDoors(
                hardwareClient,
                evaluationClient,
                reachedFloor);
    }

    private static void openAndCloseDoors(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient,
            int floor) {

        doorState = DoorState.OPEN;
        hardwareClient.openDoors();

        sendEvent(
                hardwareClient,
                evaluationClient,
                "DOORS_OPENED",
                floor);

        sendTelemetry(
                evaluationClient,
                "DOORS_OPENED");

        movementExecutor.schedule(
                () -> {

                    synchronized (ElevatorApiController.class) {

                        doorState = DoorState.CLOSED;
                        hardwareClient.closeDoors();

                        sendEvent(
                                hardwareClient,
                                evaluationClient,
                                "DOORS_CLOSED",
                                currentFloor);

                        sendTelemetry(
                                evaluationClient,
                                "DOORS_CLOSED");

                        hardwareClient.updateDisplay(
                                currentFloor,
                                Direction.IDLE);

                        startNextStop(
                                hardwareClient,
                                evaluationClient);
                    }

                },
                config.doorOperationTimeMs(),
                TimeUnit.MILLISECONDS);
    }

    private static void sendEvent(
            HardwareBridgeClient hardwareClient,
            EvaluationMetricsClient evaluationClient,
            String eventType,
            int floor) {

        ElevatorEventDto event =
                new ElevatorEventDto(
                        elevatorId.charAt(0),
                        System.currentTimeMillis(),
                        eventType,
                        floor);

        hardwareClient.sendElevatorEvent(event);
        evaluationClient.sendEvent(event);
    }

    private static void sendTelemetry(
            EvaluationMetricsClient evaluationClient,
            String action) {

        evaluationClient.sendTelemetry(
                action,
                currentFloor,
                0);
    }

    public static synchronized void configure(
            ElevatorConfigDto newConfig) {

        if (newConfig == null) {
            throw new IllegalArgumentException(
                    "Η configuration δεν μπορεί να είναι null.");
        }

        if (newConfig.minFloor() > newConfig.maxFloor()) {
            throw new IllegalArgumentException(
                    "Το minFloor δεν μπορεί να είναι μεγαλύτερο από το maxFloor.");
        }

        if (newConfig.floorTravelTimeMs() < 0
                || newConfig.doorOperationTimeMs() < 0) {

            throw new IllegalArgumentException(
                    "Οι χρόνοι λειτουργίας δεν μπορεί να είναι αρνητικοί.");
        }

        config = newConfig;

        if (currentFloor < config.minFloor()) {
            currentFloor = config.minFloor();
        }

        if (currentFloor > config.maxFloor()) {
            currentFloor = config.maxFloor();
        }
    }

    public static synchronized ElevatorConfigDto getConfig() {
        return config;
    }

    public static synchronized void resetState() {

        movementExecutor.shutdownNow();
        movementExecutor = createExecutor();

        currentFloor = 0;
        direction = Direction.IDLE;
        doorState = DoorState.CLOSED;
        nextStops.clear();
        activeTargetFloor = null;
    }

    public static void main(String[] args) {

        if (args.length > 0 && !args[0].isBlank()) {
            elevatorId = args[0].trim();
        }

        Javalin app = createApp();

        app.start(7002);

        System.out.println(
                "Elevator " + elevatorId
                        + " Controller τρέχει στο http://localhost:7002");
    }
}
