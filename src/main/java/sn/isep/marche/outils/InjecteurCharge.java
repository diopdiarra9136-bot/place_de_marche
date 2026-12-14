package sn.isep.marche.outils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import sn.isep.marche.dao.RechercheDaoJdbc;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.Recherche.Critere;
import sn.isep.marche.modele.Recherche.Tri;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Session;

/**
 * Injecteur de charge : N threads (100 par defaut) pendant D secondes (300 par defaut), qui appellent
 * directement la couche service : 70 % recherches a facettes, 20 % fiches produit, 10 % commandes.
 * Les temps sont mesures avec System.nanoTime() ; le p95 et le taux d'erreur sont calcules ici.
 *
 * Usage : mvn exec:java -Dexec.mainClass=sn.isep.marche.outils.InjecteurCharge \
 *           -Dexec.args="avant 300 100 0 off off"      (label, secondes, threads, pool, cache, fulltext)
 *         mvn exec:java -Dexec.mainClass=sn.isep.marche.outils.InjecteurCharge \
 *           -Dexec.args="apres 300 100 20 on on"
 */
public final class InjecteurCharge {
    private enum Op { RECHERCHE, FICHE, COMMANDE }

    private static final String[] MOTS = {"phone", "boubou", "sandale", "vase", "sac", "montre", "casque", "robe",
        "chaise", "lampe", "tapis", "bracelet", "ordinateur", "tablette", "chemise", "ceinture", "theiere", "enceinte"};
    private static final String[] COULEURS = {"rouge", "bleu", "vert", "noir", "blanc", "jaune", "marron"};

    private static final Map<Op, ConcurrentLinkedQueue<Long>> LATENCES = new HashMap<>();
    private static final Map<Op, AtomicLong> ERREURS = new HashMap<>();
    private static final AtomicLong REFUS_METIER = new AtomicLong();

    private InjecteurCharge() {}

    public static void main(String[] args) throws Exception {
        String label = args.length > 0 ? args[0] : "essai";
        int secondes = args.length > 1 ? Integer.parseInt(args[1]) : 300;
        int threads = args.length > 2 ? Integer.parseInt(args[2]) : 100;
        int pool = args.length > 3 ? Integer.parseInt(args[3]) : 20;
        boolean cache = args.length <= 4 || args[4].equalsIgnoreCase("on");
        boolean fulltext = args.length <= 5 || args[5].equalsIgnoreCase("on");

        ConnectionPool.reinitialiser(pool);
        Cache.global().setActif(cache);
        RechercheDaoJdbc.FULLTEXT = fulltext;
        for (Op op : Op.values()) { LATENCES.put(op, new ConcurrentLinkedQueue<>()); ERREURS.put(op, new AtomicLong()); }

        Map<Long, Long> adresseDuClient = chargerAdresses();
        List<Long> clients = new ArrayList<>(adresseDuClient.keySet());
        if (clients.isEmpty()) throw new IllegalStateException("Base vide : lancez d'abord Peuplement.");

        System.out.printf("Campagne '%s' : %d threads, %d s, pool=%d, cache=%s, fulltext=%s%n",
            label, threads, secondes, pool, cache, fulltext);
        long finNs = System.nanoTime() + secondes * 1_000_000_000L;
        ExecutorService executeur = Executors.newFixedThreadPool(threads);
        for (int t = 0; t < threads; t++) {
            executeur.submit(() -> {
                Utilisateur u = new Utilisateur();
                long clientId = clients.get(ThreadLocalRandom.current().nextInt(clients.size()));
                u.setId(clientId);
                u.setRole(Role.CLIENT);
                u.setNom("charge-" + clientId);
                u.setEmail("client@charge.local");
                Session.ouvrirPourThread(u);
                try {
                    while (System.nanoTime() < finNs) {
                        int tirage = ThreadLocalRandom.current().nextInt(100);
                        Op op = tirage < 70 ? Op.RECHERCHE : tirage < 90 ? Op.FICHE : Op.COMMANDE;
                        executer(op, adresseDuClient.get(clientId));
                    }
                } finally {
                    Session.fermerPourThread();
                }
            });
        }
        executeur.shutdown();
        executeur.awaitTermination(secondes + 120L, TimeUnit.SECONDS);

        String rapport = rapport(label, secondes, threads, pool, cache, fulltext);
        System.out.println(rapport);
        Path sortie = Path.of("docs", "resultats-" + label + ".md");
        Files.createDirectories(sortie.getParent());
        Files.writeString(sortie, rapport, StandardCharsets.UTF_8);
        System.out.println("Resultats ecrits dans " + sortie);
        ConnectionPool.getInstance().fermerTout();
    }

