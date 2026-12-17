package com.jihed.comptacore.ui.main;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.data.CategoryRepository;
import com.jihed.comptacore.data.ContactRepository;
import com.jihed.comptacore.data.InvoiceRepository;
import com.jihed.comptacore.data.Resource;
import com.jihed.comptacore.data.StatsRepository;
import com.jihed.comptacore.data.TransactionRepository;
import com.jihed.comptacore.model.Category;
import com.jihed.comptacore.model.Contact;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.model.Stats;
import com.jihed.comptacore.util.DateUtils;

import java.util.List;

/**
 * Données partagées par les onglets : un seul écouteur Firestore par collection pour toute l'activité
 * (au lieu d'un par onglet), donc moins de lectures facturées et des écrans toujours cohérents entre eux.
 */
public class MainViewModel extends ViewModel {
    public final LiveData<Resource<Stats>> stats = new StatsRepository().live();
    public final LiveData<Resource<List<Invoice>>> invoices = new InvoiceRepository().live();
    public final LiveData<Resource<List<Contact>>> contacts = new ContactRepository().live();
    public final LiveData<Resource<List<Category>>> categories = new CategoryRepository().live();
    /** Six derniers mois (mois courant inclus), pour les graphiques du tableau de bord. */
    public final LiveData<Resource<List<FinTransaction>>> recent =
            new TransactionRepository().live(DateUtils.startOfMonth(-5), null, Constants.DASH_TX_LIMIT);
}
