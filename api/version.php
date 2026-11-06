<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

$verCode = 33;
$verName = '1.0.33';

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
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v$verName : Correction complète de la lecture vidéo et vocale Web, sélection de musique téléphone/catégories et auto-update.",
    'force_update' => false
]);
