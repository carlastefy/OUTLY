package it.unisa.outly.application;

import it.unisa.outly.model.DatiAttivita;
import it.unisa.outly.model.DatiEsercizio;
import it.unisa.outly.model.PreferenzeCliente;
import java.util.Set;

public record Cataloghi(Set<String> tipologieAttivita, Set<String> province,
        Set<String> interessi, Set<String> caratteristicheAccessibilita, Set<String> tipologieEsercizio,
        PoliticaTipologiaEsercizio politicaTipologiaEsercizio) {
    public enum PoliticaTipologiaEsercizio { CATALOGO, LIBERA }

    public Cataloghi {
        tipologieAttivita = copia(tipologieAttivita);
        province = copia(province);
        interessi = copia(interessi);
        caratteristicheAccessibilita = copia(caratteristicheAccessibilita);
        tipologieEsercizio = copia(tipologieEsercizio);
        verifica(politicaTipologiaEsercizio != null);
    }

    public Cataloghi(Set<String> tipologieAttivita, Set<String> province,
            Set<String> interessi, Set<String> caratteristicheAccessibilita, Set<String> tipologieEsercizio) {
        this(tipologieAttivita, province, interessi, caratteristicheAccessibilita, tipologieEsercizio,
                PoliticaTipologiaEsercizio.CATALOGO);
    }

    public void valida(DatiAttivita dati) {
        verifica(dati != null);
        verifica(tipologieAttivita.contains(dati.tipologiaAttivita()) && province.contains(dati.luogo().provincia())
                && caratteristicheAccessibilita.containsAll(dati.caratteristicheAccessibilita()));
    }

    public void valida(PreferenzeCliente dati) {
        verifica(dati != null);
        verifica(interessi.containsAll(dati.interessi())
                && caratteristicheAccessibilita.containsAll(dati.caratteristicheAccessibilita()));
    }

    public void valida(DatiEsercizio dati) {
        verifica(dati != null);
        String tipologia = dati.tipologiaEsercizio();
        verifica(tipologia != null && !tipologia.isBlank());
        verifica(politicaTipologiaEsercizio == PoliticaTipologiaEsercizio.LIBERA
                || tipologieEsercizio.contains(tipologia));
    }

    private static Set<String> copia(Set<String> valori) {
        verifica(valori != null);
        verifica(valori.stream().noneMatch(v -> v == null));
        return Set.copyOf(valori);
    }

    private static void verifica(boolean valore) {
        if (!valore) { throw new EccezioneApplicativa(CodiceErrore.DATI_NON_VALIDI); }
    }
}
