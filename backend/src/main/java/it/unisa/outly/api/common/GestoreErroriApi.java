package it.unisa.outly.api.common;

import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.EccezioneApplicativa;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(basePackages = "it.unisa.outly.api")
public final class GestoreErroriApi {
    private static final Logger LOG = LoggerFactory.getLogger(GestoreErroriApi.class);
    @ExceptionHandler(EccezioneApplicativa.class)
    public ResponseEntity<ErroreApi> applicativa(EccezioneApplicativa errore) {
        return switch (errore.getCodice()) {
            case DATI_NON_VALIDI -> risposta(400, errore.getCodice(), "Dati non validi.", "Controlla i campi inseriti.");
            case NON_AUTENTICATO -> risposta(401, errore.getCodice(), "Accesso richiesto.", "Accedi nuovamente.");
            case VIETATO -> risposta(403, errore.getCodice(), "Operazione non consentita.", "Verifica i permessi del tuo account.");
            case NON_TROVATO -> risposta(404, errore.getCodice(), "Risorsa non disponibile.", "Aggiorna la schermata.");
            case CONFLITTO -> risposta(409, errore.getCodice(), "Operazione incompatibile con lo stato corrente.", "Aggiorna i dati e verifica i vincoli.");
            case INTEGRAZIONE_NON_DISPONIBILE -> risposta(503, errore.getCodice(), "Servizio dati non disponibile.", "Riprova piu tardi.");
        };
    }
    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class, HandlerMethodValidationException.class})
    public ResponseEntity<ErroreApi> datiNonValidi(Exception errore) {
        return applicativa(new EccezioneApplicativa(CodiceErrore.DATI_NON_VALIDI));
    }
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErroreApi> conflitto(IllegalStateException errore) {
        return applicativa(new EccezioneApplicativa(CodiceErrore.CONFLITTO));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroreApi> imprevisto(Exception errore) {
        // Never log exception messages/bodies: JDBC errors can contain credentials or SQL values.
        StringBuilder diagnosi = new StringBuilder();
        Throwable causa = errore;
        for (int livello = 0; causa != null && livello < 8; livello++) {
            if (livello > 0) { diagnosi.append(" <- "); }
            diagnosi.append(causa.getClass().getName());
            if (causa instanceof SQLException sql) {
                String stato = sql.getSQLState();
                diagnosi.append(" SQLState=").append(stato != null && stato.matches("[A-Z0-9]{5}") ? stato : "unknown")
                        .append(" vendor=").append(sql.getErrorCode());
            }
            StackTraceElement[] traccia = causa.getStackTrace();
            if (traccia.length > 0) {
                diagnosi.append(" at ").append(traccia[0].getClassName()).append(":").append(traccia[0].getLineNumber());
            }
            causa = causa.getCause();
        }
        LOG.error("Unexpected API failure: {}", diagnosi);
        return ResponseEntity.status(500).body(new ErroreApi("ERRORE_INTERNO", "Operazione non completata.", "Riprova piu tardi."));
    }
    private ResponseEntity<ErroreApi> risposta(int stato, CodiceErrore codice, String messaggio, String azione) {
        return ResponseEntity.status(stato).body(new ErroreApi(codice.name(), messaggio, azione));
    }
}
