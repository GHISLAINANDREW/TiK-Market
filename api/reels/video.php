<?php
/**
 * Range-aware, allowlisted Cloudinary video proxy.
 * Only public video resources hosted on res.cloudinary.com are accepted.
 */
require_once __DIR__ . '/../config/database.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    json(405, ['error' => 'Méthode non autorisée']);
}

$url = trim((string)($_GET['url'] ?? ''));
$parts = parse_url($url);
$path = $parts['path'] ?? '';
if (
    !$parts || ($parts['scheme'] ?? '') !== 'https' ||
    strtolower($parts['host'] ?? '') !== 'res.cloudinary.com' ||
    !preg_match('~^/[^/]+/video/upload/~', $path) ||
    isset($parts['user']) || isset($parts['pass'])
) {
    json(400, ['error' => 'URL vidéo Cloudinary invalide']);
}
if (!function_exists('curl_init')) {
    json(503, ['error' => 'Le proxy vidéo nécessite cURL sur le serveur']);
}

$range = $_SERVER['HTTP_RANGE'] ?? '';
if ($range !== '' && !preg_match('/^bytes=\d*-\d*(,\d*-\d*)*$/', $range)) {
    json(416, ['error' => 'Plage vidéo invalide']);
}

$responseCode = 502;
$responseHeaders = [];
$responseStarted = false;
$errorBody = '';
$ch = curl_init($url);
curl_setopt_array($ch, [
    CURLOPT_FOLLOWLOCATION => false,
    CURLOPT_CONNECTTIMEOUT => 12,
    CURLOPT_TIMEOUT => 0,
    CURLOPT_SSL_VERIFYPEER => true,
    CURLOPT_SSL_VERIFYHOST => 2,
    CURLOPT_USERAGENT => 'TiK-Market-Video-Proxy/1.0',
    CURLOPT_HTTPHEADER => $range !== '' ? ['Range: ' . $range] : [],
    CURLOPT_HEADERFUNCTION => function ($curl, string $line) use (&$responseCode, &$responseHeaders): int {
        $length = strlen($line);
        if (preg_match('~^HTTP/\S+\s+(\d{3})~i', $line, $m)) {
            $responseCode = (int)$m[1];
            $responseHeaders = [];
        } elseif (str_contains($line, ':')) {
            [$name, $value] = explode(':', $line, 2);
            $responseHeaders[strtolower(trim($name))] = trim($value);
        }
        return $length;
    },
    CURLOPT_WRITEFUNCTION => function ($curl, string $data) use (&$responseCode, &$responseHeaders, &$responseStarted, &$errorBody): int {
        if ($responseCode < 200 || $responseCode >= 300) {
            if (strlen($errorBody) < 2048) $errorBody .= substr($data, 0, 2048 - strlen($errorBody));
            return strlen($data);
        }
        if (!$responseStarted) {
            while (ob_get_level() > 0) ob_end_clean();
            http_response_code($responseCode);
            header('Content-Type: ' . ($responseHeaders['content-type'] ?? 'video/mp4'));
            foreach (['content-length', 'content-range', 'accept-ranges', 'last-modified', 'etag'] as $headerName) {
                if (isset($responseHeaders[$headerName])) {
                    header(implode('-', array_map('ucfirst', explode('-', $headerName))) . ': ' . $responseHeaders[$headerName]);
                }
            }
            header('Cache-Control: public, max-age=3600');
            $responseStarted = true;
        }
        echo $data;
        flush();
        return strlen($data);
    },
]);
$ok = curl_exec($ch);
$curlError = curl_error($ch);
curl_close($ch);

if (!$responseStarted) {
    if ($ok === false) {
        error_log('[TiK-Market] Video proxy cURL error: ' . $curlError);
        json(502, ['error' => 'Impossible de récupérer la vidéo distante']);
    }
    if ($responseCode < 200 || $responseCode >= 300) {
        json(502, ['error' => 'Le fournisseur vidéo a refusé la requête', 'upstream_status' => $responseCode]);
    }
    json(502, ['error' => 'La réponse vidéo était vide']);
}
