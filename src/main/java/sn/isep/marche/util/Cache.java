package sn.isep.marche.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Cache en memoire avec duree de vie (ConcurrentHashMap).
 * Strategie d'invalidation : expiration par TTL + invalidation explicite
 * (invalider / invaliderPrefixe) appelee par les services apres toute ecriture concernee
 * (ex. creation d'offre -> invalidation des comptages de facettes ; modification de
 * categorie -> invalidation de l'arbre des categories).
 */
public final class Cache {
    private static final Cache GLOBAL = new Cache(Config.getInt("cache.ttl.secondes", 60) * 1000L);

    private record Entree(Object valeur, long expireA) {}

    private final Map<String, Entree> donnees = new ConcurrentHashMap<>();
    private final long ttlMs;
    private volatile boolean actif = true;
    private final java.util.concurrent.atomic.LongAdder succes = new java.util.concurrent.atomic.LongAdder();
    private final java.util.concurrent.atomic.LongAdder echecs = new java.util.concurrent.atomic.LongAdder();

    public Cache(long ttlMs) { this.ttlMs = ttlMs; }

    public static Cache global() { return GLOBAL; }

    @SuppressWarnings("unchecked")
    public <T> T obtenir(String cle, Supplier<T> chargeur) {
        if (!actif) return chargeur.get();
        long maintenant = System.currentTimeMillis();
        Entree e = donnees.get(cle);
        if (e != null && e.expireA() > maintenant) {
            succes.increment();
            return (T) e.valeur();
        }
        echecs.increment();
        T valeur = chargeur.get();
        if (valeur != null) donnees.put(cle, new Entree(valeur, maintenant + ttlMs));
        return valeur;
    }

    public void invalider(String cle) { donnees.remove(cle); }
    public void invaliderPrefixe(String prefixe) { donnees.keySet().removeIf(k -> k.startsWith(prefixe)); }
    public void vider() { donnees.clear(); }

    /** Permet de desactiver le cache pour la campagne "avant optimisation". */
    public void setActif(boolean actif) { this.actif = actif; if (!actif) donnees.clear(); }
    public double tauxSucces() {
        long total = succes.sum() + echecs.sum();
        return total == 0 ? 0 : (double) succes.sum() / total;
    }
}
