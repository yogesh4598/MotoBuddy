<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getStrictAuthenticatedUserId($conn);
if ($userId === null) {
    http_response_code(401);
    echo json_encode(["success" => false, "message" => "Unauthorized"]);
    exit();
}

$data = json_decode(file_get_contents("php://input"));
$text = isset($data->text) ? trim($data->text) : "";
$motoModel = isset($data->motorcycleModel) ? trim($data->motorcycleModel) : "Motorcycle";
$odoKm = isset($data->odometerKm) ? (int)$data->odometerKm : null;

if (empty($text)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "text is required"]);
    exit();
}

$aiUrl = "http://127.0.0.1:8000/voice-intent";
$payloadArr = ["text" => $text, "motorcycleModel" => $motoModel];
if ($odoKm !== null && $odoKm > 0) $payloadArr["odometerKm"] = $odoKm;
$payload = json_encode($payloadArr);

$ch = curl_init($aiUrl);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POST, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, $payload);
curl_setopt($ch, CURLOPT_HTTPHEADER, ['Content-Type: application/json', 'Content-Length: ' . strlen($payload)]);
curl_setopt($ch, CURLOPT_TIMEOUT, 5);

$resp = curl_exec($ch);
$code = curl_getinfo($ch, CURLINFO_HTTP_CODE);
curl_close($ch);

if ($resp === false || $code !== 200) {
    http_response_code(503);
    echo json_encode(["success" => false, "message" => "Voice AI engine unavailable"]);
    exit();
}

echo json_encode(["success" => true, "message" => "OK", "data" => json_decode($resp, true)]);
?>
