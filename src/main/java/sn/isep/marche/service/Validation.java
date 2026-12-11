package sn.isep.marche.service;

import java.util.regex.Pattern;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;

/** Validation des entrees dans la couche service. Les messages sont affiches a cote du champ. */
public final class Validation {
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern TELEPHONE = Pattern.compile("^[+0-9 ]{8,20}$");

    private Validation() {}

    public static String texteObligatoire(String champ, String valeur, int max) {
        if (valeur == null || valeur.isBlank()) throw new DonneeInvalideException(champ, "Ce champ est obligatoire.");
        String v = valeur.trim();
        if (v.length() > max) throw new DonneeInvalideException(champ, "Maximum " + max + " caracteres.");
        return v;
    }

    public static String email(String valeur) {
        String v = texteObligatoire("email", valeur, 150).toLowerCase();
        if (!EMAIL.matcher(v).matches()) throw new DonneeInvalideException("email", "Adresse e-mail invalide.");
        return v;
    }

    public static String telephone(String valeur) {
        String v = texteObligatoire("telephone", valeur, 20);
        if (!TELEPHONE.matcher(v).matches()) throw new DonneeInvalideException("telephone", "Numero de telephone invalide.");
        return v;
    }

    public static void motDePasse(String valeur) {
        if (valeur == null || valeur.length() < 8) {
            throw new DonneeInvalideException("motDePasse", "Le mot de passe doit contenir au moins 8 caracteres.");
        }
    }

    public static void positif(String champ, int valeur) {
        if (valeur <= 0) throw new DonneeInvalideException(champ, "La valeur doit etre superieure a 0.");
    }

    public static void positifOuNul(String champ, int valeur) {
        if (valeur < 0) throw new DonneeInvalideException(champ, "La valeur ne peut pas etre negative.");
    }

    public static void montantPositif(String champ, java.math.BigDecimal valeur) {
        if (valeur == null || valeur.signum() <= 0) throw new DonneeInvalideException(champ, "Le montant doit etre superieur a 0.");
    }
}
