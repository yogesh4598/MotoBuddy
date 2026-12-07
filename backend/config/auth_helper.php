<?php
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
                $user = $stmt->fetch(PDO::FETCH_ASSOC);
                if ((int)($user['is_verified'] ?? 0) === 1) {
                    return (int)$user['id'];
                }
            }
        }
    }
    http_response_code(401);
    echo json_encode(["success" => false, "message" => "Unauthorized access. Verified session required."]);
    exit();
}

function getStrictAuthenticatedUserId($conn) {
    $headers = getallheaders();
    $authHeader = isset($headers['Authorization']) ? $headers['Authorization'] : (isset($headers['authorization']) ? $headers['authorization'] : '');

    if (!empty($authHeader) && strpos($authHeader, 'Bearer ') === 0) {
        $token = str_replace("Bearer ", "", $authHeader);
        if (!empty($token) && $conn !== null) {
            $stmt = $conn->prepare("SELECT id, is_verified FROM users WHERE token = :token");
            $stmt->bindParam(":token", $token);
            $stmt->execute();
            if ($stmt->rowCount() > 0) {
                $user = $stmt->fetch(PDO::FETCH_ASSOC);
                if ((int)($user['is_verified'] ?? 0) === 1) {
                    return (int)$user['id'];
                }
            }
        }
    }
    return null;
}
?>
