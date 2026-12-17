package com.jihed.comptacore.util;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/** État du réseau : sert à ne pas bloquer l'interface en attente d'un accusé serveur quand on est hors ligne. */
public final class Net {
    private Net() {}

    public static boolean isOnline(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return true;
        Network n = cm.getActiveNetwork();
        if (n == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(n);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    public static LiveData<Boolean> live(Context context) {
        return new NetLiveData(context.getApplicationContext());
    }

    private static final class NetLiveData extends LiveData<Boolean> {
        private final Context context;
        private ConnectivityManager cm;
        private final ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                postValue(true);
            }

            @Override
            public void onLost(@NonNull Network network) {
                postValue(isOnline(context));
            }
        };

        NetLiveData(Context context) {
            this.context = context;
        }

        @Override
        protected void onActive() {
            cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            setValue(isOnline(context));
            if (cm != null) cm.registerDefaultNetworkCallback(callback);
        }

        @Override
        protected void onInactive() {
            if (cm != null) {
                try {
                    cm.unregisterNetworkCallback(callback);
                } catch (IllegalArgumentException ignored) {
                    // callback non enregistré
                }
            }
        }
    }
}
