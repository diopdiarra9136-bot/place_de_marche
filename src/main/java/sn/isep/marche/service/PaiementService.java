package sn.isep.marche.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.CommandeDaoJdbc;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.dao.PaiementDao;
import sn.isep.marche.dao.PaiementDaoJdbc;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutPaiement;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.Enums.TypeMouvement;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.AccesRefuseException;
import sn.isep.marche.modele.MarcheException.ConflitConcurrenceException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Records.Paiement;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.Journal;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** Module F : EF-20, EF-21, EF-14, RG-10. */
public class PaiementService {
    /** applique = false : la confirmation avait deja ete traitee (idempotence, RG-10). */
    public record ResultatPaiement(boolean applique, String transactionId,
                                   StatutPaiement statutPaiement, StatutCommande statutCommande) {}

    private final CommandeDao commandes = new CommandeDaoJdbc();
    private final OffreDao offres = new OffreDaoJdbc();
    private final PaiementDao paiements = new PaiementDaoJdbc();
    private final PasserellePaiement passerelle;

    public PaiementService(PasserellePaiement passerelle) { this.passerelle = passerelle; }

    /** EF-20 : le client paie sa commande via la passerelle (mode test), puis le resultat est confirme. */
    public ResultatPaiement payer(long commandeId, String moyenPaiement) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        if (moyenPaiement == null || moyenPaiement.isBlank()) {
            throw new sn.isep.marche.modele.MarcheException.DonneeInvalideException("moyen", "Indiquez un moyen de paiement.");
        }
        Commande cm = Tx.lecture(c -> commandes.parId(c, commandeId))
            .orElseThrow(() -> new IntrouvableException("Commande introuvable."));
        if (!cm.getClientId().equals(u.getId())) throw new AccesRefuseException("Cette commande ne vous appartient pas.");
        if (cm.getStatut() != StatutCommande.EN_ATTENTE) {
            throw new MarcheException(cm.getStatut() == StatutCommande.EXPIREE
                ? "Cette commande a expire (delai de paiement depasse)."
                : "Cette commande ne peut plus etre payee (statut : " + cm.getStatut() + ").");
        }
        PasserellePaiement.Transaction t = passerelle.debiter("CMD-" + commandeId, cm.getTotal(), moyenPaiement);
        return confirmerPaiement(commandeId, t.id());
    }

    /**
     * EF-21 + RG-10 : verifie le statut aupres de la passerelle, puis met a jour la commande.
     * Idempotent : un meme identifiant de transaction recu deux fois ne produit qu'un seul effet
     * (INSERT IGNORE sur la contrainte UNIQUE du transaction_id, dans la meme transaction).
     */
    public ResultatPaiement confirmerPaiement(long commandeId, String transactionId) {
        StatutPaiement statut = passerelle.consulter(transactionId);
        List<Offre> modifiees = new ArrayList<>();
        ResultatPaiement res = Tx.transaction(c -> {
            Commande cm = commandes.parIdPourMiseAJour(c, commandeId)
                .orElseThrow(() -> new IntrouvableException("Commande introuvable."));
            boolean nouveau = paiements.insererSiAbsent(c, commandeId, transactionId, cm.getTotal(), statut);
            if (!nouveau) return new ResultatPaiement(false, transactionId, statut, cm.getStatut());   // RG-10
            if (statut != StatutPaiement.REUSSI) {
                return new ResultatPaiement(true, transactionId, statut, cm.getStatut());      // la commande reste EN_ATTENTE
            }
            if (cm.getStatut() != StatutCommande.EN_ATTENTE) {
                // paiement recu apres expiration / annulation : on rembourse, rien n'est enregistre
                passerelle.rembourser(transactionId);
                throw new MarcheException("La commande n'est plus payable (" + cm.getStatut()
                    + ") : le paiement a ete rembourse.");
            }
            // EF-14 : la reservation devient une sortie definitive
            List<LigneCommande> lignes = new ArrayList<>();
            cm.getSousCommandes().forEach(sc -> lignes.addAll(sc.getLignes()));
            lignes.sort(Comparator.comparing(LigneCommande::getOffreId));
            for (LigneCommande l : lignes) {
                Offre o = offres.parIdPourMiseAJour(c, l.getOffreId()).orElseThrow();
                o.decrementer(l.getQuantite());
                if (!offres.majStockOptimiste(c, o)) throw new ConflitConcurrenceException("Conflit de stock, reessayez.");
                offres.journaliser(c, o.getId(), TypeMouvement.SORTIE, l.getQuantite());
                modifiees.add(o);
            }
            commandes.majStatutSousCommandesDeCommande(c, commandeId, StatutSousCommande.PAYEE);
            commandes.majStatut(c, commandeId, StatutCommande.PAYEE);
            return new ResultatPaiement(true, transactionId, statut, StatutCommande.PAYEE);
        });
        if (res.applique() && res.statutCommande() == StatutCommande.PAYEE) {
            modifiees.forEach(CatalogueService::alerterSiSousSeuil);
            Cache.global().invaliderPrefixe("facettes:");
            Journal.trace("EMAIL", "Paiement recu pour la commande " + commandeId + " (" + transactionId + ")");
        }
        return res;
    }

    public List<Paiement> paiementsDe(long commandeId) {
        Session.exiger(Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        return Tx.lecture(c -> paiements.parCommande(c, commandeId));
    }
}
