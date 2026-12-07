<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/mailer.php";

$data = json_decode(file_get_contents("php://input"));
$rawEmail = isset($data->email) ? trim((string)$data->email) : "";
$rawPassword = isset($data->password) ? (string)$data->password : "";

if ($rawEmail === "" || $rawPassword === "") {
    sendJsonResponse(false, "Missing email or password.", null, 400);
}

$email = strtolower($rawEmail);
if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    sendJsonResponse(false, "Please enter a valid email address.", null, 400);
}

$stmt = $conn->prepare("SELECT * FROM users WHERE LOWER(email) = :email");
$stmt->bindParam(":email", $email);
$stmt->execute();

if ($stmt->rowCount() > 0) {
    $user = $stmt->fetch();
    $storedPass = (string)$user['password'];
    $info = password_get_info($storedPass);
    $passwordMatches = !empty($info['algo'])
        ? password_verify($rawPassword, $storedPass)
        : hash_equals($storedPass, $rawPassword);

    if ($passwordMatches) {
        // Transparently upgrade any legacy non-hashed password to bcrypt
        if (empty($info['algo'])) {
            $upgradedHash = password_hash($rawPassword, PASSWORD_BCRYPT);
            $rehashStmt = $conn->prepare("UPDATE users SET password = :pw WHERE id = :id");
            $rehashStmt->execute([':pw' => $upgradedHash, ':id' => $user['id']]);
        }

        // Enforce verified real email before issuing any session token
        if ((int)($user['is_verified'] ?? 0) !== 1) {
            $emailCheck = validateRealEmail($user['email'], true);
            if (!$emailCheck['valid']) {
                sendJsonResponse(
                    false,
                    $emailCheck['reason'] . " Please register with a real, active email address.",
                    ["requiresVerification" => false],
                    403
                );
            }

            // Respect 60s cooldown if an active code was just sent
            $sentTs = !empty($user['verification_sent_at']) ? strtotime($user['verification_sent_at'] . ' UTC') : 0;
            $expTs = !empty($user['verification_expires_at']) ? strtotime($user['verification_expires_at'] . ' UTC') : 0;
            $mailDelivered = false;

            if ($expTs <= time() || ($sentTs > 0 && (time() - $sentTs) >= 60) || empty($user['verification_code_hash'])) {
                $otpCode = str_pad((string)random_int(100000, 999999), 6, '0', STR_PAD_LEFT);
                $otpHash = password_hash($otpCode, PASSWORD_BCRYPT);
                $expiresAt = gmdate('Y-m-d H:i:s', time() + 900);
                $sentAt = gmdate('Y-m-d H:i:s');

                $upd = $conn->prepare(
                    "UPDATE users SET verification_code_hash = :hash, verification_expires_at = :exp, " .
                    "verification_attempts = 0, verification_sent_at = :sent, token = NULL WHERE id = :id"
                );
                $upd->execute([
                    ':hash' => $otpHash,
                    ':exp'  => $expiresAt,
                    ':sent' => $sentAt,
                    ':id'   => $user['id'],
                ]);

                $mailResult = sendVerificationOtpEmail($email, $user['name'], $otpCode);
                if (!$mailResult['ok']) {
                    sendJsonResponse(false, "Unable to dispatch verification code (" . ($mailResult['error'] ?? 'mailer error') . ").", null, 503);
                }
                $mailDelivered = $mailResult['delivered'];
            }

            $msg = $mailDelivered
                ? "Email verification required. Enter the 6-digit code sent to $email."
                : "Email verification required. Check your inbox (or server dev mail log if SMTP is unconfigured) and enter the 6-digit code.";

            sendJsonResponse(false, $msg, [
                "token" => null,
                "requiresVerification" => true,
                "email" => $email,
                "mailDelivered" => $mailDelivered,
                "user" => null
            ], 403);
        }

        $token = bin2hex(random_bytes(32));
        $updateStmt = $conn->prepare("UPDATE users SET token = :token WHERE id = :id");
        $updateStmt->bindParam(":token", $token);
        $updateStmt->bindParam(":id", $user['id']);
        $updateStmt->execute();

        sendJsonResponse(true, "Login successful", [
            "token" => $token,
            "requiresVerification" => false,
            "email" => $email,
            "user" => [
                "id" => (string)$user['id'],
                "name" => $user['name'],
                "email" => $email
            ]
        ], 200);
    }
}

sendJsonResponse(false, "Invalid email or password.", null, 401);
?>
