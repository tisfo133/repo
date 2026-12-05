# Σύστημα Ανελκυστήρα
## Διεπαφές Εξερχόμενης Επικοινωνίας Ανελκυστήρα (Outbound REST API)

Αυτό το έγγραφο περιγράφει τις εξερχόμενες διεπαφές REST (Paths, HTTP Methods, JSON Payloads) του Συστήματος Ελέγχου Ανελκυστήρα προς:
1. **Το Υλικό του Ανελκυστήρα** (Κινητήρας, Θύρες, Οθόνες, Συμβάντα, Διαμόρφωση) μέσω της διεπαφής `HardwareBridgeClient`.
2. **Το Σύστημα Δοκιμών & Αξιολόγησης** (`EvaluationApp`, προεπιλεγμένη θύρα `7001`) μέσω της διεπαφής `EvaluationMetricsClient`.

---

## 1. Επικοινωνία με Υλικό (`HardwareBridgeClient`)

Και οι δύο clients (`HardwareBridgeRestClient`, `EvaluationMetricsRestClient`) δέχονται δυναμικά το αναγνωριστικό γράμμα του ανελκυστήρα (`elevatorId`, π.χ. `"A"`, `"B"`, `"C"`).

### 1.1 Κίνηση Κινητήρα (`move`)
- **HTTP Method:** `POST`
- **Path:** `/api/hardware/motor/move`
- **Request Body (JSON):**
```json
{
  "elevatorId": "A",
  "direction": "UP"
}
```
*(Επιτρεπτές τιμές `Direction`: `"UP"`, `"DOWN"`, `"IDLE"`)*
- **Response:** `200 OK`

### 1.2 Ακινητοποίηση Κινητήρα (`stop`)
- **HTTP Method:** `POST`
- **Path:** `/api/hardware/motor/stop`
- **Request Body (JSON):**
```json
{
  "elevatorId": "A"
}
```
- **Response:** `200 OK`

### 1.3 Άνοιγμα Θυρών (`openDoors`)
- **HTTP Method:** `POST`
- **Path:** `/api/hardware/doors/open`
- **Request Body (JSON):**
```json
{
  "elevatorId": "A",
  "doorState": "OPEN"
}
```
*(Επιτρεπτές τιμές `DoorState`: `"OPEN"`, `"CLOSED"`, `"OPENING"`, `"CLOSING"`)*
- **Response:** `200 OK`

### 1.4 Κλείσιμο Θυρών (`closeDoors`)
- **HTTP Method:** `POST`
- **Path:** `/api/hardware/doors/close`
- **Request Body (JSON):**
```json
{
  "elevatorId": "A",
  "doorState": "CLOSED"
}
```
- **Response:** `200 OK`

### 1.5 Ενημέρωση Οθόνης (`updateDisplay`)
- **HTTP Method:** `PUT`
- **Path:** `/api/hardware/display`
- **Request Body (JSON):**
```json
{
  "elevatorId": "A",
  "currentFloor": 3,
  "direction": "UP"
}
```
- **Response:** `200 OK`

### 1.6 Αποστολή Συμβάντος Υλικού (`sendElevatorEvent`)
- **HTTP Method:** `POST`
- **Path:** `/api/hardware/event`
- **Request Body (JSON - `ElevatorEventDto`):**
```json
{
  "elevatorId": "A",
  "timestamp": 1730712000000,
  "eventType": "FLOOR_REACHED",
  "floor": 4
}
```
- **Response:** `200 OK` / `201 Created`

### 1.7 Αποστολή Παραμέτρων Λειτουργίας (`sendConfiguration`)
- **HTTP Method:** `POST`
- **Path:** `/api/hardware/config`
- **Request Body (JSON - `ElevatorConfigDto`):**
```json
{
  "minFloor": 0,
  "maxFloor": 10,
  "floorTravelTimeMs": 2500,
  "doorOperationTimeMs": 1500
}
```
- **Response:** `200 OK` / `201 Created`

---

## 2. Επικοινωνία με Σύστημα Αξιολόγησης (`EvaluationMetricsClient`)

