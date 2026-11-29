package it.unisa.outly.storage;

import it.unisa.outly.model.Amministratore;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.Livello;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.PreferenzeCliente;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.StatoRichiestaOrganizzatore;
import it.unisa.outly.model.UtenteRegistrato;
import it.unisa.outly.model.Vincoli;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public final class UtenteDao {
    private static final String SELECT = """
            SELECT u.*, c.id_utente AS id_cliente, c.grado_affidabilita, c.interessi,
                   c.preferenze_socialita, c.caratteristiche_accessibilita,
                   a.id_utente AS id_amministratore_profilo,
                   o.id_abilitazione, o.partita_iva, o.nome_esercizio, o.tipologia_esercizio,
                   o.indirizzo_esercizio, o.descrizione_esercizio, o.documento_gestione_esercizio,
                   o.id_richiesta_organizzatore
            FROM utenteregistrato u
            LEFT JOIN cliente c ON c.id_utente = u.id_utente
            LEFT JOIN amministratore a ON a.id_utente = u.id_utente
            LEFT JOIN organizzatore o ON o.id_utente = c.id_utente
            """;
    private static final RowMapper<UtenteRegistrato> MAPPER = UtenteDao::mappa;
    private final JdbcTemplate jdbc;

    public UtenteDao(JdbcTemplate jdbc) { this.jdbc = Objects.requireNonNull(jdbc); }

    public Optional<UtenteRegistrato> cercaPerId(Long idUtente) {
        return CreazioneEntitaJdbc.singolo(jdbc.query(SELECT + " WHERE u.id_utente = ?", MAPPER, Vincoli.id(idUtente)));
    }

    public Optional<UtenteRegistrato> cercaPerEmail(String email) {
        return CreazioneEntitaJdbc.singolo(jdbc.query(SELECT + " WHERE u.email = ?", MAPPER, Objects.requireNonNull(email)));
    }

    public List<UtenteRegistrato> caricaTutti() { return jdbc.query(SELECT + " ORDER BY u.id_utente", MAPPER); }

    public List<UtenteRegistrato> cercaPerIds(Collection<Long> idUtenti) {
        List<Long> ids = CreazioneEntitaJdbc.ids(idUtenti);
        if (ids.isEmpty()) { return List.of(); }
        return jdbc.query(SELECT + " WHERE u.id_utente IN (" + CreazioneEntitaJdbc.segnaposti(ids.size())
                + ") ORDER BY u.id_utente", MAPPER, ids.toArray());
    }

    public Optional<UtenteRegistrato> cercaPerPartitaIva(String partitaIva) {
        return CreazioneEntitaJdbc.singolo(jdbc.query(SELECT + " WHERE o.partita_iva = ?",
                MAPPER, Objects.requireNonNull(partitaIva)));
    }

    public void aggiorna(UtenteRegistrato utente) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(utente);
        DatiProfilo profilo = utente.getDatiProfilo();
        validaProfilo(profilo);
        String interessi = null;
        String accessibilita = null;
        if (utente instanceof Cliente cliente) {
            interessi = CreazioneEntitaJdbc.json(cliente.getInteressi());
            accessibilita = CreazioneEntitaJdbc.json(cliente.getCaratteristicheAccessibilita());
        }
        CreazioneEntitaJdbc.modificaRiga(jdbc, """
                UPDATE utenteregistrato SET email = ?, nome = ?, cognome = ?, password = ?, numero_telefono = ?
                WHERE id_utente = ?
                """, profilo.email(), profilo.nome(), profilo.cognome(), profilo.passwordCodificata(),
                profilo.telefono(), utente.getIdUtente());
        if (utente instanceof Cliente cliente) {
            CreazioneEntitaJdbc.modificaRiga(jdbc, """
                    UPDATE cliente SET grado_affidabilita = ?, interessi = ?, preferenze_socialita = ?,
                        caratteristiche_accessibilita = ? WHERE id_utente = ?
                    """, cliente.getGradoAffidabilita(), interessi,
                    cliente.getPreferenzeSocialita() == null ? null : cliente.getPreferenzeSocialita().name(),
                    accessibilita, cliente.getIdUtente());
        }
    }

    public void elimina(Long idUtente) {
        CreazioneEntitaJdbc.modificaRiga(jdbc, "DELETE FROM utenteregistrato WHERE id_utente = ?", Vincoli.id(idUtente));
    }

    private static void validaProfilo(DatiProfilo profilo) {
        Objects.requireNonNull(profilo);
        CreazioneEntitaJdbc.testoSql(profilo.nome(), 100);
        CreazioneEntitaJdbc.testoSql(profilo.cognome(), 100);
        CreazioneEntitaJdbc.testoSql(profilo.email(), 255);
        CreazioneEntitaJdbc.testoSql(profilo.passwordCodificata(), 512);
        CreazioneEntitaJdbc.testoSql(profilo.telefono(), 30);
    }

    Cliente inserisciCliente(DatiProfilo profilo) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        validaProfilo(profilo);
        long id = CreazioneEntitaJdbc.inserisciConChiave(jdbc, "INSERT INTO identitautente () VALUES ()");
        Cliente cliente = new Cliente(id, profilo);
        CreazioneEntitaJdbc.inserisciRiga(jdbc, """
                INSERT INTO utenteregistrato (id_utente, email, nome, cognome, password, numero_telefono)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, profilo.email(), profilo.nome(), profilo.cognome(), profilo.passwordCodificata(), profilo.telefono());
        CreazioneEntitaJdbc.inserisciRiga(jdbc, """
                INSERT INTO cliente (id_utente, grado_affidabilita, interessi,
                                     preferenze_socialita, caratteristiche_accessibilita)
                VALUES (?, ?, ?, ?, ?)
                """, id, cliente.getGradoAffidabilita(), CreazioneEntitaJdbc.json(cliente.getInteressi()),
                null, CreazioneEntitaJdbc.json(cliente.getCaratteristicheAccessibilita()));
        return cliente;
    }

    Organizzatore inserisciOrganizzatore(Cliente cliente, RichiestaOrganizzatore richiesta) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(cliente);
        Objects.requireNonNull(richiesta);
        Vincoli.stato(!(cliente instanceof Organizzatore));
        Vincoli.stato(cliente.getIdUtente().equals(richiesta.getIdCliente()));
        Vincoli.stato(richiesta.getStato() == StatoRichiestaOrganizzatore.APPROVATA);
        DatiEsercizio dati = richiesta.getDatiEsercizio()
                .orElseThrow(() -> new IllegalStateException("Dati esercizio assenti"));
        CreazioneEntitaJdbc.validaEsercizio(dati);
        new RichiestaOrganizzatoreDao(jdbc).aggiorna(richiesta);
        long idAbilitazione = CreazioneEntitaJdbc.inserisciConChiave(jdbc, """
                INSERT INTO organizzatore (id_utente, partita_iva, nome_esercizio, tipologia_esercizio,
                    indirizzo_esercizio, descrizione_esercizio, documento_gestione_esercizio,
                    id_richiesta_organizzatore)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, cliente.getIdUtente(), dati.partitaIVA(), dati.nomeEsercizio(), dati.tipologiaEsercizio(),
                dati.indirizzoEsercizio(), dati.descrizioneEsercizio(), dati.documentoGestioneEsercizio(),
                richiesta.getIdRichiestaOrganizzatore());
        return Organizzatore.daCliente(cliente, idAbilitazione, richiesta);
    }

    private static UtenteRegistrato mappa(ResultSet rs, int indice) throws SQLException {
        Long id = rs.getObject("id_utente", Long.class);
        DatiProfilo profilo = new DatiProfilo(rs.getString("nome"), rs.getString("cognome"),
                rs.getString("email"), rs.getString("password"), rs.getString("numero_telefono"));
        boolean amministratore = rs.getObject("id_amministratore_profilo", Long.class) != null;
        boolean cliente = rs.getObject("id_cliente", Long.class) != null;
        if (amministratore == cliente) {
            throw new DataRetrievalFailureException("Profilo privo di sottotipo univoco");
        }
        if (amministratore) { return new Amministratore(id, profilo); }
        String socialita = rs.getString("preferenze_socialita");
        PreferenzeCliente preferenze = new PreferenzeCliente(
                CreazioneEntitaJdbc.insiemeJson(rs.getString("interessi")),
                socialita == null ? null : Livello.valueOf(socialita),
                CreazioneEntitaJdbc.insiemeJson(rs.getString("caratteristiche_accessibilita")));
        int affidabilita = rs.getInt("grado_affidabilita");
        Long abilitazione = rs.getObject("id_abilitazione", Long.class);
        if (abilitazione == null) { return new Cliente(id, profilo, preferenze, affidabilita); }
        DatiEsercizio esercizio = new DatiEsercizio(rs.getString("partita_iva"), rs.getString("nome_esercizio"),
                rs.getString("tipologia_esercizio"), rs.getString("indirizzo_esercizio"),
                rs.getString("descrizione_esercizio"), rs.getString("documento_gestione_esercizio"));
        return new Organizzatore(id, profilo, preferenze, affidabilita, abilitazione, esercizio,
                rs.getObject("id_richiesta_organizzatore", Long.class));
    }
}
