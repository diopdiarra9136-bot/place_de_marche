package sn.isep.marche.modele;

/** Exception metier de base : le message est affiche tel quel a l'utilisateur. */
public class MarcheException extends RuntimeException {
    public MarcheException(String message) { super(message); }
    public MarcheException(String message, Throwable cause) { super(message, cause); }

    public static class StockInsuffisantException extends MarcheException {
        public StockInsuffisantException(String message) { super(message); }
    }
    public static class DonneeInvalideException extends MarcheException {
        private final String champ;
        public DonneeInvalideException(String champ, String message) { super(message); this.champ = champ; }
        public String getChamp() { return champ; }
    }
    public static class AccesRefuseException extends MarcheException {
        public AccesRefuseException(String message) { super(message); }
    }
    public static class IntrouvableException extends MarcheException {
        public IntrouvableException(String message) { super(message); }
    }
    public static class TransitionInterditeException extends MarcheException {
        public TransitionInterditeException(String message) { super(message); }
    }
    public static class ConflitConcurrenceException extends MarcheException {
        public ConflitConcurrenceException(String message) { super(message); }
    }
}
