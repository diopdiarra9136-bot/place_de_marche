package sn.isep.marche.dao;

public package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Records.Adresse;

/** Lectures propres aux documents imprimables. */
public interface DocumentDao {
    Optional<Adresse> adresse(Connection c, long adresseId) throws SQLException;

    /**
     * Une ligne par sous-commande payee ou au-dela sur la periode :
     * {date, n° commande, n° sous-commande, brut, commission, net}.
     */
    List<Object[]> lignesReleve(Connection c, long boutiqueId, LocalDateTime debut, LocalDateTime fin) throws SQLException;
}  
    

