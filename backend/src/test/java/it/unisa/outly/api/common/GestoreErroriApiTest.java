package it.unisa.outly.api.common;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GestoreErroriApiTest {
    @Test
    void unexpectedErrorLogsCauseWithoutSensitiveMessages() {
        Logger logger = (Logger) LoggerFactory.getLogger(GestoreErroriApi.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            SQLException cause = new SQLException("password=DO_NOT_LOG body=PRIVATE", "28000", 1045);
            var response = new GestoreErroriApi().imprevisto(new RuntimeException("SECRET", cause));
            assertEquals(500, response.getStatusCode().value());
            assertEquals(1, appender.list.size());
            String message = appender.list.get(0).getFormattedMessage();
            assertTrue(message.contains("java.sql.SQLException"));
            assertTrue(message.contains("28000"));
            assertTrue(message.contains("1045"));
            assertFalse(message.contains("DO_NOT_LOG"));
            assertFalse(message.contains("PRIVATE"));
            assertFalse(message.contains("SECRET"));
            assertNull(appender.list.get(0).getThrowableProxy());
        } finally { logger.detachAppender(appender); }
    }
}
