package it.unisa.outly.api.ga;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.api.ga.RisposteAttivita.Dettaglio;
import it.unisa.outly.api.ga.RisposteAttivita.RisultatoRicerca;
import it.unisa.outly.api.ga.RisposteAttivita.Sintesi;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.PianoOperazione.Tipo;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.control.ga.GestioneAttivitaControl;
import it.unisa.outly.control.ga.RicercaCompatibilitaControl;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/attivita")
public final class AttivitaController {
    private final GestioneAttivitaControl gestione = new GestioneAttivitaControl();
    private final RicercaCompatibilitaControl compatibilita = new RicercaCompatibilitaControl();

    private final RunnerOperazioni runner;

    public AttivitaController(RunnerOperazioni runner) {
        this.runner = runner;
    }

    @PostMapping
    public ResponseEntity<Dettaglio> inserisci(@RequestBody RichiestaAttivita dati, HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        Dettaglio risposta = runner.esegui(PianoOperazione.perUtente(Tipo.INSERIMENTO_ATTIVITA, attore),
                c -> gestione.inserisci(c, attore, dati.dominio()));
        return ResponseEntity.created(URI.create("/api/attivita/" + risposta.idAttivita())).body(risposta);
    }
    @PatchMapping("/{id}")
    public Dettaglio modifica(@PathVariable("id") Long id, @RequestBody RichiestaAttivita dati,
            HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perAttivita(Tipo.MODIFICA_ATTIVITA, attore, id),
                c -> gestione.modifica(c, attore, id, dati.dominio()));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> elimina(@PathVariable("id") Long id, HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        runner.esegui(PianoOperazione.perAttivita(Tipo.ELIMINAZIONE_ATTIVITA, attore, id), c -> {
            gestione.elimina(c, attore, id);
            return null;
        });
        return ResponseEntity.noContent().build();
    }
    @GetMapping
    public List<Sintesi> elenco(HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perUtente(Tipo.ELENCO_ATTIVITA, attore),
                c -> gestione.elenco(c, attore));
    }
    @GetMapping("/mie")
    public List<Sintesi> proprie(HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perUtente(Tipo.ATTIVITA_PROPRIE, attore),
                c -> gestione.proprie(c, attore));
    }

    @GetMapping("/{id}")
    public Dettaglio dettaglio(@PathVariable("id") Long id, HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perAttivita(Tipo.DETTAGLIO_ATTIVITA, attore, id),
                c -> gestione.dettaglio(c, attore, id));
    }
    @PostMapping("/ricerca")
    public List<RisultatoRicerca> ricerca(@RequestBody RichiestaRicerca criteri, HttpServletRequest richiesta) {
        Long attore = SupportoApi.idUtente(richiesta.getSession(false));
        return runner.esegui(PianoOperazione.perUtente(Tipo.RICERCA_ATTIVITA, attore),
                c -> compatibilita.ricerca(c, attore, criteri.dominio()));
    }
}
