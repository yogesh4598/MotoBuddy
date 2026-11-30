<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getStrictAuthenticatedUserId($conn);
if ($userId === null) {
    http_response_code(401);
    echo json_encode(["success" => false, "message" => "Unauthorized: Invalid or missing token"]);
    exit();
}

$data = json_decode(file_get_contents("php://input"));
$userMessage = isset($data->message) ? trim($data->message) : "";
$motoModel = isset($data->motorcycleModel) ? trim($data->motorcycleModel) : "Motorcycle";
$sessionId = isset($data->sessionId) ? (int)$data->sessionId : 0;
$odometerKm = isset($data->odometerKm) ? (int)$data->odometerKm : null;

if (empty($userMessage)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Message cannot be empty"]);
    exit();
}

if ($sessionId > 0 && isset($conn) && $conn !== null) {
    // Verify ownership
    $check = $conn->prepare("SELECT id FROM mechanic_sessions WHERE id = :session_id AND user_id = :user_id");
    $check->bindParam(":session_id", $sessionId);
    $check->bindParam(":user_id", $userId);
    $check->execute();
    if ($check->rowCount() === 0) {
        http_response_code(403);
        echo json_encode(["success" => false, "message" => "Unauthorized access to session"]);
        exit();
    }
} else {
    // Create new session if none provided
    if (isset($conn) && $conn !== null) {
        $stmt = $conn->prepare("INSERT INTO mechanic_sessions (user_id, title) VALUES (:user_id, :title)");
        $title = "Diagnostic Session";
        $stmt->bindParam(":user_id", $userId);
        $stmt->bindParam(":title", $title);
        $stmt->execute();
        $sessionId = (int)$conn->lastInsertId();
    }
}

// Save User Message
if (isset($conn) && $conn !== null && $sessionId > 0) {
    $stmt = $conn->prepare("INSERT INTO mechanic_messages (session_id, sender_role, content) VALUES (:session_id, 'USER', :content)");
    $stmt->bindParam(":session_id", $sessionId);
    $stmt->bindParam(":content", $userMessage);
    $stmt->execute();

    // Update session timestamp
    $update = $conn->prepare("UPDATE mechanic_sessions SET updated_at = CURRENT_TIMESTAMP WHERE id = :session_id");
    $update->bindParam(":session_id", $sessionId);
    $update->execute();
}

// Prepare cURL request to internal Python AI Microservice
$aiUrl = isset($AI_SERVICE_URL) ? $AI_SERVICE_URL : "http://127.0.0.1:8000/predict";
$aiTimeout = isset($AI_TIMEOUT_SECONDS) ? $AI_TIMEOUT_SECONDS : 8;

$payloadArr = [
    "message" => $userMessage,
    "motorcycleModel" => $motoModel
];
if ($odometerKm !== null && $odometerKm > 0) {
    $payloadArr["odometerKm"] = $odometerKm;
}
$aiPayload = json_encode($payloadArr);

$ch = curl_init($aiUrl);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POST, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, $aiPayload);
curl_setopt($ch, CURLOPT_HTTPHEADER, [
    'Content-Type: application/json',
    'Content-Length: ' . strlen($aiPayload)
]);
curl_setopt($ch, CURLOPT_TIMEOUT, $aiTimeout); // Configurable timeout for ML inference

$aiResponse = curl_exec($ch);
$httpCode = curl_getinfo($ch, CURLINFO_HTTP_CODE);
$curlError = curl_error($ch);
curl_close($ch);

$reply = "";
$isWarning = false;

if ($aiResponse === false || $httpCode !== 200) {
    // Python service is down or timed out. Trigger Android offline fallback.
    http_response_code(503);
    echo json_encode([
        "success" => false,
        "message" => "MotoBuddy AI Engine is currently offline or unreachable."
    ]);
    exit();
} else {
    // Successfully received response from Python
    $aiData = json_decode($aiResponse, true);

    if (isset($aiData['reply'])) {
        $reply = $aiData['reply'];
        $isWarning = isset($aiData['isWarning']) ? (bool)$aiData['isWarning'] : false;
    } else {
        http_response_code(500);
        echo json_encode(["success" => false, "message" => "Invalid response format from AI Engine."]);
        exit();
    }
}

// Save AI Message to MySQL
if (isset($conn) && $conn !== null && $sessionId > 0 && !empty($reply)) {
    $stmt = $conn->prepare("INSERT INTO mechanic_messages (session_id, sender_role, content) VALUES (:session_id, 'AI', :content)");
    $stmt->bindParam(":session_id", $sessionId);
    $stmt->bindParam(":content", $reply);
    $stmt->execute();
}

echo json_encode([
    "success" => true,
    "message" => "AI Mechanic Response",
    "data" => [
        "sessionId" => (string)$sessionId,
        "reply" => $reply,
        "isWarning" => $isWarning
    ]
]);
?>
