<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getStrictAuthenticatedUserId($conn);
if ($userId === null) {
    http_response_code(401);
    echo json_encode(["success" => false, "message" => "Unauthorized"]);
    exit();
}

$rawInput = file_get_contents("php://input");
$aiBase = isset($AI_SERVICE_URL) ? preg_replace('#/predict$#', '', $AI_SERVICE_URL) : "http://127.0.0.1:8000";
$aiUrl = rtrim($aiBase, "/") . "/parse-service-bill";

$ch = curl_init($aiUrl);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POST, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, $rawInput);
curl_setopt($ch, CURLOPT_HTTPHEADER, ['Content-Type: application/json', 'Content-Length: ' . strlen($rawInput)]);
curl_setopt($ch, CURLOPT_TIMEOUT, 8);

$resp = curl_exec($ch);
$code = curl_getinfo($ch, CURLINFO_HTTP_CODE);
curl_close($ch);

if ($resp === false || $code !== 200) {
    http_response_code(503);
    echo json_encode(["success" => false, "message" => "Bill OCR engine unavailable"]);
    exit();
}

echo json_encode(["success" => true, "message" => "OK", "data" => json_decode($resp, true)]);
?>
