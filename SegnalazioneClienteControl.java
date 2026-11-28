package it.unisa.outly.control.gu;

import it.unisa.outly.application.Attori;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.application.TipoEntita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.Segnalazione;
import it.unisa.outly.model.StatoPrenotazione;
import it.unisa.outly.model.UtenteRegistrato;
import it.unisa.outly.model.Vincoli;
import it.unisa.outly.control.gu.DatiGu.EsitoSegnalazione;

public final class SegnalazioneClienteControl {
    public EsitoSegnalazione segnala(ContestoOperazione c, Long idUtente, Long idAttivita,
            Long idSegnalato, String descrizione) {
        Cliente segnalante = Attori.cliente(c, idUtente);
        Vincoli.id(idAttivita); Vincoli.id(idSegnalato);
        Vincoli.testo(descrizione, 1, Integer.MAX_VALUE);
        if (idUtente.equals(idSegnalato)) { throw new EccezioneApplicativa(CodiceErrore.DATI_NON_VALIDI); }
        if (c.attivitaPresente(idAttivita).isEmpty()) { throw new EccezioneApplicativa(CodiceErrore.NON_TROVATO); }
        UtenteRegistrato destinatario = c.profilo(idSegnalato)
                .orElseThrow(() -> new EccezioneApplicativa(CodiceErrore.NON_TROVATO));
        if (!(destinatario instanceof Cliente)) { throw new EccezioneApplicativa(CodiceErrore.VIETATO); }
        if (!partecipa(c, segnalante.getIdUtente(), idAttivita) || !partecipa(c, idSegnalato, idAttivita)) { throw new EccezioneApplicativa(CodiceErrore.VIETATO); }
        Long id = c.nuovoId(TipoEntita.SEGNALAZIONE);
        if (c.segnalazioni().stream().anyMatch(s -> s.getIdSegnalazione().equals(id))) { throw new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE); }
        Segnalazione s = new Segnalazione(id, idUtente, idSegnalato, idAttivita, descrizione, c.adesso());
        c.segnalazioni().add(s);
        return new EsitoSegnalazione(id, s.getStato(), s.getDataOraSegnalazione());
    }
    private boolean partecipa(ContestoOperazione c, Long cliente, Long attivita) {
        return c.prenotazioni().stream().anyMatch(p -> p.getIdCliente().equals(cliente)
                && p.getIdAttivita().equals(attivita) && p.getStato() == StatoPrenotazione.CONFERMATA);
    }
}
