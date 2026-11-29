package it.unisa.outly.storage;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CreazioneEntitaJdbcTransactionTest {
    private final AtomicBoolean autoCommit = new AtomicBoolean(true);
    private JdbcTemplate jdbc;
    private TransactionTemplate transaction;

    @BeforeEach
    void prepareTransaction() throws SQLException {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.getAutoCommit()).thenAnswer(invocation -> autoCommit.get());
        when(connection.getTransactionIsolation()).thenReturn(Connection.TRANSACTION_READ_COMMITTED);
        doAnswer(invocation -> {
            autoCommit.set(invocation.getArgument(0));
            return null;
        }).when(connection).setAutoCommit(anyBoolean());
        jdbc = new JdbcTemplate(source);
        transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
    }

    @Test
    void acceptsConnectionWrappedByJdbcTemplateInWritableTransaction() {
        transaction.executeWithoutResult(status ->
                assertDoesNotThrow(() -> CreazioneEntitaJdbc.richiediTransazione(jdbc)));
    }

    @Test
    void rejectsMissingTransaction() {
        assertThrows(IllegalStateException.class, () -> CreazioneEntitaJdbc.richiediTransazione(jdbc));
    }

    @Test
    void rejectsReadOnlyTransaction() {
        transaction.setReadOnly(true);
        transaction.executeWithoutResult(status ->
                assertThrows(IllegalStateException.class, () -> CreazioneEntitaJdbc.richiediTransazione(jdbc)));
    }

    @Test
    void rejectsAutoCommitEnabledInsideTransaction() {
        transaction.executeWithoutResult(status -> {
            autoCommit.set(true);
            try {
                assertThrows(IllegalStateException.class, () -> CreazioneEntitaJdbc.richiediTransazione(jdbc));
            } finally {
                autoCommit.set(false);
            }
        });
    }
}
