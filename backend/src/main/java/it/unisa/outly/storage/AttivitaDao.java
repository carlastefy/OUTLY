package it.unisa.outly.storage;

import it.unisa.outly.application.SintesiAttivita;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.Livello;
import it.unisa.outly.model.Luogo;
import it.unisa.outly.model.StatoAttivita;
import it.unisa.outly.model.Vincoli;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public final class AttivitaDao {
    private static final RowMapper<Attivita> MAPPER = AttivitaDao::mappa;
    private final JdbcTemplate jdbc;

    public AttivitaDao(JdbcTemplate jdbc) { this.jdbc = Objects.requireNonNull(jdbc); }

    public Optional<Attivita> cercaPerId(Long idAttivita) {
        return CreazioneEntitaJdbc.singolo(jdbc.query("SELECT * FROM attivita WHERE id_attivita = ?",
                MAPPER, Vincoli.id(idAttivita)));
    }

    public List<Attivita> caricaTutti() {
        return jdbc.query("SELECT * FROM attivita ORDER BY id_attivita", MAPPER);
    }

    public List<Attivita> cercaPerIds(Collection<Long> idAttivita) {
        List<Long> ids = CreazioneEntitaJdbc.ids(idAttivita);
        if (ids.isEmpty()) { return List.of(); }
        return jdbc.query("SELECT * FROM attivita WHERE id_attivita IN ("
                + CreazioneEntitaJdbc.segnaposti(ids.size()) + ") ORDER BY id_attivita", MAPPER, ids.toArray());
    }

    public List<Attivita> cercaPerOrganizzatore(Long idOrganizzatore) {
        return jdbc.query("SELECT * FROM attivita WHERE id_organizzatore = ? ORDER BY id_attivita",
                MAPPER, Vincoli.id(idOrganizzatore));
    }

    public List<SintesiAttivita> caricaSintesi() {
        return jdbc.query("""
                SELECT id_attivita, titolo, data, ora, indirizzo, citta, provincia, costo, stato
                FROM attivita ORDER BY id_attivita
                """, (rs, indice) -> new SintesiAttivita(rs.getObject("id_attivita", Long.class),
                rs.getString("titolo"), rs.getObject("data", LocalDate.class), rs.getObject("ora", LocalTime.class),
                new Luogo(rs.getString("indirizzo"), rs.getString("citta"), rs.getString("provincia")),
                rs.getBigDecimal("costo"), StatoAttivita.valueOf(rs.getString("stato"))));
    }

    public void aggiorna(Attivita attivita) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(attivita);
        DatiAttivita dati = attivita.getDati();
        BigDecimal costo = validaDati(dati);
        String accessibilita = CreazioneEntitaJdbc.json(dati.caratteristicheAccessibilita());
        CreazioneEntitaJdbc.modificaRiga(jdbc, """
                UPDATE attivita SET titolo = ?, foto = ?, descrizione = ?, data = ?, ora = ?,
                    indirizzo = ?, citta = ?, provincia = ?, costo = ?, durata = ?, preferenze_socialita = ?,
                    caratteristiche_accessibilita = ?, tipologia_attivita = ?, difficolta_tecnica = ?,
                    difficolta_fisica = ?, numero_massimo_partecipanti = ?, stato = ?
                WHERE id_attivita = ? AND id_organizzatore = ?
                """, dati.titolo(), dati.foto(), dati.descrizione(), dati.data(), dati.ora(),
                dati.luogo().indirizzo(), dati.luogo().citta(), dati.luogo().provincia(), costo, dati.durataMinuti(),
                dati.preferenzeSocialita().name(), accessibilita, dati.tipologiaAttivita(),
                dati.difficoltaTecnica().name(), dati.difficoltaFisica().name(), dati.numeroMassimoPartecipanti(),
                attivita.getStato().name(), attivita.getIdAttivita(), attivita.getIdOrganizzatore());
    }

    public void elimina(Long idAttivita) {
        CreazioneEntitaJdbc.modificaRiga(jdbc, "DELETE FROM attivita WHERE id_attivita = ?", Vincoli.id(idAttivita));
    }

    Attivita inserisci(Long idOrganizzatore, DatiAttivita dati) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Vincoli.id(idOrganizzatore);
        BigDecimal costo = validaDati(dati);
        String accessibilita = CreazioneEntitaJdbc.json(dati.caratteristicheAccessibilita());
        long id = CreazioneEntitaJdbc.inserisciConChiave(jdbc, "INSERT INTO identitaattivita () VALUES ()");
        Attivita attivita = new Attivita(id, idOrganizzatore, dati);
        CreazioneEntitaJdbc.inserisciRiga(jdbc, """
                INSERT INTO attivita (id_attivita, id_organizzatore, titolo, foto, descrizione, data, ora,
                    indirizzo, citta, provincia, costo, durata, preferenze_socialita,
                    caratteristiche_accessibilita, tipologia_attivita, difficolta_tecnica,
                    difficolta_fisica, numero_massimo_partecipanti, stato)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, idOrganizzatore, dati.titolo(), dati.foto(), dati.descrizione(), dati.data(), dati.ora(),
                dati.luogo().indirizzo(), dati.luogo().citta(), dati.luogo().provincia(), costo, dati.durataMinuti(),
                dati.preferenzeSocialita().name(), accessibilita, dati.tipologiaAttivita(),
                dati.difficoltaTecnica().name(), dati.difficoltaFisica().name(),
                dati.numeroMassimoPartecipanti(), attivita.getStato().name());
        return attivita;
    }

    private static BigDecimal validaDati(DatiAttivita dati) {
        Objects.requireNonNull(dati);
        CreazioneEntitaJdbc.testoSql(dati.titolo(), 50);
        CreazioneEntitaJdbc.testoSql(dati.foto(), 500);
        CreazioneEntitaJdbc.testoSql(dati.descrizione(), 500);
        CreazioneEntitaJdbc.testoSql(dati.luogo().indirizzo(), 100);
        CreazioneEntitaJdbc.testoSql(dati.luogo().citta(), 50);
        CreazioneEntitaJdbc.testoSql(dati.luogo().provincia(), 2);
        CreazioneEntitaJdbc.testoSql(dati.tipologiaAttivita(), 100);
        CreazioneEntitaJdbc.dataSql(dati.data());
        CreazioneEntitaJdbc.oraSql(dati.ora());
        BigDecimal costo;
        try {
            costo = dati.costo().setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Costo non rappresentabile esattamente in DECIMAL(10,2)", exception);
        }
        if (costo.precision() > 10) {
            throw new IllegalArgumentException("Costo non rappresentabile in DECIMAL(10,2)");
        }
        return costo;
    }

    private static Attivita mappa(ResultSet rs, int indice) throws SQLException {
        DatiAttivita dati = new DatiAttivita(rs.getString("titolo"), rs.getString("foto"),
                rs.getString("descrizione"), rs.getObject("data", LocalDate.class),
                rs.getObject("ora", LocalTime.class),
                new Luogo(rs.getString("indirizzo"), rs.getString("citta"), rs.getString("provincia")),
                rs.getBigDecimal("costo"), rs.getInt("durata"), Livello.valueOf(rs.getString("preferenze_socialita")),
                CreazioneEntitaJdbc.insiemeJson(rs.getString("caratteristiche_accessibilita")),
                rs.getString("tipologia_attivita"), Livello.valueOf(rs.getString("difficolta_tecnica")),
                Livello.valueOf(rs.getString("difficolta_fisica")), rs.getInt("numero_massimo_partecipanti"));
        return new Attivita(rs.getObject("id_attivita", Long.class), rs.getObject("id_organizzatore", Long.class),
                dati, StatoAttivita.valueOf(rs.getString("stato")));
    }
}
