package it.unisa.outly.api.gu;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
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

    @PostMapping("/utenti")
    @ResponseStatus(HttpStatus.CREATED)
    public GuDto.Profilo registra(@RequestBody GuDto.Registrazione dati, HttpServletRequest request) {
        try {
            ContestoOperazione c = SupportoApi.contesto(request);
            nonAutenticato(request, c);
            return GuDto.Profilo.da(facade.registra(c, new DatiGu.Registrazione(dati.nome(), dati.cognome(),
                    dati.email(), dati.password(), dati.telefono())));
        } finally { cancella(dati.password()); }
    }

    @PostMapping("/sessioni")
    public GuDto.Sessione accedi(@RequestBody GuDto.Accesso dati, HttpServletRequest request) {
        try {
            DatiGu.Identita identita = facade.accedi(SupportoApi.contesto(request),
                    new DatiGu.Accesso(dati.email(), dati.password()));
            HttpSession precedente = request.getSession(false);
            if (precedente != null) { precedente.invalidate(); }
            request.getSession(true).setAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE, identita.idUtente());
            return new GuDto.Sessione(identita.idUtente(), identita.ruolo());
        } finally { cancella(dati.password()); }
    }

    @DeleteMapping("/sessioni/corrente")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void esci(HttpServletRequest request) {
        ContestoOperazione c = SupportoApi.contesto(request);
        HttpSession sessione = request.getSession(false);
        facade.esci(c, SupportoApi.idUtente(sessione));
        sessione.invalidate();
    }

    @GetMapping("/utenti/me")
    public GuDto.Profilo visualizza(HttpServletRequest request) {
        return GuDto.Profilo.da(facade.visualizza(SupportoApi.contesto(request), id(request)));
    }

    @PatchMapping("/utenti/me")
    public GuDto.Profilo modifica(@RequestBody GuDto.ModificaProfilo dati, HttpServletRequest request) {
        return GuDto.Profilo.da(facade.modifica(SupportoApi.contesto(request), id(request),
                new DatiGu.ModificaProfilo(dati.nome(), dati.cognome(), dati.email(), dati.telefono())));
    }

    @DeleteMapping("/utenti/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(HttpServletRequest request) {
        ContestoOperazione c = SupportoApi.contesto(request);
        HttpSession sessione = request.getSession(false);
        facade.elimina(c, SupportoApi.idUtente(sessione));
        sessione.invalidate();
    }

    @PostMapping("/richieste-organizzatore")
    @ResponseStatus(HttpStatus.CREATED)
    public GuDto.EsitoRichiesta richiediOrganizzatore(@RequestBody GuDto.RichiestaOrganizzatore dati,
            HttpServletRequest request) {
        ContestoOperazione c = SupportoApi.contesto(request);
        Long attore = id(request);
        SupportoApi.cliente(request.getSession(false), c);
        return GuDto.EsitoRichiesta.da(facade.richiediOrganizzatore(c, attore,
                new DatiEsercizio(dati.partitaIVA(), dati.nomeEsercizio(), dati.tipologiaEsercizio(),
                        dati.indirizzoEsercizio(), dati.descrizioneEsercizio(), dati.documentoGestioneEsercizio())));
    }

    @GetMapping("/richieste-organizzatore/me")
    public List<GuDto.EsitoRichiesta> richiesteProprie(HttpServletRequest request) {
        return facade.richiesteProprie(SupportoApi.contesto(request), id(request)).stream()
                .map(GuDto.EsitoRichiesta::da).toList();
    }

    @PostMapping("/segnalazioni")
    @ResponseStatus(HttpStatus.CREATED)
    public GuDto.EsitoSegnalazione segnala(@RequestBody GuDto.Segnalazione dati, HttpServletRequest request) {
        var esito = facade.segnala(SupportoApi.contesto(request), id(request), dati.idAttivita(),
                dati.idSegnalato(), dati.descrizione());
        return new GuDto.EsitoSegnalazione(esito.idSegnalazione(), esito.stato(), esito.dataOraSegnalazione());
    }

    @GetMapping("/utenti/me/affidabilita")
    public GuDto.Affidabilita affidabilita(HttpServletRequest request) {
        return new GuDto.Affidabilita(facade.affidabilita(SupportoApi.contesto(request), id(request)));
    }

    private Long id(HttpServletRequest request) { return SupportoApi.idUtente(request.getSession(false)); }
    private void cancella(char[] password) { if (password != null) { Arrays.fill(password, '\0'); } }
    private void nonAutenticato(HttpServletRequest request, ContestoOperazione c) {
        HttpSession s = request.getSession(false);
        if (s != null && s.getAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE) instanceof Long id
                && id > 0 && c.profilo(id).isPresent()) { throw new EccezioneApplicativa(CodiceErrore.CONFLITTO); }
    }
}
