package sn.isep.marche.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** RG-15 : hachage PBKDF2 avec sel. Format stocke : iterations$sel$hash (Base64). */
public final class MotDePasse {
    private static final int ITERATIONS = 65_536;
    private static final int LONGUEUR_CLE = 256;
    private static final SecureRandom ALEA = new SecureRandom();

    private MotDePasse() {}

    public static String hacher(String motDePasse) {
        byte[] sel = new byte[16];
        ALEA.nextBytes(sel);
        byte[] hash = deriver(motDePasse.toCharArray(), sel, ITERATIONS);
        return ITERATIONS + "$" + Base64.getEncoder().encodeToString(sel)
            + "$" + Base64.getEncoder().encodeToString(hash);
    }

    public static boolean verifier(String motDePasse, String stocke) {
        try {
            String[] parts = stocke.split("\\$");
            int iterations = Integer.parseInt(parts[0]);
            byte[] sel = Base64.getDecoder().decode(parts[1]);
            byte[] attendu = Base64.getDecoder().decode(parts[2]);
            byte[] calcule = deriver(motDePasse.toCharArray(), sel, iterations);
            return MessageDigest.isEqual(attendu, calcule); // comparaison a temps constant
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static byte[] deriver(char[] mdp, byte[] sel, int iterations) {
        try {
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return f.generateSecret(new PBEKeySpec(mdp, sel, iterations, LONGUEUR_CLE)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 indisponible", e);
        }
    }
}
