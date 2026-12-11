package it.unisa.outly.api.gu;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.application.Attori;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.PianoOperazione.Tipo;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.control.gu.DatiGu;
import it.unisa.outly.control.gu.GestioneUtenteFacade;
import it.unisa.outly.model.DatiEsercizio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public final class GestioneUtenteController {
    private final GestioneUtenteFacade facade = new GestioneUtenteFacade();

    private final RunnerOperazioni runner;

    public GestioneUtenteController(RunnerOperazioni runner) {
        this.runner = runner;
    }

    @PostMapping("/utenti")
    @ResponseStatus(HttpStatus.CREATED)
    public GuDto.Profilo registra(@RequestBody GuDto.Registrazione dati, HttpServletRequest request) {
        try {
            HttpSession sessione = request.getSession(false);
            Object valore = sessione == null ? null : sessione.getAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE);
            Long idSessione = valore instanceof Long id && id > 0 ? id : null;
            return runner.esegui(PianoOperazione.perRegistrazione(idSessione, dati.email()), c -> {
                nonAutenticato(idSessione, c);
                return GuDto.Profilo.da(facade.registra(c, new DatiGu.Registrazione(dati.nome(), dati.cognome(),
                        dati.email(), dati.password(), dati.telefono())));
            });
        } finally { cancella(dati.password()); }
    }

    @PostMapping("/sessioni")
    public GuDto.Sessione accedi(@RequestBody GuDto.Accesso dati, HttpServletRequest request) {
        try {
            GuDto.Sessione risposta = runner.esegui(PianoOperazione.perAccesso(dati.email()), c -> {
                DatiGu.Identita identita = facade.accedi(c, new DatiGu.Accesso(dati.email(), dati.password()));
                return new GuDto.Sessione(identita.idUtente(), identita.ruolo());
            });
            HttpSession precedente = request.getSession(false);
            if (precedente != null) { precedente.invalidate(); }
            request.getSession(true).setAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE, risposta.idUtente());
            return risposta;
        } finally { cancella(dati.password()); }
    }

    @GetMapping("/sessioni/corrente")
    public GuDto.Sessione identita(HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perUtente(Tipo.VISUALIZZAZIONE_PROFILO, attore), c -> {
            DatiGu.Identita identita = facade.identita(c, attore);
            return new GuDto.Sessione(identita.idUtente(), identita.ruolo());
        });
    }

    @DeleteMapping("/sessioni/corrente")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void esci(HttpServletRequest request) {
        HttpSession sessione = request.getSession(false);
        Long attore = SupportoApi.idUtente(sessione);
        runner.esegui(PianoOperazione.perUtente(Tipo.USCITA, attore), c -> {
            facade.esci(c, attore);
            return null;
        });
        sessione.invalidate();
    }

    @GetMapping("/utenti/me")
    public GuDto.Profilo visualizza(HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perUtente(Tipo.VISUALIZZAZIONE_PROFILO, attore),
                c -> GuDto.Profilo.da(facade.visualizza(c, attore)));
    }

    @PatchMapping("/utenti/me")
    public GuDto.Profilo modifica(@RequestBody GuDto.ModificaProfilo dati, HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perModificaProfilo(attore, dati.email()),
                c -> GuDto.Profilo.da(facade.modifica(c, attore,
                        new DatiGu.ModificaProfilo(dati.nome(), dati.cognome(), dati.email(), dati.telefono()))));
    }

    @DeleteMapping("/utenti/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(HttpServletRequest request) {
        HttpSession sessione = request.getSession(false);
        Long attore = SupportoApi.idUtente(sessione);
        runner.esegui(PianoOperazione.perUtente(Tipo.ELIMINAZIONE_PROFILO, attore), c -> {
            facade.elimina(c, attore);
            return null;
        });
        sessione.invalidate();
    }

    @PostMapping("/richieste-organizzatore")
    @ResponseStatus(HttpStatus.CREATED)
    public GuDto.EsitoRichiesta richiediOrganizzatore(@RequestBody GuDto.RichiestaOrganizzatore dati,
            HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perUtente(Tipo.INVIO_RICHIESTA, attore), c -> {
            Attori.cliente(c, attore);
            return GuDto.EsitoRichiesta.da(facade.richiediOrganizzatore(c, attore,
                    new DatiEsercizio(dati.partitaIVA(), dati.nomeEsercizio(), dati.tipologiaEsercizio(),
                            dati.indirizzoEsercizio(), dati.descrizioneEsercizio(), dati.documentoGestioneEsercizio())));
        });
    }

    @GetMapping("/richieste-organizzatore/me")
    public List<GuDto.EsitoRichiesta> richiesteProprie(HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perUtente(Tipo.RICHIESTE_PROPRIE, attore),
                c -> facade.richiesteProprie(c, attore).stream().map(GuDto.EsitoRichiesta::da).toList());
    }

    @PostMapping("/segnalazioni")
    @ResponseStatus(HttpStatus.CREATED)
    public GuDto.EsitoSegnalazione segnala(@RequestBody GuDto.Segnalazione dati, HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perInvioSegnalazione(attore, dati.idAttivita(), dati.idSegnalato()), c -> {
            var esito = facade.segnala(c, attore, dati.idAttivita(), dati.idSegnalato(), dati.descrizione());
            return new GuDto.EsitoSegnalazione(esito.idSegnalazione(), esito.stato(), esito.dataOraSegnalazione());
        });
    }

    @GetMapping("/utenti/me/affidabilita")
    public GuDto.Affidabilita affidabilita(HttpServletRequest request) {
        Long attore = id(request);
        return runner.esegui(PianoOperazione.perUtente(Tipo.AFFIDABILITA, attore),
                c -> new GuDto.Affidabilita(facade.affidabilita(c, attore)));
    }

    private Long id(HttpServletRequest request) { return SupportoApi.idUtente(request.getSession(false)); }
    private void cancella(char[] password) { if (password != null) { Arrays.fill(password, '\0'); } }
    private void nonAutenticato(Long idSessione, ContestoOperazione c) {
        if (idSessione != null && c.profilo(idSessione).isPresent()) {
            throw new EccezioneApplicativa(CodiceErrore.CONFLITTO);
        }
    }
}
