package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/**
 * companies/{companyId}/members/{uid} : le document d'appartenance (source de vérité des rôles).
 * Une requête collectionGroup("members").whereEqualTo("userId", uid) donne « mes entreprises ».
 */
public class Member {
    /** Id du document = uid Firebase (rempli à la lecture, jamais écrit). */
    @DocumentId public String uid;
    /** Copie de l'uid stockée dans le document, nécessaire à la requête collectionGroup. */
    public String userId;
    public String name;
    public String email;
    /** Clé de {@link com.jihed.comptacore.security.Role}. */
    public String role;
    /** ACTIVE ou DISABLED. */
    public String status;
    public String invitedBy;
    /** Nom de l'entreprise au moment de l'adhésion (affichage de la liste des espaces de travail). */
    public String companyName;
    public Timestamp joinedAt;

    public Member() {}
}
