package it.unisa.outly.storage;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.SintesiAttivita;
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
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;

public final class CaricatoreContestoJdbc {
    private final JdbcTemplate jdbc;
    private final UtenteDao utenti;
    private final AttivitaDao attivita;
    private final PrenotazioneDao prenotazioni;
    private final RichiestaOrganizzatoreDao richieste;
    private final GruppoTemporaneoDao gruppi;
    private final SegnalazioneDao segnalazioni;

    public CaricatoreContestoJdbc(JdbcTemplate jdbc, UtenteDao utenti, AttivitaDao attivita,
            PrenotazioneDao prenotazioni, RichiestaOrganizzatoreDao richieste,
            GruppoTemporaneoDao gruppi, SegnalazioneDao segnalazioni) {
        this.jdbc = Objects.requireNonNull(jdbc);
        this.utenti = Objects.requireNonNull(utenti);
        this.attivita = Objects.requireNonNull(attivita);
        this.prenotazioni = Objects.requireNonNull(prenotazioni);
        this.richieste = Objects.requireNonNull(richieste);
        this.gruppi = Objects.requireNonNull(gruppi);
        this.segnalazioni = Objects.requireNonNull(segnalazioni);
    }

    JdbcTemplate jdbc() { return jdbc; }

    public StatoPersistenza carica(PianoOperazione piano, Cataloghi cataloghi) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        StatoPersistenza s = VincoliSql.lettura(() -> scopri(piano, cataloghi));
        s.fotografa();
        return s;
    }

    private StatoPersistenza scopri(PianoOperazione p, Cataloghi cataloghi) {
        StatoPersistenza s = new StatoPersistenza(p, cataloghi);
        caricaUtente(s, p.idAttore());
        boolean verificaEmail = p.email() != null && !p.email().isBlank()
                && (p.tipo() != PianoOperazione.Tipo.REGISTRAZIONE || s.utenti.isEmpty());
        if (verificaEmail) { utenti.cercaPerEmail(p.email()).ifPresent(u -> aggiungi(s.utenti, u)); }
        switch (p.tipo()) {
            case REGISTRAZIONE, ACCESSO, USCITA, VISUALIZZAZIONE_PROFILO, MODIFICA_PROFILO,
                    AFFIDABILITA, INSERIMENTO_ATTIVITA -> { }
            case INVIO_RICHIESTA, RICHIESTE_PROPRIE ->
                aggiungiTutti(s.richieste, richieste.cercaPerCliente(p.idAttore()));
            case ELIMINAZIONE_PROFILO -> eliminazione(s);
            case ELENCO_ATTIVITA -> s.sintesi.addAll(attivita.caricaSintesi());
            case ATTIVITA_PROPRIE -> aggiungiTutti(s.attivita, attivita.cercaPerOrganizzatore(p.idAttore()));
            case RICERCA_ATTIVITA -> aggiungiTutti(s.attivita, attivita.caricaTutti());
            case CONSULTAZIONE_RICHIESTE -> aggiungiTutti(s.richieste, richieste.caricaTutti());
            case CONSULTAZIONE_SEGNALAZIONI -> aggiungiTutti(s.segnalazioni, segnalazioni.caricaTutti());
            case VALUTAZIONE_RICHIESTA -> {
                richieste.cercaPerId(p.idRichiesta()).ifPresent(r -> {
                    aggiungi(s.richieste, r);
                    caricaUtente(s, r.getIdCliente());
                    r.getDatiEsercizio().ifPresent(d -> utenti.cercaPerPartitaIva(d.partitaIVA())
                            .ifPresent(u -> aggiungi(s.utenti, u)));
                });
            }
            case VALUTAZIONE_SEGNALAZIONE -> segnalazioni.cercaPerId(p.idSegnalazione()).ifPresent(r -> {
                aggiungi(s.segnalazioni, r);
                caricaUtente(s, r.getIdSegnalato());
            });
            case ANNULLAMENTO_PRENOTAZIONE -> prenotazioni.cercaPerId(p.idPrenotazione()).ifPresent(r -> {
                aggiungi(s.prenotazioni, r);
                caricaAttivita(s, r.getIdAttivita());
            });
            case INVIO_SEGNALAZIONE -> {
                caricaUtente(s, p.idSegnalato());
                caricaAttivita(s, p.idAttivita());
            }
            case MODIFICA_ATTIVITA, ELIMINAZIONE_ATTIVITA, DETTAGLIO_ATTIVITA, PRENOTAZIONE,
                    VISUALIZZAZIONE_PRENOTATI -> caricaAttivita(s, p.idAttivita());
        }
        if (p.tipo() == PianoOperazione.Tipo.DETTAGLIO_ATTIVITA) {
            s.attivita.forEach(a -> s.sintesi.add(new SintesiAttivita(a.getIdAttivita(), a.getTitolo(),
                    a.getData(), a.getOra(), a.getLuogo(), a.getCosto(), a.getStato())));
        }
        anchor(s);
        return s;
    }

    private void eliminazione(StatoPersistenza s) {
        Long id = s.piano.idAttore();
        aggiungiTutti(s.prenotazioni, prenotazioni.cercaPerCliente(id));
        aggiungiTutti(s.richieste, richieste.cercaPerCliente(id));
        aggiungiTutti(s.gruppi, gruppi.cercaPerCliente(id));
        if (s.utenti.stream().anyMatch(u -> u.getIdUtente().equals(id) && u instanceof Organizzatore)) {
            aggiungiTutti(s.attivita, attivita.cercaPerOrganizzatore(id));
        }
        Set<Long> ids = new HashSet<>();
        s.attivita.forEach(a -> ids.add(a.getIdAttivita()));
        s.prenotazioni.forEach(a -> ids.add(a.getIdAttivita()));
        s.gruppi.forEach(a -> ids.add(a.getIdAttivita()));
        ids.stream().sorted().forEach(a -> caricaAttivita(s, a));
    }

    private void caricaUtente(StatoPersistenza s, Long id) {
        if (id != null) { utenti.cercaPerId(id).ifPresent(u -> aggiungi(s.utenti, u)); }
    }

    private void caricaAttivita(StatoPersistenza s, Long id) {
        s.anchorAttivita.add(id);
        attivita.cercaPerId(id).ifPresent(a -> {
            aggiungi(s.attivita, a);
            caricaUtente(s, a.getIdOrganizzatore());
        });
        aggiungiTutti(s.prenotazioni, prenotazioni.cercaPerAttivita(id));
        gruppi.cercaPerAttivita(id).ifPresent(g -> aggiungi(s.gruppi, g));
        Set<Long> profili = new HashSet<>();
        s.prenotazioni.stream().filter(r -> r.getIdAttivita().equals(id))
                .forEach(r -> profili.add(r.getIdCliente()));
        s.gruppi.stream().filter(g -> g.getIdAttivita().equals(id))
                .forEach(g -> profili.addAll(g.getIdPartecipanti()));
        aggiungiTutti(s.utenti, utenti.cercaPerIds(profili));
    }

    private void anchor(StatoPersistenza s) {
        if (s.piano.idAttore() != null) { s.anchorUtenti.add(s.piano.idAttore()); }
        if (globale(s.piano)) { return; }
        if (s.piano.idSegnalato() != null) { s.anchorUtenti.add(s.piano.idSegnalato()); }
        s.utenti.forEach(u -> s.anchorUtenti.add(u.getIdUtente()));
        s.attivita.forEach(a -> { s.anchorUtenti.add(a.getIdOrganizzatore()); s.anchorAttivita.add(a.getIdAttivita()); });
        s.prenotazioni.forEach(r -> { s.anchorUtenti.add(r.getIdCliente()); s.anchorAttivita.add(r.getIdAttivita()); });
        s.richieste.forEach(r -> s.anchorUtenti.add(r.getIdCliente()));
        s.gruppi.forEach(g -> { s.anchorAttivita.add(g.getIdAttivita()); s.anchorUtenti.addAll(g.getIdPartecipanti()); });
        s.segnalazioni.forEach(r -> {
            s.anchorUtenti.add(r.getIdSegnalante()); s.anchorUtenti.add(r.getIdSegnalato());
            s.anchorAttivita.add(r.getIdAttivita());
        });
    }

    static boolean globale(PianoOperazione p) {
        return switch (p.tipo()) {
            case RICERCA_ATTIVITA, ELENCO_ATTIVITA, CONSULTAZIONE_RICHIESTE, CONSULTAZIONE_SEGNALAZIONI -> true;
            default -> false;
        };
    }

    private static <T> void aggiungi(Collection<T> insieme, T valore) {
        var k = StatoPersistenza.chiave(valore);
        if (insieme.stream().noneMatch(e -> StatoPersistenza.chiave(e).equals(k))) { insieme.add(valore); }
    }

    private static <T> void aggiungiTutti(Collection<T> insieme, Collection<T> valori) {
        valori.forEach(v -> aggiungi(insieme, v));
    }

    CreazioneEntita creazioni(StatoPersistenza s) { return new Creazioni(s); }

    private final class Creazioni implements CreazioneEntita {
        private final StatoPersistenza stato;
        private final CreazioneEntitaJdbc delegate;
        private Creazioni(StatoPersistenza stato) {
            this.stato = stato;
            delegate = new CreazioneEntitaJdbc(jdbc, stato::registraInserimento);
        }
        @Override public Cliente creaCliente(DatiProfilo dati) {
            stato.richiediAttivo(); VincoliSql.input(() -> VincoliSql.profilo(dati));
            return stato.appenaCreato(delegate.creaCliente(dati));
        }
        @Override public Attivita creaAttivita(Long id, DatiAttivita dati) {
            stato.richiediAttivo(); VincoliSql.input(() -> VincoliSql.attivita(dati));
            return stato.appenaCreato(delegate.creaAttivita(id, dati));
        }
        @Override public RichiestaOrganizzatore creaRichiestaOrganizzatore(Long id, DatiEsercizio dati, LocalDateTime ora) {
            stato.richiediAttivo();
            VincoliSql.input(() -> { CreazioneEntitaJdbc.validaEsercizio(dati); CreazioneEntitaJdbc.dataOraSql(ora); });
            return stato.appenaCreato(delegate.creaRichiestaOrganizzatore(id, dati, ora));
        }
        @Override public Organizzatore creaOrganizzatore(Cliente cliente, RichiestaOrganizzatore richiesta) {
            stato.richiediAttivo();
            VincoliSql.input(() -> richiesta.getDecisione().ifPresent(CreazioneEntitaJdbc::validaDecisione));
            VincoliSql.lettura(() -> { VincoliSql.entita(richiesta, stato.cataloghi); return richiesta; });
            return stato.appenaPromosso(delegate.creaOrganizzatore(cliente, richiesta), richiesta);
        }
        @Override public Prenotazione creaPrenotazione(Long cliente, Long id, LocalDateTime ora) {
            stato.richiediAttivo(); VincoliSql.input(() -> CreazioneEntitaJdbc.dataOraSql(ora));
            return stato.appenaCreato(delegate.creaPrenotazione(cliente, id, ora));
        }
        @Override public GruppoTemporaneo creaGruppoTemporaneo(Long id) {
            stato.richiediAttivo();
            return stato.appenaCreato(delegate.creaGruppoTemporaneo(id));
        }
        @Override public Segnalazione creaSegnalazione(Long mittente, Long destinatario, Long id, String testo, LocalDateTime ora) {
            stato.richiediAttivo();
            VincoliSql.input(() -> { CreazioneEntitaJdbc.textSql(testo); CreazioneEntitaJdbc.dataOraSql(ora); });
            return stato.appenaCreato(delegate.creaSegnalazione(mittente, destinatario, id, testo, ora));
        }
    }
}
