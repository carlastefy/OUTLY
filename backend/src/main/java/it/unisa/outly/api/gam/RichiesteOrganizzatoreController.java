package it.unisa.outly.api.gam;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.application.Attori;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.PianoOperazione.Tipo;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.control.gam.GestioneRichiesteOrganizzatoreControl;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/amministrazione/richieste-organizzatore")
public final class RichiesteOrganizzatoreController {
    private final GestioneRichiesteOrganizzatoreControl control = new GestioneRichiesteOrganizzatoreControl();

    private final RunnerOperazioni runner;

    public RichiesteOrganizzatoreController(RunnerOperazioni runner) {
        this.runner = runner;
    }

    @GetMapping
    public List<GamDto.Richiesta> consulta(HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perUtente(Tipo.CONSULTAZIONE_RICHIESTE, idAttore), c -> {
            Attori.amministratore(c, idAttore);
            return control.consulta(c, idAttore).stream().map(GamDto.Richiesta::da).toList();
        });
    }

    @PostMapping("/{id}/valutazione")
    public GamDto.Richiesta valuta(@PathVariable("id") Long id,
            @RequestBody GamDto.ValutazioneRichiesta dati, HttpServletRequest richiesta) {
        Long idAttore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perRichiesta(idAttore, id), c -> {
            Attori.amministratore(c, idAttore);
            return GamDto.Richiesta.da(control.valuta(c, idAttore, id, dati.decisione(), dati.motivazione()));
        });
    }
}
