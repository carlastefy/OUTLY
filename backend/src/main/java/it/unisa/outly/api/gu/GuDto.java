package it.unisa.outly.api.gu;

import it.unisa.outly.control.gu.DatiGu;
import it.unisa.outly.model.StatoRichiestaOrganizzatore;
import it.unisa.outly.model.StatoSegnalazione;
import java.time.LocalDateTime;

public final class GuDto {
    private GuDto() { }
    public record Registrazione(String nome, String cognome, String email, char[] password, String telefono) {
        @Override public String toString() { return "Registrazione[riservata]"; }
    }
    public record Accesso(String email, char[] password) {
        @Override public String toString() { return "Accesso[riservato]"; }
    }
    public record ModificaProfilo(String nome, String cognome, String email, String telefono) {
        @Override public String toString() { return "ModificaProfilo[riservata]"; }
    }
    public record RichiestaOrganizzatore(String partitaIVA, String nomeEsercizio, String tipologiaEsercizio,
            String indirizzoEsercizio, String descrizioneEsercizio, String documentoGestioneEsercizio) {
        @Override public String toString() { return "RichiestaOrganizzatore[riservata]"; }
    }
    public record Segnalazione(Long idAttivita, Long idSegnalato, String descrizione) {
        @Override public String toString() { return "Segnalazione[riservata]"; }
    }
    public record Profilo(Long idUtente, String nome, String cognome, String email, String telefono) {
        public static Profilo da(DatiGu.Profilo p) {
            return new Profilo(p.idUtente(), p.nome(), p.cognome(), p.email(), p.telefono());
        }
    }
    public record Sessione(Long idUtente, String ruolo) { }
    public record Affidabilita(int gradoAffidabilita) { }
    public record EsitoRichiesta(Long idRichiestaOrganizzatore, StatoRichiestaOrganizzatore stato,
            LocalDateTime dataOraRichiesta, String motivazione, LocalDateTime dataOraDecisione) {
        public static EsitoRichiesta da(DatiGu.EsitoRichiesta r) {
            return new EsitoRichiesta(r.idRichiestaOrganizzatore(), r.stato(), r.dataOraRichiesta(),
                    r.motivazione(), r.dataOraDecisione());
        }
    }
    public record EsitoSegnalazione(Long idSegnalazione, StatoSegnalazione stato, LocalDateTime dataOraSegnalazione) { }
}
