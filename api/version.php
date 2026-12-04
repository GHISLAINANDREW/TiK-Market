<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 22,
    'version_name' => '1.0.22',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.22 : Détection dynamique de version installée (la popup disparaît dès la mise à jour), sauvegarde de l'état lors des changements de fenêtres et bannière de téléchargement APK dédiée sur la version Web.",
    'force_update' => false
]);
