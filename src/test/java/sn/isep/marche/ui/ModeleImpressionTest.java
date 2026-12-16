package sn.isep.marche.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import sn.isep.marche.modele.Document;
import sn.isep.marche.modele.Document.Type;

/** EF-32/33 : la mise en page fonctionne sans ecran ni imprimante (dessin dans une image). */
class ModeleImpressionTest {
    private static Document releve(int lignes) {
        List<String[]> l = new ArrayList<>();
        for (int i = 1; i <= lignes; i++) l.add(new String[] {"01/12/2026", "" + i, "" + i, "20 000 FCFA", "2 000 FCFA", "18 000 FCFA"});
        return new Document(Type.RELEVE, "REL-001-20261201", LocalDateTime.now(), List.of("Boutique : B1", "Periode : decembre"),
            List.of("Date", "Commande", "Sous-cmd", "Brut", "Commission", "Net"), l,
            java.util.Collections.singletonList(new String[] {"NET A REVERSER", "18 000 FCFA"}));
    }

    private static int dessiner(ModeleImpression m, int page) {
        BufferedImage img = new BufferedImage(595, 842, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try { return m.print(g, ModeleImpression.formatA4(), page); } finally { g.dispose(); }
    }

    @Test void unPetitDocumentTientSurUnePage() {
        ModeleImpression m = new ModeleImpression(releve(3));
        assertEquals(1, m.nombrePages(ModeleImpression.formatA4()));
        assertEquals(Printable.PAGE_EXISTS, dessiner(m, 0));
        assertEquals(Printable.NO_SUCH_PAGE, dessiner(m, 1));
    }

    @Test void unLongDocumentEstPagineEtLesTotauxSontSurLaDernierePage() {
        ModeleImpression m = new ModeleImpression(releve(120));
        PageFormat pf = ModeleImpression.formatA4();
        int n = m.nombrePages(pf);
        assertTrue(n >= 3, "120 lignes ne tiennent pas sur 2 pages A4");
        for (int p = 0; p < n; p++) assertEquals(Printable.PAGE_EXISTS, dessiner(m, p));
        assertEquals(Printable.NO_SUCH_PAGE, dessiner(m, n));
    }

    @Test void l_etiquetteEstUneSeulePage() {
        Document d = new Document(Type.ETIQUETTE, "SN123", LocalDateTime.now(), List.of("EXPEDITEUR : B1", "DESTINATAIRE : C"),
            List.of(), List.of(), List.of());
        ModeleImpression m = new ModeleImpression(d);
        assertEquals(1, m.nombrePages(ModeleImpression.formatA4()));
        assertEquals(Printable.PAGE_EXISTS, dessiner(m, 0));
    }

    @Test void montantsEtDatesDesTableauxSeTriantParValeur() {
        var modele = Ui.modele("Prix", "Date");
        modele.addRow(new Object[] {"2 000 FCFA", "01/12/2026"});
        modele.addRow(new Object[] {"12 500 FCFA", "15/11/2026"});
        @SuppressWarnings("unchecked")
        Comparable<Object> a = (Comparable<Object>) modele.getValueAt(0, 0);
        assertTrue(a.compareTo(modele.getValueAt(1, 0)) < 0, "2 000 < 12 500 (et non l'ordre alphabetique)");
        @SuppressWarnings("unchecked")
        Comparable<Object> d = (Comparable<Object>) modele.getValueAt(0, 1);
        assertTrue(d.compareTo(modele.getValueAt(1, 1)) > 0, "01/12 est apres 15/11");
        assertEquals("12 500 FCFA", modele.getValueAt(1, 0).toString());
        assertEquals("15/11/2026", modele.getValueAt(1, 1).toString());
    }
}
