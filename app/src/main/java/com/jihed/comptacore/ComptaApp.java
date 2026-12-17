package com.jihed.comptacore;

import android.app.Application;

import com.jihed.comptacore.core.Session;

public class ComptaApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Session.get().init(this);
        // Le cache hors ligne de Firestore est activé par défaut sur Android (extension E4 : mode hors ligne).
    }
}
