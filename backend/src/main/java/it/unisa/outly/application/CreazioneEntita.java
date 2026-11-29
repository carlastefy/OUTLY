package it.unisa.outly.application;

import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.GruppoTemporaneo;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.Segnalazione;
import java.time.LocalDateTime;

public interface CreazioneEntita {
    Cliente creaCliente(DatiProfilo profilo);

    Attivita creaAttivita(Long idOrganizzatore, DatiAttivita dati);

    RichiestaOrganizzatore creaRichiestaOrganizzatore(
            Long idCliente, DatiEsercizio dati, LocalDateTime dataOra);

    Organizzatore creaOrganizzatore(Cliente cliente, RichiestaOrganizzatore richiesta);

    Prenotazione creaPrenotazione(Long idCliente, Long idAttivita, LocalDateTime dataOra);

    GruppoTemporaneo creaGruppoTemporaneo(Long idAttivita);

    Segnalazione creaSegnalazione(Long idSegnalante, Long idSegnalato, Long idAttivita,
            String descrizione, LocalDateTime dataOra);
}
