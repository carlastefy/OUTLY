package it.unisa.outly.storage;

import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.TipoEntita;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;

public final class LockOperazioniJdbc {
    private final JdbcTemplate jdbc;
    private final CaricatoreContestoJdbc caricatore;

    public LockOperazioniJdbc(JdbcTemplate jdbc, CaricatoreContestoJdbc caricatore) {
        this.jdbc = Objects.requireNonNull(jdbc);
        this.caricatore = Objects.requireNonNull(caricatore);
        if (jdbc != caricatore.jdbc()) { throw new IllegalArgumentException("JdbcTemplate non condiviso"); }
    }

    public void bloccaERivalida(PianoOperazione piano, StatoPersistenza stato) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        if (stato.piano != piano || stato.bloccato) { throw StatoPersistenza.incoerenza(); }
        anchor("identitautente", "id_utente", stato.anchorUtenti);
        anchor("identitaattivita", "id_attivita", stato.anchorAttivita);
        if (!CaricatoreContestoJdbc.globale(piano)) {
            righe(stato, TipoEntita.RICHIESTA_ORGANIZZATORE, "richiestaorganizzatore", "id_richiesta_organizzatore");
            righe(stato, TipoEntita.PRENOTAZIONE, "prenotazione", "id_prenotazione");
            righe(stato, TipoEntita.GRUPPO_TEMPORANEO, "gruppotemporaneo", "id_gruppo_temporaneo");
            righe(stato, TipoEntita.SEGNALAZIONE, "segnalazione", "id_segnalazione");
            List<Appartenenza> membri = stato.gruppi.stream().flatMap(g -> g.getIdPartecipanti().stream()
                    .map(u -> new Appartenenza(u, g.getIdGruppoTemporaneo())))
                    .sorted(Comparator.comparing(Appartenenza::cliente).thenComparing(Appartenenza::gruppo)).toList();
            for (Appartenenza m : membri) {
                List<Long> righe = jdbc.query("""
                        SELECT id_cliente FROM clientegruppo
                        WHERE id_cliente = ? AND id_gruppo_temporaneo = ? FOR UPDATE
                        """, (rs, n) -> rs.getLong(1), m.cliente(), m.gruppo());
                if (righe.size() != 1) { throw conflitto(); }
            }
        }
        StatoPersistenza nuovo = caricatore.carica(piano, stato.cataloghi);
        if (!stato.anchorUtenti.containsAll(nuovo.anchorUtenti)
                || !stato.anchorAttivita.containsAll(nuovo.anchorAttivita)) { throw conflitto(); }
        if (!CaricatoreContestoJdbc.globale(piano)) {
            if (!stato.prima.keySet().equals(nuovo.prima.keySet())) { throw conflitto(); }
            for (var g : nuovo.gruppi) {
                var precedente = stato.gruppi.stream().filter(x -> x.getIdGruppoTemporaneo()
                        .equals(g.getIdGruppoTemporaneo())).findFirst().orElseThrow(LockOperazioniJdbc::conflitto);
                if (!precedente.getIdPartecipanti().equals(g.getIdPartecipanti())) { throw conflitto(); }
            }
        }
        stato.adotta(nuovo);
    }

    private void anchor(String tabella, String colonna, Collection<Long> ids) {
        for (Long id : ids.stream().sorted().toList()) {
            jdbc.query("SELECT " + colonna + " FROM " + tabella + " WHERE " + colonna + " = ? FOR UPDATE",
                    (rs, n) -> rs.getLong(1), id);
        }
    }

    private void righe(StatoPersistenza s, TipoEntita tipo, String tabella, String colonna) {
        for (Long id : s.prima.keySet().stream().filter(k -> k.tipo() == tipo)
                .map(StatoPersistenza.Chiave::id).sorted().toList()) {
            List<Long> trovate = jdbc.query("SELECT " + colonna + " FROM " + tabella
                    + " WHERE " + colonna + " = ? FOR UPDATE", (rs, n) -> rs.getLong(1), id);
            if (trovate.size() != 1) { throw conflitto(); }
        }
    }

    private static EccezioneApplicativa conflitto() { return new EccezioneApplicativa(CodiceErrore.CONFLITTO); }
    private record Appartenenza(Long cliente, Long gruppo) { }
}
