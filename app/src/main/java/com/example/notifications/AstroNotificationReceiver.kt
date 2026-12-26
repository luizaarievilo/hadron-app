package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AstroNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(AstroNotificationHelper.EXTRA_TITLE) ?: "Hadron · Evento astronômico"
        val body = intent.getStringExtra(AstroNotificationHelper.EXTRA_BODY) ?: "Confira o céu agora."
        val id = intent.getIntExtra(AstroNotificationHelper.EXTRA_NOTIFICATION_ID, 1001)
        AstroNotificationHelper.showNotificationNow(context, title, body, id)
    }
}
