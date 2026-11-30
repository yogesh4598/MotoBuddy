<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getStrictAuthenticatedUserId($conn);
if ($userId === null) {
    http_response_code(401);
    echo json_encode(["success" => false, "message" => "Unauthorized: Invalid or missing token"]);
    exit();
}

$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'GET') {
    $sessionId = isset($_GET['session_id']) ? (int)$_GET['session_id'] : 0;

    if ($sessionId === 0) {
        http_response_code(400);
        echo json_encode(["success" => false, "message" => "session_id is required"]);
        exit();
    }

    if (isset($conn) && $conn !== null) {
        // Verify session belongs to user
        $check = $conn->prepare("SELECT id FROM mechanic_sessions WHERE id = :session_id AND user_id = :user_id");
        $check->bindParam(":session_id", $sessionId);
        $check->bindParam(":user_id", $userId);
        $check->execute();

        if ($check->rowCount() === 0) {
            http_response_code(403);
            echo json_encode(["success" => false, "message" => "Unauthorized access to session"]);
            exit();
        }

        $stmt = $conn->prepare("SELECT * FROM mechanic_messages WHERE session_id = :session_id ORDER BY id ASC");
        $stmt->bindParam(":session_id", $sessionId);
        $stmt->execute();
        $messages = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $resultList = array_map(function($m) {
            return [
                "id" => (string)$m['id'],
                "sessionId" => (string)$m['session_id'],
                "senderRole" => $m['sender_role'],
                "content" => $m['content'],
                "timestamp" => $m['created_at']
            ];
        }, $messages);

        echo json_encode(["success" => true, "message" => "Messages retrieved", "data" => $resultList]);
        exit();
    }
    echo json_encode(["success" => false, "message" => "Database connection error"]);
}
?>