package it.unisa.outly.storage;

import it.unisa.outly.model.GruppoTemporaneo;
import it.unisa.outly.model.StatoGruppo;
import it.unisa.outly.model.Vincoli;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public final class GruppoTemporaneoDao {
    private final JdbcTemplate jdbc;
    private final RowMapper<GruppoTemporaneo> mapper;

    public GruppoTemporaneoDao(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
        mapper = (rs, indice) -> {
            Long id = rs.getObject("id_gruppo_temporaneo", Long.class);
            List<Long> partecipanti = this.jdbc.query("""
                    SELECT id_cliente FROM clientegruppo WHERE id_gruppo_temporaneo = ? ORDER BY id_cliente
                    """, (membro, posizione) -> membro.getObject("id_cliente", Long.class), id);
            return new GruppoTemporaneo(id, rs.getObject("id_attivita", Long.class),
                    StatoGruppo.valueOf(rs.getString("stato")), partecipanti);
        };
    }

    public Optional<GruppoTemporaneo> cercaPerId(Long idGruppo) {
        return CreazioneEntitaJdbc.singolo(jdbc.query(
                "SELECT * FROM gruppotemporaneo WHERE id_gruppo_temporaneo = ?", mapper, Vincoli.id(idGruppo)));
    }

    public List<GruppoTemporaneo> caricaTutti() {
        return jdbc.query("SELECT * FROM gruppotemporaneo ORDER BY id_gruppo_temporaneo", mapper);
    }

    public Optional<GruppoTemporaneo> cercaPerAttivita(Long idAttivita) {
        return CreazioneEntitaJdbc.singolo(jdbc.query(
                "SELECT * FROM gruppotemporaneo WHERE id_attivita = ?", mapper, Vincoli.id(idAttivita)));
    }

    public List<GruppoTemporaneo> cercaPerCliente(Long idCliente) {
        return jdbc.query("""
                SELECT g.* FROM gruppotemporaneo g
                JOIN clientegruppo cg ON cg.id_gruppo_temporaneo = g.id_gruppo_temporaneo
                WHERE cg.id_cliente = ? ORDER BY g.id_gruppo_temporaneo
                """, mapper, Vincoli.id(idCliente));
    }

    public void aggiorna(GruppoTemporaneo gruppo) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Objects.requireNonNull(gruppo);
        Long idGruppo = gruppo.getIdGruppoTemporaneo();
        Set<Long> desiderati = gruppo.getIdPartecipanti();
        desiderati.forEach(Vincoli::id);
        Vincoli.stato(gruppo.getStato() != StatoGruppo.CHIUSO || desiderati.isEmpty());
        CreazioneEntitaJdbc.modificaRiga(jdbc, """
                UPDATE gruppotemporaneo SET stato = ? WHERE id_gruppo_temporaneo = ? AND id_attivita = ?
                """, gruppo.getStato().name(), idGruppo, gruppo.getIdAttivita());
        Set<Long> esistenti = new LinkedHashSet<>(jdbc.query("""
                SELECT id_cliente FROM clientegruppo WHERE id_gruppo_temporaneo = ? ORDER BY id_cliente
                """, (rs, indice) -> Vincoli.id(rs.getObject("id_cliente", Long.class)), idGruppo));
        for (Long idCliente : esistenti) {
            if (!desiderati.contains(idCliente)) {
                CreazioneEntitaJdbc.modificaRiga(jdbc, """
                        DELETE FROM clientegruppo WHERE id_gruppo_temporaneo = ? AND id_cliente = ?
                        """, idGruppo, idCliente);
            }
        }
        for (Long idCliente : desiderati.stream().sorted().toList()) {
            if (!esistenti.contains(idCliente)) {
                CreazioneEntitaJdbc.inserisciRiga(jdbc, """
                        INSERT INTO clientegruppo (id_cliente, id_gruppo_temporaneo) VALUES (?, ?)
                        """, idCliente, idGruppo);
            }
        }
    }

    GruppoTemporaneo inserisci(Long idAttivita) {
        CreazioneEntitaJdbc.richiediTransazione(jdbc);
        Vincoli.id(idAttivita);
        long id = CreazioneEntitaJdbc.inserisciConChiave(jdbc,
                "INSERT INTO gruppotemporaneo (id_attivita, stato) VALUES (?, 'APERTO')", idAttivita);
        return new GruppoTemporaneo(id, idAttivita);
    }
}
