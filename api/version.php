<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 28,
    'version_name' => '1.0.28',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.28 : Résolution définitive de l'erreur 500 lors de la création de produit, correction de la préservation des couleurs de statuts texte et déploiement Web Vercel.",
    'force_update' => false
]);
