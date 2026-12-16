package sn.isep.marche.service;

/**
 * Point d'acces unique aux services (la couche ui ne depend que de ce paquet).
 * La passerelle et le transporteur sont isoles derriere des interfaces : on y branche ici les
 * implementations simulees ; les tests utilisent les memes.
 */
public final class Services {
    private static final PasserellePaiement PASSERELLE = new PasserelleSimulee();
    private static final Transporteur TRANSPORTEUR = new TransporteurSimule();

    public static final AuthService AUTH = new AuthService();
    public static final BoutiqueService BOUTIQUES = new BoutiqueService();
    public static final CatalogueService CATALOGUE = new CatalogueService();
    public static final RechercheService RECHERCHE = new RechercheService();
    public static final PanierService PANIER = new PanierService();
    public static final CommandeService COMMANDES = new CommandeService(PASSERELLE);
    public static final PaiementService PAIEMENTS = new PaiementService(PASSERELLE);
    public static final LivraisonService LIVRAISON = new LivraisonService(TRANSPORTEUR);
    public static final ReleveService RELEVES = new ReleveService();
    public static final DocumentService DOCUMENTS = new DocumentService();

    private Services() {}
}
