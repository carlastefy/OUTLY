package it.unisa.outly.storage;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.RunnerOperazioni;
import java.lang.reflect.InvocationTargetException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

public final class RunnerOperazioniJdbc implements RunnerOperazioni {
    private final PlatformTransactionManager gestore;
    private final CaricatoreContestoJdbc caricatore;
    private final LockOperazioniJdbc lock;
    private final FlushContestoJdbc flush;
    private final Clock orologio;
    private final Cataloghi cataloghi;
    private final DataSource source;

    public RunnerOperazioniJdbc(PlatformTransactionManager gestore, CaricatoreContestoJdbc caricatore,
            LockOperazioniJdbc lock, FlushContestoJdbc flush, Clock orologio, Cataloghi cataloghi) {
        this.gestore = Objects.requireNonNull(gestore);
        this.caricatore = Objects.requireNonNull(caricatore);
        this.lock = Objects.requireNonNull(lock);
        this.flush = Objects.requireNonNull(flush);
        this.orologio = Objects.requireNonNull(orologio);
        this.cataloghi = Objects.requireNonNull(cataloghi);
        source = Objects.requireNonNull(caricatore.jdbc().getDataSource());
        if (!(gestore instanceof DataSourceTransactionManager jdbc) || jdbc.getDataSource() != source) {
            throw new IllegalArgumentException("Gestore JDBC e DataSource dei DAO devono coincidere");
        }
    }

