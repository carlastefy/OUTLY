package it.unisa.outly.control.ga;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.Livello;
import it.unisa.outly.model.Luogo;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class RicercaTempoTest {
    private final RicercaCompatibilitaControl control = new RicercaCompatibilitaControl();
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Test
    void ninetyMinuteActivityRequiresAtLeastNinetyAvailableMinutes() {
        assertEquals(0, searchCount(89));
        assertEquals(1, searchCount(90));
        assertEquals(1, searchCount(91));
    }

    @Test
    void omittedTimeDoesNotFilterActivities() {
        assertEquals(1, searchCount(null));
    }

    @Test
    void nonPositiveAvailableMinutesAreRejectedWithClearValidation() {
        for (int minutes : new int[]{0, -1, Integer.MIN_VALUE}) {
            IllegalArgumentException error = org.junit.jupiter.api.Assertions.assertThrows(
                    IllegalArgumentException.class, () -> criteria(minutes));
            assertEquals("Minuti disponibili non validi: inserisci un intero maggiore di zero", error.getMessage());
        }
    }

    @Test
    void largePositiveTimeHasNoUndocumentedMaximum() {
        assertEquals(1, searchCount(Integer.MAX_VALUE));
    }

    private int searchCount(Integer minutes) {
        return control.ricerca(context(), 1L, criteria(minutes)).size();
    }

    private CriteriRicerca criteria(Integer minutes) {
        return new CriteriRicerca(null, null, null, Set.of(), null, null, null, null, minutes);
    }

    private ContestoOperazione context() {
        Cliente client = new Cliente(1L, new DatiProfilo("Demo", "Client", "test@example.invalid",
                "pbkdf2-sha256$1$YQ==$Yg==", "1234567890"));
        DatiAttivita data = new DatiAttivita("Theater workshop", "demo.png", "Synthetic theater workshop",
                now.toLocalDate().plusDays(7), now.toLocalTime(),
                new Luogo("Via Roma 1", "Salerno", "SA"), BigDecimal.valueOf(20), 90,
                Livello.MEDIA, Set.of("Sedia a rotelle"), "Arte", Livello.NESSUNA, Livello.NESSUNA, 10);
        Cataloghi catalogs = new Cataloghi(Set.of("Arte"), Set.of("SA"), Set.of(),
                Set.of("Sedia a rotelle"), Set.of());
        return new ContestoOperazione(List.of(client), List.of(new Attivita(10L, 2L, data)),
                List.of(), List.of(), List.of(), List.of(), mock(CreazioneEntita.class), now,
                catalogs, List.of(), id -> Optional.empty());
    }
}
