<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 26,
    'version_name' => '1.0.26',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.26 : Suppression définitive des produits en base de données, détection 2D + Pinch Zoom du Radar filtré par ville, stories vidéo/texte corrigées et prévention de la reconnexion automatique lors des nouvelles installations !",
    'force_update' => false
]);
