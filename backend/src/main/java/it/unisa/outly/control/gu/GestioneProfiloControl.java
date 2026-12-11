package it.unisa.outly.control.gu;

import it.unisa.outly.application.Attori;
import it.unisa.outly.application.CicloVita;
import it.unisa.outly.application.CodiceErrore;
import it.unisa.outly.application.Collegamenti;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.EccezioneApplicativa;
import it.unisa.outly.application.PasswordService;
import it.unisa.outly.model.Amministratore;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.DatiProfilo;
import it.unisa.outly.model.Organizzatore;
import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.StatoPrenotazione;
import it.unisa.outly.model.UtenteRegistrato;
import it.unisa.outly.model.Vincoli;
import java.util.Arrays;
import it.unisa.outly.control.gu.DatiGu.Accesso;
import it.unisa.outly.control.gu.DatiGu.Identita;
import it.unisa.outly.control.gu.DatiGu.ModificaProfilo;
import it.unisa.outly.control.gu.DatiGu.Profilo;
import it.unisa.outly.control.gu.DatiGu.Registrazione;

public final class GestioneProfiloControl {
    private static final String FORMATO_TELEFONO = "^(?:[0-9]{10}|[0-9]{3} [0-9]{3} [0-9]{4})$";
    private final PasswordService passwordService = new PasswordService();

    public Profilo registra(ContestoOperazione c, Registrazione dati) {
        char[] password = dati == null ? null : dati.password();
        try {
            Vincoli.richiesto(dati);
            if (dati.telefono() == null || !dati.telefono().matches(FORMATO_TELEFONO)) {
                throw errore(CodiceErrore.DATI_NON_VALIDI);
            }
            passwordService.validaNuova(password);
            emailLibera(c, dati.email(), null);
            DatiProfilo profilo = new DatiProfilo(dati.nome(), dati.cognome(), dati.email(),
                    passwordService.codifica(password), dati.telefono());
            Cliente cliente = c.creazioni().creaCliente(profilo);
            if (c.profilo(cliente.getIdUtente()).isPresent()) { throw errore(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE); }
            c.utenti().add(cliente);
            return vista(cliente);
        } finally { if (password != null) { Arrays.fill(password, '\0'); } }
    }

    public Identita accedi(ContestoOperazione c, Accesso dati) {
        char[] password = dati == null ? null : dati.password();
        try {
            Vincoli.richiesto(dati);
            Vincoli.testo(dati.email(), 1, Integer.MAX_VALUE);
            var corrispondenze = c.utenti().stream().filter(u -> u.getEmail().equals(dati.email())).toList();
            if (corrispondenze.size() > 1) { throw errore(CodiceErrore.INTEGRAZIONE_NON_DISPONIBILE); }
            if (corrispondenze.isEmpty() || !passwordService.verifica(password,
                    corrispondenze.get(0).getPasswordCodificata())) { throw errore(CodiceErrore.NON_AUTENTICATO); }
            return identita(c, corrispondenze.get(0).getIdUtente());
        } finally { if (password != null) { Arrays.fill(password, '\0'); } }
    }

    public Identita identita(ContestoOperazione c, Long idUtente) {
        UtenteRegistrato u = Attori.utente(c, idUtente);
        return new Identita(u.getIdUtente(), u instanceof Amministratore ? "AMMINISTRATORE"
                : u instanceof Organizzatore ? "ORGANIZZATORE" : "CLIENTE");
    }

    public void esci(ContestoOperazione c, Long idUtente) { Attori.utente(c, idUtente); }

    public Profilo visualizza(ContestoOperazione c, Long idUtente) { return vista(Attori.cliente(c, idUtente)); }

    public Profilo modifica(ContestoOperazione c, Long idUtente, ModificaProfilo dati) {
        Cliente cliente = Attori.cliente(c, idUtente);
        Vincoli.richiesto(dati);
        if (dati.nome() == null && dati.cognome() == null && dati.email() == null && dati.telefono() == null) { throw errore(CodiceErrore.DATI_NON_VALIDI); }
        String email = dati.email() == null ? cliente.getEmail() : dati.email();
        DatiProfilo nuovi = new DatiProfilo(dati.nome() == null ? cliente.getNome() : dati.nome(),
                dati.cognome() == null ? cliente.getCognome() : dati.cognome(), email,
                cliente.getPasswordCodificata(), dati.telefono() == null ? cliente.getTelefono() : dati.telefono());
        emailLibera(c, email, idUtente);
        cliente.aggiornaProfilo(nuovi);
        return vista(cliente);
    }

    public void elimina(ContestoOperazione c, Long idUtente) {
        Cliente cliente = Attori.cliente(c, idUtente);
        for (Prenotazione p : c.prenotazioni()) {
            if (p.getStato() != StatoPrenotazione.CONFERMATA) { continue; }
            var attivita = c.attivitaPresente(p.getIdAttivita());
            if (attivita.isEmpty()) { continue; }
            Attivita a = attivita.get();
            boolean pertinente = p.getIdCliente().equals(idUtente)
                    || (cliente instanceof Organizzatore && a.getIdOrganizzatore().equals(idUtente));
            if (pertinente && p.attivaPer(a, c.adesso())) { throw errore(CodiceErrore.CONFLITTO); }
        }
        if (cliente instanceof Organizzatore) {
            var daEliminare = c.attivita().stream()
                    .filter(a -> a.getIdOrganizzatore().equals(idUtente)
                            && CicloVita.catalogabile(a, c.adesso()))
                    .map(Attivita::getIdAttivita).toList();
            daEliminare.forEach(id -> Collegamenti.scollegaAttivita(c, id));
        }
        Collegamenti.scollegaProfilo(c, idUtente);
    }

    public int affidabilita(ContestoOperazione c, Long idUtente) {
        return Attori.cliente(c, idUtente).getGradoAffidabilita();
    }

    private void emailLibera(ContestoOperazione c, String email, Long escluso) {
        if (c.utenti().stream().anyMatch(u -> !u.getIdUtente().equals(escluso) && u.getEmail().equals(email))) { throw errore(CodiceErrore.CONFLITTO); }
    }
    private Profilo vista(Cliente c) {
        return new Profilo(c.getIdUtente(), c.getNome(), c.getCognome(), c.getEmail(), c.getTelefono());
    }
    private EccezioneApplicativa errore(CodiceErrore codice) { return new EccezioneApplicativa(codice); }
}
