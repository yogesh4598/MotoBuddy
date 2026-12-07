<?php
/**
 * MotoBuddy Email Validation, Fake-Domain Blocking & OTP Delivery Helper.
 *
 * Supports:
 * 1) Resend HTTP API (RESEND_API_KEY)
 * 2) Direct TLS/STARTTLS SMTP socket (MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD)
 * 3) Local development outbox log (ONLY when APP_ENV !== 'production' and no mail driver is set;
 *    OTP is never returned inside HTTP JSON responses).
 */

function getMailConfigValue(string $key, ?string $default = null): ?string {
    static $fileConfig = null;
    if ($fileConfig === null) {
        $configPath = __DIR__ . '/mail_config.php';
        $fileConfig = file_exists($configPath) ? (require $configPath) : [];
        if (!is_array($fileConfig)) {
            $fileConfig = [];
        }
    }
    $envVal = getenv($key);
    if ($envVal !== false && $envVal !== '') {
        return (string)$envVal;
    }
    if (isset($fileConfig[$key]) && $fileConfig[$key] !== '') {
        return (string)$fileConfig[$key];
    }
    return $default;
}

function getAppEnvironment(): string {
    return strtolower(getMailConfigValue('APP_ENV', 'development') ?? 'development');
}

function getDisallowedEmailDomains(): array {
    return [
        // Reserved / placeholder test domains
        'example.com', 'example.org', 'example.net', 'test.com', 'test.org', 'test.net',
        'localhost', 'local', 'invalid', 'motobuddy.com', 'motobuddy.local',
        'fake.com', 'fake.in', 'fake.org', 'asdf.com', 'qwerty.com', 'abc.com', 'xyz.com',
        // Temporary / disposable inbox providers
        'mailinator.com', 'yopmail.com', 'tempmail.com', 'temp-mail.org', 'temp-mail.io',
        '10minutemail.com', '10minutemail.net', 'guerrillamail.com', 'guerrillamail.net',
        'sharklasers.com', 'trashmail.com', 'trashmail.net', 'throwawaymail.com',
        'getnada.com', 'maildrop.cc', 'fakeinbox.com', 'dispostable.com', 'burnermail.io',
        'mohmal.com', 'emailondeck.com', 'tempail.com', 'mintemail.com', 'discard.email',
        'inboxbear.com', 'spamgourmet.com', 'mytemp.email', 'tempmailo.com', 'mailnesia.com',
        'mailcatch.com', 'moakt.com', 'dropmail.me', 'incognitomail.org'
    ];
}

/**
 * Validates syntax, blocks placeholder/disposable domains, enforces Gmail >= 6 chars rule,
 * and verifies real DNS MX records for the domain.
 *
 * @return array{valid: bool, email: string, reason: ?string}
 */
function validateRealEmail(string $rawEmail, bool $checkDns = true): array {
    $email = strtolower(trim($rawEmail));
    if ($email === '' || strlen($email) > 100 || !filter_var($email, FILTER_VALIDATE_EMAIL)) {
        return ['valid' => false, 'email' => $email, 'reason' => 'Please enter a valid email address.'];
    }

    $parts = explode('@', $email);
    if (count($parts) !== 2) {
        return ['valid' => false, 'email' => $email, 'reason' => 'Please enter a valid email address.'];
    }

    [$local, $domain] = $parts;
    if ($local === '' || $domain === '' || strpos($domain, '.') === false) {
        return ['valid' => false, 'email' => $email, 'reason' => 'Please enter an active email domain (e.g. name@gmail.com).'];
    }

    // Block .local, .test, .invalid, .example TLDs
    $tld = substr($domain, strrpos($domain, '.') + 1);
    if (in_array($tld, ['local', 'test', 'invalid', 'example', 'localhost', 'internal'], true)) {
        return ['valid' => false, 'email' => $email, 'reason' => 'Placeholder or local test email domains are not allowed.'];
    }

    if (in_array($domain, getDisallowedEmailDomains(), true)) {
        return ['valid' => false, 'email' => $email, 'reason' => 'Disposable or test email domains are not permitted. Use your real inbox.'];
    }

    // Gmail requires usernames to be >= 6 characters (dots ignored by Google)
    if ($domain === 'gmail.com' || $domain === 'googlemail.com') {
        $baseLocal = explode('+', $local)[0];
        $canonicalLocal = str_replace('.', '', $baseLocal);
        if (strlen($canonicalLocal) < 6) {
            return ['valid' => false, 'email' => $email, 'reason' => 'Invalid Gmail address. Real Gmail usernames contain at least 6 characters.'];
        }
    }

    if ($checkDns && function_exists('checkdnsrr')) {
        if (!@checkdnsrr($domain, 'MX') && !@checkdnsrr($domain, 'A')) {
            return ['valid' => false, 'email' => $email, 'reason' => "Domain '@$domain' cannot receive emails (no DNS MX record found)."];
        }
    }

    return ['valid' => true, 'email' => $email, 'reason' => null];
}

