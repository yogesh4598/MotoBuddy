<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/mailer.php";

$data = json_decode(file_get_contents("php://input"));
$rawName = isset($data->name) ? trim((string)$data->name) : "";
$rawEmail = isset($data->email) ? trim((string)$data->email) : "";
$rawPassword = isset($data->password) ? (string)$data->password : "";

if ($rawName === "" || $rawEmail === "" || $rawPassword === "") {
    sendJsonResponse(false, "All fields (name, email, password) are required.", null, 400);
}

if (strlen($rawName) < 2 || strlen($rawName) > 100) {
    sendJsonResponse(false, "Full name must be between 2 and 100 characters.", null, 400);
}

$emailCheck = validateRealEmail($rawEmail, true);
if (!$emailCheck['valid']) {
    sendJsonResponse(false, $emailCheck['reason'], null, 400);
}
$email = $emailCheck['email'];

if (strlen($rawPassword) < 8) {
    sendJsonResponse(false, "Password must be at least 8 characters long.", null, 400);
}
if (!preg_match('/[A-Za-z]/', $rawPassword) || !preg_match('/[0-9]/', $rawPassword)) {
    sendJsonResponse(false, "Password must include at least one letter and one number.", null, 400);
}

$check = $conn->prepare("SELECT id, is_verified FROM users WHERE LOWER(email) = :email");
$check->bindParam(":email", $email);
$check->execute();

if ($check->rowCount() > 0) {
    $existing = $check->fetch();
    if ((int)($existing['is_verified'] ?? 0) === 1) {
        sendJsonResponse(false, "Email address is already registered. Please sign in.", null, 409);
    }
    sendJsonResponse(false, "Account is already pending verification. Enter your verification code or resend a new code.", [
        "token" => null,
        "requiresVerification" => true,
        "email" => $email,
        "user" => null
    ], 409);
}

$hashedPassword = password_hash($rawPassword, PASSWORD_BCRYPT);
$otpCode = str_pad((string)random_int(100000, 999999), 6, '0', STR_PAD_LEFT);
$otpHash = password_hash($otpCode, PASSWORD_BCRYPT);
$expiresAt = gmdate('Y-m-d H:i:s', time() + 900);
$sentAt = gmdate('Y-m-d H:i:s');

try {
    $conn->beginTransaction();
    $stmt = $conn->prepare(
        "INSERT INTO users (name, email, password, token, is_verified, verification_code_hash, verification_expires_at, verification_attempts, verification_sent_at) " .
        "VALUES (:name, :email, :password, NULL, 0, :otp_hash, :expires_at, 0, :sent_at)"
    );
    $stmt->bindParam(":name", $rawName);
    $stmt->bindParam(":email", $email);
    $stmt->bindParam(":password", $hashedPassword);
    $stmt->bindParam(":otp_hash", $otpHash);
    $stmt->bindParam(":expires_at", $expiresAt);
    $stmt->bindParam(":sent_at", $sentAt);
    $stmt->execute();

    $mailResult = sendVerificationOtpEmail($email, $rawName, $otpCode);
    if (!$mailResult['ok']) {
        $conn->rollBack();
        sendJsonResponse(false, "Could not send verification email (" . ($mailResult['error'] ?? 'mailer error') . "). Registration aborted.", null, 503);
    }
    $conn->commit();

    $msg = $mailResult['delivered']
        ? "Verification code sent to $email. Enter the 6-digit code to activate your account."
        : "Verification code queued for $email. Configure SMTP/Resend in config/mail_config.php (dev outbox written on server) and enter the 6-digit code to continue.";

    sendJsonResponse(true, $msg, [
        "token" => null,
        "requiresVerification" => true,
        "email" => $email,
        "mailDelivered" => $mailResult['delivered'],
        "user" => null
    ], 201);
} catch (Exception $e) {
    if ($conn->inTransaction()) {
        $conn->rollBack();
    }
    sendJsonResponse(false, "Registration failed: " . $e->getMessage(), null, 500);
}
?>
