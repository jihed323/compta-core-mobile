# Compta-Core Mobile

Application Android (Java + XML) de gestion financière pour PME : multi-entreprises, rôles, transactions,
factures, contacts, tableau de bord, synchronisation temps réel, mode hors ligne, journal d'audit.
Backend : Firebase (Authentication, Cloud Firestore). Graphiques : MPAndroidChart.

> **État honnête du projet** : le code a été écrit et vérifié statiquement (XML valide, Java analysé, toutes les
> ressources et tous les `binding.xxx` recoupés avec les layouts), mais **il n'a jamais été compilé** : l'environnement
> de génération n'avait pas accès aux dépôts Maven/Google. Attendez-vous éventuellement à quelques corrections de
> version ou de syntaxe à la première synchronisation Gradle (voir « Si la synchronisation échoue »).

## 1. Mise en route (≈ 15 min)

### Firebase
1. <https://console.firebase.google.com> → **Ajouter un projet** (plan gratuit Spark suffisant).
2. **Ajouter une application Android** : nom de package exact `com.jihed.comptacore`. Téléchargez `google-services.json`
   et placez-le dans le dossier **`app/`** (à côté de `app/build.gradle.kts`).
3. **Authentication → Méthode de connexion** : activer **E-mail/Mot de passe**.
4. **Firestore Database → Créer une base** (mode production, région proche, ex. `eur3`).
5. Déployer les règles et index (Node.js requis) :
   ```
   npm install -g firebase-tools
   firebase login
   firebase use --add          # choisir votre projet
   firebase deploy --only firestore
   ```
   Les index (`firestore.indexes.json`) sont **obligatoires** : sans eux, « mes entreprises » et « mes invitations »
   échouent. Leur construction prend 1 à 2 minutes. Sans CLI : collez `firestore.rules` dans la console
   (Firestore → Règles) et créez les index à la main (voir message d'erreur dans Logcat : il contient un lien direct).
6. **Cloud Storage** : exige désormais le plan Blaze. Le projet fonctionne sans (`Constants.STORAGE_ENABLED = false`,
   l'option « image de facture » est masquée). Pour l'activer plus tard : passer en Blaze, créer le bucket,
   `firebase deploy --only storage`, puis mettre la constante à `true`.

### Android Studio
1. **File → Open** → dossier `ComptaCore` (le dossier qui contient `settings.gradle.kts`), attendre la synchronisation.
2. JDK 17+ (le JBR fourni convient). Dépôts : Google, Maven Central et **JitPack** (MPAndroidChart) déjà déclarés.
3. Lancer sur émulateur ou téléphone (Android 8.0 / API 26 minimum).

### Si la synchronisation échoue
- Message « Gradle/AGP version » : accepter l'**Upgrade Assistant** d'Android Studio, ou aligner la version d'AGP
  (`build.gradle.kts` racine) et celle de Gradle (`gradle/wrapper/gradle-wrapper.properties`) sur celles proposées.
- Dépendance introuvable : ajuster le numéro de version dans `app/build.gradle.kts`.
- `google-services.json` manquant : étape 2 ci-dessus.

## 2. Premier test
1. Créer un compte → un e-mail de vérification est envoyé → cliquer le lien → « J'ai vérifié mon e-mail ».
2. **Créer une entreprise** (vous en êtes le gérant) : devise, solde d'ouverture, catégories par défaut créées.
3. Ajouter une recette, une dépense, un contact, une facture ; payer la facture (une opération liée est créée).
4. Onglet **Plus → Équipe** : inviter un deuxième compte (e-mail vérifié) avec un rôle ; il verra l'invitation à sa connexion.

## 3. Architecture
- **Multi-entreprise** : tout est sous `companies/{cid}/…` (members, invitations, contacts, categories, transactions,
  invoices, counters, stats, auditLogs). Un utilisateur peut appartenir à plusieurs entreprises avec un rôle par entreprise.
- **Rôles** (stockés dans `members/{uid}`, appliqués par les règles Firestore, pas seulement par l'interface) :

| Capacité | Gérant | Admin | Employé | Comptable |
|---|:-:|:-:|:-:|:-:|
| Voir tableau de bord, opérations, factures, contacts | ✔ | ✔ | ✔ | ✔ |
| Créer opérations / factures / contacts | ✔ | ✔ | ✔ | – |
| Modifier opérations / factures | toutes | toutes | les siennes | – |
| Supprimer opérations, contacts, catégories | ✔ | ✔ | – | – |
| Annuler un paiement | ✔ | ✔ | – | – |
| Catégories, paramètres entreprise, recalcul | ✔ | ✔ | – | – |
| Inviter / gérer l'équipe | tous rôles | employés, comptables | – | – |
| Journal d'audit, export CSV | ✔ | ✔ | – | ✔ (audit + export) |
| Transférer la propriété | ✔ | – | – | – |

- **Montants** : entiers en unités mineures (millimes pour le TND, 3 décimales) — jamais de `double`.
- **Cohérence** : chaque opération métier (opération + totaux cumulés + journal d'audit ; facture payée + opération liée)
  est écrite dans **un seul batch atomique**. Le statut « en retard » est calculé, jamais stocké.
- **Hors ligne** : le cache Firestore est activé ; les saisies hors ligne se synchronisent au retour du réseau.
  La numérotation automatique de facture et les actions d'équipe exigent d'être en ligne.
- **Sécurité** : pas de Cloud Functions ni de custom claims (compatible plan gratuit). Un compte doit avoir un e-mail
  vérifié pour créer une entreprise ou accepter une invitation.

## 4. Limites connues
- Jamais compilé ici (voir plus haut).
- Le nom d'entreprise copié dans `members` / `invitations` n'est pas mis à jour si l'entreprise est renommée.
- Les totaux (`stats/summary`) ne peuvent pas être entièrement protégés par des règles : le bouton « Recalculer »
  (agrégation côté serveur) permet de les vérifier.
- Pas de notifications push, pas de scan ML Kit (extension E1 préparée dans `app/build.gradle.kts`, commentée).
- Export PDF (E2) non réalisé ; export CSV réalisé.

## 5. Structure du code (`app/src/main/java/com/jihed/comptacore/`)
`core` (constantes, session) · `security` (rôles, permissions) · `model` · `data` (dépôts Firestore, audit, stats) ·
`util` (argent, CSV, dates) · `ui` (auth, workspace, main, dashboard, transactions, invoices, contacts, more, team,
audit, settings).
