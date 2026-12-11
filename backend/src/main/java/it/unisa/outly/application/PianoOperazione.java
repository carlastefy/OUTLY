package it.unisa.outly.application;

import it.unisa.outly.model.Vincoli;

public final class PianoOperazione {
    public enum Tipo {
        REGISTRAZIONE, ACCESSO, USCITA, VISUALIZZAZIONE_PROFILO, MODIFICA_PROFILO,
        ELIMINAZIONE_PROFILO, AFFIDABILITA, INVIO_RICHIESTA, RICHIESTE_PROPRIE,
        INVIO_SEGNALAZIONE, INSERIMENTO_ATTIVITA, MODIFICA_ATTIVITA, ELIMINAZIONE_ATTIVITA,
        ELENCO_ATTIVITA, ATTIVITA_PROPRIE, DETTAGLIO_ATTIVITA, RICERCA_ATTIVITA, PRENOTAZIONE,
        ANNULLAMENTO_PRENOTAZIONE, VISUALIZZAZIONE_PRENOTATI, CONSULTAZIONE_RICHIESTE,
        VALUTAZIONE_RICHIESTA, CONSULTAZIONE_SEGNALAZIONI, VALUTAZIONE_SEGNALAZIONE
    }

    private final Tipo tipo;
    private final Long idAttore;
    private final Long idAttivita;
    private final Long idPrenotazione;
    private final Long idRichiesta;
    private final Long idSegnalazione;
    private final Long idSegnalato;
    private final String email;

    private PianoOperazione(Tipo tipo, Long idAttore, Long idAttivita, Long idPrenotazione,
            Long idRichiesta, Long idSegnalazione, Long idSegnalato, String email) {
        this.tipo = tipo;
        this.idAttore = idAttore;
        this.idAttivita = idAttivita;
        this.idPrenotazione = idPrenotazione;
        this.idRichiesta = idRichiesta;
        this.idSegnalazione = idSegnalazione;
        this.idSegnalato = idSegnalato;
        this.email = email;
    }

    public static PianoOperazione perRegistrazione(Long idSessione, String email) {
        return new PianoOperazione(Tipo.REGISTRAZIONE,
                idSessione == null ? null : Vincoli.id(idSessione), null, null, null, null, null,
                email);
    }

    public static PianoOperazione perAccesso(String email) {
        return new PianoOperazione(Tipo.ACCESSO, null, null, null, null, null, null,
                Vincoli.testo(email, 1, Integer.MAX_VALUE));
    }

    public static PianoOperazione perUtente(Tipo tipo, Long idAttore) {
        Vincoli.richiesto(tipo);
        switch (tipo) {
            case USCITA, VISUALIZZAZIONE_PROFILO, ELIMINAZIONE_PROFILO, AFFIDABILITA,
                    INVIO_RICHIESTA, RICHIESTE_PROPRIE, INSERIMENTO_ATTIVITA, ELENCO_ATTIVITA, ATTIVITA_PROPRIE,
                    RICERCA_ATTIVITA, CONSULTAZIONE_RICHIESTE, CONSULTAZIONE_SEGNALAZIONI -> {
                return new PianoOperazione(tipo, Vincoli.id(idAttore), null, null, null, null, null, null);
            }
            default -> throw new IllegalArgumentException("Tipo operazione incompatibile con le chiavi");
        }
    }

    public static PianoOperazione perModificaProfilo(Long idAttore, String emailCandidata) {
        return new PianoOperazione(Tipo.MODIFICA_PROFILO, Vincoli.id(idAttore), null, null,
                null, null, null, emailCandidata == null ? null
                        : Vincoli.testo(emailCandidata, 1, Integer.MAX_VALUE));
    }

    public static PianoOperazione perAttivita(Tipo tipo, Long idAttore, Long idAttivita) {
        Vincoli.richiesto(tipo);
        switch (tipo) {
            case MODIFICA_ATTIVITA, ELIMINAZIONE_ATTIVITA, DETTAGLIO_ATTIVITA,
                    PRENOTAZIONE, VISUALIZZAZIONE_PRENOTATI -> {
                return new PianoOperazione(tipo, Vincoli.id(idAttore), Vincoli.id(idAttivita),
                        null, null, null, null, null);
            }
            default -> throw new IllegalArgumentException("Tipo operazione incompatibile con le chiavi");
        }
    }

    public static PianoOperazione perPrenotazione(Long idAttore, Long idPrenotazione) {
        return new PianoOperazione(Tipo.ANNULLAMENTO_PRENOTAZIONE, Vincoli.id(idAttore), null,
                Vincoli.id(idPrenotazione), null, null, null, null);
    }

    public static PianoOperazione perRichiesta(Long idAttore, Long idRichiesta) {
        return new PianoOperazione(Tipo.VALUTAZIONE_RICHIESTA, Vincoli.id(idAttore), null, null,
                Vincoli.id(idRichiesta), null, null, null);
    }

    public static PianoOperazione perSegnalazione(Long idAttore, Long idSegnalazione) {
        return new PianoOperazione(Tipo.VALUTAZIONE_SEGNALAZIONE, Vincoli.id(idAttore), null, null,
                null, Vincoli.id(idSegnalazione), null, null);
    }

    public static PianoOperazione perInvioSegnalazione(Long idAttore, Long idAttivita, Long idSegnalato) {
        return new PianoOperazione(Tipo.INVIO_SEGNALAZIONE, Vincoli.id(idAttore), Vincoli.id(idAttivita),
                null, null, null, Vincoli.id(idSegnalato), null);
    }

    public Tipo tipo() { return tipo; }
    public Long idAttore() { return idAttore; }
    public Long idAttivita() { return idAttivita; }
    public Long idPrenotazione() { return idPrenotazione; }
    public Long idRichiesta() { return idRichiesta; }
    public Long idSegnalazione() { return idSegnalazione; }
    public Long idSegnalato() { return idSegnalato; }
    public String email() { return email; }
    @Override public String toString() { return "PianoOperazione[tipo=" + tipo + "]"; }
}
