<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/mailer.php";

$data = json_decode(file_get_contents("php://input"));
$rawEmail = isset($data->email) ? trim((string)$data->email) : "";
$rawCode = isset($data->code) ? preg_replace('/\D/', '', (string)$data->code) : "";

$email = strtolower($rawEmail);
if ($email === "" || !filter_var($email, FILTER_VALIDATE_EMAIL)) {
    sendJsonResponse(false, "Please provide a valid email address.", null, 400);
}
if (strlen($rawCode) !== 6) {
    sendJsonResponse(false, "Please enter the 6-digit verification code.", null, 400);
}

$stmt = $conn->prepare("SELECT * FROM users WHERE LOWER(email) = :email");
$stmt->bindParam(":email", $email);
$stmt->execute();

if ($stmt->rowCount() === 0) {
    sendJsonResponse(false, "No account found for this email address.", null, 404);
}

$user = $stmt->fetch();

if ((int)($user['is_verified'] ?? 0) === 1) {
    sendJsonResponse(false, "This email is already verified. Please sign in with your password.", null, 400);
}

$attempts = (int)($user['verification_attempts'] ?? 0);
if ($attempts >= 5) {
    sendJsonResponse(false, "Too many incorrect attempts. Tap Resend Code to get a fresh verification code.", null, 429);
}

if (empty($user['verification_code_hash']) || empty($user['verification_expires_at'])) {
    sendJsonResponse(false, "No active verification code found. Please tap Resend Code.", null, 400);
}

$expiresTs = strtotime($user['verification_expires_at'] . ' UTC');
if ($expiresTs === false || $expiresTs < time()) {
    sendJsonResponse(false, "Verification code has expired. Tap Resend Code to receive a new one.", null, 400);
}

if (!password_verify($rawCode, (string)$user['verification_code_hash'])) {
    $nextAttempts = $attempts + 1;
    $incStmt = $conn->prepare("UPDATE users SET verification_attempts = :att WHERE id = :id");
    $incStmt->execute([':att' => $nextAttempts, ':id' => $user['id']]);
    $remaining = max(0, 5 - $nextAttempts);
    sendJsonResponse(false, "Incorrect verification code ($remaining attempt" . ($remaining === 1 ? "" : "s") . " left).", null, 400);
}

$token = bin2hex(random_bytes(32));
$verifyStmt = $conn->prepare(
    "UPDATE users SET is_verified = 1, verification_code_hash = NULL, verification_expires_at = NULL, " .
    "verification_attempts = 0, token = :token WHERE id = :id"
);
$verifyStmt->execute([
    ':token' => $token,
    ':id'    => $user['id'],
]);

sendJsonResponse(true, "Email verified! Welcome to MotoBuddy.", [
    "token" => $token,
    "requiresVerification" => false,
    "email" => $email,
    "user" => [
        "id" => (string)$user['id'],
        "name" => $user['name'],
        "email" => $email
    ]
], 200);
?>
