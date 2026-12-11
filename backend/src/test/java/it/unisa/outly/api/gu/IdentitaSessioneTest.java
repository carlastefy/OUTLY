package it.unisa.outly.api.gu;

import it.unisa.outly.api.common.GestoreErroriApi;
import it.unisa.outly.api.common.SupportoApi;
import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.RunnerOperazioni;
import it.unisa.outly.model.Amministratore;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.PreferenzeCliente;
import it.unisa.outly.model.UtenteRegistrato;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IdentitaSessioneTest {
    private final List<UtenteRegistrato> utenti = new ArrayList<>();
    private MockMvc mvc;
    private final DatiProfilo profilo = new DatiProfilo("Test", "Utente", "test@example.invalid",
            "pbkdf2-sha256$1$YQ==$Yg==", "0000000000");

    @BeforeEach
    void setup() {
        ContestoOperazione contesto = new ContestoOperazione(utenti, List.of(), List.of(), List.of(),
                List.of(), List.of(), mock(CreazioneEntita.class), LocalDateTime.of(2026, 12, 10, 12, 0),
                new Cataloghi(Set.of(), Set.of(), Set.of(), Set.of(), Set.of()), List.of(), id -> Optional.empty());
        RunnerOperazioni runner = new RunnerOperazioni() {
            @Override
            public <T> T esegui(PianoOperazione piano, Function<ContestoOperazione, T> operazione) {
                if (piano.tipo() != PianoOperazione.Tipo.ACCESSO) {
                    assertEquals(1L, piano.idAttore());
                }
                return operazione.apply(contesto);
            }
        };
        mvc = MockMvcBuilders.standaloneSetup(new GestioneUtenteController(runner),
                new it.unisa.outly.api.gam.RichiesteOrganizzatoreController(runner),
                new it.unisa.outly.api.gam.SegnalazioniController(runner))
                .setControllerAdvice(new GestoreErroriApi()).build();
    }

    @Test
    void restituisceIdentitaClienteSenzaDatiProfilo() throws Exception {
        utenti.add(new Cliente(1L, profilo));
        mvc.perform(get("/api/sessioni/corrente").session(sessione()))
                .andExpect(status().isOk()).andExpect(content().json("{\"idUtente\":1,\"ruolo\":\"CLIENTE\"}"));
    }

    @Test
    void restituisceIdentitaAmministratoreSenzaAmpliareProfiloCliente() throws Exception {
        utenti.add(new Amministratore(1L, profilo));
        mvc.perform(get("/api/sessioni/corrente").session(sessione()))
                .andExpect(status().isOk()).andExpect(content().json("{\"idUtente\":1,\"ruolo\":\"AMMINISTRATORE\"}"));
        mvc.perform(get("/api/utenti/me").session(sessione())).andExpect(status().isForbidden());
    }

    @Test
    void rileggeSottotipoCorrenteNellaStessaSessione() throws Exception {
        MockHttpSession sessione = sessione();
        utenti.add(new Cliente(1L, profilo));
        mvc.perform(get("/api/sessioni/corrente").session(sessione)).andExpect(content().json("{\"ruolo\":\"CLIENTE\"}"));
        utenti.clear();
        utenti.add(new Organizzatore(1L, profilo, PreferenzeCliente.nonSelezionate(), 10, 2L,
                new DatiEsercizio("00000000000", "Test", "Workshop", "Indirizzo", "Descrizione", "documento"), 3L));
        mvc.perform(get("/api/sessioni/corrente").session(sessione)).andExpect(content().json("{\"ruolo\":\"ORGANIZZATORE\"}"));
        utenti.clear();
        mvc.perform(get("/api/sessioni/corrente").session(sessione)).andExpect(status().isUnauthorized());
        assertEquals(List.of(SupportoApi.ATTRIBUTO_ID_UTENTE), java.util.Collections.list(sessione.getAttributeNames()));
    }

    @Test
    void rifiutaSessioneAssenteOIdentitaNonValida() throws Exception {
        mvc.perform(get("/api/sessioni/corrente")).andExpect(status().isUnauthorized());
        MockHttpSession sessione = sessione();
        sessione.setAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE, "1");
        mvc.perform(get("/api/sessioni/corrente").session(sessione)).andExpect(status().isUnauthorized());
    }

    @Test
    void gamRifiutaClientiEOrganizzatoriAncheConAccessoDiretto() throws Exception {
        List<UtenteRegistrato> attori = List.of(new Cliente(1L, profilo),
                new Organizzatore(1L, profilo, PreferenzeCliente.nonSelezionate(), 10, 2L,
                        new DatiEsercizio("00000000000", "Test", "Workshop", "Indirizzo", "Descrizione", "documento"), 3L));
        for (UtenteRegistrato attore : attori) {
            utenti.clear();
            utenti.add(attore);
            for (String gestione : List.of("richieste-organizzatore", "segnalazioni")) {
                String uri = "/api/amministrazione/" + gestione;
                mvc.perform(get(uri).session(sessione())).andExpect(status().isForbidden());
                String decisione = gestione.equals("segnalazioni") ? "CONFERMA" : "APPROVA";
                mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(uri + "/1/valutazione")
                        .session(sessione()).contentType("application/json")
                        .content("{\"decisione\":\"" + decisione + "\",\"motivazione\":\"Test\"}"))
                        .andExpect(status().isForbidden());
            }
        }
        utenti.clear();
        utenti.add(new Amministratore(1L, profilo));
        mvc.perform(get("/api/amministrazione/richieste-organizzatore").session(sessione()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/amministrazione/segnalazioni").session(sessione()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/amministrazione/segnalazioni")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginEIdentitaUsanoLoStessoRuoloESoloIdInSessione() throws Exception {
        String codificata = new it.unisa.outly.application.PasswordService().codifica("Synthetic9!".toCharArray());
        utenti.add(new Amministratore(1L, new DatiProfilo("Test", "Utente", "test@example.invalid",
                codificata, "0000000000")));
        var risultato = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/sessioni")
                .contentType("application/json").content("{\"email\":\"test@example.invalid\",\"password\":\"Synthetic9!\"}"))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession sessione = (MockHttpSession) risultato.getRequest().getSession(false);
        assertEquals(List.of(SupportoApi.ATTRIBUTO_ID_UTENTE), java.util.Collections.list(sessione.getAttributeNames()));
        mvc.perform(get("/api/sessioni/corrente").session(sessione))
                .andExpect(status().isOk()).andExpect(content().string(risultato.getResponse().getContentAsString()));
    }

    private MockHttpSession sessione() {
        MockHttpSession sessione = new MockHttpSession();
        sessione.setAttribute(SupportoApi.ATTRIBUTO_ID_UTENTE, 1L);
        return sessione;
    }
}
