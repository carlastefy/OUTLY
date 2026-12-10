package it.unisa.outly.api.ga;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RichiestaRicercaTempoTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void omittedOrNullTimeRemainsOptional() {
        org.junit.jupiter.api.Assertions.assertNull(mapper.readValue("{}", RichiestaRicerca.class)
                .dominio().minutiDisponibili());
        org.junit.jupiter.api.Assertions.assertNull(mapper.readValue("{\"minutiDisponibili\":null}",
                RichiestaRicerca.class).dominio().minutiDisponibili());
    }

    @Test
    void invalidTimeIsRejectedDuringApiParsing() {
        for (String value : new String[]{"0", "-1", "\"invalid\"", "2147483648",
                "1.5", "90.9", "\"\"", "\"90\"", "true", "[]"}) {
            org.junit.jupiter.api.Assertions.assertThrows(tools.jackson.core.JacksonException.class,
                    () -> mapper.readValue("{\"minutiDisponibili\":" + value + "}", RichiestaRicerca.class));
        }
    }

    @Test
    void unknownFieldsAreStillRejected() {
        org.junit.jupiter.api.Assertions.assertThrows(tools.jackson.core.JacksonException.class,
                () -> mapper.readValue("{\"unknown\":90}", RichiestaRicerca.class));
    }

    @Test
    void availableMinutesSurviveApiParsingAndDomainConversion() {
        RichiestaRicerca request = mapper.readValue("{\"minutiDisponibili\":90}", RichiestaRicerca.class);
        assertEquals(90, mapper.valueToTree(request.dominio()).get("minutiDisponibili").intValue());
    }
}
