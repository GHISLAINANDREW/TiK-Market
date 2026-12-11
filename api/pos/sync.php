<?php
require_once __DIR__ . '/../config/database.php';

try {
    $method = $_SERVER['REQUEST_METHOD'];
    if (!in_array($method, ['GET', 'POST'], true)) json(405, ['error' => 'Méthode non autorisée']);
    $userId = getAuthUserId();
    $db = getDB();
    // Idempotency ledger: safe to run on deploy or on first POS use.
    $db->exec("CREATE TABLE IF NOT EXISTS pos_events (
        id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
        event_id VARCHAR(96) NOT NULL,
        event_type VARCHAR(16) NOT NULL,
        vendor_id INT NOT NULL,
        shop_id INT NOT NULL,
        product_id INT NULL,
        product_name VARCHAR(255) NOT NULL,
        quantity INT UNSIGNED NOT NULL,
        unit_price INT UNSIGNED NOT NULL DEFAULT 0,
        customer_name VARCHAR(255) NULL,
        payment_method VARCHAR(24) NOT NULL DEFAULT 'cash',
        stock_direction VARCHAR(8) NOT NULL DEFAULT 'in',
        receipt_number VARCHAR(64) NULL,
        occurred_at DATETIME NOT NULL,
        stock_conflict TINYINT(1) NOT NULL DEFAULT 0,
        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
        PRIMARY KEY (id),
        UNIQUE KEY uq_pos_event_id (event_id),
        KEY idx_pos_vendor_time (vendor_id, occurred_at),
        KEY idx_pos_shop_product (shop_id, product_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    if ($method === 'GET') {
        $requestedShopId = (int)($_GET['shop_id'] ?? 0);
        $stmt = $db->prepare('SELECT id FROM shops WHERE id = ? AND vendor_id = ? LIMIT 1');
        $stmt->execute([$requestedShopId, $userId]);
        if (!$stmt->fetchColumn()) json(403, ['error' => 'Cette boutique ne vous appartient pas']);
        $stmt = $db->prepare("SELECT event_id, event_type, shop_id, product_id, product_name, quantity, unit_price, COALESCE(customer_name, '') AS customer_name, payment_method, stock_direction, COALESCE(receipt_number, '') AS receipt_number, UNIX_TIMESTAMP(occurred_at) * 1000 AS occurred_at, 1 AS synced, stock_conflict FROM pos_events WHERE vendor_id = ? AND shop_id = ? ORDER BY occurred_at DESC LIMIT 500");
        $stmt->execute([$userId, $requestedShopId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);
        foreach ($rows as &$row) {
            $row['shop_id'] = (int)$row['shop_id'];
            $row['product_id'] = $row['product_id'] === null ? null : (int)$row['product_id'];
            $row['quantity'] = (int)$row['quantity'];
            $row['unit_price'] = (int)$row['unit_price'];
            $row['occurred_at'] = (int)$row['occurred_at'];
            $row['synced'] = true;
            $row['stock_conflict'] = (bool)$row['stock_conflict'];
        }
        unset($row);
        json(200, ['events' => $rows]);
    }

    $input = json_decode(file_get_contents('php://input'), true);
    if (!is_array($input)) json(400, ['error' => 'Requête invalide']);
    $eventId = trim((string)($input['event_id'] ?? ''));
    $eventType = trim((string)($input['event_type'] ?? ''));
    $shopId = (int)($input['shop_id'] ?? 0);
    $productId = isset($input['product_id']) ? (int)$input['product_id'] : null;
    $productName = trim((string)($input['product_name'] ?? ''));
    $quantity = (int)($input['quantity'] ?? 0);
    $unitPrice = (int)($input['unit_price'] ?? 0);
    $paymentMethod = trim((string)($input['payment_method'] ?? 'cash'));
    $stockDirection = trim((string)($input['stock_direction'] ?? 'in'));
    $customerName = trim((string)($input['customer_name'] ?? ''));
    $receiptNumber = trim((string)($input['receipt_number'] ?? ''));
    $occurredAtMs = (int)($input['occurred_at'] ?? 0);

    $allowedTypes = ['sale', 'stock', 'expense', 'cash_open', 'cash_close'];
    if ($eventId === '' || strlen($eventId) > 96 || !in_array($eventType, $allowedTypes, true) || $shopId <= 0 || $quantity <= 0 || $productName === '') {
        json(400, ['error' => 'Champs de vente ou de stock invalides']);
    }
    if (in_array($eventType, ['sale', 'expense', 'cash_open', 'cash_close'], true) && ($unitPrice < 0 || !in_array($paymentMethod, ['cash', 'momo', 'orange', 'other'], true))) {
        json(400, ['error' => 'Prix ou mode de paiement invalide']);
    }
    if ($eventType === 'stock' && ($productId === null || !in_array($stockDirection, ['in', 'out'], true))) {
        json(400, ['error' => 'Mouvement de stock invalide']);
    }

    $stmt = $db->prepare('SELECT id FROM shops WHERE id = ? AND vendor_id = ? LIMIT 1');
    $stmt->execute([$shopId, $userId]);
    if (!$stmt->fetchColumn()) json(403, ['error' => 'Cette boutique ne vous appartient pas']);

    $stmt = $db->prepare('SELECT stock_conflict FROM pos_events WHERE event_id = ? AND vendor_id = ? AND shop_id = ? LIMIT 1');
    $stmt->execute([$eventId, $userId, $shopId]);
    $existing = $stmt->fetchColumn();
    if ($existing !== false) json(200, ['ok' => true, 'event_id' => $eventId, 'stock_conflict' => (bool)$existing, 'duplicate' => true]);

    $conflict = false;
    $db->beginTransaction();
    if ($eventType === 'sale' && $productId !== null) {
        $stmt = $db->prepare('SELECT id, stock FROM products WHERE id = ? AND shop_id = ? LIMIT 1 FOR UPDATE');
        $stmt->execute([$productId, $shopId]);
        $product = $stmt->fetch(PDO::FETCH_ASSOC);
        if (!$product) {
            $db->rollBack();
            json(400, ['error' => 'Le produit ne fait pas partie de cette boutique']);
        }
        if ($eventType === 'sale') {
            $conflict = (int)$product['stock'] < $quantity;
            $stmt = $db->prepare('UPDATE products SET stock = GREATEST(0, stock - ?) WHERE id = ? AND shop_id = ?');
            $stmt->execute([$quantity, $productId, $shopId]);
        }
    }
    if ($eventType === 'stock') {
        $stmt = $db->prepare('SELECT id, stock FROM products WHERE id = ? AND shop_id = ? LIMIT 1 FOR UPDATE');
        $stmt->execute([$productId, $shopId]);
        $product = $stmt->fetch(PDO::FETCH_ASSOC);
        if (!$product) {
            $db->rollBack();
            json(400, ['error' => 'Le produit ne fait pas partie de cette boutique']);
        }
        $delta = $stockDirection === 'in' ? $quantity : -$quantity;
        $conflict = $delta < 0 && (int)$product['stock'] < $quantity;
        $stmt = $db->prepare('UPDATE products SET stock = GREATEST(0, stock + ?) WHERE id = ? AND shop_id = ?');
        $stmt->execute([$delta, $productId, $shopId]);
    }

    $occurredAt = $occurredAtMs > 0 ? date('Y-m-d H:i:s', (int)floor($occurredAtMs / 1000)) : date('Y-m-d H:i:s');
    $stmt = $db->prepare('INSERT INTO pos_events (event_id, event_type, vendor_id, shop_id, product_id, product_name, quantity, unit_price, customer_name, payment_method, stock_direction, receipt_number, occurred_at, stock_conflict) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)');
    $stmt->execute([$eventId, $eventType, $userId, $shopId, $productId, $productName, $quantity, $eventType === 'sale' ? $unitPrice : 0, $customerName ?: null, $paymentMethod, $stockDirection, $receiptNumber ?: null, $occurredAt, $conflict ? 1 : 0]);
    $db->commit();
    json(200, ['ok' => true, 'event_id' => $eventId, 'stock_conflict' => $conflict]);
} catch (Throwable $e) {
    if (isset($db) && $db instanceof PDO && $db->inTransaction()) $db->rollBack();
    error_log('[TiK-Market POS] ' . $e->getMessage());
    json(500, ['error' => 'La synchronisation caisse/stock a échoué']);
}