function sendViaResendApi(string $apiKey, string $fromHeader, string $toEmail, string $subject, string $textBody, string $htmlBody): array {
    if (!function_exists('curl_init')) {
        return ['ok' => false, 'error' => 'cURL extension missing'];
    }
    $ch = curl_init('https://api.resend.com/emails');
    $payload = json_encode([
        'from' => $fromHeader,
        'to' => [$toEmail],
        'subject' => $subject,
        'text' => $textBody,
        'html' => $htmlBody,
    ]);
    curl_setopt_array($ch, [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_POST => true,
        CURLOPT_POSTFIELDS => $payload,
        CURLOPT_TIMEOUT => 12,
        CURLOPT_HTTPHEADER => [
            'Authorization: Bearer ' . $apiKey,
            'Content-Type: application/json',
        ],
    ]);
    $response = curl_exec($ch);
    $status = curl_getinfo($ch, CURLINFO_HTTP_CODE);
    $err = curl_error($ch);
    curl_close($ch);

    if ($err) {
        return ['ok' => false, 'error' => $err];
    }
    if ($status >= 200 && $status < 300) {
        return ['ok' => true, 'error' => null];
    }
    return ['ok' => false, 'error' => "Resend HTTP $status: $response"];
}

function smtpReadResponse($sock): array {
    $data = '';
    $code = 0;
    while (($line = fgets($sock, 515)) !== false) {
        $data .= $line;
        if (strlen($line) >= 4 && $line[3] === ' ') {
            $code = (int)substr($line, 0, 3);
            break;
        }
        if (strlen($line) < 4) {
            break;
        }
    }
    return [$code, trim($data)];
}

function smtpExpect($sock, string $cmd, array $expectedCodes): ?string {
    if ($cmd !== '') {
        fwrite($sock, $cmd . "\r\n");
    }
    [$code, $resp] = smtpReadResponse($sock);
    if (!in_array($code, $expectedCodes, true)) {
        return "SMTP unexpected response ($code): $resp";
    }
    return null;
}

