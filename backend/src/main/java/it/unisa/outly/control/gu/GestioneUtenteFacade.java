package it.unisa.outly.control.gu;

import it.unisa.outly.application.Attori;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DecisioneAmministrativa;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.StatoRichiestaOrganizzatore;
import it.unisa.outly.model.Vincoli;
import java.util.Comparator;
import java.util.List;
import it.unisa.outly.control.gu.DatiGu.Accesso;
import it.unisa.outly.control.gu.DatiGu.EsitoRichiesta;
import it.unisa.outly.control.gu.DatiGu.EsitoSegnalazione;
import it.unisa.outly.control.gu.DatiGu.Identita;
import it.unisa.outly.control.gu.DatiGu.ModificaProfilo;
import it.unisa.outly.control.gu.DatiGu.Profilo;
import it.unisa.outly.control.gu.DatiGu.Registrazione;

public final class GestioneUtenteFacade {
    private final GestioneProfiloControl profili = new GestioneProfiloControl();
    private final SegnalazioneClienteControl segnalazioni = new SegnalazioneClienteControl();

    public Profilo registra(ContestoOperazione c, Registrazione dati) { return profili.registra(c, dati); }
    public Identita accedi(ContestoOperazione c, Accesso dati) { return profili.accedi(c, dati); }
    public Identita identita(ContestoOperazione c, Long idUtente) { return profili.identita(c, idUtente); }
    public void esci(ContestoOperazione c, Long idUtente) { profili.esci(c, idUtente); }
    public Profilo visualizza(ContestoOperazione c, Long idUtente) { return profili.visualizza(c, idUtente); }
    public Profilo modifica(ContestoOperazione c, Long idUtente, ModificaProfilo dati) {
        return profili.modifica(c, idUtente, dati);
    }
    public void elimina(ContestoOperazione c, Long idUtente) { profili.elimina(c, idUtente); }
    public int affidabilita(ContestoOperazione c, Long idUtente) { return profili.affidabilita(c, idUtente); }
    public EsitoSegnalazione segnala(ContestoOperazione c, Long idUtente, Long idAttivita,
            Long idSegnalato, String descrizione) {
        return segnalazioni.segnala(c, idUtente, idAttivita, idSegnalato, descrizione);
    }

    public EsitoRichiesta richiediOrganizzatore(ContestoOperazione c, Long idUtente, DatiEsercizio dati) {
        Cliente cliente = Attori.cliente(c, idUtente);
        if (cliente instanceof Organizzatore || c.richiesteOrganizzatore().stream().anyMatch(r ->
                r.getIdCliente().equals(idUtente) && r.getStato() == StatoRichiestaOrganizzatore.IN_ATTESA_DI_VERIFICA)) { throw new EccezioneApplicativa(CodiceErrore.CONFLITTO); }
        c.cataloghi().valida(Vincoli.richiesto(dati));
        RichiestaOrganizzatore richiesta = c.creazioni()
                .creaRichiestaOrganizzatore(idUtente, dati, c.adesso());
        Long id = richiesta.getIdRichiestaOrganizzatore();
        if (c.richiesteOrganizzatore().stream().anyMatch(r -> r.getIdRichiestaOrganizzatore().equals(id))) { throw new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE); }
        c.richiesteOrganizzatore().add(richiesta);
        return esito(richiesta);
    }

    public List<EsitoRichiesta> richiesteProprie(ContestoOperazione c, Long idUtente) {
        Attori.cliente(c, idUtente);
        return c.richiesteOrganizzatore().stream().filter(r -> r.getIdCliente().equals(idUtente))
                .sorted(Comparator.comparing(RichiestaOrganizzatore::getDataOraRichiesta)
                        .thenComparing(RichiestaOrganizzatore::getIdRichiestaOrganizzatore).reversed())
                .map(this::esito).toList();
    }
    private EsitoRichiesta esito(RichiestaOrganizzatore r) {
        return new EsitoRichiesta(r.getIdRichiestaOrganizzatore(), r.getStato(), r.getDataOraRichiesta(),
                r.getDecisione().map(DecisioneAmministrativa::motivazione).orElse(null),
                r.getDecisione().map(DecisioneAmministrativa::dataOra).orElse(null));
    }
}
