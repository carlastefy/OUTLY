package it.unisa.outly.control.ga;

import it.unisa.outly.api.ga.RisposteAttivita.Dettaglio;
import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.GruppoTemporaneo;
import it.unisa.outly.model.Livello;
import it.unisa.outly.model.Luogo;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.PreferenzeCliente;
import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.StatoAttivita;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ModificaAttivitaTest {

    private static final Long O1 = 1L;
    private static final Long O2 = 2L;
    private static final Long C1 = 11L;

    private static final Long A1 = 101L;
    private static final Long A2 = 102L;

    private static final LocalDateTime NOW =
            LocalDateTime.of(2026, 12, 1, 10, 0);

    private final GestioneAttivitaControl control =
            new GestioneAttivitaControl();

    @Test
    @DisplayName("TC_3.1 | Modifica effettuata con successo")
    void tc31ModifySuccessfully() {

        ContestoOperazione context =
                context(List.of(), activity(A1, O1));

        DatiAttivita nuoviDati = validData(
                LocalDate.of(2026, 12, 20),
                LocalTime.of(18, 0),
                20
        );

        Dettaglio result =
                control.modifica(context, O1, A1, nuoviDati);

        assertAll(
                () -> assertEquals(A1, result.idAttivita()),
                () -> assertEquals("Nuovo workshop", result.titolo()),
                () -> assertEquals(20, result.numeroMassimoPartecipanti())
        );
    }

    @Test
    @DisplayName("TC_3.2 | Attività inesistente")
    void tc32ActivityNotFound() {

        ContestoOperazione context =
                context(List.of());

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.modifica(
                                context,
                                O1,
                                999L,
                                validData(
                                        LocalDate.of(2026, 12, 20),
                                        LocalTime.of(18, 0),
                                        20)
                        ));

        assertEquals(
                CodiceErrore.NON_TROVATO,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_3.3 | Attività appartenente ad altro organizzatore")
    void tc33WrongOwner() {

        ContestoOperazione context =
                context(List.of(), activity(A1, O2));

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.modifica(
                                context,
                                O1,
                                A1,
                                validData(
                                        LocalDate.of(2026, 12, 20),
                                        LocalTime.of(18, 0),
                                        20)
                        ));

        assertEquals(
                CodiceErrore.VIETATO,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_3.4 | Utente autenticato ma non organizzatore")
    void tc34ClientCannotModify() {

        ContestoOperazione context =
                context(List.of(), activity(A1, O1));

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.modifica(
                                context,
                                C1,
                                A1,
                                validData(
                                        LocalDate.of(2026, 12, 20),
                                        LocalTime.of(18, 0),
                                        20)
                        ));

        assertEquals(
                CodiceErrore.VIETATO,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_3.5 | Attività non modificabile")
    void tc35ActivityNotModifiable() {

        Attivita concluded =
                new Attivita(
                        A1,
                        O1,
                        validData(
                                LocalDate.of(2026, 11, 20),
                                LocalTime.of(10, 0),
                                20),
                        StatoAttivita.CONCLUSA);

        ContestoOperazione context =
                context(List.of(), concluded);

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.modifica(
                                context,
                                O1,
                                A1,
                                validData(
                                        LocalDate.of(2026, 12, 20),
                                        LocalTime.of(18, 0),
                                        20)
                        ));

        assertEquals(
                CodiceErrore.CONFLITTO,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_3.6 | Modifica entro 48 ore")
    void tc36ModificationTooLate() {

        ContestoOperazione context =
                context(List.of(), activity(A1, O1));

        DatiAttivita newData =
                validData(
                        LocalDate.of(2026, 12, 2),
                        LocalTime.of(9, 0),
                        20);

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.modifica(
                                context,
                                O1,
                                A1,
                                newData
                        ));

        assertEquals(
                CodiceErrore.CONFLITTO,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_3.7 | Capienza inferiore alle prenotazioni")
    void tc37CapacityLowerThanBookings() {

        Prenotazione p1 =
                new Prenotazione(1L, C1, A1, NOW.minusDays(1));

        Prenotazione p2 =
                new Prenotazione(2L, 12L, A1, NOW.minusDays(1));

        Prenotazione p3 =
                new Prenotazione(3L, 13L, A1, NOW.minusDays(1));

        ContestoOperazione context =
                context(
                        List.of(p1, p2, p3),
                        activity(A1, O1));

        DatiAttivita updated =
                validData(
                        LocalDate.of(2026, 12, 20),
                        LocalTime.of(18, 0),
                        2);

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.modifica(
                                context,
                                O1,
                                A1,
                                updated));

        assertEquals(
                CodiceErrore.CONFLITTO,
                error.getCodice());
    }

    private ContestoOperazione context(List<Prenotazione> bookings,
                                       Attivita... activities) {

        return new ContestoOperazione(
                List.of(
                        organizer(O1, "Mario"),
                        organizer(O2, "Luigi"),
                        new Cliente(C1, profile("Cliente"))
                ),
                List.of(activities),
                bookings,
                List.of(),
                List.of(),
                List.of(new GruppoTemporaneo(1L, A1)),
                mock(CreazioneEntita.class),
                NOW,
                new Cataloghi(
                        Set.of("Workshop"),
                        Set.of("SA"),
                        Set.of(),
                        Set.of(),
                        Set.of("Workshop")
                ),
               new ArrayList<>(),

id -> Optional.empty()
        );
    }

    private Organizzatore organizer(Long id, String name) {

        return new Organizzatore(
                id,
                profile(name),
                PreferenzeCliente.nonSelezionate(),
                10,
                id,
                new DatiEsercizio(
                        "00000000000",
                        "Workshop",
                        "Workshop",
                        "Via Roma",
                        "Descrizione",
                        "documento"),
                id
        );
    }

    private DatiProfilo profile(String name) {

        return new DatiProfilo(
                name,
                "Test",
                name.toLowerCase() + "@test.it",
                "pbkdf2-sha256$1$YQ==$Yg==",
                "1234567890"
        );
    }

    private Attivita activity(Long id, Long owner) {

        return new Attivita(
                id,
                owner,
                validData(
                        LocalDate.of(2026, 12, 20),
                        LocalTime.of(18, 0),
                        10)
        );
    }

    private DatiAttivita validData(
            LocalDate data,
            LocalTime ora,
            int maxPartecipanti) {

        return new DatiAttivita(
                "Nuovo workshop",
                "foto",
                "Descrizione valida lunga",
                data,
                ora,
                new Luogo("Via Roma 1", "Salerno", "SA"),
                BigDecimal.ZERO,
                90,
                Livello.BASSA,
                Set.of(),
                "Workshop",
                Livello.BASSA,
                Livello.BASSA,
                maxPartecipanti
        );
    }
}
