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
    if (isset($conn) && $conn !== null) {
        $stmt = $conn->prepare("SELECT * FROM mechanic_sessions WHERE user_id = :user_id ORDER BY updated_at DESC");
        $stmt->bindParam(":user_id", $userId);
        $stmt->execute();
        $sessions = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $resultList = array_map(function($s) {
            return [
                "id" => (string)$s['id'],
                "title" => $s['title'],
                "updatedAt" => $s['updated_at']
            ];
        }, $sessions);

        echo json_encode(["success" => true, "message" => "Sessions retrieved", "data" => $resultList]);
        exit();
    }
    echo json_encode(["success" => false, "message" => "Database connection error"]);
} else if ($method === 'POST') {
    $data = json_decode(file_get_contents("php://input"));
    $title = isset($data->title) ? trim($data->title) : "New Conversation";

    if (isset($conn) && $conn !== null) {
        $stmt = $conn->prepare("INSERT INTO mechanic_sessions (user_id, title) VALUES (:user_id, :title)");
        $stmt->bindParam(":user_id", $userId);
        $stmt->bindParam(":title", $title);
        $stmt->execute();
        $newId = $conn->lastInsertId();

        echo json_encode([
            "success" => true,
            "message" => "Session created",
            "data" => ["id" => (string)$newId, "title" => $title]
        ]);
        exit();
    }
    echo json_encode(["success" => false, "message" => "Database connection error"]);
}
?>