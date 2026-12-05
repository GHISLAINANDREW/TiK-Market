<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 25,
    'version_name' => '1.0.25',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour majeure v1.0.25 : Radar de Proximité Xender avec ondes animées, gestion autonome des Ventes Flash, gestion des Reels vendeur et mise à jour automatique transparente sans popup !",
    'force_update' => false
]);
