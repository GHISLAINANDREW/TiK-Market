<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

$verCode = 38;
$verName = '1.0.38';

$vFile = __DIR__ . '/../version.properties';
if (file_exists($vFile)) {
    $lines = file($vFile, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES);
    foreach ($lines as $line) {
        if (str_starts_with($line, 'VERSION_CODE=')) {
            $verCode = (int)trim(substr($line, 13));
        } elseif (str_starts_with($line, 'VERSION_NAME=')) {
            $verName = trim(substr($line, 13));
        }
    }
}

echo json_encode([
    'version_code' => $verCode,
    'version_name' => $verName,
    'apk_url' => "https://github.com/GHISLAINANDREW/TiK-Market/releases/download/v$verName/TiK-Market_v$verName.apk",
    'release_notes' => "Mise à jour v$verName : Correctif d'affichage vidéo Web DOM (z-index 5, document.body append), Reels & Stories.",
    'force_update' => false
]);
