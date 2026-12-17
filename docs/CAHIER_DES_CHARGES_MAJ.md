# Compta-Core Mobile — Cahier des charges (version mise à jour)

Module Développement mobile · Enseignante : Khaoula Kacem · Projet individuel · 2026/2027
Auteur : Mohamed Jihed Khaled

Cette version précise le cahier initial (fonctions F1–F7, extensions E1–E4) pour un usage professionnel, inspiré de
QuickBooks, Zoho Books, Xero et Odoo : plusieurs entreprises, des rôles, un journal d'audit, des montants exacts.

## 1. Fonctions
- **F1 Authentification** : e-mail/mot de passe, vérification d'e-mail, réinitialisation du mot de passe, déconnexion
  (vide le cache local).
- **F2 Transactions** : recettes/dépenses, catégorie, contact, description, date ; modification et suppression selon le rôle.
- **F3 Factures** : numérotation automatique (FAC-AAAA-0001), échéance, statuts En attente / Payée / Annulée / En retard
  (calculé). Le paiement crée l'opération de trésorerie liée.
- **F4 Contacts** : clients et fournisseurs ; suppression refusée si une facture y est liée.
- **F5 Tableau de bord** : solde, recettes/dépenses, graphique mensuel (barres) et répartition par catégorie (secteurs).
- **F6 Synchronisation temps réel** : écouteurs Firestore ; mode hors ligne (E4) activé par le cache local.
- **F7 Recherche et filtres** : par période, type, catégorie, texte ; export CSV (E2 partiel).
- **Nouveaux** : multi-entreprises, équipe et invitations, rôles, journal d'audit, catégories personnalisables.

## 2. Rôles
Gérant (propriétaire unique, transférable) · Administrateur · Employé (modifie uniquement ses saisies) · Comptable
(lecture seule + export + audit). Matrice détaillée : voir README, section 3.

## 3. Modèle de données Firestore
```
users/{uid}                     name, email, createdAt
companies/{cid}                 name, address, phone, taxId, currency, ownerUid, openingBalanceMinor, createdAt
  members/{uid}                 userId, name, email, role, status, invitedBy, companyName, joinedAt
  invitations/{email}           email, role, status, companyId, companyName, invitedBy, invitedByName,
                                createdAt, expiresAt, acceptedAt
  contacts/{id}                 name, type, phone, email, address, taxId, notes, createdBy, createdAt
  categories/{id}               name, type
  transactions/{id}             type, amountMinor, date, categoryId/Name, description, contactId/Name, invoiceId,
                                createdBy/Name, createdAt, updatedAt
  invoices/{id}                 number, contactId/Name/Type, amountMinor, issueDate, dueDate, paidAt, status, notes,
                                createdBy/Name, createdAt, updatedAt
  counters/invoice              next
  stats/summary                 incomeMinor, expenseMinor, updatedAt
  auditLogs/{id}                actorUid, actorName, action, entity, entityId, summary, at   (immuable)
```
Montants : entiers en unités mineures (`long`), toujours positifs ; le type (recette/dépense) donne le signe.

## 4. Sécurité
Règles Firestore par rôle (`firestore.rules`), e-mail vérifié exigé pour créer/rejoindre une entreprise, journal d'audit
non modifiable, accès coupé immédiatement si le membre est suspendu ou retiré.

## 5. Extensions
- E1 Scan ML Kit : préparé (dépendance commentée), non réalisé.
- E2 Export : CSV réalisé (séparateur `;`, BOM UTF-8, protection contre l'injection de formules) ; PDF non réalisé.
- E3 Notifications : non réalisé (nécessiterait Cloud Functions / plan Blaze).
- E4 Hors ligne : réalisé (cache Firestore, écritures différées).

## 6. Contraintes
Plan Firebase gratuit (Spark) : pas de Cloud Functions ; Cloud Storage désactivé par défaut (plan Blaze requis).
