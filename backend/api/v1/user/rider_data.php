<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getAuthenticatedUserId($conn);
$method = $_SERVER['REQUEST_METHOD'];

function ensureRiderMetadataTable($conn) {
    if ($conn === null) return;
    $conn->exec("
        CREATE TABLE IF NOT EXISTS rider_metadata (
            user_id INT PRIMARY KEY,
            emergency_contacts_json LONGTEXT,
            vehicle_documents_json LONGTEXT,
            preferences_json TEXT,
            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
        )
    ");
}

if ($conn !== null) {
    ensureRiderMetadataTable($conn);
}

if ($method === 'GET') {
    if ($conn !== null) {
        $stmt = $conn->prepare("SELECT emergency_contacts_json, vehicle_documents_json, preferences_json FROM rider_metadata WHERE user_id = :uid");
        $stmt->bindParam(":uid", $userId);
        $stmt->execute();
        $row = $stmt->fetch(PDO::FETCH_ASSOC);

        $contacts = $row && !empty($row['emergency_contacts_json']) ? json_decode($row['emergency_contacts_json'], true) : [];
        $docs = $row && !empty($row['vehicle_documents_json']) ? json_decode($row['vehicle_documents_json'], true) : [];
        $prefs = $row && !empty($row['preferences_json']) ? json_decode($row['preferences_json'], true) : null;

        echo json_encode([
            "success" => true,
            "message" => "Rider data retrieved",
            "data" => [
                "emergencyContacts" => is_array($contacts) ? $contacts : [],
                "vehicleDocuments" => is_array($docs) ? $docs : [],
                "preferences" => is_array($prefs) ? $prefs : null
            ]
        ]);
        exit();
    }

    echo json_encode([
        "success" => true,
        "message" => "Rider data retrieved",
        "data" => ["emergencyContacts" => [], "vehicleDocuments" => [], "preferences" => null]
    ]);
} else if ($method === 'POST') {
    $data = json_decode(file_get_contents("php://input"), true);
    $contactsJson = json_encode($data['emergencyContacts'] ?? []);
    $docsJson = json_encode($data['vehicleDocuments'] ?? []);
    $prefsJson = json_encode($data['preferences'] ?? new stdClass());

    if ($conn !== null) {
        $stmt = $conn->prepare("
            INSERT INTO rider_metadata (user_id, emergency_contacts_json, vehicle_documents_json, preferences_json)
            VALUES (:uid, :contacts, :docs, :prefs)
            ON DUPLICATE KEY UPDATE
                emergency_contacts_json = VALUES(emergency_contacts_json),
                vehicle_documents_json = VALUES(vehicle_documents_json),
                preferences_json = VALUES(preferences_json)
        ");
        $stmt->bindParam(":uid", $userId);
        $stmt->bindParam(":contacts", $contactsJson);
        $stmt->bindParam(":docs", $docsJson);
        $stmt->bindParam(":prefs", $prefsJson);
        $stmt->execute();
    }

    echo json_encode([
        "success" => true,
        "message" => "Rider data synced",
        "data" => [
            "emergencyContacts" => $data['emergencyContacts'] ?? [],
            "vehicleDocuments" => $data['vehicleDocuments'] ?? [],
            "preferences" => $data['preferences'] ?? null
        ]
    ]);
}
?>
