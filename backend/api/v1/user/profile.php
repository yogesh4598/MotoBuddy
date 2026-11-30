<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getAuthenticatedUserId($conn);
$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'POST') {
    $data = json_decode(file_get_contents("php://input"));
    $newName = isset($data->name) ? trim($data->name) : "";
    if (!empty($newName) && isset($conn) && $conn !== null) {
        $stmt = $conn->prepare("UPDATE users SET name = :name WHERE id = :id");
        $stmt->bindParam(":name", $newName);
        $stmt->bindParam(":id", $userId);
        $stmt->execute();
    }
    echo json_encode([
        "success" => true,
        "message" => "User profile updated",
        "data" => [
            "id" => (string)$userId,
            "name" => $newName,
            "email" => ""
        ]
    ]);
    exit();
}

if (isset($conn) && $conn !== null) {
    $stmt = $conn->prepare("SELECT id, name, email FROM users WHERE id = :id");
    $stmt->bindParam(":id", $userId);
    $stmt->execute();

    if ($stmt->rowCount() > 0) {
        $user = $stmt->fetch(PDO::FETCH_ASSOC);
        echo json_encode([
            "success" => true,
            "message" => "User profile retrieved",
            "data" => [
                "id" => (string)$user['id'],
                "name" => $user['name'],
                "email" => $user['email']
            ]
        ]);
        exit();
    }
}

echo json_encode([
    "success" => true,
    "message" => "User profile",
    "data" => [
        "id" => (string)$userId,
        "name" => "Aarav Sharma",
        "email" => "aarav.sharma@demo.com"
    ]
]);
?>
