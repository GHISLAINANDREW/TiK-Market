package com.tik_market.utils

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.tik_market.AndroidChatContext
import java.io.File

private val startupParams = mutableMapOf<String, String?>()

actual fun getStartupParameter(key: String): String? {
    if (startupParams.containsKey(key)) return startupParams[key]
    val activity = AndroidChatContext.currentActivity ?: return null
    val intent = activity.intent ?: return null
    
    // Check URL data (Deep Link)
    val data = intent.data?.getQueryParameter(key)
    if (data != null) return data
    
    // Check Extras (Notifications)
    val extra = intent.getStringExtra(key)
    if (extra != null) return extra
    
    val intExtra = intent.getIntExtra(key, -1)
    if (intExtra != -1) return intExtra.toString()
    
    return null
}

actual fun setStartupParameter(key: String, value: String?) {
    startupParams[key] = value
}

actual fun copyToClipboard(text: String) {
    val activity = AndroidChatContext.currentActivity ?: return
    val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("TiK-Market", text)
    clipboard.setPrimaryClip(clip)
}

actual fun updateUnreadBadge(count: Int) {
    // No-op on Android; APK handles badge via native notifications
}

actual fun setupTabFocusRefresh(callback: () -> Unit) {
    // No-op on Android
}

actual fun observeConnectivity(onChange: (Boolean) -> Unit): () -> Unit {
    val activity = AndroidChatContext.currentActivity ?: return {}
    val connectivityManager: ConnectivityManager? = try {
        activity.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    } catch (_: Exception) { null }
    if (connectivityManager == null) { onChange(true); return {} }

    // Run initial check safely
    try {
        val activeNetwork = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
        val initiallyOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        onChange(initiallyOnline)
    } catch (_: Exception) {
        onChange(true) // Assume online if check fails
    }

    // Register callback for future changes
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            onChange(true)
        }

        override fun onLost(network: Network) {
            try {
                val currentNetwork = connectivityManager.activeNetwork
                val currentCaps = connectivityManager.getNetworkCapabilities(currentNetwork)
                if (currentCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true) {
                    onChange(false)
                }
            } catch (_: Exception) {
                onChange(false)
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            onChange(online)
        }
    }

    try {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, callback)
    } catch (_: Exception) {
        return {} // Callback registration failed
    }

    return {
        try { connectivityManager.unregisterNetworkCallback(callback) } catch (_: Exception) {}
    }
}

actual fun downloadFile(url: String, filename: String) {
    val context = AndroidChatContext.currentActivity ?: return
    try {
        val targetUrl = if (url.startsWith("http")) url else "https://tik-market.onrender.com/" + url.trimStart('/')
        val isApk = filename.endsWith(".apk", ignoreCase = true) || targetUrl.endsWith(".apk", ignoreCase = true)

        if (isApk) {
            Toast.makeText(context, "⏳ Téléchargement de la mise à jour en cours...", Toast.LENGTH_LONG).show()

            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(targetUrl))
                .setTitle("TiK-Market Mise à jour")
                .setDescription("Téléchargement de $filename...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            val downloadId = downloadManager.enqueue(request)

            val onComplete = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) {
                    val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
                    if (id == downloadId) {
                        try {
                            context.unregisterReceiver(this)
                        } catch (_: Exception) {}

                        Toast.makeText(context, "✅ Téléchargement terminé ! Installation...", Toast.LENGTH_LONG).show()
                        installApk(context, filename, downloadId)
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(
                    onComplete,
                    IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    Context.RECEIVER_EXPORTED
                )
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(
                    onComplete,
                    IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
                )
            }
        } else {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    } catch (e: Exception) {
        e.printStackTrace()
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }
}

private fun installApk(context: Context, filename: String, downloadId: Long = -1L) {
    try {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        var apkUri: Uri? = if (downloadId > 0) {
            try { downloadManager.getUriForDownloadedFile(downloadId) } catch (_: Exception) { null }
        } else null

        if (apkUri == null) {
            val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), filename)
            val altFile = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), filename)
            val targetFile = when {
                file.exists() -> file
                altFile.exists() -> altFile
                else -> null
            }

            if (targetFile == null) {
                Toast.makeText(context, "❌ Fichier APK introuvable dans Téléchargements.", Toast.LENGTH_SHORT).show()
                return
            }

            apkUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
            } else {
                Uri.fromFile(targetFile)
            }
        }

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(installIntent)
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "❌ Impossible de lancer l'installation : ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

actual fun installPwa() {
    // No-op on Android
}

actual fun getAppVersionCode(): Int {
    val activity = AndroidChatContext.currentActivity ?: return 21
    return try {
        val pInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pInfo.versionCode
        }
    } catch (_: Exception) { 21 }
}

actual fun isWebPlatform(): Boolean = false
