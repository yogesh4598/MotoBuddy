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
$imageBase64 = isset($data->imageBase64) ? $data->imageBase64 : "";
$filename = isset($data->filename) ? $data->filename : "";
$ocrText = isset($data->ocrText) ? $data->ocrText : "";
$visualFeatures = isset($data->visualFeatures) ? $data->visualFeatures : new stdClass();

if (empty($imageBase64)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "imageBase64 is required"]);
    exit();
}

$aiBase = isset($AI_SERVICE_URL) ? preg_replace('#/predict$#', '', $AI_SERVICE_URL) : "http://127.0.0.1:8000";
$aiUrl = rtrim($aiBase, "/") . "/identify-bike";
$payload = json_encode([
    "imageBase64" => $imageBase64,
    "filename" => $filename,
    "ocrText" => $ocrText,
    "visualFeatures" => $visualFeatures
]);

$ch = curl_init($aiUrl);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POST, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, $payload);
curl_setopt($ch, CURLOPT_HTTPHEADER, [
    'Content-Type: application/json',
    'Content-Length: ' . strlen($payload)
]);
curl_setopt($ch, CURLOPT_TIMEOUT, 8);

$aiResponse = curl_exec($ch);
$httpCode = curl_getinfo($ch, CURLINFO_HTTP_CODE);
curl_close($ch);

if ($aiResponse === false || $httpCode !== 200) {
    http_response_code(503);
    echo json_encode(["success" => false, "message" => "AI bike recognition offline"]);
    exit();
}

$aiData = json_decode($aiResponse, true);
echo json_encode([
    "success" => true,
    "message" => "Bike detected",
    "data" => $aiData
]);
?>