    private static void executer(Op op, long adresseId) {
        long debut = System.nanoTime();
        try {
            switch (op) {
                case RECHERCHE -> rechercher();
                case FICHE -> Services.CATALOGUE.fiche(1 + ThreadLocalRandom.current().nextInt(Peuplement.PRODUITS));
                case COMMANDE -> commander(adresseId);
            }
        } catch (MarcheException e) {
            REFUS_METIER.incrementAndGet();        // stock insuffisant, conflit : refus metier attendu, pas une panne
        } catch (RuntimeException e) {
            ERREURS.get(op).incrementAndGet();
        } finally {
            LATENCES.get(op).add(System.nanoTime() - debut);
        }
    }

    private static void rechercher() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Critere k = new Critere();
        switch (r.nextInt(4)) {
            case 0 -> k.texte = MOTS[r.nextInt(MOTS.length)];
            case 1 -> { k.categorieIds.add((long) (1 + r.nextInt(10))); k.disponibleSeulement = true; }
            case 2 -> {
                k.texte = MOTS[r.nextInt(MOTS.length)];
                k.prixMin = BigDecimal.valueOf(1000);
                k.prixMax = BigDecimal.valueOf(50_000 + r.nextInt(200_000));
            }
            default -> k.attributs.put("couleur", COULEURS[r.nextInt(COULEURS.length)]);
        }
        k.tri = Tri.values()[r.nextInt(Tri.values().length)];
        k.page = r.nextInt(4);
        k.taille = 20;
        Services.RECHERCHE.rechercher(k);
    }

    private static void commander(long adresseId) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        try {
            int nb = 1 + r.nextInt(2);
            for (int i = 0; i < nb; i++) Services.PANIER.ajouter(1 + r.nextInt(Peuplement.OFFRES), 1);
            var cmd = Services.COMMANDES.validerPanier(adresseId);
            Services.PAIEMENTS.payer(cmd.getId(), "4242424242424242");
        } finally {
            try { Services.PANIER.vider(); } catch (RuntimeException ignore) { /* panier deja vide */ }
        }
    }

    private static Map<Long, Long> chargerAdresses() throws Exception {
        Map<Long, Long> res = new HashMap<>();
        try (Connection c = ConnectionPool.getInstance().emprunter();
             PreparedStatement ps = c.prepareStatement("SELECT client_id, id FROM adresse WHERE par_defaut = TRUE LIMIT 1000");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) res.put(rs.getLong(1), rs.getLong(2));
        }
        return res;
    }

    private static long compterSurventes() throws Exception {
        try (Connection c = ConnectionPool.getInstance().emprunter();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT COUNT(*) FROM offre WHERE stock_physique < 0 OR stock_reserve < 0 OR stock_reserve > stock_physique");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static double p95Ms(ConcurrentLinkedQueue<Long> valeurs) {
        long[] tab = valeurs.stream().mapToLong(Long::longValue).sorted().toArray();
        if (tab.length == 0) return 0;
        int idx = (int) Math.ceil(0.95 * tab.length) - 1;
        return tab[Math.max(0, idx)] / 1e6;
    }

    private static double moyenneMs(ConcurrentLinkedQueue<Long> valeurs) {
        return valeurs.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6;
    }

    private static String rapport(String label, int secondes, int threads, int pool, boolean cache, boolean fulltext) throws Exception {
        StringBuilder sb = new StringBuilder();
        long total = 0, erreurs = 0;
        sb.append("# Campagne de charge : ").append(label).append("\n\n");
        sb.append("Date : ").append(LocalDateTime.now()).append("  \n");
        sb.append(String.format("Parametres : %d threads, %d s, pool=%d (0 = connexion par requete), cache=%s, FULLTEXT=%s%n%n",
            threads, secondes, pool, cache ? "oui" : "non", fulltext ? "oui" : "non"));
        sb.append("| Operation | Appels | Moyenne (ms) | p95 (ms) | Erreurs |\n|---|---|---|---|---|\n");
        for (Op op : Op.values()) {
            ConcurrentLinkedQueue<Long> l = LATENCES.get(op);
            long n = l.size(), e = ERREURS.get(op).get();
            total += n; erreurs += e;
            sb.append(String.format("| %s | %d | %.1f | %.1f | %d |%n", op, n, moyenneMs(l), p95Ms(l), e));
        }
        sb.append(String.format("%n- Total operations : %d (debit %.1f op/s)%n", total, total / (double) secondes));
        sb.append(String.format("- Taux d'erreur technique : %.2f %% (cible < 1 %%)%n", total == 0 ? 0 : 100.0 * erreurs / total));
        sb.append(String.format("- Refus metier (stock insuffisant, conflit de version) : %d%n", REFUS_METIER.get()));
        sb.append(String.format("- Survente (stock negatif / reserve > physique) : %d cas (cible 0)%n", compterSurventes()));
        sb.append(String.format("- Taux de succes du cache : %.1f %%%n", 100 * Cache.global().tauxSucces()));
        sb.append("\nCibles apres optimisation : p95 recherche < 500 ms, p95 fiche < 200 ms.\n");
        return sb.toString();
    }
}
