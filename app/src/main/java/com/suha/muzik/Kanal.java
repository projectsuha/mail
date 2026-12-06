package com.suha.muzik;

import android.annotation.TargetApi;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

/**
 * Bildirim kanalı — yalnızca API 26+ (Oreo).
 * NotificationChannel referansı ayrı sınıfta: KitKat'ta bu sınıf hiç yüklenmez,
 * böylece Dalvik "Could not find class NotificationChannel" uyarısı çıkmaz.
 */
@TargetApi(Build.VERSION_CODES.O)
final class Kanal {
    private Kanal() {}

    static void kur(Context c, String id) {
        NotificationChannel ch = new NotificationChannel(id, "Oynatma", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.createNotificationChannel(ch);
    }
}
