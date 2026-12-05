<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 24,
    'version_name' => '1.0.24',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.24 : Défilement fluide des Reels sur le Web, cartes de statuts rectangulaires par vendeur, ajout de produit sans fausse alerte et correction définitive de la popup de mise à jour !",
    'force_update' => false
]);
