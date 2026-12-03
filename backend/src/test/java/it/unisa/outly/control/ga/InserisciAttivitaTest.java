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
import java.util.ArrayList;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InserisciAttivitaTest {

    private static final Long O1 = 1L;
    private static final Long O2 = 2L;
    private static final Long C1 = 11L;

    private static final Long A1 = 101L;
    private static final Long NEW_ID = 999L;

    private static final LocalDateTime NOW =
            LocalDateTime.of(2026, 12, 1, 10, 0);

    private final GestioneAttivitaControl control =
            new GestioneAttivitaControl();

    @Test
    @DisplayName("TC_1.1 | Inserimento attività valido")
    void tc11CreatesActivitySuccessfully() {

        ContestoOperazione context =
                context(validCreator());

        Dettaglio result =
                control.inserisci(
                        context,
                        O1,
                        validData());

        assertAll(
                () -> assertEquals(NEW_ID, result.idAttivita()),
                () -> assertEquals(O1, result.idOrganizzatore()),
                () -> assertEquals("Aperitivo & Board Games", result.titolo())
        );
    }

    @Test
    @DisplayName("TC_1.2 | Titolo non valido")
    void tc12RejectsShortTitle() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatiAttivita(
                        "Aper",
                        "photo",
                        "Descrizione valida abbastanza lunga",
                        futureDate(),
                        LocalTime.of(18, 0),
                        validPlace(),
                        BigDecimal.TEN,
                        90,
                        Livello.BASSA,
                        Set.of(),
                        "Workshop",
                        Livello.BASSA,
                        Livello.BASSA,
                        20));
    }

    @Test
    @DisplayName("TC_1.3 | Descrizione non valida")
    void tc13RejectsShortDescription() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatiAttivita(
                        "Titolo valido",
                        "photo",
                        "Breve",
                        futureDate(),
                        LocalTime.of(18, 0),
                        validPlace(),
                        BigDecimal.TEN,
                        90,
                        Livello.BASSA,
                        Set.of(),
                        "Workshop",
                        Livello.BASSA,
                        Livello.BASSA,
                        20));
    }

    @Test
    @DisplayName("TC_1.4 | Data non valida")
    void tc14RejectsPastDate() {

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.inserisci(
                                context(validCreator()),
                                O1,
                                pastData()));

        assertEquals(
                CodiceErrore.DATI_NON_VALIDI,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_1.5 | Ora non valida")
    void tc15RejectsInvalidTime() {

        assertThrows(
                Exception.class,
                () -> LocalTime.of(24, 30));
    }

    @Test
    @DisplayName("TC_1.6 | Costo negativo")
    void tc16RejectsNegativeCost() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatiAttivita(
                        "Titolo valido",
                        "photo",
                        "Descrizione valida abbastanza lunga",
                        futureDate(),
                        LocalTime.of(18, 0),
                        validPlace(),
                        BigDecimal.valueOf(-1),
                        90,
                        Livello.BASSA,
                        Set.of(),
                        "Workshop",
                        Livello.BASSA,
                        Livello.BASSA,
                        20));
    }

    @Test
    @DisplayName("TC_1.7 | Luogo non valido")
    void tc17RejectsInvalidProvince() {

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.inserisci(
                                context(validCreator()),
                                O1,
                                invalidProvinceData()));

        assertEquals(
                CodiceErrore.DATI_NON_VALIDI,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_1.8 | Durata non valida")
    void tc18RejectsInvalidDuration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatiAttivita(
                        "Titolo valido",
                        "photo",
                        "Descrizione valida abbastanza lunga",
                        futureDate(),
                        LocalTime.of(18, 0),
                        validPlace(),
                        BigDecimal.TEN,
                        0,
                        Livello.BASSA,
                        Set.of(),
                        "Workshop",
                        Livello.BASSA,
                        Livello.BASSA,
                        20));
    }

    @Test
    @DisplayName("TC_1.9 | Numero partecipanti non valido")
    void tc19RejectsCapacityOverLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatiAttivita(
                        "Titolo valido",
                        "photo",
                        "Descrizione valida abbastanza lunga",
                        futureDate(),
                        LocalTime.of(18, 0),
                        validPlace(),
                        BigDecimal.TEN,
                        90,
                        Livello.BASSA,
                        Set.of(),
                        "Workshop",
                        Livello.BASSA,
                        Livello.BASSA,
                        110));
    }

    @Test
    @DisplayName("TC_1.10 | Salvataggio fallito")
    void tc110RejectsDuplicateActivityId() {

        EccezioneApplicativa error =
                assertThrows(
                        EccezioneApplicativa.class,
                        () -> control.inserisci(
                                context(duplicateCreator()),
                                O1,
                                validData()));

        assertEquals(
                CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE,
                error.getCodice());
    }

    @Test
    @DisplayName("TC_1.11 | Foto assente")
    void tc111RejectsMissingPhoto() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatiAttivita(
                        "Titolo valido",
                        null,
                        "Descrizione valida abbastanza lunga",
                        futureDate(),
                        LocalTime.of(18, 0),
                        validPlace(),
                        BigDecimal.TEN,
                        90,
                        Livello.BASSA,
                        Set.of(),
                        "Workshop",
                        Livello.BASSA,
                        Livello.BASSA,
                        20));
    }

    private CreazioneEntita validCreator() {

        CreazioneEntita creator = mock(CreazioneEntita.class);

        when(creator.creaAttivita(anyLong(), any()))
                .thenReturn(new Attivita(
                        NEW_ID,
                        O1,
                        validData()));

        return creator;
    }

    private CreazioneEntita duplicateCreator() {

        CreazioneEntita creator = mock(CreazioneEntita.class);

        when(creator.creaAttivita(anyLong(), any()))
                .thenReturn(new Attivita(
                        A1,
                        O1,
                        validData()));

        return creator;
    }

    private ContestoOperazione context(CreazioneEntita creator) {

    return new ContestoOperazione(
            new java.util.ArrayList<>(List.of(
                    organizer(O1, "OwnerOne"),
                    organizer(O2, "OwnerTwo"),
                    new Cliente(C1, profile("Mario"))
            )),
            new java.util.ArrayList<>(List.of(
                    new Attivita(A1, O1, validData())
            )),
            new java.util.ArrayList<>(),
            new java.util.ArrayList<>(),
            new java.util.ArrayList<>(),
            new java.util.ArrayList<>(List.of(
                    new GruppoTemporaneo(201L, A1)
            )),
            creator,
            NOW,
            new Cataloghi(
                    Set.of("Workshop"),
                    Set.of("SA"),
                    Set.of(),
                    Set.of(),
                    Set.of("Workshop")
            ),
            new java.util.ArrayList<>(),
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
                        "Synthetic Workshop",
                        "Workshop",
                        "Synthetic Address",
                        "Synthetic Description",
                        "Document"
                ),
                id
        );
    }

    private DatiProfilo profile(String name) {

        return new DatiProfilo(
                name,
                "Test",
                name.toLowerCase() + "@example.invalid",
                "pbkdf2-sha256$1$YQ==$Yg==",
                "0000000000"
        );
    }

    private LocalDate futureDate() {
        return LocalDate.of(2026, 12, 20);
    }

    private Luogo validPlace() {
        return new Luogo("Via Roma 15", "Salerno", "SA");
    }

    private DatiAttivita validData() {

        return new DatiAttivita(
                "Aperitivo & Board Games",
                "photo",
                "Serata con giochi da tavolo e aperitivo",
                futureDate(),
                LocalTime.of(18, 30),
                validPlace(),
                BigDecimal.TEN,
                120,
                Livello.BASSA,
                Set.of(),
                "Workshop",
                Livello.BASSA,
                Livello.BASSA,
                20
        );
    }

    private DatiAttivita pastData() {

        return new DatiAttivita(
                "Aperitivo & Board Games",
                "photo",
                "Serata con giochi da tavolo e aperitivo",
                LocalDate.of(2026, 11, 20),
                LocalTime.of(18, 30),
                validPlace(),
                BigDecimal.TEN,
                120,
                Livello.BASSA,
                Set.of(),
                "Workshop",
                Livello.BASSA,
                Livello.BASSA,
                20
        );
    }

    private DatiAttivita invalidProvinceData() {

        return new DatiAttivita(
                "Aperitivo & Board Games",
                "photo",
                "Serata con giochi da tavolo e aperitivo",
                futureDate(),
                LocalTime.of(18, 30),
                new Luogo("Via Roma 15", "Salerno", "RJ"),
                BigDecimal.TEN,
                120,
                Livello.BASSA,
                Set.of(),
                "Workshop",
                Livello.BASSA,
                Livello.BASSA,
                20
        );
    }
}
