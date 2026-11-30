<?php
require_once __DIR__ . "/../../../config/db.php";
require_once __DIR__ . "/../../../config/auth_helper.php";

$userId = getAuthenticatedUserId($conn);
$method = $_SERVER['REQUEST_METHOD'];

if ($conn !== null) {
    $conn->exec("
        CREATE TABLE IF NOT EXISTS fuel_entries (
            id INT AUTO_INCREMENT PRIMARY KEY,
            user_id INT NOT NULL,
            date VARCHAR(50) NOT NULL,
            odometer_km INT NOT NULL,
            liters DOUBLE NOT NULL,
            price_per_liter DOUBLE NOT NULL,
            total_cost DOUBLE NOT NULL,
            notes TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
        )
    ");
}

if ($method === 'GET') {
    if ($conn !== null) {
        $stmt = $conn->prepare("SELECT * FROM fuel_entries WHERE user_id = :uid ORDER BY id DESC");
        $stmt->bindParam(":uid", $userId);
        $stmt->execute();
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);
        $list = array_map(function($r) {
            return [
                "id" => (string)$r['id'],
                "date" => $r['date'],
                "odometerKm" => (int)$r['odometer_km'],
                "liters" => (double)$r['liters'],
                "pricePerLiter" => (double)$r['price_per_liter'],
                "totalCost" => (double)$r['total_cost'],
                "notes" => $r['notes'] ?? ""
            ];
        }, $rows);
        echo json_encode(["success" => true, "message" => "Fuel entries retrieved", "data" => $list]);
        exit();
    }
    echo json_encode(["success" => true, "message" => "Fuel entries retrieved", "data" => []]);
} else if ($method === 'POST') {
    $data = json_decode(file_get_contents("php://input"));
    $date = isset($data->date) ? $data->date : date("d M Y");
    $odo = isset($data->odometerKm) ? (int)$data->odometerKm : 0;
    $liters = isset($data->liters) ? (double)$data->liters : 0.0;
    $price = isset($data->pricePerLiter) ? (double)$data->pricePerLiter : 0.0;
    $total = isset($data->totalCost) && $data->totalCost > 0 ? (double)$data->totalCost : ($liters * $price);
    $notes = isset($data->notes) ? $data->notes : "";

    if ($conn !== null) {
        $stmt = $conn->prepare("INSERT INTO fuel_entries (user_id, date, odometer_km, liters, price_per_liter, total_cost, notes) VALUES (:uid, :dt, :odo, :lit, :pr, :tot, :notes)");
        $stmt->bindParam(":uid", $userId);
        $stmt->bindParam(":dt", $date);
        $stmt->bindParam(":odo", $odo);
        $stmt->bindParam(":lit", $liters);
        $stmt->bindParam(":pr", $price);
        $stmt->bindParam(":tot", $total);
        $stmt->bindParam(":notes", $notes);
        $stmt->execute();
        $newId = $conn->lastInsertId();
        echo json_encode([
            "success" => true,
            "message" => "Fuel entry saved",
            "data" => ["id" => (string)$newId, "date" => $date, "odometerKm" => $odo, "liters" => $liters, "pricePerLiter" => $price, "totalCost" => $total, "notes" => $notes]
        ]);
        exit();
    }
    echo json_encode(["success" => true, "message" => "Fuel entry saved"]);
} else if ($method === 'DELETE') {
    $id = isset($_GET['id']) ? (int)$_GET['id'] : 0;
    if ($conn !== null && $id > 0) {
        $stmt = $conn->prepare("DELETE FROM fuel_entries WHERE id = :id AND user_id = :uid");
        $stmt->bindParam(":id", $id);
        $stmt->bindParam(":uid", $userId);
        $stmt->execute();
    }
    echo json_encode(["success" => true, "message" => "Fuel entry deleted"]);
}
?>
