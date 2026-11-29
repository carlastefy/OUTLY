package it.unisa.outly.storage;

import it.unisa.outly.model.DecisioneAmministrativa;
import it.unisa.outly.model.Segnalazione;
import it.unisa.outly.model.StatoSegnalazione;
import it.unisa.outly.model.Vincoli;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public final class SegnalazioneDao {
    private static final RowMapper<Segnalazione> MAPPER = (rs, indice) -> new Segnalazione(
            rs.getObject("id_segnalazione", Long.class), rs.getObject("id_mittente", Long.class),
            rs.getObject("id_cliente_segnalato", Long.class), rs.getObject("id_attivita", Long.class),
            rs.getString("descrizione"), rs.getObject("data_ora_segnalazione", LocalDateTime.class),
            StatoSegnalazione.valueOf(rs.getString("stato")), CreazioneEntitaJdbc.decisione(rs));
    private final JdbcTemplate jdbc;

    public SegnalazioneDao(JdbcTemplate jdbc) { this.jdbc = Objects.requireNonNull(jdbc); }

    public Optional<Segnalazione> cercaPerId(Long idSegnalazione) {
        return CreazioneEntitaJdbc.singolo(jdbc.query("SELECT * FROM segnalazione WHERE id_segnalazione = ?",
                MAPPER, Vincoli.id(idSegnalazione)));
    }

    public List<Segnalazione> caricaTutti() {
        return jdbc.query("SELECT * FROM segnalazione ORDER BY id_segnalazione", MAPPER);
    }

    public void aggiorna(Segnalazione segnalazione) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(segnalazione);
        DecisioneAmministrativa decisione = segnalazione.getDecisione().orElse(null);
        CreazioneEntitaJdbc.validaDecisione(decisione);
        CreazioneEntitaJdbc.modificaRiga(jdbc, """
                UPDATE segnalazione SET stato = ?, id_amministratore = ?, motivazione_decisione = ?,
                    data_ora_decisione = ? WHERE id_segnalazione = ? AND id_mittente = ?
                    AND id_cliente_segnalato = ? AND id_attivita = ?
                """, segnalazione.getStato().name(), decisione == null ? null : decisione.idAmministratore(),
                decisione == null ? null : decisione.motivazione(), decisione == null ? null : decisione.dataOra(),
                segnalazione.getIdSegnalazione(), segnalazione.getIdSegnalante(), segnalazione.getIdSegnalato(),
                segnalazione.getIdAttivita());
    }

    Segnalazione inserisci(Long idSegnalante, Long idSegnalato, Long idAttivita,
            String descrizione, LocalDateTime dataOra) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Vincoli.id(idSegnalante);
        Vincoli.id(idSegnalato);
        Vincoli.id(idAttivita);
        if (idSegnalante.equals(idSegnalato)) {
            throw new IllegalArgumentException("Non puoi segnalare te stesso");
        }
        Vincoli.testo(descrizione, 1, Integer.MAX_VALUE);
        CreazioneEntitaJdbc.textSql(descrizione);
        CreazioneEntitaJdbc.dataOraSql(dataOra);
        long id = CreazioneEntitaJdbc.inserisciConChiave(jdbc, """
                INSERT INTO segnalazione (descrizione, stato, id_attivita, id_mittente, id_cliente_segnalato,
                    data_ora_segnalazione, id_amministratore, motivazione_decisione, data_ora_decisione)
                VALUES (?, 'DA_ESAMINARE', ?, ?, ?, ?, NULL, NULL, NULL)
                """, descrizione, idAttivita, idSegnalante, idSegnalato, dataOra);
        return new Segnalazione(id, idSegnalante, idSegnalato, idAttivita, descrizione, dataOra);
    }
}
