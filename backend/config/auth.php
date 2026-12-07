<?php
require_once __DIR__ . "/db.php";

function getAuthenticatedUserId($conn) {
    $headers = getallheaders();
    $authHeader = isset($headers['Authorization']) ? $headers['Authorization'] : (isset($headers['authorization']) ? $headers['authorization'] : '');

    if (!empty($authHeader) && strpos($authHeader, 'Bearer ') === 0) {
        $token = str_replace("Bearer ", "", $authHeader);
        if (!empty($token) && $conn !== null) {
            $stmt = $conn->prepare("SELECT id, is_verified FROM users WHERE token = :token");
            $stmt->bindParam(":token", $token);
            $stmt->execute();
            if ($stmt->rowCount() > 0) {
                $user = $stmt->fetch();
                if ((int)($user['is_verified'] ?? 0) === 1) {
                    return (int)$user['id'];
                }
                sendJsonResponse(false, "Email verification required. Verify your account before accessing rider data.", ["requiresVerification" => true], 403);
            }
        }
    }
    sendJsonResponse(false, "Unauthorized access. Invalid or expired token.", null, 401);
}
?>
