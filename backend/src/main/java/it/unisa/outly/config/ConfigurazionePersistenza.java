package it.unisa.outly.config;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.storage.AttivitaDao;
import it.unisa.outly.storage.CaricatoreContestoJdbc;
import it.unisa.outly.storage.FlushContestoJdbc;
import it.unisa.outly.storage.GruppoTemporaneoDao;
import it.unisa.outly.storage.LockOperazioniJdbc;
import it.unisa.outly.storage.PrenotazioneDao;
import it.unisa.outly.storage.RichiestaOrganizzatoreDao;
import it.unisa.outly.storage.RunnerOperazioniJdbc;
import it.unisa.outly.storage.SegnalazioneDao;
import it.unisa.outly.storage.UtenteDao;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
public class ConfigurazionePersistenza {
    @Bean public Clock orologioOperazioni() { return Clock.system(ZoneId.of("Europe/Rome")); }

    @Bean public Cataloghi cataloghiOperazioni(ObjectMapper mapper) throws IOException {
        try (InputStream input = new ClassPathResource("cataloghi-outly.json").getInputStream()) {
            JsonNode radice = mapper.readTree(input);
            Cataloghi cataloghi = mapper.treeToValue(radice.required("cataloghi"), Cataloghi.class);
            if (cataloghi.politicaTipologiaEsercizio() != Cataloghi.PoliticaTipologiaEsercizio.LIBERA
                    || cataloghi.province().size() != 110 || !cataloghi.interessi().isEmpty()) {
                throw new IllegalStateException("Cataloghi non corrispondenti alla politica approvata");
            }
            return cataloghi;
        }
    }

    @Bean public UtenteDao utenteDao(JdbcTemplate jdbc) { return new UtenteDao(jdbc); }
    @Bean public AttivitaDao attivitaDao(JdbcTemplate jdbc) { return new AttivitaDao(jdbc); }
    @Bean public PrenotazioneDao prenotazioneDao(JdbcTemplate jdbc) { return new PrenotazioneDao(jdbc); }
    @Bean public RichiestaOrganizzatoreDao richiestaOrganizzatoreDao(JdbcTemplate jdbc) {
        return new RichiestaOrganizzatoreDao(jdbc);
    }
    @Bean public GruppoTemporaneoDao gruppoTemporaneoDao(JdbcTemplate jdbc) { return new GruppoTemporaneoDao(jdbc); }
    @Bean public SegnalazioneDao segnalazioneDao(JdbcTemplate jdbc) { return new SegnalazioneDao(jdbc); }

    @Bean public RunnerOperazioni runnerOperazioni(PlatformTransactionManager gestore, JdbcTemplate jdbc,
            ObjectMapper mapper, @Qualifier("orologioOperazioni") Clock orologio,
            @Qualifier("cataloghiOperazioni") Cataloghi cataloghi, UtenteDao utenti, AttivitaDao attivita,
            PrenotazioneDao prenotazioni, RichiestaOrganizzatoreDao richieste,
            GruppoTemporaneoDao gruppi, SegnalazioneDao segnalazioni) {
        CaricatoreContestoJdbc caricatore = new CaricatoreContestoJdbc(jdbc, utenti, attivita,
                prenotazioni, richieste, gruppi, segnalazioni);
        LockOperazioniJdbc lock = new LockOperazioniJdbc(jdbc, caricatore);
        FlushContestoJdbc flush = new FlushContestoJdbc(jdbc, utenti, attivita,
                prenotazioni, richieste, gruppi, segnalazioni);
        return new RunnerOperazioniJdbc(gestore, caricatore, lock, flush, orologio, cataloghi);
    }
}
