package com.jihed.comptacore.data;

/** Résultat d'un écouteur Firestore : données, erreur éventuelle, et indicateur « vient du cache local ». */
public final class Resource<T> {
    public final T data;
    public final Exception error;
    public final boolean fromCache;

    private Resource(T data, Exception error, boolean fromCache) {
        this.data = data;
        this.error = error;
        this.fromCache = fromCache;
    }

    public static <T> Resource<T> ok(T data, boolean fromCache) {
        return new Resource<>(data, null, fromCache);
    }

    public static <T> Resource<T> error(Exception e) {
        return new Resource<>(null, e, false);
    }

    public boolean isOk() {
        return error == null;
    }
}
