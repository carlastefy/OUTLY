package it.unisa.outly.storage;

import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DecisioneAmministrativa;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.StatoRichiestaOrganizzatore;
import it.unisa.outly.model.Vincoli;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public final class RichiestaOrganizzatoreDao {
    private static final RowMapper<RichiestaOrganizzatore> MAPPER = RichiestaOrganizzatoreDao::mappa;
    private final JdbcTemplate jdbc;

    public RichiestaOrganizzatoreDao(JdbcTemplate jdbc) { this.jdbc = Objects.requireNonNull(jdbc); }

    public Optional<RichiestaOrganizzatore> cercaPerId(Long idRichiesta) {
        return CreazioneEntitaJdbc.singolo(jdbc.query(
                "SELECT * FROM richiestaorganizzatore WHERE id_richiesta_organizzatore = ?",
                MAPPER, Vincoli.id(idRichiesta)));
    }

    public List<RichiestaOrganizzatore> caricaTutti() {
        return jdbc.query("SELECT * FROM richiestaorganizzatore ORDER BY id_richiesta_organizzatore", MAPPER);
    }

    public List<RichiestaOrganizzatore> cercaPerCliente(Long idCliente) {
        return jdbc.query("""
                SELECT * FROM richiestaorganizzatore WHERE id_cliente = ? ORDER BY id_richiesta_organizzatore
                """, MAPPER, Vincoli.id(idCliente));
    }

    public void aggiorna(RichiestaOrganizzatore richiesta) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(richiesta);
        richiesta.getDatiEsercizio().ifPresent(CreazioneEntitaJdbc::validaEsercizio);
        DecisioneAmministrativa decisione = richiesta.getDecisione().orElse(null);
        CreazioneEntitaJdbc.validaDecisione(decisione);
        CreazioneEntitaJdbc.modificaRiga(jdbc, """
                UPDATE richiestaorganizzatore SET nome_esercizio = ?, tipologia_esercizio = ?, indirizzo = ?,
                    partita_iva = ?, descrizione_esercizio = ?, documento = ?, stato = ?,
                    id_amministratore = ?, motivazione_decisione = ?, data_ora_decisione = ?
                WHERE id_richiesta_organizzatore = ? AND id_cliente = ?
                """, richiesta.getNomeEsercizio(), richiesta.getTipologiaEsercizio(), richiesta.getIndirizzo(),
                richiesta.getPartitaIVA(), richiesta.getDescrizioneEsercizio(), richiesta.getDocumento(),
                richiesta.getStato().name(), decisione == null ? null : decisione.idAmministratore(),
                decisione == null ? null : decisione.motivazione(), decisione == null ? null : decisione.dataOra(),
                richiesta.getIdRichiestaOrganizzatore(), richiesta.getIdCliente());
    }

    RichiestaOrganizzatore inserisci(Long idCliente, DatiEsercizio dati, LocalDateTime dataOra) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Vincoli.id(idCliente);
        Objects.requireNonNull(dati);
        CreazioneEntitaJdbc.validaEsercizio(dati);
        CreazioneEntitaJdbc.dataOraSql(dataOra);
        long id = CreazioneEntitaJdbc.inserisciConChiave(jdbc, """
                INSERT INTO richiestaorganizzatore (id_cliente, nome_esercizio, tipologia_esercizio,
                    indirizzo, partita_iva, descrizione_esercizio, documento, data_ora_richiesta,
                    stato, id_amministratore, motivazione_decisione, data_ora_decisione)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'IN_ATTESA_DI_VERIFICA', NULL, NULL, NULL)
                """, idCliente, dati.nomeEsercizio(), dati.tipologiaEsercizio(), dati.indirizzoEsercizio(),
                dati.partitaIVA(), dati.descrizioneEsercizio(), dati.documentoGestioneEsercizio(), dataOra);
        return new RichiestaOrganizzatore(id, idCliente, dati, dataOra);
    }

    private static RichiestaOrganizzatore mappa(ResultSet rs, int indice) throws SQLException {
        String[] campi = {rs.getString("partita_iva"), rs.getString("nome_esercizio"),
            rs.getString("tipologia_esercizio"), rs.getString("indirizzo"),
            rs.getString("descrizione_esercizio"), rs.getString("documento")};
        DatiEsercizio dati = null;
        if (!Arrays.stream(campi).allMatch(Objects::isNull)) {
            if (Arrays.stream(campi).anyMatch(Objects::isNull)) {
                throw new DataRetrievalFailureException("Dati esercizio parzialmente oscurati");
            }
            dati = new DatiEsercizio(campi[0], campi[1], campi[2], campi[3], campi[4], campi[5]);
        }
        return new RichiestaOrganizzatore(rs.getObject("id_richiesta_organizzatore", Long.class),
                rs.getObject("id_cliente", Long.class), dati, rs.getObject("data_ora_richiesta", LocalDateTime.class),
                StatoRichiestaOrganizzatore.valueOf(rs.getString("stato")), CreazioneEntitaJdbc.decisione(rs));
    }
}
