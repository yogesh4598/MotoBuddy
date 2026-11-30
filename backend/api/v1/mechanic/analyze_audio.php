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
$audioBase64 = isset($data->audioBase64) ? $data->audioBase64 : "";
$motoModel = isset($data->motorcycleModel) ? trim($data->motorcycleModel) : "Motorcycle";

if (empty($audioBase64)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "audioBase64 is required"]);
    exit();
}

$aiBase = isset($AI_SERVICE_URL) ? preg_replace('#/predict$#', '', $AI_SERVICE_URL) : "http://127.0.0.1:8000";
$aiUrl = rtrim($aiBase, "/") . "/analyze-engine-audio";

$payload = json_encode([
    "audioBase64" => $audioBase64,
    "motorcycleModel" => $motoModel
]);

$ch = curl_init($aiUrl);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POST, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, $payload);
curl_setopt($ch, CURLOPT_HTTPHEADER, ['Content-Type: application/json', 'Content-Length: ' . strlen($payload)]);
curl_setopt($ch, CURLOPT_TIMEOUT, 10);

$resp = curl_exec($ch);
$code = curl_getinfo($ch, CURLINFO_HTTP_CODE);
curl_close($ch);

if ($resp === false || $code !== 200) {
    http_response_code(503);
    echo json_encode(["success" => false, "message" => "Acoustic AI engine unavailable"]);
    exit();
}

echo json_encode(["success" => true, "message" => "OK", "data" => json_decode($resp, true)]);
?>
