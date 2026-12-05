<?php
header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');

echo json_encode([
    'version_code' => 23,
    'version_name' => '1.0.23',
    'apk_url' => 'https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk',
    'release_notes' => "Mise à jour v1.0.23 : Publication fluide des produits sans faux message d'erreur, Reels sans rechargement, Statuts style WhatsApp avec anneaux de couleur par vendeur et démarrage direct sans réaffichage de la page de bienvenue !",
    'force_update' => false
]);
