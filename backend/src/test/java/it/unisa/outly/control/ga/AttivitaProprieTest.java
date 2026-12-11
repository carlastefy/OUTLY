package it.unisa.outly.control.ga;

import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.Livello;
import it.unisa.outly.model.Luogo;
import it.unisa.outly.model.Organizzatore;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AttivitaProprieTest {
    private final GestioneAttivitaControl control = new GestioneAttivitaControl();

    @Test
    void returnsOnlyOwnedActivitiesIncludingPastOnes() {
        ContestoOperazione c = mock(ContestoOperazione.class);
        when(c.profilo(1L)).thenReturn(Optional.of(mock(Organizzatore.class)));
        when(c.adesso()).thenReturn(LocalDateTime.of(2026, 12, 11, 12, 0));
        when(c.attivita()).thenReturn(List.of(activity(10L, 1L), activity(11L, 2L), activity(12L, 1L)));
        assertEquals(List.of(10L, 12L), control.proprie(c, 1L).stream().map(a -> a.idAttivita()).toList());
    }

    @Test
    void rejectsClientAndMissingIdentity() {
        ContestoOperazione c = mock(ContestoOperazione.class);
        when(c.profilo(1L)).thenReturn(Optional.of(mock(Cliente.class)));
        assertEquals(CodiceErrore.VIETATO,
                assertThrows(EccezioneApplicativa.class, () -> control.proprie(c, 1L)).getCodice());
        assertEquals(CodiceErrore.NON_AUTENTICATO,
                assertThrows(EccezioneApplicativa.class, () -> control.proprie(c, null)).getCodice());
    }

    private Attivita activity(Long id, Long owner) {
        return new Attivita(id, owner, new DatiAttivita("Synthetic workshop", "photo",
                "Synthetic activity description", LocalDate.of(2026, 12, 1), LocalTime.NOON,
                new Luogo("Via Roma 1", "Salerno", "SA"), BigDecimal.TEN, 60, Livello.BASSA,
                Set.of(), "Cultura", Livello.BASSA, Livello.BASSA, 10));
    }
}
