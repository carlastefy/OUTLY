package it.unisa.outly.api.gp;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.PianoOperazione.Tipo;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.control.gp.PrenotazioneControl;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public final class PrenotazioneRestController {
    private final PrenotazioneControl control = new PrenotazioneControl();

    private final RunnerOperazioni runner;

    public PrenotazioneRestController(RunnerOperazioni runner) {
        this.runner = runner;
    }

    @PostMapping("/attivita/{id}/prenotazioni")
    public ResponseEntity<PrenotazioniDto.PrenotazioneRisposta> prenota(
            @PathVariable("id") Long idAttivita, @RequestBody(required = false) String corpo,
            HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        senzaCorpo(corpo);
        var risposta = runner.esegui(PianoOperazione.perAttivita(Tipo.PRENOTAZIONE, idAttore, idAttivita), c -> {
            PrenotazioneControl.EsitoPrenotazione esito = control.prenota(c, idAttore, idAttivita);
            return new RispostaPrenotazione(esito.nuova(), PrenotazioniDto.PrenotazioneRisposta.da(esito.prenotazione()));
        });
        return ResponseEntity.status(risposta.nuova() ? 201 : 200).body(risposta.corpo());
    }

    @DeleteMapping("/prenotazioni/{id}")
    public PrenotazioniDto.PrenotazioneRisposta annulla(
            @PathVariable("id") Long idPrenotazione, @RequestBody(required = false) String corpo,
            HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        senzaCorpo(corpo);
        return runner.esegui(PianoOperazione.perPrenotazione(idAttore, idPrenotazione),
                c -> PrenotazioniDto.PrenotazioneRisposta.da(control.annulla(c, idAttore, idPrenotazione)));
    }

    @GetMapping("/attivita/{id}/prenotazioni")
    public PrenotazioniDto.ElencoRisposta visualizzaPrenotati(
            @PathVariable("id") Long idAttivita, HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perAttivita(Tipo.VISUALIZZAZIONE_PRENOTATI, idAttore, idAttivita),
                c -> PrenotazioniDto.da(control.visualizzaPrenotati(c, idAttore, idAttivita)));
    }

    private record RispostaPrenotazione(boolean nuova, PrenotazioniDto.PrenotazioneRisposta corpo) { }

    private void senzaCorpo(String corpo) {
        if (corpo != null && !corpo.isBlank()) {
            throw new EccezioneApplicativa(CodiceErrore.DATI_NON_VALIDI);
        }
    }
}
