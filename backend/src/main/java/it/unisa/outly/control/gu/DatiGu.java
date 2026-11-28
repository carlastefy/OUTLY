package it.unisa.outly.control.gu;

import it.unisa.outly.model.StatoRichiestaOrganizzatore;
import it.unisa.outly.model.StatoSegnalazione;
import java.time.LocalDateTime;

public final class DatiGu {
    private DatiGu() { }
    public record Registrazione(String nome, String cognome, String email, char[] password, String telefono) {
        @Override public String toString() { return "Registrazione[riservata]"; }
    }
    public record Accesso(String email, char[] password) {
        @Override public String toString() { return "Accesso[riservato]"; }
    }
    public record ModificaProfilo(String nome, String cognome, String email, String telefono) {
        @Override public String toString() { return "ModificaProfilo[riservata]"; }
    }
    public record Profilo(Long idUtente, String nome, String cognome, String email, String telefono) { }
    public record Identita(Long idUtente, String ruolo) { }
    public record EsitoRichiesta(Long idRichiestaOrganizzatore, StatoRichiestaOrganizzatore stato,
            LocalDateTime dataOraRichiesta, String motivazione, LocalDateTime dataOraDecisione) { }
    public record EsitoSegnalazione(Long idSegnalazione, StatoSegnalazione stato, LocalDateTime dataOraSegnalazione) { }
}
