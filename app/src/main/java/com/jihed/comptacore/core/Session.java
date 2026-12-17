package com.jihed.comptacore.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.jihed.comptacore.R;
import com.jihed.comptacore.data.Paths;
import com.jihed.comptacore.model.Company;
import com.jihed.comptacore.model.Member;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.security.Role;

/**
 * Contexte de travail courant : utilisateur, entreprise ouverte et rôle.
 * Le rôle est lu en direct dans companies/{id}/members/{uid} : si un administrateur change le rôle
 * ou suspend l'accès, l'application réagit immédiatement (même source de vérité que les règles de sécurité).
 */
public final class Session {
    private static final Session INSTANCE = new Session();

    public static Session get() {
        return INSTANCE;
    }

    public interface OpenCallback {
        void onReady();

        void onError(@StringRes int message);
    }

    private SharedPreferences prefs;

    private String companyId;
    private Company company;
    private Member member;
    private Role role = Role.ACCOUNTANT;
    private boolean memberLoaded;
    private boolean companyLoaded;
    private boolean ready;
    private ListenerRegistration regMember;
    private ListenerRegistration regCompany;
    private OpenCallback pending;

    private final MutableLiveData<Boolean> accessLost = new MutableLiveData<>(false);
    private final MutableLiveData<Company> companyLive = new MutableLiveData<>();
    private final MutableLiveData<Member> memberLive = new MutableLiveData<>();

    private Session() {}

    public void init(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("compta_core", Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- ouverture / fermeture

    public void open(String id, OpenCallback callback) {
        close();
        companyId = id;
        pending = callback;
        accessLost.setValue(false);
        String uid = uid();
        if (uid == null) {
            fail(R.string.err_not_signed_in);
            return;
        }

        regMember = Paths.member(id, uid).addSnapshotListener((snap, e) -> {
            if (e != null) {
                lost();
                return;
            }
            if (snap == null) return;
            if (!snap.exists()) {
                // Document absent du cache local : on attend la réponse du serveur avant de conclure.
                if (snap.getMetadata().isFromCache()) return;
                lost();
                return;
            }
            Member m = snap.toObject(Member.class);
            if (m == null || !Constants.STATUS_ACTIVE.equals(m.status)) {
                lost();
                return;
            }
            member = m;
            role = Role.fromKey(m.role);
            memberLoaded = true;
            memberLive.setValue(m);
            checkReady();
        });

        regCompany = Paths.company(id).addSnapshotListener((snap, e) -> {
            if (e != null) {
                // permission-denied : accès retiré ou suspendu
                lost();
                return;
            }
            if (snap == null) return;
            if (!snap.exists()) {
                if (snap.getMetadata().isFromCache()) return;
                lost();
                return;
            }
            Company c = snap.toObject(Company.class);
            if (c == null) return;
            company = c;
            companyLoaded = true;
            companyLive.setValue(c);
            checkReady();
        });
    }

    private void checkReady() {
        if (memberLoaded && companyLoaded && !ready) {
            ready = true;
            if (prefs != null && uid() != null) {
                prefs.edit().putString("last_company_" + uid(), companyId).apply();
            }
            OpenCallback cb = pending;
            pending = null;
            if (cb != null) cb.onReady();
        }
    }

    private void fail(@StringRes int message) {
        OpenCallback cb = pending;
        pending = null;
        removeListeners();
        ready = false;
        if (cb != null) cb.onError(message);
    }

    private void lost() {
        boolean wasReady = ready;
        OpenCallback cb = pending;
        pending = null;
        removeListeners();
        ready = false;
        memberLoaded = false;
        companyLoaded = false;
        if (cb != null) {
            cb.onError(R.string.err_no_access);
        } else if (wasReady) {
            accessLost.setValue(true);
        }
    }

    private void removeListeners() {
        if (regMember != null) {
            regMember.remove();
            regMember = null;
        }
        if (regCompany != null) {
            regCompany.remove();
            regCompany = null;
        }
    }

    /** Ferme l'entreprise courante (changement d'entreprise ou déconnexion). */
    public void close() {
        removeListeners();
        pending = null;
        ready = false;
        memberLoaded = false;
        companyLoaded = false;
        companyId = null;
        company = null;
        member = null;
        role = Role.ACCOUNTANT;
    }

    public void forgetLastCompany() {
        if (prefs != null && uid() != null) {
            prefs.edit().remove("last_company_" + uid()).apply();
        }
    }

    public String lastCompanyId() {
        if (prefs == null || uid() == null) return null;
        return prefs.getString("last_company_" + uid(), null);
    }

    // ---------------------------------------------------------------- accès

    public boolean isReady() {
        return ready && companyId != null;
    }

    public String companyId() {
        return companyId;
    }

    public Company company() {
        return company;
    }

    public Member member() {
        return member;
    }

    public Role role() {
        return role;
    }

    public boolean can(Permission p) {
        return ready && role.can(p);
    }

    public String currency() {
        return company != null && company.currency != null ? company.currency : Constants.DEFAULT_CURRENCY;
    }

    public String uid() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        return u == null ? null : u.getUid();
    }

    public String userName() {
        if (member != null && member.name != null && !member.name.trim().isEmpty()) return member.name;
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return "";
        if (u.getDisplayName() != null && !u.getDisplayName().trim().isEmpty()) return u.getDisplayName();
        return u.getEmail() == null ? "" : u.getEmail();
    }

    public String userEmail() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        return u == null || u.getEmail() == null ? "" : u.getEmail();
    }

    public LiveData<Boolean> accessLost() {
        return accessLost;
    }

    public LiveData<Company> companyLive() {
        return companyLive;
    }

    public LiveData<Member> memberLive() {
        return memberLive;
    }
}
