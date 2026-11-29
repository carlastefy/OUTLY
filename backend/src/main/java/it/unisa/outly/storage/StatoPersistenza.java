package it.unisa.outly.storage;

import it.unisa.outly.application.Cataloghi;
import it.unisa.outly.application.ContestoOperazione;
import it.unisa.outly.application.CreazioneEntita;
import it.unisa.outly.application.PianoOperazione;
import it.unisa.outly.application.SintesiAttivita;
import it.unisa.outly.application.TipoEntita;
import it.unisa.outly.model.Attivita;
import it.unisa.outly.model.GruppoTemporaneo;
import it.unisa.outly.model.Prenotazione;
import it.unisa.outly.model.RichiestaOrganizzatore;
import it.unisa.outly.model.Segnalazione;
import it.unisa.outly.model.UtenteRegistrato;
import it.unisa.outly.model.Cliente;
import it.unisa.outly.model.Organizzatore;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public final class StatoPersistenza {
    final PianoOperazione piano;
    final Cataloghi cataloghi;
    final List<UtenteRegistrato> utenti = new ArrayList<>();
    final List<Attivita> attivita = new ArrayList<>();
    final List<Prenotazione> prenotazioni = new ArrayList<>();
    final List<RichiestaOrganizzatore> richieste = new ArrayList<>();
    final List<Segnalazione> segnalazioni = new ArrayList<>();
    final List<GruppoTemporaneo> gruppi = new ArrayList<>();
    final List<SintesiAttivita> sintesi = new ArrayList<>();
    final Set<Long> anchorUtenti = new HashSet<>();
    final Set<Long> anchorAttivita = new HashSet<>();
    final Map<Chiave, List<Object>> prima = new HashMap<>();
    final Set<Chiave> inseriti = new HashSet<>();
    private final Map<Chiave, List<Object>> dopoInserimento = new HashMap<>();
    private ContestoOperazione contesto;
    private boolean attivo;
    boolean bloccato;
    private Thread proprietario;

    StatoPersistenza(PianoOperazione piano, Cataloghi cataloghi) {
        this.piano = piano;
        this.cataloghi = cataloghi;
    }

    public ContestoOperazione contesto() {
        richiediAttivo();
        return contesto;
    }

    void avvia(LocalDateTime adesso, CreazioneEntita creazioni) {
        if (!bloccato || contesto != null) { throw incoerenza(); }
        proprietario = Thread.currentThread();
        attivo = true;
        contesto = new ContestoOperazione(utenti, attivita, prenotazioni, richieste, segnalazioni,
                gruppi, creazioni, adesso, cataloghi, sintesi, this::dettaglio);
    }

    private Optional<Attivita> dettaglio(Long id) {
        richiediAttivo();
        if (piano.tipo() != PianoOperazione.Tipo.DETTAGLIO_ATTIVITA || !id.equals(piano.idAttivita())) {
            throw incoerenza();
        }
        Optional<Attivita> risultato = attivita.stream().filter(a -> a.getIdAttivita().equals(id)).findFirst();
        risultato.ifPresent(a -> {
            if (!prima.containsKey(chiave(a))) { throw incoerenza(); }
        });
        return risultato;
    }

    void richiediAttivo() {
        if (!attivo || proprietario != Thread.currentThread()
                || !TransactionSynchronizationManager.isActualTransactionActive()) { throw incoerenza(); }
    }

    void chiudi() { attivo = false; }

    void fotografa() {
        prima.clear();
        for (Object e : tutte()) {
            VincoliSql.lettura(() -> { VincoliSql.entita(e, cataloghi); return e; });
            if (prima.put(chiave(e), valori(e)) != null) { throw incoerenza(); }
        }
    }

    void adotta(StatoPersistenza nuovo) {
        if (contesto != null) { throw incoerenza(); }
        sostituisci(utenti, nuovo.utenti); sostituisci(attivita, nuovo.attivita);
        sostituisci(prenotazioni, nuovo.prenotazioni); sostituisci(richieste, nuovo.richieste);
        sostituisci(segnalazioni, nuovo.segnalazioni); sostituisci(gruppi, nuovo.gruppi);
        sostituisci(sintesi, nuovo.sintesi);
        prima.clear(); prima.putAll(nuovo.prima);
        anchorUtenti.clear(); anchorUtenti.addAll(nuovo.anchorUtenti);
        anchorAttivita.clear(); anchorAttivita.addAll(nuovo.anchorAttivita);
        bloccato = true;
    }

    private static <T> void sostituisci(Collection<T> destinazione, Collection<T> fonte) {
        destinazione.clear(); destinazione.addAll(fonte);
    }

    public void registraInserimento(TipoEntita tipo, Long id) {
        richiediAttivo();
        Chiave k = new Chiave(tipo, id);
        if (!inseriti.add(k) || (tipo != TipoEntita.ABILITAZIONE && prima.containsKey(k))) {
            throw incoerenza();
        }
    }

    <T> T appenaCreato(T e) {
        richiediAttivo();
        Chiave k = chiave(e);
        if (!inseriti.contains(k)) { throw incoerenza(); }
        dopoInserimento.put(k, valori(e));
        return e;
    }

    Organizzatore appenaPromosso(Organizzatore e, RichiestaOrganizzatore r) {
        if (!inseriti.contains(new Chiave(TipoEntita.ABILITAZIONE, e.getIdUtente()))) { throw incoerenza(); }
        prima.put(chiave(r), valori(r));
        dopoInserimento.put(chiave(e), valori(e));
        return e;
    }

    boolean cambiata(Object e) {
        Chiave k = chiave(e);
        List<Object> base = dopoInserimento.containsKey(k) ? dopoInserimento.get(k) : prima.get(k);
        if (base == null) { throw incoerenza(); }
        return !base.equals(valori(e));
    }

    List<Object> tutte() {
        List<Object> risultato = new ArrayList<>();
        risultato.addAll(utenti); risultato.addAll(attivita); risultato.addAll(prenotazioni);
        risultato.addAll(richieste); risultato.addAll(segnalazioni); risultato.addAll(gruppi);
        return risultato;
    }

    static Chiave chiave(Object e) {
        if (e instanceof UtenteRegistrato u) { return new Chiave(TipoEntita.UTENTE, u.getIdUtente()); }
        if (e instanceof Attivita a) { return new Chiave(TipoEntita.ATTIVITA, a.getIdAttivita()); }
        if (e instanceof Prenotazione p) { return new Chiave(TipoEntita.PRENOTAZIONE, p.getIdPrenotazione()); }
        if (e instanceof RichiestaOrganizzatore r) { return new Chiave(TipoEntita.RICHIESTA_ORGANIZZATORE, r.getIdRichiestaOrganizzatore()); }
        if (e instanceof Segnalazione s) { return new Chiave(TipoEntita.SEGNALAZIONE, s.getIdSegnalazione()); }
        if (e instanceof GruppoTemporaneo g) { return new Chiave(TipoEntita.GRUPPO_TEMPORANEO, g.getIdGruppoTemporaneo()); }
        throw incoerenza();
    }

    static List<Object> valori(Object e) {
        if (e instanceof UtenteRegistrato u) {
            Cliente c = u instanceof Cliente cliente ? cliente : null;
            Organizzatore o = u instanceof Organizzatore organizzatore ? organizzatore : null;
            return lista(u.getClass(), u.getIdUtente(), u.getDatiProfilo(), c == null ? null : c.getPreferenze(),
                    c == null ? null : c.getGradoAffidabilita(), o == null ? null : o.getIdAbilitazione(),
                    o == null ? null : o.getIdRichiestaOrganizzatore(), o == null ? null : o.getDatiEsercizio());
        }
        if (e instanceof Attivita a) { return lista(a.getIdAttivita(), a.getIdOrganizzatore(), a.getDati(), a.getStato()); }
        if (e instanceof Prenotazione p) { return lista(p.getIdPrenotazione(), p.getIdCliente(), p.getIdAttivita(), p.getDataOraPrenotazione(), p.getStato()); }
        if (e instanceof RichiestaOrganizzatore r) { return lista(r.getIdRichiestaOrganizzatore(), r.getIdCliente(), r.getDatiEsercizio(), r.getDataOraRichiesta(), r.getStato(), r.getDecisione()); }
        if (e instanceof Segnalazione s) { return lista(s.getIdSegnalazione(), s.getIdSegnalante(), s.getIdSegnalato(), s.getIdAttivita(), s.getDescrizione(), s.getDataOraSegnalazione(), s.getStato(), s.getDecisione()); }
        if (e instanceof GruppoTemporaneo g) { return lista(g.getIdGruppoTemporaneo(), g.getIdAttivita(), g.getStato(), Set.copyOf(g.getIdPartecipanti())); }
        throw incoerenza();
    }

    private static List<Object> lista(Object... elementi) {
        return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(elementi)));
    }

    static DataRetrievalFailureException incoerenza() {
        return new DataRetrievalFailureException("Copertura o stato di persistenza incoerente");
    }

    record Chiave(TipoEntita tipo, Long id) { }
}
