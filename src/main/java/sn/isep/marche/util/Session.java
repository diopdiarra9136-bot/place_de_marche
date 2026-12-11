package sn.isep.marche.util;

import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.MarcheException.AccesRefuseException;
import sn.isep.marche.modele.Utilisateur;

/**
 * Utilisateur connecte, conserve pour toute l'application (le role est verifie dans les services).
 * Une surcharge par thread est possible (injecteur de charge : 100 threads = 100 utilisateurs) ;
 * l'application graphique, elle, utilise la session globale.
 */
public final class Session {
    private static volatile Utilisateur courant;
    private static final ThreadLocal<Utilisateur> PAR_THREAD = new ThreadLocal<>();

    private Session() {}

    public static void ouvrir(Utilisateur u) { courant = u; }
    public static void fermer() { courant = null; }

    /** Reserve aux tests et a l'injecteur de charge : session propre au thread appelant. */
    public static void ouvrirPourThread(Utilisateur u) { PAR_THREAD.set(u); }
    public static void fermerPourThread() { PAR_THREAD.remove(); }

    public static Utilisateur courant() {
        Utilisateur local = PAR_THREAD.get();
        return local != null ? local : courant;
    }

    public static Utilisateur exiger(Role... rolesAutorises) {
        Utilisateur u = courant();
        if (u == null) throw new AccesRefuseException("Vous devez etre connecte.");
        for (Role r : rolesAutorises) if (u.getRole() == r) return u;
        throw new AccesRefuseException("Action reservee a un autre profil que le votre (" + u.getRole() + ").");
    }
}