function sendViaSmtpSocket(
    string $host,
    int $port,
    string $username,
    string $password,
    string $fromEmail,
    string $fromName,
    string $toEmail,
    string $subject,
    string $textBody
): array {
    $scheme = ($port === 465) ? 'ssl://' : 'tcp://';
    $errno = 0;
    $errstr = '';
    $sock = @stream_socket_client(
        $scheme . $host . ':' . $port,
        $errno,
        $errstr,
        12,
        STREAM_CLIENT_CONNECT
    );
    if (!$sock) {
        return ['ok' => false, 'error' => "SMTP connect failed: $errstr ($errno)"];
    }
    stream_set_timeout($sock, 12);

    if ($err = smtpExpect($sock, '', [220])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    if ($err = smtpExpect($sock, 'EHLO motobuddy.local', [250])) { fclose($sock); return ['ok' => false, 'error' => $err]; }

    if ($port !== 465) {
        if ($err = smtpExpect($sock, 'STARTTLS', [220])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
        $cryptoMethod = STREAM_CRYPTO_METHOD_TLSv1_2_CLIENT;
        if (defined('STREAM_CRYPTO_METHOD_TLSv1_3_CLIENT')) {
            $cryptoMethod |= STREAM_CRYPTO_METHOD_TLSv1_3_CLIENT;
        }
        if (!@stream_socket_enable_crypto($sock, true, $cryptoMethod)) {
            fclose($sock);
            return ['ok' => false, 'error' => 'Failed to enable STARTTLS encryption'];
        }
        if ($err = smtpExpect($sock, 'EHLO motobuddy.local', [250])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    }

    if ($err = smtpExpect($sock, 'AUTH LOGIN', [334])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    if ($err = smtpExpect($sock, base64_encode($username), [334])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    if ($err = smtpExpect($sock, base64_encode($password), [235])) { fclose($sock); return ['ok' => false, 'error' => $err]; }

    if ($err = smtpExpect($sock, "MAIL FROM:<$fromEmail>", [250])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    if ($err = smtpExpect($sock, "RCPT TO:<$toEmail>", [250, 251])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    if ($err = smtpExpect($sock, 'DATA', [354])) { fclose($sock); return ['ok' => false, 'error' => $err]; }

    $safeFromName = str_replace(["\r", "\n"], '', $fromName);
    $safeSubject = str_replace(["\r", "\n"], '', $subject);
    $headers = [
        "From: $safeFromName <$fromEmail>",
        "To: <$toEmail>",
        "Subject: $safeSubject",
        'MIME-Version: 1.0',
        'Content-Type: text/plain; charset=UTF-8',
        'Date: ' . date('r'),
    ];
    // Escape leading dots per RFC 5321 dot-stuffing
    $normalizedBody = preg_replace("/^\./m", "..", str_replace(["\r\n", "\r"], "\n", $textBody));
    $message = implode("\r\n", $headers) . "\r\n\r\n" . str_replace("\n", "\r\n", $normalizedBody) . "\r\n.";

    if ($err = smtpExpect($sock, $message, [250])) { fclose($sock); return ['ok' => false, 'error' => $err]; }
    fwrite($sock, "QUIT\r\n");
    fclose($sock);
    return ['ok' => true, 'error' => null];
}

/**
 * Dispatches the 6-digit verification OTP email.
 *
 * @return array{ok: bool, delivered: bool, mode: string, error: ?string}
 */
function sendVerificationOtpEmail(string $toEmail, string $toName, string $otpCode): array {
    $fromEmail = getMailConfigValue('MAIL_FROM_EMAIL', getMailConfigValue('MAIL_USERNAME', 'noreply@motobuddy.app')) ?? 'noreply@motobuddy.app';
    $fromName = getMailConfigValue('MAIL_FROM_NAME', 'MotoBuddy Security') ?? 'MotoBuddy Security';
    $subject = 'Your MotoBuddy Verification Code: ' . $otpCode;

    $textBody = "Hello $toName,\n\n"
        . "Use the 6-digit verification code below to verify your MotoBuddy rider account:\n\n"
        . "    $otpCode\n\n"
        . "This code expires in 15 minutes. If you did not request this, you can safely ignore this email.\n\n"
        . "- MotoBuddy Telemetry Team";

    $htmlBody = "<div style=\"font-family:Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;background:#0F131A;color:#F3F5F8;border-radius:14px;\">"
        . "<h2 style=\"color:#FF6B00;margin-top:0;\">MotoBuddy Email Verification</h2>"
        . "<p>Hello " . htmlspecialchars($toName, ENT_QUOTES, 'UTF-8') . ",</p>"
        . "<p>Enter this 6-digit verification code in your MotoBuddy Android or Web app:</p>"
        . "<div style=\"font-size:28px;font-weight:800;letter-spacing:6px;padding:14px 18px;background:#1A212C;border:1px solid #FF6B00;border-radius:10px;text-align:center;color:#00D4FF;\">$otpCode</div>"
        . "<p style=\"font-size:12px;color:#9BA6B8;margin-top:16px;\">This code expires in 15 minutes. Never share this code with anyone.</p>"
        . "</div>";

    $resendKey = getMailConfigValue('RESEND_API_KEY');
    if ($resendKey) {
        $res = sendViaResendApi($resendKey, "$fromName <$fromEmail>", $toEmail, $subject, $textBody, $htmlBody);
        return ['ok' => $res['ok'], 'delivered' => $res['ok'], 'mode' => 'resend', 'error' => $res['error']];
    }

    $smtpHost = getMailConfigValue('MAIL_HOST');
    $smtpPort = (int)(getMailConfigValue('MAIL_PORT', '587') ?? '587');
    $smtpUser = getMailConfigValue('MAIL_USERNAME');
    $smtpPass = getMailConfigValue('MAIL_PASSWORD');
    if ($smtpHost && $smtpUser && $smtpPass) {
        $res = sendViaSmtpSocket($smtpHost, $smtpPort, $smtpUser, $smtpPass, $fromEmail, $fromName, $toEmail, $subject, $textBody);
        return ['ok' => $res['ok'], 'delivered' => $res['ok'], 'mode' => 'smtp', 'error' => $res['error']];
    }

    // No external mail credentials configured
    if (getAppEnvironment() === 'production') {
        return [
            'ok' => false,
            'delivered' => false,
            'mode' => 'unconfigured',
            'error' => 'Production SMTP/Resend credentials are not configured.',
        ];
    }

    // In local development only: write to server-side protected log file (NEVER returned in JSON response)
    $logDir = __DIR__ . '/../logs';
    if (!is_dir($logDir)) {
        @mkdir($logDir, 0750, true);
    }
    $htaccessPath = $logDir . '/.htaccess';
    if (!file_exists($htaccessPath)) {
        @file_put_contents($htaccessPath, "Require all denied\nDeny from all\n");
    }
    $logLine = sprintf("[%s] TO=%s | SUBJECT=%s | OTP=%s\n", date('c'), $toEmail, $subject, $otpCode);
    @file_put_contents($logDir . '/dev_mail_outbox.log', $logLine, FILE_APPEND | LOCK_EX);

    return [
        'ok' => true,
        'delivered' => false,
        'mode' => 'dev_log',
        'error' => null,
    ];
}
?>
