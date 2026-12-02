<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 21,
    'version_name' => '1.0.21',
    'apk_url' => 'https://tik-market.onrender.com/uploads/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.21 : Téléchargement automatique de l'APK en arrière-plan, barre de progression et déclenchement automatique de l'installation en 1 clic !",
    'force_update' => false
]);
