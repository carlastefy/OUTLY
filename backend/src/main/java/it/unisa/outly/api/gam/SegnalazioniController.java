package it.unisa.outly.api.gam;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.application.Attori;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.PianoOperazione.Tipo;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.control.gam.GestioneSegnalazioneControl;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/amministrazione/segnalazioni")
public final class SegnalazioniController {
    private final GestioneSegnalazioneControl control = new GestioneSegnalazioneControl();

    private final RunnerOperazioni runner;

    public SegnalazioniController(RunnerOperazioni runner) {
        this.runner = runner;
    }

    @GetMapping
    public List<GamDto.SegnalazioneAmministrativa> consulta(HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perUtente(Tipo.CONSULTAZIONE_SEGNALAZIONI, idAttore), c -> {
            Attori.amministratore(c, idAttore);
            return control.consulta(c, idAttore).stream().map(GamDto.SegnalazioneAmministrativa::da).toList();
        });
    }

    @PostMapping("/{id}/valutazione")
    public GamDto.SegnalazioneAmministrativa valuta(@PathVariable("id") Long id,
            @RequestBody GamDto.ValutazioneSegnalazione dati, HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perSegnalazione(idAttore, id), c -> {
            Attori.amministratore(c, idAttore);
            return GamDto.SegnalazioneAmministrativa.da(control.valuta(c, idAttore, id, dati.decisione(), dati.motivazione()));
        });
    }
}
