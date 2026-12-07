<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/mailer.php";

$data = json_decode(file_get_contents("php://input"));
$rawEmail = isset($data->email) ? trim((string)$data->email) : "";

$emailCheck = validateRealEmail($rawEmail, true);
if (!$emailCheck['valid']) {
    sendJsonResponse(false, $emailCheck['reason'], null, 400);
}
$email = $emailCheck['email'];

$stmt = $conn->prepare("SELECT id, name, email, is_verified, verification_sent_at FROM users WHERE LOWER(email) = :email");
$stmt->bindParam(":email", $email);
$stmt->execute();

if ($stmt->rowCount() === 0) {
    // Do not leak whether non-verified accounts exist
    sendJsonResponse(true, "If an unverified account exists for this email, a verification code has been sent.", [
        "requiresVerification" => true,
        "email" => $email
    ], 200);
}

$user = $stmt->fetch();
if ((int)($user['is_verified'] ?? 0) === 1) {
    sendJsonResponse(false, "Email is already verified. Please sign in.", null, 400);
}

if (!empty($user['verification_sent_at'])) {
    $sentTs = strtotime($user['verification_sent_at'] . ' UTC');
    $elapsed = time() - $sentTs;
    if ($elapsed < 60) {
        $wait = 60 - $elapsed;
        sendJsonResponse(false, "Please wait {$wait}s before requesting another verification code.", null, 429);
    }
}

$otpCode = str_pad((string)random_int(100000, 999999), 6, '0', STR_PAD_LEFT);
$otpHash = password_hash($otpCode, PASSWORD_BCRYPT);
$expiresAt = gmdate('Y-m-d H:i:s', time() + 900);
$sentAt = gmdate('Y-m-d H:i:s');

$upd = $conn->prepare(
    "UPDATE users SET verification_code_hash = :hash, verification_expires_at = :exp, " .
    "verification_attempts = 0, verification_sent_at = :sent WHERE id = :id"
);
$upd->execute([
    ':hash' => $otpHash,
    ':exp'  => $expiresAt,
    ':sent' => $sentAt,
    ':id'   => $user['id'],
]);

$mailResult = sendVerificationOtpEmail($email, $user['name'], $otpCode);
if (!$mailResult['ok']) {
    sendJsonResponse(false, "Failed to resend email (" . ($mailResult['error'] ?? 'mailer error') . ").", null, 503);
}

$msg = $mailResult['delivered']
    ? "A new 6-digit verification code has been sent to $email."
    : "A new verification code was queued on the server dev outbox log (configure SMTP in config/mail_config.php for real inbox delivery).";

sendJsonResponse(true, $msg, [
    "requiresVerification" => true,
    "email" => $email,
    "mailDelivered" => $mailResult['delivered']
], 200);
?>
