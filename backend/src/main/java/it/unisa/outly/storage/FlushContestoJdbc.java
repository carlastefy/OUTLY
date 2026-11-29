package it.unisa.outly.storage;

import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.TipoEntita;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.Segnalazione;
import it.unisa.outly.model.UtenteRegistrato;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;

public final class FlushContestoJdbc {
    private final JdbcTemplate jdbc;
    private final UtenteDao utenti;
    private final AttivitaDao attivita;
    private final PrenotazioneDao prenotazioni;
    private final RichiestaOrganizzatoreDao richieste;
    private final GruppoTemporaneoDao gruppi;
    private final SegnalazioneDao segnalazioni;

    public FlushContestoJdbc(JdbcTemplate jdbc, UtenteDao utenti, AttivitaDao attivita,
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

    public void salva(StatoPersistenza s) {
        s.richiediAttivo();
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        if (!s.bloccato) { throw StatoPersistenza.incoerenza(); }
        Map<StatoPersistenza.Chiave, Object> presenti = new HashMap<>();
        Set<StatoPersistenza.Chiave> cambiati = new HashSet<>();
        for (Object e : s.tutte()) {
            var k = StatoPersistenza.chiave(e);
            if (presenti.put(k, e) != null) { throw StatoPersistenza.incoerenza(); }
            if (s.cambiata(e)) {
                validaMutazione(s, e);
                cambiati.add(k);
            }
        }
        Set<StatoPersistenza.Chiave> rimossi = new HashSet<>(s.prima.keySet());
        rimossi.removeAll(presenti.keySet());
        validaRimozioni(s, rimossi);
        for (var k : s.inseriti) {
            var attesa = k.tipo() == TipoEntita.ABILITAZIONE ? new StatoPersistenza.Chiave(TipoEntita.UTENTE, k.id()) : k;
            if (!presenti.containsKey(attesa)) { throw StatoPersistenza.incoerenza(); }
        }
        if (solaLettura(s.piano) && (!cambiati.isEmpty() || !rimossi.isEmpty() || !s.inseriti.isEmpty())) {
            throw StatoPersistenza.incoerenza();
        }
        for (var g : s.gruppi) {
            if (cambiati.contains(StatoPersistenza.chiave(g))) { gruppi.aggiorna(g); }
        }
        for (var r : s.richieste) {
            if (cambiati.contains(StatoPersistenza.chiave(r))) { richieste.aggiorna(r); }
        }
        for (var p : s.prenotazioni) {
            if (cambiati.contains(StatoPersistenza.chiave(p))) { prenotazioni.aggiorna(p); }
        }
        for (var r : s.segnalazioni) {
            if (cambiati.contains(StatoPersistenza.chiave(r))) { segnalazioni.aggiorna(r); }
        }
        for (var a : s.attivita) {
            if (cambiati.contains(StatoPersistenza.chiave(a))) { attivita.aggiorna(a); }
        }
        for (var u : s.utenti) {
            if (cambiati.contains(StatoPersistenza.chiave(u))) { utenti.aggiorna(u); }
        }
        rimossi.stream().filter(k -> k.tipo() == TipoEntita.ATTIVITA)
                .sorted(Comparator.comparing(StatoPersistenza.Chiave::id)).forEach(k -> attivita.elimina(k.id()));
        rimossi.stream().filter(k -> k.tipo() == TipoEntita.UTENTE)
                .sorted(Comparator.comparing(StatoPersistenza.Chiave::id)).forEach(k -> utenti.elimina(k.id()));
    }

    private void validaMutazione(StatoPersistenza s, Object e) {
        if (e instanceof UtenteRegistrato && s.piano.tipo() == PianoOperazione.Tipo.MODIFICA_PROFILO
                || e instanceof Attivita && s.piano.tipo() == PianoOperazione.Tipo.MODIFICA_ATTIVITA) {
            VincoliSql.input(() -> VincoliSql.entita(e, s.cataloghi));
        } else if (e instanceof RichiestaOrganizzatore r && s.piano.tipo() == PianoOperazione.Tipo.VALUTAZIONE_RICHIESTA) {
            VincoliSql.input(() -> r.getDecisione().ifPresent(CreazioneEntitaJdbc::validaDecisione));
            VincoliSql.lettura(() -> { VincoliSql.entita(e, s.cataloghi); return e; });
        } else if (e instanceof Segnalazione r && s.piano.tipo() == PianoOperazione.Tipo.VALUTAZIONE_SEGNALAZIONE) {
            VincoliSql.input(() -> r.getDecisione().ifPresent(CreazioneEntitaJdbc::validaDecisione));
            VincoliSql.lettura(() -> { VincoliSql.entita(e, s.cataloghi); return e; });
        } else {
            VincoliSql.lettura(() -> { VincoliSql.entita(e, s.cataloghi); return e; });
        }
    }

    private void validaRimozioni(StatoPersistenza s, Set<StatoPersistenza.Chiave> rimossi) {
        for (var k : rimossi) {
            if (k.tipo() == TipoEntita.UTENTE) {
                if (s.piano.tipo() != PianoOperazione.Tipo.ELIMINAZIONE_PROFILO
                        || !k.id().equals(s.piano.idAttore())) { throw StatoPersistenza.incoerenza(); }
                if (s.gruppi.stream().anyMatch(g -> g.getIdPartecipanti().contains(k.id()))
                        || s.richieste.stream().anyMatch(r -> r.getIdCliente().equals(k.id())
                        && r.getDatiEsercizio().isPresent())) { throw StatoPersistenza.incoerenza(); }
            } else if (k.tipo() == TipoEntita.ATTIVITA) {
                boolean diretta = s.piano.tipo() == PianoOperazione.Tipo.ELIMINAZIONE_ATTIVITA
                        && k.id().equals(s.piano.idAttivita());
                boolean profilo = s.piano.tipo() == PianoOperazione.Tipo.ELIMINAZIONE_PROFILO
                        && s.prima.get(k).get(1).equals(s.piano.idAttore());
                if (!diretta && !profilo) { throw StatoPersistenza.incoerenza(); }
                if (s.gruppi.stream().anyMatch(g -> g.getIdAttivita().equals(k.id())
                        && (g.getStato() != it.unisa.outly.model.StatoGruppo.CHIUSO
                        || !g.getIdPartecipanti().isEmpty()))) { throw StatoPersistenza.incoerenza(); }
            } else { throw StatoPersistenza.incoerenza(); }
        }
    }

    private static boolean solaLettura(PianoOperazione p) {
        return switch (p.tipo()) {
            case ACCESSO, USCITA, VISUALIZZAZIONE_PROFILO, AFFIDABILITA, RICHIESTE_PROPRIE,
                    ELENCO_ATTIVITA, RICERCA_ATTIVITA, CONSULTAZIONE_RICHIESTE, CONSULTAZIONE_SEGNALAZIONI -> true;
            default -> false;
        };
    }
}
