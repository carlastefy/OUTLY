package it.unisa.outly.control.gp;

import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.api.gp.PrenotazioneRestController;
import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.control.gp.PrenotazioneControl.RigaOrganizzatore;
import it.unisa.outly.control.gp.PrenotazioneControl.VistaOrganizzatore;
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
import it.unisa.outly.model.StatoPrenotazione;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class VisualizzaPrenotatiTest {
    private static final Long O1 = 1L;
    private static final Long O2 = 2L;
    private static final Long C1 = 11L;
    private static final Long C2 = 12L;
    private static final Long C3 = 13L;
    private static final Long A1 = 101L;
    private static final Long A2 = 102L;
    private static final Long A3 = 103L;
    private static final Long A4 = 104L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime BOOKED_AT = LocalDateTime.of(2026, 11, 30, 9, 0);
    private final PrenotazioneControl control = new PrenotazioneControl();

    @Test
    @DisplayName("TC_3.7 | VP_AUT2 VP_RU2 VP_TIT2 VP_REC2 VP_NP2 | Una prenotazione")
    void tc37ReturnsSingleBookingForSelectedActivity() {
        ContestoOperazione context = context(dataset(false));

        VistaOrganizzatore result = assertInstanceOf(VistaOrganizzatore.class,
                control.visualizzaPrenotati(context, O1, A1));

        assertEquals(A1, result.idAttivita());
        assertEquals(List.of(expectedFirstRow()), result.prenotazioni());
    }

    @Test
    @DisplayName("TC_3.8 | VP_AUT2 VP_RU2 VP_TIT2 VP_REC2 VP_NP3 | Include le annullate, esclude altre attività")
    void tc38ReturnsConfirmedAndCancelledBookingsOnlyForSelectedActivity() {
        ContestoOperazione context = context(dataset(true));
        RigaOrganizzatore cancelled = new RigaOrganizzatore(202L, C2, "Beta", "Test",
                "beta@example.invalid", BOOKED_AT.plusMinutes(5), StatoPrenotazione.ANNULLATA, null);

        VistaOrganizzatore result = assertInstanceOf(VistaOrganizzatore.class,
                control.visualizzaPrenotati(context, O1, A1));

        assertAll(() -> assertEquals(A1, result.idAttivita()),
                () -> assertEquals(2, result.prenotazioni().size()),
                () -> assertEquals(Set.of(expectedFirstRow(), cancelled), Set.copyOf(result.prenotazioni())));
    }

    @Test
    @DisplayName("TC_3.9 | VP_AUT2 VP_RU2 VP_TIT2 VP_REC2 VP_NP1 | Elenco vuoto con esito positivo")
    void tc39ReturnsEmptyOrganizerViewForActivityWithoutBookings() {
        ContestoOperazione context = context(dataset(true));

        VistaOrganizzatore result = assertInstanceOf(VistaOrganizzatore.class,
                control.visualizzaPrenotati(context, O1, A2));

        assertEquals(A2, result.idAttivita());
        assertTrue(result.prenotazioni().isEmpty());
    }

    @Test
    @DisplayName("TC_4.0 | VP_AUT1 | Sessione assente o non valida: accesso negato prima del recupero")
    void tc40RejectsMissingOrInvalidSessionAtApiBoundary() {
        RunnerOperazioni runner = mock(RunnerOperazioni.class);
        PrenotazioneRestController api = new PrenotazioneRestController(runner);
        MockHttpServletRequest request = new MockHttpServletRequest();

        EccezioneApplicativa absent = assertThrows(EccezioneApplicativa.class,
                () -> api.visualizzaPrenotati(A1, request));
        assertEquals(CodiceErrore.NON_AUTENTICATO, absent.getCodice());
        request.getSession().setAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE, "invalid-session-id");
        EccezioneApplicativa invalid = assertThrows(EccezioneApplicativa.class,
                () -> api.visualizzaPrenotati(A1, request));
        assertEquals(CodiceErrore.NON_AUTENTICATO, invalid.getCodice());
        verifyNoInteractions(runner);
    }

    @Test
    @DisplayName("TC_4.1 | VP_AUT2 VP_RU1 | Accesso negato al cliente autenticato non prenotato")
    void tc41RejectsAuthenticatedClientNotBookedForSelectedActivity() {
        ContestoOperazione context = context(dataset(true));
        assertInstanceOf(Cliente.class, context.profilo(C3).orElseThrow());
        assertTrue(context.prenotazioni().stream()
                .noneMatch(p -> p.getIdCliente().equals(C3) && p.getIdAttivita().equals(A1)));

        EccezioneApplicativa error = assertThrows(EccezioneApplicativa.class,
                () -> control.visualizzaPrenotati(context, C3, A1));

        assertEquals(CodiceErrore.VIETATO, error.getCodice());
    }

    @Test
    @DisplayName("TC_4.2 | VP_AUT2 VP_RU2 VP_TIT1 | Accesso negato a un altro organizzatore")
    void tc42RejectsOrganizerRequestingAnotherOwnersActivity() {
        ContestoOperazione context = context(dataset(true));
        assertInstanceOf(Organizzatore.class, context.profilo(O1).orElseThrow());
        assertEquals(O2, context.attivitaPresente(A3).orElseThrow().getIdOrganizzatore());

        EccezioneApplicativa error = assertThrows(EccezioneApplicativa.class,
                () -> control.visualizzaPrenotati(context, O1, A3));

        assertEquals(CodiceErrore.VIETATO, error.getCodice());
    }

    @Test
    @DisplayName("TC_4.3 | VP_AUT2 VP_RU2 VP_TIT2 VP_REC1 | Errore di recupero distinto da un elenco vuoto")
    void tc43PropagatesTechnicalRetrievalFailureInsteadOfReturningEmptyView() {
        Collection<Prenotazione> bookings = mock();
        EccezioneApplicativa unavailable = new EccezioneApplicativa(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE);
        when(bookings.iterator()).thenThrow(unavailable);
        ContestoOperazione context = context(bookings);
        assertInstanceOf(Organizzatore.class, context.profilo(O1).orElseThrow());
        assertEquals(O1, context.attivitaPresente(A1).orElseThrow().getIdOrganizzatore());

        EccezioneApplicativa error = assertThrows(EccezioneApplicativa.class,
                () -> control.visualizzaPrenotati(context, O1, A1));

        assertSame(unavailable, error);
        assertEquals(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE, error.getCodice());
        verify(bookings).iterator();
    }

    private RigaOrganizzatore expectedFirstRow() {
        return new RigaOrganizzatore(201L, C1, "Alfa", "Test", "alfa@example.invalid",
                BOOKED_AT, StatoPrenotazione.CONFERMATA, 10);
    }

    private List<Prenotazione> dataset(boolean includeCancelled) {
        Prenotazione first = new Prenotazione(201L, C1, A1, BOOKED_AT);
        Prenotazione sameOwner = new Prenotazione(203L, C3, A4, BOOKED_AT.plusMinutes(10));
        Prenotazione otherOwner = new Prenotazione(204L, C3, A3, BOOKED_AT.plusMinutes(15));
        if (includeCancelled) {
            return List.of(first, new Prenotazione(202L, C2, A1, BOOKED_AT.plusMinutes(5),
                    StatoPrenotazione.ANNULLATA), sameOwner, otherOwner);
        }
        return List.of(first, sameOwner, otherOwner);
    }

    private ContestoOperazione context(Collection<Prenotazione> bookings) {
        return new ContestoOperazione(
                List.of(organizer(O1, "Ownerone"), organizer(O2, "Ownertwo"),
                        new Cliente(C1, profile("Alfa")), new Cliente(C2, profile("Beta")),
                        new Cliente(C3, profile("Gamma"))),
                List.of(activity(A1, O1), activity(A2, O1), activity(A3, O2), activity(A4, O1)),
                bookings, List.of(), List.of(),
                List.of(new GruppoTemporaneo(301L, A1), new GruppoTemporaneo(303L, A3),
                        new GruppoTemporaneo(304L, A4)),
                mock(CreazioneEntita.class), NOW,
                new Cataloghi(Set.of("Workshop"), Set.of("SA"), Set.of(), Set.of(), Set.of("Workshop")),
                List.of(), id -> Optional.empty());
    }

    private Organizzatore organizer(Long id, String name) {
        return new Organizzatore(id, profile(name), PreferenzeCliente.nonSelezionate(), 10,
                id, new DatiEsercizio("00000000000", "Synthetic workshop", "Workshop",
                        "Synthetic address", "Synthetic description", "synthetic-document"), id);
    }

    private DatiProfilo profile(String name) {
        return new DatiProfilo(name, "Test", name.toLowerCase(java.util.Locale.ROOT) + "@example.invalid",
                "pbkdf2-sha256$1$YQ==$Yg==", "0000000000");
    }

    private Attivita activity(Long id, Long owner) {
        return new Attivita(id, owner, new DatiAttivita("Workshop di ceramica vietrese", "synthetic-photo",
                "Synthetic workshop description", LocalDate.of(2026, 12, 10), LocalTime.of(15, 0),
                new Luogo("Synthetic address", "Salerno", "SA"), BigDecimal.ZERO, 90, Livello.BASSA,
                Set.of(), "Workshop", Livello.BASSA, Livello.BASSA, 10));
    }
}
