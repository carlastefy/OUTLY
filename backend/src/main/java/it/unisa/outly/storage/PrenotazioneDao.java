package it.unisa.outly.storage;

import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.StatoPrenotazione;
import it.unisa.outly.model.Vincoli;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public final class PrenotazioneDao {
    private static final RowMapper<Prenotazione> MAPPER = (rs, indice) -> new Prenotazione(
            rs.getObject("id_prenotazione", Long.class), rs.getObject("id_cliente", Long.class),
            rs.getObject("id_attivita", Long.class), rs.getObject("data_ora_prenotazione", LocalDateTime.class),
            StatoPrenotazione.valueOf(rs.getString("stato")));
    private final JdbcTemplate jdbc;

    public PrenotazioneDao(JdbcTemplate jdbc) { this.jdbc = Objects.requireNonNull(jdbc); }

    public Optional<Prenotazione> cercaPerId(Long idPrenotazione) {
        return CreazioneEntitaJdbc.singolo(jdbc.query("SELECT * FROM prenotazione WHERE id_prenotazione = ?",
                MAPPER, Vincoli.id(idPrenotazione)));
    }

    public List<Prenotazione> caricaTutti() {
        return jdbc.query("SELECT * FROM prenotazione ORDER BY id_prenotazione", MAPPER);
    }

    public List<Prenotazione> cercaPerAttivita(Long idAttivita) {
        return jdbc.query("SELECT * FROM prenotazione WHERE id_attivita = ? ORDER BY id_prenotazione",
                MAPPER, Vincoli.id(idAttivita));
    }

    public List<Prenotazione> cercaPerCliente(Long idCliente) {
        return jdbc.query("SELECT * FROM prenotazione WHERE id_cliente = ? ORDER BY id_prenotazione",
                MAPPER, Vincoli.id(idCliente));
    }

    public void aggiorna(Prenotazione prenotazione) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(prenotazione);
        CreazioneEntitaJdbc.dataOraSql(prenotazione.getDataOraPrenotazione());
        CreazioneEntitaJdbc.modificaRiga(jdbc, """
                UPDATE prenotazione SET data_ora_prenotazione = ?, stato = ?
                WHERE id_prenotazione = ? AND id_cliente = ? AND id_attivita = ?
                """, prenotazione.getDataOraPrenotazione(), prenotazione.getStato().name(),
                prenotazione.getIdPrenotazione(), prenotazione.getIdCliente(), prenotazione.getIdAttivita());
    }

    Prenotazione inserisci(Long idCliente, Long idAttivita, LocalDateTime dataOra) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Vincoli.id(idCliente);
        Vincoli.id(idAttivita);
        CreazioneEntitaJdbc.dataOraSql(dataOra);
        long id = CreazioneEntitaJdbc.inserisciConChiave(jdbc, """
                INSERT INTO prenotazione (id_cliente, id_attivita, data_ora_prenotazione, stato)
                VALUES (?, ?, ?, 'CONFERMATA')
                """, idCliente, idAttivita, dataOra);
        return new Prenotazione(id, idCliente, idAttivita, dataOra);
    }
}
