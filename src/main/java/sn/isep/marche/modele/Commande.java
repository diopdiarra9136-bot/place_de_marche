package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutSousCommande;

public class Commande {
    private Long id;
    private Long clientId;
    private Long adresseId;
    private StatutCommande statut = StatutCommande.EN_ATTENTE;
    private LocalDateTime dateCreation = LocalDateTime.now();
    private BigDecimal total = BigDecimal.ZERO;
    private final List<SousCommande> sousCommandes = new ArrayList<>();

    public BigDecimal calculerTotal() {
        total = sousCommandes.stream().map(SousCommande::sousTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return total;
    }

    /** RG-12 : la commande est LIVREE quand toutes ses sous-commandes le sont. */
    public void recalculerStatut() {
        if (statut == StatutCommande.ANNULEE || statut == StatutCommande.EXPIREE) return;
        if (!sousCommandes.isEmpty()
            && sousCommandes.stream().allMatch(s -> s.getStatut() == StatutSousCommande.LIVREE)) {
            statut = StatutCommande.LIVREE;
        }
    }

    public boolean annulable() {
        return (statut == StatutCommande.EN_ATTENTE || statut == StatutCommande.PAYEE)
            && sousCommandes.stream().noneMatch(s ->
                s.getStatut() == StatutSousCommande.EXPEDIEE || s.getStatut() == StatutSousCommande.LIVREE);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getClientId() { return clientId; }
    public void setClientId(Long c) { this.clientId = c; }
    public Long getAdresseId() { return adresseId; }
    public void setAdresseId(Long a) { this.adresseId = a; }
    public StatutCommande getStatut() { return statut; }
    public void setStatut(StatutCommande s) { this.statut = s; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime d) { this.dateCreation = d; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal t) { this.total = t; }
    public List<SousCommande> getSousCommandes() { return sousCommandes; }
}
