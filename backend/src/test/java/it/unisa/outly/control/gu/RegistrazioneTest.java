package it.unisa.outly.control.gu;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.control.gu.DatiGu.Profilo;
import it.unisa.outly.control.gu.DatiGu.Registrazione;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.UtenteRegistrato;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistrazioneTest {
    private static final String EMAIL = "mario@example.it";
    private static final String PHONE = "123 456 7890";
    private static final Long NEW_ID = 501L;
    private final GestioneProfiloControl control = new GestioneProfiloControl();

    /** Input: dati validi, ma email già associata a un account. Esito atteso: registrazione rifiutata. */
    @Test
    @DisplayName("TC_4.1 | LN2 LCN2 LE2 FE2 EE1 LP2 FP2 LNT2 FNT2 | Email già registrata")
    void tf41EmailGiaRegistrataRifiutaLaRegistrazione() {
        CreazioneEntita creazioni = mock(CreazioneEntita.class);
        List<UtenteRegistrato> utenti = new ArrayList<>(List.of(
                new Cliente(1L, profilo("Mario", "Rossi", EMAIL, PHONE))));

        assertThrows(RuntimeException.class,
                () -> control.registra(contesto(utenti, creazioni), registrazione("Password1!")));

        verify(creazioni, never()).creaCliente(any(DatiProfilo.class));
    }

    /** Input: password di lunghezza valida, ma senza lettera maiuscola. Esito atteso: registrazione non consentita. */
    @Test
    @DisplayName("TC_4.2 | LN2 LCN2 LE2 FE2 EE2 LP2 FP1 LNT2 FNT2 | Formato password non valido")
    void tf42FormatoPasswordNonValidoRifiutaLaRegistrazione() {
        CreazioneEntita creazioni = mock(CreazioneEntita.class);

        assertThrows(RuntimeException.class,
                () -> control.registra(contesto(new ArrayList<>(), creazioni), registrazione("password1!")));

        verify(creazioni, never()).creaCliente(any(DatiProfilo.class));
    }

    /** Input: nome vuoto e tutti gli altri dati validi. Esito atteso: registrazione non consentita. */
    @Test
    @DisplayName("TC_4.3 | LN1 LCN2 LE2 FE2 EE2 LP2 FP2 LNT2 FNT2 | Lunghezza nome non valida")
    void tf43LunghezzaNomeNonValidaRifiutaLaRegistrazione() {
        CreazioneEntita creazioni = mock(CreazioneEntita.class);

        assertThrows(RuntimeException.class, () -> control.registra(
                contesto(new ArrayList<>(), creazioni),
                new Registrazione("", "Rossi", EMAIL, "Password1!".toCharArray(), PHONE)));

        verify(creazioni, never()).creaCliente(any(DatiProfilo.class));
    }

    /** Input: cognome vuoto e tutti gli altri dati validi. Esito atteso: registrazione non consentita. */
    @Test
    @DisplayName("TC_4.4 | LN2 LCN1 LE2 FE2 EE2 LP2 FP2 LNT2 FNT2 | Lunghezza cognome non valida")
    void tf44LunghezzaCognomeNonValidaRifiutaLaRegistrazione() {
        CreazioneEntita creazioni = mock(CreazioneEntita.class);

        assertThrows(RuntimeException.class, () -> control.registra(
                contesto(new ArrayList<>(), creazioni),
                new Registrazione("Mario", "", EMAIL, "Password1!".toCharArray(), PHONE)));

        verify(creazioni, never()).creaCliente(any(DatiProfilo.class));
    }

    /** Input: telefono di 12 caratteri ma con separatori non ammessi. Esito atteso: registrazione non consentita. */
    @Test
    @DisplayName("TC_4.5 | LN2 LCN2 LE2 FE2 EE2 LP2 FP2 LNT2 FNT1 | Numero di telefono non valido")
    void tf45FormatoNumeroTelefonoNonValidoRifiutaLaRegistrazione() {
        CreazioneEntita creazioni = mock(CreazioneEntita.class);
        Registrazione dati = new Registrazione(
                "Mario", "Rossi", EMAIL, "Password1!".toCharArray(), "123-456-7890");

        EccezioneApplicativa errore = assertThrows(EccezioneApplicativa.class,
                () -> control.registra(contesto(new ArrayList<>(), creazioni), dati));

        assertEquals(CodiceErrore.DATI_NON_VALIDI, errore.getCodice());
        verify(creazioni, never()).creaCliente(any(DatiProfilo.class));
    }

    /** Input: tutti i dati validi e email non ancora associata. Esito atteso: account creato con i dati inseriti. */
    @Test
    @DisplayName("TC_4.6 | LN2 LCN2 LE2 FE2 EE2 LP2 FP2 LNT2 FNT2 | Registrazione completata")
    void tf46RegistrazioneCompletata() {
        CreazioneEntita creazioni = mock(CreazioneEntita.class);
        Cliente nuovoCliente = new Cliente(NEW_ID,
                profilo("Mario", "Rossi", EMAIL, PHONE));
        when(creazioni.creaCliente(any(DatiProfilo.class))).thenReturn(nuovoCliente);
        List<UtenteRegistrato> utenti = new ArrayList<>();

        Profilo risultato = control.registra(contesto(utenti, creazioni), registrazione("Password1!"));

        assertEquals(NEW_ID, risultato.idUtente());
        assertEquals("Mario", risultato.nome());
        assertEquals("Rossi", risultato.cognome());
        assertEquals(EMAIL, risultato.email());
        assertEquals(PHONE, risultato.telefono());
        assertEquals(List.of(nuovoCliente), utenti);
        verify(creazioni).creaCliente(any(DatiProfilo.class));
    }

    private ContestoOperazione contesto(List<UtenteRegistrato> utenti, CreazioneEntita creazioni) {
        return new ContestoOperazione(utenti, List.of(), List.of(), List.of(), List.of(), List.of(),
                creazioni, LocalDateTime.of(2026, 12, 1, 10, 0),
                new Cataloghi(Set.of(), Set.of(), Set.of(), Set.of(), Set.of()),
                List.of(), id -> Optional.empty());
    }

    private Registrazione registrazione(String password) {
        return new Registrazione("Mario", "Rossi", EMAIL, password.toCharArray(), PHONE);
    }

    private DatiProfilo profilo(String nome, String cognome, String email, String telefono) {
        return new DatiProfilo(nome, cognome, email, "pbkdf2-sha256$1$YQ==$Yg==", telefono);
    }
}
