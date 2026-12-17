package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.Invitation;
import com.jihed.comptacore.model.Member;
import com.jihed.comptacore.security.Role;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Équipe : membres, rôles, invitations, transfert de propriété. */
public class MemberRepository {

    private String cid() {
        return Session.get().companyId();
    }

    public LiveData<Resource<List<Member>>> liveMembers() {
        return FirestoreLive.query(Paths.col(cid(), Constants.MEMBERS), Member.class);
    }

    public LiveData<Resource<List<Invitation>>> liveInvitations() {
        Query q = Paths.col(cid(), Constants.INVITATIONS).orderBy("createdAt", Query.Direction.DESCENDING);
        return FirestoreLive.query(q, Invitation.class);
    }

    /** Invite une personne par email. Elle verra l'invitation à sa connexion (après vérification de son email). */
    public Task<Void> invite(String email, Role role) {
        Session s = Session.get();
        String cid = cid();
        String id = email.trim().toLowerCase(Locale.ROOT);
        Map<String, Object> m = new HashMap<>();
        m.put("email", id);
        m.put("role", role.key);
        m.put("status", Constants.INVITE_PENDING);
        m.put("companyId", cid);
        m.put("companyName", s.company() == null ? "" : s.company().name);
        m.put("invitedBy", s.uid());
        m.put("invitedByName", s.userName());
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("expiresAt", WorkspaceRepository.inviteExpiry());
        WriteBatch b = Paths.db().batch();
        b.set(Paths.col(cid, Constants.INVITATIONS).document(id), m);
        AuditWriter.log(b, cid, Constants.A_INVITE, Constants.E_MEMBER, id, "Invitation envoyée à " + id + " (" + role.key + ")");
        return b.commit();
    }

    public Task<Void> revoke(Invitation inv) {
        String cid = cid();
        Map<String, Object> m = new HashMap<>();
        m.put("status", Constants.INVITE_REVOKED);
        WriteBatch b = Paths.db().batch();
        b.update(Paths.col(cid, Constants.INVITATIONS).document(inv.id), m);
        AuditWriter.log(b, cid, Constants.A_REVOKE, Constants.E_MEMBER, inv.id, "Invitation révoquée : " + inv.email);
        return b.commit();
    }

    public Task<Void> setRole(Member target, Role role) {
        String cid = cid();
        Map<String, Object> m = new HashMap<>();
        m.put("role", role.key);
        WriteBatch b = Paths.db().batch();
        b.update(Paths.member(cid, target.uid), m);
        AuditWriter.log(b, cid, Constants.A_ROLE, Constants.E_MEMBER, target.uid,
                target.name + " : " + target.role + " → " + role.key);
        return b.commit();
    }

    /** Suspend ou réactive un membre sans rien supprimer (ses saisies et son historique restent). */
    public Task<Void> setStatus(Member target, String status) {
        String cid = cid();
        Map<String, Object> m = new HashMap<>();
        m.put("status", status);
        WriteBatch b = Paths.db().batch();
        b.update(Paths.member(cid, target.uid), m);
        AuditWriter.log(b, cid, Constants.A_STATUS, Constants.E_MEMBER, target.uid,
                target.name + " : " + (Constants.STATUS_ACTIVE.equals(status) ? "accès réactivé" : "accès suspendu"));
        return b.commit();
    }

    /** Retire un membre ; son éventuelle invitation passée est supprimée pour permettre de le réinviter. */
    public Task<Void> remove(Member target) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.delete(Paths.member(cid, target.uid));
        if (target.email != null) {
            b.delete(Paths.col(cid, Constants.INVITATIONS).document(target.email.toLowerCase(Locale.ROOT)));
        }
        AuditWriter.log(b, cid, Constants.A_REMOVE, Constants.E_MEMBER, target.uid, target.name + " retiré de l'entreprise");
        return b.commit();
    }

    /** Quitter l'entreprise (impossible pour le gérant : il doit d'abord transférer la propriété). */
    public Task<Void> leave() {
        Session s = Session.get();
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        AuditWriter.log(b, cid, Constants.A_REMOVE, Constants.E_MEMBER, s.uid(), s.userName() + " a quitté l'entreprise");
        b.delete(Paths.member(cid, s.uid()));
        return b.commit();
    }

    /** Transfert de propriété : un seul gérant à la fois. Le gérant actuel devient administrateur. */
    public Task<Void> transferOwnership(Member target) {
        Session s = Session.get();
        String cid = cid();
        Map<String, Object> company = new HashMap<>();
        company.put("ownerUid", target.uid);
        Map<String, Object> toOwner = new HashMap<>();
        toOwner.put("role", Role.OWNER.key);
        Map<String, Object> toAdmin = new HashMap<>();
        toAdmin.put("role", Role.ADMIN.key);
        WriteBatch b = Paths.db().batch();
        b.update(Paths.company(cid), company);
        b.update(Paths.member(cid, target.uid), toOwner);
        b.update(Paths.member(cid, s.uid()), toAdmin);
        AuditWriter.log(b, cid, Constants.A_TRANSFER, Constants.E_COMPANY, cid,
                "Propriété transférée à " + target.name);
        return b.commit();
    }

    /** Mise à jour des informations de l'entreprise (nom, adresse, téléphone, matricule fiscal, solde d'ouverture). */
    public Task<Void> updateCompany(String name, String address, String phone, String taxId, long openingMinor) {
        String cid = cid();
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("address", address);
        m.put("phone", phone);
        m.put("taxId", taxId);
        m.put("openingBalanceMinor", openingMinor);
        WriteBatch b = Paths.db().batch();
        b.update(Paths.company(cid), m);
        AuditWriter.log(b, cid, Constants.A_UPDATE, Constants.E_COMPANY, cid, "Informations de l'entreprise modifiées");
        return b.commit();
    }
}