    @Override public <T> T esegui(PianoOperazione piano, Function<ContestoOperazione, T> operazione) {
        Objects.requireNonNull(piano);
        Objects.requireNonNull(operazione);
        if (TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isSynchronizationActive()
                || TransactionSynchronizationManager.hasResource(source)) {
            throw new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE);
        }
        EsitoRipristino ripristino = new EsitoRipristino();
        try (Connection connection = source.getConnection(); Sessione sessione = new Sessione(connection, ripristino)) {
            ConnectionHolder holder = new ConnectionHolder(connection);
            TransactionSynchronizationManager.bindResource(source, holder);
            try {
                TransactionTemplate tx = new TransactionTemplate(gestore);
                tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
                tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
                tx.setReadOnly(false);
                tx.setTimeout(10);
                return tx.execute(status -> {
                    if (TransactionSynchronizationManager.getResource(source) != holder
                            || !holder.hasTimeout()) { throw indisponibile(); }
                    controllaConnessione(connection);
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override public void beforeCommit(boolean readOnly) { sessione.scadenza(holder); }
                        @Override public void afterCompletion(int stato) {
                            if (stato == TransactionSynchronization.STATUS_UNKNOWN) { sessione.scarta(); }
                        }
                    });
                    StatoPersistenza stato = caricatore.carica(piano, cataloghi);
                    try {
                        lock.bloccaERivalida(piano, stato);
                        sessione.scadenza(holder);
                        LocalDateTime adesso = LocalDateTime.now(orologio).truncatedTo(ChronoUnit.MICROS);
                        stato.avvia(adesso, caricatore.creazioni(stato));
                        T risultato = operazione.apply(stato.contesto());
                        sessione.scadenza(holder);
                        flush.salva(stato);
                        sessione.scadenza(holder);
                        return risultato;
                    } finally { stato.chiudi(); }
                });
            } finally {
                if (TransactionSynchronizationManager.getResource(source) != holder) {
                    sessione.scarta();
                    throw indisponibile();
                }
                TransactionSynchronizationManager.unbindResource(source);
            }
        } catch (SQLException e) {
            throw indisponibile();
        } catch (RuntimeException e) {
            if (ripristino.fallimento != null) {
                EccezioneApplicativa tecnico = indisponibile();
                tecnico.addSuppressed(e);
                if (ripristino.fallimento != e) { tecnico.addSuppressed(ripristino.fallimento); }
                throw tecnico;
            }
            throw VincoliSql.traduci(e);
        }
    }

    private static void controllaConnessione(Connection connection) {
        try {
            if (connection.getAutoCommit() || connection.getTransactionIsolation() != Connection.TRANSACTION_READ_COMMITTED
                    || connection.isReadOnly()) { throw indisponibile(); }
        } catch (SQLException e) { throw indisponibile(); }
    }

    private static EccezioneApplicativa indisponibile() {
        return new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE);
    }

    private static final class EsitoRipristino {
        private Exception fallimento;
    }

    private static final class Sessione implements AutoCloseable {
        private final Connection connection;
        private final EsitoRipristino ripristino;
        private final int reteOriginale;
        private final int isolamentoOriginale;
        private final boolean solaLetturaOriginale;
        private Long innodbOriginale;
        private Long metadataOriginale;
        private boolean scartata;

        private Sessione(Connection connection, EsitoRipristino ripristino) throws SQLException {
            this.connection = connection;
            this.ripristino = ripristino;
            reteOriginale = connection.getNetworkTimeout();
            isolamentoOriginale = connection.getTransactionIsolation();
            solaLetturaOriginale = connection.isReadOnly();
            try {
                verificaDriver(connection);
                if (!connection.getAutoCommit() || solaLetturaOriginale) { throw indisponibile(); }
                connection.setNetworkTimeout(Runnable::run, 10000);
                if (connection.getNetworkTimeout() != 10000) { throw indisponibile(); }
                long[] valori = leggi();
                innodbOriginale = valori[0]; metadataOriginale = valori[1];
                imposta(Math.min(5, innodbOriginale), Math.min(5, metadataOriginale));
                valori = leggi();
                if (valori[0] > 5 || valori[1] > 5 || valori[0] < 1 || valori[1] < 1) { throw indisponibile(); }
            } catch (SQLException | RuntimeException e) {
                try { close(); } catch (SQLException | RuntimeException erroreRipristino) { scarta(); }
                throw e;
            }
        }

        private void scadenza(ConnectionHolder holder) {
            long residuo = holder.getTimeToLiveInMillis();
            try {
                int millis = (int) Math.min(10000L, Math.max(1L, residuo));
                connection.setNetworkTimeout(Runnable::run, millis);
                if (connection.getNetworkTimeout() != millis) { throw indisponibile(); }
            } catch (SQLException e) { throw indisponibile(); }
        }

        private long[] leggi() throws SQLException {
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(5);
                try (ResultSet rs = statement.executeQuery("SELECT @@SESSION.innodb_lock_wait_timeout, @@SESSION.lock_wait_timeout")) {
                    if (!rs.next()) { throw indisponibile(); }
                    long[] valori = {rs.getLong(1), rs.getLong(2)};
                    if (rs.wasNull() || valori[0] < 1 || valori[1] < 1 || rs.next()) { throw indisponibile(); }
                    return valori;
                }
            }
        }

        private void imposta(long innodb, long metadata) throws SQLException {
            if (innodb < 1 || metadata < 1) { throw indisponibile(); }
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(5);
                statement.execute("SET SESSION innodb_lock_wait_timeout = " + innodb);
                statement.execute("SET SESSION lock_wait_timeout = " + metadata);
            }
        }

        @Override public void close() throws SQLException {
            if (scartata) { return; }
            try {
                connection.setNetworkTimeout(Runnable::run, 5000);
                if (!connection.getAutoCommit()) { connection.rollback(); connection.setAutoCommit(true); }
                if (innodbOriginale != null && metadataOriginale != null) {
                    imposta(innodbOriginale, metadataOriginale);
                    long[] letti = leggi();
                    if (letti[0] != innodbOriginale || letti[1] != metadataOriginale) { throw indisponibile(); }
                }
                connection.setTransactionIsolation(isolamentoOriginale);
                connection.setReadOnly(solaLetturaOriginale);
                connection.setNetworkTimeout(Runnable::run, reteOriginale);
                if (connection.getTransactionIsolation() != isolamentoOriginale
                        || connection.isReadOnly() != solaLetturaOriginale
                        || connection.getNetworkTimeout() != reteOriginale) { throw indisponibile(); }
            } catch (SQLException | RuntimeException e) {
                ripristino.fallimento = e;
                scarta();
                throw e;
            }
        }

        private void scarta() {
            scartata = true;
            try {
                Object fisica = connection.unwrap(Class.forName("com.mysql.cj.jdbc.JdbcConnection"));
                invoca("com.mysql.cj.jdbc.JdbcConnection", fisica, "abortInternal");
            } catch (ReflectiveOperationException | SQLException | RuntimeException e) {
                try { connection.abort(Runnable::run); } catch (SQLException ignorata) { }
            }
        }

        private static void verificaDriver(Connection connection) {
            try {
                Object mysql = connection.unwrap(Class.forName("com.mysql.cj.jdbc.JdbcConnection"));
                if (!mysql.getClass().getName().equals("com.mysql.cj.jdbc.ConnectionImpl")) { throw indisponibile(); }
                Object proprieta = invoca("com.mysql.cj.MysqlConnection", mysql, "getPropertySet");
                if (!Boolean.FALSE.equals(booleano(proprieta, "useAffectedRows"))
                        || !Boolean.TRUE.equals(booleano(proprieta, "enableQueryTimeouts"))
                        || !Boolean.FALSE.equals(booleano(proprieta, "autoReconnect"))
                        || !Boolean.FALSE.equals(booleano(proprieta, "autoReconnectForPools"))) {
                    throw indisponibile();
                }
                Object sessione = invoca("com.mysql.cj.MysqlConnection", mysql, "getSession");
                Object server = invoca("com.mysql.cj.Session", sessione, "getServerSession");
                long flags = ((Number) invoca("com.mysql.cj.protocol.ServerSession", server, "getClientParam")).longValue();
                int foundRows = Class.forName("com.mysql.cj.protocol.a.NativeServerSession")
                        .getField("CLIENT_FOUND_ROWS").getInt(null);
                if ((flags & foundRows) == 0) { throw indisponibile(); }
            } catch (ReflectiveOperationException | SQLException | LinkageError e) { throw indisponibile(); }
        }

        private static Object booleano(Object proprieta, String nome) throws ReflectiveOperationException {
            Object valore = Class.forName("com.mysql.cj.conf.PropertySet")
                    .getMethod("getBooleanProperty", String.class).invoke(proprieta, nome);
            return invoca("com.mysql.cj.conf.RuntimeProperty", valore, "getValue");
        }

        private static Object invoca(String interfaccia, Object target, String metodo)
                throws ReflectiveOperationException {
            try { return Class.forName(interfaccia).getMethod(metodo).invoke(target); }
            catch (InvocationTargetException e) { throw e; }
        }
    }
}
