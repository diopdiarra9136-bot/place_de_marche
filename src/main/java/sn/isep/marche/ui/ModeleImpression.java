package sn.isep.marche.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.util.ArrayList;
import java.util.List;
import sn.isep.marche.modele.Document;
import sn.isep.marche.modele.Document.Type;
import sn.isep.marche.util.Formats;

/**
 * Mise en page d'un Document (EF-32, EF-33) : en-tete de la plateforme, numero et date, tableau des lignes
 * et totaux. Sert a la fois a l'apercu (dessin a l'ecran) et a l'impression (java.awt.print.Printable).
 * Aucune regle metier ni requete SQL : tout vient du Document deja construit par le service.
 */
final class ModeleImpression implements Printable {
    static final String PLATEFORME = "PLACE DE MARCHE";
    static final String SOUS_TITRE = "Marketplace multi-vendeurs - ISEP Diamniadio";

    private static final Color BLEU = new Color(0x1F3A5F);
    private static final Color GRIS = new Color(0xEEF1F5);
    private static final int HAUT_LIGNE = 18;
    private static final int HAUT_ENTETE = 70;
    private static final int HAUT_PIED = 24;

    private final Document doc;
    private final List<int[]> pages = new ArrayList<>();   // {premiere ligne, derniere ligne exclue}
    private double largeurPagination = -1;
    private double hauteurPagination = -1;

    ModeleImpression(Document doc) { this.doc = doc; }

    Document document() { return doc; }

    /** Format A4 portrait avec marges de 36 pt (utilise aussi pour l'apercu). */
    static PageFormat formatA4() {
        PageFormat pf = new PageFormat();
        Paper p = new Paper();
        p.setSize(595, 842);
        p.setImageableArea(36, 36, 523, 770);
        pf.setPaper(p);
        return pf;
    }

    int nombrePages(PageFormat pf) {
        paginer(pf);
        return pages.size();
    }

    // ------------------------------------------------------------------
    // Pagination
    // ------------------------------------------------------------------

    private int hauteurInfos() { return doc.infos().size() * 15 + 12; }

    private int hauteurTotaux() { return doc.totaux().isEmpty() ? 0 : doc.totaux().size() * HAUT_LIGNE + 16; }

    private void paginer(PageFormat pf) {
        double l = pf.getImageableWidth();
        double h = pf.getImageableHeight();
        if (l == largeurPagination && h == hauteurPagination && !pages.isEmpty()) return;
        largeurPagination = l;
        hauteurPagination = h;
        pages.clear();
        if (doc.type() == Type.ETIQUETTE) { pages.add(new int[] {0, 0}); return; }
        int n = doc.lignes().size();
        int debut = 0;
        boolean premiere = true;
        while (true) {
            double occupe = (premiere ? HAUT_ENTETE + hauteurInfos() : 30) + HAUT_LIGNE + HAUT_PIED;
            int capacite = Math.max(1, (int) ((h - occupe) / HAUT_LIGNE));
            int fin = Math.min(n, debut + capacite);
            boolean derniere = fin >= n;
            if (derniere && fin > debut && (h - occupe) - (fin - debut) * HAUT_LIGNE < hauteurTotaux()) {
                pages.add(new int[] {debut, fin});     // les totaux ne tiennent plus : ils passent sur une page de plus
                pages.add(new int[] {fin, fin});
                return;
            }
            pages.add(new int[] {debut, fin});
            if (derniere) return;
            debut = fin;
            premiere = false;
        }
    }

    // ------------------------------------------------------------------
    // Dessin
    // ------------------------------------------------------------------

