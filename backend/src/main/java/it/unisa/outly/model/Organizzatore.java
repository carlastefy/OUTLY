package it.unisa.outly.model;

public final class Organizzatore extends Cliente {
    private final Long idAbilitazione;
    private final DatiEsercizio datiEsercizio;
    private final Long idRichiestaOrganizzatore;
    public Organizzatore(Long idUtente, DatiProfilo profilo, PreferenzeCliente preferenze,
                         int affidabilita, Long idAbilitazione, DatiEsercizio esercizio,
                         Long idRichiestaOrganizzatore) {
        super(idUtente, profilo, preferenze, affidabilita);
        this.idAbilitazione = Vincoli.id(idAbilitazione);
        this.datiEsercizio = Vincoli.richiesto(esercizio);
        this.idRichiestaOrganizzatore = Vincoli.id(idRichiestaOrganizzatore);
    }
    public static Organizzatore daCliente(Cliente cliente, Long idAbilitazione,
            RichiestaOrganizzatore richiesta) {
        Vincoli.richiesto(cliente);
        Vincoli.richiesto(richiesta);
        Vincoli.stato(!(cliente instanceof Organizzatore));
        Vincoli.stato(cliente.getIdUtente().equals(richiesta.getIdCliente()));
        Vincoli.stato(richiesta.getStato() == StatoRichiestaOrganizzatore.APPROVATA);
        DatiEsercizio dati = richiesta.getDatiEsercizio()
                .orElseThrow(() -> new IllegalStateException("Dati esercizio assenti"));
        return new Organizzatore(cliente.getIdUtente(), cliente.getDatiProfilo(), cliente.getPreferenze(),
                cliente.getGradoAffidabilita(), idAbilitazione, dati, richiesta.getIdRichiestaOrganizzatore());
    }
    public Long getIdRichiestaOrganizzatore() { return idRichiestaOrganizzatore; }
    public Long getIdAbilitazione() { return idAbilitazione; }
    public DatiEsercizio getDatiEsercizio() { return datiEsercizio; }
    public String getPartitaIVA() { return datiEsercizio.partitaIVA(); }
    public String getNomeEsercizio() { return datiEsercizio.nomeEsercizio(); }
    public String getTipologiaEsercizio() { return datiEsercizio.tipologiaEsercizio(); }
    public String getIndirizzoEsercizio() { return datiEsercizio.indirizzoEsercizio(); }
    public String getDescrizioneEsercizio() { return datiEsercizio.descrizioneEsercizio(); }
    public String getDocumentoGestioneEsercizio() { return datiEsercizio.documentoGestioneEsercizio(); }
}
