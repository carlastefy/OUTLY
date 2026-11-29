package it.unisa.outly.storage;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.GruppoTemporaneo;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.Segnalazione;
import it.unisa.outly.model.UtenteRegistrato;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.TransactionException;

public final class VincoliSql {
    private static final Set<String> COLLISIONI = Set.of("uq_utente_email", "uq_organizzatore_partita_iva",
            "uq_richiesta_pendente", "uq_prenotazione_cliente_attivita", "uq_gruppo_attivita",
            "uq_organizzatore_richiesta");
    private static final Pattern CHIAVE = Pattern.compile("for key ['`]([^'`]+)['`]");

    private VincoliSql() { }

    static <T> T lettura(Supplier<T> azione) {
        try { return azione.get(); }
        catch (RuntimeException e) {
            if (e instanceof DataAccessException) { throw e; }
            throw new DataRetrievalFailureException("Dati persistiti incompatibili", e);
        }
    }

    static void input(Runnable azione) {
        try { azione.run(); }
        catch (IllegalArgumentException | ArithmeticException | DateTimeException e) {
            throw new EccezioneApplicativa(CodiceErrore.DATI_NON_VALIDI);
        }
    }

    static void profilo(DatiProfilo p) {
        CreazioneEntitaJdbc.testoSql(p.nome(), 100);
        CreazioneEntitaJdbc.testoSql(p.cognome(), 100);
        CreazioneEntitaJdbc.testoSql(p.email(), 255);
        CreazioneEntitaJdbc.testoSql(p.passwordCodificata(), 512);
        CreazioneEntitaJdbc.testoSql(p.telefono(), 30);
        String[] parti = p.passwordCodificata().split("\\$", -1);
        if (parti.length != 4 || !parti[0].equals("pbkdf2-sha256")) {
            throw new IllegalArgumentException("Credenziale persistita incompatibile");
        }
        int iterazioni = Integer.parseInt(parti[1]);
        byte[] sale = java.util.Base64.getDecoder().decode(parti[2]);
        byte[] hash = java.util.Base64.getDecoder().decode(parti[3]);
        try {
            if (iterazioni < 100000 || iterazioni > 2000000 || sale.length < 16
                    || sale.length > 64 || hash.length != 32) {
                throw new IllegalArgumentException("Credenziale persistita incompatibile");
            }
        } finally { java.util.Arrays.fill(sale, (byte) 0); java.util.Arrays.fill(hash, (byte) 0); }
    }

    static void attivita(DatiAttivita d) {
        CreazioneEntitaJdbc.testoSql(d.titolo(), 50);
        CreazioneEntitaJdbc.testoSql(d.foto(), 500);
        CreazioneEntitaJdbc.testoSql(d.descrizione(), 500);
        CreazioneEntitaJdbc.testoSql(d.luogo().indirizzo(), 100);
        CreazioneEntitaJdbc.testoSql(d.luogo().citta(), 50);
        CreazioneEntitaJdbc.testoSql(d.luogo().provincia(), 2);
        CreazioneEntitaJdbc.testoSql(d.tipologiaAttivita(), 100);
        CreazioneEntitaJdbc.dataSql(d.data());
        CreazioneEntitaJdbc.oraSql(d.ora());
        var costo = d.costo().setScale(2, RoundingMode.UNNECESSARY);
        if (costo.signum() < 0 || costo.precision() > 10) {
            throw new IllegalArgumentException("Costo non rappresentabile");
        }
        CreazioneEntitaJdbc.json(d.caratteristicheAccessibilita());
    }

    static void entita(Object valore, Cataloghi cataloghi) {
        if (valore instanceof UtenteRegistrato u) {
            profilo(u.getDatiProfilo());
            if (u instanceof Cliente c) {
                cataloghi.valida(c.getPreferenze());
                CreazioneEntitaJdbc.json(c.getInteressi());
                CreazioneEntitaJdbc.json(c.getCaratteristicheAccessibilita());
            }
            if (u instanceof Organizzatore o) {
                CreazioneEntitaJdbc.validaEsercizio(o.getDatiEsercizio());
                cataloghi.valida(o.getDatiEsercizio());
            }
        } else if (valore instanceof Attivita a) {
            attivita(a.getDati());
            cataloghi.valida(a.getDati());
        } else if (valore instanceof Prenotazione p) {
            CreazioneEntitaJdbc.dataOraSql(p.getDataOraPrenotazione());
        } else if (valore instanceof RichiestaOrganizzatore r) {
            CreazioneEntitaJdbc.dataOraSql(r.getDataOraRichiesta());
            r.getDatiEsercizio().ifPresent(d -> {
                CreazioneEntitaJdbc.validaEsercizio(d);
                cataloghi.valida(d);
            });
            r.getDecisione().ifPresent(CreazioneEntitaJdbc::validaDecisione);
        } else if (valore instanceof Segnalazione s) {
            CreazioneEntitaJdbc.textSql(s.getDescrizione());
            CreazioneEntitaJdbc.dataOraSql(s.getDataOraSegnalazione());
            s.getDecisione().ifPresent(CreazioneEntitaJdbc::validaDecisione);
        } else if (!(valore instanceof GruppoTemporaneo)) {
            throw new DataRetrievalFailureException("Tipo persistente inatteso");
        }
    }

    static RuntimeException traduci(RuntimeException errore) {
        if (errore instanceof EccezioneApplicativa) { return errore; }
        for (Throwable t = errore; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql) {
                if (sql.getErrorCode() == 1062) {
                    Matcher m = CHIAVE.matcher(String.valueOf(sql.getMessage()));
                    if (m.find()) {
                        String nome = m.group(1);
                        nome = nome.substring(nome.lastIndexOf('.') + 1);
                        if (COLLISIONI.contains(nome)) { return new EccezioneApplicativa(CodiceErrore.CONFLITTO); }
                    }
                }
                String stato = sql.getSQLState();
                if (sql.getErrorCode() == 1205 || sql.getErrorCode() == 1213
                        || (stato != null && (stato.startsWith("08") || stato.startsWith("40")
                        || stato.equals("HYT00") || stato.equals("HYT01")))) {
                    return new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE);
                }
            }
        }
        if (errore instanceof TransientDataAccessException
                || errore instanceof DataAccessResourceFailureException || errore instanceof TransactionException) {
            return new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE);
        }
        if (errore instanceof DataAccessException) {
            return new DataRetrievalFailureException("Operazione di persistenza fallita", errore);
        }
        return errore;
    }
}