Προεπιλεγμένη διεύθυνση `EvaluationApp`: `http://localhost:7001`.

### 2.1 Αποστολή Συμβάντος Λειτουργίας (`sendEvent`)
- **HTTP Method:** `POST`
- **Path:** `/api/evaluation/events`
- **Request Body (JSON - `ElevatorEventDto`):**
```json
{
  "elevatorId": "A",
  "timestamp": 1730712000000,
  "eventType": "FLOOR_REACHED",
  "floor": 4
}
```
- **Response:** `200 OK`
```json
{
  "status": "SUCCESS",
  "message": "Event recorded",
  "totalEvents": 1
}
```

### 2.2 Αποστολή Μετρικής Απόδοσης (`sendMetric` & KPI Wrappers)
Καλύπτει τη `sendMetric(metricName, value)` καθώς και τις wrapper μεθόδους `sendWaitTimeMetric` (`AVERAGE_WAIT_TIME_SEC`), `sendJourneyTimeMetric` (`AVERAGE_JOURNEY_TIME_SEC`) και `sendEnergyEfficiencyMetric` (`TOTAL_FLOORS_MOVED`).
- **HTTP Method:** `POST`
- **Path:** `/api/evaluation/metrics`
- **Request Body (JSON):**
```json
{
  "elevatorId": "A",
  "metricName": "AVERAGE_WAIT_TIME_SEC",
  "value": 12.5
}
```
- **Response:** `200 OK`

### 2.3 Αποστολή Τηλεμετρίας & Έλεγχος Χωρητικότητας (`sendTelemetry`)
Ευθυγραμμισμένο με το `evaluation/api-specs.md` για τον έλεγχο ορίου 8 επιβατών στο `EvaluationApp`.
- **HTTP Method:** `POST`
- **Path:** `/api/evaluation/metrics`
- **Request Body (JSON):**
```json
{
  "elevatorId": "B",
  "timestamp": "08:00:25",
  "action": "DOORS_CLOSED",
  "currentFloor": 0,
  "passengersOnboard": 1
}
```
- **Response (Εντός ορίων):** `200 OK` (`"status": "SUCCESS"`)
- **Response (Υπέρβαση > 8 επιβάτες):** `200 OK` (`"status": "FAILED", "violation": "CAPACITY_EXCEEDED"`)

### 2.4 Ανάκτηση Σύνοψης Αξιολόγησης (`getEvaluationSummary`)
- **HTTP Method:** `GET`
- **Path:** `/api/evaluation/summary`
- **Response:** `200 OK`
```json
{
  "totalRequests": 2,
  "totalViolations": 0,
  "totalEvents": 1,
  "recordedMetricTypes": 1
}
```

---

## 3. Αρχιτεκτονική & Έλεγχοι Ποιότητας (TDD / Checkstyle / SpotBugs / JaCoCo)

Το υποσύστημα εξερχόμενης επικοινωνίας χρησιμοποιεί τα κοινά DTOs του πακέτου `common` (`ElevatorEventDto`, `ElevatorConfigDto`, `Direction`) και εφαρμόζει:
* **Πλήρη HTTP Unit Tests (JUnit 5):** 21 συνολικά unit tests (`10` στο `EvaluationMetricsRestClientTest` + `11` στο `HardwareBridgeRestClientTest`) με τοπικό `HttpServer` mock, επαληθεύοντας όλα τα JSON payloads, τα HTTP methods (`POST`/`PUT`/`GET`), τους κωδικούς απάντησης και την προστασία από άκυρα ορίσματα ή πτώση δικτύου.
* **Graceful Error Handling:** Κανένα σφάλμα δικτύου ή HTTP 4xx/5xx δεν διακόπτει τη λειτουργία του `ElevatorApiController`.
* **Συμμόρφωση Εργαλείων Ποιότητας:** Κώδικας ελεγμένος με `Checkstyle (google_checks.xml)`, `SpotBugs (Max/Low)` και υψηλή κάλυψη `JaCoCo`.