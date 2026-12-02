<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 20,
    'version_name' => '1.0.20',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.20 : Synchronisation instantanée des messages au démarrage (style WhatsApp), écouteur WebSocket en temps réel et badges de notification instantanés.",
    'force_update' => false
]);
