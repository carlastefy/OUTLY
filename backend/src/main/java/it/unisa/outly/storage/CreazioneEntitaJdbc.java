package it.unisa.outly.storage;

import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.TipoEntita;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.DecisioneAmministrativa;
import it.unisa.outly.model.GruppoTemporaneo;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.Segnalazione;
import it.unisa.outly.model.Vincoli;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import javax.sql.DataSource;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class CreazioneEntitaJdbc implements CreazioneEntita {
    private static final DateTimeFormatter ORA_SQL = DateTimeFormatter.ofPattern("HH:mm:ss.SSSSSS", Locale.ROOT);
    private static final DateTimeFormatter DATA_ORA_SQL = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSSSSS", Locale.ROOT);
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final BiConsumer<TipoEntita, Long> registraInserimento;
    private final UtenteDao utenti;
    private final AttivitaDao attivita;
    private final RichiestaOrganizzatoreDao richieste;
    private final PrenotazioneDao prenotazioni;
    private final GruppoTemporaneoDao gruppi;
    private final SegnalazioneDao segnalazioni;

    public CreazioneEntitaJdbc(JdbcTemplate jdbc) {
        this(jdbc, (tipo, id) -> { });
    }

    public CreazioneEntitaJdbc(JdbcTemplate jdbc, BiConsumer<TipoEntita, Long> registraInserimento) {
        Objects.requireNonNull(jdbc);
        this.registraInserimento = Objects.requireNonNull(registraInserimento);
        utenti = new UtenteDao(jdbc);
        attivita = new AttivitaDao(jdbc);
        richieste = new RichiestaOrganizzatoreDao(jdbc);
        prenotazioni = new PrenotazioneDao(jdbc);
        gruppi = new GruppoTemporaneoDao(jdbc);
        segnalazioni = new SegnalazioneDao(jdbc);
    }

    @Override public Cliente creaCliente(DatiProfilo profilo) {
        Cliente creata = utenti.inserisciCliente(profilo);
        registraInserimento.accept(TipoEntita.UTENTE, creata.getIdUtente());
        return creata;
    }
    @Override public Attivita creaAttivita(Long idOrganizzatore, DatiAttivita dati) {
        Attivita creata = attivita.inserisci(idOrganizzatore, dati);
        registraInserimento.accept(TipoEntita.ATTIVITA, creata.getIdAttivita());
        return creata;
    }
    @Override public RichiestaOrganizzatore creaRichiestaOrganizzatore(
            Long idCliente, DatiEsercizio dati, LocalDateTime dataOra) {
        RichiestaOrganizzatore creata = richieste.inserisci(idCliente, dati, dataOra);
        registraInserimento.accept(TipoEntita.RICHIESTA_ORGANIZZATORE, creata.getIdRichiestaOrganizzatore());
        return creata;
    }
    @Override public Organizzatore creaOrganizzatore(Cliente cliente, RichiestaOrganizzatore richiesta) {
        Organizzatore creata = utenti.inserisciOrganizzatore(cliente, richiesta);
        registraInserimento.accept(TipoEntita.ABILITAZIONE, creata.getIdUtente());
        return creata;
    }
    @Override public Prenotazione creaPrenotazione(Long idCliente, Long idAttivita, LocalDateTime dataOra) {
        Prenotazione creata = prenotazioni.inserisci(idCliente, idAttivita, dataOra);
        registraInserimento.accept(TipoEntita.PRENOTAZIONE, creata.getIdPrenotazione());
        return creata;
    }
    @Override public GruppoTemporaneo creaGruppoTemporaneo(Long idAttivita) {
        GruppoTemporaneo creata = gruppi.inserisci(idAttivita);
        registraInserimento.accept(TipoEntita.GRUPPO_TEMPORANEO, creata.getIdGruppoTemporaneo());
        return creata;
    }
    @Override public Segnalazione creaSegnalazione(Long idSegnalante, Long idSegnalato,
            Long idAttivita, String descrizione, LocalDateTime dataOra) {
        Segnalazione creata = segnalazioni.inserisci(idSegnalante, idSegnalato, idAttivita, descrizione, dataOra);
        registraInserimento.accept(TipoEntita.SEGNALAZIONE, creata.getIdSegnalazione());
        return creata;
    }

    static void richiediTransazione(JdbcTemplate jdbc) {
        DataSource source = Objects.requireNonNull(jdbc.getDataSource());
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                || !TransactionSynchronizationManager.hasResource(source)) {
            throw new IllegalStateException("Transazione Spring JDBC scrivibile richiesta sul DataSource del DAO");
        }
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            if (!DataSourceUtils.isConnectionTransactional(DataSourceUtils.getTargetConnection(connection), source)
                    || connection.getAutoCommit()) {
                throw new IllegalStateException("Connessione JDBC non inclusa nella transazione del chiamante");
            }
            return null;
        });
    }

    static long inserisciConChiave(JdbcTemplate jdbc, String sql, Object... valori) {
        richiediTransazione(jdbc);
        GeneratedKeyHolder chiavi = new GeneratedKeyHolder();
        int righe = jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            try {
                lega(statement, valori);
                return statement;
            } catch (SQLException | RuntimeException exception) {
                statement.close();
                throw exception;
            }
        }, chiavi);
        if (righe != 1) { throw new DataRetrievalFailureException("INSERT senza singola riga creata"); }
        Number chiave = chiavi.getKey();
        if (chiave == null) { throw new DataRetrievalFailureException("Chiave generata assente"); }
        try {
            long id = new BigDecimal(chiave.toString()).longValueExact();
            if (id <= 0) { throw new ArithmeticException(); }
            return id;
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new DataRetrievalFailureException("Chiave generata non rappresentabile come ID Long positivo", exception);
        }
    }

    static void inserisciRiga(JdbcTemplate jdbc, String sql, Object... valori) {
        richiediTransazione(jdbc);
        int righe = jdbc.update(sql, statement -> lega(statement, valori));
        if (righe != 1) { throw new DataRetrievalFailureException("INSERT senza singola riga creata"); }
    }

    static void modificaRiga(JdbcTemplate jdbc, String sql, Object... valori) {
        richiediTransazione(jdbc);
        int righe = jdbc.update(sql, statement -> lega(statement, valori));
        if (righe != 1) { throw new DataRetrievalFailureException("UPDATE/DELETE senza singola riga corrispondente"); }
    }

    static List<Long> ids(Collection<Long> valori) {
        Objects.requireNonNull(valori);
        return valori.stream().map(Vincoli::id).distinct().sorted().toList();
    }

    static String segnaposti(int numero) {
        if (numero <= 0) { throw new IllegalArgumentException("Lista SQL vuota"); }
        return String.join(", ", java.util.Collections.nCopies(numero, "?"));
    }

    static void validaDecisione(DecisioneAmministrativa decisione) {
        if (decisione != null) {
            Vincoli.id(decisione.idAmministratore());
            textSql(decisione.motivazione());
            dataOraSql(decisione.dataOra());
        }
    }

    private static void lega(PreparedStatement statement, Object[] valori) throws SQLException {
        for (int i = 0; i < valori.length; i++) {
            Object valore = valori[i];
            int indice = i + 1;
            if (valore == null) { statement.setNull(indice, Types.VARCHAR); }
            else if (valore instanceof LocalDate data) { statement.setString(indice, dataSql(data).toString()); }
            else if (valore instanceof LocalTime ora) { statement.setString(indice, oraSql(ora).format(ORA_SQL)); }
            else if (valore instanceof LocalDateTime dataOra) { statement.setString(indice, dataOraSql(dataOra).format(DATA_ORA_SQL)); }
            else if (valore instanceof BigDecimal decimale) { statement.setBigDecimal(indice, decimale); }
            else if (valore instanceof Long id) { statement.setLong(indice, id); }
            else if (valore instanceof Integer intero) { statement.setInt(indice, intero); }
            else if (valore instanceof String testo) { statement.setString(indice, testo); }
            else { throw new IllegalArgumentException("Tipo di parametro JDBC non supportato"); }
        }
    }

    static <T> Optional<T> singolo(List<T> valori) {
        if (valori.size() > 1) { throw new DataRetrievalFailureException("Identificatore non univoco"); }
        return valori.stream().findFirst();
    }

    static String testoSql(String valore, int massimo) {
        Objects.requireNonNull(valore);
        for (int i = 0; i < valore.length(); i++) {
            char carattere = valore.charAt(i);
            if (Character.isHighSurrogate(carattere)) {
                if (i + 1 >= valore.length() || !Character.isLowSurrogate(valore.charAt(++i))) {
                    throw new IllegalArgumentException("Testo non rappresentabile in UTF-8");
                }
            } else if (Character.isLowSurrogate(carattere)) {
                throw new IllegalArgumentException("Testo non rappresentabile in UTF-8");
            }
        }
        if (valore.codePointCount(0, valore.length()) > massimo) {
            throw new IllegalArgumentException("Testo oltre la dimensione della colonna SQL");
        }
        return valore;
    }

    static String textSql(String valore) {
        testoSql(valore, 65535);
        if (valore.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new IllegalArgumentException("Testo oltre la dimensione in byte di TEXT");
        }
        return valore;
    }

    static LocalDate dataSql(LocalDate valore) {
        Objects.requireNonNull(valore);
        if (valore.getYear() < 1000 || valore.getYear() > 9999) {
            throw new IllegalArgumentException("Data fuori dall'intervallo SQL");
        }
        return valore;
    }

    static LocalTime oraSql(LocalTime valore) {
        Objects.requireNonNull(valore);
        if (valore.getNano() % 1000 != 0) {
            throw new IllegalArgumentException("Precisione non rappresentabile in SQL a sei decimali");
        }
        return valore;
    }

    static LocalDateTime dataOraSql(LocalDateTime valore) {
        Objects.requireNonNull(valore);
        dataSql(valore.toLocalDate());
        oraSql(valore.toLocalTime());
        return valore;
    }

    static String json(Set<String> valori) {
        valori.forEach(valore -> testoSql(valore, Integer.MAX_VALUE));
        return JSON.writeValueAsString(valori);
    }

    static Set<String> insiemeJson(String testo) {
        JsonNode array = JSON.readTree(Objects.requireNonNull(testo));
        if (array == null || !array.isArray()) {
            throw new DataRetrievalFailureException("Colonna JSON non contenente un array di stringhe");
        }
        Set<String> insieme = new LinkedHashSet<>();
        for (JsonNode elemento : array) {
            if (!elemento.isString() || elemento.asString().isEmpty() || !insieme.add(elemento.asString())) {
                throw new DataRetrievalFailureException("Colonna JSON non rappresentabile come insieme di stringhe");
            }
        }
        return insieme;
    }

    static DecisioneAmministrativa decisione(ResultSet rs) throws SQLException {
        Long id = rs.getObject("id_amministratore", Long.class);
        String motivazione = rs.getString("motivazione_decisione");
        LocalDateTime dataOra = rs.getObject("data_ora_decisione", LocalDateTime.class);
        if (id == null && motivazione == null && dataOra == null) { return null; }
        if (id == null || motivazione == null || dataOra == null) {
            throw new DataRetrievalFailureException("Decisione amministrativa incompleta");
        }
        return new DecisioneAmministrativa(id, motivazione, dataOra);
    }

    static void validaEsercizio(DatiEsercizio dati) {
        testoSql(dati.partitaIVA(), 20);
        testoSql(dati.nomeEsercizio(), 150);
        testoSql(dati.tipologiaEsercizio(), 100);
        testoSql(dati.indirizzoEsercizio(), 255);
        textSql(dati.descrizioneEsercizio());
        testoSql(dati.documentoGestioneEsercizio(), 500);
    }
}