    @Override
    public int print(Graphics g, PageFormat pf, int numeroPage) {
        paginer(pf);
        if (numeroPage < 0 || numeroPage >= pages.size()) return NO_SUCH_PAGE;
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.translate(pf.getImageableX(), pf.getImageableY());
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            double largeur = pf.getImageableWidth();
            double hauteur = pf.getImageableHeight();
            if (doc.type() == Type.ETIQUETTE) {
                dessinerEtiquette(g2, largeur);
            } else {
                dessinerDocument(g2, largeur, hauteur, numeroPage);
            }
            pied(g2, largeur, hauteur, numeroPage);
        } finally {
            g2.dispose();
        }
        return PAGE_EXISTS;
    }

    private void entete(Graphics2D g2, double largeur) {
        g2.setColor(BLEU);
        g2.fillRect(0, 0, (int) largeur, 40);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        g2.drawString(PLATEFORME, 10, 26);
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(SOUS_TITRE, (int) largeur - fm.stringWidth(SOUS_TITRE) - 10, 25);
        g2.setColor(Color.BLACK);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        g2.drawString(doc.type().titre() + "  n° " + doc.numero(), 0, 60);
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        String date = "Date : " + Formats.date(doc.date());
        g2.drawString(date, (int) largeur - g2.getFontMetrics().stringWidth(date), 60);
    }

    private void dessinerDocument(Graphics2D g2, double largeur, double hauteur, int numeroPage) {
        int[] plage = pages.get(numeroPage);
        int y;
        if (numeroPage == 0) {
            entete(g2, largeur);
            y = HAUT_ENTETE + 8;
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
            g2.setColor(Color.BLACK);
            for (String info : doc.infos()) {
                g2.drawString(info, 0, y);
                y += 15;
            }
            y += 4;
        } else {
            g2.setColor(BLEU);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            g2.drawString(PLATEFORME + " - " + doc.type().titre() + " n° " + doc.numero() + " (suite)", 0, 14);
            y = 30;
        }
        y = tableau(g2, largeur, y, plage[0], plage[1]);
        if (numeroPage == pages.size() - 1) totaux(g2, largeur, y + 14);
    }

    private double[] largeursColonnes(double largeur) {
        int k = doc.colonnes().size();
        double[] poids = new double[k];
        double somme = 0;
        for (int i = 0; i < k; i++) {
            int max = doc.colonnes().get(i).length();
            for (String[] ligne : doc.lignes()) max = Math.max(max, ligne[i] == null ? 0 : ligne[i].length());
            poids[i] = Math.min(Math.max(max, 4), 40);
            somme += poids[i];
        }
        double[] res = new double[k];
        for (int i = 0; i < k; i++) res[i] = largeur * poids[i] / somme;
        return res;
    }

    private int tableau(Graphics2D g2, double largeur, int y, int debut, int fin) {
        if (doc.colonnes().isEmpty()) return y;
        double[] w = largeursColonnes(largeur);
        Font normal = new Font(Font.SANS_SERIF, Font.PLAIN, 9);
        Font gras = new Font(Font.SANS_SERIF, Font.BOLD, 9);
        g2.setColor(BLEU);
        g2.fillRect(0, y - 13, (int) largeur, HAUT_LIGNE);
        g2.setColor(Color.WHITE);
        g2.setFont(gras);
        ligne(g2, doc.colonnes().toArray(new String[0]), w, y);
        y += HAUT_LIGNE;
        g2.setFont(normal);
        for (int i = debut; i < fin; i++) {
            if ((i - debut) % 2 == 0) {
                g2.setColor(GRIS);
                g2.fillRect(0, y - 13, (int) largeur, HAUT_LIGNE);
            }
            g2.setColor(Color.BLACK);
            ligne(g2, doc.lignes().get(i), w, y);
            y += HAUT_LIGNE;
        }
        g2.setColor(BLEU);
        g2.setStroke(new BasicStroke(1f));
        g2.drawLine(0, y - 12, (int) largeur, y - 12);
        return y;
    }

    /** Dessine une ligne de tableau ; les colonnes de chiffres ou de montants sont alignees a droite. */
    private void ligne(Graphics2D g2, String[] cellules, double[] w, int y) {
        FontMetrics fm = g2.getFontMetrics();
        double x = 0;
        for (int i = 0; i < w.length; i++) {
            String t = cellules[i] == null ? "" : cellules[i];
            boolean droite = i > 0 && (t.matches("[\\d .,]+( FCFA)?") || t.equals("Qte") || t.equals("Brut") || t.equals("Net")
                || t.equals("Commission") || t.equals("Prix unitaire") || t.equals("Sous-total"));
            while (fm.stringWidth(t) > w[i] - 8 && t.length() > 1) t = t.substring(0, t.length() - 1);
            int tx = droite ? (int) (x + w[i] - 4 - fm.stringWidth(t)) : (int) x + 4;
            g2.drawString(t, tx, y);
            x += w[i];
        }
    }

    private void totaux(Graphics2D g2, double largeur, int y) {
        if (doc.totaux().isEmpty()) return;
        g2.setColor(Color.BLACK);
        int boite = 260;
        for (int i = 0; i < doc.totaux().size(); i++) {
            String[] t = doc.totaux().get(i);
            boolean dernier = i == doc.totaux().size() - 1;
            g2.setFont(new Font(Font.SANS_SERIF, dernier ? Font.BOLD : Font.PLAIN, dernier ? 12 : 10));
            FontMetrics fm = g2.getFontMetrics();
            if (dernier) {
                g2.setColor(GRIS);
                g2.fillRect((int) largeur - boite, y - 14, boite, HAUT_LIGNE + 2);
                g2.setColor(Color.BLACK);
            }
            g2.drawString(t[0], (int) largeur - boite + 6, y);
            g2.drawString(t[1], (int) largeur - 6 - fm.stringWidth(t[1]), y);
            y += HAUT_LIGNE;
        }
    }

    private void dessinerEtiquette(Graphics2D g2, double largeur) {
        entete(g2, largeur);
        int x = 0;
        int y = HAUT_ENTETE + 14;
        int w = (int) Math.min(largeur, 380);
        int h = 40 + doc.infos().size() * 30 + 70;
        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(Color.BLACK);
        g2.drawRect(x, y, w, h);
        int ligneY = y + 30;
        for (String info : doc.infos()) {
            boolean fort = info.startsWith("DESTINATAIRE") || info.startsWith("N° DE SUIVI");
            g2.setFont(new Font(Font.SANS_SERIF, fort ? Font.BOLD : Font.PLAIN, fort ? 15 : 12));
            String t = info;
            FontMetrics fm = g2.getFontMetrics();
            while (fm.stringWidth(t) > w - 16 && t.length() > 1) t = t.substring(0, t.length() - 1);
            g2.drawString(t, x + 10, ligneY);
            ligneY += 30;
        }
        // pseudo code-barres decoratif a partir du numero de suivi
        int bx = x + 10;
        int by = ligneY;
        for (char ch : doc.numero().toCharArray()) {
            int epaisseur = 1 + (ch % 3);
            g2.fillRect(bx, by, epaisseur, 36);
            bx += epaisseur + 2;
            if (bx > x + w - 12) break;
        }
        g2.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
        g2.drawString(doc.numero(), x + 10, by + 50);
    }

    private void pied(Graphics2D g2, double largeur, double hauteur, int numeroPage) {
        g2.setColor(Color.GRAY);
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 8));
        String t = "Page " + (numeroPage + 1) + " / " + pages.size();
        g2.drawString(PLATEFORME + " - " + doc.numero(), 0, (int) hauteur - 4);
        g2.drawString(t, (int) largeur - g2.getFontMetrics().stringWidth(t), (int) hauteur - 4);
    }
}
