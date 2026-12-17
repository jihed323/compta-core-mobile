package com.jihed.comptacore.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.model.Invitation;
import com.jihed.comptacore.security.Role;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Espaces de travail : mes entreprises, création d'une entreprise, invitations reçues. */
public class WorkspaceRepository {

    public static class Workspace {
        public String companyId;
        public String companyName;
        public String role;
        public String status;
    }

    /** Toutes mes appartenances, quelle que soit l'entreprise (requête collectionGroup sur « members »). */
    public Task<List<Workspace>> myWorkspaces(String uid) {
        return Paths.db().collectionGroup(Constants.MEMBERS).whereEqualTo("userId", uid).get()
                .continueWith(task -> {
                    QuerySnapshot snap = task.getResult();
                    List<Workspace> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        DocumentReference company = d.getReference().getParent().getParent();
                        if (company == null) continue;
                        Workspace w = new Workspace();
                        w.companyId = company.getId();
                        w.companyName = d.getString("companyName");
                        w.role = d.getString("role");
                        w.status = d.getString("status");
                        out.add(w);
                    }
                    return out;
                });
    }

    /** Invitations en attente et non expirées adressées à cet email (requête collectionGroup sur « invitations »). */
    public Task<List<Invitation>> pendingInvitations(String emailLower) {
        return Paths.db().collectionGroup(Constants.INVITATIONS).whereEqualTo("email", emailLower).get()
                .continueWith(task -> {
                    QuerySnapshot snap = task.getResult();
                    List<Invitation> out = new ArrayList<>();
                    Date now = new Date();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Invitation inv = d.toObject(Invitation.class);
                        if (inv == null) continue;
                        if (!Constants.INVITE_PENDING.equals(inv.status)) continue;
                        if (inv.expiresAt == null || inv.expiresAt.toDate().before(now)) continue;
                        out.add(inv);
                    }
                    return out;
                });
    }

    /**
     * Crée l'entreprise : le créateur en devient le gérant (rôle « owner »), comme dans QuickBooks / Zoho.
     * Étape 1 (atomique) : entreprise + document d'appartenance du gérant.
     * Étape 2 : catégories par défaut, totaux initialisés, entrée d'audit. Un échec de l'étape 2 n'empêche pas
     * l'utilisation (les catégories peuvent être recréées depuis l'écran Catégories).
     */
    public Task<String> createCompany(String name, String address, String currency, long openingMinor,
                                      String uid, String userName, String email) {
        final DocumentReference cref = Paths.db().collection(Constants.COMPANIES).document();
        final String cid = cref.getId();

        Map<String, Object> company = new HashMap<>();
        company.put("name", name);
        company.put("address", address);
        company.put("phone", null);
        company.put("taxId", null);
        company.put("currency", currency);
        company.put("ownerUid", uid);
        company.put("openingBalanceMinor", openingMinor);
        company.put("createdAt", FieldValue.serverTimestamp());

        Map<String, Object> member = new HashMap<>();
        member.put("userId", uid);
        member.put("name", userName);
        member.put("email", email);
        member.put("role", Role.OWNER.key);
        member.put("status", Constants.STATUS_ACTIVE);
        member.put("invitedBy", null);
        member.put("companyName", name);
        member.put("joinedAt", FieldValue.serverTimestamp());

        WriteBatch step1 = Paths.db().batch();
        step1.set(cref, company);
        step1.set(Paths.member(cid, uid), member);

        return step1.commit().onSuccessTask(v -> {
            WriteBatch step2 = Paths.db().batch();
            for (Map.Entry<String, String[]> e : CategoryRepository.defaults().entrySet()) {
                Map<String, Object> c = new HashMap<>();
                c.put("name", e.getValue()[0]);
                c.put("type", e.getValue()[1]);
                step2.set(Paths.col(cid, Constants.CATEGORIES).document(e.getKey()), c);
            }
            Map<String, Object> stats = new HashMap<>();
            stats.put("incomeMinor", 0L);
            stats.put("expenseMinor", 0L);
            stats.put("updatedAt", FieldValue.serverTimestamp());
            step2.set(Paths.stats(cid), stats, SetOptions.merge());
            Map<String, Object> audit = new HashMap<>();
            audit.put("actorUid", uid);
            audit.put("actorName", userName);
            audit.put("action", Constants.A_CREATE);
            audit.put("entity", Constants.E_COMPANY);
            audit.put("entityId", cid);
            audit.put("summary", "Création de l'entreprise « " + name + " »");
            audit.put("at", FieldValue.serverTimestamp());
            step2.set(Paths.col(cid, Constants.AUDIT).document(), audit);
            return step2.commit().continueWith(t -> cid);
        });
    }

    /** Accepte une invitation : devient membre avec le rôle prévu et clôt l'invitation (batch atomique). */
    public Task<Void> acceptInvitation(Invitation inv, String uid, String userName, String email) {
        Map<String, Object> member = new HashMap<>();
        member.put("userId", uid);
        member.put("name", userName);
        member.put("email", email);
        member.put("role", inv.role);
        member.put("status", Constants.STATUS_ACTIVE);
        member.put("invitedBy", inv.invitedBy);
        member.put("companyName", inv.companyName);
        member.put("joinedAt", FieldValue.serverTimestamp());

        Map<String, Object> invUpdate = new HashMap<>();
        invUpdate.put("status", Constants.INVITE_ACCEPTED);
        invUpdate.put("acceptedAt", FieldValue.serverTimestamp());

        WriteBatch b = Paths.db().batch();
        b.set(Paths.member(inv.companyId, uid), member);
        b.update(Paths.col(inv.companyId, Constants.INVITATIONS).document(inv.id), invUpdate);
        return b.commit().continueWith(t -> {
            // Entrée d'audit en meilleure effort : possible seulement maintenant que le membre existe.
            Map<String, Object> audit = new HashMap<>();
            audit.put("actorUid", uid);
            audit.put("actorName", userName);
            audit.put("action", Constants.A_INVITE);
            audit.put("entity", Constants.E_MEMBER);
            audit.put("entityId", uid);
            audit.put("summary", userName + " a rejoint l'entreprise (" + inv.role + ")");
            audit.put("at", FieldValue.serverTimestamp());
            Paths.col(inv.companyId, Constants.AUDIT).document().set(audit);
            return null;
        });
    }

    /** Date d'expiration d'une nouvelle invitation. */
    public static Timestamp inviteExpiry() {
        return new Timestamp(new Date(System.currentTimeMillis()
                + Constants.INVITATION_VALID_DAYS * 24L * 3600L * 1000L));
    }
}
