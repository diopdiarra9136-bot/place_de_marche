package sn.isep.marche.service;

/**
 * Point d'acces unique aux services : la couche ui ne depend que de ce paquet.
 * La passerelle de paiement est isolee derriere une interface ; on branche ici le simulateur.
 * (Jalon 3 : ajout de la recherche, du paiement, de la livraison et des releves.)
 */
public final class Services {
    private static final PasserellePaiement PASSERELLE = new PasserelleSimulee();

    public static final AuthService AUTH = new AuthService();
    public static final BoutiqueService BOUTIQUES = new BoutiqueService();
    public static final CatalogueService CATALOGUE = new CatalogueService();
    public static final PanierService PANIER = new PanierService();
    public static final CommandeService COMMANDES = new CommandeService(PASSERELLE);

    private Services() {}
}
