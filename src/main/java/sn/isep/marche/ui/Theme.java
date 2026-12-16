package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Collections;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

/** Charte graphique : bleu marine, vert d'eau et orange. Appelee une fois au demarrage. */
final class Theme {
    static final Color MARINE = new Color(0x14213D);
    static final Color VERT = new Color(0x1B8C7C);
    static final Color VERT_CLAIR = new Color(0xBFE6DF);
    static final Color ORANGE = new Color(0xF28C28);
    static final Color FOND = new Color(0xF4F1E8);

    private Theme() {}

    static void appliquer() {
        try {
            com.formdev.flatlaf.FlatLaf.setGlobalExtraDefaults(Collections.singletonMap("@accentColor", "#1B8C7C"));
            com.formdev.flatlaf.FlatLightLaf.setup();
        } catch (Throwable ignore) {
            return; // look par defaut si FlatLaf est absent
        }
        UIManager.put("Panel.background", FOND);
        UIManager.put("Button.arc", 16);
        UIManager.put("Component.arc", 12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("Button.background", VERT);
        UIManager.put("Button.foreground", Color.WHITE);
        UIManager.put("Button.hoverBackground", new Color(0x23A895));
        UIManager.put("Button.pressedBackground", MARINE);
        UIManager.put("Button.default.background", ORANGE);
        UIManager.put("Button.default.foreground", Color.WHITE);
        UIManager.put("Button.borderColor", VERT);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("TabbedPane.underlineColor", ORANGE);
        UIManager.put("TabbedPane.selectedForeground", MARINE);
        UIManager.put("TabbedPane.tabHeight", 40);
        UIManager.put("TabbedPane.font", new Font("Segoe UI", Font.BOLD, 14));
        UIManager.put("TableHeader.background", MARINE);
        UIManager.put("TableHeader.foreground", Color.WHITE);
        UIManager.put("TableHeader.font", new Font("Segoe UI", Font.BOLD, 13));
        UIManager.put("Table.alternateRowColor", new Color(0xE9F4F2));
        UIManager.put("Table.selectionBackground", VERT_CLAIR);
        UIManager.put("Table.selectionForeground", MARINE);
        UIManager.put("Table.rowHeight", 28);
        UIManager.put("Label.font", new Font("Segoe UI", Font.PLAIN, 13));
    }

    /** Bandeau degrade marine -> vert, avec le titre et, a droite, un composant facultatif. */
    static JPanel banniere(String titre, String sousTitre, JComponent droite) {
        JPanel b = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setPaint(new GradientPaint(0, 0, MARINE, getWidth(), 0, VERT));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(ORANGE);
                g2.fillRect(0, getHeight() - 4, getWidth(), 4);
                g2.dispose();
            }
        };
        b.setOpaque(false);
        b.setBorder(BorderFactory.createEmptyBorder(14, 22, 18, 22));
        JPanel textes = new JPanel(new BorderLayout());
        textes.setOpaque(false);
        JLabel t = new JLabel(titre);
        t.setForeground(Color.WHITE);
        t.setFont(new Font("Segoe UI", Font.BOLD, 26));
        JLabel s = new JLabel(sousTitre);
        s.setForeground(new Color(0xD7F1EC));
        s.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        textes.add(t, BorderLayout.NORTH);
        textes.add(s, BorderLayout.SOUTH);
        b.add(textes, BorderLayout.WEST);
        if (droite != null) {
            droite.setOpaque(false);
            b.add(droite, BorderLayout.EAST);
        }
        return b;
    }
}