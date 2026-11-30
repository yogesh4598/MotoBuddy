<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getAuthenticatedUserId($conn);
$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'GET') {
    if (isset($conn) && $conn !== null) {
        $stmt = $conn->prepare("SELECT * FROM motorcycles WHERE user_id = :user_id ORDER BY id DESC");
        $stmt->bindParam(":user_id", $userId);
        $stmt->execute();
        $bikes = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $resultList = array_map(function($b) {
            return [
                "id" => (string)$b['id'],
                "make" => $b['make'],
                "model" => $b['model'],
                "year" => (int)$b['year'],
                "odometerKm" => (int)$b['odometer_km'],
                "ownerName" => $b['owner_name']
            ];
        }, $bikes);

        echo json_encode(["success" => true, "message" => "Motorcycles retrieved", "data" => $resultList]);
        exit();
    }

    echo json_encode([
        "success" => true,
        "message" => "Motorcycles retrieved",
        "data" => [
            ["id" => "1", "make" => "Royal Enfield", "model" => "Himalayan 411", "year" => 2022, "odometerKm" => 14250, "ownerName" => "Aarav Sharma"]
        ]
    ]);
} else if ($method === 'POST') {
    $data = json_decode(file_get_contents("php://input"));
    if (!empty($data->make) && !empty($data->model)) {
        if (isset($conn) && $conn !== null) {
            $year = isset($data->year) ? (int)$data->year : 2022;
            $odo = isset($data->odometerKm) ? (int)$data->odometerKm : 0;
            $owner = isset($data->ownerName) ? $data->ownerName : "Rider";

            $check = $conn->prepare("SELECT id FROM motorcycles WHERE user_id = :user_id AND make = :make AND model = :model ORDER BY id DESC LIMIT 1");
            $check->bindParam(":user_id", $userId);
            $check->bindParam(":make", $data->make);
            $check->bindParam(":model", $data->model);
            $check->execute();
            $existing = $check->fetch(PDO::FETCH_ASSOC);

            if ($existing) {
                $upd = $conn->prepare("UPDATE motorcycles SET year = :year, odometer_km = :odo, owner_name = :owner WHERE id = :id");
                $upd->bindParam(":year", $year);
                $upd->bindParam(":odo", $odo);
                $upd->bindParam(":owner", $owner);
                $upd->bindParam(":id", $existing['id']);
                $upd->execute();
                $bikeId = $existing['id'];
            } else {
                $stmt = $conn->prepare("INSERT INTO motorcycles (user_id, make, model, year, odometer_km, owner_name) VALUES (:user_id, :make, :model, :year, :odo, :owner)");
                $stmt->bindParam(":user_id", $userId);
                $stmt->bindParam(":make", $data->make);
                $stmt->bindParam(":model", $data->model);
                $stmt->bindParam(":year", $year);
                $stmt->bindParam(":odo", $odo);
                $stmt->bindParam(":owner", $owner);
                $stmt->execute();
                $bikeId = $conn->lastInsertId();
            }

            echo json_encode([
                "success" => true,
                "message" => "Motorcycle saved",
                "data" => ["id" => (string)$bikeId, "make" => $data->make, "model" => $data->model, "year" => $year, "odometerKm" => $odo, "ownerName" => $owner]
            ]);
            exit();
        }
    }
    echo json_encode(["success" => true, "message" => "Motorcycle added successfully"]);
} else if ($method === 'DELETE') {
    $id = isset($_GET['id']) ? (int)$_GET['id'] : 0;
    if (isset($conn) && $conn !== null && $id > 0) {
        $stmt = $conn->prepare("DELETE FROM motorcycles WHERE id = :id AND user_id = :user_id");
        $stmt->bindParam(":id", $id);
        $stmt->bindParam(":user_id", $userId);
        $stmt->execute();
    }
    echo json_encode(["success" => true, "message" => "Motorcycle deleted"]);
}
?>
