package com.tik_market.ui.components

import androidx.compose.runtime.*
import com.tik_market.api.ApiClient
import com.tik_market.api.fetchUnreadCount
import com.tik_market.api.fetchWallet
import com.tik_market.api.fetchNotifications
import com.tik_market.navigation.AppState
import com.tik_market.navigation.NavScreen
import com.tik_market.utils.NotificationUtils
import com.tik_market.utils.updateUnreadBadge
import kotlinx.coroutines.delay

@Composable
fun PollingManager(appState: AppState) {
    var previousUnreadMessages by remember { mutableStateOf(0) }
    var previousUnreadNotifications by remember { mutableStateOf(0) }
    
    // 1. Real-time WebSocket incoming message listener
    LaunchedEffect(appState.isLoggedIn) {
        if (!appState.isLoggedIn) return@LaunchedEffect
        com.tik_market.api.ChatWebSocketClient.incomingMessages.collect { msg ->
            val myId = ApiClient.getCurrentUserId()
            if (msg.senderId != myId) {
                appState.unreadMessages += 1
                updateUnreadBadge(appState.unreadMessages + appState.unreadNotifications)
                if (appState.currentScreen != NavScreen.Chat || appState.chatVendorId != msg.senderId) {
                    NotificationUtils.showNotification(
                        title = "Nouveau message",
                        message = msg.text.ifBlank { "Vous avez reçu un message" },
                        type = "message",
                        relatedId = msg.senderId
                    )
                }
            }
        }
    }

    // 2. Instant Startup Sync + Periodic Polling Backup
    LaunchedEffect(appState.isLoggedIn) {
        if (!appState.isLoggedIn) return@LaunchedEffect
        
        // Instant sync on app startup (0ms)
        try {
            val initialMsgCount = ApiClient.fetchUnreadCount()
            appState.unreadMessages = initialMsgCount
            previousUnreadMessages = initialMsgCount

            val initialNotifs = ApiClient.fetchNotifications()
            val initialUnreadNotifs = initialNotifs.count { !it.isRead }
            appState.unreadNotifications = initialUnreadNotifs
            previousUnreadNotifications = initialUnreadNotifs

            updateUnreadBadge(initialMsgCount + initialUnreadNotifs)
        } catch (_: Exception) {}

        while (true) {
            try {
                // 1. Poll Messages
                try {
                    val msgCount = ApiClient.fetchUnreadCount()
                    if (msgCount > previousUnreadMessages) {
                        NotificationUtils.showNotification("Nouveau message", "Vous avez reçu un nouveau message", type = "message", relatedId = 0)
                    }
                    previousUnreadMessages = msgCount
                    appState.unreadMessages = msgCount
                } catch (e: Exception) {
                    println("[Polling] Message error: ${e.message}")
                }

                // 2. Poll Wallet/Points (Always do this)
                try {
                    val w = ApiClient.fetchWallet()
                    if (w != null) {
                        appState.currentPoints = w.currentPoints
                        appState.totalPoints = w.totalPoints
                        appState.walletBalance = w.balance
                        appState.walletTier = w.tier
                    }
                } catch (e: Exception) {
                    println("[Polling] Wallet error: ${e.message}")
                }

                // 3. Update Global Badge
                updateUnreadBadge(appState.unreadMessages + appState.unreadNotifications)

                // 4. Poll Notifications
                try {
                    val notifications = ApiClient.fetchNotifications()
                    val unreadNotifs = notifications.count { !it.isRead }
                    if (unreadNotifs > previousUnreadNotifications) {
                        notifications.filter { !it.isRead }.forEach { notif ->
                            NotificationUtils.showNotification(
                                title = notif.title,
                                message = notif.message,
                                type = notif.type.ifBlank { "notification" },
                                relatedId = notif.relatedId ?: 0
                            )
                        }
                    }
                    previousUnreadNotifications = unreadNotifs
                    appState.unreadNotifications = unreadNotifs
                } catch (e: Exception) {
                    println("[Polling] Notif error: ${e.message}")
                }
                
                delay(4000) // Slightly increased to be gentle on server
            } catch (e: Exception) {
                println("[Polling] Global loop error: ${e.message}")
                delay(10000)
            }
        }
    }

    // Force refresh on screen change to important screens
    LaunchedEffect(appState.currentScreen) {
        if (appState.isLoggedIn && (appState.currentScreen == NavScreen.Profile || appState.currentScreen == NavScreen.Loyalty)) {
            try {
                val w = ApiClient.fetchWallet()
                if (w != null) {
                    appState.currentPoints = w.currentPoints
                    appState.totalPoints = w.totalPoints
                    appState.walletBalance = w.balance
                    appState.walletTier = w.tier
                }
            } catch (_: Exception) {}
        }
    }
}
