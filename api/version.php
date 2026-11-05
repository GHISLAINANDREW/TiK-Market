<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 27,
    'version_name' => '1.0.27',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.27 : Correction de la duplication de produit (1 seul POST), séparation stricte des stories par vendeur, palette de couleurs statuts WhatsApp & double-tap to Like sur les Reels !",
    'force_update' => false
]);
