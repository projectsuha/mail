package com.suha.muzik;

import android.app.Application;

/** Uygulama açılışında çökme yakalayıcıyı kurar. */
public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        CrashLog.kur(this);
    }
}
